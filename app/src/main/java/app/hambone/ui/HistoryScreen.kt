package app.hambone.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hambone.AppViewModel
import app.hambone.data.HistoryEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Saved tests and practice drills, one list per operator. */
@Composable
fun HistoryScreen(vm: AppViewModel) {
    val entries = vm.history
    val exams = entries.filter { it.isExam }
    val drills = entries.filterNot { it.isExam }
    var askClear by remember { mutableStateOf(false) }
    val dateFormat = remember { SimpleDateFormat("MMM d, yyyy HH:mm", Locale.US) }

    PageColumn {
        BackRow(title = "Progress", onBack = { vm.openHome() }, backLabel = "Home")
        Text(
            vm.profile.display,
            style = MaterialTheme.typography.titleMedium,
            color = Paper,
        )

        if (entries.isEmpty()) {
            Panel {
                Text("No finished work yet", style = MaterialTheme.typography.titleMedium, color = Amber)
                Text(
                    "Finish a mock exam or end a practice drill and it is saved here for " +
                        "this operator. Everything stays on this phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Panel {
                Text("Summary", style = MaterialTheme.typography.titleMedium, color = Amber)
                if (exams.isNotEmpty()) {
                    val best = exams.maxOf { it.percent }
                    val average = exams.sumOf { it.percent } / exams.size
                    KeyValueLine("Mock exams finished", exams.size.toString())
                    KeyValueLine("Passed", exams.count { it.passed }.toString())
                    KeyValueLine("Best score", "$best%")
                    KeyValueLine("Average score", "$average%")
                }
                if (drills.isNotEmpty()) {
                    val hits = drills.sumOf { it.hits }
                    val misses = drills.sumOf { it.misses }
                    val asked = hits + misses
                    KeyValueLine("Practice drills", drills.size.toString())
                    KeyValueLine(
                        "Practice accuracy",
                        if (asked == 0) "-" else "${hits * 100 / asked}% of $asked",
                    )
                }
            }

            Text("Recent", style = MaterialTheme.typography.titleMedium, color = Paper)
            entries.take(MAX_SHOWN).forEach { entry -> HistoryRow(entry, dateFormat) }
            if (entries.size > MAX_SHOWN) {
                Text(
                    "Showing the newest $MAX_SHOWN of ${entries.size} records.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
            }

            OutlinedButton(onClick = { askClear = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Clear this operator's history")
            }
        }
        Spacer(Modifier.height(14.dp))
    }

    if (askClear) {
        AlertDialog(
            onDismissRequest = { askClear = false },
            title = { Text("Clear the history?") },
            text = { Text("Every saved test and drill for ${vm.profile.display} is deleted from this phone. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    askClear = false
                    vm.clearHistory()
                }) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { askClear = false }) { Text("Keep") }
            },
        )
    }
}

@Composable
private fun HistoryRow(entry: HistoryEntry, dateFormat: SimpleDateFormat) {
    val accent = when {
        !entry.isExam -> Amber
        entry.passed -> Mint
        else -> Coral
    }
    val headline = if (entry.isExam) {
        "${entry.score} of ${entry.total}  ·  ${if (entry.passed) "PASS" else "NOT PASSED"}"
    } else {
        "${entry.hits} hits, ${entry.misses} misses  ·  ${entry.percent}%"
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    (if (entry.isExam) "Mock exam" else "Practice") + "  ·  " + entry.licenseClass,
                    style = MaterialTheme.typography.titleMedium,
                    color = Paper,
                    modifier = Modifier.weight(1f),
                )
                StatusChip(if (entry.isExam) "${entry.percent}%" else "Drill", accent)
            }
            Text(
                headline,
                style = MaterialTheme.typography.bodyLarge,
                color = accent,
            )
            Text(
                dateFormat.format(Date(entry.at)) + "  ·  seed " + entry.seed,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
            val detail = buildString {
                append("Took ").append(clockText(entry.usedSeconds))
                if (entry.limitSeconds > 0) {
                    append(" of ").append(entry.limitSeconds / 60).append(" min")
                }
                if (entry.timedOut) append("  ·  clock ran out")
                append("  ·  ").append(entry.poolName)
            }
            Text(
                detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
        }
    }
}

private const val MAX_SHOWN = 40
