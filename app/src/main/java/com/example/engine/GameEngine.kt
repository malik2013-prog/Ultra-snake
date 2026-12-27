package com.example.engine

import com.example.assets.BiomeId
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin simulation engine for «СУПЕР-ПУПЕР ЗМЕЙКА».
 * Runs on fixed logic ticks with continuous 60/120 FPS interpolation state.
 * Zero UI or Android framework imports — completely deterministic and unit-testable.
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
    private var tickCount: Int = 0

    // Scoring & progression
    private var score: Int = 0
    private var bonusMultiplier: Float = 1f
    private var combo: Int = 0
    private var comboTimerSec: Float = 0f
    private val comboWindowSec: Float = 3.4f
    private var feverMeter: Float = 0f
    private var feverTimerSec: Float = 0f
    private val feverDurationSec: Float = 7.0f

    // Dash
    private var dashEnergy: Float = 1f
    private var isDashing: Boolean = false

    // Mutations
    private var crusherTimerSec: Float = 0f
    private var phaseTimerSec: Float = 0f

    // Mode timers
    private var timeElapsedSec: Float = 0f
    private var timeRemainingSec: Float = -1f
    private var boomerangCountdownSec: Float = -1f
    private val boomerangIntervalSec: Float = 9.0f

    // Run stats
    private var maxLength: Int = 4
    private var applesEaten: Int = 0
    private var wallsSmashed: Int = 0
    private var bestCombo: Int = 0
    private var phasePickups: Int = 0
    private var rotPickups: Int = 0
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

    /** Trigger a short dash burst (used by 2-finger tap gesture). */
    fun triggerQuickDashBurst() {
        if (isDemo || isPaused || isGameOver || !isRunning) return
        if (dashEnergy >= 0.25f) {
            isDashing = true
            onEvent(GameEvent.DashStart)
            shakeIntensity = maxOf(shakeIntensity, 0.28f)
            // Immediately nudge step closer to finish for tactile snap
            stepAccumSec = maxOf(stepAccumSec, currentStepIntervalSec * 0.72f)
        }
    }

    /**
     * Advance simulation by real frame delta time [dtSec] (60 or 120 FPS).
     * Automatically handles hitstop freeze-frames, particles, shake decay,
     * dash energy, timers, and fixed-step snake ticks.
     */
    fun update(dtSec: Float) {
        val dt = dtSec.coerceIn(0f, 0.05f)
        if (isPaused || !isRunning) return

        // Visual FX always decay even during hitstop or brief game-over settle
        updateParticlesAndTexts(dt)
        shakeIntensity = (shakeIntensity - dt * 2.8f).coerceAtLeast(0f)
        flashAlpha = (flashAlpha - dt * 2.6f).coerceAtLeast(0f)

        if (isGameOver) return

        if (hitstopSec > 0f) {
            hitstopSec = (hitstopSec - dt).coerceAtLeast(0f)
            return
        }

        timeElapsedSec += dt

        // Update food timers (Gold / temporary mutations)
        updateFoodTimers(dt)

        // Update gulp animation rings sliding down the snake
        if (gulpProgresses.isNotEmpty()) {
            val gulpSpeed = 2.6f
            val iter = gulpProgresses.listIterator()
            while (iter.hasNext()) {
                val v = iter.next() + dt * gulpSpeed
                if (v >= 1f) iter.remove() else iter.set(v)
            }
        }

        // Update combo & mutation timers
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
            feverMeter = (feverMeter - dt * 0.03f).coerceAtLeast(0f)
        }
        if (crusherTimerSec > 0f) crusherTimerSec = (crusherTimerSec - dt).coerceAtLeast(0f)
        if (phaseTimerSec > 0f) phaseTimerSec = (phaseTimerSec - dt).coerceAtLeast(0f)

        // Dash energy drain/recharge
        if (isDashing) {
            dashEnergy = (dashEnergy - dt * 0.68f).coerceAtLeast(0f)
            afterimageTimer += dt
            if (afterimageTimer >= 0.045f) {
                afterimageTimer = 0f
                val head = body.firstOrNull()
                if (head != null) {
                    afterimages.add(
                        Afterimage(
                            x = lerpWrapped(prevBody.firstOrNull()?.x ?: head.x, head.x, stepProgress()),
                            y = lerpWrapped(prevBody.firstOrNull()?.y ?: head.y, head.y, stepProgress()),
                            dir = direction,
                            life = 0.24f,
                            maxLife = 0.24f,
                            colorArgb = if (feverTimerSec > 0f) 0xFFECB43D.toInt() else 0xFF56C8DE.toInt()
                        )
                    )
                }
            }
            if (dashEnergy <= 0.01f) {
                isDashing = false
            }
        } else {
            dashEnergy = (dashEnergy + dt * 0.22f).coerceAtMost(1f)
        }

        // Mode-specific clocks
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

        // Determine current tick speed dynamically
        currentStepIntervalSec = computeStepInterval()
        stepAccumSec += dt
        var safetyTicks = 0
        while (stepAccumSec >= currentStepIntervalSec && safetyTicks < 3 && !isGameOver) {
            stepAccumSec -= currentStepIntervalSec
            safetyTicks++
            stepTick()
        }
    }

    /** Public single-tick hook for deterministic unit tests. */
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
        timeElapsedSec = 0f
        timeRemainingSec = if (selectedMode == GameMode.TIME_ATTACK) 90f else -1f
        boomerangCountdownSec = if (selectedMode == GameMode.BOOMERANG) boomerangIntervalSec else -1f

        maxLength = 4
        applesEaten = 0
        wallsSmashed = 0
        bestCombo = 0
        phasePickups = 0
        rotPickups = 0

        inputBuffer.clear()
        particles.clear()
        floatingTexts.clear()
        afterimages.clear()
        gulpProgresses.clear()
        foods.clear()
        recordedGhost.clear()
        playbackGhost = ghost

        val layout = LevelLayouts.build(selectedMode, cols, rows)
        biome = layout.biome
        solidWalls.clear()
        solidWalls.addAll(layout.solidWalls)
        crackedWalls.clear()
        crackedWalls.addAll(layout.crackedWalls)
        iceCells.clear()
        iceCells.addAll(layout.iceCells)
        portals.clear()
        portals.addAll(layout.portals)
        windLanes.clear()
        windLanes.addAll(layout.windLanes)

        body = layout.spawnBody
        prevBody = body
        direction = layout.spawnDir
        prevDirection = layout.spawnDir
        maxLength = body.size

        // Spawn initial food items
        spawnFood(FoodType.NORMAL)
        if (selectedMode == GameMode.TIME_ATTACK) {
            spawnFood(FoodType.GOLD)
        } else if (!demo && crackedWalls.isNotEmpty()) {
            spawnFood(FoodType.CRUSHER)
        }
        recordGhostFrame()
    }

    private fun computeStepInterval(): Float {
        val base = when (mode) {
            GameMode.CLASSIC -> 0.172f - (applesEaten * 0.0022f).coerceAtMost(0.068f)
            GameMode.TIME_ATTACK -> 0.145f - (applesEaten * 0.0018f).coerceAtMost(0.048f)
            GameMode.MAZE -> 0.178f - (applesEaten * 0.0020f).coerceAtMost(0.060f)
            GameMode.BOOMERANG -> 0.168f - (applesEaten * 0.0018f).coerceAtMost(0.058f)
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
            val aiDir = DemoAi.chooseDirection(buildSnapshot())
            direction = aiDir
        } else {
            direction = inputBuffer.consume(direction)
        }

        val currentHead = body.first()
        var nextHead = currentHead + direction

        // Border handling: wrap or fatal collision depending on mode
        if (nextHead.x !in 0 until cols || nextHead.y !in 0 until rows) {
            if (mode.wrapsBorders) {
                nextHead = Cell((nextHead.x + cols) % cols, (nextHead.y + rows) % rows)
            } else {
                handleDeath(DeathReason.BORDER)
                return
            }
        }

        // Solid stone wall collision
        if (nextHead in solidWalls) {
            handleDeath(DeathReason.WALL)
            return
        }

        // Cracked destructible block collision
        if (nextHead in crackedWalls) {
            if (crusherTimerSec > 0f || isDashing && feverTimerSec > 0f) {
                crackedWalls.remove(nextHead)
                wallsSmashed++
                val pts = (40 * effectiveMultiplier()).toInt()
                score += pts
                dashEnergy = (dashEnergy + 0.18f).coerceAtMost(1f)
                hitstopSec = 0.045f
                shakeIntensity = maxOf(shakeIntensity, 0.55f)
                flashAlpha = 0.22f
                flashColorArgb = 0xFFFFC166.toInt()
                spawnWallShatter(nextHead)
                addFloatingText(nextHead, "+$pts КРАШ!", 0xFFFFD873.toInt(), scale = 1.15f)
                onEvent(GameEvent.WallBreak)
            } else {
                handleDeath(DeathReason.WALL)
                return
            }
        }

        // Portal jump
        if (portalCooldownTicks == 0) {
            for (pair in portals) {
                val exit = pair.exitFor(nextHead)
                if (exit != null) {
                    spawnBurst(nextHead, 0xFF56C8DE.toInt(), 10, ParticleKind.RING)
                    nextHead = exit
                    portalCooldownTicks = 3
                    spawnBurst(exit, 0xFFECB43D.toInt(), 12, ParticleKind.SPARK)
                    shakeIntensity = maxOf(shakeIntensity, 0.18f)
                    onEvent(GameEvent.PortalJump)
                    break
                }
            }
        }

        // Self collision check (tail vacates if not growing)
        val foodHere = foods.firstOrNull { it.cell == nextHead }
        val willGrow = pendingGrowth > 0 || (foodHere != null && foodHere.type != FoodType.ROT)
        val collisionBody = if (willGrow) body else body.dropLast(1)
        if (nextHead in collisionBody && phaseTimerSec <= 0f) {
            handleDeath(DeathReason.SELF)
            return
        }

        // Build new snake body
        val newBody = mutableListOf(nextHead)
        newBody.addAll(body)
        if (pendingGrowth > 0) {
            pendingGrowth--
        } else {
            newBody.removeAt(newBody.lastIndex)
        }
        body = newBody
        maxLength = maxOf(maxLength, body.size)

        // Food pickup
        if (foodHere != null) {
            consumeFood(foodHere)
        }

        // Classic biome shift every 10 apples for dynamic visual journey
        if (mode == GameMode.CLASSIC && !isDemo) {
            val idx = (applesEaten / 10) % BiomeId.entries.size
            biome = BiomeId.entries[idx]
        }

        if (!isDemo) {
            recordGhostFrame()
        }
    }

    private fun consumeFood(food: FoodItem) {
        foods.remove(food)
        gulpProgresses.add(0f)
        applesEaten++

        combo = (combo + 1).coerceAtMost(10)
        bestCombo = maxOf(bestCombo, combo)
        comboTimerSec = comboWindowSec
        dashEnergy = (dashEnergy + 0.16f).coerceAtMost(1f)

        // Build Fever meter
        if (feverTimerSec <= 0f) {
            val gain = when (food.type) {
                FoodType.GOLD -> 0.36f
                FoodType.ROT -> 0.28f
                else -> 0.19f
            }
            feverMeter = (feverMeter + gain).coerceAtMost(1f)
            if (feverMeter >= 1f || combo >= 6) {
                feverTimerSec = feverDurationSec
                flashAlpha = 0.28f
                flashColorArgb = 0xFFECB43D.toInt()
                shakeIntensity = maxOf(shakeIntensity, 0.35f)
                addFloatingText(food.cell, "FEVER x2!", 0xFFFFE169.toInt(), scale = 1.35f)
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
                crusherTimerSec = maxOf(crusherTimerSec, 9.0f)
                spawnBurst(food.cell, 0xFFEB8A3E.toInt(), 15, ParticleKind.SHARD)
                addFloatingText(food.cell, "ДРОБИЛКА!", 0xFFFFB25E.toInt(), scale = 1.1f)
                onEvent(GameEvent.EatCrusher)
            }
            FoodType.PHASE -> {
                pendingGrowth += 1
                phasePickups++
                phaseTimerSec = maxOf(phaseTimerSec, 5.5f)
                spawnBurst(food.cell, 0xFF56C8DE.toInt(), 16, ParticleKind.FROST)
                addFloatingText(food.cell, "ФАЗА!", 0xFF91EEFF.toInt(), scale = 1.1f)
                onEvent(GameEvent.EatPhase)
            }
            FoodType.ROT -> {
                rotPickups++
                // Shorten tail by up to 3 segments (keep min length 3), boost multiplier!
                val trim = minOf(3, (body.size - 3).coerceAtLeast(0))
                if (trim > 0) {
                    val tailCut = body.takeLast(trim)
                    tailCut.forEach { spawnBurst(it, 0xFF9E6AA1.toInt(), 6, ParticleKind.SPORE) }
                    body = body.dropLast(trim)
                    prevBody = body
                }
                bonusMultiplier = (bonusMultiplier + 0.25f).coerceAtMost(3.0f)
                hitstopSec = 0.032f
                spawnBurst(food.cell, 0xFFAE76B1.toInt(), 14, ParticleKind.SPORE)
                addFloatingText(food.cell, "×${String.format(java.util.Locale.US, "%.2f", bonusMultiplier)}", 0xFFE6B6E8.toInt(), scale = 1.15f)
                onEvent(GameEvent.EatRot)
            }
        }

        // Always keep at least one NORMAL fruit on the board
        if (foods.none { it.type == FoodType.NORMAL }) {
            spawnFood(FoodType.NORMAL)
        }
        // Chance to spawn bonus/mutation fruit
        if (foods.size < 3) {
            val roll = random.nextFloat()
            when {
                roll < 0.22f -> spawnFood(FoodType.GOLD)
                roll < 0.36f && crackedWalls.isNotEmpty() -> spawnFood(FoodType.CRUSHER)
                roll < 0.48f && body.size >= 6 -> spawnFood(FoodType.PHASE)
                roll < 0.60f && body.size >= 7 -> spawnFood(FoodType.ROT)
            }
        }
        // Periodically replenish cracked blocks in Classic/TimeAttack so Crusher stays fun
        if (crackedWalls.size < 3 && (mode == GameMode.CLASSIC || mode == GameMode.TIME_ATTACK) && random.nextFloat() < 0.25f) {
            findFreeCell()?.let { cell ->
                val head = body.first()
                if (cell.manhattan(head) >= 5) {
                    crackedWalls.add(cell)
                }
            }
        }
    }

    private fun performBoomerangFlip() {
        if (body.size < 2) return
        val newBody = body.reversed()
        val head = newBody[0]
        val neck = newBody[1]
        val dx = head.x - neck.x
        val dy = head.y - neck.y
        val newDir = when {
            dx == 1 || dx < -1 -> Direction.RIGHT
            dx == -1 || dx > 1 -> Direction.LEFT
            dy == 1 || dy < -1 -> Direction.DOWN
            else -> Direction.UP
        }
        body = newBody
        prevBody = newBody
        direction = newDir
        prevDirection = newDir
        inputBuffer.clear()
        hitstopSec = 0.04f
        shakeIntensity = maxOf(shakeIntensity, 0.3f)
        flashAlpha = 0.16f
        flashColorArgb = 0xFF6CE3A7.toInt()
        spawnBurst(head, 0xFFECB43D.toInt(), 12, ParticleKind.RING)
        addFloatingText(head, "РАЗВОРОТ!", 0xFFFFE169.toInt(), scale = 1.1f)
        onEvent(GameEvent.BoomerangFlip)
    }

    private fun handleDeath(reason: DeathReason) {
        if (isDemo) {
            // Seamlessly restart AI demo behind title screen
            startDemo(mode)
            return
        }
        finishGame(reason)
    }

    private fun finishGame(reason: DeathReason) {
        isGameOver = true
        isDashing = false
        deathReason = reason
        hitstopSec = 0.08f
        shakeIntensity = 0.9f
        flashAlpha = 0.42f
        flashColorArgb = 0xFFE76045.toInt()
        body.firstOrNull()?.let { head ->
            spawnBurst(head, 0xFFE76045.toInt(), 24, ParticleKind.SHARD)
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
                if (left <= 0f) {
                    iter.remove()
                    continue
                }
                iter.set(f.copy(ttlSec = left, ageSec = newAge))
            } else {
                iter.set(f.copy(ageSec = newAge))
            }
        }
        if (foods.none { it.type == FoodType.NORMAL }) {
            spawnFood(FoodType.NORMAL)
        }
    }

    private fun updateParticlesAndTexts(dt: Float) {
        val pIter = particles.listIterator()
        while (pIter.hasNext()) {
            val p = pIter.next()
            val life = p.life - dt
            if (life <= 0f) {
                pIter.remove()
            } else {
                val drag = if (p.kind == ParticleKind.SHARD) 0.92f else 0.95f
                pIter.set(
                    p.copy(
                        x = p.x + p.vx * dt,
                        y = p.y + p.vy * dt,
                        vx = p.vx * drag,
                        vy = p.vy * drag + if (p.kind == ParticleKind.SHARD) 4.2f * dt else 0f,
                        life = life,
                        rotation = p.rotation + p.vRot * dt
                    )
                )
            }
        }

        val tIter = floatingTexts.listIterator()
        while (tIter.hasNext()) {
            val t = tIter.next()
            val life = t.life - dt
            if (life <= 0f) {
                tIter.remove()
            } else {
                tIter.set(t.copy(y = t.y - dt * 1.6f, life = life))
            }
        }

        val aIter = afterimages.listIterator()
        while (aIter.hasNext()) {
            val a = aIter.next()
            val life = a.life - dt
            if (life <= 0f) aIter.remove() else aIter.set(a.copy(life = life))
        }
    }

    private fun spawnFood(type: FoodType) {
        val cell = findFreeCell() ?: return
        val ttl = when (type) {
            FoodType.GOLD -> 8.5f
            FoodType.CRUSHER, FoodType.PHASE, FoodType.ROT -> 11.0f
            FoodType.NORMAL -> -1f
        }
        foods.add(FoodItem(cell = cell, type = type, ttlSec = ttl, maxTtlSec = ttl))
    }

    private fun findFreeCell(): Cell? {
        val occupied = HashSet<Cell>(body.size + solidWalls.size + crackedWalls.size + foods.size + 8)
        occupied.addAll(body)
        occupied.addAll(solidWalls)
        occupied.addAll(crackedWalls)
        foods.forEach { occupied.add(it.cell) }
        portals.forEach {
            occupied.add(it.a)
            occupied.add(it.b)
        }
        val free = mutableListOf<Cell>()
        for (y in 0 until rows) {
            for (x in 0 until cols) {
                val c = Cell(x, y)
                if (c !in occupied) free.add(c)
            }
        }
        if (free.isEmpty()) return null
        return free[random.nextInt(free.size)]
    }

    private fun spawnBurst(cell: Cell, colorArgb: Int, count: Int, kind: ParticleKind) {
        val cx = cell.x + 0.5f
        val cy = cell.y + 0.5f
        repeat(count) { i ->
            val angle = (i.toFloat() / count) * (Math.PI * 2.0).toFloat() + random.nextFloat() * 0.45f
            val speed = 1.8f + random.nextFloat() * 4.2f
            val maxLife = 0.28f + random.nextFloat() * 0.35f
            particles.add(
                Particle(
                    x = cx,
                    y = cy,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed,
                    life = maxLife,
                    maxLife = maxLife,
                    size = 0.12f + random.nextFloat() * 0.14f,
                    colorArgb = colorArgb,
                    kind = kind,
                    rotation = random.nextFloat() * 360f,
                    vRot = (random.nextFloat() - 0.5f) * 320f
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
                x = cell.x + 0.5f,
                y = cell.y + 0.15f,
                text = text,
                colorArgb = colorArgb,
                life = 0.95f,
                maxLife = 0.95f,
                scale = scale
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
        val start = (idx - 7).coerceAtLeast(0)
        return playbackGhost.subList(start, idx + 1).reversed().map { Cell(it.x, it.y) }
    }

    private fun stepProgress(): Float =
        if (currentStepIntervalSec > 0f) (stepAccumSec / currentStepIntervalSec).coerceIn(0f, 1f) else 1f

    private fun lerpWrapped(a: Int, b: Int, t: Float): Float {
        val diff = b - a
        return if (kotlin.math.abs(diff) > 2) b.toFloat() else a + diff * t
    }

    /** Utility exposed for tests to inspect/inject controlled entities safely. */
    internal fun setupCustomStateForTest(
        testMode: GameMode,
        testBody: List<Cell>,
        testDir: Direction,
        testSolidWalls: Set<Cell> = emptySet(),
        testCrackedWalls: Set<Cell> = emptySet(),
        testFoods: List<FoodItem> = emptyList(),
        testPortals: List<PortalPair> = emptyList(),
        crusherSec: Float = 0f,
        phaseSec: Float = 0f
    ) {
        mode = testMode
        isDemo = false
        isRunning = true
        isPaused = false
        isGameOver = false
        deathReason = null
        body = testBody
        prevBody = testBody
        direction = testDir
        prevDirection = testDir
        solidWalls.clear()
        solidWalls.addAll(testSolidWalls)
        crackedWalls.clear()
        crackedWalls.addAll(testCrackedWalls)
        foods.clear()
        foods.addAll(testFoods)
        portals.clear()
        portals.addAll(testPortals)
        crusherTimerSec = crusherSec
        phaseTimerSec = phaseSec
        inputBuffer.clear()
        portalCooldownTicks = 0
        pendingGrowth = 0
    }

    private fun buildSnapshot(): GameSnapshot {
        val head = body.firstOrNull()
        return GameSnapshot(
            cols = cols,
            rows = rows,
            mode = mode,
            biome = biome,
            isDemo = isDemo,
            isRunning = isRunning,
            isPaused = isPaused,
            isGameOver = isGameOver,
            body = body,
            prevBody = prevBody,
            direction = direction,
            prevDirection = prevDirection,
            stepProgress = stepProgress(),
            gulpProgresses = gulpProgresses.toList(),
            solidWalls = solidWalls.toSet(),
            crackedWalls = crackedWalls.toSet(),
            iceCells = iceCells.toSet(),
            portals = portals.toList(),
            windLanes = windLanes.toList(),
            foods = foods.toList(),
            particles = particles.toList(),
            floatingTexts = floatingTexts.toList(),
            afterimages = afterimages.toList(),
            ghostTrail = computeGhostTrail(),
            score = score,
            multiplier = effectiveMultiplier(),
            combo = combo,
            comboTimeFrac = (comboTimerSec / comboWindowSec).coerceIn(0f, 1f),
            feverActive = feverTimerSec > 0f,
            feverFrac = feverMeter,
            dashEnergy = dashEnergy,
            isDashing = isDashing,
            crusherTimerSec = crusherTimerSec,
            phaseTimerSec = phaseTimerSec,
            timeRemainingSec = timeRemainingSec,
            boomerangCountdownSec = boomerangCountdownSec,
            shakeIntensity = shakeIntensity,
            timeElapsedSec = timeElapsedSec,
            deathReason = deathReason,
            maxLength = maxLength,
            applesEaten = applesEaten,
            wallsSmashed = wallsSmashed,
            bestCombo = bestCombo,
            phasePickups = phasePickups,
            rotPickups = rotPickups,
            onIce = head != null && head in iceCells,
            inWind = head != null && windDirectionAt(head) != null,
            flashAlpha = flashAlpha,
            flashColorArgb = flashColorArgb
        )
    }
}
