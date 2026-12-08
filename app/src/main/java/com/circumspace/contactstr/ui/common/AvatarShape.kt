package com.circumspace.contactstr.ui.common

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape

/** The shapes offered for contact photos and letter avatars. Persisted by [name]. */
enum class AvatarShape(val label: String) {
    CIRCLE("Circle"),
    SQUARE("Square"),
    COOKIE("Cookie"),
    SCALLOP("Scallop"),
    CLOVER("Clover"),
    SUNNY("Sunny"),
    ARCH("Arch"),
    GEM("Gem"),
    ;

    @Composable
    fun toShape(): Shape = when (this) {
        CIRCLE -> CircleShape
        SQUARE -> MaterialShapes.Square.toShape()
        COOKIE -> MaterialShapes.Cookie4Sided.toShape()
        SCALLOP -> MaterialShapes.Cookie9Sided.toShape()
        CLOVER -> MaterialShapes.Clover4Leaf.toShape()
        SUNNY -> MaterialShapes.Sunny.toShape()
        ARCH -> MaterialShapes.Arch.toShape()
        GEM -> MaterialShapes.Gem.toShape()
    }

    companion object {
        fun fromName(name: String?): AvatarShape = entries.firstOrNull { it.name == name } ?: CIRCLE
    }
}

/** The shape every avatar and contact photo is drawn in, chosen in Settings. */
val LocalAvatarShape = staticCompositionLocalOf<Shape> { CircleShape }
