package app.hambone.print

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import app.hambone.data.Profile
import app.hambone.data.Question
import app.hambone.data.fullNameFromFcc
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class PaperKind { TEST, ANSWER_KEY }

/** Everything the printed pages need. */
data class PrintRequest(
    val licenseClass: String,
    val poolName: String,
    val seed: Long,
    val questions: List<Question>,
    val answers: List<Int?>,
    val finished: Boolean,
    val score: Int,
    val passingScore: Int,
    val passed: Boolean,
    val profile: Profile,
    val figures: Map<String, File>,
    val kind: PaperKind,
    /** Minutes allowed for the test, printed on the cover. 0 means no clock. */
    val limitMinutes: Int = 0,
    val date: Date = Date(),
)

private sealed interface Item {
    data class Text(
        val x: Float,
        val y: Float,
        val text: String,
        val size: Float,
        val bold: Boolean = false,
        val color: Int = Color.BLACK,
    ) : Item

    data class Image(val file: File, val x: Float, val y: Float, val width: Float, val height: Float) : Item
    data class Rule(
        val x0: Float,
        val x1: Float,
        val y: Float,
        val width: Float = 0.6f,
        val color: Int = Color.LTGRAY,
    ) : Item
    data class Rect(val x: Float, val y: Float, val width: Float, val height: Float, val stroke: Float = 0.8f) : Item
}

private class Page(val isKey: Boolean = false, val items: MutableList<Item> = mutableListOf())

/**
 * A fully laid out print job: header and footer on every page, then the
 * question booklet or the instructor answer key.
 */
class ExamPaper private constructor(
    val title: String,
    private val width: Float,
    private val height: Float,
    private val margin: Float,
    private val headerLines: List<String>,
    private val footerLines: List<String>,
    private val keyHeaderLines: List<String>,
    private val keyFooterLines: List<String>,
    private val seed: Long,
    private val pages: List<Page>,
) {

    val pageCount: Int get() = pages.size

    fun pdfDocument(): PdfDocument {
        val document = PdfDocument()
        pages.forEachIndexed { index, page ->
            val info = PdfDocument.PageInfo.Builder(width.toInt(), height.toInt(), index + 1).create()
            val pdfPage = document.startPage(info)
            drawPage(pdfPage.canvas, page, index + 1)
            document.finishPage(pdfPage)
        }
        return document
    }

    private fun drawPage(canvas: Canvas, page: Page, number: Int) {
        canvas.drawColor(Color.WHITE)
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
        val grey = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.DKGRAY }

        var y = margin - 12f
        text.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        text.textSize = 13f
        canvas.drawText("HAM BONE", margin, y, text)
        text.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        text.textSize = 8.5f
        grey.textSize = 8.5f
        canvas.drawText("Amateur radio practice examination", margin, y + 11f, grey)

        val pageLabel = "Page $number of $pageCount"
        val labelWidth = text.measureText(pageLabel)
        canvas.drawText(pageLabel, width - margin - labelWidth, y, text)

        // The answer key pages carry their own subject line, even when they
        // are printed inside the test job.
        val lines = if (page.isKey) keyHeaderLines else headerLines
        val foot = if (page.isKey) keyFooterLines else footerLines
        var lineY = y + 24f
        for (line in lines) {
            canvas.drawText(line, margin, lineY, grey)
            lineY += 11f
        }
        val rule = Paint().apply { color = Color.LTGRAY; strokeWidth = 0.8f }
        canvas.drawLine(margin, lineY - 3f, width - margin, lineY - 3f, rule)

        for (item in page.items) {
            when (item) {
                is Item.Text -> {
                    text.color = item.color
                    text.typeface = Typeface.create(
                        "sans-serif",
                        if (item.bold) Typeface.BOLD else Typeface.NORMAL,
                    )
                    text.textSize = item.size
                    canvas.drawText(item.text, item.x, item.y, text)
                }
                is Item.Image -> {
                    runCatching {
                        val bitmap = BitmapFactory.decodeFile(item.file.path) ?: return@runCatching
                        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
                        canvas.drawBitmap(
                            bitmap,
                            android.graphics.Rect(0, 0, bitmap.width, bitmap.height),
                            android.graphics.RectF(item.x, item.y, item.x + item.width, item.y + item.height),
                            paint,
                        )
                        bitmap.recycle()
                    }
                }
                is Item.Rule -> {
                    val paint = Paint().apply { color = item.color; strokeWidth = item.width }
                    canvas.drawLine(item.x0, item.y, item.x1, item.y, paint)
                }
                is Item.Rect -> {
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.DKGRAY
                        style = Paint.Style.STROKE
                        strokeWidth = item.stroke
                    }
                    canvas.drawRect(item.x, item.y, item.x + item.width, item.y + item.height, paint)
                }
            }
        }

        val footerY = height - margin + 18f
        canvas.drawLine(margin, footerY - 12f, width - margin, footerY - 12f, rule)
        grey.textSize = 8.5f
        canvas.drawText(foot.joinToString("   |   "), margin, footerY, grey)
        val right = "Seed $seed"
        val rightWidth = grey.measureText(right)
        canvas.drawText(right, width - margin - rightWidth, footerY, grey)
    }

    /** Lay a paper out for the given sheet size. */
    class Builder(
        private val media: PrintAttributes.MediaSize?,
        private val request: PrintRequest,
    ) {
        private val width: Float =
            if (media == null) 595f else (media.widthMils / 1000f) * 72f
        private val height: Float =
            if (media == null) 842f else (media.heightMils / 1000f) * 72f
        private val margin: Float = if (width < 560f) 36f else 48f
        private val contentWidth: Float = width - margin * 2

        private val pages = mutableListOf<Page>()
        /** Shrinks a figure when a question would otherwise run past a page. */
        private var figureScale = 1f
        private var isKeyPage = request.kind == PaperKind.ANSWER_KEY
        private var page = Page(isKeyPage)
        private var y = 0f
        private val measure = Paint(Paint.ANTI_ALIAS_FLAG)

        private val dateText = SimpleDateFormat("MMM d, yyyy", Locale.US).format(request.date)

        private val headerSpace: Float = margin + 54f

        init {
            pages += page
            y = headerSpace
        }

        private fun newPage() {
            page = Page(isKeyPage)
            pages += page
            y = headerSpace
        }

        private fun bottomLimit(): Float = height - margin - 8f

        private fun ensure(space: Float) {
            if (y + space > bottomLimit()) newPage()
        }

        private fun wrap(text: String, size: Float, bold: Boolean, maxWidth: Float): List<String> {
            measure.typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            measure.textSize = size
            val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) return listOf("")
            val lines = mutableListOf<String>()
            var current = StringBuilder()
            for (word in words) {
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (measure.measureText(candidate) <= maxWidth) {
                    current = StringBuilder(candidate)
                } else {
                    if (current.isNotEmpty()) lines += current.toString()
                    var rest = word
                    while (measure.measureText(rest) > maxWidth && rest.length > 1) {
                        var cut = rest.length
                        while (cut > 1 && measure.measureText(rest.substring(0, cut)) > maxWidth) cut--
                        lines += rest.substring(0, cut)
                        rest = rest.substring(cut)
                    }
                    current = StringBuilder(rest)
                }
            }
            if (current.isNotEmpty()) lines += current.toString()
            return lines
        }

        private fun write(
            text: String,
            size: Float,
            bold: Boolean = false,
            indent: Float = 0f,
            spaceAfter: Float = 2f,
            color: Int = Color.BLACK,
        ) {
            val lines = wrap(text, size, bold, contentWidth - indent)
            for (line in lines) {
                ensure(size + 2f)
                page.items += Item.Text(margin + indent, y + size, line, size, bold, color)
                y += size * 1.3f
            }
            y += spaceAfter
        }

        private fun rule(spaceBefore: Float = 2f, spaceAfter: Float = 4f) {
            ensure(spaceBefore + spaceAfter + 1f)
            y += spaceBefore
            page.items += Item.Rule(margin, width - margin, y)
            y += spaceAfter
        }

        /** The file and the drawn size of a question figure, or null. */
        private fun figureSize(question: Question): Pair<File, Pair<Float, Float>>? {
            val name = question.figure ?: return null
            val file = request.figures[name] ?: return null
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            runCatching { BitmapFactory.decodeFile(file.path, options) }
            val sourceWidth = options.outWidth
            val sourceHeight = options.outHeight
            if (sourceWidth <= 0 || sourceHeight <= 0) return null
            var drawWidth = contentWidth * 0.82f
            var drawHeight = drawWidth * sourceHeight / sourceWidth
            val maxHeight = 210f
            if (drawHeight > maxHeight) {
                drawHeight = maxHeight
                drawWidth = drawHeight * sourceWidth / sourceHeight
            }
            return file to (drawWidth to drawHeight)
        }

        private fun figure(question: Question) {
            val (file, size) = figureSize(question) ?: return
            val drawWidth = size.first * figureScale
            val drawHeight = size.second * figureScale
            ensure(drawHeight + 10f)
            val x = margin + (contentWidth - drawWidth) / 2f
            page.items += Item.Image(file, x, y, drawWidth, drawHeight)
            y += drawHeight + 6f
        }

        private fun answerHeight(prefix: String, text: String, size: Float, bold: Boolean): Float {
            measure.typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            measure.textSize = size
            val indent = measure.measureText(prefix)
            val lines = wrap(text, size, bold, contentWidth - indent).size
            return lines * size * 1.3f + 1f
        }

        /** Height of one whole question: number, text, figure and four answers. */
        private fun questionHeight(question: Question, index: Int, scale: Float = 1f): Float {
            var total = 10.5f * 1.3f + 1f
            total += wrap(question.question, 10.5f, false, contentWidth).size * 10.5f * 1.3f + 3f
            figureSize(question)?.let { (_, size) -> total += size.second * scale + 6f }
            question.answers.forEachIndexed { choiceIndex, answer ->
                val letter = ('A'.code + choiceIndex).toChar()
                val bold = request.finished && request.answers.getOrNull(index) == choiceIndex
                total += answerHeight("[   ]  $letter.  ", answer, 10f, bold)
            }
            return total + 7f
        }

        /**
         * Keep a question, its figure and its four answers on one page. If the
         * whole block does not fit in the space left, start a new page first.
         * A block taller than a full page cannot fit anywhere, so it starts at
         * the top of a fresh page and flows from there.
         */
        private fun keepQuestionTogether(question: Question, index: Int) {
            val fullPage = bottomLimit() - headerSpace
            figureScale = 1f
            val block = questionHeight(question, index)
            if (block <= fullPage) {
                if (y + block > bottomLimit()) newPage()
                return
            }
            // The question is taller than a page. Shrink its figure so the
            // question and its answers still share one page.
            val figureHeight = figureSize(question)?.second?.second ?: 0f
            if (figureHeight > 0f) {
                val withoutFigure = block - figureHeight
                val room = fullPage - withoutFigure
                if (room > 0f) {
                    val scale = (room / figureHeight).coerceIn(0.3f, 1f)
                    val shrunk = questionHeight(question, index, scale)
                    if (shrunk <= fullPage) {
                        figureScale = scale
                        if (y + shrunk > bottomLimit()) newPage()
                        return
                    }
                }
            }
            figureScale = 1f
            if (y > headerSpace + 0.5f) newPage()
        }

        private fun headerLines(subject: String): List<String> {
            val name = applicantName()
            val call = request.profile.call.trim()
            val applicant = when {
                name.startsWith("___") -> "Applicant: ______________________________"
                call.isBlank() -> "Applicant: $name"
                else -> "Applicant: $name  $call"
            }
            return listOf(
                "Test: ${request.licenseClass} Class (${request.poolName})  |  Subject: $subject",
                "Seed: ${request.seed}  |  Date: $dateText  |  ${request.questions.size} questions, ${request.passingScore} correct to pass",
                applicant,
            )
        }

        private fun subjectFor(isKey: Boolean): String = when {
            isKey || request.kind == PaperKind.ANSWER_KEY -> "INSTRUCTOR ANSWER KEY"
            request.finished -> "COMPLETED TEST"
            else -> "TEST BOOKLET"
        }

        private fun footerLines(isKey: Boolean): List<String> =
            listOf("Ham Bone", "${request.licenseClass} Class", if (isKey || request.kind == PaperKind.ANSWER_KEY) "Answer key" else "Seed ${request.seed}")

        /** A page with one centred line, used to separate the test from the key. */
        private fun blankPage() {
            newPage()
            val note = "This page intentionally left blank"
            measure.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            measure.textSize = 14f
            val noteWidth = measure.measureText(note)
            page.items += Item.Text(
                x = margin + (contentWidth - noteWidth) / 2f,
                y = height / 2f,
                text = note,
                size = 14f,
                bold = true,
                color = Color.DKGRAY,
            )
        }

        private fun writeCentered(
            text: String,
            size: Float,
            bold: Boolean = false,
            color: Int = Color.BLACK,
            spaceAfter: Float = 2f,
        ) {
            measure.typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            measure.textSize = size
            val textWidth = measure.measureText(text)
            ensure(size + 2f)
            page.items += Item.Text(margin + (contentWidth - textWidth) / 2f, y + size, text, size, bold, color)
            y += size * 1.3f + spaceAfter
        }

        /** One line of the cover form: a small label on the left, the value beside it. */
        private fun detailRow(label: String, value: String) {
            val labelWidth = 96f
            val lines = wrap(value, 11f, false, contentWidth - labelWidth - 24f)
            val rowHeight = maxOf(19f, lines.size * 13.5f + 5f)
            ensure(rowHeight)
            page.items += Item.Text(
                margin + 12f,
                y + 12f,
                label.uppercase(Locale.US),
                8.5f,
                bold = true,
                color = Color.DKGRAY,
            )
            lines.forEachIndexed { index, line ->
                page.items += Item.Text(margin + labelWidth + 12f, y + 12f + index * 13.5f, line, 11f)
            }
            y += rowHeight
        }

        /** The applicant's full name, from the FCC record when the typed name is short. */
        private fun applicantName(): String {
            val typed = request.profile.name.trim()
            val licensed = fullNameFromFcc(request.profile.licenseeName)
            return when {
                typed.isBlank() -> licensed.ifBlank { "______________________________" }
                typed.contains(" ") -> typed
                licensed.isNotBlank() -> licensed
                else -> typed
            }
        }

        /**
         * The call sign with its class and date. A licence that expired less
         * than two years ago can still be renewed, so the cover says so.
         */
        private fun callDetail(): String {
            val call = request.profile.call.trim().uppercase(Locale.US)
            if (call.isBlank()) return "None on record"
            val parts = mutableListOf(call)
            request.profile.licenseClass.trim().takeIf { it.isNotBlank() }?.let { parts += it }
            val end = parseAnyDate(request.profile.expires)
            if (end == null) {
                request.profile.status.trim().takeIf { it.isNotBlank() }?.let { parts += it }
                return parts.joinToString("  ·  ")
            }
            val shown = SimpleDateFormat("MMM d, yyyy", Locale.US).format(end)
            val grace = Calendar.getInstance(Locale.US).apply {
                time = end
                add(Calendar.YEAR, 2)
            }.time
            when {
                !request.date.after(end) -> parts += "expires $shown"
                request.date.before(grace) ->
                    parts += "expired $shown, within the 2 year renewal period"
                else -> parts += "expired $shown, outside the 2 year renewal period"
            }
            return parts.joinToString("  ·  ")
        }

        private fun parseAnyDate(raw: String): Date? {
            val text = raw.trim()
            if (text.isBlank()) return null
            val patterns = listOf(
                "yyyy-MM-dd",
                "MM/dd/yyyy",
                "yyyy/MM/dd",
                "MM-dd-yyyy",
                "yyyy-MM-dd'T'HH:mm:ss",
            )
            for (pattern in patterns) {
                val parsed = runCatching {
                    SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(text)
                }.getOrNull()
                if (parsed != null) return parsed
            }
            return null
        }

        /** Three Volunteer Examiners sign at the bottom left of the cover. */
        private fun examinerBlock(top: Float) {
            val lineEnd = margin + contentWidth * 0.64f
            page.items += Item.Text(margin, top + 9f, "VOLUNTEER EXAMINERS", 9f, bold = true, color = Color.DKGRAY)
            page.items += Item.Rule(margin, lineEnd, top + 13f, 0.7f, Color.BLACK)
            for (index in 1..3) {
                val base = top + 31f + (index - 1) * 21f
                page.items += Item.Text(margin, base, "VE $index", 9.5f, bold = true)
                page.items += Item.Rule(margin + 32f, lineEnd - 96f, base + 2f, 0.7f, Color.BLACK)
                page.items += Item.Text(lineEnd - 92f, base, "VE ID", 8.5f, color = Color.DKGRAY)
                page.items += Item.Rule(lineEnd - 66f, lineEnd, base + 2f, 0.7f, Color.BLACK)
            }
        }

        /** Front cover: who sits the test, when, which test, and the rules. */
        private fun coverSheet() {
            writeCentered("HAM BONE", 10f, bold = true, color = Color.DKGRAY, spaceAfter = 8f)
            writeCentered(
                "${request.licenseClass.uppercase(Locale.US)} CLASS EXAMINATION",
                24f,
                bold = true,
                spaceAfter = 4f,
            )
            writeCentered("Amateur radio practice test", 11.5f, color = Color.DKGRAY, spaceAfter = 16f)

            val boxTop = y
            y += 8f
            detailRow("Applicant", applicantName())
            detailRow("Call sign", callDetail())
            detailRow("Date", dateText)
            detailRow("Test", "${request.licenseClass} Class, ${request.poolName}")
            detailRow("Seed", request.seed.toString())
            detailRow("Questions", "${request.questions.size}, ${request.passingScore} correct to pass")
            detailRow(
                "Time allowed",
                if (request.limitMinutes > 0) "${request.limitMinutes} minutes" else "No set limit",
            )
            y += 6f
            page.items += Item.Rect(margin, boxTop, contentWidth, y - boxTop, 0.9f)

            y += 16f
            write("RULES FOR THE CANDIDATE", 10f, bold = true, color = Color.DKGRAY, spaceAfter = 6f)
            val rules = listOf(
                "Do not open this booklet and do not start until the Volunteer Examiner tells you to begin.",
                "Write your name and call sign on this cover sheet.",
                "Mark one answer for each question. Only one answer is correct.",
                "Do not write in the margins. Use the blank page after this sheet for scratch work.",
                "No notes, books, or electronic devices unless the Volunteer Examiner allows them.",
                "Stop when the Volunteer Examiner says the time is up, and hand in the whole booklet.",
                "The pass mark is ${request.passingScore} correct answers out of ${request.questions.size}.",
            )
            rules.forEachIndexed { index, rule ->
                write("${index + 1}.  $rule", 10f, spaceAfter = 4f)
            }

            // Signature lines sit right above the examiner block, both at the foot of the page.
            val blockHeight = 92f
            val veTop = maxOf(y + 62f, bottomLimit() - blockHeight)
            page.items += Item.Text(
                margin,
                veTop - 42f,
                "Candidate signature:  ______________________________",
                10f,
            )
            page.items += Item.Text(
                margin,
                veTop - 22f,
                "Start time:  __________        Finish time:  __________",
                10f,
            )
            examinerBlock(veTop)
            y = veTop + blockHeight
        }

        /** A blank sheet for scratch work, then the test starts on its own page. */
        private fun blankSheet() {
            newPage()
            newPage()
        }

        fun build(): ExamPaper {
            if (request.kind == PaperKind.ANSWER_KEY) {
                answerKey()
            } else {
                coverSheet()
                blankSheet()
                booklet()
                // A blank test carries its own answer key for the instructor,
                // after a page that separates the two parts.
                if (!request.finished) {
                    blankPage()
                    isKeyPage = true
                    newPage()
                    answerKey()
                }
            }
            if (page.items.isEmpty()) {
                write("No questions.", 11f)
            }
            return ExamPaper(
                title = "HamBone-${request.licenseClass}-seed${request.seed}-${request.kind.name.lowercase()}",
                width = width,
                height = height,
                margin = margin,
                headerLines = headerLines(subjectFor(false)),
                footerLines = footerLines(false),
                keyHeaderLines = headerLines(subjectFor(true)),
                keyFooterLines = footerLines(true),
                seed = request.seed,
                pages = pages,
            )
        }

        private fun booklet() {
            write(
                "${request.licenseClass} Class examination",
                18f,
                bold = true,
                spaceAfter = 2f,
            )
            if (request.finished) {
                val pct = if (request.questions.isEmpty()) 0 else request.score * 100 / request.questions.size
                write(
                    "Result: ${request.score} of ${request.questions.size} correct ($pct%) - " +
                        if (request.passed) "PASS" else "NOT PASSED",
                    11f,
                    bold = true,
                    spaceAfter = 4f,
                )
            } else {
                write(
                    "Do not write in the margins. Mark one answer for each question. " +
                        "The instructor answer key for this same seed follows after the " +
                        "blank page at the end of this booklet.",
                    10f,
                    spaceAfter = 4f,
                )
            }
            rule(spaceBefore = 0f, spaceAfter = 8f)

            request.questions.forEachIndexed { index, question ->
                keepQuestionTogether(question, index)
                write("${index + 1}.  ${question.id}", 10.5f, bold = true, spaceAfter = 1f)
                write(question.question, 10.5f, spaceAfter = 3f)
                figure(question)
                question.answers.forEachIndexed { choiceIndex, answer ->
                    val letter = ('A'.code + choiceIndex).toChar()
                    val chosen = request.answers.getOrNull(index) == choiceIndex
                    val box = if (request.finished && chosen) "[ X ]" else "[   ]"
                    hanging("$box  $letter.  ", answer, 10f, bold = chosen)
                }
                y += 7f
            }
        }

        private fun hanging(prefix: String, text: String, size: Float, bold: Boolean = false) {
            measure.typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            measure.textSize = size
            val indent = measure.measureText(prefix)
            val lines = wrap(text, size, bold, contentWidth - indent)
            lines.forEachIndexed { i, line ->
                ensure(size + 2f)
                if (i == 0) {
                    page.items += Item.Text(margin, y + size, prefix + line, size, bold)
                } else {
                    page.items += Item.Text(margin + indent, y + size, line, size, bold)
                }
                y += size * 1.3f
            }
            y += 1f
        }

        private fun answerKey() {
            write(
                "${request.licenseClass} Class instructor answer key",
                18f,
                bold = true,
                spaceAfter = 3f,
            )
            if (request.finished) {
                val pct = if (request.questions.isEmpty()) 0 else request.score * 100 / request.questions.size
                write(
                    "Candidate: ${request.profile.display}   Score: ${request.score} / ${request.questions.size} " +
                        "($pct%)   Needed: ${request.passingScore}   Result: ${if (request.passed) "PASS" else "NOT PASSED"}",
                    10.5f,
                    bold = true,
                    spaceAfter = 4f,
                )
            } else {
                write(
                    "Blank test - no candidate answers yet. Grade the printed test against the Key column.",
                    10.5f,
                    spaceAfter = 4f,
                )
            }
            write(
                "Key: A-D is the correct answer. The whole key is on this page. " +
                    "Seed ${request.seed}, printed $dateText.",
                8.5f,
                color = Color.DKGRAY,
                spaceAfter = 2f,
            )
            rule(spaceBefore = 0f, spaceAfter = 6f)

            keyTable(top = y)
        }

        private fun letterFor(index: Int): Char = ('A'.code + index).toChar()

        /** One entry of the key: number, ID, correct letter, then the answer text. */
        private class KeyRow(val head: String, val answer: List<String>, val size: Float) {
            val height: Float get() = size * 1.25f + answer.size * size * 1.15f + 2.5f
        }

        private fun keyRows(size: Float, columnWidth: Float): List<KeyRow> =
            request.questions.mapIndexed { index, question ->
                val head = buildString {
                    append(index + 1).append(".  ").append(question.id).append("   ")
                    append(letterFor(question.correct))
                    if (request.finished) {
                        val chosen = request.answers.getOrNull(index)
                        append("   you: ")
                        append(if (chosen == null) "-" else letterFor(chosen).toString())
                    }
                }
                val answer = wrap(
                    question.answers.getOrElse(question.correct) { "" },
                    size,
                    false,
                    columnWidth,
                )
                KeyRow(head, answer, size)
            }

        /**
         * Lay the key out in two columns, so that a 50 question key fits on one
         * page. The type shrinks until it fits. If even the smallest size does
         * not fit, the key carries on at the top of the next page instead of
         * running off the bottom.
         */
        private fun keyTable(top: Float) {
            val gap = 14f
            val columnWidth = (contentWidth - gap) / 2f
            val available = bottomLimit() - top

            var size = 0f
            var rows: List<KeyRow> = emptyList()
            for (candidate in listOf(8f, 7.5f, 7f, 6.5f, 6f, 5.5f)) {
                val laid = keyRows(candidate, columnWidth)
                val perColumn = (laid.size + 1) / 2
                val tallest = maxOf(
                    laid.take(perColumn).sumOf { it.height.toDouble() }.toFloat(),
                    laid.drop(perColumn).sumOf { it.height.toDouble() }.toFloat(),
                )
                if (tallest <= available) {
                    size = candidate
                    rows = laid
                    break
                }
            }
            if (size == 0f) {
                size = 5.5f
                rows = keyRows(size, columnWidth)
            }

            val bottom = bottomLimit()
            var column = 0
            var columnTop = top
            var x = margin
            var rowY = top
            for (row in rows) {
                if (rowY + row.height > bottom) {
                    column++
                    if (column > 1) {
                        newPage()
                        column = 0
                        columnTop = headerSpace
                    }
                    rowY = columnTop
                    x = margin + column * (columnWidth + gap)
                }
                page.items += Item.Text(x, rowY + size, row.head, size, bold = true)
                var lineY = rowY + size * 1.25f
                for (line in row.answer) {
                    page.items += Item.Text(x, lineY + size, line, size)
                    lineY += size * 1.15f
                }
                rowY += row.height
            }
            y = rowY
        }
    }
}

/** Print adapter that renders [ExamPaper] pages through the Android print service. */
class ExamPrintAdapter(
    private val builder: (PrintAttributes?) -> ExamPaper,
) : PrintDocumentAdapter() {

    private var attributes: PrintAttributes? = null

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?,
    ) {
        attributes = newAttributes
        val paper = builder(newAttributes)
        val info = PrintDocumentInfo.Builder(paper.title)
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(paper.pageCount)
            .build()
        callback.onLayoutFinished(info, oldAttributes != newAttributes)
    }

    override fun onWrite(
        pages: Array<out PageRange>?,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback,
    ) {
        try {
            val paper = builder(attributes)
            val document = paper.pdfDocument()
            ParcelFileDescriptor.AutoCloseOutputStream(destination).use { output ->
                document.writeTo(output)
            }
            document.close()
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: Exception) {
            callback.onWriteFailed(e.message ?: "Could not write the document")
        }
    }
}

/** Send a test booklet or answer key to the Android print service. */
object ExamPrinter {

    fun print(context: Context, request: PrintRequest) {
        val printManager = context.getSystemService(PrintManager::class.java) ?: return
        val jobName = "HamBone ${request.licenseClass} seed ${request.seed} " +
            if (request.kind == PaperKind.ANSWER_KEY) "answer key" else "test"
        val attributes = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
        printManager.print(
            jobName,
            ExamPrintAdapter { incoming -> ExamPaper.Builder(incoming?.mediaSize ?: PrintAttributes.MediaSize.ISO_A4, request).build() },
            attributes,
        )
    }
}
