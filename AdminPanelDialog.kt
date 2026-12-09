package com.example.ui.modals

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AppShareConfig
import com.example.data.AvatarFrame
import com.example.data.CustomEntryAsset
import com.example.data.CustomFrameAsset
import com.example.data.CustomGiftAsset
import com.example.data.EntryEffect
import com.example.data.OWNER_PUBLIC_ID
import com.example.data.PreparedCustomMedia
import com.example.data.UiState
import com.example.data.UniqueIdRecord
import com.example.data.UniqueIdType
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.data.VoiceRoom
import com.example.ui.components.FramedAvatar
import com.example.ui.screens.PublicIdPill
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldContainer
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CoralDangerContainer
import com.example.ui.theme.ElectricLavender
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.LoungeBorder
import com.example.ui.theme.LoungeCardElevated
import com.example.ui.theme.LoungeCardSurface
import com.example.ui.theme.ObsidianNight

@Composable
fun AdminPanelDialog(
    adminUserId: String,
    isOwnerCaller: Boolean,
    canAssignAdminRoles: Boolean,
    usersState: UiState<List<UserProfile>>,
    roomsState: UiState<List<VoiceRoom>>,
    appShareConfig: AppShareConfig,
    customFrames: List<CustomFrameAsset> = emptyList(),
    customGifts: List<CustomGiftAsset> = emptyList(),
    customEntries: List<CustomEntryAsset> = emptyList(),
    uniqueIds: List<UniqueIdRecord> = emptyList(),
    onAddCoins: (targetUserId: String, targetName: String, deltaCoins: Long) -> Unit,
    onAssignRole: (targetUserId: String, targetName: String, role: UserRole) -> Unit,
    onProvideFrame: (targetUserId: String, targetName: String, frame: AvatarFrame?, grantAll: Boolean) -> Unit,
    onOwnerGiveFrameToAll: (frame: AvatarFrame) -> Unit = {},
    onProvideEntry: (targetUserId: String, targetName: String, entry: EntryEffect?, grantAll: Boolean) -> Unit,
    onSetBanned: (targetUserId: String, targetName: String, banned: Boolean) -> Unit,
    onDeleteRoom: (roomId: String, roomTitle: String) -> Unit,
    onSaveAppShareConfig: (apkDownloadUrl: String, releaseNote: String) -> Unit,
    onSaveCustomFrame: suspend (media: PreparedCustomMedia, replaceFrameId: String?, onProgress: (Float) -> Unit) -> Result<String> = { _, _, _ -> Result.failure(IllegalStateException("Not wired")) },
    onDeleteCustomFrame: suspend (String) -> Result<Unit> = { Result.success(Unit) },
    onProvideCustomFrameToUser: suspend (String, String) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onProvideCustomFrameToAll: suspend (String) -> Result<Int> = { Result.success(0) },
    onSaveCustomGift: suspend (String, Long, String, Boolean, PreparedCustomMedia?, CustomGiftAsset?, (Float) -> Unit) -> Result<String> = { _, _, _, _, _, _, _ -> Result.failure(IllegalStateException("Not wired")) },
    onToggleCustomGiftEnabled: suspend (CustomGiftAsset, Boolean) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onDeleteCustomGift: suspend (String) -> Result<Unit> = { Result.success(Unit) },
    onSaveCustomEntry: suspend (String, Boolean, PreparedCustomMedia?, CustomEntryAsset?, (Float) -> Unit) -> Result<String> = { _, _, _, _, _ -> Result.failure(IllegalStateException("Not wired")) },
    onToggleCustomEntryEnabled: suspend (CustomEntryAsset, Boolean) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onDeleteCustomEntry: suspend (String) -> Result<Unit> = { Result.success(Unit) },
    onAssignCustomEntryToUser: suspend (String, String) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onAssignUniqueId: suspend (String, String, UniqueIdType) -> Result<String> = { _, _, _ -> Result.failure(IllegalStateException("Not wired")) },
    onRemoveUniqueId: suspend (UniqueIdRecord) -> Result<Unit> = { Result.success(Unit) },
    onNotify: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = LoungeCardSurface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .border(1.5.dp, AmberGold.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                .testTag("admin_panel_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AdminPanelSettings,
                            contentDescription = "Admin Center",
                            tint = AmberGold,
                            modifier = Modifier.size(24.dp)
                        )
                        Column {
                            Text(
                                text = "Admin Center",
                                style = MaterialTheme.typography.titleLarge,
                                color = AmberGold
                            )
                            Text(
                                text = "ID Search • Ban • Roles • Wings Frames • Room Entries • Coins",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Admin Center",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                val userCount = (usersState as? UiState.Success)?.data?.size ?: 0
                val roomCount = (roomsState as? UiState.Success)?.data?.size ?: 0
                if (isOwnerCaller) {
                    ScrollableTabRow(
                        selectedTabIndex = selectedTab.coerceIn(0, 6),
                        containerColor = ObsidianNight.copy(alpha = 0.5f),
                        contentColor = AmberGold,
                        edgePadding = 6.dp
                    ) {
                        Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Users ($userCount)") })
                        Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Rooms ($roomCount)") })
                        Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("APK Link") })
                        Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("UPLOAD FRAME") }, modifier = Modifier.testTag("admin_tab_upload_frame"))
                        Tab(selected = selectedTab == 4, onClick = { selectedTab = 4 }, text = { Text("UPLOAD GIFT") }, modifier = Modifier.testTag("admin_tab_upload_gift"))
                        Tab(selected = selectedTab == 5, onClick = { selectedTab = 5 }, text = { Text("UPLOAD ENTRY") }, modifier = Modifier.testTag("admin_tab_upload_entry"))
                        Tab(selected = selectedTab == 6, onClick = { selectedTab = 6 }, text = { Text("UNIQUE ID MANAGER") }, modifier = Modifier.testTag("admin_tab_unique_id"))
                    }
                } else {
                    if (selectedTab > 2) selectedTab = 0
                    TabRow(
                        selectedTabIndex = selectedTab.coerceIn(0, 2),
                        containerColor = ObsidianNight.copy(alpha = 0.5f),
                        contentColor = AmberGold
                    ) {
                        Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Users ($userCount)") })
                        Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Rooms ($roomCount)") })
                        Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("APK Link") })
                    }
                }

                if (selectedTab == 0) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Enter ID Number (e.g. 104829, OWNER) or name...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = AmberGold
                            )
                        },
                        singleLine = true,
                        shape = CircleShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AmberGold,
                            unfocusedBorderColor = LoungeBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_user_search_input")
                    )

                    if (isOwnerCaller) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "\uD83C\uDF81 Owner Quick Gift -> Sabko (All Users)",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberGold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AvatarFrame.unlockableFrames().filter { it.ownerOnly }.forEach { frame ->
                                    OutlinedButton(
                                        onClick = { onOwnerGiveFrameToAll(frame) },
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("owner_all_frame_${frame.id}")
                                    ) {
                                        Text(
                                            text = "${frame.badgeEmoji} ${frame.label} -> Sabko",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AmberGold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    when (usersState) {
                        is UiState.Loading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = AmberGold)
                            }
                        }
                        is UiState.Error -> {
                            Text(
                                text = usersState.message,
                                color = CoralDanger,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        is UiState.Success -> {
                            val filteredUsers = remember(usersState.data, searchQuery) {
                                val q = searchQuery.trim().lowercase()
                                if (q.isEmpty()) usersState.data
                                else usersState.data.filter {
                                    it.effectivePublicId().lowercase().contains(q) ||
                                        it.displayName.lowercase().contains(q) ||
                                        it.email.lowercase().contains(q) ||
                                        it.userId.lowercase().contains(q) ||
                                        it.roleEnum().label.lowercase().contains(q)
                                }
                            }

                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 240.dp, max = 490.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (filteredUsers.isEmpty()) {
                                    item {
                                        Text(
                                            text = "No matching user found for \"$searchQuery\".",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                } else {
                                    items(filteredUsers, key = { it.userId }) { target ->
                                        AdminUserCard(
                                            isSelf = target.userId == adminUserId,
                                            isOwnerCaller = isOwnerCaller,
                                            canAssignAdminRoles = canAssignAdminRoles,
                                            user = target,
                                            onAddCoins = { delta ->
                                                onAddCoins(target.userId, target.displayName, delta)
                                            },
                                            onAssignRole = { role ->
                                                onAssignRole(target.userId, target.displayName, role)
                                            },
                                            onProvideFrame = { frame, grantAll ->
                                                onProvideFrame(target.userId, target.displayName, frame, grantAll)
                                            },
                                            onProvideEntry = { entry, grantAll ->
                                                onProvideEntry(target.userId, target.displayName, entry, grantAll)
                                            },
                                            onSetBanned = { banned ->
                                                onSetBanned(target.userId, target.displayName, banned)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (selectedTab == 1) {
                    when (roomsState) {
                        is UiState.Loading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = AmberGold)
                            }
                        }
                        is UiState.Error -> {
                            Text(
                                text = roomsState.message,
                                color = CoralDanger,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        is UiState.Success -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 220.dp, max = 460.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (roomsState.data.isEmpty()) {
                                    item {
                                        Text(
                                            text = "No active voice rooms.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                } else {
                                    items(roomsState.data, key = { it.id }) { room ->
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = LoungeCardElevated,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .border(1.dp, LoungeBorder, RoundedCornerShape(16.dp))
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(end = 8.dp)
                                                ) {
                                                    Text(
                                                        text = room.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "Host: ${room.hostName} • ${room.onlineCount} online",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                OutlinedButton(
                                                    onClick = { onDeleteRoom(room.id, room.title) },
                                                    shape = CircleShape,
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("admin_delete_room_${room.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Delete,
                                                        contentDescription = "Close room",
                                                        tint = CoralDanger,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Close", color = CoralDanger)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else if (selectedTab == 2) {
                    var urlInput by rememberSaveable(appShareConfig.apkDownloadUrl) {
                        mutableStateOf(appShareConfig.apkDownloadUrl)
                    }
                    var noteInput by rememberSaveable(appShareConfig.releaseNote) {
                        mutableStateOf(appShareConfig.releaseNote)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Direct APK Download Link",
                            style = MaterialTheme.typography.titleMedium,
                            color = AmberGold
                        )
                        Text(
                            text = "Paste your public GitHub Release or Drive HTTPS APK link so anyone with the app can tap Download APK or Share Link on their phone.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = { if (it.length <= 500) urlInput = it },
                            label = { Text("APK Download URL (https://...)") },
                            placeholder = { Text("https://github.com/user/repo/releases/latest/download/VoiceParty.apk") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AmberGold,
                                unfocusedBorderColor = LoungeBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_apk_url_input")
                        )
                        OutlinedTextField(
                            value = noteInput,
                            onValueChange = { if (it.length <= 160) noteInput = it },
                            label = { Text("Note for Users") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AmberGold,
                                unfocusedBorderColor = LoungeBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_apk_note_input")
                        )
                        Button(
                            onClick = { onSaveAppShareConfig(urlInput, noteInput) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AmberGold,
                                contentColor = ObsidianNight
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("admin_save_apk_url_button")
                        ) {
                            Text("Save Download Link")
                        }
                    }
                } else if (isOwnerCaller && selectedTab == 3) {
                    val userList = (usersState as? UiState.Success)?.data.orEmpty()
                    UploadFrameOwnerTab(
                        customFrames = customFrames,
                        users = userList,
                        onSaveFrame = onSaveCustomFrame,
                        onDeleteFrame = onDeleteCustomFrame,
                        onProvideFrameToUser = onProvideCustomFrameToUser,
                        onProvideFrameToAll = onProvideCustomFrameToAll,
                        onNotify = onNotify
                    )
                } else if (isOwnerCaller && selectedTab == 4) {
                    UploadGiftOwnerTab(
                        customGifts = customGifts,
                        onSaveGift = onSaveCustomGift,
                        onToggleGiftEnabled = onToggleCustomGiftEnabled,
                        onDeleteGift = onDeleteCustomGift,
                        onNotify = onNotify
                    )
                } else if (isOwnerCaller && selectedTab == 5) {
                    val userList = (usersState as? UiState.Success)?.data.orEmpty()
                    UploadEntryOwnerTab(
                        customEntries = customEntries,
                        users = userList,
                        onSaveEntry = onSaveCustomEntry,
                        onToggleEntryEnabled = onToggleCustomEntryEnabled,
                        onDeleteEntry = onDeleteCustomEntry,
                        onAssignEntryToUser = onAssignCustomEntryToUser,
                        onNotify = onNotify
                    )
                } else if (isOwnerCaller && selectedTab == 6) {
                    val userList = (usersState as? UiState.Success)?.data.orEmpty()
                    UniqueIdManagerOwnerTab(
                        users = userList,
                        uniqueIds = uniqueIds,
                        onAssignUniqueId = onAssignUniqueId,
                        onRemoveUniqueId = onRemoveUniqueId,
                        onNotify = onNotify
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminUserCard(
    isSelf: Boolean,
    isOwnerCaller: Boolean,
    canAssignAdminRoles: Boolean,
    user: UserProfile,
    onAddCoins: (Long) -> Unit,
    onAssignRole: (UserRole) -> Unit,
    onProvideFrame: (AvatarFrame?, Boolean) -> Unit,
    onProvideEntry: (EntryEffect?, Boolean) -> Unit,
    onSetBanned: (Boolean) -> Unit
) {
    var customCoinsInput by rememberSaveable(user.userId) { mutableStateOf("") }
    val currentRole = user.roleEnum()
    val isTargetOwner = currentRole == UserRole.OWNER || user.effectivePublicId() == OWNER_PUBLIC_ID
    val unlockedFrames = user.unlockedFrames.toSet()
    val unlockedEntries = user.unlockedEntries.toSet()
    val assignableRoles = UserRole.assignableRoles(canAssignAdminRoles)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = LoungeCardElevated,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (user.banned) CoralDanger else if (isTargetOwner) AmberGold else LoungeBorder,
                RoundedCornerShape(18.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FramedAvatar(
                    displayName = user.displayName,
                    frame = user.activeFrameEnum(),
                    customFrameId = user.activeCustomFrameId,
                    size = 42.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = user.displayName + if (isSelf) " (You)" else "",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        PublicIdPill(publicId = user.effectivePublicId())
                        if (user.banned) {
                            Surface(
                                shape = CircleShape,
                                color = CoralDangerContainer
                            ) {
                                Text(
                                    text = "BANNED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CoralDanger,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = user.email.ifBlank { user.userId },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "\uD83E\uDE99 ${user.coins} coins • ${currentRole.badgeEmoji} ${currentRole.label} • ${user.activeEntryEnum().badgeEmoji} ${user.activeEntryEnum().label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberGold
                    )
                }

                if (!isSelf && !isTargetOwner) {
                    OutlinedButton(
                        onClick = { onSetBanned(!user.banned) },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("admin_ban_toggle_${user.userId}")
                    ) {
                        Icon(
                            imageVector = if (user.banned) Icons.Default.CheckCircle else Icons.Default.Block,
                            contentDescription = if (user.banned) "Unban user" else "Ban user",
                            tint = if (user.banned) EmeraldLive else CoralDanger,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (user.banned) "Unban" else "Ban",
                            color = if (user.banned) EmeraldLive else CoralDanger
                        )
                    }
                }
            }

            if (!isTargetOwner) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (isOwnerCaller) {
                            "Provide Role (auto-gives Wings DP Frame)"
                        } else {
                            "Provide Role (Host Frame: Owner Only)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        assignableRoles.forEach { role ->
                            val selected = currentRole == role
                            FilterChip(
                                selected = selected,
                                onClick = { onAssignRole(role) },
                                label = {
                                    val prefix = if (role.badgeEmoji.isNotEmpty()) "${role.badgeEmoji} " else ""
                                    Text(
                                        text = "$prefix${role.label}",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AmberGoldContainer,
                                    selectedLabelColor = AmberGold,
                                    containerColor = ObsidianNight.copy(alpha = 0.5f),
                                    labelColor = ElectricLavender
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = LoungeBorder,
                                    selectedBorderColor = AmberGold
                                ),
                                modifier = Modifier.testTag("admin_role_${user.userId}_${role.id}")
                            )
                        }
                    }
                }
            }

            // Provide DP Frames by user
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isOwnerCaller) {
                            "Provide DP Frames (Owner Full Access)"
                        } else {
                            "Provide DP Frames (Special Frames: Owner Only)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { onProvideFrame(null, true) },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.testTag("admin_grant_all_frames_${user.userId}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = AmberGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isOwnerCaller) "All Frames" else "Standard Frames",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGold
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AvatarFrame.unlockableFrames().forEach { frame ->
                        val owned = frame.id in unlockedFrames
                        val active = user.activeFrameEnum() == frame
                        val lockedByOwnerOnly = frame.ownerOnly && !isOwnerCaller
                        FilterChip(
                            selected = active || owned,
                            enabled = !lockedByOwnerOnly,
                            onClick = { onProvideFrame(frame, false) },
                            label = {
                                val textLabel = if (lockedByOwnerOnly) {
                                    "\uD83D\uDD12 ${frame.label} (Owner)"
                                } else {
                                    "${frame.badgeEmoji} ${frame.label}" + if (active) " ✓" else ""
                                }
                                Text(
                                    text = textLabel,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (active) AmberGoldContainer else ObsidianNight.copy(alpha = 0.8f),
                                selectedLabelColor = AmberGold,
                                containerColor = ObsidianNight.copy(alpha = 0.5f),
                                labelColor = ElectricLavender,
                                disabledContainerColor = ObsidianNight.copy(alpha = 0.3f),
                                disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                disabledSelectedContainerColor = ObsidianNight.copy(alpha = 0.45f)
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = !lockedByOwnerOnly,
                                selected = active || owned,
                                borderColor = LoungeBorder,
                                selectedBorderColor = if (active) AmberGold else ElectricLavender
                            ),
                            modifier = Modifier.testTag("admin_frame_${user.userId}_${frame.id}")
                        )
                    }
                }
            }

            // Provide Room Entry Effects by user
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Provide Room Entries",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { onProvideEntry(null, true) },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.testTag("admin_grant_all_entries_${user.userId}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RocketLaunch,
                            contentDescription = null,
                            tint = EmeraldLive,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("All Entries", style = MaterialTheme.typography.labelSmall, color = EmeraldLive)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EntryEffect.entries.forEach { entry ->
                        val owned = !entry.isPremium || entry.id in unlockedEntries
                        val active = user.activeEntryEnum() == entry
                        FilterChip(
                            selected = active || owned,
                            onClick = { onProvideEntry(entry, false) },
                            label = {
                                Text(
                                    text = "${entry.badgeEmoji} ${entry.label}" + if (active) " ✓" else "",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (active) AmberGoldContainer else ObsidianNight.copy(alpha = 0.8f),
                                selectedLabelColor = if (active) AmberGold else EmeraldLive,
                                containerColor = ObsidianNight.copy(alpha = 0.5f),
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = active || owned,
                                borderColor = LoungeBorder,
                                selectedBorderColor = if (active) AmberGold else EmeraldLive
                            ),
                            modifier = Modifier.testTag("admin_entry_${user.userId}_${entry.id}")
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Add Coins",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(500L, 5000L, 50000L).forEach { preset ->
                        OutlinedButton(
                            onClick = { onAddCoins(preset) },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("+$preset", color = AmberGold, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customCoinsInput,
                        onValueChange = { raw ->
                            if (raw.length <= 9 && raw.all { it.isDigit() }) {
                                customCoinsInput = raw
                            }
                        },
                        placeholder = { Text("Custom coins...") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val amount = customCoinsInput.toLongOrNull() ?: 0L
                            if (amount > 0L) {
                                onAddCoins(amount)
                                customCoinsInput = ""
                            }
                        },
                        enabled = (customCoinsInput.toLongOrNull() ?: 0L) > 0L,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberGold,
                            contentColor = ObsidianNight
                        ),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Give")
                    }
                }
            }
        }
    }
}
