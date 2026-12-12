package app.hambone.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Finds the newest Ham Bone release on GitHub, downloads its APK and opens the
 * Android installer. No update server of our own is needed.
 */
object Updater {

    private const val LATEST_RELEASE =
        "https://api.github.com/repos/N4ZXI/ham-bone/releases/latest"

    const val APK_MIME = "application/vnd.android.package-archive"

    data class Release(
        val tag: String,
        val version: String,
        val apkName: String,
        val apkUrl: String,
    )

    /** Newest published release, or null when the network or the reply fails. */
    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        try {
            parseRelease(read(LATEST_RELEASE))
        } catch (e: Exception) {
            null
        }
    }

    /** Reads a GitHub release reply and picks its APK asset. */
    fun parseRelease(text: String): Release? {
        val root = Json.parseToJsonElement(text).jsonObject
        val tag = root["tag_name"]?.jsonPrimitive?.content?.trim().orEmpty()
        val asset = root["assets"]?.jsonArray
            ?.map { it.jsonObject }
            ?.firstOrNull {
                it["name"]?.jsonPrimitive?.content?.endsWith(".apk", true) == true
            } ?: return null
        val name = asset["name"]?.jsonPrimitive?.content ?: return null
        val url = asset["browser_download_url"]?.jsonPrimitive?.content ?: return null
        return Release(tag = tag, version = versionOf(tag), apkName = name, apkUrl = url)
    }

    /** Saves the release APK in the cache folder. Null when the download fails. */
    suspend fun download(context: Context, release: Release): File? = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.cacheDir, "update").apply { mkdirs() }
            // Clear older downloads so the cache cannot fill up.
            dir.listFiles()?.forEach { it.delete() }
            val target = File(dir, release.apkName)
            val connection = open(release.apkUrl)
            try {
                connection.inputStream.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
            } finally {
                connection.disconnect()
            }
            if (target.length() > 0L) target else null
        } catch (e: Exception) {
            null
        }
    }

    /** Opens the Android installer for a downloaded APK. False when no installer answers. */
    fun install(context: Context, apk: File): Boolean = try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (e: Exception) {
        false
    }

    /** Drops a leading "v" from a release tag: "v1.6.2" becomes "1.6.2". */
    fun versionOf(tag: String): String = tag.trim().removePrefix("v").removePrefix("V")

    /**
     * Compares two dotted versions. Returns 1 when [a] is newer, -1 when [b] is
     * newer and 0 when they are the same.
     */
    fun compareVersions(a: String, b: String): Int {
        val left = parts(a)
        val right = parts(b)
        for (i in 0 until maxOf(left.size, right.size)) {
            val l = left.getOrElse(i) { 0 }
            val r = right.getOrElse(i) { 0 }
            if (l != r) return if (l > r) 1 else -1
        }
        return 0
    }

    private fun parts(version: String): List<Int> =
        versionOf(version)
            .split('.')
            .map { part -> part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }

    private fun open(url: String): HttpURLConnection {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 20_000
        connection.readTimeout = 60_000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", "HamBone")
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        return connection
    }

    private fun read(url: String): String {
        val connection = open(url)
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
