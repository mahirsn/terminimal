package com.mahirsn.terminimal

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

class OpenProvider : FileProvider(R.xml.open)

internal object Opener {
    private val scheme = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://")

    fun open(context: Context, target: String, pid: Int, home: File, rootfs: File?) {
        val message = try {
            if (scheme.containsMatchIn(target) && !target.startsWith("file://", ignoreCase = true)) {
                launch(context, Intent(Intent.ACTION_VIEW, Uri.parse(target)))
            } else {
                val path = if (target.startsWith("file://", true)) Uri.parse(target).path.orEmpty() else target
                val file = resolve(path, cwds(pid), home, rootfs)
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

    fun resolve(path: String, cwds: List<File>, home: File, rootfs: File?): File? {
        val guestHome = if (rootfs != null) "/root" else home.path
        val expanded = when {
            path == "~" -> guestHome
            path.startsWith("~/") -> guestHome + path.substring(1)
            else -> path
        }
        val candidates = if (expanded.startsWith("/")) listOf(host(expanded, rootfs))
            else cwds.map { File(it, expanded) }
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

    private fun cwds(pid: Int): List<File> {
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
        return chain.asReversed().mapNotNull { runCatching { File("/proc/$it/cwd").canonicalFile }.getOrNull() }
    }
}
