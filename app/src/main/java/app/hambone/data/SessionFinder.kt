package app.hambone.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/** One volunteer-exam session from the ARRL list. */
data class TestSession(
    val id: String,
    val pageUrl: String,
    val title: String,
    val dateText: String,
    val timeText: String,
    val sponsor: String,
    val vec: String,
    val locationName: String,
    val street: String,
    val cityLine: String,
    val contactName: String,
    val contactPhone: String,
    val contactEmail: String,
    val website: String,
    val remote: Boolean,
    /** Address text sent to the geocoder. Null when there is no street address. */
    val geoQuery: String? = null,
    val lat: Double? = null,
    val lon: Double? = null,
) {
    val hasPin: Boolean get() = lat != null && lon != null

    /** Street, place name and city on one line. */
    val where: String
        get() = listOf(locationName, street, cityLine).filter { it.isNotBlank() }.joinToString(", ")

    val contactLine: String
        get() = listOf(contactName, contactPhone, contactEmail).filter { it.isNotBlank() }.joinToString("  ·  ")
}

/** Count for the loading bar. [total] 0 means the step has no count yet. */
data class FindProgress(val current: Int, val total: Int)

/** Small on-device store for geocoder answers so the same street is asked once. */
interface GeocodeCache {
    fun get(key: String): String?
    fun put(key: String, value: String)
}

class PrefsGeocodeCache(context: Context) : GeocodeCache {
    private val prefs = context.getSharedPreferences("ham_bone_geo", Context.MODE_PRIVATE)
    override fun get(key: String): String? = prefs.getString(key, null)
    override fun put(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }
}

/**
 * Finds amateur radio exam sessions near a ZIP code.
 *
 * The ARRL exam session list (arrl.org) carries sessions from many VECs,
 * including ARRL/VEC and W5YI VEC, with date, place and contact details.
 * Each listing page is HTML, so this reads the page text. Street addresses
 * are turned into map points with the Photon (OpenStreetMap) geocoder, with
 * Nominatim as a fallback.
 */
object SessionFinder {

    const val SOURCE_NAME = "ARRL exam session list (arrl.org)"

    /** Public list of exam sessions (where the app reads sessions from). */
    const val LIST_URL = "https://www.arrl.org/find-an-amateur-radio-license-exam-session"

    /** ARRL VEC teams register their sessions here. */
    const val ARRL_REGISTER_URL = "https://www.arrl.org/register-an-amateur-radio-license-exam-session"

    /** Teams under other VECs (W5YI, Laurel, GLAARG and others) list sessions here. */
    const val NON_ARRL_REGISTER_URL = "https://www.arrl.org/non-arrl-exam-session-registration"

    private const val ARRL = "https://www.arrl.org"
    private const val PHOTON = "https://photon.komoot.io/"
    private const val NOMINATIM = "https://nominatim.openstreetmap.org"
    private const val USER_AGENT = "HamBone/1.7 (Android; amateur radio exam app)"
    private const val PAGE_SIZE = 8
    private const val MAX_SESSIONS = 40

    private val json = Json { ignoreUnknownKeys = true }
    private val PHONE = Regex("\\(?\\d{3}\\)?[ .-]?\\d{3}[ .-]\\d{4}")
    private val EMAIL = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val CITY = Regex("^(.+?)\\s+([A-Z]{2})\\s+(\\d{5}(?:-\\d{4})?)$")

    data class Outcome(val sessions: List<TestSession>, val message: String)

    data class SearchRow(
        val path: String,
        val title: String,
        val date: String,
        val sponsor: String = "",
        val locationName: String = "",
        val timeText: String = "",
    )

    data class SearchPage(val total: Int, val rows: List<SearchRow>)

    fun searchUrl(zip: String, radiusMiles: Int, page: Int): String =
        "$ARRL/exam_sessions/search/page:$page/Location.zip:$zip/Location.area:$radiusMiles/model:Event"

    /** Standard driving directions to the session place, for the Google Maps app or a browser. */
    fun directionsUrl(session: TestSession): String? {
        val lat = session.lat ?: return null
        val lon = session.lon ?: return null
        return "https://www.google.com/maps/dir/?api=1&destination=$lat,$lon"
    }

    suspend fun find(
        zip: String,
        radiusMiles: Int,
        cache: GeocodeCache,
        progress: (FindProgress) -> Unit,
    ): Outcome = withContext(Dispatchers.IO) {
        val cleanZip = zip.trim()
        if (!cleanZip.matches(Regex("^\\d{5}$"))) {
            return@withContext Outcome(emptyList(), "Enter a 5-digit ZIP code.")
        }
        progress(FindProgress(0, 0))
        val firstHtml = runCatching { get(searchUrl(cleanZip, radiusMiles, 1)) }.getOrNull()
            ?: return@withContext Outcome(
                emptyList(),
                "Cannot reach the ARRL exam session list. Check the internet connection.",
            )
        val firstPage = parseSearch(firstHtml)
        if (firstPage.rows.isEmpty()) {
            return@withContext Outcome(
                emptyList(),
                "No test sessions found within $radiusMiles miles of $cleanZip. Try a larger radius.",
            )
        }
        val wanted = minOf(maxOf(firstPage.total, firstPage.rows.size), MAX_SESSIONS)
        val pages = (wanted + PAGE_SIZE - 1) / PAGE_SIZE
        val rows = firstPage.rows.toMutableList()
        for (page in 2..pages) {
            val html = runCatching { get(searchUrl(cleanZip, radiusMiles, page)) }.getOrNull() ?: break
            rows += parseSearch(html).rows
        }
        val chosen = rows.distinctBy { it.path }.take(wanted)

        progress(FindProgress(0, chosen.size))
        val detailGate = Semaphore(4)
        val detailDone = AtomicInteger(0)
        val detailed = coroutineScope {
            chosen.map { row ->
                async {
                    detailGate.withPermit {
                        val url = ARRL + row.path
                        val session = runCatching { get(url) }.getOrNull()
                            ?.let { parseDetail(it, url, row) }
                            ?: fallbackSession(url, row)
                        val done = detailDone.incrementAndGet()
                        progress(FindProgress(done, chosen.size))
                        session
                    }
                }
            }.awaitAll()
        }

        val geoTotal = detailed.count { !it.geoQuery.isNullOrBlank() }
        if (geoTotal > 0) progress(FindProgress(0, geoTotal))
        val geoGate = Semaphore(4)
        val geoDone = AtomicInteger(0)
        val geocoded = coroutineScope {
            detailed.map { session ->
                async {
                    val query = session.geoQuery
                    if (query.isNullOrBlank()) {
                        session
                    } else {
                        geoGate.withPermit {
                            val point = runCatching { geocode(query, cache) }.getOrNull()
                            val done = geoDone.incrementAndGet()
                            progress(FindProgress(done, geoTotal))
                            if (point == null) {
                                session
                            } else {
                                session.copy(lat = point.first, lon = point.second)
                            }
                        }
                    }
                }
            }.awaitAll()
        }

        val placed = geocoded.count { it.hasPin }
        val message = when {
            geocoded.isEmpty() ->
                "No test sessions found within $radiusMiles miles of $cleanZip."
            placed > 0 ->
                "${geocoded.size} sessions within $radiusMiles miles of $cleanZip. " +
                    "$placed on the map. Source: $SOURCE_NAME."
            else ->
                "${geocoded.size} sessions within $radiusMiles miles of $cleanZip. " +
                    "No street address to place on the map. Source: $SOURCE_NAME."
        }
        Outcome(geocoded, message)
    }

    private fun fallbackSession(url: String, row: SearchRow) = TestSession(
        id = row.path,
        pageUrl = url,
        title = row.title,
        dateText = row.date,
        timeText = row.timeText,
        sponsor = row.sponsor,
        vec = "",
        locationName = row.locationName,
        street = "",
        cityLine = "",
        contactName = "",
        contactPhone = "",
        contactEmail = "",
        website = "",
        remote = isRemoteText(row.locationName),
    )

    // ---- ARRL page parsing ----

    fun parseSearch(html: String): SearchPage {
        val total = Regex("Results \\d+ to \\d+ of (\\d+)").find(html)
            ?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val rows = Regex("<li>(.*?)</li>", RegexOption.DOT_MATCHES_ALL).findAll(html)
            .mapNotNull { match ->
                val block = match.groupValues[1]
                val anchor = Regex(
                    "<a href=\"(/exam_sessions/[^\"#]+)\"[^>]*>(.*?)</a>",
                    RegexOption.DOT_MATCHES_ALL,
                ).find(block) ?: return@mapNotNull null
                val path = anchor.groupValues[1]
                val title = clean(anchor.groupValues[2])
                if (title.isBlank()) return@mapNotNull null
                val date = Regex("<span>(\\d{2}/\\d{2}/\\d{4})").find(block)
                    ?.groupValues?.get(1).orEmpty()
                SearchRow(
                    path = path,
                    title = title,
                    date = date,
                    sponsor = listField(block, "Sponsor"),
                    locationName = listField(block, "Location"),
                    timeText = listField(block, "Time"),
                )
            }
            .toList()
        return SearchPage(total, rows)
    }

    private fun listField(block: String, name: String): String =
        Regex("<strong>$name:</strong>\\s*(.*?)<br", RegexOption.DOT_MATCHES_ALL)
            .find(block)?.groupValues?.get(1)?.let { clean(it) }.orEmpty()

    fun parseDetail(html: String, url: String, row: SearchRow? = null): TestSession? {
        val articleStart = html.indexOf("<div class=\"article\">")
        val articleEnd = if (articleStart >= 0) html.indexOf("<div class=\"clear\">", articleStart) else -1
        val art = if (articleStart >= 0 && articleEnd > articleStart) {
            html.substring(articleStart, articleEnd)
        } else {
            html
        }
        if (art.isBlank()) return null

        val title = clean(
            Regex("<h2>(.*?)</h2>", RegexOption.DOT_MATCHES_ALL).find(html)
                ?.groupValues?.get(1).orEmpty(),
        ).ifBlank { row?.title.orEmpty() }
        val sponsor = detailField(art, "Sponsor").ifBlank { row?.sponsor.orEmpty() }
        val dateText = detailField(art, "Date").ifBlank { row?.date.orEmpty() }
        val timeText = detailField(art, "Time").ifBlank { row?.timeText.orEmpty() }
        val vec = detailField(art, "VEC")

        val contactBlock = section(art, "Contact:", listOf("Email:", "VEC:", "Location:", "Website:"))
        val contactLines = contactBlock.split(Regex("<br\\s*/?>"))
            .map { clean(it) }
            .filter { it.isNotEmpty() }
        val phone = contactLines.firstOrNull { PHONE.containsMatchIn(it) }
            ?.let { PHONE.find(it)?.value }.orEmpty()
        val contactName = contactLines
            .filter { !PHONE.containsMatchIn(it) && !it.contains("Email:", true) }
            .joinToString(" ")

        val emailBlock = section(art, "Email:", listOf("VEC:", "Location:", "Website:"))
        val email = EMAIL.find(clean(emailBlock))?.value.orEmpty()

        val website = Regex(
            "<strong>Website:\\s*</strong>\\s*<a[^>]*href=['\"]([^'\"]+)['\"]",
        ).find(art)?.groupValues?.get(1)?.trim().orEmpty()

        val locationBlock = section(art, "Location:", listOf("Website:", "</p>"))
        val locLines = locationBlock.split(Regex("<br\\s*/?>"))
            .map { clean(it) }
            .filter { it.isNotEmpty() }
        val locationName = locLines.firstOrNull().orEmpty()
        val rest = locLines.drop(1)
        val cityIndex = rest.indexOfFirst { CITY.matches(it) }
        var city = ""
        var state = ""
        var zipFull = ""
        if (cityIndex >= 0) {
            val m = CITY.find(rest[cityIndex])
            if (m != null) {
                city = m.groupValues[1].trim()
                state = m.groupValues[2]
                zipFull = m.groupValues[3]
            }
        }
        val beforeCity = if (cityIndex >= 0) rest.take(cityIndex) else rest
        val streetLines = beforeCity.filter { line ->
            line.any { it.isDigit() } && !line.startsWith("(")
        }
        val street = streetLines.joinToString(", ")
        val cityLine = if (city.isNotBlank()) "$city, $state $zipFull" else ""

        val placeText = (locationName + " " + streetLines.joinToString(" ")).lowercase(Locale.US)
        val remote = isRemoteText(placeText) || city.isBlank()
        val zip5 = zipFull.take(5)
        val geoQuery = if (!remote && city.isNotBlank()) {
            val line = street.ifBlank { locationName }
            listOf(line, "$city, $state $zip5").filter { it.isNotBlank() }.joinToString(", ")
        } else {
            null
        }

        return TestSession(
            id = row?.path ?: url,
            pageUrl = url,
            title = title,
            dateText = dateText,
            timeText = timeText,
            sponsor = sponsor,
            vec = vec,
            locationName = locationName,
            street = street,
            cityLine = cityLine,
            contactName = contactName,
            contactPhone = phone,
            contactEmail = email,
            website = website,
            remote = remote,
            geoQuery = geoQuery,
        )
    }

    private fun detailField(art: String, name: String): String =
        Regex("<strong>$name:</strong>\\s*(.*?)(?:<br\\s*/?>|</p>|$)", RegexOption.DOT_MATCHES_ALL)
            .find(art)?.groupValues?.get(1)?.let { clean(it) }.orEmpty()

    /** Text after [start] up to the first of [ends] that follows it. */
    private fun section(art: String, start: String, ends: List<String>): String {
        val at = art.indexOf(start)
        if (at < 0) return ""
        val from = at + start.length
        val to = ends.map { end ->
            val i = art.indexOf(end, from)
            if (i < 0) art.length else i
        }.minOrNull() ?: art.length
        return art.substring(from, to.coerceAtLeast(from))
    }

    private fun isRemoteText(text: String): Boolean {
        val lower = text.lowercase(Locale.US)
        return listOf("remote", "online", "zoom", "virtual", "video", "discord").any { lower.contains(it) }
    }

    fun clean(raw: String): String {
        val noTags = raw.replace(Regex("<[^>]+>"), " ")
        val decoded = decodeEntities(noTags)
        return decoded.replace(Regex("\\s+"), " ").trim()
    }

    fun decodeEntities(text: String): String {
        if ('&' !in text) return text
        var out = Regex("&#x([0-9a-fA-F]+);").replace(text) { m ->
            m.groupValues[1].toIntOrNull(16)?.let { codePointString(it) } ?: m.value
        }
        out = Regex("&#(\\d+);").replace(out) { m ->
            m.groupValues[1].toIntOrNull()?.let { codePointString(it) } ?: m.value
        }
        val named = listOf(
            "&amp;" to "&", "&lt;" to "<", "&gt;" to ">", "&quot;" to "\"",
            "&apos;" to "'", "&nbsp;" to " ", "&ndash;" to "–", "&mdash;" to "—",
        )
        for ((from, to) in named) out = out.replace(from, to)
        return out
    }

    private fun codePointString(code: Int): String =
        if (code in 1..0x10FFFF) String(Character.toChars(code)) else ""

    // ---- Geocoding ----

    /** Street address to (latitude, longitude). Uses the cache first. */
    fun geocode(query: String, cache: GeocodeCache): Pair<Double, Double>? {
        val key = query.lowercase(Locale.US)
        cache.get(key)?.let { saved ->
            val parts = saved.split(",")
            val lat = parts.getOrNull(0)?.toDoubleOrNull()
            val lon = parts.getOrNull(1)?.toDoubleOrNull()
            if (lat != null && lon != null) return lat to lon
        }
        val photon = runCatching { photon(query) }.getOrNull()
        val point = photon ?: runCatching { nominatim(query) }.getOrNull() ?: return null
        cache.put(key, "${point.first},${point.second}")
        return point
    }

    private fun photon(query: String): Pair<Double, Double>? {
        val url = PHOTON + "api/?limit=1&q=" + URLEncoder.encode(query, "UTF-8")
        val root = json.parseToJsonElement(get(url)).jsonObject
        val feature = root["features"]?.jsonArray?.firstOrNull()?.jsonObject ?: return null
        val coords = feature["geometry"]?.jsonObject?.get("coordinates")?.jsonArray ?: return null
        val lon = coords.getOrNull(0)?.jsonPrimitive?.content?.toDoubleOrNull() ?: return null
        val lat = coords.getOrNull(1)?.jsonPrimitive?.content?.toDoubleOrNull() ?: return null
        return lat to lon
    }

    private fun nominatim(query: String): Pair<Double, Double>? {
        val url = NOMINATIM + "/search?format=jsonv2&limit=1&q=" + URLEncoder.encode(query, "UTF-8")
        val root = json.parseToJsonElement(get(url)).jsonArray
        val item = root.firstOrNull()?.jsonObject ?: return null
        val lat = item["lat"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return null
        val lon = item["lon"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return null
        return lat to lon
    }

    // ---- Position to ZIP code ----

    /** ZIP code of a map position (from GPS or network). Photon first, then Nominatim. */
    fun reverseZip(lat: Double, lon: Double): String? {
        val photonZip = runCatching { photonPostcode(lat, lon) }.getOrNull()
        if (photonZip != null) return photonZip
        return runCatching { nominatimPostcode(lat, lon) }.getOrNull()
    }

    /** Five-digit ZIP from a postcode such as "76034" or "76034-1234". */
    fun zipFromPostcode(postcode: String?): String? {
        val text = postcode?.trim().orEmpty()
        if (text.isEmpty()) return null
        return Regex("^\\d{5}(?:-\\d{4})?$").find(text)?.value?.take(5)
    }

    private fun photonPostcode(lat: Double, lon: Double): String? {
        val url = PHOTON + "reverse?limit=1&lat=$lat&lon=$lon"
        val root = json.parseToJsonElement(get(url)).jsonObject
        val props = root["features"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("properties") as? JsonObject ?: return null
        return zipFromPostcode((props["postcode"] as? JsonPrimitive)?.contentOrNull)
    }

    private fun nominatimPostcode(lat: Double, lon: Double): String? {
        val url = NOMINATIM + "/reverse?format=jsonv2&zoom=14&lat=$lat&lon=$lon"
        val root = json.parseToJsonElement(get(url)).jsonObject
        val address = root["address"] as? JsonObject ?: return null
        return zipFromPostcode((address["postcode"] as? JsonPrimitive)?.contentOrNull)
    }

    private fun get(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 20_000
        connection.readTimeout = 30_000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", USER_AGENT)
        connection.setRequestProperty("Accept", "text/html,application/json")
        try {
            if (connection.responseCode !in 200..299) {
                throw IllegalStateException("HTTP ${connection.responseCode}")
            }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
