package com.ytmrs.android.downloads

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Lee y escribe átomos iTunes básicos (`©nam`, `©ART`, `©alb`, `©cmt`, `covr`) en archivos `.m4a`
 * sin dependencias externas, ajustando `stco`/`co64` si `moov` precede a `mdat`.
 */
object Mp4TagWriter {
    private const val MARKER_PREFIX = "sonda:"

    fun buildCommentMarker(videoId: String): String = "$MARKER_PREFIX$videoId"

    fun extractVideoIdFromComment(comment: String?): String? {
        val raw = comment?.trim() ?: return null
        if (!raw.startsWith(MARKER_PREFIX)) return null
        return raw.removePrefix(MARKER_PREFIX).trim().takeIf { it.isNotEmpty() }
    }

    fun writeTags(
        file: File,
        title: String,
        artist: String,
        album: String?,
        comment: String,
        coverJpeg: ByteArray?,
    ): Boolean {
        if (!file.exists() || file.length() < 16L) return false
        val bytes = file.readBytes()
        val topBoxes = parseBoxes(bytes, 0, bytes.size)
        val moov = topBoxes.firstOrNull { it.type == "moov" } ?: return false
        val mdat = topBoxes.firstOrNull { it.type == "mdat" }

        val moovContent = bytes.copyOfRange(moov.contentStart, moov.end)
        val moovChildren = parseBoxes(moovContent, 0, moovContent.size).filter { it.type != "udta" }
        val udtaBox = buildUdtaBox(title, artist, album, comment, coverJpeg)

        val newMoovBody = ByteArrayOutputStream().apply {
            for (child in moovChildren) {
                write(moovContent, child.start, child.size)
            }
            write(udtaBox)
        }.toByteArray()

        val newMoovSize = 8 + newMoovBody.size
        val delta = newMoovSize - moov.size
        val patchedMoovBody = if (mdat != null && moov.start < mdat.start && delta != 0) {
            shiftChunkOffsets(newMoovBody, delta)
        } else {
            newMoovBody
        }
        val newMoovBox = wrapBox("moov", patchedMoovBody)

        val out = ByteArrayOutputStream(bytes.size + delta.coerceAtLeast(0))
        for (box in topBoxes) {
            if (box.type == "moov") {
                out.write(newMoovBox)
            } else {
                out.write(bytes, box.start, box.size)
            }
        }
        val temp = File(file.parentFile, "${file.name}.tagtmp")
        temp.writeBytes(out.toByteArray())
        if (!temp.renameTo(file)) {
            temp.copyTo(file, overwrite = true)
            temp.delete()
        }
        return true
    }

    fun readCommentMarker(file: File): String? {
        if (!file.exists() || file.length() < 16L) return null
        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                val len = raf.length()
                var pos = 0L
                while (pos + 8L <= len) {
                    raf.seek(pos)
                    val rawSize = raf.readInt().toLong() and 0xFFFFFFFFL
                    val typeBuf = ByteArray(4)
                    raf.readFully(typeBuf)
                    val type = String(typeBuf, Charsets.ISO_8859_1)
                    val boxSize = when (rawSize) {
                        0L -> len - pos
                        1L -> if (pos + 16L <= len) raf.readLong() else break
                        else -> rawSize
                    }
                    if (boxSize < 8L || pos + boxSize > len) break
                    if (type == "moov") {
                        if (boxSize > 8L * 1024L * 1024L) return@use null
                        val moovBytes = ByteArray(boxSize.toInt())
                        raf.seek(pos)
                        raf.readFully(moovBytes)
                        return@use findCommentInMoov(moovBytes)
                    }
                    pos += boxSize
                }
                null
            }
        }.getOrNull()
    }

    private fun findCommentInMoov(moovBytes: ByteArray): String? {
        val moov = parseBoxes(moovBytes, 0, moovBytes.size).firstOrNull { it.type == "moov" } ?: return null
        val udta = parseBoxes(moovBytes, moov.contentStart, moov.end).firstOrNull { it.type == "udta" } ?: return null
        val meta = parseBoxes(moovBytes, udta.contentStart, udta.end).firstOrNull { it.type == "meta" } ?: return null
        val metaChildStart = meta.contentStart + 4
        if (metaChildStart >= meta.end) return null
        val ilst = parseBoxes(moovBytes, metaChildStart, meta.end).firstOrNull { it.type == "ilst" } ?: return null
        val cmt = parseBoxes(moovBytes, ilst.contentStart, ilst.end).firstOrNull { it.type == "\u00A9cmt" } ?: return null
        val data = parseBoxes(moovBytes, cmt.contentStart, cmt.end).firstOrNull { it.type == "data" } ?: return null
        val payloadStart = data.contentStart + 8
        if (payloadStart >= data.end) return null
        val text = String(moovBytes, payloadStart, data.end - payloadStart, Charsets.UTF_8)
        return extractVideoIdFromComment(text)
    }

    private data class Box(
        val type: String,
        val start: Int,
        val end: Int,
        val contentStart: Int,
    ) {
        val size: Int get() = end - start
    }

    private fun parseBoxes(buf: ByteArray, from: Int, to: Int): List<Box> {
        val boxes = mutableListOf<Box>()
        var pos = from
        while (pos + 8 <= to) {
            val size32 = readInt(buf, pos).toLong() and 0xFFFFFFFFL
            val type = String(buf, pos + 4, 4, Charsets.ISO_8859_1)
            val (boxSize, headerSize) = when (size32) {
                0L -> (to - pos).toLong() to 8
                1L -> {
                    if (pos + 16 > to) break
                    readLong(buf, pos + 8) to 16
                }
                else -> size32 to 8
            }
            if (boxSize < headerSize || pos + boxSize > to) break
            boxes.add(Box(type, pos, (pos + boxSize).toInt(), pos + headerSize))
            pos += boxSize.toInt()
        }
        return boxes
    }

    private fun shiftChunkOffsets(moovBody: ByteArray, delta: Int): ByteArray {
        val copy = moovBody.copyOf()
        shiftRecursive(copy, 0, copy.size, delta)
        return copy
    }

    private fun shiftRecursive(buf: ByteArray, from: Int, to: Int, delta: Int) {
        for (box in parseBoxes(buf, from, to)) {
            when (box.type) {
                "trak", "mdia", "minf", "stbl" -> shiftRecursive(buf, box.contentStart, box.end, delta)
                "stco" -> {
                    if (box.contentStart + 8 <= box.end) {
                        val count = readInt(buf, box.contentStart + 4)
                        var p = box.contentStart + 8
                        for (i in 0 until count) {
                            if (p + 4 > box.end) break
                            val cur = readInt(buf, p)
                            writeInt(buf, p, cur + delta)
                            p += 4
                        }
                    }
                }
                "co64" -> {
                    if (box.contentStart + 8 <= box.end) {
                        val count = readInt(buf, box.contentStart + 4)
                        var p = box.contentStart + 8
                        for (i in 0 until count) {
                            if (p + 8 > box.end) break
                            val cur = readLong(buf, p)
                            writeLong(buf, p, cur + delta.toLong())
                            p += 8
                        }
                    }
                }
            }
        }
    }

    private fun buildUdtaBox(
        title: String,
        artist: String,
        album: String?,
        comment: String,
        coverJpeg: ByteArray?,
    ): ByteArray {
        val ilstBody = ByteArrayOutputStream().apply {
            if (title.isNotBlank()) write(buildTextAtom("\u00A9nam", title))
            if (artist.isNotBlank()) write(buildTextAtom("\u00A9ART", artist))
            if (!album.isNullOrBlank()) write(buildTextAtom("\u00A9alb", album))
            if (comment.isNotBlank()) write(buildTextAtom("\u00A9cmt", comment))
            if (coverJpeg != null && coverJpeg.isNotEmpty()) {
                write(buildDataAtom("covr", 13, coverJpeg))
            }
        }.toByteArray()

        val ilst = wrapBox("ilst", ilstBody)
        val hdlrPayload = ByteArray(25).apply {
            this[8] = 'm'.code.toByte()
            this[9] = 'd'.code.toByte()
            this[10] = 'i'.code.toByte()
            this[11] = 'r'.code.toByte()
            this[12] = 'a'.code.toByte()
            this[13] = 'p'.code.toByte()
            this[14] = 'p'.code.toByte()
            this[15] = 'l'.code.toByte()
        }
        val hdlr = wrapBox("hdlr", hdlrPayload)
        val metaBody = ByteArrayOutputStream().apply {
            write(ByteArray(4)) // version + flags
            write(hdlr)
            write(ilst)
        }.toByteArray()
        return wrapBox("udta", wrapBox("meta", metaBody))
    }

    private fun buildTextAtom(atomType: String, value: String): ByteArray =
        buildDataAtom(atomType, 1, value.toByteArray(Charsets.UTF_8))

    private fun buildDataAtom(atomType: String, dataType: Int, payload: ByteArray): ByteArray {
        val dataBody = ByteBuffer.allocate(8 + payload.size).order(ByteOrder.BIG_ENDIAN).apply {
            putInt(dataType)
            putInt(0)
            put(payload)
        }.array()
        return wrapBox(atomType, wrapBox("data", dataBody))
    }

    private fun wrapBox(type: String, body: ByteArray): ByteArray {
        val typeBytes = type.toByteArray(Charsets.ISO_8859_1)
        return ByteBuffer.allocate(8 + body.size).order(ByteOrder.BIG_ENDIAN).apply {
            putInt(8 + body.size)
            put(typeBytes, 0, 4)
            put(body)
        }.array()
    }

    private fun readInt(buf: ByteArray, offset: Int): Int =
        ((buf[offset].toInt() and 0xFF) shl 24) or
            ((buf[offset + 1].toInt() and 0xFF) shl 16) or
            ((buf[offset + 2].toInt() and 0xFF) shl 8) or
            (buf[offset + 3].toInt() and 0xFF)

    private fun writeInt(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = ((value ushr 24) and 0xFF).toByte()
        buf[offset + 1] = ((value ushr 16) and 0xFF).toByte()
        buf[offset + 2] = ((value ushr 8) and 0xFF).toByte()
        buf[offset + 3] = (value and 0xFF).toByte()
    }

    private fun readLong(buf: ByteArray, offset: Int): Long =
        ((readInt(buf, offset).toLong() and 0xFFFFFFFFL) shl 32) or
            (readInt(buf, offset + 4).toLong() and 0xFFFFFFFFL)

    private fun writeLong(buf: ByteArray, offset: Int, value: Long) {
        writeInt(buf, offset, (value ushr 32).toInt())
        writeInt(buf, offset + 4, value.toInt())
    }
}
