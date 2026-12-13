package app.hambone.data

import kotlinx.serialization.Serializable
import java.util.Locale

/**
 * The FCC prints a licence holder as "LAST, FIRST MIDDLE". Turn that into
 * "First Middle Last" for the printed pages. Any other shape is returned as
 * it was typed.
 */
fun fullNameFromFcc(raw: String): String {
    val parts = raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    if (parts.isEmpty()) return ""
    val ordered = if (parts.size >= 2) listOf(parts[1], parts[0]) + parts.drop(2) else parts
    return ordered.joinToString(" ")
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .joinToString(" ") { titleWord(it) }
}

/** "O'BRIEN" -> "O'Brien", "MC-DONALD" -> "Mc-Donald", "JOHN" -> "John". */
private fun titleWord(word: String): String {
    val lower = word.lowercase(Locale.US)
    val out = StringBuilder(lower.length)
    var upperNext = true
    for (ch in lower) {
        out.append(if (upperNext) ch.uppercaseChar() else ch)
        upperNext = ch == '\'' || ch == '-' || ch == '.'
    }
    return out.toString()
}

/** index.json in the question pool repository. */
@Serializable
data class PoolIndex(
    val schema: Int = 1,
    val updated: String = "",
    val source: String = "",
    val pools: List<PoolRef> = emptyList(),
)

@Serializable
data class PoolRef(
    val id: String,
    val name: String,
    val licenseClass: String,
    val element: Int = 2,
    val validFrom: String = "",
    val validUntil: String = "",
    val examQuestions: Int = 0,
    val passingScore: Int = 0,
    val questionCount: Int = 0,
    val updated: String = "",
    val poolUrl: String = "",
)

@Serializable
data class Pool(
    val schema: Int = 1,
    val id: String,
    val name: String,
    val licenseClass: String,
    val element: Int = 2,
    val validFrom: String = "",
    val validUntil: String = "",
    val examQuestions: Int = 35,
    val passingScore: Int = 26,
    val questionCount: Int = 0,
    val source: String = "",
    val updated: String = "",
    val sections: List<Section> = emptyList(),
    val figures: Map<String, String> = emptyMap(),
    val questions: List<Question> = emptyList(),
)

@Serializable
data class Section(
    val code: String,
    val title: String = "",
    val examQuestions: Int = 0,
    val poolQuestions: Int = 0,
)

@Serializable
data class Question(
    val id: String,
    val question: String,
    val answers: List<String>,
    val correct: Int,
    val refs: String = "",
    val figure: String? = null,
)

/** The operator using the app. Stored on the device only. */
@Serializable
data class Profile(
    val name: String = "",
    val call: String = "",
    val licenseeName: String = "",
    val licenseClass: String = "",
    val location: String = "",
    val status: String = "",
    val expires: String = "",
    val gmrsCalls: List<String> = emptyList(),
    val lookupSource: String = "",
    val lookupAt: Long = 0L,
) {
    val hasCall: Boolean get() = call.isNotBlank()

    /** Short form for the licence class, the way it follows a call sign: /N, /T, /G, /A, /AE. */
    val classLetter: String
        get() {
            val name = licenseClass.lowercase(Locale.US)
            return when {
                name.contains("extra") -> "AE"
                name.contains("advanced") -> "A"
                name.contains("general") -> "G"
                name.contains("technician") -> "T"
                name.contains("novice") -> "N"
                else -> ""
            }
        }

    /** The call sign with its class letter, for example KD4LDX/T. */
    val callWithClass: String
        get() = when {
            call.isBlank() -> ""
            classLetter.isBlank() -> call
            else -> "$call/$classLetter"
        }

    val display: String
        get() = when {
            name.isBlank() && call.isBlank() -> "No operator set"
            call.isBlank() -> name
            name.isBlank() -> callWithClass
            else -> "$name - $callWithClass"
        }
}

/** A test made from a pool. Same pool + same seed = same test. */
data class ExamSession(
    val poolId: String,
    val licenseClass: String,
    val poolName: String,
    val validUntil: String,
    val passingScore: Int,
    val seed: Long,
    val startedAt: Long,
    val questions: List<Question>,
    val answers: List<Int?> = List(questions.size) { null },
    val finished: Boolean = false,
    /** Seconds allowed for the test. 0 means no clock. */
    val limitSeconds: Int = 0,
    /** True when the clock ran out and the test closed itself. */
    val timedOut: Boolean = false,
    val finishedAt: Long = 0L,
) {
    val total: Int get() = questions.size
    val answered: Int get() = answers.count { it != null }
    val score: Int get() = questions.indices.count { answers[it] == questions[it].correct }
    val passed: Boolean get() = score >= passingScore
    val hasLimit: Boolean get() = limitSeconds > 0

    fun usedSeconds(now: Long = System.currentTimeMillis()): Int {
        val end = if (finishedAt > 0L) finishedAt else now
        return ((end - startedAt).coerceAtLeast(0L) / 1000L).toInt()
    }

    /** Seconds left on the clock. Unused when [hasLimit] is false. */
    fun remainingSeconds(now: Long = System.currentTimeMillis()): Int =
        if (!hasLimit) 0 else (limitSeconds - usedSeconds(now)).coerceAtLeast(0)

    fun withAnswer(index: Int, choice: Int?): ExamSession {
        if (index !in answers.indices) return this
        val next = answers.toMutableList()
        next[index] = choice
        return copy(answers = next)
    }
}

/** Endless practice drill on one pool. */
data class PracticeSession(
    val poolId: String,
    val licenseClass: String,
    val poolName: String,
    val seed: Long,
    val order: List<Question>,
    val position: Int = 0,
    val chosen: Int? = null,
    val hits: Int = 0,
    val misses: Int = 0,
) {
    val question: Question get() = order[position % order.size]
    val asked: Int get() = hits + misses
    val percent: Int get() = if (asked == 0) 0 else (hits * 100 / asked)
    val answered: Boolean get() = chosen != null
}
