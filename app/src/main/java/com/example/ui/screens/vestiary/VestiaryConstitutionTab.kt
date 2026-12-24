package com.example.ui.screens.vestiary

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.FontEntity
import com.example.domain.dsp.ColorLabEngine
import com.example.domain.model.ChamberKey
import com.example.domain.model.ChamberOverride
import com.example.domain.model.CounterpointMode
import com.example.domain.model.SemanticColorTokens
import com.example.domain.model.TypographyRole
import com.example.domain.model.TypographyRoleSpec
import com.example.domain.model.Wardrobe
import com.example.domain.vestiary.VestiaryEngine
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.ParameterSliderRow
import com.example.ui.components.SectionLabel
import com.example.ui.theme.BodoniModaFamily
import com.example.ui.theme.DmMonoFamily
import com.example.ui.theme.DmSansFamily
import com.example.ui.theme.LocalVestiaryAssetBitmap
import com.example.ui.theme.LocalVestiaryTypeface
import com.example.ui.theme.resolveVestiaryFontFamily
import kotlin.math.roundToInt

/**
 * M2.1 — The Constitution:
 * 9 independent typography roles (reusing imported fonts + batch import + variable axes + live specimen),
 * semantic color tokens (HEX/RGB/HSL, locks, image palette derivation, textured contrast audit + substitute),
 * gradients, and chamber-level overrides.
 */
@Composable
fun VestiaryConstitutionTab(
  wardrobe: Wardrobe,
  fonts: List<FontEntity>,
  isProtected: Boolean,
  onMutateWardrobe: (String, (Wardrobe) -> Wardrobe) -> Unit,
  onImportFontUris: (List<Uri>) -> Unit,
  onExtractPhotoPalette: (Uri, (List<Int>) -> Unit) -> Unit,
  onImportImageToVestiary: (Uri, (String, String) -> Unit) -> Unit = { _, _ -> },
  onDuplicateFirst: () -> Unit,
  onGenerateCounterpoint: (CounterpointMode) -> Unit = {},
) {
  val c = wardrobe.colors
  val typefaceResolver = LocalVestiaryTypeface.current
  val bitmapResolver = LocalVestiaryAssetBitmap.current
  var selectedRoleKey by remember { mutableStateOf("accentPrimary") }
  var hexDraft by remember(selectedRoleKey, wardrobe.colors.getByRole(selectedRoleKey)) {
    mutableStateOf(VestiaryEngine.formatColorHex(wardrobe.colors.getByRole(selectedRoleKey)))
  }
  var selectedTypeRole by remember { mutableStateOf(TypographyRole.CHAMBER_TITLE) }
  var fontSearch by remember { mutableStateOf("") }
  var selectedChamber by remember { mutableStateOf(ChamberKey.WORKSTATION) }
  var sampledPhotoColors by remember { mutableStateOf<List<Int>>(emptyList()) }
  var loupeBitmapSha by remember { mutableStateOf<String?>(null) }

  val fontBatchLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
    if (uris.isNotEmpty()) onImportFontUris(uris)
  }
  val photoPaletteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) onExtractPhotoPalette(uri) { colors -> sampledPhotoColors = colors }
  }
  val loupeImageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) {
      onImportImageToVestiary(uri) { sha, _ -> loupeBitmapSha = sha }
    }
  }

  val contrastItems = remember(wardrobe.colors, wardrobe.textures) { VestiaryEngine.auditWardrobeContrast(wardrobe) }
  val selectedColor = c.getByRole(selectedRoleKey)
  val hsl = remember(selectedColor) { ColorLabEngine.rgbToHsl(selectedColor) }
  val rgbR = android.graphics.Color.red(selectedColor)
  val rgbG = android.graphics.Color.green(selectedColor)
  val rgbB = android.graphics.Color.blue(selectedColor)
  val isColorLocked = selectedRoleKey in c.lockedRoles

  val filteredFonts = remember(fonts, fontSearch) {
    val q = fontSearch.trim().lowercase()
    if (q.isEmpty()) fonts.take(24)
    else fonts.filter { it.familyName.lowercase().contains(q) || it.styleName.lowercase().contains(q) || it.fileName.lowercase().contains(q) }.take(24)
  }

  Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    if (isProtected) {
      Surface(
        color = Color(c.warning).copy(alpha = 0.14f),
        border = BorderStroke(1.dp, Color(c.warning)),
        shape = RoundedCornerShape(3.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = "Armed Elegance is protected as the reset identity.",
            fontFamily = DmMonoFamily,
            fontSize = 10.sp,
            color = Color(c.textPrimary),
            modifier = Modifier.weight(1f),
          )
          ArmedActionButton(label = "DUPLICATE", onClick = onDuplicateFirst, testTag = "vestiary_duplicate_protected")
        }
      }
    }

    // ── Semantic Color Tokens ──
    SectionLabel("SEMANTIC COLOR TOKENS · M2.1")
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      SemanticColorTokens.EDITABLE_ROLES.forEach { (key, label) ->
        val roleColor = Color(c.getByRole(key))
        val active = selectedRoleKey == key
        val locked = key in c.lockedRoles
        Surface(
          onClick = { selectedRoleKey = key },
          shape = RoundedCornerShape(3.dp),
          color = if (active) Color(c.panelElevated) else Color(c.panel),
          border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) Color(c.accentPrimary) else Color(c.line)),
          modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("vestiary_role_$key"),
        ) {
          Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(16.dp).background(roleColor, RoundedCornerShape(2.dp)).border(1.dp, Color(c.line), RoundedCornerShape(2.dp)))
            Spacer(Modifier.width(6.dp))
            Text((if (locked) "🔒 " else "") + label, fontFamily = DmMonoFamily, fontSize = 10.sp, color = Color(c.textPrimary))
          }
        }
      }
    }

    Surface(
      color = Color(c.panel),
      border = BorderStroke(1.dp, Color(c.line)),
      shape = RoundedCornerShape(3.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Box(modifier = Modifier.size(32.dp).background(Color(selectedColor), RoundedCornerShape(3.dp)).border(1.dp, Color(c.line), RoundedCornerShape(3.dp)))
          OutlinedTextField(
            value = hexDraft,
            onValueChange = { raw ->
              hexDraft = raw
              val parsed = VestiaryEngine.parseColorInput(raw)
              if (parsed != null && !isProtected && !isColorLocked) {
                onMutateWardrobe("Color $selectedRoleKey") { w -> w.copy(colors = w.colors.withRole(selectedRoleKey, parsed)) }
              }
            },
            label = { Text("HEX", fontFamily = DmMonoFamily, fontSize = 9.sp) },
            singleLine = true,
            enabled = !isProtected && !isColorLocked,
            modifier = Modifier.weight(1f).testTag("vestiary_hex_input"),
          )
          ArmedActionButton(
            label = if (isColorLocked) "LOCKED" else "LOCK",
            selected = isColorLocked,
            enabled = !isProtected,
            onClick = {
              onMutateWardrobe("Lock $selectedRoleKey") { w ->
                val next = if (isColorLocked) w.colors.lockedRoles - selectedRoleKey else w.colors.lockedRoles + selectedRoleKey
                w.copy(colors = w.colors.copy(lockedRoles = next))
              }
            },
            testTag = "vestiary_lock_color_role",
          )
        }

        // RGB / HSL Precision Sliders
        ParameterSliderRow("RED (RGB)", rgbR.toFloat(), 0f..255f, "$rgbR", onValueChange = { v ->
          if (!isProtected && !isColorLocked) {
            val next = android.graphics.Color.argb(255, v.roundToInt(), rgbG, rgbB)
            onMutateWardrobe("RGB R") { it.copy(colors = it.colors.withRole(selectedRoleKey, next)) }
          }
        })
        ParameterSliderRow("GREEN (RGB)", rgbG.toFloat(), 0f..255f, "$rgbG", onValueChange = { v ->
          if (!isProtected && !isColorLocked) {
            val next = android.graphics.Color.argb(255, rgbR, v.roundToInt(), rgbB)
            onMutateWardrobe("RGB G") { it.copy(colors = it.colors.withRole(selectedRoleKey, next)) }
          }
        })
        ParameterSliderRow("BLUE (RGB)", rgbB.toFloat(), 0f..255f, "$rgbB", onValueChange = { v ->
          if (!isProtected && !isColorLocked) {
            val next = android.graphics.Color.argb(255, rgbR, rgbG, v.roundToInt())
            onMutateWardrobe("RGB B") { it.copy(colors = it.colors.withRole(selectedRoleKey, next)) }
          }
        })
        ParameterSliderRow("HUE (HSL)", hsl[0], 0f..360f, "${hsl[0].roundToInt()}°", onValueChange = { v ->
          if (!isProtected && !isColorLocked) {
            val next = ColorLabEngine.hslToArgb(v, hsl[1], hsl[2])
            onMutateWardrobe("HSL H") { it.copy(colors = it.colors.withRole(selectedRoleKey, next)) }
          }
        })
        ParameterSliderRow("SATURATION (HSL)", hsl[1] * 100f, 0f..100f, "${(hsl[1] * 100f).roundToInt()}%", onValueChange = { v ->
          if (!isProtected && !isColorLocked) {
            val next = ColorLabEngine.hslToArgb(hsl[0], v / 100f, hsl[2])
            onMutateWardrobe("HSL S") { it.copy(colors = it.colors.withRole(selectedRoleKey, next)) }
          }
        })
        ParameterSliderRow("LIGHTNESS (HSL)", hsl[2] * 100f, 0f..100f, "${(hsl[2] * 100f).roundToInt()}%", onValueChange = { v ->
          if (!isProtected && !isColorLocked) {
            val next = ColorLabEngine.hslToArgb(hsl[0], hsl[1], v / 100f)
            onMutateWardrobe("HSL L") { it.copy(colors = it.colors.withRole(selectedRoleKey, next)) }
          }
        })

        // Image-derived palette extraction & precision pixel loupe
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          ArmedActionButton(
            label = "SAMPLE FROM PHOTO",
            onClick = { photoPaletteLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            testTag = "vestiary_sample_photo_button",
          )
          ArmedActionButton(
            label = "PIXEL LOUPE",
            enabled = !isProtected && !isColorLocked,
            onClick = { loupeImageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            testTag = "vestiary_open_loupe_button",
          )
        }
        val activeLoupeBmp = remember(loupeBitmapSha) { loupeBitmapSha?.let { bitmapResolver(it) } }
        if (activeLoupeBmp != null) {
          val roleLabel = SemanticColorTokens.EDITABLE_ROLES.firstOrNull { it.first == selectedRoleKey }?.second?.uppercase() ?: selectedRoleKey.uppercase()
          VestiaryColorLoupeDialog(
            bitmap = activeLoupeBmp,
            targetRoleLabel = roleLabel,
            onDismiss = { loupeBitmapSha = null },
            onPickColor = { argb ->
              if (!isProtected && !isColorLocked) {
                onMutateWardrobe("Loupe $selectedRoleKey") { it.copy(colors = it.colors.withRole(selectedRoleKey, argb)) }
              }
              loupeBitmapSha = null
            },
          )
        }
        if (sampledPhotoColors.isNotEmpty()) {
          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            sampledPhotoColors.forEach { argb ->
              Surface(
                onClick = {
                  if (!isProtected && !isColorLocked) {
                    onMutateWardrobe("Sampled swatch") { it.copy(colors = it.colors.withRole(selectedRoleKey, argb)) }
                  }
                },
                shape = RoundedCornerShape(3.dp),
                color = Color(argb),
                border = BorderStroke(1.dp, Color(c.line)),
                modifier = Modifier.size(48.dp),
              ) {}
            }
          }
        }
      }
    }

    // Backdrop & Panel Gradients + Scale/Contrast
    Surface(
      color = Color(c.panel),
      border = BorderStroke(1.dp, Color(c.line)),
      shape = RoundedCornerShape(3.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Backdrop Gradient", fontFamily = DmSansFamily, fontSize = 13.sp, color = Color(c.textPrimary))
            Text("Uses Background → Surround tokens", fontFamily = DmMonoFamily, fontSize = 10.sp, color = Color(c.textSecondary))
          }
          Switch(
            checked = wardrobe.backdropGradient.enabled,
            enabled = !isProtected,
            onCheckedChange = { en ->
              onMutateWardrobe("Backdrop gradient") { w ->
                w.copy(backdropGradient = w.backdropGradient.copy(enabled = en, startArgb = w.colors.background, endArgb = w.colors.surround))
              }
            },
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Panel Gradient", fontFamily = DmSansFamily, fontSize = 13.sp, color = Color(c.textPrimary))
            Text("Uses Panel → Panel Elevated tokens", fontFamily = DmMonoFamily, fontSize = 10.sp, color = Color(c.textSecondary))
          }
          Switch(
            checked = wardrobe.panelGradient.enabled,
            enabled = !isProtected,
            onCheckedChange = { en ->
              onMutateWardrobe("Panel gradient") { w ->
                w.copy(panelGradient = w.panelGradient.copy(enabled = en, startArgb = w.colors.panel, endArgb = w.colors.panelElevated))
              }
            },
          )
        }
        ParameterSliderRow(
          label = "GRADIENT ANGLE",
          value = wardrobe.backdropGradient.angleDeg,
          range = 0f..360f,
          valueText = "${wardrobe.backdropGradient.angleDeg.roundToInt()}°",
          onValueChange = { deg ->
            if (!isProtected) onMutateWardrobe("Gradient angle") { w ->
              w.copy(
                backdropGradient = w.backdropGradient.copy(angleDeg = deg),
                panelGradient = w.panelGradient.copy(angleDeg = deg),
              )
            }
          },
        )
        ParameterSliderRow(
          label = "WARDROBE TYPE SCALE",
          value = wardrobe.uiTypeScale * 100f,
          range = 85f..130f,
          valueText = "${(wardrobe.uiTypeScale * 100f).roundToInt()}%",
          onValueChange = { v ->
            if (!isProtected) onMutateWardrobe("Type scale") { it.copy(uiTypeScale = v / 100f) }
          },
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text("High Contrast Hairlines", fontFamily = DmSansFamily, fontSize = 12.sp, color = Color(c.textPrimary), modifier = Modifier.weight(1f))
          Switch(
            checked = wardrobe.highContrast,
            enabled = !isProtected,
            onCheckedChange = { v -> onMutateWardrobe("High contrast") { it.copy(highContrast = v) } },
          )
        }
      }
    }

    // Counterpoint Generator
    SectionLabel("COUNTERPOINT · HARMONY & POLARITY PAIRS")
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      CounterpointMode.entries.forEach { mode ->
        ArmedActionButton(
          label = mode.label.uppercase(),
          onClick = { onGenerateCounterpoint(mode) },
          testTag = "vestiary_counterpoint_${mode.name.lowercase()}",
        )
      }
    }

    // Live WCAG Contrast Audit over Textured Surfaces
    SectionLabel("CONTRAST AUDIT (OVER TEXTURED SURFACES)")
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      contrastItems.forEach { item ->
        val badgeColor = if (item.passesAA) Color(c.success) else if (item.passesAALarge) Color(c.warning) else Color(c.danger)
        Row(
          modifier = Modifier.fillMaxWidth().background(Color(c.panel), RoundedCornerShape(3.dp)).border(1.dp, Color(c.line), RoundedCornerShape(3.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(item.pairName, fontFamily = DmSansFamily, fontSize = 11.sp, color = Color(c.textPrimary))
            Text("${String.format(java.util.Locale.US, "%.2f", item.ratio)}:1 · ${if (item.passesAA) "PASS AA" else if (item.passesAALarge) "LARGE ONLY" else "FAIL"}", fontFamily = DmMonoFamily, fontSize = 10.sp, color = badgeColor)
          }
          if (!item.passesAA && item.suggestedForegroundArgb != null && !isProtected) {
            ArmedActionButton(
              label = "FIX",
              onClick = {
                val targetKey = when {
                  item.pairName.startsWith("Primary Text") -> "textPrimary"
                  item.pairName.startsWith("Secondary Text") -> "textSecondary"
                  item.pairName.startsWith("On Accent") -> "onAccent"
                  item.pairName.startsWith("Accent") -> "accentPrimary"
                  item.pairName.startsWith("Danger") -> "danger"
                  else -> "textPrimary"
                }
                onMutateWardrobe("Readable substitute") { w ->
                  w.copy(colors = w.colors.withRole(targetKey, item.suggestedForegroundArgb))
                }
              },
            )
          }
        }
      }
    }

    // ── 9 Typography Roles ──
    SectionLabel("TYPOGRAPHY ROLES (9 INDEPENDENT)")
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      TypographyRole.entries.forEach { role ->
        ArmedActionButton(
          label = role.label.uppercase(),
          selected = selectedTypeRole == role,
          onClick = { selectedTypeRole = role },
          testTag = "vestiary_type_role_${role.name.lowercase()}",
        )
      }
    }

    val typeSpec = wardrobe.typography[selectedTypeRole] ?: TypographyRoleSpec(bundledFamily = selectedTypeRole.defaultFamily, fontSizeSp = selectedTypeRole.defaultSizeSp)
    val resolvedFam = resolveVestiaryFontFamily(typeSpec, DmSansFamily, typefaceResolver)
    val hasMissingFont = !typeSpec.fontSha256.isNullOrBlank() && typefaceResolver(typeSpec.fontSha256) == null

    Surface(
      color = Color(c.panel),
      border = BorderStroke(1.dp, Color(c.line)),
      shape = RoundedCornerShape(3.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = if (typeSpec.uppercase) "CALLILATHE · SPECIMEN 018" else "Callilathe · Specimen 018",
          fontFamily = resolvedFam,
          fontSize = typeSpec.fontSizeSp.coerceIn(10f, 36f).sp,
          letterSpacing = typeSpec.letterSpacingSp.sp,
          fontStyle = if (typeSpec.italic) FontStyle.Italic else FontStyle.Normal,
          fontWeight = if (typeSpec.weight >= 600f) FontWeight.SemiBold else FontWeight.Normal,
          color = Color(c.textPrimary),
        )
        if (hasMissingFont) {
          Text("Referenced font missing — safe fallback (${typeSpec.bundledFamily}) active.", fontFamily = DmMonoFamily, fontSize = 10.sp, color = Color(c.warning))
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf("bodoni_moda" to "Bodoni", "dm_sans" to "DM Sans", "dm_mono" to "DM Mono", "serif" to "Serif", "sans" to "Sans", "monospace" to "Mono").forEach { (id, label) ->
            ArmedActionButton(
              label = label.uppercase(),
              selected = typeSpec.fontSha256 == null && typeSpec.bundledFamily == id,
              enabled = !isProtected,
              onClick = {
                onMutateWardrobe("Font family") { w ->
                  val cur = w.typography[selectedTypeRole] ?: typeSpec
                  w.copy(typography = w.typography + (selectedTypeRole to cur.copy(fontSha256 = null, bundledFamily = id)))
                }
              },
            )
          }
        }
        ParameterSliderRow("SIZE (SP)", typeSpec.fontSizeSp, 8f..48f, "${typeSpec.fontSizeSp.roundToInt()}sp", onValueChange = { v ->
          if (!isProtected) onMutateWardrobe("Font size") { w -> w.copy(typography = w.typography + (selectedTypeRole to typeSpec.copy(fontSizeSp = v))) }
        })
        ParameterSliderRow("TRACKING (SP)", typeSpec.letterSpacingSp, -0.5f..6f, String.format(java.util.Locale.US, "%.1f", typeSpec.letterSpacingSp), onValueChange = { v ->
          if (!isProtected) onMutateWardrobe("Tracking") { w -> w.copy(typography = w.typography + (selectedTypeRole to typeSpec.copy(letterSpacingSp = v))) }
        })
        ParameterSliderRow("WEIGHT AXIS (WGHT)", typeSpec.weight, 100f..900f, "${typeSpec.weight.roundToInt()}", onValueChange = { v ->
          if (!isProtected) onMutateWardrobe("Weight axis") { w -> w.copy(typography = w.typography + (selectedTypeRole to typeSpec.copy(weight = v))) }
        })
        ParameterSliderRow("LINE HEIGHT", typeSpec.lineHeightMultiplier, 0.9f..2.0f, String.format(java.util.Locale.US, "%.2fx", typeSpec.lineHeightMultiplier), onValueChange = { v ->
          if (!isProtected) onMutateWardrobe("Line height") { w -> w.copy(typography = w.typography + (selectedTypeRole to typeSpec.copy(lineHeightMultiplier = v))) }
        })
        ParameterSliderRow("WIDTH AXIS (WDTH)", typeSpec.width, 75f..125f, "${typeSpec.width.roundToInt()}%", onValueChange = { v ->
          if (!isProtected) onMutateWardrobe("Width axis") { w -> w.copy(typography = w.typography + (selectedTypeRole to typeSpec.copy(width = v))) }
        })
        ParameterSliderRow("OPTICAL SIZE (OPSZ)", typeSpec.opticalSize, 8f..72f, "${typeSpec.opticalSize.roundToInt()}", onValueChange = { v ->
          if (!isProtected) onMutateWardrobe("Optical size") { w -> w.copy(typography = w.typography + (selectedTypeRole to typeSpec.copy(opticalSize = v))) }
        })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ArmedActionButton(
            label = if (typeSpec.uppercase) "✓ UPPERCASE" else "UPPERCASE",
            selected = typeSpec.uppercase,
            enabled = !isProtected,
            onClick = { onMutateWardrobe("Uppercase") { w -> w.copy(typography = w.typography + (selectedTypeRole to typeSpec.copy(uppercase = !typeSpec.uppercase))) } },
          )
          ArmedActionButton(
            label = if (typeSpec.italic) "✓ ITALIC" else "ITALIC",
            selected = typeSpec.italic,
            enabled = !isProtected,
            onClick = { onMutateWardrobe("Italic") { w -> w.copy(typography = w.typography + (selectedTypeRole to typeSpec.copy(italic = !typeSpec.italic))) } },
          )
        }

        // Reuse existing Font Foundry library + batch import
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = fontSearch,
            onValueChange = { fontSearch = it },
            placeholder = { Text("Search ${fonts.size} imported fonts…", fontFamily = DmMonoFamily, fontSize = 10.sp) },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          ArmedActionButton(
            label = "BATCH +",
            onClick = { fontBatchLauncher.launch(arrayOf("*/*")) },
            testTag = "vestiary_batch_import_fonts",
          )
        }
        if (filteredFonts.isNotEmpty()) {
          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            filteredFonts.forEach { fe ->
              ArmedActionButton(
                label = fe.familyName.take(18),
                selected = typeSpec.fontSha256 == fe.sha256,
                enabled = !isProtected,
                onClick = {
                  onMutateWardrobe("Imported font") { w ->
                    w.copy(typography = w.typography + (selectedTypeRole to typeSpec.copy(fontSha256 = fe.sha256)))
                  }
                },
              )
            }
          }
        }
      }
    }

    // ── Chamber-Level Overrides ──
    SectionLabel("CHAMBER OVERRIDES (SEARCH ALIASES PRESERVED)")
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ChamberKey.entries.forEach { ch ->
        ArmedActionButton(
          label = ch.defaultTitle,
          selected = selectedChamber == ch,
          onClick = { selectedChamber = ch },
        )
      }
    }
    val chOv = wardrobe.chamberOverrides[selectedChamber] ?: ChamberOverride()
    OutlinedTextField(
      value = chOv.displayTitle ?: "",
      onValueChange = { title ->
        if (!isProtected) {
          onMutateWardrobe("Chamber title") { w ->
            val next = (w.chamberOverrides[selectedChamber] ?: ChamberOverride()).copy(displayTitle = title.ifBlank { null })
            w.copy(chamberOverrides = w.chamberOverrides + (selectedChamber to next))
          }
        }
      },
      label = { Text("Display title (alias \"${selectedChamber.searchAlias.take(24)}\" preserved)", fontFamily = DmMonoFamily, fontSize = 9.sp) },
      singleLine = true,
      enabled = !isProtected,
      modifier = Modifier.fillMaxWidth().testTag("vestiary_chamber_title_input"),
    )
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ArmedActionButton(
        label = if (chOv.accentOverrideArgb != null) "CLEAR ACCENT" else "ACCENT = ACTIVE",
        selected = chOv.accentOverrideArgb != null,
        enabled = !isProtected,
        onClick = {
          onMutateWardrobe("Chamber accent") { w ->
            val cur = w.chamberOverrides[selectedChamber] ?: ChamberOverride()
            val next = cur.copy(accentOverrideArgb = if (cur.accentOverrideArgb != null) null else selectedColor)
            w.copy(chamberOverrides = w.chamberOverrides + (selectedChamber to next))
          }
        },
      )
      ArmedActionButton(
        label = if (chOv.compactOverride == true) "✓ COMPACT" else "COMPACT",
        selected = chOv.compactOverride == true,
        enabled = !isProtected,
        onClick = {
          onMutateWardrobe("Chamber compact") { w ->
            val cur = w.chamberOverrides[selectedChamber] ?: ChamberOverride()
            val next = cur.copy(compactOverride = if (cur.compactOverride == true) null else true)
            w.copy(chamberOverrides = w.chamberOverrides + (selectedChamber to next))
          }
        },
      )
      if (wardrobe.chamberOverrides.containsKey(selectedChamber)) {
        ArmedActionButton(
          label = "RESET CHAMBER",
          enabled = !isProtected,
          onClick = { onMutateWardrobe("Reset chamber") { w -> w.copy(chamberOverrides = w.chamberOverrides - selectedChamber) } },
        )
      }
    }
  }
}
