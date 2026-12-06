package com.supershade.ui.shade.oneui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.supershade.plus.BlurSupport

// ====================================================================================
// One UI 8.5 design system: the shade's glass, built to sit on top of the window blur
// (ShadeWindowManager blurs whatever is behind the shade; nothing here paints a flat slab).
// ====================================================================================

/** The colours of the One UI 8.5 quick panel and notification panel, for the current light / dark. */
@Immutable
class OneUiTokens(
    val dark: Boolean,
    /** Text and icons on the panel. */
    val ink: Color,
    val inkDim: Color,
    /** Wide tiles, media bar, pills. */
    val pill: Color,
    /** The rounded container behind the grid of small tiles. */
    val container: Color,
    /** A small round tile when it is off / on, and the icon on each. */
    val circleOff: Color,
    val circleOn: Color,
    val iconOn: Color,
    val iconOff: Color,
    /** Brightness and volume sliders (light in both modes, as in One UI 8.5). */
    val sliderTrack: Color,
    val sliderFill: Color,
    val sliderIcon: Color,
    /** The specular rim every glass surface catches, top to bottom. */
    val rimTop: Color,
    val rimBottom: Color,
    /** A soft light wash on the top edge of a glass surface. */
    val sheen: Color,
)

private val DarkTokens = OneUiTokens(
    dark = true,
    ink = Color.White,
    inkDim = Color.White.copy(alpha = 0.72f),
    pill = Color(0xFF16131F).copy(alpha = 0.36f),
    container = Color(0xFF100E19).copy(alpha = 0.30f),
    circleOff = Color.Black.copy(alpha = 0.30f),
    circleOn = Color.White.copy(alpha = 0.96f),
    iconOn = Color(0xFF1B1B22),
    iconOff = Color.White.copy(alpha = 0.88f),
    sliderTrack = Color.White.copy(alpha = 0.42f),
    sliderFill = Color.White.copy(alpha = 0.97f),
    sliderIcon = Color(0xFF26262E),
    rimTop = Color.White.copy(alpha = 0.34f),
    rimBottom = Color.White.copy(alpha = 0.05f),
    sheen = Color.White.copy(alpha = 0.09f),
)

private val LightTokens = OneUiTokens(
    dark = false,
    ink = Color(0xFF16181D),
    inkDim = Color(0xFF16181D).copy(alpha = 0.66f),
    pill = Color.White.copy(alpha = 0.46f),
    container = Color.White.copy(alpha = 0.34f),
    circleOff = Color.White.copy(alpha = 0.58f),
    circleOn = Color(0xFF1B1D23).copy(alpha = 0.92f),
    iconOn = Color.White,
    iconOff = Color(0xFF1B1D23).copy(alpha = 0.82f),
    sliderTrack = Color.Black.copy(alpha = 0.10f),
    sliderFill = Color.White,
    sliderIcon = Color(0xFF26262E),
    rimTop = Color.White.copy(alpha = 0.85f),
    rimBottom = Color.White.copy(alpha = 0.20f),
    sheen = Color.White.copy(alpha = 0.20f),
)

@Composable
fun oneUiTokens(): OneUiTokens =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) DarkTokens else LightTokens

/** A frosted-glass surface: translucent fill, a soft sheen on the top edge, a hairline specular rim. */
fun Modifier.oneUiGlass(
    shape: Shape,
    tokens: OneUiTokens,
    fill: Color = tokens.pill,
    rim: Boolean = true,
): Modifier = this
    .clip(shape)
    .background(fill)
    .background(Brush.verticalGradient(listOf(tokens.sheen, Color.Transparent)))
    .then(
        if (rim) Modifier.border(0.8.dp, Brush.verticalGradient(listOf(tokens.rimTop, tokens.rimBottom)), shape)
        else Modifier
    )

/** The hairline specular rim as a [BorderStroke], for cards that take one. */
@Composable
fun oneUiRimBorder(): BorderStroke {
    val t = oneUiTokens()
    return BorderStroke(0.8.dp, Brush.verticalGradient(listOf(t.rimTop, t.rimBottom)))
}

/**
 * The shade panel's own wash over the window blur. Thin enough for the blurred wallpaper to read
 * through (as the One UI 8.5 panel does), a touch denser at the top where the status row sits.
 * Without a window blur ([blurOn] false) it goes dense so the text stays readable.
 */
fun oneUiPanelBrush(surface: Color, opacity: Float, blurOn: Boolean): Brush {
    val base = if (blurOn) (opacity * 0.42f).coerceIn(0.14f, 0.44f) else 0.90f
    val solid = surface.copy(alpha = 1f)
    return Brush.verticalGradient(
        listOf(
            solid.copy(alpha = (base + 0.06f).coerceAtMost(1f)),
            solid.copy(alpha = (base - 0.03f).coerceAtLeast(0.08f)),
        )
    )
}

/**
 * The theme's colours with every card surface turned to glass. Many call sites do
 * `surfaceContainer.copy(alpha = x)`, which replaces the alpha, so these are real tinted bodies
 * (never white-with-low-alpha) that stay glass whatever alpha a card gives them.
 */
internal fun oneUiGlassScheme(cs: ColorScheme, blurOn: Boolean): ColorScheme {
    val dark = cs.surface.luminance() < 0.5f
    // Without a blur behind, the glass thickens so a busy wallpaper doesn't show through the text.
    val thick = if (blurOn) 0f else 1f
    fun g(body: Color, a: Float): Color = body.copy(alpha = (a + (0.94f - a) * thick).coerceIn(0f, 1f))

    return if (dark) {
        cs.copy(
            // Light, thin glass: the blurred wallpaper reads through (the old values were a heavy dark slab).
            surfaceContainerLowest = g(Color(0xFF55556A), 0.10f),
            surfaceContainerLow = g(Color(0xFF55556A), 0.16f),
            surfaceContainer = g(Color(0xFF5A5A70), 0.24f),
            surfaceContainerHigh = g(Color(0xFF626278), 0.32f),
            surfaceContainerHighest = g(Color(0xFF6C6C82), 0.40f),
            surfaceVariant = g(Color(0xFF5A5A70), 0.28f),
            outlineVariant = Color.White.copy(alpha = 0.22f),
        )
    } else {
        cs.copy(
            surfaceContainerLowest = g(Color.White, 0.40f),
            surfaceContainerLow = g(Color.White, 0.50f),
            surfaceContainer = g(Color.White, 0.62f),
            surfaceContainerHigh = g(Color(0xFFF7F8FC), 0.72f),
            surfaceContainerHighest = g(Color(0xFFEEF0F7), 0.80f),
            surfaceVariant = g(Color(0xFFF1F3F9), 0.66f),
            outlineVariant = Color.White.copy(alpha = 0.70f),
        )
    }
}

/** Wraps [content] so every card, sheet and chip inside is One UI glass. */
@Composable
fun OneUiGlassTheme(content: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val blurOn by BlurSupport.enabled.collectAsState()
    val scheme = remember(cs, blurOn) { oneUiGlassScheme(cs, blurOn) }
    MaterialTheme(
        colorScheme = scheme,
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
        content = content,
    )
}

/**
 * Fades the bottom edge of scrolling content out, so a list or panel ends softly instead of being
 * cut off mid-card by whatever sits under it.
 */
fun Modifier.fadeBottomEdge(height: Dp = 26.dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val h = height.toPx().coerceAtMost(size.height)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Black, Color.Transparent),
                startY = size.height - h,
                endY = size.height,
            ),
            topLeft = Offset(0f, size.height - h),
            size = Size(size.width, h),
            blendMode = BlendMode.DstIn,
        )
    }

/** The pastel lavender → sky → mint of One UI 8.5's priority notifications and pop-ups. */
object OneUiIridescent {
    val Lavender = Color(0xFFE4D8FF)
    val Sky = Color(0xFFBCE3FF)
    val Mint = Color(0xFFBDF2DC)

    /** The dark ink that reads on the pastel, in light and dark mode alike. */
    val Ink = Color(0xFF16181D)

    fun fill(): Brush = Brush.horizontalGradient(listOf(Lavender, Sky, Mint))
}

/** The pastel fill, with a soft light on top, drawn in [shape]. */
fun Modifier.oneUiPriorityFill(shape: Shape): Modifier = this
    .background(OneUiIridescent.fill(), shape)
    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent)), shape)

/** A soft iridescent glow around a rounded surface, drawn behind it (it spills past the edges). */
fun Modifier.oneUiGlow(corner: Dp, spread: Dp = 16.dp, intensity: Float = 1f): Modifier = this.drawBehind {
    val c = corner.toPx()
    val s = spread.toPx()
    val brush = Brush.horizontalGradient(
        listOf(OneUiIridescent.Lavender, OneUiIridescent.Sky, OneUiIridescent.Mint),
        startX = 0f,
        endX = size.width.coerceAtLeast(1f),
    )
    val steps = 6
    for (i in steps downTo 1) {
        val grow = s * i / steps
        drawRoundRect(
            brush = brush,
            topLeft = Offset(-grow, -grow),
            size = Size(size.width + grow * 2f, size.height + grow * 2f),
            cornerRadius = CornerRadius(c + grow),
            alpha = (0.055f * intensity).coerceIn(0f, 1f),
        )
    }
}
