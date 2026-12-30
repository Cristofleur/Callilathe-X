package com.example

import com.example.domain.model.TextLayer
import com.example.domain.math.LayerGeometry
import com.example.domain.typography.TextSizePolicy
import org.junit.Assert.*
import org.junit.Test

class R03TypographyScaleTest {
  private fun layer() = TextLayer(name = "Title", text = "VANITY", centerX = 0f, centerY = 0f,
    fontSizePx = 140f, boxWidth = 700f, estimatedHeight = 168f, letterSpacingPx = 3f)

  @Test fun exactInputSupportsMicroTypeAndMonumentalType() {
    assertEquals(0.5f, TextSizePolicy.parseExact("0.5")!!, 0f)
    assertEquals(12000f, TextSizePolicy.parseExact("12000")!!, 0f)
    assertNull(TextSizePolicy.parseExact("NaN"))
    assertNull(TextSizePolicy.parseExact("Infinity"))
    assertNull(TextSizePolicy.parseExact("32769"))
    assertNull(TextSizePolicy.parseExact("-1"))
  }

  @Test fun logarithmicControlRoundTrips() {
    for (px in listOf(0.5f, 1f, 10f, 140f, 420f, 800f, 3000f, 12000f, 32768f)) {
      assertEquals(px, TextSizePolicy.fromSlider(TextSizePolicy.toSlider(px)), px * 0.00001f)
    }
  }

  @Test fun groupScalingDoesNotStopAtOldCeiling() {
    val original = layer()
    val grouped = LayerGeometry.transformCollective(listOf(original), setOf(original.id), scaleMultiplier = 50f).single() as TextLayer
    assertEquals(7000f, grouped.fontSizePx, 0.01f)
    assertEquals(35000f, grouped.boxWidth, 0.01f)
    assertEquals(150f, grouped.letterSpacingPx, 0.01f)
  }

  @Test fun safeLimitKeepsGeometryProportional() {
    val large = TextSizePolicy.scale(layer(), 10000f)
    assertEquals(TextSizePolicy.MAX, large.fontSizePx, 0f)
    assertEquals(5f, large.boxWidth / large.fontSizePx, 0.001f)
  }
}
