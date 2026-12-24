package com.example.domain.font

import java.nio.charset.Charset

data class SfntMetadata(
  val familyName: String,
  val styleName: String,
)

/**
 * Pure Kotlin binary SFNT (TTF/OTF) table parser extracting actual family & style metadata
 * rather than relying on arbitrary filenames, avoiding native OOM during large font imports.
 */
object SfntParser {
  private val TAG_NAME = 0x6E616D65 // "name"

  fun parse(bytes: ByteArray, fallbackFileName: String): SfntMetadata? {
    if (bytes.size < 12) return null
    val sfntVersion = readUInt32(bytes, 0)
    val isValidMagic =
      sfntVersion == 0x00010000L || // TrueType
        sfntVersion == 0x4F54544FL || // "OTTO" (OpenType CFF)
        sfntVersion == 0x74727565L // "true" (Apple TrueType)
    if (!isValidMagic) return null

    val numTables = readUInt16(bytes, 4)
    if (numTables <= 0 || bytes.size < 12 + numTables * 16) return null

    var nameTableOffset = -1
    var nameTableLength = 0
    for (i in 0 until numTables) {
      val entryOffset = 12 + i * 16
      val tag = readInt32(bytes, entryOffset)
      if (tag == TAG_NAME) {
        nameTableOffset = readUInt32(bytes, entryOffset + 8).toInt()
        nameTableLength = readUInt32(bytes, entryOffset + 12).toInt()
        break
      }
    }

    val fallbackName =
      fallbackFileName
        .substringAfterLast('/')
        .substringBeforeLast('.')
        .ifBlank { "Custom Font" }

    if (nameTableOffset < 0 || nameTableOffset + 6 > bytes.size || nameTableLength <= 6) {
      return SfntMetadata(familyName = fallbackName, styleName = "Regular")
    }

    val count = readUInt16(bytes, nameTableOffset + 2)
    val stringStorageOffset = nameTableOffset + readUInt16(bytes, nameTableOffset + 4)
    if (stringStorageOffset >= bytes.size || nameTableOffset + 6 + count * 12 > bytes.size) {
      return SfntMetadata(familyName = fallbackName, styleName = "Regular")
    }

    var preferredFamily: String? = null
    var legacyFamily: String? = null
    var preferredStyle: String? = null
    var legacyStyle: String? = null

    for (i in 0 until count) {
      val rec = nameTableOffset + 6 + i * 12
      val platformId = readUInt16(bytes, rec)
      val encodingId = readUInt16(bytes, rec + 2)
      val languageId = readUInt16(bytes, rec + 4)
      val nameId = readUInt16(bytes, rec + 6)
      val length = readUInt16(bytes, rec + 8)
      val offset = readUInt16(bytes, rec + 10)

      if (nameId != 1 && nameId != 2 && nameId != 16 && nameId != 17) continue
      val strStart = stringStorageOffset + offset
      if (length <= 0 || strStart < 0 || strStart + length > bytes.size) continue

      val decoded =
        decodeRecordString(bytes, strStart, length, platformId, encodingId)
          ?.trim()
          ?.takeIf { it.isNotEmpty() }
          ?: continue

      val isEnglish =
        (platformId == 3 && languageId == 0x0409) ||
          (platformId == 1 && languageId == 0) ||
          platformId == 0

      when (nameId) {
        16 -> if (preferredFamily == null || isEnglish) preferredFamily = decoded
        1 -> if (legacyFamily == null || isEnglish) legacyFamily = decoded
        17 -> if (preferredStyle == null || isEnglish) preferredStyle = decoded
        2 -> if (legacyStyle == null || isEnglish) legacyStyle = decoded
      }
    }

    val family = (preferredFamily ?: legacyFamily ?: fallbackName).trim()
    val style = (preferredStyle ?: legacyStyle ?: "Regular").trim()
    return SfntMetadata(familyName = family, styleName = style)
  }

  private fun decodeRecordString(
    bytes: ByteArray,
    start: Int,
    length: Int,
    platformId: Int,
    encodingId: Int,
  ): String? =
    when {
      platformId == 3 || platformId == 0 -> {
        if (length >= 2) String(bytes, start, length, Charsets.UTF_16BE) else null
      }
      platformId == 1 && encodingId == 0 -> {
        String(bytes, start, length, Charset.forName("ISO-8859-1"))
      }
      else -> null
    }

data class SfntCapabilities(
  val isValid: Boolean,
  val isVariable: Boolean,
  val hasExtendedLatin: Boolean,
  val hasDigits37: Boolean,
  val cmapCount: Int,
  val tableTags: Set<String>,
)

  /**
   * M5.6 — Lightweight binary probe inspecting SFNT tables (`fvar` variable axes, BMP `cmap`
   * format 4 coverage for title-audition smart collections) without allocating a native Typeface.
   */
  fun inspectCapabilities(bytes: ByteArray): SfntCapabilities {
    if (bytes.size < 12) {
      return SfntCapabilities(false, false, false, false, 0, emptySet())
    }
    val sfntVersion = readUInt32(bytes, 0)
    val isValidMagic =
      sfntVersion == 0x00010000L ||
        sfntVersion == 0x4F54544FL ||
        sfntVersion == 0x74727565L
    if (!isValidMagic) {
      return SfntCapabilities(false, false, false, false, 0, emptySet())
    }
    val numTables = readUInt16(bytes, 4)
    if (numTables <= 0 || numTables > 128 || bytes.size < 12 + numTables * 16) {
      return SfntCapabilities(false, false, false, false, 0, emptySet())
    }
    val tags = mutableSetOf<String>()
    var cmapOffset = -1
    var cmapLen = 0
    for (i in 0 until numTables) {
      val off = 12 + i * 16
      val tag = String(bytes, off, 4, Charsets.US_ASCII)
      tags.add(tag)
      if (tag == "cmap") {
        cmapOffset = readUInt32(bytes, off + 8).toInt()
        cmapLen = readUInt32(bytes, off + 12).toInt()
      }
    }
    val isVariable = tags.contains("fvar")
    var mappedCodes = emptySet<Int>()
    if (cmapOffset >= 0 && cmapOffset + 4 <= bytes.size && cmapLen >= 4) {
      mappedCodes = extractCmapFormat4CodePoints(bytes, cmapOffset)
    }
    val hasExtended = mappedCodes.contains(0x00C9) && mappedCodes.contains(0x0152) && mappedCodes.contains(0x0026) // É Œ &
    val hasDigits = mappedCodes.contains('3'.code) && mappedCodes.contains('7'.code)
    return SfntCapabilities(
      isValid = true,
      isVariable = isVariable,
      hasExtendedLatin = hasExtended,
      hasDigits37 = hasDigits,
      cmapCount = mappedCodes.size,
      tableTags = tags,
    )
  }

  /**
   * Returns all BMP Unicode code points present in the font's `cmap` format 4 subtable.
   */
  fun readSupportedCodePoints(bytes: ByteArray): Set<Int> {
    if (bytes.size < 12) return emptySet()
    val numTables = readUInt16(bytes, 4)
    if (numTables <= 0 || numTables > 128 || bytes.size < 12 + numTables * 16) return emptySet()
    for (i in 0 until numTables) {
      val off = 12 + i * 16
      val tag = String(bytes, off, 4, Charsets.US_ASCII)
      if (tag == "cmap") {
        val cmapOff = readUInt32(bytes, off + 8).toInt()
        if (cmapOff >= 0 && cmapOff + 4 <= bytes.size) {
          return extractCmapFormat4CodePoints(bytes, cmapOff)
        }
      }
    }
    return emptySet()
  }

  private fun extractCmapFormat4CodePoints(bytes: ByteArray, cmapOffset: Int): Set<Int> {
    val numSubtables = readUInt16(bytes, cmapOffset + 2)
    if (numSubtables <= 0 || cmapOffset + 4 + numSubtables * 8 > bytes.size) return emptySet()
    var bestSub = -1
    for (i in 0 until numSubtables) {
      val rec = cmapOffset + 4 + i * 8
      val platformId = readUInt16(bytes, rec)
      val encodingId = readUInt16(bytes, rec + 2)
      val relOff = readUInt32(bytes, rec + 4).toInt()
      val absOff = cmapOffset + relOff
      if (absOff < 0 || absOff + 14 > bytes.size) continue
      val format = readUInt16(bytes, absOff)
      if (format == 4) {
        if ((platformId == 3 && encodingId == 1) || platformId == 0) {
          bestSub = absOff
          break
        } else if (bestSub < 0) {
          bestSub = absOff
        }
      }
    }
    if (bestSub < 0) return emptySet()
    val segCountX2 = readUInt16(bytes, bestSub + 6)
    val segCount = segCountX2 / 2
    if (segCount <= 0 || segCount > 4096) return emptySet()
    val endCodesOff = bestSub + 14
    val startCodesOff = endCodesOff + segCountX2 + 2
    val idDeltaOff = startCodesOff + segCountX2
    val idRangeOff = idDeltaOff + segCountX2
    if (idRangeOff + segCountX2 > bytes.size) return emptySet()
    val out = HashSet<Int>(minOf(segCount * 4, 2048))
    for (s in 0 until segCount) {
      val endC = readUInt16(bytes, endCodesOff + s * 2)
      val startC = readUInt16(bytes, startCodesOff + s * 2)
      if (startC == 0xFFFF && endC == 0xFFFF) break
      if (endC < startC || endC - startC > 2048) continue
      for (cp in startC..endC) out.add(cp)
    }
    return out
  }

  private fun readUInt16(bytes: ByteArray, offset: Int): Int =
    ((bytes[offset].toInt() and 0xFF) shl 8) or (bytes[offset + 1].toInt() and 0xFF)

  private fun readInt32(bytes: ByteArray, offset: Int): Int =
    ((bytes[offset].toInt() and 0xFF) shl 24) or
      ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
      ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
      (bytes[offset + 3].toInt() and 0xFF)

  private fun readUInt32(bytes: ByteArray, offset: Int): Long =
    readInt32(bytes, offset).toLong() and 0xFFFFFFFFL
}
