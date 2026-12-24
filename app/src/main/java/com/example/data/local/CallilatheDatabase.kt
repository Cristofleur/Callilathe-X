package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "projects")
data class ProjectEntity(
  @PrimaryKey val id: String,
  val title: String,
  val widthPx: Int,
  val heightPx: Int,
  val backgroundColorArgb: Int,
  val isTransparent: Boolean,
  val status: String,
  val documentJson: String,
  val thumbnailPath: String?,
  val createdAt: Long,
  val updatedAt: Long,
)

@Entity(tableName = "assets")
data class AssetEntity(
  @PrimaryKey val sha256: String,
  val originalName: String,
  val mimeType: String,
  val widthPx: Int,
  val heightPx: Int,
  val filePath: String,
  val importedAt: Long,
)

@Entity(
  tableName = "fonts",
  indices = [Index(value = ["familyName"], name = "idx_fonts_family")],
)
data class FontEntity(
  @PrimaryKey val sha256: String,
  val familyName: String,
  val styleName: String,
  val fileName: String,
  val filePath: String,
  val isFavorite: Boolean,
  val lastUsedAt: Long,
  val importedAt: Long,
  val collectionsJson: String = "[]",
)

@Entity(tableName = "undo_entries")
data class UndoEntryEntity(
  @PrimaryKey(autoGenerate = true) val rowId: Long = 0,
  val projectId: String,
  val sequenceIndex: Int,
  val isRedoBranch: Boolean,
  val label: String,
  val documentJson: String,
  val createdAt: Long,
)

@Entity(tableName = "palettes")
data class PaletteEntity(
  @PrimaryKey val id: String,
  val name: String,
  val colorsJson: String,
  val isBuiltIn: Boolean,
  val updatedAt: Long,
  val tagsCsv: String = "",
  val collectionName: String = "Atelier",
  val sortOrder: Int = 0,
  val lockedIndicesJson: String = "[]",
  val gradientStopsJson: String = "[]",
  val gradientAngleDeg: Float = 0f,
)

@Entity(tableName = "recipes")
data class RecipeEntity(
  @PrimaryKey val id: String,
  val name: String,
  val kind: String, // "chromatic_authority", "optical_grade", "sorcery_preset"
  val payloadJson: String,
  val updatedAt: Long,
)

@Entity(
  tableName = "vault_assets",
  indices = [Index(value = ["category"], name = "idx_vault_category")],
)
data class VaultAssetEntity(
  @PrimaryKey val id: String,
  val assetSha256: String,
  val name: String,
  val category: String,
  val collectionName: String,
  val tagsCsv: String,
  val isFavorite: Boolean,
  val isProcedural: Boolean,
  val createdAt: Long,
  val updatedAt: Long,
)

@Entity(tableName = "brand_kits")
data class BrandKitEntity(
  @PrimaryKey val id: String,
  val name: String,
  val fontSha256: String?,
  val fontDisplayName: String,
  val colorsJson: String,
  val updatedAt: Long,
)

@Entity(tableName = "effect_stacks")
data class EffectStackEntity(
  @PrimaryKey val id: String,
  val name: String,
  val payloadJson: String,
  val updatedAt: Long,
)

@Entity(tableName = "books")
data class BookEntity(
  @PrimaryKey val id: String,
  val title: String,
  val activePageIndex: Int,
  val masterDocumentJson: String?,
  val pagesJson: String,
  val createdAt: Long,
  val updatedAt: Long,
)

@Entity(tableName = "checkpoints")
data class CheckpointEntity(
  @PrimaryKey val id: String,
  val projectId: String?,
  val label: String,
  val payloadJson: String,
  val sha256: String,
  val createdAt: Long,
)

@Entity(tableName = "typographic_styles")
data class TypographicStyleEntity(
  @PrimaryKey val id: String,
  val name: String,
  val payloadJson: String,
  val updatedAt: Long,
)

@Entity(tableName = "identity_kits")
data class IdentityKitEntity(
  @PrimaryKey val id: String,
  val name: String,
  val payloadJson: String,
  val updatedAt: Long,
)

@Entity(tableName = "reincarnations")
data class ReincarnationEntity(
  @PrimaryKey val id: String,
  val name: String,
  val tagsCsv: String,
  val payloadJson: String,
  val createdAt: Long,
)

@Entity(tableName = "custom_brushes")
data class CustomBrushEntity(
  @PrimaryKey val id: String,
  val name: String,
  val payloadJson: String,
  val updatedAt: Long,
)

@Entity(tableName = "specimen_items")
data class SpecimenItemEntity(
  @PrimaryKey val id: String,
  val kind: String,
  val label: String,
  val content: String,
  val refId: String?,
  val colorArgb: Int,
  val createdAt: Long,
)

@Entity(tableName = "history_branches")
data class HistoryBranchEntity(
  @PrimaryKey val id: String,
  val projectId: String,
  val parentId: String?,
  val label: String,
  val documentJson: String,
  val createdAt: Long,
)

@Dao
interface ProjectDao {
  @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
  fun observeAllProjects(): Flow<List<ProjectEntity>>

  @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
  suspend fun getAllProjectsOnce(): List<ProjectEntity>

  @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
  suspend fun getProjectById(id: String): ProjectEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertProject(project: ProjectEntity)

  @Query("DELETE FROM projects WHERE id = :id")
  suspend fun deleteProjectById(id: String)
}

@Dao
interface AssetDao {
  @Query("SELECT * FROM assets WHERE sha256 = :sha256 LIMIT 1")
  suspend fun getBySha256(sha256: String): AssetEntity?

  @Query("SELECT * FROM assets")
  suspend fun getAllOnce(): List<AssetEntity>

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertIgnore(asset: AssetEntity)
}

@Dao
interface FontDao {
  @Query("SELECT * FROM fonts ORDER BY LOWER(familyName) ASC, LOWER(styleName) ASC")
  fun observeAllFonts(): Flow<List<FontEntity>>

  @Query("SELECT * FROM fonts ORDER BY LOWER(familyName) ASC, LOWER(styleName) ASC")
  suspend fun getAllFontsOnce(): List<FontEntity>

  @Query("SELECT * FROM fonts WHERE sha256 = :sha256 LIMIT 1")
  suspend fun getBySha256(sha256: String): FontEntity?

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertIgnore(font: FontEntity)

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertIgnoreAll(fonts: List<FontEntity>)

  @Query("UPDATE fonts SET isFavorite = :favorite WHERE sha256 = :sha256")
  suspend fun setFavorite(sha256: String, favorite: Boolean)

  @Query("UPDATE fonts SET lastUsedAt = :usedAt WHERE sha256 = :sha256")
  suspend fun markUsed(sha256: String, usedAt: Long)

  @Query("UPDATE fonts SET collectionsJson = :collectionsJson WHERE sha256 = :sha256")
  suspend fun setCollections(sha256: String, collectionsJson: String)
}

@Dao
interface UndoDao {
  @Query("SELECT * FROM undo_entries WHERE projectId = :projectId AND isRedoBranch = 0 ORDER BY sequenceIndex ASC")
  suspend fun getUndoStack(projectId: String): List<UndoEntryEntity>

  @Query("SELECT * FROM undo_entries WHERE projectId = :projectId AND isRedoBranch = 1 ORDER BY sequenceIndex ASC")
  suspend fun getRedoStack(projectId: String): List<UndoEntryEntity>

  @Query("SELECT COUNT(*) FROM undo_entries WHERE projectId = :projectId AND isRedoBranch = 0")
  fun observeUndoCount(projectId: String): Flow<Int>

  @Query("SELECT COUNT(*) FROM undo_entries WHERE projectId = :projectId AND isRedoBranch = 1")
  fun observeRedoCount(projectId: String): Flow<Int>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertEntry(entry: UndoEntryEntity)

  @Query("DELETE FROM undo_entries WHERE projectId = :projectId AND isRedoBranch = 1")
  suspend fun clearRedoStack(projectId: String)

  @Query("DELETE FROM undo_entries WHERE rowId = :rowId")
  suspend fun deleteByRowId(rowId: Long)

  @Query("DELETE FROM undo_entries WHERE projectId = :projectId")
  suspend fun deleteAllForProject(projectId: String)
}

@Dao
interface LibraryDao {
  @Query("SELECT * FROM palettes ORDER BY isBuiltIn DESC, sortOrder ASC, LOWER(name) ASC")
  fun observePalettes(): Flow<List<PaletteEntity>>

  @Query("SELECT * FROM palettes ORDER BY isBuiltIn DESC, sortOrder ASC, LOWER(name) ASC")
  suspend fun getAllPalettesOnce(): List<PaletteEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertPalette(palette: PaletteEntity)

  @Query("UPDATE palettes SET sortOrder = :sortOrder WHERE id = :id")
  suspend fun updatePaletteSortOrder(id: String, sortOrder: Int)

  @Query("DELETE FROM palettes WHERE id = :id AND isBuiltIn = 0")
  suspend fun deletePalette(id: String)

  @Query("SELECT * FROM recipes ORDER BY updatedAt DESC")
  fun observeRecipes(): Flow<List<RecipeEntity>>

  @Query("SELECT * FROM recipes")
  suspend fun getAllRecipesOnce(): List<RecipeEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertRecipe(recipe: RecipeEntity)

  @Query("DELETE FROM recipes WHERE id = :id")
  suspend fun deleteRecipe(id: String)

  @Query("SELECT * FROM vault_assets ORDER BY updatedAt DESC")
  fun observeVaultAssets(): Flow<List<VaultAssetEntity>>

  @Query("SELECT * FROM vault_assets")
  suspend fun getAllVaultAssetsOnce(): List<VaultAssetEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertVaultAsset(item: VaultAssetEntity)

  @Query("DELETE FROM vault_assets WHERE id = :id")
  suspend fun deleteVaultAsset(id: String)

  @Query("SELECT * FROM brand_kits ORDER BY updatedAt DESC")
  fun observeBrandKits(): Flow<List<BrandKitEntity>>

  @Query("SELECT * FROM brand_kits")
  suspend fun getAllBrandKitsOnce(): List<BrandKitEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertBrandKit(kit: BrandKitEntity)

  @Query("DELETE FROM brand_kits WHERE id = :id")
  suspend fun deleteBrandKit(id: String)

  @Query("SELECT * FROM effect_stacks ORDER BY updatedAt DESC")
  fun observeEffectStacks(): Flow<List<EffectStackEntity>>

  @Query("SELECT * FROM effect_stacks")
  suspend fun getAllEffectStacksOnce(): List<EffectStackEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertEffectStack(stack: EffectStackEntity)

  @Query("DELETE FROM effect_stacks WHERE id = :id")
  suspend fun deleteEffectStack(id: String)

  @Query("SELECT * FROM books ORDER BY updatedAt DESC")
  fun observeBooks(): Flow<List<BookEntity>>

  @Query("SELECT * FROM books")
  suspend fun getAllBooksOnce(): List<BookEntity>

  @Query("SELECT * FROM books WHERE id = :id LIMIT 1")
  suspend fun getBookById(id: String): BookEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertBook(book: BookEntity)

  @Query("DELETE FROM books WHERE id = :id")
  suspend fun deleteBook(id: String)

  @Query("SELECT * FROM checkpoints ORDER BY createdAt DESC")
  fun observeCheckpoints(): Flow<List<CheckpointEntity>>

  @Query("SELECT * FROM checkpoints ORDER BY createdAt DESC")
  suspend fun getAllCheckpointsOnce(): List<CheckpointEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertCheckpoint(checkpoint: CheckpointEntity)

  @Query("DELETE FROM checkpoints WHERE id = :id")
  suspend fun deleteCheckpoint(id: String)
}

@Dao
interface ExpansionDao {
  @Query("SELECT * FROM typographic_styles ORDER BY updatedAt DESC")
  fun observeTypographicStyles(): Flow<List<TypographicStyleEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertTypographicStyle(item: TypographicStyleEntity)

  @Query("DELETE FROM typographic_styles WHERE id = :id")
  suspend fun deleteTypographicStyle(id: String)

  @Query("SELECT * FROM identity_kits ORDER BY updatedAt DESC")
  fun observeIdentityKits(): Flow<List<IdentityKitEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertIdentityKit(item: IdentityKitEntity)

  @Query("DELETE FROM identity_kits WHERE id = :id")
  suspend fun deleteIdentityKit(id: String)

  @Query("SELECT * FROM reincarnations ORDER BY createdAt DESC")
  fun observeReincarnations(): Flow<List<ReincarnationEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertReincarnation(item: ReincarnationEntity)

  @Query("DELETE FROM reincarnations WHERE id = :id")
  suspend fun deleteReincarnation(id: String)

  @Query("SELECT * FROM custom_brushes ORDER BY updatedAt DESC")
  fun observeCustomBrushes(): Flow<List<CustomBrushEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertCustomBrush(item: CustomBrushEntity)

  @Query("DELETE FROM custom_brushes WHERE id = :id")
  suspend fun deleteCustomBrush(id: String)

  @Query("SELECT * FROM specimen_items ORDER BY createdAt DESC")
  fun observeSpecimenItems(): Flow<List<SpecimenItemEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSpecimenItem(item: SpecimenItemEntity)

  @Query("DELETE FROM specimen_items WHERE id = :id")
  suspend fun deleteSpecimenItem(id: String)

  @Query("SELECT * FROM history_branches ORDER BY createdAt DESC")
  fun observeHistoryBranches(): Flow<List<HistoryBranchEntity>>

  @Query("SELECT * FROM history_branches WHERE projectId = :projectId ORDER BY createdAt DESC")
  fun observeHistoryBranchesForProject(projectId: String): Flow<List<HistoryBranchEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertHistoryBranch(item: HistoryBranchEntity)

  @Query("DELETE FROM history_branches WHERE id = :id")
  suspend fun deleteHistoryBranch(id: String)
}

@Database(
  entities = [
    ProjectEntity::class,
    AssetEntity::class,
    FontEntity::class,
    UndoEntryEntity::class,
    PaletteEntity::class,
    RecipeEntity::class,
    VaultAssetEntity::class,
    BrandKitEntity::class,
    EffectStackEntity::class,
    BookEntity::class,
    CheckpointEntity::class,
    TypographicStyleEntity::class,
    IdentityKitEntity::class,
    ReincarnationEntity::class,
    CustomBrushEntity::class,
    SpecimenItemEntity::class,
    HistoryBranchEntity::class,
  ],
  version = 4,
  exportSchema = false,
)
abstract class CallilatheDatabase : RoomDatabase() {
  abstract fun projectDao(): ProjectDao
  abstract fun assetDao(): AssetDao
  abstract fun fontDao(): FontDao
  abstract fun undoDao(): UndoDao
  abstract fun libraryDao(): LibraryDao
  abstract fun expansionDao(): ExpansionDao

  companion object {
    @Volatile private var instance: CallilatheDatabase? = null

    /**
     * Strictly non-destructive v1 -> v2 migration.
     * Preserves every existing project, asset, undo stack, and all 3,867+ imported fonts.
     */
    val MIGRATION_1_2: Migration =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "ALTER TABLE fonts ADD COLUMN collectionsJson TEXT NOT NULL DEFAULT '[]'",
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_fonts_family ON fonts(familyName)",
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS palettes (
              id TEXT NOT NULL PRIMARY KEY,
              name TEXT NOT NULL,
              colorsJson TEXT NOT NULL,
              isBuiltIn INTEGER NOT NULL,
              updatedAt INTEGER NOT NULL
            )
            """.trimIndent(),
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS recipes (
              id TEXT NOT NULL PRIMARY KEY,
              name TEXT NOT NULL,
              kind TEXT NOT NULL,
              payloadJson TEXT NOT NULL,
              updatedAt INTEGER NOT NULL
            )
            """.trimIndent(),
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS vault_assets (
              id TEXT NOT NULL PRIMARY KEY,
              assetSha256 TEXT NOT NULL,
              name TEXT NOT NULL,
              category TEXT NOT NULL,
              collectionName TEXT NOT NULL,
              tagsCsv TEXT NOT NULL,
              isFavorite INTEGER NOT NULL,
              isProcedural INTEGER NOT NULL,
              createdAt INTEGER NOT NULL,
              updatedAt INTEGER NOT NULL
            )
            """.trimIndent(),
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_vault_category ON vault_assets(category)",
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS brand_kits (
              id TEXT NOT NULL PRIMARY KEY,
              name TEXT NOT NULL,
              fontSha256 TEXT,
              fontDisplayName TEXT NOT NULL,
              colorsJson TEXT NOT NULL,
              updatedAt INTEGER NOT NULL
            )
            """.trimIndent(),
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS effect_stacks (
              id TEXT NOT NULL PRIMARY KEY,
              name TEXT NOT NULL,
              payloadJson TEXT NOT NULL,
              updatedAt INTEGER NOT NULL
            )
            """.trimIndent(),
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS books (
              id TEXT NOT NULL PRIMARY KEY,
              title TEXT NOT NULL,
              activePageIndex INTEGER NOT NULL,
              masterDocumentJson TEXT,
              pagesJson TEXT NOT NULL,
              createdAt INTEGER NOT NULL,
              updatedAt INTEGER NOT NULL
            )
            """.trimIndent(),
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS checkpoints (
              id TEXT NOT NULL PRIMARY KEY,
              projectId TEXT,
              label TEXT NOT NULL,
              payloadJson TEXT NOT NULL,
              sha256 TEXT NOT NULL,
              createdAt INTEGER NOT NULL
            )
            """.trimIndent(),
          )
        }
      }

    /**
     * Strictly non-destructive v2 -> v3 migration (Phase E01 Chromatic Composition).
     * Adds palette collections, tags, manual sort ordering, locked swatch indices, and gradients
     * without touching any existing fonts, projects, assets, undo stacks, or palettes.
     */
    val MIGRATION_2_3: Migration =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE palettes ADD COLUMN tagsCsv TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE palettes ADD COLUMN collectionName TEXT NOT NULL DEFAULT 'Atelier'")
          db.execSQL("ALTER TABLE palettes ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE palettes ADD COLUMN lockedIndicesJson TEXT NOT NULL DEFAULT '[]'")
          db.execSQL("ALTER TABLE palettes ADD COLUMN gradientStopsJson TEXT NOT NULL DEFAULT '[]'")
          db.execSQL("ALTER TABLE palettes ADD COLUMN gradientAngleDeg REAL NOT NULL DEFAULT 0.0")
        }
      }

    /**
     * Strictly non-destructive v3 -> v4 migration (Phases E02–E10 Excess of Faculties).
     * Creates purely additive library tables without modifying any existing rows or indexes.
     */
    val MIGRATION_3_4: Migration =
      object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS typographic_styles (
              id TEXT NOT NULL PRIMARY KEY,
              name TEXT NOT NULL,
              payloadJson TEXT NOT NULL,
              updatedAt INTEGER NOT NULL
            )
            """.trimIndent(),
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS identity_kits (
              id TEXT NOT NULL PRIMARY KEY,
              name TEXT NOT NULL,
              payloadJson TEXT NOT NULL,
              updatedAt INTEGER NOT NULL
            )
            """.trimIndent(),
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS reincarnations (
              id TEXT NOT NULL PRIMARY KEY,
              name TEXT NOT NULL,
              tagsCsv TEXT NOT NULL,
              payloadJson TEXT NOT NULL,
              createdAt INTEGER NOT NULL
            )
            """.trimIndent(),
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS custom_brushes (
              id TEXT NOT NULL PRIMARY KEY,
              name TEXT NOT NULL,
              payloadJson TEXT NOT NULL,
              updatedAt INTEGER NOT NULL
            )
            """.trimIndent(),
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS specimen_items (
              id TEXT NOT NULL PRIMARY KEY,
              kind TEXT NOT NULL,
              label TEXT NOT NULL,
              content TEXT NOT NULL,
              refId TEXT,
              colorArgb INTEGER NOT NULL,
              createdAt INTEGER NOT NULL
            )
            """.trimIndent(),
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS history_branches (
              id TEXT NOT NULL PRIMARY KEY,
              projectId TEXT NOT NULL,
              parentId TEXT,
              label TEXT NOT NULL,
              documentJson TEXT NOT NULL,
              createdAt INTEGER NOT NULL
            )
            """.trimIndent(),
          )
        }
      }

    fun getInstance(context: Context): CallilatheDatabase =
      instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                CallilatheDatabase::class.java,
                "callilathe_x.db",
              )
              .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
              .build()
              .also { instance = it }
        }
  }
}
