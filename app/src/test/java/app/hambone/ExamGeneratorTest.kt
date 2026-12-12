package app.hambone

import app.hambone.data.ExamGenerator
import app.hambone.data.Pool
import app.hambone.data.PoolDates
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Date

class ExamGeneratorTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun pool(id: String): Pool {
        val file = File("src/main/assets/pools/pools/$id.json")
        assertTrue("missing pool file $file", file.exists())
        return json.decodeFromString(Pool.serializer(), file.readText())
    }

    @Test
    fun technicianPoolShapeMatchesTheOfficialExam() {
        val pool = pool("technician-2026-2030")
        assertEquals(409, pool.questions.size)
        assertEquals(35, pool.sections.sumOf { it.examQuestions })
        assertEquals(26, pool.passingScore)
        val exam = ExamGenerator.generate(pool, 123456)
        assertEquals(35, exam.size)
        assertEquals(35, exam.map { it.id }.toSet().size)
        pool.sections.forEach { section ->
            assertEquals(
                "section ${section.code}",
                section.examQuestions,
                exam.count { it.id.startsWith(section.code) },
            )
        }
        assertTrue(exam.all { it.answers.size == 4 && it.correct in 0..3 })
    }

    @Test
    fun generalAndExtraPoolsMatchTheOfficialExam() {
        val general = ExamGenerator.generate(pool("general-2023-2027"), 7)
        assertEquals(35, general.size)
        assertEquals(35, general.map { it.id }.toSet().size)

        val extraPool = pool("extra-2024-2028")
        val extra = ExamGenerator.generate(extraPool, 7)
        assertEquals(50, extra.size)
        assertEquals(50, extra.map { it.id }.toSet().size)
        assertEquals(37, extraPool.passingScore)
        assertEquals(50, extraPool.sections.sumOf { it.examQuestions })
    }

    @Test
    fun sameSeedSamePoolGivesTheSameTest() {
        val pool = pool("technician-2026-2030")
        val first = ExamGenerator.generate(pool, 424242)
        val second = ExamGenerator.generate(pool, 424242)
        assertEquals(first.map { it.id }, second.map { it.id })
    }

    @Test
    fun differentSeedsGiveDifferentTests() {
        val pool = pool("general-2023-2027")
        val one = ExamGenerator.generate(pool, 111111)
        val two = ExamGenerator.generate(pool, 111112)
        assertNotEquals(one.map { it.id }, two.map { it.id })
    }

    @Test
    fun seedMustBeOneToSixDigits() {
        assertTrue(ExamGenerator.isValidSeed(1))
        assertTrue(ExamGenerator.isValidSeed(999999))
        assertFalse(ExamGenerator.isValidSeed(0))
        assertFalse(ExamGenerator.isValidSeed(1000000))
        assertFalse(ExamGenerator.isValidSeed(-5))
    }

    @Test
    fun poolValidityWindowsAreInTheFutureOrCurrent() {
        val tech = pool("technician-2026-2030")
        val techNow = PoolDates.status(tech.validFrom, tech.validUntil, Date())
        assertFalse("technician pool should be valid in 2026", techNow.expired)
        val extra = pool("extra-2024-2028")
        assertFalse(PoolDates.status(extra.validFrom, extra.validUntil, Date()).expired)
    }

    @Test
    fun figureQuestionsPointAtAnInstalledFigure() {
        val expected = mapOf(
            "technician-2026-2030" to 3,
            "general-2023-2027" to 1,
            "extra-2024-2028" to 10,
        )
        expected.forEach { (id, count) ->
            val pool = pool(id)
            assertEquals("$id figure count", count, pool.figures.size)
            val used = pool.questions.mapNotNull { it.figure }.toSet()
            assertEquals("$id figures in use", count, used.size)
            used.forEach { name ->
                assertTrue("$id: figure $name is not in the pool index", pool.figures.containsKey(name))
                val file = File("src/main/assets/pools/" + pool.figures[name])
                assertTrue("$id: figure file $file is missing", file.exists())
                assertTrue("$id: figure file $file is empty", file.length() > 1000)
            }
            // A question that names a figure must carry that figure.
            val namesFigure = Regex("\\bFigures? [A-Z][0-9]?-[0-9]")
            pool.questions.filter { namesFigure.containsMatchIn(it.question) }.forEach { q ->
                assertTrue("${q.id} names a figure but has none", q.figure != null)
            }
        }
    }
}
