package com.example.data.repository

import android.content.Context
import com.example.domain.editions.CompositionalGuideEngine
import com.example.domain.model.M6EditionsCodec
import com.example.domain.model.M6StudioState
import com.example.domain.model.ResumeShelfItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Atomic JSON repository for M6 — Editions & Reincarnation state and portable
 * checksummed production packages. Room schema v4 stays completely untouched.
 */
class M6EditionsRepository(context: Context) {

  private val rootDir = File(context.filesDir, "m6_editions").apply { mkdirs() }
  private val stateFile = File(rootDir, "m6_state.json")

  private val _state = MutableStateFlow(seedDefaultState())
  val state: StateFlow<M6StudioState> = _state.asStateFlow()

  suspend fun loadAll(): M6StudioState =
    withContext(Dispatchers.IO) {
      val loaded =
        if (stateFile.exists()) {
          M6EditionsCodec.decodeState(stateFile.readText()).getOrNull()
        } else null
      val resolved = loaded ?: seedDefaultState().also { saveStateInternal(it) }
      _state.value = resolved
      resolved
    }

  suspend fun updateState(transform: (M6StudioState) -> M6StudioState): M6StudioState =
    withContext(Dispatchers.IO) {
      val next = transform(_state.value)
      saveStateInternal(next)
      _state.value = next
      next
    }

  /** Exports a portable checksummed M6 Production Package JSON string. */
  fun exportProductionPackage(label: String = "CALLILATHE M6 Production Package"): String =
    M6EditionsCodec.encodeProductionPackage(_state.value, label)

  /** Verifies checksum & merges/restores a portable Production Package without deleting existing historical editions. */
  suspend fun restoreProductionPackage(rawPackageJson: String, mergeHistorical: Boolean = true): Result<M6StudioState> =
    withContext(Dispatchers.IO) {
      M6EditionsCodec.decodeProductionPackage(rawPackageJson).map { incoming ->
        val next =
          if (!mergeHistorical) {
            incoming
          } else {
            val cur = _state.value
            val mergedEditions = (cur.editions + incoming.editions).distinctBy { it.id }
            val mergedProofs = (cur.proofSheets + incoming.proofSheets).distinctBy { it.id }
            val mergedGuides = (cur.guides + incoming.guides).distinctBy { it.id }
            val mergedBranches = (cur.fittingBranches + incoming.fittingBranches).distinctBy { it.id }
            val mergedCommissions = (cur.commissions + incoming.commissions).distinctBy { it.id }
            val mergedEvidence = (cur.evidenceRecords + incoming.evidenceRecords).distinctBy { it.id }
            val mergedBatches = (cur.batchReports + incoming.batchReports).distinctBy { it.id }
            incoming.copy(
              editions = mergedEditions,
              proofSheets = mergedProofs,
              guides = mergedGuides,
              fittingBranches = mergedBranches,
              commissions = mergedCommissions,
              evidenceRecords = mergedEvidence,
              batchReports = mergedBatches,
            )
          }
        saveStateInternal(next)
        _state.value = next
        next
      }
    }

  private fun saveStateInternal(s: M6StudioState) {
    val tmp = File(rootDir, "${stateFile.name}.tmp")
    FileOutputStream(tmp).use { fos ->
      fos.write(M6EditionsCodec.encodeState(s).toByteArray(Charsets.UTF_8))
      fos.flush()
      runCatching { fos.fd.sync() }
    }
    if (!tmp.renameTo(stateFile)) {
      tmp.copyTo(stateFile, overwrite = true)
      tmp.delete()
    }
  }

  private fun seedDefaultState(): M6StudioState =
    M6StudioState(
      guides = listOf(CompositionalGuideEngine.createInvertedTriangleGuide("FLEUROGRAPHIA Inverted Triangle")),
      resumeShelf = listOf(
        ResumeShelfItem(
          id = "rs_seed_1",
          title = "THE PROLIFERATION OF VANITY",
          pendingDecision = "Choose between gold foil and subtle tarnish across the 17th proof.",
        ),
        ResumeShelfItem(
          id = "rs_seed_exp",
          title = "Archive Experiment · Lace Edge",
          pendingDecision = "Inspect lace silhouette against white ground.",
          isExperimentRediscovery = true,
        ),
      ),
    )
}
