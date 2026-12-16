package com.shelfscout.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Downloads a release APK and hands it to Android's package installer. Android always asks the user to confirm. */
object UpdateInstaller {
    private const val UPDATE_DIR = "updates"

    /**
     * True when the user has allowed this app to install packages (Settings > Install unknown apps).
     * Before Android 8 (API 26) there is no per-app permission, so this is always true.
     */
    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    /** Settings page where the user turns on "Install unknown apps" for ShelfScout. */
    fun allowInstallsIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /**
     * Downloads [apkUrl] into the app cache and checks that it is this app's package.
     * [onProgress] gets 0..1, or -1 when the server did not send a size. Throws on any failure.
     */
    suspend fun download(
        context: Context,
        apkUrl: String,
        version: String,
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, UPDATE_DIR).apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "ShelfScout-v$version.apk")

        val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
        }
        try {
            check(conn.responseCode in 200..299) { "HTTP ${conn.responseCode}" }
            val total = conn.contentLengthLong
            conn.inputStream.use { input ->
                target.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    onProgress(if (total > 0) 0f else -1f)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        done += read
                        if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        } catch (e: Exception) {
            target.delete()
            throw e
        } finally {
            conn.disconnect()
        }

        // Refuse anything that is not an APK for this app, so a bad download never reaches the installer.
        val info = context.packageManager.getPackageArchiveInfo(target.absolutePath, 0)
        if (info?.packageName != context.packageName) {
            target.delete()
            error("Downloaded file is not a ShelfScout package")
        }
        // Android cannot update an app signed with a different key (e.g. a debug build), and the installer
        // only says "package appears to be invalid". Catch it here with a clear message instead.
        if (!sameSigner(context, target)) {
            target.delete()
            throw SignatureMismatchException()
        }
        target
    }

    /** The installed app was signed with a different key than the update, so it cannot be updated in place. */
    class SignatureMismatchException : IllegalStateException("Signature mismatch")

    @Suppress("DEPRECATION") // GET_SIGNATURES works on every supported API level (minSdk 24).
    private fun sameSigner(context: Context, apk: File): Boolean {
        val pm = context.packageManager
        val installed = pm.getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_SIGNATURES)
        val update = pm.getPackageArchiveInfo(apk.absolutePath, android.content.pm.PackageManager.GET_SIGNATURES)
        return certHashes(installed?.signatures) == certHashes(update?.signatures)
    }

    private fun certHashes(signatures: Array<android.content.pm.Signature>?): Set<String> {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        return signatures.orEmpty().map { sig ->
            digest.reset()
            digest.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    /** Opens the system installer on [apk]. Call only when [canInstall] is true. */
    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
