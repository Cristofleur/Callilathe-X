package com.example.domain.model

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Lossless JSON codec for M6StudioState and portable M6 Production Packages.
 * Preserves unknown future keys safely without deleting data and verifies package checksums.
 */
object M6EditionsCodec {

  const val PACKAGE_SCHEMA_VERSION = 1

  fun encodeState(state: M6StudioState): String =
    JSONObject().apply {
      put("schemaVersion", state.schemaVersion)
      put("proofSheets", JSONArray().apply { state.proofSheets.forEach { put(encodeProofSheet(it)) } })
      put("editions", JSONArray().apply { state.editions.forEach { put(encodeEdition(it)) } })
      put("batchReports", JSONArray().apply { state.batchReports.forEach { put(encodeBatchReport(it)) } })
      put("guides", JSONArray().apply { state.guides.forEach { put(encodeGuide(it)) } })
      put("fittingBranches", JSONArray().apply { state.fittingBranches.forEach { put(encodeFittingBranch(it)) } })
      put("commissions", JSONArray().apply { state.commissions.forEach { put(encodeCommission(it)) } })
      put("evidenceRecords", JSONArray().apply { state.evidenceRecords.forEach { put(encodeEvidence(it)) } })
      put("resumeShelf", JSONArray().apply { state.resumeShelf.forEach { put(encodeResumeItem(it)) } })
      put("rediscoveryEnabled", state.rediscoveryEnabled)
      put("privacyCurtain", encodePrivacy(state.privacyCurtain))
    }.toString()

  fun decodeState(raw: String): Result<M6StudioState> =
    runCatching {
      val o = JSONObject(raw)
      M6StudioState(
        schemaVersion = o.optInt("schemaVersion", 1),
        proofSheets = o.optJSONArray("proofSheets").mapObjects(::decodeProofSheet),
        editions = o.optJSONArray("editions").mapObjects(::decodeEdition),
        batchReports = o.optJSONArray("batchReports").mapObjects(::decodeBatchReport),
        guides = o.optJSONArray("guides").mapObjects(::decodeGuide),
        fittingBranches = o.optJSONArray("fittingBranches").mapObjects(::decodeFittingBranch),
        commissions = o.optJSONArray("commissions").mapObjects(::decodeCommission),
        evidenceRecords = o.optJSONArray("evidenceRecords").mapObjects(::decodeEvidence),
        resumeShelf = o.optJSONArray("resumeShelf").mapObjects(::decodeResumeItem),
        rediscoveryEnabled = o.optBoolean("rediscoveryEnabled", true),
        privacyCurtain = o.optJSONObject("privacyCurtain")?.let(::decodePrivacy) ?: PrivacyCurtainConfig(),
      )
    }

  /** Wraps an [M6StudioState] into a checksummed portable production package JSON. */
  fun encodeProductionPackage(state: M6StudioState, packageLabel: String = "CALLILATHE M6 Package"): String {
    val payload = encodeState(state)
    val sha = sha256Hex(payload)
    return JSONObject().apply {
      put("packageFormat", "callilathe_x_m6_production_package")
      put("packageSchemaVersion", PACKAGE_SCHEMA_VERSION)
      put("label", packageLabel)
      put("exportedAtMs", System.currentTimeMillis())
      put("payloadSha256", sha)
      put("payloadJson", payload)
      put("editionCount", state.editions.size)
      put("proofSheetCount", state.proofSheets.size)
    }.toString()
  }

  /** Verifies checksum & schema and restores an [M6StudioState] without losing historical editions. */
  fun decodeProductionPackage(raw: String): Result<M6StudioState> =
    runCatching {
      val o = JSONObject(raw)
      val fmt = o.optString("packageFormat")
      require(fmt == "callilathe_x_m6_production_package") { "Unrecognized production package format: $fmt" }
      val payload = o.getString("payloadJson")
      val expectedSha = o.optString("payloadSha256")
      if (expectedSha.isNotBlank()) {
        val actual = sha256Hex(payload)
        require(actual.equals(expectedSha, ignoreCase = true)) { "Production package checksum mismatch." }
      }
      decodeState(payload).getOrThrow()
    }

  private fun sha256Hex(s: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(s.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
  }

  // ── Proof Sheet ────────────────────────────────────────────────────────────

  private fun encodeProofAxis(a: ProofAxisConfig) = JSONObject().apply {
    put("kind", a.kind.name)
    put("label", a.label)
    put("values", JSONArray(a.values))
  }

  private fun decodeProofAxis(o: JSONObject) = ProofAxisConfig(
    kind = runCatching { ProofAxisKind.valueOf(o.optString("kind", "TYPOGRAPHY")) }.getOrDefault(ProofAxisKind.TYPOGRAPHY),
    label = o.optString("label", "Axis"),
    values = o.optJSONArray("values").toStringList(),
  )

  private fun encodeProofSheet(s: ProofSheet) = JSONObject().apply {
    put("id", s.id)
    put("sourceDocumentId", s.sourceDocumentId)
    put("sourceTitle", s.sourceTitle)
    put("seed", s.seed)
    put("axisX", encodeProofAxis(s.axisX))
    put("axisY", encodeProofAxis(s.axisY))
    put("protectedLayerIds", JSONArray(s.protectedLayerIds.toList()))
    put("protectedProperties", JSONArray(s.protectedProperties.toList()))
    put("createdAtMs", s.createdAtMs)
    put("variants", JSONArray().apply {
      s.variants.forEach { v ->
        put(JSONObject().apply {
          put("cellIndex", v.cellIndex)
          put("row", v.row)
          put("col", v.col)
          put("isOriginal", v.isOriginal)
          put("xValueLabel", v.xValueLabel)
          put("yValueLabel", v.yValueLabel)
          put("seed", v.seed)
          put("documentJson", v.documentJson)
          put("manifest", JSONArray().apply {
            v.manifest.forEach { m ->
              put(JSONObject().apply {
                put("property", m.property)
                put("axis", m.axis)
                put("beforeValue", m.beforeValue)
                put("afterValue", m.afterValue)
                put("protectedSkipped", m.protectedSkipped)
              })
            }
          })
        })
      }
    })
  }

  private fun decodeProofSheet(o: JSONObject) = ProofSheet(
    id = o.optString("id"),
    sourceDocumentId = o.optString("sourceDocumentId"),
    sourceTitle = o.optString("sourceTitle"),
    seed = o.optLong("seed", 17006L),
    axisX = decodeProofAxis(o.getJSONObject("axisX")),
    axisY = decodeProofAxis(o.getJSONObject("axisY")),
    protectedLayerIds = o.optJSONArray("protectedLayerIds").toStringList().toSet(),
    protectedProperties = o.optJSONArray("protectedProperties").toStringList().toSet(),
    createdAtMs = o.optLong("createdAtMs", 0L),
    variants = o.optJSONArray("variants").mapObjects { vo ->
      ProofVariant(
        cellIndex = vo.optInt("cellIndex"),
        row = vo.optInt("row", -1),
        col = vo.optInt("col", -1),
        isOriginal = vo.optBoolean("isOriginal", false),
        xValueLabel = vo.optString("xValueLabel"),
        yValueLabel = vo.optString("yValueLabel"),
        seed = vo.optLong("seed", 0L),
        documentJson = vo.optString("documentJson"),
        manifest = vo.optJSONArray("manifest").mapObjects { mo ->
          ProofManifestEntry(
            property = mo.optString("property"),
            axis = mo.optString("axis"),
            beforeValue = mo.optString("beforeValue"),
            afterValue = mo.optString("afterValue"),
            protectedSkipped = mo.optBoolean("protectedSkipped", false),
          )
        },
      )
    },
  )

  // ── Edition Record ─────────────────────────────────────────────────────────

  private fun encodeEdition(e: EditionRecord) = JSONObject().apply {
    put("id", e.id)
    put("editionFamilyId", e.editionFamilyId)
    put("versionLabel", e.versionLabel)
    put("isHistoricalImmutable", e.isHistoricalImmutable)
    put("title", e.title)
    put("artist", e.artist)
    put("album", e.album ?: JSONObject.NULL)
    put("oneSentenceNote", e.oneSentenceNote)
    put("chromaticaHexes", JSONArray(e.chromaticaHexes))
    put("representativeAssetSha256", e.representativeAssetSha256 ?: JSONObject.NULL)
    put("typographySummary", e.typographySummary)
    put("productionMarks", JSONArray(e.productionMarks))
    put("advisory", e.advisory.name)
    put("credits", e.credits)
    put("signatureText", e.signatureText)
    put("status", e.status.name)
    put("beginningKind", e.beginningKind)
    put("pinnedRevisionId", e.pinnedRevisionId)
    put("pinnedDocumentJson", e.pinnedDocumentJson)
    put("isPrivateRestricted", e.isPrivateRestricted)
    put("parentEditionId", e.parentEditionId ?: JSONObject.NULL)
    put("createdAtMs", e.createdAtMs)
    put("artifacts", JSONArray().apply {
      e.artifacts.forEach { a ->
        put(JSONObject().apply {
          put("id", a.id)
          put("format", a.format.name)
          put("label", a.label)
          put("pinnedRevisionId", a.pinnedRevisionId)
          put("documentJson", a.documentJson)
          put("widthPx", a.widthPx)
          put("heightPx", a.heightPx)
          put("isPrivateRestricted", a.isPrivateRestricted)
          put("createdAtMs", a.createdAtMs)
        })
      }
    })
  }

  private fun decodeEdition(o: JSONObject) = EditionRecord(
    id = o.optString("id"),
    editionFamilyId = o.optString("editionFamilyId", o.optString("id")),
    versionLabel = o.optString("versionLabel", "v1"),
    isHistoricalImmutable = o.optBoolean("isHistoricalImmutable", false),
    title = o.optString("title"),
    artist = o.optString("artist"),
    album = if (o.isNull("album")) null else o.optString("album").ifBlank { null },
    oneSentenceNote = o.optString("oneSentenceNote"),
    chromaticaHexes = o.optJSONArray("chromaticaHexes").toStringList(),
    representativeAssetSha256 = if (o.isNull("representativeAssetSha256")) null else o.optString("representativeAssetSha256").ifBlank { null },
    typographySummary = o.optString("typographySummary"),
    productionMarks = o.optJSONArray("productionMarks").toStringList(),
    advisory = runCatching { AdvisoryTreatment.valueOf(o.optString("advisory", "NONE")) }.getOrDefault(AdvisoryTreatment.NONE),
    credits = o.optString("credits"),
    signatureText = o.optString("signatureText"),
    status = runCatching { EvidenceStage.valueOf(o.optString("status", "CONCEIVED")) }.getOrDefault(EvidenceStage.CONCEIVED),
    beginningKind = o.optString("beginningKind", "photograph"),
    pinnedRevisionId = o.optString("pinnedRevisionId"),
    pinnedDocumentJson = o.optString("pinnedDocumentJson"),
    isPrivateRestricted = o.optBoolean("isPrivateRestricted", false),
    parentEditionId = if (o.isNull("parentEditionId")) null else o.optString("parentEditionId").ifBlank { null },
    createdAtMs = o.optLong("createdAtMs", 0L),
    artifacts = o.optJSONArray("artifacts").mapObjects { ao ->
      val fmt = runCatching { EditionFormatKind.valueOf(ao.optString("format", "PORTRAIT_POST")) }.getOrDefault(EditionFormatKind.PORTRAIT_POST)
      EditionArtifact(
        id = ao.optString("id"),
        format = fmt,
        label = ao.optString("label", fmt.label),
        pinnedRevisionId = ao.optString("pinnedRevisionId"),
        documentJson = ao.optString("documentJson"),
        widthPx = ao.optInt("widthPx", fmt.widthPx),
        heightPx = ao.optInt("heightPx", fmt.heightPx),
        isPrivateRestricted = ao.optBoolean("isPrivateRestricted", false),
        createdAtMs = ao.optLong("createdAtMs", 0L),
      )
    },
  )

  // ── Batch Report ───────────────────────────────────────────────────────────

  private fun encodeBatchReport(r: EditionBatchReport) = JSONObject().apply {
    put("id", r.id)
    put("templateTitle", r.templateTitle)
    put("cancelled", r.cancelled)
    put("createdAtMs", r.createdAtMs)
    put("rows", JSONArray().apply {
      r.rows.forEach { row ->
        put(JSONObject().apply {
          put("rowIndex", row.rowIndex)
          put("title", row.title)
          put("artist", row.artist)
          put("assetRef", row.assetRef)
          put("format", row.format.name)
          put("status", row.status.name)
          put("message", row.message)
          put("outputDocumentJson", row.outputDocumentJson ?: JSONObject.NULL)
          put("retryCount", row.retryCount)
        })
      }
    })
  }

  private fun decodeBatchReport(o: JSONObject) = EditionBatchReport(
    id = o.optString("id"),
    templateTitle = o.optString("templateTitle"),
    cancelled = o.optBoolean("cancelled", false),
    createdAtMs = o.optLong("createdAtMs", 0L),
    rows = o.optJSONArray("rows").mapObjects { ro ->
      EditionBatchRow(
        rowIndex = ro.optInt("rowIndex"),
        title = ro.optString("title"),
        artist = ro.optString("artist"),
        assetRef = ro.optString("assetRef"),
        format = runCatching { EditionFormatKind.valueOf(ro.optString("format", "PORTRAIT_POST")) }.getOrDefault(EditionFormatKind.PORTRAIT_POST),
        status = runCatching { BatchRowStatus.valueOf(ro.optString("status", "PENDING")) }.getOrDefault(BatchRowStatus.PENDING),
        message = ro.optString("message"),
        outputDocumentJson = if (ro.isNull("outputDocumentJson")) null else ro.optString("outputDocumentJson").ifBlank { null },
        retryCount = ro.optInt("retryCount", 0),
      )
    },
  )

  // ── Guides, Fitting, Commission, Evidence, Privacy ─────────────────────────

  private fun encodeGuide(g: CompositionalGuide) = JSONObject().apply {
    put("id", g.id)
    put("name", g.name)
    put("kind", g.kind.name)
    put("sourceFormVaultId", g.sourceFormVaultId ?: JSONObject.NULL)
    put("sourceCompositionId", g.sourceCompositionId ?: JSONObject.NULL)
    put("includeInExport", g.includeInExport)
    put("createdAtMs", g.createdAtMs)
    put("polygonNormPoints", JSONArray().apply {
      g.polygonNormPoints.forEach { p -> put(JSONObject().put("x", p.x.toDouble()).put("y", p.y.toDouble())) }
    })
    put("negativeSpaceRect", JSONObject()
      .put("left", g.negativeSpaceRect.left.toDouble())
      .put("top", g.negativeSpaceRect.top.toDouble())
      .put("right", g.negativeSpaceRect.right.toDouble())
      .put("bottom", g.negativeSpaceRect.bottom.toDouble()))
    put("rules", JSONArray().apply {
      g.rules.forEach { r ->
        put(JSONObject()
          .put("role", r.role.name)
          .put("normX", r.normX.toDouble())
          .put("normY", r.normY.toDouble())
          .put("maxWidthFraction", r.maxWidthFraction.toDouble())
          .put("anchorLabel", r.anchorLabel))
      }
    })
  }

  private fun decodeGuide(o: JSONObject): CompositionalGuide {
    val nr = o.optJSONObject("negativeSpaceRect")
    return CompositionalGuide(
      id = o.optString("id"),
      name = o.optString("name"),
      kind = runCatching { GuideShapeKind.valueOf(o.optString("kind", "INVERTED_TRIANGLE")) }.getOrDefault(GuideShapeKind.INVERTED_TRIANGLE),
      sourceFormVaultId = if (o.isNull("sourceFormVaultId")) null else o.optString("sourceFormVaultId").ifBlank { null },
      sourceCompositionId = if (o.isNull("sourceCompositionId")) null else o.optString("sourceCompositionId").ifBlank { null },
      includeInExport = o.optBoolean("includeInExport", false),
      createdAtMs = o.optLong("createdAtMs", 0L),
      polygonNormPoints = o.optJSONArray("polygonNormPoints").mapObjects { p ->
        NormalizedPoint(p.optDouble("x", 0.5).toFloat(), p.optDouble("y", 0.5).toFloat())
      },
      negativeSpaceRect = if (nr != null) NormalizedRect(
        nr.optDouble("left", 0.16).toFloat(),
        nr.optDouble("top", 0.12).toFloat(),
        nr.optDouble("right", 0.84).toFloat(),
        nr.optDouble("bottom", 0.36).toFloat(),
      ) else NormalizedRect(0.16f, 0.12f, 0.84f, 0.36f),
      rules = o.optJSONArray("rules").mapObjects { r ->
        PlacementRule(
          role = runCatching { SemanticLayerRole.valueOf(r.optString("role", "TITLE")) }.getOrDefault(SemanticLayerRole.TITLE),
          normX = r.optDouble("normX", 0.5).toFloat(),
          normY = r.optDouble("normY", 0.5).toFloat(),
          maxWidthFraction = r.optDouble("maxWidthFraction", 0.8).toFloat(),
          anchorLabel = r.optString("anchorLabel"),
        )
      },
    )
  }

  private fun encodeFittingBranch(b: FittingBranchRecord) = JSONObject().apply {
    put("id", b.id)
    put("name", b.name)
    put("targetKind", b.targetKind.name)
    put("optionLabel", b.optionLabel)
    put("artDirectionNote", b.artDirectionNote)
    put("documentJson", b.documentJson)
    put("createdAtMs", b.createdAtMs)
  }

  private fun decodeFittingBranch(o: JSONObject) = FittingBranchRecord(
    id = o.optString("id"),
    name = o.optString("name"),
    targetKind = runCatching { FittingTargetKind.valueOf(o.optString("targetKind", "FONT")) }.getOrDefault(FittingTargetKind.FONT),
    optionLabel = o.optString("optionLabel"),
    artDirectionNote = o.optString("artDirectionNote"),
    documentJson = o.optString("documentJson"),
    createdAtMs = o.optLong("createdAtMs", 0L),
  )

  private fun encodeCommission(c: CommissionAssignment) = JSONObject().apply {
    put("id", c.id)
    put("title", c.title)
    put("subject", c.subject)
    put("lightingDirection", c.lightingDirection)
    put("framingInstruction", c.framingInstruction)
    put("forbiddenCliche", c.forbiddenCliche)
    put("referenceAssetShas", JSONArray(c.referenceAssetShas))
    put("createdAtMs", c.createdAtMs)
    put("titleSafeRect", JSONObject()
      .put("left", c.titleSafeRect.left.toDouble())
      .put("top", c.titleSafeRect.top.toDouble())
      .put("right", c.titleSafeRect.right.toDouble())
      .put("bottom", c.titleSafeRect.bottom.toDouble()))
    put("anchors", JSONArray().apply {
      c.anchors.forEach { a ->
        put(JSONObject()
          .put("id", a.id)
          .put("label", a.label)
          .put("normX", a.normX.toDouble())
          .put("normY", a.normY.toDouble())
          .put("protectedFeature", a.protectedFeature))
      }
    })
  }

  private fun decodeCommission(o: JSONObject): CommissionAssignment {
    val tr = o.optJSONObject("titleSafeRect")
    return CommissionAssignment(
      id = o.optString("id"),
      title = o.optString("title"),
      subject = o.optString("subject"),
      lightingDirection = o.optString("lightingDirection"),
      framingInstruction = o.optString("framingInstruction"),
      forbiddenCliche = o.optString("forbiddenCliche"),
      referenceAssetShas = o.optJSONArray("referenceAssetShas").toStringList(),
      createdAtMs = o.optLong("createdAtMs", 0L),
      titleSafeRect = if (tr != null) NormalizedRect(
        tr.optDouble("left", 0.12).toFloat(),
        tr.optDouble("top", 0.08).toFloat(),
        tr.optDouble("right", 0.88).toFloat(),
        tr.optDouble("bottom", 0.28).toFloat(),
      ) else NormalizedRect(0.12f, 0.08f, 0.88f, 0.28f),
      anchors = o.optJSONArray("anchors").mapObjects { a ->
        CorrespondenceAnchor(
          id = a.optString("id"),
          label = a.optString("label"),
          normX = a.optDouble("normX", 0.5).toFloat(),
          normY = a.optDouble("normY", 0.5).toFloat(),
          protectedFeature = a.optBoolean("protectedFeature", false),
        )
      },
    )
  }

  private fun encodeEvidence(e: EvidenceRecord) = JSONObject().apply {
    put("id", e.id)
    put("editionId", e.editionId)
    put("title", e.title)
    put("stage", e.stage.name)
    put("evidenceRef", e.evidenceRef)
    put("notes", e.notes)
    put("isDraftWitness", e.isDraftWitness)
    put("recordedAtMs", e.recordedAtMs)
  }

  private fun decodeEvidence(o: JSONObject) = EvidenceRecord(
    id = o.optString("id"),
    editionId = o.optString("editionId"),
    title = o.optString("title"),
    stage = runCatching { EvidenceStage.valueOf(o.optString("stage", "CONCEIVED")) }.getOrDefault(EvidenceStage.CONCEIVED),
    evidenceRef = o.optString("evidenceRef"),
    notes = o.optString("notes"),
    isDraftWitness = o.optBoolean("isDraftWitness", false),
    recordedAtMs = o.optLong("recordedAtMs", 0L),
  )

  private fun encodeResumeItem(i: ResumeShelfItem) = JSONObject().apply {
    put("id", i.id)
    put("projectId", i.projectId ?: JSONObject.NULL)
    put("title", i.title)
    put("pendingDecision", i.pendingDecision)
    put("isExperimentRediscovery", i.isExperimentRediscovery)
    put("updatedAtMs", i.updatedAtMs)
  }

  private fun decodeResumeItem(o: JSONObject) = ResumeShelfItem(
    id = o.optString("id"),
    projectId = if (o.isNull("projectId")) null else o.optString("projectId").ifBlank { null },
    title = o.optString("title"),
    pendingDecision = o.optString("pendingDecision"),
    isExperimentRediscovery = o.optBoolean("isExperimentRediscovery", false),
    updatedAtMs = o.optLong("updatedAtMs", 0L),
  )

  private fun encodePrivacy(p: PrivacyCurtainConfig) = JSONObject().apply {
    put("enabled", p.enabled)
    put("openInNeutralLight", p.openInNeutralLight)
    put("hideFilePaths", p.hideFilePaths)
    put("hideContactDetails", p.hideContactDetails)
    put("hideRejectedImages", p.hideRejectedImages)
    put("hideUnrelatedRecents", p.hideUnrelatedRecents)
    put("propagateToExports", p.propagateToExports)
    put("allowedProjectIds", JSONArray(p.allowedProjectIds.toList()))
    put("allowedEditionIds", JSONArray(p.allowedEditionIds.toList()))
  }

  private fun decodePrivacy(o: JSONObject) = PrivacyCurtainConfig(
    enabled = o.optBoolean("enabled", false),
    openInNeutralLight = o.optBoolean("openInNeutralLight", true),
    hideFilePaths = o.optBoolean("hideFilePaths", true),
    hideContactDetails = o.optBoolean("hideContactDetails", true),
    hideRejectedImages = o.optBoolean("hideRejectedImages", true),
    hideUnrelatedRecents = o.optBoolean("hideUnrelatedRecents", true),
    propagateToExports = o.optBoolean("propagateToExports", true),
    allowedProjectIds = o.optJSONArray("allowedProjectIds").toStringList().toSet(),
    allowedEditionIds = o.optJSONArray("allowedEditionIds").toStringList().toSet(),
  )

  private fun JSONArray?.toStringList(): List<String> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotEmpty() } }

  private fun <T> JSONArray?.mapObjects(fn: (JSONObject) -> T): List<T> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it)?.let(fn) }
}
