package com.mahirsn.terminimal.linux

import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermission
import java.util.zip.GZIPInputStream

class Rootfs(root: File) {
    private val root: Path = root.toPath().toAbsolutePath().normalize()

    fun apply(layer: File) {
        val created = HashSet<String>()
        open(layer).use { raw ->
            val tar = TarArchiveInputStream(raw, "UTF-8")
            while (true) {
                val entry = tar.nextEntry ?: break
                val name = clean(entry.name) ?: continue
                val base = name.substringAfterLast('/')
                val parent = name.substringBeforeLast('/', "")
                when {
                    base == OPAQUE -> clearExcept(parent, created)
                    base.startsWith(WHITEOUT) -> {
                        val target = resolveParent("$parent/${base.removePrefix(WHITEOUT)}".trimStart('/'))
                        if (target != null) delete(target)
                    }
                    else -> {
                        extract(entry, name, tar)
                        created += name
                    }
                }
            }
        }
    }

    private fun extract(entry: TarArchiveEntry, name: String, input: InputStream) {
        val target = resolveParent(name) ?: return
        Files.createDirectories(target.parent)
        val existing = Files.exists(target, LinkOption.NOFOLLOW_LINKS)
        val keepDirectory = entry.isDirectory && existing && Files.isDirectory(target, LinkOption.NOFOLLOW_LINKS)
        if (existing && !keepDirectory) delete(target)
        when {
            entry.isDirectory -> {
                if (!keepDirectory) Files.createDirectory(target)
                chmod(target, entry.mode or 0b111_000_000)
            }
            entry.isSymbolicLink -> Files.createSymbolicLink(target, target.fileSystem.getPath(entry.linkName))
            entry.isLink -> {
                val source = clean(entry.linkName)?.let { resolve(it) }
                if (source == null || !Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)) {
                    throw IOException("Hard link ${entry.name} points at a missing file")
                }
                Files.copy(source, target, StandardCopyOption.COPY_ATTRIBUTES, LinkOption.NOFOLLOW_LINKS)
            }
            entry.isFile -> {
                Files.newOutputStream(target).use { input.copyTo(it) }
                chmod(target, entry.mode or 0b110_000_000)
            }
            else -> Unit
        }
    }

    internal fun resolveParent(name: String): Path? {
        if (name.isEmpty()) return null
        val parent = name.substringBeforeLast('/', "")
        val dir = if (parent.isEmpty()) root else resolve(parent)
        val result = dir.resolve(name.substringAfterLast('/')).normalize()
        check(result.startsWith(root) && result != root) { "Path escapes the root filesystem" }
        return result
    }

    internal fun resolve(name: String): Path {
        val pending = ArrayDeque(name.split('/').filter { it.isNotEmpty() && it != "." })
        val current = ArrayList<String>()
        var links = 0
        while (pending.isNotEmpty()) {
            val part = pending.removeFirst()
            if (part == "..") {
                current.removeLastOrNull()
                continue
            }
            val path = current.fold(root) { p, c -> p.resolve(c) }.resolve(part)
            if (Files.isSymbolicLink(path)) {
                if (++links > MAX_LINKS) throw IOException("Too many symbolic links in $name")
                val target = Files.readSymbolicLink(path).toString()
                if (target.startsWith("/")) current.clear()
                target.split('/').filter { it.isNotEmpty() && it != "." }.asReversed().forEach(pending::addFirst)
            } else {
                current += part
            }
        }
        return current.fold(root) { p, c -> p.resolve(c) }
    }

    private fun clearExcept(dir: String, keep: Set<String>) {
        val path = if (dir.isEmpty()) root else resolve(dir)
        if (!Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) return
        Files.list(path).use { children ->
            children.toList().forEach { child ->
                val relative = root.relativize(child).toString()
                if (relative !in keep) delete(child)
            }
        }
    }

    private fun chmod(path: Path, mode: Int) {
        val permissions = HashSet<PosixFilePermission>()
        PosixFilePermission.entries.forEachIndexed { bit, permission ->
            if (mode and (0b100_000_000 shr bit) != 0) permissions += permission
        }
        Files.setPosixFilePermissions(path, permissions)
    }

    companion object {
        private const val WHITEOUT = ".wh."
        private const val OPAQUE = ".wh..wh..opq"
        private const val MAX_LINKS = 40

        internal fun clean(name: String): String? {
            val parts = ArrayList<String>()
            for (part in name.split('/')) {
                when (part) {
                    "", "." -> Unit
                    ".." -> if (parts.removeLastOrNull() == null) return null
                    else -> parts += part
                }
            }
            return parts.joinToString("/").ifEmpty { null }
        }

        fun delete(path: Path) {
            if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
                path.toFile().setWritable(true, true)
                path.toFile().setExecutable(true, true)
                Files.list(path).use { it.toList() }.forEach(::delete)
            }
            Files.deleteIfExists(path)
        }

        private fun open(layer: File): InputStream {
            val input = BufferedInputStream(layer.inputStream(), 1 shl 16)
            input.mark(4)
            val magic = ByteArray(4).also { input.read(it) }
            input.reset()
            return when {
                magic[0] == 0x1f.toByte() && magic[1] == 0x8b.toByte() -> GZIPInputStream(input, 1 shl 16)
                magic.contentEquals(byteArrayOf(0x28, 0xb5.toByte(), 0x2f, 0xfd.toByte())) -> {
                    input.close()
                    throw IOException("This image uses zstd layers, which are not supported yet")
                }
                else -> input
            }
        }
    }
}
