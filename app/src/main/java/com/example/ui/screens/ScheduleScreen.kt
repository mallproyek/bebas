package com.example.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.network.ScheduleApiClient
import com.example.data.network.ScheduleCategory
import com.example.data.network.ScheduleEntry
import com.example.ui.theme.*
import com.example.util.ReminderStore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

private data class DayChipItem(
    val offset: Int,
    val dayName: String,
    val dayNumber: String,
    val isToday: Boolean
)

@Composable
fun ScheduleScreen(
    onOpenTitle: (String) -> Unit
) {
    val context = LocalContext.current
    val reminderPrefs = remember {
        context.getSharedPreferences(ReminderStore.PREFS_NAME, Context.MODE_PRIVATE)
    }
    var savedReminders by remember {
        mutableStateOf(ReminderStore.readKeys(reminderPrefs))
    }

    val jakartaTz = remember { TimeZone.getTimeZone("GMT+07:00") }
    val days = remember {
        val dayFmt = SimpleDateFormat("EEE", Locale("id", "ID"))
        val numFmt = SimpleDateFormat("d", Locale.US)
        dayFmt.timeZone = jakartaTz
        numFmt.timeZone = jakartaTz
        (-2..4).map { offset ->
            val cal = Calendar.getInstance(jakartaTz).apply {
                add(Calendar.DAY_OF_YEAR, offset)
            }
            DayChipItem(
                offset = offset,
                dayName = if (offset == 0) "Hari ini" else dayFmt.format(cal.time).replaceFirstChar { it.uppercase() },
                dayNumber = numFmt.format(cal.time),
                isToday = offset == 0
            )
        }
    }

    var selectedDayOffset by remember { mutableStateOf(0) }
    var selectedCategory by remember { mutableStateOf(ScheduleCategory.ALL) }
    var showFilterMenu by remember { mutableStateOf(false) }

    var entries by remember { mutableStateOf<List<ScheduleEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var reloadTick by remember { mutableStateOf(0) }

    val currentTimeText = remember(reloadTick) {
        val fmt = SimpleDateFormat("HH:mm", Locale.US)
        fmt.timeZone = jakartaTz
        "${fmt.format(Calendar.getInstance(jakartaTz).time)} (UTC+7) adalah waktu saat ini"
    }

    LaunchedEffect(selectedDayOffset, selectedCategory, reloadTick) {
        isLoading = true
        errorMessage = null
        try {
            val data = ScheduleApiClient.fetchScheduleForDay(selectedDayOffset, selectedCategory)
            entries = data
        } catch (e: Exception) {
            entries = emptyList()
            errorMessage = "Gagal memuat jadwal. Periksa koneksi internet."
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(entries) {
        if (entries.isNotEmpty()) {
            val migrated = ReminderStore.migrateLegacyKeys(savedReminders, entries)
            if (migrated != savedReminders) {
                savedReminders = migrated
                ReminderStore.writeKeys(reminderPrefs, migrated)
            }
        }
    }

    val groupedEntries = remember(entries) {
        entries.groupBy { it.timeLabel }.toSortedMap()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianDark)
            .statusBarsPadding()
    ) {
        // Header: Red accent bar + "Jadwal Rilis" + Filter dropdown
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(22.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(CinematicRed)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Jadwal Rilis",
                    color = TextPrimary,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Box {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(ObsidianCard)
                        .border(1.dp, HairlineBorder, CircleShape)
                        .clickable { showFilterMenu = true }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedCategory.label,
                        color = TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Filled.FilterList,
                        contentDescription = "Filter",
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                DropdownMenu(
                    expanded = showFilterMenu,
                    onDismissRequest = { showFilterMenu = false },
                    modifier = Modifier.background(SurfaceMid)
                ) {
                    ScheduleCategory.values().forEach { cat ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = cat.label,
                                    color = if (selectedCategory == cat) CinematicRed else TextPrimary,
                                    fontWeight = if (selectedCategory == cat) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                selectedCategory = cat
                                showFilterMenu = false
                            }
                        )
                    }
                }
            }
        }

        // 7-day horizontal calendar strip
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        ) {
            itemsIndexed(days) { _, day ->
                val isSelected = selectedDayOffset == day.offset
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .widthIn(min = 50.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isSelected) CinematicRed else Color.Transparent)
                        .clickable { selectedDayOffset = day.offset }
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = day.dayName,
                        color = if (isSelected) Color.White else TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = day.dayNumber,
                        color = if (isSelected) Color.White else TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(if (day.isToday && isSelected) Color.White else if (day.isToday) CinematicRed else Color.Transparent)
                    )
                }
            }
        }

        // Divider with current local time (UTC+7)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                color = HairlineBorder,
                thickness = 1.dp
            )
            Text(
                text = currentTimeText,
                color = TextTertiary,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 10.dp)
            )
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                color = HairlineBorder,
                thickness = 1.dp
            )
        }

        // Main Vertical Timeline Feed
        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 100.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = CinematicRed)
                }
            }

            errorMessage != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = errorMessage ?: "",
                            color = TextSecondary,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { reloadTick++ },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                            shape = CircleShape
                        ) {
                            Text("Coba Lagi", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            groupedEntries.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Belum ada jadwal rilis untuk filter ini.",
                        color = TextSecondary,
                        fontSize = 14.sp
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 116.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    groupedEntries.forEach { (timeSlot, slotItems) ->
                        item(key = "time_$timeSlot") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Schedule,
                                    contentDescription = null,
                                    tint = CinematicRed,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = timeSlot,
                                    color = TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        items(slotItems, key = { it.id }) { entry ->
                            val titleKey = ReminderStore.titleKey(entry.title)
                            val isReminded = ReminderStore.isReminded(savedReminders, entry.title)
                            ScheduleRowCard(
                                entry = entry,
                                isReminded = isReminded,
                                onCardClick = { onOpenTitle(entry.title) },
                                onToggleRemind = {
                                    val updated = savedReminders.toMutableSet()
                                    if (isReminded) {
                                        updated.remove(titleKey)
                                        updated.remove(entry.id)
                                        Toast.makeText(context, "Pengingat dihapus", Toast.LENGTH_SHORT).show()
                                    } else {
                                        updated.remove(entry.id)
                                        updated.add(titleKey)
                                        Toast.makeText(context, "Diingatkan: ${entry.title}", Toast.LENGTH_SHORT).show()
                                    }
                                    savedReminders = updated
                                    ReminderStore.writeKeys(reminderPrefs, updated)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleRowCard(
    entry: ScheduleEntry,
    isReminded: Boolean,
    onCardClick: () -> Unit,
    onToggleRemind: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianCard)
            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onCardClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = entry.posterUrl,
            contentDescription = entry.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(86.dp)
                .height(122.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(SurfaceMid)
        )

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column {
                Text(
                    text = entry.title,
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = entry.episodeLabel,
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                    Text(
                        text = "•",
                        color = TextTertiary,
                        fontSize = 11.sp
                    )
                    Text(
                        text = entry.platform,
                        color = TextTertiary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                if (entry.rating.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "★ ${entry.rating}",
                        color = ImdbGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            OutlinedButton(
                onClick = onToggleRemind,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier.heightIn(min = 34.dp),
                border = BorderStroke(
                    1.dp,
                    if (isReminded) CinematicRed else HairlineBorderStrong
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (isReminded) CinematicRed.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.06f),
                    contentColor = if (isReminded) CinematicRed else TextPrimary
                )
            ) {
                Icon(
                    imageVector = if (isReminded) Icons.Filled.NotificationsActive else Icons.Outlined.Notifications,
                    contentDescription = "Ingati saya",
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isReminded) "Diingatkan" else "Ingati saya",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
