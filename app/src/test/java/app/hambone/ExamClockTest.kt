package app.hambone

import app.hambone.data.ExamSession
import app.hambone.data.Question
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamClockTest {

    private val start = 1_700_000_000_000L

    private fun session(limitSeconds: Int) = ExamSession(
        poolId = "technician-2026-2030",
        licenseClass = "Technician",
        poolName = "Technician 2026\u20132030",
        validUntil = "2030-06-30",
        passingScore = 26,
        seed = 123456,
        startedAt = start,
        questions = List(35) { index ->
            Question(
                id = "T1A" + "%02d".format(index),
                question = "Question $index",
                answers = listOf("A", "B", "C", "D"),
                correct = 0,
            )
        },
        limitSeconds = limitSeconds,
    )

    @Test
    fun clockCountsDownFromTheLimit() {
        val exam = session(limitSeconds = 60 * 60)
        assertTrue(exam.hasLimit)
        assertEquals(3600, exam.remainingSeconds(start))
        assertEquals(3535, exam.remainingSeconds(start + 65_000L))
        assertEquals(65, exam.usedSeconds(start + 65_000L))
    }

    @Test
    fun clockStopsAtZeroAndDoesNotGoNegative() {
        val exam = session(limitSeconds = 1800)
        assertEquals(0, exam.remainingSeconds(start + 1800_000L))
        assertEquals(0, exam.remainingSeconds(start + 9999_000L))
    }

    @Test
    fun finishedTestKeepsTheTimeItTook() {
        val finished = session(limitSeconds = 5400).copy(
            finished = true,
            finishedAt = start + 120_000L,
        )
        assertEquals(120, finished.usedSeconds(start + 5_000_000L))
    }

    @Test
    fun noLimitNeverRunsOut() {
        val exam = session(limitSeconds = 0)
        assertFalse(exam.hasLimit)
        assertEquals(600, exam.usedSeconds(start + 600_000L))
    }
}
