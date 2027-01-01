package com.ansh.ai.data.repository

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.ansh.ai.data.models.AnshTask
import com.ansh.ai.data.models.BriefingSourcesState
import com.ansh.ai.data.models.MemoryEntry
import com.ansh.ai.data.models.ReminderItem
import com.ansh.ai.data.models.RoutineItem
import com.jarvis.phone.AnshNativeFacade
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Module 08 — Organized Daily Briefing engine pulling ONLY real connected sources:
 * - Calendar events (`READ_CALENDAR` permission required)
 * - Pending reminders (`ReminderAlarms`)
 * - Tasks (`Task Manager`)
 * - User-approved notification summary (explicit opt-in + Notification Access)
 * - Key-free live Weather (`Open-Meteo` for user-configured city)
 * - Important project updates (recent `MemoryEntry` notes)
 * - Routine status (`RoutineAlarms`)
 */
object DailyBriefingBuilder {

    data class BriefingResult(
        val text: String,
        val sources: BriefingSourcesState,
        val promptBlock: String,
    )

    suspend fun collect(
        context: Context,
        userName: String,
        tasks: List<AnshTask>,
        reminders: List<ReminderItem>,
        routines: List<RoutineItem>,
        memories: List<MemoryEntry>,
        includeNotifications: Boolean,
        hasNotificationAccess: Boolean,
        weatherCity: String,
    ): BriefingResult = withContext(Dispatchers.IO) {
        val t0 = SystemClock.elapsedRealtime()
        val hasCalendar = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
        val calendarEvents = if (hasCalendar) readTodayCalendarEvents(context) else emptyList()
        val openTasks = tasks.filter { !it.done }
        val now = System.currentTimeMillis()
        val pendingReminders = reminders.filter { it.atMs >= now - 3_600_000L }.take(6)

        val notifItems = if (includeNotifications && hasNotificationAccess) {
            parseActiveNotifications(AnshNativeFacade.getActiveNotificationsJson())
        } else {
            emptyList()
        }

        val weatherSummary = if (weatherCity.isNotBlank()) fetchWeatherOpenMeteo(weatherCity) else ""

        val projectHint = memories
            .firstOrNull {
                it.category.contains("project", ignoreCase = true) ||
                    it.category.contains("voice", ignoreCase = true) ||
                    it.category.contains("work", ignoreCase = true)
            }?.content
            ?: memories.firstOrNull()?.content
            ?: ""

        val sourceMs = (SystemClock.elapsedRealtime() - t0).coerceAtLeast(1L)

        val promptBlock = buildString {
            appendLine("User: $userName")
            appendLine("Date: ${SimpleDateFormat("EEE, dd MMM yyyy", Locale.US).format(Date())}")
            if (hasCalendar) {
                appendLine(
                    "Calendar events today (${calendarEvents.size}): " +
                        calendarEvents.joinToString("; ").ifBlank { "No events scheduled" },
                )
            } else {
                appendLine("Calendar: Not connected (grant Calendar permission in Overview).")
            }
            appendLine("Pending reminders (${pendingReminders.size}): " + pendingReminders.joinToString("; ") { it.text }.ifBlank { "None" })
            appendLine("Open tasks (${openTasks.size}): " + openTasks.take(6).joinToString("; ") { "${it.title} [${it.priority.label}]" }.ifBlank { "None" })
            appendLine(
                "Routines (${routines.size}): " +
                    routines.take(5).joinToString("; ") {
                        "${it.name} at ${String.format(Locale.US, "%02d:%02d", it.hour, it.minute)}" +
                            if (it.lastRun.isNotBlank()) " (last: ${it.lastRun})" else ""
                    }.ifBlank { "None" },
            )
            if (includeNotifications && hasNotificationAccess) {
                appendLine("Approved notifications (${notifItems.size}): " + notifItems.take(5).joinToString("; ").ifBlank { "None" })
            } else if (!includeNotifications) {
                appendLine("Notifications summary: Disabled by user preference.")
            } else {
                appendLine("Notifications summary: Notification Access not granted.")
            }
            if (weatherSummary.isNotBlank()) {
                appendLine("Weather ($weatherCity): $weatherSummary")
            }
            if (projectHint.isNotBlank()) {
                appendLine("Last saved project update: ${projectHint.take(180)}")
            }
        }.trim()

        val fallbackSpeech = buildString {
            val part = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
                in 4..11 -> "Good morning"
                in 12..16 -> "Good afternoon"
                else -> "Good evening"
            }
            append("$part $userName. ")
            append("Aaj tumhare ${openTasks.size} open task${if (openTasks.size == 1) "" else "s"} hain. ")
            if (pendingReminders.isNotEmpty()) append("${pendingReminders.size} reminder pending hai. ")
            if (hasCalendar && calendarEvents.isNotEmpty()) append("Calendar me ${calendarEvents.size} event scheduled hai. ")
            if (weatherSummary.isNotBlank()) append("$weatherCity ka weather: $weatherSummary. ")
            if (projectHint.isNotBlank()) append("Last saved update: ${projectHint.take(120)}.")
        }.trim()

        val sources = BriefingSourcesState(
            calendarConnected = hasCalendar,
            calendarCount = calendarEvents.size,
            reminderCount = pendingReminders.size,
            taskCount = openTasks.size,
            notificationCount = notifItems.size,
            notificationsApproved = includeNotifications && hasNotificationAccess,
            weatherCity = weatherCity,
            weatherSummary = weatherSummary,
            routineCount = routines.size,
            projectUpdateHint = projectHint.take(140),
            sourceLoadMs = sourceMs,
            totalMs = sourceMs,
        )
        BriefingResult(text = fallbackSpeech, sources = sources, promptBlock = promptBlock)
    }

    private fun readTodayCalendarEvents(context: Context): List<String> = runCatching {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val startMs = cal.timeInMillis
        val endMs = startMs + 86_400_000L
        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, startMs)
        ContentUris.appendId(builder, endMs)
        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
        )
        val timeFmt = SimpleDateFormat("hh:mm a", Locale.US)
        val out = mutableListOf<String>()
        context.contentResolver.query(
            builder.build(),
            projection,
            null,
            null,
            "${CalendarContract.Instances.BEGIN} ASC",
        )?.use { cursor ->
            while (cursor.moveToNext() && out.size < 8) {
                val title = cursor.getString(0)?.trim().orEmpty()
                val begin = cursor.getLong(1)
                if (title.isNotBlank()) {
                    out.add("${timeFmt.format(Date(begin))} $title")
                }
            }
        }
        out
    }.getOrDefault(emptyList())

    private fun parseActiveNotifications(raw: String): List<String> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val title = o.optString("title").trim()
            val text = o.optString("text").trim()
            if (title.isBlank() && text.isBlank()) null else "$title: ${text.take(60)}".trim(':', ' ')
        }
    }.getOrDefault(emptyList())

    /** Key-free live weather lookup via Open-Meteo geocoding + forecast API. */
    private fun fetchWeatherOpenMeteo(city: String): String = runCatching {
        val enc = URLEncoder.encode(city.trim(), "UTF-8")
        val geoRaw = fetchGet("https://geocoding-api.open-meteo.com/v1/search?name=$enc&count=1&format=json")
        val first = JSONObject(geoRaw).optJSONArray("results")?.optJSONObject(0) ?: return ""
        val lat = first.optDouble("latitude", Double.NaN)
        val lon = first.optDouble("longitude", Double.NaN)
        if (lat.isNaN() || lon.isNaN()) return ""
        val wRaw = fetchGet(
            "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,apparent_temperature,weather_code&daily=precipitation_probability_max&forecast_days=1",
        )
        val cur = JSONObject(wRaw).optJSONObject("current") ?: return ""
        val temp = cur.optDouble("temperature_2m")
        val feels = cur.optDouble("apparent_temperature")
        val code = cur.optInt("weather_code", 0)
        val rain = JSONObject(wRaw).optJSONObject("daily")?.optJSONArray("precipitation_probability_max")?.optInt(0) ?: 0
        "${String.format(Locale.US, "%.0f", temp)}°C (${weatherLabel(code)}, feels ${String.format(Locale.US, "%.0f", feels)}°C, rain ${rain}%)"
    }.getOrDefault("")

    private fun weatherLabel(code: Int): String = when (code) {
        0 -> "Clear"
        1, 2, 3 -> "Partly cloudy"
        45, 48 -> "Foggy"
        51, 53, 55, 61, 63, 65 -> "Rain"
        80, 81, 82 -> "Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Cloudy"
    }

    private fun fetchGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6_000
            readTimeout = 7_000
        }
        return try {
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            BufferedReader(InputStreamReader(conn.inputStream, StandardCharsets.UTF_8)).use { reader ->
                val buf = CharArray(4096)
                val sb = StringBuilder()
                while (sb.length < 256_000) {
                    val n = reader.read(buf)
                    if (n <= 0) break
                    sb.append(buf, 0, minOf(n, 256_000 - sb.length))
                }
                sb.toString()
            }
        } finally {
            conn.disconnect()
        }
    }
}
