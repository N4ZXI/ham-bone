package app.hambone.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hambone.AppViewModel
import app.hambone.data.Question
import app.hambone.print.ExamPrinter
import app.hambone.print.PaperKind
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay

@Composable
private fun AnswerOption(
    letter: Char,
    text: String,
    chosen: Boolean,
    reveal: Boolean,
    correct: Boolean,
    onClick: () -> Unit,
) {
    val container = when {
        reveal && correct -> Mint.copy(alpha = 0.18f)
        reveal && chosen && !correct -> Coral.copy(alpha = 0.18f)
        chosen -> Amber.copy(alpha = 0.16f)
        else -> MaterialTheme.colorScheme.surface
    }
    val border = when {
        reveal && correct -> Mint
        reveal && chosen && !correct -> Coral
        chosen -> Amber
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    }
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        border = BorderStroke(if (chosen || (reveal && correct)) 2.dp else 1.dp, border),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .background(border.copy(alpha = 0.25f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(letter.toString(), fontWeight = FontWeight.Bold, color = Paper, fontSize = 13.sp)
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun AnswerList(
    question: Question,
    chosen: Int?,
    reveal: Boolean,
    onChoose: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        question.answers.forEachIndexed { index, answer ->
            AnswerOption(
                letter = ('A'.code + index).toChar(),
                text = answer,
                chosen = chosen == index,
                reveal = reveal,
                correct = index == question.correct,
                onClick = { onChoose(index) },
            )
        }
    }
}

@Composable
private fun ScoreChip(hits: Int, misses: Int, percent: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        StatusChip("Hits $hits", Mint)
        StatusChip("Misses $misses", Coral)
        StatusChip("$percent%", Amber)
    }
}

@Composable
fun PracticeScreen(vm: AppViewModel) {
    val session = vm.practice ?: return
    val question = session.question
    val reveal = session.answered

    PageColumn {
        BackRow(
            title = "Practice · ${session.licenseClass}",
            onBack = { vm.endPractice() },
            backLabel = "End",
            trailing = { ScoreChip(session.hits, session.misses, session.percent) },
        )
        Text(
            "Question ${session.asked + 1}  ·  ${question.id}  ·  seed ${session.seed}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
        )
        FigureView(vm.figureFor(question.figure))
        Text(question.question, style = MaterialTheme.typography.bodyLarge, color = Paper)
        AnswerList(question, session.chosen, reveal) { vm.choosePractice(it) }

        if (reveal) {
            val right = session.chosen == question.correct
            Panel {
                Text(
                    if (right) "Correct" else "Not correct",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (right) Mint else Coral,
                )
                if (!right) {
                    Text(
                        "Answer: ${('A'.code + question.correct).toChar()}. ${question.answers[question.correct]}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (question.refs.isNotBlank()) {
                    Text(
                        "Reference: ${question.refs}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                    )
                }
            }
            Button(
                onClick = { vm.nextPractice() },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = NavyDeep),
            ) { Text("Next question") }
        } else {
            Text(
                "Pick one answer. The score keeps running until you end the drill.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
        }
        OutlinedButton(onClick = { vm.endPractice() }, modifier = Modifier.fillMaxWidth()) {
            Text("End practice")
        }
    }
}

@Composable
fun ExamScreen(vm: AppViewModel) {
    val exam = vm.exam ?: return
    var index by remember { mutableIntStateOf(0) }
    var askFinish by remember { mutableStateOf(false) }
    val question = exam.questions.getOrNull(index) ?: return
    val chosen = exam.answers.getOrNull(index)
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // One tick a second. At zero the clock closes the test by itself.
    LaunchedEffect(exam.startedAt, exam.limitSeconds, exam.finished) {
        if (exam.finished) return@LaunchedEffect
        while (true) {
            val tick = System.currentTimeMillis()
            now = tick
            if (exam.hasLimit && exam.remainingSeconds(tick) <= 0) {
                vm.finishExam(timedOut = true)
                break
            }
            delay(1000)
        }
    }

    PageColumn {
        BackRow(
            title = "Mock exam · ${exam.licenseClass}",
            onBack = { askFinish = true },
            backLabel = "Leave",
            trailing = {
                val left = exam.remainingSeconds(now)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusChip("${exam.answered} / ${exam.total}", Amber)
                    if (exam.hasLimit) {
                        StatusChip(
                            if (left <= 0) "Time up" else "${clockText(left)} left",
                            if (left <= 300) Coral else Mint,
                        )
                    } else {
                        StatusChip("No clock", Muted)
                    }
                }
            },
        )
        Text(
            "Seed ${exam.seed}  ·  ${exam.poolName}  ·  no scoring until you finish",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
        )
        LinearProgressIndicator(
            progress = { if (exam.total == 0) 0f else exam.answered.toFloat() / exam.total },
            modifier = Modifier.fillMaxWidth(),
            color = Amber,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
        Text(
            "Question ${index + 1} of ${exam.total}  ·  ${question.id}",
            style = MaterialTheme.typography.titleMedium,
            color = Paper,
        )
        FigureView(vm.figureFor(question.figure))
        Text(question.question, style = MaterialTheme.typography.bodyLarge, color = Paper)
        AnswerList(question, chosen, reveal = false) { vm.answerExam(index, it) }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { if (index > 0) index-- },
                enabled = index > 0,
                modifier = Modifier.weight(1f),
            ) { Text("Previous") }
            Button(
                onClick = { if (index < exam.total - 1) index++ else askFinish = true },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = NavyDeep),
            ) { Text(if (index < exam.total - 1) "Next" else "Finish") }
        }
        OutlinedButton(onClick = { askFinish = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Finish test and see score")
        }
        Text(
            exam.questions.getOrNull(index)?.refs?.takeIf { it.isNotBlank() }?.let { "Reference: $it" } ?: "",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
        )
    }

    if (askFinish) {
        val left = exam.total - exam.answered
        AlertDialog(
            onDismissRequest = { askFinish = false },
            title = { Text(if (exam.answered == 0) "Leave the test?" else "Finish the test?") },
            text = {
                Text(
                    when {
                        exam.answered == 0 -> "No answers are marked. Leave without a score?"
                        left > 0 -> "$left question${if (left == 1) "" else "s"} have no answer. Unanswered questions count as wrong."
                        else -> "All ${exam.total} questions are answered. Score the test now?"
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    askFinish = false
                    if (exam.answered == 0) vm.abandonExam() else vm.finishExam()
                }) { Text(if (exam.answered == 0) "Leave" else "Finish") }
            },
            dismissButton = {
                TextButton(onClick = { askFinish = false }) { Text("Keep going") }
            },
        )
    }
}

@Composable
fun ResultScreen(vm: AppViewModel) {
    val exam = vm.exam ?: return
    val context = LocalContext.current
    val percent = if (exam.total == 0) 0 else exam.score * 100 / exam.total

    PageColumn {
        BackRow(title = "Result · ${exam.licenseClass}", onBack = { vm.openHome() }, backLabel = "Home")
        Panel {
            Text(
                if (exam.passed) "PASS" else "NOT PASSED",
                style = MaterialTheme.typography.headlineMedium,
                color = if (exam.passed) Mint else Coral,
            )
            Text(
                "${exam.score} of ${exam.total} correct  ·  $percent%",
                style = MaterialTheme.typography.titleMedium,
                color = Paper,
            )
            Text(
                "${exam.passingScore} correct answers are needed to pass the ${exam.licenseClass} examination.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DividerLine()
            KeyValueLine("Operator", vm.profile.display)
            KeyValueLine("Seed", exam.seed.toString())
            KeyValueLine("Pool", exam.poolName)
            KeyValueLine("Answered", "${exam.answered} of ${exam.total}")
            if (exam.hasLimit) {
                KeyValueLine("Time allowed", "${exam.limitSeconds / 60} minutes")
            }
            KeyValueLine("Time used", clockText(exam.usedSeconds()))
            if (exam.timedOut) {
                Text(
                    "The clock ran out. The test closed itself and questions with no answer count as wrong.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Coral,
                )
            }
        }

        Button(
            onClick = { vm.printRequest(PaperKind.TEST)?.let { ExamPrinter.print(context, it) } },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = NavyDeep),
        ) { Text("Print the completed test") }
        OutlinedButton(
            onClick = { vm.printRequest(PaperKind.ANSWER_KEY)?.let { ExamPrinter.print(context, it) } },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Print the instructor answer key") }
        Text(
            "The header of every page shows the date, seed, test and operator. The answer key " +
                "shows the correct letter, the full answer, and the candidate's marked answer.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
        )

        Text("Review", style = MaterialTheme.typography.titleMedium, color = Paper)
        exam.questions.forEachIndexed { index, question ->
            val answer = exam.answers.getOrNull(index)
            val right = answer == question.correct
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${index + 1}. ${question.id}",
                        style = MaterialTheme.typography.titleMedium,
                        color = Paper,
                        modifier = Modifier.weight(1f),
                    )
                    StatusChip(
                        when {
                            answer == null -> "No answer"
                            right -> "Correct"
                            else -> "Wrong"
                        },
                        when {
                            answer == null -> Muted
                            right -> Mint
                            else -> Coral
                        },
                    )
                }
                Text(question.question, style = MaterialTheme.typography.bodyMedium, color = Paper)
                Text(
                    "Your answer: " + (answer?.let { "${('A'.code + it).toChar()}. ${question.answers[it]}" } ?: "-"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
                if (!right) {
                    Text(
                        "Correct: ${('A'.code + question.correct).toChar()}. ${question.answers[question.correct]}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Mint,
                        fontSize = 12.sp,
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { vm.newTest() },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = NavyDeep),
            ) { Text("New test") }
            OutlinedButton(onClick = { vm.openHome() }, modifier = Modifier.weight(1f)) {
                Text("Home")
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}
