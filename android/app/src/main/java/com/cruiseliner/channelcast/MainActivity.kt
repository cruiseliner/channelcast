package com.cruiseliner.channelcast

import kotlinx.coroutines.delay
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import android.content.Intent
import android.text.Html
import android.os.Build
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.util.Locale
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Spacer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.channelcast_ffi.FfiChannel
import uniffi.channelcast_ffi.FfiHeadline
import uniffi.channelcast_ffi.FfiWeatherDashboard
import uniffi.channelcast_ffi.listChannels

/**
 * Phone + TV Activity backed by channelcast-core via UniFFI.
 * Deep links: channelcast://open | channelcast://channel/{id}
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Optional FT subscriber jar → filesDir for Rust full-text enrich.
        SubscriberCookies.ensurePrivateCopy(this)
        val initial = channelIdFromIntent(intent)
        val television = isTelevision()
        // Edge-to-edge helps phone (S25) status/nav insets; harmless on TV.
        enableEdgeToEdge()
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFFE8ECF4),
                    onPrimary = Color(0xFF12141A),
                    secondary = Color(0xFF8FA3C1),
                    surface = Color(0xFF0E1014),
                    onSurface = Color(0xFFE8ECF4),
                    onSurfaceVariant = Color(0xFF9AA3B5),
                ),
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = LumenTheme.Colors.Background) {
                    if (television) {
                        ChannelCastScreen(
                            initialChannelId = initial,
                            onOpenUrl = { url, title, summary -> openArticle(url, title, summary) },
                        )
                    } else {
                        PhoneChannelCastScreen(
                            initialChannelId = initial,
                            onOpenUrl = { url, title, summary -> openArticle(url, title, summary) },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    private fun channelIdFromIntent(intent: Intent?): String? {
        val data: Uri = intent?.data ?: return null
        if (data.scheme != "channelcast") return null
        return when (data.host) {
            "open" -> null
            "channel" -> data.pathSegments.firstOrNull()
            else -> null
        }
    }

    private fun isTelevision(): Boolean {
        val uiMode = resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK
        return uiMode == Configuration.UI_MODE_TYPE_TELEVISION
    }

    private fun openInWebView(url: String, title: String?, summary: String? = null) {
        startActivity(
            Intent(this, ArticleActivity::class.java).apply {
                putExtra(ArticleActivity.EXTRA_URL, url)
                if (!title.isNullOrBlank()) {
                    putExtra(ArticleActivity.EXTRA_TITLE, title)
                }
                val clean = plainTextSummary(summary)
                if (!clean.isNullOrBlank()) {
                    putExtra(ArticleActivity.EXTRA_SUMMARY, clean.take(4000))
                }
            },
        )
    }

    /**
     * TV: always use in-app WebView (no browser / Custom Tabs on most TCL sets).
     * Phone: Custom Tabs → ACTION_VIEW → WebView fallback.
     */
    private fun openArticle(url: String, title: String? = null, summary: String? = null) {
        if (!isValidHttpUrl(url)) {
            Toast.makeText(this, "No usable link for this story", Toast.LENGTH_SHORT).show()
            Log.w(TAG, "Rejecting bad article URL: $url")
            return
        }
        val uri = Uri.parse(url.trim())
        if (isTelevision()) {
            // Prefer in-app WebView on TV (no reliable browser on many TCL sets).
            openInWebView(url.trim(), title, summary)
            return
        }
        try {
            CustomTabsIntent.Builder().build().launchUrl(this, uri)
            return
        } catch (_: Exception) {
            // Fall through — no Custom Tabs provider.
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (e: Exception) {
            Log.w(TAG, "No browser for $url — WebView", e)
            openInWebView(url.trim(), title, summary)
        }
    }

    companion object {
        private const val TAG = "ChannelCast"
    }
}


/** Safety net: core should already strip HTML; never show markup in the list/story pane. */
fun plainTextSummary(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val spanned = if (Build.VERSION.SDK_INT >= 24) {
        Html.fromHtml(raw, Html.FROM_HTML_MODE_LEGACY)
    } else {
        @Suppress("DEPRECATION")
        Html.fromHtml(raw)
    }
    var plain = spanned.toString().replace('\u00A0', ' ').trim().replace(Regex("\\s+"), " ")
    if (plain.isEmpty()) return null
    // Drop HN / GNews metadata soup: Article URL, Comments URL, Points, # Comments.
    // Never show a comments URL line as the story snippet.
    val metaLabels = listOf(
        "comments url:",
        "comment url:",
        "article url:",
        "points:",
        "# comments:",
        "#comments:",
    )
    for (label in metaLabels) {
        while (true) {
            val lower = plain.lowercase()
            val idx = lower.indexOf(label)
            if (idx < 0) break
            val prefix = plain.substring(0, idx).trimEnd()
            var rest = plain.substring(idx + label.length).trimStart()
            val restL = rest.lowercase()
            rest = when {
                restL.startsWith("http://") || restL.startsWith("https://") -> {
                    val sp = rest.indexOfFirst { it.isWhitespace() }
                    if (sp >= 0) rest.substring(sp).trimStart() else ""
                }
                else -> {
                    val sp = rest.indexOfFirst { it.isWhitespace() }
                    if (sp < 0) {
                        if (rest.all { it.isDigit() } || rest.length < 12) "" else rest
                    } else {
                        val first = rest.substring(0, sp)
                        if (first.all { it.isDigit() } || first.length < 12 || '/' in first) {
                            rest.substring(sp).trimStart()
                        } else {
                            rest
                        }
                    }
                }
            }
            plain = listOf(prefix, rest).filter { it.isNotBlank() }.joinToString(" ").trim()
        }
    }
    if (plain.isEmpty()) return null
    // HN leftover after label strip is often just "42 7" (points + comment count).
    val letterCount = plain.count { it.isLetter() }
    if (letterCount < 20) return null
    val lower = plain.lowercase()
    if (lower.contains("comments url") ||
        lower.contains("article url") ||
        lower.contains("news.ycombinator.com/item")
    ) {
        return null
    }
    if (lower.startsWith("http://") || lower.startsWith("https://")) {
        val after = plain.split(Regex("\\s+"), limit = 2).getOrNull(1).orEmpty()
        if (after.length < 40) return null
    }
    if ('<' in plain || '>' in plain) {
        return plain.replace(Regex("<[^>]*>"), "").trim().ifBlank { null }
    }
    return plain
}

fun isValidHttpUrl(url: String): Boolean {
    val u = url.trim()
    if (!(u.startsWith("https://") || u.startsWith("http://"))) return false
    if ('<' in u || '>' in u || u.contains(' ')) return false
    if (u == "https://" || u == "http://" || u.startsWith("https:/") && !u.startsWith("https://")) return false
    if (u.startsWith("http:/") && !u.startsWith("http://")) return false
    return try {
        val uri = Uri.parse(u)
        !uri.host.isNullOrBlank()
    } catch (_: Exception) {
        false
    }
}

@Composable
fun ChannelCastScreen(
    initialChannelId: String?,
    onOpenUrl: (String, String?, String?) -> Unit,
) {
    var channels by remember { mutableStateOf<List<FfiChannel>>(emptyList()) }
    var channelsError by remember { mutableStateOf<String?>(null) }
    var selectedId by remember { mutableStateOf(initialChannelId) }
    var headlines by remember { mutableStateOf<List<FfiHeadline>>(emptyList()) }
    var selectedHeadline by remember { mutableStateOf<FfiHeadline?>(null) }
    var loading by remember { mutableStateOf(false) }
    var headlinesError by remember { mutableStateOf<String?>(null) }
    var weather by remember { mutableStateOf<FfiWeatherDashboard?>(null) }
    var weatherError by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("Loading channels…") }
    var refreshTick by remember { mutableStateOf(0) }
    // Process-scoped keep-alive (survives orientation / Activity recreate).
    var lastHandledRefreshTick by remember { mutableStateOf(0) }
    // Startup: D-pad focus lands on the Top Stories topic row, not mid-stories.
    val topFocus = remember { FocusRequester() }
    var startupFocusDone by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(channels) {
        if (startupFocusDone || channels.none { it.id == "top" }) return@LaunchedEffect
        withFrameNanos { }
        repeat(10) {
            if (runCatching { topFocus.requestFocus() }.isSuccess) { startupFocusDone = true; return@LaunchedEffect }
            delay(50)
        }
    }

    LaunchedEffect(Unit) {
        try {
            val listed = withContext(Dispatchers.IO) {
                listChannels(false)
            }
            channels = listed
            status = "${listed.size} channels"
            if (selectedId == null) {
                selectedId = listed.firstOrNull { it.id == "top" }?.id
                    ?: listed.firstOrNull()?.id
            }
            Log.i("ChannelCast", "listChannels -> ${listed.size}")
        } catch (e: Throwable) {
            if (e.isCoroutineCancellation()) throw e
            channelsError = e.message ?: e.toString()
            status = "Channel list failed"
            Log.e("ChannelCast", "listChannels failed", e)
        }
    }

    LaunchedEffect(selectedId, refreshTick) {
        val id = selectedId ?: return@LaunchedEffect
        val forceRefresh = refreshTick != lastHandledRefreshTick
        if (forceRefresh) lastHandledRefreshTick = refreshTick
        headlinesError = null
        weatherError = null
        selectedHeadline = null

        if (id == "weather") {
            headlines = emptyList()
            val hit = TabCacheStore.weather()
            if (!forceRefresh && hit != null && hit.isFresh()) {
                weather = hit.value
                loading = false
                status = "Weather · cached · ${hit.value.now.temperatureF}°"
                Log.i("ChannelCast", "tv weather cache hit")
                return@LaunchedEffect
            }
            if (hit != null) weather = hit.value
            loading = weather == null
            status = "Fetching weather…"
            try {
                val result = TabLoadCoordinator.loadWeather(forceRefresh).await()
                result.fold(
                    onSuccess = { dash ->
                        weather = dash
                        status = "Weather · ${dash.now.temperatureF}° ${dash.now.condition}"
                        Log.i("ChannelCast", "fetchWeather -> ${dash.now.temperatureF}F graphics=${dash.graphics.size}")
                    },
                    onFailure = { e ->
                        if (e.isCoroutineCancellation()) return@fold
                        weatherError = e.message ?: e.toString()
                        status = "Weather fetch failed"
                        Log.e("ChannelCast", "fetchWeather failed", e)
                    },
                )
            } catch (e: Throwable) {
                if (e.isCoroutineCancellation()) {
                    Log.i("ChannelCast", "tv weather await cancelled (scope left)")
                    throw e
                }
                weatherError = e.message ?: e.toString()
                status = "Weather fetch failed"
                Log.e("ChannelCast", "fetchWeather crashed", e)
            } finally {
                loading = false
            }
            return@LaunchedEffect
        }

        val hit = TabCacheStore.headlines(id)
        if (!forceRefresh && hit != null && hit.isFresh()) {
            headlines = hit.value
            loading = false
            status = "$id · cached · ${hit.value.size} headlines"
            Log.i("ChannelCast", "tv headlines cache hit for $id")
            return@LaunchedEffect
        }
        if (hit != null) headlines = hit.value else headlines = emptyList()
        loading = headlines.isEmpty()
        status = "Fetching $id…"
        try {
            val result = TabLoadCoordinator.loadHeadlines(id, forceRefresh).await()
            result.fold(
                onSuccess = { items ->
                    headlines = items
                    status = "$id · ${items.size} headlines"
                    Log.i("ChannelCast", "fetchHeadlines($id) -> ${items.size}")
                    items.take(3).forEach {
                        Log.i("ChannelCast", "  · ${it.title}")
                    }
                },
                onFailure = { e ->
                    if (e.isCoroutineCancellation()) return@fold
                    headlinesError = e.message ?: e.toString()
                    status = "Fetch failed for $id"
                    Log.e("ChannelCast", "fetchHeadlines($id) failed", e)
                },
            )
        } catch (e: Throwable) {
            if (e.isCoroutineCancellation()) {
                Log.i("ChannelCast", "tv headlines await cancelled for $id (scope left)")
                throw e
            }
            headlinesError = e.message ?: e.toString()
            status = "Fetch failed for $id"
            Log.e("ChannelCast", "fetchHeadlines($id) crashed", e)
        } finally {
            loading = false
        }
    }

    Box(modifier = Modifier.fillMaxSize().lumenAmbient()) {
        Row(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .width(Lumen.ChannelPanelWidth)
                    .fillMaxHeight()
                    .lumenChannelPanel()
                    .padding(start = 12.dp, end = 10.dp, top = 14.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    "ChannelCast",
                    color = Lumen.Text,
                    fontFamily = Outfit,
                    fontSize = LumenTheme.Type.AppName,
                    fontWeight = FontWeight.Light,
                    lineHeight = LumenTheme.Type.AppName,
                )
                Text(
                    text = status,
                    color = Lumen.Muted,
                    fontFamily = Outfit,
                    fontSize = LumenTheme.Type.Status,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                LumenSectionLabel("Channels", Modifier.padding(top = 4.dp, bottom = 2.dp))
                if (channelsError != null) {
                    Text(
                        text = channelsError!!,
                        color = MaterialTheme.colorScheme.error,
                        fontFamily = Outfit,
                        fontSize = LumenTheme.Type.HeadlineMeta,
                    )
                }
                LazyColumn(
                    contentPadding = PaddingValues(vertical = 8.dp, horizontal = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(channels, key = { it.id }) { ch ->
                        val selected = ch.id == selectedId
                        LumenFocusRow(
                            modifier = if (ch.id == "top") Modifier.focusRequester(topFocus) else Modifier,
                            selected = selected,
                            onClick = { selectedId = ch.id },
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp),
                            transformOrigin = TransformOrigin(0f, 0.5f),
                        ) { focused ->
                            Text(
                                text = ch.name,
                                fontFamily = Outfit,
                                fontSize = LumenTheme.Type.Channel,
                                fontWeight = FontWeight.Normal,
                                color = when {
                                    focused -> Lumen.OnFocus
                                    selected -> Lumen.Text
                                    else -> Lumen.Dimmer
                                },
                            )
                        }
                    }
                }
                LumenFocusRow(
                    selected = false,
                    onClick = { if (selectedId != null) refreshTick += 1 },
                    glassWhenIdle = true,
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 7.dp),
                    transformOrigin = TransformOrigin(0f, 0.5f),
                    modifier = Modifier.padding(horizontal = 8.dp),
                ) { focused ->
                    Text(
                        text = "Refresh",
                        fontFamily = Outfit,
                        fontSize = LumenTheme.Type.Channel,
                        color = if (focused) Lumen.OnFocus else Lumen.Dim,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = selectedId?.let { id ->
                            channels.firstOrNull { it.id == id }?.name ?: id
                        } ?: "Headlines",
                        color = Lumen.Text,
                        fontFamily = Outfit,
                        fontSize = LumenTheme.Type.ScreenTitle,
                        fontWeight = FontWeight.Light,
                        lineHeight = LumenTheme.Type.ScreenTitle,
                        modifier = Modifier.weight(1f, fill = false).padding(end = 12.dp),
                    )
                    LumenClock()
                }
                val isMarkets = selectedId == MARKETS_CHANNEL_ID
                val marketQuotes = rememberMarketQuotes(isMarkets)
                if (isMarkets) MarketsIndexStrip(marketQuotes, big = true)
                if (selectedId == "weather") {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        WeatherDashboardContent(
                            dash = weather,
                            loading = loading,
                            error = weatherError,
                            onOpenUrl = onOpenUrl,
                            contentPadding = PaddingValues(bottom = 16.dp, start = 6.dp, end = 6.dp),
                            phoneDensity = false,
                        )
                    }
                } else if (loading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Lumen.Text)
                    }
                } else if (headlinesError != null) {
                    Text(
                        text = headlinesError!!,
                        color = MaterialTheme.colorScheme.error,
                        fontFamily = Outfit,
                        fontSize = LumenTheme.Type.HeadlineTitle,
                    )
                } else if (headlines.isEmpty()) {
                    Text(
                        text = "No headlines yet — pick a channel or wait for fetch.",
                        color = Lumen.Muted,
                        fontFamily = Outfit,
                        fontSize = LumenTheme.Type.HeadlineTitle,
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 16.dp),
                        modifier = Modifier.weight(1f, fill = isMarkets),
                    ) {
                        items(headlines, key = { it.url + it.title }) { h ->
                            val selected = selectedHeadline?.url == h.url && selectedHeadline?.title == h.title
                            LumenFocusRow(
                                selected = selected,
                                onClick = {
                                    if (selected) {
                                        onOpenUrl(h.url, h.title, h.summary)
                                    } else {
                                        selectedHeadline = h
                                    }
                                },
                                glassWhenIdle = true,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                                transformOrigin = TransformOrigin(0.5f, 0.5f),
                            ) { focused ->
                                Text(
                                    h.title,
                                    fontFamily = Outfit,
                                    fontSize = LumenTheme.Type.HeadlineTitle,
                                    fontWeight = FontWeight.Normal,
                                    color = if (focused) Lumen.OnFocus else Lumen.Text,
                                )
                                val meta = buildString {
                                    append(h.source)
                                    h.published?.let { append(" · "); append(it.take(16).replace('T', ' ')) }
                                }
                                Text(
                                    text = meta,
                                    fontFamily = Outfit,
                                    fontSize = LumenTheme.Type.HeadlineMeta,
                                    color = if (focused) Lumen.OnFocusMuted else Lumen.Muted,
                                )
                                plainTextSummary(h.summary)?.let { summary ->
                                    Text(
                                        text = summary.take(280),
                                        fontFamily = Outfit,
                                        fontSize = LumenTheme.Type.HeadlineSummary,
                                        color = if (focused) Lumen.OnFocusMuted else Lumen.Muted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 3.dp),
                                        lineHeight = 17.sp,
                                    )
                                }
                            }
                        }
                    }
                }
                if (isMarkets) MarketsTicker(marketQuotes, big = true)
            }

            val detail = selectedHeadline
            if (detail != null && selectedId != "weather") {
                Column(
                    modifier = Modifier
                        .width(Lumen.StoryWidth)
                        .fillMaxHeight()
                        .padding(top = 6.dp, end = 6.dp, bottom = 6.dp)
                        .clip(RoundedCornerShape(Lumen.PanelRadius))
                        .lumenPanel(RoundedCornerShape(Lumen.PanelRadius))
                        .padding(horizontal = 18.dp, vertical = 18.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LumenSectionLabel("Story")
                    Text(
                        detail.title,
                        color = Lumen.Text,
                        fontFamily = Outfit,
                        fontSize = LumenTheme.Type.StoryTitle,
                        fontWeight = FontWeight.Light,
                        lineHeight = 31.sp,
                    )
                    Text(
                        text = buildString {
                            append(detail.source)
                            detail.published?.let { append(" · "); append(it.take(16).replace('T', ' ')) }
                        },
                        color = Lumen.Muted,
                        fontFamily = Outfit,
                        fontSize = LumenTheme.Type.StoryMeta,
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Lumen.GlassEdge),
                    )
                    Text(
                        text = plainTextSummary(detail.summary)
                            ?: "No summary in feed — open the article for full text.",
                        color = Lumen.Body,
                        fontFamily = Outfit,
                        fontSize = LumenTheme.Type.StoryBody,
                        lineHeight = 23.sp,
                    )
                    LumenFocusRow(
                        selected = false,
                        onClick = { onOpenUrl(detail.url, detail.title, detail.summary) },
                        glassWhenIdle = true,
                        fillWidth = false,
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 7.dp),
                        transformOrigin = TransformOrigin(0f, 0.5f),
                    ) { focused ->
                        Text(
                            text = "Open article",
                            fontFamily = Outfit,
                            fontSize = LumenTheme.Type.OpenArticle,
                            color = if (focused) Lumen.OnFocus else Lumen.Body,
                        )
                    }
                }
            }
        }
    }
}

