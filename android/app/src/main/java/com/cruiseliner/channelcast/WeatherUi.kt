package com.cruiseliner.channelcast

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.zIndex
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import uniffi.channelcast_ffi.FfiWeatherDashboard
import uniffi.channelcast_ffi.FfiWeatherDay
import uniffi.channelcast_ffi.FfiWeatherGraphic
import uniffi.channelcast_ffi.FfiWeatherHour
import uniffi.channelcast_ffi.FfiWeatherNow
import uniffi.channelcast_ffi.FfiWeatherTropical

/**
 * Weather tab B2 stack for phone (and reusable pieces for TV):
 * Now → hourly → 3-day → full (uncropped) MLB graphicast hazards → optional NHC tropical.
 * Condition icons are live NWS icon PNGs (sun / cloud / rain glyphs), never placeholder dots.
 */
@Composable
fun WeatherDashboardContent(
    dash: FfiWeatherDashboard?,
    loading: Boolean,
    error: String?,
    onOpenUrl: (String, String?, String?) -> Unit,
    contentPadding: PaddingValues,
    phoneDensity: Boolean = true,
) {
    val lumen = !phoneDensity
    val card = Color(0xFF1C1C1E)
    val onSurface = if (lumen) Lumen.Text else Color(0xFFF5F5F7)
    val muted = if (lumen) Lumen.Muted else Color(0xFF8E8E93)
    val accent = if (lumen) Lumen.Muted else Color(0xFF9AB0D0)
    val alertAmber = LumenTheme.Colors.Alert

    when {
        loading && dash == null && error == null -> {
            Box(
                Modifier.fillMaxSize().padding(contentPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = if (lumen) Lumen.Text else accent)
            }
        }
        error != null && dash == null -> {
            Box(
                Modifier.fillMaxSize().padding(24.dp).padding(contentPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    error,
                    color = MaterialTheme.colorScheme.error,
                    style = if (lumen) MaterialTheme.typography.bodyLarge.copy(fontFamily = Outfit, fontSize = LumenTheme.Type.HeadlineTitle) else MaterialTheme.typography.bodyLarge,
                )
            }
        }
        dash != null -> {
            BoxWithConstraints(Modifier.fillMaxSize()) {
            // TV: cap image height so a focused card (image + title + caption) fits in the
            // column and can be scrolled fully into view. Phone scrolls freely, no cap.
            val maxImageHeight: Dp? = if (lumen) {
                (maxHeight - 112.dp).coerceAtLeast(240.dp)
            } else {
                null
            }
            val listPadding = if (lumen) {
                PaddingValues(
                    start = contentPadding.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
                    end = contentPadding.calculateRightPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
                    top = contentPadding.calculateTopPadding() + 8.dp,
                    bottom = maxOf(contentPadding.calculateBottomPadding(), 24.dp),
                )
            } else {
                contentPadding
            }
            LazyColumn(
                contentPadding = listPadding,
                verticalArrangement = Arrangement.spacedBy(if (phoneDensity) 12.dp else 16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (dash.alertLabels.isNotEmpty()) {
                    item(key = "alerts") {
                        AlertChipRow(labels = dash.alertLabels, accent = alertAmber, lumen = lumen)
                    }
                }
                item(key = "now") {
                    NowCard(now = dash.now, card = card, onSurface = onSurface, muted = muted, accent = accent, lumen = lumen)
                }
                item(key = "hourly") {
                    HourlyStrip(hours = dash.hourly, card = card, onSurface = onSurface, muted = muted, lumen = lumen)
                }
                item(key = "daily") {
                    ThreeDayCard(days = dash.daily, card = card, onSurface = onSurface, muted = muted, lumen = lumen)
                }
                items(dash.graphics, key = { "g-" + it.imageUrl }) { g ->
                    HazardGraphicCard(
                        graphic = g,
                        card = card,
                        onSurface = onSurface,
                        muted = muted,
                        onClick = { onOpenUrl(g.linkUrl, g.title, g.description) },
                        lumen = lumen,
                        maxImageHeight = maxImageHeight,
                    )
                }
                items(dash.tropical, key = { "t-" + it.articleUrl }) { t ->
                    TropicalCard(
                        tropical = t,
                        card = card,
                        onSurface = onSurface,
                        muted = muted,
                        onOpenGraphic = { onOpenUrl(t.imageUrl, t.title, t.summary) },
                        onOpenArticle = { onOpenUrl(t.articleUrl, t.articleTitle, t.summary) },
                        lumen = lumen,
                        maxImageHeight = maxImageHeight,
                    )
                }
                item(key = "src") {
                    Text(
                        text = "NWS Melbourne · ZIP 32920",
                        style = if (lumen) MaterialTheme.typography.labelSmall.copy(
                            fontFamily = Outfit,
                            fontSize = LumenTheme.Type.GraphicastCaption,
                            color = Lumen.Faint,
                        ) else MaterialTheme.typography.labelSmall,
                        color = if (lumen) Lumen.Faint else muted,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                    )
                }
            }
            }
        }
        else -> {
            Box(
                Modifier.fillMaxSize().padding(24.dp).padding(contentPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "No weather yet — pull to refresh.",
                    color = muted,
                    fontFamily = if (lumen) Outfit else FontFamily.Default,
                    fontSize = if (lumen) LumenTheme.Type.HeadlineTitle else 16.sp,
                )
            }
        }
    }
}

@Composable
private fun AlertChipRow(labels: List<String>, accent: Color, lumen: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(if (lumen) 6.dp else 8.dp),
    ) {
        labels.forEach { label ->
            Text(
                text = label,
                color = if (lumen) Lumen.OnAlert else Color(0xFF1A1208),
                style = if (lumen) {
                    MaterialTheme.typography.labelMedium.copy(
                        fontFamily = Outfit,
                        fontSize = LumenTheme.Type.WeatherAlert,
                        fontWeight = FontWeight.Medium,
                    )
                } else {
                    MaterialTheme.typography.labelMedium
                },
                fontWeight = if (lumen) FontWeight.Medium else FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(if (lumen) Lumen.TileRadius else 20.dp))
                    .background(accent)
                    .padding(horizontal = if (lumen) 8.dp else 12.dp, vertical = if (lumen) 5.dp else 6.dp),
            )
        }
    }
}

@Composable
private fun NowCard(
    now: FfiWeatherNow,
    card: Color,
    onSurface: Color,
    muted: Color,
    accent: Color,
    lumen: Boolean = false,
) {
    val shape = RoundedCornerShape(if (lumen) Lumen.PanelRadius else 18.dp)
    val inner = @Composable {
        Row(
            modifier = Modifier.padding(horizontal = if (lumen) 11.dp else 18.dp, vertical = if (lumen) 8.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = now.location,
                    style = if (lumen) MaterialTheme.typography.labelLarge.copy(
                        fontFamily = Outfit,
                        fontSize = LumenTheme.Type.WeatherAlert,
                        fontWeight = FontWeight.Normal,
                    ) else MaterialTheme.typography.labelLarge,
                    color = if (lumen) Lumen.Muted else accent,
                )
                Spacer(Modifier.height(if (lumen) 4.dp else 4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${now.temperatureF}°",
                        style = if (lumen) MaterialTheme.typography.displaySmall.copy(
                            fontFamily = Outfit,
                            fontSize = LumenTheme.Type.Temperature,
                            fontWeight = FontWeight.ExtraLight,
                            lineHeight = LumenTheme.Type.Temperature,
                        ) else MaterialTheme.typography.displaySmall,
                        fontWeight = if (lumen) FontWeight.ExtraLight else FontWeight.Bold,
                        color = onSurface,
                        letterSpacing = if (lumen) (-1.3).sp else (-1).sp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = now.condition,
                            style = if (lumen) MaterialTheme.typography.titleMedium.copy(
                                fontFamily = Outfit,
                                fontSize = LumenTheme.Type.Condition,
                                fontWeight = FontWeight.Normal,
                            ) else MaterialTheme.typography.titleMedium,
                            fontWeight = if (lumen) FontWeight.Normal else FontWeight.SemiBold,
                            color = onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = buildString {
                                append("Wind ${now.wind}")
                                now.humidityPct?.let { append(" · Humidity $it%") }
                            },
                            style = if (lumen) MaterialTheme.typography.bodySmall.copy(
                                fontFamily = Outfit,
                                fontSize = LumenTheme.Type.WeatherAlert,
                            ) else MaterialTheme.typography.bodySmall,
                            color = muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            WeatherIcon(url = now.iconUrl, size = if (lumen) 56.dp else 64.dp, condition = now.condition)
        }
    }
    if (lumen) {
        Box(Modifier.fillMaxWidth().clip(shape).lumenCard(shape)) { inner() }
    } else {
        Card(
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = card),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier.fillMaxWidth(),
        ) { inner() }
    }
}

@Composable
private fun HourlyStrip(
    hours: List<FfiWeatherHour>,
    card: Color,
    onSurface: Color,
    muted: Color,
    lumen: Boolean = false,
) {
    val shape = RoundedCornerShape(if (lumen) Lumen.PanelRadius else 16.dp)
    val body = @Composable {
        Column(Modifier.padding(vertical = if (lumen) 5.dp else 12.dp)) {
            if (lumen) {
                LumenSectionLabel("Hourly", Modifier.padding(horizontal = 11.dp, vertical = 2.dp))
            } else {
                Text(
                    text = "Hourly",
                    style = MaterialTheme.typography.labelLarge,
                    color = muted,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = if (lumen) 6.dp else 12.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                userScrollEnabled = true,
            ) {
                items(hours, key = { it.label + it.temperatureF + it.condition }) { h ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(if (lumen) 64.dp else 64.dp)
                            .padding(vertical = 4.dp),
                    ) {
                        Text(
                            h.label,
                            style = if (lumen) MaterialTheme.typography.labelSmall.copy(
                                fontFamily = Outfit,
                                fontSize = LumenTheme.Type.HourlyTime,
                            ) else MaterialTheme.typography.labelSmall,
                            color = muted,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(4.dp))
                        WeatherIcon(url = h.iconUrl, size = if (lumen) 28.dp else 32.dp, condition = h.condition)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${h.temperatureF}°",
                            style = if (lumen) MaterialTheme.typography.titleMedium.copy(
                                fontFamily = Outfit,
                                fontSize = LumenTheme.Type.HourlyTemp,
                                fontWeight = FontWeight.Normal,
                            ) else MaterialTheme.typography.titleMedium,
                            fontWeight = if (lumen) FontWeight.Normal else FontWeight.SemiBold,
                            color = onSurface,
                        )
                    }
                }
            }
        }
    }
    if (lumen) {
        Box(Modifier.fillMaxWidth().clip(shape).lumenCard(shape)) { body() }
    } else {
        Card(
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = card),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier.fillMaxWidth(),
        ) { body() }
    }
}

@Composable
private fun ThreeDayCard(
    days: List<FfiWeatherDay>,
    card: Color,
    onSurface: Color,
    muted: Color,
    lumen: Boolean = false,
) {
    val shape = RoundedCornerShape(if (lumen) Lumen.PanelRadius else 16.dp)
    val body = @Composable {
        Column(Modifier.padding(horizontal = if (lumen) 11.dp else 14.dp, vertical = if (lumen) 6.dp else 12.dp)) {
            if (lumen) {
                LumenSectionLabel("3-day", Modifier.padding(bottom = 4.dp))
            } else {
                Text(
                    text = "3-day",
                    style = MaterialTheme.typography.labelLarge,
                    color = muted,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            days.forEachIndexed { idx, day ->
                DayRow(day = day, onSurface = onSurface, muted = muted, lumen = lumen)
                if (idx != days.lastIndex) {
                    Spacer(Modifier.height(if (lumen) 2.dp else 10.dp))
                }
            }
        }
    }
    if (lumen) {
        Box(Modifier.fillMaxWidth().clip(shape).lumenCard(shape)) { body() }
    } else {
        Card(
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = card),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier.fillMaxWidth(),
        ) { body() }
    }
}

@Composable
private fun DayRow(day: FfiWeatherDay, onSurface: Color, muted: Color, lumen: Boolean = false) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = if (lumen) 2.dp else 0.dp),
    ) {
        Text(
            text = day.name,
            style = if (lumen) MaterialTheme.typography.titleMedium.copy(
                fontFamily = Outfit,
                fontSize = LumenTheme.Type.HourlyTemp,
                fontWeight = FontWeight.Normal,
            ) else MaterialTheme.typography.titleMedium,
            fontWeight = if (lumen) FontWeight.Normal else FontWeight.SemiBold,
            color = onSurface,
            modifier = Modifier.width(if (lumen) 60.dp else 56.dp),
        )
        WeatherIcon(url = day.iconUrl, size = if (lumen) 26.dp else 28.dp, condition = day.condition)
        Spacer(Modifier.width(8.dp))
        Text(
            text = day.condition,
            style = if (lumen) MaterialTheme.typography.bodyMedium.copy(
                fontFamily = Outfit,
                fontSize = LumenTheme.Type.DayCondition,
            ) else MaterialTheme.typography.bodyMedium,
            color = muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "${day.highF}°",
            style = if (lumen) MaterialTheme.typography.titleMedium.copy(
                fontFamily = Outfit,
                fontSize = LumenTheme.Type.HourlyTemp,
                fontWeight = FontWeight.Normal,
            ) else MaterialTheme.typography.titleMedium,
            fontWeight = if (lumen) FontWeight.Normal else FontWeight.SemiBold,
            color = onSurface,
        )
        Spacer(Modifier.width(if (lumen) 8.dp else 10.dp))
        Text(
            text = "${day.lowF}°",
            style = if (lumen) MaterialTheme.typography.titleMedium.copy(
                fontFamily = Outfit,
                fontSize = LumenTheme.Type.HourlyTemp,
                fontWeight = FontWeight.Normal,
            ) else MaterialTheme.typography.titleMedium,
            color = muted,
        )
    }
}


/**
 * Full graphicast / outlook / tide image: never cropped.
 * Width fills the card. Height follows the image's own aspect ratio, except on TV
 * where [maxHeight] caps it so the whole card (image + title + caption) fits in the
 * Weather column and can be scrolled fully into view. ContentScale.Fit letterboxes
 * if the cap binds; the entire graphic stays visible.
 */
@Composable
private fun GraphicastImage(
    url: String,
    title: String,
    maxHeight: Dp?,
) {
    val modifier = if (maxHeight != null) {
        Modifier
            .fillMaxWidth()
            .wrapContentHeight(Alignment.Top)
            .heightIn(max = maxHeight)
    } else {
        Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top)
    }
    AsyncImage(
        model = url,
        contentDescription = title,
        contentScale = if (maxHeight != null) ContentScale.Fit else ContentScale.FillWidth,
        alignment = Alignment.Center,
        modifier = modifier,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HazardGraphicCard(
    graphic: FfiWeatherGraphic,
    card: Color,
    onSurface: Color,
    muted: Color,
    onClick: () -> Unit,
    lumen: Boolean = false,
    maxImageHeight: Dp? = null,
) {
    val art = @Composable {
        Column {
            GraphicastImage(
                url = graphic.imageUrl,
                title = graphic.title,
                maxHeight = maxImageHeight,
            )
            Column(Modifier.padding(horizontal = if (lumen) 11.dp else 14.dp, vertical = if (lumen) 6.dp else 12.dp)) {
                Text(
                    text = graphic.title,
                    style = if (lumen) MaterialTheme.typography.titleMedium.copy(
                        fontFamily = Outfit,
                        fontSize = LumenTheme.Type.GraphicastTitle,
                        fontWeight = FontWeight.Normal,
                    ) else MaterialTheme.typography.titleMedium,
                    fontWeight = if (lumen) FontWeight.Normal else FontWeight.SemiBold,
                    color = onSurface,
                )
                if (graphic.description.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = graphic.description,
                        style = if (lumen) MaterialTheme.typography.bodySmall.copy(
                            fontFamily = Outfit,
                            fontSize = LumenTheme.Type.GraphicastCaption,
                        ) else MaterialTheme.typography.bodySmall,
                        color = muted,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
    if (lumen) {
        // Tall card: 3 px white ring + glow, no 1.05× zoom so the graphic is not clipped.
        val interaction = remember { MutableInteractionSource() }
        val focused by interaction.collectIsFocusedAsState()
        val bringIntoViewRequester = remember { BringIntoViewRequester() }
        LaunchedEffect(focused) {
            if (focused) bringIntoViewRequester.bringIntoView()
        }
        val shape = RoundedCornerShape(Lumen.PanelRadius)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp, horizontal = 2.dp)
                .bringIntoViewRequester(bringIntoViewRequester)
                .zIndex(if (focused) 2f else 0f)
                .lumenGlow(focused)
                .clip(shape)
                .lumenCard(shape)
                .then(
                    if (focused) Modifier.border(LumenTheme.Geometry.FocusRing, Lumen.Focus, shape)
                    else Modifier,
                )
                .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        ) { art() }
    } else {
        Card(
            onClick = onClick,
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = card),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier.fillMaxWidth(),
        ) { art() }
    }
}

@Composable
private fun TropicalCard(
    tropical: FfiWeatherTropical,
    card: Color,
    onSurface: Color,
    muted: Color,
    onOpenGraphic: () -> Unit,
    onOpenArticle: () -> Unit,
    lumen: Boolean = false,
    maxImageHeight: Dp? = null,
) {
    val shape = RoundedCornerShape(if (lumen) Lumen.PanelRadius else 16.dp)
    val body = @Composable {
        Column {
            GraphicastImage(
                url = tropical.imageUrl,
                title = tropical.title,
                maxHeight = maxImageHeight,
            )
            Column(Modifier.padding(horizontal = if (lumen) 11.dp else 14.dp, vertical = if (lumen) 8.dp else 12.dp)) {
                Text(
                    text = tropical.title,
                    style = if (lumen) MaterialTheme.typography.titleMedium.copy(
                        fontFamily = Outfit,
                        fontSize = LumenTheme.Type.GraphicastTitle,
                        fontWeight = FontWeight.Normal,
                    ) else MaterialTheme.typography.titleMedium,
                    fontWeight = if (lumen) FontWeight.Normal else FontWeight.Bold,
                    color = onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    tropical.summary,
                    style = if (lumen) MaterialTheme.typography.bodySmall.copy(
                        fontFamily = Outfit,
                        fontSize = LumenTheme.Type.GraphicastCaption,
                    ) else MaterialTheme.typography.bodySmall,
                    color = muted,
                )
                Spacer(Modifier.height(10.dp))
                if (lumen) {
                    LumenFocusRow(
                        selected = false,
                        onClick = onOpenArticle,
                        glassWhenIdle = true,
                        fillWidth = false,
                    ) { focused ->
                        Text(
                            tropical.articleTitle,
                            fontFamily = Outfit,
                            fontSize = LumenTheme.Type.OpenArticle,
                            color = if (focused) Lumen.OnFocus else Lumen.Body,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LumenFocusRow(
                            selected = false,
                            onClick = onOpenGraphic,
                            glassWhenIdle = true,
                            fillWidth = false,
                        ) { focused ->
                            Text("Map", fontFamily = Outfit, fontSize = LumenTheme.Type.OpenArticle, color = if (focused) Lumen.OnFocus else Lumen.Body)
                        }
                        LumenFocusRow(
                            selected = false,
                            onClick = onOpenArticle,
                            glassWhenIdle = true,
                            fillWidth = false,
                        ) { focused ->
                            Text("Advisory", fontFamily = Outfit, fontSize = LumenTheme.Type.OpenArticle, color = if (focused) Lumen.OnFocus else Lumen.Body)
                        }
                    }
                } else {
                    Text(
                        text = tropical.articleTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF9AB0D0),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF2C2C2E))
                            .clickable(onClick = onOpenArticle)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            "Map",
                            color = Color(0xFF9AB0D0),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF2C2C2E))
                                .clickable(onClick = onOpenGraphic)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                        Text(
                            "Advisory",
                            color = Color(0xFF9AB0D0),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF2C2C2E))
                                .clickable(onClick = onOpenArticle)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
    if (lumen) {
        Box(Modifier.fillMaxWidth().clip(shape).lumenCard(shape)) { body() }
    } else {
        Card(
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = card),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier.fillMaxWidth(),
        ) { body() }
    }
}


@Composable
private fun WeatherIcon(url: String?, size: androidx.compose.ui.unit.Dp, condition: String) {
    if (!url.isNullOrBlank()) {
        AsyncImage(
            model = url,
            contentDescription = condition,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(size),
        )
    } else {
        // Fallback glyph from condition text — never a meaningless blue dot.
        Text(
            text = conditionGlyph(condition),
            fontSize = (size.value * 0.7f).sp,
            modifier = Modifier.size(size),
            color = Color(0xFFFFC857),
        )
    }
}

/** Simple unicode weather glyph when NWS icon URL is missing. */
fun conditionGlyph(condition: String): String {
    val c = condition.lowercase()
    return when {
        "thunder" in c || "tstorm" in c -> "⛈"
        "snow" in c || "sleet" in c || "ice" in c -> "❄"
        "rain" in c || "shower" in c || "drizzle" in c -> "🌧"
        "fog" in c || "haze" in c || "mist" in c -> "🌫"
        "cloud" in c && ("partly" in c || "mostly sunny" in c || "mostly clear" in c) -> "⛅"
        "cloud" in c || "overcast" in c -> "☁"
        "clear" in c || "sunny" in c || "fair" in c -> "☀"
        "wind" in c -> "🌬"
        else -> "🌤"
    }
}
