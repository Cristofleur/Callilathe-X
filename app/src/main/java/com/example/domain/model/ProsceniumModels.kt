package com.example.domain.model

import java.util.UUID

enum class ProsceniumCropRatio(val label: String, val ratioWidth: Float, val ratioHeight: Float) {
  SQUARE_1_1("1:1", 1f, 1f),
  PORTRAIT_3_4("3:4", 3f, 4f),
  PORTRAIT_4_5("4:5", 4f, 5f),
  STORY_9_16("9:16", 9f, 16f);

  val aspect: Float get() = ratioWidth / ratioHeight
}

enum class CropFitMode(val label: String) {
  FILL("Fill"),
  FIT("Show Full"),
}

data class ProsceniumFrameSimulation(
  val fitMode: CropFitMode = CropFitMode.FILL,
  val offsetX: Float = 0f, // -1f..1f within overflowing axis
  val offsetY: Float = 0f, // -1f..1f within overflowing axis
  val zoom: Float = 1f, // 1f..3f
  val focalRegion: NormalizedRect? = null,
)

data class ProsceniumSlide(
  val id: String = UUID.randomUUID().toString(),
  val title: String,
  val assetSha256: String? = null,
  val placeholderColorArgb: Int = 0xFF39234F.toInt(),
  val placeholderGlyph: String = "◆",
  val altText: String = "",
)

data class ProsceniumPriorTile(
  val id: String = UUID.randomUUID().toString(),
  val label: String,
  val isPinned: Boolean = false,
  val assetSha256: String? = null,
  val placeholderColorArgb: Int = 0xFF29262B.toInt(),
  val placeholderGlyph: String = "◇",
  val isSampleStandIn: Boolean = true,
)

data class ProsceniumPost(
  val id: String = UUID.randomUUID().toString(),
  val title: String,
  val roleKey: String = "",
  val caption: String = "",
  val altText: String = "",
  val credits: String = "",
  val activeRatio: ProsceniumCropRatio = ProsceniumCropRatio.PORTRAIT_3_4,
  val crops: Map<ProsceniumCropRatio, ProsceniumFrameSimulation> =
    ProsceniumCropRatio.entries.associateWith { ProsceniumFrameSimulation() },
  val slides: List<ProsceniumSlide> = emptyList(),
  val sourceDocumentId: String? = null,
  val pinnedRevisionUpdatedAt: Long? = null,
  val isPinned: Boolean = false,
  val exportRecord: String? = null,
)

data class ProsceniumBoard(
  val schemaVersion: Int = 1,
  val id: String = "board_black_lace_payroll",
  val name: String = "BLACK LACE PAYROLL",
  val visibleRowCount: Int = 2, // 3 columns x 2 rows = 6 visible cells
  val priorTiles: List<ProsceniumPriorTile> = emptyList(),
  val drafts: List<ProsceniumPost> = emptyList(),
  val activeStep: Int = 0, // 0=Before, 1=Post 1, 2=Post 2, 3=Post 3
  val isEmptyBoard: Boolean = false,
  val updatedAt: Long = System.currentTimeMillis(),
)

sealed class ProsceniumCellContent {
  data class DraftCell(
    val releaseNumber: Int, // 1-based chronological release index
    val post: ProsceniumPost,
  ) : ProsceniumCellContent()

  data class PriorCell(
    val originalIndex: Int,
    val tile: ProsceniumPriorTile,
  ) : ProsceniumCellContent()

  data object EmptyCell : ProsceniumCellContent()
}

data class ProsceniumProjection(
  val step: Int,
  val columns: Int,
  val visibleCells: List<ProsceniumCellContent>,
  val topRow: List<ProsceniumCellContent>,
  val leavingVisibleRows: List<ProsceniumPriorTile>,
)
