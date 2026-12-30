package com.example

import android.graphics.Typeface
import android.text.TextPaint
import com.example.domain.model.CompositionDocument
import com.example.domain.model.DocumentCodec
import com.example.domain.model.TextLayer
import com.example.domain.typography.TypographicSorceryEngine
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class R03TypographyLayoutTest {
  @Test fun freeWidthDoesNotWrapMonumentalType() {
    val layer = TextLayer(name = "Title", text = "VANITY\nFORM", centerX = 1500f, centerY = 1500f,
      fontSizePx = 6000f, boxWidth = 3000f, autoWidth = true)
    val paint = TextPaint()
    TypographicSorceryEngine.configurePaint(paint, layer, Typeface.DEFAULT, Typeface.DEFAULT)
    val layout = TypographicSorceryEngine.layout(layer, paint)
    assertEquals(6000f, paint.textSize, 0f)
    assertEquals(2, layout.lines.size)
    assertTrue(layout.contentWidth > 3000f)
    assertTrue(layout.contentHeight > 6000f)
  }

  @Test fun savedDocumentPreservesHugeAndMicroType() {
    val big = TextLayer(name = "Title", text = "V", centerX = 1500f, centerY = 1500f,
      fontSha256 = "imported-font", fontSizePx = 12000f, boxWidth = 24000f, estimatedHeight = 13000f, autoWidth = true)
    val small = big.copy(id = "small", fontSizePx = 0.5f, boxWidth = 1f, estimatedHeight = 1f)
    val doc = CompositionDocument(title = "Scale proof", widthPx = 3000, heightPx = 3000, layers = listOf(big, small))
    val decoded = DocumentCodec.decode(DocumentCodec.encode(doc))
    val first = decoded.layers.first() as TextLayer
    val last = decoded.layers.last() as TextLayer
    assertEquals(12000f, first.fontSizePx, 0f)
    assertEquals(24000f, first.boxWidth, 0f)
    assertTrue(first.autoWidth)
    assertEquals("imported-font", first.fontSha256)
    assertEquals(0.5f, last.fontSizePx, 0f)
    assertEquals(1f, last.boxWidth, 0f)
  }
}
