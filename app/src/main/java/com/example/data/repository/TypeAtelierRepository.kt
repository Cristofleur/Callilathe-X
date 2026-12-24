package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import com.example.domain.model.TypeAtelierCodec
import com.example.domain.model.TypeAtelierLibraryState
import com.example.domain.model.TypeAtelierProject
import com.example.domain.typeatelier.TrueTypeFontCompiler
import com.example.domain.typeatelier.TypeAtelierEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Atomic JSON repository for M5 — Type Atelier source projects, version history,
 * compiled static `.ttf` exports, portable `fontTools` handoff scripts, and
 * transparent illuminated PNG lettering artwork.
 *
 * Keeps Room schema v4 completely untouched to preserve zero-migration safety.
 */
class TypeAtelierRepository(context: Context) {
  private val rootDir = File(context.filesDir, "type_atelier").apply { mkdirs() }
  private val stateFile = File(rootDir, "projects.json")
  private val exportsDir = File(rootDir, "exports").apply { mkdirs() }
  private val artworkDir = File(rootDir, "illuminated").apply { mkdirs() }

  private val _library = MutableStateFlow(TypeAtelierLibraryState())
  val library: StateFlow<TypeAtelierLibraryState> = _library.asStateFlow()

  suspend fun loadOrSeed(): TypeAtelierLibraryState =
    withContext(Dispatchers.IO) {
      val loaded =
        if (stateFile.exists()) {
          TypeAtelierCodec.decodeLibrary(stateFile.readText()).getOrNull()
        } else {
          null
        }
      val resolved =
        if (loaded != null && loaded.projects.isNotEmpty()) {
          loaded
        } else {
          val seed = TypeAtelierEngine.createArmedEleganceStudy()
          TypeAtelierLibraryState(activeProjectId = seed.id, projects = listOf(seed)).also {
            persistState(it)
          }
        }
      _library.value = resolved
      resolved
    }

  suspend fun saveState(state: TypeAtelierLibraryState): TypeAtelierLibraryState =
    withContext(Dispatchers.IO) {
      persistState(state)
      _library.value = state
      state
    }

  suspend fun upsertProject(project: TypeAtelierProject, makeActive: Boolean = true): TypeAtelierLibraryState =
    withContext(Dispatchers.IO) {
      val cur = _library.value
      val stamped = project.copy(updatedAtMs = System.currentTimeMillis())
      val existingIdx = cur.projects.indexOfFirst { it.id == stamped.id }
      val nextList =
        if (existingIdx >= 0) {
          cur.projects.toMutableList().apply { this[existingIdx] = stamped }
        } else {
          cur.projects + stamped
        }
      val next =
        cur.copy(
          activeProjectId = if (makeActive) stamped.id else (cur.activeProjectId ?: stamped.id),
          projects = nextList,
        )
      persistState(next)
      _library.value = next
      next
    }

  suspend fun selectActiveProject(projectId: String) =
    withContext(Dispatchers.IO) {
      val cur = _library.value
      if (cur.projects.any { it.id == projectId }) {
        val next = cur.copy(activeProjectId = projectId)
        persistState(next)
        _library.value = next
      }
    }

  suspend fun saveCompiledTtf(fileName: String, bytes: ByteArray): File =
    withContext(Dispatchers.IO) {
      val safe = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
      val out = File(exportsDir, safe)
      atomicWriteBytes(out, bytes)
      out
    }

  suspend fun exportHandoffScript(project: TypeAtelierProject): File =
    withContext(Dispatchers.IO) {
      val safe = project.familyName.replace(Regex("[^A-Za-z0-9_-]"), "_")
      val script = TrueTypeFontCompiler.generatePortableHandoffScript(project)
      val out = File(exportsDir, "${safe}_v${project.versionCounter}_fonttools.py")
      atomicWriteBytes(out, script.toByteArray(Charsets.UTF_8))
      out
    }

  suspend fun exportIlluminatedPng(baseName: String, bitmap: Bitmap): File =
    withContext(Dispatchers.IO) {
      val safe = baseName.replace(Regex("[^A-Za-z0-9_-]"), "_")
      val out = File(artworkDir, "${safe}_${System.currentTimeMillis()}.png")
      val tmp = File(artworkDir, "${out.name}.tmp")
      FileOutputStream(tmp).use { fos ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        fos.flush()
      }
      if (!tmp.renameTo(out)) {
        tmp.copyTo(out, overwrite = true)
        tmp.delete()
      }
      out
    }

  fun listExportedTtfs(): List<File> =
    exportsDir.listFiles { f -> f.isFile && f.name.endsWith(".ttf") }?.sortedByDescending { it.lastModified() }.orEmpty()

  fun listIlluminatedPngs(): List<File> =
    artworkDir.listFiles { f -> f.isFile && f.name.endsWith(".png") }?.sortedByDescending { it.lastModified() }.orEmpty()

  private fun persistState(state: TypeAtelierLibraryState) {
    val json = TypeAtelierCodec.encodeLibrary(state)
    atomicWriteBytes(stateFile, json.toByteArray(Charsets.UTF_8))
  }

  private fun atomicWriteBytes(target: File, bytes: ByteArray) {
    val tmp = File(target.parentFile, "${target.name}.tmp")
    FileOutputStream(tmp).use { fos ->
      fos.write(bytes)
      fos.flush()
      runCatching { fos.fd.sync() }
    }
    if (!tmp.renameTo(target)) {
      tmp.copyTo(target, overwrite = true)
      tmp.delete()
    }
  }
}
