package app.hambone.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hambone.AppViewModel
import app.hambone.BuildConfig
import app.hambone.R
import app.hambone.data.PoolDates
import app.hambone.data.PoolSummary
import app.hambone.data.fullNameFromFcc
import app.hambone.data.Profile
import app.hambone.print.ExamPrinter
import app.hambone.print.PaperKind
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WelcomeScreen(vm: AppViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 26.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Spacer(Modifier.height(28.dp))
        NoticeBar(vm.notice) { vm.dismissNotice() }
        val glow = rememberInfiniteTransition(label = "updateGlow")
        val glowAlpha by glow.animateFloat(
            initialValue = 0.12f,
            targetValue = 0.85f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "glowAlpha",
        )
        val newVersion = vm.updateAvailable
        Box(contentAlignment = Alignment.Center) {
            if (newVersion != null) {
                Box(
                    modifier = Modifier
                        .size(240.dp)
                        .background(
                            Brush.radialGradient(
                                0.0f to GlowBlue.copy(alpha = 0.50f * glowAlpha),
                                0.62f to GlowBlue.copy(alpha = 0.30f * glowAlpha),
                                1.0f to Color.Transparent,
                            ),
                            CircleShape,
                        ),
                )
                Box(
                    modifier = Modifier
                        .size(212.dp)
                        .border(3.dp, GlowBlue.copy(alpha = 0.8f * glowAlpha), RoundedCornerShape(40.dp)),
                )
            }
            Box(
                modifier = Modifier
                    .size(196.dp)
                    .clip(RoundedCornerShape(34.dp))
                    .border(2.dp, Amber.copy(alpha = 0.7f), RoundedCornerShape(34.dp))
                    .clickable { vm.checkForUpdate() },
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ham_bone_logo),
                    contentDescription = "Ham Bone logo",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                if (vm.updateBusy) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(40.dp), color = Amber)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Version " + BuildConfig.VERSION_NAME,
            style = MaterialTheme.typography.bodyMedium,
            color = Mint,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Tap the logo to download the newest version and install it.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            fontSize = 11.sp,
        )
        if (newVersion != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Version $newVersion is available. Tap the logo to install it.",
                style = MaterialTheme.typography.bodyMedium,
                color = GlowBlue,
                textAlign = TextAlign.Center,
                fontSize = 11.sp,
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "HAM BONE",
            style = MaterialTheme.typography.displayLarge,
            color = Paper,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Bone up on your ham radio exam.",
            style = MaterialTheme.typography.titleMedium,
            color = Amber,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        Text(
            text = "Practice examinations built from the current NCVEC question pools. " +
                "The same seed makes the same test, every time. Print the test and a " +
                "separate instructor answer key.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(30.dp))
        if (!vm.isFirstRun) {
            Button(
                onClick = { vm.begin() },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = NavyDeep),
            ) {
                Text("Continue as ${vm.profile.display}")
            }
            Spacer(Modifier.height(10.dp))
        }
        Button(
            onClick = { vm.begin() },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (vm.isFirstRun) Amber else MaterialTheme.colorScheme.surface,
                contentColor = if (vm.isFirstRun) NavyDeep else Paper,
            ),
        ) {
            Text(if (vm.isFirstRun) "Get started" else "Start a new session")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = { vm.openSetup() }, modifier = Modifier.fillMaxWidth()) {
            Text("Operator setup")
        }
        Spacer(Modifier.height(28.dp))
        Text(
            text = "Questions are public domain, from the National Conference of " +
                "Volunteer Examiner Coordinators.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Ham Bone version " + BuildConfig.VERSION_NAME,
            style = MaterialTheme.typography.bodyMedium,
            color = Amber.copy(alpha = 0.85f),
            textAlign = TextAlign.Center,
            fontSize = 12.sp,
        )
    }
}

@Composable
fun SetupScreen(vm: AppViewModel) {
    var name by rememberSaveable { mutableStateOf(vm.profile.name) }
    var call by rememberSaveable { mutableStateOf(vm.profile.call) }
    val profile = vm.profile

    // After a successful lookup, copy the call sign and licence holder name in.
    LaunchedEffect(profile.lookupAt, profile.call) {
        if (profile.call.isNotBlank()) call = profile.call
        if (name.isBlank() && profile.licenseeName.isNotBlank()) {
            name = fullNameFromFcc(profile.licenseeName)
        }
    }

    PageColumn {
        BackRow(
            title = if (vm.isFirstRun) "Operator setup" else "Edit operator",
            onBack = { if (vm.isFirstRun) vm.openHome() else vm.openHome() },
            backLabel = "Home",
        )
        Text(
            "Ham Bone puts your name and call sign in the header of every printed page.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        NoticeBar(vm.notice) { vm.dismissNotice() }

        FormField("Name", name, { name = it }, "First and last name")
        Row(verticalAlignment = Alignment.Bottom) {
            FormField(
                label = "Current call sign (optional)",
                value = call,
                onChange = { call = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(7) },
                placeholder = "AB0CDE",
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            OutlinedButton(
                onClick = { vm.lookupCall(call) },
                enabled = call.isNotBlank() && !vm.lookupBusy,
                modifier = Modifier.padding(bottom = 4.dp),
            ) {
                if (vm.lookupBusy) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text("Look up")
                }
            }
        }
        Text(
            "The lookup reads the FCC licence database, the same ULS records that " +
                "gmrs.app shows, and finds a GMRS licence held under the same FRN.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
        )

        if (profile.licenseeName.isNotBlank() || profile.location.isNotBlank()) {
            Panel {
                Text("FCC record", style = MaterialTheme.typography.titleMedium, color = Amber)
                if (profile.licenseeName.isNotBlank()) KeyValueLine("Licence holder", profile.licenseeName)
                if (profile.licenseClass.isNotBlank()) KeyValueLine("Class", profile.licenseClass)
                if (profile.location.isNotBlank()) KeyValueLine("Location", profile.location)
                if (profile.status.isNotBlank()) KeyValueLine("Status", profile.status)
                if (profile.expires.isNotBlank()) KeyValueLine("Expires", profile.expires)
                if (profile.gmrsCalls.isNotEmpty()) KeyValueLine("GMRS", profile.gmrsCalls.joinToString(", "))
                if (profile.lookupSource.isNotBlank()) {
                    Text(
                        "Source: ${profile.lookupSource}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                    )
                }
                if (profile.licenseeName.isNotBlank()) {
                    TextButton(onClick = {
                        name = fullNameFromFcc(profile.licenseeName)
                    }) { Text("Use this name") }
                }
            }
        }

        Button(
            onClick = {
                vm.saveProfile(
                    profile.copy(
                        name = name.trim(),
                        call = call.trim().uppercase(),
                    ),
                )
            },
            enabled = name.isNotBlank() || call.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = NavyDeep),
        ) {
            Text("Save operator")
        }
        if (!vm.isFirstRun) {
            OutlinedButton(onClick = { vm.openHome() }, modifier = Modifier.fillMaxWidth()) {
                Text("Cancel")
            }
        }
    }
}

@Composable
fun HomeScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val summary = vm.selectedSummary()
    val pool = summary?.pool

    PageColumn {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("HAM BONE", color = Amber, fontWeight = FontWeight.Black, fontSize = 14.sp)
                Text(
                    if (vm.isFirstRun) "Welcome, operator" else vm.profile.display,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Paper,
                )
            }
            TextButton(onClick = { vm.openHistory() }) { Text("History") }
            TextButton(onClick = { vm.openSetup() }) { Text("Operator") }
        }
        NoticeBar(vm.notice) { vm.dismissNotice() }

        Text("Choose the examination", style = MaterialTheme.typography.titleMedium, color = Paper)
        vm.pools.sortedBy { it.ref.element }.forEach { item ->
            PoolCard(item, selected = item.ref.licenseClass == vm.selectedClass) {
                vm.selectClass(item.ref.licenseClass)
            }
        }

        Panel {
            Text("Seed", style = MaterialTheme.typography.titleMedium, color = Amber)
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = vm.seedText,
                    onValueChange = { vm.setSeed(it) },
                    label = { Text("1 to 999999") },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                    ),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                TextButton(onClick = { vm.randomSeed() }) { Text("Random") }
            }
            Text(
                "A seed of up to six digits builds the test. Enter the same seed with " +
                    "the same pool and you get the same questions in the same order.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
        }

        summary?.let { s ->
            val color = when {
                s.expiry.expired -> Coral
                s.expiry.pending -> Muted
                s.expiry.daysLeft <= 60 -> Amber
                else -> Mint
            }
            Text(
                text = "${s.ref.name}: ${s.expiry.label}. Pool valid ${PoolDates.show(s.ref.validFrom)} to ${PoolDates.show(s.ref.validUntil)}.",
                style = MaterialTheme.typography.bodyMedium,
                color = color,
            )
        }

        Panel {
            Text("Mock exam clock", style = MaterialTheme.typography.titleMedium, color = Amber)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30, 60, 90, 0).forEach { minutes ->
                    FilterChip(
                        selected = vm.examLimitMinutes == minutes,
                        onClick = { vm.chooseExamLimit(minutes) },
                        label = { Text(if (minutes == 0) "No limit" else "$minutes min") },
                    )
                }
            }
            Text(
                "The FCC sets no time limit. The examiners set the pace at the session, and " +
                    "most give about 30 minutes for each element. When the clock reaches zero the " +
                    "test closes itself, and questions with no answer count as wrong.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
        }

        Button(
            onClick = { vm.startPractice() },
            modifier = Modifier.fillMaxWidth(),
            enabled = pool != null && summary?.expiry?.expired != true,
            colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = NavyDeep),
        ) {
            Text("Practice - endless drill with scoring")
        }
        OutlinedButton(
            onClick = { vm.startExam() },
            modifier = Modifier.fillMaxWidth(),
            enabled = pool != null && summary?.expiry?.expired != true,
        ) {
            Text("Mock exam - ${pool?.examQuestions ?: 35} questions, ${pool?.passingScore ?: 26} to pass")
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = {
                    val request = vm.blankPrintRequest(PaperKind.TEST)
                    if (request == null) {
                        vm.refreshPools(silent = true)
                    } else {
                        ExamPrinter.print(context, request)
                    }
                },
                modifier = Modifier.weight(1f),
                enabled = pool != null,
            ) { Text("Print blank test") }
            OutlinedButton(
                onClick = { vm.openPools() },
                modifier = Modifier.weight(1f),
            ) { Text("Question pools") }
        }

        OutlinedButton(
            onClick = { vm.openSessions() },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Find a test session near you") }

        Text(
            text = poolStatusLine(vm, pool?.questionCount ?: 0),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(10.dp))
    }
}

private fun poolStatusLine(vm: AppViewModel, questions: Int): String {
    val checked = vm.lastChecked
    val whenText = if (checked == 0L) {
        "Pools never checked online"
    } else {
        "Checked " + SimpleDateFormat("MMM d, yyyy HH:mm", Locale.US).format(Date(checked))
    }
    return "$questions questions on this phone. $whenText."
}

@Composable
private fun PoolCard(summary: PoolSummary, selected: Boolean, onClick: () -> Unit) {
    val expiryColor = when {
        summary.expiry.expired -> Coral
        summary.expiry.pending -> Muted
        summary.expiry.daysLeft <= 60 -> Amber
        else -> Mint
    }
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) CardBlueHigh else MaterialTheme.colorScheme.surface,
        ),
        border = androidx.compose.foundation.BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) Amber else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
        ),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    summary.ref.licenseClass,
                    style = MaterialTheme.typography.titleMedium,
                    color = Paper,
                    modifier = Modifier.weight(1f),
                )
                StatusChip(summary.expiry.label, expiryColor)
            }
            Text(
                summary.ref.name + "  ·  " + summary.ref.questionCount + " questions  ·  " +
                    summary.ref.examQuestions + " on the exam, " + summary.ref.passingScore + " to pass",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
            Text(
                "Valid " + PoolDates.show(summary.ref.validFrom) + " to " + PoolDates.show(summary.ref.validUntil) +
                    if (summary.installed) "" else "  ·  not downloaded",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
fun PoolsScreen(vm: AppViewModel) {
    PageColumn {
        BackRow(title = "Question pools", onBack = { vm.openHome() }, backLabel = "Home")
        NoticeBar(vm.notice) { vm.dismissNotice() }
        Text(
            "Ham Bone keeps a copy of each pool and its figures on this phone. It " +
                "downloads a new pool when the NCVEC publishes one, before the old pool " +
                "expires. Each pool shows the dates it is valid.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        vm.pools.sortedBy { it.ref.element }.forEach { summary ->
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(summary.ref.name, style = MaterialTheme.typography.titleMedium, color = Paper, modifier = Modifier.weight(1f))
                    StatusChip(
                        summary.expiry.label,
                        when {
                            summary.expiry.expired -> Coral
                            summary.expiry.pending -> Muted
                            summary.expiry.daysLeft <= 60 -> Amber
                            else -> Mint
                        },
                    )
                }
                KeyValueLine("Element", summary.ref.element.toString() + " - " + summary.ref.licenseClass)
                KeyValueLine("Questions", summary.ref.questionCount.toString())
                KeyValueLine("Exam", summary.ref.examQuestions.toString() + " questions, " + summary.ref.passingScore + " to pass")
                KeyValueLine("Valid from", PoolDates.show(summary.ref.validFrom))
                KeyValueLine("Valid until", PoolDates.show(summary.ref.validUntil))
                KeyValueLine("NCVEC release", PoolDates.show(summary.ref.updated))
                KeyValueLine("Local copy", if (summary.installed) "Installed" else "Missing")
                if (summary.installed) {
                    val figures = summary.pool?.figures?.size ?: 0
                    KeyValueLine("Figures", figures.toString() + " downloaded")
                }
            }
        }

        Button(
            onClick = { vm.refreshPools() },
            enabled = !vm.busy,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = NavyDeep),
        ) {
            if (vm.busy) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
            }
            Text(if (vm.busy) "Checking..." else "Check for updates")
        }
        if (vm.lastChecked > 0) {
            Text(
                "Last check: " + SimpleDateFormat("MMM d, yyyy HH:mm", Locale.US).format(Date(vm.lastChecked)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
        }
        Text(
            "Pool source: github.com/N4ZXI/ham-bone-pools. Questions are public " +
                "domain, published by the NCVEC Question Pool Committee.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
        )
    }
}

@Composable
fun OperatorSummaryCard(profile: Profile) {
    Panel {
        Text("Operator", style = MaterialTheme.typography.titleMedium, color = Amber)
        KeyValueLine("Name", profile.name.ifBlank { "-" })
        KeyValueLine("Call sign", profile.call.ifBlank { "None" })
    }
}
