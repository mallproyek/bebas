package com.example.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

enum class ScheduleCategory(val label: String) {
    ALL("Semua"),
    ANIME("Anime"),
    SERIES("Serial TV")
}

data class ScheduleEntry(
    val id: String,
    val title: String,
    val episodeLabel: String,
    val timeLabel: String, // HH:mm in UTC+7
    val airingAtSeconds: Long,
    val posterUrl: String,
    val platform: String,
    val category: ScheduleCategory,
    val rating: String = ""
)

object ScheduleApiClient {
    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val jakartaTz: TimeZone = TimeZone.getTimeZone("GMT+07:00")

    private fun dateKeyForDay(dayStartMillis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = jakartaTz
        return sdf.format(Date(dayStartMillis))
    }

    private fun timeLabelForSeconds(epochSeconds: Long): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.US)
        sdf.timeZone = jakartaTz
        return sdf.format(Date(epochSeconds * 1000L))
    }

    private fun roundToHourSlot(timeLabel: String): String {
        val parts = timeLabel.split(":")
        val h = parts.getOrNull(0)?.padStart(2, '0') ?: "00"
        return "$h:00"
    }

    suspend fun fetchScheduleForDay(
        dayOffset: Int,
        category: ScheduleCategory
    ): List<ScheduleEntry> = withContext(Dispatchers.IO) {
        val cal = Calendar.getInstance(jakartaTz).apply {
            add(Calendar.DAY_OF_YEAR, dayOffset)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startMs = cal.timeInMillis
        val endMs = startMs + 24L * 60L * 60L * 1000L - 1L
        val dateKey = dateKeyForDay(startMs)

        val entries = mutableListOf<ScheduleEntry>()

        if (category == ScheduleCategory.ALL || category == ScheduleCategory.ANIME) {
            entries.addAll(fetchAniListSchedule(startMs / 1000L, endMs / 1000L))
        }
        if (category == ScheduleCategory.ALL || category == ScheduleCategory.SERIES) {
            entries.addAll(fetchTvMazeSchedule(dateKey, startMs / 1000L))
        }

        entries
            .distinctBy { "${it.category.name}_${it.title.lowercase()}_${it.episodeLabel}" }
            .sortedBy { it.airingAtSeconds }
    }

    private fun fetchAniListSchedule(startSec: Long, endSec: Long): List<ScheduleEntry> {
        return try {
            val query = """
                query(${"$"}s:Int,${"$"}e:Int){
                  Page(page:1,perPage:30){
                    airingSchedules(airingAt_greater:${"$"}s,airingAt_lesser:${"$"}e,sort:TIME){
                      airingAt
                      episode
                      media{
                        id
                        isAdult
                        title{romaji english}
                        coverImage{large medium}
                        averageScore
                      }
                    }
                  }
                }
            """.trimIndent()
            val payload = JSONObject()
                .put("query", query)
                .put("variables", JSONObject().put("s", startSec).put("e", endSec))
                .toString()
            val request = Request.Builder()
                .url("https://graphql.anilist.co")
                .header("Content-Type", "application/json")
                .header("User-Agent", "Kuneplay/1.0.0")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull()))
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return emptyList()
                val root = JSONObject(body)
                val schedules = root
                    .optJSONObject("data")
                    ?.optJSONObject("Page")
                    ?.optJSONArray("airingSchedules")
                    ?: return emptyList()

                val out = mutableListOf<ScheduleEntry>()
                for (i in 0 until schedules.length()) {
                    val item = schedules.optJSONObject(i) ?: continue
                    val media = item.optJSONObject("media") ?: continue
                    if (media.optBoolean("isAdult", false)) continue
                    val titleObj = media.optJSONObject("title")
                    val title = titleObj?.optString("english")?.takeIf { it.isNotBlank() && it != "null" }
                        ?: titleObj?.optString("romaji")?.takeIf { it.isNotBlank() && it != "null" }
                        ?: continue
                    val coverObj = media.optJSONObject("coverImage")
                    val poster = coverObj?.optString("large")?.takeIf { it.isNotBlank() && it != "null" }
                        ?: coverObj?.optString("medium").orEmpty()
                    val ep = item.optInt("episode", 0)
                    val airingAt = item.optLong("airingAt", 0L)
                    if (airingAt <= 0L) continue
                    val score = media.optInt("averageScore", 0)
                    val ratingStr = if (score > 0) String.format(Locale.US, "%.1f", score / 10.0) else ""
                    out.add(
                        ScheduleEntry(
                            id = "al_${media.optInt("id", i)}_$ep",
                            title = title,
                            episodeLabel = if (ep > 0) "EP.$ep" else "New",
                            timeLabel = roundToHourSlot(timeLabelForSeconds(airingAt)),
                            airingAtSeconds = airingAt,
                            posterUrl = poster,
                            platform = "Anime",
                            category = ScheduleCategory.ANIME,
                            rating = ratingStr
                        )
                    )
                }
                out
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun fetchTvMazeSchedule(dateKey: String, dayStartSec: Long): List<ScheduleEntry> {
        return try {
            val request = Request.Builder()
                .url("https://api.tvmaze.com/schedule/web?date=$dateKey")
                .header("User-Agent", "Kuneplay/1.0.0")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return emptyList()
                val array = JSONArray(body)
                val out = mutableListOf<ScheduleEntry>()
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val show = item.optJSONObject("_embedded")?.optJSONObject("show") ?: continue
                    val lang = show.optString("language", "")
                    // Prioritize widely watched English/Korean/Japanese/Indonesian web releases
                    if (lang.isNotBlank() && lang !in setOf("English", "Korean", "Japanese", "Indonesian", "Chinese", "Spanish", "Hindi")) {
                        continue
                    }
                    val title = show.optString("name", "").trim()
                    if (title.isEmpty()) continue
                    val imgObj = show.optJSONObject("image")
                    val poster = imgObj?.optString("medium")?.takeIf { it.isNotBlank() && it != "null" }
                        ?: imgObj?.optString("original").orEmpty()
                    if (poster.isBlank()) continue
                    val season = item.optInt("season", 0)
                    val ep = item.optInt("number", 0)
                    val epLabel = when {
                        season > 0 && ep > 0 -> "S$season • EP.$ep"
                        ep > 0 -> "EP.$ep"
                        else -> "New"
                    }
                    val webChannel = show.optJSONObject("webChannel")?.optString("name", "").orEmpty()
                    val network = show.optJSONObject("network")?.optString("name", "").orEmpty()
                    val platform = webChannel.ifBlank { network }.ifBlank { "Series" }
                    val airtime = item.optString("airtime", "").trim()
                    val hourInt = airtime.substringBefore(":").toIntOrNull()?.coerceIn(0, 23) ?: 18
                    val slot = String.format(Locale.US, "%02d:00", hourInt)
                    val syntheticEpoch = dayStartSec + hourInt * 3600L
                    val ratingNum = show.optJSONObject("rating")?.optDouble("average", 0.0) ?: 0.0
                    val ratingStr = if (ratingNum > 0.0) String.format(Locale.US, "%.1f", ratingNum) else ""
                    out.add(
                        ScheduleEntry(
                            id = "tvm_${item.optInt("id", i)}",
                            title = title,
                            episodeLabel = epLabel,
                            timeLabel = slot,
                            airingAtSeconds = syntheticEpoch,
                            posterUrl = poster,
                            platform = platform,
                            category = ScheduleCategory.SERIES,
                            rating = ratingStr
                        )
                    )
                    if (out.size >= 25) break
                }
                out
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
