package com.example.ui.modals

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AvatarFrame
import com.example.data.CustomAssetMediaManager
import com.example.data.CustomEntryAsset
import com.example.data.CustomFrameAsset
import com.example.data.CustomGiftAsset
import com.example.data.PreparedCustomMedia
import com.example.data.UniqueIdRecord
import com.example.data.UniqueIdType
import com.example.data.UniqueIdValidator
import com.example.data.UserProfile
import com.example.data.formatCoinsCompact
import com.example.ui.components.CustomAssetVisual
import com.example.ui.components.FramedAvatar
import com.example.ui.screens.PublicIdPill
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldBright
import com.example.ui.theme.AmberGoldContainer
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.ElectricLavender
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.LoungeBorder
import com.example.ui.theme.LoungeCardElevated
import com.example.ui.theme.ObsidianNight
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UploadFrameOwnerTab(
    customFrames: List<CustomFrameAsset>,
    users: List<UserProfile>,
    onSaveFrame: suspend (media: PreparedCustomMedia, replaceFrameId: String?, onProgress: (Float) -> Unit) -> Result<String>,
    onDeleteFrame: suspend (frameId: String) -> Result<Unit>,
    onProvideFrameToUser: suspend (targetUserId: String, frameId: String) -> Result<Unit>,
    onProvideFrameToAll: suspend (frameId: String) -> Result<Int>,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pendingQueue by remember { mutableStateOf<List<PreparedCustomMedia>>(emptyList()) }
    var replacingFrameId by remember { mutableStateOf<String?>(null) }
    var selectedFrameId by remember { mutableStateOf<String?>(null) }
    var userSearch by rememberSaveable { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    fun ingestUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            isBusy = true
            progress = 0.2f
            val prepared = mutableListOf<PreparedCustomMedia>()
            var lastError: String? = null
            for ((idx, uri) in uris.withIndex()) {
                val res = CustomAssetMediaManager.prepareFromUri(context, uri, allowVideo = false)
                res.onSuccess { prepared.add(it) }
                    .onFailure { lastError = it.localizedMessage }
                progress = 0.2f + ((idx + 1).toFloat() / uris.size.toFloat()) * 0.7f
            }
            if (prepared.isNotEmpty()) {
                pendingQueue = if (replacingFrameId != null) listOf(prepared.first()) else pendingQueue + prepared
            }
            if (lastError != null) {
                onNotify(lastError ?: "Some files could not be processed.")
            }
            isBusy = false
            progress = 0f
        }
    }

    val galleryMultiLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris -> ingestUris(uris) }

    val fileManagerMultiLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> ingestUris(uris) }

    val selectedFrame = customFrames.firstOrNull { it.id == selectedFrameId }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 260.dp, max = 520.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (replacingFrameId != null) "Replace Selected Frame" else "Custom Frame Uploader",
            style = MaterialTheme.typography.titleMedium,
            color = AmberGold
        )
        Text(
            text = "Upload PNG, JPG, WebP, GIF, SVG or PDF (auto-converted to transparent PNG). Uploaded frames auto-fit around user DPs.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    galleryMultiLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                enabled = !isBusy,
                shape = CircleShape,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("owner_frame_gallery_btn")
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Gallery", color = AmberGold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = {
                    fileManagerMultiLauncher.launch(arrayOf("image/*", "application/pdf"))
                },
                enabled = !isBusy,
                shape = CircleShape,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("owner_frame_files_btn")
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = null, tint = ElectricLavender, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("File Manager", color = ElectricLavender, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (isBusy) {
            LinearProgressIndicator(
                progress = { progress.coerceIn(0.05f, 1f) },
                color = AmberGold,
                trackColor = LoungeBorder,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (pendingQueue.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = LoungeCardElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AmberGold.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (replacingFrameId != null) "Preview Replacement" else "Preview Before Publishing (${pendingQueue.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = AmberGold
                        )
                        IconButton(onClick = {
                            pendingQueue = emptyList()
                            replacingFrameId = null
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear preview", tint = CoralDanger)
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pendingQueue.forEach { item ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(84.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(ObsidianNight.copy(alpha = 0.6f))
                                        .border(1.dp, LoungeBorder, RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CustomAssetVisual(
                                        collection = "custom_frames",
                                        assetId = "preview_${item.hashCode()}",
                                        updatedAtMs = 0L,
                                        mimeType = item.mimeType,
                                        inlineBase64 = "",
                                        chunkCount = 0,
                                        preparedMedia = item,
                                        modifier = Modifier.size(76.dp)
                                    )
                                }
                                Text(
                                    text = "${item.sourceFormat} • ${item.fileSizeBytes / 1024}KB",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            val toUpload = pendingQueue
                            val targetReplace = replacingFrameId
                            scope.launch {
                                isBusy = true
                                var uploaded = 0
                                for ((idx, item) in toUpload.withIndex()) {
                                    val res = onSaveFrame(item, targetReplace) { p ->
                                        progress = (idx + p) / toUpload.size.toFloat()
                                    }
                                    if (res.isSuccess) uploaded++
                                }
                                isBusy = false
                                progress = 0f
                                pendingQueue = emptyList()
                                replacingFrameId = null
                                onNotify("Published $uploaded custom frame(s) to server.")
                            }
                        },
                        enabled = !isBusy,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = ObsidianNight),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("owner_publish_frames_btn")
                    ) {
                        Text(if (replacingFrameId != null) "Save Replacement Frame" else "Publish ${pendingQueue.size} Frame(s)")
                    }
                }
            }
        }

        Text(
            text = "FRAME",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = AmberGold,
            modifier = Modifier.testTag("owner_frame_gallery_heading")
        )

        if (customFrames.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = LoungeCardElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, LoungeBorder, RoundedCornerShape(14.dp))
            ) {
                Text(
                    text = "No custom frames uploaded yet. Pick files above to add visual frames here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                customFrames.forEach { frameAsset ->
                    val isSelected = frameAsset.id == selectedFrameId
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) AmberGoldContainer.copy(alpha = 0.35f) else LoungeCardElevated,
                        modifier = Modifier
                            .size(92.dp)
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) AmberGoldBright else LoungeBorder,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                selectedFrameId = if (isSelected) null else frameAsset.id
                            }
                            .testTag("owner_frame_tile_${frameAsset.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            FramedAvatar(
                                displayName = "DP",
                                frame = AvatarFrame.NONE,
                                size = 38.dp,
                                customFrameAssetOverride = frameAsset
                            )
                        }
                    }
                }
            }
        }

        if (selectedFrame != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = LoungeCardElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AmberGold.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FramedAvatar(
                            displayName = "DP",
                            frame = AvatarFrame.NONE,
                            size = 42.dp,
                            customFrameAssetOverride = selectedFrame
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${selectedFrame.sourceFormat} • ${selectedFrame.width}x${selectedFrame.height} • ${selectedFrame.fileSizeBytes / 1024} KB",
                                style = MaterialTheme.typography.labelMedium,
                                color = AmberGold
                            )
                            Text(
                                text = "Tap Replace, Give to All, or Grant to a specific user below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                replacingFrameId = selectedFrame.id
                                galleryMultiLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Replace", color = AmberGold)
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isBusy = true
                                    val res = onProvideFrameToAll(selectedFrame.id)
                                    isBusy = false
                                    res.onSuccess { c -> onNotify("Custom frame provided to $c users!") }
                                        .onFailure { onNotify(it.localizedMessage ?: "Could not grant frame.") }
                                }
                            },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("All Users", color = EmeraldLive)
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val res = onDeleteFrame(selectedFrame.id)
                                    res.onSuccess {
                                        selectedFrameId = null
                                        onNotify("Frame deleted from server.")
                                    }.onFailure { onNotify(it.localizedMessage ?: "Delete failed.") }
                                }
                            },
                            shape = CircleShape
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete frame", tint = CoralDanger, modifier = Modifier.size(18.dp))
                        }
                    }

                    OutlinedTextField(
                        value = userSearch,
                        onValueChange = { userSearch = it },
                        placeholder = { Text("Search user by name / ID to give this frame...") },
                        singleLine = true,
                        shape = CircleShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AmberGold,
                            unfocusedBorderColor = LoungeBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    val matches = remember(users, userSearch) {
                        val q = userSearch.trim().lowercase()
                        if (q.isEmpty()) users.take(6)
                        else users.filter {
                            it.displayName.lowercase().contains(q) ||
                                it.effectivePublicId().lowercase().contains(q) ||
                                it.userId.lowercase().contains(q)
                        }.take(6)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        matches.forEach { target ->
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        onProvideFrameToUser(target.userId, selectedFrame.id)
                                            .onSuccess { onNotify("Frame given to ${target.displayName}") }
                                            .onFailure { onNotify(it.localizedMessage ?: "Failed to assign frame.") }
                                    }
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "${target.displayName} (${target.effectivePublicId()})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberGold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UploadGiftOwnerTab(
    customGifts: List<CustomGiftAsset>,
    onSaveGift: suspend (
        name: String,
        coinPrice: Long,
        emoji: String,
        enabled: Boolean,
        media: PreparedCustomMedia?,
        existing: CustomGiftAsset?,
        onProgress: (Float) -> Unit
    ) -> Result<String>,
    onToggleGiftEnabled: suspend (CustomGiftAsset, Boolean) -> Result<Unit>,
    onDeleteGift: suspend (String) -> Result<Unit>,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var giftName by rememberSaveable { mutableStateOf("") }
    var coinInput by rememberSaveable { mutableStateOf("250000") }
    var enabledFlag by rememberSaveable { mutableStateOf(true) }
    var editingGift by remember { mutableStateOf<CustomGiftAsset?>(null) }
    var pendingMedia by remember { mutableStateOf<PreparedCustomMedia?>(null) }
    var isBusy by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    fun ingestUri(uri: Uri?) {
        if (uri == null) return
        scope.launch {
            isBusy = true
            progress = 0.25f
            CustomAssetMediaManager.prepareFromUri(context, uri, allowVideo = true)
                .onSuccess { media ->
                    pendingMedia = media
                    if (giftName.isBlank()) giftName = media.displayName.take(30)
                }
                .onFailure { onNotify(it.localizedMessage ?: "Failed to read file.") }
            isBusy = false
            progress = 0f
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> ingestUri(uri) }

    val fileManagerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> ingestUri(uri) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 260.dp, max = 520.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (editingGift != null) "Edit Gift: ${editingGift!!.name}" else "Upload Custom Gift",
            style = MaterialTheme.typography.titleMedium,
            color = AmberGold
        )
        Text(
            text = "All uploaded gifts sync live to every user's room Gift Box. Supports PNG, JPG, WebP, GIF, SVG, MP4, and PDF.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    galleryLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                },
                enabled = !isBusy,
                shape = CircleShape,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("owner_gift_gallery_btn")
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Gallery", color = AmberGold)
            }
            OutlinedButton(
                onClick = {
                    fileManagerLauncher.launch(arrayOf("image/*", "application/pdf", "video/mp4"))
                },
                enabled = !isBusy,
                shape = CircleShape,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("owner_gift_files_btn")
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = null, tint = ElectricLavender, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("File Manager", color = ElectricLavender)
            }
        }

        if (pendingMedia != null || editingGift != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(LoungeCardElevated)
                    .border(1.dp, AmberGold.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(10.dp)
            ) {
                CustomAssetVisual(
                    collection = "custom_gifts",
                    assetId = editingGift?.id ?: "preview_gift",
                    updatedAtMs = editingGift?.updatedAtMs ?: 0L,
                    mimeType = pendingMedia?.mimeType ?: editingGift?.mimeType.orEmpty(),
                    inlineBase64 = editingGift?.inlineBase64.orEmpty(),
                    chunkCount = editingGift?.chunkCount ?: 0,
                    preparedMedia = pendingMedia,
                    modifier = Modifier.size(64.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    val fmt = pendingMedia?.sourceFormat ?: editingGift?.sourceFormat.orEmpty()
                    val sizeKb = ((pendingMedia?.fileSizeBytes ?: editingGift?.fileSizeBytes ?: 0L) / 1024L)
                    Text(text = "Preview Ready ($fmt • ${sizeKb}KB)", style = MaterialTheme.typography.labelMedium, color = AmberGold)
                    Text(
                        text = if (editingGift != null && pendingMedia == null) "Using current media (pick above to replace)" else "New media selected",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (editingGift != null) {
                    IconButton(onClick = {
                        editingGift = null
                        pendingMedia = null
                        giftName = ""
                        coinInput = "250000"
                    }) {
                        Icon(Icons.Default.Close, contentDescription = "Cancel edit", tint = CoralDanger)
                    }
                }
            }
        }

        OutlinedTextField(
            value = giftName,
            onValueChange = { if (it.length <= 40) giftName = it },
            label = { Text("Gift Name") },
            placeholder = { Text("e.g. Royal Falcon") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = AmberGold, unfocusedBorderColor = LoungeBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("owner_gift_name_input")
        )

        OutlinedTextField(
            value = coinInput,
            onValueChange = { raw -> coinInput = raw.filter { it.isDigit() }.take(10) },
            label = { Text("Gift Coin Price (Any positive amount)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = AmberGold, unfocusedBorderColor = LoungeBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("owner_gift_price_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(100L, 5_000L, 250_000L, 500_000L, 10_000_000L).forEach { preset ->
                FilterChip(
                    selected = coinInput.toLongOrNull() == preset,
                    onClick = { coinInput = preset.toString() },
                    label = { Text(formatCoinsCompact(preset), style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberGoldContainer,
                        selectedLabelColor = AmberGold,
                        containerColor = ObsidianNight.copy(alpha = 0.5f),
                        labelColor = ElectricLavender
                    )
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Visible in Room Gift Box", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Switch(
                checked = enabledFlag,
                onCheckedChange = { enabledFlag = it },
                colors = SwitchDefaults.colors(checkedThumbColor = ObsidianNight, checkedTrackColor = AmberGold)
            )
        }

        if (isBusy) {
            LinearProgressIndicator(
                progress = { progress.coerceIn(0.05f, 1f) },
                color = AmberGold,
                trackColor = LoungeBorder,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Button(
            onClick = {
                val coins = coinInput.toLongOrNull() ?: 0L
                if (giftName.isBlank()) {
                    onNotify("Enter a gift name.")
                    return@Button
                }
                if (coins <= 0L) {
                    onNotify("Coin price must be greater than 0.")
                    return@Button
                }
                if (pendingMedia == null && editingGift == null) {
                    onNotify("Pick a gift image, GIF, SVG, MP4, or PDF first.")
                    return@Button
                }
                scope.launch {
                    isBusy = true
                    val res = onSaveGift(giftName, coins, "\uD83C\uDF81", enabledFlag, pendingMedia, editingGift) { p ->
                        progress = p
                    }
                    isBusy = false
                    progress = 0f
                    res.onSuccess {
                        giftName = ""
                        pendingMedia = null
                        editingGift = null
                        onNotify("Custom gift saved & synced to Gift Box!")
                    }.onFailure { onNotify(it.localizedMessage ?: "Failed to save gift.") }
                }
            },
            enabled = !isBusy,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = ObsidianNight),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("owner_save_gift_btn")
        ) {
            Text(if (editingGift != null) "Save Gift Changes" else "Publish Gift")
        }

        Text("Published Custom Gifts (${customGifts.size})", style = MaterialTheme.typography.titleSmall, color = AmberGold)

        customGifts.forEach { gift ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = LoungeCardElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, LoungeBorder, RoundedCornerShape(14.dp))
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CustomAssetVisual(
                        collection = "custom_gifts",
                        assetId = gift.id,
                        updatedAtMs = gift.updatedAtMs,
                        mimeType = gift.mimeType,
                        inlineBase64 = gift.inlineBase64,
                        chunkCount = gift.chunkCount,
                        modifier = Modifier.size(48.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(gift.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = "\uD83E\uDE99 ${formatCoinsCompact(gift.coinPrice)} (${gift.coinPrice}) • ${gift.sourceFormat}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGold
                        )
                    }
                    Switch(
                        checked = gift.enabled,
                        onCheckedChange = { next ->
                            scope.launch {
                                onToggleGiftEnabled(gift, next)
                                    .onFailure { onNotify(it.localizedMessage ?: "Toggle failed.") }
                            }
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = ObsidianNight, checkedTrackColor = EmeraldLive)
                    )
                    IconButton(onClick = {
                        editingGift = gift
                        pendingMedia = null
                        giftName = gift.name
                        coinInput = gift.coinPrice.toString()
                        enabledFlag = gift.enabled
                    }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit gift", tint = AmberGold)
                    }
                    IconButton(onClick = {
                        scope.launch {
                            onDeleteGift(gift.id)
                                .onSuccess { onNotify("Deleted ${gift.name}") }
                                .onFailure { onNotify(it.localizedMessage ?: "Delete failed.") }
                        }
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete gift", tint = CoralDanger)
                    }
                }
            }
        }
    }
}

@Composable
fun UploadEntryOwnerTab(
    customEntries: List<CustomEntryAsset>,
    users: List<UserProfile>,
    onSaveEntry: suspend (
        name: String,
        enabled: Boolean,
        media: PreparedCustomMedia?,
        existing: CustomEntryAsset?,
        onProgress: (Float) -> Unit
    ) -> Result<String>,
    onToggleEntryEnabled: suspend (CustomEntryAsset, Boolean) -> Result<Unit>,
    onDeleteEntry: suspend (String) -> Result<Unit>,
    onAssignEntryToUser: suspend (targetUserId: String, customEntryId: String) -> Result<Unit>,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var entryName by rememberSaveable { mutableStateOf("") }
    var enabledFlag by rememberSaveable { mutableStateOf(true) }
    var editingEntry by remember { mutableStateOf<CustomEntryAsset?>(null) }
    var pendingMedia by remember { mutableStateOf<PreparedCustomMedia?>(null) }
    var selectedAssignEntryId by remember { mutableStateOf<String?>(null) }
    var uidSearch by rememberSaveable { mutableStateOf("") }
    var selectedTargetUid by rememberSaveable { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    fun ingestUri(uri: Uri?) {
        if (uri == null) return
        scope.launch {
            isBusy = true
            progress = 0.25f
            CustomAssetMediaManager.prepareFromUri(context, uri, allowVideo = true)
                .onSuccess { media ->
                    pendingMedia = media
                    if (entryName.isBlank()) entryName = media.displayName.take(30)
                }
                .onFailure { onNotify(it.localizedMessage ?: "Failed to read file.") }
            isBusy = false
            progress = 0f
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> ingestUri(uri) }

    val fileManagerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> ingestUri(uri) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 260.dp, max = 520.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (editingEntry != null) "Edit Entry: ${editingEntry!!.name}" else "Upload Room Entry Effect",
            style = MaterialTheme.typography.titleMedium,
            color = AmberGold
        )
        Text(
            text = "Upload GIF, WebP, MP4, PNG, JPG, SVG, or PDF. Assigned UIDs trigger a centered 65% room entry animation with sound.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    galleryLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                },
                enabled = !isBusy,
                shape = CircleShape,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("owner_entry_gallery_btn")
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Gallery", color = AmberGold)
            }
            OutlinedButton(
                onClick = {
                    fileManagerLauncher.launch(arrayOf("image/*", "application/pdf", "video/mp4"))
                },
                enabled = !isBusy,
                shape = CircleShape,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("owner_entry_files_btn")
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = null, tint = ElectricLavender, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("File Manager", color = ElectricLavender)
            }
        }

        if (pendingMedia != null || editingEntry != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(LoungeCardElevated)
                    .border(1.dp, AmberGold.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(10.dp)
            ) {
                CustomAssetVisual(
                    collection = "custom_entries",
                    assetId = editingEntry?.id ?: "preview_entry",
                    updatedAtMs = editingEntry?.updatedAtMs ?: 0L,
                    mimeType = pendingMedia?.mimeType ?: editingEntry?.mimeType.orEmpty(),
                    inlineBase64 = editingEntry?.inlineBase64.orEmpty(),
                    chunkCount = editingEntry?.chunkCount ?: 0,
                    preparedMedia = pendingMedia,
                    modifier = Modifier.size(72.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    val fmt = pendingMedia?.sourceFormat ?: editingEntry?.sourceFormat.orEmpty()
                    Text("Preview ($fmt)", style = MaterialTheme.typography.labelMedium, color = AmberGold)
                    Text("Ready to publish & assign to UIDs", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (editingEntry != null) {
                    IconButton(onClick = {
                        editingEntry = null
                        pendingMedia = null
                        entryName = ""
                    }) {
                        Icon(Icons.Default.Close, contentDescription = "Cancel edit", tint = CoralDanger)
                    }
                }
            }
        }

        OutlinedTextField(
            value = entryName,
            onValueChange = { if (it.length <= 40) entryName = it },
            label = { Text("Entry Effect Name") },
            placeholder = { Text("e.g. Royal Fire Arrival") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = AmberGold, unfocusedBorderColor = LoungeBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("owner_entry_name_input")
        )

        if (isBusy) {
            LinearProgressIndicator(
                progress = { progress.coerceIn(0.05f, 1f) },
                color = AmberGold,
                trackColor = LoungeBorder,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Button(
            onClick = {
                if (entryName.isBlank()) {
                    onNotify("Enter an entry effect name.")
                    return@Button
                }
                if (pendingMedia == null && editingEntry == null) {
                    onNotify("Pick an entry animation or image first.")
                    return@Button
                }
                scope.launch {
                    isBusy = true
                    val res = onSaveEntry(entryName, enabledFlag, pendingMedia, editingEntry) { p -> progress = p }
                    isBusy = false
                    progress = 0f
                    res.onSuccess { createdId ->
                        entryName = ""
                        pendingMedia = null
                        editingEntry = null
                        selectedAssignEntryId = createdId
                        onNotify("Entry effect saved to server!")
                    }.onFailure { onNotify(it.localizedMessage ?: "Failed to save entry.") }
                }
            },
            enabled = !isBusy,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = ObsidianNight),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("owner_save_entry_btn")
        ) {
            Text(if (editingEntry != null) "Save Entry Changes" else "Publish Entry Effect")
        }

        if (customEntries.isNotEmpty()) {
            Text("Assign Entry to User UID", style = MaterialTheme.typography.titleSmall, color = AmberGold)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                customEntries.forEach { entry ->
                    val chosen = selectedAssignEntryId == entry.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (chosen) AmberGoldContainer else LoungeCardElevated,
                        modifier = Modifier
                            .border(1.dp, if (chosen) AmberGold else LoungeBorder, RoundedCornerShape(14.dp))
                            .clickable { selectedAssignEntryId = entry.id }
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CustomAssetVisual(
                                collection = "custom_entries",
                                assetId = entry.id,
                                updatedAtMs = entry.updatedAtMs,
                                mimeType = entry.mimeType,
                                inlineBase64 = entry.inlineBase64,
                                chunkCount = entry.chunkCount,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(entry.name, style = MaterialTheme.typography.labelMedium, color = if (chosen) AmberGold else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = uidSearch,
                onValueChange = { uidSearch = it },
                placeholder = { Text("Search user or enter UID / ID...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AmberGold) },
                singleLine = true,
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = AmberGold, unfocusedBorderColor = LoungeBorder),
                modifier = Modifier.fillMaxWidth()
            )

            val candidateUsers = remember(users, uidSearch) {
                val q = uidSearch.trim().lowercase()
                if (q.isEmpty()) users.take(6)
                else users.filter {
                    it.userId.lowercase().contains(q) ||
                        it.effectivePublicId().lowercase().contains(q) ||
                        it.displayName.lowercase().contains(q)
                }.take(8)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                candidateUsers.forEach { u ->
                    val selected = selectedTargetUid == u.userId
                    FilterChip(
                        selected = selected,
                        onClick = { selectedTargetUid = u.userId },
                        label = { Text("${u.displayName} (${u.effectivePublicId()})", style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberGoldContainer,
                            selectedLabelColor = AmberGold
                        )
                    )
                }
            }

            val resolvedTargetUid = selectedTargetUid.ifBlank {
                users.firstOrNull {
                    it.userId.equals(uidSearch.trim(), ignoreCase = true) ||
                        it.effectivePublicId().equals(uidSearch.trim(), ignoreCase = true)
                }?.userId ?: uidSearch.trim()
            }

            Button(
                onClick = {
                    val entryId = selectedAssignEntryId
                    if (entryId.isNullOrBlank()) {
                        onNotify("Select an uploaded Entry Effect first.")
                        return@Button
                    }
                    if (resolvedTargetUid.isBlank()) {
                        onNotify("Select or type a target UID.")
                        return@Button
                    }
                    scope.launch {
                        onAssignEntryToUser(resolvedTargetUid, entryId)
                            .onSuccess { onNotify("Entry effect assigned to UID!") }
                            .onFailure { onNotify(it.localizedMessage ?: "Assignment failed.") }
                    }
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive, contentColor = ObsidianNight),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Assign Selected Entry to User")
            }

            Text("Uploaded Entries (${customEntries.size})", style = MaterialTheme.typography.titleSmall, color = AmberGold)
            customEntries.forEach { entry ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = LoungeCardElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, LoungeBorder, RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CustomAssetVisual(
                            collection = "custom_entries",
                            assetId = entry.id,
                            updatedAtMs = entry.updatedAtMs,
                            mimeType = entry.mimeType,
                            inlineBase64 = entry.inlineBase64,
                            chunkCount = entry.chunkCount,
                            modifier = Modifier.size(46.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(entry.sourceFormat, style = MaterialTheme.typography.labelSmall, color = AmberGold)
                        }
                        Switch(
                            checked = entry.enabled,
                            onCheckedChange = { next ->
                                scope.launch { onToggleEntryEnabled(entry, next) }
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = ObsidianNight, checkedTrackColor = EmeraldLive)
                        )
                        IconButton(onClick = {
                            editingEntry = entry
                            pendingMedia = null
                            entryName = entry.name
                            enabledFlag = entry.enabled
                        }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit entry", tint = AmberGold)
                        }
                        IconButton(onClick = {
                            scope.launch {
                                onDeleteEntry(entry.id)
                                    .onSuccess { onNotify("Deleted ${entry.name}") }
                                    .onFailure { onNotify(it.localizedMessage ?: "Delete failed.") }
                            }
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete entry", tint = CoralDanger)
                        }
                    }
                }
            }

            val assignedUsers = remember(users, customEntries) {
                users.filter { it.assignedCustomEntryId.isNotBlank() }
            }
            if (assignedUsers.isNotEmpty()) {
                Text("Active UID Assignments (${assignedUsers.size})", style = MaterialTheme.typography.titleSmall, color = AmberGold)
                assignedUsers.forEach { u ->
                    val eName = customEntries.firstOrNull { it.id == u.assignedCustomEntryId }?.name ?: u.assignedCustomEntryId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(LoungeCardElevated)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${u.displayName} (${u.effectivePublicId()})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text("Entry: $eName", style = MaterialTheme.typography.labelSmall, color = AmberGold)
                        }
                        IconButton(onClick = {
                            scope.launch {
                                onAssignEntryToUser(u.userId, "")
                                    .onSuccess { onNotify("Removed custom entry from ${u.displayName}") }
                            }
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove assignment", tint = CoralDanger, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UniqueIdManagerOwnerTab(
    users: List<UserProfile>,
    uniqueIds: List<UniqueIdRecord>,
    onAssignUniqueId: suspend (targetUid: String, rawId: String, type: UniqueIdType) -> Result<String>,
    onRemoveUniqueId: suspend (UniqueIdRecord) -> Result<Unit>,
    onNotify: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var idType by rememberSaveable { mutableStateOf(UniqueIdType.BINARY) }
    var idInput by rememberSaveable { mutableStateOf("") }
    var targetSearch by rememberSaveable { mutableStateOf("") }
    var selectedTargetUid by rememberSaveable { mutableStateOf("") }
    var filterQuery by rememberSaveable { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }

    val normalizedInput = UniqueIdValidator.normalize(idInput, idType)
    val validationErr = if (idInput.isBlank()) null else UniqueIdValidator.validationMessage(normalizedInput, idType)
    val duplicateOwner = remember(normalizedInput, uniqueIds, users, selectedTargetUid) {
        if (normalizedInput.isBlank()) null
        else {
            val fromRegistry = uniqueIds.firstOrNull { it.uniqueId == normalizedInput && it.assignedUid != selectedTargetUid }
            val fromUsers = users.firstOrNull { it.effectivePublicId().equals(normalizedInput, ignoreCase = true) && it.userId != selectedTargetUid }
            fromRegistry?.assignedName ?: fromUsers?.displayName
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 260.dp, max = 520.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Unique ID Manager", style = MaterialTheme.typography.titleMedium, color = AmberGold)
        Text(
            text = "Assign special Binary (0 & 1 only) or Alphabetic (A–Z only) Unique IDs to any user UID. Duplicates are strictly blocked.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            UniqueIdType.entries.forEach { mode ->
                val selected = idType == mode
                FilterChip(
                    selected = selected,
                    onClick = {
                        idType = mode
                        idInput = ""
                    },
                    label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberGoldContainer,
                        selectedLabelColor = AmberGold,
                        containerColor = ObsidianNight.copy(alpha = 0.5f),
                        labelColor = ElectricLavender
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("unique_id_mode_${mode.id}")
                )
            }
        }

        OutlinedTextField(
            value = targetSearch,
            onValueChange = { targetSearch = it },
            placeholder = { Text("Search user by name, UID, or current ID...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AmberGold) },
            singleLine = true,
            shape = CircleShape,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = AmberGold, unfocusedBorderColor = LoungeBorder),
            modifier = Modifier.fillMaxWidth()
        )

        val matchedUsers = remember(users, targetSearch) {
            val q = targetSearch.trim().lowercase()
            if (q.isEmpty()) users.take(6)
            else users.filter {
                it.displayName.lowercase().contains(q) ||
                    it.userId.lowercase().contains(q) ||
                    it.effectivePublicId().lowercase().contains(q)
            }.take(8)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            matchedUsers.forEach { u ->
                val chosen = selectedTargetUid == u.userId
                FilterChip(
                    selected = chosen,
                    onClick = { selectedTargetUid = u.userId },
                    label = { Text("${u.displayName} (${u.effectivePublicId()})", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberGoldContainer,
                        selectedLabelColor = AmberGold
                    )
                )
            }
        }

        OutlinedTextField(
            value = idInput,
            onValueChange = { raw ->
                val filtered = when (idType) {
                    UniqueIdType.BINARY -> raw.filter { it == '0' || it == '1' }.take(20)
                    UniqueIdType.ALPHABETIC -> raw.filter { it.isLetter() && it in 'A'..'z' }.uppercase().take(20)
                }
                idInput = filtered
            },
            label = { Text("Custom ${idType.label}") },
            placeholder = { Text(idType.hint) },
            isError = validationErr != null || duplicateOwner != null,
            supportingText = {
                when {
                    duplicateOwner != null -> Text("Duplicate ID: already owned by $duplicateOwner", color = CoralDanger)
                    validationErr != null -> Text(validationErr, color = CoralDanger)
                    else -> Text("Format valid: ${idType.hint}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = if (idType == UniqueIdType.BINARY) KeyboardType.Number else KeyboardType.Ascii
            ),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = AmberGold, unfocusedBorderColor = LoungeBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("unique_id_input")
        )

        Button(
            onClick = {
                val target = selectedTargetUid
                if (target.isBlank()) {
                    onNotify("Select a target user above first.")
                    return@Button
                }
                val err = UniqueIdValidator.validationMessage(normalizedInput, idType)
                if (err != null) {
                    onNotify(err)
                    return@Button
                }
                if (duplicateOwner != null) {
                    onNotify("Unique ID already assigned to $duplicateOwner.")
                    return@Button
                }
                scope.launch {
                    isBusy = true
                    val res = onAssignUniqueId(target, normalizedInput, idType)
                    isBusy = false
                    res.onSuccess { assigned ->
                        idInput = ""
                        onNotify("Assigned Unique ID \"$assigned\"!")
                    }.onFailure { onNotify(it.localizedMessage ?: "Failed to assign Unique ID.") }
                }
            },
            enabled = !isBusy && selectedTargetUid.isNotBlank() && UniqueIdValidator.isValid(normalizedInput, idType) && duplicateOwner == null,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = ObsidianNight),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("unique_id_assign_btn")
        ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Assign Unique ID")
        }

        OutlinedTextField(
            value = filterQuery,
            onValueChange = { filterQuery = it },
            placeholder = { Text("Search assigned Unique IDs...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AmberGold) },
            singleLine = true,
            shape = CircleShape,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = AmberGold, unfocusedBorderColor = LoungeBorder),
            modifier = Modifier.fillMaxWidth()
        )

        val filteredRecords = remember(uniqueIds, filterQuery) {
            val q = filterQuery.trim().lowercase()
            if (q.isEmpty()) uniqueIds
            else uniqueIds.filter {
                it.uniqueId.lowercase().contains(q) ||
                    it.assignedName.lowercase().contains(q) ||
                    it.assignedUid.lowercase().contains(q)
            }
        }

        Text("Assigned Unique IDs (${filteredRecords.size})", style = MaterialTheme.typography.titleSmall, color = AmberGold)
        filteredRecords.forEach { rec ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = LoungeCardElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, LoungeBorder, RoundedCornerShape(14.dp))
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PublicIdPill(publicId = rec.uniqueId)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rec.assignedName.ifBlank { rec.assignedUid }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Text("${rec.typeEnum().label} • UID ${rec.assignedUid.take(10)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = {
                        idType = rec.typeEnum()
                        idInput = rec.uniqueId
                        selectedTargetUid = rec.assignedUid
                    }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Unique ID", tint = AmberGold)
                    }
                    IconButton(onClick = {
                        scope.launch {
                            onRemoveUniqueId(rec)
                                .onSuccess { onNotify("Removed Unique ID ${rec.uniqueId}") }
                                .onFailure { onNotify(it.localizedMessage ?: "Remove failed.") }
                        }
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove Unique ID", tint = CoralDanger)
                    }
                }
            }
        }
    }
}
