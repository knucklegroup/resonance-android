package app.resonance.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.math.BigInteger
import java.net.URI
import java.net.URISyntaxException
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONException
import org.json.JSONObject

data class AppUpdate(val version: String, val releasePageUrl: String, val apkUrl: String? = null)

sealed interface AppUpdateStatus {
    data object Idle : AppUpdateStatus
    data object Checking : AppUpdateStatus
    data object UpToDate : AppUpdateStatus
    data object Failed : AppUpdateStatus
    data class Available(val update: AppUpdate) : AppUpdateStatus
}

object GitHubUpdateChecker {
    private const val RELEASE_API_URL =
        "https://api.github.com/repos/knucklegroup/resonance-android/releases/latest"
    private const val RELEASE_PAGE_PREFIX =
        "/knucklegroup/resonance-android/releases/tag/"
    private val versionPattern = Regex("^v?(\\d+(?:\\.\\d+){2,})$")
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .build()

    @Throws(IOException::class, JSONException::class)
    fun latestUpdate(currentVersion: String): AppUpdate? {
        val request = Request.Builder()
            .url(RELEASE_API_URL)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "Resonance-Android")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("GitHub release check returned HTTP ${response.code}")
            }
            val payload = JSONObject(response.body?.string().orEmpty())
            val tag = payload.optString("tag_name")
            val releasePageUrl = payload.optString("html_url")
            if (tag.isBlank() || !isOfficialReleasePage(releasePageUrl)) {
                throw IOException("GitHub returned invalid release metadata")
            }
            if (!isNewerVersion(tag, currentVersion)) return null
            val assetArray = payload.optJSONArray("assets")
            val assetPairs = (0 until (assetArray?.length() ?: 0)).mapNotNull { i ->
                val asset = assetArray?.optJSONObject(i) ?: return@mapNotNull null
                asset.optString("name") to asset.optString("browser_download_url")
            }
            return AppUpdate(
                version = tag.removePrefix("v"),
                releasePageUrl = releasePageUrl,
                apkUrl = firstApkAssetUrl(assetPairs),
            )
        }
    }

    /**
     * First `.apk` asset download URL, or null. Pure for tests — callers map
     * the JSON asset array to (name, download-url) pairs.
     */
    internal fun firstApkAssetUrl(assets: List<Pair<String, String>>): String? {
        for ((name, url) in assets) {
            if (url.isNotBlank() && name.endsWith(".apk", ignoreCase = true)) {
                return url
            }
        }
        return null
    }

    /** Download the APK into private cache, reporting 0–100 progress. Null on any failure. */
    suspend fun downloadApk(
        context: Context,
        url: String,
        onProgress: (Int) -> Unit = {},
    ): File? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body ?: return@withContext null
                val total = body.contentLength()
                val dir = File(context.cacheDir, "updates").apply { mkdirs() }
                val out = File(dir, "resonance-update.apk")
                if (out.exists()) out.delete()
                body.byteStream().use { input ->
                    out.outputStream().use { output ->
                        val buffer = ByteArray(8192)
                        var done = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            done += read
                            if (total > 0) onProgress(((done * 100) / total).toInt().coerceIn(0, 100))
                        }
                    }
                }
                out.takeIf { it.exists() && it.length() > 0 }
            }
        }.getOrNull()
    }

    /**
     * Hand a downloaded APK to the system installer. When install permission
     * is not yet granted, opens this app's install-sources settings instead.
     */
    fun installApk(context: Context, apk: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apk,
        )
        context.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION),
        )
    }

    internal fun isNewerVersion(latest: String, current: String): Boolean {
        val latestParts = versionParts(latest)
        val currentParts = versionParts(current)
        for (index in 0 until maxOf(latestParts.size, currentParts.size)) {
            val latestPart = latestParts.getOrElse(index) { BigInteger.ZERO }
            val currentPart = currentParts.getOrElse(index) { BigInteger.ZERO }
            if (latestPart != currentPart) return latestPart > currentPart
        }
        return false
    }

    private fun versionParts(version: String): List<BigInteger> {
        val versionNumber = versionPattern.matchEntire(version)?.groupValues?.get(1)
            ?: throw IllegalArgumentException("Invalid release version: $version")
        return versionNumber.split('.').map { part ->
            part.toBigIntegerOrNull()
                ?: throw IllegalArgumentException("Invalid release version: $version")
        }
    }

    internal fun isOfficialReleasePage(value: String): Boolean {
        val uri = try {
            URI(value)
        } catch (_: URISyntaxException) {
            return false
        }
        return uri.scheme == "https" &&
            uri.host == "github.com" &&
            uri.userInfo == null &&
            uri.port == -1 &&
            uri.path.startsWith(RELEASE_PAGE_PREFIX) &&
            uri.path.length > RELEASE_PAGE_PREFIX.length
    }
}
