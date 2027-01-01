package app.hambone

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.hambone.data.CallLookup
import app.hambone.data.ExamGenerator
import app.hambone.data.ExamSession
import app.hambone.data.FindProgress
import app.hambone.data.HistoryEntry
import app.hambone.data.HistoryStore
import app.hambone.data.Pool
import app.hambone.data.PoolDates
import app.hambone.data.PoolRepository
import app.hambone.data.PoolSummary
import app.hambone.data.PracticeSession
import app.hambone.data.PrefsGeocodeCache
import app.hambone.data.Profile
import app.hambone.data.ProfileStore
import app.hambone.data.SessionFinder
import app.hambone.data.TestSession
import app.hambone.data.Updater
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import app.hambone.print.PaperKind
import app.hambone.print.PrintRequest
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

enum class Route { WELCOME, SETUP, HOME, POOLS, PRACTICE, EXAM, RESULT, HISTORY, SESSIONS }

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val store = ProfileStore(application)
    private val repository = PoolRepository(application)
    private val historyStore = HistoryStore(application)
    private val geoCache = PrefsGeocodeCache(application)

    var route by mutableStateOf(Route.WELCOME)
        private set
    var profile by mutableStateOf(store.load())
        private set
    var pools by mutableStateOf<List<PoolSummary>>(emptyList())
        private set
    var selectedClass by mutableStateOf("Technician")
        private set
    var seedText by mutableStateOf("")
        private set
    var exam by mutableStateOf<ExamSession?>(null)
        private set
    var practice by mutableStateOf<PracticeSession?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var lookupBusy by mutableStateOf(false)
        private set
    var notice by mutableStateOf<String?>(null)
        private set
    var updateBusy by mutableStateOf(false)
        private set

    /** Newest version on GitHub when it is newer than this build, else null. */
    var updateAvailable by mutableStateOf<String?>(null)
        private set
    var lastChecked by mutableStateOf(store.lastPoolCheck)
        private set

    /** Minutes allowed for a mock exam. 0 means no clock. */
    var examLimitMinutes by mutableStateOf(store.examLimitMinutes)
        private set
    var history by mutableStateOf<List<HistoryEntry>>(emptyList())
        private set

    /** Exam sessions found near [sessionZip], with map points when geocoded. */
    var sessions by mutableStateOf<List<TestSession>>(emptyList())
        private set
    var sessionsBusy by mutableStateOf(false)
        private set
    var sessionsStatus by mutableStateOf("")
        private set
    /** Count for the loading bar while a search runs, else null. */
    var sessionsProgress by mutableStateOf<FindProgress?>(null)
        private set
    /** True while the GPS button turns the device position into a ZIP code. */
    var zipBusy by mutableStateOf(false)
        private set
    var selectedSession by mutableStateOf<TestSession?>(null)
        private set
    var sessionZip by mutableStateOf(store.sessionZip)
        private set
    var sessionRadius by mutableStateOf(store.sessionRadius)
        private set

    val isFirstRun: Boolean get() = profile.name.isBlank() && profile.call.isBlank()

    init {
        reloadPools()
        reloadHistory()
        seedText = ExamGenerator.randomSeed().toString()
        val summary = pools.firstOrNull { it.pool?.validUntil.orEmpty().isNotEmpty() }
        selectedClass = summary?.ref?.licenseClass ?: "Technician"
        if (profile.licenseClass.isNotBlank()) {
            pools.firstOrNull { it.ref.licenseClass.equals(profile.licenseClass, true) }?.let {
                selectedClass = it.ref.licenseClass
            }
        }
        val stale = System.currentTimeMillis() - store.lastPoolCheck > 12L * 60 * 60 * 1000
        if (stale) refreshPools(silent = true)
        checkLatestQuietly()
    }

    /** Asks GitHub for the newest release without a message, for the splash glow. */
    private fun checkLatestQuietly() {
        viewModelScope.launch {
            val release = Updater.latest() ?: return@launch
            if (Updater.compareVersions(release.version, BuildConfig.VERSION_NAME) > 0) {
                updateAvailable = release.version
            }
        }
    }

    fun selectedSummary(): PoolSummary? = pools.firstOrNull { it.ref.licenseClass == selectedClass }

    fun selectedPool(): Pool? = selectedSummary()?.pool

    fun reloadPools() {
        val index = repository.readIndex()
        val loaded = index.pools.map { ref ->
            PoolSummary(ref, repository.readPool(ref.id), PoolDates.status(ref.validFrom, ref.validUntil))
        }
        pools = loaded
    }

    fun begin() {
        route = if (isFirstRun) Route.SETUP else Route.HOME
    }

    fun openSetup() {
        route = Route.SETUP
    }

    fun openHome() {
        route = Route.HOME
    }

    fun openPools() {
        route = Route.POOLS
    }

    fun openHistory() {
        reloadHistory()
        route = Route.HISTORY
    }

    fun openSessions() {
        route = Route.SESSIONS
    }

    fun changeSessionZip(text: String) {
        sessionZip = text.filter { it.isDigit() }.take(5)
        store.sessionZip = sessionZip
    }

    fun chooseSessionRadius(miles: Int) {
        sessionRadius = miles.coerceIn(10, 250)
        store.sessionRadius = sessionRadius
    }

    fun selectSession(session: TestSession) {
        selectedSession = session
    }

    /** Reads the ARRL list for the ZIP and radius, then places each address on the map. */
    fun findSessions() {
        if (sessionsBusy || zipBusy) return
        dismissNotice()
        viewModelScope.launch {
            sessionsBusy = true
            sessions = emptyList()
            selectedSession = null
            sessionsProgress = FindProgress(0, 0)
            sessionsStatus = "Reading the session list..."
            runFind(sessionZip)
        }
    }

    /** True when the app may read the device position (fine or approximate). */
    fun hasLocationPermission(): Boolean {
        val app = getApplication<Application>()
        return ContextCompat.checkSelfPermission(app, android.Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(app, android.Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    }

    /**
     * Uses the current position (GPS or network) and fills the ZIP code box.
     * It does not start a search; the operator taps Find test sessions.
     */
    fun findZipNearMe() {
        if (sessionsBusy || zipBusy) return
        if (!hasLocationPermission()) {
            showNotice("Allow location access to use your current position, or enter your ZIP code.")
            return
        }
        viewModelScope.launch {
            zipBusy = true
            sessionsStatus = "Finding your location..."
            val place = currentLocation()
            if (place == null) {
                zipBusy = false
                sessionsStatus = ""
                showNotice("Cannot get your location. Turn on location and try again, or enter your ZIP code.")
                return@launch
            }
            sessionsStatus = "Finding your ZIP code..."
            val zip = withContext(Dispatchers.IO) {
                runCatching { SessionFinder.reverseZip(place.first, place.second) }.getOrNull()
            }
            zipBusy = false
            sessionsStatus = ""
            if (zip == null) {
                showNotice("Cannot find a ZIP code for your position. Enter your ZIP code.")
                return@launch
            }
            changeSessionZip(zip)
            showNotice("ZIP code set to $zip. Tap Find test sessions to search.")
        }
    }

    private suspend fun runFind(zip: String) {
        val outcome = SessionFinder.find(
            zip = zip,
            radiusMiles = sessionRadius,
            cache = geoCache,
            progress = { step ->
                viewModelScope.launch(Dispatchers.Main.immediate) {
                    if (sessionsBusy) sessionsProgress = step
                }
            },
        )
        sessions = outcome.sessions
        selectedSession = null
        sessionsStatus = outcome.message
        sessionsProgress = null
        sessionsBusy = false
    }

    /** Last known or fresh device position as (latitude, longitude). */
    @SuppressLint("MissingPermission")
    private suspend fun currentLocation(): Pair<Double, Double>? = withContext(Dispatchers.IO) {
        val app = getApplication<Application>()
        val manager = app.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@withContext null
        val providers = runCatching { manager.getProviders(true) }.getOrDefault(emptyList())
        val wanted = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .filter { it in providers }
        if (wanted.isEmpty()) return@withContext null
        val last = wanted.mapNotNull { name ->
            runCatching { manager.getLastKnownLocation(name) }.getOrNull()
        }.maxByOrNull { it.time }
        val best = if (last != null && System.currentTimeMillis() - last.time < 5 * 60_000L) {
            last
        } else {
            var fresh: Location? = null
            for (name in wanted) {
                fresh = withTimeoutOrNull(8_000L) { awaitLocation(manager, name) }
                if (fresh != null) break
            }
            fresh ?: last
        }
        best?.let { it.latitude to it.longitude }
    }

    @SuppressLint("MissingPermission")
    private suspend fun awaitLocation(manager: LocationManager, provider: String): Location? =
        suspendCancellableCoroutine { cont ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val signal = android.os.CancellationSignal()
                manager.getCurrentLocation(
                    provider,
                    signal,
                    getApplication<Application>().mainExecutor,
                ) { location -> if (cont.isActive) cont.resume(location) }
                cont.invokeOnCancellation { signal.cancel() }
            } else {
                @Suppress("DEPRECATION")
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        if (cont.isActive) cont.resume(location)
                    }

                    @Deprecated("Deprecated in API 29")
                    override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}

                    override fun onProviderEnabled(provider: String) {}

                    override fun onProviderDisabled(provider: String) {}
                }
                @Suppress("DEPRECATION")
                manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                cont.invokeOnCancellation {
                    @Suppress("DEPRECATION")
                    manager.removeUpdates(listener)
                }
            }
        }

    /** Operators keep separate histories: one per call sign, or per name. */
    fun reloadHistory() {
        history = historyStore.load(historyStore.operatorKey(profile))
    }

    fun clearHistory() {
        historyStore.clear(historyStore.operatorKey(profile))
        history = emptyList()
    }

    fun chooseExamLimit(minutes: Int) {
        examLimitMinutes = minutes.coerceIn(0, 180)
        store.examLimitMinutes = examLimitMinutes
    }

    private fun addHistory(entry: HistoryEntry) {
        history = historyStore.add(historyStore.operatorKey(profile), entry)
    }

    fun dismissNotice() {
        notice = null
    }

    /** Shows a short message in the notice bar, e.g. when no map app answers. */
    fun showNotice(text: String) {
        notice = text
    }

    /**
     * Looks for a newer release on GitHub, downloads it and opens the installer.
     * This runs from the logo on the welcome screen.
     */
    fun checkForUpdate() {
        if (updateBusy) return
        viewModelScope.launch {
            updateBusy = true
            notice = "Checking for the newest version…"
            val release = Updater.latest()
            if (release == null) {
                updateBusy = false
                notice = "Cannot reach the update server. Check the internet connection."
                return@launch
            }
            val order = Updater.compareVersions(release.version, BuildConfig.VERSION_NAME)
            if (order <= 0) {
                updateAvailable = null
                updateBusy = false
                notice = if (order == 0) {
                    "You have the newest version, ${BuildConfig.VERSION_NAME}."
                } else {
                    "You have version ${BuildConfig.VERSION_NAME}. The newest release is " +
                        "${release.version}."
                }
                return@launch
            }
            updateAvailable = release.version
            notice = "Downloading version ${release.version}…"
            val file = Updater.download(getApplication(), release)
            updateBusy = false
            if (file == null) {
                notice = "The download failed. Try again."
                return@launch
            }
            notice = if (Updater.install(getApplication(), file)) {
                "Version ${release.version} is downloaded. Follow the prompt to install it."
            } else {
                "Cannot open the installer. Allow Ham Bone to install unknown apps in Settings."
            }
        }
    }

    fun saveProfile(updated: Profile) {
        profile = updated.copy(call = updated.call.trim().uppercase())
        store.save(profile)
        reloadHistory()
        profile.licenseClass.takeIf { it.isNotBlank() }?.let { licenseClass ->
            pools.firstOrNull { it.ref.licenseClass.equals(licenseClass, true) }?.let {
                selectedClass = it.ref.licenseClass
            }
        }
        route = Route.HOME
    }

    fun updateProfile(updated: Profile) {
        profile = updated.copy(call = updated.call.trim().uppercase())
        store.save(profile)
        reloadHistory()
    }

    fun selectClass(licenseClass: String) {
        selectedClass = licenseClass
        val expired = selectedSummary()?.expiry?.expired == true
        if (expired) {
            notice = "The $licenseClass pool has expired. Update the pools before you start."
        }
    }

    fun setSeed(text: String) {
        seedText = text.filter { it.isDigit() }.take(6)
    }

    fun randomSeed() {
        seedText = ExamGenerator.randomSeed().toString()
    }

    fun seedOrNull(): Long? = seedText.toLongOrNull()?.takeIf { ExamGenerator.isValidSeed(it) }

    fun lookupCall(call: String) {
        if (lookupBusy) return
        viewModelScope.launch {
            lookupBusy = true
            val result = CallLookup.lookup(call)
            lookupBusy = false
            result.found?.let { found ->
                profile = profile.copy(
                    call = found.call,
                    licenseeName = found.name,
                    licenseClass = found.licenseClass,
                    location = found.location,
                    status = found.status,
                    expires = found.expires,
                    gmrsCalls = found.gmrsCalls,
                    lookupSource = found.source,
                    lookupAt = System.currentTimeMillis(),
                )
            }
            notice = result.message
        }
    }

    fun startExam() {
        val pool = selectedPool() ?: run {
            notice = "No local copy of the $selectedClass pool. Open Question pools and check for updates."
            return
        }
        val summary = selectedSummary()!!
        if (summary.expiry.expired) {
            notice = "The ${pool.name} pool has expired. Update the pools before you start."
            return
        }
        val seed = seedOrNull() ?: run {
            notice = "Enter a seed from 1 to 999999."
            return
        }
        val questions = ExamGenerator.generate(pool, seed)
        exam = ExamSession(
            poolId = pool.id,
            licenseClass = pool.licenseClass,
            poolName = pool.name,
            validUntil = pool.validUntil,
            passingScore = pool.passingScore,
            seed = seed,
            startedAt = System.currentTimeMillis(),
            questions = questions,
            limitSeconds = examLimitMinutes * 60,
        )
        practice = null
        route = Route.EXAM
    }

    fun answerExam(index: Int, choice: Int) {
        exam = exam?.withAnswer(index, choice)
    }

    fun finishExam(timedOut: Boolean = false) {
        val current = exam ?: return
        if (current.finished) return
        val closed = current.copy(
            finished = true,
            timedOut = timedOut,
            finishedAt = System.currentTimeMillis(),
        )
        exam = closed
        addHistory(
            HistoryEntry(
                kind = HistoryEntry.KIND_EXAM,
                at = closed.finishedAt,
                licenseClass = closed.licenseClass,
                poolName = closed.poolName,
                seed = closed.seed,
                score = closed.score,
                total = closed.total,
                passingScore = closed.passingScore,
                passed = closed.passed,
                timedOut = timedOut,
                limitSeconds = closed.limitSeconds,
                usedSeconds = closed.usedSeconds(),
            ),
        )
        route = Route.RESULT
    }

    fun abandonExam() {
        exam = null
        route = Route.HOME
    }

    fun startPractice() {
        val pool = selectedPool() ?: run {
            notice = "No local copy of the $selectedClass pool. Open Question pools and check for updates."
            return
        }
        if (selectedSummary()?.expiry?.expired == true) {
            notice = "The ${pool.name} pool has expired. Update the pools before you practice."
            return
        }
        val seed = seedOrNull() ?: run {
            notice = "Enter a seed from 1 to 999999."
            return
        }
        practice = PracticeSession(
            poolId = pool.id,
            licenseClass = pool.licenseClass,
            poolName = pool.name,
            seed = seed,
            order = ExamGenerator.practiceOrder(pool, seed),
        )
        exam = null
        route = Route.PRACTICE
    }

    fun choosePractice(choice: Int) {
        val current = practice ?: return
        if (current.answered) return
        val correct = current.question.correct == choice
        practice = current.copy(
            chosen = choice,
            hits = current.hits + if (correct) 1 else 0,
            misses = current.misses + if (correct) 0 else 1,
        )
    }

    fun nextPractice() {
        val current = practice ?: return
        practice = current.copy(position = current.position + 1, chosen = null)
    }

    fun endPractice() {
        val current = practice
        if (current != null && current.asked > 0) {
            addHistory(
                HistoryEntry(
                    kind = HistoryEntry.KIND_PRACTICE,
                    at = System.currentTimeMillis(),
                    licenseClass = current.licenseClass,
                    poolName = current.poolName,
                    seed = current.seed,
                    score = current.hits,
                    total = current.asked,
                    hits = current.hits,
                    misses = current.misses,
                ),
            )
        }
        practice = null
        route = Route.HOME
    }

    fun newTest() {
        exam = null
        randomSeed()
        route = Route.HOME
    }

    fun refreshPools(silent: Boolean = false) {
        if (busy) return
        viewModelScope.launch {
            busy = true
            val result = repository.refresh()
            reloadPools()
            lastChecked = System.currentTimeMillis()
            store.lastPoolCheck = lastChecked
            store.lastPoolMessage = result.message
            busy = false
            if (!silent || !result.ok) notice = result.message
        }
    }

    private fun poolById(id: String?): Pool? =
        id?.let { pid -> pools.firstOrNull { it.pool?.id == pid }?.pool }

    /** Local image file for a figure name such as "T-2" or "E7-1". */
    fun figureFor(name: String?): java.io.File? {
        if (name.isNullOrBlank()) return null
        val pool = poolById(practice?.poolId) ?: poolById(exam?.poolId) ?: selectedPool() ?: return null
        return repository.figureFile(pool, name)
    }

    fun printRequest(kind: PaperKind): PrintRequest? {
        val current = exam ?: return null
        val summary = pools.firstOrNull { it.pool?.id == current.poolId } ?: return null
        val pool = summary.pool ?: return null
        val figures = pool.figures.keys
            .mapNotNull { name -> repository.figureFile(pool, name)?.let { name to it } }
            .toMap()
        return PrintRequest(
            licenseClass = current.licenseClass,
            poolName = current.poolName,
            seed = current.seed,
            questions = current.questions,
            answers = current.answers,
            finished = current.finished,
            score = current.score,
            passingScore = current.passingScore,
            passed = current.passed,
            profile = profile,
            figures = figures,
            kind = kind,
            limitMinutes = current.limitSeconds / 60,
        )
    }

    fun blankPrintRequest(kind: PaperKind): PrintRequest? {
        val pool = selectedPool() ?: return null
        val seed = seedOrNull() ?: return null
        val questions = ExamGenerator.generate(pool, seed)
        val figures = pool.figures.keys
            .mapNotNull { name -> repository.figureFile(pool, name)?.let { name to it } }
            .toMap()
        return PrintRequest(
            licenseClass = pool.licenseClass,
            poolName = pool.name,
            seed = seed,
            questions = questions,
            answers = List(questions.size) { null },
            finished = false,
            score = 0,
            passingScore = pool.passingScore,
            passed = false,
            profile = profile,
            figures = figures,
            kind = kind,
            limitMinutes = examLimitMinutes,
        )
    }
}
