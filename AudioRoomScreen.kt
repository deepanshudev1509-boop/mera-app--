package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.VoiceConnectionState
import com.example.data.ActiveRoomEntryOverlay
import com.example.data.ActiveRoomGiftOverlay
import com.example.data.AvatarFrame
import com.example.data.DirectoryUser
import com.example.data.GiftBannerEvent
import com.example.data.MicThemeOption
import com.example.data.OWNER_PUBLIC_ID
import com.example.data.PartyCatalog
import com.example.data.RoomEffectType
import com.example.data.RoomMessage
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.data.VoiceRoom
import com.example.data.formatCoinsCompact
import com.example.data.generateNumericPublicId
import com.example.ui.components.CustomAssetVisual
import com.example.ui.components.FramedAvatar
import com.example.ui.components.GameBoxButton
import com.example.ui.components.GiftBoxButton
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldContainer
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CoralDangerContainer
import com.example.ui.theme.ElectricLavender
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.EmeraldLiveContainer
import com.example.ui.theme.LoungeBorder
import com.example.ui.theme.LoungeCardSurface
import com.example.ui.theme.ObsidianNight
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AudioRoomScreen(
    currentUserId: String,
    isAdmin: Boolean,
    myProfile: UserProfile,
    myAvatarBitmap: ImageBitmap?,
    micThemeBitmap: ImageBitmap?,
    activeRoomEffect: RoomEffectType?,
    localChatClearedAtMs: Long,
    directoryUsers: List<DirectoryUser>,
    roomState: UiState<VoiceRoom?>,
    messagesState: UiState<List<RoomMessage>>,
    isMuted: Boolean,
    voiceConnectionState: VoiceConnectionState,
    remotePeerBroadcasting: Map<String, Boolean>,
    remoteSpeakingUids: Set<String>,
    activeGiftBanner: GiftBannerEvent?,
    activeRoomEntryOverlay: ActiveRoomEntryOverlay? = null,
    activeRoomGiftOverlay: ActiveRoomGiftOverlay? = null,
    onLeaveRoom: () -> Unit,
    onAdminCloseRoom: (roomId: String, roomTitle: String) -> Unit,
    onMicTileClick: (seatIndex: Int) -> Unit,
    onOpenProfileMemberSheet: () -> Unit,
    onOpenRoomToolsSheet: () -> Unit,
    onClaimLuckyBag: () -> Unit,
    onToggleMute: (isSeated: Boolean) -> Unit,
    onSendChat: (String) -> Unit,
    onOpenLocks: () -> Unit,
    onOpenInvite: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenGifts: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler {
        onLeaveRoom()
    }

    val currentRoom = (roomState as? UiState.Success)?.data
    val bannerAllowed = when (activeGiftBanner?.bannerCategory) {
        "entry" -> currentRoom?.entryAnimationEnabled != false
        "lucky_bag" -> currentRoom?.luckyGiftBannerEnabled != false
        "game_win" -> currentRoom?.gameWinBannerEnabled != false
        else -> currentRoom?.giftBannerEnabled != false
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (roomState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AmberGold)
                }
            }
            is UiState.Error -> {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = roomState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Button(onClick = onLeaveRoom) {
                            Text(stringResource(R.string.back_to_lobby))
                        }
                    }
                }
            }
            is UiState.Success -> {
                val room = roomState.data
                if (room == null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Room ended or unavailable",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Button(onClick = onLeaveRoom) {
                                Text(stringResource(R.string.back_to_lobby))
                            }
                        }
                    }
                } else {
                    val isHost = room.ownerId == currentUserId
                    val seatUids = room.paddedSeatUids()
                    val mySeatIndex = seatUids.indexOfFirst { it == currentUserId }.takeIf { it >= 0 }
                    val isSeated = mySeatIndex != null

                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RoomStageCard(
                            room = room,
                            isHost = isHost,
                            isAdmin = isAdmin,
                            mySeatIndex = mySeatIndex,
                            myProfile = myProfile,
                            myAvatarBitmap = myAvatarBitmap,
                            micThemeBitmap = micThemeBitmap,
                            directoryUsers = directoryUsers,
                            voiceConnectionState = voiceConnectionState,
                            remotePeerBroadcasting = remotePeerBroadcasting,
                            remoteSpeakingUids = remoteSpeakingUids,
                            isMuted = isMuted,
                            onLeaveRoom = onLeaveRoom,
                            onAdminCloseRoom = { onAdminCloseRoom(room.id, room.title) },
                            onMicTileClick = onMicTileClick,
                            onOpenProfileMemberSheet = onOpenProfileMemberSheet,
                            onOpenRoomToolsSheet = onOpenRoomToolsSheet,
                            onClaimLuckyBag = onClaimLuckyBag,
                            onOpenLocks = onOpenLocks,
                            onOpenInvite = onOpenInvite,
                            onOpenGifts = onOpenGifts
                        )

                        RoomChatPanel(
                            messagesState = messagesState,
                            clearedCutoffMs = maxOf(room.chatClearedAtMs, localChatClearedAtMs),
                            isSeated = isSeated,
                            isMuted = isMuted,
                            onToggleMute = { onToggleMute(isSeated) },
                            onSendChat = onSendChat,
                            onOpenGames = onOpenGames,
                            onOpenGifts = onOpenGifts,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = activeGiftBanner != null && bannerAllowed,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp)
        ) {
            activeGiftBanner?.let { banner ->
                val isEntry = banner.entryEffect != null || banner.bannerCategory == "entry"
                val borderCol = if (isEntry) ElectricLavender else AmberGold
                val textCol = if (isEntry) ElectricLavender else AmberGold
                Surface(
                    shape = CircleShape,
                    color = ObsidianNight.copy(alpha = 0.95f),
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .border(2.dp, borderCol, CircleShape)
                        .testTag("gift_banner")
                ) {
                    Text(
                        text = banner.summaryText,
                        style = MaterialTheme.typography.titleSmall,
                        color = textCol,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // Centered 60-65% Room Entry Animation Overlay (keeps header & chat bar clear)
        BoxWithConstraints(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxSize()
                .padding(vertical = 64.dp),
            contentAlignment = Alignment.Center
        ) {
            val maxBoxWidth = maxWidth * 0.65f
            val maxBoxHeight = maxHeight * 0.65f
            AnimatedVisibility(
                visible = activeRoomEntryOverlay != null && currentRoom?.entryAnimationEnabled != false,
                enter = fadeIn(tween(260)) + scaleIn(initialScale = 0.85f, animationSpec = tween(320)),
                exit = fadeOut(tween(280)) + scaleOut(targetScale = 0.92f, animationSpec = tween(260))
            ) {
                activeRoomEntryOverlay?.let { overlay ->
                    RoomEntryCenterOverlayCard(
                        overlay = overlay,
                        modifier = Modifier
                            .width(maxBoxWidth)
                            .heightIn(max = maxBoxHeight)
                            .testTag("room_entry_animation_overlay")
                    )
                }
            }
        }

        // Centered Room Gift Burst Animation Overlay
        AnimatedVisibility(
            visible = activeRoomGiftOverlay != null && currentRoom?.giftAnimationEnabled != false,
            enter = fadeIn(tween(240)) + scaleIn(initialScale = 0.8f, animationSpec = tween(300)),
            exit = fadeOut(tween(280)) + scaleOut(targetScale = 0.9f, animationSpec = tween(240)),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 28.dp)
        ) {
            activeRoomGiftOverlay?.let { giftOverlay ->
                RoomGiftCenterOverlayCard(
                    overlay = giftOverlay,
                    modifier = Modifier.testTag("room_gift_animation_overlay")
                )
            }
        }

        AnimatedVisibility(
            visible = activeRoomEffect != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(16.dp)
        ) {
            activeRoomEffect?.let { eff ->
                Surface(
                    shape = CircleShape,
                    color = ObsidianNight.copy(alpha = 0.88f),
                    modifier = Modifier.border(2.dp, AmberGold, CircleShape)
                ) {
                    Text(
                        text = "${eff.emoji} ${eff.label} ${eff.emoji}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = AmberGold,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RoomEntryCenterOverlayCard(
    overlay: ActiveRoomEntryOverlay,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "entryOverlayPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "entryPulseScale"
    )
    val customAsset = overlay.customEntryAsset

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = ObsidianNight.copy(alpha = 0.86f),
        shadowElevation = 18.dp,
        modifier = modifier
            .scale(pulseScale)
            .border(2.dp, AmberGold, RoundedCornerShape(24.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (customAsset != null) {
                CustomAssetVisual(
                    collection = "custom_entries",
                    assetId = customAsset.id,
                    updatedAtMs = customAsset.updatedAtMs,
                    mimeType = customAsset.mimeType,
                    inlineBase64 = customAsset.inlineBase64,
                    chunkCount = customAsset.chunkCount,
                    animate = true,
                    mutedAudio = false,
                    contentDescription = "${overlay.userName} room entry animation",
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 280.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
            } else {
                val eff = overlay.fallbackEntryEffect
                Text(
                    text = eff?.badgeEmoji ?: "\u2728",
                    fontSize = 68.sp
                )
            }

            Surface(
                shape = CircleShape,
                color = AmberGoldContainer.copy(alpha = 0.9f),
                modifier = Modifier.border(1.dp, AmberGold, CircleShape)
            ) {
                Text(
                    text = "\u2728 ${overlay.userName} arrived!",
                    style = MaterialTheme.typography.titleMedium,
                    color = AmberGold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
private fun RoomGiftCenterOverlayCard(
    overlay: ActiveRoomGiftOverlay,
    modifier: Modifier = Modifier
) {
    val giftPulse = rememberInfiniteTransition(label = "giftOverlayPulse")
    val pulse by giftPulse.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
        label = "giftScale"
    )
    val customGift = overlay.customGiftAsset
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = ObsidianNight.copy(alpha = 0.90f),
        shadowElevation = 18.dp,
        modifier = modifier
            .scale(pulse)
            .border(2.dp, AmberGold, RoundedCornerShape(24.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (customGift != null) {
                CustomAssetVisual(
                    collection = "custom_gifts",
                    assetId = customGift.id,
                    updatedAtMs = customGift.updatedAtMs,
                    mimeType = customGift.mimeType,
                    inlineBase64 = customGift.inlineBase64,
                    chunkCount = customGift.chunkCount,
                    animate = true,
                    contentDescription = overlay.giftName,
                    modifier = Modifier.size(150.dp)
                )
            } else {
                Text(text = overlay.giftEmoji, fontSize = 64.sp)
            }
            Text(
                text = "${overlay.senderName} sent ${overlay.giftName}",
                style = MaterialTheme.typography.titleMedium,
                color = AmberGold,
                textAlign = TextAlign.Center
            )
            Surface(
                shape = CircleShape,
                color = AmberGoldContainer
            ) {
                Text(
                    text = "\uD83E\uDE99 ${formatCoinsCompact(overlay.totalCoins)} coins",
                    style = MaterialTheme.typography.labelLarge,
                    color = AmberGold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun RoomStageCard(
    room: VoiceRoom,
    isHost: Boolean,
    isAdmin: Boolean,
    mySeatIndex: Int?,
    myProfile: UserProfile,
    myAvatarBitmap: ImageBitmap?,
    micThemeBitmap: ImageBitmap?,
    directoryUsers: List<DirectoryUser>,
    voiceConnectionState: VoiceConnectionState,
    remotePeerBroadcasting: Map<String, Boolean>,
    remoteSpeakingUids: Set<String>,
    isMuted: Boolean,
    onLeaveRoom: () -> Unit,
    onAdminCloseRoom: () -> Unit,
    onMicTileClick: (Int) -> Unit,
    onOpenProfileMemberSheet: () -> Unit,
    onOpenRoomToolsSheet: () -> Unit,
    onClaimLuckyBag: () -> Unit,
    onOpenLocks: () -> Unit,
    onOpenInvite: () -> Unit,
    onOpenGifts: () -> Unit
) {
    val micCount = room.effectiveMicCount()
    val seats = room.paddedSeats()
    val seatUids = room.paddedSeatUids()
    val lockedSet = room.lockedSeatIndices()
    val mutedSet = room.mutedSeatIndexSet()
    val isLocalSpeaking = (voiceConnectionState as? VoiceConnectionState.Connected)?.isLocalSpeaking == true && !isMuted
    val directoryByUid = directoryUsers.associateBy { it.userId }
    val micTheme = room.micThemeEnum()
    val themeAccent: Color = when (micTheme) {
        MicThemeOption.DEFAULT -> AmberGold
        MicThemeOption.THEME_TWO -> ElectricLavender
        MicThemeOption.EMERALD_STAGE -> EmeraldLive
        MicThemeOption.ROSE_AURORA -> CoralDanger
        MicThemeOption.GALLERY -> ElectricLavender
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = LoungeCardSurface.copy(alpha = 0.88f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (micTheme == MicThemeOption.DEFAULT) LoungeBorder else themeAccent.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (micTheme == MicThemeOption.GALLERY && micThemeBitmap != null) {
                Image(
                    bitmap = micThemeBitmap,
                    contentDescription = "Room Mic Theme",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        .alpha(0.24f)
                )
            }

            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Top Header: Host - Name, ID, Coins, Live badge, Profile/Member icon, Room Tools icon
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onLeaveRoom,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("leave_room_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_to_lobby),
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Host - ${room.hostName}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = CircleShape,
                                color = EmeraldLiveContainer,
                                modifier = Modifier.border(1.dp, EmeraldLive.copy(alpha = 0.6f), CircleShape)
                            ) {
                                Text(
                                    text = "Live",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldLive,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Text(
                            text = "ID ${room.effectiveHostPublicId()} • ${formatCoinsCompact(myProfile.coins)} coins • ${room.onlineCount} online",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = ObsidianNight.copy(alpha = 0.72f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .border(1.dp, AmberGold.copy(alpha = 0.55f), CircleShape)
                            .clickable(onClick = onOpenProfileMemberSheet)
                            .testTag("room_profile_member_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Groups,
                                contentDescription = "Profile & Members",
                                tint = AmberGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${room.onlineCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberGold
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenRoomToolsSheet,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(ObsidianNight.copy(alpha = 0.72f))
                            .border(1.dp, ElectricLavender.copy(alpha = 0.6f), CircleShape)
                            .testTag("room_tools_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Room Tools",
                            tint = ElectricLavender,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Active PK Bar or Lucky Bag Pill or Announcement ticker
                if (room.pkActive) {
                    val total = (room.pkScoreA + room.pkScoreB).coerceAtLeast(1L)
                    val ratio = if (room.pkScoreA + room.pkScoreB == 0L) 0.5f else room.pkScoreA.toFloat() / total.toFloat()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("⚔\uFE0F Red ${room.pkScoreA}", style = MaterialTheme.typography.labelSmall, color = CoralDanger)
                            Text("Blue ${room.pkScoreB} ⚔\uFE0F", style = MaterialTheme.typography.labelSmall, color = ElectricLavender)
                        }
                        LinearProgressIndicator(
                            progress = { ratio.coerceIn(0.05f, 0.95f) },
                            color = CoralDanger,
                            trackColor = ElectricLavender,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (room.luckyBagRemaining > 0) {
                        Surface(
                            shape = CircleShape,
                            color = AmberGoldContainer,
                            modifier = Modifier
                                .clip(CircleShape)
                                .border(1.dp, AmberGold, CircleShape)
                                .clickable(onClick = onClaimLuckyBag)
                        ) {
                            Text(
                                text = "\uD83C\uDF81 Lucky Bag (${room.luckyBagRemaining})",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberGold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    if (isHost || isAdmin) {
                        OutlinedButton(
                            onClick = onOpenLocks,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("host_locks_button")
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("${stringResource(R.string.seat_locks)} (${lockedSet.size})", style = MaterialTheme.typography.labelSmall)
                        }

                        OutlinedButton(
                            onClick = onOpenInvite,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("host_invite_button")
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.invite_friends), style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    if (isAdmin) {
                        OutlinedButton(
                            onClick = onAdminCloseRoom,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("admin_close_room_button")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Close room", tint = CoralDanger, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Close Room", style = MaterialTheme.typography.labelSmall, color = CoralDanger)
                        }
                    }

                    Button(
                        onClick = onOpenGifts,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = ObsidianNight),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("room_gifts_button")
                    ) {
                        Icon(Icons.Default.CardGiftcard, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.send_gift), style = MaterialTheme.typography.labelSmall)
                    }
                }

                // Mics Grid: No.1 .. No.N (10 default, or 15 / 20 / 30)
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val columns = if (maxWidth >= 320.dp) 5 else 4
                    val rows = (0 until micCount).chunked(columns)
                    val gridModifier = if (micCount > 10) {
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState())
                    } else {
                        Modifier.fillMaxWidth()
                    }
                    Column(
                        modifier = gridModifier,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rows.forEach { rowIndices ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowIndices.forEach { idx ->
                                    val occupantName = seats[idx]
                                    val occupantUid = seatUids[idx]
                                    val isMine = occupantUid.isNotBlank() && mySeatIndex == idx
                                    val isOccupied = occupantName.isNotBlank() && occupantUid.isNotBlank()
                                    val dirMatch = if (occupantUid.isNotBlank()) directoryByUid[occupantUid] else null
                                    val resolvedFrame = when {
                                        isMine -> myProfile.activeFrameEnum()
                                        dirMatch != null -> dirMatch.activeFrameEnum()
                                        else -> AvatarFrame.NONE
                                    }
                                    val resolvedPublicId = when {
                                        isMine -> myProfile.effectivePublicId()
                                        dirMatch != null && dirMatch.publicId.isNotBlank() -> dirMatch.publicId
                                        occupantUid.isNotBlank() -> generateNumericPublicId(occupantUid)
                                        else -> ""
                                    }

                                    val seatIsMuted = if (!isOccupied || idx in lockedSet) {
                                        false
                                    } else if (isMine) {
                                        isMuted || idx in mutedSet
                                    } else {
                                        idx in mutedSet || remotePeerBroadcasting[occupantUid] != true
                                    }
                                    val seatSpeaking = !seatIsMuted && (
                                        (isMine && isLocalSpeaking) ||
                                            (!isMine && occupantUid in remoteSpeakingUids)
                                        )

                                    val resolvedCustomFrameId = when {
                                        isMine -> myProfile.activeCustomFrameId
                                        dirMatch != null -> dirMatch.activeCustomFrameId
                                        else -> ""
                                    }

                                    SeatTile(
                                        index = idx,
                                        occupantName = occupantName,
                                        occupantPublicId = resolvedPublicId,
                                        avatarBitmap = if (isMine) myAvatarBitmap else null,
                                        activeFrame = resolvedFrame,
                                        customFrameId = resolvedCustomFrameId,
                                        animateFrame = room.frameAnimationEnabled,
                                        themeAccent = themeAccent,
                                        isMine = isMine,
                                        isLocked = idx in lockedSet,
                                        isMuted = seatIsMuted,
                                        isSpeaking = seatSpeaking,
                                        onClick = { onMicTileClick(idx) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(columns - rowIndices.size) {
                                    Spacer(modifier = Modifier.weight(1f))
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
private fun SeatTile(
    index: Int,
    occupantName: String,
    occupantPublicId: String,
    avatarBitmap: ImageBitmap?,
    activeFrame: AvatarFrame,
    customFrameId: String,
    animateFrame: Boolean,
    themeAccent: Color,
    isMine: Boolean,
    isLocked: Boolean,
    isMuted: Boolean,
    isSpeaking: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "seatPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    val containerColor = when {
        isLocked -> CoralDangerContainer.copy(alpha = 0.7f)
        isMine -> themeAccent.copy(alpha = 0.18f)
        else -> ObsidianNight.copy(alpha = 0.55f)
    }
    val borderColor = when {
        isSpeaking -> EmeraldLive
        isMine -> themeAccent
        isLocked -> CoralDanger
        occupantName.isNotBlank() && !isMuted -> EmeraldLive.copy(alpha = 0.7f)
        occupantName.isNotBlank() -> CoralDanger.copy(alpha = 0.55f)
        else -> themeAccent.copy(alpha = 0.45f)
    }
    val borderWidth = if (isMine || isSpeaking) 2.dp else 1.dp

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .border(borderWidth, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("seat_tile_$index")
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (!isLocked && occupantName.isNotBlank()) {
                Box(contentAlignment = Alignment.Center) {
                    FramedAvatar(
                        displayName = occupantName,
                        frame = activeFrame,
                        customFrameId = customFrameId,
                        animateFrame = animateFrame,
                        avatarBitmap = avatarBitmap,
                        size = 34.dp,
                        showWings = true,
                        modifier = Modifier.scale(if (isSpeaking) pulseScale else 1f)
                    )
                    if (isMuted) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(CoralDanger)
                                .border(1.dp, ObsidianNight, CircleShape)
                                .testTag("seat_mute_badge_$index")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MicOff,
                                contentDescription = "Muted",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(9.dp)
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (isLocked) CoralDanger.copy(alpha = 0.22f) else LoungeCardSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.Add,
                        contentDescription = if (isLocked) "Locked Mic No.${index + 1}" else "Take Mic No.${index + 1}",
                        tint = if (isLocked) CoralDanger else themeAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = occupantName.ifBlank { "No.${index + 1}" },
                style = MaterialTheme.typography.labelSmall,
                color = if (isMine) themeAccent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )

            Text(
                text = when {
                    isLocked -> "Locked"
                    occupantName.isNotBlank() && isMuted -> "Muted"
                    occupantName.isNotBlank() -> "Mic ON"
                    else -> if (occupantPublicId == OWNER_PUBLIC_ID) "\uD83D\uDC51" else "Open"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = when {
                    isLocked || isMuted -> CoralDanger
                    occupantName.isNotBlank() -> EmeraldLive
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun RoomChatPanel(
    messagesState: UiState<List<RoomMessage>>,
    clearedCutoffMs: Long,
    isSeated: Boolean,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onSendChat: (String) -> Unit,
    onOpenGames: () -> Unit,
    onOpenGifts: () -> Unit,
    modifier: Modifier = Modifier
) {
    var chatInput by rememberSaveable { mutableStateOf("") }
    var selectedChatTab by rememberSaveable { mutableIntStateOf(0) } // 0 = All, 1 = Chat, 2 = Gift
    var showEmojiBar by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val rawMessages = (messagesState as? UiState.Success)?.data.orEmpty()
    val filteredMessages = rawMessages.filter { msg ->
        val tsMillis = msg.createdAt?.toDate()?.time ?: Long.MAX_VALUE
        val afterClear = clearedCutoffMs == 0L || tsMillis >= clearedCutoffMs
        val matchesTab = when (selectedChatTab) {
            1 -> !msg.giftMessage
            2 -> msg.giftMessage
            else -> true
        }
        afterClear && matchesTab
    }

    LaunchedEffect(filteredMessages.size) {
        if (filteredMessages.isNotEmpty()) {
            listState.animateScrollToItem(filteredMessages.lastIndex)
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = LoungeCardSurface.copy(alpha = 0.88f),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 190.dp)
            .border(1.dp, LoungeBorder, RoundedCornerShape(22.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Chat Tabs: All | Chat | Gift
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("All", "Chat", "Gift").forEachIndexed { idx, label ->
                    val selected = selectedChatTab == idx
                    Surface(
                        shape = CircleShape,
                        color = if (selected) AmberGold else ObsidianNight.copy(alpha = 0.6f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(1.dp, if (selected) AmberGold else LoungeBorder, CircleShape)
                            .clickable { selectedChatTab = idx }
                            .testTag("chat_tab_${label.lowercase()}")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) ObsidianNight else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (filteredMessages.isEmpty()) {
                    item {
                        Text(
                            text = "Welcome to the audio room! Say Hi below.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(filteredMessages, key = { it.id.ifBlank { "${it.senderId}_${it.text.hashCode()}" } }) { msg ->
                        val entryEffect = msg.entryEffectEnum()
                        val bg = when {
                            msg.giftMessage -> AmberGoldContainer.copy(alpha = 0.72f)
                            entryEffect != null -> ElectricLavender.copy(alpha = 0.18f)
                            else -> ObsidianNight.copy(alpha = 0.55f)
                        }
                        val borderCol = when {
                            msg.giftMessage -> AmberGold.copy(alpha = 0.65f)
                            entryEffect != null -> ElectricLavender.copy(alpha = 0.65f)
                            else -> LoungeBorder.copy(alpha = 0.5f)
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = bg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, borderCol, RoundedCornerShape(14.dp))
                        ) {
                            val vipPrefix = if (msg.vipSender) "\uD83D\uDC51 " else ""
                            val senderRole = msg.senderRoleEnum()
                            val roleTag = if (senderRole != UserRole.USER) {
                                "[${senderRole.badgeEmoji} ${senderRole.label}] "
                            } else {
                                ""
                            }
                            val timeLabel = formatMessageTime(msg.createdAt)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$vipPrefix$roleTag${msg.senderName}: ${msg.text}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = when {
                                        msg.giftMessage -> AmberGold
                                        entryEffect != null -> ElectricLavender
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 6.dp)
                                )
                                Text(
                                    text = timeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (showEmojiBar) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .background(ObsidianNight.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PartyCatalog.quickEmojis.forEach { emoji ->
                        Text(
                            text = emoji,
                            fontSize = 22.sp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { chatInput += emoji }
                                .padding(4.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (!isMuted && isSeated) EmeraldLiveContainer else ObsidianNight.copy(alpha = 0.7f),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .border(
                            1.dp,
                            if (!isMuted && isSeated) EmeraldLive else LoungeBorder,
                            CircleShape
                        )
                        .clickable(onClick = onToggleMute)
                        .testTag("mute_toggle_button")
                ) {
                    Box(
                        modifier = Modifier.padding(11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (!isMuted && isSeated) Icons.Default.Mic else Icons.Default.MicOff,
                            contentDescription = if (!isMuted && isSeated) {
                                stringResource(R.string.mic_live)
                            } else {
                                stringResource(R.string.mic_muted)
                            },
                            tint = if (!isMuted && isSeated) EmeraldLive else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                IconButton(
                    onClick = { showEmojiBar = !showEmojiBar },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(ObsidianNight.copy(alpha = 0.65f))
                        .border(1.dp, if (showEmojiBar) AmberGold else LoungeBorder, CircleShape)
                        .testTag("chat_emoji_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.EmojiEmotions,
                        contentDescription = "Emoji",
                        tint = AmberGold,
                        modifier = Modifier.size(18.dp)
                    )
                }

                OutlinedTextField(
                    value = chatInput,
                    onValueChange = { if (it.length <= 300) chatInput = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.chat_placeholder),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (chatInput.isNotBlank()) {
                                onSendChat(chatInput)
                                chatInput = ""
                            }
                        }
                    ),
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AmberGold,
                        unfocusedBorderColor = LoungeBorder,
                        focusedContainerColor = ObsidianNight.copy(alpha = 0.55f),
                        unfocusedContainerColor = ObsidianNight.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("room_chat_input")
                )

                Button(
                    onClick = {
                        if (chatInput.isNotBlank()) {
                            onSendChat(chatInput)
                            chatInput = ""
                        }
                    },
                    enabled = chatInput.isNotBlank(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberGold,
                        contentColor = ObsidianNight
                    ),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .size(44.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("send_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(R.string.send_message),
                        modifier = Modifier.size(18.dp)
                    )
                }

                GameBoxButton(
                    onClick = onOpenGames,
                    size = 44.dp,
                    modifier = Modifier.testTag("bottom_room_games_button")
                )

                GiftBoxButton(
                    onClick = onOpenGifts,
                    size = 44.dp,
                    modifier = Modifier.testTag("bottom_gift_box_button")
                )
            }
        }
    }
}

private fun formatMessageTime(ts: Timestamp?): String {
    val date = ts?.toDate() ?: Date()
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
}
