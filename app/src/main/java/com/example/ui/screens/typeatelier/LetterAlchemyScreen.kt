package com.example.ui.screens.typeatelier

import android.content.Context
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.local.FontEntity
import com.example.domain.typeatelier.AlchemyDraft
import com.example.domain.typeatelier.AlchemyDraftCodec
import com.example.domain.typeatelier.AlchemyHistory
import com.example.domain.typeatelier.AlchemyLetter
import com.example.domain.typeatelier.LetterAlchemyRenderer
import com.example.ui.theme.LocalActiveWardrobe
import kotlinx.coroutines.CancellationException
import kotlin.math.roundToInt

private const val DRAFT_KEY = "lettering_draft_v1"
private data class LoadedFace(val sha: String, val face: Typeface?)

@Composable
fun LetterAlchemyContent(
  fonts: List<FontEntity>,
  defaultTypeface: Typeface?,
  loadTypefaceAsync: suspend (String?) -> Typeface?,
  hasDocument: Boolean,
  isBusy: Boolean,
  onTransfer: (AlchemyDraft, Typeface, Int) -> Unit,
) {
  val context = LocalContext.current
  val prefs = remember(context) { context.getSharedPreferences("letter_alchemy", Context.MODE_PRIVATE) }
  var history by remember(prefs) {
    mutableStateOf(AlchemyHistory(
      prefs.getString(DRAFT_KEY, null)?.let(AlchemyDraftCodec::decode) ?: AlchemyDraft.fromText("NOIR")
    ))
  }
  var working by remember { mutableStateOf<AlchemyDraft?>(null) }
  val draft = working ?: history.current
  var input by remember { mutableStateOf(history.current.text) }
  var chosen by remember { mutableStateOf(0) }
  val selected = chosen.coerceIn(0, draft.letters.lastIndex.coerceAtLeast(0))
  val letter = draft.letters.getOrNull(selected)
  var chooseFont by remember { mutableStateOf(false) }
  var help by remember { mutableStateOf(true) }

  fun install(next: AlchemyHistory, syncInput: Boolean = false) {
    history = next
    working = null
    chosen = chosen.coerceIn(0, next.current.letters.lastIndex.coerceAtLeast(0))
    if (syncInput) input = next.current.text
    prefs.edit().putString(DRAFT_KEY, AlchemyDraftCodec.encode(next.current)).apply()
  }
  fun commit(next: AlchemyDraft, syncInput: Boolean = false) = install(history.commit(next), syncInput)
  fun finishGesture() { working?.let { commit(it) } }
  fun changeLetter(transform: (AlchemyLetter) -> AlchemyLetter) {
    working = (working ?: history.current).edit(selected, transform)
  }

  val sha = draft.fontSha
  val loaded by produceState<LoadedFace?>(null, sha) {
    if (sha == null) {
      value = null
    } else {
      value = try {
        LoadedFace(sha, loadTypefaceAsync(sha))
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        LoadedFace(sha, null)
      }
    }
  }
  val ready = sha == null || (loaded?.sha == sha && loaded?.face != null)
  val face = if (sha == null) defaultTypeface ?: Typeface.SERIF
    else loaded?.takeIf { it.sha == sha }?.face ?: Typeface.SERIF
  val layout = remember(draft, face) { LetterAlchemyRenderer.layout(draft, face) }
  val wardrobe = LocalActiveWardrobe.current.colors

  Text("LETTER ALCHEMY", color = Color(wardrobe.textPrimary))
  Text("Make a wordmark, not a font. Every letter is independently transformable.",
    color = Color(wardrobe.textSecondary))
  TextButton(onClick = { help = !help }) { Text(if (help) "Hide how to use" else "How to use") }
  if (help) {
    Text("1. Enter lettering and tap Set lettering.\n2. Choose a font, then tap a letter below the specimen.\n3. Drag the selected letter or adjust its controls. Each finished gesture is one undo step.\n4. Send the result to an open composition as transparent artwork. Your lettering draft is saved automatically.",
      color = Color(wardrobe.textSecondary))
  }
  OutlinedTextField(
    value = input,
    onValueChange = { input = it.take(AlchemyDraft.MAX_INPUT) },
    label = { Text("Lettering") },
    singleLine = true,
    modifier = Modifier.fillMaxWidth().testTag("alchemy_text_input"),
  )
  Button(
    enabled = input.isNotBlank() && input != draft.text,
    onClick = {
      val next = AlchemyDraft.fromText(input, draft.fontSha)
      if (next.letters.isNotEmpty()) {
        chosen = 0
        commit(next, syncInput = true)
      }
    },
    modifier = Modifier.fillMaxWidth().testTag("alchemy_set_text"),
  ) { Text("Set lettering (starts a new layout)") }

  val fontLabel = fonts.firstOrNull { it.sha256 == sha }?.let { "${it.familyName} · ${it.styleName}" }
    ?: if (sha == null) "House display font" else "Saved imported font"
  OutlinedButton(onClick = { finishGesture(); chooseFont = true }, modifier = Modifier.fillMaxWidth()) {
    Text("Choose font · $fontLabel")
  }
  if (!ready) Text(
    if (loaded?.sha == sha) "Font unavailable. Choose another font before transferring."
    else "Loading font…",
    color = Color(wardrobe.textSecondary),
  )

  var previewSize by remember { mutableStateOf(IntSize.Zero) }
  val fit = LetterAlchemyRenderer.fit(layout, previewSize.width.toFloat(), previewSize.height.toFloat(), 18f)
  val latestDraft by rememberUpdatedState(draft)
  val latestSelected by rememberUpdatedState(selected)
  val latestScale by rememberUpdatedState(fit.scale)
  val latestReady by rememberUpdatedState(ready)
  Canvas(
    modifier = Modifier.fillMaxWidth().height(224.dp)
      .background(Color(0xFF161510))
      .onSizeChanged { previewSize = it }
      .testTag("alchemy_specimen")
      .pointerInput(Unit) {
        var start: AlchemyDraft? = null
        var dragIndex = 0
        var scale = 1f
        var dx = 0f
        var dy = 0f
        detectDragGestures(
          onDragStart = {
            start = if (latestReady) latestDraft else null
            dragIndex = latestSelected
            scale = latestScale.coerceAtLeast(0.001f)
            dx = 0f; dy = 0f
          },
          onDragCancel = { working = null; start = null },
          onDragEnd = { finishGesture(); start = null },
        ) { change, amount ->
          val original = start
          if (original != null) {
            change.consume()
            dx += amount.x / scale
            dy += amount.y / scale
            working = original.edit(dragIndex) { it.copy(x = it.x + dx, y = it.y + dy) }
          }
        }
      },
  ) {
    val previewFit = LetterAlchemyRenderer.fit(layout, size.width, size.height, 18f)
    drawIntoCanvas { canvas ->
      LetterAlchemyRenderer.draw(canvas.nativeCanvas, layout, previewFit, 0xFFF2E4CD.toInt(), selected, 0xFFE6B866.toInt())
    }
  }
  Text("Tap a letter. Gold ink marks your selection; drag the specimen to move that letter.",
    color = Color(wardrobe.textSecondary))
  Row(
    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    draft.letters.forEachIndexed { index, item ->
      val label = "${index + 1} · ${if (item.text.isBlank()) "Space" else item.text}"
      if (index == selected) {
        Button(onClick = { finishGesture(); chosen = index }, modifier = Modifier.testTag("alchemy_letter_$index")) { Text(label) }
      } else {
        OutlinedButton(onClick = { finishGesture(); chosen = index }, modifier = Modifier.testTag("alchemy_letter_$index")) {
          Text(label)
        }
      }
    }
  }
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    OutlinedButton(enabled = history.past.isNotEmpty(), onClick = { install(history.undo(), true) },
      modifier = Modifier.weight(1f).testTag("alchemy_undo")) { Text("Undo") }
    OutlinedButton(enabled = history.future.isNotEmpty(), onClick = { install(history.redo(), true) },
      modifier = Modifier.weight(1f).testTag("alchemy_redo")) { Text("Redo") }
  }
  if (letter != null) {
    AlchemySlider("Width", letter.width * 100f, 20f..300f, "%", { changeLetter { l -> l.copy(width = it / 100f) } }, ::finishGesture)
    AlchemySlider("Height", letter.height * 100f, 20f..300f, "%", { changeLetter { l -> l.copy(height = it / 100f) } }, ::finishGesture)
    AlchemySlider("Rotation", letter.rotation, -180f..180f, "°", { changeLetter { l -> l.copy(rotation = it) } }, ::finishGesture)
    AlchemySlider("Skew", letter.skew, -45f..45f, "°", { changeLetter { l -> l.copy(skew = it) } }, ::finishGesture)
    AlchemySlider("Horizontal shift", letter.x, -300f..300f, "% em", { changeLetter { l -> l.copy(x = it) } }, ::finishGesture)
    AlchemySlider("Baseline shift", -letter.y, -200f..200f, "% em", { changeLetter { l -> l.copy(y = -it) } }, ::finishGesture)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedButton(onClick = { commit(draft.edit(selected) { it.copy(mirrored = !it.mirrored) }) },
        modifier = Modifier.weight(1f)) { Text(if (letter.mirrored) "Unmirror" else "Mirror") }
      OutlinedButton(onClick = { commit(draft.edit(selected) { AlchemyLetter(it.text) }) },
        modifier = Modifier.weight(1f)) { Text("Reset letter") }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedButton(enabled = draft.letters.size < AlchemyDraft.MAX_LETTERS,
        onClick = { chosen = selected + 1; commit(draft.duplicate(selected), true) },
        modifier = Modifier.weight(1f)) { Text("Duplicate") }
      OutlinedButton(enabled = draft.letters.size > 1,
        onClick = { commit(draft.remove(selected), true) },
        modifier = Modifier.weight(1f)) { Text("Remove") }
    }
  }

  Button(
    enabled = hasDocument && ready && layout.ink.isNotEmpty() && !isBusy,
    onClick = { finishGesture(); onTransfer(draft, face, 0xFFF2E4CD.toInt()) },
    modifier = Modifier.fillMaxWidth().testTag("alchemy_transfer"),
  ) { Text(if (isBusy) "Working…" else "Send artwork to Workstation") }
  if (!hasDocument) Text("Open or create a composition in Workstation first. Your draft will remain here.",
    color = Color(wardrobe.textSecondary))
  Text("Transfer adds a transparent image layer (up to 2048 px). The original draft remains editable here; this is not a compiled font or a vector layer.",
    color = Color(wardrobe.textSecondary))
  Text("Up to 48 independent letter occurrences. Outline fonts are supported; connected scripts and color emoji are not guaranteed.",
    color = Color(wardrobe.textSecondary))

  if (chooseFont) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(fonts, query) {
      fonts.filter { "${it.familyName} ${it.styleName}".contains(query, ignoreCase = true) }
        .sortedBy { it.familyName.lowercase() }
    }
    AlertDialog(
      onDismissRequest = { chooseFont = false },
      title = { Text("Choose a typeface") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          OutlinedTextField(value = query, onValueChange = { query = it },
            label = { Text("Search imported fonts") }, singleLine = true)
          TextButton(onClick = { commit(draft.copy(fontSha = null)); chooseFont = false }) {
            Text("House display font")
          }
          if (filtered.isEmpty()) Text("No matching imported fonts.")
          LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
            items(filtered, key = { it.sha256 }) { font ->
              TextButton(onClick = { commit(draft.copy(fontSha = font.sha256)); chooseFont = false }) {
                Text("${font.familyName} · ${font.styleName}")
              }
            }
          }
        }
      },
      confirmButton = { TextButton(onClick = { chooseFont = false }) { Text("Close") } },
    )
  }
}

@Composable
private fun AlchemySlider(
  label: String, value: Float, range: ClosedFloatingPointRange<Float>, unit: String,
  onChange: (Float) -> Unit, onFinished: () -> Unit,
) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label)
    Text("${value.roundToInt()}$unit")
  }
  Slider(value = value.coerceIn(range), onValueChange = onChange,
    valueRange = range, onValueChangeFinished = onFinished,
    modifier = Modifier.fillMaxWidth().testTag("alchemy_slider_${label.lowercase().replace(' ', '_')}"))
}
