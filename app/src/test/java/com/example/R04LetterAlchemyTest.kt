package com.example

import android.graphics.Color
import android.graphics.Typeface
import com.example.domain.typeatelier.AlchemyDraft
import com.example.domain.typeatelier.AlchemyDraftCodec
import com.example.domain.typeatelier.AlchemyHistory
import com.example.domain.typeatelier.LetterAlchemyRenderer
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class R04LetterAlchemyTest {
  @Test fun repeatedLettersAreIndependentAndPersistent() {
    val original = AlchemyDraft.fromText("MOON", "font-sha")
    val changed = original.edit(1) { it.copy(width = 1.8f, height = 0.8f, rotation = 31f, x = -9f, mirrored = true) }
    assertEquals(1.8f, changed.letters[1].width, 0f)
    assertEquals(1f, changed.letters[2].width, 0f)
    assertEquals(original.letters[0], changed.letters[0])
    assertEquals(changed, AlchemyDraftCodec.decode(AlchemyDraftCodec.encode(changed)))
    assertNull(AlchemyDraftCodec.decode("this is not a draft"))
  }

  @Test fun undoRedoKeepAnEntireGestureTogether() {
    val original = AlchemyDraft.fromText("NOIR")
    val edited = original.edit(0) { it.copy(width = 2f, x = 28f) }
    val history = AlchemyHistory(original).commit(edited)
    assertEquals(original, history.undo().current)
    assertEquals(edited, history.undo().redo().current)
    assertTrue(history.undo().commit(original.edit(1) { it.copy(height = 2f) }).future.isEmpty())
    assertEquals(1, history.commit(edited).past.size)
  }

  @Test fun duplicationResetAndInputBounds() {
    val original = AlchemyDraft.fromText("NOIR")
    val edited = original.edit(1) { it.copy(rotation = 80f) }
    val doubled = edited.duplicate(1)
    assertEquals("NOOIR", doubled.text)
    assertEquals(80f, doubled.letters[2].rotation, 0f)
    assertEquals(0f, doubled.edit(2) { it.copy(rotation = Float.NaN) }.letters[2].rotation, 0f)
    assertEquals(edited, doubled.remove(2))
    assertEquals(AlchemyDraft.MAX_LETTERS, AlchemyDraft.fromText("A".repeat(200)).letters.size)
    assertEquals(listOf("A", "\uD83D\uDE00", "B"), AlchemyDraft.fromText("A\uD83D\uDE00B").letters.map { it.text })
  }

  @Test fun renderProducesTransparentAspectPreservingArtwork() {
    val draft = AlchemyDraft.fromText("NOIR").edit(1) { it.copy(width = 2f, rotation = 25f) }
    val geometry = LetterAlchemyRenderer.layout(draft, Typeface.SERIF)
    assertEquals(4, geometry.ink.size)
    assertTrue(geometry.bounds.width() > geometry.bounds.height())
    val bitmap = LetterAlchemyRenderer.bitmap(draft, Typeface.SERIF, Color.WHITE)
    try {
      assertTrue(bitmap.width <= 2048)
      assertTrue(bitmap.height <= 2048)
      assertTrue(bitmap.width > bitmap.height)
      assertEquals(Color.TRANSPARENT, bitmap.getPixel(0, 0))
      val pixels = IntArray(bitmap.width * bitmap.height)
      bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
      assertTrue(pixels.any { Color.alpha(it) > 0 })
    } finally { bitmap.recycle() }
  }
}
