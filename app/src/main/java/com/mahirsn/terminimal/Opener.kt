package com.mahirsn.terminimal

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

class OpenProvider : FileProvider()

internal object Opener {
    private val scheme = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://")

    fun open(context: Context, target: String, pid: Int, home: File, rootfs: File?) {
        val message = try {
            if (scheme.containsMatchIn(target) && !target.startsWith("file://", ignoreCase = true)) {
                launch(context, Intent(Intent.ACTION_VIEW, Uri.parse(target)))
            } else {
                val path = if (target.startsWith("file://", true)) Uri.parse(target).path.orEmpty() else target
                val dirs = if (rootfs == null) cwds(pid).map { it.path } else guestCwds(pid, rootfs) + GUEST_HOME
                val file = resolve(path, dirs, home, rootfs)
                when {
                    file == null -> "No file named $path"
                    file.isDirectory -> "${file.name} is a folder"
                    else -> openFile(context, file)
                }
            }
        } catch (_: ActivityNotFoundException) {
            "No app can open $target"
        } catch (e: Exception) {
            "Could not open $target: ${e.message}"
        }
        if (message != null) Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    private fun openFile(context: Context, file: File): String? {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.open", file)
        val type = mime(file.name)
        val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, type)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return launch(context, view)
    }

    private fun launch(context: Context, intent: Intent): String? {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return null
    }

    fun mime(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
    }

    const val GUEST_HOME = "/root"
    const val CWD_PREFIX = ".terminimal-cwd-"
    const val REPORT_CWD = "PROMPT_COMMAND=printf %s \"\$PWD\" > /tmp/$CWD_PREFIX\$\$ 2>/dev/null; history -a 2>/dev/null"

    fun resolve(path: String, cwds: List<String>, home: File, rootfs: File?): File? {
        val guestHome = if (rootfs != null) GUEST_HOME else home.path
        val expanded = when {
            path == "~" -> guestHome
            path.startsWith("~/") -> guestHome + path.substring(1)
            else -> path
        }
        val candidates = if (expanded.startsWith("/")) listOf(host(expanded, rootfs))
            else cwds.map { host(it.trimEnd('/') + "/" + expanded, rootfs) }
        return candidates.firstOrNull { it.exists() }
    }

    private fun host(path: String, rootfs: File?): File {
        if (rootfs == null) return File(path)
        val shared = "/storage/emulated/0"
        return when {
            path == "/sdcard" || path.startsWith("/sdcard/") -> File(shared + path.removePrefix("/sdcard"))
            path.startsWith("/storage/") -> File(path)
            else -> runCatching { com.mahirsn.terminimal.linux.Rootfs(rootfs).resolve(path).toFile() }
                .getOrElse { File(rootfs, path.removePrefix("/")) }
        }
    }

    fun guestCwds(pid: Int, rootfs: File): List<String> = chain(pid).mapNotNull { id ->
        runCatching { File(rootfs, "tmp/$CWD_PREFIX$id").readText().trim() }.getOrNull()?.takeIf { it.startsWith("/") }
    }

    private fun cwds(pid: Int): List<File> =
        chain(pid).mapNotNull { runCatching { File("/proc/$it/cwd").canonicalFile }.getOrNull() }

    private fun chain(pid: Int): List<Int> {
        if (pid <= 0) return emptyList()
        val children = HashMap<Int, MutableList<Int>>()
        File("/proc").listFiles().orEmpty().forEach { dir ->
            val child = dir.name.toIntOrNull() ?: return@forEach
            val stat = runCatching { File(dir, "stat").readText() }.getOrNull() ?: return@forEach
            val parent = stat.substringAfterLast(')').trim().split(' ').getOrNull(1)?.toIntOrNull() ?: return@forEach
            children.getOrPut(parent) { ArrayList() } += child
        }
        val chain = ArrayList<Int>()
        var current = pid
        while (chain.size < 16) {
            chain += current
            current = children[current]?.maxOrNull() ?: break
        }
        return chain.asReversed()
    }
}
