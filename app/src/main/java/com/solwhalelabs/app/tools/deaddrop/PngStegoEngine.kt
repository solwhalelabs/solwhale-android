package com.solwhalelabs.app.tools.deaddrop

import java.nio.ByteBuffer

/**
 * Pure-Kotlin lossless PNG LSB steganography engine operating on ARGB IntArray pixels.
 * Stores 3 bits per pixel (1 LSB each in R, G, B; alpha channel untouched).
 * Header: "SWST" (4B) + uint32 big-endian payload length (4B) + payload bytes.
 */
object PngStegoEngine {
    private val MAGIC = byteArrayOf('S'.code.toByte(), 'W'.code.toByte(), 'S'.code.toByte(), 'T'.code.toByte())
    private const val HEADER_BYTES = 8

    fun maxPayloadBytes(pixelCount: Int): Int {
        val totalBytes = (pixelCount.toLong() * 3L) / 8L
        return (totalBytes - HEADER_BYTES).coerceAtLeast(0L).toInt()
    }

    fun embed(pixels: IntArray, payload: ByteArray): IntArray? {
        if (payload.isEmpty() || payload.size > maxPayloadBytes(pixels.size)) return null
        val packet = ByteBuffer.allocate(HEADER_BYTES + payload.size)
            .put(MAGIC)
            .putInt(payload.size)
            .put(payload)
            .array()

        val out = pixels.copyOf()
        val totalBits = packet.size * 8
        var bitIdx = 0
        var pxIdx = 0
        while (bitIdx < totalBits && pxIdx < out.size) {
            val px = out[pxIdx]
            val a = (px ushr 24) and 0xFF
            var r = (px ushr 16) and 0xFF
            var g = (px ushr 8) and 0xFF
            var b = px and 0xFF

            if (bitIdx < totalBits) {
                r = (r and 0xFE) or readBit(packet, bitIdx++)
            }
            if (bitIdx < totalBits) {
                g = (g and 0xFE) or readBit(packet, bitIdx++)
            }
            if (bitIdx < totalBits) {
                b = (b and 0xFE) or readBit(packet, bitIdx++)
            }
            out[pxIdx] = (a shl 24) or (r shl 16) or (g shl 8) or b
            pxIdx++
        }
        return out
    }

    fun extract(pixels: IntArray): ByteArray? {
        if (maxPayloadBytes(pixels.size) <= 0) return null
        val header = extractBytes(pixels, HEADER_BYTES) ?: return null
        for (i in MAGIC.indices) {
            if (header[i] != MAGIC[i]) return null
        }
        val length = ByteBuffer.wrap(header, 4, 4).int
        if (length <= 0 || length > maxPayloadBytes(pixels.size)) return null
        val full = extractBytes(pixels, HEADER_BYTES + length) ?: return null
        return full.copyOfRange(HEADER_BYTES, HEADER_BYTES + length)
    }

    private fun readBit(data: ByteArray, bitIndex: Int): Int {
        val byteVal = data[bitIndex / 8].toInt() and 0xFF
        val shift = 7 - (bitIndex % 8)
        return (byteVal ushr shift) and 1
    }

    private fun extractBytes(pixels: IntArray, byteCount: Int): ByteArray? {
        val totalBits = byteCount * 8
        if (totalBits > pixels.size * 3) return null
        val out = ByteArray(byteCount)
        var bitIdx = 0
        var pxIdx = 0
        while (bitIdx < totalBits && pxIdx < pixels.size) {
            val px = pixels[pxIdx]
            val channels = intArrayOf((px ushr 16) and 1, (px ushr 8) and 1, px and 1)
            for (bit in channels) {
                if (bitIdx >= totalBits) break
                val bytePos = bitIdx / 8
                val shift = 7 - (bitIdx % 8)
                out[bytePos] = (out[bytePos].toInt() or (bit shl shift)).toByte()
                bitIdx++
            }
            pxIdx++
        }
        return out
    }
}
