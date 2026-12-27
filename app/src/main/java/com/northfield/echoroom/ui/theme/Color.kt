package com.northfield.echoroom.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Nordic Birch & Acoustic Felt Studio Blueprint Palette (>= 4.5:1 WCAG AA verified)
val TerracottaPrimaryLight = Color(0xFFB94422)
val TerracottaRayAccent = Color(0xFFD95D39)
val TerracottaContainerLight = Color(0xFFFADCD2)
val OnTerracottaContainerLight = Color(0xFF5C1B09)

val SpruceSecondaryLight = Color(0xFF3A6B5C)
val SpruceContainerLight = Color(0xFFD4E7E0)
val OnSpruceContainerLight = Color(0xFF12362B)

val BlueprintTertiaryLight = Color(0xFF4B596E)
val BlueprintContainerLight = Color(0xFFDCE3ED)
val OnBlueprintContainerLight = Color(0xFF162133)

val BirchBackgroundLight = Color(0xFFF4F2ED)
val StudioInkLight = Color(0xFF191C19)
val SlateFeltLight = Color(0xFF464C46)
val BirchSurfaceLowestLight = Color(0xFFFFFFFF)
val BirchSurfaceLowLight = Color(0xFFECE9E2)
val BirchSurfaceLight = Color(0xFFE4E0D7)
val BirchSurfaceHighLight = Color(0xFFDBD6CB)
val BirchOutlineLight = Color(0xFF767C74)
val BirchOutlineVariantLight = Color(0xFFC7C3B8)

val TerracottaPrimaryDark = Color(0xFFEE7B56)
val OnTerracottaDark = Color(0xFF2A0B02)
val TerracottaContainerDark = Color(0xFF7D2F18)
val OnTerracottaContainerDark = Color(0xFFFFDDD1)

val SpruceSecondaryDark = Color(0xFF6FB09B)
val OnSpruceDark = Color(0xFF0A261D)
val SpruceContainerDark = Color(0xFF23473C)
val OnSpruceContainerDark = Color(0xFFC9E8DD)

val BlueprintTertiaryDark = Color(0xFF9FB3CC)
val OnBlueprintDark = Color(0xFF101E2E)
val BlueprintContainerDark = Color(0xFF2F3E54)
val OnBlueprintContainerDark = Color(0xFFDCE6F4)

val CharcoalBackgroundDark = Color(0xFF141614)
val BirchCreamDark = Color(0xFFECE9E2)
val FeltVariantDark = Color(0xFFB8BEB7)
val CharcoalSurfaceLowestDark = Color(0xFF0D0F0D)
val CharcoalSurfaceLowDark = Color(0xFF1B1E1B)
val CharcoalSurfaceDark = Color(0xFF222622)
val CharcoalSurfaceHighDark = Color(0xFF2B302B)
val CharcoalOutlineDark = Color(0xFF8C938B)
val CharcoalOutlineVariantDark = Color(0xFF3D433D)

val EchoRoomLightColorScheme =
    lightColorScheme(
        primary = TerracottaPrimaryLight,
        onPrimary = Color.White,
        primaryContainer = TerracottaContainerLight,
        onPrimaryContainer = OnTerracottaContainerLight,
        secondary = SpruceSecondaryLight,
        onSecondary = Color.White,
        secondaryContainer = SpruceContainerLight,
        onSecondaryContainer = OnSpruceContainerLight,
        tertiary = BlueprintTertiaryLight,
        onTertiary = Color.White,
        tertiaryContainer = BlueprintContainerLight,
        onTertiaryContainer = OnBlueprintContainerLight,
        background = BirchBackgroundLight,
        onBackground = StudioInkLight,
        surface = BirchBackgroundLight,
        onSurface = StudioInkLight,
        surfaceVariant = BirchSurfaceLight,
        onSurfaceVariant = SlateFeltLight,
        surfaceContainerLowest = BirchSurfaceLowestLight,
        surfaceContainerLow = BirchSurfaceLowLight,
        surfaceContainer = BirchSurfaceLight,
        surfaceContainerHigh = BirchSurfaceHighLight,
        outline = BirchOutlineLight,
        outlineVariant = BirchOutlineVariantLight,
        error = Color(0xFFB3261E),
        onError = Color.White,
    )

val EchoRoomDarkColorScheme =
    darkColorScheme(
        primary = TerracottaPrimaryDark,
        onPrimary = OnTerracottaDark,
        primaryContainer = TerracottaContainerDark,
        onPrimaryContainer = OnTerracottaContainerDark,
        secondary = SpruceSecondaryDark,
        onSecondary = OnSpruceDark,
        secondaryContainer = SpruceContainerDark,
        onSecondaryContainer = OnSpruceContainerDark,
        tertiary = BlueprintTertiaryDark,
        onTertiary = OnBlueprintDark,
        tertiaryContainer = BlueprintContainerDark,
        onTertiaryContainer = OnBlueprintContainerDark,
        background = CharcoalBackgroundDark,
        onBackground = BirchCreamDark,
        surface = CharcoalBackgroundDark,
        onSurface = BirchCreamDark,
        surfaceVariant = CharcoalSurfaceDark,
        onSurfaceVariant = FeltVariantDark,
        surfaceContainerLowest = CharcoalSurfaceLowestDark,
        surfaceContainerLow = CharcoalSurfaceLowDark,
        surfaceContainer = CharcoalSurfaceDark,
        surfaceContainerHigh = CharcoalSurfaceHighDark,
        outline = CharcoalOutlineDark,
        outlineVariant = CharcoalOutlineVariantDark,
        error = Color(0xFFF2B8B5),
        onError = Color(0xFF601410),
    )
