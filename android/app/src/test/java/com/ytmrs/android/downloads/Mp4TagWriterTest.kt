package com.ytmrs.android.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class Mp4TagWriterTest {

    private fun box(type: String, body: ByteArray): ByteArray {
        val t = type.toByteArray(Charsets.ISO_8859_1)
        return ByteBuffer.allocate(8 + body.size).order(ByteOrder.BIG_ENDIAN).apply {
            putInt(8 + body.size)
            put(t, 0, 4)
            put(body)
        }.array()
    }

    @Test
    fun `writeTags embeds comment marker and shifts stco when moov precedes mdat`() {
        val initialStcoOffset = 100
        val stcoBody = ByteBuffer.allocate(12).order(ByteOrder.BIG_ENDIAN).apply {
            putInt(0) // version + flags
            putInt(1) // entry count
            putInt(initialStcoOffset)
        }.array()
        val stbl = box("stbl", box("stco", stcoBody))
        val minf = box("minf", stbl)
        val mdia = box("mdia", minf)
        val trak = box("trak", mdia)
        val moov = box("moov", trak)
        val mdat = box("mdat", ByteArray(32))

        val raw = ByteArrayOutputStream().apply {
            write(box("ftyp", ByteArray(8)))
            write(moov)
            write(mdat)
        }.toByteArray()

        val tempFile = File.createTempFile("sonda_tag_test", ".m4a")
        try {
            tempFile.writeBytes(raw)
            val ok = Mp4TagWriter.writeTags(
                file = tempFile,
                title = "Mil Horas",
                artist = "Los Abuelos De La Nada",
                album = "Vasos y Besos",
                comment = Mp4TagWriter.buildCommentMarker("abc123XYZ"),
                coverJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte()),
            )
            assertTrue(ok)
            assertEquals("abc123XYZ", Mp4TagWriter.readCommentMarker(tempFile))

            val patched = tempFile.readBytes()
            val delta = patched.size - raw.size
            assertTrue(delta > 0)
            // Find stco inside patched file and verify offset shifted by delta
            val stcoIdx = patched.indices.first { i ->
                i + 15 < patched.size &&
                    patched[i] == 's'.code.toByte() &&
                    patched[i + 1] == 't'.code.toByte() &&
                    patched[i + 2] == 'c'.code.toByte() &&
                    patched[i + 3] == 'o'.code.toByte()
            }
            val shiftedOffset = ByteBuffer.wrap(patched, stcoIdx + 12, 4).order(ByteOrder.BIG_ENDIAN).int
            assertEquals(initialStcoOffset + delta, shiftedOffset)
        } finally {
            tempFile.delete()
        }
    }
}
