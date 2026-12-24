package com.example

import com.example.domain.math.CropEdge
import com.example.domain.math.LayerGeometry
import com.example.domain.model.CropInsets
import com.example.domain.model.ImageLayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LayerGeometryTest {

  private fun sampleImageLayer(rotationDeg: Float = 0f) =
    ImageLayer(
      id = "img-1",
      name = "Portrait",
      assetSha256 = "abc123",
      sourceWidth = 2000,
      sourceHeight = 2000,
      centerX = 1500f,
      centerY = 1500f,
      baseWidth = 1000f,
      baseHeight = 1000f,
      rotationDeg = rotationDeg,
      crop = CropInsets(),
    )

  @Test
  fun `independent edge crop keeps uncropped center baseWidth baseHeight and rotation stationary`() {
    val rotated = sampleImageLayer(rotationDeg = 37f)
    // Track canvas position of source pixel (u=0.6, v=0.4) before crop
    val beforePixel =
      LayerGeometry.localToCanvas(
        localX = (0.6f - 0.5f) * rotated.baseWidth,
        localY = (0.4f - 0.5f) * rotated.baseHeight,
        centerX = rotated.centerX,
        centerY = rotated.centerY,
        rotationDeg = rotated.rotationDeg,
      )

    val croppedLeft = LayerGeometry.applyCropEdgeDelta(rotated, CropEdge.LEFT, canvasDx = 80f, canvasDy = 60f)
    val croppedBoth = LayerGeometry.applyCropEdgeDelta(croppedLeft, CropEdge.BOTTOM, canvasDx = 20f, canvasDy = -75f)

    assertEquals(rotated.centerX, croppedBoth.centerX, 0.0001f)
    assertEquals(rotated.centerY, croppedBoth.centerY, 0.0001f)
    assertEquals(rotated.baseWidth, croppedBoth.baseWidth, 0.0001f)
    assertEquals(rotated.baseHeight, croppedBoth.baseHeight, 0.0001f)
    assertEquals(rotated.rotationDeg, croppedBoth.rotationDeg, 0.0001f)

    // Same source pixel (u=0.6, v=0.4) maps to identical canvas coordinates after cropping
    val afterPixel =
      LayerGeometry.localToCanvas(
        localX = (0.6f - 0.5f) * croppedBoth.baseWidth,
        localY = (0.4f - 0.5f) * croppedBoth.baseHeight,
        centerX = croppedBoth.centerX,
        centerY = croppedBoth.centerY,
        rotationDeg = croppedBoth.rotationDeg,
      )
    assertEquals(beforePixel.x, afterPixel.x, 0.0001f)
    assertEquals(beforePixel.y, afterPixel.y, 0.0001f)
    assertTrue(croppedBoth.crop.left > 0f)
    assertTrue(croppedBoth.crop.bottom > 0f)
  }

  @Test
  fun `crop insets clamp safely without collapsing below 5 percent visible area`() {
    val img = sampleImageLayer()
    val extreme = LayerGeometry.setCropInsets(img, CropInsets(left = 0.8f, right = 0.8f, top = 0.7f, bottom = 0.7f))
    assertTrue(extreme.crop.left + extreme.crop.right <= 0.9501f)
    assertTrue(extreme.crop.top + extreme.crop.bottom <= 0.9501f)
    assertTrue(extreme.visibleWidth >= img.baseWidth * 0.049f)
    assertTrue(extreme.visibleHeight >= img.baseHeight * 0.049f)
  }

  @Test
  fun `hitTest respects rotated and cropped bounds`() {
    val cropped =
      sampleImageLayer(rotationDeg = 90f).copy(
        crop = CropInsets(left = 0.4f, top = 0f, right = 0f, bottom = 0f),
      )
    // Center of remaining visible portion is shifted in local +X, which rotates 90 deg to +Y on canvas
    assertTrue(LayerGeometry.hitTest(cropped, canvasX = 1500f, canvasY = 1750f, paddingCanvas = 0f))
    // Cropped-away left region (local -400 -> rotated 90 deg = canvasY -400) should miss
    assertFalse(LayerGeometry.hitTest(cropped, canvasX = 1500f, canvasY = 1100f, paddingCanvas = 0f))
  }
}
