package com.qianshi.woltool.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Checks the public GitHub Releases feed and downloads the APK asset of a
 * release. Update installation is delegated to the system package installer.
 */
object UpdateManager {

    private const val RELEASES_API =
        "https://api.github.com/repos/qianshipoi/wol-tool/releases/latest"
    private const val USER_AGENT = "WolTool-Android"
    private const val CONNECT_TIMEOUT_MILLIS = 15_000
    private const val API_READ_TIMEOUT_MILLIS = 20_000
    private const val DOWNLOAD_READ_TIMEOUT_MILLIS = 60_000

    data class ReleaseInfo(
        val tagName: String,
        val htmlUrl: String,
        val apkUrl: String?,
        val apkName: String?,
        val notes: String,
    )

    class UpdateException(message: String) : IOException(message)

    suspend fun checkLatestRelease(): Result<ReleaseInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val connection = openConnection(RELEASES_API, API_READ_TIMEOUT_MILLIS)
            try {
                val code = connection.responseCode
                when {
                    code == 404 -> throw UpdateException("还没有发布版本")
                    code == 403 -> throw UpdateException("GitHub 请求次数受限，请稍后再试")
                    code !in 200..299 -> throw UpdateException("GitHub 返回 HTTP $code")
                }
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                parseRelease(body)
            } finally {
                connection.disconnect()
            }
        }
    }

    internal fun parseRelease(body: String): ReleaseInfo {
        val json = JSONObject(body)
        val tag = json.optString("tag_name").trim()
        if (tag.isEmpty()) throw UpdateException("发布信息缺少版本标签")

        val assets = json.optJSONArray("assets")
        val apkAssets = if (assets == null) {
            emptyList()
        } else {
            (0 until assets.length())
                .mapNotNull { assets.optJSONObject(it) }
                .filter { asset ->
                    val name = asset.optString("name")
                    name.endsWith(".apk", ignoreCase = true) &&
                        asset.optString("browser_download_url").isNotBlank()
                }
        }
        val apkAsset = apkAssets.firstOrNull {
            it.optString("name").startsWith("WolTool", ignoreCase = true)
        } ?: apkAssets.firstOrNull()

        return ReleaseInfo(
            tagName = tag,
            htmlUrl = json.optString("html_url").trim(),
            apkUrl = apkAsset?.optString("browser_download_url")?.takeIf { it.isNotBlank() },
            apkName = apkAsset?.optString("name")?.takeIf { it.isNotBlank() },
            notes = json.optString("body").trim(),
        )
    }

    /**
     * Compares dotted numeric versions, ignoring a leading "v" and any
     * pre-release suffix. Release tags are created as v<versionName>, e.g. v1.3.0.
     */
    fun isNewerVersion(remoteTag: String, currentVersionName: String): Boolean {
        val remote = parseVersion(remoteTag)
        val current = parseVersion(currentVersionName)
        if (remote.isEmpty()) return false

        val length = maxOf(remote.size, current.size)
        for (index in 0 until length) {
            val remotePart = remote.getOrElse(index) { 0 }
            val currentPart = current.getOrElse(index) { 0 }
            if (remotePart != currentPart) return remotePart > currentPart
        }
        return false
    }

    private fun parseVersion(value: String): List<Int> =
        value.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .split('.')
            .mapNotNull { it.toIntOrNull() }

    fun currentVersionName(context: Context): String =
        currentPackageInfo(context).versionName ?: "0"

    fun currentVersionCode(context: Context): Long =
        PackageInfoCompat.getLongVersionCode(currentPackageInfo(context))

    private fun currentPackageInfo(context: Context): PackageInfo {
        val manager = context.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            manager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            manager.getPackageInfo(context.packageName, 0)
        }
    }

    /**
     * Downloads [ReleaseInfo.apkUrl] into the app cache and validates that it is
     * a newer version of this same package before returning it.
     */
    suspend fun downloadApk(
        context: Context,
        release: ReleaseInfo,
        onProgress: (Float?) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val apkUrl = release.apkUrl ?: throw UpdateException("这个版本没有提供 APK 下载")
        val directory = File(context.cacheDir, "updates").apply { mkdirs() }
        directory.listFiles()?.forEach { file -> if (file.isFile) file.delete() }

        val safeTag = release.tagName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val target = File(directory, "WolTool-$safeTag.apk")
        val connection = openConnection(apkUrl, DOWNLOAD_READ_TIMEOUT_MILLIS).apply {
            setRequestProperty("Accept", "*/*")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw UpdateException("下载 APK 失败（HTTP $code）")

            val totalBytes = connection.contentLengthLong
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var downloaded = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val progress = if (totalBytes > 0L) {
                            (downloaded.toDouble() / totalBytes).toFloat().coerceIn(0f, 1f)
                        } else {
                            null
                        }
                        withContext(Dispatchers.Main) { onProgress(progress) }
                    }
                }
            }
            validateDownloadedApk(context, target)
            target
        } catch (exception: Exception) {
            target.delete()
            throw exception
        } finally {
            connection.disconnect()
        }
    }

    private fun validateDownloadedApk(context: Context, file: File) {
        if (!file.exists() || file.length() == 0L) {
            throw UpdateException("下载的 APK 为空")
        }
        val archiveInfo = archivePackageInfo(context, file)
            ?: throw UpdateException("下载的文件不是有效的 APK")
        if (archiveInfo.packageName != context.packageName) {
            throw UpdateException("下载的 APK 包名与当前应用不一致")
        }
        if (PackageInfoCompat.getLongVersionCode(archiveInfo) <= currentVersionCode(context)) {
            throw UpdateException("下载的 APK 版本不比当前版本新")
        }
    }

    private fun archivePackageInfo(context: Context, file: File): PackageInfo? {
        val manager = context.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            manager.getPackageArchiveInfo(file.absolutePath, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            manager.getPackageArchiveInfo(file.absolutePath, 0)
        }
    }

    private fun openConnection(url: String, readTimeoutMillis: Int): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MILLIS
            readTimeout = readTimeoutMillis
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", USER_AGENT)
        }
}
