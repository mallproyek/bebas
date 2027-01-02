package com.example.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.MovieSubject
import com.example.ui.theme.*
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import java.util.Locale

private val EMOJI_AND_SYMBOL_REGEX = Regex(
    "[\\p{So}\\p{Cs}\\uFE0F\\u200D\\u2600-\\u27BF]+"
)

fun stripEmojis(raw: String): String =
    raw.replace(EMOJI_AND_SYMBOL_REGEX, "")
        .replace(Regex("\\s{2,}"), " ")
        .trim()

/**
 * Formats a raw rating string (e.g. "8.4", "8.37", "7.9/10") into a normalized
 * single-decimal score out of 10 (e.g. "8.4"), or null if absent/zero.
 */
fun formatImdbScoreValue(rawRating: String?): String? {
    if (rawRating.isNullOrBlank()) return null
    val cleaned = rawRating.trim()
        .removeSuffix("/10")
        .removePrefix("★")
        .trim()
    val numeric = cleaned.toDoubleOrNull() ?: return null
    if (numeric <= 0.0 || numeric > 10.0) return null
    return String.format(Locale.US, "%.1f", numeric)
}

/**
 * 16-stop cubic ease-in vertical floor scrim behind floating bottom navigation bars
 * so bright scrolling posters melt smoothly without visible 8-bit gradient banding.
 */
fun floatingBarFloorScrimBrush(
    baseColor: Color = Color.Black,
    maxAlpha: Float = 0.86f
): Brush {
    val stops = Array(16) { idx ->
        val t = idx / 15f
        val eased = t * t * t
        t to baseColor.copy(alpha = maxAlpha * eased)
    }
    return Brush.verticalGradient(colorStops = stops)
}

/**
 * Euthopiar-style AccentBar section header (zero emoji, clean typography, subtle chevron).
 */
@Composable
fun EuthopiarSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onSeeAll: (() -> Unit)? = null
) {
    val cleanTitle = remember(title) { stripEmojis(title) }
    if (cleanTitle.isEmpty()) return
    val hasSubtitle = !subtitle.isNullOrBlank()
    val accentBarHeight = if (hasSubtitle) 34.dp else 19.dp

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(accentBarHeight)
                    .clip(RoundedCornerShape(4.dp))
                    .background(CinematicRed)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.Center) {
                Text(
                    text = cleanTitle,
                    style = TextStyle(
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        lineHeight = 23.sp,
                        letterSpacing = (-0.02).em,
                        color = TextPrimary,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (hasSubtitle) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle.orEmpty(),
                        style = TextStyle(
                            fontWeight = FontWeight.Normal,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TextSecondary,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (onSeeAll != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onSeeAll)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Lihat semua",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowRight,
                    contentDescription = "Lihat semua",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Compact crisp IMDb badge matching Euthopiar's card ledger column.
 */
@Composable
fun EuthopiarImdbBadge(
    modifier: Modifier = Modifier,
    height: Dp = 11.dp
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(2.dp))
            .background(ImdbGold)
            .padding(horizontal = 3.5.dp)
    ) {
        Text(
            text = "IMDb",
            style = TextStyle(
                color = Color.Black,
                fontSize = 7.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.02).em,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Euthopiar's Split Ledger caption rendered below vertical 2:3 catalog cards:
 *   Title (2 lines max)  |  [IMDb]
 *                        |   8.4
 */
@Composable
fun EuthopiarSplitLedgerCaption(
    title: String,
    rawRating: String?,
    modifier: Modifier = Modifier
) {
    val cleanTitle = remember(title) { stripEmojis(title) }
    val scoreValue = remember(rawRating) { formatImdbScoreValue(rawRating) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = cleanTitle,
            style = TextStyle(
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
                lineHeight = 17.sp,
                letterSpacing = (-0.015).em,
                color = TextPrimary,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (scoreValue != null) {
            Spacer(modifier = Modifier.width(7.dp))
            Box(
                modifier = Modifier
                    .width(0.5.dp)
                    .fillMaxHeight()
                    .padding(vertical = 1.dp)
                    .background(Color.White.copy(alpha = 0.10f))
            )
            Spacer(modifier = Modifier.width(7.dp))
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxHeight()
            ) {
                EuthopiarImdbBadge(height = 10.5.dp)
                Spacer(modifier = Modifier.height(2.5.dp))
                Text(
                    text = scoreValue,
                    style = TextStyle(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        lineHeight = 13.sp,
                        color = Color.White.copy(alpha = 0.96f),
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Euthopiar artwork-first 2:3 vertical catalog card with subtle hairline top catchlight
 * and Split Ledger caption. Zero glow, zero emoji clutter.
 */
@Composable
fun EuthopiarMediaCard(
    item: MovieSubject,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 132.dp
) {
    val cardShape = RoundedCornerShape(11.dp)
    val optimalUrl = remember(item.poster, item.backdrop) {
        val raw = item.poster.ifBlank { item.backdrop.orEmpty() }
        com.example.util.ImageOptimizer.getOptimalUrl(raw, 400)
    }

    Column(
        modifier = modifier
            .width(cardWidth)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(cardShape)
                .background(ObsidianCard)
                .border(0.5.dp, Color.White.copy(alpha = 0.08f), cardShape)
                .drawWithCache {
                    val outline = cardShape.createOutline(size, layoutDirection, this)
                    val path = Path().apply { addOutline(outline) }
                    val strokePx = 0.8.dp.toPx()
                    val topCatchlight = Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = 0.14f),
                        0.26f to Color.White.copy(alpha = 0.02f),
                        1.0f to Color.Transparent
                    )
                    onDrawWithContent {
                        drawContent()
                        clipPath(path) {
                            drawPath(
                                path = path,
                                brush = topCatchlight,
                                style = Stroke(width = strokePx * 2f)
                            )
                        }
                    }
                }
        ) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(optimalUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        EuthopiarSplitLedgerCaption(
            title = item.name,
            rawRating = item.rating
        )
    }
}

/**
 * Euthopiar horizontal content rail combining EuthopiarSectionHeader + EuthopiarMediaCard.
 */
@Composable
fun EuthopiarContentRow(
    title: String,
    items: List<MovieSubject>,
    onItemClick: (MovieSubject) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onSeeAll: (() -> Unit)? = null
) {
    val cleanItems = remember(items) {
        items.filter { it.id.isNotBlank() && (it.poster.isNotBlank() || !it.backdrop.isNullOrBlank()) }
            .distinctBy { it.id }
    }
    if (cleanItems.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
    ) {
        EuthopiarSectionHeader(
            title = title,
            subtitle = subtitle,
            onSeeAll = onSeeAll
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(
                items = cleanItems,
                key = { idx, item -> "erow_${title}_${idx}_${item.id}" }
            ) { _, item ->
                EuthopiarMediaCard(
                    item = item,
                    onClick = { onItemClick(item) }
                )
            }
        }
    }
}

/**
 * Euthopiar CinemaOutline Top 10 row:
 * Architectural etched-outline silver numeral with pure-black interior cutout
 * behind crisp 2:3 rounded posters. Zero neon, zero red glow.
 */
@Composable
fun EuthopiarTopTenRow(
    items: List<MovieSubject>,
    onItemClick: (MovieSubject) -> Unit,
    modifier: Modifier = Modifier,
    title: String = "10 Teratas Hari Ini",
    subtitle: String = "Diperbarui setiap hari"
) {
    val topItems = remember(items) {
        items.filter { it.id.isNotBlank() && (it.poster.isNotBlank() || !it.backdrop.isNullOrBlank()) }
            .distinctBy { it.id }
            .take(10)
    }
    if (topItems.isEmpty()) return

    val density = LocalDensity.current
    val strokeWidthPx = remember(density) {
        with(density) { 2.0.dp.toPx().coerceIn(2.5f, 7.0f) }
    }
    val strokeBrush = remember {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = 0.90f),
            0.58f to Color(0xFFCBD5E1).copy(alpha = 0.50f),
            1.0f to Color(0xFF8D99AE).copy(alpha = 0.24f)
        )
    }

    val posterWidth = 132.dp
    val posterHeight = 198.dp
    val cardShape = RoundedCornerShape(10.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        EuthopiarSectionHeader(
            title = title,
            subtitle = subtitle
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(
                items = topItems,
                key = { idx, item -> "top10_${idx}_${item.id}" }
            ) { index, item ->
                val rank = index + 1
                val isTwoDigit = rank >= 10
                val tabPeekWidth = if (isTwoDigit) 82.dp else 54.dp
                val rankFontSize = if (isTwoDigit) 122.sp else 142.sp
                val rankLetterSpacing = if (isTwoDigit) (-0.06).em else (-0.04).em
                val rankXOffset = if (isTwoDigit) (-6).dp else (-2).dp

                Box(
                    modifier = Modifier
                        .width(posterWidth + tabPeekWidth)
                        .height(posterHeight)
                        .clickable { onItemClick(item) }
                ) {
                    // Layer 1: Architectural etched-outline numeral (no glow)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .offset(x = rankXOffset)
                            .zIndex(1f)
                    ) {
                        Text(
                            text = rank.toString(),
                            style = TextStyle(
                                fontSize = rankFontSize,
                                lineHeight = rankFontSize,
                                fontWeight = FontWeight.Black,
                                letterSpacing = rankLetterSpacing,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                                drawStyle = Stroke(width = strokeWidthPx * 2f, join = StrokeJoin.Round),
                                brush = strokeBrush
                            )
                        )
                        Text(
                            text = rank.toString(),
                            style = TextStyle(
                                fontSize = rankFontSize,
                                lineHeight = rankFontSize,
                                fontWeight = FontWeight.Black,
                                letterSpacing = rankLetterSpacing,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                                color = Color.Black
                            )
                        )
                    }

                    // Layer 2: Crisp 2:3 poster with subtle left-edge separation shadow
                    Box(
                        modifier = Modifier
                            .width(posterWidth)
                            .fillMaxHeight()
                            .align(Alignment.CenterEnd)
                            .zIndex(2f)
                            .drawBehind {
                                val shadowW = 14.dp.toPx()
                                val radius = 10.dp.toPx()
                                val brush = Brush.horizontalGradient(
                                    0.0f to Color.Transparent,
                                    1.0f to Color.Black.copy(alpha = 0.60f),
                                    startX = -shadowW,
                                    endX = radius
                                )
                                drawRoundRect(
                                    brush = brush,
                                    topLeft = Offset(-shadowW, 0f),
                                    size = Size(shadowW + radius, size.height),
                                    cornerRadius = CornerRadius(radius, radius)
                                )
                            }
                            .clip(cardShape)
                            .background(ObsidianCard)
                            .border(0.5.dp, Color.White.copy(alpha = 0.10f), cardShape)
                    ) {
                        val optimalUrl = remember(item.poster, item.backdrop) {
                            com.example.util.ImageOptimizer.getOptimalUrl(
                                item.poster.ifBlank { item.backdrop.orEmpty() },
                                400
                            )
                        }
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(optimalUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

/**
 * Sticky frosted-glass top header bar matching Euthopiar's TopHeaderBar:
 * - Transparent with a gentle dark top scrim over the hero at scroll = 0
 * - Smoothly activates smoked frosted blur (Haze on API 31+) + 0.5dp hairline divider on scroll
 */
@Composable
fun EuthopiarTopHeaderBar(
    hazeState: HazeState?,
    glassFraction: Float,
    modifier: Modifier = Modifier,
    title: String = "KUNEPLAY",
    trailingContent: @Composable RowScope.() -> Unit = {}
) {
    val f = glassFraction.coerceIn(0f, 1f)
    val canBlur = hazeState != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (canBlur && f > 0.02f) {
                    Modifier.hazeEffect(state = hazeState) {
                        blurRadius = (28f * f).dp
                        inputScale = HazeInputScale.Fixed(0.5f)
                        progressive = HazeProgressive.verticalGradient(
                            startIntensity = 1f,
                            endIntensity = 0.7f
                        )
                        tints = listOf(
                            HazeTint(Color(0xFF06070A).copy(alpha = 0.76f * f))
                        )
                    }
                } else {
                    Modifier.background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF06070A).copy(alpha = 0.58f + 0.38f * f),
                                Color(0xFF06070A).copy(alpha = 0.20f + 0.72f * f),
                                Color(0xFF06070A).copy(alpha = 0.00f + 0.88f * f)
                            )
                        )
                    )
                }
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(54.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 3.2.sp,
                maxLines = 1
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = trailingContent
            )
        }

        // Hairline bottom divider that fades in once header becomes frosted
        if (f > 0.05f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(Color.White.copy(alpha = 0.12f * f))
            )
        }
    }
}
