package com.example.engine

import com.example.assets.BiomeId
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin simulation engine for «СУПЕР-ПУПЕР ЗМЕЙКА».
 * Supports 8 maps/modes, dynamic hazards (lava vents, spike traps, patrol orbs),
 * 9 food/power-up types (Magnet, Freeze, Shield, Frenzy, Crusher, Phase, Rot, Gold, Normal),
 * Wave Rush progression, Near-Miss adrenaline bonuses, Fever, Dash, hitstop, and Ghost replay.
 */
class GameEngine(
    cols: Int = 16,
    rows: Int = 24,
    private val random: Random = Random.Default,
    private val onEvent: (GameEvent) -> Unit = {}
) {
    private var cols = cols.coerceAtLeast(10)
    private var rows = rows.coerceAtLeast(12)

    private val inputBuffer = InputBuffer(maxCapacity = 3)
    private val solidWalls = mutableSetOf<Cell>()
    private val crackedWalls = mutableSetOf<Cell>()
    private val iceCells = mutableSetOf<Cell>()
    private val portals = mutableListOf<PortalPair>()
    private val windLanes = mutableListOf<WindLane>()
    private val lavaVents = mutableListOf<LavaVent>()
    private val spikeTraps = mutableListOf<SpikeTrap>()
    private val patrolOrbs = mutableListOf<PatrolOrb>()
    private val magnetBeams = mutableListOf<MagnetBeam>()
    private val foods = mutableListOf<FoodItem>()
    private val particles = mutableListOf<Particle>()
    private val floatingTexts = mutableListOf<FloatingText>()
    private val afterimages = mutableListOf<Afterimage>()
    private val gulpProgresses = mutableListOf<Float>()

    private var body: List<Cell> = emptyList()
    private var prevBody: List<Cell> = emptyList()
    private var direction: Direction = Direction.RIGHT
    private var prevDirection: Direction = Direction.RIGHT

    private var mode: GameMode = GameMode.CLASSIC
    private var biome: BiomeId = BiomeId.GARDEN
    private var isDemo: Boolean = false
    private var isRunning: Boolean = false
    private var isPaused: Boolean = false
    private var isGameOver: Boolean = false
    private var deathReason: DeathReason? = null

    private var stepAccumSec: Float = 0f
    private var currentStepIntervalSec: Float = 0.175f
    private var hitstopSec: Float = 0f
    private var shakeIntensity: Float = 0f
    private var flashAlpha: Float = 0f
    private var flashColorArgb: Int = 0xFFFFFFFF.toInt()
    private var portalCooldownTicks: Int = 0
    private var nearMissCooldownSec: Float = 0f
    private var tickCount: Int = 0

    // Scoring & progression
    private var score: Int = 0
    private var bonusMultiplier: Float = 1f
    private var combo: Int = 0
    private var comboTimerSec: Float = 0f
    private val comboWindowSec: Float = 3.6f
    private var feverMeter: Float = 0f
    private var feverTimerSec: Float = 0f
    private val feverDurationSec: Float = 7.0f

    // Dash
    private var dashEnergy: Float = 1f
    private var isDashing: Boolean = false

    // Mutations & Power-ups
    private var crusherTimerSec: Float = 0f
    private var phaseTimerSec: Float = 0f
    private var magnetTimerSec: Float = 0f
    private var freezeTimerSec: Float = 0f
    private var ouroborosTimerSec: Float = 0f
    private var ouroborosCooldownSec: Float = 0f
    private var hasShield: Boolean = false
    private var invulnTimerSec: Float = 0f
    private var consecutiveTurnSign: Int = 0
    private var consecutiveTurnCount: Int = 0

    // Mode timers
    private var timeElapsedSec: Float = 0f
    private var hazardClockSec: Float = 0f
    private var timeRemainingSec: Float = -1f
    private var boomerangCountdownSec: Float = -1f
    private val boomerangIntervalSec: Float = 9.0f
    private var waveNumber: Int = 1
    private var waveCountdownSec: Float = -1f
    private val waveIntervalSec: Float = 12.0f

    // Run stats
    private var maxLength: Int = 4
    private var applesEaten: Int = 0
    private var wallsSmashed: Int = 0
    private var orbsSmashed: Int = 0
    private var nearMisses: Int = 0
    private var shieldsUsed: Int = 0
    private var bestCombo: Int = 0
    private var phasePickups: Int = 0
    private var rotPickups: Int = 0
    private var ouroborosCount: Int = 0
    private var pendingGrowth: Int = 0

    // Ghost record & replay
    private val recordedGhost = mutableListOf<GhostFrame>()
    private var playbackGhost: List<GhostFrame> = emptyList()
    private var afterimageTimer: Float = 0f

    val currentGhostRecording: List<GhostFrame> get() = recordedGhost.toList()
    val currentSnapshot: GameSnapshot get() = buildSnapshot()

    init {
        startDemo(GameMode.CLASSIC)
    }

    fun reconfigureGrid(newCols: Int, newRows: Int) {
        val c = newCols.coerceAtLeast(10)
        val r = newRows.coerceAtLeast(12)
        if (c == cols && r == rows) return
        cols = c
        rows = r
        if (isDemo) {
            startDemo(mode)
        } else {
            resetState(mode, demo = false, ghost = playbackGhost)
        }
    }

    fun startDemo(demoMode: GameMode = GameMode.CLASSIC) {
        resetState(demoMode, demo = true, ghost = emptyList())
        isRunning = true
        isPaused = false
    }

    fun startGame(selectedMode: GameMode, ghostToReplay: List<GhostFrame> = emptyList()) {
        resetState(selectedMode, demo = false, ghost = ghostToReplay)
        isRunning = true
        isPaused = false
    }

    fun setPaused(paused: Boolean) {
        if (isDemo || isGameOver || !isRunning) return
        isPaused = paused
        if (paused) isDashing = false
    }

    fun setDashing(active: Boolean) {
        if (isDemo || isPaused || isGameOver || !isRunning) {
            isDashing = false
            return
        }
        if (active && dashEnergy >= 0.14f && !isDashing) {
            isDashing = true
            onEvent(GameEvent.DashStart)
            shakeIntensity = maxOf(shakeIntensity, 0.22f)
        } else if (!active) {
            isDashing = false
        }
    }

    fun queueDirection(dir: Direction): Boolean {
        if (isDemo || isGameOver || !isRunning) return false
        val accepted = inputBuffer.enqueue(dir, direction)
        if (accepted) {
            onEvent(GameEvent.Turn)
        }
        return accepted
    }

    fun triggerQuickDashBurst() {
        if (isDemo || isPaused || isGameOver || !isRunning) return
        if (dashEnergy >= 0.25f) {
            isDashing = true
            onEvent(GameEvent.DashStart)
            shakeIntensity = maxOf(shakeIntensity, 0.28f)
            stepAccumSec = maxOf(stepAccumSec, currentStepIntervalSec * 0.72f)
        }
    }

    /** Wakes the golden Ouroboros burst on the live title-screen demo snake. */
    fun triggerTitleOuroborosEasterEgg() {
        val center = body.firstOrNull() ?: Cell(cols / 2, rows / 2)
        ouroborosCooldownSec = 0f
        triggerOuroboros(center)
    }

    /** Launches festive multi-color New Year fireworks on the live canvas! */
    fun triggerTitleFirework() {
        val target = Cell(
            x = (2 until (cols - 2).coerceAtLeast(3)).random(random),
            y = (2 until (rows / 2).coerceAtLeast(4)).random(random)
        )
        spawnFireworkBurst(target)
        flashAlpha = 0.14f
        flashColorArgb = 0xFFFFE27A.toInt()
        onEvent(GameEvent.Firework)
    }

    /** Applies a live admin-broadcasted multiplayer event to the active simulation. */
    fun applyAdminEvent(eventType: String, label: String) {
        if (isDemo || isGameOver) return
        val head = body.firstOrNull() ?: Cell(cols / 2, rows / 2)
        when (eventType) {
            "GOLDEN_RAIN" -> {
                repeat(5) { spawnFood(FoodType.GOLD) }
                flashAlpha = 0.28f; flashColorArgb = 0xFFECB43D.toInt()
                spawnShockwave(head, 0xFFECB43D.toInt())
                addFloatingText(head, "АДМИН: $label", 0xFFFFE169.toInt(), scale = 1.25f)
                onEvent(GameEvent.EatFrenzy)
            }
            "FEVER_SURGE" -> {
                feverTimerSec = feverDurationSec; feverMeter = 1f; dashEnergy = 1f
                flashAlpha = 0.30f; flashColorArgb = 0xFFFFD873.toInt()
                spawnShockwave(head, 0xFFFFD873.toInt())
                addFloatingText(head, "АДМИН: $label", 0xFFFFE169.toInt(), scale = 1.25f)
                onEvent(GameEvent.FeverStart)
            }
            "CHRONO_FREEZE" -> {
                freezeTimerSec = maxOf(freezeTimerSec, 8.5f)
                flashAlpha = 0.24f; flashColorArgb = 0xFF56C8DE.toInt()
                spawnShockwave(head, 0xFF56C8DE.toInt())
                addFloatingText(head, "АДМИН: $label", 0xFF9DF0FF.toInt(), scale = 1.22f)
                onEvent(GameEvent.EatFreeze)
            }
            "SHIELD_BLESS" -> {
                hasShield = true
                flashAlpha = 0.24f; flashColorArgb = 0xFF6CE3A7.toInt()
                spawnShockwave(head, 0xFF6CE3A7.toInt())
                addFloatingText(head, "АДМИН: $label", 0xFF6CE3A7.toInt(), scale = 1.22f)
                onEvent(GameEvent.EatShield)
            }
            "SPEED_STORM" -> {
                dashEnergy = 1f
                bonusMultiplier = (bonusMultiplier + 0.5f).coerceAtMost(3.5f)
                repeat(2) { spawnFood(FoodType.GOLD) }
                flashAlpha = 0.24f; flashColorArgb = 0xFFFF8847.toInt()
                spawnShockwave(head, 0xFFFF8847.toInt())
                addFloatingText(head, "АДМИН: $label", 0xFFFFC166.toInt(), scale = 1.22f)
                onEvent(GameEvent.DashStart)
            }
            "OUROBOROS_RING" -> {
                ouroborosCooldownSec = 0f
                triggerOuroboros(head)
            }
        }
    }

    fun update(dtSec: Float) {
        val dt = dtSec.coerceIn(0f, 0.05f)
        if (isPaused || !isRunning) return

        updateParticlesAndTexts(dt)
        shakeIntensity = (shakeIntensity - dt * 2.8f).coerceAtLeast(0f)
        flashAlpha = (flashAlpha - dt * 2.6f).coerceAtLeast(0f)

        if (isGameOver) return

        if (hitstopSec > 0f) {
            hitstopSec = (hitstopSec - dt).coerceAtLeast(0f)
            return
        }

        timeElapsedSec += dt
        val worldTimeScale = if (freezeTimerSec > 0f) 0.45f else 1f
        hazardClockSec += dt * worldTimeScale

        if (nearMissCooldownSec > 0f) nearMissCooldownSec = (nearMissCooldownSec - dt).coerceAtLeast(0f)
        if (invulnTimerSec > 0f) invulnTimerSec = (invulnTimerSec - dt).coerceAtLeast(0f)

        updateFoodTimers(dt)
        updateHazards(dt * worldTimeScale)

        if (gulpProgresses.isNotEmpty()) {
            val iter = gulpProgresses.listIterator()
            while (iter.hasNext()) {
                val v = iter.next() + dt * 2.7f
                if (v >= 1f) iter.remove() else iter.set(v)
            }
        }

        if (combo > 0) {
            comboTimerSec -= dt
            if (comboTimerSec <= 0f) {
                combo = 0
                comboTimerSec = 0f
            }
        }
        if (feverTimerSec > 0f) {
            feverTimerSec = (feverTimerSec - dt).coerceAtLeast(0f)
            feverMeter = (feverTimerSec / feverDurationSec).coerceIn(0f, 1f)
        } else {
            feverMeter = (feverMeter - dt * 0.025f).coerceAtLeast(0f)
        }
        if (crusherTimerSec > 0f) crusherTimerSec = (crusherTimerSec - dt).coerceAtLeast(0f)
        if (phaseTimerSec > 0f) phaseTimerSec = (phaseTimerSec - dt).coerceAtLeast(0f)
        if (magnetTimerSec > 0f) magnetTimerSec = (magnetTimerSec - dt).coerceAtLeast(0f)
        if (freezeTimerSec > 0f) freezeTimerSec = (freezeTimerSec - dt).coerceAtLeast(0f)
        if (ouroborosTimerSec > 0f) ouroborosTimerSec = (ouroborosTimerSec - dt).coerceAtLeast(0f)
        if (ouroborosCooldownSec > 0f) ouroborosCooldownSec = (ouroborosCooldownSec - dt).coerceAtLeast(0f)

        if (isDashing) {
            dashEnergy = (dashEnergy - dt * 0.65f).coerceAtLeast(0f)
            afterimageTimer += dt
            if (afterimageTimer >= 0.042f) {
                afterimageTimer = 0f
                val head = body.firstOrNull()
                if (head != null) {
                    afterimages.add(
                        Afterimage(
                            x = lerpWrapped(prevBody.firstOrNull()?.x ?: head.x, head.x, stepProgress()),
                            y = lerpWrapped(prevBody.firstOrNull()?.y ?: head.y, head.y, stepProgress()),
                            dir = direction,
                            life = 0.26f,
                            maxLife = 0.26f,
                            colorArgb = if (feverTimerSec > 0f) 0xFFECB43D.toInt() else 0xFF56C8DE.toInt()
                        )
                    )
                }
            }
            if (dashEnergy <= 0.01f) isDashing = false
        } else {
            dashEnergy = (dashEnergy + dt * 0.23f).coerceAtMost(1f)
        }

        // Mode timers
        if (!isDemo && mode == GameMode.TIME_ATTACK) {
            timeRemainingSec = (timeRemainingSec - dt).coerceAtLeast(0f)
            if (timeRemainingSec <= 0f) {
                finishGame(DeathReason.TIME_UP)
                return
            }
        }
        if (mode == GameMode.BOOMERANG) {
            boomerangCountdownSec -= dt
            if (boomerangCountdownSec <= 0f) {
                performBoomerangFlip()
                boomerangCountdownSec = boomerangIntervalSec
            }
        }
        if (mode == GameMode.WAVE_RUSH) {
            waveCountdownSec -= dt
            if (waveCountdownSec <= 0f) {
                advanceWave()
                waveCountdownSec = waveIntervalSec
            }
        }

        currentStepIntervalSec = computeStepInterval()
        stepAccumSec += dt
        var safetyTicks = 0
        while (stepAccumSec >= currentStepIntervalSec && safetyTicks < 3 && !isGameOver) {
            stepAccumSec -= currentStepIntervalSec
            safetyTicks++
            stepTick()
        }
    }

    fun forceStepForTest() {
        if (!isGameOver) stepTick()
    }

    private fun resetState(selectedMode: GameMode, demo: Boolean, ghost: List<GhostFrame>) {
        mode = selectedMode
        isDemo = demo
        isGameOver = false
        deathReason = null
        isDashing = false
        hitstopSec = 0f
        shakeIntensity = 0f
        flashAlpha = 0f
        stepAccumSec = 0f
        portalCooldownTicks = 0
        nearMissCooldownSec = 0f
        tickCount = 0
        pendingGrowth = 0

        score = 0
        bonusMultiplier = 1f
        combo = 0
        comboTimerSec = 0f
        feverMeter = 0f
        feverTimerSec = 0f
        dashEnergy = 1f
        crusherTimerSec = 0f
        phaseTimerSec = 0f
        magnetTimerSec = 0f
        freezeTimerSec = 0f
        ouroborosTimerSec = 0f
        ouroborosCooldownSec = 0f
        hasShield = false
        invulnTimerSec = 0f
        consecutiveTurnSign = 0
        consecutiveTurnCount = 0
        timeElapsedSec = 0f
        hazardClockSec = 0f
        timeRemainingSec = if (selectedMode == GameMode.TIME_ATTACK) 90f else -1f
        boomerangCountdownSec = if (selectedMode == GameMode.BOOMERANG) boomerangIntervalSec else -1f
        waveNumber = 1
        waveCountdownSec = if (selectedMode == GameMode.WAVE_RUSH) waveIntervalSec else -1f

        maxLength = 4
        applesEaten = 0
        wallsSmashed = 0
        orbsSmashed = 0
        nearMisses = 0
        shieldsUsed = 0
        bestCombo = 0
        phasePickups = 0
        rotPickups = 0
        ouroborosCount = 0

        inputBuffer.clear()
        particles.clear()
        floatingTexts.clear()
        afterimages.clear()
        magnetBeams.clear()
        gulpProgresses.clear()
        foods.clear()
        recordedGhost.clear()
        playbackGhost = ghost

        val layout = LevelLayouts.build(selectedMode, cols, rows)
        biome = layout.biome
        solidWalls.clear(); solidWalls.addAll(layout.solidWalls)
        crackedWalls.clear(); crackedWalls.addAll(layout.crackedWalls)
        iceCells.clear(); iceCells.addAll(layout.iceCells)
        portals.clear(); portals.addAll(layout.portals)
        windLanes.clear(); windLanes.addAll(layout.windLanes)
        lavaVents.clear(); lavaVents.addAll(layout.lavaVents)
        spikeTraps.clear(); spikeTraps.addAll(layout.spikeTraps)
        patrolOrbs.clear(); patrolOrbs.addAll(layout.patrolOrbs)

        body = layout.spawnBody
        prevBody = body
        direction = layout.spawnDir
        prevDirection = layout.spawnDir
        maxLength = body.size

        spawnFood(FoodType.NORMAL)
        when (selectedMode) {
            GameMode.TIME_ATTACK -> spawnFood(FoodType.GOLD)
            GameMode.FORGE -> if (!demo) spawnFood(FoodType.MAGNET)
            GameMode.NIGHT_HUNT -> if (!demo) spawnFood(FoodType.SHIELD)
            GameMode.CITADEL_ARENA -> if (!demo) spawnFood(FoodType.FREEZE)
            GameMode.WAVE_RUSH -> if (!demo) spawnFood(FoodType.CRUSHER)
            GameMode.NEW_YEAR -> {
                spawnFood(FoodType.GIFT)
                if (!demo) spawnFood(FoodType.GOLD)
            }
            else -> if (!demo && crackedWalls.isNotEmpty()) spawnFood(FoodType.CRUSHER)
        }
        recordGhostFrame()
    }

    private fun updateHazards(scaledDt: Float) {
        // Update Lava Vents
        for (i in lavaVents.indices) {
            val v = lavaVents[i]
            val cyc = ((hazardClockSec + v.phaseOffsetSec) % v.cycleSec) / v.cycleSec
            val (state, frac) = when {
                cyc < 0.52f -> HazardState.IDLE to (cyc / 0.52f)
                cyc < 0.78f -> HazardState.WARN to ((cyc - 0.52f) / 0.26f)
                else -> HazardState.ACTIVE to ((cyc - 0.78f) / 0.22f)
            }
            if (state == HazardState.ACTIVE && v.state != HazardState.ACTIVE) {
                spawnBurst(v.cell, 0xFFFF7A33.toInt(), 8, ParticleKind.SPARK)
            }
            lavaVents[i] = v.copy(state = state, stateFrac = frac)
        }

        // Update Spike Traps
        for (i in spikeTraps.indices) {
            val s = spikeTraps[i]
            val cyc = ((hazardClockSec + s.phaseOffsetSec) % s.cycleSec) / s.cycleSec
            val (state, frac) = when {
                cyc < 0.45f -> HazardState.IDLE to (cyc / 0.45f)
                cyc < 0.72f -> HazardState.WARN to ((cyc - 0.45f) / 0.27f)
                else -> HazardState.ACTIVE to ((cyc - 0.72f) / 0.28f)
            }
            spikeTraps[i] = s.copy(state = state, stateFrac = frac)
        }

        // Update Patrol Orbs
        for (i in patrolOrbs.indices) {
            val orb = patrolOrbs[i]
            val dist = kotlin.math.hypot(
                (orb.end.x - orb.start.x).toDouble(),
                (orb.end.y - orb.start.y).toDouble()
            ).toFloat().coerceAtLeast(1f)
            val delta = (orb.speedCellsPerSec / dist) * scaledDt
            var p = orb.progress + if (orb.forward) delta else -delta
            var fwd = orb.forward
            if (p >= 1f) { p = 1f; fwd = false }
            else if (p <= 0f) { p = 0f; fwd = true }
            patrolOrbs[i] = orb.copy(progress = p, forward = fwd)
        }
    }

    private fun advanceWave() {
        waveNumber++
        // Add 2 fresh cracked blocks safely away from snake
        val head = body.firstOrNull() ?: return
        repeat(2) {
            findFreeCell()?.let { cell ->
                if (cell.manhattan(head) >= 4) crackedWalls.add(cell)
            }
        }
        // Spawn a bonus golden rain on every wave
        repeat(2) { spawnFood(FoodType.GOLD) }
        // Add patrol orb on wave 3 and wave 5
        if ((waveNumber == 3 || waveNumber == 5) && patrolOrbs.size < 3) {
            val row = if (waveNumber == 3) rows - 5 else rows / 2
            patrolOrbs.add(
                PatrolOrb(
                    id = waveNumber,
                    start = Cell(1, row.coerceIn(2, rows - 3)),
                    end = Cell(cols - 2, row.coerceIn(2, rows - 3)),
                    speedCellsPerSec = 1.9f + waveNumber * 0.14f
                )
            )
        }
        spawnShockwave(head, 0xFF7FF5C9.toInt())
        addFloatingText(head, "ВОЛНА $waveNumber!", 0xFF7FF5C9.toInt(), scale = 1.35f)
        flashAlpha = 0.22f
        flashColorArgb = 0xFF7FF5C9.toInt()
        shakeIntensity = maxOf(shakeIntensity, 0.35f)
        onEvent(GameEvent.WaveAdvance)
    }

    private fun computeStepInterval(): Float {
        val base = when (mode) {
            GameMode.CLASSIC -> 0.172f - (applesEaten * 0.0022f).coerceAtMost(0.068f)
            GameMode.TIME_ATTACK -> 0.144f - (applesEaten * 0.0018f).coerceAtMost(0.048f)
            GameMode.MAZE -> 0.178f - (applesEaten * 0.0020f).coerceAtMost(0.060f)
            GameMode.BOOMERANG -> 0.168f - (applesEaten * 0.0018f).coerceAtMost(0.058f)
            GameMode.FORGE -> 0.164f - (applesEaten * 0.0020f).coerceAtMost(0.060f)
            GameMode.NIGHT_HUNT -> 0.162f - (applesEaten * 0.0018f).coerceAtMost(0.055f)
            GameMode.CITADEL_ARENA -> 0.156f - (applesEaten * 0.0020f).coerceAtMost(0.056f)
            GameMode.WAVE_RUSH -> 0.160f - (waveNumber * 0.006f).coerceAtMost(0.055f)
            GameMode.NEW_YEAR -> 0.164f - (applesEaten * 0.0018f).coerceAtMost(0.058f)
        }
        var interval = base
        if (isDashing) interval *= 0.52f
        if (feverTimerSec > 0f) interval *= 0.78f
        val head = body.firstOrNull()
        if (head != null && head in iceCells) interval *= 0.84f
        if (head != null && windDirectionAt(head) == direction) interval *= 0.72f
        return interval.coerceIn(0.058f, 0.22f)
    }

    private fun stepTick() {
        tickCount++
        prevBody = body
        prevDirection = direction

        if (portalCooldownTicks > 0) portalCooldownTicks--

        if (isDemo) {
            direction = DemoAi.chooseDirection(buildSnapshot())
        } else {
            direction = inputBuffer.consume(direction)
        }

        // Track consecutive turns in the same rotational direction (Ouroboros loop)
        if (!isDemo && direction != prevDirection) {
            val sign = turnSign(prevDirection, direction)
            if (sign != 0) {
                if (sign == consecutiveTurnSign) {
                    consecutiveTurnCount++
                } else {
                    consecutiveTurnSign = sign
                    consecutiveTurnCount = 1
                }
            }
        }

        val currentHead = body.first()
        var nextHead = currentHead + direction

        // Border handling
        if (nextHead.x !in 0 until cols || nextHead.y !in 0 until rows) {
            if (mode.wrapsBorders) {
                nextHead = Cell((nextHead.x + cols) % cols, (nextHead.y + rows) % rows)
            } else {
                if (tryShieldSave(currentHead, DeathReason.BORDER)) return
                handleDeath(DeathReason.BORDER)
                return
            }
        }

        // Solid wall collision
        if (nextHead in solidWalls) {
            if (tryShieldSave(currentHead, DeathReason.WALL)) return
            handleDeath(DeathReason.WALL)
            return
        }

        // Cracked destructible block
        if (nextHead in crackedWalls) {
            if (crusherTimerSec > 0f || (isDashing && feverTimerSec > 0f)) {
                crackedWalls.remove(nextHead)
                wallsSmashed++
                val pts = (45 * effectiveMultiplier()).toInt()
                score += pts
                dashEnergy = (dashEnergy + 0.18f).coerceAtMost(1f)
                hitstopSec = 0.045f
                shakeIntensity = maxOf(shakeIntensity, 0.55f)
                flashAlpha = 0.22f
                flashColorArgb = 0xFFFFC166.toInt()
                spawnWallShatter(nextHead)
                spawnShockwave(nextHead, 0xFFFFB25E.toInt())
                addFloatingText(nextHead, "+$pts КРАШ!", 0xFFFFD873.toInt(), scale = 1.15f)
                onEvent(GameEvent.WallBreak)
            } else {
                if (tryShieldSave(currentHead, DeathReason.WALL)) return
                handleDeath(DeathReason.WALL)
                return
            }
        }

        // Active Lava Vent check
        if (invulnTimerSec <= 0f && lavaVents.any { it.cell == nextHead && it.state == HazardState.ACTIVE }) {
            if (tryShieldSave(currentHead, DeathReason.LAVA)) return
            handleDeath(DeathReason.LAVA)
            return
        }

        // Active Spike Trap check
        if (invulnTimerSec <= 0f && spikeTraps.any { it.cell == nextHead && it.state == HazardState.ACTIVE }) {
            if (tryShieldSave(currentHead, DeathReason.SPIKE)) return
            handleDeath(DeathReason.SPIKE)
            return
        }

        // Patrol Orb check (smashable with Crusher/Fever/Dash-Fever!)
        val hitOrb = patrolOrbs.firstOrNull { it.cell == nextHead || it.cell == currentHead }
        if (hitOrb != null) {
            if (crusherTimerSec > 0f || feverTimerSec > 0f) {
                patrolOrbs.remove(hitOrb)
                orbsSmashed++
                val pts = (180 * effectiveMultiplier()).toInt()
                score += pts
                dashEnergy = 1f
                hitstopSec = 0.06f
                shakeIntensity = maxOf(shakeIntensity, 0.72f)
                flashAlpha = 0.28f
                flashColorArgb = 0xFFFFD873.toInt()
                spawnBurst(hitOrb.cell, 0xFFFFB25E.toInt(), 22, ParticleKind.SHARD)
                spawnShockwave(hitOrb.cell, 0xFFFFD873.toInt())
                addFloatingText(hitOrb.cell, "+$pts СТРАЖ!", 0xFFFFE169.toInt(), scale = 1.3f)
                onEvent(GameEvent.OrbSmash)
            } else if (invulnTimerSec <= 0f) {
                if (tryShieldSave(currentHead, DeathReason.ORB)) return
                handleDeath(DeathReason.ORB)
                return
            }
        }

        // Portal jump
        if (portalCooldownTicks == 0) {
            for (pair in portals) {
                val exit = pair.exitFor(nextHead)
                if (exit != null) {
                    spawnShockwave(nextHead, 0xFF56C8DE.toInt())
                    nextHead = exit
                    portalCooldownTicks = 3
                    spawnBurst(exit, 0xFFECB43D.toInt(), 14, ParticleKind.SPARK)
                    shakeIntensity = maxOf(shakeIntensity, 0.18f)
                    onEvent(GameEvent.PortalJump)
                    break
                }
            }
        }

        // Self collision & Ouroboros triggers
        val foodHere = foods.firstOrNull { it.cell == nextHead }
        val willGrow = pendingGrowth > 0 || (foodHere != null && foodHere.type != FoodType.ROT)
        val collisionBody = if (willGrow) body else body.dropLast(1)
        val bitTailInPhase = !isDemo && body.size >= 4 && nextHead == body.last() && phaseTimerSec > 0f
        if (bitTailInPhase && ouroborosCooldownSec <= 0f) {
            triggerOuroboros(nextHead)
        } else if (nextHead in collisionBody && phaseTimerSec <= 0f && invulnTimerSec <= 0f) {
            if (tryShieldSave(currentHead, DeathReason.SELF)) return
            handleDeath(DeathReason.SELF)
            return
        }

        if (!isDemo && consecutiveTurnCount >= 4 && body.size >= 6 && ouroborosCooldownSec <= 0f) {
            consecutiveTurnCount = 0
            triggerOuroboros(currentHead)
        }

        // Move body
        val newBody = mutableListOf(nextHead)
        newBody.addAll(body)
        if (pendingGrowth > 0) pendingGrowth-- else newBody.removeAt(newBody.lastIndex)
        body = newBody
        maxLength = maxOf(maxLength, body.size)

        // Magnet auto-capture of nearby foods (within Manhattan distance 4)
        if (magnetTimerSec > 0f) {
            val captured = foods.filter { it.cell != nextHead && it.cell.manhattan(nextHead) <= 4 }.toList()
            for (item in captured) {
                magnetBeams.add(
                    MagnetBeam(
                        fromX = item.cell.x + 0.5f,
                        fromY = item.cell.y + 0.5f,
                        toX = nextHead.x + 0.5f,
                        toY = nextHead.y + 0.5f,
                        life = 0.25f
                    )
                )
                consumeFood(item)
            }
        }

        // Regular food pickup on head cell
        foods.firstOrNull { it.cell == nextHead }?.let { consumeFood(it) }

        // Near-miss adrenaline bonus when skimming close to danger at speed
        if (!isDemo && nearMissCooldownSec <= 0f && (isDashing || feverTimerSec > 0f || applesEaten >= 6)) {
            val adjacentDanger = Direction.entries.any { d ->
                val adj = nextHead + d
                adj in solidWalls ||
                    lavaVents.any { it.cell == adj && it.state == HazardState.ACTIVE } ||
                    spikeTraps.any { it.cell == adj && it.state == HazardState.ACTIVE } ||
                    patrolOrbs.any { it.cell == adj }
            }
            if (adjacentDanger) {
                nearMissCooldownSec = 2.6f
                nearMisses++
                val bonus = 25
                score += bonus
                dashEnergy = (dashEnergy + 0.14f).coerceAtMost(1f)
                spawnBurst(nextHead, 0xFF7FF5C9.toInt(), 6, ParticleKind.SPARK)
                addFloatingText(nextHead, "БЛИЗКО! +$bonus", 0xFF7FF5C9.toInt(), scale = 0.92f)
                onEvent(GameEvent.NearMiss)
            }
        }

        // Classic mode cycles through ALL 6 biomes every 8 apples!
        if (mode == GameMode.CLASSIC && !isDemo) {
            val idx = (applesEaten / 8) % BiomeId.entries.size
            biome = BiomeId.entries[idx]
        }

        if (!isDemo) recordGhostFrame()
    }

    private fun turnSign(from: Direction, to: Direction): Int = when (from) {
        Direction.RIGHT -> when (to) { Direction.DOWN -> 1; Direction.UP -> -1; else -> 0 }
        Direction.DOWN -> when (to) { Direction.LEFT -> 1; Direction.RIGHT -> -1; else -> 0 }
        Direction.LEFT -> when (to) { Direction.UP -> 1; Direction.DOWN -> -1; else -> 0 }
        Direction.UP -> when (to) { Direction.RIGHT -> 1; Direction.LEFT -> -1; else -> 0 }
    }

    private fun triggerOuroboros(cell: Cell) {
        ouroborosCount++
        ouroborosTimerSec = 3.2f
        ouroborosCooldownSec = 8.0f
        invulnTimerSec = maxOf(invulnTimerSec, 2.8f)
        dashEnergy = 1f
        if (!isDemo) {
            score += (300 * effectiveMultiplier()).toInt()
        }
        hitstopSec = 0.055f
        shakeIntensity = maxOf(shakeIntensity, 0.5f)
        flashAlpha = 0.28f
        flashColorArgb = 0xFFECB43D.toInt()
        spawnShockwave(cell, 0xFFECB43D.toInt())
        spawnBurst(cell, 0xFFFFE169.toInt(), 18, ParticleKind.SPARK)
        particles.add(
            Particle(
                x = cell.x + 0.5f,
                y = cell.y + 0.5f,
                vx = 0f,
                vy = 0f,
                life = 0.65f,
                maxLife = 0.65f,
                size = 0.8f,
                colorArgb = 0xFFFFD873.toInt(),
                kind = ParticleKind.RING
            )
        )
        addFloatingText(cell, "∞ УРОБОРОС!", 0xFFFFE169.toInt(), scale = 1.32f)
        onEvent(GameEvent.Ouroboros)
    }

    private fun tryShieldSave(safeHead: Cell, reason: DeathReason): Boolean {
        if (!hasShield) return false
        hasShield = false
        shieldsUsed++
        invulnTimerSec = 1.65f
        hitstopSec = 0.065f
        shakeIntensity = 0.85f
        flashAlpha = 0.34f
        flashColorArgb = 0xFF6CE3A7.toInt()
        spawnShockwave(safeHead, 0xFFECB43D.toInt())
        spawnBurst(safeHead, 0xFF6CE3A7.toInt(), 20, ParticleKind.SPARK)
        addFloatingText(safeHead, "ЩИТ СПАС!", 0xFFFFE169.toInt(), scale = 1.3f)
        onEvent(GameEvent.ShieldSave)

        // Pick a safe alternative heading away from wall/border if fatal was wall or border
        if (reason == DeathReason.WALL || reason == DeathReason.BORDER || reason == DeathReason.LAVA || reason == DeathReason.SPIKE) {
            val safeDir = Direction.entries.firstOrNull { d ->
                !d.isOpposite(direction) && isCellSafe(safeHead + d)
            } ?: direction.opposite()
            direction = safeDir
            inputBuffer.clear()
        }
        return true
    }

    private fun isCellSafe(c: Cell): Boolean {
        if (c.x !in 0 until cols || c.y !in 0 until rows) return mode.wrapsBorders
        if (c in solidWalls || c in crackedWalls) return false
        if (lavaVents.any { it.cell == c && it.state == HazardState.ACTIVE }) return false
        if (spikeTraps.any { it.cell == c && it.state == HazardState.ACTIVE }) return false
        return true
    }

    private fun consumeFood(food: FoodItem) {
        if (!foods.remove(food)) return
        gulpProgresses.add(0f)
        applesEaten++

        combo = (combo + 1).coerceAtMost(12)
        bestCombo = maxOf(bestCombo, combo)
        comboTimerSec = comboWindowSec
        dashEnergy = (dashEnergy + 0.16f).coerceAtMost(1f)

        if (feverTimerSec <= 0f) {
            val gain = when (food.type) {
                FoodType.GOLD, FoodType.FRENZY -> 0.34f
                FoodType.ROT -> 0.28f
                else -> 0.18f
            }
            feverMeter = (feverMeter + gain).coerceAtMost(1f)
            if (feverMeter >= 1f || combo >= 6) {
                feverTimerSec = feverDurationSec
                flashAlpha = 0.28f
                flashColorArgb = 0xFFECB43D.toInt()
                shakeIntensity = maxOf(shakeIntensity, 0.38f)
                spawnShockwave(food.cell, 0xFFECB43D.toInt())
                addFloatingText(food.cell, "FEVER x2!", 0xFFFFE169.toInt(), scale = 1.38f)
                onEvent(GameEvent.FeverStart)
            }
        }

        val mult = effectiveMultiplier()
        val pts = (food.type.basePoints * mult).toInt()
        score += pts

        when (food.type) {
            FoodType.NORMAL -> {
                pendingGrowth += 1
                spawnBurst(food.cell, 0xFFE5593F.toInt(), 12, ParticleKind.SPARK)
                addFloatingText(food.cell, "+$pts", 0xFFF4F0E4.toInt())
                onEvent(GameEvent.EatNormal(combo))
            }
            FoodType.GOLD -> {
                pendingGrowth += 2
                dashEnergy = 1f
                shakeIntensity = maxOf(shakeIntensity, 0.24f)
                spawnBurst(food.cell, 0xFFECB43D.toInt(), 18, ParticleKind.SPARK)
                addFloatingText(food.cell, "+$pts ЗОЛОТО!", 0xFFFFD873.toInt(), scale = 1.2f)
                onEvent(GameEvent.EatGold)
            }
            FoodType.CRUSHER -> {
                pendingGrowth += 1
                crusherTimerSec = maxOf(crusherTimerSec, 9.5f)
                spawnBurst(food.cell, 0xFFEB8A3E.toInt(), 15, ParticleKind.SHARD)
                addFloatingText(food.cell, "ДРОБИЛКА!", 0xFFFFB25E.toInt(), scale = 1.12f)
                onEvent(GameEvent.EatCrusher)
            }
            FoodType.PHASE -> {
                pendingGrowth += 1
                phasePickups++
                phaseTimerSec = maxOf(phaseTimerSec, 6.0f)
                spawnBurst(food.cell, 0xFF56C8DE.toInt(), 16, ParticleKind.FROST)
                addFloatingText(food.cell, "ФАЗА!", 0xFF91EEFF.toInt(), scale = 1.12f)
                onEvent(GameEvent.EatPhase)
            }
            FoodType.ROT -> {
                rotPickups++
                val trim = minOf(3, (body.size - 3).coerceAtLeast(0))
                if (trim > 0) {
                    body.takeLast(trim).forEach { spawnBurst(it, 0xFF9E6AA1.toInt(), 6, ParticleKind.SPORE) }
                    body = body.dropLast(trim)
                    prevBody = body
                }
                bonusMultiplier = (bonusMultiplier + 0.25f).coerceAtMost(3.5f)
                hitstopSec = 0.032f
                spawnBurst(food.cell, 0xFFAE76B1.toInt(), 14, ParticleKind.SPORE)
                addFloatingText(food.cell, "×${String.format(java.util.Locale.US, "%.2f", bonusMultiplier)}", 0xFFE6B6E8.toInt(), scale = 1.15f)
                onEvent(GameEvent.EatRot)
            }
            FoodType.MAGNET -> {
                pendingGrowth += 1
                magnetTimerSec = maxOf(magnetTimerSec, 8.5f)
                spawnShockwave(food.cell, 0xFFFF9F45.toInt())
                addFloatingText(food.cell, "МАГНИТ!", 0xFFFFC166.toInt(), scale = 1.15f)
                onEvent(GameEvent.EatMagnet)
            }
            FoodType.FREEZE -> {
                pendingGrowth += 1
                freezeTimerSec = maxOf(freezeTimerSec, 7.5f)
                flashAlpha = 0.2f
                flashColorArgb = 0xFF7BE3F6.toInt()
                spawnShockwave(food.cell, 0xFF7BE3F6.toInt())
                addFloatingText(food.cell, "ЗАМЕДЛЕНИЕ!", 0xFFAEEFFF.toInt(), scale = 1.15f)
                onEvent(GameEvent.EatFreeze)
            }
            FoodType.SHIELD -> {
                pendingGrowth += 1
                hasShield = true
                spawnShockwave(food.cell, 0xFF6CE3A7.toInt())
                addFloatingText(food.cell, "ЩИТ!", 0xFF6CE3A7.toInt(), scale = 1.2f)
                onEvent(GameEvent.EatShield)
            }
            FoodType.FRENZY -> {
                pendingGrowth += 1
                repeat(4) { spawnFood(FoodType.GOLD) }
                flashAlpha = 0.25f
                flashColorArgb = 0xFFECB43D.toInt()
                spawnShockwave(food.cell, 0xFFFFE169.toInt())
                addFloatingText(food.cell, "ЗОЛОТОЙ ДОЖДЬ!", 0xFFFFE169.toInt(), scale = 1.25f)
                onEvent(GameEvent.EatFrenzy)
            }
            FoodType.GIFT -> {
                pendingGrowth += 1
                dashEnergy = 1f
                spawnFireworkBurst(food.cell)
                flashAlpha = 0.22f
                flashColorArgb = 0xFFFFD864.toInt()
                shakeIntensity = maxOf(shakeIntensity, 0.32f)
                val giftLabel = when (random.nextInt(5)) {
                    0 -> { hasShield = true; "ПОДАРОК: ЩИТ!" }
                    1 -> { magnetTimerSec = maxOf(magnetTimerSec, 9.0f); "ПОДАРОК: МАГНИТ!" }
                    2 -> { freezeTimerSec = maxOf(freezeTimerSec, 7.5f); "ПОДАРОК: МОРОЗ!" }
                    3 -> { crusherTimerSec = maxOf(crusherTimerSec, 9.5f); "ПОДАРОК: КРАШ!" }
                    else -> { repeat(2) { spawnFood(FoodType.GOLD) }; "ПОДАРОК: САЛЮТ!" }
                }
                addFloatingText(food.cell, giftLabel, 0xFFFFE58F.toInt(), scale = 1.22f)
                onEvent(GameEvent.EatGift)
            }
        }

        if (foods.none { it.type == FoodType.NORMAL }) spawnFood(FoodType.NORMAL)
        if (mode == GameMode.NEW_YEAR && foods.none { it.type == FoodType.GIFT } && random.nextFloat() < 0.65f) {
            spawnFood(FoodType.GIFT)
        }

        if (foods.size < 4) {
            val roll = random.nextFloat()
            when {
                roll < 0.14f -> spawnFood(FoodType.GIFT)
                roll < 0.26f -> spawnFood(FoodType.GOLD)
                roll < 0.36f && crackedWalls.isNotEmpty() -> spawnFood(FoodType.CRUSHER)
                roll < 0.44f && body.size >= 6 -> spawnFood(FoodType.PHASE)
                roll < 0.51f && body.size >= 7 -> spawnFood(FoodType.ROT)
                roll < 0.59f -> spawnFood(FoodType.MAGNET)
                roll < 0.66f && (lavaVents.isNotEmpty() || spikeTraps.isNotEmpty() || patrolOrbs.isNotEmpty()) -> spawnFood(FoodType.FREEZE)
                roll < 0.72f && !hasShield -> spawnFood(FoodType.SHIELD)
                roll < 0.77f -> spawnFood(FoodType.FRENZY)
            }
        }

        if (crackedWalls.size < 3 && (mode == GameMode.CLASSIC || mode == GameMode.TIME_ATTACK || mode == GameMode.FORGE) && random.nextFloat() < 0.25f) {
            findFreeCell()?.let { cell ->
                if (cell.manhattan(body.first()) >= 5) crackedWalls.add(cell)
            }
        }
    }

    private fun performBoomerangFlip() {
        if (body.size < 2) return
        val newBody = body.reversed()
        val head = newBody[0]; val neck = newBody[1]
        val dx = head.x - neck.x; val dy = head.y - neck.y
        val newDir = when {
            dx == 1 || dx < -1 -> Direction.RIGHT
            dx == -1 || dx > 1 -> Direction.LEFT
            dy == 1 || dy < -1 -> Direction.DOWN
            else -> Direction.UP
        }
        body = newBody; prevBody = newBody
        direction = newDir; prevDirection = newDir
        inputBuffer.clear()
        hitstopSec = 0.04f
        shakeIntensity = maxOf(shakeIntensity, 0.32f)
        flashAlpha = 0.16f; flashColorArgb = 0xFF6CE3A7.toInt()
        spawnShockwave(head, 0xFFECB43D.toInt())
        addFloatingText(head, "РАЗВОРОТ!", 0xFFFFE169.toInt(), scale = 1.1f)
        onEvent(GameEvent.BoomerangFlip)
    }

    private fun handleDeath(reason: DeathReason) {
        if (isDemo) { startDemo(mode); return }
        finishGame(reason)
    }

    private fun finishGame(reason: DeathReason) {
        isGameOver = true
        isDashing = false
        deathReason = reason
        hitstopSec = 0.085f
        shakeIntensity = 0.95f
        flashAlpha = 0.44f
        flashColorArgb = 0xFFE76045.toInt()
        body.firstOrNull()?.let { head ->
            spawnBurst(head, 0xFFE76045.toInt(), 26, ParticleKind.SHARD)
            spawnShockwave(head, 0xFFE76045.toInt())
        }
        onEvent(GameEvent.GameOver(reason))
    }

    private fun updateFoodTimers(dt: Float) {
        val iter = foods.listIterator()
        while (iter.hasNext()) {
            val f = iter.next()
            val newAge = f.ageSec + dt
            if (f.maxTtlSec > 0f) {
                val left = f.ttlSec - dt
                if (left <= 0f) { iter.remove(); continue }
                iter.set(f.copy(ttlSec = left, ageSec = newAge))
            } else {
                iter.set(f.copy(ageSec = newAge))
            }
        }
        if (foods.none { it.type == FoodType.NORMAL }) spawnFood(FoodType.NORMAL)
    }

    private fun updateParticlesAndTexts(dt: Float) {
        val pIter = particles.listIterator()
        while (pIter.hasNext()) {
            val p = pIter.next()
            val life = p.life - dt
            if (life <= 0f) pIter.remove()
            else {
                val drag = if (p.kind == ParticleKind.SHARD) 0.92f else 0.95f
                pIter.set(
                    p.copy(
                        x = p.x + p.vx * dt, y = p.y + p.vy * dt,
                        vx = p.vx * drag,
                        vy = p.vy * drag + if (p.kind == ParticleKind.SHARD) 4.2f * dt else 0f,
                        life = life, rotation = p.rotation + p.vRot * dt
                    )
                )
            }
        }

        val tIter = floatingTexts.listIterator()
        while (tIter.hasNext()) {
            val t = tIter.next()
            val life = t.life - dt
            if (life <= 0f) tIter.remove() else tIter.set(t.copy(y = t.y - dt * 1.6f, life = life))
        }

        val aIter = afterimages.listIterator()
        while (aIter.hasNext()) {
            val a = aIter.next()
            val life = a.life - dt
            if (life <= 0f) aIter.remove() else aIter.set(a.copy(life = life))
        }

        val mIter = magnetBeams.listIterator()
        while (mIter.hasNext()) {
            val m = mIter.next()
            val life = m.life - dt
            if (life <= 0f) mIter.remove() else mIter.set(m.copy(life = life))
        }
    }

    private fun spawnFood(type: FoodType) {
        val cell = findFreeCell() ?: return
        val ttl = when (type) {
            FoodType.NORMAL -> -1f
            FoodType.GOLD -> 8.5f
            FoodType.FRENZY, FoodType.SHIELD, FoodType.GIFT -> 10.5f
            else -> 11.5f
        }
        foods.add(FoodItem(cell = cell, type = type, ttlSec = ttl, maxTtlSec = ttl))
    }

    private fun findFreeCell(): Cell? {
        val occupied = HashSet<Cell>(body.size + solidWalls.size + crackedWalls.size + foods.size + 16)
        occupied.addAll(body)
        occupied.addAll(solidWalls)
        occupied.addAll(crackedWalls)
        foods.forEach { occupied.add(it.cell) }
        portals.forEach { occupied.add(it.a); occupied.add(it.b) }
        lavaVents.forEach { occupied.add(it.cell) }
        spikeTraps.forEach { occupied.add(it.cell) }
        val free = mutableListOf<Cell>()
        for (y in 0 until rows) {
            for (x in 0 until cols) {
                val c = Cell(x, y)
                if (c !in occupied) free.add(c)
            }
        }
        return if (free.isEmpty()) null else free[random.nextInt(free.size)]
    }

    private fun spawnBurst(cell: Cell, colorArgb: Int, count: Int, kind: ParticleKind) {
        val cx = cell.x + 0.5f; val cy = cell.y + 0.5f
        repeat(count) { i ->
            val angle = (i.toFloat() / count) * (Math.PI * 2.0).toFloat() + random.nextFloat() * 0.45f
            val speed = 1.8f + random.nextFloat() * 4.2f
            val maxLife = 0.28f + random.nextFloat() * 0.36f
            particles.add(
                Particle(
                    x = cx, y = cy,
                    vx = cos(angle) * speed, vy = sin(angle) * speed,
                    life = maxLife, maxLife = maxLife,
                    size = 0.12f + random.nextFloat() * 0.15f,
                    colorArgb = colorArgb, kind = kind,
                    rotation = random.nextFloat() * 360f,
                    vRot = (random.nextFloat() - 0.5f) * 320f
                )
            )
        }
    }

    private fun spawnShockwave(cell: Cell, colorArgb: Int) {
        particles.add(
            Particle(
                x = cell.x + 0.5f, y = cell.y + 0.5f,
                vx = 0f, vy = 0f,
                life = 0.46f, maxLife = 0.46f,
                size = 0.35f, colorArgb = colorArgb,
                kind = ParticleKind.SHOCKWAVE
            )
        )
    }

    private fun spawnFireworkBurst(cell: Cell) {
        val cx = cell.x + 0.5f; val cy = cell.y + 0.5f
        val palette = intArrayOf(
            0xFFFF4D5A.toInt(), // Crimson
            0xFFFFD864.toInt(), // Warm gold
            0xFF6DD4EE.toInt(), // Frost cyan
            0xFF6CE3A7.toInt(), // Pine emerald
            0xFFF2F9FF.toInt()  // Snow white
        )
        spawnShockwave(cell, 0xFFFFE27A.toInt())
        repeat(26) { i ->
            val angle = (i.toFloat() / 26f) * (Math.PI * 2.0).toFloat() + random.nextFloat() * 0.25f
            val speed = 2.6f + random.nextFloat() * 4.8f
            val maxLife = 0.48f + random.nextFloat() * 0.45f
            val color = palette[i % palette.size]
            particles.add(
                Particle(
                    x = cx, y = cy,
                    vx = cos(angle) * speed, vy = sin(angle) * speed,
                    life = maxLife, maxLife = maxLife,
                    size = 0.14f + random.nextFloat() * 0.14f,
                    colorArgb = color, kind = ParticleKind.FIREWORK,
                    rotation = random.nextFloat() * 360f,
                    vRot = (random.nextFloat() - 0.5f) * 420f
                )
            )
        }
    }

    private fun spawnWallShatter(cell: Cell) {
        spawnBurst(cell, 0xFFB57B45.toInt(), 14, ParticleKind.SHARD)
        spawnBurst(cell, 0xFFFFD873.toInt(), 8, ParticleKind.SPARK)
    }

    private fun addFloatingText(cell: Cell, text: String, colorArgb: Int, scale: Float = 1f) {
        floatingTexts.add(
            FloatingText(
                x = cell.x + 0.5f, y = cell.y + 0.15f,
                text = text, colorArgb = colorArgb,
                life = 0.95f, maxLife = 0.95f, scale = scale
            )
        )
    }

    private fun windDirectionAt(cell: Cell): Direction? =
        windLanes.firstOrNull { cell in it.cells }?.direction

    private fun effectiveMultiplier(): Float {
        val comboMult = 1f + (combo - 1).coerceAtLeast(0) * 0.2f
        val feverMult = if (feverTimerSec > 0f) 2f else 1f
        return comboMult * bonusMultiplier * feverMult
    }

    private fun recordGhostFrame() {
        val head = body.firstOrNull() ?: return
        if (recordedGhost.size < 1800) {
            recordedGhost.add(GhostFrame(tickCount, head.x, head.y, direction))
        }
    }

    private fun computeGhostTrail(): List<Cell> {
        if (isDemo || playbackGhost.isEmpty()) return emptyList()
        val idx = playbackGhost.indexOfLast { it.tick <= tickCount }
        if (idx < 0) return emptyList()
        return playbackGhost.subList((idx - 7).coerceAtLeast(0), idx + 1).reversed().map { Cell(it.x, it.y) }
    }

    private fun stepProgress(): Float =
        if (currentStepIntervalSec > 0f) (stepAccumSec / currentStepIntervalSec).coerceIn(0f, 1f) else 1f

    private fun lerpWrapped(a: Int, b: Int, t: Float): Float {
        val diff = b - a
        return if (kotlin.math.abs(diff) > 2) b.toFloat() else a + diff * t
    }

    internal fun setupCustomStateForTest(
        testMode: GameMode,
        testBody: List<Cell>,
        testDir: Direction,
        testSolidWalls: Set<Cell> = emptySet(),
        testCrackedWalls: Set<Cell> = emptySet(),
        testFoods: List<FoodItem> = emptyList(),
        testPortals: List<PortalPair> = emptyList(),
        testLavaVents: List<LavaVent> = emptyList(),
        testSpikeTraps: List<SpikeTrap> = emptyList(),
        testOrbs: List<PatrolOrb> = emptyList(),
        crusherSec: Float = 0f,
        phaseSec: Float = 0f,
        magnetSec: Float = 0f,
        shield: Boolean = false
    ) {
        mode = testMode; isDemo = false; isRunning = true; isPaused = false; isGameOver = false; deathReason = null
        body = testBody; prevBody = testBody; direction = testDir; prevDirection = testDir
        solidWalls.clear(); solidWalls.addAll(testSolidWalls)
        crackedWalls.clear(); crackedWalls.addAll(testCrackedWalls)
        foods.clear(); foods.addAll(testFoods)
        portals.clear(); portals.addAll(testPortals)
        lavaVents.clear(); lavaVents.addAll(testLavaVents)
        spikeTraps.clear(); spikeTraps.addAll(testSpikeTraps)
        patrolOrbs.clear(); patrolOrbs.addAll(testOrbs)
        crusherTimerSec = crusherSec; phaseTimerSec = phaseSec; magnetTimerSec = magnetSec
        ouroborosTimerSec = 0f; ouroborosCooldownSec = 0f; ouroborosCount = 0
        consecutiveTurnSign = 0; consecutiveTurnCount = 0
        hasShield = shield; invulnTimerSec = 0f; inputBuffer.clear(); portalCooldownTicks = 0; pendingGrowth = 0
    }

    private fun buildSnapshot(): GameSnapshot {
        val head = body.firstOrNull()
        return GameSnapshot(
            cols = cols, rows = rows, mode = mode, biome = biome,
            isDemo = isDemo, isRunning = isRunning, isPaused = isPaused, isGameOver = isGameOver,
            body = body, prevBody = prevBody, direction = direction, prevDirection = prevDirection,
            stepProgress = stepProgress(), gulpProgresses = gulpProgresses.toList(),
            solidWalls = solidWalls.toSet(), crackedWalls = crackedWalls.toSet(), iceCells = iceCells.toSet(),
            portals = portals.toList(), windLanes = windLanes.toList(),
            lavaVents = lavaVents.toList(), spikeTraps = spikeTraps.toList(),
            patrolOrbs = patrolOrbs.toList(), magnetBeams = magnetBeams.toList(),
            foods = foods.toList(), particles = particles.toList(),
            floatingTexts = floatingTexts.toList(), afterimages = afterimages.toList(),
            ghostTrail = computeGhostTrail(),
            score = score, multiplier = effectiveMultiplier(), combo = combo,
            comboTimeFrac = (comboTimerSec / comboWindowSec).coerceIn(0f, 1f),
            feverActive = feverTimerSec > 0f, feverFrac = feverMeter,
            dashEnergy = dashEnergy, isDashing = isDashing,
            crusherTimerSec = crusherTimerSec, phaseTimerSec = phaseTimerSec,
            magnetTimerSec = magnetTimerSec, freezeTimerSec = freezeTimerSec,
            ouroborosTimerSec = ouroborosTimerSec,
            hasShield = hasShield, invulnTimerSec = invulnTimerSec,
            timeRemainingSec = timeRemainingSec, boomerangCountdownSec = boomerangCountdownSec,
            waveNumber = waveNumber, waveCountdownSec = waveCountdownSec,
            shakeIntensity = shakeIntensity, timeElapsedSec = timeElapsedSec,
            deathReason = deathReason, maxLength = maxLength, applesEaten = applesEaten,
            wallsSmashed = wallsSmashed, orbsSmashed = orbsSmashed,
            nearMisses = nearMisses, shieldsUsed = shieldsUsed,
            bestCombo = bestCombo, phasePickups = phasePickups, rotPickups = rotPickups,
            ouroborosCount = ouroborosCount,
            onIce = head != null && head in iceCells,
            inWind = head != null && windDirectionAt(head) != null,
            flashAlpha = flashAlpha, flashColorArgb = flashColorArgb
        )
    }
}
