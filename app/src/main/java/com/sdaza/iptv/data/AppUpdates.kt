package com.sdaza.iptv.data

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody
import java.io.File
import java.io.IOException
import java.security.MessageDigest

const val LATEST_RELEASE_URL = "https://api.github.com/repos/sdaza/ziptv/releases/latest"

/** The app file every release publishes, with its SHA-256 beside it as `sha256sum` writes it. */
private const val APK = "ziptv.apk"

/** A ziptv release on GitHub: its [version], from its tag, and the [changes] its notes list. */
data class AppRelease(
    val version: String,
    val apkUrl: String,
    val apkSize: Long,
    val checksumUrl: String,
    val changes: List<String>,
)

class AppUpdates(private val http: OkHttpClient, private val latestUrl: String = LATEST_RELEASE_URL) {

    /** The latest release, or null when there's none with an app file to install. */
    fun latest(): AppRelease? {
        val request = Request.Builder().url(latestUrl).header("Accept", "application/vnd.github+json").build()
        http.newCall(request).execute().use { response ->
            if (response.code == 404) return null
            val text = body(response.code, response.body).string()
            return try {
                parseRelease(JsonParser.parseString(text).asJsonObject)
            } catch (e: RuntimeException) {
                throw IOException("GitHub's answer couldn't be read.", e)
            }
        }
    }

    /**
     * Downloads [release]'s app file to [file], telling [progress] each new percentage when its size is known. A
     * download that doesn't match the release's SHA-256 is deleted.
     */
    fun download(release: AppRelease, file: File, progress: (Int) -> Unit) {
        val expected = get(release.checksumUrl) { parseChecksum(it.string()) }
            ?: throw IOException("The release's checksum couldn't be read.")
        val sha = MessageDigest.getInstance("SHA-256")
        try {
            get(release.apkUrl) { body ->
                val size = body.contentLength().takeIf { it > 0 } ?: release.apkSize
                var done = 0L
                var shown = -1
                body.byteStream().use { input ->
                    file.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            output.write(buffer, 0, n)
                            sha.update(buffer, 0, n)
                            done += n
                            if (size > 0) {
                                val percent = (done * 100 / size).toInt().coerceAtMost(100)
                                if (percent != shown) {
                                    shown = percent
                                    progress(percent)
                                }
                            }
                        }
                    }
                }
            }
            if (sha.digest().joinToString("") { "%02x".format(it) } != expected) {
                throw IOException("The download was damaged. Try again.")
            }
        } catch (e: Exception) {
            file.delete()
            throw e
        }
    }

    private fun <T> get(url: String, read: (ResponseBody) -> T): T {
        http.newCall(Request.Builder().url(url).build()).execute().use { response ->
            return read(body(response.code, response.body))
        }
    }

    private fun body(code: Int, body: ResponseBody?): ResponseBody = when {
        code == 403 || code == 429 -> throw IOException("GitHub is turning away requests from this network for now. Try again later.")
        code !in 200..299 -> throw IOException("GitHub returned HTTP $code")
        else -> body ?: throw IOException("Empty response from GitHub")
    }
}

/** [version] comes after [current], both read as numbers between dots, like 3.0.1, after an optional v. */
fun isNewerVersion(version: String, current: String): Boolean {
    val new = versionNumbers(version)
    val old = versionNumbers(current)
    for (i in 0 until maxOf(new.size, old.size)) {
        val a = new.getOrElse(i) { 0 }
        val b = old.getOrElse(i) { 0 }
        if (a != b) return a > b
    }
    return false
}

private fun versionNumbers(version: String): List<Int> =
    version.trim().removePrefix("v").split('.').map { part -> part.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }

internal fun parseRelease(json: JsonObject): AppRelease? {
    val tag = json.text("tag_name") ?: return null
    val assets = json.getAsJsonArray("assets")?.filter { it.isJsonObject }?.map { it.asJsonObject }.orEmpty()
    fun asset(name: String) = assets.firstOrNull { it.text("name") == name }
    val apk = asset(APK) ?: return null
    val apkUrl = apk.text("browser_download_url") ?: return null
    val checksumUrl = asset("$APK.sha256")?.text("browser_download_url") ?: return null
    return AppRelease(
        version = tag.removePrefix("v"),
        apkUrl = apkUrl,
        apkSize = apk.get("size")?.takeIf { it.isJsonPrimitive }?.asLong ?: 0L,
        checksumUrl = checksumUrl,
        changes = releaseChanges(json.text("body").orEmpty()),
    )
}

/** The changes release notes list, one a line starting with "- ", leaving out the version bump. */
internal fun releaseChanges(notes: String): List<String> =
    notes.lineSequence()
        .map { it.trim() }
        .filter { it.startsWith("- ") }
        .map { it.removePrefix("- ").trim() }
        .filter { it.isNotEmpty() && !VERSION_BUMP.matches(it) }
        .toList()

private val VERSION_BUMP = Regex("""Version \d+(\.\d+)* \(\d+\)""")

/** The SHA-256 a `sha256sum` line starts with, in lowercase. */
internal fun parseChecksum(text: String): String? =
    text.trim().substringBefore(' ').lowercase().takeIf { SHA256.matches(it) }

private val SHA256 = Regex("[0-9a-f]{64}")

private fun JsonObject.text(name: String): String? =
    get(name)?.takeIf { it.isJsonPrimitive }?.asString
