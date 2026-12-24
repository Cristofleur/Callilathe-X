package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.local.BookEntity
import com.example.data.local.BrandKitEntity
import com.example.data.local.CallilatheDatabase
import com.example.data.local.CheckpointEntity
import com.example.data.local.EffectStackEntity
import com.example.data.local.PaletteEntity
import com.example.data.local.RecipeEntity
import com.example.data.local.VaultAssetEntity
import com.example.domain.model.AccentThemeChoice
import com.example.domain.model.BasicAdjustments
import com.example.domain.model.BookDocument
import com.example.domain.model.BookPage
import com.example.domain.model.BrandKit
import com.example.domain.model.ChromaticAuthorityState
import com.example.domain.model.CompositionDocument
import com.example.domain.model.DefaultExportFormat
import com.example.domain.model.DocumentCodec
import com.example.domain.dsp.ChromaticCompositionTools
import com.example.domain.model.GradientDirection
import com.example.domain.model.GradientStop
import com.example.domain.model.ImageLayer
import com.example.domain.model.LayerBlendMode
import com.example.domain.model.LayerEffectStack
import com.example.domain.model.LayerEffects
import com.example.domain.model.MaterialTreatmentState
import com.example.domain.model.NamedPalette
import com.example.domain.model.OpticalGradeState
import com.example.domain.model.PaletteGradientSpec
import com.example.domain.model.PersonalizationPreferences
import com.example.domain.model.SavedChromaticRecipe
import com.example.domain.model.SavedSorceryPreset
import com.example.domain.model.SeedPalettes
import com.example.domain.model.ShapeLayer
import com.example.domain.model.TextLayer
import com.example.domain.model.UiDensityMode
import com.example.domain.model.VaultCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

private val Context.personalizationStore: DataStore<Preferences> by preferencesDataStore(name = "callilathe_personalization")

class LibraryRepository(
  private val context: Context,
  private val db: CallilatheDatabase,
) {
  private val dao = db.libraryDao()

  private val keyDensity = stringPreferencesKey("ui_density")
  private val keyAccent = stringPreferencesKey("ui_accent")
  private val keyTexture = floatPreferencesKey("ui_texture_intensity")
  private val keyHighContrast = booleanPreferencesKey("ui_high_contrast")
  private val keyReducedMotion = booleanPreferencesKey("ui_reduced_motion")
  private val keyDefaultHand = booleanPreferencesKey("ui_default_hand")
  private val keyGlyphLabels = booleanPreferencesKey("ui_glyph_labels")
  private val keyTypeScale = floatPreferencesKey("ui_type_scale")
  private val keyTransparentDefault = booleanPreferencesKey("ui_transparent_default")
  private val keyPreferredExport = stringPreferencesKey("ui_preferred_export")

  val personalization: Flow<PersonalizationPreferences> =
    context.personalizationStore.data.map { prefs ->
      PersonalizationPreferences(
        density = runCatching { UiDensityMode.valueOf(prefs[keyDensity] ?: "ADAPTIVE") }.getOrDefault(UiDensityMode.ADAPTIVE),
        accent = runCatching { AccentThemeChoice.valueOf(prefs[keyAccent] ?: "CRIMSON_MAGENTA") }.getOrDefault(AccentThemeChoice.CRIMSON_MAGENTA),
        textureIntensity = (prefs[keyTexture] ?: 0.25f).coerceIn(0f, 1f),
        highContrast = prefs[keyHighContrast] ?: false,
        reducedMotion = prefs[keyReducedMotion] ?: false,
        defaultHandMode = prefs[keyDefaultHand] ?: false,
        showOptionalGlyphLabels = prefs[keyGlyphLabels] ?: true,
        uiTypeScale = (prefs[keyTypeScale] ?: 1f).coerceIn(0.85f, 1.3f),
        transparentNewCanvasDefault = prefs[keyTransparentDefault] ?: true,
        preferredExportFormat = runCatching { DefaultExportFormat.valueOf(prefs[keyPreferredExport] ?: "PNG") }.getOrDefault(DefaultExportFormat.PNG),
      )
    }

  val palettes: Flow<List<NamedPalette>> =
    dao.observePalettes().map { list ->
      list.map { e ->
        NamedPalette(
          id = e.id,
          name = e.name,
          colorsArgb = decodeIntArray(e.colorsJson),
          isBuiltIn = e.isBuiltIn,
          updatedAt = e.updatedAt,
          collectionName = e.collectionName.ifBlank { if (e.isBuiltIn) "Armed Elegance" else "Atelier" },
          tags = e.tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
          sortOrder = e.sortOrder,
          lockedIndices = decodeIntArray(e.lockedIndicesJson).toSet(),
          gradient = decodeGradientSpec(e.gradientStopsJson, e.gradientAngleDeg),
        )
      }
    }

  val recipes: Flow<List<RecipeEntity>> = dao.observeRecipes()

  val chromaticRecipes: Flow<List<SavedChromaticRecipe>> =
    dao.observeRecipes().map { list ->
      list.filter { it.kind == KIND_CHROMATIC_AUTHORITY }.mapNotNull { e ->
        runCatching {
          SavedChromaticRecipe(
            id = e.id,
            name = e.name,
            authorityState = DocumentCodec.decodeChromaticAuthority(JSONObject(e.payloadJson)),
            updatedAt = e.updatedAt,
          )
        }.getOrNull()
      }
    }

  val sorceryPresets: Flow<List<SavedSorceryPreset>> =
    dao.observeRecipes().map { list ->
      val custom =
        list.filter { it.kind == KIND_SORCERY_PRESET }.mapNotNull { e ->
          runCatching {
            SavedSorceryPreset(
              id = e.id,
              name = e.name,
              state = DocumentCodec.decodeSorcery(JSONObject(e.payloadJson)),
              isBuiltIn = false,
            )
          }.getOrNull()
        }
      SeedPalettes.SORCERY_BUILTINS + custom
    }

  val vaultAssets: Flow<List<VaultAssetEntity>> = dao.observeVaultAssets()

  val brandKits: Flow<List<BrandKit>> =
    dao.observeBrandKits().map { list ->
      list.map { e ->
        BrandKit(
          id = e.id,
          name = e.name,
          fontSha256 = e.fontSha256,
          fontDisplayName = e.fontDisplayName,
          colorsArgb = decodeIntArray(e.colorsJson),
          updatedAt = e.updatedAt,
        )
      }
    }

  val effectStacks: Flow<List<LayerEffectStack>> =
    dao.observeEffectStacks().map { list ->
      list.mapNotNull { e ->
        runCatching { decodeEffectStack(e) }.getOrNull()
      }
    }

  val books: Flow<List<BookDocument>> =
    dao.observeBooks().map { list ->
      list.mapNotNull { e -> runCatching { decodeBook(e) }.getOrNull() }
    }

  val checkpoints: Flow<List<CheckpointEntity>> = dao.observeCheckpoints()

  suspend fun ensureSeedPalettes() =
    withContext(Dispatchers.IO) {
      val existingIds = dao.getAllPalettesOnce().map { it.id }.toSet()
      SeedPalettes.ALL.forEachIndexed { idx, seed ->
        if (seed.id !in existingIds) {
          dao.upsertPalette(
            PaletteEntity(
              id = seed.id,
              name = seed.name,
              colorsJson = JSONArray(seed.colorsArgb).toString(),
              isBuiltIn = true,
              updatedAt = seed.updatedAt,
              tagsCsv = "armed,editorial",
              collectionName = "Armed Elegance",
              sortOrder = idx,
            ),
          )
        }
      }
    }

  suspend fun updatePersonalization(transform: (PersonalizationPreferences) -> PersonalizationPreferences) {
    context.personalizationStore.edit { prefs ->
      val current =
        PersonalizationPreferences(
          density = runCatching { UiDensityMode.valueOf(prefs[keyDensity] ?: "ADAPTIVE") }.getOrDefault(UiDensityMode.ADAPTIVE),
          accent = runCatching { AccentThemeChoice.valueOf(prefs[keyAccent] ?: "CRIMSON_MAGENTA") }.getOrDefault(AccentThemeChoice.CRIMSON_MAGENTA),
          textureIntensity = (prefs[keyTexture] ?: 0.25f).coerceIn(0f, 1f),
          highContrast = prefs[keyHighContrast] ?: false,
          reducedMotion = prefs[keyReducedMotion] ?: false,
          defaultHandMode = prefs[keyDefaultHand] ?: false,
          showOptionalGlyphLabels = prefs[keyGlyphLabels] ?: true,
          uiTypeScale = (prefs[keyTypeScale] ?: 1f).coerceIn(0.85f, 1.3f),
          transparentNewCanvasDefault = prefs[keyTransparentDefault] ?: true,
          preferredExportFormat = runCatching { DefaultExportFormat.valueOf(prefs[keyPreferredExport] ?: "PNG") }.getOrDefault(DefaultExportFormat.PNG),
        )
      val next = transform(current)
      prefs[keyDensity] = next.density.name
      prefs[keyAccent] = next.accent.name
      prefs[keyTexture] = next.textureIntensity.coerceIn(0f, 1f)
      prefs[keyHighContrast] = next.highContrast
      prefs[keyReducedMotion] = next.reducedMotion
      prefs[keyDefaultHand] = next.defaultHandMode
      prefs[keyGlyphLabels] = next.showOptionalGlyphLabels
      prefs[keyTypeScale] = next.uiTypeScale.coerceIn(0.85f, 1.3f)
      prefs[keyTransparentDefault] = next.transparentNewCanvasDefault
      prefs[keyPreferredExport] = next.preferredExportFormat.name
    }
  }

  suspend fun savePalette(
    name: String,
    colorsArgb: List<Int>,
    existingId: String? = null,
    collectionName: String = "Atelier",
    tags: List<String> = emptyList(),
    lockedIndices: Set<Int> = emptySet(),
    gradient: PaletteGradientSpec = PaletteGradientSpec(),
  ) {
    withContext(Dispatchers.IO) {
      val clean = name.trim().ifEmpty { "Atelier Palette" }
      val trimmedColors = colorsArgb.take(24)
      val existing = existingId?.let { id -> dao.getAllPalettesOnce().firstOrNull { it.id == id } }
      val nextOrder =
        existing?.sortOrder ?: ((dao.getAllPalettesOnce().maxOfOrNull { it.sortOrder } ?: 0) + 1)
      val cleanTags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(",")
      val validLocks = lockedIndices.filter { it in trimmedColors.indices }.sorted()
      dao.upsertPalette(
        PaletteEntity(
          id = existingId ?: UUID.randomUUID().toString(),
          name = clean,
          colorsJson = JSONArray(trimmedColors).toString(),
          isBuiltIn = false,
          updatedAt = System.currentTimeMillis(),
          tagsCsv = cleanTags,
          collectionName = collectionName.trim().ifEmpty { "Atelier" },
          sortOrder = nextOrder,
          lockedIndicesJson = JSONArray(validLocks).toString(),
          gradientStopsJson = encodeGradientStops(gradient.stops),
          gradientAngleDeg = gradient.angleDeg,
        ),
      )
    }
  }

  suspend fun savePaletteObject(palette: NamedPalette) =
    savePalette(
      name = palette.name,
      colorsArgb = palette.colorsArgb,
      existingId = if (palette.isBuiltIn) null else palette.id,
      collectionName = palette.collectionName,
      tags = palette.tags,
      lockedIndices = palette.lockedIndices,
      gradient = palette.gradient,
    )

  suspend fun updatePaletteMeta(
    palette: NamedPalette,
    newName: String = palette.name,
    newCollection: String = palette.collectionName,
    newTags: List<String> = palette.tags,
    newLocks: Set<Int> = palette.lockedIndices,
  ) {
    withContext(Dispatchers.IO) {
      if (palette.isBuiltIn) {
        // Never mutate built-in seed identity; update only sort/lock metadata in place
        dao.upsertPalette(
          PaletteEntity(
            id = palette.id,
            name = palette.name,
            colorsJson = JSONArray(palette.colorsArgb).toString(),
            isBuiltIn = true,
            updatedAt = System.currentTimeMillis(),
            tagsCsv = newTags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(","),
            collectionName = newCollection.trim().ifEmpty { "Armed Elegance" },
            sortOrder = palette.sortOrder,
            lockedIndicesJson = JSONArray(newLocks.filter { it in palette.colorsArgb.indices }.sorted()).toString(),
            gradientStopsJson = encodeGradientStops(palette.gradient.stops),
            gradientAngleDeg = palette.gradient.angleDeg,
          ),
        )
      } else {
        savePalette(
          name = newName,
          colorsArgb = palette.colorsArgb,
          existingId = palette.id,
          collectionName = newCollection,
          tags = newTags,
          lockedIndices = newLocks,
          gradient = palette.gradient,
        )
      }
    }
  }

  suspend fun reorderPalette(id: String, delta: Int) {
    withContext(Dispatchers.IO) {
      val all = dao.getAllPalettesOnce().toMutableList()
      val idx = all.indexOfFirst { it.id == id }
      if (idx < 0) return@withContext
      val sameGroup = all[idx].isBuiltIn
      val target = (idx + delta).coerceIn(0, all.lastIndex)
      if (target == idx || all[target].isBuiltIn != sameGroup) return@withContext
      val moved = all.removeAt(idx)
      all.add(target, moved)
      all.forEachIndexed { order, entity ->
        dao.updatePaletteSortOrder(entity.id, order)
      }
    }
  }

  suspend fun importPalettesPayload(raw: String): Result<Int> =
    withContext(Dispatchers.IO) {
      val parsed = ChromaticCompositionTools.importPalettesPayload(raw)
      parsed.map { list ->
        var nextOrder = (dao.getAllPalettesOnce().maxOfOrNull { it.sortOrder } ?: 0) + 1
        list.forEach { pal ->
          dao.upsertPalette(
            PaletteEntity(
              id = UUID.randomUUID().toString(),
              name = pal.name,
              colorsJson = JSONArray(pal.colorsArgb.take(24)).toString(),
              isBuiltIn = false,
              updatedAt = System.currentTimeMillis(),
              tagsCsv = pal.tags.joinToString(","),
              collectionName = pal.collectionName.ifBlank { "Imported" },
              sortOrder = nextOrder++,
              lockedIndicesJson = JSONArray(pal.lockedIndices.toList()).toString(),
              gradientStopsJson = encodeGradientStops(pal.gradient.stops),
              gradientAngleDeg = pal.gradient.angleDeg,
            ),
          )
        }
        list.size
      }
    }

  suspend fun exportAllPalettesJson(): String =
    withContext(Dispatchers.IO) {
      val list =
        dao.getAllPalettesOnce().map { e ->
          NamedPalette(
            id = e.id,
            name = e.name,
            colorsArgb = decodeIntArray(e.colorsJson),
            isBuiltIn = e.isBuiltIn,
            updatedAt = e.updatedAt,
            collectionName = e.collectionName,
            tags = e.tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
            sortOrder = e.sortOrder,
            lockedIndices = decodeIntArray(e.lockedIndicesJson).toSet(),
            gradient = decodeGradientSpec(e.gradientStopsJson, e.gradientAngleDeg),
          )
        }
      ChromaticCompositionTools.exportPalettesJson(list)
    }

  suspend fun deletePalette(id: String) = withContext(Dispatchers.IO) { dao.deletePalette(id) }

  suspend fun saveChromaticRecipe(name: String, state: ChromaticAuthorityState) =
    withContext(Dispatchers.IO) {
      dao.upsertRecipe(
        RecipeEntity(
          id = UUID.randomUUID().toString(),
          name = name.trim().ifEmpty { "Chromatic Recipe" },
          kind = KIND_CHROMATIC_AUTHORITY,
          payloadJson = DocumentCodec.encodeChromaticAuthority(state).toString(),
          updatedAt = System.currentTimeMillis(),
        ),
      )
    }

  suspend fun saveOpticalPreset(name: String, state: OpticalGradeState) =
    withContext(Dispatchers.IO) {
      dao.upsertRecipe(
        RecipeEntity(
          id = UUID.randomUUID().toString(),
          name = name.trim().ifEmpty { "Optical Grade" },
          kind = KIND_OPTICAL_GRADE,
          payloadJson = DocumentCodec.encodeOpticalGrade(state).toString(),
          updatedAt = System.currentTimeMillis(),
        ),
      )
    }

  suspend fun saveSorceryPreset(name: String, state: com.example.domain.model.TypographicSorceryState) =
    withContext(Dispatchers.IO) {
      dao.upsertRecipe(
        RecipeEntity(
          id = UUID.randomUUID().toString(),
          name = name.trim().ifEmpty { "Sorcery Preset" },
          kind = KIND_SORCERY_PRESET,
          payloadJson = DocumentCodec.encodeSorcery(state).toString(),
          updatedAt = System.currentTimeMillis(),
        ),
      )
    }

  suspend fun deleteRecipe(id: String) = withContext(Dispatchers.IO) { dao.deleteRecipe(id) }

  suspend fun saveVaultAsset(
    assetSha256: String,
    name: String,
    category: VaultCategory,
    collectionName: String = "General",
    tagsCsv: String = "",
    isProcedural: Boolean = false,
  ): VaultAssetEntity =
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      val entity =
        VaultAssetEntity(
          id = UUID.randomUUID().toString(),
          assetSha256 = assetSha256,
          name = name.trim().ifEmpty { "Vault Material" },
          category = if (category == VaultCategory.ALL) VaultCategory.OTHER.name else category.name,
          collectionName = collectionName.trim().ifEmpty { "General" },
          tagsCsv = tagsCsv.trim(),
          isFavorite = false,
          isProcedural = isProcedural,
          createdAt = now,
          updatedAt = now,
        )
      dao.upsertVaultAsset(entity)
      entity
    }

  suspend fun updateVaultAsset(item: VaultAssetEntity) =
    withContext(Dispatchers.IO) {
      dao.upsertVaultAsset(item.copy(updatedAt = System.currentTimeMillis()))
    }

  suspend fun deleteVaultAsset(id: String) = withContext(Dispatchers.IO) { dao.deleteVaultAsset(id) }

  suspend fun saveBrandKit(
    name: String,
    fontSha256: String?,
    fontDisplayName: String,
    colorsArgb: List<Int>,
  ) = withContext(Dispatchers.IO) {
    dao.upsertBrandKit(
      BrandKitEntity(
        id = UUID.randomUUID().toString(),
        name = name.trim().ifEmpty { "Atelier Kit" },
        fontSha256 = fontSha256,
        fontDisplayName = fontDisplayName,
        colorsJson = JSONArray(colorsArgb).toString(),
        updatedAt = System.currentTimeMillis(),
      ),
    )
  }

  suspend fun deleteBrandKit(id: String) = withContext(Dispatchers.IO) { dao.deleteBrandKit(id) }

  suspend fun saveEffectStack(stack: LayerEffectStack) =
    withContext(Dispatchers.IO) {
      val payload =
        JSONObject()
          .put("blendMode", stack.blendMode.name)
          .put("opacity", stack.opacity.toDouble())
          .put("effects", DocumentCodec.encodeEffects(stack.effects))
          .put("adjustments", DocumentCodec.encodeBasicAdjustments(stack.adjustments))
          .put("materialTreatment", DocumentCodec.encodeMaterialTreatment(stack.materialTreatment))
      stack.opticalGrade?.let { payload.put("opticalGrade", DocumentCodec.encodeOpticalGrade(it)) }
      dao.upsertEffectStack(
        EffectStackEntity(
          id = stack.id,
          name = stack.name.trim().ifEmpty { "Effect Stack" },
          payloadJson = payload.toString(),
          updatedAt = System.currentTimeMillis(),
        ),
      )
    }

  suspend fun deleteEffectStack(id: String) = withContext(Dispatchers.IO) { dao.deleteEffectStack(id) }

  suspend fun upsertBook(book: BookDocument) =
    withContext(Dispatchers.IO) {
      dao.upsertBook(encodeBook(book.copy(updatedAt = System.currentTimeMillis())))
    }

  suspend fun deleteBook(id: String) = withContext(Dispatchers.IO) { dao.deleteBook(id) }

  suspend fun createBookFromDocument(title: String, firstDoc: CompositionDocument): BookDocument {
    val book =
      BookDocument(
        id = UUID.randomUUID().toString(),
        title = title.trim().ifEmpty { "${firstDoc.title} Book" },
        pages = listOf(BookPage(name = "Page 1", document = firstDoc)),
        activePageIndex = 0,
      )
    upsertBook(book)
    return book
  }

  fun applyPaletteColorways(
    doc: CompositionDocument,
    colorsArgb: List<Int>,
  ): CompositionDocument {
    if (colorsArgb.isEmpty()) return doc
    fun slotColor(slot: Int): Int? =
      if (slot in 1..6) colorsArgb[(slot - 1) % colorsArgb.size] else null

    val nextBg = slotColor(doc.backgroundColorSlot) ?: doc.backgroundColorArgb
    val nextLayers =
      doc.layers.map { layer ->
        when (layer) {
          is TextLayer -> {
            val fillSlot = layer.colorSlots["fill"] ?: 0
            val strokeSlot = layer.colorSlots["stroke"] ?: 0
            val nextColor = slotColor(fillSlot) ?: layer.colorArgb
            val nextStroke = slotColor(strokeSlot) ?: layer.effects.strokeColorArgb
            layer.copy(
              colorArgb = nextColor,
              effects = layer.effects.copy(strokeColorArgb = nextStroke),
            )
          }
          is ShapeLayer -> {
            val fillSlot = layer.colorSlots["fill"] ?: 0
            val strokeSlot = layer.colorSlots["stroke"] ?: 0
            val gradSlot = layer.colorSlots["secondary"] ?: 0
            layer.copy(
              fillArgb = slotColor(fillSlot) ?: layer.fillArgb,
              effects =
                layer.effects.copy(
                  strokeColorArgb = slotColor(strokeSlot) ?: layer.effects.strokeColorArgb,
                  secondaryColorArgb = slotColor(gradSlot) ?: layer.effects.secondaryColorArgb,
                ),
            )
          }
          is ImageLayer -> {
            val darkSlot = layer.colorSlots["dark"] ?: 0
            val lightSlot = layer.colorSlots["light"] ?: 0
            val strokeSlot = layer.colorSlots["stroke"] ?: 0
            layer.copy(
              materialTreatment =
                layer.materialTreatment.copy(
                  darkArgb = slotColor(darkSlot) ?: layer.materialTreatment.darkArgb,
                  lightArgb = slotColor(lightSlot) ?: layer.materialTreatment.lightArgb,
                ),
              effects = layer.effects.copy(strokeColorArgb = slotColor(strokeSlot) ?: layer.effects.strokeColorArgb),
            )
          }
        }
      }
    return doc.copy(backgroundColorArgb = nextBg, layers = nextLayers)
  }

  /**
   * Non-destructive selective or composition-wide palette application.
   * Unlike slot-only colorway mapping, this works even on layers without explicit ink slots,
   * cycling palette colors across targeted roles cleanly.
   */
  fun applyPaletteSelective(
    doc: CompositionDocument,
    colorsArgb: List<Int>,
    applyToBackground: Boolean,
    applyToText: Boolean,
    applyToShapes: Boolean,
    applyToImages: Boolean,
    respectExistingSlots: Boolean = false,
  ): CompositionDocument {
    if (colorsArgb.isEmpty()) return doc
    if (respectExistingSlots) return applyPaletteColorways(doc, colorsArgb)
    var colorCursor = if (applyToBackground && colorsArgb.size > 1) 1 else 0
    fun nextColor(): Int = colorsArgb[colorCursor++ % colorsArgb.size]

    val nextBg = if (applyToBackground) colorsArgb.first() else doc.backgroundColorArgb
    val nextLayers =
      doc.layers.map { layer ->
        when (layer) {
          is TextLayer -> if (applyToText) layer.copy(colorArgb = nextColor()) else layer
          is ShapeLayer -> {
            if (!applyToShapes) layer
            else {
              val primary = nextColor()
              val secondary = colorsArgb[colorCursor % colorsArgb.size]
              layer.copy(
                fillArgb = primary,
                effects = layer.effects.copy(secondaryColorArgb = secondary),
              )
            }
          }
          is ImageLayer -> {
            if (!applyToImages) layer
            else {
              val dark = colorsArgb.first()
              val light = colorsArgb.last()
              layer.copy(
                materialTreatment =
                  layer.materialTreatment.copy(
                    darkArgb = dark,
                    lightArgb = light,
                  ),
              )
            }
          }
        }
      }
    return doc.copy(
      backgroundColorArgb = nextBg,
      isTransparent = if (applyToBackground) false else doc.isTransparent,
      layers = nextLayers,
    )
  }

  fun applyGradientToSelectedLayer(
    doc: CompositionDocument,
    gradient: PaletteGradientSpec,
  ): CompositionDocument {
    val selected = doc.selectedLayer ?: return doc
    val sorted = gradient.stops.sortedBy { it.position }
    if (sorted.size < 2) return doc
    val first = sorted.first().colorArgb
    val last = sorted.last().colorArgb
    val dir =
      when {
        kotlin.math.abs(gradient.angleDeg % 180f) < 30f -> GradientDirection.HORIZONTAL
        kotlin.math.abs((gradient.angleDeg % 180f) - 90f) < 30f -> GradientDirection.VERTICAL
        else -> GradientDirection.DIAGONAL
      }
    return doc.copy(
      layers =
        doc.layers.map { layer ->
          if (layer.id != selected.id) layer
          else {
            when (layer) {
              is TextLayer -> layer.copy(colorArgb = first, effects = layer.effects.copy(gradient = dir, secondaryColorArgb = last))
              is ShapeLayer -> layer.copy(fillArgb = first, effects = layer.effects.copy(gradient = dir, secondaryColorArgb = last))
              is ImageLayer -> layer.copy(materialTreatment = layer.materialTreatment.copy(darkArgb = first, lightArgb = last))
            }
          }
        },
    )
  }

  suspend fun saveRecoveryCheckpoint(
    doc: CompositionDocument?,
    label: String,
    projects: List<com.example.data.local.ProjectEntity>,
  ): CheckpointEntity =
    withContext(Dispatchers.IO) {
      val root = JSONObject()
      root.put("format", "callilathe-checkpoint-v2")
      root.put("createdAt", System.currentTimeMillis())
      if (doc != null) {
        root.put("activeDocument", DocumentCodec.encodeToJsonObject(doc))
      }
      val projArr = JSONArray()
      projects.take(32).forEach { p ->
        projArr.put(
          JSONObject()
            .put("id", p.id)
            .put("title", p.title)
            .put("documentJson", p.documentJson),
        )
      }
      root.put("projects", projArr)
      val payload = root.toString()
      val sha = sha256Hex(payload.toByteArray())
      val cp =
        CheckpointEntity(
          id = UUID.randomUUID().toString(),
          projectId = doc?.id,
          label = label.trim().ifEmpty { "Rolling Recovery Checkpoint" },
          payloadJson = payload,
          sha256 = sha,
          createdAt = System.currentTimeMillis(),
        )
      dao.upsertCheckpoint(cp)
      val all = dao.getAllCheckpointsOnce()
      if (all.size > MAX_CHECKPOINTS) {
        all.drop(MAX_CHECKPOINTS).forEach { dao.deleteCheckpoint(it.id) }
      }
      cp
    }

  suspend fun verifyCheckpointChecksum(cp: CheckpointEntity): Boolean =
    withContext(Dispatchers.Default) {
      sha256Hex(cp.payloadJson.toByteArray()) == cp.sha256
    }

  private fun decodeIntArray(json: String): List<Int> =
    runCatching {
      val arr = JSONArray(json)
      List(arr.length()) { i -> arr.getInt(i) }
    }.getOrDefault(emptyList())

  private fun encodeGradientStops(stops: List<GradientStop>): String {
    val arr = JSONArray()
    stops.forEach { s ->
      arr.put(JSONObject().put("p", s.position.toDouble()).put("c", s.colorArgb))
    }
    return arr.toString()
  }

  private fun decodeGradientSpec(stopsJson: String, angleDeg: Float): PaletteGradientSpec =
    runCatching {
      val arr = JSONArray(stopsJson)
      val stops =
        (0 until arr.length()).mapNotNull { i ->
          val o = arr.optJSONObject(i) ?: return@mapNotNull null
          GradientStop(
            position = o.optDouble("p", 0.0).toFloat().coerceIn(0f, 1f),
            colorArgb = o.optInt("c", 0xFF100D14.toInt()),
          )
        }
      PaletteGradientSpec(stops = stops, angleDeg = angleDeg)
    }.getOrDefault(PaletteGradientSpec())

  private fun decodeEffectStack(e: EffectStackEntity): LayerEffectStack {
    val o = JSONObject(e.payloadJson)
    return LayerEffectStack(
      id = e.id,
      name = e.name,
      blendMode = LayerBlendMode.fromLegacy(o.optString("blendMode", "NORMAL")),
      opacity = o.optDouble("opacity", 1.0).toFloat().coerceIn(0f, 1f),
      effects = o.optJSONObject("effects")?.let(DocumentCodec::decodeEffects) ?: LayerEffects(),
      adjustments = o.optJSONObject("adjustments")?.let(DocumentCodec::decodeBasicAdjustments) ?: BasicAdjustments(),
      materialTreatment = o.optJSONObject("materialTreatment")?.let(DocumentCodec::decodeMaterialTreatment) ?: MaterialTreatmentState(),
      opticalGrade = o.optJSONObject("opticalGrade")?.let(DocumentCodec::decodeOpticalGrade),
      updatedAt = e.updatedAt,
    )
  }

  private fun encodeBook(book: BookDocument): BookEntity {
    val pagesArr = JSONArray()
    book.pages.forEach { p ->
      pagesArr.put(
        JSONObject()
          .put("id", p.id)
          .put("name", p.name)
          .put("document", DocumentCodec.encodeToJsonObject(p.document)),
      )
    }
    return BookEntity(
      id = book.id,
      title = book.title,
      activePageIndex = book.activePageIndex.coerceIn(0, (book.pages.size - 1).coerceAtLeast(0)),
      masterDocumentJson = book.masterDocument?.let { DocumentCodec.encode(it) },
      pagesJson = pagesArr.toString(),
      createdAt = book.createdAt,
      updatedAt = book.updatedAt,
    )
  }

  private fun decodeBook(e: BookEntity): BookDocument {
    val arr = JSONArray(e.pagesJson)
    val pages =
      (0 until arr.length()).map { idx ->
        val o = arr.getJSONObject(idx)
        BookPage(
          id = o.optString("id", UUID.randomUUID().toString()),
          name = o.optString("name", "Page ${idx + 1}"),
          document = DocumentCodec.decodeFromJsonObject(o.getJSONObject("document")),
        )
      }
    val master =
      e.masterDocumentJson?.let { raw ->
        runCatching { DocumentCodec.decode(raw) }.getOrNull()
      }
    return BookDocument(
      id = e.id,
      title = e.title,
      pages = pages,
      activePageIndex = e.activePageIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0)),
      masterDocument = master,
      createdAt = e.createdAt,
      updatedAt = e.updatedAt,
    )
  }

  private fun sha256Hex(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

  companion object {
    const val KIND_CHROMATIC_AUTHORITY = "chromatic_authority"
    const val KIND_OPTICAL_GRADE = "optical_grade"
    const val KIND_SORCERY_PRESET = "sorcery_preset"
    private const val MAX_CHECKPOINTS = 10
  }
}
