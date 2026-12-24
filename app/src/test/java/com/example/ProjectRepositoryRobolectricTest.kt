package com.example

import android.content.Context
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CallilatheDatabase
import com.example.data.repository.ProjectRepository
import com.example.domain.model.TextLayer
import com.example.domain.render.CompositionRenderer
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProjectRepositoryRobolectricTest {

  private lateinit var context: Context
  private lateinit var db: CallilatheDatabase
  private lateinit var repo: ProjectRepository

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    db = Room.inMemoryDatabaseBuilder(context, CallilatheDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    repo = ProjectRepository(context, db)
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun `persists 3000x3000 transparent project undo redo and full res transparent png bitmap`() = runTest {
    val created =
      repo.createProject(
        title = "Commission Alpha",
        widthPx = 3000,
        heightPx = 3000,
        isTransparent = true,
        backgroundColorArgb = 0xFF100D14.toInt(),
      )
    assertEquals(3000, created.widthPx)
    assertEquals(3000, created.heightPx)
    assertTrue(created.isTransparent)

    val textLayer =
      TextLayer(
        id = "t1",
        name = "Headline",
        text = "ARMED ELEGANCE",
        centerX = 1500f,
        centerY = 1500f,
        boxWidth = 2200f,
        fontSizePx = 180f,
      )
    val withText = created.copy(layers = listOf(textLayer), selectedLayerId = textLayer.id)
    repo.commitHistoryMutation(created, withText, "Add text")

    val reloaded = repo.loadProject(created.id)
    assertNotNull(reloaded)
    assertEquals(1, reloaded!!.layers.size)

    val undone = repo.undo(reloaded)
    assertNotNull(undone)
    assertEquals(0, undone!!.layers.size)

    val redone = repo.redo(undone)
    assertNotNull(redone)
    assertEquals(1, redone!!.layers.size)

    val rendered =
      CompositionRenderer.renderFullResBitmap(
        doc = redone,
        bitmapResolver = { null },
        typefaceResolver = { null },
        fallbackTextTypeface = null,
        scale = 1f,
      )
    try {
      assertEquals(3000, rendered.width)
      assertEquals(3000, rendered.height)
      // Corner pixel must remain transparent (alpha == 0)
      assertEquals(0, Color.alpha(rendered.getPixel(4, 4)))
    } finally {
      rendered.recycle()
    }
  }
}
