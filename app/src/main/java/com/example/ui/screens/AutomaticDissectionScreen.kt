package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.dsp.DissectionBatchItemResult
import com.example.domain.model.ImageLayer
import com.example.domain.model.SegmentationMode
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.ParameterSliderRow
import com.example.ui.components.SectionLabel
import com.example.ui.theme.ArmedElegancePalette
import com.example.ui.theme.ArmedGlyph
import com.example.ui.theme.ArmedGlyphButton
import com.example.ui.theme.ArmedStarDivider
import com.example.ui.theme.BodoniModaFamily
import com.example.ui.theme.DmMonoFamily
import com.example.ui.theme.DmSansFamily
import com.example.ui.theme.VelvetAtmosphereBackdrop
import kotlin.math.roundToInt

data class AutoDissectionQueueState(
  val isRunning: Boolean = false,
  val doneCount: Int = 0,
  val totalCount: Int = 0,
  val currentItemName: String = "",
  val results: List<DissectionBatchItemResult> = emptyList(),
  val singlePreviewBitmap: Bitmap? = null,
)

@Composable
fun AutomaticDissectionScreen(
  selectedImageLayer: ImageLayer?,
  queueState: AutoDissectionQueueState,
  onRunSingleLayerIsolation: (SegmentationMode, tolerance: Float, feather: Float, refine: Boolean) -> Unit,
  onApplySingleToSelectedLayer: () -> Unit,
  onRunBatchUris: (List<Uri>, SegmentationMode, tolerance: Float, feather: Float, refine: Boolean) -> Unit,
  onCancelQueue: () -> Unit,
  onExportBatchZipUri: (Uri) -> Unit,
  onOpenManualDissection: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler { onBack() }

  var batchModeTab by remember { mutableStateOf(false) }
  var segMode by remember { mutableStateOf(SegmentationMode.OFFLINE_SUBJECT) }
  var tolerance by remember { mutableFloatStateOf(38f) }
  var feather by remember { mutableFloatStateOf(2f) }
  var refineEdge by remember { mutableStateOf(true) }

  val batchMediaLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
      if (uris.isNotEmpty()) {
        onRunBatchUris(uris, segMode, tolerance, feather, refineEdge)
      }
    }

  val exportZipLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
      if (uri != null) onExportBatchZipUri(uri)
    }

  VelvetAtmosphereBackdrop(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ArmedGlyphButton(glyph = ArmedGlyph.BACK, contentDescription = stringResource(R.string.a11y_back), onClick = onBack)
        Text(
          text = "AUTO DISSECTION",
          fontFamily = BodoniModaFamily,
          fontSize = 20.sp,
          letterSpacing = 2.sp,
          color = ArmedElegancePalette.Ivory,
          modifier = Modifier.weight(1f),
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.size(48.dp))
      }

      ArmedStarDivider(modifier = Modifier.padding(horizontal = 16.dp))

      if (queueState.isRunning) {
        LinearProgressIndicator(
          progress = {
            if (queueState.totalCount > 0) queueState.doneCount.toFloat() / queueState.totalCount else 0f
          },
          modifier = Modifier.fillMaxWidth(),
          color = ArmedElegancePalette.Active,
          trackColor = ArmedElegancePalette.Panel,
        )
      }

      Column(
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ArmedActionButton("SINGLE LAYER", selected = !batchModeTab, onClick = { batchModeTab = false }, modifier = Modifier.weight(1f))
          ArmedActionButton("BATCH QUEUE", selected = batchModeTab, onClick = { batchModeTab = true }, modifier = Modifier.weight(1f))
        }

        SectionLabel("HONEST OFFLINE SEGMENTATION ENGINE")
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ArmedActionButton("SUBJECT (HEURISTIC)", selected = segMode == SegmentationMode.OFFLINE_SUBJECT, onClick = { segMode = SegmentationMode.OFFLINE_SUBJECT })
          ArmedActionButton("COLOR KEY", selected = segMode == SegmentationMode.COLOR_KEY, onClick = { segMode = SegmentationMode.COLOR_KEY })
          ArmedActionButton("MANUAL HANDOFF", onClick = onOpenManualDissection)
        }

        if (segMode == SegmentationMode.COLOR_KEY) {
          ParameterSliderRow("KEY TOLERANCE", tolerance, 6f..140f, "${tolerance.roundToInt()}", { tolerance = it })
        }
        ParameterSliderRow("EDGE FEATHER", feather, 0f..6f, "${"%.1f".format(feather)} px", { feather = it })
        ArmedActionButton(
          label = "REFINE BOUNDARY: ${if (refineEdge) "ON" else "OFF"}",
          selected = refineEdge,
          onClick = { refineEdge = !refineEdge },
        )
        Text(
          text = com.example.domain.dsp.AutomaticDissectionEngine.OFFLINE_MODEL_LIMITATION_NOTE,
          fontFamily = DmMonoFamily,
          fontSize = 10.sp,
          lineHeight = 14.sp,
          color = ArmedElegancePalette.Platinum,
          modifier = Modifier
            .fillMaxWidth()
            .background(ArmedElegancePalette.Panel, RoundedCornerShape(3.dp))
            .border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp))
            .padding(10.dp),
        )

        if (!batchModeTab) {
          Box(
            modifier =
              Modifier
                .fillMaxWidth(0.74f)
                .aspectRatio(1f)
                .align(Alignment.CenterHorizontally)
                .background(ArmedElegancePalette.Stage, RoundedCornerShape(3.dp))
                .border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp)),
            contentAlignment = Alignment.Center,
          ) {
            CheckerboardPreview(modifier = Modifier.fillMaxSize(), cellDp = 10f)
            val prev = queueState.singlePreviewBitmap
            if (prev != null && !prev.isRecycled) {
              Image(bitmap = prev.asImageBitmap(), contentDescription = "Isolated preview", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            } else {
              Text(
                text = selectedImageLayer?.name ?: "Select an image layer in Workstation first",
                fontFamily = DmSansFamily,
                fontSize = 12.sp,
                color = ArmedElegancePalette.Platinum,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(12.dp),
              )
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ArmedActionButton(
              label = "COMPUTE MATTE",
              accent = true,
              enabled = selectedImageLayer != null && !queueState.isRunning,
              onClick = { onRunSingleLayerIsolation(segMode, tolerance, feather, refineEdge) },
              modifier = Modifier.weight(1f),
              testTag = "auto_dissect_compute_button",
            )
            ArmedActionButton(
              label = "APPLY TO LAYER",
              enabled = queueState.singlePreviewBitmap != null && selectedImageLayer != null,
              onClick = onApplySingleToSelectedLayer,
              modifier = Modifier.weight(1f),
            )
          }
        } else {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ArmedActionButton(
              label = "PICK IMAGES & RUN",
              accent = true,
              enabled = !queueState.isRunning,
              onClick = { batchMediaLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
              modifier = Modifier.weight(1f),
            )
            if (queueState.isRunning) {
              ArmedActionButton(label = "CANCEL", onClick = onCancelQueue)
            } else if (queueState.results.any { it.isSuccess }) {
              ArmedActionButton(label = "EXPORT ZIP", onClick = { exportZipLauncher.launch("Callilathe_Isolated_PNGs.zip") })
            }
          }

          if (queueState.isRunning) {
            Text(
              text = "Processing ${queueState.doneCount}/${queueState.totalCount}: ${queueState.currentItemName}",
              fontFamily = DmMonoFamily,
              fontSize = 11.sp,
              color = ArmedElegancePalette.Poison,
            )
          }

          queueState.results.forEach { res ->
            Surface(
              shape = RoundedCornerShape(3.dp),
              color = ArmedElegancePalette.Panel,
              border = BorderStroke(1.dp, if (res.isSuccess) ArmedElegancePalette.Line else ArmedElegancePalette.Danger),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(res.name, fontFamily = DmSansFamily, fontSize = 13.sp, color = ArmedElegancePalette.Ivory, modifier = Modifier.weight(1f))
                Text(
                  text = if (res.isSuccess) "ISOLATED (${segMode.label})" else "FAILED: ${res.error}",
                  fontFamily = DmMonoFamily,
                  fontSize = 10.sp,
                  color = if (res.isSuccess) ArmedElegancePalette.Poison else ArmedElegancePalette.Danger,
                )
              }
            }
          }
        }
      }
    }
  }
}
