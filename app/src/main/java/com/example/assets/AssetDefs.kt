package com.example.assets

import androidx.compose.ui.graphics.Color
import com.example.BuildConfig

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
    FOOD_MAGNET("food_magnet"),
    FOOD_FREEZE("food_freeze"),
    FOOD_SHIELD("food_shield"),
    FOOD_FRENZY("food_frenzy"),
    FOOD_GIFT("food_gift"),
    PORTAL_RING_A("portal_ring_a"),
    PORTAL_RING_B("portal_ring_b")
}

sealed interface AssetSource {
    data object Procedural : AssetSource
    data class DrawableResource(val resId: Int) : AssetSource
}

enum class ScalePattern {
    DIAMOND,
    CHEVRON,
    HEX,
    BANDS,
    RUNIC,
    MOLTEN,
    LOTUS,
    OUROBOROS,
    ADMIN_CROWN,
    CANDY_STRIPE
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
    ),
    VOLCANO(
        titleRu = "Пепельная Кузня",
        bleedOuter = Color(0xFF170B08),
        bleedInner = Color(0xFF2B1410),
        tileEven = Color(0xFF2E1E1B),
        tileOdd = Color(0xFF261816),
        tileVein = Color(0xFF6A2E1E),
        borderTop = Color(0xFFA84A28),
        borderSide = Color(0xFF1E0D09),
        wallBase = Color(0xFF3B2E2B),
        wallHighlight = Color(0xFF694F48),
        wallShadow = Color(0xFF191211),
        crackedBase = Color(0xFF9C4727),
        crackedSeam = Color(0xFF2C1009),
        accentMote = Color(0xFFFF8847),
        iceBase = Color(0xFF49828D),
        windColor = Color(0xFFFF9B54)
    ),
    LOTUS_NIGHT(
        titleRu = "Ночной Пруд",
        bleedOuter = Color(0xFF061213),
        bleedInner = Color(0xFF0D2426),
        tileEven = Color(0xFF122C2D),
        tileOdd = Color(0xFF0F2426),
        tileVein = Color(0xFF1F4B4D),
        borderTop = Color(0xFF33706C),
        borderSide = Color(0xFF081718),
        wallBase = Color(0xFF284240),
        wallHighlight = Color(0xFF4C7572),
        wallShadow = Color(0xFF111F1E),
        crackedBase = Color(0xFF687A59),
        crackedSeam = Color(0xFF232C1E),
        accentMote = Color(0xFF7FF5C9),
        iceBase = Color(0xFF4DA5B8),
        windColor = Color(0xFF77E2C5)
    ),
    CITADEL(
        titleRu = "Золотая Цитадель",
        bleedOuter = Color(0xFF17130A),
        bleedInner = Color(0xFF2A2112),
        tileEven = Color(0xFF332919),
        tileOdd = Color(0xFF2B2214),
        tileVein = Color(0xFF5D4B28),
        borderTop = Color(0xFFD0A23E),
        borderSide = Color(0xFF241B0D),
        wallBase = Color(0xFF594930),
        wallHighlight = Color(0xFF9C8352),
        wallShadow = Color(0xFF241D11),
        crackedBase = Color(0xFFB38D46),
        crackedSeam = Color(0xFF4A3714),
        accentMote = Color(0xFFFFE28A),
        iceBase = Color(0xFF5C9CAE),
        windColor = Color(0xFFFFD873)
    ),
    WINTER_EVE(
        titleRu = "Новогодняя Ночь",
        bleedOuter = Color(0xFF07111F),
        bleedInner = Color(0xFF132944),
        tileEven = Color(0xFF183148),
        tileOdd = Color(0xFF13283D),
        tileVein = Color(0xFF2E5475),
        borderTop = Color(0xFFD94444),
        borderSide = Color(0xFF0F2133),
        wallBase = Color(0xFF234D3E),
        wallHighlight = Color(0xFFEBF5FF),
        wallShadow = Color(0xFF0E211C),
        crackedBase = Color(0xFFC43B3B),
        crackedSeam = Color(0xFFFFD864),
        accentMote = Color(0xFFFFF4D6),
        iceBase = Color(0xFF6DD4EE),
        windColor = Color(0xFFAEEFFF)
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
    val pattern: ScalePattern,
    val isDebugOnly: Boolean = false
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
            ),
            SnakeSkin(
                id = "magma_drake",
                titleRu = "Лавовый Дрейк",
                unlockHintRu = "Сыграй в Лавовую Кузню",
                bodyPrimary = Color(0xFF3A2926),
                bodySecondary = Color(0xFFFF7A33),
                bellyColor = Color(0xFF221614),
                outlineColor = Color(0xFF100806),
                eyeIris = Color(0xFFFFD864),
                tongueColor = Color(0xFFFF9F45),
                headHighlight = Color(0xFFFF9966),
                pattern = ScalePattern.MOLTEN
            ),
            SnakeSkin(
                id = "lotus_prism",
                titleRu = "Призма Лотоса",
                unlockHintRu = "Набери 1000 очков или 5 ближних уходов",
                bodyPrimary = Color(0xFF228C82),
                bodySecondary = Color(0xFFF7D68C),
                bellyColor = Color(0xFF155751),
                outlineColor = Color(0xFF082623),
                eyeIris = Color(0xFF9DFCE1),
                tongueColor = Color(0xFFF58B73),
                headHighlight = Color(0xFF7BE8DC),
                pattern = ScalePattern.LOTUS
            ),
            SnakeSkin(
                id = "ouroboros_eternal",
                titleRu = "Вечный Уроборос",
                unlockHintRu = "Замкни круг за хвост (или 5 тапов по названию)",
                bodyPrimary = Color(0xFFC59635),
                bodySecondary = Color(0xFF1F4E3F),
                bellyColor = Color(0xFF7D5915),
                outlineColor = Color(0xFF1A1408),
                eyeIris = Color(0xFF7FF5C9),
                tongueColor = Color(0xFFFFD873),
                headHighlight = Color(0xFFFFECA6),
                pattern = ScalePattern.OUROBOROS
            ),
            SnakeSkin(
                id = "admin_debug_architect",
                titleRu = "Архитектор DEBUG",
                unlockHintRu = "Эксклюзив для debug-сборки",
                bodyPrimary = Color(0xFF1D2228),
                bodySecondary = Color(0xFFF2C14E),
                bellyColor = Color(0xFF3E181E),
                outlineColor = Color(0xFFD93848),
                eyeIris = Color(0xFFFFD864),
                tongueColor = Color(0xFFFF4F5E),
                headHighlight = Color(0xFFF4F0E4),
                pattern = ScalePattern.ADMIN_CROWN,
                isDebugOnly = true
            ),
            SnakeSkin(
                id = "santa_serpent",
                titleRu = "Дед Мороз",
                unlockHintRu = "Новогодний подарок!",
                bodyPrimary = Color(0xFFD9363E),
                bodySecondary = Color(0xFFFFF8EE),
                bellyColor = Color(0xFFA31D24),
                outlineColor = Color(0xFF470B0E),
                eyeIris = Color(0xFF8BE8FF),
                tongueColor = Color(0xFFFFD864),
                headHighlight = Color(0xFFFF8F94),
                pattern = ScalePattern.CANDY_STRIPE
            ),
            SnakeSkin(
                id = "snow_frost",
                titleRu = "Снегурочка",
                unlockHintRu = "Новогодний подарок!",
                bodyPrimary = Color(0xFF4BAEE3),
                bodySecondary = Color(0xFFF2FAFF),
                bellyColor = Color(0xFF266F9E),
                outlineColor = Color(0xFF0B2C45),
                eyeIris = Color(0xFFFFE27A),
                tongueColor = Color(0xFFFF85A1),
                headHighlight = Color(0xFFD6F4FF),
                pattern = ScalePattern.HEX
            )
        )

        fun availableSkins(): List<SnakeSkin> = ALL.filter { !it.isDebugOnly || BuildConfig.DEBUG }

        fun byId(id: String): SnakeSkin {
            val found = ALL.firstOrNull { it.id == id }
            if (found != null && (!found.isDebugOnly || BuildConfig.DEBUG)) {
                return found
            }
            return ALL.first()
        }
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
            ),
            TrailStyle(
                id = "plasma_gold",
                titleRu = "Звёздная пыль",
                unlockHintRu = "Выполни 5 ближних уходов",
                primaryColor = Color(0xFFFFE28A),
                secondaryColor = Color(0xFF8CEEF0),
                shapeKind = TrailShape.STAR
            ),
            TrailStyle(
                id = "ember_wave",
                titleRu = "Угольный поток",
                unlockHintRu = "Спасись щитом 1 раз",
                primaryColor = Color(0xFFFF5E36),
                secondaryColor = Color(0xFFFFC857),
                shapeKind = TrailShape.DIAMOND
            ),
            TrailStyle(
                id = "snowflakes",
                titleRu = "Снежинки и конфетти",
                unlockHintRu = "Новогодний подарок!",
                primaryColor = Color(0xFFF0FAFF),
                secondaryColor = Color(0xFFFF4D5A),
                shapeKind = TrailShape.STAR
            )
        )

        fun byId(id: String): TrailStyle = ALL.firstOrNull { it.id == id } ?: ALL.first()
    }
}

enum class TrailShape {
    DROP,
    DIAMOND,
    SHARD,
    LEAF,
    STAR
}
