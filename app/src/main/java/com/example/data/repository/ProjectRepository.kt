package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.withTransaction
import com.example.data.local.CallilatheDatabase
import com.example.data.local.ProjectEntity
import com.example.data.local.UndoEntryEntity
import com.example.domain.model.CompositionDocument
import com.example.domain.model.DocumentCodec
import com.example.domain.model.DocumentStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private val Context.callilathePrefs: DataStore<Preferences> by preferencesDataStore(name = "callilathe_prefs")

class ProjectRepository(
  private val context: Context,
  private val database: CallilatheDatabase,
) {
  private val projectDao = database.projectDao()
  private val undoDao = database.undoDao()
  private val lastActiveKey = stringPreferencesKey("last_active_project_id")

  val allProjects: Flow<List<ProjectEntity>> = projectDao.observeAllProjects()

  val lastActiveProjectId: Flow<String?> =
    context.callilathePrefs.data.map { prefs -> prefs[lastActiveKey] }

  fun observeCanUndo(projectId: String): Flow<Boolean> =
    undoDao.observeUndoCount(projectId).map { it > 0 }

  fun observeCanRedo(projectId: String): Flow<Boolean> =
    undoDao.observeRedoCount(projectId).map { it > 0 }

  suspend fun setLastActiveProjectId(projectId: String?) {
    context.callilathePrefs.edit { prefs ->
      if (projectId == null) prefs.remove(lastActiveKey) else prefs[lastActiveKey] = projectId
    }
  }

  suspend fun getLastActiveProjectId(): String? = lastActiveProjectId.first()

  suspend fun createProject(
    title: String,
    widthPx: Int,
    heightPx: Int,
    isTransparent: Boolean,
    backgroundColorArgb: Int,
  ): CompositionDocument =
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      val doc =
        CompositionDocument(
          id = UUID.randomUUID().toString(),
          title = title.trim().ifEmpty { "Untitled Composition" },
          widthPx = widthPx.coerceIn(1, 6000),
          heightPx = heightPx.coerceIn(1, 6000),
          backgroundColorArgb = backgroundColorArgb,
          isTransparent = isTransparent,
          status = DocumentStatus.DRAFT,
          layers = emptyList(),
          selectedLayerId = null,
          createdAt = now,
          updatedAt = now,
        )
      projectDao.upsertProject(doc.toEntity(thumbnailPath = null))
      setLastActiveProjectId(doc.id)
      doc
    }

  suspend fun loadProject(projectId: String): CompositionDocument? =
    withContext(Dispatchers.IO) {
      val entity = projectDao.getProjectById(projectId) ?: return@withContext null
      runCatching { DocumentCodec.decode(entity.documentJson) }.getOrNull()
    }

  suspend fun autosaveProject(doc: CompositionDocument, thumbnailPath: String? = null) =
    withContext(Dispatchers.IO) {
      val existingThumb = thumbnailPath ?: projectDao.getProjectById(doc.id)?.thumbnailPath
      val stamped = doc.copy(updatedAt = System.currentTimeMillis())
      projectDao.upsertProject(stamped.toEntity(existingThumb))
    }

  suspend fun commitHistoryMutation(
    previousDoc: CompositionDocument,
    nextDoc: CompositionDocument,
    label: String,
    thumbnailPath: String? = null,
  ) = withContext(Dispatchers.IO) {
    val stamped = nextDoc.copy(updatedAt = System.currentTimeMillis())
    database.withTransaction {
      val existingThumb = thumbnailPath ?: projectDao.getProjectById(stamped.id)?.thumbnailPath
      projectDao.upsertProject(stamped.toEntity(existingThumb))
      undoDao.clearRedoStack(stamped.id)
      val currentStack = undoDao.getUndoStack(stamped.id)
      val nextSeq = (currentStack.lastOrNull()?.sequenceIndex ?: 0) + 1
      undoDao.insertEntry(
        UndoEntryEntity(
          projectId = stamped.id,
          sequenceIndex = nextSeq,
          isRedoBranch = false,
          label = label,
          documentJson = DocumentCodec.encode(previousDoc),
          createdAt = System.currentTimeMillis(),
        ),
      )
      if (currentStack.size >= MAX_UNDO_STEPS) {
        val overflow = currentStack.size - MAX_UNDO_STEPS + 1
        currentStack.take(overflow).forEach { undoDao.deleteByRowId(it.rowId) }
      }
    }
  }

  suspend fun undo(currentDoc: CompositionDocument): CompositionDocument? =
    withContext(Dispatchers.IO) {
      database.withTransaction {
        val undoStack = undoDao.getUndoStack(currentDoc.id)
        val top = undoStack.lastOrNull() ?: return@withTransaction null
        val restored = runCatching { DocumentCodec.decode(top.documentJson) }.getOrNull()
          ?: return@withTransaction null
        undoDao.deleteByRowId(top.rowId)

        val redoStack = undoDao.getRedoStack(currentDoc.id)
        val nextRedoSeq = (redoStack.lastOrNull()?.sequenceIndex ?: 0) + 1
        undoDao.insertEntry(
          UndoEntryEntity(
            projectId = currentDoc.id,
            sequenceIndex = nextRedoSeq,
            isRedoBranch = true,
            label = top.label,
            documentJson = DocumentCodec.encode(currentDoc),
            createdAt = System.currentTimeMillis(),
          ),
        )
        val updated = restored.copy(updatedAt = System.currentTimeMillis())
        val existingThumb = projectDao.getProjectById(currentDoc.id)?.thumbnailPath
        projectDao.upsertProject(updated.toEntity(existingThumb))
        updated
      }
    }

  suspend fun redo(currentDoc: CompositionDocument): CompositionDocument? =
    withContext(Dispatchers.IO) {
      database.withTransaction {
        val redoStack = undoDao.getRedoStack(currentDoc.id)
        val top = redoStack.lastOrNull() ?: return@withTransaction null
        val restored = runCatching { DocumentCodec.decode(top.documentJson) }.getOrNull()
          ?: return@withTransaction null
        undoDao.deleteByRowId(top.rowId)

        val undoStack = undoDao.getUndoStack(currentDoc.id)
        val nextUndoSeq = (undoStack.lastOrNull()?.sequenceIndex ?: 0) + 1
        undoDao.insertEntry(
          UndoEntryEntity(
            projectId = currentDoc.id,
            sequenceIndex = nextUndoSeq,
            isRedoBranch = false,
            label = top.label,
            documentJson = DocumentCodec.encode(currentDoc),
            createdAt = System.currentTimeMillis(),
          ),
        )
        val updated = restored.copy(updatedAt = System.currentTimeMillis())
        val existingThumb = projectDao.getProjectById(currentDoc.id)?.thumbnailPath
        projectDao.upsertProject(updated.toEntity(existingThumb))
        updated
      }
    }

  suspend fun duplicateProject(projectId: String): CompositionDocument? =
    withContext(Dispatchers.IO) {
      val source = loadProject(projectId) ?: return@withContext null
      val now = System.currentTimeMillis()
      val copy =
        source.copy(
          id = UUID.randomUUID().toString(),
          title = "${source.title} (Copy)",
          status = DocumentStatus.DRAFT,
          createdAt = now,
          updatedAt = now,
        )
      projectDao.upsertProject(copy.toEntity(thumbnailPath = null))
      copy
    }

  suspend fun renameProject(projectId: String, newTitle: String) =
    withContext(Dispatchers.IO) {
      val doc = loadProject(projectId) ?: return@withContext
      val clean = newTitle.trim().ifEmpty { doc.title }
      autosaveProject(doc.copy(title = clean))
    }

  suspend fun toggleProjectStatus(projectId: String) =
    withContext(Dispatchers.IO) {
      val doc = loadProject(projectId) ?: return@withContext
      val next =
        if (doc.status == DocumentStatus.DRAFT) DocumentStatus.FINISHED else DocumentStatus.DRAFT
      autosaveProject(doc.copy(status = next))
    }

  suspend fun deleteProject(projectId: String) =
    withContext(Dispatchers.IO) {
      val entity = projectDao.getProjectById(projectId)
      database.withTransaction {
        undoDao.deleteAllForProject(projectId)
        projectDao.deleteProjectById(projectId)
      }
      entity?.thumbnailPath?.let { runCatching { File(it).delete() } }
      if (getLastActiveProjectId() == projectId) {
        setLastActiveProjectId(null)
      }
    }

  private fun CompositionDocument.toEntity(thumbnailPath: String?): ProjectEntity =
    ProjectEntity(
      id = id,
      title = title,
      widthPx = widthPx,
      heightPx = heightPx,
      backgroundColorArgb = backgroundColorArgb,
      isTransparent = isTransparent,
      status = status.name,
      documentJson = DocumentCodec.encode(this),
      thumbnailPath = thumbnailPath,
      createdAt = createdAt,
      updatedAt = updatedAt,
    )

  companion object {
    private const val MAX_UNDO_STEPS = 50
  }
}
