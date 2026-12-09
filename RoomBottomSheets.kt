package com.example.ui.modals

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsKabaddi
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AvatarFrame
import com.example.data.DirectoryUser
import com.example.data.OWNER_PUBLIC_ID
import com.example.data.RoomMember
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.data.VoiceRoom
import com.example.data.formatCoinsCompact
import com.example.ui.components.FramedAvatar
import com.example.ui.screens.PublicIdPill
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
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class RoomToolType {
    YOUTUBE,
    LUCKY_BAG,
    PK,
    MUSIC,
    STORE,
    SETTING,
    CLEAR_MESSAGE,
    LOCK,
    MIC_SETTING,
    THEME,
    EFFECTS
}

enum class ProfileSheetPopup {
    EDIT,
    LEVEL,
    ROOM_REWARD,
    WEEKLY_TURNOVER,
    MY_REWARDS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MicActionBottomSheet(
    seatIndex: Int,
    room: VoiceRoom,
    currentUserId: String,
    isHostOrAdmin: Boolean,
    isSelfMuted: Boolean,
    myAvatarBitmap: ImageBitmap?,
    directoryByUid: Map<String, DirectoryUser>,
    onTakeMic: () -> Unit,
    onLeaveMic: () -> Unit,
    onInviteToMic: () -> Unit,
    onToggleLock: () -> Unit,
    onToggleMute: () -> Unit,
    onKickFromMic: () -> Unit,
    onViewProfile: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val seats = room.paddedSeats()
    val seatUids = room.paddedSeatUids()
    val occupantName = seats.getOrNull(seatIndex).orEmpty()
    val occupantUid = seatUids.getOrNull(seatIndex).orEmpty()
    val isOccupied = occupantName.isNotBlank() && occupantUid.isNotBlank()
    val isMine = occupantUid == currentUserId && isOccupied
    val isLocked = seatIndex in room.lockedSeatIndices()
    val isSeatMuted = isOccupied && (
        seatIndex in room.mutedSeatIndexSet() || (isMine && isSelfMuted)
        )
    val dirUser = if (occupantUid.isNotBlank()) directoryByUid[occupantUid] else null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LoungeCardSurface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp)
                .testTag("mic_action_bottom_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isOccupied) {
                    FramedAvatar(
                        displayName = occupantName,
                        frame = dirUser?.activeFrameEnum() ?: AvatarFrame.NONE,
                        customFrameId = dirUser?.activeCustomFrameId.orEmpty(),
                        animateFrame = room.frameAnimationEnabled,
                        avatarBitmap = if (isMine) myAvatarBitmap else null,
                        size = 48.dp
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (isLocked) CoralDangerContainer else ObsidianNight)
                            .border(1.dp, if (isLocked) CoralDanger else AmberGold, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.Add,
                            contentDescription = null,
                            tint = if (isLocked) CoralDanger else AmberGold
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mic No.${seatIndex + 1}",
                        style = MaterialTheme.typography.titleMedium,
                        color = AmberGold
                    )
                    Text(
                        text = when {
                            isLocked -> "Status: Locked by Host"
                            isOccupied -> "$occupantName • ${if (isSeatMuted) "Muted" else "Mic ON"}"
                            else -> "Empty Mic • Ready to speak"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isOccupied) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onViewProfile(occupantUid, occupantName)
                        },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Profile", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            HorizontalDivider(color = LoungeBorder)

            // Primary action: Take the Mic (if empty & unlocked) or Leave Mic (if mine)
            if (!isOccupied && !isLocked) {
                Button(
                    onClick = {
                        onDismiss()
                        onTakeMic()
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberGold,
                        contentColor = ObsidianNight
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sheet_take_mic_button")
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Take the Mic", style = MaterialTheme.typography.labelLarge)
                }
            } else if (isMine) {
                Button(
                    onClick = {
                        onDismiss()
                        onLeaveMic()
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LoungeCardElevated,
                        contentColor = AmberGold
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sheet_leave_mic_button")
                ) {
                    Text("Leave Mic No.${seatIndex + 1}", style = MaterialTheme.typography.labelLarge)
                }
            }

            // Action Grid: Invite | Lock/Unlock | Mute/Unmute | Kick
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MicSheetOptionTile(
                    icon = Icons.Default.PersonAdd,
                    label = "Invite",
                    tint = ElectricLavender,
                    enabled = isHostOrAdmin,
                    onClick = {
                        onDismiss()
                        onInviteToMic()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheet_invite_mic_button")
                )

                MicSheetOptionTile(
                    icon = if (isLocked) Icons.Default.LockOpen else Icons.Default.Lock,
                    label = if (isLocked) "Unlock" else "Lock",
                    tint = if (isLocked) EmeraldLive else AmberGold,
                    enabled = isHostOrAdmin,
                    onClick = {
                        onDismiss()
                        onToggleLock()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheet_lock_mic_button")
                )

                MicSheetOptionTile(
                    icon = if (isSeatMuted) Icons.Default.Mic else Icons.Default.MicOff,
                    label = if (isSeatMuted) "Unmute" else "Mute",
                    tint = if (isSeatMuted) EmeraldLive else CoralDanger,
                    enabled = isOccupied && (isMine || isHostOrAdmin),
                    onClick = {
                        onDismiss()
                        onToggleMute()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheet_mute_mic_button")
                )

                MicSheetOptionTile(
                    icon = Icons.Default.PersonRemove,
                    label = "Kick",
                    tint = CoralDanger,
                    enabled = isOccupied && isHostOrAdmin && !isMine,
                    onClick = {
                        onDismiss()
                        onKickFromMic()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheet_kick_mic_button")
                )
            }
        }
    }
}

@Composable
private fun MicSheetOptionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (enabled) ObsidianNight.copy(alpha = 0.72f) else ObsidianNight.copy(alpha = 0.3f),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .border(
                1.dp,
                if (enabled) tint.copy(alpha = 0.45f) else LoungeBorder.copy(alpha = 0.35f),
                RoundedCornerShape(14.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) tint else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RoomProfileMemberBottomSheet(
    room: VoiceRoom,
    myProfile: UserProfile,
    myAvatarBitmap: ImageBitmap?,
    members: List<RoomMember>,
    directoryUsers: List<DirectoryUser>,
    isHostOrAdmin: Boolean,
    weeklyTurnoverCoins: Long,
    onOpenPopup: (ProfileSheetPopup) -> Unit,
    onEditAnnouncement: () -> Unit,
    onInspectUser: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val dirByUid = directoryUsers.associateBy { it.userId }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LoungeCardSurface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 22.dp)
                .testTag("room_profile_member_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = ObsidianNight.copy(alpha = 0.5f),
                contentColor = AmberGold,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = AmberGold
                    )
                },
                modifier = Modifier.clip(RoundedCornerShape(14.dp))
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Profile", fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("room_sheet_tab_profile")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Member (${members.size.coerceAtLeast(1)})", fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("room_sheet_tab_member")
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectedTab == 0) {
                    // Profile Tab: Photo, Name, Room Host ID ("ID jiska room h uska I'd number show ho")
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = ObsidianNight.copy(alpha = 0.6f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, LoungeBorder, RoundedCornerShape(18.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            FramedAvatar(
                                displayName = myProfile.displayName,
                                frame = myProfile.activeFrameEnum(),
                                customFrameId = myProfile.activeCustomFrameId,
                                animateFrame = room.frameAnimationEnabled,
                                avatarBitmap = myAvatarBitmap,
                                size = 60.dp,
                                showWings = true
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = myProfile.displayName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Room Host (${room.hostName}) ID: ${room.effectiveHostPublicId()}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AmberGold
                                )
                                Text(
                                    text = "My ID: ${myProfile.effectivePublicId()} • Lv.${myProfile.computedLevel()} • ${formatCoinsCompact(myProfile.coins)} coins",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Action Buttons: Edit, Level, Room Reward, Weekly Gaming Turnover Reward, My Rewards
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProfileActionChip(
                            icon = Icons.Default.Edit,
                            label = "Edit",
                            tint = AmberGold,
                            onClick = { onOpenPopup(ProfileSheetPopup.EDIT) },
                            modifier = Modifier.testTag("room_profile_edit_btn")
                        )
                        ProfileActionChip(
                            icon = Icons.Default.Star,
                            label = "Level ${myProfile.computedLevel()}",
                            tint = ElectricLavender,
                            onClick = { onOpenPopup(ProfileSheetPopup.LEVEL) },
                            modifier = Modifier.testTag("room_profile_level_btn")
                        )
                        ProfileActionChip(
                            icon = Icons.Default.CardGiftcard,
                            label = "Room Reward",
                            tint = EmeraldLive,
                            onClick = { onOpenPopup(ProfileSheetPopup.ROOM_REWARD) },
                            modifier = Modifier.testTag("room_profile_reward_btn")
                        )
                        ProfileActionChip(
                            icon = Icons.Default.EmojiEvents,
                            label = "Weekly Gaming Turnover Reward (${formatCoinsCompact(weeklyTurnoverCoins)})",
                            tint = AmberGold,
                            onClick = { onOpenPopup(ProfileSheetPopup.WEEKLY_TURNOVER) },
                            modifier = Modifier.testTag("room_profile_weekly_btn")
                        )
                        ProfileActionChip(
                            icon = Icons.Default.WorkspacePremium,
                            label = "My Rewards (${myProfile.unlockedFrames.size + myProfile.unlockedCustomFrames.size + myProfile.unlockedEntries.size})",
                            tint = ElectricLavender,
                            onClick = { onOpenPopup(ProfileSheetPopup.MY_REWARDS) },
                            modifier = Modifier.testTag("room_profile_my_rewards_btn")
                        )
                    }

                    // Announcement Section
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = LoungeCardElevated.copy(alpha = 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, AmberGold.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "\uD83D\uDCE2 Room Announcement",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = AmberGold
                                )
                                if (isHostOrAdmin) {
                                    Text(
                                        text = "Edit",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ElectricLavender,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable {
                                                onDismiss()
                                                onEditAnnouncement()
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Text(
                                text = room.effectiveAnnouncement(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                } else {
                    // Member Tab: Owner - Name, Admin - Name with Crown icons, Member list with Join time
                    val ownerEntry = directoryUsers.firstOrNull {
                        it.roleEnum() == UserRole.OWNER || it.publicId == OWNER_PUBLIC_ID || it.userId == room.ownerId
                    }
                    val adminEntries = directoryUsers.filter {
                        it.roleEnum() in setOf(UserRole.ADMIN, UserRole.SUPER_ADMIN) && it.userId != ownerEntry?.userId
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = AmberGoldContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, AmberGold.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WorkspacePremium,
                                    contentDescription = "Owner Crown",
                                    tint = AmberGold,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Owner - ${ownerEntry?.displayName ?: room.hostName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = AmberGold
                                )
                            }
                            if (adminEntries.isNotEmpty()) {
                                adminEntries.forEach { adm ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                onDismiss()
                                                onInspectUser(adm.userId, adm.displayName)
                                            }
                                            .padding(vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.WorkspacePremium,
                                            contentDescription = "Admin Crown",
                                            tint = ElectricLavender,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Admin - ${adm.displayName}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = ElectricLavender
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.WorkspacePremium,
                                        contentDescription = "Admin Crown",
                                        tint = ElectricLavender,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Admin - ${room.hostName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ElectricLavender
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "Room Members (${members.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (members.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ObsidianNight.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FramedAvatar(
                                    displayName = room.hostName,
                                    frame = dirByUid[room.ownerId]?.activeFrameEnum() ?: AvatarFrame.NONE,
                                    customFrameId = dirByUid[room.ownerId]?.activeCustomFrameId.orEmpty(),
                                    animateFrame = room.frameAnimationEnabled,
                                    size = 38.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = room.hostName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Host • Joined ${formatJoinTimestamp(room.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                PublicIdPill(publicId = room.effectiveHostPublicId())
                            }
                        }
                    } else {
                        members.forEach { member ->
                            val role = member.roleEnum()
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ObsidianNight.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.dp, LoungeBorder.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                                    .clickable {
                                        onDismiss()
                                        onInspectUser(member.userId, member.displayName)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    FramedAvatar(
                                        displayName = member.displayName,
                                        frame = member.activeFrameEnum(),
                                        customFrameId = member.activeCustomFrameId.ifBlank {
                                            dirByUid[member.userId]?.activeCustomFrameId.orEmpty()
                                        },
                                        animateFrame = room.frameAnimationEnabled,
                                        size = 40.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (role in setOf(UserRole.OWNER, UserRole.SUPER_ADMIN, UserRole.ADMIN) || member.userId == room.ownerId) {
                                                Icon(
                                                    imageVector = Icons.Default.WorkspacePremium,
                                                    contentDescription = "Crown",
                                                    tint = AmberGold,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                            Text(
                                                text = member.displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = "Joined ${formatJoinTimestamp(member.joinedAt)} • ${role.label}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldLive
                                        )
                                    }
                                    if (member.publicId.isNotBlank()) {
                                        PublicIdPill(publicId = member.publicId)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileActionChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianNight.copy(alpha = 0.7f),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomToolsBottomSheet(
    room: VoiceRoom,
    noiseReductionOn: Boolean,
    onToolSelected: (RoomToolType) -> Unit,
    onToggleNoiseReduction: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tools = listOf(
        Triple(RoomToolType.YOUTUBE, "YouTube", Icons.Default.PlayCircle) to CoralDanger,
        Triple(RoomToolType.LUCKY_BAG, "Lucky Bag", Icons.Default.CardGiftcard) to AmberGold,
        Triple(RoomToolType.PK, "PK", Icons.Default.SportsKabaddi) to ElectricLavender,
        Triple(RoomToolType.MUSIC, "Music", Icons.Default.MusicNote) to EmeraldLive,
        Triple(RoomToolType.STORE, "Store", Icons.Default.Storefront) to AmberGold,
        Triple(RoomToolType.SETTING, "Setting", Icons.Default.Settings) to ElectricLavender,
        Triple(RoomToolType.CLEAR_MESSAGE, "Clear Message", Icons.Default.CleaningServices) to CoralDanger,
        Triple(
            RoomToolType.LOCK,
            if (room.roomLocked) "Unlock Room" else "Lock",
            if (room.roomLocked) Icons.Default.LockOpen else Icons.Default.Lock
        ) to AmberGold,
        Triple(RoomToolType.MIC_SETTING, "Mic Setting", Icons.Default.Tune) to EmeraldLive,
        Triple(RoomToolType.THEME, "Theme", Icons.Default.Palette) to ElectricLavender,
        Triple(RoomToolType.EFFECTS, "Effects", Icons.Default.AutoAwesome) to AmberGold
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LoungeCardSurface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState())
                .testTag("room_tools_bottom_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Room Tools",
                style = MaterialTheme.typography.titleLarge,
                color = AmberGold
            )

            val rows = tools.chunked(4)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { (meta, tint) ->
                            val (type, label, icon) = meta
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ObsidianNight.copy(alpha = 0.68f),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, tint.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                                    .clickable {
                                        onDismiss()
                                        onToolSelected(type)
                                    }
                                    .testTag("room_tool_${type.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        tint = tint,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        repeat(4 - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianNight.copy(alpha = 0.72f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (noiseReductionOn) EmeraldLive.copy(alpha = 0.6f) else LoungeBorder,
                        RoundedCornerShape(16.dp)
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = "Noise Reduction",
                            tint = if (noiseReductionOn) EmeraldLive else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column {
                            Text(
                                text = "Noise Reduction",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (noiseReductionOn) "ON • Crystal clear mic audio" else "OFF • Raw ambient audio",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (noiseReductionOn) EmeraldLive else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = noiseReductionOn,
                        onCheckedChange = onToggleNoiseReduction,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianNight,
                            checkedTrackColor = EmeraldLive,
                            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            uncheckedTrackColor = LoungeCardElevated
                        ),
                        modifier = Modifier.testTag("noise_reduction_switch")
                    )
                }
            }
        }
    }
}

private fun formatJoinTimestamp(ts: Timestamp?): String {
    val date = ts?.toDate() ?: Date()
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
}
