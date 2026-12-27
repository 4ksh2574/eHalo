package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ble.BleUiSnapshot
import com.example.data.local.CustomWatchFaceEntity
import com.example.domain.BuiltInWatchFace
import com.example.domain.WatchFaceCatalog
import com.example.domain.WatchFaceCategory
import com.example.ui.components.CircularFaceArtwork
import com.example.ui.components.HaloCard
import com.example.ui.components.MinimalHaloDialCanvas
import com.example.ui.components.StatusBadge
import com.example.ui.theme.HaloAmberWarning
import com.example.ui.theme.HaloMintSecondary
import com.example.ui.theme.HaloTealPrimary

@Composable
fun WatchFacesScreen(
    bleState: BleUiSnapshot,
    selectedCategory: WatchFaceCategory,
    selectedFaceId: String,
    customFaces: List<CustomWatchFaceEntity>,
    onSelectCategory: (WatchFaceCategory) -> Unit,
    onSelectFace: (String) -> Unit,
    onAddCustomPhotoFace: (name: String, uri: String) -> Unit,
    onAddBinPackage: (name: String, uri: String, sizeBytes: Long?) -> Unit,
    onDeleteCustomFace: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showProtocolDialog by remember { mutableStateOf(false) }
    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var customNameInput by remember { mutableStateOf("My Photo Dial") }

    // Zero-permission Android Photo Picker (Google Play compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            pendingPhotoUri = uri
            customNameInput = "Custom Photo ${customFaces.size + 1}"
        }
    }

    // SAF picker for inspecting local .bin watch-face packages without broad storage permission
    val binPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            var displayName = "watchface.bin"
            var fileSize: Long? = null
            runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) fileSize = cursor.getLong(sizeIdx)
                    }
                }
            }
            onAddBinPackage(displayName, uri.toString(), fileSize)
        }
    }

    val builtInSelected: BuiltInWatchFace? =
        WatchFaceCatalog.builtInFaces.firstOrNull { it.id == selectedFaceId }
    val customSelected: CustomWatchFaceEntity? =
        customFaces.firstOrNull { it.id == selectedFaceId }

    val filteredBuiltIn = remember(selectedCategory) {
        when (selectedCategory) {
            WatchFaceCategory.ALL -> WatchFaceCatalog.builtInFaces
            WatchFaceCategory.CUSTOM -> emptyList()
            else -> WatchFaceCatalog.builtInFaces.filter { it.category == selectedCategory }
        }
    }
    val filteredCustom = remember(selectedCategory, customFaces) {
        if (selectedCategory == WatchFaceCategory.ALL || selectedCategory == WatchFaceCategory.CUSTOM) {
            customFaces
        } else {
            emptyList()
        }
    }

    if (pendingPhotoUri != null) {
        AlertDialog(
            onDismissRequest = { pendingPhotoUri = null },
            title = { Text("Save Custom Dial") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularFaceArtwork(
                        model = pendingPhotoUri,
                        contentDescription = "Custom watch face preview",
                        modifier = Modifier.size(140.dp),
                    )
                    OutlinedTextField(
                        value = customNameInput,
                        onValueChange = { customNameInput = it },
                        label = { Text("Dial Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "Cropped preview for the NoiseFit Halo 466 × 466 round AMOLED display.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddCustomPhotoFace(customNameInput.trim(), pendingPhotoUri.toString())
                        pendingPhotoUri = null
                    },
                ) { Text("Save Locally") }
            },
            dismissButton = {
                TextButton(onClick = { pendingPhotoUri = null }) { Text("Cancel") }
            },
        )
    }

    if (showProtocolDialog) {
        AlertDialog(
            onDismissRequest = { showProtocolDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = HaloAmberWarning,
                )
            },
            title = { Text("Watch-Face Transfer Blocked") },
            text = {
                Text(
                    text = "NoiseFit Halo watch faces use proprietary Realtek RTOS .bin packages with undocumented BLE upload opcodes and firmware-side checksum validation.\n\n" +
                        "To protect your watch from bricking or false success messages, Halo Companion does not send guessed bytes over Bluetooth. " +
                        "You can design and store dials locally now, and export your watch's real GATT report from the Device tab to help verify protocol compatibility.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(onClick = { showProtocolDialog = false }) { Text("Understood") }
            },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Watch Faces",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "466 × 466 round AMOLED studio · Local gallery",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Featured Live Preview Card
        item {
            HaloCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                borderColor = HaloTealPrimary.copy(alpha = 0.35f),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Simulated circular brushed watch bezel preview frame
                    Box(
                        modifier = Modifier
                            .size(204.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF14191A))
                            .border(4.dp, Color(0xFF2D3C3F), CircleShape)
                            .padding(10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            customSelected?.imageUri != null -> CircularFaceArtwork(
                                model = Uri.parse(customSelected.imageUri),
                                contentDescription = customSelected.name,
                                modifier = Modifier.fillMaxSize(),
                            )
                            builtInSelected != null && !builtInSelected.isBuiltInCanvas -> CircularFaceArtwork(
                                model = builtInSelected.previewRes,
                                previewResId = builtInSelected.previewRes,
                                contentDescription = builtInSelected.name,
                                modifier = Modifier.fillMaxSize(),
                            )
                            else -> MinimalHaloDialCanvas(
                                accentColor = HaloTealPrimary,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = customSelected?.name ?: builtInSelected?.name ?: "Halo Ring",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = when {
                                customSelected?.binFileName != null ->
                                    "${customSelected.binFileName} · ${formatSize(customSelected.binFileSizeBytes)}"
                                customSelected != null -> "Custom Photo Dial · 466 × 466 px"
                                else -> builtInSelected?.subtitle ?: ""
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }

                    StatusBadge(
                        text = if (bleState.capabilities.hasVerifiedWatchFaceTransfer) {
                            "Upload Verified"
                        } else {
                            "Upload Protocol Unverified"
                        },
                        color = if (bleState.capabilities.hasVerifiedWatchFaceTransfer) {
                            HaloMintSecondary
                        } else {
                            HaloAmberWarning
                        },
                        icon = Icons.Outlined.Info,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { showProtocolDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = Color(0xFF001F1A),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("watchface_upload_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Upload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Upload to Watch", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("watchface_pick_photo_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Photo Dial")
                        }
                        OutlinedButton(
                            onClick = {
                                binPickerLauncher.launch(arrayOf("*/*"))
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("watchface_import_bin_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FileOpen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Import .bin")
                        }
                    }
                }
            }
        }

        // Category Filter Row
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(WatchFaceCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { onSelectCategory(cat) },
                        label = { Text(cat.label) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("face_category_${cat.name.lowercase()}"),
                    )
                }
            }
        }

        // Installed Watch-Face Info Note
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Currently Installed on Watch",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Text(
                            text = "Not readable via standard BLE GATT services.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StatusBadge("Unavailable", HaloAmberWarning)
                }
            }
        }

        // Built-in Gallery
        if (filteredBuiltIn.isNotEmpty()) {
            item {
                Text(
                    text = "Studio Collection",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            items(filteredBuiltIn, key = { it.id }) { face ->
                val isSelected = face.id == selectedFaceId
                HaloCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectFace(face.id) }
                        .testTag("watchface_card_${face.id}"),
                    borderColor = if (isSelected) {
                        HaloTealPrimary
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                    },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (face.isBuiltInCanvas) {
                            MinimalHaloDialCanvas(
                                accentColor = HaloTealPrimary,
                                modifier = Modifier.size(68.dp),
                            )
                        } else {
                            CircularFaceArtwork(
                                model = face.previewRes,
                                previewResId = face.previewRes,
                                contentDescription = face.name,
                                modifier = Modifier.size(68.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(face.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                face.styleTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                face.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Selected",
                                tint = HaloTealPrimary,
                            )
                        }
                    }
                }
            }
        }

        // Custom / Imported Watch Faces
        if (filteredCustom.isNotEmpty()) {
            item {
                Text(
                    text = "Your Local Library",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            items(filteredCustom, key = { it.id }) { face ->
                val isSelected = face.id == selectedFaceId
                HaloCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectFace(face.id) },
                    borderColor = if (isSelected) {
                        HaloTealPrimary
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                    },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (face.imageUri != null) {
                            CircularFaceArtwork(
                                model = Uri.parse(face.imageUri),
                                contentDescription = face.name,
                                modifier = Modifier.size(62.dp),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FileOpen,
                                    contentDescription = ".bin package",
                                    tint = HaloAmberWarning,
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(face.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = face.binFileName?.let { "$it · ${formatSize(face.binFileSizeBytes)}" }
                                    ?: "Photo Dial · Saved locally",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = { onDeleteCustomFace(face.id) },
                            modifier = Modifier.testTag("delete_face_${face.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete watch face",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(6.dp)) }
    }
}

private fun formatSize(bytes: Long?): String {
    if (bytes == null || bytes <= 0L) return "Unknown size"
    return if (bytes < 1024) "$bytes B"
    else if (bytes < 1024 * 1024) "%.1f KB".format(bytes / 1024.0)
    else "%.2f MB".format(bytes / (1024.0 * 1024.0))
}
