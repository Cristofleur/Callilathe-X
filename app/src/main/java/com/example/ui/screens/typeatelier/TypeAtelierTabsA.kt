package com.example.ui.screens.typeatelier

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.ComponentInstance
import com.example.domain.model.ContourBooleanOp
import com.example.domain.model.GlyphContour
import com.example.domain.model.GlyphLicenseStatus
import com.example.domain.model.GlyphPoint
import com.example.domain.model.ScriptoriumTool
import com.example.domain.model.TypeAtelierLibraryState
import com.example.domain.model.TypeAtelierProject
import com.example.domain.model.TypeProjectMode
import com.example.domain.typeatelier.SvgPathImporter
import com.example.domain.typeatelier.TypeAtelierEngine
import com.example.ui.components.ArmedActionButton
import com.example.ui.theme.LocalActiveWardrobe
import com.example.ui.theme.LocalVestiaryTypography
import com.example.domain.model.TypographyRole
import kotlin.math.roundToInt

/**
 * M5.1 (Genesis), M5.2 (Scriptorium Vector Editor), and M5.3 (Anatomy of Form / Linked Components).
 */
@Composable
internal fun GenesisTabContent(
  library: TypeAtelierLibraryState,
  project: TypeAtelierProject,
  onSelectProject: (String) -> Unit,
  onCreateProject: (familyName: String, styleName: String, mode: TypeProjectMode, targetWord: String) -> Unit,
  onUpdateProject: (TypeAtelierProject) -> Unit,
) {
  val wc = LocalActiveWardrobe.current.colors
  val typeRoles = LocalVestiaryTypography.current

  var newFamily by remember { mutableStateOf("") }
  var newStyle by remember { mutableStateOf("Regular") }
  var newWord by remember { mutableStateOf("CALLILATHE") }
  var newMode by remember { mutableStateOf(TypeProjectMode.TITLE_CUT) }

  Surface(
    color = Color(wc.panel),
    border = BorderStroke(1.dp, Color(wc.line)),
    shape = RoundedCornerShape(3.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text("PROJECTS", style = typeRoles.style(TypographyRole.HEADING), color = Color(wc.textPrimary))
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        library.projects.forEach { p ->
          ArmedActionButton(
            label = p.familyName.uppercase(),
            selected = p.id == project.id,
            onClick = { onSelectProject(p.id) },
          )
        }
      }
      Text("CREATE NEW TYPEFACE STUDY", style = typeRoles.style(TypographyRole.ANNOTATION), color = Color(wc.textSecondary))
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TypeProjectMode.entries.forEach { m ->
          ArmedActionButton(
            label = m.label.uppercase(),
            selected = m == newMode,
            onClick = { newMode = m },
          )
        }
      }
      AtelierInputRow("Family", newFamily, { newFamily = it }, "e.g. Nocturne Cut")
      AtelierInputRow("Style", newStyle, { newStyle = it }, "Regular")
      if (newMode == TypeProjectMode.TITLE_CUT) {
        AtelierInputRow("Title Word", newWord, { newWord = it }, "CALLILATHE")
      }
      ArmedActionButton(
        label = "CREATE PROJECT",
        onClick = {
          onCreateProject(newFamily.ifBlank { "New Study" }, newStyle.ifBlank { "Regular" }, newMode, newWord)
          newFamily = ""
        },
        testTag = "genesis_create_project_button",
      )
    }
  }

  Surface(
    color = Color(wc.panel),
    border = BorderStroke(1.dp, Color(wc.line)),
    shape = RoundedCornerShape(3.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      val m = project.metrics
      Text("FONT METRICS (UPM ${m.unitsPerEm})", style = typeRoles.style(TypographyRole.HEADING), color = Color(wc.textPrimary))
      MetricSlider("Cap Height", m.capHeight.toFloat(), 500f..850f) { v ->
        onUpdateProject(project.copy(metrics = m.copy(capHeight = v.roundToInt())))
      }
      MetricSlider("x-Height", m.xHeight.toFloat(), 320f..680f) { v ->
        onUpdateProject(project.copy(metrics = m.copy(xHeight = v.roundToInt())))
      }
      MetricSlider("Ascender", m.ascender.toFloat(), 650f..950f) { v ->
        onUpdateProject(project.copy(metrics = m.copy(ascender = v.roundToInt())))
      }
      MetricSlider("Descender", m.descender.toFloat(), -350f..-80f) { v ->
        onUpdateProject(project.copy(metrics = m.copy(descender = v.roundToInt())))
      }
      MetricSlider("Overshoot", m.overshoot.toFloat(), 0f..40f) { v ->
        onUpdateProject(project.copy(metrics = m.copy(overshoot = v.roundToInt())))
      }
    }
  }
}

@Composable
internal fun ScriptoriumTabContent(
  project: TypeAtelierProject,
  selectedGlyphKey: String?,
  onUpdateProject: (TypeAtelierProject) -> Unit,
) {
  val wc = LocalActiveWardrobe.current.colors
  val typeRoles = LocalVestiaryTypography.current
  val glyph = project.glyphs.firstOrNull { it.key == selectedGlyphKey } ?: return

  var tool by remember { mutableStateOf(ScriptoriumTool.SELECT_NODE) }
  var zoom by remember { mutableFloatStateOf(1.0f) }
  var panX by remember { mutableFloatStateOf(0f) }
  var panY by remember { mutableFloatStateOf(0f) }
  var snapGrid by remember { mutableStateOf(true) }
  var svgDraft by remember { mutableStateOf("") }
  var svgMessage by remember { mutableStateOf<String?>(null) }

  val effectiveContours =
    remember(glyph, project.components, project.metamorphosis) {
      TypeAtelierEngine.resolveEffectiveContours(glyph, project.components, project.metamorphosis)
    }

  Surface(
    color = Color(wc.panel),
    border = BorderStroke(1.dp, Color(wc.line)),
    shape = RoundedCornerShape(3.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ScriptoriumTool.entries.forEach { t ->
          ArmedActionButton(label = t.label.uppercase(), selected = tool == t, onClick = { tool = t })
        }
        ArmedActionButton(
          label = if (snapGrid) "SNAP: ON" else "SNAP: OFF",
          selected = snapGrid,
          onClick = { snapGrid = !snapGrid },
        )
      }

      // Fixed vector canvas with deep zoom/pan and metric guidelines
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(290.dp)
            .background(Color(wc.stage), RoundedCornerShape(2.dp))
            .border(1.dp, Color(wc.line), RoundedCornerShape(2.dp))
            .pointerInput(tool) {
              detectDragGestures { change, dragAmount ->
                change.consume()
                if (tool == ScriptoriumTool.TRANSFORM) {
                  val dx = if (snapGrid) TypeAtelierEngine.snapValue(dragAmount.x * 2f / zoom, 10f) else dragAmount.x * 2f / zoom
                  val dy = if (snapGrid) TypeAtelierEngine.snapValue(-dragAmount.y * 2f / zoom, 10f) else -dragAmount.y * 2f / zoom
                  val nextContours = glyph.contours.map { TypeAtelierEngine.translateContour(it, dx, dy) }
                  val nextGlyphs = project.glyphs.map { if (it.key == glyph.key) it.copy(contours = nextContours) else it }
                  onUpdateProject(project.copy(glyphs = nextGlyphs))
                } else {
                  panX += dragAmount.x
                  panY += dragAmount.y
                }
              }
            }
            .testTag("scriptorium_canvas"),
      ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(290.dp)) {
          val baseScale = (size.height * 0.58f / project.metrics.unitsPerEm.toFloat().coerceAtLeast(500f)) * zoom
          val originX = size.width * 0.24f + panX
          val baselineY = size.height * 0.72f + panY

          fun gy(fontY: Float) = baselineY - fontY * baseScale
          fun gx(fontX: Float) = originX + fontX * baseScale

          val guideColor = Color(wc.line).copy(alpha = 0.75f)
          // Metric guides: ascender, capHeight, xHeight, baseline, descender, overshoot
          listOf(
            project.metrics.ascender,
            project.metrics.capHeight,
            project.metrics.xHeight,
            0,
            project.metrics.descender,
          ).forEach { y ->
            val sy = gy(y.toFloat())
            drawLine(
              color = if (y == 0) Color(wc.active).copy(alpha = 0.75f) else guideColor,
              start = Offset(0f, sy),
              end = Offset(size.width, sy),
              strokeWidth = if (y == 0) 2f else 1f,
            )
          }
          // Overshoot band
          val overY = gy((project.metrics.capHeight + project.metrics.overshoot).toFloat())
          drawLine(Color(0xFFD6A860).copy(alpha = 0.45f), Offset(0f, overY), Offset(size.width, overY), 1f)

          // Advance width sidebearing lines
          drawLine(Color(wc.active).copy(alpha = 0.4f), Offset(gx(0f), 0f), Offset(gx(0f), size.height), 1.5f)
          drawLine(Color(wc.active).copy(alpha = 0.4f), Offset(gx(glyph.advanceWidth.toFloat()), 0f), Offset(gx(glyph.advanceWidth.toFloat()), size.height), 1.5f)

          val screenPath =
            TypeAtelierEngine.contoursToScreenPath(
              effectiveContours,
              offsetX = originX,
              offsetY = 0f,
              scale = baseScale,
              baselineScreenY = baselineY,
            ).asComposePath()

          drawPath(screenPath, color = Color(wc.textPrimary).copy(alpha = 0.28f))
          drawPath(screenPath, color = Color(wc.textPrimary), style = Stroke(width = 2.4f))

          // Draw editable contour nodes
          effectiveContours.forEach { c ->
            c.points.forEach { p ->
              drawCircle(
                color = if (p.hasCubicCurve) Color(wc.active) else Color(0xFF9AC8C0),
                radius = 4.2f,
                center = Offset(gx(p.x), gy(p.y)),
              )
            }
          }
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("ZOOM ${(zoom * 100).roundToInt()}%", style = typeRoles.style(TypographyRole.NUMERICAL), color = Color(wc.textSecondary))
        Slider(value = zoom, onValueChange = { zoom = it }, valueRange = 0.6f..6.0f, modifier = Modifier.weight(1f))
        ArmedActionButton(label = "RESET VIEW", onClick = { zoom = 1f; panX = 0f; panY = 0f })
      }

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        ContourBooleanOp.entries.forEach { op ->
          ArmedActionButton(
            label = "BOOL: ${op.label.uppercase()}",
            onClick = {
              if (glyph.contours.size >= 2) {
                val merged = TypeAtelierEngine.booleanOp(listOf(glyph.contours[0]), listOf(glyph.contours[1]), op)
                val nextGlyphs = project.glyphs.map {
                  if (it.key == glyph.key) it.copy(contours = merged + glyph.contours.drop(2)) else it
                }
                onUpdateProject(project.copy(glyphs = nextGlyphs))
              }
            },
          )
        }
        ArmedActionButton(
          label = "ADD SPUR",
          onClick = {
            val spur =
              GlyphContour(
                points = listOf(
                  GlyphPoint(x = 120f, y = 320f),
                  GlyphPoint(x = 160f, y = 380f),
                  GlyphPoint(x = 200f, y = 320f),
                  GlyphPoint(x = 160f, y = 260f),
                ),
                closed = true,
              )
            val nextGlyphs = project.glyphs.map { if (it.key == glyph.key) it.copy(contours = it.contours + spur) else it }
            onUpdateProject(project.copy(glyphs = nextGlyphs))
          },
        )
      }

      // Safe license tagging
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("LICENSE:", style = typeRoles.style(TypographyRole.NUMERICAL), color = Color(wc.textSecondary))
        GlyphLicenseStatus.entries.forEach { status ->
          ArmedActionButton(
            label = status.name,
            selected = glyph.licenseStatus == status,
            onClick = {
              val nextGlyphs = project.glyphs.map { if (it.key == glyph.key) it.copy(licenseStatus = status) else it }
              onUpdateProject(project.copy(glyphs = nextGlyphs))
            },
          )
        }
      }

      // Safe bounded SVG path import
      AtelierInputRow("SVG Path d=", svgDraft, { svgDraft = it }, "M 60 0 L 140 720 L 220 0 Z")
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        ArmedActionButton(
          label = "IMPORT SVG CONTOUR",
          onClick = {
            val res = SvgPathImporter.parseSvgPath(svgDraft, capHeight = project.metrics.capHeight.toFloat())
            if (res.error != null) {
              svgMessage = "Rejected: ${res.error}"
            } else {
              val nextGlyphs = project.glyphs.map {
                if (it.key == glyph.key) it.copy(contours = it.contours + res.contours) else it
              }
              onUpdateProject(project.copy(glyphs = nextGlyphs))
              svgMessage = "Imported ${res.contours.size} contour(s)."
              svgDraft = ""
            }
          },
          testTag = "scriptorium_svg_import_button",
        )
        svgMessage?.let {
          Text(it, style = typeRoles.style(TypographyRole.ANNOTATION), color = Color(wc.textSecondary))
        }
      }
    }
  }
}

@Composable
internal fun ComponentsTabContent(
  project: TypeAtelierProject,
  selectedGlyphKey: String?,
  onUpdateProject: (TypeAtelierProject) -> Unit,
) {
  val wc = LocalActiveWardrobe.current.colors
  val typeRoles = LocalVestiaryTypography.current
  val glyph = project.glyphs.firstOrNull { it.key == selectedGlyphKey } ?: return

  var search by remember { mutableStateOf("") }
  val filteredComps =
    remember(project.components, search) {
      val q = search.trim().lowercase()
      project.components.filter {
        q.isEmpty() || it.name.lowercase().contains(q) || it.tags.any { t -> t.lowercase().contains(q) }
      }
    }

  Surface(
    color = Color(wc.panel),
    border = BorderStroke(1.dp, Color(wc.line)),
    shape = RoundedCornerShape(3.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text("REUSABLE COMPONENT LIBRARY", style = typeRoles.style(TypographyRole.HEADING), color = Color(wc.textPrimary))
      AtelierInputRow("Search", search, { search = it }, "stem, serif, crossbar...")

      filteredComps.forEach { comp ->
        val usedCount = project.glyphs.sumOf { g -> g.components.count { it.componentId == comp.id && !it.detachedFromLink } }
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .background(Color(wc.stage), RoundedCornerShape(2.dp))
              .border(1.dp, Color(wc.line).copy(alpha = 0.6f), RoundedCornerShape(2.dp))
              .padding(8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(comp.name, style = typeRoles.style(TypographyRole.BODY), color = Color(wc.textPrimary))
            Text(
              "${comp.category.label} · $usedCount linked occurrence(s)",
              style = typeRoles.style(TypographyRole.NUMERICAL),
              color = Color(wc.textSecondary),
            )
          }
          ArmedActionButton(
            label = "WIDEN +12",
            onClick = {
              val nextComps =
                project.components.map { c ->
                  if (c.id == comp.id) {
                    c.copy(contours = c.contours.map { ct ->
                      ct.copy(points = ct.points.mapIndexed { i, p -> if (i >= 2) p.copy(x = p.x + 12f) else p })
                    })
                  } else c
                }
              onUpdateProject(project.copy(components = nextComps))
            },
            testTag = "comp_widen_${comp.id}",
          )
          ArmedActionButton(
            label = "+ PLACE",
            onClick = {
              val inst = ComponentInstance(componentId = comp.id, offsetX = 120f, offsetY = 0f)
              val nextGlyphs = project.glyphs.map { if (it.key == glyph.key) it.copy(components = it.components + inst) else it }
              onUpdateProject(project.copy(glyphs = nextGlyphs))
            },
          )
        }
      }
    }
  }

  Surface(
    color = Color(wc.panel),
    border = BorderStroke(1.dp, Color(wc.line)),
    shape = RoundedCornerShape(3.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text("INSTANCES IN '${glyph.glyphName}'", style = typeRoles.style(TypographyRole.HEADING), color = Color(wc.textPrimary))
      if (glyph.components.isEmpty()) {
        Text("No components placed in this glyph.", style = typeRoles.style(TypographyRole.ANNOTATION), color = Color(wc.textSecondary))
      } else {
        glyph.components.forEach { inst ->
          val parentName = project.components.firstOrNull { it.id == inst.componentId }?.name ?: inst.componentId
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .background(Color(wc.stage), RoundedCornerShape(2.dp))
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                if (inst.detachedFromLink) "$parentName (DETACHED)" else "$parentName (LINKED)",
                style = typeRoles.style(TypographyRole.BODY),
                color = if (inst.detachedFromLink) Color(0xFFD6A860) else Color(wc.textPrimary),
              )
              Text(
                "x=${inst.offsetX.roundToInt()} y=${inst.offsetY.roundToInt()} s=${"%.2f".format(inst.scaleX)}",
                style = typeRoles.style(TypographyRole.NUMERICAL),
                color = Color(wc.textSecondary),
              )
            }
            if (!inst.detachedFromLink) {
              ArmedActionButton(
                label = "DETACH",
                onClick = {
                  val updatedGlyph = TypeAtelierEngine.detachComponentInstance(glyph, inst.instanceId, project.components)
                  val nextGlyphs = project.glyphs.map { if (it.key == glyph.key) updatedGlyph else it }
                  onUpdateProject(project.copy(glyphs = nextGlyphs))
                },
              )
            }
            ArmedActionButton(
              label = "FLIP X",
              onClick = {
                val nextGlyphs = project.glyphs.map { g ->
                  if (g.key == glyph.key) {
                    g.copy(components = g.components.map { if (it.instanceId == inst.instanceId) it.copy(flipX = !it.flipX) else it })
                  } else g
                }
                onUpdateProject(project.copy(glyphs = nextGlyphs))
              },
            )
          }
        }
      }
    }
  }
}

@Composable
internal fun AtelierInputRow(
  label: String,
  value: String,
  onChange: (String) -> Unit,
  placeholder: String,
) {
  val wc = LocalActiveWardrobe.current.colors
  val typeRoles = LocalVestiaryTypography.current
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(label, style = typeRoles.style(TypographyRole.ANNOTATION), color = Color(wc.textSecondary))
    BasicTextField(
      value = value,
      onValueChange = onChange,
      singleLine = true,
      cursorBrush = SolidColor(Color(wc.active)),
      textStyle = typeRoles.style(TypographyRole.BODY).copy(color = Color(wc.textPrimary)),
      modifier =
        Modifier
          .weight(1f)
          .background(Color(wc.stage), RoundedCornerShape(3.dp))
          .border(1.dp, Color(wc.line), RoundedCornerShape(3.dp))
          .padding(horizontal = 8.dp, vertical = 8.dp),
      decorationBox = { inner ->
        if (value.isEmpty()) Text(placeholder, style = typeRoles.style(TypographyRole.ANNOTATION), color = Color(wc.textSecondary).copy(alpha = 0.6f))
        inner()
      },
    )
  }
}

@Composable
internal fun MetricSlider(
  label: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  onChange: (Float) -> Unit,
) {
  val wc = LocalActiveWardrobe.current.colors
  val typeRoles = LocalVestiaryTypography.current
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Text("$label: ${value.roundToInt()}", style = typeRoles.style(TypographyRole.NUMERICAL), color = Color(wc.textSecondary))
    Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.weight(1f))
  }
}
