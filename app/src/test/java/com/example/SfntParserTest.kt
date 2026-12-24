package com.example

import com.example.domain.font.SfntParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream

class SfntParserTest {

  @Test
  fun `rejects non-sfnt arbitrary file bytes`() {
    assertNull(SfntParser.parse("not a font".toByteArray(), "bad.ttf"))
    assertNull(SfntParser.parse(byteArrayOf(1, 2, 3), "tiny.ttf"))
  }

  @Test
  fun `extracts family and style metadata from valid sfnt name table`() {
    val fontBytes = buildMinimalSfnt(family = "Messapia Test", style = "Bold Italic")
    val meta = SfntParser.parse(fontBytes, "ignored_filename_123.ttf")
    assertNotNull(meta)
    assertEquals("Messapia Test", meta?.familyName)
    assertEquals("Bold Italic", meta?.styleName)
  }

  private fun buildMinimalSfnt(family: String, style: String): ByteArray {
    val famBytes = family.toByteArray(Charsets.UTF_16BE)
    val styleBytes = style.toByteArray(Charsets.UTF_16BE)
    // Header: 12 bytes + 1 table record (16 bytes) = 28 bytes
    val nameTableOffset = 28
    val numRecords = 2
    val storageOffsetInTable = 6 + numRecords * 12

    val nameTable = ByteArrayOutputStream()
    writeU16(nameTable, 0) // format 0
    writeU16(nameTable, numRecords)
    writeU16(nameTable, storageOffsetInTable)
    // Record 1: nameID=1 (family), platform=3, enc=1, lang=0x0409
    writeU16(nameTable, 3)
    writeU16(nameTable, 1)
    writeU16(nameTable, 0x0409)
    writeU16(nameTable, 1)
    writeU16(nameTable, famBytes.size)
    writeU16(nameTable, 0)
    // Record 2: nameID=2 (style)
    writeU16(nameTable, 3)
    writeU16(nameTable, 1)
    writeU16(nameTable, 0x0409)
    writeU16(nameTable, 2)
    writeU16(nameTable, styleBytes.size)
    writeU16(nameTable, famBytes.size)
    nameTable.write(famBytes)
    nameTable.write(styleBytes)
    val nameBytes = nameTable.toByteArray()

    val sfnt = ByteArrayOutputStream()
    // sfnt version 0x00010000
    writeU32(sfnt, 0x00010000)
    writeU16(sfnt, 1) // numTables
    writeU16(sfnt, 16)
    writeU16(sfnt, 0)
    writeU16(sfnt, 0)
    // Table record "name"
    sfnt.write("name".toByteArray(Charsets.US_ASCII))
    writeU32(sfnt, 0) // checksum
    writeU32(sfnt, nameTableOffset)
    writeU32(sfnt, nameBytes.size)
    sfnt.write(nameBytes)
    return sfnt.toByteArray()
  }

  private fun writeU16(out: ByteArrayOutputStream, v: Int) {
    out.write((v shr 8) and 0xFF)
    out.write(v and 0xFF)
  }

  private fun writeU32(out: ByteArrayOutputStream, v: Int) {
    out.write((v shr 24) and 0xFF)
    out.write((v shr 16) and 0xFF)
    out.write((v shr 8) and 0xFF)
    out.write(v and 0xFF)
  }
}
