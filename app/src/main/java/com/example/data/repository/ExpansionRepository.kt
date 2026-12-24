package com.example.data.repository

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.local.CallilatheDatabase
import com.example.data.local.CustomBrushEntity
import com.example.data.local.HistoryBranchEntity
import com.example.data.local.IdentityKitEntity
import com.example.data.local.ReincarnationEntity
import com.example.data.local.SpecimenItemEntity
import com.example.data.local.TypographicStyleEntity
import com.example.domain.model.CustomBrushSpec
import com.example.domain.model.ExpansionCodec
import com.example.domain.model.GestureActionType
import com.example.domain.model.GestureMappingPreferences
import com.example.domain.model.HistoryBranchNode
import com.example.domain.model.IdentityKit
import com.example.domain.model.LetterCaseMode
import com.example.domain.model.OrnamentKind
import com.example.domain.model.ReincarnationBlueprint
import com.example.domain.model.SpecimenBoardItem
import com.example.domain.model.SpecimenItemKind
import com.example.domain.model.TypographicStylePreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.expansionPrefsStore by preferencesDataStore(name = "callilathe_expansion_prefs")

class ExpansionRepository(private val context: Context, db: CallilatheDatabase) {

  private val dao = db.expansionDao()

  private val keyDoubleTap = stringPreferencesKey("gesture_double_tap")
  private val keyTwoFinger = stringPreferencesKey("gesture_two_finger")
  private val keyThreeFinger = stringPreferencesKey("gesture_three_finger")
  private val keyLongPress = stringPreferencesKey("gesture_long_press")

  // ── Gesture Mapping (DataStore) ──

  val gesturePreferences: Flow<GestureMappingPreferences> =
    context.expansionPrefsStore.data.map { p ->
      GestureMappingPreferences(
        doubleTap = runCatching { GestureActionType.valueOf(p[keyDoubleTap] ?: "") }.getOrDefault(GestureActionType.RESET_FIT),
        twoFingerTap = runCatching { GestureActionType.valueOf(p[keyTwoFinger] ?: "") }.getOrDefault(GestureActionType.UNDO),
        threeFingerTap = runCatching { GestureActionType.valueOf(p[keyThreeFinger] ?: "") }.getOrDefault(GestureActionType.REDO),
        longPressStage = runCatching { GestureActionType.valueOf(p[keyLongPress] ?: "") }.getOrDefault(GestureActionType.TOGGLE_FOCUS),
      )
    }

  suspend fun saveGesturePreferences(prefs: GestureMappingPreferences) {
    context.expansionPrefsStore.edit { p ->
      p[keyDoubleTap] = prefs.doubleTap.name
      p[keyTwoFinger] = prefs.twoFingerTap.name
      p[keyThreeFinger] = prefs.threeFingerTap.name
      p[keyLongPress] = prefs.longPressStage.name
    }
  }

  // ── E06: Typographic Style Presets ──

  val typographicStyles: Flow<List<TypographicStylePreset>> =
    dao.observeTypographicStyles().map { rows -> rows.mapNotNull(::decodeStyle) }

  suspend fun saveTypographicStyle(style: TypographicStylePreset) {
    val o = JSONObject()
      .put("fontSha256", style.fontSha256 ?: JSONObject.NULL)
      .put("fontDisplayName", style.fontDisplayName)
      .put("fontSizePx", style.fontSizePx.toDouble())
      .put("letterSpacingPx", style.letterSpacingPx.toDouble())
      .put("lineHeightMultiplier", style.lineHeightMultiplier.toDouble())
      .put("colorArgb", style.colorArgb)
      .put("letterCase", style.letterCase.name)
      .put("outlineOnly", style.outlineOnly)
      .put("strokeWidthPx", style.strokeWidthPx.toDouble())
      .put("strokeColorArgb", style.strokeColorArgb)
      .put("materialFill", ExpansionCodec.encodeMaterialFill(style.materialFill))
      .put("variableAxes", ExpansionCodec.encodeVariableAxes(style.variableAxes))
    dao.upsertTypographicStyle(TypographicStyleEntity(style.id, style.name, o.toString(), System.currentTimeMillis()))
  }

  suspend fun deleteTypographicStyle(id: String) = dao.deleteTypographicStyle(id)

  private fun decodeStyle(e: TypographicStyleEntity): TypographicStylePreset? = runCatching {
    val o = JSONObject(e.payloadJson)
    TypographicStylePreset(
      id = e.id,
      name = e.name,
      fontSha256 = if (o.isNull("fontSha256")) null else o.optString("fontSha256").ifBlank { null },
      fontDisplayName = o.optString("fontDisplayName", "Bodoni Moda Italic"),
      fontSizePx = o.optDouble("fontSizePx", 140.0).toFloat(),
      letterSpacingPx = o.optDouble("letterSpacingPx", 0.0).toFloat(),
      lineHeightMultiplier = o.optDouble("lineHeightMultiplier", 1.2).toFloat(),
      colorArgb = o.optInt("colorArgb", 0xFFE7D7B5.toInt()),
      letterCase = runCatching { LetterCaseMode.valueOf(o.optString("letterCase", "NORMAL")) }.getOrDefault(LetterCaseMode.NORMAL),
      outlineOnly = o.optBoolean("outlineOnly", false),
      strokeWidthPx = o.optDouble("strokeWidthPx", 0.0).toFloat(),
      strokeColorArgb = o.optInt("strokeColorArgb", 0xFFFFFFFF.toInt()),
      materialFill = o.optJSONObject("materialFill")?.let(ExpansionCodec::decodeMaterialFill) ?: com.example.domain.model.MaterialFillSpec(),
      variableAxes = o.optJSONObject("variableAxes")?.let(ExpansionCodec::decodeVariableAxes) ?: com.example.domain.model.VariableFontAxes(),
      updatedAt = e.updatedAt,
    )
  }.getOrNull()

  // ── E08: Identity Kits ──

  val identityKits: Flow<List<IdentityKit>> =
    dao.observeIdentityKits().map { rows -> rows.mapNotNull(::decodeKit) }

  suspend fun saveIdentityKit(kit: IdentityKit) {
    val o = JSONObject()
      .put("description", kit.description)
      .put("primaryFontSha256", kit.primaryFontSha256 ?: JSONObject.NULL)
      .put("primaryFontName", kit.primaryFontName)
      .put("secondaryFontSha256", kit.secondaryFontSha256 ?: JSONObject.NULL)
      .put("secondaryFontName", kit.secondaryFontName)
      .put("logoAssetSha256", kit.logoAssetSha256 ?: JSONObject.NULL)
      .put("signatureText", kit.signatureText)
      .put("paletteColorsArgb", JSONArray(kit.paletteColorsArgb))
      .put("materialAssetSha256s", JSONArray(kit.materialAssetSha256s))
      .put("defaultOrnament", kit.defaultOrnament.name)
      .put("templateDocumentJson", kit.templateDocumentJson ?: JSONObject.NULL)
    dao.upsertIdentityKit(IdentityKitEntity(kit.id, kit.name, o.toString(), System.currentTimeMillis()))
  }

  suspend fun deleteIdentityKit(id: String) = dao.deleteIdentityKit(id)

  private fun decodeKit(e: IdentityKitEntity): IdentityKit? = runCatching {
    val o = JSONObject(e.payloadJson)
    val palArr = o.optJSONArray("paletteColorsArgb")
    val colors = if (palArr != null) List(palArr.length()) { palArr.optInt(it, 0xFF100D14.toInt()) } else emptyList()
    val matArr = o.optJSONArray("materialAssetSha256s")
    val mats = if (matArr != null) List(matArr.length()) { matArr.optString(it) }.filter { it.isNotBlank() } else emptyList()
    IdentityKit(
      id = e.id,
      name = e.name,
      description = o.optString("description", ""),
      primaryFontSha256 = if (o.isNull("primaryFontSha256")) null else o.optString("primaryFontSha256").ifBlank { null },
      primaryFontName = o.optString("primaryFontName", "Bodoni Moda Italic"),
      secondaryFontSha256 = if (o.isNull("secondaryFontSha256")) null else o.optString("secondaryFontSha256").ifBlank { null },
      secondaryFontName = o.optString("secondaryFontName", "DM Sans"),
      logoAssetSha256 = if (o.isNull("logoAssetSha256")) null else o.optString("logoAssetSha256").ifBlank { null },
      signatureText = o.optString("signatureText", ""),
      paletteColorsArgb = colors.ifEmpty { listOf(0xFF100D14.toInt(), 0xFFC00065.toInt(), 0xFFE7D7B5.toInt()) },
      materialAssetSha256s = mats,
      defaultOrnament = runCatching { OrnamentKind.valueOf(o.optString("defaultOrnament", "FRAME")) }.getOrDefault(OrnamentKind.FRAME),
      templateDocumentJson = if (o.isNull("templateDocumentJson")) null else o.optString("templateDocumentJson").ifBlank { null },
      updatedAt = e.updatedAt,
    )
  }.getOrNull()

  // ── E09: Reincarnation Blueprints ──

  val reincarnations: Flow<List<ReincarnationBlueprint>> =
    dao.observeReincarnations().map { rows -> rows.mapNotNull(::decodeReincarnation) }

  suspend fun saveReincarnation(bp: ReincarnationBlueprint) {
    val o = JSONObject()
      .put("sourceProjectTitle", bp.sourceProjectTitle)
      .put("notes", bp.notes)
      .put("snapshotDocumentJson", bp.snapshotDocumentJson)
    dao.upsertReincarnation(
      ReincarnationEntity(
        id = bp.id,
        name = bp.name,
        tagsCsv = bp.tags.joinToString(","),
        payloadJson = o.toString(),
        createdAt = bp.createdAt,
      ),
    )
  }

  suspend fun deleteReincarnation(id: String) = dao.deleteReincarnation(id)

  private fun decodeReincarnation(e: ReincarnationEntity): ReincarnationBlueprint? = runCatching {
    val o = JSONObject(e.payloadJson)
    ReincarnationBlueprint(
      id = e.id,
      name = e.name,
      sourceProjectTitle = o.optString("sourceProjectTitle", ""),
      tags = e.tagsCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() },
      notes = o.optString("notes", ""),
      snapshotDocumentJson = o.optString("snapshotDocumentJson", ""),
      createdAt = e.createdAt,
    ).takeIf { it.snapshotDocumentJson.isNotBlank() }
  }.getOrNull()

  // ── E07: Specimen Chamber ──

  val specimenItems: Flow<List<SpecimenBoardItem>> =
    dao.observeSpecimenItems().map { rows ->
      rows.map { e ->
        SpecimenBoardItem(
          id = e.id,
          kind = runCatching { SpecimenItemKind.valueOf(e.kind) }.getOrDefault(SpecimenItemKind.NOTE),
          label = e.label,
          content = e.content,
          refId = e.refId,
          colorArgb = e.colorArgb,
          createdAt = e.createdAt,
        )
      }
    }

  suspend fun saveSpecimenItem(item: SpecimenBoardItem) {
    dao.upsertSpecimenItem(
      SpecimenItemEntity(item.id, item.kind.name, item.label, item.content, item.refId, item.colorArgb, item.createdAt),
    )
  }

  suspend fun deleteSpecimenItem(id: String) = dao.deleteSpecimenItem(id)

  // ── E10: Custom Brushes & Branching History ──

  val customBrushes: Flow<List<CustomBrushSpec>> =
    dao.observeCustomBrushes().map { rows -> rows.mapNotNull(::decodeBrush) }

  suspend fun saveCustomBrush(b: CustomBrushSpec) {
    val o = JSONObject()
      .put("diameterPercent", b.diameterPercent.toDouble())
      .put("hardnessPercent", b.hardnessPercent.toDouble())
      .put("flowPercent", b.flowPercent.toDouble())
      .put("spacingPercent", b.spacingPercent.toDouble())
      .put("scatterPercent", b.scatterPercent.toDouble())
      .put("tintArgb", b.tintArgb)
      .put("isEraser", b.isEraser)
    dao.upsertCustomBrush(CustomBrushEntity(b.id, b.name, o.toString(), System.currentTimeMillis()))
  }

  suspend fun deleteCustomBrush(id: String) = dao.deleteCustomBrush(id)

  private fun decodeBrush(e: CustomBrushEntity): CustomBrushSpec? = runCatching {
    val o = JSONObject(e.payloadJson)
    CustomBrushSpec(
      id = e.id,
      name = e.name,
      diameterPercent = o.optDouble("diameterPercent", 12.0).toFloat(),
      hardnessPercent = o.optDouble("hardnessPercent", 65.0).toFloat(),
      flowPercent = o.optDouble("flowPercent", 100.0).toFloat(),
      spacingPercent = o.optDouble("spacingPercent", 20.0).toFloat(),
      scatterPercent = o.optDouble("scatterPercent", 0.0).toFloat(),
      tintArgb = o.optInt("tintArgb", 0xFFFFFFFF.toInt()),
      isEraser = o.optBoolean("isEraser", false),
      updatedAt = e.updatedAt,
    )
  }.getOrNull()

  val historyBranches: Flow<List<HistoryBranchNode>> =
    dao.observeHistoryBranches().map { rows ->
      rows.map { HistoryBranchNode(it.id, it.projectId, it.parentId, it.label, it.documentJson, it.createdAt) }
    }

  suspend fun saveHistoryBranch(node: HistoryBranchNode) {
    dao.upsertHistoryBranch(HistoryBranchEntity(node.id, node.projectId, node.parentId, node.label, node.documentJson, node.createdAt))
  }

  suspend fun deleteHistoryBranch(id: String) = dao.deleteHistoryBranch(id)
}
