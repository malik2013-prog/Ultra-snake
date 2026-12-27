package com.example.assets

import androidx.compose.ui.graphics.Color

enum class AssetKey(val suggestedDrawableName: String) {
    TILE_EVEN("tile_even"),
    TILE_ODD("tile_odd"),
    WALL_SOLID("wall_solid"),
    WALL_CRACKED("wall_cracked"),
    ICE_TILE("ice_tile"),
    FOOD_APPLE("food_apple"),
    FOOD_GOLD("food_gold"),
    FOOD_CRUSHER("food_crusher"),
    FOOD_PHASE("food_phase"),
    FOOD_ROT("food_rot"),
    PORTAL_RING_A("portal_ring_a"),
    PORTAL_RING_B("portal_ring_b")
}

/**
 * Source descriptor allowing seamless drop-in replacement of procedural art
 * with PNG / WebP / VectorDrawable files placed in res/drawable/.
 */
sealed interface AssetSource {
    data object Procedural : AssetSource
    data class DrawableResource(val resId: Int) : AssetSource
}

enum class ScalePattern {
    DIAMOND,
    CHEVRON,
    HEX,
    BANDS,
    RUNIC
}

enum class BiomeId(
    val titleRu: String,
    val bleedOuter: Color,
    val bleedInner: Color,
    val tileEven: Color,
    val tileOdd: Color,
    val tileVein: Color,
    val borderTop: Color,
    val borderSide: Color,
    val wallBase: Color,
    val wallHighlight: Color,
    val wallShadow: Color,
    val crackedBase: Color,
    val crackedSeam: Color,
    val accentMote: Color,
    val iceBase: Color,
    val windColor: Color
) {
    GARDEN(
        titleRu = "Древний Сад",
        bleedOuter = Color(0xFF0A1710),
        bleedInner = Color(0xFF142B1E),
        tileEven = Color(0xFF1A3626),
        tileOdd = Color(0xFF162F21),
        tileVein = Color(0xFF285038),
        borderTop = Color(0xFF3E634B),
        borderSide = Color(0xFF102218),
        wallBase = Color(0xFF3E4C43),
        wallHighlight = Color(0xFF667A6B),
        wallShadow = Color(0xFF1D2620),
        crackedBase = Color(0xFF8C6B4B),
        crackedSeam = Color(0xFF3D2818),
        accentMote = Color(0xFFD9C972),
        iceBase = Color(0xFF3D8A9C),
        windColor = Color(0xFF8CE2AF)
    ),
    CANYON(
        titleRu = "Янтарный Каньон",
        bleedOuter = Color(0xFF1A100A),
        bleedInner = Color(0xFF2F1C12),
        tileEven = Color(0xFF3A2518),
        tileOdd = Color(0xFF311E13),
        tileVein = Color(0xFF563623),
        borderTop = Color(0xFF8D5D38),
        borderSide = Color(0xFF22130B),
        wallBase = Color(0xFF5D4032),
        wallHighlight = Color(0xFF8F654F),
        wallShadow = Color(0xFF291810),
        crackedBase = Color(0xFFB57B45),
        crackedSeam = Color(0xFF4B2B14),
        accentMote = Color(0xFFF3BF5F),
        iceBase = Color(0xFF58919E),
        windColor = Color(0xFFF4C07A)
    ),
    GLACIER(
        titleRu = "Ледяной Храм",
        bleedOuter = Color(0xFF0A1419),
        bleedInner = Color(0xFF122630),
        tileEven = Color(0xFF17313D),
        tileOdd = Color(0xFF132933),
        tileVein = Color(0xFF2A5466),
        borderTop = Color(0xFF4D8196),
        borderSide = Color(0xFF0E1D24),
        wallBase = Color(0xFF334B57),
        wallHighlight = Color(0xFF6A94A6),
        wallShadow = Color(0xFF18262E),
        crackedBase = Color(0xFF5C8B9E),
        crackedSeam = Color(0xFF1F3C47),
        accentMote = Color(0xFFA0E9F5),
        iceBase = Color(0xFF56C1D6),
        windColor = Color(0xFF8FE6F5)
    )
}

data class SnakeSkin(
    val id: String,
    val titleRu: String,
    val unlockHintRu: String,
    val bodyPrimary: Color,
    val bodySecondary: Color,
    val bellyColor: Color,
    val outlineColor: Color,
    val eyeIris: Color,
    val tongueColor: Color,
    val headHighlight: Color,
    val pattern: ScalePattern
) {
    companion object {
        val ALL = listOf(
            SnakeSkin(
                id = "jade_royal",
                titleRu = "Изумрудный Царь",
                unlockHintRu = "Доступно сразу",
                bodyPrimary = Color(0xFF2FB373),
                bodySecondary = Color(0xFFEAB338),
                bellyColor = Color(0xFF1E7B4F),
                outlineColor = Color(0xFF0E3823),
                eyeIris = Color(0xFFFFCA4D),
                tongueColor = Color(0xFFE84F5B),
                headHighlight = Color(0xFF79EDB3),
                pattern = ScalePattern.DIAMOND
            ),
            SnakeSkin(
                id = "terracotta_viper",
                titleRu = "Терракотовая Гадюка",
                unlockHintRu = "Набери 250 очков",
                bodyPrimary = Color(0xFFD96443),
                bodySecondary = Color(0xFFF3CFA0),
                bellyColor = Color(0xFF943922),
                outlineColor = Color(0xFF3B130B),
                eyeIris = Color(0xFFFFE082),
                tongueColor = Color(0xFF56C8DE),
                headHighlight = Color(0xFFFFA589),
                pattern = ScalePattern.CHEVRON
            ),
            SnakeSkin(
                id = "frost_basilisk",
                titleRu = "Ледяной Василиск",
                unlockHintRu = "Сделай комбо x5",
                bodyPrimary = Color(0xFF4BBAD1),
                bodySecondary = Color(0xFFDDF6FA),
                bellyColor = Color(0xFF227082),
                outlineColor = Color(0xFF0B2C35),
                eyeIris = Color(0xFFFFB74D),
                tongueColor = Color(0xFFE76045),
                headHighlight = Color(0xFFAEF1FF),
                pattern = ScalePattern.HEX
            ),
            SnakeSkin(
                id = "amber_cobra",
                titleRu = "Янтарная Кобра",
                unlockHintRu = "Разбей 5 хрупких стен",
                bodyPrimary = Color(0xFFE5A42B),
                bodySecondary = Color(0xFF3E2914),
                bellyColor = Color(0xFFB37412),
                outlineColor = Color(0xFF2B1A08),
                eyeIris = Color(0xFFE76045),
                tongueColor = Color(0xFFD94A5A),
                headHighlight = Color(0xFFFFDE82),
                pattern = ScalePattern.BANDS
            ),
            SnakeSkin(
                id = "obsidian_oracle",
                titleRu = "Обсидиановый Оракул",
                unlockHintRu = "Набери 700 очков",
                bodyPrimary = Color(0xFF38464E),
                bodySecondary = Color(0xFFF2C14E),
                bellyColor = Color(0xFF1F282E),
                outlineColor = Color(0xFF0B1014),
                eyeIris = Color(0xFF6CE3A7),
                tongueColor = Color(0xFFF2C14E),
                headHighlight = Color(0xFF88A4B3),
                pattern = ScalePattern.RUNIC
            ),
            SnakeSkin(
                id = "moss_spirit",
                titleRu = "Хранитель Рощи",
                unlockHintRu = "Сыграй в Бумеранг",
                bodyPrimary = Color(0xFF6FA64E),
                bodySecondary = Color(0xFFE8D8A0),
                bellyColor = Color(0xFF426B2C),
                outlineColor = Color(0xFF1A2B12),
                eyeIris = Color(0xFFFFE169),
                tongueColor = Color(0xFFE5684C),
                headHighlight = Color(0xFFBAE39A),
                pattern = ScalePattern.DIAMOND
            )
        )

        fun byId(id: String): SnakeSkin = ALL.firstOrNull { it.id == id } ?: ALL.first()
    }
}

data class TrailStyle(
    val id: String,
    val titleRu: String,
    val unlockHintRu: String,
    val primaryColor: Color,
    val secondaryColor: Color,
    val shapeKind: TrailShape
) {
    companion object {
        val ALL = listOf(
            TrailStyle(
                id = "dew",
                titleRu = "Капли росы",
                unlockHintRu = "Доступно сразу",
                primaryColor = Color(0xFF6CE3A7),
                secondaryColor = Color(0xFFD9F7E8),
                shapeKind = TrailShape.DROP
            ),
            TrailStyle(
                id = "ember",
                titleRu = "Искры углей",
                unlockHintRu = "Набери 200 очков",
                primaryColor = Color(0xFFEB7D34),
                secondaryColor = Color(0xFFFFD873),
                shapeKind = TrailShape.DIAMOND
            ),
            TrailStyle(
                id = "frost",
                titleRu = "Иней",
                unlockHintRu = "Возьми Фазу 3 раза",
                primaryColor = Color(0xFF6BD8EC),
                secondaryColor = Color(0xFFE3FAFF),
                shapeKind = TrailShape.SHARD
            ),
            TrailStyle(
                id = "gold_leaf",
                titleRu = "Сусальный лист",
                unlockHintRu = "Набери 500 очков",
                primaryColor = Color(0xFFECB43D),
                secondaryColor = Color(0xFFFFE999),
                shapeKind = TrailShape.LEAF
            ),
            TrailStyle(
                id = "petals",
                titleRu = "Лепестки кораллов",
                unlockHintRu = "Съешь 30 плодов",
                primaryColor = Color(0xFFE7725F),
                secondaryColor = Color(0xFFFFC7BC),
                shapeKind = TrailShape.LEAF
            )
        )

        fun byId(id: String): TrailStyle = ALL.firstOrNull { it.id == id } ?: ALL.first()
    }
}

enum class TrailShape {
    DROP,
    DIAMOND,
    SHARD,
    LEAF
}
