package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.CanvasPreset
import com.example.domain.model.ChamberKey
import com.example.domain.model.TypographyRole
import com.example.ui.components.ChamberHeaderBar
import com.example.ui.theme.ArmedElegancePalette
import com.example.ui.theme.ArmedGlyph
import com.example.ui.theme.ArmedGlyphButton
import com.example.ui.theme.ArmedStarDivider
import com.example.ui.theme.BodoniModaFamily
import com.example.ui.theme.DmMonoFamily
import com.example.ui.theme.DmSansFamily
import com.example.ui.theme.LocalActiveWardrobe
import com.example.ui.theme.LocalVestiaryTypography
import com.example.ui.theme.VelvetAtmosphereBackdrop

private val SOLID_GROUND_SWATCHES =
  listOf(
    0xFF100D14.toInt(),
    0xFF211F21.toInt(),
    0xFF39234F.toInt(),
    0xFFE7D7B5.toInt(),
    0xFFFFFFFF.toInt(),
  )

@Composable
fun GenesisScreen(
  onBack: () -> Unit,
  onCreateComposition: (
    title: String,
    preset: CanvasPreset,
    widthPx: Int,
    heightPx: Int,
    isTransparent: Boolean,
    backgroundColorArgb: Int,
  ) -> Unit,
  defaultTransparentGround: Boolean = true,
  modifier: Modifier = Modifier,
) {
  BackHandler { onBack() }

  var title by remember { mutableStateOf("") }
  var selectedPreset by remember { mutableStateOf(CanvasPreset.ALBUM_3000) }
  var widthText by remember { mutableStateOf("3000") }
  var heightText by remember { mutableStateOf("3000") }
  var ratioLocked by remember { mutableStateOf(false) }
  var isTransparent by remember(defaultTransparentGround) { mutableStateOf(defaultTransparentGround) }
  var solidColorArgb by remember { mutableIntStateOf(0xFF100D14.toInt()) }

  val widthVal = (widthText.toIntOrNull() ?: 3000).coerceIn(64, 6000)
  val heightVal = (heightText.toIntOrNull() ?: 3000).coerceIn(64, 6000)
  val previewRatio = (widthVal.toFloat() / heightVal.toFloat()).coerceIn(0.4f, 2.5f)

  val wc = LocalActiveWardrobe.current.colors
  val roleStyles = LocalVestiaryTypography.current

  VelvetAtmosphereBackdrop(modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding(),
    ) {
      ChamberHeaderBar(
        chamberKey = ChamberKey.GENESIS,
        defaultTitle = stringResource(R.string.genesis_title),
        onBack = onBack,
        backContentDescription = stringResource(R.string.a11y_back),
        backTestTag = "genesis_back_button",
      )

      ArmedStarDivider(modifier = Modifier.padding(horizontal = 16.dp))

      Column(
        modifier =
          Modifier
            .weight(1f)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text(
          text = roleStyles.format(TypographyRole.HEADING, stringResource(R.string.n0_title)),
          fontFamily = roleStyles.family(TypographyRole.HEADING),
          fontSize = 16.sp,
          letterSpacing = 2.6.sp,
          color = Color(wc.textSecondary),
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth(),
        )

        // Optional title field
        GenesisInputField(
          label = stringResource(R.string.genesis_title_label),
          value = title,
          placeholder = stringResource(R.string.genesis_title_hint),
          onValueChange = { title = it },
          modifier = Modifier.fillMaxWidth(),
          testTag = "genesis_title_input",
        )

        Text(
          text = roleStyles.format(TypographyRole.NAVIGATION, stringResource(R.string.genesis_dimensions_heading)),
          fontFamily = roleStyles.family(TypographyRole.NAVIGATION),
          fontSize = 11.sp,
          letterSpacing = 1.8.sp,
          color = Color(wc.textSecondary),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          GenesisNumericBox(
            label = "Width",
            value = widthText,
            onValueChange = { raw ->
              val digits = raw.filter(Char::isDigit).take(4)
              val prevW = widthVal.toFloat()
              widthText = digits
              selectedPreset = CanvasPreset.CUSTOM
              val newW = digits.toIntOrNull()
              if (ratioLocked && newW != null && newW > 0 && prevW > 0f) {
                val scaledH = ((newW / prevW) * heightVal).toInt().coerceIn(64, 6000)
                heightText = scaledH.toString()
              }
            },
            modifier = Modifier.weight(1f),
            testTag = "genesis_width_input",
          )
          GenesisNumericBox(
            label = "Height",
            value = heightText,
            onValueChange = { raw ->
              val digits = raw.filter(Char::isDigit).take(4)
              val prevH = heightVal.toFloat()
              heightText = digits
              selectedPreset = CanvasPreset.CUSTOM
              val newH = digits.toIntOrNull()
              if (ratioLocked && newH != null && newH > 0 && prevH > 0f) {
                val scaledW = ((newH / prevH) * widthVal).toInt().coerceIn(64, 6000)
                widthText = scaledW.toString()
              }
            },
            modifier = Modifier.weight(1f),
            testTag = "genesis_height_input",
          )
          ArmedGlyphButton(
            glyph = ArmedGlyph.LOCK,
            contentDescription = stringResource(R.string.a11y_lock_aspect_ratio),
            selected = ratioLocked,
            onClick = { ratioLocked = !ratioLocked },
            testTag = "genesis_ratio_lock_button",
          )
        }

        // Presets row matching Plate 03
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          CanvasPreset.entries.forEach { preset ->
            val selected = preset == selectedPreset
            Surface(
              onClick = {
                selectedPreset = preset
                if (preset != CanvasPreset.CUSTOM) {
                  widthText = preset.widthPx.toString()
                  heightText = preset.heightPx.toString()
                }
              },
              shape = RoundedCornerShape(3.dp),
              color = if (selected) ArmedElegancePalette.Aubergine.copy(alpha = 0.48f) else ArmedElegancePalette.Panel,
              border =
                BorderStroke(
                  1.dp,
                  if (selected) ArmedElegancePalette.Active else ArmedElegancePalette.Line,
                ),
              modifier = Modifier.defaultMinSize(minWidth = 82.dp, minHeight = 76.dp).testTag("preset_${preset.name.lowercase()}"),
            ) {
              Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
              ) {
                val strokeCol = if (selected) ArmedElegancePalette.Active else ArmedElegancePalette.Platinum
                val (pw, ph) =
                  when (preset) {
                    CanvasPreset.SQUARE_1_1 -> 18.dp to 18.dp
                    CanvasPreset.PORTRAIT_2_3 -> 14.dp to 21.dp
                    CanvasPreset.STORY_9_16 -> 12.dp to 21.dp
                    CanvasPreset.LANDSCAPE_16_9 -> 24.dp to 13.5.dp
                    CanvasPreset.ALBUM_3000 -> 20.dp to 20.dp
                    CanvasPreset.CUSTOM -> 20.dp to 20.dp
                  }
                Box(
                  modifier = Modifier.size(26.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  if (preset == CanvasPreset.CUSTOM) {
                    Box(
                      modifier =
                        Modifier
                          .size(pw, ph)
                          .drawBehind {
                            drawRect(
                              color = strokeCol,
                              style =
                                Stroke(
                                  width = 1.2.dp.toPx(),
                                  pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f),
                                ),
                            )
                          },
                    )
                  } else {
                    Box(
                      modifier =
                        Modifier
                          .size(pw, ph)
                          .border(if (preset == CanvasPreset.ALBUM_3000) 1.5.dp else 1.dp, strokeCol),
                    )
                  }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text = preset.label,
                  fontFamily = DmMonoFamily,
                  fontSize = 9.sp,
                  letterSpacing = 0.8.sp,
                  color = ArmedElegancePalette.Ivory,
                )
                Text(
                  text = preset.ratioLabel,
                  fontFamily = DmMonoFamily,
                  fontSize = 9.sp,
                  color = if (selected) ArmedElegancePalette.Poison else ArmedElegancePalette.Platinum.copy(alpha = 0.7f),
                )
              }
            }
          }
        }

        // Ground preview box (strictly bounded within 168.dp container, undistorted & clipped checkerboard)
        BoxWithConstraints(
          modifier = Modifier.fillMaxWidth().height(168.dp),
          contentAlignment = Alignment.Center,
        ) {
          val maxW = maxWidth
          val maxH = maxHeight
          val fitW = if (maxW / maxH > previewRatio) maxH * previewRatio else maxW
          val fitH = if (maxW / maxH > previewRatio) maxH else maxW / previewRatio
          Box(
            modifier =
              Modifier
                .size(fitW, fitH)
                .clipToBounds()
                .border(1.dp, ArmedElegancePalette.Line),
          ) {
            if (isTransparent) {
              CheckerboardPreview(modifier = Modifier.fillMaxSize(), cellDp = 12f)
            } else {
              Box(modifier = Modifier.fillMaxSize().background(Color(solidColorArgb)))
            }
          }
        }

        // Transparent vs Solid ground options (strictly functional controls only)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          GroundOptionButton(
            label = stringResource(R.string.genesis_transparent),
            selected = isTransparent,
            isChecker = true,
            swatchColor = Color.Transparent,
            onClick = { isTransparent = true },
            modifier = Modifier.weight(1f).testTag("genesis_ground_transparent"),
          )
          GroundOptionButton(
            label = stringResource(R.string.genesis_solid),
            selected = !isTransparent,
            isChecker = false,
            swatchColor = Color(solidColorArgb),
            onClick = { isTransparent = false },
            modifier = Modifier.weight(1f).testTag("genesis_ground_solid"),
          )
        }

        if (!isTransparent) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.genesis_ground_ink),
              fontFamily = DmMonoFamily,
              fontSize = 11.sp,
              color = ArmedElegancePalette.Platinum,
            )
            SOLID_GROUND_SWATCHES.forEach { argb ->
              val selected = solidColorArgb == argb
              Box(
                modifier =
                  Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable { solidColorArgb = argb },
                contentAlignment = Alignment.Center,
              ) {
                Box(
                  modifier =
                    Modifier
                      .size(26.dp)
                      .background(Color(argb), RoundedCornerShape(3.dp))
                      .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) ArmedElegancePalette.Active else ArmedElegancePalette.Line,
                        shape = RoundedCornerShape(3.dp),
                      ),
                )
              }
            }
          }
        }
      }

      Surface(
        onClick = {
          onCreateComposition(
            title,
            selectedPreset,
            widthVal,
            heightVal,
            isTransparent,
            solidColorArgb,
          )
        },
        shape = RoundedCornerShape(3.dp),
        color = ArmedElegancePalette.Noir.copy(alpha = 0.92f),
        border = BorderStroke(1.5.dp, ArmedElegancePalette.Magenta),
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .height(52.dp)
            .testTag("genesis_create_button"),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text(
            text = stringResource(R.string.genesis_create_cta),
            fontFamily = DmSansFamily,
            fontSize = 13.sp,
            letterSpacing = 2.2.sp,
            color = ArmedElegancePalette.Ivory,
          )
        }
      }
    }
  }
}

@Composable
private fun GenesisInputField(
  label: String,
  value: String,
  placeholder: String,
  onValueChange: (String) -> Unit,
  modifier: Modifier = Modifier,
  testTag: String? = null,
) {
  Row(
    modifier =
      modifier
        .height(48.dp)
        .background(ArmedElegancePalette.Panel, RoundedCornerShape(3.dp))
        .border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp))
        .padding(horizontal = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = label,
      fontFamily = DmMonoFamily,
      fontSize = 11.sp,
      color = ArmedElegancePalette.Platinum,
    )
    BasicTextField(
      value = value,
      onValueChange = onValueChange,
      singleLine = true,
      cursorBrush = SolidColor(ArmedElegancePalette.Active),
      textStyle =
        TextStyle(
          fontFamily = DmSansFamily,
          fontSize = 14.sp,
          color = ArmedElegancePalette.Ivory,
        ),
      modifier = Modifier.weight(1f).then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
      decorationBox = { inner ->
        if (value.isEmpty()) {
          Text(
            text = placeholder,
            fontFamily = DmSansFamily,
            fontSize = 14.sp,
            color = ArmedElegancePalette.Platinum.copy(alpha = 0.5f),
          )
        }
        inner()
      },
    )
  }
}

@Composable
private fun GenesisNumericBox(
  label: String,
  value: String,
  onValueChange: (String) -> Unit,
  modifier: Modifier = Modifier,
  testTag: String,
) {
  Row(
    modifier =
      modifier
        .height(48.dp)
        .background(ArmedElegancePalette.Panel, RoundedCornerShape(3.dp))
        .border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp))
        .padding(horizontal = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Text(
      text = label,
      fontFamily = DmMonoFamily,
      fontSize = 11.sp,
      color = ArmedElegancePalette.Platinum,
    )
    BasicTextField(
      value = value,
      onValueChange = onValueChange,
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
      cursorBrush = SolidColor(ArmedElegancePalette.Active),
      textStyle =
        TextStyle(
          fontFamily = DmMonoFamily,
          fontSize = 14.sp,
          color = ArmedElegancePalette.Ivory,
          textAlign = TextAlign.End,
        ),
      modifier = Modifier.weight(1f).testTag(testTag),
    )
    Text(
      text = "px",
      fontFamily = DmMonoFamily,
      fontSize = 11.sp,
      color = ArmedElegancePalette.Platinum.copy(alpha = 0.7f),
    )
  }
}

@Composable
private fun GroundOptionButton(
  label: String,
  selected: Boolean,
  isChecker: Boolean,
  swatchColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(3.dp),
    color = if (selected) ArmedElegancePalette.Aubergine.copy(alpha = 0.45f) else ArmedElegancePalette.Panel,
    border =
      BorderStroke(
        1.dp,
        if (selected) ArmedElegancePalette.Active else ArmedElegancePalette.Line,
      ),
    modifier = modifier.height(48.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
      modifier = Modifier.padding(horizontal = 10.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(16.dp)
            .border(1.dp, ArmedElegancePalette.Line),
      ) {
        if (isChecker) {
          CheckerboardPreview(modifier = Modifier.fillMaxSize(), cellDp = 5f)
        } else {
          Box(modifier = Modifier.fillMaxSize().background(swatchColor))
        }
      }
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = label,
        fontFamily = DmMonoFamily,
        fontSize = 11.sp,
        letterSpacing = 1.sp,
        color = ArmedElegancePalette.Ivory,
      )
    }
  }
}
