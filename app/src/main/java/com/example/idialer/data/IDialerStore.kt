package com.example.idialer.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

enum class ThemeMode(val key: String, val label: String) {
    DARK("dark", "Dark"),
    LIGHT("light", "Light"),
    SYSTEM("system", "System Default");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: DARK
    }
}

object IDialerStore {
    private const val PREFS = "idialer_prefs"
    private const val KEY_BLOCKED = "blocked_numbers"
    private const val KEY_FAVORITES = "favorite_numbers"
    private const val KEY_GLASS = "glass_intensity"
    private const val KEY_THEME = "theme_mode"
    private const val KEY_DTMF_TONES = "dtmf_tones_enabled"
    private const val KEY_MISSED_SEEN_TS = "missed_seen_ts"
    private const val KEY_PHOTO_PREFIX = "contact_photo_"
    private const val KEY_RINGTONE_PREFIX = "contact_ringtone_"
    private const val KEY_NOTE_PREFIX = "note_"
    private const val KEY_NAME_OVERRIDE = "name_ovr_"
    private const val KEY_EMAIL_OVERRIDE = "email_ovr_"
    private const val KEY_BDAY_OVERRIDE = "bday_ovr_"
    private const val KEY_SPEED_DIAL = "speed_dial_"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun normalizeNumber(number: String): String =
        number.replace(Regex("[^0-9+]"), "")

    // --- Block / Blacklist ---
    fun getBlockedNumbers(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_BLOCKED, emptySet())?.toSet() ?: emptySet()

    fun isBlocked(context: Context, number: String): Boolean {
        val norm = normalizeNumber(number)
        if (norm.isEmpty()) return false
        return getBlockedNumbers(context).any {
            val b = normalizeNumber(it)
            b.isNotEmpty() && (norm == b || (b.length >= 10 && norm.endsWith(b.takeLast(10))))
        }
    }

    fun isBlockedInSet(blockedSet: Set<String>, number: String): Boolean {
        val norm = normalizeNumber(number)
        if (norm.isEmpty()) return false
        return blockedSet.any {
            val b = normalizeNumber(it)
            b.isNotEmpty() && (norm == b || (b.length >= 10 && norm.endsWith(b.takeLast(10))))
        }
    }

    fun setBlocked(context: Context, number: String, block: Boolean) {
        val norm = normalizeNumber(number)
        if (norm.isEmpty()) return
        val current = getBlockedNumbers(context).toMutableSet()
        if (block) current.add(norm) else current.remove(norm)
        prefs(context).edit().putStringSet(KEY_BLOCKED, current).apply()
    }

    fun toggleBlock(context: Context, number: String): Boolean {
        val nowBlocked = !isBlocked(context, number)
        setBlocked(context, number, nowBlocked)
        return nowBlocked
    }

    // --- Favourites ---
    fun getFavorites(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet()

    fun isFavorite(context: Context, number: String): Boolean {
        val norm = normalizeNumber(number)
        if (norm.isEmpty()) return false
        return getFavorites(context).any {
            val f = normalizeNumber(it)
            f.isNotEmpty() && (norm == f || (f.length >= 10 && norm.endsWith(f.takeLast(10))))
        }
    }

    fun isFavoriteInSet(favSet: Set<String>, number: String): Boolean {
        val norm = normalizeNumber(number)
        if (norm.isEmpty()) return false
        return favSet.any {
            val f = normalizeNumber(it)
            f.isNotEmpty() && (norm == f || (f.length >= 10 && norm.endsWith(f.takeLast(10))))
        }
    }

    fun toggleFavorite(context: Context, number: String): Boolean {
        val norm = normalizeNumber(number)
        if (norm.isEmpty()) return false
        val current = getFavorites(context).toMutableSet()
        val nowFav = if (current.contains(norm)) {
            current.remove(norm); false
        } else {
            current.add(norm); true
        }
        prefs(context).edit().putStringSet(KEY_FAVORITES, current).apply()
        return nowFav
    }

    // --- Appearance & Audio ---
    fun getGlassIntensity(context: Context): Float =
        prefs(context).getFloat(KEY_GLASS, 0.55f).coerceIn(0.15f, 1.0f)

    fun setGlassIntensity(context: Context, value: Float) {
        prefs(context).edit().putFloat(KEY_GLASS, value.coerceIn(0.15f, 1.0f)).apply()
    }

    fun getThemeMode(context: Context): ThemeMode =
        ThemeMode.fromKey(prefs(context).getString(KEY_THEME, ThemeMode.DARK.key))

    fun setThemeMode(context: Context, mode: ThemeMode) {
        prefs(context).edit().putString(KEY_THEME, mode.key).apply()
    }

    fun isDtmfToneEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DTMF_TONES, true)

    fun setDtmfToneEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_DTMF_TONES, enabled).apply()
    }

    // --- Missed Call Badge ---
    fun getMissedSeenTimestamp(context: Context): Long =
        prefs(context).getLong(KEY_MISSED_SEEN_TS, 0L)

    fun markMissedSeen(context: Context) {
        prefs(context).edit().putLong(KEY_MISSED_SEEN_TS, System.currentTimeMillis()).apply()
    }

    // --- Custom Photos ---
    fun setContactPhoto(context: Context, number: String, uri: Uri?) {
        val key = KEY_PHOTO_PREFIX + normalizeNumber(number)
        if (uri == null) prefs(context).edit().remove(key).apply()
        else prefs(context).edit().putString(key, uri.toString()).apply()
    }

    fun getContactPhoto(context: Context, number: String): String? =
        prefs(context).getString(KEY_PHOTO_PREFIX + normalizeNumber(number), null)

    // --- Custom Ringtone ---
    fun setContactRingtone(context: Context, number: String, uri: Uri?) {
        val key = KEY_RINGTONE_PREFIX + normalizeNumber(number)
        if (uri == null) prefs(context).edit().remove(key).apply()
        else prefs(context).edit().putString(key, uri.toString()).apply()
    }

    fun getContactRingtone(context: Context, number: String): String? =
        prefs(context).getString(KEY_RINGTONE_PREFIX + normalizeNumber(number), null)

    // --- Notes & Local Edit Overrides ---
    fun getNote(context: Context, number: String): String =
        prefs(context).getString(KEY_NOTE_PREFIX + normalizeNumber(number), "") ?: ""

    fun setNote(context: Context, number: String, note: String) {
        prefs(context).edit().putString(KEY_NOTE_PREFIX + normalizeNumber(number), note).apply()
    }

    fun getNameOverride(context: Context, number: String): String? =
        prefs(context).getString(KEY_NAME_OVERRIDE + normalizeNumber(number), null)

    fun getEmailOverride(context: Context, number: String): String? =
        prefs(context).getString(KEY_EMAIL_OVERRIDE + normalizeNumber(number), null)

    fun getBirthdayOverride(context: Context, number: String): String? =
        prefs(context).getString(KEY_BDAY_OVERRIDE + normalizeNumber(number), null)

    fun saveContactOverrides(
        context: Context,
        number: String,
        name: String,
        email: String,
        birthday: String,
        notes: String
    ) {
        val norm = normalizeNumber(number)
        prefs(context).edit()
            .putString(KEY_NAME_OVERRIDE + norm, name.trim().ifEmpty { null })
            .putString(KEY_EMAIL_OVERRIDE + norm, email.trim().ifEmpty { null })
            .putString(KEY_BDAY_OVERRIDE + norm, birthday.trim().ifEmpty { null })
            .putString(KEY_NOTE_PREFIX + norm, notes)
            .apply()
    }

    // --- Speed Dial (keys 1..9) ---
    fun setSpeedDial(context: Context, digit: String, number: String?) {
        val key = KEY_SPEED_DIAL + digit
        if (number.isNullOrBlank()) prefs(context).edit().remove(key).apply()
        else prefs(context).edit().putString(key, number.trim()).apply()
    }

    fun getSpeedDial(context: Context, digit: String): String? =
        prefs(context).getString(KEY_SPEED_DIAL + digit, null)

    fun lookupContactName(context: Context, number: String): String? {
        getNameOverride(context, number)?.let { return it }
        val norm = normalizeNumber(number)
        if (norm.length < 3) return null
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return null

        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(number)
        )
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }
}
