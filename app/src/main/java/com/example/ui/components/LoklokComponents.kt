package com.example.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.MovieSubject
import com.example.data.network.ScheduleEntry
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.CinematicRed
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ImdbGold
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianDark
import com.example.ui.theme.SurfaceMid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.ReminderStore
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class LoklokQuickChipData(
    val key: String,
    val label: String,
    val icon: ImageVector
)

/**
 * Loklok-style top tab bar (scrollable text tabs with an underline indicator)
 * adapted to Kuneplay's dark cinematic palette.
 */
@Composable
fun LoklokTopBar(
    tabs: List<String>,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onSearchClick: () -> Unit,
    onMenuClick: () -> Unit,
    hazeState: HazeState?,
    glassFraction: Float,
    modifier: Modifier = Modifier
) {
    val f = glassFraction.coerceIn(0f, 1f)
    val hz = hazeState
    val canBlur = hz != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val backgroundModifier = if (canBlur && hz != null && f > 0.02f) {
        Modifier.hazeEffect(state = hz) {
            blurRadius = (26f * f).dp
            inputScale = HazeInputScale.Fixed(0.5f)
            tints = listOf(HazeTint(Color(0xFF0C0D14).copy(alpha = 0.55f + 0.35f * f)))
        }
    } else {
        Modifier.background(
            Brush.verticalGradient(
                colors = listOf(
                    Color.Black.copy(alpha = 0.55f + 0.35f * f),
                    Color(0xFF0C0D14).copy(alpha = 0.10f + 0.78f * f),
                    Color(0xFF0C0D14).copy(alpha = 0.86f * f)
                )
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(backgroundModifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(50.dp)
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(
                    items = tabs,
                    key = { index, label -> "htab_${index}_$label" }
                ) { index, label ->
                    val selected = index == selectedTab
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectTab(index) }
                            .padding(horizontal = 2.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color.White else TextSecondary,
                            fontSize = if (selected) 18.sp else 16.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .width(if (selected) 24.dp else 0.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(if (selected) CinematicRed else Color.Transparent)
                        )
                    }
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onSearchClick)
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "Cari",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onMenuClick)
            ) {
                Icon(
                    imageVector = Icons.Filled.Menu,
                    contentDescription = "Menu",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
fun LoklokQuickChipRow(
    chips: List<LoklokQuickChipData>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(chips, key = { it.key }) { chip ->
            val selected = chip.key == selectedKey
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) CinematicRed else ObsidianCard)
                    .border(
                        width = 1.dp,
                        color = if (selected) CinematicRed else HairlineBorder,
                        shape = CircleShape
                    )
                    .clickable { onSelect(chip.key) }
                    .padding(horizontal = 13.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = chip.icon,
                    contentDescription = null,
                    tint = if (selected) Color.White else TextSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = chip.label,
                    color = if (selected) Color.White else TextPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun LoklokSectionHeader(
    title: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onSeeAll: (() -> Unit)? = null
) {
    val cleanTitle = remember(title) { stripEmojis(title) }
    if (cleanTitle.isEmpty()) return

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 20.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(accentColor)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = cleanTitle,
            color = TextPrimary,
            fontSize = 18.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (onSeeAll != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onSeeAll)
            ) {
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = "Lihat semua",
                    tint = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
fun LoklokPosterCard(
    item: MovieSubject,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 108.dp
) {
    val shape = RoundedCornerShape(12.dp)
    val imageUrl = remember(item.poster, item.backdrop) {
        val raw = item.poster.ifBlank { item.backdrop.orEmpty() }
        com.example.util.ImageOptimizer.getOptimalUrl(raw, 400)
    }

    Column(
        modifier = modifier
            .width(cardWidth)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(shape)
                .background(ObsidianCard)
                .border(0.5.dp, HairlineBorder, shape)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(imageUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = stripEmojis(item.name),
            color = TextPrimary,
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun LoklokContentRow(
    title: String,
    items: List<MovieSubject>,
    accentColor: Color,
    onItemClick: (MovieSubject) -> Unit,
    modifier: Modifier = Modifier,
    onSeeAll: (() -> Unit)? = null
) {
    val cleanItems = remember(items) {
        items
            .filter { it.id.isNotBlank() && (it.poster.isNotBlank() || !it.backdrop.isNullOrBlank()) }
            .distinctBy { it.id.removePrefix("moviebox_").lowercase() }
    }
    if (cleanItems.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth()) {
        LoklokSectionHeader(
            title = title,
            accentColor = accentColor,
            onSeeAll = onSeeAll
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(
                items = cleanItems,
                key = { "llrow_${it.id}" }
            ) { item ->
                LoklokPosterCard(
                    item = item,
                    onClick = { onItemClick(item) },
                    cardWidth = 108.dp
                )
            }
        }
    }
}

@Composable
fun LoklokTopTenRow(
    items: List<MovieSubject>,
    onItemClick: (MovieSubject) -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Top 10 Hari Ini",
    accentColor: Color = CinematicRed,
    onSeeAll: (() -> Unit)? = null
) {
    val topItems = remember(items) {
        items
            .filter { it.id.isNotBlank() && (it.poster.isNotBlank() || !it.backdrop.isNullOrBlank()) }
            .distinctBy { it.id.removePrefix("moviebox_").lowercase() }
            .take(10)
    }
    if (topItems.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth()) {
        LoklokSectionHeader(
            title = title,
            accentColor = accentColor,
            onSeeAll = onSeeAll
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(
                items = topItems,
                key = { idx, item -> "lltop_${idx}_${item.id}" }
            ) { index, item ->
                LoklokTopTenCard(
                    rank = index + 1,
                    item = item,
                    onClick = { onItemClick(item) }
                )
            }
        }
    }
}

@Composable
private fun LoklokTopTenCard(
    rank: Int,
    item: MovieSubject,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    val rankColor = when (rank) {
        1 -> ImdbGold
        2 -> TextSecondary
        3 -> AccentAmber
        else -> SurfaceMid
    }
    val rankTextColor = if (rank <= 3) Color.Black else Color.White
    val imageUrl = remember(item.poster, item.backdrop) {
        val raw = item.poster.ifBlank { item.backdrop.orEmpty() }
        com.example.util.ImageOptimizer.getOptimalUrl(raw, 400)
    }

    Column(
        modifier = Modifier
            .width(108.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(shape)
                .background(ObsidianCard)
                .border(0.5.dp, HairlineBorder, shape)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(imageUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(36.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.84f))
                        )
                    )
            )

            val statusLabel = when {
                item.isTvShow && item.totalSeasons > 1 -> "Serial TV • ${item.totalSeasons} Season"
                item.isTvShow -> "Serial TV"
                else -> "Film"
            }
            Text(
                text = statusLabel,
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 8.dp, end = 8.dp, bottom = 6.dp)
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(rankColor)
            ) {
                Text(
                    text = rank.toString(),
                    color = rankTextColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }

        Spacer(Modifier.height(7.dp))
        Text(
            text = stripEmojis(item.name),
            color = TextPrimary,
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(3.dp))
        val score = formatImdbScoreValue(item.rating)
        if (score != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = null,
                    tint = ImdbGold,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = score,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else {
            Text(
                text = item.year?.takeIf { it.isNotBlank() } ?: "Populer",
                color = TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
fun LoklokUpcomingRow(
    entries: List<ScheduleEntry>,
    remindedIds: Set<String>,
    onToggleRemind: (ScheduleEntry) -> Unit,
    onEntryClick: (ScheduleEntry) -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Segera Hadir",
    accentColor: Color = AccentAmber
) {
    val uniqueEntries = remember(entries) {
        entries
            .sortedBy { it.airingAtSeconds }
            .distinctBy { ReminderStore.titleKey(it.title) }
    }
    if (uniqueEntries.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth()) {
        LoklokSectionHeader(
            title = title,
            accentColor = accentColor
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(
                items = uniqueEntries,
                key = { "upcoming_${ReminderStore.titleKey(it.title)}" }
            ) { entry ->
                LoklokUpcomingCard(
                    entry = entry,
                    isReminded = ReminderStore.isReminded(remindedIds, entry.title),
                    onToggleRemind = { onToggleRemind(entry) },
                    onClick = { onEntryClick(entry) }
                )
            }
        }
    }
}

@Composable
private fun LoklokUpcomingCard(
    entry: ScheduleEntry,
    isReminded: Boolean,
    onToggleRemind: () -> Unit,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    val dateLabel = remember(entry.airingAtSeconds) {
        try {
            val fmt = SimpleDateFormat("dd MMM", Locale("id", "ID"))
            fmt.timeZone = TimeZone.getTimeZone("GMT+07:00")
            fmt.format(Date(entry.airingAtSeconds * 1000L))
        } catch (_: Exception) {
            ""
        }
    }
    val subtitle = listOf(entry.episodeLabel, entry.platform)
        .filter { it.isNotBlank() }
        .joinToString(" • ")

    Column(modifier = Modifier.width(128.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(shape)
                .background(ObsidianCard)
                .border(0.5.dp, HairlineBorder, shape)
                .clickable(onClick = onClick)
        ) {
            AsyncImage(
                model = entry.posterUrl,
                contentDescription = entry.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (dateLabel.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xCC0C0D14))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = dateLabel,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = entry.title,
            color = TextPrimary,
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clickable(onClick = onClick)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            color = TextSecondary,
            fontSize = 10.5.sp,
            lineHeight = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .clip(CircleShape)
                .background(if (isReminded) CinematicRed.copy(alpha = 0.18f) else CinematicRed)
                .border(
                    width = 1.dp,
                    color = if (isReminded) CinematicRed else CinematicRed,
                    shape = CircleShape
                )
                .clickable(onClick = onToggleRemind)
        ) {
            Icon(
                imageVector = if (isReminded) Icons.Filled.Check else Icons.Outlined.Notifications,
                contentDescription = null,
                tint = if (isReminded) CinematicRed else Color.White,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (isReminded) "Diingatkan" else "Ingatkan saya",
                color = if (isReminded) CinematicRed else Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}
