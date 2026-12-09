package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DirectoryUser
import com.example.data.DmMessage
import com.example.data.DmThread
import com.example.data.OWNER_PUBLIC_ID
import com.example.data.UiState
import com.example.data.UserRole
import com.example.ui.components.FramedAvatar
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldContainer
import com.example.ui.theme.ElectricLavender
import com.example.ui.theme.LoungeBorder
import com.example.ui.theme.LoungeCardElevated
import com.example.ui.theme.LoungeCardSurface
import com.example.ui.theme.ObsidianNight

@Composable
fun MessagesScreen(
    currentUserId: String,
    directoryState: UiState<List<DirectoryUser>>,
    threadsState: UiState<List<DmThread>>,
    activeTarget: DirectoryUser?,
    activeMessagesState: UiState<List<DmMessage>>,
    onOpenDmWithUser: (DirectoryUser) -> Unit,
    onOpenDmFromThread: (DmThread) -> Unit,
    onCloseDmThread: () -> Unit,
    onSendDirectMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (activeTarget != null) {
        DmConversationScreen(
            currentUserId = currentUserId,
            targetUser = activeTarget,
            messagesState = activeMessagesState,
            onBack = onCloseDmThread,
            onSend = onSendDirectMessage,
            modifier = modifier
        )
        return
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    val allDirectoryUsers = (directoryState as? UiState.Success)?.data.orEmpty()
    val query = searchQuery.trim().lowercase()
    val candidates = remember(allDirectoryUsers, query, currentUserId) {
        allDirectoryUsers
            .filter { it.userId != currentUserId }
            .filter { user ->
                query.isEmpty() ||
                    user.publicId.lowercase().contains(query) ||
                    user.displayName.lowercase().contains(query) ||
                    user.roleEnum().label.lowercase().contains(query)
            }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = LoungeCardSurface.copy(alpha = 0.88f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, LoungeBorder, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.messages_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = AmberGold
                    )
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.messages_search_hint),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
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
                            unfocusedBorderColor = LoungeBorder,
                            focusedContainerColor = ObsidianNight.copy(alpha = 0.55f),
                            unfocusedContainerColor = ObsidianNight.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("messages_search_input")
                    )
                }
            }
        }

        val allThreads = (threadsState as? UiState.Success)?.data.orEmpty()
        if (searchQuery.isBlank() && allThreads.isNotEmpty()) {
            item {
                Text(
                    text = "Recent Chats",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            items(allThreads, key = { it.threadId }) { thread ->
                val otherName = thread.otherDisplayName(currentUserId)
                val otherPublicId = thread.otherPublicId(currentUserId)
                val otherFrame = thread.otherFrame(currentUserId)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = LoungeCardElevated.copy(alpha = 0.78f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, LoungeBorder, RoundedCornerShape(16.dp))
                        .clickable { onOpenDmFromThread(thread) }
                        .testTag("dm_thread_${thread.threadId}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FramedAvatar(
                            displayName = otherName,
                            frame = otherFrame,
                            size = 44.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = otherName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (otherPublicId.isNotBlank()) {
                                    PublicIdPill(publicId = otherPublicId)
                                }
                            }
                            Text(
                                text = thread.lastMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChatBubbleOutline,
                            contentDescription = "Open chat",
                            tint = AmberGold,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = if (searchQuery.isBlank()) "All App Users (Tap to Message)" else "Search Results",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        when (directoryState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = AmberGold)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(
                        text = directoryState.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
            is UiState.Success -> {
                if (candidates.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = LoungeCardSurface.copy(alpha = 0.7f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, LoungeBorder, RoundedCornerShape(16.dp))
                        ) {
                            Text(
                                text = "No matching users found yet. Invite friends to sign in to get their ID numbers and message directly!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(candidates, key = { it.userId }) { user ->
                        val role = user.roleEnum()
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = LoungeCardSurface.copy(alpha = 0.8f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.dp, LoungeBorder, RoundedCornerShape(16.dp))
                                .clickable { onOpenDmWithUser(user) }
                                .testTag("dm_user_${user.userId}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                FramedAvatar(
                                    displayName = user.displayName,
                                    frame = user.activeFrameEnum(),
                                    customFrameId = user.activeCustomFrameId,
                                    size = 44.dp
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = user.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        PublicIdPill(publicId = user.publicId)
                                    }
                                    if (role != UserRole.USER) {
                                        Text(
                                            text = "${role.badgeEmoji} ${role.label}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ElectricLavender
                                        )
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = AmberGoldContainer
                                ) {
                                    Text(
                                        text = "Message",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AmberGold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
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

@Composable
private fun DmConversationScreen(
    currentUserId: String,
    targetUser: DirectoryUser,
    messagesState: UiState<List<DmMessage>>,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var input by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = LoungeCardSurface.copy(alpha = 0.9f),
        modifier = modifier
            .fillMaxSize()
            .border(1.dp, LoungeBorder, RoundedCornerShape(22.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dm_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Messages",
                        tint = AmberGold
                    )
                }
                FramedAvatar(
                    displayName = targetUser.displayName,
                    frame = targetUser.activeFrameEnum(),
                    customFrameId = targetUser.activeCustomFrameId,
                    size = 40.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = targetUser.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        PublicIdPill(publicId = targetUser.publicId)
                    }
                    val role = targetUser.roleEnum()
                    if (role != UserRole.USER) {
                        Text(
                            text = "${role.badgeEmoji} ${role.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricLavender
                        )
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        Text(
                            text = "Start a private conversation with ${targetUser.displayName}!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                } else {
                    items(messages, key = { it.id.ifBlank { "${it.senderId}_${it.text.hashCode()}" } }) { msg ->
                        val isMine = msg.senderId == currentUserId
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isMine) AmberGoldContainer else ObsidianNight.copy(alpha = 0.7f),
                                modifier = Modifier.border(
                                    1.dp,
                                    if (isMine) AmberGold.copy(alpha = 0.6f) else LoungeBorder,
                                    RoundedCornerShape(16.dp)
                                )
                            ) {
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isMine) AmberGold else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { if (it.length <= 500) input = it },
                    placeholder = { Text(stringResource(R.string.dm_placeholder)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (input.isNotBlank()) {
                                onSend(input)
                                input = ""
                            }
                        }
                    ),
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AmberGold,
                        unfocusedBorderColor = LoungeBorder,
                        focusedContainerColor = ObsidianNight.copy(alpha = 0.55f),
                        unfocusedContainerColor = ObsidianNight.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dm_message_input")
                )

                Button(
                    onClick = {
                        if (input.isNotBlank()) {
                            onSend(input)
                            input = ""
                        }
                    },
                    enabled = input.isNotBlank(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberGold,
                        contentColor = ObsidianNight
                    ),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .size(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("dm_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(R.string.send_message),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun PublicIdPill(
    publicId: String,
    modifier: Modifier = Modifier
) {
    val isOwnerId = publicId.equals(OWNER_PUBLIC_ID, ignoreCase = true)
    Surface(
        shape = CircleShape,
        color = if (isOwnerId) AmberGold else ObsidianNight.copy(alpha = 0.7f),
        modifier = modifier.border(
            1.dp,
            if (isOwnerId) AmberGold else LoungeBorder,
            CircleShape
        )
    ) {
        Text(
            text = if (isOwnerId) "\uD83D\uDC51 ID: OWNER" else "ID: $publicId",
            style = MaterialTheme.typography.labelSmall,
            color = if (isOwnerId) ObsidianNight else AmberGold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}
