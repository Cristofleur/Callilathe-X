package com.example.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.domain.model.SurfaceTextureSlot
import kotlin.math.PI
import kotlin.math.sin

private const val FELINE_RIM_PATH =
  "M 842,81 C 727,179 612,228 518,263 C 439,294 398,325 381,352 C 330,415 259,473 173,533 C 275,495 370,453 433,465 C 504,477 460,602 427,687 L 307,932 C 422,752 578,572 691,444 C 755,373 775,325 754,290 C 738,265 710,251 724,210 C 739,168 793,120 842,81 Z"

private const val FELINE_BODY_PATH =
  "M 806,111 C 698,206 604,246 528,277 C 446,308 416,338 399,365 C 353,411 299,459 226,509 C 329,461 419,428 463,451 C 509,476 473,570 437,663 L 353,851 C 453,701 599,553 674,461 C 742,380 751,332 731,301 C 715,275 695,267 708,219 C 721,181 764,137 806,111 Z"

private const val FELINE_EYE_PATH =
  "M 428,387 Q 466,349 542,330 Q 488,365 428,387 Z"

private data class WordmarkLetter(val tx: Float, val d: String)

private val WORDMARK_LETTERS =
  listOf(
    WordmarkLetter(40f, "M 119 5 L 102 37 Q 105 14 83 14 C 46 14 18 36 18 69 Q 18 95 52 94 Q 85 92 107 72 L 95 95 Q 74 104 48 104 C 5 104 -7 78 4 49 Q 18 13 74 6 Z"),
    WordmarkLetter(162f, "M 0 102 L 22 92 L 72 1 L 89 0 L 86 92 L 104 104 L 63 104 L 70 94 L 72 64 L 44 64 L 29 92 L 42 104 Z M 49 55 L 73 55 L 74 13 Z"),
    WordmarkLetter(270f, "M 4 5 L 45 5 L 30 15 L 30 91 Q 68 94 91 67 L 81 104 L 0 104 L 13 92 L 13 16 Z"),
    WordmarkLetter(361f, "M 4 5 L 45 5 L 30 15 L 30 91 Q 68 94 91 67 L 81 104 L 0 104 L 13 92 L 13 16 Z"),
    WordmarkLetter(452f, "M 2 5 L 42 5 L 29 16 L 29 91 L 43 104 L 0 104 L 13 91 L 13 16 Z"),
    WordmarkLetter(497f, "M 4 5 L 45 5 L 30 15 L 30 91 Q 68 94 91 67 L 81 104 L 0 104 L 13 92 L 13 16 Z"),
    WordmarkLetter(588f, "M 0 102 L 22 92 L 72 1 L 89 0 L 86 92 L 104 104 L 63 104 L 70 94 L 72 64 L 44 64 L 29 92 L 42 104 Z M 49 55 L 73 55 L 74 13 Z"),
    WordmarkLetter(696f, "M 2 5 L 116 5 L 107 34 Q 97 14 66 14 L 66 92 L 81 104 L 35 104 L 49 92 L 49 14 Q 20 15 0 34 Z"),
    WordmarkLetter(812f, "M 2 5 L 44 5 L 30 16 L 30 48 L 76 48 L 76 16 L 63 5 L 107 5 L 93 16 L 93 92 L 107 104 L 63 104 L 76 92 L 76 57 L 30 57 L 30 92 L 44 104 L 0 104 L 13 92 L 13 16 Z"),
    WordmarkLetter(922f, "M 2 5 L 105 5 L 92 34 Q 79 13 30 14 L 30 48 L 59 48 L 78 36 L 65 67 L 59 57 L 30 57 L 30 93 Q 78 94 105 72 L 93 104 L 0 104 L 13 92 L 13 16 Z"),
  )

@Composable
fun FelinePrimaryMark(
  modifier: Modifier = Modifier,
  contentDescription: String? = null,
  monochrome: Boolean = false,
  rimTint: Color? = null,
  eyeTint: Color? = null,
) {
  val wardrobe = LocalActiveWardrobe.current
  val neutral = LocalNeutralLightActive.current
  val rimPath = remember { PathParser().parsePathString(FELINE_RIM_PATH).toPath() }
  val bodyPath = remember { PathParser().parsePathString(FELINE_BODY_PATH).toPath() }
  val eyePath = remember { PathParser().parsePathString(FELINE_EYE_PATH).toPath() }

  val effectiveRim = when {
    monochrome || neutral -> Color(wardrobe.colors.textPrimary)
    rimTint != null -> rimTint
    wardrobe.id == "wardrobe_armed_elegance" -> ArmedElegancePalette.FelineRim
    else -> Color(wardrobe.colors.accentPrimary)
  }
  val effectiveBody = if (monochrome || neutral) Color(wardrobe.colors.background) else ArmedElegancePalette.Noir
  val effectiveEye = when {
    monochrome || neutral -> Color(wardrobe.colors.textSecondary)
    eyeTint != null -> eyeTint
    wardrobe.id == "wardrobe_armed_elegance" -> ArmedElegancePalette.Poison
    else -> Color(wardrobe.colors.warning)
  }

  Canvas(
    modifier =
      modifier.then(
        if (contentDescription != null) {
          Modifier.semantics { this.contentDescription = contentDescription }
        } else {
          Modifier.clearAndSetSemantics {}
        },
      ),
  ) {
    val scale = minOf(size.width, size.height) / 1000f
    val dx = (size.width - 1000f * scale) / 2f
    val dy = (size.height - 1000f * scale) / 2f
    withTransform({
      translate(dx, dy)
      scale(scale, scale, pivot = Offset.Zero)
    }) {
      drawPath(rimPath, color = effectiveRim)
      drawPath(bodyPath, color = effectiveBody)
      drawPath(eyePath, color = effectiveEye)
    }
  }
}

@Composable
fun CallilatheWordmark(
  modifier: Modifier = Modifier,
  tint: Color = LocalActiveWardrobe.current.colors.textPrimary.let { Color(it) },
  contentDescription: String = "CALLILATHE",
) {
  val letterPaths =
    remember {
      WORDMARK_LETTERS.map { letter ->
        val p = PathParser().parsePathString(letter.d).toPath()
        p.fillType = PathFillType.EvenOdd
        letter.tx to p
      }
    }

  Canvas(
    modifier =
      modifier.semantics {
        this.contentDescription = contentDescription
      },
  ) {
    val scaleX = size.width / 1101f
    val scaleY = size.height / 135f
    val uniformScale = minOf(scaleX, scaleY)
    val dx = (size.width - 1101f * uniformScale) / 2f
    val dy = (size.height - 135f * uniformScale) / 2f

    val skewMatrix = Matrix()
    skewMatrix[1, 0] = -0.50952545f // tan(-27 deg)
    withTransform({
      translate(dx, dy)
      scale(uniformScale, uniformScale, pivot = Offset.Zero)
      translate(15f, 12f)
      transform(skewMatrix)
      scale(1.04f, 1f, pivot = Offset.Zero)
    }) {
      letterPaths.forEach { (tx, path) ->
        withTransform({ translate(tx, 0f) }) {
          drawPath(path, color = tint)
        }
      }
    }
  }
}

@Composable
fun ArmedStarDivider(
  modifier: Modifier = Modifier,
  lineColor: Color = Color(LocalActiveWardrobe.current.colors.line),
  starColor: Color = Color(LocalActiveWardrobe.current.colors.accentPrimary),
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    HorizontalDivider(modifier = Modifier.weight(1f), color = lineColor, thickness = 1.dp)
    Canvas(modifier = Modifier.size(12.dp).clearAndSetSemantics {}) {
      val cx = size.width / 2f
      val cy = size.height / 2f
      val outer = size.minDimension / 2f
      val inner = outer * 0.24f
      val star =
        Path().apply {
          moveTo(cx, cy - outer)
          lineTo(cx + inner, cy - inner)
          lineTo(cx + outer, cy)
          lineTo(cx + inner, cy + inner)
          lineTo(cx, cy + outer)
          lineTo(cx - inner, cy + inner)
          lineTo(cx - outer, cy)
          lineTo(cx - inner, cy - inner)
          close()
        }
      drawPath(star, color = starColor)
    }
    HorizontalDivider(modifier = Modifier.weight(1f), color = lineColor, thickness = 1.dp)
  }
}

@Composable
fun VestiaryTextureLayer(
  assignment: com.example.domain.model.SurfaceTextureAssignment?,
  modifier: Modifier = Modifier,
) {
  val neutral = LocalNeutralLightActive.current
  val bitmapResolver = LocalVestiaryAssetBitmap.current
  if (neutral || assignment == null || assignment.opacity <= 0.01f) return
  val texBitmap = remember(assignment.assetSha256) {
    assignment.assetSha256?.let { bitmapResolver(it) }
  } ?: return

  Canvas(modifier = modifier.clearAndSetSemantics {}) {
    val tileMode = when (assignment.tilingMode) {
      com.example.domain.model.TextureTilingMode.REPEAT -> android.graphics.Shader.TileMode.REPEAT
      com.example.domain.model.TextureTilingMode.MIRROR -> android.graphics.Shader.TileMode.MIRROR
      com.example.domain.model.TextureTilingMode.CLAMP -> android.graphics.Shader.TileMode.CLAMP
    }
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG).apply {
      alpha = (assignment.opacity.coerceIn(0f, 0.9f) * 255f).toInt()
      if (assignment.tintAmount > 0.01f) {
        val mixedAlpha = (assignment.tintAmount.coerceIn(0f, 1f) * 255f).toInt()
        val tinted = androidx.core.graphics.ColorUtils.setAlphaComponent(assignment.tintArgb, mixedAlpha)
        colorFilter = android.graphics.PorterDuffColorFilter(tinted, android.graphics.PorterDuff.Mode.SRC_ATOP)
      }
      val s = assignment.scale.coerceIn(0.25f, 3.0f)
      val matrix = android.graphics.Matrix()
      if (assignment.tilingMode == com.example.domain.model.TextureTilingMode.CLAMP) {
        matrix.setScale(
          (size.width / texBitmap.width.coerceAtLeast(1)) * s,
          (size.height / texBitmap.height.coerceAtLeast(1)) * s,
        )
      } else {
        matrix.setScale(s, s)
      }
      if (assignment.rotationDeg != 0f) {
        matrix.postRotate(assignment.rotationDeg, size.width / 2f, size.height / 2f)
      }
      shader = android.graphics.BitmapShader(texBitmap, tileMode, tileMode).apply {
        setLocalMatrix(matrix)
      }
    }
    val prevBlend = assignment.blendModeName.uppercase()
    val nc = drawContext.canvas.nativeCanvas
    if (prevBlend == "MULTIPLY" || prevBlend == "SCREEN" || prevBlend == "OVERLAY") {
      if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
        paint.blendMode = when (prevBlend) {
          "MULTIPLY" -> android.graphics.BlendMode.MULTIPLY
          "SCREEN" -> android.graphics.BlendMode.SCREEN
          else -> android.graphics.BlendMode.OVERLAY
        }
      } else {
        paint.xfermode = when (prevBlend) {
          "MULTIPLY" -> android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.MULTIPLY)
          "SCREEN" -> android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SCREEN)
          else -> android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.OVERLAY)
        }
      }
    }
    nc.drawRect(0f, 0f, size.width, size.height, paint)
  }
}

@Composable
fun VestiarySurfaceOverlay(
  slot: SurfaceTextureSlot,
  modifier: Modifier = Modifier,
) {
  val assignment = LocalActiveWardrobe.current.textures[slot]
  VestiaryTextureLayer(assignment = assignment, modifier = modifier)
}

@Composable
fun VelvetAtmosphereBackdrop(
  modifier: Modifier = Modifier,
  textureSlot: SurfaceTextureSlot = SurfaceTextureSlot.BACKDROP,
  content: @Composable () -> Unit,
) {
  val wardrobe = LocalActiveWardrobe.current
  val neutral = LocalNeutralLightActive.current
  val c = wardrobe.colors
  val grad = wardrobe.backdropGradient
  val ornament = if (neutral) 0f else wardrobe.atmospherics.ornamentIntensity.coerceIn(0f, 1f)
  val texAssignment = if (neutral) null else wardrobe.textures[textureSlot]

  val angleRad = grad.angleDeg * PI.toFloat() / 180f
  val bgBrush = if (grad.enabled && !neutral) {
    if (kotlin.math.abs(sin(angleRad)) > 0.7f) {
      Brush.verticalGradient(colors = listOf(Color(grad.startArgb), Color(grad.endArgb), Color(c.background)))
    } else {
      Brush.linearGradient(colors = listOf(Color(grad.startArgb), Color(grad.endArgb), Color(c.background)))
    }
  } else {
    Brush.verticalGradient(colors = listOf(Color(c.background), Color(c.background)))
  }

  Box(modifier = modifier.background(bgBrush)) {
    VestiaryTextureLayer(assignment = texAssignment, modifier = Modifier.matchParentSize())
    if (ornament > 0.02f && !wardrobe.atmospherics.batteryConsciousRendering) {
      Canvas(modifier = Modifier.matchParentSize().clearAndSetSemantics {}) {
        drawCircle(
          brush =
            Brush.radialGradient(
              colors =
                listOf(
                  Color(c.aubergine).copy(alpha = 0.42f * ornament),
                  Color.Transparent,
                ),
              center = Offset(size.width * 0.52f, size.height * 0.26f),
              radius = size.maxDimension * 0.58f,
            ),
        )
        val waveCount = 7
        for (i in 0 until waveCount) {
          val baseY = size.height * (0.12f + i * 0.13f)
          val path = Path()
          path.moveTo(0f, baseY)
          val steps = 16
          for (s in 1..steps) {
            val x = size.width * (s.toFloat() / steps)
            val y =
              baseY +
                sin((s.toFloat() / steps) * PI.toFloat() * 1.6f + i * 0.9f) *
                  (size.height * 0.035f)
            path.lineTo(x, y)
          }
          drawPath(
            path = path,
            color = Color(c.violet).copy(alpha = 0.08f * ornament),
          )
        }
      }
    }
    content()
  }
}
