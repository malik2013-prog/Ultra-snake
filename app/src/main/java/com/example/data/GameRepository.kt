package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.BuildConfig
import com.example.assets.SnakeSkin
import com.example.assets.TrailStyle
import com.example.engine.Direction
import com.example.engine.GameMode
import com.example.engine.GhostFrame
import com.example.engine.RunSummary
import com.example.viewport.FitMode
import org.json.JSONArray
import org.json.JSONObject

data class PlayerSettings(
    val sfxMuted: Boolean = false,
    val ambientMuted: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val showGhost: Boolean = true,
    val festiveMode: Boolean = true,
    val swipeThresholdDp: Float = 26f,
    val fitMode: FitMode = FitMode.SAFE_PLAYFIELD,
    val selectedSkinId: String = SnakeSkin.ALL.first().id,
    val selectedTrailId: String = TrailStyle.ALL.first().id,
    val selectedMode: GameMode = GameMode.NEW_YEAR
)

data class PlayerProgress(
    val bestScores: Map<GameMode, Int> = GameMode.entries.associateWith { 0 },
    val totalApples: Int = 0,
    val totalWallsSmashed: Int = 0,
    val totalOrbsSmashed: Int = 0,
    val totalNearMisses: Int = 0,
    val totalShieldsUsed: Int = 0,
    val totalPhasePickups: Int = 0,
    val bestComboOverall: Int = 0,
    val playedBoomerang: Boolean = false,
    val playedForge: Boolean = false,
    val foundOuroboros: Boolean = false,
    val unlockedSkinIds: Set<String> = setOf("jade_royal", "santa_serpent", "snow_frost"),
    val unlockedTrailIds: Set<String> = setOf("dew", "snowflakes")
) {
    fun bestFor(mode: GameMode): Int = bestScores[mode] ?: 0
}

class GameRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("supersnake_prefs_v1", Context.MODE_PRIVATE)

    fun loadSettings(): PlayerSettings {
        val fitModeName = prefs.getString(KEY_FIT_MODE, FitMode.SAFE_PLAYFIELD.name)
        val fitMode = FitMode.entries.firstOrNull { it.name == fitModeName } ?: FitMode.SAFE_PLAYFIELD
        val modeId = prefs.getString(KEY_MODE, GameMode.NEW_YEAR.id) ?: GameMode.NEW_YEAR.id
        return PlayerSettings(
            sfxMuted = prefs.getBoolean(KEY_SFX_MUTED, false),
            ambientMuted = prefs.getBoolean(KEY_AMBIENT_MUTED, false),
            hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, true),
            showGhost = prefs.getBoolean(KEY_SHOW_GHOST, true),
            festiveMode = prefs.getBoolean(KEY_FESTIVE_MODE, true),
            swipeThresholdDp = prefs.getFloat(KEY_SWIPE_DP, 26f).coerceIn(14f, 48f),
            fitMode = fitMode,
            selectedSkinId = prefs.getString(KEY_SKIN, "jade_royal")
                ?.takeIf { SnakeSkin.byId(it).id == it } ?: "jade_royal",
            selectedTrailId = prefs.getString(KEY_TRAIL, "dew") ?: "dew",
            selectedMode = GameMode.byId(modeId)
        )
    }

    fun saveSettings(settings: PlayerSettings) {
        prefs.edit()
            .putBoolean(KEY_SFX_MUTED, settings.sfxMuted)
            .putBoolean(KEY_AMBIENT_MUTED, settings.ambientMuted)
            .putBoolean(KEY_HAPTICS, settings.hapticsEnabled)
            .putBoolean(KEY_SHOW_GHOST, settings.showGhost)
            .putBoolean(KEY_FESTIVE_MODE, settings.festiveMode)
            .putFloat(KEY_SWIPE_DP, settings.swipeThresholdDp)
            .putString(KEY_FIT_MODE, settings.fitMode.name)
            .putString(KEY_SKIN, settings.selectedSkinId)
            .putString(KEY_TRAIL, settings.selectedTrailId)
            .putString(KEY_MODE, settings.selectedMode.id)
            .apply()
    }

    fun loadProgress(): PlayerProgress {
        val bests = GameMode.entries.associateWith { mode ->
            prefs.getInt("best_${mode.id}", 0)
        }
        val unlockedSkins = prefs.getStringSet(KEY_UNLOCKED_SKINS, setOf("jade_royal", "santa_serpent", "snow_frost"))
            ?.toMutableSet()?.apply {
                add("jade_royal")
                add("santa_serpent")
                add("snow_frost")
                if (BuildConfig.DEBUG) add("admin_debug_architect") else remove("admin_debug_architect")
            } ?: buildSet {
                add("jade_royal")
                add("santa_serpent")
                add("snow_frost")
                if (BuildConfig.DEBUG) add("admin_debug_architect")
            }
        val unlockedTrails = prefs.getStringSet(KEY_UNLOCKED_TRAILS, setOf("dew", "snowflakes"))
            ?.toMutableSet()?.apply {
                add("dew")
                add("snowflakes")
            } ?: setOf("dew", "snowflakes")

        return PlayerProgress(
            bestScores = bests,
            totalApples = prefs.getInt(KEY_TOTAL_APPLES, 0),
            totalWallsSmashed = prefs.getInt(KEY_TOTAL_WALLS, 0),
            totalOrbsSmashed = prefs.getInt(KEY_TOTAL_ORBS, 0),
            totalNearMisses = prefs.getInt(KEY_TOTAL_NEAR_MISS, 0),
            totalShieldsUsed = prefs.getInt(KEY_TOTAL_SHIELDS, 0),
            totalPhasePickups = prefs.getInt(KEY_TOTAL_PHASE, 0),
            bestComboOverall = prefs.getInt(KEY_BEST_COMBO, 0),
            playedBoomerang = prefs.getBoolean(KEY_PLAYED_BOOM, false),
            playedForge = prefs.getBoolean(KEY_PLAYED_FORGE, false),
            foundOuroboros = prefs.getBoolean(KEY_FOUND_OUROBOROS, false),
            unlockedSkinIds = unlockedSkins,
            unlockedTrailIds = unlockedTrails
        )
    }

    fun recordRun(
        current: PlayerProgress,
        summary: RunSummary,
        ghostRecording: List<GhostFrame>
    ): Triple<PlayerProgress, List<String>, List<String>> {
        val prevBest = current.bestFor(summary.mode)
        val isNewBest = summary.score > prevBest
        val newBests = current.bestScores.toMutableMap().apply {
            if (isNewBest) put(summary.mode, summary.score)
        }
        val newTotalApples = current.totalApples + summary.applesEaten
        val newTotalWalls = current.totalWallsSmashed + summary.wallsSmashed
        val newTotalOrbs = current.totalOrbsSmashed + summary.orbsSmashed
        val newTotalNearMisses = current.totalNearMisses + summary.nearMisses
        val newTotalShields = current.totalShieldsUsed + summary.shieldsUsed
        val newTotalPhase = current.totalPhasePickups + summary.phasePickups
        val newBestCombo = maxOf(current.bestComboOverall, summary.bestCombo)
        val newPlayedBoom = current.playedBoomerang || summary.mode == GameMode.BOOMERANG
        val newPlayedForge = current.playedForge || summary.mode == GameMode.FORGE
        val newFoundOuroboros = current.foundOuroboros || summary.ouroborosCount > 0
        val peakScore = maxOf(newBests.values.maxOrNull() ?: 0, summary.score)

        val newSkins = current.unlockedSkinIds.toMutableSet()
        val newlyUnlockedSkinTitles = mutableListOf<String>()
        fun tryUnlockSkin(id: String, condition: Boolean) {
            if (condition && newSkins.add(id)) {
                newlyUnlockedSkinTitles.add(SnakeSkin.byId(id).titleRu)
            }
        }
        tryUnlockSkin("terracotta_viper", peakScore >= 250)
        tryUnlockSkin("frost_basilisk", newBestCombo >= 5)
        tryUnlockSkin("amber_cobra", newTotalWalls >= 5)
        tryUnlockSkin("obsidian_oracle", peakScore >= 700)
        tryUnlockSkin("moss_spirit", newPlayedBoom)
        tryUnlockSkin("magma_drake", newPlayedForge)
        tryUnlockSkin("lotus_prism", peakScore >= 1000 || newTotalNearMisses >= 5)
        tryUnlockSkin("ouroboros_eternal", newFoundOuroboros)

        val newTrails = current.unlockedTrailIds.toMutableSet()
        val newlyUnlockedTrailTitles = mutableListOf<String>()
        fun tryUnlockTrail(id: String, condition: Boolean) {
            if (condition && newTrails.add(id)) {
                newlyUnlockedTrailTitles.add(TrailStyle.byId(id).titleRu)
            }
        }
        tryUnlockTrail("ember", peakScore >= 200)
        tryUnlockTrail("frost", newTotalPhase >= 3)
        tryUnlockTrail("gold_leaf", peakScore >= 500)
        tryUnlockTrail("petals", newTotalApples >= 30)
        tryUnlockTrail("plasma_gold", newTotalNearMisses >= 5)
        tryUnlockTrail("ember_wave", newTotalShields >= 1)

        prefs.edit()
            .putInt("best_${summary.mode.id}", newBests[summary.mode] ?: 0)
            .putInt(KEY_TOTAL_APPLES, newTotalApples)
            .putInt(KEY_TOTAL_WALLS, newTotalWalls)
            .putInt(KEY_TOTAL_ORBS, newTotalOrbs)
            .putInt(KEY_TOTAL_NEAR_MISS, newTotalNearMisses)
            .putInt(KEY_TOTAL_SHIELDS, newTotalShields)
            .putInt(KEY_TOTAL_PHASE, newTotalPhase)
            .putInt(KEY_BEST_COMBO, newBestCombo)
            .putBoolean(KEY_PLAYED_BOOM, newPlayedBoom)
            .putBoolean(KEY_PLAYED_FORGE, newPlayedForge)
            .putBoolean(KEY_FOUND_OUROBOROS, newFoundOuroboros)
            .putStringSet(KEY_UNLOCKED_SKINS, newSkins)
            .putStringSet(KEY_UNLOCKED_TRAILS, newTrails)
            .apply()

        if (isNewBest && ghostRecording.isNotEmpty()) {
            saveGhost(summary.mode, ghostRecording)
        }

        val updated = PlayerProgress(
            bestScores = newBests,
            totalApples = newTotalApples,
            totalWallsSmashed = newTotalWalls,
            totalOrbsSmashed = newTotalOrbs,
            totalNearMisses = newTotalNearMisses,
            totalShieldsUsed = newTotalShields,
            totalPhasePickups = newTotalPhase,
            bestComboOverall = newBestCombo,
            playedBoomerang = newPlayedBoom,
            playedForge = newPlayedForge,
            foundOuroboros = newFoundOuroboros,
            unlockedSkinIds = newSkins,
            unlockedTrailIds = newTrails
        )
        return Triple(updated, newlyUnlockedSkinTitles, newlyUnlockedTrailTitles)
    }

    /** Immediately unlocks the secret Ouroboros skin from the title-screen easter egg. */
    fun unlockOuroborosEasterEgg(current: PlayerProgress): Pair<PlayerProgress, Boolean> {
        val newSkins = current.unlockedSkinIds.toMutableSet()
        val newlyUnlocked = newSkins.add("ouroboros_eternal")
        val updated = current.copy(
            foundOuroboros = true,
            unlockedSkinIds = newSkins
        )
        prefs.edit()
            .putBoolean(KEY_FOUND_OUROBOROS, true)
            .putStringSet(KEY_UNLOCKED_SKINS, newSkins)
            .apply()
        return updated to newlyUnlocked
    }

    fun loadGhost(mode: GameMode): List<GhostFrame> {
        val raw = prefs.getString("ghost_${mode.id}", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                GhostFrame(
                    tick = obj.getInt("t"),
                    x = obj.getInt("x"),
                    y = obj.getInt("y"),
                    dir = Direction.entries.getOrElse(obj.getInt("d")) { Direction.RIGHT }
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun saveGhost(mode: GameMode, frames: List<GhostFrame>) {
        val capped = if (frames.size > 1200) frames.take(1200) else frames
        val arr = JSONArray()
        capped.forEach { f ->
            arr.put(
                JSONObject().apply {
                    put("t", f.tick); put("x", f.x); put("y", f.y); put("d", f.dir.ordinal)
                }
            )
        }
        prefs.edit().putString("ghost_${mode.id}", arr.toString()).apply()
    }

    companion object {
        private const val KEY_SFX_MUTED = "sfx_muted"
        private const val KEY_AMBIENT_MUTED = "ambient_muted"
        private const val KEY_HAPTICS = "haptics"
        private const val KEY_SHOW_GHOST = "show_ghost"
        private const val KEY_FESTIVE_MODE = "festive_mode"
        private const val KEY_SWIPE_DP = "swipe_dp"
        private const val KEY_FIT_MODE = "fit_mode"
        private const val KEY_SKIN = "skin_id"
        private const val KEY_TRAIL = "trail_id"
        private const val KEY_MODE = "mode_id"
        private const val KEY_UNLOCKED_SKINS = "unlocked_skins"
        private const val KEY_UNLOCKED_TRAILS = "unlocked_trails"
        private const val KEY_TOTAL_APPLES = "total_apples"
        private const val KEY_TOTAL_WALLS = "total_walls"
        private const val KEY_TOTAL_ORBS = "total_orbs"
        private const val KEY_TOTAL_NEAR_MISS = "total_near_miss"
        private const val KEY_TOTAL_SHIELDS = "total_shields"
        private const val KEY_TOTAL_PHASE = "total_phase"
        private const val KEY_BEST_COMBO = "best_combo"
        private const val KEY_PLAYED_BOOM = "played_boom"
        private const val KEY_PLAYED_FORGE = "played_forge"
        private const val KEY_FOUND_OUROBOROS = "found_ouroboros"
    }
}
