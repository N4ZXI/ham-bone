package app.hambone.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * One finished test or practice drill. Stored on the device, under the
 * operator's call sign (or name, when there is no call sign yet).
 */
@Serializable
data class HistoryEntry(
    val kind: String = KIND_EXAM,
    val at: Long = 0L,
    val licenseClass: String = "",
    val poolName: String = "",
    val seed: Long = 0L,
    val score: Int = 0,
    val total: Int = 0,
    val passingScore: Int = 0,
    val passed: Boolean = false,
    val timedOut: Boolean = false,
    val limitSeconds: Int = 0,
    val usedSeconds: Int = 0,
    val hits: Int = 0,
    val misses: Int = 0,
) {
    val isExam: Boolean get() = kind == KIND_EXAM
    val percent: Int get() = if (total <= 0) 0 else score * 100 / total

    companion object {
        const val KIND_EXAM = "exam"
        const val KIND_PRACTICE = "practice"
    }
}

/** Read and write the per-operator history on this phone. */
class HistoryStore(context: Context) {

    private val prefs = context.getSharedPreferences("ham_bone_history", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val listSerializer = ListSerializer(HistoryEntry.serializer())

    fun load(operatorKey: String): List<HistoryEntry> {
        val raw = prefs.getString(key(operatorKey), null) ?: return emptyList()
        return runCatching { json.decodeFromString(listSerializer, raw) }.getOrDefault(emptyList())
    }

    /** Newest first, capped so the stored list cannot grow without limit. */
    fun add(operatorKey: String, entry: HistoryEntry): List<HistoryEntry> {
        val next = (listOf(entry) + load(operatorKey)).take(MAX_ENTRIES)
        prefs.edit().putString(key(operatorKey), json.encodeToString(listSerializer, next)).apply()
        return next
    }

    fun clear(operatorKey: String) {
        prefs.edit().remove(key(operatorKey)).apply()
    }

    /** One key per operator: the call sign when there is one, else the name. */
    fun operatorKey(profile: Profile): String {
        val base = profile.call.ifBlank { profile.name }.trim().lowercase()
        val clean = base.filter { it.isLetterOrDigit() }
        return clean.ifBlank { "local" }
    }

    private fun key(operatorKey: String) = "history_$operatorKey"

    private companion object {
        const val MAX_ENTRIES = 200
    }
}
