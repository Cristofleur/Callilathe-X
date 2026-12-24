package com.example.ui.screens.vestiary

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.EmblemMode
import com.example.domain.model.SurfaceTextureSlot
import com.example.domain.model.TypographyRole
import com.example.domain.model.Wardrobe
import com.example.ui.theme.ArmedGlyph
import com.example.ui.theme.ArmedGlyphIcon
import com.example.ui.theme.BodoniModaFamily
import com.example.ui.theme.DmMonoFamily
import com.example.ui.theme.DmSansFamily
import com.example.ui.theme.FelinePrimaryMark
import com.example.ui.theme.LocalVestiaryAssetBitmap
import com.example.ui.theme.LocalVestiaryTypeface
import com.example.ui.theme.VestiaryTextureLayer
import com.example.ui.theme.resolveVestiaryFontFamily

/**
 * Compact multi-surface live previews inside Vestiary:
 * Entrance, Workstation chrome, Text Input, and Error/Confirm Dialog.
 */
@Composable
fun VestiaryLivePreviews(
  wardrobe: Wardrobe,
  modifier: Modifier = Modifier,
) {
  val c = wardrobe.colors
  val bitmapResolver = LocalVestiaryAssetBitmap.current
  val typefaceResolver = LocalVestiaryTypeface.current
  val panelAssignment = wardrobe.textures[SurfaceTextureSlot.PANEL]
  val entranceBg = wardrobe.entrance.backdropAssetSha256?.let { bitmapResolver(it) }
  val titleFont = resolveVestiaryFontFamily(wardrobe.typography[TypographyRole.CHAMBER_TITLE], BodoniModaFamily, typefaceResolver)
  val bodyFont = resolveVestiaryFontFamily(wardrobe.typography[TypographyRole.BODY], DmSansFamily, typefaceResolver)
  val numFont = resolveVestiaryFontFamily(wardrobe.typography[TypographyRole.NUMERICAL], DmMonoFamily, typefaceResolver)
  var sampleInput by remember { mutableStateOf("CALLILATHE") }

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      // Mini Entrance Preview
      Surface(
        shape = RoundedCornerShape(3.dp),
        color = Color(c.background),
        border = BorderStroke(1.dp, Color(c.line)),
        modifier = Modifier.weight(1f).height(118.dp).testTag("vestiary_preview_entrance"),
      ) {
        Box {
          if (entranceBg != null) {
            Image(
              bitmap = entranceBg.asImageBitmap(),
              contentDescription = null,
              contentScale = ContentScale.Crop,
              alpha = wardrobe.entrance.backdropOverlayAlpha.coerceIn(0f, 0.9f),
              modifier = Modifier.matchParentSize(),
            )
          }
          Column(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text("ENTRANCE", fontFamily = numFont, fontSize = 8.sp, letterSpacing = 1.2.sp, color = Color(c.textSecondary))
            if (wardrobe.entrance.emblemMode != EmblemMode.HIDDEN) {
              FelinePrimaryMark(
                monochrome = wardrobe.entrance.emblemMode == EmblemMode.MONOCHROME_MARK,
                modifier = Modifier.size(34.dp),
              )
            }
            Text(
              text = wardrobe.entrance.wordmarkText.ifBlank { "CALLILATHE" },
              fontFamily = titleFont,
              fontSize = 11.sp,
              letterSpacing = 1.5.sp,
              color = Color(c.textPrimary),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Surface(
              color = Color(c.background).copy(alpha = 0.85f),
              border = BorderStroke(1.dp, Color(c.accentPrimary)),
              shape = RoundedCornerShape(2.dp),
            ) {
              Text(
                text = "ENTER",
                fontFamily = bodyFont,
                fontSize = 8.sp,
                color = Color(c.textPrimary),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
              )
            }
          }
        }
      }

      // Mini Workstation Chrome Preview
      Surface(
        shape = RoundedCornerShape(3.dp),
        color = Color(c.panel),
        border = BorderStroke(1.dp, Color(c.line)),
        modifier = Modifier.weight(1f).height(118.dp).testTag("vestiary_preview_workstation"),
      ) {
        Box {
          if (panelAssignment != null && !panelAssignment.assetSha256.isNullOrBlank() && panelAssignment.opacity > 0.01f) {
            VestiaryTextureLayer(
              assignment = panelAssignment,
              modifier = Modifier.matchParentSize(),
            )
          }
          Column(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("WORKSTATION", fontFamily = numFont, fontSize = 8.sp, letterSpacing = 1.2.sp, color = Color(c.textSecondary))
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .background(Color(c.stage), RoundedCornerShape(2.dp))
                .border(1.dp, Color(c.line), RoundedCornerShape(2.dp))
                .padding(horizontal = 8.dp, vertical = 8.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("FIXED ART", fontFamily = numFont, fontSize = 8.sp, color = Color(c.textSecondary))
              Box(modifier = Modifier.size(16.dp).background(Color(0xFFE7D7B5))) // Unchanged artwork chip
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
              ArmedGlyphIcon(ArmedGlyph.TRANSFORM, tint = Color(c.accentPrimary), iconSize = 14.dp)
              ArmedGlyphIcon(ArmedGlyph.TEXT, tint = Color(c.textPrimary), iconSize = 14.dp)
              ArmedGlyphIcon(ArmedGlyph.COLOR, tint = Color(c.textPrimary), iconSize = 14.dp)
              ArmedGlyphIcon(ArmedGlyph.LAYERS, tint = Color(c.textPrimary), iconSize = 14.dp)
              ArmedGlyphIcon(ArmedGlyph.EXPORT, tint = Color(c.accentSecondary), iconSize = 14.dp)
            }
            Text("100% · UNDO READY", fontFamily = numFont, fontSize = 8.sp, color = Color(c.accentSecondary))
          }
        }
      }
    }

    // Mini Text Input & Error Dialog Preview
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Surface(
        shape = RoundedCornerShape(3.dp),
        color = Color(c.panel),
        border = BorderStroke(1.dp, Color(c.line)),
        modifier = Modifier.weight(1f).testTag("vestiary_preview_input"),
      ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text("TEXT INPUT", fontFamily = numFont, fontSize = 8.sp, color = Color(c.textSecondary))
          OutlinedTextField(
            value = sampleInput,
            onValueChange = { sampleInput = it },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
              focusedTextColor = Color(c.textPrimary),
              unfocusedTextColor = Color(c.textPrimary),
              focusedBorderColor = Color(c.accentPrimary),
              unfocusedBorderColor = Color(c.line),
            ),
            modifier = Modifier.fillMaxWidth().height(48.dp),
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(3.dp),
        color = Color(c.panelElevated),
        border = BorderStroke(1.dp, Color(c.danger)),
        modifier = Modifier.weight(1f).testTag("vestiary_preview_dialog"),
      ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text("ERROR DIALOG", fontFamily = numFont, fontSize = 8.sp, color = Color(c.danger))
          Text("Theme check failed", fontFamily = bodyFont, fontSize = 10.sp, color = Color(c.textPrimary))
          Text("Reset stays available.", fontFamily = bodyFont, fontSize = 9.sp, color = Color(c.textSecondary))
          Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            Text("CANCEL", fontFamily = numFont, fontSize = 8.sp, color = Color(c.textSecondary))
            Spacer(Modifier.width(8.dp))
            Text("RESET", fontFamily = numFont, fontSize = 8.sp, color = Color(c.accentPrimary))
          }
        }
      }
    }
  }
}
