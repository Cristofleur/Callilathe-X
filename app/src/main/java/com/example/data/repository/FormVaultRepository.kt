package com.example.data.repository

import android.content.Context
import com.example.domain.formphantom.GeometryFoundryEngine
import com.example.domain.model.FormCategory
import com.example.domain.model.FormGeometrySpec
import com.example.domain.model.FormPhantomCodec
import com.example.domain.model.FormVaultItem
import com.example.domain.model.UniversalColorState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Atomic JSON repository for FP01 personal Form Vault and FP03 Universal Color Lab state
 * (recent colors + preferred sampling mode/source). Room schema v4 stays completely untouched.
 */
class FormVaultRepository(context: Context) {
  private val rootDir = File(context.filesDir, "form_phantom").apply { mkdirs() }
  private val vaultFile = File(rootDir, "form_vault.json")
  private val colorFile = File(rootDir, "color_state.json")

  private val _vaultItems = MutableStateFlow<List<FormVaultItem>>(emptyList())
  val vaultItems: StateFlow<List<FormVaultItem>> = _vaultItems.asStateFlow()

  private val _colorState = MutableStateFlow(UniversalColorState())
  val colorState: StateFlow<UniversalColorState> = _colorState.asStateFlow()

  suspend fun loadAll() =
    withContext(Dispatchers.IO) {
      val loadedVault =
        if (vaultFile.exists()) {
          FormPhantomCodec.decodeFormVault(vaultFile.readText())
        } else {
          emptyList()
        }
      val resolvedVault =
        if (loadedVault.isNotEmpty()) {
          loadedVault
        } else {
          seedDefaultVault().also { atomicWrite(vaultFile, FormPhantomCodec.encodeFormVault(it)) }
        }
      _vaultItems.value = resolvedVault

      val loadedColor =
        if (colorFile.exists()) {
          FormPhantomCodec.decodeColorState(colorFile.readText())
        } else {
          UniversalColorState()
        }
      _colorState.value = loadedColor
    }

  suspend fun saveToVault(item: FormVaultItem): List<FormVaultItem> =
    withContext(Dispatchers.IO) {
      val next = (_vaultItems.value.filterNot { it.id == item.id } + item)
      atomicWrite(vaultFile, FormPhantomCodec.encodeFormVault(next))
      _vaultItems.value = next
      next
    }

  suspend fun deleteFromVault(id: String): List<FormVaultItem> =
    withContext(Dispatchers.IO) {
      val next = _vaultItems.value.filterNot { it.id == id }
      atomicWrite(vaultFile, FormPhantomCodec.encodeFormVault(next))
      _vaultItems.value = next
      next
    }

  suspend fun recordRecentColor(argb: Int): UniversalColorState =
    withContext(Dispatchers.IO) {
      val cur = _colorState.value
      val nextRecents = (listOf(argb) + cur.recentColorsArgb.filterNot { it == argb }).take(24)
      val next = cur.copy(recentColorsArgb = nextRecents)
      atomicWrite(colorFile, FormPhantomCodec.encodeColorState(next))
      _colorState.value = next
      next
    }

  suspend fun updateColorState(next: UniversalColorState) =
    withContext(Dispatchers.IO) {
      atomicWrite(colorFile, FormPhantomCodec.encodeColorState(next))
      _colorState.value = next
    }

  private fun seedDefaultVault(): List<FormVaultItem> =
    listOf(
      FormVaultItem(
        id = "fv_seed_dagger",
        name = "Armed Dagger Star",
        category = FormCategory.ARMED_ELEGANCE,
        tags = listOf("signature", "armed", "star"),
        geometry = GeometryFoundryEngine.convertToEditableVector(FormGeometrySpec(presetId = "arm_1")),
        fillArgb = 0xFF6B3156.toInt(),
        strokeArgb = 0xFFE7D7B5.toInt(),
        strokeWidthPx = 4f,
      ),
      FormVaultItem(
        id = "fv_seed_pearl_ring",
        name = "Necrotic Pearl Ring",
        category = FormCategory.ARMED_ELEGANCE,
        tags = listOf("hollow", "ring", "frame"),
        geometry = GeometryFoundryEngine.convertToEditableVector(FormGeometrySpec(presetId = "arm_2")),
        fillArgb = 0xFFC8A477.toInt(),
        strokeArgb = 0xFF2B1C24.toInt(),
        strokeWidthPx = 2f,
      ),
    )

  private fun atomicWrite(target: File, content: String) {
    val tmp = File(target.parentFile, "${target.name}.tmp")
    FileOutputStream(tmp).use { fos ->
      fos.write(content.toByteArray(Charsets.UTF_8))
      fos.flush()
      runCatching { fos.fd.sync() }
    }
    if (!tmp.renameTo(target)) {
      tmp.copyTo(target, overwrite = true)
      tmp.delete()
    }
  }
}
