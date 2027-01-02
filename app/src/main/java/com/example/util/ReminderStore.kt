package com.example.util

import android.content.SharedPreferences
import com.example.data.network.ScheduleEntry
import java.util.Locale

/**
 * Shared reminder storage helpers.
 *
 * Reminders are stored per title (not per episode) in the existing
 * `kuneplay_schedule_reminders` SharedPreferences file. Legacy episode-id entries
 * from older versions are migrated lazily when matching schedule entries are loaded.
 */
object ReminderStore {
    const val PREFS_NAME = "kuneplay_schedule_reminders"
    const val KEY_IDS = "ids"
    private const val TITLE_PREFIX = "title:"

    fun titleKey(title: String): String {
        val normalized = title
            .trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("\\s+"), " ")
        return TITLE_PREFIX + normalized
    }

    fun isReminded(storedKeys: Set<String>, title: String): Boolean =
        titleKey(title) in storedKeys

    fun readKeys(prefs: SharedPreferences): Set<String> =
        prefs.getStringSet(KEY_IDS, emptySet())?.toSet() ?: emptySet()

    fun writeKeys(prefs: SharedPreferences, keys: Set<String>) {
        prefs.edit().putStringSet(KEY_IDS, keys).apply()
    }

    /**
     * Converts legacy episode-id reminders into per-title keys using the entries
     * currently in memory. Returns the same set when no migration is needed.
     */
    fun migrateLegacyKeys(storedKeys: Set<String>, entries: List<ScheduleEntry>): Set<String> {
        if (storedKeys.none { !it.startsWith(TITLE_PREFIX) }) return storedKeys
        val idToTitleKey = entries.associate { it.id to titleKey(it.title) }
        val migrated = mutableSetOf<String>()
        for (key in storedKeys) {
            if (key.startsWith(TITLE_PREFIX)) {
                migrated.add(key)
            } else {
                migrated.add(idToTitleKey[key] ?: key)
            }
        }
        return migrated
    }
}
