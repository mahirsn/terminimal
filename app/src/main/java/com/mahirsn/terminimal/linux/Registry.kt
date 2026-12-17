package com.mahirsn.terminimal.linux

import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

data class ImageRef(val registry: String, val repository: String, val tag: String) {
    override fun toString() = (if (registry == DOCKER_HUB) "" else "$registry/") +
        repository.removePrefix("library/") + (if (tag.startsWith("sha256:")) "@$tag" else ":$tag")

    companion object {
        const val DOCKER_HUB = "registry-1.docker.io"
        private val component = Regex("[a-z0-9]+([._-]+[a-z0-9]+)*")
        private val host = Regex("[A-Za-z0-9]([A-Za-z0-9.-]*[A-Za-z0-9])?(:[0-9]{1,5})?")

        fun parse(text: String): ImageRef {
            var rest = text.trim()
            require(rest.isNotEmpty() && rest.none(Char::isWhitespace)) { "Enter an image name" }
            var tag = "latest"
            val at = rest.indexOf('@')
            if (at >= 0) {
                tag = rest.substring(at + 1)
                rest = rest.substring(0, at)
                require(Regex("sha256:[a-f0-9]{64}").matches(tag)) { "Invalid digest" }
            } else {
                val colon = rest.lastIndexOf(':')
                if (colon > rest.lastIndexOf('/')) {
                    tag = rest.substring(colon + 1)
                    rest = rest.substring(0, colon)
                    require(Regex("[A-Za-z0-9_][A-Za-z0-9_.-]{0,127}").matches(tag)) { "Invalid tag" }
                }
            }
            val parts = rest.split('/')
            val first = parts.first()
            val explicit = parts.size > 1 && (first.contains('.') || first.contains(':') || first == "localhost")
            var registry = if (explicit) first else DOCKER_HUB
            if (registry == "docker.io") registry = DOCKER_HUB
            require(host.matches(registry)) { "Invalid registry" }
            var path = if (explicit) parts.drop(1) else parts
            if (registry == DOCKER_HUB && path.size == 1) path = listOf("library") + path
            require(path.isNotEmpty() && path.all { component.matches(it) }) { "Invalid image name" }
            return ImageRef(registry, path.joinToString("/"), tag)
        }
    }
}

class Image(val ref: ImageRef, val layers: List<Blob>, val env: List<String>, val workdir: String)
class Blob(val digest: String, val size: Long, val mediaType: String)

class Registry(private val architecture: String, private val variant: String? = null) {
    private val tokens = mutableMapOf<String, String>()

    fun resolve(ref: ImageRef): Image {
        var manifest = manifest(ref, ref.tag)
        if (manifest.has("manifests")) {
            val list = manifest.getJSONArray("manifests")
            val matches = (0 until list.length()).map { list.getJSONObject(it) }.filter {
                val platform = it.optJSONObject("platform") ?: return@filter false
                platform.optString("os") == "linux" && platform.optString("architecture") == architecture
            }
            val match = matches.firstOrNull { it.optJSONObject("platform")?.optString("variant") == variant }
                ?: matches.firstOrNull()
                ?: throw IOException("$ref has no linux/$architecture image")
            manifest = manifest(ref, match.getString("digest"))
        }
        val layers = manifest.getJSONArray("layers").let { array ->
            (0 until array.length()).map { array.getJSONObject(it) }.map {
                Blob(it.getString("digest"), it.getLong("size"), it.getString("mediaType"))
            }
        }
        val configBlob = manifest.getJSONObject("config").getString("digest")
        val config = JSONObject(String(fetchBytes(ref, configBlob), Charsets.UTF_8))
        val configArch = config.optString("architecture")
        if (configArch.isNotEmpty() && configArch != architecture) {
            throw IOException("$ref is built for $configArch, not $architecture")
        }
        val settings = config.optJSONObject("config")
        val env = settings?.optJSONArray("Env")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
        return Image(ref, layers, env, settings?.optString("WorkingDir").orEmpty())
    }

    fun download(ref: ImageRef, blob: Blob, target: File, progress: (Long) -> Unit) {
        require(blob.digest.startsWith("sha256:")) { "Unsupported digest ${blob.digest}" }
        val digest = MessageDigest.getInstance("SHA-256")
        open(ref, "blobs/${blob.digest}", null).use { input ->
            target.outputStream().use { output ->
                val buffer = ByteArray(1 shl 16)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                    output.write(buffer, 0, read)
                    total += read
                    progress(total)
                }
            }
        }
        val actual = "sha256:" + digest.digest().joinToString("") { "%02x".format(it) }
        if (actual != blob.digest) {
            target.delete()
            throw IOException("Checksum mismatch for ${blob.digest.take(19)}")
        }
    }

    private fun manifest(ref: ImageRef, reference: String) =
        JSONObject(String(open(ref, "manifests/$reference", MANIFESTS).use(InputStream::readBytes), Charsets.UTF_8))

    private fun fetchBytes(ref: ImageRef, digest: String) = open(ref, "blobs/$digest", null).use(InputStream::readBytes)

    private fun open(ref: ImageRef, path: String, accept: String?): InputStream {
        var url = URL("https://${ref.registry}/v2/${ref.repository}/$path")
        var authorized = true
        repeat(MAX_REDIRECTS) {
            val connection = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 20_000
                readTimeout = 60_000
                setRequestProperty("User-Agent", USER_AGENT)
                accept?.let { setRequestProperty("Accept", it) }
                if (authorized) tokens[ref.registry + ref.repository]?.let { setRequestProperty("Authorization", "Bearer $it") }
            }
            when (val code = connection.responseCode) {
                in 200..299 -> return connection.inputStream
                301, 302, 303, 307, 308 -> {
                    val location = connection.getHeaderField("Location") ?: throw IOException("Redirect without location")
                    connection.disconnect()
                    val next = URL(url, location)
                    if (next.protocol != "https") throw IOException("Refusing insecure redirect")
                    authorized = authorized && next.host == url.host
                    url = next
                }
                401 -> {
                    val challenge = connection.getHeaderField("WWW-Authenticate")
                    connection.disconnect()
                    if (challenge == null || tokens.containsKey(ref.registry + ref.repository)) {
                        throw IOException("${ref.repository} needs credentials or does not exist")
                    }
                    tokens[ref.registry + ref.repository] = token(challenge, ref)
                }
                404 -> throw IOException("$ref was not found")
                429 -> throw IOException("The registry rate limit was reached. Try again later.")
                else -> throw IOException("Registry returned HTTP $code")
            }
        }
        throw IOException("Too many redirects")
    }

    private fun token(challenge: String, ref: ImageRef): String {
        val fields = Regex("(\\w+)=\"([^\"]*)\"").findAll(challenge).associate { it.groupValues[1] to it.groupValues[2] }
        val realm = fields["realm"] ?: throw IOException("Unsupported registry authentication")
        if (!realm.startsWith("https://")) throw IOException("Refusing insecure token endpoint")
        val query = buildList {
            fields["service"]?.let { add("service=" + URLEncoder.encode(it, "UTF-8")) }
            add("scope=" + URLEncoder.encode(fields["scope"] ?: "repository:${ref.repository}:pull", "UTF-8"))
        }.joinToString("&")
        val connection = (URL("$realm?$query").openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", USER_AGENT)
        }
        if (connection.responseCode != 200) throw IOException("Token request failed with HTTP ${connection.responseCode}")
        val body = JSONObject(connection.inputStream.use { String(it.readBytes(), Charsets.UTF_8) })
        return body.optString("token").ifEmpty { body.optString("access_token") }
            .ifEmpty { throw IOException("The registry returned no token") }
    }

    private companion object {
        const val MAX_REDIRECTS = 6
        const val USER_AGENT = "Terminimal"
        const val MANIFESTS = "application/vnd.oci.image.index.v1+json, " +
            "application/vnd.docker.distribution.manifest.list.v2+json, " +
            "application/vnd.oci.image.manifest.v1+json, " +
            "application/vnd.docker.distribution.manifest.v2+json"
    }
}
