package com.yn.bilisearchunlock

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import org.junit.Assert.assertEquals
import org.junit.Test

class IdentityPayloadTest {
    @Test
    fun metadataKeepsUnknownFieldsAndReplacesIdentity() {
        val source = message(
            stringField(1, "access-token"),
            stringField(2, "android"),
            varintField(4, 8_030_200),
            stringField(6, "guest-id"),
        )

        val rewritten = IdentityPayload.rewriteMetadata(source)

        assertEquals("access-token", readStringField(rewritten, 1))
        assertEquals(SearchIdentityProfile.MOBI_APP, readStringField(rewritten, 2))
        assertEquals(SearchIdentityProfile.BUILD, readVarintField(rewritten, 4))
        assertEquals("guest-id", readStringField(rewritten, 6))
    }

    @Test
    fun deviceAddsVersionNameWhenMissing() {
        val source = message(
            varintField(1, 1),
            varintField(2, 8_030_200),
            stringField(3, "buvid"),
            stringField(4, "android64"),
        )

        val rewritten = IdentityPayload.rewriteDevice(source)

        assertEquals(SearchIdentityProfile.APP_ID, readVarintField(rewritten, 1))
        assertEquals(SearchIdentityProfile.BUILD, readVarintField(rewritten, 2))
        assertEquals("buvid", readStringField(rewritten, 3))
        assertEquals(SearchIdentityProfile.MOBI_APP, readStringField(rewritten, 4))
        assertEquals(SearchIdentityProfile.VERSION_NAME, readStringField(rewritten, 13))
    }

    private fun message(vararg fields: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        fields.forEach(output::write)
        return output.toByteArray()
    }

    private fun stringField(field: Int, value: String): ByteArray {
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        val output = ByteArrayOutputStream()
        writeVarint(output, ((field shl 3) or 2).toLong())
        writeVarint(output, bytes.size.toLong())
        output.write(bytes)
        return output.toByteArray()
    }

    private fun varintField(field: Int, value: Long): ByteArray {
        val output = ByteArrayOutputStream()
        writeVarint(output, (field shl 3).toLong())
        writeVarint(output, value)
        return output.toByteArray()
    }

    private fun readStringField(message: ByteArray, targetField: Int): String? {
        fields(message).forEach { field ->
            if (field.number == targetField && field.wireType == 2) {
                return String(field.payload, StandardCharsets.UTF_8)
            }
        }
        return null
    }

    private fun readVarintField(message: ByteArray, targetField: Int): Long? {
        fields(message).forEach { field ->
            if (field.number == targetField && field.wireType == 0) {
                return field.varint
            }
        }
        return null
    }

    private fun fields(message: ByteArray): List<Field> {
        val result = mutableListOf<Field>()
        var offset = 0
        while (offset < message.size) {
            val tag = readVarint(message, offset)
            offset = tag.second
            val number = (tag.first ushr 3).toInt()
            val wireType = (tag.first and 7).toInt()
            when (wireType) {
                0 -> {
                    val value = readVarint(message, offset)
                    offset = value.second
                    result += Field(number, wireType, varint = value.first)
                }

                2 -> {
                    val length = readVarint(message, offset)
                    offset = length.second
                    val end = offset + length.first.toInt()
                    result += Field(number, wireType, payload = message.copyOfRange(offset, end))
                    offset = end
                }

                else -> error("Unexpected test wire type $wireType")
            }
        }
        return result
    }

    private fun readVarint(bytes: ByteArray, start: Int): Pair<Long, Int> {
        var result = 0L
        var shift = 0
        var offset = start
        while (offset < bytes.size) {
            val current = bytes[offset].toInt() and 0xff
            result = result or ((current and 0x7f).toLong() shl shift)
            offset += 1
            if (current and 0x80 == 0) return result to offset
            shift += 7
        }
        error("Truncated varint")
    }

    private fun writeVarint(output: ByteArrayOutputStream, initialValue: Long) {
        var value = initialValue
        while (value and 0x7fL.inv() != 0L) {
            output.write(((value and 0x7f) or 0x80).toInt())
            value = value ushr 7
        }
        output.write(value.toInt())
    }

    private data class Field(
        val number: Int,
        val wireType: Int,
        val varint: Long = 0,
        val payload: ByteArray = byteArrayOf(),
    )
}
