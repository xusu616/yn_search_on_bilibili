package com.yn.bilisearchunlock

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

/**
 * Rewrites only protobuf fields that are known to identify the client.
 *
 * Unknown fields are copied byte-for-byte. If the payload uses an unsupported
 * protobuf wire type, the original bytes are returned unchanged.
 */
internal object IdentityPayload {
    private const val METADATA_MOBI_APP_FIELD = 2
    private const val METADATA_BUILD_FIELD = 4
    private const val METADATA_CHANNEL_FIELD = 5

    private const val DEVICE_APP_ID_FIELD = 1
    private const val DEVICE_BUILD_FIELD = 2
    private const val DEVICE_MOBI_APP_FIELD = 4
    private const val DEVICE_CHANNEL_FIELD = 7
    private const val DEVICE_VERSION_NAME_FIELD = 13

    fun rewriteMetadata(source: ByteArray): ByteArray {
        return rewriteMessage(
            source = source,
            stringFields = mapOf(
                METADATA_MOBI_APP_FIELD to SearchIdentityProfile.MOBI_APP,
                METADATA_CHANNEL_FIELD to SearchIdentityProfile.CHANNEL,
            ),
            varintFields = mapOf(
                METADATA_BUILD_FIELD to SearchIdentityProfile.BUILD,
            ),
        )
    }

    fun rewriteDevice(source: ByteArray): ByteArray {
        return rewriteMessage(
            source = source,
            stringFields = mapOf(
                DEVICE_MOBI_APP_FIELD to SearchIdentityProfile.MOBI_APP,
                DEVICE_CHANNEL_FIELD to SearchIdentityProfile.CHANNEL,
                DEVICE_VERSION_NAME_FIELD to SearchIdentityProfile.VERSION_NAME,
            ),
            varintFields = mapOf(
                DEVICE_APP_ID_FIELD to SearchIdentityProfile.APP_ID,
                DEVICE_BUILD_FIELD to SearchIdentityProfile.BUILD,
            ),
        )
    }

    private fun rewriteMessage(
        source: ByteArray,
        stringFields: Map<Int, String>,
        varintFields: Map<Int, Long>,
    ): ByteArray {
        val output = ByteArrayOutputStream(source.size + 32)
        val replacedStrings = mutableSetOf<Int>()
        val replacedVarints = mutableSetOf<Int>()
        var offset = 0

        while (offset < source.size) {
            val fieldStart = offset
            val tag = readVarint(source, offset) ?: return source
            val tagEnd = tag.nextOffset
            val fieldNumber = (tag.value ushr 3).toInt()
            val wireType = (tag.value and 0x7L).toInt()
            offset = tagEnd

            when (wireType) {
                0 -> {
                    val value = readVarint(source, offset) ?: return source
                    val replacement = varintFields[fieldNumber]
                    if (replacement != null) {
                        output.write(source, fieldStart, tagEnd - fieldStart)
                        writeVarint(output, replacement)
                        replacedVarints += fieldNumber
                    } else {
                        output.write(source, fieldStart, value.nextOffset - fieldStart)
                    }
                    offset = value.nextOffset
                }

                1 -> {
                    val end = offset + 8
                    if (end > source.size) return source
                    output.write(source, fieldStart, end - fieldStart)
                    offset = end
                }

                2 -> {
                    val length = readVarint(source, offset) ?: return source
                    val payloadStart = length.nextOffset
                    val payloadEnd = payloadStart + length.value.toInt()
                    if (length.value < 0 || payloadEnd < payloadStart || payloadEnd > source.size) {
                        return source
                    }

                    val replacement = stringFields[fieldNumber]
                    if (replacement != null) {
                        val replacementBytes = replacement.toByteArray(StandardCharsets.UTF_8)
                        output.write(source, fieldStart, tagEnd - fieldStart)
                        writeVarint(output, replacementBytes.size.toLong())
                        output.write(replacementBytes)
                        replacedStrings += fieldNumber
                    } else {
                        output.write(source, fieldStart, payloadEnd - fieldStart)
                    }
                    offset = payloadEnd
                }

                5 -> {
                    val end = offset + 4
                    if (end > source.size) return source
                    output.write(source, fieldStart, end - fieldStart)
                    offset = end
                }

                else -> return source
            }
        }

        stringFields.forEach { (fieldNumber, value) ->
            if (fieldNumber !in replacedStrings) {
                val bytes = value.toByteArray(StandardCharsets.UTF_8)
                writeVarint(output, ((fieldNumber shl 3) or 2).toLong())
                writeVarint(output, bytes.size.toLong())
                output.write(bytes)
            }
        }
        varintFields.forEach { (fieldNumber, value) ->
            if (fieldNumber !in replacedVarints) {
                writeVarint(output, (fieldNumber shl 3).toLong())
                writeVarint(output, value)
            }
        }

        return output.toByteArray()
    }

    private fun readVarint(bytes: ByteArray, start: Int): Varint? {
        var result = 0L
        var shift = 0
        var offset = start
        while (offset < bytes.size && shift < 64) {
            val current = bytes[offset].toInt() and 0xff
            result = result or ((current and 0x7f).toLong() shl shift)
            offset += 1
            if (current and 0x80 == 0) {
                return Varint(result, offset)
            }
            shift += 7
        }
        return null
    }

    private fun writeVarint(output: ByteArrayOutputStream, initialValue: Long) {
        var value = initialValue
        while (value and 0x7fL.inv() != 0L) {
            output.write(((value and 0x7fL) or 0x80L).toInt())
            value = value ushr 7
        }
        output.write(value.toInt())
    }

    private data class Varint(
        val value: Long,
        val nextOffset: Int,
    )
}

internal object TargetApp {
    const val PACKAGE = "tv.danmaku.bili"
}

/**
 * The new `com.bilibili.app.in` client uses the mainline SearchAll protocol.
 * Advertising this exact profile makes the host's own converter usable again.
 */
internal object SearchIdentityProfile {
    const val APP_ID = 14L
    const val MOBI_APP = "android_i"
    const val CHANNEL = "google"
    const val BUILD = 9220200L
    const val VERSION_NAME = "6.10.0"
}
