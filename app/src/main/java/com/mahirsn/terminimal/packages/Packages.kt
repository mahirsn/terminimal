package com.mahirsn.terminimal.packages

import com.mahirsn.terminimal.Abi
import android.content.Context
import android.os.Build
import android.system.Os
import com.mahirsn.terminimal.terminal.Launch
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream

class Packages(private val context: Context) {
    private val app = context.packageName
    val root = File("/data/data/$app/files")
    val prefix = File(root, "usr")
    val home = File(root, "home")
    private val bootstrap = Bootstrap.forDevice()
    private val linker = Abi.linker

    val supported get() = app.length == UPSTREAM.length && bootstrap != null && File(linker).exists()
    val installed get() = File(prefix, READY).isFile
    val requests = File(root, ".terminimal")

    fun launch(): Launch {
        check(home.isDirectory || home.mkdirs()) { "Unable to create the home directory" }
        val usr = prefix.path
        val passed = listOf("ANDROID_ROOT", "ANDROID_DATA", "ANDROID_ART_ROOT", "ANDROID_I18N_ROOT",
            "ANDROID_RUNTIME_ROOT", "ANDROID_TZDATA_ROOT", "ANDROID_STORAGE", "EXTERNAL_STORAGE",
            "BOOTCLASSPATH", "DEX2OATBOOTCLASSPATH", "SYSTEMSERVERCLASSPATH")
            .mapNotNull { key -> System.getenv(key)?.let { "$key=$it" } }
        return Launch(
            linker, listOf(linker, "$usr/bin/bash", "-l"), home.path,
            passed + listOf(
                "HOME=${home.path}",
                "PREFIX=$usr",
                "PATH=$usr/bin",
                "TMPDIR=$usr/tmp",
                "SHELL=$usr/bin/bash",
                "LD_PRELOAD=$usr/lib/libtermux-exec-ld-preload.so",
                "TERM=xterm-256color",
                "COLORTERM=truecolor",
                "LANG=en_US.UTF-8",
                "PROMPT_COMMAND=history -a",
                "TERMUX__ROOTFS=${root.path}",
                "TERMUX__PREFIX=$usr",
                "TERMUX__HOME=${home.path}",
                "TERMUX_APP__DATA_DIR=/data/data/$app",
                "TERMUX_APP__PACKAGE_NAME=$app",
                "ANDROID__BUILD_VERSION_SDK=${Build.VERSION.SDK_INT}",
            )
        )
    }

    fun install(progress: (String, Float) -> Unit, cancelled: () -> Boolean) {
        val boot = checkNotNull(bootstrap) { "This device's CPU has no Termux packages" }
        check(supported) { "Packages need the release build" }
        val zip = File(context.cacheDir, "bootstrap-${boot.arch}.zip")
        if (!zip.isFile || sha256(zip) != boot.sha256) download(boot, zip, progress, cancelled)
        val staging = File(root, "usr-staging")
        staging.deleteRecursively()
        check(staging.mkdirs()) { "Unable to create $staging" }
        unpack(zip, staging, progress, cancelled)
        writeHooks(staging)
        check(!cancelled()) { "Cancelled" }
        prefix.deleteRecursively()
        check(staging.renameTo(prefix)) { "Unable to move the package environment into place" }
        File(prefix, "tmp").mkdirs()
        home.mkdirs()
        File(prefix, READY).writeText(boot.release)
        zip.delete()
    }

    private fun download(boot: Bootstrap, target: File, progress: (String, Float) -> Unit, cancelled: () -> Boolean) {
        val connection = (URL(boot.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000; readTimeout = 60_000; instanceFollowRedirects = true
        }
        try {
            if (connection.responseCode != 200) throw IOException("Download failed: HTTP ${connection.responseCode}")
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: boot.size
            val digest = MessageDigest.getInstance("SHA-256")
            var done = 0L
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        if (cancelled()) throw IOException("Cancelled")
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        digest.update(buffer, 0, n)
                        done += n
                        progress("Downloading", done.toFloat() / total)
                    }
                }
            }
            val actual = digest.digest().hex()
            if (actual != boot.sha256) {
                target.delete()
                throw IOException("The download did not match its SHA-256 checksum")
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun unpack(zip: File, target: File, progress: (String, Float) -> Unit, cancelled: () -> Boolean) {
        val base = target.canonicalPath + File.separator
        val links = ArrayList<Pair<String, String>>()
        val total = zip.length().toFloat()
        var read = 0L
        ZipInputStream(zip.inputStream().buffered()).use { input ->
            while (true) {
                val entry = input.nextEntry ?: break
                if (cancelled()) throw IOException("Cancelled")
                val file = File(target, entry.name)
                require(file.canonicalPath.startsWith(base)) { "Archive entry ${entry.name} leaves the prefix" }
                when {
                    entry.name == "SYMLINKS.txt" -> input.readBytes().decodeToString().lineSequence()
                        .filter { it.isNotBlank() }
                        .forEach { line ->
                            val parts = line.split('←')
                            require(parts.size == 2) { "Malformed symlink line: $line" }
                            links += relocate(parts[0]) to parts[1]
                        }
                    entry.isDirectory -> file.mkdirs()
                    else -> {
                        file.parentFile?.mkdirs()
                        val bytes = input.readBytes()
                        file.writeBytes(relocate(bytes, app))
                        read += entry.compressedSize.coerceAtLeast(0)
                        if (executable(entry.name)) Os.chmod(file.path, "700".toInt(8))
                        progress("Unpacking", read / total)
                    }
                }
            }
        }
        for ((destination, name) in links) {
            val link = File(target, name)
            require(link.canonicalFile.parentFile!!.canonicalPath.startsWith(target.canonicalPath)) { "Symlink $name leaves the prefix" }
            link.parentFile?.mkdirs()
            Os.symlink(destination, link.path)
        }
        val lib = File(target, "lib")
        File(lib, "libtermux-exec-linker-ld-preload.so").takeIf { it.isFile }
            ?.copyTo(File(lib, "libtermux-exec-ld-preload.so"), overwrite = true)
    }

    private fun writeHooks(target: File) {
        val usr = prefix.path
        val hook = File(target, "libexec/terminimal-relocate")
        hook.parentFile?.mkdirs()
        hook.writeText(
            """
            |#!$usr/bin/sh
            |# Rewrites the upstream Termux prefix inside packages before dpkg unpacks them.
            |# Both IDs have the same length, so binaries keep their layout.
            |set -e
            |umask 022
            |export LC_ALL=C
            |from='$UPSTREAM'; to='$app'
            |while read -r deb; do
            |  case "${'$'}deb" in *.deb) ;; *) continue ;; esac
            |  [ -f "${'$'}deb" ] || continue
            |  work=${'$'}(mktemp -d "$usr/tmp/relocate.XXXXXX")
            |  dpkg-deb -R "${'$'}deb" "${'$'}work/p"
            |  # Paths in the archive carry the upstream ID as a directory name.
            |  if [ -d "${'$'}work/p/data/data/${'$'}from" ]; then mv "${'$'}work/p/data/data/${'$'}from" "${'$'}work/p/data/data/${'$'}to"; fi
            |  grep -rlF --null "${'$'}from" "${'$'}work/p" | xargs -0 -r sed -i -e "s/com\.termux\.termuxam/@TERMUXAM@/g" -e "s/com\.termux/${'$'}to/g" -e "s/@TERMUXAM@/com.termux.termuxam/g"
            |  find "${'$'}work/p" -type l | while read -r link; do
            |    dest=${'$'}(readlink "${'$'}link")
            |    case "${'$'}dest" in *"${'$'}from"*) ln -sfn "${'$'}(printf %s "${'$'}dest" | sed "s/com\.termux/${'$'}to/g")" "${'$'}link" ;; esac
            |  done
            |  setup="${'$'}work/p/data/data/${'$'}to/files/usr/bin/termux-setup-storage"
            |  if [ -f "${'$'}setup" ]; then
            |    awk -v req='mkdir -p "${requests.path}" && : > "${requests.path}/$STORAGE_REQUEST"' '
            |      skip { if (${'$'}0 !~ /\\${'$'}/) skip = 0; next }
            |      /^[[:space:]]*am broadcast/ { print req; if (${'$'}0 ~ /\\${'$'}/) skip = 1; next }
            |      { print }' "${'$'}setup" > "${'$'}setup.new" && cat "${'$'}setup.new" > "${'$'}setup" && rm "${'$'}setup.new"
            |  fi
            |  chmod 0755 "${'$'}work/p/DEBIAN"
            |  # sed -i leaves rewritten files owner-only; dpkg-deb wants maintainer scripts readable by all.
            |  for script in preinst postinst prerm postrm config; do
            |    if [ -f "${'$'}work/p/DEBIAN/${'$'}script" ]; then chmod 0755 "${'$'}work/p/DEBIAN/${'$'}script"; fi
            |  done
            |  dpkg-deb -b -Zgzip -z1 "${'$'}work/p" "${'$'}deb" >/dev/null
            |  rm -rf "${'$'}work"
            |done
            |""".trimMargin()
        )
        Os.chmod(hook.path, "700".toInt(8))
        val upgrade = File(target, "etc/profile.d/02-terminimal-first-upgrade.sh")
        upgrade.parentFile?.mkdirs()
        upgrade.writeText(
            """
            |# Runs once, on the first login after setup.
            |echo "Updating packages for the first time"
            |if yes | pkg upgrade -y -o Dpkg::Options::=--force-confnew; then
            |  rm -f "$usr/etc/profile.d/02-terminimal-first-upgrade.sh"
            |  clear
            |else
            |  echo "The first update failed. It will run again in the next new session, or run: pkg upgrade"
            |fi
            |""".trimMargin()
        )
        val conf = File(target, "etc/apt/apt.conf.d/99terminimal-relocate")
        conf.parentFile?.mkdirs()
        conf.writeText("DPkg::Pre-Install-Pkgs { \"$usr/libexec/terminimal-relocate\"; };\n")
    }

    private fun relocate(text: String) = text.replace(UPSTREAM, app)

    fun repair() {
        val am = File(prefix, "bin/am")
        if (am.isFile) {
            val text = am.readText()
            val broken = "$app${CLASSES.removePrefix(UPSTREAM)}"
            if (broken in text) am.writeText(text.replace(broken, CLASSES))
        }
        val setup = File(prefix, "bin/termux-setup-storage")
        if (setup.isFile) {
            val text = setup.readText()
            val fixed = requestStorage(text, requests.path)
            if (fixed != text) setup.writeText(fixed)
        }
    }

    private fun executable(name: String) = name.startsWith("bin/") || name.startsWith("libexec") ||
        name.startsWith("lib/apt/apt-helper") || name.startsWith("lib/apt/methods")

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
        }
        return digest.digest().hex()
    }

    private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }

    internal companion object {
        const val UPSTREAM = "com.termux"
        const val READY = ".terminimal-ready"
        const val CLASSES = "com.termux.termuxam"
        const val STORAGE_REQUEST = "storage-request"

        fun requestStorage(script: String, dir: String): String {
            val lines = script.lines()
            val start = lines.indexOfFirst { it.trimStart().startsWith("am broadcast") }
            if (start < 0) return script
            var end = start
            while (end < lines.lastIndex && lines[end].trimEnd().endsWith("\\")) end++
            val request = "mkdir -p \"$dir\" && : > \"$dir/$STORAGE_REQUEST\""
            return (lines.subList(0, start) + request + lines.subList(end + 1, lines.size)).joinToString("\n")
        }

        fun relocate(bytes: ByteArray, app: String): ByteArray {
            val from = UPSTREAM.toByteArray()
            val keep = CLASSES.toByteArray()
            val to = app.toByteArray()
            var i = 0
            while (i <= bytes.size - from.size) {
                if (bytes[i] == from[0] && matches(bytes, i, from) && !matches(bytes, i, keep)) {
                    to.copyInto(bytes, i)
                    i += from.size
                } else i++
            }
            return bytes
        }

        private fun matches(bytes: ByteArray, at: Int, what: ByteArray): Boolean {
            if (at + what.size > bytes.size) return false
            for (j in what.indices) if (bytes[at + j] != what[j]) return false
            return true
        }
    }
}

internal class Bootstrap(val arch: String, val sha256: String, val size: Long) {
    val release = "bootstrap-2026.12.13-r1+apt.android-7"
    val url get() = "https://github.com/termux/termux-packages/releases/download/${release.replace("+", "%2B")}/bootstrap-$arch.zip"

    companion object {
        private val pinned = mapOf(
            "arm64-v8a" to Bootstrap("aarch64", "0a8e54d74183e906585d81e00fb12366b0ded42deb1ff19d43ca3250cb5d1639", 33134919),
            "x86_64" to Bootstrap("x86_64", "bc203962f5e4ce5d2874ad4ec8cbec645b1de46fd2c6d638e6cfa4384edde51b", 33007840),
            "armeabi-v7a" to Bootstrap("arm", "eb4a2297e43b8985d474a46e3eaf8300ad563aa8f0c6b9e4b3619510b11677a7", 29819708),
            "x86" to Bootstrap("i686", "4a8c673edf316b2aa9bb41ae2d6d2f367737077576a63755d1fba1688e56f788", 32279616),
        )

        fun forDevice(): Bootstrap? = pinned[Abi.current]
    }
}
