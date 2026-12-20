package com.mahirsn.terminimal

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption

object Storage {
    const val REQUEST = 7

    fun granted(context: Context): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    fun request(activity: Activity) {
        if (Build.VERSION.SDK_INT < 30) {
            activity.requestPermissions(
                arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE), REQUEST
            )
            return
        }
        val own = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${activity.packageName}"))
        try {
            activity.startActivity(own)
        } catch (_: ActivityNotFoundException) {
            activity.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
        }
    }

    fun targets(context: Context): List<Pair<String, File>> {
        val shared = Environment.getExternalStorageDirectory()
        fun public(type: String) = Environment.getExternalStoragePublicDirectory(type)
        val fixed = listOf(
            "shared" to shared,
            "downloads" to public(Environment.DIRECTORY_DOWNLOADS),
            "documents" to public(Environment.DIRECTORY_DOCUMENTS),
            "dcim" to public(Environment.DIRECTORY_DCIM),
            "pictures" to public(Environment.DIRECTORY_PICTURES),
            "music" to public(Environment.DIRECTORY_MUSIC),
            "movies" to public(Environment.DIRECTORY_MOVIES),
        )
        val external = context.getExternalFilesDirs(null).filterNotNull()
            .mapIndexed { i, dir -> "external-$i" to dir }
        return fixed + external
    }

    fun linked(home: File, targets: List<Pair<String, File>>): Boolean {
        val dir = File(home, "storage")
        return targets.isNotEmpty() && targets.all { (name, target) ->
            val link = File(dir, name).toPath()
            Files.isSymbolicLink(link) && Files.readSymbolicLink(link).toString() == target.path
        }
    }

    fun link(home: File, targets: List<Pair<String, File>>): List<String> {
        val dir = File(home, "storage")
        val path = dir.toPath()
        if (Files.isSymbolicLink(path)) Files.delete(path)
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("Unable to create $dir")
        val kept = ArrayList<String>()
        dir.list()?.forEach { name ->
            val entry = File(dir, name).toPath()
            when {
                Files.isSymbolicLink(entry) -> Files.delete(entry)
                Files.isDirectory(entry, LinkOption.NOFOLLOW_LINKS) && File(dir, name).list().isNullOrEmpty() -> Files.delete(entry)
                else -> kept += name
            }
        }
        for ((name, target) in targets) {
            if (name in kept) continue
            target.mkdirs()
            Files.createSymbolicLink(File(dir, name).toPath(), target.toPath())
        }
        return kept
    }
}
