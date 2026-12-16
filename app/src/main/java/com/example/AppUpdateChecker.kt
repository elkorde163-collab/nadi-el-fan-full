package com.example

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File

private data class AvailableAppUpdate(
    val versionName: String,
    val versionCode: Long,
    val downloadUrl: String
)

@Composable
fun AppUpdateChecker() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var update by remember { mutableStateOf<AvailableAppUpdate?>(null) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }
    var checking by remember { mutableStateOf(true) }
    var downloading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        update = withContext(Dispatchers.IO) { findAvailableUpdate(context) }
        checking = false
    }

    val availableUpdate = update
    if (availableUpdate != null) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("تحديث جديد من نادي الفن") },
            text = {
                Text(
                    message ?: if (downloading) {
                        "جارٍ تنزيل الإصدار ${availableUpdate.versionName}..."
                    } else {
                        "يتوفر الإصدار ${availableUpdate.versionName}. نزّله الآن للحصول على أحدث التحسينات."
                    }
                )
            },
            confirmButton = {
                Button(
                    enabled = !downloading,
                    onClick = {
                        scope.launch {
                            val apk = downloadedApk
                            if (apk != null && apk.exists()) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                                    !context.packageManager.canRequestPackageInstalls()
                                ) {
                                    message = "اسمح للتطبيق بتثبيت التطبيقات من هذا المصدر، ثم ارجع واضغط متابعة التثبيت."
                                    context.startActivity(
                                        Intent(
                                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                            Uri.parse("package:${context.packageName}")
                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                    return@launch
                                }
                                launchApkInstaller(context, apk)
                                return@launch
                            }

                            downloading = true
                            message = null
                            try {
                                val file = withContext(Dispatchers.IO) {
                                    downloadUpdate(context, availableUpdate.downloadUrl)
                                }
                                downloadedApk = file
                                downloading = false
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                                    !context.packageManager.canRequestPackageInstalls()
                                ) {
                                    message = "تم التنزيل. اسمح بالتثبيت من هذا المصدر، ثم ارجع واضغط متابعة التثبيت."
                                    context.startActivity(
                                        Intent(
                                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                            Uri.parse("package:${context.packageName}")
                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                } else {
                                    launchApkInstaller(context, file)
                                }
                            } catch (error: Exception) {
                                downloading = false
                                message = "تعذر تنزيل التحديث. تحقق من اتصال الإنترنت وحاول مرة أخرى."
                            }
                        }
                    }
                ) {
                    Text(
                        when {
                            downloading -> "جارٍ التنزيل..."
                            downloadedApk != null -> "متابعة التثبيت"
                            else -> "تنزيل التحديث"
                        }
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { update = null }) {
                    Text("لاحقاً")
                }
            }
        )
    }
}

private fun findAvailableUpdate(context: android.content.Context): AvailableAppUpdate? {
    return try {
        val request = Request.Builder()
            .url("https://api.github.com/repos/elkorde163-collab/nadi-el-fan-full/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "NadiElFan-Android")
            .build()
        val response = OkHttpClient().newCall(request).execute()
        response.use {
            if (!it.isSuccessful) return null
            val release = JSONObject(it.body?.string().orEmpty())
            val assets = release.optJSONArray("assets") ?: return null
            var apkUrl: String? = null
            for (index in 0 until assets.length()) {
                val asset = assets.optJSONObject(index) ?: continue
                val name = asset.optString("name")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url")
                    break
                }
            }
            val url = apkUrl?.takeIf { it.startsWith("https://") } ?: return null
            val tag = release.optString("tag_name")
            val versionCode = tag.substringAfterLast('.').toLongOrNull() ?: return null
            val versionName = tag.removePrefix("v")
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            val installedVersion = if (Build.VERSION.SDK_INT >= 28) {
                packageInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                packageInfo.versionCode.toLong()
            }
            if (versionCode > installedVersion) {
                AvailableAppUpdate(versionName, versionCode, url)
            } else {
                null
            }
        }
    } catch (_: Exception) {
        null
    }
}

private fun downloadUpdate(context: android.content.Context, url: String): File {
    val request = Request.Builder()
        .url(url)
        .header("Accept", "application/octet-stream")
        .header("User-Agent", "NadiElFan-Android")
        .build()
    val response = OkHttpClient().newCall(request).execute()
    response.use {
        if (!it.isSuccessful) error("Download failed: ${it.code}")
        val body = it.body ?: error("Empty download")
        val directory = File(context.cacheDir, "updates").apply { mkdirs() }
        val apk = File(directory, "nadi-el-fan-update.apk")
        body.byteStream().use { input ->
            apk.outputStream().use { output -> input.copyTo(output) }
        }
        if (apk.length() == 0L) error("Downloaded APK is empty")
        return apk
    }
}

private fun launchApkInstaller(context: android.content.Context, apk: File) {
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        apk
    )
    val installIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(installIntent)
}
