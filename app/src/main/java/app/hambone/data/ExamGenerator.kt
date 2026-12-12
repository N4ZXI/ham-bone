package app.hambone.data

/**
 * Builds a test from a question pool.
 *
 * The generator uses java.util.Random, whose number sequence is fixed by the
 * Java specification, so the same pool and the same seed always give the same
 * test on every phone and every Android version.
 *
 * The number of questions per subelement is taken from the NCVEC syllabus, so
 * the test has the same shape as the real examination.
 */
object ExamGenerator {

    const val MIN_SEED = 1L
    const val MAX_SEED = 999_999L

    fun isValidSeed(seed: Long): Boolean = seed in MIN_SEED..MAX_SEED

    fun randomSeed(): Long = (System.currentTimeMillis() % MAX_SEED).coerceAtLeast(1L)

    /** Pick [count] items in a fixed pseudo-random order. */
    fun <T> pick(items: List<T>, count: Int, random: java.util.Random): List<T> {
        val copy = items.toMutableList()
        for (i in copy.indices.reversed()) {
            val j = random.nextInt(i + 1)
            val swap = copy[i]
            copy[i] = copy[j]
            copy[j] = swap
        }
        return copy.take(count)
    }

    fun generate(pool: Pool, seed: Long): List<Question> {
        require(isValidSeed(seed)) { "Seed must be 1 to 999999" }
        val random = java.util.Random(seed)
        val picked = ArrayList<Question>(pool.examQuestions)
        val sections = pool.sections.sortedBy { it.code }
        for (section in sections) {
            val inSection = pool.questions
                .filter { it.id.startsWith(section.code) }
                .sortedBy { it.id }
            if (inSection.isEmpty()) continue
            val want = section.examQuestions.coerceAtMost(inSection.size)
            picked += pick(inSection, want, random)
        }
        val short = pool.examQuestions - picked.size
        if (short > 0) {
            val used = picked.map { it.id }.toSet()
            val spare = pool.questions.filterNot { it.id in used }.sortedBy { it.id }
            picked += pick(spare, short.coerceAtMost(spare.size), random)
        }
        return picked
    }

    /** A fixed shuffled walk through the whole pool for endless practice. */
    fun practiceOrder(pool: Pool, seed: Long): List<Question> {
        require(isValidSeed(seed)) { "Seed must be 1 to 999999" }
        return pick(pool.questions.sortedBy { it.id }, pool.questions.size, java.util.Random(seed))
    }

    fun sectionOf(question: Question, pool: Pool): String =
        pool.sections.firstOrNull { question.id.startsWith(it.code) }?.code ?: ""
}
