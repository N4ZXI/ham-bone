package app.hambone.data

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Read and write the operator profile and small settings on the device. */
class ProfileStore(context: Context) {

    private val prefs = context.getSharedPreferences("ham_bone", Context.MODE_PRIVATE)
    private val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

    fun load(): Profile {
        val raw = prefs.getString(KEY_PROFILE, null) ?: return Profile()
        return runCatching { json.decodeFromString(Profile.serializer(), raw) }.getOrDefault(Profile())
    }

    fun save(profile: Profile) {
        prefs.edit().putString(KEY_PROFILE, json.encodeToString(Profile.serializer(), profile)).apply()
    }

    var lastPoolCheck: Long
        get() = prefs.getLong(KEY_LAST_CHECK, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_CHECK, value).apply()

    var lastPoolMessage: String
        get() = prefs.getString(KEY_LAST_MESSAGE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_LAST_MESSAGE, value).apply()

    /** Minutes allowed for a mock exam. 0 means no clock. */
    var examLimitMinutes: Int
        get() = prefs.getInt(KEY_EXAM_LIMIT, DEFAULT_EXAM_LIMIT)
        set(value) = prefs.edit().putInt(KEY_EXAM_LIMIT, value).apply()

    /** ZIP code last used to find test sessions. */
    var sessionZip: String
        get() = prefs.getString(KEY_SESSION_ZIP, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SESSION_ZIP, value).apply()

    /** Search radius for test sessions, in miles. */
    var sessionRadius: Int
        get() = prefs.getInt(KEY_SESSION_RADIUS, DEFAULT_SESSION_RADIUS)
        set(value) = prefs.edit().putInt(KEY_SESSION_RADIUS, value).apply()

    private companion object {
        const val KEY_PROFILE = "profile"
        const val KEY_LAST_CHECK = "last_pool_check"
        const val KEY_LAST_MESSAGE = "last_pool_message"
        const val KEY_EXAM_LIMIT = "exam_limit_minutes"
        const val KEY_SESSION_ZIP = "session_zip"
        const val KEY_SESSION_RADIUS = "session_radius"
        const val DEFAULT_EXAM_LIMIT = 60
        const val DEFAULT_SESSION_RADIUS = 25
    }
}

/** Pool validity windows come from the NCVEC release dates. */
object PoolDates {

    private val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val display = SimpleDateFormat("MMM d, yyyy", Locale.US)

    fun parse(value: String): Date? =
        runCatching { dayFormat.parse(value) }.getOrNull()

    fun show(value: String): String = parse(value)?.let { display.format(it) } ?: value

    fun daysBetween(from: Date, to: Date): Long =
        ((to.time - from.time) / 86_400_000L)

    fun status(validFrom: String, validUntil: String, now: Date = Date()): Expiry {
        val start = parse(validFrom)
        val end = parse(validUntil)
        if (start == null || end == null) return Expiry("Date unknown", 0, expired = false, pending = false)
        return when {
            now.before(start) -> Expiry(
                "Starts ${display.format(start)}",
                daysBetween(now, start),
                expired = false,
                pending = true,
            )
            now.after(end) -> Expiry(
                "Expired ${display.format(end)}",
                -daysBetween(end, now),
                expired = true,
                pending = false,
            )
            else -> {
                val left = daysBetween(now, end)
                val label = when {
                    left <= 0 -> "Last day"
                    left == 1L -> "1 day left"
                    left <= 60 -> "$left days left"
                    else -> "Current until ${display.format(end)}"
                }
                Expiry(label, left, expired = false, pending = false)
            }
        }
    }
}

data class Expiry(
    val label: String,
    val daysLeft: Long,
    val expired: Boolean,
    val pending: Boolean,
)
