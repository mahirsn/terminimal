package com.mahirsn.terminimal.linux

import com.mahirsn.terminimal.Abi
import android.content.Context
import android.net.ConnectivityManager
import android.system.Os
import com.mahirsn.terminimal.terminal.Launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

data class Preset(val name: String, val image: String, val note: String)

val presets = listOf(
    Preset("Ubuntu", "ubuntu:24.04", "24.04 LTS"),
    Preset("Debian", "debian:trixie", "13 trixie"),
    Preset("Alpine", "alpine:latest", "Small, musl based"),
    Preset("Fedora", "fedora:latest", "Latest release"),
    Preset("Arch Linux", "archlinux:latest", "x86_64 only"),
    Preset("Kali", "kalilinux/kali-rolling", "Rolling"),
    Preset("openSUSE", "opensuse/tumbleweed", "Tumbleweed"),
)

data class Distro(val id: String, val name: String, val image: String, val env: List<String>, val workdir: String) {
    fun toJson(): JSONObject = JSONObject()
        .put("name", name).put("image", image).put("env", JSONArray(env)).put("workdir", workdir)

    companion object {
        fun fromJson(id: String, json: JSONObject) = Distro(
            id, json.getString("name"), json.getString("image"),
            json.optJSONArray("env")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty(),
            json.optString("workdir")
        )
    }
}

class DistroStore(private val context: Context) {
    private val dir = File(context.filesDir, "distros")

    val architecture: String = Abi.oci().first

    fun list(): List<Distro> = dir.listFiles().orEmpty()
        .mapNotNull { folder ->
            val meta = File(folder, META)
            if (!meta.isFile || !File(folder, ROOTFS).isDirectory) return@mapNotNull null
            runCatching { Distro.fromJson(folder.name, JSONObject(meta.readText())) }.getOrNull()
        }
        .sortedBy { it.name.lowercase() }

    fun newId(name: String): String {
        val base = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "linux" }.take(32)
        var id = base
        var n = 2
        while (File(dir, id).exists()) id = "$base-${n++}"
        return id
    }

    fun install(
        id: String, name: String, ref: ImageRef,
        progress: (stage: String, done: Long, total: Long) -> Unit, cancelled: () -> Boolean
    ): Distro {
        val folder = File(dir, id)
        val rootfs = File(folder, ROOTFS)
        val downloads = File(context.cacheDir, "layers/$id")
        try {
            check(rootfs.mkdirs()) { "Unable to create $rootfs" }
            downloads.mkdirs()
            progress("Resolving ${ref}", 0, 0)
            val registry = Registry(architecture, Abi.oci().second)
            val image = registry.resolve(ref)
            val total = image.layers.sumOf { it.size }
            var before = 0L
            image.layers.forEachIndexed { index, blob ->
                if (cancelled()) throw InterruptedException()
                val file = File(downloads, blob.digest.removePrefix("sha256:"))
                val label = if (image.layers.size == 1) "Downloading" else "Downloading layer ${index + 1} of ${image.layers.size}"
                registry.download(ref, blob, file) { done ->
                    if (cancelled()) throw InterruptedException()
                    progress(label, before + done, total)
                }
                before += blob.size
            }
            val rootfsWriter = Rootfs(rootfs)
            image.layers.forEachIndexed { index, blob ->
                if (cancelled()) throw InterruptedException()
                progress("Extracting" + if (image.layers.size == 1) "" else " ${index + 1} of ${image.layers.size}", 0, 0)
                rootfsWriter.apply(File(downloads, blob.digest.removePrefix("sha256:")))
            }
            prepare(rootfs)
            val distro = Distro(id, name, ref.toString(), image.env, image.workdir)
            File(folder, META).writeText(distro.toJson().toString(2))
            return distro
        } catch (error: Throwable) {
            if (folder.exists()) Rootfs.delete(folder.toPath())
            throw error
        } finally {
            downloads.deleteRecursively()
        }
    }

    fun remove(distro: Distro) {
        val folder = File(dir, distro.id)
        if (folder.exists()) Rootfs.delete(folder.toPath())
    }

    private fun prepare(rootfs: File) {
        val etc = File(rootfs, "etc").apply { mkdirs() }
        File(rootfs, "root").mkdirs()
        File(rootfs, "tmp").apply { mkdirs(); setWritable(true, false) }
        replace(File(etc, "hosts"), "127.0.0.1 localhost\n::1 localhost ip6-localhost ip6-loopback\n")
        replace(File(etc, "hostname"), "terminimal\n")
        val proc = File(rootfs, ".proc").apply { mkdirs() }
        File(proc, "loadavg").writeText("0.12 0.07 0.02 2/165 765\n")
        File(proc, "uptime").writeText("7713.21 64612.65\n")
        File(proc, "version").writeText("Linux version ${System.getProperty("os.version")} (terminimal)\n")
        File(proc, "stat").writeText(FAKE_STAT)
        File(proc, "vmstat").writeText("nr_free_pages 146031\n")
        File(proc, "cap_last_cap").writeText("40\n")
    }

    private fun replace(file: File, text: String) {
        if (file.exists() || isLink(file)) Rootfs.delete(file.toPath())
        file.writeText(text)
    }

    private fun isLink(file: File) = java.nio.file.Files.isSymbolicLink(file.toPath())

    fun rootfs(distro: Distro) = File(File(dir, distro.id), ROOTFS)

    fun launch(distro: Distro): Launch {
        val folder = File(dir, distro.id)
        val rootfs = File(folder, ROOTFS)
        val native = context.applicationInfo.nativeLibraryDir
        val libs = linkLibraries(native)
        val tmp = File(context.cacheDir, "proot").apply { mkdirs() }
        writeResolvConf(rootfs)
        runCatching { nameAndroidGroups(rootfs) }

        val proc = File(rootfs, ".proc").path
        val shell = listOf("/bin/bash", "/usr/bin/bash", "/bin/ash", "/bin/sh").first { exists(rootfs, it) }
        val path = distro.env.firstOrNull { it.startsWith("PATH=") }
            ?: "PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin"
        val guestEnv = listOf(
            "HOME=/root", "USER=root", "LOGNAME=root", "SHELL=$shell", "TERM=xterm-256color",
            "LANG=C.UTF-8", "TMPDIR=/tmp", "COLORTERM=truecolor", path,
            com.mahirsn.terminimal.Opener.REPORT_CWD
        ) + distro.env.filter { e ->
            val key = e.substringBefore('=')
            key !in setOf("PATH", "HOME", "TERM", "SHELL", "USER", "HOSTNAME")
        }

        val args = buildList {
            add("proot")
            addAll(listOf("--kill-on-exit", "--link2symlink", "--sysvipc", "-0", "-L"))
            addAll(listOf("-r", rootfs.path, "-w", "/root"))
            for (bind in listOf("/dev", "/proc", "/sys", "/dev/urandom:/dev/random",
                "/proc/self/fd:/dev/fd", "/proc/self/fd/0:/dev/stdin", "/proc/self/fd/1:/dev/stdout",
                "/proc/self/fd/2:/dev/stderr")) {
                add("-b"); add(bind)
            }
            for ((file, target) in listOf("loadavg" to "/proc/loadavg", "stat" to "/proc/stat",
                "uptime" to "/proc/uptime", "version" to "/proc/version", "vmstat" to "/proc/vmstat",
                "cap_last_cap" to "/proc/sys/kernel/cap_last_cap")) {
                add("-b"); add("$proc/$file:$target")
            }
            val storage = File("/storage/emulated/0")
            if (storage.canRead()) { add("-b"); add("${storage.path}:/sdcard") }
            add("/usr/bin/env"); add("-i")
            addAll(guestEnv)
            add(shell); add("-l")
        }
        val hostEnv = listOf(
            "PROOT_LOADER=$native/libproot-loader.so",
            "PROOT_TMP_DIR=${tmp.path}",
            "LD_LIBRARY_PATH=${libs.path}:$native",
            "PATH=/system/bin",
            "TERM=xterm-256color",
        )
        return Launch("$native/libproot.so", args, folder.path, hostEnv)
    }

    private fun exists(rootfs: File, path: String) =
        runCatching { java.nio.file.Files.exists(Rootfs(rootfs).resolve(path)) }.getOrDefault(false)

    private fun linkLibraries(native: String): File {
        val libs = File(context.filesDir, "lib").apply { mkdirs() }
        val link = File(libs, "libtalloc.so.2")
        val target = "$native/libtalloc.so"
        val current = runCatching { Os.readlink(link.path) }.getOrNull()
        if (current != target) {
            link.delete()
            Os.symlink(target, link.path)
        }
        return libs
    }

    private fun nameAndroidGroups(rootfs: File) {
        val group = File(rootfs, "etc/group")
        if (!group.isFile || java.nio.file.Files.isSymbolicLink(group.toPath())) return
        val gids = runCatching {
            File("/proc/self/status").readLines().first { it.startsWith("Groups:") }
                .substringAfter(':').trim().split(Regex("\\s+")).mapNotNull { it.toIntOrNull() }
        }.getOrDefault(emptyList()) + Os.getgid()
        val existing = group.readLines().mapNotNull { it.split(':').getOrNull(2)?.toIntOrNull() }.toSet()
        val missing = gids.distinct().filter { it !in existing }
        if (missing.isNotEmpty()) group.appendText(missing.joinToString("") { "aid_$it:x:$it:root\n" })
    }

    private fun writeResolvConf(rootfs: File) {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        val servers = runCatching {
            connectivity?.let { it.getLinkProperties(it.activeNetwork)?.dnsServers }
                ?.mapNotNull { it.hostAddress?.substringBefore('%') }.orEmpty()
        }.getOrDefault(emptyList())
        val lines = (servers + listOf("1.1.1.1", "8.8.8.8")).distinct().take(3).joinToString("") { "nameserver $it\n" }
        try {
            replace(File(rootfs, "etc/resolv.conf"), lines)
        } catch (error: IOException) {
        }
    }

    private companion object {
        const val META = "distro.json"
        const val ROOTFS = "rootfs"
        const val FAKE_STAT = "cpu  1957 0 2877 93280 262 342 254 87 0 0\n" +
            "cpu0 31 0 226 12027 82 10 4 9 0 0\nintr 63361 0 0 0\nctxt 38014093\nbtime 1694292441\n" +
            "processes 26442\nprocs_running 1\nprocs_blocked 0\nsoftirq 75663 0 5903 6 25375 10774 0 243 11685 0 21677\n"
    }
}
