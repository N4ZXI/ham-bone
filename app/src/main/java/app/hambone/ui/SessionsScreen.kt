package app.hambone.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.hambone.AppViewModel
import app.hambone.BuildConfig
import app.hambone.data.SessionFinder
import app.hambone.data.TestSession
import app.hambone.data.VecDirectory
import app.hambone.data.VecInfo
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.io.File

/** Exam sessions near the operator, with pins on a map and contact details. */
@Composable
fun SessionsScreen(vm: AppViewModel) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val pinned = vm.sessions.filter { it.hasPin }
    val selected = vm.selectedSession
    val busy = vm.sessionsBusy || vm.zipBusy
    var vecInfo by remember { mutableStateOf<VecInfo?>(null) }
    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) vm.findZipNearMe() else vm.showNotice(
            "Location access is off. Allow it to use your current position, or enter your ZIP code.",
        )
    }
    val startNearMe = {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED) {
            vm.findZipNearMe()
        } else {
            locationLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
        Unit
    }

    PageColumn {
        BackRow(title = "Test sessions", onBack = { vm.openHome() }, backLabel = "Home")
        NoticeBar(vm.notice) { vm.dismissNotice() }
        Text(
            "Find volunteer exam sessions near you. Pick a radius, enter your ZIP code " +
                "or tap GPS Find Zip to fill it from your current location, then tap " +
                "Find test sessions. Tap a pin " +
                "or a session for the contact and directions. Tap the VEC tag for " +
                "details about that coordinator and how to become a Volunteer Examiner.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Panel {
            Text("Where", style = MaterialTheme.typography.titleMedium, color = Amber)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                listOf(25, 50, 100).forEach { miles ->
                    RangeChip(
                        label = "$miles mi",
                        selected = vm.sessionRadius == miles,
                        enabled = !busy,
                        onClick = { vm.chooseSessionRadius(miles) },
                    )
                }
                FormField(
                    label = "ZIP",
                    value = vm.sessionZip,
                    onChange = { vm.changeSessionZip(it) },
                    placeholder = "76107",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.width(88.dp),
                )
                Spacer(Modifier.weight(1f))
                OutlinedButton(
                    onClick = startNearMe,
                    enabled = !busy,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                ) { Text("GPS Find Zip", fontSize = 11.sp) }
            }
            Button(
                onClick = { vm.findSessions() },
                enabled = !busy && vm.sessionZip.length == 5,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = NavyDeep),
            ) {
                if (vm.sessionsBusy) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                }
                Text(if (vm.sessionsBusy) "Searching..." else "Find test sessions")
            }
            if (busy) {
                val step = vm.sessionsProgress
                if (step != null && step.total > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        LinearProgressIndicator(
                            progress = { step.current.toFloat() / step.total },
                            modifier = Modifier.weight(1f),
                            color = Amber,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                        Text("${step.current}", color = Paper, fontSize = 12.sp)
                        Text("/ ${step.total}", color = Muted, fontSize = 12.sp)
                    }
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = Amber,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                    if (vm.sessionsStatus.isNotBlank()) {
                        Text(
                            vm.sessionsStatus,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }

        Panel {
            Text("Where the list comes from", style = MaterialTheme.typography.titleMedium, color = Amber)
            Text(
                "The sessions are the ${SessionFinder.SOURCE_NAME} at " +
                    "${SessionFinder.LIST_URL}. It lists ARRL/VEC, W5YI VEC and other " +
                    "volunteer examiner teams.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
            Text(
                "Want to list your own test center?",
                style = MaterialTheme.typography.titleMedium,
                color = Paper,
                fontSize = 14.sp,
            )
            Text(
                "ARRL VEC teams register at ${SessionFinder.ARRL_REGISTER_URL}. " +
                    "Teams under another VEC (W5YI, Laurel, GLAARG and others) list " +
                    "sessions at ${SessionFinder.NON_ARRL_REGISTER_URL}. New sessions " +
                    "usually show on the list in 7 to 10 business days.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        openUrl(context, SessionFinder.LIST_URL) {
                            vm.showNotice("Cannot open a web browser on this device.")
                        }
                    },
                ) { Text("Open the session list") }
                OutlinedButton(
                    onClick = {
                        openUrl(context, SessionFinder.NON_ARRL_REGISTER_URL) {
                            vm.showNotice("Cannot open a web browser on this device.")
                        }
                    },
                ) { Text("How to list a session") }
            }
        }

        if (!vm.sessionsBusy && vm.sessionsStatus.isNotBlank() && vm.sessions.isEmpty()) {
            Text(
                vm.sessionsStatus,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (vm.sessions.isNotEmpty()) {
            if (pinned.isNotEmpty()) {
                SessionsMap(
                    sessions = pinned,
                    selected = selected,
                    onSelect = { vm.selectSession(it) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(16.dp)),
                )
                Text(
                    "Map data © OpenStreetMap contributors. Tap a pin for details.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                )
            }

            val current = selected ?: pinned.firstOrNull() ?: vm.sessions.firstOrNull()
            if (current != null) {
                SessionDetail(
                    session = current,
                    onDirections = {
                        val opened = openDirections(context, current)
                        if (!opened) vm.showNotice("Cannot open directions. Install Google Maps or a web browser.")
                    },
                    onWebsite = { openUrl(context, current.website) { vm.showNotice("Cannot open a web browser on this device.") } },
                    onVec = { tag -> vecInfo = VecDirectory.find(tag) },
                )
            }

            Text(
                "All sessions (${vm.sessions.size})",
                style = MaterialTheme.typography.titleMedium,
                color = Paper,
            )
            if (!vm.sessionsBusy && vm.sessionsStatus.isNotBlank()) {
                Text(
                    vm.sessionsStatus,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
            }
            vm.sessions.forEach { session ->
                SessionRow(
                    session = session,
                    selected = session.id == selected?.id,
                    onClick = { vm.selectSession(session) },
                    onVec = { tag -> vecInfo = VecDirectory.find(tag) },
                )
            }
        }
        Spacer(Modifier.height(14.dp))
    }

    vecInfo?.let { info ->
        VecInfoDialog(
            info = info,
            onOpen = { url -> openUrl(context, url) { vm.showNotice("Cannot open a web browser on this device.") } },
            onClose = { vecInfo = null },
        )
    }
}

@Composable
private fun VecInfoDialog(info: VecInfo, onOpen: (String) -> Unit, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp),
        ) {
            androidx.compose.foundation.layout.Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        info.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = Amber,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onClose) { Text("Close") }
                }
                Text("What it is", style = MaterialTheme.typography.titleMedium, color = Paper)
                Text(
                    info.about,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("Contact", style = MaterialTheme.typography.titleMedium, color = Paper)
                info.contact.forEach { line ->
                    Text(line, style = MaterialTheme.typography.bodyMedium, color = Paper)
                }
                Text("How to become a VE", style = MaterialTheme.typography.titleMedium, color = Paper)
                Text(
                    info.becomeVe,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                info.links.forEach { link ->
                    OutlinedButton(
                        onClick = { onOpen(link.url) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(link.label) }
                }
            }
        }
    }
}

@Composable
private fun SessionDetail(
    session: TestSession,
    onDirections: () -> Unit,
    onWebsite: () -> Unit,
    onVec: (String) -> Unit,
) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                session.title.ifBlank { "Exam session" },
                style = MaterialTheme.typography.titleMedium,
                color = Paper,
                modifier = Modifier.weight(1f),
            )
            val chip = when {
                session.remote -> "Online" to Amber
                session.vec.isNotBlank() -> session.vec to Mint
                else -> "" to Mint
            }
            if (chip.first.isNotBlank()) {
                StatusChip(
                    chip.first,
                    chip.second,
                    onClick = if (!session.remote && session.vec.isNotBlank()) {
                        { onVec(session.vec) }
                    } else {
                        null
                    },
                )
            }
        }
        if (session.dateText.isNotBlank()) KeyValueLine("Date", session.dateText)
        if (session.timeText.isNotBlank()) KeyValueLine("Time", session.timeText)
        if (session.sponsor.isNotBlank()) KeyValueLine("Sponsor", session.sponsor)
        if (session.vec.isNotBlank() && !session.remote) KeyValueLine("VEC", session.vec)
        if (session.where.isNotBlank()) {
            Text("Place", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(session.where, style = MaterialTheme.typography.bodyLarge, color = Paper)
        }
        if (session.contactName.isNotBlank()) KeyValueLine("Contact", session.contactName)
        if (session.contactPhone.isNotBlank()) KeyValueLine("Phone", session.contactPhone)
        if (session.contactEmail.isNotBlank()) KeyValueLine("Email", session.contactEmail)
        if (session.contactName.isBlank() && session.contactPhone.isBlank() && session.contactEmail.isBlank()) {
            Text(
                "No contact details in the listing. Use the session website or the ARRL list.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
        }
        if (session.hasPin) {
            Button(
                onClick = onDirections,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = NavyDeep),
            ) { Text("Directions in Google Maps") }
        } else if (session.remote) {
            Text(
                "Online session: there is no place to drive to. Use the session website to register.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
        }
        if (session.website.isNotBlank()) {
            OutlinedButton(onClick = onWebsite, modifier = Modifier.fillMaxWidth()) {
                Text("Session website")
            }
        }
    }
}

@Composable
private fun SessionRow(
    session: TestSession,
    selected: Boolean,
    onClick: () -> Unit,
    onVec: (String) -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) CardBlueHigh else MaterialTheme.colorScheme.surface,
        ),
        border = androidx.compose.foundation.BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) Amber else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
        ),
    ) {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    session.title.ifBlank { "Exam session" },
                    style = MaterialTheme.typography.titleMedium,
                    color = Paper,
                    modifier = Modifier.weight(1f),
                )
                when {
                    session.remote -> StatusChip("Online", Amber)
                    session.vec.isNotBlank() -> StatusChip(
                        session.vec,
                        Mint,
                        onClick = { onVec(session.vec) },
                    )
                }
            }
            Text(
                listOf(session.dateText, session.timeText).filter { it.isNotBlank() }.joinToString("  ·  "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
            if (session.sponsor.isNotBlank()) {
                Text(
                    session.sponsor,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
            }
            if (session.where.isNotBlank()) {
                Text(
                    session.where,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

/** Small rounded toggle for the radius choices. */
@Composable
private fun RangeChip(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) Amber else Color.Transparent)
            .border(1.dp, if (selected) Amber else MaterialTheme.colorScheme.outline, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Text(
            label,
            color = if (selected) NavyDeep else Paper,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SessionsMap(
    sessions: List<TestSession>,
    selected: TestSession?,
    onSelect: (TestSession) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val map = remember {
        Configuration.getInstance().apply {
            userAgentValue = "HamBone/" + BuildConfig.VERSION_NAME
            osmdroidBasePath = File(context.filesDir, "osmdroid")
            osmdroidTileCache = File(context.filesDir, "osmdroid/tiles")
        }
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 3.0
            maxZoomLevel = 18.0
            controller.setZoom(8.0)
            controller.setCenter(GeoPoint(39.8283, -98.5795))
            onResume()
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> map.onResume()
                Lifecycle.Event.ON_PAUSE -> map.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            map.onPause()
            map.onDetach()
        }
    }
    val shown = remember { arrayOfNulls<List<TestSession>>(1) }
    val focused = remember { arrayOfNulls<String>(1) }

    AndroidView(
        factory = { map },
        modifier = modifier,
        update = { view ->
            if (shown[0] !== sessions) {
                shown[0] = sessions
                focused[0] = null
                view.overlays.clear()
                sessions.forEach { session ->
                    val point = GeoPoint(session.lat ?: return@forEach, session.lon ?: return@forEach)
                    val marker = Marker(view).apply {
                        position = point
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        title = session.title
                        snippet = listOf(session.dateText, session.timeText)
                            .filter { it.isNotBlank() }.joinToString("  ·  ")
                        setOnMarkerClickListener { _, _ ->
                            onSelect(session)
                            true
                        }
                    }
                    view.overlays.add(marker)
                }
                val lats = sessions.mapNotNull { it.lat }
                val lons = sessions.mapNotNull { it.lon }
                if (lats.isNotEmpty() && lons.isNotEmpty()) {
                    val box = BoundingBox(
                        lats.max(), lons.max(), lats.min(), lons.min(),
                    )
                    view.post { view.zoomToBoundingBox(box, false, 70) }
                }
                view.invalidate()
            }
            if (selected != null && selected.id != focused[0]) {
                val lat = selected.lat
                val lon = selected.lon
                if (lat != null && lon != null) {
                    focused[0] = selected.id
                    view.controller.animateTo(GeoPoint(lat, lon))
                    if (view.zoomLevelDouble < 12.0) view.controller.setZoom(12.0)
                }
            }
        },
    )
}

private fun openDirections(context: Context, session: TestSession): Boolean {
    val url = SessionFinder.directionsUrl(session) ?: return false
    return try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        true
    } catch (e: Exception) {
        false
    }
}

private fun openUrl(context: Context, url: String, onFail: () -> Unit) {
    if (url.isBlank()) return
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: Exception) {
        onFail()
    }
}
