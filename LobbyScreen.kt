package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.RoomCategory
import com.example.data.UiState
import com.example.data.VoiceRoom
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldContainer
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.LoungeBorder
import com.example.ui.theme.LoungeCardElevated
import com.example.ui.theme.LoungeCardSurface
import com.example.ui.theme.MidnightPlum
import com.example.ui.theme.ObsidianNight

@Composable
fun LobbyScreen(
    currentUserId: String,
    roomsState: UiState<List<VoiceRoom>>,
    onCreateAndHostRoom: (String, RoomCategory) -> Unit,
    onEnterRoom: (roomId: String, asHost: Boolean) -> Unit,
    messagesContent: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedHomeTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Hot, 1 = Mine, 2 = Message
    var newRoomTitle by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf(RoomCategory.MUSIC_CHAT) }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TabRow(
            selectedTabIndex = selectedHomeTab,
            containerColor = LoungeCardSurface.copy(alpha = 0.85f),
            contentColor = AmberGold,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedHomeTab]),
                    color = AmberGold
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, LoungeBorder, RoundedCornerShape(16.dp))
        ) {
            listOf("Hot", "Mine", "Message").forEachIndexed { idx, label ->
                Tab(
                    selected = selectedHomeTab == idx,
                    onClick = { selectedHomeTab = idx },
                    text = {
                        Text(
                            text = label,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selectedHomeTab == idx) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    modifier = Modifier.testTag("home_tab_${label.lowercase()}")
                )
            }
        }

        if (selectedHomeTab == 2) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                messagesContent()
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (selectedHomeTab == 0) {
                    item {
                        LobbyHeroBanner()
                    }
                }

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
                                text = "Start a Live Room",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            OutlinedTextField(
                                value = newRoomTitle,
                                onValueChange = { if (it.length <= 60) newRoomTitle = it },
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.create_room_hint),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = AmberGold,
                                    unfocusedBorderColor = LoungeBorder,
                                    focusedContainerColor = ObsidianNight.copy(alpha = 0.5f),
                                    unfocusedContainerColor = ObsidianNight.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("new_room_title_input")
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RoomCategory.entries.forEach { category ->
                                    val isSelected = selectedCategory == category
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { selectedCategory = category },
                                        label = {
                                            Text(
                                                text = category.label,
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = when (category) {
                                                    RoomCategory.MUSIC_CHAT -> Icons.Default.Headphones
                                                    RoomCategory.PARTY_GAMES -> Icons.Default.SportsEsports
                                                    RoomCategory.TALK -> Icons.Default.Mic
                                                },
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = AmberGoldContainer,
                                            selectedLabelColor = AmberGold,
                                            selectedLeadingIconColor = AmberGold,
                                            containerColor = ObsidianNight.copy(alpha = 0.4f),
                                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = isSelected,
                                            borderColor = LoungeBorder,
                                            selectedBorderColor = AmberGold
                                        )
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    if (newRoomTitle.isNotBlank()) {
                                        val titleToCreate = newRoomTitle
                                        newRoomTitle = ""
                                        onCreateAndHostRoom(titleToCreate, selectedCategory)
                                    }
                                },
                                enabled = newRoomTitle.isNotBlank(),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AmberGold,
                                    contentColor = ObsidianNight
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("start_room_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.start_room),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }

                item {
                    val displayedCount = (roomsState as? UiState.Success)?.data
                        ?.count { selectedHomeTab == 0 || it.ownerId == currentUserId } ?: 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (selectedHomeTab == 1) "My Voice Rooms" else stringResource(R.string.voice_lobby_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (roomsState is UiState.Success) {
                            Text(
                                text = "$displayedCount live",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldLive
                            )
                        }
                    }
                }

                when (roomsState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = AmberGold)
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = roomsState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }
                    is UiState.Success -> {
                        val rooms = roomsState.data.filter {
                            selectedHomeTab == 0 || it.ownerId == currentUserId
                        }
                        if (rooms.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = LoungeCardSurface.copy(alpha = 0.7f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, LoungeBorder, RoundedCornerShape(20.dp))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(28.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Mic,
                                            contentDescription = null,
                                            tint = AmberGold,
                                            modifier = Modifier.size(36.dp)
                                        )
                                        Text(
                                            text = if (selectedHomeTab == 1) "You haven't created a room yet" else "No voice rooms active yet",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Start a room above to invite friends onto the 10-seat stage.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(rooms, key = { it.id }) { room ->
                                RoomCard(
                                    room = room,
                                    onHostClick = { onEnterRoom(room.id, true) },
                                    onJoinClick = { onEnterRoom(room.id, false) }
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
private fun LobbyHeroBanner() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(142.dp)
            .clip(RoundedCornerShape(22.dp))
            .border(1.dp, LoungeBorder, RoundedCornerShape(22.dp))
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_lobby_banner),
            contentDescription = stringResource(R.string.voice_lobby_title),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            MidnightPlum.copy(alpha = 0.92f),
                            MidnightPlum.copy(alpha = 0.55f),
                            Color.Transparent
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = CircleShape,
                color = ObsidianNight.copy(alpha = 0.7f),
                modifier = Modifier.border(1.dp, EmeraldLive.copy(alpha = 0.5f), CircleShape)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(EmeraldLive)
                    )
                    Text(
                        text = "WebRTC Audio Live",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Column {
                Text(
                    text = "Drop Into a Voice Lounge",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "10-seat stage • Live gifts • Enter any room to play games",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RoomCard(
    room: VoiceRoom,
    onHostClick: () -> Unit,
    onJoinClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = LoungeCardElevated.copy(alpha = 0.72f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, LoungeBorder, RoundedCornerShape(18.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, AmberGold.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_lobby_banner),
                    contentDescription = room.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (room.roomLocked) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ObsidianNight.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Locked",
                            tint = CoralDanger,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = room.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${room.hostName} • ID ${room.effectiveHostPublicId()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = null,
                        tint = EmeraldLive,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${room.onlineCount} online",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldLive
                    )
                    Surface(
                        shape = CircleShape,
                        color = ObsidianNight.copy(alpha = 0.55f)
                    ) {
                        Text(
                            text = "${room.effectiveMicCount()} Mics",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    if (room.memberFee > 0L) {
                        Text(
                            text = "${room.memberFee}c",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGold
                        )
                    }
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.End
            ) {
                Button(
                    onClick = onJoinClick,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberGold,
                        contentColor = ObsidianNight
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("join_room_${room.id}")
                ) {
                    Text(
                        text = stringResource(R.string.join_room),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                OutlinedButton(
                    onClick = onHostClick,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier
                        .testTag("host_room_${room.id}")
                ) {
                    Text(
                        text = stringResource(R.string.host_room),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}
