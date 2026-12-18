package kg.plantdoc.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kg.plantdoc.BuildConfig
import kg.plantdoc.data.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Sends anonymous reports in the background, only when the phone is online (FR6).
 * A report holds crop, class, confidence, region, app version and date. No photo, name or GPS.
 */
class ReportWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val dao = AppDatabase.get(applicationContext).diagnoses()
        var failed = false
        for (d in dao.unsent()) {
            val body = JSONObject()
                .put("crop", d.crop)
                .put("disease_class", d.diseaseClass)
                .put("confidence", d.confidence.toDouble())
                .put("region", d.region)
                .put("app_version", BuildConfig.VERSION_NAME)
                .put("diagnosed_at", iso(d.createdAt))
            when (post(body.toString())) {
                201 -> dao.markSent(d.id)
                422 -> dao.markSent(d.id)      // the server will never accept it; do not retry forever
                else -> { failed = true; break }  // offline, rate limit or server down: try later
            }
        }
        if (failed) Result.retry() else Result.success()
    }

    private fun post(json: String): Int = try {
        val conn = URL("${BuildConfig.API_URL}/api/v1/reports").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 10_000
        conn.readTimeout = 10_000
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json")
        conn.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
        conn.responseCode.also { conn.disconnect() }
    } catch (e: Exception) {
        -1
    }

    private fun iso(ms: Long): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(ms))

    companion object {
        fun schedule(context: Context) {
            val request = OneTimeWorkRequestBuilder<ReportWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("send_reports", ExistingWorkPolicy.KEEP, request)
        }
    }
}
