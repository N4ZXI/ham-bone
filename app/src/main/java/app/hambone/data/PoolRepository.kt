package app.hambone.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

/**
 * Call sign lookup against the FCC ULS public data.
 *
 * gmrs.app keeps a full copy of the FCC licence database in the browser, so it
 * has no server API to call. This uses two small public JSON services that read
 * the same ULS records and also list the GMRS licence held by the same FRN.
 */
object CallLookup {

    private const val OPEN_CALLBOOK = "https://opencallbook.com/api/v1/licenses/"
    private const val CALLook = "https://callook.info/"

    private val json = Json { ignoreUnknownKeys = true }

    data class Result(
        val ok: Boolean,
        val message: String,
        val found: FoundLicense? = null,
    )

    data class FoundLicense(
        val call: String,
        val name: String,
        val licenseClass: String,
        val location: String,
        val status: String,
        val expires: String,
        val gmrsCalls: List<String>,
        val source: String,
    )

    suspend fun lookup(rawCall: String): Result = withContext(Dispatchers.IO) {
        val call = rawCall.trim().uppercase()
        if (call.isEmpty()) return@withContext Result(false, "Enter a call sign first.")
        if (!call.matches(Regex("^[A-Z0-9]{3,7}$"))) {
            return@withContext Result(false, "That does not look like a call sign.")
        }

        val primary = runCatching { openCallBook(call) }.getOrNull()
        if (primary != null) return@withContext primary

        val fallback = runCatching { callook(call) }.getOrNull()
        if (fallback != null) return@withContext fallback

        Result(false, "No lookup result. Check the connection or enter your details by hand.")
    }

    private fun openCallBook(call: String): Result {
        val text = httpGet(OPEN_CALLBOOK + call)
        if (text.isBlank()) return Result(false, "No licence found for $call.")
        val root = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull()
            ?: return Result(false, "Lookup service sent a reply the app could not read.")
        if (root["callsign"] == null) {
            val err = root["error"]?.jsonPrimitive?.content ?: "No licence found for $call."
            return Result(false, err)
        }
        val licensee = root["licensee"]?.jsonObject
        val amateur = root["amateur"]?.jsonObject
        val name = licensee?.get("name")?.jsonPrimitive?.content?.trim().orEmpty()
        val city = licensee?.get("city")?.jsonPrimitive?.content?.trim().orEmpty()
        val state = licensee?.get("state")?.jsonPrimitive?.content?.trim().orEmpty()
        val status = root["status"]?.jsonPrimitive?.content.orEmpty()
        val expires = root["expired_date"]?.jsonPrimitive?.content.orEmpty()
        val licenseClass = amateur?.get("operator_class_name")?.jsonPrimitive?.content.orEmpty()
        val gmrs = root["also_held_by_frn"]?.jsonArray
            ?.mapNotNull { it.jsonObject["callsign"]?.jsonPrimitive?.content }
            ?.filter { it.firstOrNull() == 'W' }
            ?.distinct()
            .orEmpty()

        if (name.isBlank() && licenseClass.isBlank()) {
            return Result(false, "No licence found for $call.")
        }
        return Result(
            ok = true,
            message = "Found $call in the FCC database.",
            found = FoundLicense(
                call = call,
                name = name,
                licenseClass = licenseClass.replaceFirstChar { it.uppercase() },
                location = listOf(city, state).filter { it.isNotBlank() }.joinToString(", ")
                    .replaceFirstChar { it.uppercase() },
                status = status,
                expires = expires,
                gmrsCalls = gmrs,
                source = "opencallbook.com",
            ),
        )
    }

    private fun callook(call: String): Result {
        val text = httpGet(CALLook + call + "/json")
        val root = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return Result(false, "No licence found for $call.")
        val status = root["status"]?.jsonPrimitive?.content.orEmpty()
        if (!status.equals("VALID", true)) return Result(false, "No valid licence found for $call.")
        val current = root["current"]?.jsonObject
        val address = root["address"]?.jsonObject
        val licenseClass = current?.get("operClass")?.jsonPrimitive?.content.orEmpty()
        return Result(
            ok = true,
            message = "Found $call in the FCC database.",
            found = FoundLicense(
                call = call,
                name = root["name"]?.jsonPrimitive?.content.orEmpty(),
                licenseClass = licenseClass.replaceFirstChar { it.uppercase() },
                location = address?.get("line2")?.jsonPrimitive?.content.orEmpty(),
                status = "Active",
                expires = "",
                gmrsCalls = emptyList(),
                source = "callook.info",
            ),
        )
    }

    private fun httpGet(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = TimeUnit.SECONDS.toMillis(12).toInt()
        connection.readTimeout = TimeUnit.SECONDS.toMillis(12).toInt()
        connection.setRequestProperty("User-Agent", "HamBone/1.0 (Android)")
        return try {
            val code = connection.responseCode
            if (code == 404) return ""
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        } finally {
            connection.disconnect()
        }
    }
}

/** Download and store the question pools and their figures. */
class PoolRepository(context: Context) {

    private val appContext = context.applicationContext
    private val root = File(appContext.filesDir, "pools")
    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        const val REMOTE_BASE = "https://raw.githubusercontent.com/N4ZXI/ham-bone-pools/main"
        private const val TIMEOUT_MS = 15_000
    }

    data class RefreshResult(val ok: Boolean, val message: String, val changed: Int)

    fun ensureLocalData() {
        if (File(root, "index.json").exists()) return
        root.mkdirs()
        copyAsset("pools/index.json", File(root, "index.json"))
        copyAssetDir("pools/pools", File(root, "pools"))
        copyAssetDir("pools/figures", File(root, "figures"))
    }

    fun readIndex(): PoolIndex {
        ensureLocalData()
        val text = File(root, "index.json").readText()
        return runCatching { json.decodeFromString(PoolIndex.serializer(), text) }.getOrDefault(PoolIndex())
    }

    fun readPool(id: String): Pool? {
        ensureLocalData()
        val file = File(root, "pools/$id.json")
        if (!file.exists()) return null
        return runCatching { json.decodeFromString(Pool.serializer(), file.readText()) }.getOrNull()
    }

    fun installedVersion(id: String): String = readPool(id)?.updated.orEmpty()

    fun figureFile(pool: Pool, name: String?): File? {
        if (name.isNullOrBlank()) return null
        val path = pool.figures[name] ?: return null
        val file = File(root, path)
        return if (file.exists()) file else null
    }

    /**
     * Compare the remote index with the local copy. Newer pool files and the
     * figures they use are downloaded to the device. The local index is only
     * replaced when every changed pool downloaded correctly.
     */
    suspend fun refresh(): RefreshResult = withContext(Dispatchers.IO) {
        try {
            val remoteText = httpGet(REMOTE_BASE + "/index.json")
                ?: return@withContext RefreshResult(false, "No connection. Local pool copy is still in use.", 0)
            val remote = json.decodeFromString(PoolIndex.serializer(), remoteText)
            if (remote.pools.isEmpty()) {
                return@withContext RefreshResult(false, "The pool repository did not list any pools.", 0)
            }
            var changed = 0
            for (ref in remote.pools) {
                val localFile = File(root, "pools/${ref.id}.json")
                val localVersion = if (localFile.exists()) installedVersion(ref.id) else ""
                val needsPool = localVersion != ref.updated || !localFile.exists()
                val pool = if (needsPool) {
                    val body = httpGet(absolute(ref.poolUrl))
                        ?: return@withContext RefreshResult(false, "Download failed for ${ref.name}.", changed)
                    val parsed = json.decodeFromString(Pool.serializer(), body)
                    localFile.parentFile?.mkdirs()
                    localFile.writeText(body)
                    changed++
                    parsed
                } else {
                    readPool(ref.id) ?: return@withContext RefreshResult(false, "Local pool ${ref.name} is damaged.", changed)
                }
                val figurePaths = pool.figures.values
                for (relative in figurePaths) {
                    val target = File(root, relative)
                    if (target.exists() && !needsPool) continue
                    val bytes = httpGetBytes(absolute(relative))
                        ?: return@withContext RefreshResult(false, "Figure download failed for ${ref.name}.", changed)
                    target.parentFile?.mkdirs()
                    target.writeBytes(bytes)
                }
            }
            File(root, "index.json").writeText(remoteText)
            val message = if (changed == 0) {
                "Question pools are up to date."
            } else {
                "Downloaded $changed updated pool${if (changed == 1) "" else "s"}."
            }
            RefreshResult(true, message, changed)
        } catch (e: Exception) {
            RefreshResult(false, "Pool update failed: ${e.message ?: "unknown error"}", 0)
        }
    }

    private fun absolute(relative: String): String {
        val clean = relative.removePrefix("/")
        return if (clean.startsWith("http")) clean else "$REMOTE_BASE/$clean"
    }

    private fun httpGet(url: String): String? {
        val bytes = httpGetBytes(url) ?: return null
        return String(bytes, Charsets.UTF_8)
    }

    private fun httpGetBytes(url: String): ByteArray? {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.setRequestProperty("User-Agent", "HamBone/1.0 (Android)")
        return try {
            if (connection.responseCode !in 200..299) return null
            connection.inputStream.use { it.readBytes() }
        } finally {
            connection.disconnect()
        }
    }

    private fun copyAsset(asset: String, target: File) {
        target.parentFile?.mkdirs()
        appContext.assets.open(asset).use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        }
    }

    private fun copyAssetDir(assetDir: String, targetDir: File) {
        val children = appContext.assets.list(assetDir).orEmpty()
        if (children.isEmpty()) return
        targetDir.mkdirs()
        for (child in children) {
            val assetPath = "$assetDir/$child"
            val target = File(targetDir, child)
            val nested = appContext.assets.list(assetPath).orEmpty()
            if (nested.isNotEmpty()) copyAssetDir(assetPath, target) else copyAsset(assetPath, target)
        }
    }
}
