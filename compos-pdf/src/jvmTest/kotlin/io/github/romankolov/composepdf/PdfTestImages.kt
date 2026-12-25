/*
 * Copyright 2026 Roman Kolov
 * Copyright 2025 Jaressen Kyle Salcedo (compose-to-pdf)
 *
 * Licensed under the MIT License. See the LICENSE file for details.
 */
package io.github.romankolov.composepdf

import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO

/**
 * Decodes the page images of a PDF produced by the desktop sink, whatever image format was used:
 * `/DCTDecode` streams (JPEG) and `/FlateDecode` streams (lossless `DeviceRGB` scanlines) are both
 * supported, so the assertions of the test suite do not depend on `PdfConfig.imageFormat`.
 */
internal fun pageImages(pdf: ByteArray): List<BufferedImage> {
    val images = ArrayList<BufferedImage>()
    var cursor = 0
    while (true) {
        val dictStart = pdf.indexOfText("/Subtype /Image", cursor)
        if (dictStart < 0) break
        val streamKeyword = pdf.indexOfText("stream\n", dictStart)
        val dictionary = pdf.decodeToString(dictStart, streamKeyword)
        val width = dictionary.intEntry("/Width ")
        val height = dictionary.intEntry("/Height ")
        val length = dictionary.intEntry("/Length ")
        val streamStart = streamKeyword + "stream\n".length
        val bytes = pdf.copyOfRange(streamStart, streamStart + length)
        images += when {
            dictionary.contains("/DCTDecode") -> requireNotNull(ImageIO.read(ByteArrayInputStream(bytes))) {
                "page ${images.size + 1} is not a readable JPEG"
            }

            dictionary.contains("/FlateDecode") -> inflateDeviceRgb(bytes, width, height)
            else -> error("page ${images.size + 1} uses an unsupported image filter")
        }
        cursor = streamStart + length
    }
    return images
}

private fun String.intEntry(key: String): Int {
    val start = indexOf(key)
    require(start >= 0) { "missing '$key' in the image dictionary" }
    val value = substring(start + key.length).takeWhile { it.isDigit() }
    return requireNotNull(value.takeIf { it.isNotEmpty() }?.toIntOrNull()) { "invalid '$key' value '$value'" }
}

/** Decodes a `/FlateDecode` `DeviceRGB` 8 bit image into an AWT image. */
private fun inflateDeviceRgb(bytes: ByteArray, width: Int, height: Int): BufferedImage {
    val inflater = java.util.zip.Inflater()
    try {
        inflater.setInput(bytes)
        val raw = ByteArray(width * height * 3)
        var read = 0
        while (read < raw.size) {
            val count = inflater.inflate(raw, read, raw.size - read)
            if (count == 0) break
            read += count
        }
        require(read == raw.size) { "decoded $read bytes, expected ${raw.size}" }
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val pixels = IntArray(width * height)
        var index = 0
        for (position in pixels.indices) {
            val r = raw[index++].toInt() and 0xFF
            val g = raw[index++].toInt() and 0xFF
            val b = raw[index++].toInt() and 0xFF
            pixels[position] = (r shl 16) or (g shl 8) or b
        }
        image.setRGB(0, 0, width, height, pixels, 0, width)
        return image
    } finally {
        inflater.end()
    }
}

internal fun ByteArray.indexOfText(text: String, from: Int): Int {
    val needle = text.encodeToByteArray()
    if (needle.isEmpty()) return from
    var index = from
    while (index <= size - needle.size) {
        var matched = true
        for (offset in needle.indices) {
            if (this[index + offset] != needle[offset]) {
                matched = false
                break
            }
        }
        if (matched) return index
        index++
    }
    return -1
}
