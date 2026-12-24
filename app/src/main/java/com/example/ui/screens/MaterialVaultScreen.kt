package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.VaultAssetEntity
import com.example.domain.model.ChamberKey
import com.example.domain.model.VaultCategory
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.ChamberHeaderBar
import com.example.ui.theme.ArmedElegancePalette
import com.example.ui.theme.ArmedGlyph
import com.example.ui.theme.ArmedGlyphButton
import com.example.ui.theme.ArmedGlyphIcon
import com.example.ui.theme.ArmedStarDivider
import com.example.ui.theme.BodoniModaFamily
import com.example.ui.theme.DmMonoFamily
import com.example.ui.theme.DmSansFamily
import com.example.ui.theme.VelvetAtmosphereBackdrop

@Composable
fun MaterialVaultScreen(
  items: List<VaultAssetEntity>,
  hasActiveDocument: Boolean,
  hasSelectedImageLayer: Boolean,
  loadPreviewBitmapAsync: suspend (String) -> Bitmap?,
  onBatchImportUris: (List<Uri>, VaultCategory) -> Unit,
  onSaveSelectedLayerToVault: () -> Unit,
  onInsertVaultItem: (VaultAssetEntity, Boolean) -> Unit,
  onUpdateVaultItem: (VaultAssetEntity) -> Unit,
  onDeleteVaultItem: (String) -> Unit,
  onOpenMaterialFoundry: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler { onBack() }

  var query by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableStateOf(VaultCategory.ALL) }
  var favoritesOnly by remember { mutableStateOf(false) }
  var selectedCollection by remember { mutableStateOf<String?>(null) }
  var editTarget by remember { mutableStateOf<VaultAssetEntity?>(null) }
  var editName by remember { mutableStateOf("") }
  var editCollection by remember { mutableStateOf("") }
  var editTags by remember { mutableStateOf("") }

  val mediaLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
      if (uris.isNotEmpty()) {
        val cat = if (selectedCategory == VaultCategory.ALL) VaultCategory.TEXTURES else selectedCategory
        onBatchImportUris(uris, cat)
      }
    }

  val collections = remember(items) { items.map { it.collectionName }.distinct().sorted() }

  val visibleItems =
    remember(items, query, selectedCategory, favoritesOnly, selectedCollection) {
      val q = query.trim().lowercase()
      items.filter { item ->
        val catOk = selectedCategory == VaultCategory.ALL || item.category == selectedCategory.name
        val favOk = !favoritesOnly || item.isFavorite
        val colOk = selectedCollection == null || item.collectionName == selectedCollection
        val qOk =
          q.isEmpty() ||
            item.name.lowercase().contains(q) ||
            item.tagsCsv.lowercase().contains(q) ||
            item.collectionName.lowercase().contains(q)
        catOk && favOk && colOk && qOk
      }
    }

  VelvetAtmosphereBackdrop(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
      ChamberHeaderBar(
        chamberKey = ChamberKey.MATERIAL_VAULT,
        defaultTitle = "MATERIAL VAULT",
        onBack = onBack,
        backContentDescription = stringResource(R.string.a11y_back),
        backTestTag = "vault_back_button",
        trailingContent = {
          ArmedGlyphButton(
            glyph = ArmedGlyph.ADD,
            contentDescription = "Import materials",
            onClick = { mediaLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            testTag = "vault_import_button",
          )
        },
      )

      ArmedStarDivider(modifier = Modifier.padding(horizontal = 16.dp))
      Spacer(modifier = Modifier.height(8.dp))

      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(48.dp)
            .background(ArmedElegancePalette.Panel, RoundedCornerShape(3.dp))
            .border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ArmedGlyphIcon(glyph = ArmedGlyph.SEARCH, tint = ArmedElegancePalette.Platinum, iconSize = 18.dp)
        BasicTextField(
          value = query,
          onValueChange = { query = it },
          singleLine = true,
          cursorBrush = SolidColor(ArmedElegancePalette.Active),
          textStyle = TextStyle(fontFamily = DmSansFamily, fontSize = 14.sp, color = ArmedElegancePalette.Ivory),
          modifier = Modifier.weight(1f),
          decorationBox = { inner ->
            if (query.isEmpty()) Text("Search assets, tags, collections", fontFamily = DmSansFamily, fontSize = 13.sp, color = ArmedElegancePalette.Platinum.copy(0.6f))
            inner()
          },
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        VaultCategory.entries.forEach { cat ->
          ArmedActionButton(cat.label.uppercase(), selected = selectedCategory == cat, onClick = { selectedCategory = cat })
        }
        ArmedActionButton("FAVORITES", selected = favoritesOnly, onClick = { favoritesOnly = !favoritesOnly })
        ArmedActionButton("FOUNDRY +", accent = true, onClick = onOpenMaterialFoundry)
        if (hasSelectedImageLayer) {
          ArmedActionButton("SAVE ACTIVE LAYER", onClick = onSaveSelectedLayerToVault)
        }
      }

      if (collections.size > 1) {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 2.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          ArmedActionButton("ALL COLLECTIONS", selected = selectedCollection == null, onClick = { selectedCollection = null })
          collections.forEach { col ->
            ArmedActionButton(col, selected = selectedCollection == col, onClick = { selectedCollection = col })
          }
        }
      }

      if (visibleItems.isEmpty()) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
          Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("No reusable materials in this view.", fontFamily = DmSansFamily, fontSize = 15.sp, color = ArmedElegancePalette.Ivory)
            Text("Import PNGs, textures, ornaments or synthesize surfaces in Material Foundry.", fontFamily = DmSansFamily, fontSize = 12.sp, color = ArmedElegancePalette.Platinum, textAlign = TextAlign.Center)
          }
        }
      } else {
        LazyVerticalGrid(
          columns = GridCells.Adaptive(minSize = 156.dp),
          contentPadding = PaddingValues(16.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.weight(1f).fillMaxWidth().testTag("vault_grid"),
        ) {
          items(visibleItems, key = { it.id }) { item ->
            val bmp by produceState<Bitmap?>(initialValue = null, key1 = item.assetSha256) {
              value = loadPreviewBitmapAsync(item.assetSha256)
            }
            Surface(
              shape = RoundedCornerShape(3.dp),
              color = ArmedElegancePalette.Panel,
              border = BorderStroke(1.dp, ArmedElegancePalette.Line),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column {
                Box(modifier = Modifier.fillMaxWidth().aspectRatio(1.2f).background(ArmedElegancePalette.Stage)) {
                  CheckerboardPreview(modifier = Modifier.fillMaxSize(), cellDp = 9f)
                  bmp?.takeIf { !it.isRecycled }?.let { b ->
                    Image(bitmap = b.asImageBitmap(), contentDescription = item.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                  }
                }
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(item.name, fontFamily = DmSansFamily, fontSize = 13.sp, color = ArmedElegancePalette.Ivory, maxLines = 1, overflow = TextOverflow.Ellipsis)
                      Text("${item.collectionName} · ${item.category}", fontFamily = DmMonoFamily, fontSize = 9.sp, color = ArmedElegancePalette.Platinum)
                    }
                    IconButton(onClick = { onUpdateVaultItem(item.copy(isFavorite = !item.isFavorite)) }) {
                      Icon(
                        imageVector = if (item.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = "Favorite ${item.name}",
                        tint = if (item.isFavorite) ArmedElegancePalette.Active else ArmedElegancePalette.Platinum,
                      )
                    }
                  }
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ArmedActionButton("INSERT", accent = true, enabled = hasActiveDocument, onClick = { onInsertVaultItem(item, false) }, modifier = Modifier.weight(1f))
                    ArmedActionButton("TILE", enabled = hasActiveDocument, onClick = { onInsertVaultItem(item, true) })
                  }
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ArmedActionButton("EDIT", onClick = {
                      editTarget = item
                      editName = item.name
                      editCollection = item.collectionName
                      editTags = item.tagsCsv
                    }, modifier = Modifier.weight(1f))
                    ArmedActionButton("DEL", onClick = { onDeleteVaultItem(item.id) })
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  editTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { editTarget = null },
      containerColor = ArmedElegancePalette.Panel,
      title = { Text("ORGANIZE MATERIAL", color = ArmedElegancePalette.Ivory) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = editName, onValueChange = { editName = it }, singleLine = true, label = { Text("Name") })
          OutlinedTextField(value = editCollection, onValueChange = { editCollection = it }, singleLine = true, label = { Text("Collection") })
          OutlinedTextField(value = editTags, onValueChange = { editTags = it }, singleLine = true, label = { Text("Tags (comma separated)") })
        }
      },
      confirmButton = {
        TextButton(onClick = {
          onUpdateVaultItem(target.copy(name = editName.ifBlank { target.name }, collectionName = editCollection.ifBlank { "General" }, tagsCsv = editTags))
          editTarget = null
        }) { Text("SAVE", color = ArmedElegancePalette.Active) }
      },
      dismissButton = { TextButton(onClick = { editTarget = null }) { Text("CANCEL", color = ArmedElegancePalette.Platinum) } },
    )
  }
}
