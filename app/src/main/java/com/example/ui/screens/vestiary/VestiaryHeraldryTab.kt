package com.example.ui.screens.vestiary

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.VaultAssetEntity
import com.example.domain.model.CustomGlyphOverride
import com.example.domain.model.EmblemMode
import com.example.domain.model.GlyphCollection
import com.example.domain.model.IconStyleMode
import com.example.domain.model.LauncherIconAlias
import com.example.domain.model.SurfaceTextureAssignment
import com.example.domain.model.SurfaceTextureSlot
import com.example.domain.model.TextureTilingMode
import com.example.domain.model.Wardrobe
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.ParameterSliderRow
import com.example.ui.components.SectionLabel
import com.example.ui.theme.ArmedGlyph
import com.example.ui.theme.ArmedGlyphIcon
import com.example.ui.theme.DmMonoFamily
import com.example.ui.theme.DmSansFamily
import com.example.ui.theme.FelinePrimaryMark
import com.example.ui.theme.LocalVestiaryAssetBitmap
import kotlin.math.roundToInt

/**
 * M2.2 — Heraldry & Materiality:
 * Editable Entrance Designer, Custom Glyph Collection & Per-Icon Overrides,
 * Icon Foundry (adaptive preview, monochrome, PNG export, prepackaged alias, pinned shortcut),
 * and Surface Texture Assignment (photo/file/Material Vault/active composition export).
 */
@Composable
fun VestiaryHeraldryTab(
  wardrobe: Wardrobe,
  glyphCollections: List<GlyphCollection> = emptyList(),
  vaultAssets: List<VaultAssetEntity>,
  hasActiveDocument: Boolean,
  isProtected: Boolean,
  onMutateWardrobe: (String, (Wardrobe) -> Wardrobe) -> Unit,
  onImportImageToVestiary: (Uri, (String, String) -> Unit) -> Unit,
  onImportSvgToVestiary: (Uri, (String) -> Unit) -> Unit,
  onUseActiveDocumentAsAsset: ((String) -> Unit) -> Unit,
  onUseVaultAssetInVestiary: (VaultAssetEntity, (String) -> Unit) -> Unit,
  onSaveGlyphCollection: (String) -> Unit = {},
  onApplyGlyphCollection: (String) -> Unit = {},
  onDeleteGlyphCollection: (String) -> Unit = {},
  onExportAdaptiveIconPng: (Uri) -> Unit,
  onRequestPinnedShortcut: (String) -> Unit,
  onApplyLauncherAlias: (LauncherIconAlias) -> Unit,
) {
  val c = wardrobe.colors
  val bitmapResolver = LocalVestiaryAssetBitmap.current
  var selectedSlot by remember { mutableStateOf(SurfaceTextureSlot.BACKDROP) }
  var selectedGlyph by remember { mutableStateOf(ArmedGlyph.TRANSFORM) }
  var pendingImagePurpose by remember { mutableStateOf("texture") }
  var newGlyphColName by remember { mutableStateOf("") }

  val imageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) {
      onImportImageToVestiary(uri) { sha, _ ->
        when (pendingImagePurpose) {
          "emblem" -> onMutateWardrobe("Entrance emblem") { it.copy(entrance = it.entrance.copy(emblemMode = EmblemMode.CUSTOM_IMAGE, emblemAssetSha256 = sha)) }
          "wordmark" -> onMutateWardrobe("Entrance wordmark") { it.copy(entrance = it.entrance.copy(showWordmark = true, wordmarkAssetSha256 = sha)) }
          "entrance_bg" -> onMutateWardrobe("Entrance backdrop") { it.copy(entrance = it.entrance.copy(backdropAssetSha256 = sha)) }
          "icon_fg" -> onMutateWardrobe("Icon foreground") { it.copy(iconFoundry = it.iconFoundry.copy(foregroundAssetSha256 = sha)) }
          "glyph" -> onMutateWardrobe("Glyph ${selectedGlyph.name}") { w ->
            val cur = w.glyphOverrides[selectedGlyph.name] ?: CustomGlyphOverride(selectedGlyph.name)
            w.copy(glyphOverrides = w.glyphOverrides + (selectedGlyph.name to cur.copy(assetSha256 = sha)))
          }
          else -> onMutateWardrobe("Texture ${selectedSlot.label}") { w ->
            val cur = w.textures[selectedSlot] ?: SurfaceTextureAssignment(selectedSlot)
            w.copy(textures = w.textures + (selectedSlot to cur.copy(assetSha256 = sha, sourceLabel = "Imported Image")))
          }
        }
      }
    }
  }
  val svgLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) {
      onImportSvgToVestiary(uri) { sha ->
        onMutateWardrobe("SVG emblem") { it.copy(entrance = it.entrance.copy(emblemMode = EmblemMode.CUSTOM_IMAGE, emblemAssetSha256 = sha)) }
      }
    }
  }
  val exportIconLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
    if (uri != null) onExportAdaptiveIconPng(uri)
  }

  Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    // ── Editable Entrance Designer ──
    SectionLabel("ENTRANCE DESIGNER · M2.2")
    Surface(
      color = Color(c.panel),
      border = BorderStroke(1.dp, Color(c.line)),
      shape = RoundedCornerShape(3.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          EmblemMode.entries.forEach { m ->
            ArmedActionButton(
              label = m.label.uppercase(),
              selected = wardrobe.entrance.emblemMode == m,
              enabled = !isProtected,
              onClick = { onMutateWardrobe("Emblem mode") { it.copy(entrance = it.entrance.copy(emblemMode = m)) } },
            )
          }
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ArmedActionButton(
            label = "EMBLEM PNG",
            enabled = !isProtected,
            onClick = {
              pendingImagePurpose = "emblem"
              imageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
          )
          ArmedActionButton(
            label = "EMBLEM SVG",
            enabled = !isProtected,
            onClick = { svgLauncher.launch(arrayOf("image/svg+xml", "text/xml", "*/*")) },
          )
          ArmedActionButton(
            label = "BACKDROP IMG",
            enabled = !isProtected,
            onClick = {
              pendingImagePurpose = "entrance_bg"
              imageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
          )
          if (hasActiveDocument) {
            ArmedActionButton(
              label = "FROM ARTWORK",
              enabled = !isProtected,
              onClick = {
                onUseActiveDocumentAsAsset { sha ->
                  onMutateWardrobe("Entrance from artwork") { it.copy(entrance = it.entrance.copy(backdropAssetSha256 = sha)) }
                }
              },
            )
          }
        }
        ParameterSliderRow("EMBLEM SCALE", wardrobe.entrance.emblemScale * 100f, 40f..160f, "${(wardrobe.entrance.emblemScale * 100f).roundToInt()}%", onValueChange = { v ->
          if (!isProtected) onMutateWardrobe("Emblem scale") { it.copy(entrance = it.entrance.copy(emblemScale = v / 100f)) }
        })
        ParameterSliderRow("EMBLEM VERTICAL OFFSET", wardrobe.entrance.emblemOffsetYDp, -60f..60f, "${wardrobe.entrance.emblemOffsetYDp.roundToInt()}dp", onValueChange = { v ->
          if (!isProtected) onMutateWardrobe("Emblem offset") { it.copy(entrance = it.entrance.copy(emblemOffsetYDp = v)) }
        })
        OutlinedTextField(
          value = wardrobe.entrance.editionTag,
          onValueChange = { t -> if (!isProtected) onMutateWardrobe("Edition tag") { it.copy(entrance = it.entrance.copy(editionTag = t)) } },
          label = { Text("Edition Tag", fontFamily = DmMonoFamily, fontSize = 9.sp) },
          singleLine = true,
          enabled = !isProtected,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = wardrobe.entrance.tagline,
          onValueChange = { t -> if (!isProtected) onMutateWardrobe("Tagline") { it.copy(entrance = it.entrance.copy(tagline = t)) } },
          label = { Text("Entrance Tagline", fontFamily = DmMonoFamily, fontSize = 9.sp) },
          enabled = !isProtected,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text("Custom Wordmark Text", fontFamily = DmSansFamily, fontSize = 12.sp, color = Color(c.textPrimary), modifier = Modifier.weight(1f))
          Switch(
            checked = wardrobe.entrance.useCustomWordmarkText,
            enabled = !isProtected,
            onCheckedChange = { v -> onMutateWardrobe("Wordmark mode") { it.copy(entrance = it.entrance.copy(useCustomWordmarkText = v)) } },
          )
        }
        if (wardrobe.entrance.useCustomWordmarkText) {
          OutlinedTextField(
            value = wardrobe.entrance.wordmarkText,
            onValueChange = { t -> if (!isProtected) onMutateWardrobe("Wordmark text") { it.copy(entrance = it.entrance.copy(wordmarkText = t)) } },
            label = { Text("Wordmark", fontFamily = DmMonoFamily, fontSize = 9.sp) },
            singleLine = true,
            enabled = !isProtected,
            modifier = Modifier.fillMaxWidth(),
          )
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ArmedActionButton(
            label = "WORDMARK IMG",
            enabled = !isProtected,
            onClick = {
              pendingImagePurpose = "wordmark"
              imageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
          )
          ArmedActionButton(
            label = if (wardrobe.entrance.showWordmark) "✓ WORDMARK" else "WORDMARK OFF",
            selected = wardrobe.entrance.showWordmark,
            enabled = !isProtected,
            onClick = { onMutateWardrobe("Show wordmark") { it.copy(entrance = it.entrance.copy(showWordmark = !it.entrance.showWordmark)) } },
          )
          ArmedActionButton(
            label = if (wardrobe.entrance.showQuickResume) "✓ QUICK RESUME" else "RESUME HIDDEN",
            selected = wardrobe.entrance.showQuickResume,
            enabled = !isProtected,
            onClick = { onMutateWardrobe("Quick resume") { it.copy(entrance = it.entrance.copy(showQuickResume = !it.entrance.showQuickResume)) } },
          )
        }
        ParameterSliderRow("BACKDROP OVERLAY ALPHA", wardrobe.entrance.backdropOverlayAlpha * 100f, 0f..90f, "${(wardrobe.entrance.backdropOverlayAlpha * 100f).roundToInt()}%", onValueChange = { v ->
          if (!isProtected) onMutateWardrobe("Backdrop alpha") { it.copy(entrance = it.entrance.copy(backdropOverlayAlpha = v / 100f)) }
        })
        OutlinedTextField(
          value = wardrobe.entrance.enterLabel,
          onValueChange = { t -> if (!isProtected) onMutateWardrobe("Enter label") { it.copy(entrance = it.entrance.copy(enterLabel = t)) } },
          label = { Text("Enter CTA Label", fontFamily = DmMonoFamily, fontSize = 9.sp) },
          singleLine = true,
          enabled = !isProtected,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = wardrobe.entrance.resumeLabel,
          onValueChange = { t -> if (!isProtected) onMutateWardrobe("Resume label") { it.copy(entrance = it.entrance.copy(resumeLabel = t)) } },
          label = { Text("Resume CTA Label", fontFamily = DmMonoFamily, fontSize = 9.sp) },
          singleLine = true,
          enabled = !isProtected,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }

    // ── Surface Textures & Materiality ──
    SectionLabel("SURFACE TEXTURES & MATERIALITY")
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      SurfaceTextureSlot.entries.forEach { slot ->
        ArmedActionButton(label = slot.label.uppercase(), selected = selectedSlot == slot, onClick = { selectedSlot = slot })
      }
    }
    val tex = wardrobe.textures[selectedSlot] ?: SurfaceTextureAssignment(selectedSlot)
    Surface(
      color = Color(c.panel),
      border = BorderStroke(1.dp, Color(c.line)),
      shape = RoundedCornerShape(3.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Source: ${tex.sourceLabel}${tex.assetSha256?.let { " (${it.take(8)})" } ?: ""}", fontFamily = DmMonoFamily, fontSize = 10.sp, color = Color(c.textSecondary))
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ArmedActionButton(
            label = "IMPORT TEXTURE",
            enabled = !isProtected,
            onClick = {
              pendingImagePurpose = "texture"
              imageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
          )
          if (hasActiveDocument) {
            ArmedActionButton(
              label = "USE ARTWORK",
              enabled = !isProtected,
              onClick = {
                onUseActiveDocumentAsAsset { sha ->
                  onMutateWardrobe("Texture from artwork") { w ->
                    w.copy(textures = w.textures + (selectedSlot to tex.copy(assetSha256 = sha, sourceLabel = "Composition Export")))
                  }
                }
              },
            )
          }
          if (tex.assetSha256 != null) {
            ArmedActionButton(
              label = "CLEAR",
              enabled = !isProtected,
              onClick = { onMutateWardrobe("Clear texture") { w -> w.copy(textures = w.textures - selectedSlot) } },
            )
          }
        }
        if (vaultAssets.isNotEmpty()) {
          Text("From Material Vault:", fontFamily = DmMonoFamily, fontSize = 9.sp, color = Color(c.accentSecondary))
          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            vaultAssets.take(10).forEach { v ->
              ArmedActionButton(
                label = v.name.take(14),
                enabled = !isProtected,
                onClick = {
                  onUseVaultAssetInVestiary(v) { sha ->
                    onMutateWardrobe("Vault texture") { w ->
                      w.copy(textures = w.textures + (selectedSlot to tex.copy(assetSha256 = sha, sourceLabel = v.name)))
                    }
                  }
                },
              )
            }
          }
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          TextureTilingMode.entries.forEach { tm ->
            ArmedActionButton(
              label = tm.label.uppercase(),
              selected = tex.tilingMode == tm,
              enabled = !isProtected,
              onClick = { onMutateWardrobe("Tiling") { w -> w.copy(textures = w.textures + (selectedSlot to tex.copy(tilingMode = tm))) } },
            )
          }
        }
        ParameterSliderRow("SURFACE OPACITY", tex.opacity * 100f, 0f..90f, "${(tex.opacity * 100f).roundToInt()}%", onValueChange = { v ->
          if (!isProtected) onMutateWardrobe("Texture opacity") { w -> w.copy(textures = w.textures + (selectedSlot to tex.copy(opacity = v / 100f))) }
        })
        ParameterSliderRow("SCALE", tex.scale * 100f, 25f..300f, "${(tex.scale * 100f).roundToInt()}%", onValueChange = { v ->
          if (!isProtected) onMutateWardrobe("Texture scale") { w -> w.copy(textures = w.textures + (selectedSlot to tex.copy(scale = v / 100f))) }
        })
        ParameterSliderRow("ROTATION", tex.rotationDeg, -180f..180f, "${tex.rotationDeg.roundToInt()}°", onValueChange = { v ->
          if (!isProtected) onMutateWardrobe("Texture rotation") { w -> w.copy(textures = w.textures + (selectedSlot to tex.copy(rotationDeg = v))) }
        })
        ParameterSliderRow("TINT AMOUNT", tex.tintAmount * 100f, 0f..100f, "${(tex.tintAmount * 100f).roundToInt()}%", onValueChange = { v ->
          if (!isProtected) onMutateWardrobe("Texture tint") { w -> w.copy(textures = w.textures + (selectedSlot to tex.copy(tintAmount = v / 100f, tintArgb = c.accentPrimary))) }
        })
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf("NORMAL", "MULTIPLY", "SCREEN", "OVERLAY").forEach { bm ->
            ArmedActionButton(
              label = bm,
              selected = tex.blendModeName.equals(bm, ignoreCase = true),
              enabled = !isProtected,
              onClick = { onMutateWardrobe("Texture blend") { w -> w.copy(textures = w.textures + (selectedSlot to tex.copy(blendModeName = bm))) } },
            )
          }
        }
      }
    }

    // ── Custom Glyph Collection & Per-Icon Overrides ──
    SectionLabel("GLYPH SYSTEM & TOOL ICONS")
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      IconStyleMode.entries.forEach { st ->
        ArmedActionButton(
          label = st.label.uppercase(),
          selected = wardrobe.iconStyle == st,
          enabled = !isProtected,
          onClick = { onMutateWardrobe("Icon style") { it.copy(iconStyle = st) } },
        )
      }
    }
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ArmedGlyph.entries.forEach { g ->
        Surface(
          onClick = { selectedGlyph = g },
          color = if (selectedGlyph == g) Color(c.panelElevated) else Color(c.panel),
          border = BorderStroke(1.dp, if (selectedGlyph == g) Color(c.accentPrimary) else Color(c.line)),
          shape = RoundedCornerShape(3.dp),
          modifier = Modifier.size(48.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            ArmedGlyphIcon(g, tint = Color(c.textPrimary), iconSize = 20.dp)
          }
        }
      }
    }
    val gOv = wardrobe.glyphOverrides[selectedGlyph.name] ?: CustomGlyphOverride(selectedGlyph.name)
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
      ArmedActionButton(
        label = "REPLACE ${selectedGlyph.name} PNG",
        enabled = !isProtected,
        onClick = {
          pendingImagePurpose = "glyph"
          imageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
      )
      ArmedActionButton(
        label = if (gOv.tintArgb != null) "CLEAR TINT" else "TINT ACCENT",
        selected = gOv.tintArgb != null,
        enabled = !isProtected,
        onClick = {
          onMutateWardrobe("Glyph tint") { w ->
            val cur = w.glyphOverrides[selectedGlyph.name] ?: CustomGlyphOverride(selectedGlyph.name)
            w.copy(glyphOverrides = w.glyphOverrides + (selectedGlyph.name to cur.copy(tintArgb = if (cur.tintArgb != null) null else c.accentSecondary)))
          }
        },
      )
      if (gOv.assetSha256 != null || gOv.tintArgb != null) {
        ArmedActionButton(
          label = "RESET GLYPH",
          enabled = !isProtected,
          onClick = { onMutateWardrobe("Reset glyph") { w -> w.copy(glyphOverrides = w.glyphOverrides - selectedGlyph.name) } },
        )
      }
    }
    ParameterSliderRow("${selectedGlyph.name} SIZE SCALE", gOv.sizeScale * 100f, 65f..145f, "${(gOv.sizeScale * 100f).roundToInt()}%", onValueChange = { v ->
      if (!isProtected) onMutateWardrobe("Glyph scale") { w -> w.copy(glyphOverrides = w.glyphOverrides + (selectedGlyph.name to gOv.copy(sizeScale = v / 100f))) }
    })

    // ── Glyph Collections (Collector) ──
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(
        value = newGlyphColName,
        onValueChange = { newGlyphColName = it },
        placeholder = { Text("Save glyph set name…", fontFamily = DmMonoFamily, fontSize = 10.sp) },
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
      ArmedActionButton(label = "SAVE SET", onClick = { onSaveGlyphCollection(newGlyphColName); newGlyphColName = "" })
    }
    if (glyphCollections.isNotEmpty()) {
      Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        glyphCollections.forEach { gc ->
          ArmedActionButton(label = gc.name.uppercase(), onClick = { onApplyGlyphCollection(gc.id) })
          ArmedActionButton(label = "× ${gc.name.take(6).uppercase()}", onClick = { onDeleteGlyphCollection(gc.id) })
        }
      }
    }

    // ── Icon Foundry ──
    SectionLabel("ICON FOUNDRY · ADAPTIVE & SHORTCUTS")
    Surface(
      color = Color(c.panel),
      border = BorderStroke(1.dp, Color(c.line)),
      shape = RoundedCornerShape(3.dp),
      modifier = Modifier.fillMaxWidth().testTag("vestiary_icon_foundry"),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val fgBmp = wardrobe.iconFoundry.foregroundAssetSha256?.let { bitmapResolver(it) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          // Adaptive Squircle & Circle Preview
          Box(
            modifier = Modifier
              .size(64.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(Brush.verticalGradient(listOf(Color(wardrobe.iconFoundry.backgroundArgb), Color(wardrobe.iconFoundry.backgroundGradientEndArgb))))
              .border(1.dp, Color(c.line), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
          ) {
            if (fgBmp != null) Image(fgBmp.asImageBitmap(), contentDescription = "Custom launcher preview", modifier = Modifier.size((42 * wardrobe.iconFoundry.foregroundScale).dp))
            else FelinePrimaryMark(monochrome = wardrobe.iconFoundry.monochromePreview, rimTint = Color(wardrobe.iconFoundry.selectedAlias.previewRimArgb), modifier = Modifier.size(46.dp))
          }
          Box(
            modifier = Modifier
              .size(56.dp)
              .clip(CircleShape)
              .background(Color(wardrobe.iconFoundry.selectedAlias.previewBgArgb))
              .border(1.dp, Color(c.line), CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            FelinePrimaryMark(monochrome = true, modifier = Modifier.size(38.dp))
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(wardrobe.iconFoundry.selectedAlias.label, fontFamily = DmSansFamily, fontSize = 12.sp, color = Color(c.textPrimary))
            Text("Android restricts arbitrary app-drawer icon replacement. Use prepackaged aliases or pinned shortcuts.", fontFamily = DmMonoFamily, fontSize = 9.sp, color = Color(c.textSecondary))
          }
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          LauncherIconAlias.entries.forEach { alias ->
            ArmedActionButton(
              label = alias.label.uppercase(),
              selected = wardrobe.iconFoundry.selectedAlias == alias,
              onClick = { onApplyLauncherAlias(alias) },
            )
          }
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ArmedActionButton(
            label = "IMPORT FG PNG",
            enabled = !isProtected,
            onClick = {
              pendingImagePurpose = "icon_fg"
              imageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
          )
          ArmedActionButton(
            label = "EXPORT ICON PNG",
            onClick = { exportIconLauncher.launch("callilathe-icon-512.png") },
            testTag = "vestiary_export_icon_png",
          )
          ArmedActionButton(
            label = "PIN SHORTCUT",
            onClick = { onRequestPinnedShortcut(wardrobe.iconFoundry.shortcutLabel) },
            testTag = "vestiary_pin_shortcut",
          )
        }
        ParameterSliderRow("ICON FG SCALE", wardrobe.iconFoundry.foregroundScale * 100f, 60f..125f, "${(wardrobe.iconFoundry.foregroundScale * 100f).roundToInt()}%", onValueChange = { v ->
          if (!isProtected) onMutateWardrobe("Icon scale") { it.copy(iconFoundry = it.iconFoundry.copy(foregroundScale = v / 100f)) }
        })
        OutlinedTextField(
          value = wardrobe.iconFoundry.shortcutLabel,
          onValueChange = { t -> if (!isProtected) onMutateWardrobe("Shortcut label") { it.copy(iconFoundry = it.iconFoundry.copy(shortcutLabel = t.take(24))) } },
          label = { Text("Pinned Shortcut Label", fontFamily = DmMonoFamily, fontSize = 9.sp) },
          singleLine = true,
          enabled = !isProtected,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }
}
