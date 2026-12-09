package com.example.ui.modals

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EventSeat
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.CatGameOutcome
import com.example.data.CatRound
import com.example.data.CatTreat
import com.example.data.CustomGiftAsset
import com.example.data.DiceBetOption
import com.example.data.DirectoryUser
import com.example.data.GameRound
import com.example.data.GiftItem
import com.example.data.GiftRecipient
import com.example.data.PartyCatalog
import com.example.data.PartyGame
import com.example.data.RoomGameOutcome
import com.example.data.RoomMember
import com.example.data.UserRole
import com.example.data.UserSocialStats
import com.example.data.VoiceRoom
import com.example.data.WheelBetOption
import com.example.data.formatCoinsCompact
import com.example.ui.components.CustomAssetVisual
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GiftPickerDialog(
    coins: Long,
    currentUserId: String,
    room: VoiceRoom,
    customGifts: List<CustomGiftAsset> = emptyList(),
    onSendGift: (gift: GiftItem, recipients: List<GiftRecipient>) -> Unit,
    onDismiss: () -> Unit
) {
    val recipients = remember(room.id, room.seats, room.seatUids, room.hostName, room.ownerId, room.invitedNames) {
        buildRoomGiftRecipients(room = room, currentUserId = currentUserId)
    }
    val allGifts = remember(customGifts) {
        PartyCatalog.gifts + customGifts.filter { it.enabled }.map { it.toGiftItem() }
    }
    val customGiftMap = remember(customGifts) { customGifts.associateBy { it.id } }
    var selectedKeys by remember(room.id) { mutableStateOf(emptySet<String>()) }
    var selectedGift by remember(allGifts) { mutableStateOf(allGifts.first()) }

    val selectedRecipients = recipients.filter { it.key in selectedKeys }
    val allSelected = recipients.isNotEmpty() && selectedKeys.size == recipients.size
    val totalCost = if (selectedRecipients.isEmpty()) selectedGift.coins else selectedGift.coins * selectedRecipients.size
    val canSend = selectedRecipients.isNotEmpty() && coins >= totalCost

    Dialog(onDismissRequest = onDismiss) {
        ModalContainer(
            title = "\uD83C\uDF81 Gift Box (\uD83E\uDE99 ${formatCoinsCompact(coins)})",
            onDismiss = onDismiss
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.gift_select_recipients),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (recipients.isNotEmpty()) {
                        Surface(
                            shape = CircleShape,
                            color = if (allSelected) AmberGold else ObsidianNight.copy(alpha = 0.7f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .border(1.dp, AmberGold.copy(alpha = 0.7f), CircleShape)
                                .clickable {
                                    selectedKeys = if (allSelected) emptySet() else recipients.map { it.key }.toSet()
                                }
                                .testTag("gift_select_all_button")
                        ) {
                            Text(
                                text = if (allSelected) {
                                    stringResource(R.string.gift_clear_all)
                                } else {
                                    stringResource(R.string.gift_select_all)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (allSelected) ObsidianNight else AmberGold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 110.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    recipients.forEach { recipient ->
                        val isSelected = recipient.key in selectedKeys
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) AmberGoldContainer else ObsidianNight.copy(alpha = 0.6f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) AmberGold else LoungeBorder,
                                    shape = CircleShape
                                )
                                .clickable {
                                    selectedKeys = if (isSelected) {
                                        selectedKeys - recipient.key
                                    } else {
                                        selectedKeys + recipient.key
                                    }
                                }
                                .testTag("gift_recipient_${recipient.key}")
                        ) {
                            Text(
                                text = "${if (isSelected) "✓ " else ""}${recipient.displayName} • ${recipient.subtitle}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) AmberGold else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "${stringResource(R.string.gift_choose_gift)} (${allGifts.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                val giftRows = allGifts.chunked(3)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    giftRows.forEach { rowGifts ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowGifts.forEach { gift ->
                                val isPicked = selectedGift.id == gift.id
                                val canAffordSingle = coins >= gift.coins
                                val customAsset = if (gift.customAssetId.isNotBlank()) customGiftMap[gift.customAssetId] else null
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = when {
                                        isPicked -> AmberGoldContainer
                                        gift.isLuxury -> ObsidianNight.copy(alpha = 0.78f)
                                        else -> ObsidianNight.copy(alpha = 0.55f)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(14.dp))
                                        .border(
                                            width = if (isPicked) 2.dp else 1.dp,
                                            color = when {
                                                isPicked -> AmberGold
                                                gift.isLuxury -> AmberGold.copy(alpha = 0.45f)
                                                else -> LoungeBorder
                                            },
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable { selectedGift = gift }
                                        .testTag("gift_tile_${gift.id}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        if (customAsset != null) {
                                            CustomAssetVisual(
                                                collection = "custom_gifts",
                                                assetId = customAsset.id,
                                                updatedAtMs = customAsset.updatedAtMs,
                                                mimeType = customAsset.mimeType,
                                                inlineBase64 = customAsset.inlineBase64,
                                                chunkCount = customAsset.chunkCount,
                                                animate = true,
                                                contentDescription = gift.name,
                                                modifier = Modifier.size(32.dp)
                                            )
                                        } else {
                                            Text(text = gift.emoji, fontSize = 24.sp)
                                        }
                                        Text(
                                            text = gift.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${formatCoinsCompact(gift.coins)}c",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (canAffordSingle) AmberGold else CoralDanger
                                        )
                                    }
                                }
                            }
                            repeat(3 - rowGifts.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        onDismiss()
                        onSendGift(selectedGift, selectedRecipients)
                    },
                    enabled = canSend,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberGold,
                        contentColor = ObsidianNight
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("send_selected_gift_button")
                ) {
                    val ctaText = when {
                        selectedRecipients.isEmpty() -> stringResource(R.string.gift_pick_recipient_prompt)
                        coins < totalCost -> "Need ${formatCoinsCompact(totalCost)} coins (${selectedGift.emoji} x${selectedRecipients.size})"
                        else -> "Send ${selectedGift.emoji} ${selectedGift.name} (${selectedRecipients.size}) • ${formatCoinsCompact(totalCost)}c"
                    }
                    Text(
                        text = ctaText,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

private fun buildRoomGiftRecipients(
    room: VoiceRoom,
    currentUserId: String
): List<GiftRecipient> {
    val result = mutableListOf<GiftRecipient>()
    val seenUids = mutableSetOf<String>()
    val seenNames = mutableSetOf<String>()

    val seats = room.paddedSeats()
    val seatUids = room.paddedSeatUids()
    for (idx in 0 until room.effectiveMicCount()) {
        val name = seats[idx].trim()
        val uid = seatUids[idx].trim()
        if (name.isNotEmpty()) {
            val key = if (uid.isNotEmpty()) "uid_$uid" else "seat_${idx}_$name"
            val subtitle = if (uid.isNotEmpty() && uid == currentUserId) {
                "Seat ${idx + 1} (You)"
            } else {
                "Seat ${idx + 1}"
            }
            result.add(GiftRecipient(key = key, uid = uid, displayName = name, subtitle = subtitle))
            if (uid.isNotEmpty()) seenUids.add(uid)
            seenNames.add(name.lowercase())
        }
    }

    val hostName = room.hostName.trim()
    val ownerId = room.ownerId.trim()
    if (hostName.isNotEmpty() &&
        (ownerId.isEmpty() || ownerId !in seenUids) &&
        hostName.lowercase() !in seenNames
    ) {
        result.add(
            GiftRecipient(
                key = "host_${ownerId.ifEmpty { hostName }}",
                uid = ownerId,
                displayName = hostName,
                subtitle = "Host"
            )
        )
        seenNames.add(hostName.lowercase())
    }

    room.invitedNames.forEach { invited ->
        val clean = invited.trim()
        if (clean.isNotEmpty() && clean.lowercase() !in seenNames) {
            result.add(
                GiftRecipient(
                    key = "inv_$clean",
                    uid = "",
                    displayName = clean,
                    subtitle = "Invited"
                )
            )
            seenNames.add(clean.lowercase())
        }
    }

    return result
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoomGamesDialog(
    coins: Long,
    isPlaying: Boolean,
    lastCatOutcome: CatGameOutcome?,
    lastGameOutcome: RoomGameOutcome?,
    catHistory: List<CatRound>,
    gameHistory: List<GameRound>,
    onPlayGreedyCat: (List<CatTreat>, Long) -> Unit,
    onPlayDiceOrWheel: (PartyGame, String, Long, DiceBetOption?, WheelBetOption?) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedGame by rememberSaveable { mutableStateOf(PartyGame.GREEDY_CAT) }
    var selectedStake by rememberSaveable { mutableLongStateOf(50L) }
    var selectedDice by rememberSaveable { mutableStateOf(DiceBetOption.LOW) }
    var selectedWheel by rememberSaveable { mutableStateOf(WheelBetOption.COIN) }

    Dialog(onDismissRequest = onDismiss) {
        ModalContainer(
            title = "\uD83C\uDFAE ${stringResource(R.string.room_games_title)} (\uD83E\uDE99 $coins)",
            onDismiss = onDismiss
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PartyGame.entries.forEach { game ->
                        val active = selectedGame == game
                        Surface(
                            shape = CircleShape,
                            color = if (active) AmberGold else ObsidianNight.copy(alpha = 0.7f),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .border(1.dp, if (active) AmberGold else LoungeBorder, CircleShape)
                                .clickable { selectedGame = game }
                                .testTag("room_game_tab_${game.id}")
                        ) {
                            Text(
                                text = "${game.emoji} ${game.title}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) ObsidianNight else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                if (selectedGame == PartyGame.GREEDY_CAT) {
                    GreedyCatWheelBoard(
                        coins = coins,
                        isPlaying = isPlaying,
                        lastCatOutcome = lastCatOutcome,
                        catHistory = catHistory,
                        onPlayGreedyCat = onPlayGreedyCat
                    )
                } else {
                    Text(
                        text = selectedGame.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    when (selectedGame) {
                        PartyGame.GREEDY_CAT -> Unit
                        PartyGame.LUCKY_DICE -> {
                            val rows = DiceBetOption.entries.chunked(2)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                rows.forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        pair.forEach { opt ->
                                            val active = selectedDice == opt
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = if (active) AmberGoldContainer else ObsidianNight.copy(alpha = 0.6f),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .border(
                                                        if (active) 2.dp else 1.dp,
                                                        if (active) AmberGold else LoungeBorder,
                                                        RoundedCornerShape(14.dp)
                                                    )
                                                    .clickable { selectedDice = opt }
                                                    .testTag("dice_opt_${opt.id}")
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(text = opt.emoji, fontSize = 20.sp)
                                                    Text(
                                                        text = opt.label,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = "${opt.multiplier}x Win",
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
                        PartyGame.TREASURE_SPIN -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                WheelBetOption.entries.forEach { opt ->
                                    val active = selectedWheel == opt
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (active) AmberGoldContainer else ObsidianNight.copy(alpha = 0.6f),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(
                                                if (active) 2.dp else 1.dp,
                                                if (active) AmberGold else LoungeBorder,
                                                RoundedCornerShape(14.dp)
                                            )
                                            .clickable { selectedWheel = opt }
                                            .testTag("wheel_opt_${opt.id}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(text = opt.emoji, fontSize = 22.sp)
                                            Text(
                                                text = opt.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = "${opt.multiplier}x",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AmberGold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        PartyCatalog.catStakes.forEach { stake ->
                            val active = selectedStake == stake
                            Surface(
                                shape = CircleShape,
                                color = if (active) AmberGold else ObsidianNight.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .border(1.dp, if (active) AmberGold else LoungeBorder, CircleShape)
                                    .clickable { selectedStake = stake }
                                    .testTag("game_stake_$stake")
                            ) {
                                Text(
                                    text = "${stake}c",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) ObsidianNight else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            when (selectedGame) {
                                PartyGame.GREEDY_CAT -> Unit
                                PartyGame.LUCKY_DICE -> onPlayDiceOrWheel(
                                    PartyGame.LUCKY_DICE,
                                    selectedDice.label,
                                    selectedStake,
                                    selectedDice,
                                    null
                                )
                                PartyGame.TREASURE_SPIN -> onPlayDiceOrWheel(
                                    PartyGame.TREASURE_SPIN,
                                    selectedWheel.label,
                                    selectedStake,
                                    null,
                                    selectedWheel
                                )
                            }
                        },
                        enabled = !isPlaying && coins >= selectedStake,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberGold,
                            contentColor = ObsidianNight
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("play_room_game_button")
                    ) {
                        if (isPlaying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = ObsidianNight,
                                strokeWidth = 2.dp
                            )
                        } else {
                            val cta = if (coins < selectedStake) {
                                "Need $selectedStake coins"
                            } else when (selectedGame) {
                                PartyGame.GREEDY_CAT -> ""
                                PartyGame.LUCKY_DICE -> "Roll Dice • ${selectedDice.label} (${selectedStake}c)"
                                PartyGame.TREASURE_SPIN -> "Spin Wheel • ${selectedWheel.label} (${selectedStake}c)"
                            }
                            Text(text = cta, style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    if (lastGameOutcome != null && lastGameOutcome.game == selectedGame) {
                        val containerCol = when (lastGameOutcome.outcomeType) {
                            "win" -> EmeraldLiveContainer
                            "partial" -> AmberGoldContainer
                            else -> CoralDangerContainer
                        }
                        val borderCol = when (lastGameOutcome.outcomeType) {
                            "win" -> EmeraldLive
                            "partial" -> AmberGold
                            else -> CoralDanger
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = containerCol,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, borderCol, RoundedCornerShape(14.dp))
                        ) {
                            val summary = when (lastGameOutcome.outcomeType) {
                                "win" -> "${lastGameOutcome.resultLabel} • Won +${lastGameOutcome.payoutCoins}c (Net +${lastGameOutcome.netCoins}c)!"
                                "partial" -> "${lastGameOutcome.resultLabel} • Returned +${lastGameOutcome.payoutCoins}c (Net ${lastGameOutcome.netCoins}c)"
                                else -> "${lastGameOutcome.resultLabel} • Lost -${lastGameOutcome.stakeCoins}c"
                            }
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    val filteredGameHistory = gameHistory.filter { it.gameId == selectedGame.id }
                    if (filteredGameHistory.isNotEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Recent Room Rounds",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            filteredGameHistory.take(3).forEach { round ->
                                val status = when (round.outcomeType) {
                                    "win" -> "+${round.payoutCoins}c Win"
                                    "partial" -> "+${round.payoutCoins}c Return"
                                    else -> "Lost -${round.stakeCoins}c"
                                }
                                Text(
                                    text = "${round.choiceLabel} (${round.stakeCoins}c) • ${round.resultLabel} • $status",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = when (round.outcomeType) {
                                        "win" -> EmeraldLive
                                        "partial" -> AmberGold
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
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
fun UserProfileInspectDialog(
    targetUser: DirectoryUser,
    isSelf: Boolean,
    isHostOrAdmin: Boolean,
    seatIndex: Int,
    avatarBitmap: ImageBitmap?,
    socialStats: UserSocialStats,
    onToggleFollow: () -> Unit,
    onToggleFriend: () -> Unit,
    onOpenGiftForUser: () -> Unit,
    onMessageUser: (DirectoryUser) -> Unit,
    onVacateOrRemoveSeat: () -> Unit,
    onDismiss: () -> Unit
) {
    val role = targetUser.roleEnum()
    val entry = targetUser.activeEntryEnum()

    Dialog(onDismissRequest = onDismiss) {
        ModalContainer(
            title = if (isSelf) "My Room ID Card" else "Speaker ID Card",
            onDismiss = onDismiss
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("user_inspect_dialog"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FramedAvatar(
                    displayName = targetUser.displayName,
                    frame = targetUser.activeFrameEnum(),
                    customFrameId = targetUser.activeCustomFrameId,
                    avatarBitmap = avatarBitmap,
                    size = 76.dp,
                    showWings = true
                )

                Text(
                    text = targetUser.displayName + if (isSelf) " (You)" else "",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PublicIdPill(publicId = targetUser.publicId)
                    if (role != UserRole.USER) {
                        Surface(
                            shape = CircleShape,
                            color = ElectricLavender.copy(alpha = 0.2f),
                            modifier = Modifier.border(1.dp, ElectricLavender.copy(alpha = 0.55f), CircleShape)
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
                        text = "Entry: ${entry.badgeEmoji} ${entry.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberGold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }

                // Live Stats: Gifting, Friends, Followers
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InspectStatCard(
                        emoji = "\uD83C\uDF81",
                        value = socialStats.giftingCoins.toString(),
                        label = "Gifting",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("inspect_gifting_count")
                    )
                    InspectStatCard(
                        emoji = "\uD83E\uDD1D",
                        value = socialStats.friendsCount.toString(),
                        label = "Friends",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("inspect_friends_count")
                    )
                    InspectStatCard(
                        emoji = "\u2B50",
                        value = socialStats.followersCount.toString(),
                        label = "Followers",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("inspect_followers_count")
                    )
                }

                if (!isSelf) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onToggleFollow,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (socialStats.isFollowing) EmeraldLiveContainer else AmberGold,
                                contentColor = if (socialStats.isFollowing) EmeraldLive else ObsidianNight
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("inspect_follow_button")
                        ) {
                            Icon(
                                imageVector = if (socialStats.isFollowing) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(if (socialStats.isFollowing) "Following" else "Follow")
                        }

                        OutlinedButton(
                            onClick = onToggleFriend,
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("inspect_friend_button")
                        ) {
                            Icon(
                                imageVector = if (socialStats.isFriend) Icons.Default.Check else Icons.Default.PersonAdd,
                                contentDescription = null,
                                tint = if (socialStats.isFriend) EmeraldLive else AmberGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (socialStats.isFriend) "Friends ✓" else "Add Friend",
                                color = if (socialStats.isFriend) EmeraldLive else AmberGold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onOpenGiftForUser()
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("inspect_send_gift_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CardGiftcard,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Send Gift", color = AmberGold)
                        }

                        Button(
                            onClick = {
                                onDismiss()
                                onMessageUser(targetUser)
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricLavender,
                                contentColor = ObsidianNight
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("inspect_message_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Chat,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Message")
                        }
                    }

                    if (isHostOrAdmin && seatIndex >= 0) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onVacateOrRemoveSeat()
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("inspect_remove_seat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PersonRemove,
                                contentDescription = null,
                                tint = CoralDanger,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Remove from Seat ${seatIndex + 1}", color = CoralDanger)
                        }
                    }
                } else if (seatIndex >= 0) {
                    Button(
                        onClick = {
                            onDismiss()
                            onVacateOrRemoveSeat()
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LoungeCardElevated,
                            contentColor = AmberGold
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .minimumInteractiveComponentSize()
                            .border(1.dp, AmberGold.copy(alpha = 0.6f), CircleShape)
                            .testTag("inspect_vacate_seat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.EventSeat,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Step Down from Seat ${seatIndex + 1}")
                    }
                }
            }
        }
    }
}

@Composable
private fun InspectStatCard(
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

@Composable
fun SeatLocksDialog(
    room: VoiceRoom,
    onToggleLock: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val locked = room.lockedSeatIndices()
    Dialog(onDismissRequest = onDismiss) {
        ModalContainer(
            title = "Seat Lock Controls (${room.effectiveMicCount()} Mics)",
            onDismiss = onDismiss
        ) {
            val cols = if (room.effectiveMicCount() >= 15) 5 else 4
            val rows = (0 until room.effectiveMicCount()).chunked(cols)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rows.forEach { rowIndices ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowIndices.forEach { idx ->
                            val isLocked = idx in locked
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isLocked) AmberGoldContainer else ObsidianNight.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        if (isLocked) 2.dp else 1.dp,
                                        if (isLocked) AmberGold else LoungeBorder,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onToggleLock(idx) }
                                    .testTag("lock_toggle_seat_$idx")
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                        contentDescription = "Toggle seat ${idx + 1}",
                                        tint = if (isLocked) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Seat ${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InviteDialog(
    invitedNames: List<String>,
    targetSeatIndex: Int? = null,
    roomMembers: List<RoomMember> = emptyList(),
    onInviteFriend: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var customName by rememberSaveable { mutableStateOf("") }
    val title = if (targetSeatIndex != null) {
        "Invite to Mic No.${targetSeatIndex + 1}"
    } else {
        "Invite to Stage"
    }
    val suggestedNames = (roomMembers.map { it.displayName } + PartyCatalog.starterFriendSuggestions)
        .filter { it.isNotBlank() }
        .distinct()

    Dialog(onDismissRequest = onDismiss) {
        ModalContainer(
            title = title,
            onDismiss = onDismiss
        ) {
            Text(
                text = if (targetSeatIndex != null) {
                    "Invite a listener or friend onto Mic No.${targetSeatIndex + 1}:"
                } else {
                    "Tap a friend or enter a name to send a stage invite:"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                suggestedNames.forEach { friend ->
                    val alreadyInvited = friend in invitedNames
                    AssistChip(
                        onClick = { if (!alreadyInvited) onInviteFriend(friend) },
                        label = { Text(if (alreadyInvited) "$friend ✓" else "+ $friend") }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = customName,
                    onValueChange = { if (it.length <= 30) customName = it },
                    placeholder = { Text("Friend name...") },
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (customName.isNotBlank()) {
                            onInviteFriend(customName)
                            customName = ""
                        }
                    },
                    enabled = customName.isNotBlank(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberGold,
                        contentColor = ObsidianNight
                    ),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Invite")
                }
            }
        }
    }
}

@Composable
internal fun ModalContainer(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = LoungeCardSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, LoungeBorder, RoundedCornerShape(24.dp))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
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
            content()
        }
    }
}
