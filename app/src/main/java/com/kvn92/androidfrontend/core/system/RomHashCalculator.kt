package com.kvn92.androidfrontend.core.system

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Pure-Kotlin RetroAchievements ROM MD5 hashing engine matching rcheevos rules
 * for headered cartridge systems, N64 endianness variants, ZIP archives, and arcade stems
 * (zero Android imports for fast JVM unit testing).
 */
object RomHashEngine {
    const val MAX_HASHABLE_BYTES = 512L * 1024L * 1024L
    private const val STREAM_BUFFER_SIZE = 32 * 1024

    private val SUPPORTED_CONSOLES = setOf(
        "nes", "fds", "snes", "n64",
        "gb", "gbc", "gba", "virtualboy", "pokemini",
        "sms", "genesis", "gamegear", "sega32x", "sg1000",
        "pcengine", "ngp", "ngpc", "wonderswan", "wonderswancolor",
        "atari2600", "atari5200", "atari7800", "atarilynx", "atarijaguar",
        "colecovision", "intellivision", "msx",
        "arcade", "neogeo"
    )

    private val IGNORED_ZIP_EXTENSIONS = setOf("txt", "nfo", "md", "xml", "png", "jpg")

    fun isHashSupportedForConsole(consoleId: String): Boolean =
        consoleId.trim().lowercase().removePrefix("romm_") in SUPPORTED_CONSOLES

    fun computeArcadeNameHash(fileName: String): String {
        val cleanName = fileName.substringAfterLast('/').substringAfterLast('\\')
        val stem = cleanName.substringBeforeLast('.', cleanName).lowercase()
        val digest = MessageDigest.getInstance("MD5")
        return digest.digest(stem.toByteArray(Charsets.UTF_8)).toHexString()
    }

    fun computeStreamHash(
        consoleId: String,
        fileName: String,
        input: InputStream,
        knownSizeBytes: Long? = null
    ): String? {
        val console = consoleId.trim().lowercase().removePrefix("romm_")
        if (console == "arcade" || console == "neogeo") {
            return computeArcadeNameHash(fileName)
        }
        if (console !in SUPPORTED_CONSOLES) return null

        if (fileName.endsWith(".zip", ignoreCase = true)) {
            val zip = ZipInputStream(input)
            while (true) {
                val entry = zip.nextEntry ?: return null
                if (entry.isDirectory) continue
                val entryName = entry.name.substringAfterLast('/').substringAfterLast('\\')
                if (entryName.isEmpty() || entryName.startsWith(".")) continue
                val ext = entryName.substringAfterLast('.', "").lowercase()
                if (ext in IGNORED_ZIP_EXTENSIONS) continue
                val entrySize = entry.size.takeIf { it > 0L }
                return hashRawStream(console, zip, entrySize)
            }
        }

        return hashRawStream(console, input, knownSizeBytes)
    }

    private fun hashRawStream(
        console: String,
        input: InputStream,
        knownSizeBytes: Long?
    ): String? {
        if (knownSizeBytes != null && knownSizeBytes > MAX_HASHABLE_BYTES) return null

        val digest = MessageDigest.getInstance("MD5")
        return when (console) {
            "nes" -> hashWithMagicHeaderSkip(
                input = input,
                digest = digest,
                headerSize = 16,
                matchesMagic = { buf, len ->
                    len >= 4 &&
                        buf[0] == 0x4E.toByte() &&
                        buf[1] == 0x45.toByte() &&
                        buf[2] == 0x53.toByte() &&
                        buf[3] == 0x1A.toByte()
                }
            )
            "fds" -> hashWithMagicHeaderSkip(
                input = input,
                digest = digest,
                headerSize = 16,
                matchesMagic = { buf, len ->
                    len >= 4 &&
                        buf[0] == 0x46.toByte() &&
                        buf[1] == 0x44.toByte() &&
                        buf[2] == 0x53.toByte() &&
                        buf[3] == 0x1A.toByte()
                }
            )
            "atari7800" -> hashWithMagicHeaderSkip(
                input = input,
                digest = digest,
                headerSize = 128,
                matchesMagic = { buf, len ->
                    len >= 10 &&
                        buf[0] == 0x01.toByte() &&
                        String(buf, 1, 9, Charsets.US_ASCII) == "ATARI7800"
                }
            )
            "atarilynx" -> hashWithMagicHeaderSkip(
                input = input,
                digest = digest,
                headerSize = 64,
                matchesMagic = { buf, len ->
                    len >= 5 &&
                        buf[0] == 'L'.code.toByte() &&
                        buf[1] == 'Y'.code.toByte() &&
                        buf[2] == 'N'.code.toByte() &&
                        buf[3] == 'X'.code.toByte() &&
                        buf[4] == 0x00.toByte()
                }
            )
            "snes", "pcengine" -> hashCopierHeadered(input, digest, knownSizeBytes)
            "n64" -> hashN64(input, digest)
            else -> hashPlainStream(input, digest, initialBytes = 0L)
        }
    }

    private fun hashWithMagicHeaderSkip(
        input: InputStream,
        digest: MessageDigest,
        headerSize: Int,
        matchesMagic: (ByteArray, Int) -> Boolean
    ): String? {
        val header = ByteArray(headerSize)
        val read = readExactAtMost(input, header, headerSize)
        if (read <= 0) return null
        if (!matchesMagic(header, read)) {
            digest.update(header, 0, read)
        }
        return hashPlainStream(input, digest, initialBytes = read.toLong())
    }

    private fun hashCopierHeadered(
        input: InputStream,
        digest: MessageDigest,
        knownSizeBytes: Long?
    ): String? {
        if (knownSizeBytes != null && knownSizeBytes > 0L) {
            var initialBytes = 0L
            if (knownSizeBytes > 512L && knownSizeBytes % 1024L == 512L) {
                val skipBuf = ByteArray(512)
                initialBytes = readExactAtMost(input, skipBuf, 512).toLong()
            }
            return hashPlainStream(input, digest, initialBytes = initialBytes)
        }

        // Size unknown (for example inside a streaming ZIP entry): buffer up to MAX_HASHABLE_BYTES.
        val out = ByteArrayOutputStream()
        val buf = ByteArray(STREAM_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > MAX_HASHABLE_BYTES) return null
            out.write(buf, 0, read)
        }
        val bytes = out.toByteArray()
        if (bytes.isEmpty()) return null
        val offset = if (bytes.size > 512 && bytes.size % 1024 == 512) 512 else 0
        digest.update(bytes, offset, bytes.size - offset)
        return digest.digest().toHexString()
    }

    private fun hashN64(input: InputStream, digest: MessageDigest): String? {
        val prefix = ByteArray(4)
        val prefixLen = readExactAtMost(input, prefix, 4)
        if (prefixLen <= 0) return null

        val swapMode = when {
            prefixLen == 4 &&
                prefix[0] == 0x37.toByte() &&
                prefix[1] == 0x80.toByte() &&
                prefix[2] == 0x40.toByte() &&
                prefix[3] == 0x12.toByte() -> N64SwapMode.BYTE_SWAP_2 // .v64
            prefixLen == 4 &&
                prefix[0] == 0x40.toByte() &&
                prefix[1] == 0x12.toByte() &&
                prefix[2] == 0x37.toByte() &&
                prefix[3] == 0x80.toByte() -> N64SwapMode.WORD_SWAP_4 // .n64
            else -> N64SwapMode.NONE // .z64 or unknown
        }

        if (swapMode == N64SwapMode.NONE) {
            digest.update(prefix, 0, prefixLen)
            return hashPlainStream(input, digest, initialBytes = prefixLen.toLong())
        }

        val groupSize = if (swapMode == N64SwapMode.BYTE_SWAP_2) 2 else 4
        var total = prefixLen.toLong()
        val firstChunk = prefix.copyOf(prefixLen)
        transformN64Group(firstChunk, firstChunk.size, swapMode)
        digest.update(firstChunk, 0, firstChunk.size)

        val buf = ByteArray(STREAM_BUFFER_SIZE)
        val remainder = ByteArray(groupSize)
        var remainderLen = 0

        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > MAX_HASHABLE_BYTES) return null

            val combinedLen = remainderLen + read
            val combined = ByteArray(combinedLen)
            if (remainderLen > 0) {
                System.arraycopy(remainder, 0, combined, 0, remainderLen)
            }
            System.arraycopy(buf, 0, combined, remainderLen, read)

            val fullLen = (combinedLen / groupSize) * groupSize
            if (fullLen > 0) {
                transformN64Group(combined, fullLen, swapMode)
                digest.update(combined, 0, fullLen)
            }
            remainderLen = combinedLen - fullLen
            if (remainderLen > 0) {
                System.arraycopy(combined, fullLen, remainder, 0, remainderLen)
            }
        }

        if (remainderLen > 0) {
            digest.update(remainder, 0, remainderLen)
        }
        return digest.digest().toHexString()
    }

    private fun transformN64Group(bytes: ByteArray, length: Int, mode: N64SwapMode) {
        when (mode) {
            N64SwapMode.BYTE_SWAP_2 -> {
                var i = 0
                while (i + 1 < length) {
                    val tmp = bytes[i]
                    bytes[i] = bytes[i + 1]
                    bytes[i + 1] = tmp
                    i += 2
                }
            }
            N64SwapMode.WORD_SWAP_4 -> {
                var i = 0
                while (i + 3 < length) {
                    val b0 = bytes[i]
                    val b1 = bytes[i + 1]
                    bytes[i] = bytes[i + 3]
                    bytes[i + 1] = bytes[i + 2]
                    bytes[i + 2] = b1
                    bytes[i + 3] = b0
                    i += 4
                }
            }
            N64SwapMode.NONE -> Unit
        }
    }

    private fun hashPlainStream(
        input: InputStream,
        digest: MessageDigest,
        initialBytes: Long
    ): String? {
        val buf = ByteArray(STREAM_BUFFER_SIZE)
        var total = initialBytes
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > MAX_HASHABLE_BYTES) return null
            digest.update(buf, 0, read)
        }
        return if (total == 0L) null else digest.digest().toHexString()
    }

    private fun readExactAtMost(input: InputStream, target: ByteArray, maxBytes: Int): Int {
        var total = 0
        while (total < maxBytes) {
            val read = input.read(target, total, maxBytes - total)
            if (read <= 0) break
            total += read
        }
        return total
    }

    private fun ByteArray.toHexString(): String {
        val chars = CharArray(size * 2)
        val hex = "0123456789abcdef"
        for (i in indices) {
            val v = this[i].toInt() and 0xFF
            chars[i * 2] = hex[v ushr 4]
            chars[i * 2 + 1] = hex[v and 0x0F]
        }
        return String(chars)
    }

    private enum class N64SwapMode { NONE, BYTE_SWAP_2, WORD_SWAP_4 }
}

/**
 * Android wrapper resolving `file://` and SAF `content://` ROM URIs into streams
 * for [RomHashEngine].
 */
class RomHashCalculator(private val context: Context) {

    suspend fun computeHashForUri(consoleId: String, romUri: String?): String? =
        withContext(Dispatchers.IO) {
            if (romUri.isNullOrBlank() || romUri.startsWith("romm://")) return@withContext null
            if (!RomHashEngine.isHashSupportedForConsole(consoleId)) return@withContext null

            runCatching {
                if (StorageUriUtils.isFileUri(romUri)) {
                    val file = StorageUriUtils.fileFromUriString(romUri) ?: return@runCatching null
                    if (!file.exists() || !file.isFile || !file.canRead()) return@runCatching null
                    val size = file.length().takeIf { it > 0L }
                    if (consoleId.equals("arcade", ignoreCase = true) ||
                        consoleId.equals("neogeo", ignoreCase = true)
                    ) {
                        return@runCatching RomHashEngine.computeArcadeNameHash(file.name)
                    }
                    file.inputStream().use { stream ->
                        RomHashEngine.computeStreamHash(consoleId, file.name, stream, size)
                    }
                } else {
                    val uri = Uri.parse(romUri)
                    val doc = runCatching { DocumentFile.fromSingleUri(context, uri) }.getOrNull()
                    val fileName = doc?.name?.takeIf { it.isNotBlank() }
                        ?: uri.lastPathSegment?.substringAfterLast('/').orEmpty()
                    if (consoleId.equals("arcade", ignoreCase = true) ||
                        consoleId.equals("neogeo", ignoreCase = true)
                    ) {
                        return@runCatching if (fileName.isNotBlank()) {
                            RomHashEngine.computeArcadeNameHash(fileName)
                        } else {
                            null
                        }
                    }
                    val docSize = doc?.length()?.takeIf { it > 0L }
                    val size = docSize ?: runCatching {
                        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                            afd.length.takeIf { it > 0L }
                        }
                    }.getOrNull()
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        RomHashEngine.computeStreamHash(consoleId, fileName, stream, size)
                    }
                }
            }.getOrNull()
        }
}
