package com.example.engine

import com.example.assets.BiomeId
import kotlin.math.abs

enum class Direction(val dx: Int, val dy: Int) {
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0);

    fun opposite(): Direction = when (this) {
        UP -> DOWN
        DOWN -> UP
        LEFT -> RIGHT
        RIGHT -> LEFT
    }

    fun isOpposite(other: Direction): Boolean = opposite() == other

    fun angleRad(): Float = when (this) {
        RIGHT -> 0f
        DOWN -> (Math.PI * 0.5).toFloat()
        LEFT -> Math.PI.toFloat()
        UP -> (-Math.PI * 0.5).toFloat()
    }
}

data class Cell(val x: Int, val y: Int) {
    operator fun plus(dir: Direction): Cell = Cell(x + dir.dx, y + dir.dy)
    fun manhattan(other: Cell): Int = abs(x - other.x) + abs(y - other.y)
}

enum class GameMode(
    val id: String,
    val titleRu: String,
    val shortRu: String,
    val descRu: String,
    val defaultBiome: BiomeId,
    val wrapsBorders: Boolean,
    val difficultyStars: Int,
    val usesLantern: Boolean = false
) {
    CLASSIC(
        id = "classic",
        titleRu = "Классика",
        shortRu = "Классика",
        descRu = "Смена всех 6 биомов каждые 8 плодов и хрупкие колонны",
        defaultBiome = BiomeId.GARDEN,
        wrapsBorders = true,
        difficultyStars = 1
    ),
    TIME_ATTACK(
        id = "time_attack",
        titleRu = "Тайм-атака",
        shortRu = "90 сек",
        descRu = "90 секунд, порталы и ветровые потоки на максимум очков",
        defaultBiome = BiomeId.CANYON,
        wrapsBorders = true,
        difficultyStars = 2
    ),
    MAZE(
        id = "maze",
        titleRu = "Лабиринт",
        shortRu = "Лабиринт",
        descRu = "Каменные залы, ледяные плиты и хрупкие ворота",
        defaultBiome = BiomeId.GLACIER,
        wrapsBorders = false,
        difficultyStars = 2
    ),
    BOOMERANG(
        id = "boomerang",
        titleRu = "Хвост-бумеранг",
        shortRu = "Бумеранг",
        descRu = "Каждые 9 сек голова и хвост меняются местами!",
        defaultBiome = BiomeId.CANYON,
        wrapsBorders = true,
        difficultyStars = 3
    ),
    FORGE(
        id = "forge",
        titleRu = "Лавовая Кузня",
        shortRu = "Кузня",
        descRu = "Пульсирующие гейзеры лавы, хрупкий базальт и магнит",
        defaultBiome = BiomeId.VOLCANO,
        wrapsBorders = true,
        difficultyStars = 3
    ),
    NIGHT_HUNT(
        id = "night_hunt",
        titleRu = "Ночной Охотник",
        shortRu = "Ночь",
        descRu = "Свет фонаря в темноте и патрульные стражи-големы!",
        defaultBiome = BiomeId.LOTUS_NIGHT,
        wrapsBorders = true,
        difficultyStars = 3,
        usesLantern = true
    ),
    CITADEL_ARENA(
        id = "citadel_arena",
        titleRu = "Золотая Цитадель",
        shortRu = "Цитадель",
        descRu = "Цикличные шипы, ускорение и королевский дождь плодов",
        defaultBiome = BiomeId.CITADEL,
        wrapsBorders = false,
        difficultyStars = 4
    ),
    WAVE_RUSH(
        id = "wave_rush",
        titleRu = "Гонка Волн",
        shortRu = "Волны",
        descRu = "Каждые 12 сек новая волна стен, стражей и золотого дождя!",
        defaultBiome = BiomeId.LOTUS_NIGHT,
        wrapsBorders = true,
        difficultyStars = 4
    ),
    NEW_YEAR(
        id = "new_year",
        titleRu = "Новый Год",
        shortRu = "Новый Год",
        descRu = "Зимний каток, подарки с бонусами, гирлянды и салют!",
        defaultBiome = BiomeId.WINTER_EVE,
        wrapsBorders = true,
        difficultyStars = 2
    );

    companion object {
        fun byId(id: String): GameMode = entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}

enum class FoodType(val basePoints: Int) {
    NORMAL(10),
    GOLD(45),
    CRUSHER(25),
    PHASE(25),
    ROT(35),
    MAGNET(20),
    FREEZE(20),
    SHIELD(30),
    FRENZY(40),
    GIFT(60)
}

data class FoodItem(
    val cell: Cell,
    val type: FoodType,
    val ttlSec: Float = -1f,
    val maxTtlSec: Float = -1f,
    val ageSec: Float = 0f
) {
    val lifeFraction: Float
        get() = if (maxTtlSec > 0f && ttlSec >= 0f) (ttlSec / maxTtlSec).coerceIn(0f, 1f) else 1f
}

data class PortalPair(
    val a: Cell,
    val b: Cell
) {
    fun exitFor(entry: Cell): Cell? = when (entry) {
        a -> b
        b -> a
        else -> null
    }
}

data class WindLane(
    val cells: Set<Cell>,
    val direction: Direction
)

enum class HazardState {
    IDLE,
    WARN,
    ACTIVE
}

/** Pulsing magma vent on Volcanic maps: IDLE -> WARN telegraph -> ACTIVE eruption. */
data class LavaVent(
    val cell: Cell,
    val cycleSec: Float = 6.2f,
    val phaseOffsetSec: Float = 0f,
    val state: HazardState = HazardState.IDLE,
    val stateFrac: Float = 0f
)

/** Rhythm spike trap cycling between retracted, warning gleam, and lethal spikes. */
data class SpikeTrap(
    val cell: Cell,
    val cycleSec: Float = 4.6f,
    val phaseOffsetSec: Float = 0f,
    val state: HazardState = HazardState.IDLE,
    val stateFrac: Float = 0f
)

/** Moving guardian orb patrolling between [start] and [end]. Can be smashed with Shield/Fever/Crusher! */
data class PatrolOrb(
    val id: Int,
    val start: Cell,
    val end: Cell,
    val progress: Float = 0f, // 0..1 along segment
    val forward: Boolean = true,
    val speedCellsPerSec: Float = 2.1f
) {
    val worldX: Float get() = start.x + (end.x - start.x) * progress
    val worldY: Float get() = start.y + (end.y - start.y) * progress
    val cell: Cell get() = Cell(kotlin.math.round(worldX).toInt(), kotlin.math.round(worldY).toInt())
}

/** Active magnetic pull beam drawn from a food cell toward the snake head. */
data class MagnetBeam(
    val fromX: Float,
    val fromY: Float,
    val toX: Float,
    val toY: Float,
    val life: Float
)

enum class ParticleKind {
    SPARK,
    SHARD,
    FROST,
    LEAF,
    RING,
    SPORE,
    SHOCKWAVE,
    FIREWORK
}

data class Particle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val life: Float,
    val maxLife: Float,
    val size: Float,
    val colorArgb: Int,
    val kind: ParticleKind,
    val rotation: Float = 0f,
    val vRot: Float = 0f
) {
    val alpha: Float get() = (life / maxLife).coerceIn(0f, 1f)
}

data class FloatingText(
    val x: Float,
    val y: Float,
    val text: String,
    val colorArgb: Int,
    val life: Float,
    val maxLife: Float,
    val scale: Float = 1f
) {
    val alpha: Float get() = (life / maxLife).coerceIn(0f, 1f)
}

data class Afterimage(
    val x: Float,
    val y: Float,
    val dir: Direction,
    val life: Float,
    val maxLife: Float,
    val colorArgb: Int
)

data class GhostFrame(
    val tick: Int,
    val x: Int,
    val y: Int,
    val dir: Direction
)

enum class DeathReason(val titleRu: String) {
    WALL("Столкновение со стеной"),
    BORDER("Выход за границу зала"),
    SELF("Укус собственного хвоста"),
    LAVA("Извержение лавы"),
    SPIKE("Капкан цитадели"),
    ORB("Удар стража"),
    TIME_UP("Время вышло!")
}

data class RunSummary(
    val mode: GameMode,
    val score: Int,
    val isNewRecord: Boolean,
    val previousBest: Int,
    val maxLength: Int,
    val applesEaten: Int,
    val wallsSmashed: Int,
    val orbsSmashed: Int,
    val nearMisses: Int,
    val shieldsUsed: Int,
    val bestCombo: Int,
    val phasePickups: Int,
    val rotPickups: Int,
    val waveReached: Int,
    val ouroborosCount: Int = 0,
    val durationSec: Float,
    val reason: DeathReason,
    val earnedMedals: List<String> = emptyList(),
    val newlyUnlockedSkins: List<String> = emptyList(),
    val newlyUnlockedTrails: List<String> = emptyList()
)

sealed interface GameEvent {
    data object Turn : GameEvent
    data class EatNormal(val combo: Int) : GameEvent
    data object EatGold : GameEvent
    data object EatCrusher : GameEvent
    data object EatPhase : GameEvent
    data object EatRot : GameEvent
    data object EatMagnet : GameEvent
    data object EatFreeze : GameEvent
    data object EatShield : GameEvent
    data object EatFrenzy : GameEvent
    data object EatGift : GameEvent
    data object Firework : GameEvent
    data object ShieldSave : GameEvent
    data object NearMiss : GameEvent
    data object OrbSmash : GameEvent
    data object WallBreak : GameEvent
    data object PortalJump : GameEvent
    data object DashStart : GameEvent
    data object FeverStart : GameEvent
    data object BoomerangFlip : GameEvent
    data object WaveAdvance : GameEvent
    data object Ouroboros : GameEvent
    data class GameOver(val reason: DeathReason) : GameEvent
}

data class LevelData(
    val cols: Int,
    val rows: Int,
    val biome: BiomeId,
    val solidWalls: Set<Cell>,
    val crackedWalls: Set<Cell>,
    val iceCells: Set<Cell>,
    val portals: List<PortalPair>,
    val windLanes: List<WindLane>,
    val lavaVents: List<LavaVent> = emptyList(),
    val spikeTraps: List<SpikeTrap> = emptyList(),
    val patrolOrbs: List<PatrolOrb> = emptyList(),
    val spawnBody: List<Cell>,
    val spawnDir: Direction
)

data class GameSnapshot(
    val cols: Int,
    val rows: Int,
    val mode: GameMode,
    val biome: BiomeId,
    val isDemo: Boolean,
    val isRunning: Boolean,
    val isPaused: Boolean,
    val isGameOver: Boolean,
    val body: List<Cell>,
    val prevBody: List<Cell>,
    val direction: Direction,
    val prevDirection: Direction,
    val stepProgress: Float,
    val gulpProgresses: List<Float>,
    val solidWalls: Set<Cell>,
    val crackedWalls: Set<Cell>,
    val iceCells: Set<Cell>,
    val portals: List<PortalPair>,
    val windLanes: List<WindLane>,
    val lavaVents: List<LavaVent>,
    val spikeTraps: List<SpikeTrap>,
    val patrolOrbs: List<PatrolOrb>,
    val magnetBeams: List<MagnetBeam>,
    val foods: List<FoodItem>,
    val particles: List<Particle>,
    val floatingTexts: List<FloatingText>,
    val afterimages: List<Afterimage>,
    val ghostTrail: List<Cell>,
    val score: Int,
    val multiplier: Float,
    val combo: Int,
    val comboTimeFrac: Float,
    val feverActive: Boolean,
    val feverFrac: Float,
    val dashEnergy: Float,
    val isDashing: Boolean,
    val crusherTimerSec: Float,
    val phaseTimerSec: Float,
    val magnetTimerSec: Float,
    val freezeTimerSec: Float,
    val hasShield: Boolean,
    val invulnTimerSec: Float,
    val timeRemainingSec: Float,
    val boomerangCountdownSec: Float,
    val waveNumber: Int,
    val waveCountdownSec: Float,
    val shakeIntensity: Float,
    val timeElapsedSec: Float,
    val deathReason: DeathReason?,
    val maxLength: Int,
    val applesEaten: Int,
    val wallsSmashed: Int,
    val orbsSmashed: Int,
    val nearMisses: Int,
    val shieldsUsed: Int,
    val bestCombo: Int,
    val phasePickups: Int,
    val rotPickups: Int,
    val ouroborosTimerSec: Float = 0f,
    val ouroborosCount: Int = 0,
    val onIce: Boolean,
    val inWind: Boolean,
    val flashAlpha: Float,
    val flashColorArgb: Int
)
