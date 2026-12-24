package com.example.ui.screens

import android.graphics.Typeface
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.FontEntity
import com.example.data.repository.AssetStorageRepository
import com.example.domain.model.ChamberKey
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.ChamberHeaderBar
import com.example.ui.theme.ArmedElegancePalette
import com.example.ui.theme.ArmedGlyph
import com.example.ui.theme.ArmedGlyphButton
import com.example.ui.theme.ArmedGlyphIcon
import com.example.ui.theme.ArmedStarDivider
import com.example.ui.theme.BodoniModaFamily
import com.example.ui.theme.DmMonoFamily
import com.example.ui.theme.DmSansFamily
import com.example.ui.theme.LocalActiveWardrobe
import com.example.ui.theme.VelvetAtmosphereBackdrop
import com.example.domain.font.SfntParser
import com.example.domain.model.FontSmartCollection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import androidx.compose.runtime.LaunchedEffect
import com.example.ui.theme.LocalVestiaryTypography
import com.example.domain.model.TypographyRole
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class FontFilterTab(val label: String) {
  ALL("A – Z"),
  FAVORITES("FAVORITES"),
  RECENT("RECENT"),
  TRIBUNAL("TRIBUNAL"),
}

private data class FontFamilyGroup(
  val familyName: String,
  val primary: FontEntity,
  val variants: List<FontEntity>,
)

private val PRESET_FONT_TAGS = listOf("Display", "Serif", "Editorial", "Blackletter", "Script", "Mono", "Type Atelier")
private val AZ_LETTERS = ('A'..'Z').map { it.toString() }

@Composable
fun FontFoundryScreen(
  fonts: List<FontEntity>,
  selectedFontSha256: String?,
  isBusy: Boolean,
  loadTypefaceAsync: suspend (String?) -> Typeface?,
  onImportFontUris: (List<Uri>) -> Unit,
  onSelectFont: (FontEntity?) -> Unit,
  onToggleFavorite: (FontEntity) -> Unit,
  onToggleFontCollection: (String, String) -> Unit,
  onExportFontsBackupUri: (Uri) -> Unit,
  onOpenTypeAtelier: () -> Unit = {},
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler { onBack() }

  val scope = rememberCoroutineScope()
  val listState = rememberLazyListState()

  var query by remember { mutableStateOf("") }
  var filter by remember { mutableStateOf(FontFilterTab.ALL) }
  var smartCollection by remember { mutableStateOf(FontSmartCollection.ALL) }
  var anonymousAudition by remember { mutableStateOf(false) }
  var tribunalTitles by remember { mutableStateOf(listOf("CALLILATHE", "LILAC", "THE CALL", "ARMED ELEGANCE")) }
  var activeTitleIdx by remember { mutableStateOf(0) }
  var newTitleDraft by remember { mutableStateOf("") }
  var matchedWidthDp by remember { mutableFloatStateOf(300f) }
  var groupedMode by remember { mutableStateOf(true) }
  var selectedTag by remember { mutableStateOf<String?>(null) }
  var specimenText by remember { mutableStateOf("") }
  var specimenSizeSp by remember { mutableFloatStateOf(20f) }
  var expandedFamilies by remember { mutableStateOf<Set<String>>(emptySet()) }
  var tagTargetFont by remember { mutableStateOf<FontEntity?>(null) }
  var customTagDraft by remember { mutableStateOf("") }
  var capabilitiesCache by remember { mutableStateOf<Map<String, SfntParser.SfntCapabilities>>(emptyMap()) }

  val fontPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
      if (uris.isNotEmpty()) onImportFontUris(uris)
    }

  val backupExportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
      if (uri != null) onExportFontsBackupUri(uri)
    }

  val availableTags =
    remember(fonts) {
      (PRESET_FONT_TAGS + fonts.flatMap { AssetStorageRepository.parseCollections(it.collectionsJson) }).distinct()
    }

  // Memory-bounded background SFNT capability inspection for smart collections & fvar detection
  LaunchedEffect(fonts.size, filter, smartCollection) {
    if (filter == FontFilterTab.TRIBUNAL || smartCollection != FontSmartCollection.ALL) {
      val missing = fonts.filter { !capabilitiesCache.containsKey(it.sha256) }.take(240)
      if (missing.isNotEmpty()) {
        val scanned =
          withContext(Dispatchers.IO) {
            val map = mutableMapOf<String, SfntParser.SfntCapabilities>()
            missing.forEach { f ->
              val file = File(f.filePath)
              if (file.exists() && file.length() in 12..(24 * 1024 * 1024)) {
                runCatching { SfntParser.inspectCapabilities(file.readBytes()) }
                  .getOrNull()
                  ?.let { map[f.sha256] = it }
              }
            }
            map
          }
        if (scanned.isNotEmpty()) {
          capabilitiesCache = capabilitiesCache + scanned
        }
      }
    }
  }

  val filteredFonts =
    remember(fonts, query, filter, selectedTag, smartCollection, capabilitiesCache) {
      val q = query.trim().lowercase()
      val base =
        when (filter) {
          FontFilterTab.ALL, FontFilterTab.TRIBUNAL -> fonts.sortedBy { it.familyName.lowercase() }
          FontFilterTab.FAVORITES -> fonts.filter { it.isFavorite }.sortedBy { it.familyName.lowercase() }
          FontFilterTab.RECENT -> fonts.filter { it.lastUsedAt > 0L }.sortedByDescending { it.lastUsedAt }
        }
      base.filter { f ->
        val matchesQuery =
          q.isEmpty() ||
            f.familyName.lowercase().contains(q) ||
            f.styleName.lowercase().contains(q) ||
            f.fileName.lowercase().contains(q)
        val tags = AssetStorageRepository.parseCollections(f.collectionsJson)
        val matchesTag = selectedTag == null || tags.contains(selectedTag)
        val caps = capabilitiesCache[f.sha256]
        val matchesSmart =
          when (smartCollection) {
            FontSmartCollection.ALL -> true
            FontSmartCollection.FAVORITES -> f.isFavorite
            FontSmartCollection.RECENT -> f.lastUsedAt > 0L
            FontSmartCollection.EXTENDED_LATIN -> caps?.hasExtendedLatin == true
            FontSmartCollection.DIGITS -> caps?.hasDigits37 == true
            FontSmartCollection.VARIABLE_AXES -> caps?.isVariable == true
            FontSmartCollection.TYPE_ATELIER -> tags.any { it.equals("Type Atelier", true) }
          }
        matchesQuery && matchesTag && matchesSmart
      }
    }

  val activeTribunalTitle = tribunalTitles.getOrElse(activeTitleIdx) { "CALLILATHE" }

  val groupedFamilies =
    remember(filteredFonts) {
      filteredFonts
        .groupBy { it.familyName }
        .entries
        .map { (fam, list) ->
          val sortedVars = list.sortedBy { it.styleName.lowercase() }
          val primary = sortedVars.firstOrNull { it.styleName.equals("Regular", true) } ?: sortedVars.first()
          FontFamilyGroup(fam, primary, sortedVars)
        }
    }

  val wc = LocalActiveWardrobe.current.colors
  VelvetAtmosphereBackdrop(modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding(),
    ) {
      ChamberHeaderBar(
        chamberKey = ChamberKey.FONT_FOUNDRY,
        defaultTitle = stringResource(R.string.foundry_title),
        onBack = onBack,
        backContentDescription = stringResource(R.string.a11y_back),
        backTestTag = "foundry_back_button",
        trailingContent = {
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            ArmedActionButton(
              label = "TYPE ATELIER",
              onClick = onOpenTypeAtelier,
              testTag = "foundry_open_type_atelier_button",
            )
            ArmedGlyphButton(
              glyph = ArmedGlyph.ADD,
              contentDescription = stringResource(R.string.foundry_import_cta),
              onClick = { fontPickerLauncher.launch(arrayOf("*/*")) },
              testTag = "foundry_import_top_button",
            )
          }
        },
      )

      ArmedStarDivider(modifier = Modifier.padding(horizontal = 16.dp))

      if (isBusy) {
        LinearProgressIndicator(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          color = androidx.compose.ui.graphics.Color(wc.active),
          trackColor = androidx.compose.ui.graphics.Color(wc.panel),
        )
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Search & Custom Specimen Row
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier =
            Modifier
              .weight(1f)
              .height(48.dp)
              .background(ArmedElegancePalette.Panel, RoundedCornerShape(3.dp))
              .border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp))
              .padding(horizontal = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ArmedGlyphIcon(glyph = ArmedGlyph.SEARCH, tint = ArmedElegancePalette.Platinum, iconSize = 16.dp)
          BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            cursorBrush = SolidColor(ArmedElegancePalette.Active),
            textStyle = TextStyle(fontFamily = DmSansFamily, fontSize = 13.sp, color = ArmedElegancePalette.Ivory),
            modifier = Modifier.weight(1f).testTag("foundry_search_input"),
            decorationBox = { inner ->
              if (query.isEmpty()) {
                Text(stringResource(R.string.foundry_search_hint), fontFamily = DmSansFamily, fontSize = 13.sp, color = ArmedElegancePalette.Platinum.copy(alpha = 0.6f))
              }
              inner()
            },
          )
          if (query.isNotEmpty()) {
            ArmedGlyphButton(glyph = ArmedGlyph.CLOSE, contentDescription = stringResource(R.string.a11y_clear_search), onClick = { query = "" })
          }
        }
      }

      // Custom specimen input + size
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier =
            Modifier
              .weight(1f)
              .height(44.dp)
              .background(ArmedElegancePalette.Noir, RoundedCornerShape(3.dp))
              .border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp))
              .padding(horizontal = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          BasicTextField(
            value = specimenText,
            onValueChange = { specimenText = it },
            singleLine = true,
            cursorBrush = SolidColor(ArmedElegancePalette.Active),
            textStyle = TextStyle(fontFamily = DmSansFamily, fontSize = 13.sp, color = ArmedElegancePalette.Ivory),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
              if (specimenText.isEmpty()) {
                Text("Custom specimen preview text...", fontFamily = DmSansFamily, fontSize = 12.sp, color = ArmedElegancePalette.Platinum.copy(alpha = 0.55f))
              }
              inner()
            },
          )
        }
        Text("${specimenSizeSp.roundToInt()}pt", fontFamily = DmMonoFamily, fontSize = 10.sp, color = ArmedElegancePalette.Poison)
        Slider(
          value = specimenSizeSp,
          onValueChange = { specimenSizeSp = it },
          valueRange = 14f..36f,
          colors = SliderDefaults.colors(thumbColor = ArmedElegancePalette.Ivory, activeTrackColor = ArmedElegancePalette.Active),
          modifier = Modifier.width(88.dp),
        )
      }

      // Filters, Group toggle & Collection tags
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        FontFilterTab.entries.forEach { tab ->
          ArmedActionButton(
            label = tab.label,
            selected = tab == filter,
            onClick = { filter = tab },
            testTag = "foundry_filter_${tab.name.lowercase()}",
          )
        }
        ArmedActionButton(
          label = if (groupedMode) "GROUPED (${groupedFamilies.size})" else "FLAT (${filteredFonts.size})",
          selected = groupedMode,
          onClick = { groupedMode = !groupedMode },
        )
        ArmedActionButton(
          label = "ALL TAGS",
          selected = selectedTag == null,
          onClick = { selectedTag = null },
        )
        availableTags.forEach { tag ->
          ArmedActionButton(
            label = tag.uppercase(),
            selected = selectedTag == tag,
            onClick = { selectedTag = if (selectedTag == tag) null else tag },
          )
        }
      }

      HorizontalDivider(color = ArmedElegancePalette.Line.copy(alpha = 0.65f))

      // M5.6 Title Tribunal controls: smart collections, custom title list, anonymous mode, width match
      if (filter == FontFilterTab.TRIBUNAL) {
        val typeRoles = LocalVestiaryTypography.current
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .background(Color(wc.panel).copy(alpha = 0.85f))
              .padding(horizontal = 14.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            FontSmartCollection.entries.forEach { sc ->
              ArmedActionButton(
                label = sc.label.uppercase(),
                selected = sc == smartCollection,
                onClick = { smartCollection = sc },
                testTag = "tribunal_smart_${sc.name.lowercase()}",
              )
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            tribunalTitles.forEachIndexed { idx, t ->
              ArmedActionButton(
                label = t,
                selected = idx == activeTitleIdx,
                onClick = { activeTitleIdx = idx },
              )
            }
            ArmedActionButton(
              label = if (anonymousAudition) "NAMES: HIDDEN" else "NAMES: SHOWN",
              selected = anonymousAudition,
              onClick = { anonymousAudition = !anonymousAudition },
              testTag = "tribunal_anonymous_toggle",
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            BasicTextField(
              value = newTitleDraft,
              onValueChange = { newTitleDraft = it },
              singleLine = true,
              cursorBrush = SolidColor(Color(wc.active)),
              textStyle = typeRoles.style(TypographyRole.BODY).copy(color = Color(wc.textPrimary)),
              modifier = Modifier.weight(1f).background(Color(wc.stage), RoundedCornerShape(3.dp)).border(1.dp, Color(wc.line), RoundedCornerShape(3.dp)).padding(horizontal = 8.dp, vertical = 8.dp),
              decorationBox = { inner ->
                if (newTitleDraft.isEmpty()) {
                  Text("Add audition title...", style = typeRoles.style(TypographyRole.ANNOTATION), color = Color(wc.textSecondary))
                }
                inner()
              },
            )
            ArmedActionButton(
              label = "+ TITLE",
              onClick = {
                val cleaned = newTitleDraft.trim()
                if (cleaned.isNotEmpty()) {
                  tribunalTitles = tribunalTitles + cleaned
                  activeTitleIdx = tribunalTitles.lastIndex
                  newTitleDraft = ""
                }
              },
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              "WIDTH ${matchedWidthDp.roundToInt()}dp",
              style = typeRoles.style(TypographyRole.NUMERICAL),
              color = Color(wc.textSecondary),
            )
            Slider(
              value = matchedWidthDp,
              onValueChange = { matchedWidthDp = it },
              valueRange = 180f..360f,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }

      Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
        LazyColumn(
          state = listState,
          modifier = Modifier.weight(1f).fillMaxHeight().testTag("foundry_list"),
          contentPadding = PaddingValues(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (filter == FontFilterTab.TRIBUNAL) {
            items(filteredFonts.take(120), key = { "trib_${it.sha256}" }) { font ->
              TribunalAuditionCard(
                font = font,
                title = activeTribunalTitle,
                specimenSizeSp = specimenSizeSp,
                matchedWidthDp = matchedWidthDp,
                anonymous = anonymousAudition,
                isVariable = capabilitiesCache[font.sha256]?.isVariable == true,
                isSelected = font.sha256 == selectedFontSha256,
                loadTypefaceAsync = loadTypefaceAsync,
                onSelect = { onSelectFont(font) },
                onToggleFavorite = { onToggleFavorite(font) },
              )
            }
          } else {
          if (filter == FontFilterTab.ALL && selectedTag == null && (query.isBlank() || "bodoni moda".contains(query.trim().lowercase()))) {
            item(key = "builtin_bodoni") {
              val isSelected = selectedFontSha256 == null
              Surface(
                onClick = { onSelectFont(null) },
                shape = RoundedCornerShape(3.dp),
                color = ArmedElegancePalette.Panel,
                border = BorderStroke(1.dp, if (isSelected) ArmedElegancePalette.Active else ArmedElegancePalette.Line),
                modifier = Modifier.fillMaxWidth().testTag("foundry_item_builtin"),
              ) {
                Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = specimenText.ifBlank { "Bodoni Moda" },
                      fontFamily = BodoniModaFamily,
                      fontSize = specimenSizeSp.sp,
                      color = ArmedElegancePalette.Ivory,
                    )
                    Text("BUILT-IN INTERIM DISPLAY · OFL", fontFamily = DmMonoFamily, fontSize = 10.sp, color = ArmedElegancePalette.Platinum.copy(alpha = 0.75f))
                  }
                  if (isSelected) {
                    ArmedGlyphIcon(glyph = ArmedGlyph.CHECK, tint = ArmedElegancePalette.Poison, iconSize = 18.dp)
                  }
                }
              }
            }
          }

          if (groupedMode) {
            items(groupedFamilies, key = { "fam_${it.familyName}" }) { group ->
              val isExpanded = group.familyName in expandedFamilies
              val hasMulti = group.variants.size > 1
              Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AsyncFontRowCard(
                  font = group.primary,
                  displayTitle = specimenText.ifBlank { group.familyName },
                  subtitle = "${group.variants.size} style${if (group.variants.size == 1) "" else "s"} · ${group.primary.styleName}",
                  specimenSizeSp = specimenSizeSp,
                  isSelected = group.variants.any { it.sha256 == selectedFontSha256 },
                  showExpandToggle = hasMulti,
                  isExpanded = isExpanded,
                  onToggleExpand = {
                    expandedFamilies =
                      if (isExpanded) expandedFamilies - group.familyName else expandedFamilies + group.familyName
                  },
                  loadTypefaceAsync = loadTypefaceAsync,
                  onSelect = { onSelectFont(group.primary) },
                  onToggleFavorite = { onToggleFavorite(group.primary) },
                  onOpenTags = { tagTargetFont = group.primary },
                )
                if (isExpanded && hasMulti) {
                  group.variants.forEach { variant ->
                    AsyncFontRowCard(
                      font = variant,
                      displayTitle = specimenText.ifBlank { "${variant.familyName} — ${variant.styleName}" },
                      subtitle = variant.fileName,
                      specimenSizeSp = (specimenSizeSp - 2f).coerceAtLeast(13f),
                      isSelected = variant.sha256 == selectedFontSha256,
                      showExpandToggle = false,
                      isExpanded = false,
                      onToggleExpand = {},
                      loadTypefaceAsync = loadTypefaceAsync,
                      onSelect = { onSelectFont(variant) },
                      onToggleFavorite = { onToggleFavorite(variant) },
                      onOpenTags = { tagTargetFont = variant },
                      modifier = Modifier.padding(start = 16.dp),
                    )
                  }
                }
              }
            }
          } else {
            items(filteredFonts, key = { it.sha256 }) { font ->
              AsyncFontRowCard(
                font = font,
                displayTitle = specimenText.ifBlank { font.familyName },
                subtitle = "${font.styleName.uppercase()} · ${font.fileName}",
                specimenSizeSp = specimenSizeSp,
                isSelected = font.sha256 == selectedFontSha256,
                showExpandToggle = false,
                isExpanded = false,
                onToggleExpand = {},
                loadTypefaceAsync = loadTypefaceAsync,
                onSelect = { onSelectFont(font) },
                onToggleFavorite = { onToggleFavorite(font) },
                onOpenTags = { tagTargetFont = font },
              )
            }
          }
          }
        }

        // A-Z fast jump rail for 3,867+ font navigation
        if (filter == FontFilterTab.ALL && groupedFamilies.size > 15) {
          Column(
            modifier =
              Modifier
                .fillMaxHeight()
                .width(24.dp)
                .background(ArmedElegancePalette.Noir.copy(alpha = 0.65f))
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
          ) {
            AZ_LETTERS.forEach { letter ->
              Text(
                text = letter,
                fontFamily = DmMonoFamily,
                fontSize = 8.sp,
                color = ArmedElegancePalette.Platinum,
                modifier =
                  Modifier.clickable {
                    val idx =
                      if (groupedMode) {
                        groupedFamilies.indexOfFirst { it.familyName.startsWith(letter, ignoreCase = true) }
                      } else {
                        filteredFonts.indexOfFirst { it.familyName.startsWith(letter, ignoreCase = true) }
                      }
                    if (idx >= 0) {
                      scope.launch { listState.scrollToItem(idx) }
                    }
                  },
              )
            }
          }
        }
      }

      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .background(ArmedElegancePalette.Noir.copy(alpha = 0.92f))
            .border(1.dp, ArmedElegancePalette.Line)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "${fonts.size} FONTS · ${groupedFamilies.size} FAMILIES",
          fontFamily = DmMonoFamily,
          fontSize = 10.sp,
          color = ArmedElegancePalette.Platinum,
          modifier = Modifier.weight(1f),
        )
        ArmedActionButton(
          label = "BACKUP",
          enabled = fonts.isNotEmpty() && !isBusy,
          onClick = { backupExportLauncher.launch("Callilathe_Fonts_Backup.json") },
        )
        Surface(
          onClick = { fontPickerLauncher.launch(arrayOf("*/*")) },
          shape = RoundedCornerShape(3.dp),
          color = ArmedElegancePalette.Noir,
          border = BorderStroke(1.5.dp, ArmedElegancePalette.Magenta),
          modifier = Modifier.height(48.dp).testTag("foundry_import_button"),
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
            Text(stringResource(R.string.foundry_import_cta), fontFamily = DmSansFamily, fontSize = 12.sp, letterSpacing = 1.4.sp, color = ArmedElegancePalette.Ivory)
          }
        }
      }
    }
  }

  tagTargetFont?.let { font ->
    val currentTags = remember(font.sha256, font.collectionsJson) { AssetStorageRepository.parseCollections(font.collectionsJson) }
    AlertDialog(
      onDismissRequest = { tagTargetFont = null },
      containerColor = ArmedElegancePalette.Panel,
      title = { Text("COLLECTIONS · ${font.familyName}", color = ArmedElegancePalette.Ivory) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            availableTags.forEach { tag ->
              ArmedActionButton(
                label = tag,
                selected = tag in currentTags,
                onClick = { onToggleFontCollection(font.sha256, tag) },
              )
            }
          }
          OutlinedTextField(
            value = customTagDraft,
            onValueChange = { customTagDraft = it },
            singleLine = true,
            label = { Text("Add custom tag") },
          )
        }
      },
      confirmButton = {
        TextButton(onClick = {
          val t = customTagDraft.trim()
          if (t.isNotEmpty()) {
            onToggleFontCollection(font.sha256, t)
            customTagDraft = ""
          }
          tagTargetFont = null
        }) { Text("DONE", color = ArmedElegancePalette.Active) }
      },
    )
  }
}

@Composable
private fun AsyncFontRowCard(
  font: FontEntity,
  displayTitle: String,
  subtitle: String,
  specimenSizeSp: Float,
  isSelected: Boolean,
  showExpandToggle: Boolean,
  isExpanded: Boolean,
  onToggleExpand: () -> Unit,
  loadTypefaceAsync: suspend (String?) -> Typeface?,
  onSelect: () -> Unit,
  onToggleFavorite: () -> Unit,
  onOpenTags: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val loadedTypeface by produceState<Typeface?>(initialValue = null, key1 = font.sha256) {
    value = loadTypefaceAsync(font.sha256)
  }
  val composeFamily = remember(loadedTypeface) { loadedTypeface?.let { FontFamily(it) } }
  val tags = remember(font.collectionsJson) { AssetStorageRepository.parseCollections(font.collectionsJson) }

  Surface(
    onClick = onSelect,
    shape = RoundedCornerShape(3.dp),
    color = ArmedElegancePalette.Panel,
    border = BorderStroke(1.dp, if (isSelected) ArmedElegancePalette.Active else ArmedElegancePalette.Line),
    modifier = modifier.fillMaxWidth().testTag("foundry_item_${font.sha256}"),
  ) {
    Row(
      modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = displayTitle,
          fontFamily = composeFamily ?: DmSansFamily,
          fontSize = specimenSizeSp.sp,
          color = ArmedElegancePalette.Ivory,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = if (tags.isEmpty()) subtitle else "$subtitle · ${tags.joinToString(", ")}",
          fontFamily = DmMonoFamily,
          fontSize = 10.sp,
          color = ArmedElegancePalette.Platinum.copy(alpha = 0.78f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (isSelected) {
        ArmedGlyphIcon(glyph = ArmedGlyph.CHECK, tint = ArmedElegancePalette.Poison, iconSize = 16.dp, modifier = Modifier.padding(end = 4.dp))
      }
      if (showExpandToggle) {
        ArmedActionButton(label = if (isExpanded) "−" else "+", onClick = onToggleExpand)
      }
      ArmedActionButton(label = "TAG", onClick = onOpenTags)
      IconButton(onClick = onToggleFavorite, modifier = Modifier.testTag("foundry_fav_${font.sha256}")) {
        Icon(
          imageVector = if (font.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
          contentDescription = stringResource(R.string.a11y_toggle_font_favorite, font.familyName),
          tint = if (font.isFavorite) ArmedElegancePalette.Active else ArmedElegancePalette.Platinum,
        )
      }
    }
  }
}

@Composable
private fun TribunalAuditionCard(
  font: FontEntity,
  title: String,
  specimenSizeSp: Float,
  matchedWidthDp: Float,
  anonymous: Boolean,
  isVariable: Boolean,
  isSelected: Boolean,
  loadTypefaceAsync: suspend (String?) -> Typeface?,
  onSelect: () -> Unit,
  onToggleFavorite: () -> Unit,
) {
  val wc = LocalActiveWardrobe.current.colors
  val typeRoles = LocalVestiaryTypography.current
  val loadedTypeface by produceState<Typeface?>(initialValue = null, key1 = font.sha256) {
    value = loadTypefaceAsync(font.sha256)
  }
  val composeFamily = remember(loadedTypeface) { loadedTypeface?.let { FontFamily(it) } }
  val diagnostics =
    remember(loadedTypeface, title, specimenSizeSp, matchedWidthDp) {
      if (loadedTypeface == null) {
        Pair(emptyList<String>(), false)
      } else {
        val paint = android.graphics.Paint().apply {
          typeface = loadedTypeface
          textSize = specimenSizeSp * 2.2f
        }
        val missing =
          title.filter { it.code > 0x20 }.toList().distinct().filter { ch ->
            !runCatching { paint.hasGlyph(ch.toString()) }.getOrDefault(true)
          }.map { it.toString() }
        val widthPx = runCatching { paint.measureText(title) }.getOrDefault(0f)
        val clips = widthPx > matchedWidthDp * 2.2f
        Pair(missing, clips)
      }
    }

  Surface(
    onClick = onSelect,
    shape = RoundedCornerShape(3.dp),
    color = Color(wc.panel),
    border = BorderStroke(1.dp, if (isSelected) Color(wc.active) else Color(wc.line)),
    modifier = Modifier.fillMaxWidth().testTag("tribunal_card_${font.sha256}"),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Box(
        modifier =
          Modifier
            .width(matchedWidthDp.dp)
            .background(Color(wc.stage), RoundedCornerShape(2.dp))
            .border(1.dp, if (diagnostics.second) Color(0xFFD66082) else Color(wc.line).copy(alpha = 0.5f), RoundedCornerShape(2.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
      ) {
        Text(
          text = title,
          fontFamily = composeFamily ?: DmSansFamily,
          fontSize = specimenSizeSp.sp,
          color = Color(wc.textPrimary),
          maxLines = 1,
          overflow = TextOverflow.Clip,
        )
      }
      Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val labelText =
          if (anonymous) {
            "Specimen #${font.sha256.take(4).uppercase()}"
          } else {
            "${font.familyName} · ${font.styleName}"
          }
        Text(
          text = if (isVariable) "$labelText · fvar" else labelText,
          style = typeRoles.style(TypographyRole.ANNOTATION),
          color = Color(wc.textSecondary),
          modifier = Modifier.weight(1f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (diagnostics.first.isNotEmpty()) {
          Text(
            "MISSING: ${diagnostics.first.joinToString("")}",
            style = typeRoles.style(TypographyRole.NUMERICAL),
            color = Color(0xFFD66082),
          )
        } else if (diagnostics.second) {
          Text(
            "CLIPS WIDTH",
            style = typeRoles.style(TypographyRole.NUMERICAL),
            color = Color(0xFFD6A860),
          )
        }
        IconButton(onClick = onToggleFavorite) {
          Icon(
            imageVector = if (font.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
            contentDescription = stringResource(R.string.a11y_toggle_font_favorite, font.familyName),
            tint = if (font.isFavorite) Color(wc.active) else Color(wc.textSecondary),
          )
        }
      }
    }
  }
}
