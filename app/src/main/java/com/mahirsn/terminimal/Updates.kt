package com.mahirsn.terminimal

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

internal data class Release(val tag: String, val code: Long, val notes: String, val url: String, val size: Long)

internal sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object Current : UpdateState
    data class Available(val release: Release) : UpdateState
    data class Downloading(val release: Release, val progress: Float) : UpdateState
    data class Ready(val release: Release, val file: File) : UpdateState
    data class Failed(val message: String) : UpdateState
}

internal fun releaseCode(tag: String): Long? {
    val parts = tag.trimStart('v').split('.').map { it.toLongOrNull() ?: return null }
    if (parts.size != 3) return null
    return parts[0] * 1_000_000 + parts[1] * 1_000 + parts[2]
}

internal fun releaseNotes(body: String): String = body.substringBefore("### Downloads").lines()
    .map { it.trimEnd() }
    .map { line ->
        when {
            line.startsWith("#") -> line.trimStart('#', ' ')
            line.startsWith("- ") || line.startsWith("* ") -> "•  " + line.drop(2)
            else -> line
        }
    }
    .joinToString("\n").trim()

internal fun pickAsset(names: List<String>, abi: String?): String? =
    names.firstOrNull { it == "terminimal-$abi.apk" } ?: names.firstOrNull { it == "terminimal-universal.apk" }

internal class Updater(private val context: Context) {
    private val prefs = context.getSharedPreferences("updates", 0)
    private val info = context.packageManager.getPackageInfo(context.packageName, 0)
    val version: String = info.versionName ?: "?"
    val installed: Long = info.longVersionCode
    val enabled = context.packageName == "tm.mahirsn"
    var state by mutableStateOf<UpdateState>(UpdateState.Idle)
        internal set
    var prompt by mutableStateOf(false)

    private val abi = Abi.current

    suspend fun check(manual: Boolean = false) {
        if (!enabled || state is UpdateState.Checking || state is UpdateState.Downloading) return
        state = UpdateState.Checking
        state = runCatching { withContext(Dispatchers.IO) { latest() } }.fold(
            onSuccess = { release ->
                if (release != null && release.code > installed) {
                    if (manual || prefs.getString("dismissed", null) != release.tag) prompt = true
                    UpdateState.Available(release)
                } else UpdateState.Current
            },
            onFailure = { UpdateState.Failed(it.message ?: "Couldn't reach GitHub") }
        )
    }

    fun later(release: Release) {
        prefs.edit().putString("dismissed", release.tag).apply()
        prompt = false
    }

    private fun latest(): Release? {
        val json = JSONObject(fetch("https://api.github.com/repos/mahirsn/terminimal/releases/latest"))
        val tag = json.getString("tag_name")
        val code = releaseCode(tag) ?: return null
        val assets = json.getJSONArray("assets")
        val list = (0 until assets.length()).map { assets.getJSONObject(it) }
        val name = pickAsset(list.map { it.getString("name") }, abi) ?: return null
        val asset = list.first { it.getString("name") == name }
        return Release(tag, code, releaseNotes(json.optString("body")), asset.getString("browser_download_url"), asset.optLong("size"))
    }

    private fun fetch(address: String): String {
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        try {
            if (connection.responseCode != 200) throw IllegalStateException("GitHub answered ${connection.responseCode}")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    suspend fun download() {
        val release = (state as? UpdateState.Available)?.release ?: return
        state = UpdateState.Downloading(release, 0f)
        state = runCatching {
            withContext(Dispatchers.IO) {
                val dir = File(context.cacheDir, "updates").apply { deleteRecursively(); mkdirs() }
                val file = File(dir, "terminimal-${release.tag}.apk")
                val connection = URL(release.url).openConnection() as HttpURLConnection
                try {
                    val total = connection.contentLengthLong.takeIf { it > 0 } ?: release.size
                    connection.inputStream.use { input ->
                        file.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var done = 0L
                            var shown = 0f
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                output.write(buffer, 0, read)
                                done += read
                                val progress = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
                                if (progress - shown >= .01f) {
                                    shown = progress
                                    withContext(Dispatchers.Main) { state = UpdateState.Downloading(release, progress) }
                                }
                            }
                        }
                    }
                } finally {
                    connection.disconnect()
                }
                UpdateState.Ready(release, file)
            }
        }.getOrElse { UpdateState.Failed(it.message ?: "Download failed") }
        (state as? UpdateState.Ready)?.let { install(it.file) }
    }

    fun install(file: File) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    suspend fun start() {
        when (val current = state) {
            is UpdateState.Ready -> install(current.file)
            is UpdateState.Available -> download()
            UpdateState.Idle, UpdateState.Current, is UpdateState.Failed -> check(manual = true)
            else -> Unit
        }
    }
}

internal val LocalUpdater = staticCompositionLocalOf<Updater?> { null }

internal fun updateDetail(updater: Updater): String = when (val state = updater.state) {
    UpdateState.Idle, UpdateState.Current -> "Version ${updater.version} · up to date"
    UpdateState.Checking -> "Version ${updater.version} · checking…"
    is UpdateState.Available -> "${state.release.tag} is available"
    is UpdateState.Downloading -> "Downloading ${state.release.tag} · ${(state.progress * 100).toInt()}%"
    is UpdateState.Ready -> "${state.release.tag} downloaded · tap to install"
    is UpdateState.Failed -> "Version ${updater.version} · ${state.message}"
}

@Composable
internal fun UpdateDialog(updater: Updater, start: () -> Unit) {
    val release = when (val state = updater.state) {
        is UpdateState.Available -> state.release
        is UpdateState.Downloading -> state.release
        is UpdateState.Ready -> state.release
        else -> null
    }
    if (!updater.prompt || release == null) return
    val downloading = updater.state as? UpdateState.Downloading
    Dialog(onDismissRequest = { if (downloading == null) updater.later(release) }) {
        Column(
            Modifier.widthIn(max = 440.dp).fillMaxWidth().background(Chrome.card, RoundedCornerShape(24.dp))
                .padding(start = 24.dp, end = 16.dp, top = 22.dp, bottom = 12.dp)
        ) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                BrandMark(40.dp)
                Spacer(Modifier.width(14.dp))
                Column {
                    BasicText("Update available", style = Chrome.boldTitle.copy(fontSize = 20.sp))
                    BasicText("${updater.version} → ${release.tag.trimStart('v')}", style = Chrome.cardCaption)
                }
            }
            if (release.notes.isNotEmpty()) {
                BasicText("What's new", Modifier.padding(top = 18.dp, bottom = 6.dp),
                    style = Chrome.row.copy(fontWeight = FontWeight.Medium))
                BasicText(
                    release.notes, Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()).padding(end = 8.dp),
                    style = Chrome.cardCaption.copy(fontSize = 15.sp, lineHeight = 21.sp)
                )
            }
            if (downloading != null) {
                Box(Modifier.padding(top = 18.dp, end = 8.dp).fillMaxWidth().height(4.dp).background(Chrome.field, CircleShape)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(downloading.progress).background(Chrome.accent, CircleShape))
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (downloading == null) {
                    Control({ updater.later(release) }, inset = 4.dp) {
                        BasicText("Later", Modifier.padding(horizontal = 12.dp), style = Chrome.row.copy(color = Chrome.muted))
                    }
                }
                Control(
                    { if (downloading == null) start() }, inset = 4.dp, fill = Chrome.accent,
                    shape = RoundedCornerShape(12.dp), inverted = true
                ) {
                    BasicText(
                        if (downloading != null) "Downloading ${(downloading.progress * 100).toInt()}%" else "Update",
                        Modifier.padding(horizontal = 18.dp),
                        style = Chrome.row.copy(color = Chrome.onAccent, fontWeight = FontWeight.Medium)
                    )
                }
            }
        }
    }
}

@Composable
internal fun SetupDialog(service: ShellService) {
    if (!service.waiting) return
    val setup = service.setup
    val failed = setup?.error
    Dialog(onDismissRequest = service::stopWaiting) {
        Column(
            Modifier.widthIn(max = 440.dp).fillMaxWidth().background(Chrome.card, RoundedCornerShape(24.dp))
                .padding(start = 24.dp, end = 16.dp, top = 22.dp, bottom = 12.dp)
        ) {
            BasicText(if (failed != null) "Package setup failed" else "Setting up packages", style = Chrome.boldTitle.copy(fontSize = 20.sp))
            BasicText(
                failed ?: "The shell opens with bash, pkg and apt once this finishes. ${setup?.stage ?: "Starting"}",
                Modifier.padding(top = 10.dp, end = 8.dp),
                style = Chrome.cardCaption.copy(fontSize = 15.sp, lineHeight = 21.sp)
            )
            if (failed == null) {
                Box(Modifier.padding(top = 18.dp, end = 8.dp).fillMaxWidth().height(4.dp).background(Chrome.field, CircleShape)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(setup?.fraction ?: 0f).background(Chrome.accent, CircleShape))
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.End) {
                Control(service::stopWaiting, inset = 4.dp) {
                    BasicText("Cancel", Modifier.padding(horizontal = 12.dp), style = Chrome.row.copy(color = Chrome.muted))
                }
                if (failed != null) {
                    Control({ service.stopWaiting(); service.open() }, inset = 4.dp) {
                        BasicText("Retry", Modifier.padding(horizontal = 12.dp), style = Chrome.row.copy(color = Chrome.accent))
                    }
                }
                Control(service::openSystemShell, inset = 4.dp) {
                    BasicText("Use system shell", Modifier.padding(horizontal = 12.dp), style = Chrome.row.copy(color = Chrome.accent))
                }
            }
        }
    }
}
