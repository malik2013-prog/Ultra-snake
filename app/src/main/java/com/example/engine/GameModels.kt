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
    val wrapsBorders: Boolean
) {
    CLASSIC(
        id = "classic",
        titleRu = "Классика",
        shortRu = "Классика",
        descRu = "Смена биомов, хрупкие блоки и растущая скорость",
        defaultBiome = BiomeId.GARDEN,
        wrapsBorders = true
    ),
    TIME_ATTACK(
        id = "time_attack",
        titleRu = "Тайм-атака",
        shortRu = "90 сек",
        descRu = "90 секунд, порталы и ветровые потоки на максимум очков",
        defaultBiome = BiomeId.CANYON,
        wrapsBorders = true
    ),
    MAZE(
        id = "maze",
        titleRu = "Лабиринт",
        shortRu = "Лабиринт",
        descRu = "Каменные залы, ледяные плиты и хрупкие проходы",
        defaultBiome = BiomeId.GLACIER,
        wrapsBorders = false
    ),
    BOOMERANG(
        id = "boomerang",
        titleRu = "Хвост-бумеранг",
        shortRu = "Бумеранг",
        descRu = "Каждые 9 сек голова и хвост меняются местами!",
        defaultBiome = BiomeId.CANYON,
        wrapsBorders = true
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
    ROT(35)
}

data class FoodItem(
    val cell: Cell,
    val type: FoodType,
    val ttlSec: Float = -1f,      // -1 means permanent until eaten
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

enum class ParticleKind {
    SPARK,
    SHARD,
    FROST,
    LEAF,
    RING,
    SPORE
}

data class Particle(
    val x: Float,      // World units (grid coords)
    val y: Float,
    val vx: Float,
    val vy: Float,
    val life: Float,
    val maxLife: Float,
    val size: Float,   // Relative to tile size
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

/** Compact sample of a player's best run for Ghost replay. */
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
    val bestCombo: Int,
    val phasePickups: Int,
    val rotPickups: Int,
    val durationSec: Float,
    val reason: DeathReason,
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
    data object WallBreak : GameEvent
    data object PortalJump : GameEvent
    data object DashStart : GameEvent
    data object FeverStart : GameEvent
    data object BoomerangFlip : GameEvent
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
    val gulpProgresses: List<Float>, // 0..1 positions traveling down the body after eating
    val solidWalls: Set<Cell>,
    val crackedWalls: Set<Cell>,
    val iceCells: Set<Cell>,
    val portals: List<PortalPair>,
    val windLanes: List<WindLane>,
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
    val timeRemainingSec: Float,     // Only >= 0 in TIME_ATTACK
    val boomerangCountdownSec: Float, // Only >= 0 in BOOMERANG
    val shakeIntensity: Float,
    val timeElapsedSec: Float,
    val deathReason: DeathReason?,
    val maxLength: Int,
    val applesEaten: Int,
    val wallsSmashed: Int,
    val bestCombo: Int,
    val phasePickups: Int,
    val rotPickups: Int,
    val onIce: Boolean,
    val inWind: Boolean,
    val flashAlpha: Float,
    val flashColorArgb: Int
)
