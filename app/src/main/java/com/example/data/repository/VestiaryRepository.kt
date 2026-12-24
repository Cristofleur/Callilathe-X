package com.example.data.repository

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.net.Uri
import android.util.LruCache
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.domain.model.IconFoundryConfig
import com.example.domain.model.LauncherIconAlias
import com.example.domain.model.VestiaryImportReport
import com.example.domain.model.VestiaryState
import com.example.domain.model.Wardrobe
import com.example.domain.vestiary.VestiaryCodec
import com.example.domain.vestiary.VestiaryEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class VestiaryRepository(
  private val context: Context,
  private val baseDir: File = File(context.filesDir, "vestiary"),
) {
  private val stateFile = File(baseDir, "vestiary_state.json")
  private val stateTempFile = File(baseDir, "vestiary_state.json.tmp")
  private val assetsDir = File(baseDir, "assets")
  private var entrancePlayer: MediaPlayer? = null
  private var confirmPlayer: MediaPlayer? = null

  private val bitmapCache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
  }

  init {
    baseDir.mkdirs()
    assetsDir.mkdirs()
  }

  suspend fun loadState(): VestiaryState = withContext(Dispatchers.IO) {
    if (!stateFile.exists()) {
      return@withContext VestiaryEngine.createDefaultState()
    }
    val raw = runCatching { stateFile.readText(Charsets.UTF_8) }.getOrNull()
    if (raw.isNullOrBlank()) {
      return@withContext VestiaryEngine.createDefaultState().copy(
        safeModeActive = true,
        safeModeReason = "Vestiary state file was empty or unreadable. Booted safely in Armed Elegance.",
      )
    }
    VestiaryCodec.decodeState(raw).getOrElse { err ->
      // Preserve corrupt file for inspection without destroying it
      runCatching { stateFile.copyTo(File(baseDir, "vestiary_state_corrupt_${System.currentTimeMillis()}.json"), overwrite = true) }
      VestiaryEngine.createDefaultState().copy(
        safeModeActive = true,
        safeModeReason = "Corrupted theme data (${err.message}). Safe-mode reset to Armed Elegance.",
      )
    }
  }

  suspend fun saveState(state: VestiaryState): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      baseDir.mkdirs()
      val json = VestiaryCodec.encodeState(state)
      FileOutputStream(stateTempFile).use { fos ->
        fos.write(json.toByteArray(Charsets.UTF_8))
        fos.fd.sync()
      }
      if (!stateTempFile.renameTo(stateFile)) {
        stateTempFile.copyTo(stateFile, overwrite = true)
        stateTempFile.delete()
      }
    }
  }

  suspend fun importRasterAssetUri(uri: Uri, maxEdge: Int = 1024): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
    runCatching {
      val bytes = context.contentResolver.openInputStream(uri)?.use { readBounded(it, MAX_ASSET_BYTES) }
        ?: error("Unable to open selected asset.")
      importRasterAssetBytes(bytes, maxEdge).getOrThrow()
    }
  }

  suspend fun importRasterAssetBytes(bytes: ByteArray, maxEdge: Int = 1024): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
    runCatching {
      require(bytes.isNotEmpty() && bytes.size <= MAX_ASSET_BYTES) { "Asset exceeds ${MAX_ASSET_BYTES / (1024 * 1024)} MB limit." }
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
      require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Selected file is not a valid image." }
      val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxEdge)
      val decoded = BitmapFactory.decodeByteArray(
        bytes,
        0,
        bytes.size,
        BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 },
      ) ?: error("Could not decode image bitmap.")
      val outStream = ByteArrayOutputStream()
      try {
        decoded.compress(Bitmap.CompressFormat.PNG, 100, outStream)
      } finally {
        if (!decoded.isRecycled) decoded.recycle()
      }
      val pngBytes = outStream.toByteArray()
      val sha = sha256(pngBytes)
      val dest = File(assetsDir, "$sha.png")
      if (!dest.exists()) dest.writeBytes(pngBytes)
      sha to "${bounds.outWidth}x${bounds.outHeight}"
    }
  }

  suspend fun storeBitmapAsVestiaryAsset(bitmap: Bitmap): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val bos = ByteArrayOutputStream()
      bitmap.compress(Bitmap.CompressFormat.PNG, 100, bos)
      val png = bos.toByteArray()
      val sha = sha256(png)
      val dest = File(assetsDir, "$sha.png")
      if (!dest.exists()) dest.writeBytes(png)
      bitmapCache.put(sha, bitmap.copy(Bitmap.Config.ARGB_8888, false))
      sha
    }
  }

  suspend fun importSvgAssetUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val bytes = context.contentResolver.openInputStream(uri)?.use { readBounded(it, 512 * 1024) }
        ?: error("Unable to open SVG file.")
      val content = String(bytes, Charsets.UTF_8)
      val safe = VestiaryEngine.validateSvgSafety(content).getOrThrow()
      val sha = sha256(safe.toByteArray(Charsets.UTF_8))
      val dest = File(assetsDir, "$sha.svg")
      if (!dest.exists()) dest.writeText(safe, Charsets.UTF_8)
      sha
    }
  }

  fun getAssetBitmap(sha256: String?): Bitmap? {
    if (sha256.isNullOrBlank()) return null
    bitmapCache.get(sha256)?.takeIf { !it.isRecycled }?.let { return it }
    val file = File(assetsDir, "$sha256.png")
    if (!file.exists()) return null
    val bmp = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull() ?: return null
    bitmapCache.put(sha256, bmp)
    return bmp
  }

  fun hasAsset(sha256: String?): Boolean {
    if (sha256.isNullOrBlank()) return false
    return File(assetsDir, "$sha256.png").exists() ||
      File(assetsDir, "$sha256.svg").exists() ||
      File(assetsDir, "$sha256.audio").exists()
  }

  suspend fun importAudioAsset(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
      require(mime.isBlank() || mime.startsWith("audio/") || mime == "application/ogg" || mime == "application/octet-stream") {
        "Selected file is not a supported audio clip ($mime)."
      }
      val bytes = context.contentResolver.openInputStream(uri)?.use { readBounded(it, MAX_AUDIO_BYTES) }
        ?: error("Unable to open selected audio file.")
      require(bytes.size >= 16) { "Audio file is too small or empty." }
      val sha = sha256(bytes)
      val dest = File(assetsDir, "$sha.audio")
      if (!dest.exists()) {
        assetsDir.mkdirs()
        dest.writeBytes(bytes)
      }
      sha
    }
  }

  fun getAudioAssetFile(sha256: String?): File? {
    if (sha256.isNullOrBlank()) return null
    val f = File(assetsDir, "$sha256.audio")
    return f.takeIf { it.exists() && it.length() in 16..MAX_AUDIO_BYTES.toLong() }
  }

  fun getAssetInventory(): List<Pair<String, Long>> =
    assetsDir.listFiles()?.map { it.name to it.length() }?.sortedBy { it.first } ?: emptyList()

  /**
   * Exports a validated, portable, data-only wardrobe ZIP bundle with manifest and referenced assets.
   */
  suspend fun exportWardrobeZipToStream(wardrobe: Wardrobe, out: OutputStream): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val manifestJson = VestiaryCodec.encodePortableWardrobe(wardrobe)
      val checksums = JSONObject()
      val referencedShas = collectReferencedAssetShas(wardrobe)
      ZipOutputStream(out).use { zos ->
        val manifestBytes = manifestJson.toByteArray(Charsets.UTF_8)
        checksums.put("manifest.json", sha256(manifestBytes))
        zos.putNextEntry(ZipEntry("manifest.json"))
        zos.write(manifestBytes)
        zos.closeEntry()

        referencedShas.forEach { sha ->
          val png = File(assetsDir, "$sha.png")
          if (png.exists() && png.length() <= MAX_ASSET_BYTES) {
            val bytes = png.readBytes()
            val entryPath = "assets/$sha.png"
            checksums.put(entryPath, sha256(bytes))
            zos.putNextEntry(ZipEntry(entryPath))
            zos.write(bytes)
            zos.closeEntry()
          }
          val svg = File(assetsDir, "$sha.svg")
          if (svg.exists() && svg.length() <= 512 * 1024) {
            val bytes = svg.readBytes()
            val entryPath = "assets/$sha.svg"
            checksums.put(entryPath, sha256(bytes))
            zos.putNextEntry(ZipEntry(entryPath))
            zos.write(bytes)
            zos.closeEntry()
          }
          val audio = File(assetsDir, "$sha.audio")
          if (audio.exists() && audio.length() <= MAX_AUDIO_BYTES) {
            val bytes = audio.readBytes()
            val entryPath = "assets/$sha.audio"
            checksums.put(entryPath, sha256(bytes))
            zos.putNextEntry(ZipEntry(entryPath))
            zos.write(bytes)
            zos.closeEntry()
          }
        }

        zos.putNextEntry(ZipEntry("checksums.json"))
        zos.write(checksums.toString(2).toByteArray(Charsets.UTF_8))
        zos.closeEntry()
      }
      sha256(manifestJson.toByteArray(Charsets.UTF_8))
    }
  }

  /**
   * Dry-run validates a portable theme ZIP or raw JSON before applying anything.
   * Rejects zip-slip paths, executable extensions, oversized entries, bad checksums, and unsafe SVGs.
   */
  suspend fun inspectPortableThemeStream(input: InputStream, isZipHint: Boolean = true): VestiaryImportReport =
    withContext(Dispatchers.IO) {
      val bytes = runCatching { readBounded(input, MAX_BUNDLE_BYTES) }.getOrElse {
        return@withContext VestiaryImportReport(valid = false, errors = listOf("Bundle exceeds size limit or could not be read: ${it.message}"))
      }
      if (bytes.isEmpty()) {
        return@withContext VestiaryImportReport(valid = false, errors = listOf("Imported theme file is empty."))
      }
      val looksLikeZip = isZipHint && bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
      if (!looksLikeZip) {
        val raw = String(bytes, Charsets.UTF_8)
        return@withContext VestiaryCodec.decodePortableWardrobe(raw).fold(
          onSuccess = { (ver, w) ->
            VestiaryImportReport(
              valid = true,
              wardrobeName = w.name,
              manifestVersion = ver,
              includedAssets = 0,
              pendingWardrobeJson = VestiaryCodec.encodeWardrobeOnly(w),
            )
          },
          onFailure = { err ->
            VestiaryImportReport(valid = false, errors = listOf("Invalid theme JSON: ${err.message}"))
          },
        )
      }

      val rejected = mutableListOf<String>()
      val warnings = mutableListOf<String>()
      val errors = mutableListOf<String>()
      var manifestJson: String? = null
      var checksumsObj: JSONObject? = null
      val entryHashes = mutableMapOf<String, String>()
      var assetCount = 0

      runCatching {
        ZipInputStream(bytes.inputStream()).use { zis ->
          var entry = zis.nextEntry
          while (entry != null) {
            val name = entry.name
            if (!VestiaryEngine.isSafeEntryPath(name)) {
              rejected.add(name)
              errors.add("Rejected unsafe or executable entry: $name")
            } else if (!entry.isDirectory) {
              val entryBytes = readBounded(zis, MAX_ASSET_BYTES)
              val hash = sha256(entryBytes)
              entryHashes[name] = hash
              when {
                name == "manifest.json" -> manifestJson = String(entryBytes, Charsets.UTF_8)
                name == "checksums.json" -> checksumsObj = runCatching { JSONObject(String(entryBytes, Charsets.UTF_8)) }.getOrNull()
                name.startsWith("assets/") && name.endsWith(".png") -> assetCount++
                name.startsWith("assets/") && name.endsWith(".audio") -> assetCount++
                name.startsWith("assets/") && name.endsWith(".svg") -> {
                  val svgCheck = VestiaryEngine.validateSvgSafety(String(entryBytes, Charsets.UTF_8))
                  if (svgCheck.isFailure) {
                    rejected.add(name)
                    errors.add("Rejected unsafe SVG ($name): ${svgCheck.exceptionOrNull()?.message}")
                  } else assetCount++
                }
                else -> warnings.add("Ignored unknown entry: $name")
              }
            }
            zis.closeEntry()
            entry = zis.nextEntry
          }
        }
      }.onFailure { err ->
        errors.add("Corrupt ZIP archive: ${err.message}")
      }

      if (errors.isNotEmpty()) {
        return@withContext VestiaryImportReport(valid = false, rejectedEntries = rejected, warnings = warnings, errors = errors)
      }

      checksumsObj?.let { sums ->
        val keys = sums.keys()
        while (keys.hasNext()) {
          val k = keys.next()
          val expected = sums.getString(k)
          val actual = entryHashes[k]
          if (actual == null || !actual.equals(expected, ignoreCase = true)) {
            return@withContext VestiaryImportReport(
              valid = false,
              errors = listOf("SHA-256 mismatch for '$k'. Import aborted without changing studio state."),
            )
          }
        }
      }

      val rawManifest = manifestJson ?: return@withContext VestiaryImportReport(
        valid = false,
        errors = listOf("Missing manifest.json inside theme archive."),
      )

      VestiaryCodec.decodePortableWardrobe(rawManifest).fold(
        onSuccess = { (ver, w) ->
          VestiaryImportReport(
            valid = true,
            wardrobeName = w.name,
            manifestVersion = ver,
            includedAssets = assetCount,
            rejectedEntries = rejected,
            warnings = warnings,
            pendingWardrobeJson = VestiaryCodec.encodeWardrobeOnly(w),
          )
        },
        onFailure = { err ->
          VestiaryImportReport(valid = false, warnings = warnings, errors = listOf("Invalid manifest: ${err.message}"))
        },
      )
    }

  suspend fun commitImportedAssetsFromZip(input: InputStream): Result<Int> = withContext(Dispatchers.IO) {
    runCatching {
      var copied = 0
      ZipInputStream(input).use { zis ->
        var entry = zis.nextEntry
        while (entry != null) {
          val name = entry.name
          if (!entry.isDirectory && VestiaryEngine.isSafeEntryPath(name) && name.startsWith("assets/")) {
            val fileName = name.removePrefix("assets/")
            if (!fileName.contains("/") && (fileName.endsWith(".png") || fileName.endsWith(".svg") || fileName.endsWith(".audio"))) {
              val limit = if (fileName.endsWith(".audio")) MAX_AUDIO_BYTES else MAX_ASSET_BYTES
              val data = readBounded(zis, limit)
              if (fileName.endsWith(".svg")) {
                VestiaryEngine.validateSvgSafety(String(data, Charsets.UTF_8)).getOrThrow()
              }
              val outFile = File(assetsDir, fileName)
              if (!outFile.exists()) outFile.writeBytes(data)
              copied++
            }
          }
          zis.closeEntry()
          entry = zis.nextEntry
        }
      }
      copied
    }
  }

  /**
   * Renders an adaptive launcher icon PNG preview (512x512) for Icon Foundry export.
   */
  fun renderAdaptiveIconBitmap(config: IconFoundryConfig, sizePx: Int = 512): Bitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = LinearGradient(
        0f, 0f, sizePx.toFloat(), sizePx.toFloat(),
        config.backgroundArgb, config.backgroundGradientEndArgb, Shader.TileMode.CLAMP,
      )
    }
    canvas.drawRect(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), bgPaint)

    val fg = getAssetBitmap(config.foregroundAssetSha256)
    if (fg != null) {
      val drawSize = sizePx * 0.66f * config.foregroundScale.coerceIn(0.5f, 1.3f)
      val left = (sizePx - drawSize) / 2f
      val top = (sizePx - drawSize) / 2f
      val dst = android.graphics.RectF(left, top, left + drawSize, top + drawSize)
      canvas.drawBitmap(fg, null, dst, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
    } else {
      // Draw the exact approved feline launcher vector mark (scaled from 1000x1000 viewBox)
      val rimPath = runCatching { androidx.core.graphics.PathParser.createPathFromPathData(FELINE_RIM_PATH_EXPORT) }.getOrNull()
      val bodyPath = runCatching { androidx.core.graphics.PathParser.createPathFromPathData(FELINE_BODY_PATH_EXPORT) }.getOrNull()
      val eyePath = runCatching { androidx.core.graphics.PathParser.createPathFromPathData(FELINE_EYE_PATH_EXPORT) }.getOrNull()
      if (rimPath != null && bodyPath != null && eyePath != null) {
        val s = (sizePx / 1000f) * config.foregroundScale.coerceIn(0.6f, 1.25f)
        val dx = (sizePx - 1000f * s) / 2f
        val dy = (sizePx - 1000f * s) / 2f
        canvas.save()
        canvas.translate(dx, dy)
        canvas.scale(s, s)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        p.color = if (config.monochromePreview) 0xFFE7E7E7.toInt() else config.selectedAlias.previewRimArgb
        canvas.drawPath(rimPath, p)
        p.color = if (config.monochromePreview) config.backgroundArgb else 0xFF0A080C.toInt()
        canvas.drawPath(bodyPath, p)
        p.color = if (config.monochromePreview) 0xFFB5B5B5.toInt() else 0xFFD8DC95.toInt()
        canvas.drawPath(eyePath, p)
        canvas.restore()
      }
    }
    return bmp
  }

  /**
   * Requests a custom pinned home-screen shortcut where the Android launcher supports it.
   * Honestly reports unsupported launchers without claiming arbitrary app-drawer replacement.
   */
  fun requestPinnedShortcut(config: IconFoundryConfig, label: String): Result<String> = runCatching {
    if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
      return@runCatching "This launcher does not support pinned shortcuts. You can still export the icon PNG or switch prepackaged aliases."
    }
    val bmp = renderAdaptiveIconBitmap(config, 192)
    val intent = Intent(context, MainActivity::class.java).apply {
      action = Intent.ACTION_VIEW
      putExtra("vestiary_shortcut_alias", config.selectedAlias.name)
    }
    val shortcut = ShortcutInfoCompat.Builder(context, "callilathe_${config.selectedAlias.name.lowercase()}")
      .setShortLabel(label.trim().ifBlank { "Callilathe X" }.take(24))
      .setIcon(IconCompat.createWithBitmap(bmp))
      .setIntent(intent)
      .build()
    val accepted = ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
    if (accepted) "Requested pinned home-screen shortcut \"${shortcut.shortLabel}\"."
    else "Launcher declined pinned shortcut request."
  }

  /**
   * Switches between packaged <activity-alias> launcher icons safely.
   * Always enables the target component FIRST so the app can never lose its launcher entry.
   */
  fun applyLauncherAlias(alias: LauncherIconAlias): Result<String> = runCatching {
    val pm = context.packageManager
    val pkg = context.packageName
    val mainComponent = ComponentName(pkg, MainActivity::class.java.name)
    val allAliasComponents = LauncherIconAlias.entries.mapNotNull { it.aliasClass }.map { ComponentName(pkg, it) }
    val targetAlias = alias.aliasClass?.let { ComponentName(pkg, it) }

    // 1. Always guarantee the original .MainActivity target stays ENABLED so aliases can never break launching
    pm.setComponentEnabledSetting(
      mainComponent,
      PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
      PackageManager.DONT_KILL_APP,
    )

    // 2. Enable the chosen alternate alias FIRST (if non-default)
    if (targetAlias != null) {
      pm.setComponentEnabledSetting(
        targetAlias,
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
        PackageManager.DONT_KILL_APP,
      )
    }

    // 3. Disable all other alternate aliases (never disable .MainActivity itself)
    allAliasComponents.filterNot { it == targetAlias }.forEach { comp ->
      runCatching {
        pm.setComponentEnabledSetting(
          comp,
          PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
          PackageManager.DONT_KILL_APP,
        )
      }
    }

    if (alias == LauncherIconAlias.DEFAULT_ARMED) {
      "Restored the original \"Armed Elegance\" launcher entry. Alternate icons have been hidden."
    } else {
      "Enabled \"${alias.label}\" launcher icon alongside the protected original entry so launching stays reliable across Android launchers."
    }
  }

  fun playOptionalConfirmationTone(enabled: Boolean, assetSha256: String? = null, volume: Float = 0.6f) {
    playAudioCue(enabled = enabled, assetSha256 = assetSha256, volume = volume, isEntrance = false)
  }

  fun playOptionalEntranceTone(enabled: Boolean, assetSha256: String? = null, volume: Float = 0.7f) {
    playAudioCue(enabled = enabled, assetSha256 = assetSha256, volume = volume, isEntrance = true)
  }

  fun playAudioCue(enabled: Boolean, assetSha256: String? = null, volume: Float = 0.7f, isEntrance: Boolean = false) {
    if (!enabled || volume <= 0.01f) return
    val clampedVol = volume.coerceIn(0f, 1f)
    val audioFile = getAudioAssetFile(assetSha256)
    if (audioFile != null) {
      runCatching {
        releasePlayer(isEntrance)
        val mp = MediaPlayer().apply {
          setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
              .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
              .build(),
          )
          setDataSource(audioFile.absolutePath)
          setVolume(clampedVol, clampedVol)
          setOnPreparedListener { it.start() }
          setOnCompletionListener { player ->
            runCatching { player.release() }
            if (isEntrance && entrancePlayer === player) entrancePlayer = null
            if (!isEntrance && confirmPlayer === player) confirmPlayer = null
          }
          setOnErrorListener { player, _, _ ->
            runCatching { player.release() }
            if (isEntrance && entrancePlayer === player) entrancePlayer = null
            if (!isEntrance && confirmPlayer === player) confirmPlayer = null
            true
          }
          prepareAsync()
        }
        if (isEntrance) entrancePlayer = mp else confirmPlayer = mp
      }.onFailure {
        playFallbackTone(isEntrance, clampedVol)
      }
    } else {
      playFallbackTone(isEntrance, clampedVol)
    }
  }

  private fun playFallbackTone(isEntrance: Boolean, volume: Float) {
    runCatching {
      val tgVol = (volume.coerceIn(0f, 1f) * 60f).toInt().coerceIn(1, 100)
      val tg = ToneGenerator(AudioManager.STREAM_SYSTEM, tgVol)
      tg.startTone(if (isEntrance) ToneGenerator.TONE_PROP_BEEP else ToneGenerator.TONE_PROP_ACK, if (isEntrance) 80 else 55)
      tg.release()
    }
  }

  private fun releasePlayer(isEntrance: Boolean) {
    val cur = if (isEntrance) entrancePlayer else confirmPlayer
    if (isEntrance) entrancePlayer = null else confirmPlayer = null
    runCatching {
      cur?.stop()
    }
    runCatching {
      cur?.release()
    }
  }

  fun stopAndReleaseAllAudio() {
    releasePlayer(isEntrance = true)
    releasePlayer(isEntrance = false)
  }

  private fun collectReferencedAssetShas(w: Wardrobe): Set<String> {
    val set = mutableSetOf<String>()
    w.entrance.emblemAssetSha256?.let(set::add)
    w.entrance.wordmarkAssetSha256?.let(set::add)
    w.entrance.backdropAssetSha256?.let(set::add)
    w.iconFoundry.foregroundAssetSha256?.let(set::add)
    w.atmospherics.entranceSoundAssetSha256?.let(set::add)
    w.atmospherics.confirmSoundAssetSha256?.let(set::add)
    w.textures.values.forEach { it.assetSha256?.let(set::add) }
    w.glyphOverrides.values.forEach { it.assetSha256?.let(set::add) }
    w.chamberOverrides.values.forEach { it.emblemAssetSha256?.let(set::add) }
    return set
  }

  private fun computeInSampleSize(w: Int, h: Int, maxEdge: Int): Int {
    var sample = 1
    while (maxOf(w / sample, h / sample) > maxEdge) sample *= 2
    return sample
  }

  private fun readBounded(input: InputStream, maxBytes: Int): ByteArray {
    val bos = ByteArrayOutputStream()
    val buf = ByteArray(8192)
    var total = 0
    while (true) {
      val r = input.read(buf)
      if (r <= 0) break
      total += r
      require(total <= maxBytes) { "Data exceeds safe limit ($maxBytes bytes)." }
      bos.write(buf, 0, r)
    }
    return bos.toByteArray()
  }

  private fun sha256(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

  companion object {
    const val MAX_ASSET_BYTES = 12 * 1024 * 1024 // 12 MB per image asset
    const val MAX_AUDIO_BYTES = 6 * 1024 * 1024 // 6 MB per local audio clip
    const val MAX_BUNDLE_BYTES = 48 * 1024 * 1024 // 48 MB max theme bundle
    private const val FELINE_RIM_PATH_EXPORT =
      "M 842,81 C 727,179 612,228 518,263 C 439,294 398,325 381,352 C 330,415 259,473 173,533 C 275,495 370,453 433,465 C 504,477 460,602 427,687 L 307,932 C 422,752 578,572 691,444 C 755,373 775,325 754,290 C 738,265 710,251 724,210 C 739,168 793,120 842,81 Z"
    private const val FELINE_BODY_PATH_EXPORT =
      "M 806,111 C 698,206 604,246 528,277 C 446,308 416,338 399,365 C 353,411 299,459 226,509 C 329,461 419,428 463,451 C 509,476 473,570 437,663 L 353,851 C 453,701 599,553 674,461 C 742,380 751,332 731,301 C 715,275 695,267 708,219 C 721,181 764,137 806,111 Z"
    private const val FELINE_EYE_PATH_EXPORT =
      "M 428,387 Q 466,349 542,330 Q 488,365 428,387 Z"
  }
}
