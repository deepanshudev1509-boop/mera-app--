package com.example.ui.modals

import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.example.audio.MusicPlayerState
import com.example.data.AvatarFrame
import com.example.data.DirectoryUser
import com.example.data.EntryEffect
import com.example.data.MicThemeOption
import com.example.data.PartyCatalog
import com.example.data.RoomEffectType
import com.example.data.RoomMember
import com.example.data.UserProfile
import com.example.data.VoiceRoom
import com.example.data.formatCoinsCompact
import com.example.ui.components.FramedAvatar
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldContainer
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CoralDangerContainer
import com.example.ui.theme.ElectricLavender
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.EmeraldLiveContainer
import com.example.ui.theme.LoungeBorder
import com.example.ui.theme.LoungeCardElevated
import com.example.ui.theme.LoungeCardSurface
import com.example.ui.theme.ObsidianNight

@Composable
fun MicSettingDialog(
    room: VoiceRoom,
    initialFocusTheme: Boolean = false,
    micThemeBitmap: ImageBitmap?,
    myCoins: Long,
    isHostOrAdmin: Boolean,
    onSelectMicCount: (Int) -> Unit,
    onSelectTheme: (MicThemeOption) -> Unit,
    onPickGalleryTheme: () -> Unit,
    onDismiss: () -> Unit
) {
    val activeCount = room.effectiveMicCount()
    val activeTheme = room.micThemeEnum()

    Dialog(onDismissRequest = onDismiss) {
        ModalContainer(
            title = if (initialFocusTheme) "Mic Theme" else "Mic Setting",
            onDismiss = onDismiss
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
                    .testTag("mic_setting_dialog"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!initialFocusTheme) {
                    Text(
                        text = "Mic Number (Stage Capacity) • Bal: ${formatCoinsCompact(myCoins)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = AmberGold
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PartyCatalog.micTierPrices.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { (count, price) ->
                                    val selected = activeCount == count
                                    val priceLabel = if (price == 0L) "Free (Default)" else "${formatCoinsCompact(price)} coins"
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) AmberGoldContainer else ObsidianNight.copy(alpha = 0.65f),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(
                                                if (selected) 2.dp else 1.dp,
                                                if (selected) AmberGold else LoungeBorder,
                                                RoundedCornerShape(14.dp)
                                            )
                                            .clickable(enabled = isHostOrAdmin && !selected) {
                                                onSelectMicCount(count)
                                            }
                                            .testTag("mic_count_option_$count")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = "$count Mics",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (selected) AmberGold else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = if (selected) "Active ✓" else priceLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) EmeraldLive else AmberGold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = LoungeBorder)
                }

                Text(
                    text = "Mic Theme & Frame Style",
                    style = MaterialTheme.typography.titleSmall,
                    color = ElectricLavender
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianNight.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ElectricLavender.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (micThemeBitmap != null) {
                                Image(
                                    bitmap = micThemeBitmap,
                                    contentDescription = "Gallery theme",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.PhotoLibrary,
                                    contentDescription = null,
                                    tint = ElectricLavender,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Phone Gallery Theme",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Pick background photo for room stage",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(
                            onClick = onPickGalleryTheme,
                            enabled = isHostOrAdmin,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricLavender,
                                contentColor = ObsidianNight
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("pick_gallery_theme_button")
                        ) {
                            Text("Gallery", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                MicThemeOption.entries.filter { it != MicThemeOption.GALLERY }.forEach { option ->
                    val selected = activeTheme == option
                    val swatch = when (option) {
                        MicThemeOption.DEFAULT -> AmberGold
                        MicThemeOption.THEME_TWO -> ElectricLavender
                        MicThemeOption.EMERALD_STAGE -> EmeraldLive
                        MicThemeOption.ROSE_AURORA -> CoralDanger
                        MicThemeOption.GALLERY -> ElectricLavender
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) swatch.copy(alpha = 0.16f) else ObsidianNight.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                if (selected) 2.dp else 1.dp,
                                if (selected) swatch else LoungeBorder,
                                RoundedCornerShape(14.dp)
                            )
                            .clickable(enabled = isHostOrAdmin) { onSelectTheme(option) }
                            .testTag("mic_theme_${option.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = option.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(Icons.Default.Check, contentDescription = "Active", tint = swatch)
                            }
                        }
                    }
                }

                if (!isHostOrAdmin) {
                    Text(
                        text = "Only Host or Admin can change Mic Number & Theme.",
                        style = MaterialTheme.typography.labelSmall,
                        color = CoralDanger
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoomSettingDialog(
    room: VoiceRoom,
    roomMembers: List<RoomMember>,
    directoryUsers: List<DirectoryUser>,
    isHostOrAdmin: Boolean,
    onSaveSettings: (
        title: String,
        announcement: String,
        memberFee: Long,
        blacklistedUids: List<String>,
        guestsAllowed: Boolean,
        micPermission: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var titleInput by rememberSaveable(room.id) { mutableStateOf(room.title) }
    var announcementInput by rememberSaveable(room.id) {
        mutableStateOf(room.effectiveAnnouncement())
    }
    var memberFeeInput by rememberSaveable(room.id) {
        mutableStateOf(room.memberFee.toString())
    }
    var blacklistState by remember(room.id) { mutableStateOf(room.blacklistedUids.distinct()) }
    var guestsAllowed by rememberSaveable(room.id) { mutableStateOf(room.guestsAllowed) }
    var micPermission by rememberSaveable(room.id) {
        mutableStateOf(if (room.micPermission == "host_only") "host_only" else "all")
    }
    var blockUidInput by rememberSaveable { mutableStateOf("") }

    val candidateUsers = remember(roomMembers, directoryUsers, room.ownerId) {
        val map = linkedMapOf<String, String>()
        roomMembers.forEach { if (it.userId != room.ownerId) map[it.userId] = it.displayName }
        directoryUsers.forEach { if (it.userId != room.ownerId && it.userId !in map) map[it.userId] = it.displayName }
        map
    }

    Dialog(onDismissRequest = onDismiss) {
        ModalContainer(
            title = "Room Setting",
            onDismiss = onDismiss
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 540.dp)
                    .verticalScroll(rememberScrollState())
                    .testTag("room_setting_dialog"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { if (it.length <= 60) titleInput = it },
                    label = { Text("Room Name") },
                    singleLine = true,
                    enabled = isHostOrAdmin,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("room_setting_name_input")
                )

                OutlinedTextField(
                    value = announcementInput,
                    onValueChange = { if (it.length <= 240) announcementInput = it },
                    label = { Text("Announcement") },
                    minLines = 2,
                    maxLines = 4,
                    enabled = isHostOrAdmin,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("room_setting_announcement_input")
                )

                OutlinedTextField(
                    value = memberFeeInput,
                    onValueChange = { raw -> memberFeeInput = raw.filter { it.isDigit() }.take(6) },
                    label = { Text("Member Fee (coins)") },
                    singleLine = true,
                    enabled = isHostOrAdmin,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("room_setting_fee_input")
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianNight.copy(alpha = 0.6f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, LoungeBorder, RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Guests Setting", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = if (guestsAllowed) "Guests can join & take open mics" else "Guest mics restricted",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = guestsAllowed,
                            onCheckedChange = { if (isHostOrAdmin) guestsAllowed = it },
                            enabled = isHostOrAdmin,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianNight,
                                checkedTrackColor = EmeraldLive
                            ),
                            modifier = Modifier.testTag("room_setting_guests_switch")
                        )
                    }
                }

                Text("Mic Permission", style = MaterialTheme.typography.labelLarge, color = AmberGold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("all" to "All", "host_only" to "Host Only").forEach { (permKey, label) ->
                        val active = micPermission == permKey
                        Surface(
                            shape = CircleShape,
                            color = if (active) AmberGoldContainer else ObsidianNight.copy(alpha = 0.6f),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .border(1.dp, if (active) AmberGold else LoungeBorder, CircleShape)
                                .clickable(enabled = isHostOrAdmin) { micPermission = permKey }
                                .testTag("room_setting_mic_perm_$permKey")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 10.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) AmberGold else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Room Blacklist (${blacklistState.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = CoralDanger
                )
                if (blacklistState.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        blacklistState.forEach { uid ->
                            val label = candidateUsers[uid] ?: uid.take(10)
                            Surface(
                                shape = CircleShape,
                                color = CoralDangerContainer,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .border(1.dp, CoralDanger, CircleShape)
                                    .clickable(enabled = isHostOrAdmin) { blacklistState = blacklistState - uid }
                            ) {
                                Text(
                                    text = "$label ✕",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CoralDanger,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
                if (isHostOrAdmin && candidateUsers.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        candidateUsers.entries.take(8).forEach { (uid, name) ->
                            if (uid !in blacklistState) {
                                Surface(
                                    shape = CircleShape,
                                    color = ObsidianNight.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .border(1.dp, LoungeBorder, CircleShape)
                                        .clickable { blacklistState = (blacklistState + uid).distinct() }
                                ) {
                                    Text(
                                        text = "+ Block $name",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                if (isHostOrAdmin) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = blockUidInput,
                            onValueChange = { blockUidInput = it.take(40) },
                            placeholder = { Text("Add User ID or Public ID") },
                            singleLine = true,
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                val raw = blockUidInput.trim()
                                if (raw.isNotEmpty()) {
                                    val resolvedUid = directoryUsers.firstOrNull {
                                        it.publicId.equals(raw, ignoreCase = true) || it.userId == raw
                                    }?.userId ?: raw
                                    if (resolvedUid != room.ownerId) {
                                        blacklistState = (blacklistState + resolvedUid).distinct()
                                    }
                                    blockUidInput = ""
                                }
                            },
                            shape = CircleShape
                        ) {
                            Icon(Icons.Default.Block, contentDescription = "Block", tint = CoralDanger, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                if (isHostOrAdmin) {
                    Button(
                        onClick = {
                            val parsedFee = memberFeeInput.toLongOrNull()?.coerceIn(0L, 100_000L) ?: 20L
                            onDismiss()
                            onSaveSettings(
                                titleInput.trim().ifBlank { room.title },
                                announcementInput.trim().ifBlank { "Welcome everyone! Let's chat and have fun!" },
                                parsedFee,
                                blacklistState,
                                guestsAllowed,
                                micPermission
                            )
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberGold,
                            contentColor = ObsidianNight
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("room_setting_save_button")
                    ) {
                        Text("Save", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
fun YouTubeToolDialog(
    currentUrl: String,
    isHostOrAdmin: Boolean,
    onUpdateUrl: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var urlInput by rememberSaveable(currentUrl) {
        mutableStateOf(currentUrl.ifBlank { "https://www.youtube.com/watch?v=jfKfPfyJRdk" })
    }
    val embedUrl = remember(urlInput) { toYouTubeEmbedUrl(urlInput) }

    Dialog(onDismissRequest = onDismiss) {
        ModalContainer(
            title = "YouTube Watch Party",
            onDismiss = onDismiss
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { if (it.length <= 240) urlInput = it },
                    label = { Text("YouTube Video URL") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (embedUrl != null) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.mediaPlaybackRequiresUserGesture = false
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                webChromeClient = WebChromeClient()
                                webViewClient = WebViewClient()
                                loadUrl(embedUrl)
                            }
                        },
                        update = { view ->
                            if (view.url != embedUrl) view.loadUrl(embedUrl)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, LoungeBorder, RoundedCornerShape(14.dp))
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isHostOrAdmin) {
                        Button(
                            onClick = { onUpdateUrl(urlInput) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AmberGold,
                                contentColor = ObsidianNight
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Sync to Room")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(urlInput.trim())))
                            }
                        },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Open App")
                    }
                }
            }
        }
    }
}

private fun toYouTubeEmbedUrl(raw: String): String? {
    val clean = raw.trim()
    val videoId = when {
        clean.contains("youtu.be/") -> clean.substringAfter("youtu.be/").substringBefore("?").substringBefore("&")
        clean.contains("v=") -> clean.substringAfter("v=").substringBefore("&")
        clean.contains("/embed/") -> clean.substringAfter("/embed/").substringBefore("?")
        clean.matches(Regex("^[a-zA-Z0-9_-]{11}$")) -> clean
        else -> ""
    }
    return if (videoId.isNotBlank()) "https://www.youtube.com/embed/$videoId" else null
}

@Composable
fun LuckyBagDialog(
    room: VoiceRoom,
    currentUserId: String,
    myCoins: Long,
    onDropLuckyBag: (Long, Int) -> Unit,
    onClaimLuckyBag: () -> Unit,
    onDismiss: () -> Unit
) {
    val alreadyClaimed = currentUserId in room.luckyBagClaimers
    Dialog(onDismissRequest = onDismiss) {
        ModalContainer(
            title = "\uD83C\uDF81 Lucky Bag",
            onDismiss = onDismiss
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (room.luckyBagRemaining > 0) AmberGoldContainer else ObsidianNight.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, if (room.luckyBagRemaining > 0) AmberGold else LoungeBorder, RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (room.luckyBagRemaining > 0) {
                            Text(
                                text = "Active Lucky Bag: ${formatCoinsCompact(room.luckyBagCoins)} coins left",
                                style = MaterialTheme.typography.titleSmall,
                                color = AmberGold
                            )
                            Text(
                                text = "${room.luckyBagRemaining} bags remaining",
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldLive
                            )
                            Button(
                                onClick = {
                                    onClaimLuckyBag()
                                    onDismiss()
                                },
                                enabled = !alreadyClaimed,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AmberGold,
                                    contentColor = ObsidianNight
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (alreadyClaimed) "Already Grabbed ✓" else "Grab Lucky Bag!")
                            }
                        } else {
                            Text(
                                text = "No active Lucky Bag right now. Drop one for the room!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Text(
                    text = "Drop a Lucky Bag (Your Coins: ${formatCoinsCompact(myCoins)})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                val presets = listOf(
                    Triple(200L, 5, "200c • 5 Bags"),
                    Triple(500L, 10, "500c • 10 Bags"),
                    Triple(2000L, 10, "2K • 10 Bags")
                )
                presets.forEach { (coinsCost, bagCount, label) ->
                    Button(
                        onClick = {
                            onDropLuckyBag(coinsCost, bagCount)
                            onDismiss()
                        },
                        enabled = myCoins >= coinsCost,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LoungeCardElevated,
                            contentColor = AmberGold
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CardGiftcard, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(label)
                    }
                }
            }
        }
    }
}

@Composable
fun PkBattleDialog(
    room: VoiceRoom,
    myCoins: Long,
    isHostOrAdmin: Boolean,
    onStartOrEndPk: (Boolean) -> Unit,
    onCheerTeam: (Boolean, Long) -> Unit,
    onDismiss: () -> Unit
) {
    val total = (room.pkScoreA + room.pkScoreB).coerceAtLeast(1L)
    val ratioA = if (room.pkScoreA + room.pkScoreB == 0L) 0.5f else (room.pkScoreA.toFloat() / total.toFloat())

    Dialog(onDismissRequest = onDismiss) {
        ModalContainer(
            title = "⚔\uFE0F Room PK Battle",
            onDismiss = onDismiss
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianNight.copy(alpha = 0.72f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, LoungeBorder, RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Team Red: ${room.pkScoreA}", color = CoralDanger, style = MaterialTheme.typography.titleSmall)
                            Text("Team Blue: ${room.pkScoreB}", color = ElectricLavender, style = MaterialTheme.typography.titleSmall)
                        }
                        LinearProgressIndicator(
                            progress = { ratioA.coerceIn(0.05f, 0.95f) },
                            color = CoralDanger,
                            trackColor = ElectricLavender,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(CircleShape)
                        )
                        Text(
                            text = if (room.pkActive) "LIVE PK IN PROGRESS" else "PK Idle • Tap Start to begin",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (room.pkActive) EmeraldLive else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (room.pkActive) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onCheerTeam(true, 50L) },
                            enabled = myCoins >= 50L,
                            colors = ButtonDefaults.buttonColors(containerColor = CoralDanger),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("+50 Red")
                        }
                        Button(
                            onClick = { onCheerTeam(false, 50L) },
                            enabled = myCoins >= 50L,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricLavender, contentColor = ObsidianNight),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("+50 Blue")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onCheerTeam(true, 200L) },
                            enabled = myCoins >= 200L,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("+200 Red", color = CoralDanger)
                        }
                        OutlinedButton(
                            onClick = { onCheerTeam(false, 200L) },
                            enabled = myCoins >= 200L,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("+200 Blue", color = ElectricLavender)
                        }
                    }
                }

                if (isHostOrAdmin) {
                    Button(
                        onClick = { onStartOrEndPk(!room.pkActive) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberGold,
                            contentColor = ObsidianNight
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (room.pkActive) "End PK & Announce Winner" else "Start Live PK Battle")
                    }
                }
            }
        }
    }
}

@Composable
fun MusicToolDialog(
    musicState: MusicPlayerState,
    onSelectTrack: (Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPreviousTrack: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        ModalContainer(
            title = "\uD83C\uDFB5 Room Music Player",
            onDismiss = onDismiss
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianNight.copy(alpha = 0.72f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, EmeraldLive.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = musicState.currentTrack.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = AmberGold
                        )
                        Text(
                            text = "${musicState.currentTrack.artist} • ${if (musicState.isPlaying) "Playing Live" else "Paused"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldLive
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onPreviousTrack) {
                                Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = AmberGold)
                            }
                            Button(
                                onClick = onTogglePlayPause,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldLive,
                                    contentColor = ObsidianNight
                                )
                            ) {
                                Icon(
                                    imageVector = if (musicState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (musicState.isPlaying) "Pause" else "Play"
                                )
                            }
                            IconButton(onClick = onNextTrack) {
                                Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = AmberGold)
                            }
                        }
                        Text("Volume ${(musicState.volume * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = musicState.volume,
                            onValueChange = onVolumeChange,
                            colors = SliderDefaults.colors(thumbColor = AmberGold, activeTrackColor = AmberGold)
                        )
                    }
                }

                PartyCatalog.musicTracks.forEachIndexed { idx, track ->
                    val active = idx == musicState.trackIndex
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) AmberGoldContainer else ObsidianNight.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, if (active) AmberGold else LoungeBorder, RoundedCornerShape(12.dp))
                            .clickable { onSelectTrack(idx) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, tint = if (active) AmberGold else ElectricLavender)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.title, style = MaterialTheme.typography.labelLarge)
                                Text(track.artist, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RoomStoreDialog(
    profile: UserProfile,
    onBuyAndEquipEntry: (EntryEffect, Long) -> Unit,
    onEquipEntry: (EntryEffect) -> Unit,
    onEquipFrame: (AvatarFrame) -> Unit,
    onDismiss: () -> Unit
) {
    val storeEntries = listOf(
        EntryEffect.GOLDEN_CARPET to 200L,
        EntryEffect.ROYAL_LION_ENTRY to 500L,
        EntryEffect.DRAGON_ARRIVAL to 1200L,
        EntryEffect.SUPERCAR_ENTRY to 2500L
    )

    Dialog(onDismissRequest = onDismiss) {
        ModalContainer(
            title = "\uD83D\uDED2 Room Store (${formatCoinsCompact(profile.coins)}c)",
            onDismiss = onDismiss
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Premium Room Entries", style = MaterialTheme.typography.titleSmall, color = AmberGold)
                storeEntries.forEach { (entry, price) ->
                    val unlocked = entry.id in profile.unlockedEntries
                    val equipped = profile.activeEntryEnum() == entry
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianNight.copy(alpha = 0.65f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (equipped) AmberGold else LoungeBorder, RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${entry.badgeEmoji} ${entry.label}", style = MaterialTheme.typography.labelLarge)
                            Button(
                                onClick = {
                                    if (unlocked) onEquipEntry(entry) else onBuyAndEquipEntry(entry, price)
                                },
                                enabled = unlocked || profile.coins >= price,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (equipped) EmeraldLive else AmberGold,
                                    contentColor = ObsidianNight
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    when {
                                        equipped -> "Equipped"
                                        unlocked -> "Equip"
                                        else -> "${price}c"
                                    }
                                )
                            }
                        }
                    }
                }
                Text(
                    text = "Special Frames (Host, 130209, Gorilla, Rose Wing, Sawan) are exclusive Owner gifts in your Backpack.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricLavender
                )
                if (profile.unlockedFrames.isNotEmpty()) {
                    Button(
                        onClick = { onEquipFrame(AvatarFrame.fromRaw(profile.unlockedFrames.first())) },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Equip My Latest Unlocked Frame")
                    }
                }
            }
        }
    }
}

@Composable
fun RoomEffectsDialog(
    room: VoiceRoom,
    isHostOrAdmin: Boolean,
    onUpdateEffectToggles: (
        giftBanner: Boolean,
        luckyGiftBanner: Boolean,
        gameWinBanner: Boolean,
        giftAnimation: Boolean,
        frameAnimation: Boolean,
        entryAnimation: Boolean
    ) -> Unit,
    onTriggerEffect: (RoomEffectType) -> Unit,
    onDismiss: () -> Unit
) {
    var giftBanner by remember(room.id, room.giftBannerEnabled) { mutableStateOf(room.giftBannerEnabled) }
    var luckyGiftBanner by remember(room.id, room.luckyGiftBannerEnabled) { mutableStateOf(room.luckyGiftBannerEnabled) }
    var gameWinBanner by remember(room.id, room.gameWinBannerEnabled) { mutableStateOf(room.gameWinBannerEnabled) }
    var giftAnimation by remember(room.id, room.giftAnimationEnabled) { mutableStateOf(room.giftAnimationEnabled) }
    var frameAnimation by remember(room.id, room.frameAnimationEnabled) { mutableStateOf(room.frameAnimationEnabled) }
    var entryAnimation by remember(room.id, room.entryAnimationEnabled) { mutableStateOf(room.entryAnimationEnabled) }

    fun pushUpdate() {
        onUpdateEffectToggles(
            giftBanner,
            luckyGiftBanner,
            gameWinBanner,
            giftAnimation,
            frameAnimation,
            entryAnimation
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        ModalContainer(
            title = "✨ Room Effects Settings",
            onDismiss = onDismiss
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isHostOrAdmin) {
                    Text(
                        text = "Only Room Host or Admin can change room effect toggles.",
                        style = MaterialTheme.typography.labelSmall,
                        color = CoralDanger
                    )
                }
                RoomEffectSwitchRow(
                    title = "1. Gift Banner",
                    subtitle = "Top room gift banner notification",
                    checked = giftBanner,
                    enabled = isHostOrAdmin,
                    tag = "effect_toggle_gift_banner",
                    onCheckedChange = {
                        giftBanner = it
                        pushUpdate()
                    }
                )
                RoomEffectSwitchRow(
                    title = "2. Lucky Gift Banner",
                    subtitle = "Lucky Bag drop & grab banners",
                    checked = luckyGiftBanner,
                    enabled = isHostOrAdmin,
                    tag = "effect_toggle_lucky_banner",
                    onCheckedChange = {
                        luckyGiftBanner = it
                        pushUpdate()
                    }
                )
                RoomEffectSwitchRow(
                    title = "3. Game Win Banner",
                    subtitle = "Greedy Cat, Dice & Wheel win banners",
                    checked = gameWinBanner,
                    enabled = isHostOrAdmin,
                    tag = "effect_toggle_game_win_banner",
                    onCheckedChange = {
                        gameWinBanner = it
                        pushUpdate()
                    }
                )
                RoomEffectSwitchRow(
                    title = "4. Gift Animation",
                    subtitle = "Center room gift burst animation",
                    checked = giftAnimation,
                    enabled = isHostOrAdmin,
                    tag = "effect_toggle_gift_anim",
                    onCheckedChange = {
                        giftAnimation = it
                        pushUpdate()
                    }
                )
                RoomEffectSwitchRow(
                    title = "5. Frame Animation",
                    subtitle = "Animated wings & motion on avatar frames",
                    checked = frameAnimation,
                    enabled = isHostOrAdmin,
                    tag = "effect_toggle_frame_anim",
                    onCheckedChange = {
                        frameAnimation = it
                        pushUpdate()
                    }
                )
                RoomEffectSwitchRow(
                    title = "6. Entry Animation",
                    subtitle = "Centered room entry effect + arrival sound",
                    checked = entryAnimation,
                    enabled = isHostOrAdmin,
                    tag = "effect_toggle_entry_anim",
                    onCheckedChange = {
                        entryAnimation = it
                        pushUpdate()
                    }
                )

                HorizontalDivider(color = LoungeBorder, modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "Stage Spark Bursts",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmberGold
                )
                RoomEffectType.entries.forEach { effect ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianNight.copy(alpha = 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, AmberGold.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .clickable {
                                onDismiss()
                                onTriggerEffect(effect)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(effect.emoji, fontSize = 20.sp)
                            Text(effect.label, style = MaterialTheme.typography.titleSmall, color = AmberGold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomEffectSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianNight.copy(alpha = 0.72f),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (checked) AmberGold.copy(alpha = 0.55f) else LoungeBorder,
                RoundedCornerShape(14.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (checked) AmberGold else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ObsidianNight,
                    checkedTrackColor = AmberGold
                ),
                modifier = Modifier.testTag(tag)
            )
        }
    }
}

@Composable
fun ProfileActionDialog(
    popup: ProfileSheetPopup,
    profile: UserProfile,
    avatarBitmap: ImageBitmap?,
    weeklyTurnoverCoins: Long,
    onSaveProfile: (String, Boolean) -> Unit,
    onPickPhoto: () -> Unit,
    onClaimRoomReward: () -> Unit,
    onClaimWeeklyTurnover: (Long) -> Unit,
    onEquipFrame: (AvatarFrame) -> Unit,
    onEquipCustomFrame: (String) -> Unit = {},
    onEquipEntry: (EntryEffect) -> Unit,
    onDismiss: () -> Unit
) {
    var nameInput by rememberSaveable(profile.displayName) { mutableStateOf(profile.displayName) }
    var vipInput by rememberSaveable(profile.vipEnabled) { mutableStateOf(profile.vipEnabled) }

    val title = when (popup) {
        ProfileSheetPopup.EDIT -> "Edit Profile"
        ProfileSheetPopup.LEVEL -> "My Level"
        ProfileSheetPopup.ROOM_REWARD -> "Room Reward"
        ProfileSheetPopup.WEEKLY_TURNOVER -> "Weekly Gaming Turnover Reward"
        ProfileSheetPopup.MY_REWARDS -> "My Rewards & Backpack"
    }

    Dialog(onDismissRequest = onDismiss) {
        ModalContainer(title = title, onDismiss = onDismiss) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (popup) {
                    ProfileSheetPopup.EDIT -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            FramedAvatar(
                                displayName = profile.displayName,
                                frame = profile.activeFrameEnum(),
                                customFrameId = profile.activeCustomFrameId,
                                avatarBitmap = avatarBitmap,
                                size = 56.dp
                            )
                            OutlinedButton(onClick = onPickPhoto, shape = CircleShape) {
                                Text("Change Photo")
                            }
                        }
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { if (it.length <= 30) nameInput = it },
                            label = { Text("Display Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("VIP Badge", style = MaterialTheme.typography.titleSmall)
                            Switch(checked = vipInput, onCheckedChange = { vipInput = it })
                        }
                        Button(
                            onClick = {
                                onSaveProfile(nameInput, vipInput)
                                onDismiss()
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = ObsidianNight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save")
                        }
                    }

                    ProfileSheetPopup.LEVEL -> {
                        val lv = profile.computedLevel()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = AmberGold)
                            Text("Level $lv", style = MaterialTheme.typography.headlineSmall, color = AmberGold)
                        }
                        LinearProgressIndicator(
                            progress = { ((lv % 10).coerceAtLeast(1)) / 10f },
                            color = AmberGold,
                            trackColor = LoungeCardElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                        )
                        Text(
                            text = "Coins: ${formatCoinsCompact(profile.coins)} • Frames: ${profile.unlockedFrames.size} • Entries: ${profile.unlockedEntries.size}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    ProfileSheetPopup.ROOM_REWARD -> {
                        Text(
                            text = "Collect your active Room Host & Listener bonus (+500 coins)!",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Button(
                            onClick = {
                                onClaimRoomReward()
                                onDismiss()
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive, contentColor = ObsidianNight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Claim +500 Coins")
                        }
                    }

                    ProfileSheetPopup.WEEKLY_TURNOVER -> {
                        val bonus = (weeklyTurnoverCoins / 10L).coerceAtLeast(250L)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = AmberGold)
                            Text(
                                text = "Weekly Gaming Turnover: ${formatCoinsCompact(weeklyTurnoverCoins)} coins",
                                style = MaterialTheme.typography.titleSmall,
                                color = AmberGold
                            )
                        }
                        Text(
                            text = "10% Turnover Cashback Bonus: +${formatCoinsCompact(bonus)} coins",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldLive
                        )
                        Button(
                            onClick = {
                                onClaimWeeklyTurnover(weeklyTurnoverCoins)
                                onDismiss()
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = ObsidianNight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Claim +${formatCoinsCompact(bonus)} Coins")
                        }
                    }

                    ProfileSheetPopup.MY_REWARDS -> {
                        Text(
                            "Unlocked Frames (${profile.unlockedFrames.size + profile.unlockedCustomFrames.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = AmberGold
                        )
                        if (profile.unlockedFrames.isEmpty() && profile.unlockedCustomFrames.isEmpty()) {
                            Text("No unlocked frames yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            profile.unlockedFrames.forEach { fid ->
                                val frame = AvatarFrame.fromRaw(fid)
                                val active = profile.activeCustomFrameId.isBlank() && profile.activeFrameEnum() == frame
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = ObsidianNight.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(1.dp, if (active) AmberGold else LoungeBorder, RoundedCornerShape(12.dp))
                                        .clickable { onEquipFrame(frame) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${frame.badgeEmoji} ${frame.label}")
                                        Text(if (active) "Equipped ✓" else "Equip", color = AmberGold, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                            profile.unlockedCustomFrames.forEach { customId ->
                                val active = profile.activeCustomFrameId == customId
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = ObsidianNight.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(1.dp, if (active) AmberGold else LoungeBorder, RoundedCornerShape(12.dp))
                                        .clickable { onEquipCustomFrame(if (active) "" else customId) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            FramedAvatar(
                                                displayName = profile.displayName,
                                                frame = AvatarFrame.NONE,
                                                customFrameId = customId,
                                                avatarBitmap = avatarBitmap,
                                                size = 32.dp
                                            )
                                            Text("FRAME", style = MaterialTheme.typography.labelLarge, color = AmberGold)
                                        }
                                        Text(if (active) "Equipped ✓" else "Equip", color = AmberGold, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }

                        Text("Unlocked Entries (${profile.unlockedEntries.size})", style = MaterialTheme.typography.titleSmall, color = ElectricLavender)
                        profile.unlockedEntries.forEach { eid ->
                            val entry = EntryEffect.fromRawOrDefault(eid, profile.userId)
                            val active = profile.activeEntryEnum() == entry
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ObsidianNight.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, if (active) ElectricLavender else LoungeBorder, RoundedCornerShape(12.dp))
                                    .clickable { onEquipEntry(entry) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${entry.badgeEmoji} ${entry.label}")
                                    Text(if (active) "Active ✓" else "Use", color = ElectricLavender, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
