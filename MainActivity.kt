package com.aistudio.voiceparty.krmvqx

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.audio.WebRtcVoiceManager
import com.example.auth.AuthScreen
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.AppShareHelper
import com.example.data.OwnerCustomAssetRepository
import com.example.data.ProfileAvatarStore
import com.example.data.UiState
import com.example.data.VoicePartyRepository
import com.example.ui.VoicePartyViewModel
import com.example.ui.components.LocalCustomAssetRepo
import com.example.ui.components.LocalCustomEntriesMap
import com.example.ui.components.LocalCustomFramesMap
import com.example.ui.components.LocalCustomGiftsMap
import com.example.ui.components.TopHeaderBar
import com.example.ui.modals.AdminPanelDialog
import com.example.ui.modals.GiftPickerDialog
import com.example.ui.modals.InviteDialog
import com.example.ui.modals.LuckyBagDialog
import com.example.ui.modals.MicActionBottomSheet
import com.example.ui.modals.MicSettingDialog
import com.example.ui.modals.MusicToolDialog
import com.example.ui.modals.PkBattleDialog
import com.example.ui.modals.ProfileActionDialog
import com.example.ui.modals.ProfileSheetPopup
import com.example.ui.modals.RoomEffectsDialog
import com.example.ui.modals.RoomGamesDialog
import com.example.ui.modals.RoomProfileMemberBottomSheet
import com.example.ui.modals.RoomSettingDialog
import com.example.ui.modals.RoomStoreDialog
import com.example.ui.modals.RoomToolType
import com.example.ui.modals.RoomToolsBottomSheet
import com.example.ui.modals.SeatLocksDialog
import com.example.ui.modals.UserProfileInspectDialog
import com.example.ui.modals.YouTubeToolDialog
import com.example.ui.screens.AudioRoomScreen
import com.example.ui.screens.LobbyScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.DeepIndigo
import com.example.ui.theme.LoungeCardSurface
import com.example.ui.theme.MidnightPlum
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.VoicePartyTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private const val ROUTE_MAIN = "main"
private const val ROUTE_ROOM = "room/{roomId}"

private enum class MainTab {
    LOBBY,
    MESSAGES,
    PROFILE
}

private enum class ActivePartyModal {
    NONE,
    GIFTS,
    SEAT_LOCKS,
    INVITE,
    ROOM_GAMES,
    ADMIN_PANEL
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VoicePartyTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            VoicePartyApp(
                currentUserId = user.uid,
                defaultDisplayName = user.displayName ?: user.email?.substringBefore("@") ?: "Aarav",
                currentUserEmail = user.email.orEmpty(),
                isEmailVerified = user.isEmailVerified
            )
        }
    }
}

@Composable
private fun VoicePartyApp(
    currentUserId: String,
    defaultDisplayName: String,
    currentUserEmail: String,
    isEmailVerified: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: VoicePartyViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                VoicePartyViewModel(
                    repository = VoicePartyRepository(db),
                    customAssetRepo = OwnerCustomAssetRepository(db),
                    voiceManager = WebRtcVoiceManager(app, db, currentUserId),
                    avatarStore = ProfileAvatarStore(app),
                    currentUserId = currentUserId,
                    defaultDisplayName = defaultDisplayName,
                    currentUserEmail = currentUserEmail,
                    isEmailVerified = isEmailVerified
                )
            }
        }
    )

    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val mySocialStats by viewModel.mySocialStats.collectAsStateWithLifecycle()
    val appShareConfig by viewModel.appShareConfig.collectAsStateWithLifecycle()
    val profileAvatar by viewModel.profileAvatar.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val isSuperAdminOrOwner by viewModel.isSuperAdminOrOwner.collectAsStateWithLifecycle()
    val adminUsersState by viewModel.adminUsersState.collectAsStateWithLifecycle()
    val directoryUsersState by viewModel.directoryUsersState.collectAsStateWithLifecycle()
    val dmThreadsState by viewModel.dmThreadsState.collectAsStateWithLifecycle()
    val activeDmTarget by viewModel.activeDmTarget.collectAsStateWithLifecycle()
    val activeDmMessagesState by viewModel.activeDmMessagesState.collectAsStateWithLifecycle()
    val lobbyRoomsState by viewModel.lobbyRoomsState.collectAsStateWithLifecycle()
    val activeRoomState by viewModel.activeRoomState.collectAsStateWithLifecycle()
    val roomMembersState by viewModel.roomMembersState.collectAsStateWithLifecycle()
    val roomMessagesState by viewModel.roomMessagesState.collectAsStateWithLifecycle()
    val selectedRoomId by viewModel.selectedRoomId.collectAsStateWithLifecycle()
    val micThemeBitmap by viewModel.micThemeBitmap.collectAsStateWithLifecycle()
    val activeRoomEffect by viewModel.activeRoomEffect.collectAsStateWithLifecycle()
    val localChatClearedAtMs by viewModel.localChatClearedAtMs.collectAsStateWithLifecycle()
    val musicPlayerState by viewModel.musicPlayerState.collectAsStateWithLifecycle()
    val isMuted by viewModel.isMuted.collectAsStateWithLifecycle()
    val voiceConnectionState by viewModel.voiceConnectionState.collectAsStateWithLifecycle()
    val remotePeerBroadcasting by viewModel.remotePeerBroadcasting.collectAsStateWithLifecycle()
    val remoteSpeakingUids by viewModel.remoteSpeakingUids.collectAsStateWithLifecycle()
    val activeGiftBanner by viewModel.activeGiftBanner.collectAsStateWithLifecycle()
    val activeRoomEntryOverlay by viewModel.activeRoomEntryOverlay.collectAsStateWithLifecycle()
    val activeRoomGiftOverlay by viewModel.activeRoomGiftOverlay.collectAsStateWithLifecycle()
    val customFrames by viewModel.customFrames.collectAsStateWithLifecycle()
    val customGifts by viewModel.customGifts.collectAsStateWithLifecycle()
    val customEntries by viewModel.customEntries.collectAsStateWithLifecycle()
    val uniqueIds by viewModel.uniqueIds.collectAsStateWithLifecycle()
    val lastCatOutcome by viewModel.lastCatOutcome.collectAsStateWithLifecycle()
    val lastGameOutcome by viewModel.lastGameOutcome.collectAsStateWithLifecycle()
    val isGamePlaying by viewModel.isGamePlaying.collectAsStateWithLifecycle()
    val catHistory by viewModel.catHistory.collectAsStateWithLifecycle()
    val gameHistory by viewModel.gameHistory.collectAsStateWithLifecycle()
    val inspectedUser by viewModel.inspectedUser.collectAsStateWithLifecycle()
    val inspectedUserSocialStats by viewModel.inspectedUserSocialStats.collectAsStateWithLifecycle()

    val customFramesMap = remember(customFrames) { customFrames.associateBy { it.id } }
    val customGiftsMap = remember(customGifts) { customGifts.associateBy { it.id } }
    val customEntriesMap = remember(customEntries) { customEntries.associateBy { it.id } }

    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_MAIN
    val isInRoomScreen = currentRoute.startsWith("room/")

    var selectedMainTab by rememberSaveable { mutableStateOf(MainTab.LOBBY) }
    var activeModal by remember { mutableStateOf(ActivePartyModal.NONE) }
    var micSheetSeatIndex by remember { mutableStateOf<Int?>(null) }
    var showProfileMemberSheet by remember { mutableStateOf(false) }
    var showToolsSheet by remember { mutableStateOf(false) }
    var activeToolDialog by remember { mutableStateOf<RoomToolType?>(null) }
    var activeProfilePopup by remember { mutableStateOf<ProfileSheetPopup?>(null) }
    var inviteTargetSeatIndex by remember { mutableStateOf<Int?>(null) }
    var pendingSeatUnmute by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.onMicPermissionGranted(isSeated = pendingSeatUnmute)
        } else {
            scope.launchSnackbar(snackbarHostState, context.getString(R.string.mic_permission_needed))
        }
        pendingSeatUnmute = false
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.updateProfilePhoto(uri)
        }
    }

    val micThemeGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val roomId = selectedRoomId
        if (uri != null && !roomId.isNullOrBlank()) {
            viewModel.updateMicThemeFromGallery(roomId, uri)
        }
    }

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    LaunchedEffect(Unit) {
        viewModel.statusBanner.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.leaveCurrentRoom()
        }
    }

    if (profile.banned && !viewModel.isOwnerAccount) {
        BannedAccountScreen(
            onSignOut = {
                viewModel.leaveCurrentRoom()
                signOut(credentialManager, scope)
            }
        )
        return
    }

    CompositionLocalProvider(
        LocalCustomAssetRepo provides viewModel.customAssetRepo,
        LocalCustomFramesMap provides customFramesMap,
        LocalCustomGiftsMap provides customGiftsMap,
        LocalCustomEntriesMap provides customEntriesMap
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(DeepIndigo, MidnightPlum, ObsidianNight)
                    )
                )
        ) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!isInRoomScreen) {
                    NavigationBar(
                        containerColor = ObsidianNight.copy(alpha = 0.92f),
                        contentColor = AmberGold
                    ) {
                        NavigationBarItem(
                            selected = selectedMainTab == MainTab.LOBBY,
                            onClick = { selectedMainTab = MainTab.LOBBY },
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.GraphicEq,
                                    contentDescription = stringResource(R.string.nav_lobby)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_lobby)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ObsidianNight,
                                selectedTextColor = AmberGold,
                                indicatorColor = AmberGold,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag("bottom_tab_lobby")
                        )
                        NavigationBarItem(
                            selected = selectedMainTab == MainTab.MESSAGES,
                            onClick = { selectedMainTab = MainTab.MESSAGES },
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.Forum,
                                    contentDescription = stringResource(R.string.nav_messages)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_messages)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ObsidianNight,
                                selectedTextColor = AmberGold,
                                indicatorColor = AmberGold,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag("bottom_tab_messages")
                        )
                        NavigationBarItem(
                            selected = selectedMainTab == MainTab.PROFILE,
                            onClick = { selectedMainTab = MainTab.PROFILE },
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = stringResource(R.string.nav_profile)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_profile)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ObsidianNight,
                                selectedTextColor = AmberGold,
                                indicatorColor = AmberGold,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag("bottom_tab_profile")
                        )
                    }
                }
            },
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 880.dp)
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    TopHeaderBar(
                        profile = profile,
                        isAdmin = isAdmin,
                        onTopUpClick = { viewModel.addCoins(300L) },
                        onAdminClick = { activeModal = ActivePartyModal.ADMIN_PANEL }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_MAIN,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        composable(ROUTE_MAIN) {
                            if (selectedMainTab != MainTab.LOBBY && activeDmTarget == null) {
                                BackHandler {
                                    selectedMainTab = MainTab.LOBBY
                                }
                            }
                            when (selectedMainTab) {
                                MainTab.LOBBY -> {
                                    LobbyScreen(
                                        currentUserId = currentUserId,
                                        roomsState = lobbyRoomsState,
                                        onCreateAndHostRoom = { title, category ->
                                            viewModel.createAndEnterRoom(
                                                title = title,
                                                category = category,
                                                hasMicPermission = hasMicPermission(),
                                                onNeedMicPermission = {
                                                    pendingSeatUnmute = true
                                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                }
                                            ) { roomId ->
                                                navController.navigate("room/$roomId") {
                                                    launchSingleTop = true
                                                }
                                            }
                                        },
                                        onEnterRoom = { roomId, asHost ->
                                            viewModel.enterExistingRoom(
                                                roomId = roomId,
                                                asHost = asHost,
                                                hasMicPermission = hasMicPermission(),
                                                onNeedMicPermission = {
                                                    pendingSeatUnmute = true
                                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                }
                                            ) { enteredId ->
                                                navController.navigate("room/$enteredId") {
                                                    launchSingleTop = true
                                                }
                                            }
                                        },
                                        messagesContent = {
                                            MessagesScreen(
                                                currentUserId = currentUserId,
                                                directoryState = directoryUsersState,
                                                threadsState = dmThreadsState,
                                                activeTarget = activeDmTarget,
                                                activeMessagesState = activeDmMessagesState,
                                                onOpenDmWithUser = { user -> viewModel.openDmWith(user) },
                                                onOpenDmFromThread = { thread -> viewModel.openDmFromThread(thread) },
                                                onCloseDmThread = { viewModel.closeDmThread() },
                                                onSendDirectMessage = { msg -> viewModel.sendDirectMessage(msg) }
                                            )
                                        }
                                    )
                                }
                                MainTab.MESSAGES -> {
                                    MessagesScreen(
                                        currentUserId = currentUserId,
                                        directoryState = directoryUsersState,
                                        threadsState = dmThreadsState,
                                        activeTarget = activeDmTarget,
                                        activeMessagesState = activeDmMessagesState,
                                        onOpenDmWithUser = { user -> viewModel.openDmWith(user) },
                                        onOpenDmFromThread = { thread -> viewModel.openDmFromThread(thread) },
                                        onCloseDmThread = { viewModel.closeDmThread() },
                                        onSendDirectMessage = { msg -> viewModel.sendDirectMessage(msg) }
                                    )
                                }
                                MainTab.PROFILE -> {
                                    ProfileScreen(
                                        profile = profile,
                                        socialStats = mySocialStats,
                                        appShareConfig = appShareConfig,
                                        avatarBitmap = profileAvatar,
                                        canAccessAdminCenter = isAdmin,
                                        isOwnerAccount = viewModel.isOwnerAccount,
                                        onPickPhotoFromGallery = {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        onRemovePhoto = { viewModel.removeProfilePhoto() },
                                        onEquipFrame = { frame -> viewModel.equipFrame(frame) },
                                        onEquipCustomFrame = { frameId -> viewModel.equipCustomFrame(frameId) },
                                        onEquipEntry = { entry -> viewModel.equipEntry(entry) },
                                        onTopUpCoins = { viewModel.addCoins(300L) },
                                        onShareApkFile = {
                                            AppShareHelper.shareInstalledApk(context)
                                                .onFailure {
                                                    viewModel.showStatusMessage(it.message ?: "Unable to share APK")
                                                }
                                        },
                                        onShareAppLink = {
                                            AppShareHelper.shareAppDownloadLink(
                                                context = context,
                                                publicId = profile.effectivePublicId(),
                                                downloadUrl = appShareConfig.apkDownloadUrl
                                            ).onFailure {
                                                viewModel.showStatusMessage(it.message ?: "Unable to share invite")
                                            }
                                        },
                                        onDownloadApk = {
                                            AppShareHelper.openDownloadUrl(
                                                context = context,
                                                downloadUrl = appShareConfig.apkDownloadUrl
                                            ).onFailure {
                                                viewModel.showStatusMessage(it.message ?: "Download link unavailable")
                                            }
                                        },
                                        onOpenAdminCenter = { activeModal = ActivePartyModal.ADMIN_PANEL },
                                        onSaveProfile = { name, vip -> viewModel.updateProfile(name, vip) },
                                        onSignOut = {
                                            viewModel.leaveCurrentRoom()
                                            signOut(credentialManager, scope)
                                        },
                                        allUsersForOwnerGift = (adminUsersState as? UiState.Success)?.data.orEmpty(),
                                        onOwnerGiveFrame = { targetUid, targetName, frame ->
                                            viewModel.ownerGiftFrame(frame, targetUid, targetName)
                                        },
                                        onOwnerGiveEntry = { targetUid, targetName, entry ->
                                            viewModel.ownerGiftEntry(entry, targetUid, targetName)
                                        }
                                    )
                                }
                            }
                        }

                        composable(
                            route = ROUTE_ROOM,
                            arguments = listOf(navArgument("roomId") { type = NavType.StringType })
                        ) {
                            AudioRoomScreen(
                                currentUserId = currentUserId,
                                isAdmin = isAdmin,
                                myProfile = profile,
                                myAvatarBitmap = profileAvatar,
                                micThemeBitmap = micThemeBitmap,
                                activeRoomEffect = activeRoomEffect,
                                localChatClearedAtMs = localChatClearedAtMs,
                                directoryUsers = (directoryUsersState as? UiState.Success)?.data.orEmpty(),
                                roomState = activeRoomState,
                                messagesState = roomMessagesState,
                                isMuted = isMuted,
                                voiceConnectionState = voiceConnectionState,
                                remotePeerBroadcasting = remotePeerBroadcasting,
                                remoteSpeakingUids = remoteSpeakingUids,
                                activeGiftBanner = activeGiftBanner,
                                activeRoomEntryOverlay = activeRoomEntryOverlay,
                                activeRoomGiftOverlay = activeRoomGiftOverlay,
                                onLeaveRoom = {
                                    micSheetSeatIndex = null
                                    showProfileMemberSheet = false
                                    showToolsSheet = false
                                    activeToolDialog = null
                                    activeProfilePopup = null
                                    viewModel.leaveCurrentRoom()
                                    navController.popBackStack(ROUTE_MAIN, inclusive = false)
                                },
                                onAdminCloseRoom = { roomId, roomTitle ->
                                    viewModel.adminDeleteRoom(roomId, roomTitle) {
                                        navController.popBackStack(ROUTE_MAIN, inclusive = false)
                                    }
                                },
                                onMicTileClick = { seatIdx ->
                                    micSheetSeatIndex = seatIdx
                                },
                                onOpenProfileMemberSheet = { showProfileMemberSheet = true },
                                onOpenRoomToolsSheet = { showToolsSheet = true },
                                onClaimLuckyBag = {
                                    selectedRoomId?.let { viewModel.claimLuckyBag(it) }
                                },
                                onToggleMute = { isSeated ->
                                    val granted = hasMicPermission()
                                    viewModel.toggleMute(
                                        isSeated = isSeated,
                                        hasMicPermission = granted,
                                        onNeedMicPermission = {
                                            pendingSeatUnmute = isSeated
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    )
                                },
                                onSendChat = { text ->
                                    selectedRoomId?.let { viewModel.sendChat(it, text) }
                                },
                                onOpenLocks = { activeModal = ActivePartyModal.SEAT_LOCKS },
                                onOpenInvite = {
                                    inviteTargetSeatIndex = null
                                    activeModal = ActivePartyModal.INVITE
                                },
                                onOpenGames = {
                                    viewModel.clearLastGameOutcomes()
                                    activeModal = ActivePartyModal.ROOM_GAMES
                                },
                                onOpenGifts = { activeModal = ActivePartyModal.GIFTS }
                            )
                        }
                    }
                }
            }
        }
    }

    val currentRoom = (activeRoomState as? UiState.Success)?.data
    val dirUsersList = (directoryUsersState as? UiState.Success)?.data.orEmpty()
    val roomMembersList = (roomMembersState as? UiState.Success)?.data.orEmpty()
    val isCurrentRoomHostOrAdmin = currentRoom != null && (currentRoom.ownerId == currentUserId || isAdmin)

    when (activeModal) {
        ActivePartyModal.NONE -> Unit
        ActivePartyModal.GIFTS -> {
            if (currentRoom != null) {
                GiftPickerDialog(
                    coins = profile.coins,
                    currentUserId = currentUserId,
                    room = currentRoom,
                    customGifts = customGifts,
                    onSendGift = { gift, recipients ->
                        viewModel.sendGift(currentRoom.id, gift, recipients)
                    },
                    onDismiss = { activeModal = ActivePartyModal.NONE }
                )
            } else {
                activeModal = ActivePartyModal.NONE
            }
        }
        ActivePartyModal.SEAT_LOCKS -> {
            if (currentRoom != null) {
                SeatLocksDialog(
                    room = currentRoom,
                    onToggleLock = { idx -> viewModel.toggleSeatLock(currentRoom.id, idx) },
                    onDismiss = { activeModal = ActivePartyModal.NONE }
                )
            } else {
                activeModal = ActivePartyModal.NONE
            }
        }
        ActivePartyModal.INVITE -> {
            if (currentRoom != null) {
                InviteDialog(
                    invitedNames = currentRoom.invitedNames,
                    targetSeatIndex = inviteTargetSeatIndex,
                    roomMembers = roomMembersList,
                    onInviteFriend = { friend ->
                        viewModel.inviteFriend(currentRoom.id, friend, inviteTargetSeatIndex)
                    },
                    onDismiss = {
                        inviteTargetSeatIndex = null
                        activeModal = ActivePartyModal.NONE
                    }
                )
            } else {
                activeModal = ActivePartyModal.NONE
            }
        }
        ActivePartyModal.ROOM_GAMES -> {
            if (currentRoom != null && isInRoomScreen) {
                RoomGamesDialog(
                    coins = profile.coins,
                    isPlaying = isGamePlaying,
                    lastCatOutcome = lastCatOutcome,
                    lastGameOutcome = lastGameOutcome,
                    catHistory = catHistory,
                    gameHistory = gameHistory,
                    onPlayGreedyCat = { treats, chipStake ->
                        viewModel.playGreedyCatInRoom(treats, chipStake)
                    },
                    onPlayDiceOrWheel = { game, choiceLabel, stake, diceOpt, wheelOpt ->
                        viewModel.playDiceOrWheelInRoom(game, choiceLabel, stake, diceOpt, wheelOpt)
                    },
                    onDismiss = { activeModal = ActivePartyModal.NONE }
                )
            } else {
                activeModal = ActivePartyModal.NONE
            }
        }
        ActivePartyModal.ADMIN_PANEL -> {
            if (isAdmin) {
                AdminPanelDialog(
                    adminUserId = currentUserId,
                    isOwnerCaller = viewModel.isOwnerAccount,
                    canAssignAdminRoles = isSuperAdminOrOwner,
                    usersState = adminUsersState,
                    roomsState = lobbyRoomsState,
                    appShareConfig = appShareConfig,
                    customFrames = customFrames,
                    customGifts = customGifts,
                    customEntries = customEntries,
                    uniqueIds = uniqueIds,
                    onAddCoins = { targetUid, targetName, delta ->
                        viewModel.adminAddCoinsToUser(targetUid, targetName, delta)
                    },
                    onAssignRole = { targetUid, targetName, role ->
                        viewModel.adminAssignRoleToUser(targetUid, targetName, role)
                    },
                    onProvideFrame = { targetUid, targetName, frame, grantAll ->
                        viewModel.adminProvideFrame(targetUid, targetName, frame, grantAll)
                    },
                    onOwnerGiveFrameToAll = { frame ->
                        viewModel.ownerGiftFrame(frame, null, null)
                    },
                    onProvideEntry = { targetUid, targetName, entry, grantAll ->
                        viewModel.adminProvideEntry(targetUid, targetName, entry, grantAll)
                    },
                    onSetBanned = { targetUid, targetName, banned ->
                        viewModel.adminSetUserBanned(targetUid, targetName, banned)
                    },
                    onDeleteRoom = { roomId, roomTitle ->
                        viewModel.adminDeleteRoom(roomId, roomTitle) {
                            navController.popBackStack(ROUTE_MAIN, inclusive = false)
                        }
                    },
                    onSaveAppShareConfig = { url, note ->
                        viewModel.adminSaveAppShareConfig(url, note)
                    },
                    onSaveCustomFrame = { media, replaceId, onProgress ->
                        viewModel.saveCustomFrame(media, replaceId, onProgress)
                    },
                    onDeleteCustomFrame = { frameId ->
                        viewModel.deleteCustomFrame(frameId)
                    },
                    onProvideCustomFrameToUser = { uid, frameId ->
                        viewModel.provideCustomFrameToUser(uid, frameId)
                    },
                    onProvideCustomFrameToAll = { frameId ->
                        viewModel.provideCustomFrameToAll(frameId)
                    },
                    onSaveCustomGift = { name, price, emoji, enabled, media, existing, onProgress ->
                        viewModel.saveCustomGift(name, price, emoji, enabled, media, existing, onProgress)
                    },
                    onToggleCustomGiftEnabled = { asset, enabled ->
                        viewModel.toggleCustomGiftEnabled(asset, enabled)
                    },
                    onDeleteCustomGift = { giftId ->
                        viewModel.deleteCustomGift(giftId)
                    },
                    onSaveCustomEntry = { name, enabled, media, existing, onProgress ->
                        viewModel.saveCustomEntry(name, enabled, media, existing, onProgress)
                    },
                    onToggleCustomEntryEnabled = { asset, enabled ->
                        viewModel.toggleCustomEntryEnabled(asset, enabled)
                    },
                    onDeleteCustomEntry = { entryId ->
                        viewModel.deleteCustomEntry(entryId)
                    },
                    onAssignCustomEntryToUser = { uid, entryId ->
                        viewModel.assignCustomEntryToUser(uid, entryId)
                    },
                    onAssignUniqueId = { uid, rawId, idType ->
                        viewModel.assignUniqueId(uid, rawId, idType)
                    },
                    onRemoveUniqueId = { record ->
                        viewModel.removeUniqueId(record)
                    },
                    onNotify = { msg -> viewModel.showStatusMessage(msg) },
                    onDismiss = { activeModal = ActivePartyModal.NONE }
                )
            } else {
                activeModal = ActivePartyModal.NONE
            }
        }
    }

    inspectedUser?.let { target ->
        val isSelf = target.userId == currentUserId
        val seatIdx = currentRoom?.paddedSeatUids()?.indexOfFirst { it == target.userId } ?: -1
        val isHostOrAdmin = (currentRoom?.ownerId == currentUserId) || isAdmin
        UserProfileInspectDialog(
            targetUser = target,
            isSelf = isSelf,
            isHostOrAdmin = isHostOrAdmin,
            seatIndex = seatIdx,
            avatarBitmap = if (isSelf) profileAvatar else null,
            socialStats = inspectedUserSocialStats,
            onToggleFollow = { viewModel.toggleFollowInspectedUser() },
            onToggleFriend = { viewModel.toggleFriendInspectedUser() },
            onOpenGiftForUser = {
                viewModel.closeInspectedUser()
                activeModal = ActivePartyModal.GIFTS
            },
            onMessageUser = { dmUser ->
                viewModel.closeInspectedUser()
                viewModel.leaveCurrentRoom()
                navController.popBackStack(ROUTE_MAIN, inclusive = false)
                selectedMainTab = MainTab.MESSAGES
                viewModel.openDmWith(dmUser)
            },
            onVacateOrRemoveSeat = {
                if (currentRoom != null && seatIdx >= 0) {
                    val granted = hasMicPermission()
                    viewModel.onSeatClicked(
                        roomId = currentRoom.id,
                        seatIndex = seatIdx,
                        hasMicPermission = granted,
                        onNeedMicPermission = {
                            pendingSeatUnmute = true
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    )
                }
            },
            onDismiss = { viewModel.closeInspectedUser() }
        )
    }

    if (currentRoom != null && isInRoomScreen) {
        micSheetSeatIndex?.let { seatIdx ->
            MicActionBottomSheet(
                seatIndex = seatIdx,
                room = currentRoom,
                currentUserId = currentUserId,
                isHostOrAdmin = isCurrentRoomHostOrAdmin,
                isSelfMuted = isMuted,
                myAvatarBitmap = profileAvatar,
                directoryByUid = dirUsersList.associateBy { it.userId },
                onTakeMic = {
                    val granted = hasMicPermission()
                    viewModel.onSeatClicked(
                        roomId = currentRoom.id,
                        seatIndex = seatIdx,
                        hasMicPermission = granted,
                        onNeedMicPermission = {
                            pendingSeatUnmute = true
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    )
                },
                onLeaveMic = {
                    viewModel.onSeatClicked(
                        roomId = currentRoom.id,
                        seatIndex = seatIdx,
                        hasMicPermission = hasMicPermission(),
                        onNeedMicPermission = {}
                    )
                },
                onInviteToMic = {
                    inviteTargetSeatIndex = seatIdx
                    activeModal = ActivePartyModal.INVITE
                },
                onToggleLock = { viewModel.toggleSeatLock(currentRoom.id, seatIdx) },
                onToggleMute = {
                    viewModel.toggleSeatMute(
                        roomId = currentRoom.id,
                        seatIndex = seatIdx,
                        hasMicPermission = hasMicPermission(),
                        onNeedMicPermission = {
                            pendingSeatUnmute = true
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    )
                },
                onKickFromMic = { viewModel.kickFromSeat(currentRoom.id, seatIdx) },
                onViewProfile = { uid, name -> viewModel.inspectSeatUser(uid, name) },
                onDismiss = { micSheetSeatIndex = null }
            )
        }

        if (showProfileMemberSheet) {
            val weeklyTurnover = catHistory.sumOf { it.stakeCoins } + gameHistory.sumOf { it.stakeCoins }
            RoomProfileMemberBottomSheet(
                room = currentRoom,
                myProfile = profile,
                myAvatarBitmap = profileAvatar,
                members = roomMembersList,
                directoryUsers = dirUsersList,
                isHostOrAdmin = isCurrentRoomHostOrAdmin,
                weeklyTurnoverCoins = weeklyTurnover,
                onOpenPopup = { popup -> activeProfilePopup = popup },
                onEditAnnouncement = { activeToolDialog = RoomToolType.SETTING },
                onInspectUser = { uid, name -> viewModel.inspectSeatUser(uid, name) },
                onDismiss = { showProfileMemberSheet = false }
            )
        }

        if (showToolsSheet) {
            RoomToolsBottomSheet(
                room = currentRoom,
                noiseReductionOn = currentRoom.noiseReductionEnabled,
                onToolSelected = { tool ->
                    when (tool) {
                        RoomToolType.CLEAR_MESSAGE -> {
                            viewModel.clearRoomMessages(currentRoom.id, isCurrentRoomHostOrAdmin)
                        }
                        RoomToolType.LOCK -> {
                            viewModel.toggleRoomEntryLock(currentRoom.id)
                        }
                        else -> activeToolDialog = tool
                    }
                },
                onToggleNoiseReduction = { enabled ->
                    viewModel.toggleNoiseReduction(currentRoom.id, enabled)
                },
                onDismiss = { showToolsSheet = false }
            )
        }

        activeToolDialog?.let { tool ->
            when (tool) {
                RoomToolType.YOUTUBE -> YouTubeToolDialog(
                    currentUrl = currentRoom.youtubeUrl,
                    isHostOrAdmin = isCurrentRoomHostOrAdmin,
                    onUpdateUrl = { url -> viewModel.setYouTubeUrl(currentRoom.id, url) },
                    onDismiss = { activeToolDialog = null }
                )
                RoomToolType.LUCKY_BAG -> LuckyBagDialog(
                    room = currentRoom,
                    currentUserId = currentUserId,
                    myCoins = profile.coins,
                    onDropLuckyBag = { coinsCost, bags -> viewModel.dropLuckyBag(currentRoom.id, coinsCost, bags) },
                    onClaimLuckyBag = { viewModel.claimLuckyBag(currentRoom.id) },
                    onDismiss = { activeToolDialog = null }
                )
                RoomToolType.PK -> PkBattleDialog(
                    room = currentRoom,
                    myCoins = profile.coins,
                    isHostOrAdmin = isCurrentRoomHostOrAdmin,
                    onStartOrEndPk = { active -> viewModel.startOrResetPk(currentRoom.id, active) },
                    onCheerTeam = { teamA, coinsCost -> viewModel.cheerPkTeam(currentRoom.id, teamA, coinsCost) },
                    onDismiss = { activeToolDialog = null }
                )
                RoomToolType.MUSIC -> MusicToolDialog(
                    musicState = musicPlayerState,
                    onSelectTrack = { idx -> viewModel.selectMusicTrack(idx) },
                    onTogglePlayPause = { viewModel.toggleMusicPlayPause() },
                    onNextTrack = { viewModel.nextMusicTrack() },
                    onPreviousTrack = { viewModel.previousMusicTrack() },
                    onVolumeChange = { vol -> viewModel.setMusicVolume(vol) },
                    onDismiss = { activeToolDialog = null }
                )
                RoomToolType.STORE -> RoomStoreDialog(
                    profile = profile,
                    onBuyAndEquipEntry = { entry, cost -> viewModel.purchaseStoreEntry(entry, cost) },
                    onEquipEntry = { entry -> viewModel.equipEntry(entry) },
                    onEquipFrame = { frame -> viewModel.equipFrame(frame) },
                    onDismiss = { activeToolDialog = null }
                )
                RoomToolType.SETTING -> RoomSettingDialog(
                    room = currentRoom,
                    roomMembers = roomMembersList,
                    directoryUsers = dirUsersList,
                    isHostOrAdmin = isCurrentRoomHostOrAdmin,
                    onSaveSettings = { title, announcement, fee, blacklist, guests, micPerm ->
                        viewModel.saveRoomSettings(
                            roomId = currentRoom.id,
                            title = title,
                            announcement = announcement,
                            memberFee = fee,
                            blacklistedUids = blacklist,
                            guestsAllowed = guests,
                            micPermission = micPerm
                        )
                    },
                    onDismiss = { activeToolDialog = null }
                )
                RoomToolType.MIC_SETTING, RoomToolType.THEME -> MicSettingDialog(
                    room = currentRoom,
                    initialFocusTheme = tool == RoomToolType.THEME,
                    micThemeBitmap = micThemeBitmap,
                    myCoins = profile.coins,
                    isHostOrAdmin = isCurrentRoomHostOrAdmin,
                    onSelectMicCount = { count -> viewModel.setMicCount(currentRoom.id, count) },
                    onSelectTheme = { theme -> viewModel.selectMicTheme(currentRoom.id, theme) },
                    onPickGalleryTheme = {
                        micThemeGalleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onDismiss = { activeToolDialog = null }
                )
                RoomToolType.EFFECTS -> RoomEffectsDialog(
                    room = currentRoom,
                    isHostOrAdmin = isCurrentRoomHostOrAdmin,
                    onUpdateEffectToggles = { gB, lB, gWB, gA, fA, eA ->
                        viewModel.updateRoomEffectToggles(
                            roomId = currentRoom.id,
                            giftBannerEnabled = gB,
                            luckyGiftBannerEnabled = lB,
                            gameWinBannerEnabled = gWB,
                            giftAnimationEnabled = gA,
                            frameAnimationEnabled = fA,
                            entryAnimationEnabled = eA
                        )
                    },
                    onTriggerEffect = { eff -> viewModel.triggerRoomEffect(currentRoom.id, eff) },
                    onDismiss = { activeToolDialog = null }
                )
                RoomToolType.CLEAR_MESSAGE, RoomToolType.LOCK -> activeToolDialog = null
            }
        }

        activeProfilePopup?.let { popup ->
            val weeklyTurnover = catHistory.sumOf { it.stakeCoins } + gameHistory.sumOf { it.stakeCoins }
            ProfileActionDialog(
                popup = popup,
                profile = profile,
                avatarBitmap = profileAvatar,
                weeklyTurnoverCoins = weeklyTurnover,
                onSaveProfile = { name, vip -> viewModel.updateProfile(name, vip) },
                onPickPhoto = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onClaimRoomReward = { viewModel.claimRoomReward() },
                onClaimWeeklyTurnover = { total -> viewModel.claimWeeklyTurnoverReward(total) },
                onEquipFrame = { frame -> viewModel.equipFrame(frame) },
                onEquipCustomFrame = { frameId -> viewModel.equipCustomFrame(frameId) },
                onEquipEntry = { entry -> viewModel.equipEntry(entry) },
                onDismiss = { activeProfilePopup = null }
            )
        }
    }
    } // end CompositionLocalProvider
}

@Composable
private fun BannedAccountScreen(
    onSignOut: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(colors = listOf(DeepIndigo, MidnightPlum, ObsidianNight)))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = LoungeCardSurface,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Block,
                    contentDescription = "Account Suspended",
                    tint = CoralDanger,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "Account Banned",
                    style = MaterialTheme.typography.headlineSmall,
                    color = CoralDanger
                )
                Text(
                    text = "Your account has been suspended by an administrator and cannot access Voice Party rooms.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onSignOut,
                    colors = ButtonDefaults.buttonColors(containerColor = CoralDanger),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Sign Out")
                }
            }
        }
    }
}

private fun kotlinx.coroutines.CoroutineScope.launchSnackbar(
    hostState: SnackbarHostState,
    message: String
) {
    launch {
        hostState.showSnackbar(message)
    }
}
