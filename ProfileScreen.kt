package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.IconButton
import androidx.compose.runtime.remember
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppShareConfig
import com.example.data.AvatarFrame
import com.example.data.EntryEffect
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.data.UserSocialStats
import com.example.ui.components.FramedAvatar
import com.example.ui.components.LocalCustomFramesMap
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldContainer
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.ElectricLavender
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.LoungeBorder
import com.example.ui.theme.LoungeCardElevated
import com.example.ui.theme.LoungeCardSurface
import com.example.ui.theme.ObsidianNight

@Composable
fun ProfileScreen(
    profile: UserProfile,
    socialStats: UserSocialStats,
    appShareConfig: AppShareConfig,
    avatarBitmap: ImageBitmap?,
    canAccessAdminCenter: Boolean,
    isOwnerAccount: Boolean,
    onPickPhotoFromGallery: () -> Unit,
    onRemovePhoto: () -> Unit,
    onEquipFrame: (AvatarFrame) -> Unit,
    onEquipCustomFrame: (String) -> Unit = {},
    onEquipEntry: (EntryEffect) -> Unit,
    onTopUpCoins: () -> Unit,
    onShareApkFile: () -> Unit,
    onShareAppLink: () -> Unit,
    onDownloadApk: () -> Unit,
    onOpenAdminCenter: () -> Unit,
    onSaveProfile: (displayName: String, vipEnabled: Boolean) -> Unit,
    onSignOut: () -> Unit,
    allUsersForOwnerGift: List<UserProfile> = emptyList(),
    onOwnerGiveFrame: (targetUserId: String?, targetName: String?, frame: AvatarFrame) -> Unit = { _, _, _ -> },
    onOwnerGiveEntry: (targetUserId: String?, targetName: String?, entry: EntryEffect) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    var editedName by rememberSaveable(profile.displayName) { mutableStateOf(profile.displayName) }
    var vipEnabled by rememberSaveable(profile.vipEnabled) { mutableStateOf(profile.vipEnabled) }
    var backpackTab by rememberSaveable { mutableIntStateOf(0) }
    var showOwnerGiftDialog by rememberSaveable { mutableStateOf(false) }

    val customFramesMap = LocalCustomFramesMap.current
    val role = profile.roleEnum()
    val activeFrame = profile.activeFrameEnum()
    val activeEntry = profile.activeEntryEnum()
    val unlockedFrameSet = if (isOwnerAccount) {
        AvatarFrame.unlockableFrameIds().toSet()
    } else {
        profile.unlockedFrames.toSet()
    }
    val unlockedCustomFrameIds = remember(isOwnerAccount, profile.unlockedCustomFrames, customFramesMap) {
        if (isOwnerAccount) {
            (customFramesMap.keys + profile.unlockedCustomFrames).distinct()
        } else {
            profile.unlockedCustomFrames.filter { it in customFramesMap }
        }
    }
    val unlockedEntrySet = if (isOwnerAccount) {
        EntryEffect.allEntryIds().toSet()
    } else {
        (profile.unlockedEntries + EntryEffect.starterEntryForUid(profile.userId).id).toSet()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = LoungeCardSurface.copy(alpha = 0.9f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, LoungeBorder, RoundedCornerShape(22.dp))
                    .testTag("profile_id_card")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FramedAvatar(
                        displayName = profile.displayName,
                        frame = activeFrame,
                        customFrameId = profile.activeCustomFrameId,
                        avatarBitmap = avatarBitmap,
                        size = 82.dp,
                        onClick = onPickPhotoFromGallery
                    )

                    Text(
                        text = profile.displayName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PublicIdPill(publicId = profile.effectivePublicId())
                        if (role != UserRole.USER) {
                            Surface(
                                shape = CircleShape,
                                color = ElectricLavender.copy(alpha = 0.2f),
                                modifier = Modifier.border(1.dp, ElectricLavender.copy(alpha = 0.5f), CircleShape)
                            ) {
                                Text(
                                    text = "${role.badgeEmoji} ${role.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricLavender,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = ObsidianNight.copy(alpha = 0.7f),
                        modifier = Modifier.border(1.dp, AmberGold.copy(alpha = 0.4f), CircleShape)
                    ) {
                        Text(
                            text = "Entry: ${activeEntry.badgeEmoji} ${activeEntry.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }

                    // Live ID Stats Row: Gifting, Friends, Followers
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProfileStatTile(
                            emoji = "\uD83C\uDF81",
                            value = socialStats.giftingCoins.toString(),
                            label = "Gifting",
                            modifier = Modifier.weight(1f)
                        )
                        ProfileStatTile(
                            emoji = "\uD83E\uDD1D",
                            value = socialStats.friendsCount.toString(),
                            label = "Friends",
                            modifier = Modifier.weight(1f)
                        )
                        ProfileStatTile(
                            emoji = "\u2B50",
                            value = socialStats.followersCount.toString(),
                            label = "Followers",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onPickPhotoFromGallery,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("change_profile_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoCamera,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.change_photo),
                                color = AmberGold
                            )
                        }

                        if (avatarBitmap != null) {
                            OutlinedButton(
                                onClick = onRemovePhoto,
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("remove_profile_photo_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = null,
                                    tint = CoralDanger,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.remove_photo),
                                    color = CoralDanger
                                )
                            }
                        }
                    }
                }
            }
        }

        // Wallet Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = AmberGoldContainer.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, AmberGold.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                    .testTag("profile_wallet_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = AmberGold,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = stringResource(R.string.wallet_title),
                                tint = ObsidianNight,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.wallet_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MonetizationOn,
                                    contentDescription = null,
                                    tint = AmberGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${profile.coins} Coins",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = AmberGold,
                                    modifier = Modifier.testTag("wallet_coins_text")
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onTopUpCoins,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberGold,
                            contentColor = ObsidianNight
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("wallet_top_up_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("300")
                    }
                }
            }
        }

        // Admin Center Card (for Owner, Super Admin, Admin)
        if (canAccessAdminCenter) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = LoungeCardElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.5.dp, AmberGold, RoundedCornerShape(22.dp))
                        .clickable(onClick = onOpenAdminCenter)
                        .testTag("profile_admin_center_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = AmberGold,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AdminPanelSettings,
                                    contentDescription = stringResource(R.string.admin_center_title),
                                    tint = ObsidianNight,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.admin_center_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AmberGold
                                )
                                Text(
                                    text = "Ban IDs • Roles • Wings Frames • Room Entries • Coins",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = AmberGold
                        ) {
                            Text(
                                text = "Open",
                                style = MaterialTheme.typography.labelLarge,
                                color = ObsidianNight,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }

        // My Backpack Card (DP Frames with Animated Wings + Room Entry Effects)
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = LoungeCardSurface.copy(alpha = 0.88f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, ElectricLavender.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                    .testTag("profile_backpack_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = ElectricLavender.copy(alpha = 0.2f),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Backpack,
                                contentDescription = stringResource(R.string.backpack_title),
                                tint = ElectricLavender,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "\uD83C\uDF92 ${stringResource(R.string.backpack_title)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Equip animated Wings DP Frames & Room Entries",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    TabRow(
                        selectedTabIndex = backpackTab,
                        containerColor = ObsidianNight.copy(alpha = 0.6f),
                        contentColor = AmberGold
                    ) {
                        Tab(
                            selected = backpackTab == 0,
                            onClick = { backpackTab = 0 },
                            text = { Text("Wings Frames (${unlockedFrameSet.size + unlockedCustomFrameIds.size})") }
                        )
                        Tab(
                            selected = backpackTab == 1,
                            onClick = { backpackTab = 1 },
                            text = { Text("Room Entries (${unlockedEntrySet.size})") }
                        )
                    }

                    if (backpackTab == 0) {
                        val visibleFrames = remember(isOwnerAccount, unlockedFrameSet) {
                            AvatarFrame.entries.filter { frame ->
                                isOwnerAccount || !frame.ownerOnly || frame.id in unlockedFrameSet
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            unlockedCustomFrameIds.forEach { customId ->
                                val isActive = profile.activeCustomFrameId == customId
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isActive) AmberGoldContainer else ObsidianNight.copy(alpha = 0.6f),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(
                                            width = if (isActive) 2.dp else 1.dp,
                                            color = if (isActive) AmberGold else ElectricLavender.copy(alpha = 0.55f),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .clickable { onEquipCustomFrame(if (isActive) "" else customId) }
                                        .testTag("profile_custom_frame_$customId")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        FramedAvatar(
                                            displayName = profile.displayName,
                                            frame = AvatarFrame.NONE,
                                            customFrameId = customId,
                                            avatarBitmap = avatarBitmap,
                                            size = 38.dp
                                        )
                                        Text(
                                            text = "FRAME",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isActive) AmberGold else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (isActive) "Equipped" else "Tap to wear",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isActive) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            visibleFrames.forEach { frame ->
                                val isUnlocked = frame == AvatarFrame.NONE || frame.id in unlockedFrameSet
                                val isActive = profile.activeCustomFrameId.isBlank() && activeFrame == frame
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isActive) AmberGoldContainer else ObsidianNight.copy(alpha = 0.6f),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(
                                            width = if (isActive) 2.dp else 1.dp,
                                            color = when {
                                                isActive -> AmberGold
                                                isUnlocked -> ElectricLavender.copy(alpha = 0.55f)
                                                else -> LoungeBorder.copy(alpha = 0.4f)
                                            },
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .clickable(enabled = isUnlocked) { onEquipFrame(frame) }
                                        .testTag("profile_frame_${frame.id}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        FramedAvatar(
                                            displayName = profile.displayName,
                                            frame = frame,
                                            avatarBitmap = avatarBitmap,
                                            size = 38.dp
                                        )
                                        Text(
                                            text = frame.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isActive) AmberGold else if (isUnlocked) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                        Text(
                                            text = when {
                                                isActive -> "Equipped"
                                                isUnlocked -> "Tap to wear"
                                                else -> "Locked"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isActive) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            EntryEffect.entries.forEach { entry ->
                                val isUnlocked = !entry.isPremium || entry.id in unlockedEntrySet
                                val isActive = activeEntry == entry
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isActive) AmberGoldContainer else ObsidianNight.copy(alpha = 0.6f),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(
                                            width = if (isActive) 2.dp else 1.dp,
                                            color = when {
                                                isActive -> AmberGold
                                                isUnlocked -> EmeraldLive.copy(alpha = 0.6f)
                                                else -> LoungeBorder.copy(alpha = 0.4f)
                                            },
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .clickable(enabled = isUnlocked) { onEquipEntry(entry) }
                                        .testTag("profile_entry_${entry.id}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(text = entry.badgeEmoji, fontSize = 26.sp)
                                        Text(
                                            text = entry.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isActive) AmberGold else if (isUnlocked) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                        Text(
                                            text = when {
                                                isActive -> "Equipped"
                                                isUnlocked -> "Tap to equip"
                                                else -> "Locked"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isActive) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isOwnerAccount) {
                        Button(
                            onClick = { showOwnerGiftDialog = true },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AmberGold,
                                contentColor = ObsidianNight
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("owner_backpack_gift_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CardGiftcard,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (backpackTab == 0) {
                                    "Owner Gift: Give Frame to User / Sabko"
                                } else {
                                    "Owner Gift: Give Entry to User / Sabko"
                                }
                            )
                        }
                    }
                }
            }
        }

        // Share & Download App Card (Phone-to-Phone APK share + Direct APK Download)
        item {
            val hasDownloadUrl = appShareConfig.apkDownloadUrl.trim().startsWith("https://")
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = LoungeCardSurface.copy(alpha = 0.88f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, EmeraldLive.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                    .testTag("profile_share_download_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = EmeraldLive.copy(alpha = 0.2f),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = stringResource(R.string.share_app_title),
                                tint = EmeraldLive,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.share_app_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = appShareConfig.releaseNote.ifBlank {
                                    "Send APK directly to another phone or download update"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onShareApkFile,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AmberGold,
                                contentColor = ObsidianNight
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("share_apk_file_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(stringResource(R.string.share_apk_button))
                        }

                        OutlinedButton(
                            onClick = onShareAppLink,
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("share_app_invite_button")
                        ) {
                            Text(stringResource(R.string.share_link_button), color = AmberGold)
                        }
                    }

                    if (hasDownloadUrl) {
                        Button(
                            onClick = onDownloadApk,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldLive,
                                contentColor = ObsidianNight
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("download_apk_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.download_apk_button))
                        }
                    } else if (canAccessAdminCenter) {
                        Text(
                            text = "Tip: Open Admin Center → APK Link tab to set a public HTTPS download link for all phones.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Account Settings & Sign Out
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = LoungeCardSurface.copy(alpha = 0.88f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, LoungeBorder, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Account Settings",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    OutlinedTextField(
                        value = editedName,
                        onValueChange = { if (it.length <= 30) editedName = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AmberGold,
                            unfocusedBorderColor = LoungeBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Show \uD83D\uDC51 VIP Badge in chat",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Switch(
                            checked = vipEnabled,
                            onCheckedChange = { vipEnabled = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianNight,
                                checkedTrackColor = AmberGold
                            ),
                            modifier = Modifier.testTag("vip_toggle_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onSignOut,
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.sign_out))
                        }

                        Button(
                            onClick = {
                                onSaveProfile(editedName.ifBlank { profile.displayName }, vipEnabled)
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AmberGold,
                                contentColor = ObsidianNight
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("save_profile_button")
                        ) {
                            Text("Save")
                        }
                    }
                }
            }
        }
    }

    if (isOwnerAccount && showOwnerGiftDialog) {
        OwnerBackpackGiftDialog(
            ownerName = profile.displayName,
            initialIsFrameMode = backpackTab == 0,
            initialFrame = if (activeFrame != AvatarFrame.NONE) activeFrame else AvatarFrame.GORILLA_FRAME,
            initialEntry = activeEntry,
            users = allUsersForOwnerGift.filter { it.userId != profile.userId },
            onGiveFrame = { targetUid, targetName, frame ->
                onOwnerGiveFrame(targetUid, targetName, frame)
            },
            onGiveEntry = { targetUid, targetName, entry ->
                onOwnerGiveEntry(targetUid, targetName, entry)
            },
            onDismiss = { showOwnerGiftDialog = false }
        )
    }
}

@Composable
private fun OwnerBackpackGiftDialog(
    ownerName: String,
    initialIsFrameMode: Boolean,
    initialFrame: AvatarFrame,
    initialEntry: EntryEffect,
    users: List<UserProfile>,
    onGiveFrame: (targetUserId: String?, targetName: String?, frame: AvatarFrame) -> Unit,
    onGiveEntry: (targetUserId: String?, targetName: String?, entry: EntryEffect) -> Unit,
    onDismiss: () -> Unit
) {
    var giftTab by rememberSaveable { mutableIntStateOf(if (initialIsFrameMode) 0 else 1) }
    var selectedFrame by remember { mutableStateOf(initialFrame) }
    var selectedEntry by remember { mutableStateOf(initialEntry) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val filteredUsers = remember(users, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) users
        else users.filter {
            it.effectivePublicId().lowercase().contains(q) ||
                it.displayName.lowercase().contains(q) ||
                it.email.lowercase().contains(q)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = LoungeCardSurface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .border(1.5.dp, AmberGold.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                .testTag("owner_backpack_gift_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "\uD83C\uDF81 Owner Backpack Gift",
                            style = MaterialTheme.typography.titleLarge,
                            color = AmberGold
                        )
                        Text(
                            text = "Sirf Owner hi kisi ko ya sabko de sakta hai",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                TabRow(
                    selectedTabIndex = giftTab,
                    containerColor = ObsidianNight.copy(alpha = 0.6f),
                    contentColor = AmberGold
                ) {
                    Tab(selected = giftTab == 0, onClick = { giftTab = 0 }, text = { Text("DP Frames") })
                    Tab(selected = giftTab == 1, onClick = { giftTab = 1 }, text = { Text("Room Entries") })
                }

                if (giftTab == 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AvatarFrame.unlockableFrames().forEach { frame ->
                            val isSelected = selectedFrame == frame
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) AmberGoldContainer else ObsidianNight.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) AmberGold else LoungeBorder,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { selectedFrame = frame }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FramedAvatar(
                                        displayName = ownerName,
                                        frame = frame,
                                        size = 34.dp
                                    )
                                    Text(
                                        text = frame.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) AmberGold else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { onGiveFrame(null, null, selectedFrame) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberGold,
                            contentColor = ObsidianNight
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("owner_gift_frame_all_button")
                    ) {
                        Icon(imageVector = Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sabko Do (${selectedFrame.label} -> All Users)")
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EntryEffect.entries.forEach { entry ->
                            val isSelected = selectedEntry == entry
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) AmberGoldContainer else ObsidianNight.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) AmberGold else LoungeBorder,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { selectedEntry = entry }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(text = entry.badgeEmoji, fontSize = 22.sp)
                                    Text(
                                        text = entry.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) AmberGold else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { onGiveEntry(null, null, selectedEntry) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldLive,
                            contentColor = ObsidianNight
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("owner_gift_entry_all_button")
                    ) {
                        Icon(imageVector = Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sabko Do (${selectedEntry.label} -> All Users)")
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search user ID or name...") },
                    leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = AmberGold) },
                    singleLine = true,
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AmberGold,
                        unfocusedBorderColor = LoungeBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 240.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (filteredUsers.isEmpty()) {
                        item {
                            Text(
                                text = "Koi user nahi mila.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    } else {
                        items(filteredUsers, key = { it.userId }) { target ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = LoungeCardElevated,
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
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        FramedAvatar(
                                            displayName = target.displayName,
                                            frame = target.activeFrameEnum(),
                                            size = 32.dp
                                        )
                                        Column {
                                            Text(
                                                text = target.displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "ID: ${target.effectivePublicId()}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AmberGold
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            if (giftTab == 0) {
                                                onGiveFrame(target.userId, target.displayName, selectedFrame)
                                            } else {
                                                onGiveEntry(target.userId, target.displayName, selectedEntry)
                                            }
                                        },
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Text("Give", color = AmberGold)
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
private fun ProfileStatTile(
    emoji: String,
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianNight.copy(alpha = 0.65f),
        modifier = modifier.border(1.dp, LoungeBorder, RoundedCornerShape(14.dp))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(text = "$emoji $value", style = MaterialTheme.typography.titleSmall, color = AmberGold)
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
