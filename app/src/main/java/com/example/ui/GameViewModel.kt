package com.example.ui

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import com.example.BuildConfig
import com.example.assets.SnakeSkin
import com.example.audio.MusicScene
import com.example.audio.ProceduralAudioEngine
import com.example.data.GameRepository
import com.example.data.PlayerProgress
import com.example.data.PlayerSettings
import com.example.engine.Direction
import com.example.engine.GameEngine
import com.example.engine.GameEvent
import com.example.engine.GameMode
import com.example.engine.GameSnapshot
import com.example.engine.RunSummary
import com.example.viewport.FitMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ScreenPhase {
    TITLE,
    PLAYING,
    PAUSED,
    GAME_OVER
}

data class GameUiState(
    val phase: ScreenPhase = ScreenPhase.TITLE,
    val settings: PlayerSettings = PlayerSettings(),
    val progress: PlayerProgress = PlayerProgress(),
    val snapshot: GameSnapshot,
    val runSummary: RunSummary? = null,
    val showSkinsSheet: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val isMultiplayerMatch: Boolean = false,
    val fpsEstimate: Int = 60
)

/**
 * MVI/StateFlow ViewModel bridging [GameEngine], [ProceduralAudioEngine],
 * [GameRepository], and Android haptic feedback.
 */
class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = GameRepository(application)
    val audio = ProceduralAudioEngine()

    private var hapticsEnabled: Boolean = true
    private var lastGridCols: Int = 16
    private var lastGridRows: Int = 24

    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = application.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            application.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    private val engine = GameEngine(
        cols = lastGridCols,
        rows = lastGridRows,
        onEvent = ::handleEngineEvent
    )

    private val initialSettings = repository.loadSettings()
    private val initialProgress = repository.loadProgress()

    private val _uiState = MutableStateFlow(
        GameUiState(
            phase = ScreenPhase.TITLE,
            settings = initialSettings,
            progress = initialProgress,
            snapshot = engine.currentSnapshot
        )
    )
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    init {
        audio.sfxMuted = initialSettings.sfxMuted
        audio.ambientMuted = initialSettings.ambientMuted
        audio.musicScene = MusicScene.MENU
        hapticsEnabled = initialSettings.hapticsEnabled
        engine.startDemo(initialSettings.selectedMode)
        if (!initialSettings.ambientMuted) {
            audio.startAmbient()
        }
    }

    fun onViewportGridMeasured(cols: Int, rows: Int) {
        if (cols == lastGridCols && rows == lastGridRows) return
        lastGridCols = cols
        lastGridRows = rows
        engine.reconfigureGrid(cols, rows)
        _uiState.update { it.copy(snapshot = engine.currentSnapshot) }
    }

    fun onFrameTick(dtSec: Float) {
        engine.update(dtSec)
        val snap = engine.currentSnapshot
        audio.feverMusicBoost = snap.feverActive
        val estFps = if (dtSec > 0.001f) (1f / dtSec).toInt().coerceIn(20, 120) else 60
        _uiState.update { state ->
            state.copy(
                snapshot = snap,
                fpsEstimate = ((state.fpsEstimate * 7) + estFps) / 8
            )
        }
    }

    fun selectMode(mode: GameMode) {
        audio.playUiTap()
        vibrateMicroTick()
        val updated = _uiState.value.settings.copy(selectedMode = mode)
        repository.saveSettings(updated)
        if (_uiState.value.phase == ScreenPhase.TITLE) {
            engine.startDemo(mode)
        }
        _uiState.update {
            it.copy(
                settings = updated,
                snapshot = engine.currentSnapshot
            )
        }
    }

    fun startRun(mode: GameMode = _uiState.value.settings.selectedMode) {
        audio.playUiTap()
        audio.musicScene = MusicScene.GAME
        vibrateComboAccent()
        val settings = _uiState.value.settings.copy(selectedMode = mode)
        repository.saveSettings(settings)
        val ghost = if (settings.showGhost) repository.loadGhost(mode) else emptyList()
        engine.startGame(mode, ghost)
        _uiState.update {
            it.copy(
                phase = ScreenPhase.PLAYING,
                settings = settings,
                runSummary = null,
                showSkinsSheet = false,
                showSettingsSheet = false,
                isMultiplayerMatch = false,
                snapshot = engine.currentSnapshot
            )
        }
    }

    fun startMultiplayerRun(mode: GameMode) {
        audio.playUiTap()
        audio.musicScene = MusicScene.GAME
        vibrateComboAccent()
        engine.startGame(mode, emptyList())
        _uiState.update {
            it.copy(
                phase = ScreenPhase.PLAYING,
                runSummary = null,
                showSkinsSheet = false,
                showSettingsSheet = false,
                isMultiplayerMatch = true,
                snapshot = engine.currentSnapshot
            )
        }
    }

    fun applyMultiplayerAdminEvent(eventType: String, label: String) {
        engine.applyAdminEvent(eventType, label)
        _uiState.update { it.copy(snapshot = engine.currentSnapshot) }
    }

    fun pauseRun() {
        if (_uiState.value.phase != ScreenPhase.PLAYING) return
        audio.playUiTap()
        engine.setPaused(true)
        _uiState.update { it.copy(phase = ScreenPhase.PAUSED, snapshot = engine.currentSnapshot) }
    }

    fun resumeRun() {
        if (_uiState.value.phase != ScreenPhase.PAUSED) return
        audio.playUiTap()
        engine.setPaused(false)
        _uiState.update { it.copy(phase = ScreenPhase.PLAYING, snapshot = engine.currentSnapshot) }
    }

    fun togglePause() {
        when (_uiState.value.phase) {
            ScreenPhase.PLAYING -> pauseRun()
            ScreenPhase.PAUSED -> resumeRun()
            else -> Unit
        }
    }

    fun returnToTitle() {
        audio.playUiTap()
        audio.musicScene = MusicScene.MENU
        audio.feverMusicBoost = false
        val mode = _uiState.value.settings.selectedMode
        engine.startDemo(mode)
        _uiState.update {
            it.copy(
                phase = ScreenPhase.TITLE,
                runSummary = null,
                showSkinsSheet = false,
                showSettingsSheet = false,
                isMultiplayerMatch = false,
                snapshot = engine.currentSnapshot
            )
        }
    }

    fun onSwipeDirection(dir: Direction) {
        if (_uiState.value.phase != ScreenPhase.PLAYING) return
        engine.queueDirection(dir)
    }

    fun onDashHeld(held: Boolean) {
        if (_uiState.value.phase != ScreenPhase.PLAYING) {
            engine.setDashing(false)
            return
        }
        engine.setDashing(held)
    }

    fun onQuickDashGesture() {
        if (_uiState.value.phase != ScreenPhase.PLAYING) return
        engine.triggerQuickDashBurst()
    }

    fun toggleMuteAll() {
        val current = _uiState.value.settings
        val nextMuted = !(current.sfxMuted && current.ambientMuted)
        val updated = current.copy(sfxMuted = nextMuted, ambientMuted = nextMuted)
        applySettings(updated)
        if (!nextMuted) audio.playUiTap()
    }

    fun onTitleOuroborosTriggered() {
        audio.playOuroboros()
        vibrateComboAccent()
        engine.triggerTitleOuroborosEasterEgg()
        val (updatedProgress, _) = repository.unlockOuroborosEasterEgg(_uiState.value.progress)
        _uiState.update {
            it.copy(
                progress = updatedProgress,
                snapshot = engine.currentSnapshot
            )
        }
    }

    fun onTitleFireworkTriggered() {
        audio.playFirework()
        vibrateComboAccent()
        engine.triggerTitleFirework()
        _uiState.update { it.copy(snapshot = engine.currentSnapshot) }
    }

    fun setSkinsSheetOpen(open: Boolean) {
        audio.playUiTap()
        _uiState.update { it.copy(showSkinsSheet = open) }
    }

    fun setSettingsSheetOpen(open: Boolean) {
        audio.playUiTap()
        _uiState.update { it.copy(showSettingsSheet = open) }
    }

    fun selectSkin(skinId: String) {
        val skin = SnakeSkin.byId(skinId)
        if (skin.isDebugOnly && !BuildConfig.DEBUG) return
        val allowed = skinId in _uiState.value.progress.unlockedSkinIds || (skin.isDebugOnly && BuildConfig.DEBUG)
        if (!allowed) return
        audio.playUiTap()
        vibrateMicroTick()
        applySettings(_uiState.value.settings.copy(selectedSkinId = skin.id))
    }

    fun selectTrail(trailId: String) {
        if (trailId !in _uiState.value.progress.unlockedTrailIds) return
        audio.playUiTap()
        vibrateMicroTick()
        applySettings(_uiState.value.settings.copy(selectedTrailId = trailId))
    }

    fun updateSwipeThreshold(dp: Float) {
        applySettings(_uiState.value.settings.copy(swipeThresholdDp = dp.coerceIn(14f, 48f)))
    }

    fun updateFitMode(mode: FitMode) {
        audio.playUiTap()
        applySettings(_uiState.value.settings.copy(fitMode = mode))
    }

    fun toggleAmbient() {
        val s = _uiState.value.settings
        applySettings(s.copy(ambientMuted = !s.ambientMuted))
    }

    fun toggleSfx() {
        val s = _uiState.value.settings
        applySettings(s.copy(sfxMuted = !s.sfxMuted))
    }

    fun toggleHaptics() {
        val s = _uiState.value.settings
        applySettings(s.copy(hapticsEnabled = !s.hapticsEnabled))
        if (!s.hapticsEnabled) vibrateMicroTick()
    }

    fun toggleGhost() {
        val s = _uiState.value.settings
        applySettings(s.copy(showGhost = !s.showGhost))
    }

    fun toggleFestiveMode() {
        audio.playUiTap()
        val s = _uiState.value.settings
        applySettings(s.copy(festiveMode = !s.festiveMode))
    }

    fun onAppPaused() {
        audio.stopAmbient()
        if (_uiState.value.phase == ScreenPhase.PLAYING) {
            pauseRun()
        }
    }

    fun onAppResumed() {
        if (!_uiState.value.settings.ambientMuted) {
            audio.startAmbient()
        }
    }

    private fun applySettings(updated: PlayerSettings) {
        repository.saveSettings(updated)
        audio.sfxMuted = updated.sfxMuted
        audio.ambientMuted = updated.ambientMuted
        hapticsEnabled = updated.hapticsEnabled
        if (!updated.ambientMuted) {
            audio.startAmbient()
        }
        _uiState.update { it.copy(settings = updated) }
    }

    private fun handleEngineEvent(event: GameEvent) {
        val isDemo = engine.currentSnapshot.isDemo
        if (isDemo) return

        when (event) {
            GameEvent.Turn -> {
                audio.playTurn()
                vibrateMicroTick()
            }
            is GameEvent.EatNormal -> {
                audio.playEatNormal(event.combo)
                if (event.combo >= 4) vibrateComboAccent() else vibrateMicroTick()
            }
            GameEvent.EatGold -> {
                audio.playEatGold()
                vibrateComboAccent()
            }
            GameEvent.EatCrusher -> {
                audio.playEatCrusher()
                vibrateComboAccent()
            }
            GameEvent.EatPhase -> {
                audio.playEatPhase()
                vibrateComboAccent()
            }
            GameEvent.EatRot -> {
                audio.playEatRot()
                vibrateComboAccent()
            }
            GameEvent.EatMagnet -> {
                audio.playEatMagnet()
                vibrateComboAccent()
            }
            GameEvent.EatFreeze -> {
                audio.playEatFreeze()
                vibrateComboAccent()
            }
            GameEvent.EatShield -> {
                audio.playEatShield()
                vibrateComboAccent()
            }
            GameEvent.EatFrenzy -> {
                audio.playEatFrenzy()
                vibrateComboAccent()
            }
            GameEvent.EatGift -> {
                audio.playGiftChime()
                vibrateComboAccent()
            }
            GameEvent.Firework -> {
                audio.playFirework()
                vibrateMicroTick()
            }
            GameEvent.ShieldSave -> {
                audio.playShieldBreak()
                vibrateImpactHeavy()
            }
            GameEvent.NearMiss -> {
                audio.playNearMiss()
                vibrateMicroTick()
            }
            GameEvent.OrbSmash -> {
                audio.playOrbSmash()
                vibrateImpactHeavy()
            }
            GameEvent.WaveAdvance -> {
                audio.playFeverStart()
                vibrateComboAccent()
            }
            GameEvent.WallBreak -> {
                audio.playWallBreak()
                vibrateImpactHeavy()
            }
            GameEvent.PortalJump -> {
                audio.playPortal()
                vibrateMicroTick()
            }
            GameEvent.DashStart -> {
                audio.playDash()
                vibrateMicroTick()
            }
            GameEvent.FeverStart -> {
                audio.playFeverStart()
                vibrateComboAccent()
            }
            GameEvent.BoomerangFlip -> {
                audio.playBoomerangFlip()
                vibrateComboAccent()
            }
            GameEvent.Ouroboros -> {
                audio.playOuroboros()
                vibrateComboAccent()
            }
            is GameEvent.GameOver -> {
                audio.playHit()
                vibrateImpactHeavy()
                val snap = engine.currentSnapshot
                val prevBest = _uiState.value.progress.bestFor(snap.mode)
                val medals = buildList {
                    if (snap.bestCombo >= 6) add("Снайпер x${snap.bestCombo}")
                    if (snap.wallsSmashed >= 3) add("Крушитель")
                    if (snap.orbsSmashed >= 1) add("Охотник")
                    if (snap.nearMisses >= 2) add("На грани")
                    if (snap.shieldsUsed >= 1) add("Неуязвимый")
                    if (snap.waveNumber >= 3) add("Штурмовик")
                    if (snap.phasePickups >= 2) add("Фантом")
                    if (snap.ouroborosCount >= 1) add("∞ Уроборос")
                }
                val rawSummary = RunSummary(
                    mode = snap.mode,
                    score = snap.score,
                    isNewRecord = snap.score > prevBest,
                    previousBest = prevBest,
                    maxLength = snap.maxLength,
                    applesEaten = snap.applesEaten,
                    wallsSmashed = snap.wallsSmashed,
                    orbsSmashed = snap.orbsSmashed,
                    nearMisses = snap.nearMisses,
                    shieldsUsed = snap.shieldsUsed,
                    bestCombo = snap.bestCombo,
                    phasePickups = snap.phasePickups,
                    rotPickups = snap.rotPickups,
                    ouroborosCount = snap.ouroborosCount,
                    waveReached = snap.waveNumber,
                    durationSec = snap.timeElapsedSec,
                    reason = event.reason,
                    earnedMedals = medals
                )
                val (updatedProgress, newSkins, newTrails) = repository.recordRun(
                    current = _uiState.value.progress,
                    summary = rawSummary,
                    ghostRecording = engine.currentGhostRecording
                )
                val finalSummary = rawSummary.copy(
                    newlyUnlockedSkins = newSkins,
                    newlyUnlockedTrails = newTrails
                )
                _uiState.update {
                    it.copy(
                        phase = ScreenPhase.GAME_OVER,
                        progress = updatedProgress,
                        runSummary = finalSummary,
                        snapshot = snap
                    )
                }
            }
        }
    }

    private fun vibrateMicroTick() {
        val vib = vibrator ?: return
        if (!hapticsEnabled || !vib.hasVibrator()) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vib.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(10L)
            }
        }
    }

    private fun vibrateComboAccent() {
        val vib = vibrator ?: return
        if (!hapticsEnabled || !vib.hasVibrator()) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vib.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(24L)
            }
        }
    }

    private fun vibrateImpactHeavy() {
        val vib = vibrator ?: return
        if (!hapticsEnabled || !vib.hasVibrator()) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(75L, 220))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(75L)
            }
        }
    }

    override fun onCleared() {
        audio.release()
        super.onCleared()
    }
}
