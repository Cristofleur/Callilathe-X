package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.IconStyleMode

/**
 * Exact 29 Armed Elegance sharp-line vector glyphs from identity/glyphs/paths.json,
 * extended with safe per-glyph Vestiary overrides while preserving semantic IDs and labels.
 */
enum class ArmedGlyph(val pathData: String) {
  TEXT("M3 5H21L18 8M12 5V20M8 20H16"),
  PHOTO("M3 3H21V21H3ZM4 17L9 11L13 15L17 8L21 13M7 7H8"),
  SHAPE("M12 2L22 12L12 22L2 12Z"),
  UNDO("M8 5L3 10L8 15M3 10H15Q22 10 21 19"),
  REDO("M16 5L21 10L16 15M21 10H9Q2 10 3 19"),
  EXPORT("M13 3H21V11M21 3L10 14M9 4H3V21H20V15"),
  MENU("M3 5H21M3 12H17M3 19H21"),
  LAYERS("M2 8L12 3L22 8L12 13Z M2 12L12 17L22 12 M2 16L12 21L22 16"),
  CROP("M7 2V17H22M2 7H17V22"),
  HAND("M7 12V5Q9 2 10 5V10V3Q12 1 13 3V10V5Q15 3 16 5V12V8Q18 6 19 8V16L15 22H8L3 13Q2 10 5 11L7 14"),
  BLEND("M14 4L20 10L14 16L8 10Z M10 8L16 14L10 20L4 14Z"),
  ADJUST("M3 5H21M3 12H21M3 19H21M8 2V8M16 9V15M10 16V22"),
  MASK("M12 2L22 12L12 22L2 12Z M12 2V22"),
  EFFECTS("M12 1L14 9L23 12L14 14L12 23L9 14L1 12L9 9Z"),
  TRANSFORM("M4 4H20V20H4Z M1 1H7M1 1V7M23 1H17M23 1V7M23 23H17M23 23V17M1 23H7M1 23V17"),
  COLOR("M12 2L20 14Q20 22 12 22Q4 22 4 14Z"),
  EYEDROPPER("M3 21L5 15L15 5L19 9L9 19Z M12 4L16 1L23 8L19 12"),
  SEARCH("M4 4L13 2L18 7L16 15L8 18L3 13Z M16 15L22 22"),
  LOCK("M5 11H19V21H5ZM8 11V6Q12 0 16 6V11"),
  EYE("M2 12Q12 1 22 12Q12 23 2 12Z M12 8L16 12L12 16L8 12Z"),
  ADD("M12 2V22M2 12H22"),
  DELETE("M4 6H20M8 6V3H16V6M6 6L7 21H17L18 6M10 10V17M14 10V17"),
  BACK("M11 3L3 12L11 21M3 12H22"),
  CHECK("M2 12L8 19L22 3"),
  CLOSE("M3 3L21 21M21 3L3 21"),
  FILES("M3 3H14L21 10V21H3ZM14 3V10H21"),
  ZOOM("M4 4L13 2L18 7L16 15L8 18L3 13Z M16 15L22 22M10 6V14M6 10H14"),
  GRID("M3 3H21V21H3ZM3 12H21M12 3V21"),
  DUPLICATE("M7 7H22V22H7ZM2 17V2H17"),
}

@Composable
fun ArmedGlyphIcon(
  glyph: ArmedGlyph,
  tint: Color,
  modifier: Modifier = Modifier,
  iconSize: Dp = 20.dp,
  strokeWidthDp: Float = 1.65f,
) {
  val wardrobe = LocalActiveWardrobe.current
  val bitmapResolver = LocalVestiaryAssetBitmap.current
  val override = wardrobe.glyphOverrides[glyph.name]
  val finalSize = iconSize * (override?.sizeScale ?: 1f).coerceIn(0.65f, 1.45f)
  val customBitmap = remember(override?.assetSha256) {
    override?.assetSha256?.let { bitmapResolver(it) }
  }

  if (customBitmap != null) {
    Image(
      bitmap = customBitmap.asImageBitmap(),
      contentDescription = null,
      contentScale = ContentScale.Fit,
      colorFilter = ColorFilter.tint(tint),
      modifier = modifier.size(finalSize),
    )
    return
  }

  val pathData = override?.svgPathData?.takeIf { it.isNotBlank() } ?: glyph.pathData
  val path = remember(pathData, glyph) {
    runCatching { PathParser().parsePathString(pathData).toPath() }
      .getOrElse { PathParser().parsePathString(glyph.pathData).toPath() }
  }
  val styleStroke = when (wardrobe.iconStyle) {
    IconStyleMode.OUTLINED -> strokeWidthDp * 0.85f
    IconStyleMode.SHARP -> strokeWidthDp
    IconStyleMode.FILLED -> strokeWidthDp * 1.25f
    IconStyleMode.EMPHASIZED -> strokeWidthDp * 1.4f
  }
  val cap = if (wardrobe.iconStyle == IconStyleMode.OUTLINED) StrokeCap.Round else StrokeCap.Square
  val join = if (wardrobe.iconStyle == IconStyleMode.OUTLINED) StrokeJoin.Round else StrokeJoin.Miter

  Canvas(modifier = modifier.size(finalSize)) {
    val scale = minOf(size.width, size.height) / 24f
    withTransform({
      scale(scale, scale, pivot = Offset.Zero)
    }) {
      drawPath(
        path = path,
        color = tint,
        style = Stroke(width = styleStroke, cap = cap, join = join),
      )
    }
  }
}

@Composable
fun ArmedGlyphButton(
  glyph: ArmedGlyph,
  contentDescription: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  selected: Boolean = false,
  enabled: Boolean = true,
  label: String? = null,
  testTag: String? = null,
) {
  val wardrobe = LocalActiveWardrobe.current
  val workspace = LocalActiveWorkspace.current
  val neutral = LocalNeutralLightActive.current
  val c = wardrobe.colors
  val override = wardrobe.glyphOverrides[glyph.name]
  val minTarget = workspace.buttonSizeDp.coerceIn(48, 64).dp

  val tint =
    when {
      !enabled -> Color(c.line).copy(alpha = override?.disabledAlpha ?: 0.5f)
      selected -> if (neutral) Color(c.active) else override?.activeTintArgb?.let { Color(it) } ?: Color(c.accentPrimary)
      else -> if (neutral) Color(c.textPrimary) else override?.tintArgb?.let { Color(it) } ?: Color(c.textPrimary)
    }
  val borderColor = if (selected) Color(c.accentPrimary) else Color.Transparent
  val containerColor = if (selected) Color(c.aubergine).copy(alpha = 0.55f) else Color.Transparent

  Surface(
    onClick = onClick,
    enabled = enabled,
    shape = RoundedCornerShape(3.dp),
    color = containerColor,
    border = if (selected) BorderStroke(1.dp, borderColor) else null,
    modifier =
      modifier
        .defaultMinSize(minWidth = minTarget, minHeight = minTarget)
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        .semantics {
          this.contentDescription = contentDescription
          this.role = Role.Button
          this.selected = selected
        },
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
      ArmedGlyphIcon(
        glyph = glyph,
        tint = tint,
        iconSize = if (label != null) 18.dp else 20.dp,
      )
      if (label != null) {
        Box(modifier = Modifier.height(3.dp))
        Text(
          text = label,
          fontFamily = DmMonoFamily,
          fontSize = 9.sp,
          letterSpacing = 0.6.sp,
          color = if (!enabled) Color(c.line) else if (selected) Color(c.textPrimary) else Color(c.textSecondary),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (selected && label != null) {
        Box(modifier = Modifier.height(2.dp))
        Surface(
          color = Color(c.accentPrimary),
          modifier = Modifier.width(24.dp).height(1.5.dp),
        ) {}
      }
    }
  }
}
