package com.example

import com.example.ui.components.CanvasLayoutPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class R02CanvasLayoutPolicyTest {
  @Test fun shortPortraitProtectsCanvasSpace() {
    assertFalse(CanvasLayoutPolicy.usesSideInspector(360f, 480f))
    assertTrue(CanvasLayoutPolicy.dockHeight(480f, 252f) <= 164f)
    assertEquals(120f, CanvasLayoutPolicy.previewHeight(400f, 320f), 0.01f)
  }

  @Test fun tallPortraitHonorsPreferredDockAndExpandsPreview() {
    assertEquals(224f, CanvasLayoutPolicy.dockHeight(800f, 224f), 0.01f)
    assertEquals(320f, CanvasLayoutPolicy.previewHeight(800f, 320f), 0.01f)
  }

  @Test fun landscapeInspectorLeavesCanvasMajority() {
    assertTrue(CanvasLayoutPolicy.usesSideInspector(640f, 360f))
    assertTrue(CanvasLayoutPolicy.inspectorWidth(640f) <= 288f)
    assertTrue(CanvasLayoutPolicy.inspectorWidth(1200f) <= 380f)
  }

  @Test fun constrainedWindowNeverUsesNegativeSpace() {
    assertEquals(0f, CanvasLayoutPolicy.previewHeight(0f, 320f), 0.01f)
    assertEquals(0f, CanvasLayoutPolicy.dockHeight(0f, 224f), 0.01f)
  }
}
