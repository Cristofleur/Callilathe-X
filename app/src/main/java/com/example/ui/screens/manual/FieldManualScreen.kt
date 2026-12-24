package com.example.ui.screens.manual

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.manual.FieldManualContent
import com.example.domain.manual.FieldManualGroup
import com.example.domain.manual.FieldManualTopic
import com.example.domain.model.ChamberKey
import com.example.domain.model.TypographyRole
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.ArmedCard
import com.example.ui.components.ChamberHeaderBar
import com.example.ui.components.CommandTarget
import com.example.ui.components.SectionLabel
import com.example.ui.theme.LocalActiveWardrobe
import com.example.ui.theme.LocalVestiaryTypography

private enum class ManualFilter(val label: String) {
  ALL("ALL"),
  DEMOS("PRACTICE DEMOS"),
  GLOSSARY("GLOSSARY"),
  ESSENTIALS("ESSENTIALS"),
  FORM_SHADOW("FORM & SHADOW"),
  PRODUCTION("PRODUCTION"),
  PHOTOGRAPHY("PHOTOGRAPHY"),
  MATERIALS("MATERIALS"),
  TYPE_COLOR("TYPE & COLOR"),
  PRESERVATION("PRESERVATION"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FieldManualScreen(
  initialTopicId: String? = null,
  hasActiveProject: Boolean,
  onOpenTarget: (CommandTarget) -> Unit,
  onLoadDemo: (demoId: String, reset: Boolean, destination: CommandTarget) -> Unit,
  onBack: () -> Unit,
  onOpenLesson: ((String, CommandTarget) -> Unit)? = null,
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val wc = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current

  var searchQuery by remember { mutableStateOf("") }
  var selectedFilter by remember { mutableStateOf(ManualFilter.ALL) }
  var expandedTopicIds by remember(initialTopicId) {
    mutableStateOf(if (initialTopicId != null) setOf(initialTopicId) else setOf("start"))
  }

  val q = searchQuery.trim().lowercase()
  val visibleTopics = remember(q, selectedFilter) {
    FieldManualContent.TOPICS.filter { topic ->
      val groupMatch = when (selectedFilter) {
        ManualFilter.ALL -> true
        ManualFilter.DEMOS, ManualFilter.GLOSSARY -> false
        ManualFilter.ESSENTIALS -> topic.group == FieldManualGroup.ESSENTIALS
        ManualFilter.FORM_SHADOW -> topic.group == FieldManualGroup.FORM_SHADOW
        ManualFilter.PRODUCTION -> topic.group == FieldManualGroup.PRODUCTION
        ManualFilter.PHOTOGRAPHY -> topic.group == FieldManualGroup.PHOTOGRAPHY
        ManualFilter.MATERIALS -> topic.group == FieldManualGroup.MATERIALS
        ManualFilter.TYPE_COLOR -> topic.group == FieldManualGroup.TYPE_COLOR
        ManualFilter.PRESERVATION -> topic.group == FieldManualGroup.PRESERVATION
      }
      if (!groupMatch) return@filter false
      if (q.isEmpty()) return@filter true
      listOf(
        topic.title,
        topic.plainName,
        topic.group.label,
        topic.prerequisites,
        topic.howToEnter,
        topic.expectedResult,
        topic.troubleshooting,
        topic.limitations,
        topic.steps.joinToString(" "),
      ).any { it.lowercase().contains(q) }
    }
  }

  val contextualTopic = if (q.isEmpty() && selectedFilter == ManualFilter.ALL) {
    visibleTopics.firstOrNull { it.id == initialTopicId }
  } else null
  val remainingTopics = visibleTopics.filterNot { it.id == contextualTopic?.id }

  val visibleGlossary = remember(q, selectedFilter) {
    val show = selectedFilter == ManualFilter.ALL || selectedFilter == ManualFilter.GLOSSARY || q.isNotEmpty()
    if (!show) emptyList()
    else FieldManualContent.GLOSSARY.filter {
      q.isEmpty() || it.term.lowercase().contains(q) || it.definition.lowercase().contains(q)
    }
  }

  val visibleDemos = remember(q, selectedFilter) {
    val show = selectedFilter == ManualFilter.ALL || selectedFilter == ManualFilter.DEMOS || q.isNotEmpty()
    if (!show) emptyList()
    else FieldManualContent.PRACTICE_DEMOS.filter {
      q.isEmpty() ||
        it.title.lowercase().contains(q) ||
        it.subtitle.lowercase().contains(q) ||
        it.steps.any { s -> s.lowercase().contains(q) }
    }
  }

  fun shareText(mimeType: String, subject: String, body: String) {
    runCatching {
      val intent = Intent(Intent.ACTION_SEND).apply {
        this.type = mimeType
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
      }
      context.startActivity(Intent.createChooser(intent, subject))
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(wc.background))
      .statusBarsPadding()
      .navigationBarsPadding(),
  ) {
    ChamberHeaderBar(
      chamberKey = ChamberKey.FIELD_MANUAL,
      defaultTitle = "FIELD MANUAL",
      onBack = onBack,
      backContentDescription = "Return from Field Manual",
      backTestTag = "manual_back_button",
    )

    Column(
      modifier = Modifier
        .weight(1f)
        .imePadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 12.dp, vertical = 8.dp)
        .testTag("manual_scroll_body"),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        label = { Text("Search the manual") },
        placeholder = { Text("Try shadow, proof, SVG, backup…", fontSize = 12.sp) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("manual_search_input"),
      )

      // Contextual help must open the actual requested lesson, not a distant section.
      contextualTopic?.let { topic ->
        SectionLabel("CURRENT TOOL · ${topic.plainName}", modifier = Modifier.testTag("manual_contextual_topic"))
        ArmedActionButton(
          label = "RETURN TO PREVIOUS SCREEN",
          onClick = onBack,
          modifier = Modifier.fillMaxWidth(),
          testTag = "manual_return_to_tool",
        )
        ManualTopicCard(
          topic = topic,
          expanded = topic.id in expandedTopicIds,
          hasActiveProject = hasActiveProject,
          onToggle = { expandedTopicIds = if (topic.id in expandedTopicIds) expandedTopicIds - topic.id else expandedTopicIds + topic.id },
          onOpenTarget = { target -> if (onOpenLesson != null && target != CommandTarget.ARCHIVE) onOpenLesson(topic.id, target) else onOpenTarget(target) },
        )
      }

      // Intro + search + export
      ArmedCard {
        SectionLabel("OFFLINE OWNER'S REFERENCE · ${FieldManualContent.MANUAL_VERSION}")
        Text(
          "What to select, what to do, what should happen, and what to check when it does not. Works fully offline.",
          style = type.style(TypographyRole.BODY).copy(color = Color(wc.textSecondary), fontSize = 12.sp),
        )
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          ManualFilter.entries.forEach { f ->
            ArmedActionButton(
              label = f.label,
              selected = selectedFilter == f,
              onClick = { selectedFilter = f },
              testTag = "manual_filter_${f.name.lowercase()}",
            )
          }
        }
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          ArmedActionButton(
            label = "EXPAND ALL",
            onClick = { expandedTopicIds = FieldManualContent.TOPICS.map { it.id }.toSet() },
          )
          ArmedActionButton(
            label = "COLLAPSE ALL",
            onClick = { expandedTopicIds = emptySet() },
          )
          ArmedActionButton(
            label = "SHARE HTML",
            onClick = { shareText("text/html", "CALLILATHE X Field Manual (HTML)", FieldManualContent.exportToHtml()) },
            testTag = "manual_export_html_btn",
          )
          ArmedActionButton(
            label = "SHARE MARKDOWN",
            onClick = { shareText("text/plain", "CALLILATHE X Field Manual (Markdown)", FieldManualContent.exportToMarkdown()) },
            testTag = "manual_export_md_btn",
          )
        }
      }

      // Three Golden Rules (shown when unfiltered)
      if (selectedFilter == ManualFilter.ALL && q.isEmpty()) {
        ArmedCard(borderColor = Color(wc.accentSecondary)) {
          SectionLabel("FIRST, THE THREE RULES")
          FieldManualContent.THREE_RULES.forEachIndexed { idx, (head, body) ->
            Text(
              "${idx + 1}. $head — $body",
              style = type.style(TypographyRole.BODY).copy(color = Color(wc.textPrimary), fontSize = 12.sp),
            )
          }
        }
      }

      // Guided Practice Demos (disposable synthetic fixtures only)
      if (visibleDemos.isNotEmpty()) {
        SectionLabel("GUIDED PRACTICE PROJECTS (${visibleDemos.size}) · SYNTHETIC ASSETS ONLY")
        visibleDemos.forEach { demo ->
          ArmedCard {
            Text(
              "DEMO ${demo.code} · ${demo.title}",
              style = type.style(TypographyRole.HEADING).copy(color = Color(wc.accentSecondary), fontSize = 14.sp),
            )
            Text(
              demo.subtitle,
              style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp),
            )
            demo.steps.forEachIndexed { i, step ->
              Text(
                "${i + 1}. $step",
                style = type.style(TypographyRole.BODY).copy(color = Color(wc.textPrimary), fontSize = 12.sp),
              )
            }
            Text(
              demo.resetNote,
              style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 10.sp),
            )
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              ArmedActionButton(
                label = "LOAD DEMO",
                accent = true,
                onClick = { onLoadDemo(demo.id, false, demo.destination) },
                testTag = "manual_load_${demo.id}",
              )
              ArmedActionButton(
                label = "RESET DEMO",
                onClick = { onLoadDemo(demo.id, true, demo.destination) },
                testTag = "manual_reset_${demo.id}",
              )
            }
          }
        }
      }

      // The contextual lesson is already rendered at the top; do not duplicate it.
      if (remainingTopics.isNotEmpty()) {
        SectionLabel("CHAMBERS & TOOLS (${remainingTopics.size})")
        remainingTopics.forEach { topic ->
          ManualTopicCard(
            topic = topic,
            expanded = topic.id in expandedTopicIds || q.isNotEmpty(),
            hasActiveProject = hasActiveProject,
            onToggle = { expandedTopicIds = if (topic.id in expandedTopicIds) expandedTopicIds - topic.id else expandedTopicIds + topic.id },
            onOpenTarget = { target -> if (onOpenLesson != null && target != CommandTarget.ARCHIVE) onOpenLesson(topic.id, target) else onOpenTarget(target) },
          )
        }
      }

      // Plain-language Glossary
      if (visibleGlossary.isNotEmpty()) {
        ArmedCard {
          SectionLabel("PLAIN-LANGUAGE GLOSSARY (${visibleGlossary.size})")
          visibleGlossary.forEach { g ->
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .background(Color(wc.panelElevated), RoundedCornerShape(3.dp))
                .border(1.dp, Color(wc.line), RoundedCornerShape(3.dp))
                .padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(g.term, style = type.style(TypographyRole.BODY).copy(color = Color(wc.accentSecondary), fontSize = 13.sp))
              Text(g.definition, style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textPrimary), fontSize = 11.sp))
            }
          }
        }
      }

      if (visibleTopics.isEmpty() && visibleDemos.isEmpty() && visibleGlossary.isEmpty()) {
        ArmedCard {
          Text(
            "No manual entries matched \"${searchQuery.trim()}\". Clear the search or select ALL.",
            style = type.style(TypographyRole.BODY).copy(color = Color(wc.warning), fontSize = 12.sp),
          )
        }
      }

      // Install / Update / Backup safety footer
      if (selectedFilter == ManualFilter.ALL && q.isEmpty()) {
        ArmedCard {
          SectionLabel("INSTALL, UPDATE & BACKUP SAFETY")
          Text(
            "• Never uninstall Callilathe X to fix an update error — install updates matching com.cristofleur.callilathe with the same signing key.\n" +
              "• An APK or source archive is NOT a backup of your artwork. Use Preservation → Export Archive to safeguard projects, masks, fonts, and palettes.\n" +
              "• Open obligations retained honestly: physical-device checks (Galaxy S23 / A16 5G), RAW/HDR/wide-gamut & learned denoise research, neural matting, and external fontTools TTF validation.",
            style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp),
          )
        }
      }

      Spacer(modifier = Modifier.height(28.dp))
    }
  }
}

@Composable
private fun ManualTopicCard(
  topic: FieldManualTopic,
  expanded: Boolean,
  hasActiveProject: Boolean,
  onToggle: () -> Unit,
  onOpenTarget: (CommandTarget) -> Unit,
) {
  val wc = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current
  Surface(
    color = Color(wc.panel),
    border = BorderStroke(1.dp, if (expanded) Color(wc.active) else Color(wc.line)),
    shape = RoundedCornerShape(3.dp),
    modifier = Modifier.fillMaxWidth().testTag("manual_topic_${topic.id}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .defaultMinSize(minHeight = 48.dp)
          .clickable(onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            topic.title,
            style = type.style(TypographyRole.HEADING).copy(color = Color(wc.textPrimary), fontSize = 14.sp),
          )
          Text(
            "${topic.plainName} · ${topic.group.label}",
            style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 11.sp),
          )
        }
        Text(
          if (expanded) "−" else "+",
          style = type.style(TypographyRole.NUMERICAL).copy(color = Color(wc.accentSecondary), fontSize = 18.sp),
        )
      }

      if (expanded) {
        ManualField("Verification status", topic.verificationStatus)
        ManualField("How to enter", topic.howToEnter)
        ManualField("Before you begin", topic.prerequisites)
        Text(
          "NUMBERED STEPS",
          style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.accentSecondary), fontSize = 10.sp, letterSpacing = 1.sp),
        )
        topic.steps.forEachIndexed { idx, s ->
          Text(
            "${idx + 1}. $s",
            style = type.style(TypographyRole.BODY).copy(color = Color(wc.textPrimary), fontSize = 12.sp),
          )
        }
        ManualField("Expected result", topic.expectedResult)
        ManualField("Save / Undo / Cancel", topic.saveUndoCancel)
        ManualField("If it does not work", topic.troubleshooting)
        ManualField("Limitations", topic.limitations)

        topic.routeTarget?.let { target ->
          val blockedByMissingProject = topic.requiresProject && !hasActiveProject
          ArmedActionButton(
            label = if (blockedByMissingProject) "OPEN ARCHIVE FIRST (PROJECT NEEDED)" else "OPEN ${topic.title.uppercase()} →",
            accent = !blockedByMissingProject,
            onClick = {
              onOpenTarget(if (blockedByMissingProject) CommandTarget.ARCHIVE else target)
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "manual_deeplink_${topic.id}",
          )
        }
      }
    }
  }
}

@Composable
private fun ManualField(label: String, body: String) {
  val wc = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(
      label.uppercase(),
      style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.accentSecondary), fontSize = 10.sp, letterSpacing = 1.sp),
    )
    Text(
      body,
      style = type.style(TypographyRole.BODY).copy(color = Color(wc.textPrimary), fontSize = 12.sp),
    )
  }
}
