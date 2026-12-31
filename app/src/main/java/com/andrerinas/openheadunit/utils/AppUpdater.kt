package com.andrerinas.openheadunit.utils

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.andrerinas.openheadunit.App
import com.andrerinas.openheadunit.R
import com.andrerinas.openheadunit.main.OnboardingActivity
import com.andrerinas.openheadunit.ssl.ConscryptInitializer
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/**
 * Updates the app from inside the app: looks at this project's GitHub releases, downloads the new
 * APK and hands it to Android's installer. Android itself refuses an APK that is not signed with
 * the same key as the installed one, so a swapped download cannot replace the app.
 */
object AppUpdater {

    private const val TAG = "AppUpdater"
    private const val PREFS = "app_updater"
    private const val KEY_LAST_CHECK = "last_check_ms"
    private const val APK_MIME = "application/vnd.android.package-archive"

    private var checking = false
    private var dialog: AlertDialog? = null

    /** Quiet check from the home screen. Shows something only when there is an update to install. */
    fun autoCheck(activity: FragmentActivity) {
        val settings = App.provide(activity).settings
        if (settings.onboardingVersion < OnboardingActivity.CURRENT_ONBOARDING_VERSION) return
        if (checking || dialog?.isShowing == true || App.provide(activity).commManager.isConnected) return
        val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!UpdateSchedulePolicy.isDue(System.currentTimeMillis(), prefs.getLong(KEY_LAST_CHECK, 0L))) return

        checking = true
        activity.lifecycleScope.launch {
            try {
                val info = UpdateChecker.check(activity).getOrNull() ?: return@launch
                // An update stays on offer until it is installed or put off with "Later", so leaving to
                // grant the install permission does not lose it.
                if (!info.isUpdateAvailable) snooze(activity)
                // Never put a question over a drive that started while the check was running.
                if (info.isUpdateAvailable && !App.provide(activity).commManager.isConnected) {
                    prompt(activity, info)
                }
            } finally {
                checking = false
            }
        }
    }

    /** Asks whether to install [info], then downloads and installs it. */
    fun prompt(activity: FragmentActivity, info: UpdateInfo) {
        if (ActivityState.isGone(activity)) return
        val apkUrl = info.apkUrl ?: return
        dialog?.let { if (it.isShowing) return }
        dialog = MaterialAlertDialogBuilder(activity, R.style.DarkAlertDialog)
            .setTitle(R.string.update_available_title)
            .setMessage(activity.getString(R.string.update_ready_message, info.latestVersionName, info.currentVersionName))
            .setPositiveButton(R.string.update_now) { _, _ -> download(activity, apkUrl) }
            .setNegativeButton(R.string.update_later) { _, _ -> snooze(activity) }
            .show()
    }

    private fun snooze(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()
    }

    private fun download(activity: FragmentActivity, apkUrl: String) {
        val pad = (24 * activity.resources.displayMetrics.density).toInt()
        val label = TextView(activity).apply { setText(R.string.update_downloading) }
        val bar = LinearProgressIndicator(activity).apply { max = 100 }
        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, 0)
            addView(label)
            addView(bar, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = pad / 2 })
        }

        val job = activity.lifecycleScope.launch {
            try {
                val apk = fetch(activity, apkUrl) { percent ->
                    bar.progress = percent
                    label.text = activity.getString(R.string.update_downloading_percent, percent)
                }
                dialog?.dismiss()
                install(activity, apk)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.e("$TAG: update failed: ${e.message}", e)
                dialog?.dismiss()
                if (!ActivityState.isGone(activity)) showFailure(activity, apkUrl)
            }
        }
        dialog = MaterialAlertDialogBuilder(activity, R.style.DarkAlertDialog)
            .setTitle(R.string.update_downloading)
            .setView(content)
            .setCancelable(false)
            .setNegativeButton(R.string.cancel) { _, _ -> job.cancel() }
            .show()
    }

    private fun showFailure(activity: FragmentActivity, apkUrl: String) {
        dialog = MaterialAlertDialogBuilder(activity, R.style.DarkAlertDialog)
            .setTitle(R.string.update_failed_title)
            .setMessage(R.string.update_failed_message)
            .setPositiveButton(R.string.update_try_again) { _, _ -> download(activity, apkUrl) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private suspend fun fetch(context: Context, apkUrl: String, onProgress: (Int) -> Unit): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.getExternalFilesDir(null) ?: context.cacheDir, "updates")
            dir.deleteRecursively()
            if (!dir.mkdirs()) throw IOException("cannot create $dir")
            val target = File(dir, "update.apk")

            val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("User-Agent", "OldPhoneAuto")
            }
            if (conn is HttpsURLConnection) {
                ConscryptInitializer.httpsSocketFactory(context)?.let { conn.sslSocketFactory = it }
            }
            try {
                if (conn.responseCode != 200) throw IOException("HTTP ${conn.responseCode}")
                val total = conn.contentLength.toLong()
                var done = 0L
                var shown = -1
                conn.inputStream.use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            done += read
                            val percent = if (total > 0) (done * 100 / total).toInt() else 0
                            if (percent != shown) {
                                shown = percent
                                withContext(Dispatchers.Main) { onProgress(percent) }
                            }
                        }
                    }
                }
                if (total > 0 && done != total) throw IOException("got $done of $total bytes")
            } finally {
                conn.disconnect()
            }

            // A cut-off or wrong file is caught here, before Android shows its own vague error.
            val found = context.packageManager.getPackageArchiveInfo(target.path, 0)?.packageName
            if (found != context.packageName) throw IOException("downloaded file is not this app ($found)")
            target
        }

    private fun install(activity: Activity, apk: File) {
        val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", apk)
        } else {
            // The installer of Android 6 and older only reads plain files.
            @Suppress("SetWorldReadable")
            apk.setReadable(true, false)
            Uri.fromFile(apk)
        }
        activity.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, APK_MIME)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
    }
}

/** When the quiet update check may run again. */
object UpdateSchedulePolicy {
    const val INTERVAL_MS = 12 * 60 * 60 * 1000L

    /** A last check in the future means the unit's clock was reset, so check again. */
    fun isDue(nowMs: Long, lastCheckMs: Long): Boolean =
        lastCheckMs <= 0L || nowMs < lastCheckMs || nowMs - lastCheckMs >= INTERVAL_MS
}
