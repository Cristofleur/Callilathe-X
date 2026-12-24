package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.EmblemMode
import com.example.domain.model.SurfaceTextureSlot
import com.example.domain.model.TypographyRole
import com.example.ui.theme.ArmedStarDivider
import com.example.ui.theme.BodoniModaFamily
import com.example.ui.theme.CallilatheWordmark
import com.example.ui.theme.DmSansFamily
import com.example.ui.theme.FelinePrimaryMark
import com.example.ui.theme.LocalActiveChamberOverride
import com.example.ui.theme.LocalActiveWardrobe
import com.example.ui.theme.LocalNeutralLightActive
import com.example.ui.theme.LocalVestiaryAssetBitmap
import com.example.ui.theme.LocalVestiaryState
import com.example.ui.theme.LocalVestiaryTypeface
import com.example.ui.theme.LocalVestiaryTypography
import com.example.ui.theme.VelvetAtmosphereBackdrop
import com.example.ui.theme.VestiarySurfaceOverlay
import com.example.ui.theme.resolveVestiaryFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThresholdScreen(
  hasResumableProject: Boolean,
  onEnterLaboratory: () -> Unit,
  onResumeLast: () -> Unit,
  onOpenVestiary: () -> Unit = {},
  onOpenFieldManual: () -> Unit = {},
  onTechniciansBypass: () -> Unit = {},
  onEmergencyReset: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val vestiary = LocalVestiaryState.current
  val rawEntranceWardrobe = vestiary.entranceWardrobe
  val neutral = LocalNeutralLightActive.current
  val chamberOverride = LocalActiveChamberOverride.current
  val roleStyles = LocalVestiaryTypography.current
  val wardrobe = remember(rawEntranceWardrobe, chamberOverride, neutral) {
    if (chamberOverride == null || neutral) rawEntranceWardrobe
    else rawEntranceWardrobe.copy(
      colors = rawEntranceWardrobe.colors.copy(
        accentPrimary = chamberOverride.accentOverrideArgb ?: rawEntranceWardrobe.colors.accentPrimary,
        active = chamberOverride.accentOverrideArgb ?: rawEntranceWardrobe.colors.active,
        panel = chamberOverride.panelOverrideArgb ?: rawEntranceWardrobe.colors.panel,
        background = chamberOverride.backgroundOverrideArgb ?: rawEntranceWardrobe.colors.background,
      ),
    )
  }
  val bitmapResolver = LocalVestiaryAssetBitmap.current
  val typefaceResolver = LocalVestiaryTypeface.current
  val c = wardrobe.colors
  val entrance = wardrobe.entrance

  val customEmblemSha = chamberOverride?.emblemAssetSha256 ?: entrance.emblemAssetSha256
  val customEmblemBmp = remember(customEmblemSha) {
    customEmblemSha?.let { bitmapResolver(it) }
  }
  val customWordmarkBmp = remember(entrance.wordmarkAssetSha256) {
    entrance.wordmarkAssetSha256?.let { bitmapResolver(it) }
  }
  val entranceBgBmp = remember(entrance.backdropAssetSha256) {
    entrance.backdropAssetSha256?.let { bitmapResolver(it) }
  }
  val wordmarkFamily = resolveVestiaryFontFamily(wardrobe.typography[TypographyRole.WORDMARK], BodoniModaFamily, typefaceResolver)
  val entranceFamily = resolveVestiaryFontFamily(wardrobe.typography[TypographyRole.ENTRANCE_TEXT], DmSansFamily, typefaceResolver)
  val navFamily = roleStyles.family(TypographyRole.NAVIGATION)
  val annFamily = roleStyles.family(TypographyRole.ANNOTATION)
  val buttonFamily = roleStyles.family(TypographyRole.BUTTON)

  CompositionLocalProvider(LocalActiveWardrobe provides wardrobe) {
  VelvetAtmosphereBackdrop(modifier = modifier.fillMaxSize(), textureSlot = SurfaceTextureSlot.ENTRANCE) {
    if (entranceBgBmp != null && !neutral) {
      Image(
        bitmap = entranceBgBmp.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        alpha = entrance.backdropOverlayAlpha.coerceIn(0f, 0.9f),
        modifier = Modifier.fillMaxSize(),
      )
    }
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 24.dp, vertical = 20.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        if (vestiary.safeModeActive) {
          Surface(
            color = Color(c.danger).copy(alpha = 0.2f),
            border = BorderStroke(1.dp, Color(c.danger)),
            shape = RoundedCornerShape(3.dp),
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).testTag("threshold_safe_mode_banner"),
          ) {
            Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text = roleStyles.format(TypographyRole.ANNOTATION, "SAFE MODE · ARMED ELEGANCE"),
                fontFamily = annFamily,
                fontSize = 10.sp,
                letterSpacing = 1.4.sp,
                color = Color(c.danger),
              )
              TextButton(onClick = onEmergencyReset, modifier = Modifier.testTag("threshold_emergency_reset_button")) {
                Text(roleStyles.format(TypographyRole.BUTTON, "RESET WARDROBE STATE"), fontFamily = buttonFamily, fontSize = 10.sp, color = Color(c.textPrimary))
              }
            }
          }
        }

        if (entrance.emblemMode != EmblemMode.HIDDEN) {
          val emblemMod = Modifier
            .fillMaxWidth((0.68f * entrance.emblemScale).coerceIn(0.3f, 0.92f))
            .widthIn(max = 260.dp)
            .aspectRatio(1f)
            .offset(y = entrance.emblemOffsetYDp.dp)

          when {
            customEmblemBmp != null && (entrance.emblemMode == EmblemMode.CUSTOM_IMAGE || chamberOverride?.emblemAssetSha256 != null) -> {
              Image(
                bitmap = customEmblemBmp.asImageBitmap(),
                contentDescription = stringResource(R.string.a11y_feline_emblem),
                contentScale = ContentScale.Fit,
                modifier = emblemMod,
              )
            }
            else -> {
              FelinePrimaryMark(
                monochrome = entrance.emblemMode == EmblemMode.MONOCHROME_MARK,
                modifier = emblemMod,
                contentDescription = stringResource(R.string.a11y_feline_emblem),
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (entrance.showWordmark) {
          when {
            customWordmarkBmp != null -> {
              Image(
                bitmap = customWordmarkBmp.asImageBitmap(),
                contentDescription = entrance.wordmarkText,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth(0.86f).height(48.dp),
              )
            }
            entrance.useCustomWordmarkText && entrance.wordmarkText.isNotBlank() -> {
              Text(
                text = entrance.wordmarkText.uppercase(),
                fontFamily = wordmarkFamily,
                fontStyle = FontStyle.Italic,
                fontSize = (wardrobe.typography[TypographyRole.WORDMARK]?.fontSizeSp ?: 34f).sp,
                letterSpacing = 3.sp,
                color = Color(c.textPrimary),
                textAlign = TextAlign.Center,
              )
            }
            else -> {
              CallilatheWordmark(
                modifier = Modifier.fillMaxWidth(0.86f).height(44.dp),
                tint = Color(c.textPrimary),
                contentDescription = stringResource(R.string.n0_title),
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(6.dp))

        val editionDisplay = chamberOverride?.displayTitle?.takeIf { it.isNotBlank() }
          ?: entrance.editionTag.ifBlank { stringResource(R.string.threshold_edition_tag) }
        Text(
          text = roleStyles.format(TypographyRole.ANNOTATION, editionDisplay),
          fontFamily = annFamily,
          fontSize = 11.sp,
          letterSpacing = 2.6.sp,
          color = Color(c.accentSecondary),
          textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(14.dp))

        ArmedStarDivider(
          modifier = Modifier.fillMaxWidth(0.74f),
          lineColor = Color(c.accentSecondary).copy(alpha = 0.65f),
          starColor = Color(c.accentPrimary),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
          text = roleStyles.format(TypographyRole.ENTRANCE_TEXT, entrance.tagline.ifBlank { stringResource(R.string.threshold_tagline) }),
          fontFamily = entranceFamily,
          fontSize = (wardrobe.typography[TypographyRole.ENTRANCE_TEXT]?.fontSizeSp ?: 12f).sp,
          lineHeight = 19.sp,
          letterSpacing = (wardrobe.typography[TypographyRole.ENTRANCE_TEXT]?.letterSpacingSp ?: 1.7f).sp,
          color = Color(c.textSecondary),
          textAlign = TextAlign.Center,
          modifier = Modifier.padding(horizontal = 8.dp),
        )

        Spacer(modifier = Modifier.height(28.dp))

        Surface(
          onClick = onEnterLaboratory,
          shape = RoundedCornerShape(3.dp),
          color = Color(c.background).copy(alpha = 0.86f),
          border = BorderStroke(1.5.dp, Color(c.accentPrimary)),
          modifier =
            Modifier
              .fillMaxWidth(0.88f)
              .height(54.dp)
              .testTag("enter_laboratory_button"),
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            VestiarySurfaceOverlay(slot = SurfaceTextureSlot.BUTTON, modifier = Modifier.matchParentSize())
            Text(
              text = roleStyles.format(TypographyRole.BUTTON, entrance.enterLabel.ifBlank { stringResource(R.string.threshold_enter_cta) }),
              fontFamily = buttonFamily,
              fontSize = (wardrobe.typography[TypographyRole.BUTTON]?.fontSizeSp ?: 13f).sp,
              letterSpacing = 2.4.sp,
              color = Color(c.textPrimary),
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(horizontal = 16.dp),
            )
          }
        }

        if (hasResumableProject && entrance.showQuickResume) {
          Spacer(modifier = Modifier.height(12.dp))
          OutlinedButton(
            onClick = onResumeLast,
            shape = RoundedCornerShape(3.dp),
            border = BorderStroke(1.dp, Color(c.line)),
            modifier =
              Modifier
                .fillMaxWidth(0.88f)
                .height(48.dp)
                .testTag("resume_last_button"),
          ) {
            Text(
              text = roleStyles.format(TypographyRole.BUTTON, entrance.resumeLabel.ifBlank { stringResource(R.string.threshold_resume_cta) }),
              fontFamily = buttonFamily,
              fontSize = 11.sp,
              letterSpacing = 1.8.sp,
              color = Color(c.textSecondary),
            )
          }
        }

        Spacer(modifier = Modifier.height(14.dp))
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          TextButton(onClick = onOpenFieldManual, modifier = Modifier.testTag("threshold_field_manual_button")) {
            Text(
              text = roleStyles.format(TypographyRole.NAVIGATION, "FIELD MANUAL"),
              fontFamily = navFamily,
              fontSize = 10.sp,
              letterSpacing = 1.4.sp,
              color = Color(c.textPrimary),
            )
          }
          TextButton(onClick = onOpenVestiary, modifier = Modifier.testTag("threshold_vestiary_button")) {
            Text(
              text = roleStyles.format(TypographyRole.NAVIGATION, "VESTIARY · ${wardrobe.name.uppercase()}"),
              fontFamily = navFamily,
              fontSize = 10.sp,
              letterSpacing = 1.4.sp,
              color = Color(c.accentSecondary),
            )
          }
          TextButton(onClick = onTechniciansBypass, modifier = Modifier.testTag("threshold_technicians_bypass_button")) {
            Text(
              text = roleStyles.format(TypographyRole.NAVIGATION, "TECHNICIANS"),
              fontFamily = navFamily,
              fontSize = 10.sp,
              letterSpacing = 1.2.sp,
              color = Color(c.textSecondary),
            )
          }
        }
      }
    }
  }
  }
}
