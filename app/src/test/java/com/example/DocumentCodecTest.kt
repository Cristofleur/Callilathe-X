package com.example

import com.example.domain.model.CompositionDocument
import com.example.domain.model.CropInsets
import com.example.domain.model.DocumentCodec
import com.example.domain.model.DocumentStatus
import com.example.domain.model.ImageLayer
import com.example.domain.model.TextLayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DocumentCodecTest {

  @Test
  fun `round trips 3000x3000 transparent document with image crop and custom text`() {
    val doc =
      CompositionDocument(
        id = "doc-3000",
        title = "After the Hour",
        widthPx = 3000,
        heightPx = 3000,
        isTransparent = true,
        status = DocumentStatus.DRAFT,
        selectedLayerId = "layer-text",
        layers =
          listOf(
            ImageLayer(
              id = "layer-img",
              name = "Portrait",
              assetSha256 = "deadbeef",
              sourceWidth = 2400,
              sourceHeight = 3200,
              centerX = 1500f,
              centerY = 1500f,
              baseWidth = 2100f,
              baseHeight = 2800f,
              rotationDeg = -12.5f,
              opacity = 0.85f,
              crop = CropInsets(left = 0.12f, top = 0f, right = 0.07f, bottom = 0.15f),
            ),
            TextLayer(
              id = "layer-text",
              name = "Title",
              text = "AFTER THE HOUR",
              fontSha256 = "fontsha",
              fontDisplayName = "Messapia (Regular)",
              fontSizePx = 160f,
              colorArgb = 0xFFE7D7B5.toInt(),
              centerX = 1500f,
              centerY = 2400f,
              boxWidth = 2400f,
              estimatedHeight = 220f,
              rotationDeg = 0f,
              opacity = 1f,
            ),
          ),
      )

    val json = DocumentCodec.encode(doc)
    val decoded = DocumentCodec.decode(json)

    assertEquals(3000, decoded.widthPx)
    assertEquals(3000, decoded.heightPx)
    assertTrue(decoded.isTransparent)
    assertEquals(2, decoded.layers.size)
    val img = decoded.layers[0] as ImageLayer
    assertEquals(0.12f, img.crop.left, 0.0001f)
    assertEquals(0.15f, img.crop.bottom, 0.0001f)
    val txt = decoded.layers[1] as TextLayer
    assertEquals("fontsha", txt.fontSha256)
    assertEquals("AFTER THE HOUR", txt.text)
  }
}
