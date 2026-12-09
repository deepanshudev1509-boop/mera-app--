package com.example.ui

import android.net.Uri
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.MusicPlayerState
import com.example.audio.RoomMusicPlayer
import com.example.audio.RoomSoundEffects
import com.example.audio.VoiceConnectionState
import com.example.audio.WebRtcVoiceManager
import com.example.data.ADMIN_EMAIL
import com.example.data.ActiveRoomEntryOverlay
import com.example.data.ActiveRoomGiftOverlay
import com.example.data.AppShareConfig
import com.example.data.AvatarFrame
import com.example.data.CatGameOutcome
import com.example.data.CatRound
import com.example.data.CatTreat
import com.example.data.CustomEntryAsset
import com.example.data.CustomFrameAsset
import com.example.data.CustomGiftAsset
import com.example.data.DiceBetOption
import com.example.data.DirectoryUser
import com.example.data.DmMessage
import com.example.data.DmThread
import com.example.data.EntryEffect
import com.example.data.GameRound
import com.example.data.GiftBannerEvent
import com.example.data.GiftItem
import com.example.data.GiftRecipient
import com.example.data.InsufficientCoinsException
import com.example.data.MicThemeOption
import com.example.data.OWNER_PUBLIC_ID
import com.example.data.OwnerCustomAssetRepository
import com.example.data.PartyGame
import com.example.data.PreparedCustomMedia
import com.example.data.ProfileAvatarStore
import com.example.data.RoomCategory
import com.example.data.RoomEffectType
import com.example.data.RoomGameOutcome
import com.example.data.RoomMember
import com.example.data.RoomMessage
import com.example.data.SeatActionResult
import com.example.data.UiState
import com.example.data.UniqueIdRecord
import com.example.data.UniqueIdType
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.data.UserSocialStats
import com.example.data.VoicePartyRepository
import com.example.data.VoiceRoom
import com.example.data.WheelBetOption
import com.example.data.formatCoinsCompact
import com.example.data.generateNumericPublicId
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class VoicePartyViewModel(
    private val repository: VoicePartyRepository,
    val customAssetRepo: OwnerCustomAssetRepository,
    private val voiceManager: WebRtcVoiceManager,
    private val avatarStore: ProfileAvatarStore,
    private val currentUserId: String,
    defaultDisplayName: String,
    private val currentUserEmail: String,
    isEmailVerified: Boolean
) : ViewModel() {

    val isOwnerAccount: Boolean =
        currentUserEmail.equals(ADMIN_EMAIL, ignoreCase = true) && isEmailVerified

    private val _selectedRoomId = MutableStateFlow<String?>(null)
    val selectedRoomId: StateFlow<String?> = _selectedRoomId.asStateFlow()

    private val _activeDmTarget = MutableStateFlow<DirectoryUser?>(null)
    val activeDmTarget: StateFlow<DirectoryUser?> = _activeDmTarget.asStateFlow()

    private val _inspectedUser = MutableStateFlow<DirectoryUser?>(null)
    val inspectedUser: StateFlow<DirectoryUser?> = _inspectedUser.asStateFlow()

    private val _profileAvatar = MutableStateFlow<ImageBitmap?>(null)
    val profileAvatar: StateFlow<ImageBitmap?> = _profileAvatar.asStateFlow()

    private val _micThemeBitmap = MutableStateFlow<ImageBitmap?>(null)
    val micThemeBitmap: StateFlow<ImageBitmap?> = _micThemeBitmap.asStateFlow()

    private val _activeRoomEffect = MutableStateFlow<RoomEffectType?>(null)
    val activeRoomEffect: StateFlow<RoomEffectType?> = _activeRoomEffect.asStateFlow()

    private val _localChatClearedAtMs = MutableStateFlow(0L)
    val localChatClearedAtMs: StateFlow<Long> = _localChatClearedAtMs.asStateFlow()

    private val _isMuted = MutableStateFlow(true)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _statusBanner = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val statusBanner: SharedFlow<String> = _statusBanner.asSharedFlow()

    private val _activeGiftBanner = MutableStateFlow<GiftBannerEvent?>(null)
    val activeGiftBanner: StateFlow<GiftBannerEvent?> = _activeGiftBanner.asStateFlow()

    private val _activeRoomEntryOverlay = MutableStateFlow<ActiveRoomEntryOverlay?>(null)
    val activeRoomEntryOverlay: StateFlow<ActiveRoomEntryOverlay?> = _activeRoomEntryOverlay.asStateFlow()

    private val _activeRoomGiftOverlay = MutableStateFlow<ActiveRoomGiftOverlay?>(null)
    val activeRoomGiftOverlay: StateFlow<ActiveRoomGiftOverlay?> = _activeRoomGiftOverlay.asStateFlow()

    private val _lastCatOutcome = MutableStateFlow<CatGameOutcome?>(null)
    val lastCatOutcome: StateFlow<CatGameOutcome?> = _lastCatOutcome.asStateFlow()

    private val _lastGameOutcome = MutableStateFlow<RoomGameOutcome?>(null)
    val lastGameOutcome: StateFlow<RoomGameOutcome?> = _lastGameOutcome.asStateFlow()

    private val _isGamePlaying = MutableStateFlow(false)
    val isGamePlaying: StateFlow<Boolean> = _isGamePlaying.asStateFlow()

    private val giftQueue = ArrayDeque<GiftBannerEvent>()
    private var isPlayingGiftBanner = false
    private val entryOverlayQueue = ArrayDeque<ActiveRoomEntryOverlay>()
    private var isPlayingEntryOverlay = false
    private val giftOverlayQueue = ArrayDeque<ActiveRoomGiftOverlay>()
    private var isPlayingGiftOverlay = false
    private val seenEventMessageIds = mutableSetOf<String>()

    private val musicPlayer = RoomMusicPlayer()
    val musicPlayerState: StateFlow<MusicPlayerState> = musicPlayer.state

    val customFrames: StateFlow<List<CustomFrameAsset>> = customAssetRepo.observeCustomFrames()
        .catch { error ->
            unwrapAndRethrowIfPureCancellation(error, "customFrames")
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val customGifts: StateFlow<List<CustomGiftAsset>> = customAssetRepo.observeCustomGifts()
        .catch { error ->
            unwrapAndRethrowIfPureCancellation(error, "customGifts")
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val customEntries: StateFlow<List<CustomEntryAsset>> = customAssetRepo.observeCustomEntries()
        .catch { error ->
            unwrapAndRethrowIfPureCancellation(error, "customEntries")
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val uniqueIds: StateFlow<List<UniqueIdRecord>> = customAssetRepo.observeUniqueIds()
        .catch { error ->
            unwrapAndRethrowIfPureCancellation(error, "uniqueIds")
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val voiceConnectionState: StateFlow<VoiceConnectionState> = voiceManager.connectionState
    val remotePeerBroadcasting: StateFlow<Map<String, Boolean>> = voiceManager.remotePeerBroadcasting
    val remoteSpeakingUids: StateFlow<Set<String>> = voiceManager.remoteSpeakingUids

    private val starterEntry = EntryEffect.starterEntryForUid(currentUserId)

    private val initialProfile = UserProfile(
        userId = currentUserId,
        publicId = if (isOwnerAccount) OWNER_PUBLIC_ID else generateNumericPublicId(currentUserId),
        displayName = defaultDisplayName.ifBlank { "Aarav" },
        email = currentUserEmail,
        role = if (isOwnerAccount) UserRole.OWNER.id else UserRole.USER.id,
        activeFrame = if (isOwnerAccount) AvatarFrame.OWNER_FRAME.id else AvatarFrame.NONE.id,
        unlockedFrames = if (isOwnerAccount) AvatarFrame.unlockableFrameIds() else emptyList(),
        activeEntry = if (isOwnerAccount) EntryEffect.OWNER_IMPERIAL.id else starterEntry.id,
        unlockedEntries = if (isOwnerAccount) EntryEffect.allEntryIds() else listOf(starterEntry.id)
    )

    val userProfile: StateFlow<UserProfile> = repository.observeUserProfile(currentUserId)
        .map {
            val resolved = it ?: initialProfile
            if (resolved.banned && !isOwnerAccount) {
                leaveCurrentRoom()
            }
            resolved
        }
        .catch { error ->
            unwrapAndRethrowIfPureCancellation(error, "userProfile")
            emit(initialProfile)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = initialProfile
        )

    val isAdmin: StateFlow<Boolean> = userProfile
        .map { profile ->
            isOwnerAccount || (!profile.banned && profile.roleEnum().canAccessAdminCenter())
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = isOwnerAccount
        )

    val isSuperAdminOrOwner: StateFlow<Boolean> = userProfile
        .map { profile ->
            val role = profile.roleEnum()
            isOwnerAccount || (!profile.banned && (role == UserRole.OWNER || role == UserRole.SUPER_ADMIN))
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = isOwnerAccount
        )

    val mySocialStats: StateFlow<UserSocialStats> = repository.observeUserSocialStats(currentUserId)
        .catch { error ->
            unwrapAndRethrowIfPureCancellation(error, "mySocialStats")
            emit(UserSocialStats())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UserSocialStats()
        )

    val inspectedUserSocialStats: StateFlow<UserSocialStats> = _inspectedUser
        .flatMapLatest { target ->
            if (target == null || target.userId.isBlank()) {
                flowOf(UserSocialStats())
            } else {
                repository.observeUserSocialStats(target.userId)
                    .catch { error ->
                        unwrapAndRethrowIfPureCancellation(error, "inspectedStats")
                        emit(UserSocialStats())
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UserSocialStats()
        )

    val appShareConfig: StateFlow<AppShareConfig> = repository.observeAppShareConfig()
        .catch { error ->
            unwrapAndRethrowIfPureCancellation(error, "appShareConfig")
            emit(AppShareConfig())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = AppShareConfig()
        )

    val adminUsersState: StateFlow<UiState<List<UserProfile>>> = isAdmin
        .flatMapLatest { allowed ->
            if (!allowed) {
                flowOf<UiState<List<UserProfile>>>(UiState.Success(emptyList()))
            } else {
                repository.observeAllUsersForAdmin()
                    .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
                    .catch { error ->
                        val rootError = unwrapAndRethrowIfPureCancellation(error, "adminUsers")
                        emit(UiState.Error(rootError.message ?: "Failed to load users"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = if (isOwnerAccount) UiState.Loading else UiState.Success(emptyList())
        )

    val directoryUsersState: StateFlow<UiState<List<DirectoryUser>>> = repository.observeDirectoryUsers()
        .map<List<DirectoryUser>, UiState<List<DirectoryUser>>> { UiState.Success(it) }
        .catch { error ->
            val rootError = unwrapAndRethrowIfPureCancellation(error, "directoryUsers")
            emit(UiState.Error(rootError.message ?: "Failed to load user directory"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val dmThreadsState: StateFlow<UiState<List<DmThread>>> = repository.observeDmThreads(currentUserId)
        .map<List<DmThread>, UiState<List<DmThread>>> { UiState.Success(it) }
        .catch { error ->
            val rootError = unwrapAndRethrowIfPureCancellation(error, "dmThreads")
            emit(UiState.Error(rootError.message ?: "Failed to load messages"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val activeDmMessagesState: StateFlow<UiState<List<DmMessage>>> = _activeDmTarget
        .flatMapLatest { target ->
            if (target == null || target.userId.isBlank()) {
                flowOf<UiState<List<DmMessage>>>(UiState.Success(emptyList()))
            } else {
                val pair = listOf(currentUserId, target.userId).sorted()
                val threadId = "${pair[0]}_${pair[1]}"
                repository.observeDmMessages(threadId)
                    .map<List<DmMessage>, UiState<List<DmMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val rootError = unwrapAndRethrowIfPureCancellation(error, "dmMessages")
                        emit(UiState.Error(rootError.message ?: "Failed to load chat"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Success(emptyList())
        )

    val lobbyRoomsState: StateFlow<UiState<List<VoiceRoom>>> = repository.observePublicRooms()
        .map<List<VoiceRoom>, UiState<List<VoiceRoom>>> { UiState.Success(it) }
        .catch { error ->
            val rootError = unwrapAndRethrowIfPureCancellation(error, "lobbyRooms")
            emit(UiState.Error(rootError.message ?: "Failed to load voice rooms"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val activeRoomState: StateFlow<UiState<VoiceRoom?>> = _selectedRoomId
        .flatMapLatest { roomId ->
            if (roomId.isNullOrBlank()) {
                _micThemeBitmap.value = null
                flowOf<UiState<VoiceRoom?>>(UiState.Success(null))
            } else {
                viewModelScope.launch {
                    _micThemeBitmap.value = avatarStore.loadMicThemeBackground(roomId)
                }
                repository.observeRoom(roomId)
                    .map<VoiceRoom?, UiState<VoiceRoom?>> { room ->
                        if (room != null) {
                            voiceManager.setNoiseReduction(room.noiseReductionEnabled)
                            val myIdx = room.paddedSeatUids().indexOfFirst { it == currentUserId }
                            if (myIdx >= 0 && myIdx in room.mutedSeatIndexSet()) {
                                if (!_isMuted.value) {
                                    _isMuted.value = true
                                    voiceManager.updateAudioRole(isSeated = true, isMuted = true)
                                }
                            }
                        }
                        UiState.Success(room)
                    }
                    .catch { error ->
                        val rootError = unwrapAndRethrowIfPureCancellation(error, "activeRoom")
                        emit(UiState.Error(rootError.message ?: "Failed to load room"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Success(null)
        )

    val roomMembersState: StateFlow<UiState<List<RoomMember>>> = _selectedRoomId
        .flatMapLatest { roomId ->
            if (roomId.isNullOrBlank()) {
                flowOf<UiState<List<RoomMember>>>(UiState.Success(emptyList()))
            } else {
                repository.observeRoomMembers(roomId)
                    .map<List<RoomMember>, UiState<List<RoomMember>>> { UiState.Success(it) }
                    .catch { error ->
                        val rootError = unwrapAndRethrowIfPureCancellation(error, "roomMembers")
                        emit(UiState.Error(rootError.message ?: "Failed to load members"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Success(emptyList())
        )

    val roomMessagesState: StateFlow<UiState<List<RoomMessage>>> = _selectedRoomId
        .flatMapLatest { roomId ->
            if (roomId.isNullOrBlank()) {
                flowOf<UiState<List<RoomMessage>>>(UiState.Success(emptyList()))
            } else {
                repository.observeRoomMessages(roomId)
                    .map<List<RoomMessage>, UiState<List<RoomMessage>>> { messages ->
                        enqueueNewRoomBanners(messages)
                        UiState.Success(messages)
                    }
                    .catch { error ->
                        val rootError = unwrapAndRethrowIfPureCancellation(error, "roomMessages")
                        emit(UiState.Error(rootError.message ?: "Failed to load chat"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Success(emptyList())
        )

    val catHistory: StateFlow<List<CatRound>> = repository.observeCatHistory(currentUserId)
        .catch { error ->
            unwrapAndRethrowIfPureCancellation(error, "catHistory")
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val gameHistory: StateFlow<List<GameRound>> = repository.observeGameHistory(currentUserId)
        .catch { error ->
            unwrapAndRethrowIfPureCancellation(error, "gameHistory")
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    init {
        viewModelScope.launch {
            _profileAvatar.value = avatarStore.loadAvatar(currentUserId)
            repository.ensureUserProfile(currentUserId, defaultDisplayName, currentUserEmail)
                .onFailure { error ->
                    _statusBanner.tryEmit(error.message ?: "Could not sync user profile")
                }
            repository.seedStarterRoomsIfEmpty(currentUserId)
        }
    }

    fun updateProfilePhoto(uri: Uri) {
        viewModelScope.launch {
            avatarStore.saveAvatarFromUri(uri, currentUserId)
                .onSuccess { bitmap ->
                    _profileAvatar.value = bitmap
                    _statusBanner.tryEmit("Profile photo updated!")
                }
                .onFailure {
                    _statusBanner.tryEmit("Could not load selected photo.")
                }
        }
    }

    fun removeProfilePhoto() {
        viewModelScope.launch {
            avatarStore.clearAvatar(currentUserId)
            _profileAvatar.value = null
            _statusBanner.tryEmit("Profile photo removed")
        }
    }

    fun equipFrame(frame: AvatarFrame) {
        viewModelScope.launch {
            repository.equipFrame(currentUserId, frame)
                .onSuccess {
                    val label = if (frame == AvatarFrame.NONE) "Frame removed" else "Equipped ${frame.label}!"
                    _statusBanner.tryEmit(label)
                }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Unable to equip frame") }
        }
    }

    fun equipCustomFrame(customFrameId: String) {
        viewModelScope.launch {
            repository.equipCustomFrame(currentUserId, customFrameId)
                .onSuccess {
                    val label = if (customFrameId.isBlank()) "Custom frame removed" else "Equipped custom frame!"
                    _statusBanner.tryEmit(label)
                }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Unable to equip frame") }
        }
    }

    fun equipEntry(entry: EntryEffect) {
        viewModelScope.launch {
            repository.equipEntry(currentUserId, entry)
                .onSuccess { _statusBanner.tryEmit("Equipped ${entry.badgeEmoji} ${entry.label} entry!") }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Unable to equip entry") }
        }
    }

    fun addCoins(amount: Long = 300L) {
        viewModelScope.launch {
            repository.addCoins(currentUserId, amount)
                .onSuccess { newBal -> _statusBanner.tryEmit("+$amount coins added! Balance: $newBal") }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Unable to add coins") }
        }
    }

    fun adminAddCoinsToUser(targetUserId: String, targetName: String, deltaCoins: Long) {
        if (!isAdmin.value) return
        viewModelScope.launch {
            repository.adminAddCoins(targetUserId, deltaCoins)
                .onSuccess { next ->
                    val sign = if (deltaCoins >= 0) "+$deltaCoins" else "$deltaCoins"
                    _statusBanner.tryEmit("$sign coins for $targetName (Balance: $next)")
                }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Admin coin update failed") }
        }
    }

    fun adminAssignRoleToUser(targetUserId: String, targetName: String, role: UserRole) {
        if (!isAdmin.value) return
        viewModelScope.launch {
            repository.adminAssignRole(targetUserId, role)
                .onSuccess {
                    val allowFrame = role.defaultFrame != AvatarFrame.NONE &&
                        (!role.defaultFrame.ownerOnly || isOwnerAccount)
                    val frameNote = if (allowFrame) {
                        " + ${role.defaultFrame.label}"
                    } else ""
                    _statusBanner.tryEmit("$targetName assigned ${role.label}$frameNote")
                }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Role assignment failed") }
        }
    }

    fun adminProvideFrame(
        targetUserId: String,
        targetName: String,
        frame: AvatarFrame?,
        grantAll: Boolean = false
    ) {
        if (!isAdmin.value) return
        if (frame?.ownerOnly == true && !isOwnerAccount) {
            _statusBanner.tryEmit("Only the Owner can provide ${frame.label}.")
            return
        }
        viewModelScope.launch {
            repository.adminProvideFrame(targetUserId, frame, grantAll)
                .onSuccess {
                    val msg = if (grantAll) {
                        if (isOwnerAccount) {
                            "All DP frames unlocked for $targetName!"
                        } else {
                            "Standard DP frames unlocked for $targetName (Host & 130209 are Owner Only)."
                        }
                    } else {
                        "${frame?.label ?: "Frame"} provided to $targetName!"
                    }
                    _statusBanner.tryEmit(msg)
                }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Frame update failed") }
        }
    }

    fun adminProvideEntry(
        targetUserId: String,
        targetName: String,
        entry: EntryEffect?,
        grantAll: Boolean = false
    ) {
        if (!isAdmin.value) return
        viewModelScope.launch {
            repository.adminProvideEntry(targetUserId, entry, grantAll)
                .onSuccess {
                    val msg = if (grantAll) {
                        "All Room Entries unlocked for $targetName!"
                    } else {
                        "${entry?.label ?: "Entry"} provided to $targetName!"
                    }
                    _statusBanner.tryEmit(msg)
                }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Entry update failed") }
        }
    }

    fun ownerGiftFrame(frame: AvatarFrame, targetUserId: String?, targetName: String?) {
        if (!isOwnerAccount) {
            _statusBanner.tryEmit("Only the Owner can gift Backpack frames.")
            return
        }
        viewModelScope.launch {
            if (targetUserId == null) {
                repository.ownerProvideFrameToAllUsers(frame)
                    .onSuccess { count ->
                        _statusBanner.tryEmit("${frame.label} sabko ($count users) de diya gaya!")
                    }
                    .onFailure { _statusBanner.tryEmit(it.message ?: "Failed to gift frame to all") }
            } else {
                repository.adminProvideFrame(targetUserId, frame, grantAll = false)
                    .onSuccess {
                        _statusBanner.tryEmit("${frame.label} given to ${targetName ?: "user"}!")
                    }
                    .onFailure { _statusBanner.tryEmit(it.message ?: "Failed to gift frame") }
            }
        }
    }

    fun ownerGiftEntry(entry: EntryEffect, targetUserId: String?, targetName: String?) {
        if (!isOwnerAccount) {
            _statusBanner.tryEmit("Only the Owner can gift Backpack entries.")
            return
        }
        viewModelScope.launch {
            if (targetUserId == null) {
                repository.ownerProvideEntryToAllUsers(entry)
                    .onSuccess { count ->
                        _statusBanner.tryEmit("${entry.label} sabko ($count users) de diya gaya!")
                    }
                    .onFailure { _statusBanner.tryEmit(it.message ?: "Failed to gift entry to all") }
            } else {
                repository.adminProvideEntry(targetUserId, entry, grantAll = false)
                    .onSuccess {
                        _statusBanner.tryEmit("${entry.label} given to ${targetName ?: "user"}!")
                    }
                    .onFailure { _statusBanner.tryEmit(it.message ?: "Failed to gift entry") }
            }
        }
    }

    fun adminSetUserBanned(targetUserId: String, targetName: String, banned: Boolean) {
        if (!isAdmin.value) return
        viewModelScope.launch {
            repository.adminSetUserBan(targetUserId, banned)
                .onSuccess {
                    val label = if (banned) "Banned $targetName" else "Unbanned $targetName"
                    _statusBanner.tryEmit(label)
                }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Ban update failed") }
        }
    }

    fun adminDeleteRoom(roomId: String, roomTitle: String, onDeletedIfCurrent: () -> Unit = {}) {
        if (!isAdmin.value) return
        viewModelScope.launch {
            val wasInRoom = _selectedRoomId.value == roomId
            if (wasInRoom) {
                _selectedRoomId.value = null
                _isMuted.value = true
                voiceManager.leaveChannel()
                onDeletedIfCurrent()
            }
            repository.adminDeleteRoom(roomId)
                .onSuccess { _statusBanner.tryEmit("Closed room \"$roomTitle\"") }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Could not close room") }
        }
    }

    fun adminSaveAppShareConfig(apkDownloadUrl: String, releaseNote: String) {
        if (!isAdmin.value) return
        viewModelScope.launch {
            repository.adminUpdateAppShareConfig(apkDownloadUrl, releaseNote)
                .onSuccess { _statusBanner.tryEmit("App download & share link updated!") }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Could not save download link") }
        }
    }

    fun showStatusMessage(message: String) {
        _statusBanner.tryEmit(message)
    }

    suspend fun saveCustomFrame(
        media: PreparedCustomMedia,
        replaceFrameId: String?,
        onProgress: (Float) -> Unit
    ): Result<String> = customAssetRepo.saveCustomFrame(media, replaceFrameId, onProgress)

    suspend fun deleteCustomFrame(frameId: String): Result<Unit> =
        customAssetRepo.deleteCustomFrame(frameId)

    suspend fun provideCustomFrameToUser(targetUserId: String, frameId: String): Result<Unit> =
        customAssetRepo.provideCustomFrameToUser(targetUserId, frameId)

    suspend fun provideCustomFrameToAll(frameId: String): Result<Int> =
        customAssetRepo.provideCustomFrameToAllUsers(frameId)

    suspend fun saveCustomGift(
        name: String,
        coinPrice: Long,
        emoji: String,
        enabled: Boolean,
        media: PreparedCustomMedia?,
        existing: CustomGiftAsset?,
        onProgress: (Float) -> Unit
    ): Result<String> = customAssetRepo.saveCustomGift(name, coinPrice, emoji, enabled, media, existing, onProgress)

    suspend fun toggleCustomGiftEnabled(asset: CustomGiftAsset, enabled: Boolean): Result<Unit> =
        customAssetRepo.toggleCustomGiftEnabled(asset, enabled)

    suspend fun deleteCustomGift(giftId: String): Result<Unit> =
        customAssetRepo.deleteCustomGift(giftId)

    suspend fun saveCustomEntry(
        name: String,
        enabled: Boolean,
        media: PreparedCustomMedia?,
        existing: CustomEntryAsset?,
        onProgress: (Float) -> Unit
    ): Result<String> = customAssetRepo.saveCustomEntry(name, enabled, media, existing, onProgress)

    suspend fun toggleCustomEntryEnabled(asset: CustomEntryAsset, enabled: Boolean): Result<Unit> =
        customAssetRepo.toggleCustomEntryEnabled(asset, enabled)

    suspend fun deleteCustomEntry(entryId: String): Result<Unit> =
        customAssetRepo.deleteCustomEntry(entryId)

    suspend fun assignCustomEntryToUser(targetUserId: String, customEntryId: String): Result<Unit> =
        customAssetRepo.assignCustomEntryToUser(targetUserId, customEntryId)

    suspend fun assignUniqueId(targetUserId: String, rawId: String, idType: UniqueIdType): Result<String> =
        customAssetRepo.assignUniqueId(targetUserId, rawId, idType)

    suspend fun removeUniqueId(record: UniqueIdRecord): Result<Unit> =
        customAssetRepo.removeUniqueId(record)

    fun inspectSeatUser(seatUid: String, fallbackName: String) {
        if (seatUid.isBlank()) return
        val dirMatch = (directoryUsersState.value as? UiState.Success)?.data
            ?.firstOrNull { it.userId == seatUid }
        val resolved = if (seatUid == currentUserId) {
            val p = userProfile.value
            DirectoryUser(
                userId = p.userId,
                publicId = p.effectivePublicId(),
                displayName = p.displayName,
                role = p.role,
                activeFrame = p.activeFrame,
                activeEntry = p.activeEntry,
                vipEnabled = p.vipEnabled,
                banned = p.banned
            )
        } else {
            dirMatch ?: DirectoryUser(
                userId = seatUid,
                publicId = generateNumericPublicId(seatUid),
                displayName = fallbackName.ifBlank { "Speaker" },
                activeEntry = EntryEffect.starterEntryForUid(seatUid).id
            )
        }
        _inspectedUser.value = resolved
    }

    fun closeInspectedUser() {
        _inspectedUser.value = null
    }

    fun toggleFollowInspectedUser() {
        val target = _inspectedUser.value ?: return
        viewModelScope.launch {
            repository.toggleFollow(target.userId)
                .onSuccess { followed ->
                    _statusBanner.tryEmit(
                        if (followed) "Followed ${target.displayName}!" else "Unfollowed ${target.displayName}"
                    )
                }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Follow update failed") }
        }
    }

    fun toggleFriendInspectedUser() {
        val target = _inspectedUser.value ?: return
        viewModelScope.launch {
            repository.toggleFriend(target.userId)
                .onSuccess { added ->
                    _statusBanner.tryEmit(
                        if (added) "${target.displayName} added as Friend!" else "Removed ${target.displayName} from Friends"
                    )
                }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Friend update failed") }
        }
    }

    fun openDmWith(user: DirectoryUser) {
        _activeDmTarget.value = user
    }

    fun openDmFromThread(thread: DmThread) {
        val otherUid = thread.otherUserId(currentUserId)
        val dirUser = (directoryUsersState.value as? UiState.Success)?.data
            ?.firstOrNull { it.userId == otherUid }
            ?: DirectoryUser(
                userId = otherUid,
                publicId = thread.otherPublicId(currentUserId),
                displayName = thread.otherDisplayName(currentUserId),
                activeFrame = thread.otherFrame(currentUserId).id
            )
        _activeDmTarget.value = dirUser
    }

    fun closeDmThread() {
        _activeDmTarget.value = null
    }

    fun sendDirectMessage(text: String) {
        val target = _activeDmTarget.value ?: return
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.sendDirectMessage(target, userProfile.value, clean)
                .onFailure { _statusBanner.tryEmit(it.message ?: "Failed to send message") }
        }
    }

    fun updateProfile(displayName: String, vipEnabled: Boolean) {
        viewModelScope.launch {
            repository.updateProfile(currentUserId, displayName, vipEnabled)
                .onSuccess { _statusBanner.tryEmit("Profile updated") }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Could not update profile") }
        }
    }

    fun createAndEnterRoom(
        title: String,
        category: RoomCategory,
        hasMicPermission: Boolean,
        onNeedMicPermission: () -> Unit,
        onEntered: (String) -> Unit
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            _statusBanner.tryEmit("Enter a room title first.")
            return
        }
        viewModelScope.launch {
            val profile = userProfile.value
            repository.createRoom(cleanTitle, category, profile)
                .onSuccess { roomId ->
                    seenEventMessageIds.clear()
                    _selectedRoomId.value = roomId
                    val startMuted = !hasMicPermission
                    _isMuted.value = startMuted
                    voiceManager.joinChannel(
                        channelId = roomId,
                        startAsBroadcaster = true,
                        startMuted = startMuted
                    )
                    if (!hasMicPermission) {
                        onNeedMicPermission()
                    }
                    onEntered(roomId)
                }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Failed to create room") }
        }
    }

    fun enterExistingRoom(
        roomId: String,
        asHost: Boolean,
        hasMicPermission: Boolean,
        onNeedMicPermission: () -> Unit,
        onEntered: (String) -> Unit
    ) {
        viewModelScope.launch {
            seenEventMessageIds.clear()
            val profile = userProfile.value
            repository.enterRoom(roomId, asHost, profile)
                .onSuccess { seatedIdx ->
                    _selectedRoomId.value = roomId
                    val seated = seatedIdx != null
                    val startMuted = !seated || !hasMicPermission
                    _isMuted.value = startMuted
                    voiceManager.joinChannel(
                        channelId = roomId,
                        startAsBroadcaster = seated,
                        startMuted = startMuted
                    )
                    if (seated && !hasMicPermission) {
                        onNeedMicPermission()
                    }
                    onEntered(roomId)
                }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Could not join room") }
        }
    }

    fun leaveCurrentRoom() {
        val roomId = _selectedRoomId.value
        _selectedRoomId.value = null
        _inspectedUser.value = null
        _localChatClearedAtMs.value = 0L
        _activeRoomEffect.value = null
        _activeGiftBanner.value = null
        _activeRoomEntryOverlay.value = null
        _activeRoomGiftOverlay.value = null
        giftQueue.clear()
        entryOverlayQueue.clear()
        giftOverlayQueue.clear()
        _isMuted.value = true
        musicPlayer.stop()
        voiceManager.leaveChannel()
        if (!roomId.isNullOrBlank()) {
            viewModelScope.launch {
                repository.leaveRoomCleanup(roomId)
            }
        }
    }

    fun onSeatClicked(roomId: String, seatIndex: Int, hasMicPermission: Boolean, onNeedMicPermission: () -> Unit) {
        viewModelScope.launch {
            val profile = userProfile.value
            repository.takeOrLeaveSeat(roomId, seatIndex, profile.displayName, profile.roleEnum())
                .onSuccess { outcome ->
                    when (outcome) {
                        is SeatActionResult.Seated -> {
                            if (hasMicPermission) {
                                _isMuted.value = false
                                voiceManager.updateAudioRole(isSeated = true, isMuted = false)
                                _statusBanner.tryEmit("Mic No.${seatIndex + 1} ON!")
                            } else {
                                _isMuted.value = true
                                voiceManager.updateAudioRole(isSeated = true, isMuted = true)
                                onNeedMicPermission()
                            }
                        }
                        SeatActionResult.Vacated -> {
                            _isMuted.value = true
                            voiceManager.updateAudioRole(isSeated = false, isMuted = true)
                            _statusBanner.tryEmit("Stepped down from Mic No.${seatIndex + 1}")
                        }
                        SeatActionResult.LockedByHost -> {
                            _statusBanner.tryEmit("Mic No.${seatIndex + 1} is locked by the host.")
                        }
                        SeatActionResult.HostOnlyMic -> {
                            _statusBanner.tryEmit("Mic Permission is set to Host Only.")
                        }
                        SeatActionResult.GuestsNotAllowed -> {
                            _statusBanner.tryEmit("Guest mics are turned off in Room Settings.")
                        }
                        is SeatActionResult.OccupiedByOther -> {
                            _statusBanner.tryEmit("Mic No.${seatIndex + 1} is occupied by ${outcome.occupantName}.")
                        }
                        is SeatActionResult.AdminClearedOther -> {
                            _statusBanner.tryEmit("Removed ${outcome.occupantName} from Mic No.${seatIndex + 1}.")
                        }
                    }
                }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Seat update failed") }
        }
    }

    fun toggleMute(isSeated: Boolean, hasMicPermission: Boolean, onNeedMicPermission: () -> Unit) {
        if (!isSeated) {
            _statusBanner.tryEmit("Take a Mic first to speak live.")
            return
        }
        val room = (activeRoomState.value as? UiState.Success)?.data
        val mySeatIdx = room?.paddedSeatUids()?.indexOfFirst { it == currentUserId } ?: -1
        if (mySeatIdx >= 0 && room != null && mySeatIdx in room.mutedSeatIndexSet() && room.ownerId != currentUserId && !isAdmin.value) {
            _statusBanner.tryEmit("Your mic was muted by the Host.")
            return
        }
        val nextMuted = !_isMuted.value
        if (!nextMuted && !hasMicPermission) {
            onNeedMicPermission()
            return
        }
        _isMuted.value = nextMuted
        voiceManager.updateAudioRole(isSeated = true, isMuted = nextMuted)
        if (!nextMuted && mySeatIdx >= 0 && room != null && mySeatIdx in room.mutedSeatIndexSet()) {
            viewModelScope.launch {
                repository.toggleSeatMuteByHostOrSelf(room.id, mySeatIdx)
            }
        }
    }

    fun onMicPermissionGranted(isSeated: Boolean) {
        if (isSeated) {
            _isMuted.value = false
            voiceManager.updateAudioRole(isSeated = true, isMuted = false)
        }
    }

    fun toggleSeatLock(roomId: String, seatIndex: Int) {
        viewModelScope.launch {
            val profile = userProfile.value
            repository.toggleSeatLock(roomId, seatIndex, profile.displayName, profile.roleEnum(), profile.vipEnabled)
                .onSuccess { locked ->
                    _statusBanner.tryEmit(if (locked) "Locked Mic No.${seatIndex + 1}" else "Unlocked Mic No.${seatIndex + 1}")
                }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Unable to toggle lock") }
        }
    }

    fun toggleSeatMute(roomId: String, seatIndex: Int, hasMicPermission: Boolean, onNeedMicPermission: () -> Unit) {
        val room = (activeRoomState.value as? UiState.Success)?.data ?: return
        val occupantUid = room.paddedSeatUids().getOrNull(seatIndex).orEmpty()
        if (occupantUid == currentUserId) {
            toggleMute(isSeated = true, hasMicPermission = hasMicPermission, onNeedMicPermission = onNeedMicPermission)
            return
        }
        viewModelScope.launch {
            repository.toggleSeatMuteByHostOrSelf(roomId, seatIndex)
                .onSuccess { nowMuted ->
                    _statusBanner.tryEmit(if (nowMuted) "Muted Mic No.${seatIndex + 1}" else "Unmuted Mic No.${seatIndex + 1}")
                }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Unable to mute mic") }
        }
    }

    fun kickFromSeat(roomId: String, seatIndex: Int, alsoBlacklist: Boolean = false) {
        viewModelScope.launch {
            val profile = userProfile.value
            repository.kickFromSeat(roomId, seatIndex, alsoBlacklist, profile.displayName, profile.roleEnum(), profile.vipEnabled)
                .onSuccess { name ->
                    _statusBanner.tryEmit("Kicked $name from Mic No.${seatIndex + 1}")
                }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Kick failed") }
        }
    }

    fun inviteFriend(roomId: String, friendName: String, targetSeatIndex: Int? = null) {
        val clean = friendName.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val profile = userProfile.value
            repository.inviteParticipant(roomId, clean, profile.displayName, profile.roleEnum(), profile.vipEnabled, targetSeatIndex)
                .onSuccess { _statusBanner.tryEmit("Invited $clean") }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Invite failed") }
        }
    }

    fun setMicCount(roomId: String, targetCount: Int) {
        viewModelScope.launch {
            repository.updateMicCountAndTheme(roomId = roomId, targetMicCount = targetCount)
                .onSuccess { _statusBanner.tryEmit("Room updated to $targetCount Mics!") }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Unable to update mic count") }
        }
    }

    fun selectMicTheme(roomId: String, theme: MicThemeOption) {
        viewModelScope.launch {
            if (theme != MicThemeOption.GALLERY) {
                avatarStore.clearMicThemeBackground(roomId)
                _micThemeBitmap.value = null
            }
            repository.updateMicCountAndTheme(roomId = roomId, micTheme = theme)
                .onSuccess { _statusBanner.tryEmit("Applied ${theme.label} mic theme!") }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Unable to apply mic theme") }
        }
    }

    fun updateMicThemeFromGallery(roomId: String, uri: Uri) {
        viewModelScope.launch {
            avatarStore.saveMicThemeFromUri(uri, roomId)
                .onSuccess { bitmap ->
                    _micThemeBitmap.value = bitmap
                    repository.updateMicCountAndTheme(roomId = roomId, micTheme = MicThemeOption.GALLERY)
                        .onSuccess { _statusBanner.tryEmit("Gallery Mic Theme applied!") }
                        .onFailure { _statusBanner.tryEmit("Saved local gallery theme!") }
                }
                .onFailure { _statusBanner.tryEmit("Could not load selected gallery image.") }
        }
    }

    fun saveRoomSettings(
        roomId: String,
        title: String,
        announcement: String,
        memberFee: Long,
        blacklistedUids: List<String>,
        guestsAllowed: Boolean,
        micPermission: String
    ) {
        viewModelScope.launch {
            repository.updateRoomSettings(
                roomId = roomId,
                title = title,
                announcement = announcement,
                memberFee = memberFee,
                blacklistedUids = blacklistedUids,
                guestsAllowed = guestsAllowed,
                micPermission = micPermission
            ).onSuccess {
                _statusBanner.tryEmit("Room settings saved!")
            }.onFailure {
                _statusBanner.tryEmit(it.message ?: "Could not save room settings")
            }
        }
    }

    fun toggleRoomEntryLock(roomId: String) {
        viewModelScope.launch {
            repository.toggleRoomEntryLock(roomId)
                .onSuccess { locked ->
                    _statusBanner.tryEmit(if (locked) "Room is now Locked!" else "Room Unlocked!")
                }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Failed to toggle room lock") }
        }
    }

    fun clearRoomMessages(roomId: String, isHostOrAdmin: Boolean) {
        val now = System.currentTimeMillis()
        _localChatClearedAtMs.value = now
        if (isHostOrAdmin) {
            viewModelScope.launch {
                repository.setRoomClearedTimestamp(roomId)
                    .onSuccess { _statusBanner.tryEmit("Room chat cleared!") }
                    .onFailure { _statusBanner.tryEmit("Cleared local chat view") }
            }
        } else {
            _statusBanner.tryEmit("Cleared chat view!")
        }
    }

    fun toggleNoiseReduction(roomId: String, enabled: Boolean) {
        voiceManager.setNoiseReduction(enabled)
        _statusBanner.tryEmit(if (enabled) "Noise Reduction ON" else "Noise Reduction OFF")
        viewModelScope.launch {
            repository.setRoomNoiseReduction(roomId, enabled)
        }
    }

    fun setYouTubeUrl(roomId: String, url: String) {
        viewModelScope.launch {
            repository.updateYouTubeUrl(roomId, url, userProfile.value)
                .onSuccess { _statusBanner.tryEmit("YouTube stream updated!") }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Failed to update YouTube link") }
        }
    }

    fun dropLuckyBag(roomId: String, totalCoins: Long, bagCount: Int) {
        viewModelScope.launch {
            repository.dropLuckyBag(roomId, totalCoins, bagCount, userProfile.value)
                .onSuccess { _statusBanner.tryEmit("Lucky Bag dropped (${formatCoinsCompact(totalCoins)} coins)!") }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Failed to drop Lucky Bag") }
        }
    }

    fun claimLuckyBag(roomId: String) {
        viewModelScope.launch {
            repository.claimLuckyBag(roomId, userProfile.value)
                .onSuccess { won -> _statusBanner.tryEmit("Grabbed +$won coins from Lucky Bag!") }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Could not grab Lucky Bag") }
        }
    }

    fun startOrResetPk(roomId: String, active: Boolean) {
        viewModelScope.launch {
            repository.startOrResetPk(roomId, active, userProfile.value)
                .onSuccess {
                    _statusBanner.tryEmit(if (active) "PK Battle Started!" else "PK Battle Ended")
                }
                .onFailure { _statusBanner.tryEmit(it.message ?: "PK update failed") }
        }
    }

    fun cheerPkTeam(roomId: String, teamA: Boolean, coins: Long) {
        viewModelScope.launch {
            repository.cheerPkTeam(roomId, teamA, coins, userProfile.value)
                .onSuccess {
                    val label = if (teamA) "Team Red" else "Team Blue"
                    _statusBanner.tryEmit("Cheered $label +$coins PK!")
                }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Unable to cheer PK") }
        }
    }

    fun triggerRoomEffect(roomId: String, effect: RoomEffectType) {
        viewModelScope.launch {
            _activeRoomEffect.value = effect
            repository.sendChatMessage(
                roomId = roomId,
                senderName = userProfile.value.displayName,
                senderRole = userProfile.value.roleEnum(),
                text = "triggered ${effect.emoji} ${effect.label} effect!",
                vipSender = userProfile.value.vipEnabled
            )
            delay(3200L)
            if (_activeRoomEffect.value == effect) {
                _activeRoomEffect.value = null
            }
        }
    }

    fun updateRoomEffectToggles(
        roomId: String,
        giftBannerEnabled: Boolean,
        luckyGiftBannerEnabled: Boolean,
        gameWinBannerEnabled: Boolean,
        giftAnimationEnabled: Boolean,
        frameAnimationEnabled: Boolean,
        entryAnimationEnabled: Boolean
    ) {
        viewModelScope.launch {
            repository.updateRoomEffectToggles(
                roomId = roomId,
                giftBannerEnabled = giftBannerEnabled,
                luckyGiftBannerEnabled = luckyGiftBannerEnabled,
                gameWinBannerEnabled = gameWinBannerEnabled,
                giftAnimationEnabled = giftAnimationEnabled,
                frameAnimationEnabled = frameAnimationEnabled,
                entryAnimationEnabled = entryAnimationEnabled
            ).onFailure {
                _statusBanner.tryEmit(it.message ?: "Unable to save Room Effects")
            }
        }
    }

    fun claimRoomReward() {
        viewModelScope.launch {
            repository.claimRoomReward(currentUserId, 500L)
                .onSuccess { bal -> _statusBanner.tryEmit("+500 Room Reward claimed! Coins: ${formatCoinsCompact(bal)}") }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Room Reward unavailable yet") }
        }
    }

    fun claimWeeklyTurnoverReward(turnoverCoins: Long) {
        viewModelScope.launch {
            repository.claimWeeklyTurnoverReward(currentUserId, turnoverCoins)
                .onSuccess { bal -> _statusBanner.tryEmit("Weekly Gaming Turnover Reward claimed! Coins: ${formatCoinsCompact(bal)}") }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Weekly reward already claimed") }
        }
    }

    fun purchaseStoreEntry(entry: EntryEffect, costCoins: Long) {
        viewModelScope.launch {
            repository.purchaseStoreEntryOrFrame(currentUserId, costCoins, entry = entry)
                .onSuccess { _statusBanner.tryEmit("Unlocked & equipped ${entry.badgeEmoji} ${entry.label}!") }
                .onFailure { _statusBanner.tryEmit(it.message ?: "Purchase failed") }
        }
    }

    fun toggleMusicPlayPause() = musicPlayer.togglePlayPause()
    fun selectMusicTrack(index: Int) = musicPlayer.selectTrack(index)
    fun nextMusicTrack() = musicPlayer.nextTrack()
    fun previousMusicTrack() = musicPlayer.previousTrack()
    fun setMusicVolume(volume: Float) = musicPlayer.setVolume(volume)

    fun sendChat(roomId: String, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val profile = userProfile.value
            repository.sendChatMessage(roomId, profile.displayName, profile.roleEnum(), clean, profile.vipEnabled)
                .onFailure { _statusBanner.tryEmit(it.message ?: "Message failed") }
        }
    }

    fun sendGift(roomId: String, gift: GiftItem, recipients: List<GiftRecipient>) {
        viewModelScope.launch {
            val profile = userProfile.value
            repository.sendGift(
                roomId = roomId,
                senderName = profile.displayName,
                senderRole = profile.roleEnum(),
                vipSender = profile.vipEnabled,
                gift = gift,
                recipients = recipients
            ).onFailure { error ->
                if (error is InsufficientCoinsException) {
                    _statusBanner.tryEmit(error.message ?: "Not enough coins")
                } else {
                    _statusBanner.tryEmit(error.message ?: "Gift failed")
                }
            }
        }
    }

    fun playGreedyCatInRoom(pickedTreats: List<CatTreat>, chipStake: Long) {
        val roomId = _selectedRoomId.value
        if (roomId.isNullOrBlank()) {
            _statusBanner.tryEmit("Join a voice room to play games!")
            return
        }
        if (_isGamePlaying.value) return
        viewModelScope.launch {
            _isGamePlaying.value = true
            val profile = userProfile.value
            repository.playGreedyCat(
                roomId = roomId,
                playerName = profile.displayName,
                playerRole = profile.roleEnum(),
                vipEnabled = profile.vipEnabled,
                pickedTreats = pickedTreats,
                chipStake = chipStake
            ).onSuccess { outcome ->
                _lastCatOutcome.value = outcome
            }.onFailure { error ->
                _statusBanner.tryEmit(error.message ?: "Could not play Greedy Cat")
            }
            _isGamePlaying.value = false
        }
    }

    fun playDiceOrWheelInRoom(
        game: PartyGame,
        choiceLabel: String,
        stakeCoins: Long,
        diceOption: DiceBetOption? = null,
        wheelOption: WheelBetOption? = null
    ) {
        val roomId = _selectedRoomId.value
        if (roomId.isNullOrBlank()) {
            _statusBanner.tryEmit("Join a voice room to play games!")
            return
        }
        if (_isGamePlaying.value) return
        viewModelScope.launch {
            _isGamePlaying.value = true
            val profile = userProfile.value
            delay(400L)
            repository.playRoomBettingGame(
                roomId = roomId,
                playerName = profile.displayName,
                playerRole = profile.roleEnum(),
                vipEnabled = profile.vipEnabled,
                game = game,
                choiceLabel = choiceLabel,
                stakeCoins = stakeCoins,
                diceOption = diceOption,
                wheelOption = wheelOption
            ).onSuccess { outcome ->
                _lastGameOutcome.value = outcome
            }.onFailure { error ->
                _statusBanner.tryEmit(error.message ?: "Game error")
            }
            _isGamePlaying.value = false
        }
    }

    fun clearLastGameOutcomes() {
        _lastCatOutcome.value = null
        _lastGameOutcome.value = null
    }

    private fun enqueueNewRoomBanners(messages: List<RoomMessage>) {
        val currentRoom = (activeRoomState.value as? UiState.Success)?.data
        val customGiftsById = customGifts.value.associateBy { it.id }
        val customEntriesById = customEntries.value.associateBy { it.id }
        val dirByUid = (directoryUsersState.value as? UiState.Success)?.data
            ?.associateBy { it.userId }
            .orEmpty()
        val nowMs = System.currentTimeMillis()

        var addedBanner = false
        var addedEntry = false
        var addedGiftOverlay = false

        for (msg in messages) {
            if (msg.id.isBlank() || !seenEventMessageIds.add(msg.id)) continue
            val createdMs = msg.createdAt?.toDate()?.time
            // Skip stale historical events (>30s old) on room re-entry
            if (createdMs != null && (nowMs - createdMs) > 30_000L) continue

            val entry = msg.entryEffectEnum()
            val resolvedCustomEntryId = msg.customEntryId.ifBlank {
                if (msg.bannerCategory == "entry" || entry != null) {
                    dirByUid[msg.senderId]?.assignedCustomEntryId.orEmpty()
                } else {
                    ""
                }
            }
            val isEntryEvent = msg.bannerCategory == "entry" || entry != null || resolvedCustomEntryId.isNotBlank()
            val isLuckyBagEvent = msg.bannerCategory == "lucky_bag" ||
                msg.text.contains("Lucky Bag", ignoreCase = true)
            val isGameWinEvent = msg.bannerCategory == "game_win"
            val isGiftEvent = msg.giftMessage && !isEntryEvent && !isLuckyBagEvent && !isGameWinEvent

            if (!isEntryEvent && !msg.giftMessage && !isLuckyBagEvent && !isGameWinEvent) continue

            val allowTopBanner = when {
                isEntryEvent -> currentRoom?.entryAnimationEnabled != false
                isLuckyBagEvent -> currentRoom?.luckyGiftBannerEnabled != false
                isGameWinEvent -> currentRoom?.gameWinBannerEnabled != false
                else -> currentRoom?.giftBannerEnabled != false
            }

            if (allowTopBanner) {
                val matchedEntryAsset = customEntriesById[resolvedCustomEntryId]?.takeIf { it.enabled }
                val summary = if (isEntryEvent) {
                    val label = matchedEntryAsset?.name ?: entry?.label ?: "Royal Entry"
                    "${entry?.badgeEmoji ?: "\u2728"} ${msg.senderName} arrived • $label"
                } else {
                    "${msg.senderName} ${msg.text}".ifBlank {
                        "${msg.senderName} sent ${msg.giftEmoji} ${msg.giftName}"
                    }
                }
                giftQueue.addLast(
                    GiftBannerEvent(
                        id = msg.id,
                        senderName = msg.senderName,
                        giftEmoji = entry?.badgeEmoji ?: msg.giftEmoji.ifBlank { "\uD83C\uDF81" },
                        giftName = entry?.label ?: msg.giftName.ifBlank { "Gift" },
                        summaryText = summary,
                        coins = msg.giftCoins,
                        entryEffect = entry,
                        customEntryId = resolvedCustomEntryId,
                        customGiftId = msg.customGiftId,
                        bannerCategory = when {
                            isEntryEvent -> "entry"
                            isLuckyBagEvent -> "lucky_bag"
                            isGameWinEvent -> "game_win"
                            else -> "gift"
                        }
                    )
                )
                addedBanner = true
            }

            if (isEntryEvent && currentRoom?.entryAnimationEnabled != false) {
                val customEntryAsset = customEntriesById[resolvedCustomEntryId]?.takeIf { it.enabled }
                entryOverlayQueue.addLast(
                    ActiveRoomEntryOverlay(
                        eventId = msg.id,
                        userName = msg.senderName,
                        customEntryAsset = customEntryAsset,
                        fallbackEntryEffect = entry ?: EntryEffect.starterEntryForUid(msg.senderId)
                    )
                )
                addedEntry = true
            }

            if (isGiftEvent && currentRoom?.giftAnimationEnabled != false) {
                val customGiftAsset = customGiftsById[msg.customGiftId]
                giftOverlayQueue.addLast(
                    ActiveRoomGiftOverlay(
                        eventId = msg.id,
                        senderName = msg.senderName,
                        giftName = customGiftAsset?.name ?: msg.giftName.ifBlank { "Gift" },
                        giftEmoji = customGiftAsset?.emoji ?: msg.giftEmoji.ifBlank { "\uD83C\uDF81" },
                        totalCoins = msg.giftCoins,
                        customGiftAsset = customGiftAsset
                    )
                )
                addedGiftOverlay = true
            }
        }

        if (addedBanner && !isPlayingGiftBanner) {
            processGiftBannerQueue()
        }
        if (addedEntry && !isPlayingEntryOverlay) {
            processEntryOverlayQueue()
        }
        if (addedGiftOverlay && !isPlayingGiftOverlay) {
            processGiftOverlayQueue()
        }
    }

    private fun processGiftBannerQueue() {
        if (isPlayingGiftBanner || giftQueue.isEmpty()) return
        isPlayingGiftBanner = true
        viewModelScope.launch {
            while (giftQueue.isNotEmpty()) {
                _activeGiftBanner.value = giftQueue.removeFirst()
                delay(2400L)
            }
            _activeGiftBanner.value = null
            isPlayingGiftBanner = false
        }
    }

    private fun processEntryOverlayQueue() {
        if (isPlayingEntryOverlay || entryOverlayQueue.isEmpty()) return
        isPlayingEntryOverlay = true
        viewModelScope.launch {
            while (entryOverlayQueue.isNotEmpty()) {
                val next = entryOverlayQueue.removeFirst()
                _activeRoomEntryOverlay.value = next
                RoomSoundEffects.playEntryArrivalChime()
                delay(3400L)
            }
            _activeRoomEntryOverlay.value = null
            isPlayingEntryOverlay = false
        }
    }

    private fun processGiftOverlayQueue() {
        if (isPlayingGiftOverlay || giftOverlayQueue.isEmpty()) return
        isPlayingGiftOverlay = true
        viewModelScope.launch {
            while (giftOverlayQueue.isNotEmpty()) {
                val next = giftOverlayQueue.removeFirst()
                _activeRoomGiftOverlay.value = next
                if (next.totalCoins >= 150L || next.customGiftAsset != null) {
                    RoomSoundEffects.playLuxuryGiftChime()
                }
                delay(2600L)
            }
            _activeRoomGiftOverlay.value = null
            isPlayingGiftOverlay = false
        }
    }

    private fun unwrapAndRethrowIfPureCancellation(error: Throwable, tag: String): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Stream error in $tag", rootError)
        return rootError
    }

    override fun onCleared() {
        super.onCleared()
        musicPlayer.destroy()
        voiceManager.destroy()
    }

    private companion object {
        const val TAG = "VoicePartyVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
