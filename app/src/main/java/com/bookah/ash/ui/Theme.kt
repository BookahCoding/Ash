package com.bookah.ash.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.bookah.ash.R

object Ash {
    val paper = Color(0xFFF3F1EC)
    val card = Color(0xFFFAF8F4)
    val ink = Color(0xFF1C1B19)
    val muted = Color(0xFF5C574F)
    val faint = Color(0xFF8A847A)
    val line = Color(0xFFE3DDD3)
    val mist = Color(0xFFD9D3C8)
    val accent = Color(0xFF243140)
    val accentFg = Color(0xFFF6F3EE)
    val accentPress = Color(0xFF1B2834)
}

@OptIn(ExperimentalTextApi::class)
val Outfit = FontFamily(
    Font(
        R.font.outfit,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        R.font.outfit,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
)

val DmMono = FontFamily(
    Font(R.font.dm_mono_regular, FontWeight.Normal),
    Font(R.font.dm_mono_medium, FontWeight.Medium),
)

/** Big tabular numbers ("figure" in the web CSS). */
fun figure(size: Int) = TextStyle(
    fontFamily = DmMono,
    fontWeight = FontWeight.Medium,
    fontSize = size.sp,
    lineHeight = size.sp,
    letterSpacing = (-0.04).em,
    fontFeatureSettings = "tnum",
    color = Ash.ink,
)

val textSm = TextStyle(fontFamily = Outfit, fontSize = 14.sp, lineHeight = 20.sp, color = Ash.ink)
val textBase = TextStyle(fontFamily = Outfit, fontSize = 16.sp, lineHeight = 24.sp, color = Ash.ink)
val textLg = TextStyle(fontFamily = Outfit, fontSize = 18.sp, lineHeight = 28.sp, color = Ash.ink)

@Composable
fun AshTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Ash.accent,
            onPrimary = Ash.accentFg,
            background = Ash.paper,
            onBackground = Ash.ink,
            surface = Ash.card,
            onSurface = Ash.ink,
            surfaceContainerHigh = Ash.card,
            surfaceContainer = Ash.card,
            onSurfaceVariant = Ash.muted,
            outline = Ash.line,
            outlineVariant = Ash.line,
            error = Ash.ink,
        ),
        content = content,
    )
}
