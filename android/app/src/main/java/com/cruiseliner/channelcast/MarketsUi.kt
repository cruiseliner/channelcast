package com.cruiseliner.channelcast

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import uniffi.channelcast_ffi.FfiMarketQuotes
import uniffi.channelcast_ffi.FfiQuote
import java.util.Locale

internal const val MARKETS_CHANNEL_ID = "markets"
private val Up = Color(0xFF4CD964)
private val Down = Color(0xFFFF6B6B)
private val Muted = Color(0xFF9AA3AE)

/** Polls quotes while [active] (Markets tab visible); cache TTL 90s in [TabCacheStore]. */
@Composable
internal fun rememberMarketQuotes(active: Boolean): FfiMarketQuotes? {
    var quotes by remember { mutableStateOf(TabCacheStore.quotes()?.value) }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        while (true) {
            try {
                TabLoadCoordinator.loadQuotes().await().onSuccess { quotes = it }
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
            }
            delay(QUOTES_TTL_MS)
        }
    }
    return quotes
}

private fun fmtPrice(p: Double): String = when {
    p >= 1000 -> String.format(Locale.US, "%,.2f", p)
    p >= 1 -> String.format(Locale.US, "%.2f", p)
    p >= 0.01 -> String.format(Locale.US, "%.4f", p)
    else -> String.format(Locale.US, "%.6f", p)
}

private fun fmtPct(c: Double?): String = c?.let { String.format(Locale.US, "%+.2f%%", it) } ?: ""

/** NASDAQ + Dow strip above Markets articles. */
@Composable
internal fun MarketsIndexStrip(quotes: FfiMarketQuotes?, modifier: Modifier = Modifier, big: Boolean = false) {
    val idx = quotes?.indices.orEmpty()
    val up = if (big) LumenTheme.Colors.QuoteUp else Up
    val down = if (big) LumenTheme.Colors.QuoteDown else Down
    val label = if (big) Lumen.Text else Color(0xFFE8ECF2)
    val muted = if (big) Lumen.Muted else Muted
    val shape = RoundedCornerShape(if (big) Lumen.TileRadius else 10.dp)
    Column(
        modifier
            .fillMaxWidth()
            .then(if (big) Modifier.clip(shape).lumenGlass(shape) else Modifier.background(Color(0xFF15181F), shape))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            if (idx.isEmpty()) {
                Text(
                    "NASDAQ —   DOW —",
                    color = muted,
                    fontSize = if (big) LumenTheme.Type.HeadlineMeta else 14.sp,
                    fontFamily = if (big) Outfit else null,
                )
            }
            idx.forEach { q ->
                val c = q.changePct
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = label, fontFamily = if (big) Outfit else null)) { append(q.symbol + " ") }
                        withStyle(SpanStyle(color = label, fontFamily = if (big) Outfit else null)) { append(fmtPrice(q.price) + " ") }
                        withStyle(SpanStyle(color = if ((c ?: 0.0) >= 0) up else down, fontFamily = if (big) Outfit else null)) { append(fmtPct(c)) }
                    },
                    fontSize = if (big) LumenTheme.Type.HeadlineTitle else 14.sp,
                )
            }
        }
        Text(
            "Delayed quotes",
            color = muted,
            fontSize = if (big) LumenTheme.Type.HeadlineMeta else 10.sp,
            fontFamily = if (big) Outfit else null,
        )
    }
}

private fun tickerLabel(q: FfiQuote): String = when (q.symbol) {
    "SPCX" -> "SpaceX (SPCX)"
    "TSLA" -> "Tesla"
    "TRB" -> "Tellor (TRB)"
    "POL" -> "Polygon (POL)"
    else -> q.name
}

/** Bottom scrolling ticker — never takes D-pad focus. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MarketsTicker(quotes: FfiMarketQuotes?, modifier: Modifier = Modifier, big: Boolean = false) {
    val list = quotes?.ticker.orEmpty()
    val text = buildAnnotatedString {
        val up = if (big) LumenTheme.Colors.QuoteUp else Up
        val down = if (big) LumenTheme.Colors.QuoteDown else Down
        val label = if (big) Lumen.Text else Color(0xFFE8ECF2)
        val muted = if (big) Lumen.Muted else Muted
        if (list.isEmpty()) withStyle(SpanStyle(color = muted, fontFamily = if (big) Outfit else null)) { append("Loading prices…") }
        list.forEach { q ->
            val c = q.changePct
            withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = label, fontFamily = if (big) Outfit else null)) { append(tickerLabel(q) + " ") }
            withStyle(SpanStyle(color = label, fontFamily = if (big) Outfit else null)) { append("$" + fmtPrice(q.price) + " ") }
            withStyle(SpanStyle(color = if ((c ?: 0.0) >= 0) up else down, fontFamily = if (big) Outfit else null)) { append(fmtPct(c)) }
            append("     •     ")
        }
    }
    Text(
        text,
        maxLines = 1,
        softWrap = false,
        fontSize = if (big) LumenTheme.Type.HeadlineTitle else 14.sp,
        fontFamily = if (big) Outfit else null,
        modifier = modifier
            .fillMaxWidth()
            .focusable(false)
            .background(if (big) LumenTheme.Colors.Background else Color(0xFF0E1015))
            .padding(vertical = 6.dp)
            .basicMarquee(iterations = Int.MAX_VALUE, velocity = 50.dp),
    )
}
