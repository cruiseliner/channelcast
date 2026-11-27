package com.cruiseliner.channelcast

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * ChannelCast TV Lumen look, matching the OpenTV Lumen fork / TV Home Next guide.
 *
 * White = where the remote is (pill or 3 px ring, 1.05×, dark text).
 * Grey glass = selected. Lavender (#C9A7FF) is live/now only — not used here.
 * Amber stays on weather alerts. Green/red stay on market quotes.
 *
 * GPU budget (TCL): no blur, no animated gradients, nothing animates while idle.
 * Focus glow is one pre-rendered bitmap (res/drawable-nodpi/lumen_glow.png).
 *
 * Type is the v2 ChannelCast scale (larger than the guide) for TV distance.
 * Values are dp/sp at density 2.0, so 1 dp = 2 px of the 1920×1080 mockups.
 *
 * Outfit Light/Regular: The Outfit Project Authors, SIL Open Font License 1.1.
 */
object LumenTheme {
    object Colors {
        val Background = Color(0xFF050507)
        val AmbientCentre = Color(0xFF262238)
        const val AmbientOpacity = 0.42f
        val Text = Color.White
        val Muted = Color.White.copy(alpha = 0.55f)
        val Faint = Color.White.copy(alpha = 0.34f)
        val Dim = Color.White.copy(alpha = 0.72f)
        val Dimmer = Color.White.copy(alpha = 0.60f)
        val Body = Color.White.copy(alpha = 0.86f)
        val Live = Color(0xFFC9A7FF)
        val Focus = Color.White
        val OnFocus = Color(0xFF0A0C10)
        val OnFocusMuted = Color(0xFF0A0C10).copy(alpha = 0.62f)
        val Selected = Color.White.copy(alpha = 0.12f)
        val SelectedEdge = Color.White.copy(alpha = 0.14f)
        val Alert = Color(0xFFFFB74D)
        val OnAlert = Color(0xFF1A1208)
        val QuoteUp = Color(0xFF4CD964)
        val QuoteDown = Color(0xFFFF6B6B)
    }

    object Glass {
        val Upper = Color(0xF7141220)
        val Lower = Color(0xF70C0B11)
        val Edge = Color.White.copy(alpha = 0.07f)
        val Highlight = Color.White.copy(alpha = 0.12f)
        val Flat = Color.White.copy(alpha = 0.035f)
        val CardUpper = Color(0xD9141220)
        val CardLower = Color(0xD90C0B11)
    }

    object Geometry {
        val PanelRadius = 9.dp      // 18 px
        val TileRadius = 6.dp       // 12 px
        val ChannelPanelWidth = 280.dp // 560 px
        val StoryWidth = 380.dp     // 760 px
        val EdgeMargin = 6.dp       // 12 px — room for 1.05× zoom + glow
        val FocusRing = 1.5.dp      // 3 px
    }

    /** v2 type scale from mockups/2026-11-27-lumen-match (px / 2 = sp). */
    object Type {
        val AppName = 28.sp         // 56 / 300
        val ScreenTitle = 26.sp     // 52 / 300
        val Clock = 24.sp           // 48 / 200
        val Status = 13.sp          // 26
        val ClockDate = 12.sp       // 24
        val Section = 11.sp         // 22 / 500
        val SectionTracking = 0.16.em
        val Channel = 16.sp         // 32
        val HeadlineTitle = 16.sp   // 32
        val HeadlineMeta = 11.sp    // 22
        val HeadlineSummary = 13.sp // 26
        val StoryTitle = 26.sp      // 52 / 300
        val StoryMeta = 13.sp       // 26
        val StoryBody = 16.sp       // 32
        val OpenArticle = 15.sp     // 30
        val WeatherAlert = 13.sp    // 26 / 500
        val Temperature = 44.sp     // 88 / 200
        val Condition = 15.sp       // 30
        val HourlyTime = 11.sp      // 22
        val HourlyTemp = 14.sp      // 28
        val DayCondition = 12.sp    // 24
        val GraphicastTitle = 14.sp // 28
        val GraphicastCaption = 11.sp // 22
        val ReaderBar = 18.sp       // 36
    }

    object Focus {
        const val Scale = 1.05f
        const val Ms = 130
    }

    object Glow {
        /** #9650FF at ~0.6, baked into lumen_glow.png. Outer radius 34 px. */
        val Spread = 17.dp
    }
}

object Lumen {
    val Text get() = LumenTheme.Colors.Text
    val Muted get() = LumenTheme.Colors.Muted
    val Faint get() = LumenTheme.Colors.Faint
    val Dim get() = LumenTheme.Colors.Dim
    val Dimmer get() = LumenTheme.Colors.Dimmer
    val Body get() = LumenTheme.Colors.Body
    val Focus get() = LumenTheme.Colors.Focus
    val OnFocus get() = LumenTheme.Colors.OnFocus
    val OnFocusMuted get() = LumenTheme.Colors.OnFocusMuted
    val Selected get() = LumenTheme.Colors.Selected
    val SelectedEdge get() = LumenTheme.Colors.SelectedEdge
    val Glass get() = LumenTheme.Glass.Flat
    val GlassEdge get() = LumenTheme.Glass.Edge
    val Alert get() = LumenTheme.Colors.Alert
    val OnAlert get() = LumenTheme.Colors.OnAlert
    val PanelRadius get() = LumenTheme.Geometry.PanelRadius
    val TileRadius get() = LumenTheme.Geometry.TileRadius
    val EdgeMargin get() = LumenTheme.Geometry.EdgeMargin
    val ChannelPanelWidth get() = LumenTheme.Geometry.ChannelPanelWidth
    val StoryWidth get() = LumenTheme.Geometry.StoryWidth
}

/** Outfit: Light for big titles, Regular otherwise. */
val Outfit = FontFamily(
    Font(R.font.outfit_light, FontWeight.Light),
    Font(R.font.outfit_light, FontWeight.ExtraLight),
    Font(R.font.outfit_regular, FontWeight.Normal),
    Font(R.font.outfit_regular, FontWeight.Medium),
)

private val PanelBrush = Brush.verticalGradient(
    listOf(LumenTheme.Glass.Upper, LumenTheme.Glass.Lower),
)
private val CardBrush = Brush.verticalGradient(
    listOf(LumenTheme.Glass.CardUpper, LumenTheme.Glass.CardLower),
)

/**
 * Static ambient wash: black canvas plus one pre-rendered radial bitmap
 * (#262238 at 0.42), drawn 420 px across near the top centre.
 */
@Composable
fun Modifier.lumenAmbient(): Modifier {
    val amb: ImageBitmap = ImageBitmap.imageResource(R.drawable.lumen_ambient)
    return drawBehind {
        drawRect(LumenTheme.Colors.Background)
        val r = 210.dp.toPx()
        val cx = size.width * 0.5f
        val cy = size.height * 0.3f
        drawImage(
            image = amb,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(amb.width, amb.height),
            dstOffset = IntOffset((cx - r).toInt(), (cy - r).toInt()),
            dstSize = IntSize((2 * r).toInt(), (2 * r).toInt()),
        )
    }
}

/** Full-height left channel panel: flush, no rounding, right hairline + top highlight. */
fun Modifier.lumenChannelPanel(): Modifier =
    background(PanelBrush)
        .drawBehind {
            val edge = LumenTheme.Glass.Edge
            val hi = LumenTheme.Glass.Highlight
            drawLine(hi, androidx.compose.ui.geometry.Offset(0f, 0.5f), androidx.compose.ui.geometry.Offset(size.width, 0.5f), 1.dp.toPx())
            drawLine(edge, androidx.compose.ui.geometry.Offset(size.width - 0.5f, 0f), androidx.compose.ui.geometry.Offset(size.width - 0.5f, size.height), 1.dp.toPx())
        }

/** Top chrome bar (article reader): panel fill, top highlight, bottom hairline. */
fun Modifier.lumenTopBar(): Modifier =
    background(PanelBrush)
        .drawBehind {
            val edge = LumenTheme.Glass.Edge
            val hi = LumenTheme.Glass.Highlight
            drawLine(hi, androidx.compose.ui.geometry.Offset(0f, 0.5f), androidx.compose.ui.geometry.Offset(size.width, 0.5f), 1.dp.toPx())
            drawLine(edge, androidx.compose.ui.geometry.Offset(0f, size.height - 0.5f), androidx.compose.ui.geometry.Offset(size.width, size.height - 0.5f), 1.dp.toPx())
        }

/** Rounded glass panel (Story pane, weather cards). */
fun Modifier.lumenPanel(shape: Shape): Modifier =
    background(PanelBrush, shape).border(1.dp, LumenTheme.Glass.Edge, shape)

/** Slightly more transparent glass used on weather cards. */
fun Modifier.lumenCard(shape: Shape): Modifier =
    background(CardBrush, shape).border(1.dp, LumenTheme.Glass.Edge, shape)

/** Idle headline / Refresh / Open article glass. */
fun Modifier.lumenGlass(shape: Shape): Modifier =
    background(Lumen.Glass, shape).border(1.dp, Lumen.GlassEdge, shape)

/** Violet focus glow: one textured quad, [spread] past each edge. */
@Composable
fun Modifier.lumenGlow(visible: Boolean, spread: Dp = LumenTheme.Glow.Spread): Modifier {
    val glow: ImageBitmap = ImageBitmap.imageResource(R.drawable.lumen_glow)
    if (!visible) return this
    return drawBehind {
        val s = spread.toPx()
        drawImage(
            image = glow,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(glow.width, glow.height),
            dstOffset = IntOffset(-s.toInt(), -s.toInt()),
            dstSize = IntSize((size.width + 2 * s).toInt(), (size.height + 2 * s).toInt()),
        )
    }
}

@Composable
fun LumenSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(Locale.getDefault()),
        color = Lumen.Faint,
        fontFamily = Outfit,
        fontSize = LumenTheme.Type.Section,
        fontWeight = FontWeight.Medium,
        letterSpacing = LumenTheme.Type.SectionTracking,
        modifier = modifier,
    )
}

/** Top-right clock, re-reads once a minute. */
@Composable
fun LumenClock(modifier: Modifier = Modifier) {
    var ticking by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000 - ticking % 60_000)
            ticking = System.currentTimeMillis()
        }
    }
    Column(modifier, horizontalAlignment = Alignment.End) {
        Text(
            DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(ticking)),
            color = Lumen.Text,
            fontSize = LumenTheme.Type.Clock,
            fontWeight = FontWeight.ExtraLight,
            fontFamily = Outfit,
            lineHeight = LumenTheme.Type.Clock,
        )
        Text(
            SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(ticking)),
            color = Lumen.Muted,
            fontSize = LumenTheme.Type.ClockDate,
            fontFamily = Outfit,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

/**
 * Shared TV focus row: white pill + 1.05× + glow when focused;
 * grey glass when selected; optional idle glass; optional 3 px ring and no zoom
 * for tall graphicast cards.
 */
@Composable
fun LumenFocusRow(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    scaleOnFocus: Boolean = true,
    glassWhenIdle: Boolean = false,
    ringOnFocus: Boolean = false,
    fillWidth: Boolean = true,
    shape: Shape = RoundedCornerShape(LumenTheme.Geometry.TileRadius),
    transformOrigin: TransformOrigin = TransformOrigin(0f, 0.5f),
    contentPadding: PaddingValues = PaddingValues(horizontal = 9.dp, vertical = 6.dp),
    content: @Composable (focused: Boolean) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val target = if (focused && scaleOnFocus) LumenTheme.Focus.Scale else 1f
    val scale by animateFloatAsState(target, tween(LumenTheme.Focus.Ms), label = "lumen-focus")
    val fill = when {
        focused && !ringOnFocus -> Lumen.Focus
        selected -> Lumen.Selected
        glassWhenIdle -> Lumen.Glass
        else -> Color.Transparent
    }
    val edge = when {
        focused && ringOnFocus -> Lumen.Focus
        focused && !ringOnFocus -> Color.Transparent
        selected -> Lumen.SelectedEdge
        glassWhenIdle -> Lumen.GlassEdge
        else -> Color.Transparent
    }
    val edgeWidth = if (focused && ringOnFocus) LumenTheme.Geometry.FocusRing else 1.dp
    androidx.compose.foundation.layout.Column(
        modifier = modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .zIndex(if (focused) 2f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.transformOrigin = transformOrigin
                clip = false
            }
            .lumenGlow(focused)
            .clip(shape)
            .background(fill, shape)
            .then(if (edge != Color.Transparent) Modifier.border(edgeWidth, edge, shape) else Modifier)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(contentPadding),
    ) {
        content(focused)
    }
}
