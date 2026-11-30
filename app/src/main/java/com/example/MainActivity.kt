package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.firebase.NotificationChannels
import com.example.data.firebase.configureAppCheck
import com.example.data.model.UiState
import com.example.data.repository.AiTranslationRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.ProfileAndSettingsRepository
import com.example.data.repository.SocialAndCallRepository
import com.example.ui.screens.ActiveCallScreen
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.ArchivedChatsScreen
import com.example.ui.screens.AuthFlowScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ContactInfoScreen
import com.example.ui.screens.GlobalSearchScreen
import com.example.ui.screens.GroupInfoScreen
import com.example.ui.screens.IncomingCallScreen
import com.example.ui.screens.MainHomeScreen
import com.example.ui.screens.MediaGalleryScreen
import com.example.ui.screens.NewChatScreen
import com.example.ui.screens.NewGroupScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.screens.QrShareAndScanScreen
import com.example.ui.screens.ScheduledAndRemindersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StarredMessagesScreen
import com.example.ui.screens.StatusEditorScreen
import com.example.ui.screens.StatusViewerScreen
import com.example.ui.theme.The98ChatTheme
import com.example.ui.theme.The98Emerald
import com.example.util.NetworkMonitor
import com.example.viewmodel.ChatViewModel
import com.example.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

const val ROUTE_HOME = "home"
const val ROUTE_NEW_CHAT = "new_chat"
const val ROUTE_NEW_GROUP = "new_group"
const val ROUTE_QR_SCAN = "qr_scan"
const val ROUTE_SEARCH = "search"
const val ROUTE_ARCHIVED = "archived"
const val ROUTE_STARRED = "starred"
const val ROUTE_SCHEDULED = "scheduled"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_PROFILE_EDIT = "profile_edit"

private fun observeAuthUser(): Flow<FirebaseUser?> = callbackFlow {
    val auth = Firebase.auth
    trySend(auth.currentUser)
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    auth.addAuthStateListener(listener)
    awaitClose { auth.removeAuthStateListener(listener) }
}

class MainActivity : FragmentActivity() {

    private var deepLinkChatId by mutableStateOf<String?>(null)
    private var deepLinkCallId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // CRITICAL: Initialize Firebase App Check BEFORE enableEdgeToEdge / ViewModels / Firestore
        configureAppCheck(this, intent)
        NotificationChannels.ensureCreated(this)
        handleDeepLinkExtras(intent)
        enableEdgeToEdge()

        setContent {
            var splashDone by remember { mutableStateOf(false) }
            val currentUser by remember { observeAuthUser() }.collectAsState(initial = Firebase.auth.currentUser)

            if (!splashDone) {
                The98ChatTheme {
                    SplashScreen(onFinished = { splashDone = true })
                }
            } else if (currentUser == null) {
                The98ChatTheme {
                    AuthFlowScreen(onAuthSuccess = {})
                }
            } else {
                val user = currentUser!!
                key(user.uid) {
                    AuthenticatedAppRoot(
                        uid = user.uid,
                        pendingDeepLinkChatId = deepLinkChatId,
                        pendingDeepLinkCallId = deepLinkCallId,
                        onConsumedDeepLink = {
                            deepLinkChatId = null
                            deepLinkCallId = null
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLinkExtras(intent)
    }

    private fun handleDeepLinkExtras(intent: Intent?) {
        deepLinkChatId = intent?.getStringExtra("extra_chat_id")?.takeIf { it.isNotBlank() }
        deepLinkCallId = intent?.getStringExtra("extra_call_id")?.takeIf { it.isNotBlank() }
    }
}

@Composable
private fun AuthenticatedAppRoot(
    uid: String,
    pendingDeepLinkChatId: String?,
    pendingDeepLinkCallId: String?,
    onConsumedDeepLink: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    val db = remember(uid) {
        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    }
    val profileRepo = remember(uid) { ProfileAndSettingsRepository(db, appContext) }
    val chatRepo = remember(uid) { ChatRepository(db, appContext) }
    val socialRepo = remember(uid) { SocialAndCallRepository(db, appContext) }
    val aiRepo = remember { AiTranslationRepository() }
    val networkMonitor = remember { NetworkMonitor(appContext) }

    val mainViewModel: MainViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                MainViewModel(uid, profileRepo, chatRepo, socialRepo, networkMonitor)
            }
        }
    )

    val myProfileState by mainViewModel.myProfileState.collectAsState()
    val privateInfoState by mainViewModel.privateInfoState.collectAsState()
    val settings by mainViewModel.settingsState.collectAsState()
    val chatsState by mainViewModel.chatsState.collectAsState()
    val chatPrefs by mainViewModel.chatPrefsState.collectAsState()
    val contactsState by mainViewModel.contactsState.collectAsState()
    val blockedState by mainViewModel.blockedUsersState.collectAsState()
    val friendRequestsState by mainViewModel.friendRequestsState.collectAsState()
    val devicesState by mainViewModel.devicesState.collectAsState()
    val statusesState by mainViewModel.statusesState.collectAsState()
    val communitiesState by mainViewModel.communitiesState.collectAsState()
    val callsState by mainViewModel.callsState.collectAsState()
    val incomingCall by mainViewModel.incomingCall.collectAsState()
    val peerProfiles by mainViewModel.peerProfiles.collectAsState()
    val selectedFilter by mainViewModel.selectedFilter.collectAsState()
    val selectedFolder by mainViewModel.selectedFolder.collectAsState()
    val networkQuality by mainViewModel.networkQuality.collectAsState()
    val statusMessage by mainViewModel.statusMessage.collectAsState()
    val appUnlocked by mainViewModel.appUnlocked.collectAsState()
    val scheduledMessages by mainViewModel.scheduledMessages.collectAsState()
    val reminders by mainViewModel.reminders.collectAsState()

    // Android 13+ notification permission prompt
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(uid) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Lifecycle presence updates
    DisposableEffect(lifecycleOwner, uid) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> scope.launch { profileRepo.updatePresence(true) }
                Lifecycle.Event.ON_PAUSE -> scope.launch { profileRepo.updatePresence(false) }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            mainViewModel.clearStatusMessage()
        }
    }

    The98ChatTheme(
        themeMode = settings.themeMode,
        darkStartHour = settings.darkStartHour.toInt(),
        darkEndHour = settings.darkEndHour.toInt(),
        accentHex = settings.accentColorHex,
        fontSizeScale = settings.fontSizeScale
    ) {
        val privateInfo = (privateInfoState as? UiState.Success)?.data
        if (privateInfo?.appLockEnabled == true && !appUnlocked) {
            AppLockScreen(
                biometricEnabled = privateInfo.biometricEnabled,
                expectedPinHash = privateInfo.pinHash,
                onUnlocked = { mainViewModel.unlockApp() }
            )
            return@The98ChatTheme
        }

        when (val profState = myProfileState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = The98Emerald)
            }
            is UiState.Success -> {
                if (profState.data == null) {
                    ProfileSetupScreen(
                        existingProfile = null,
                        onSaveProfile = { name, username, about, phone, uri ->
                            mainViewModel.saveProfile(name, username, about, phone, uri)
                        }
                    )
                    return@The98ChatTheme
                }
            }
            is UiState.Error -> Unit
        }

        val myProfile = (myProfileState as? UiState.Success)?.data
        val allChats = (chatsState as? UiState.Success)?.data.orEmpty()
        val contacts = (contactsState as? UiState.Success)?.data.orEmpty()
        val statuses = (statusesState as? UiState.Success)?.data.orEmpty()
        val navController = rememberNavController()

        LaunchedEffect(pendingDeepLinkChatId, pendingDeepLinkCallId) {
            when {
                !pendingDeepLinkCallId.isNullOrBlank() -> {
                    navController.navigate("active_call/$pendingDeepLinkCallId")
                    onConsumedDeepLink()
                }
                !pendingDeepLinkChatId.isNullOrBlank() -> {
                    navController.navigate("chat/$pendingDeepLinkChatId")
                    onConsumedDeepLink()
                }
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { rootPadding ->
                NavHost(
                    navController = navController,
                    startDestination = ROUTE_HOME,
                    modifier = Modifier.fillMaxSize().padding(rootPadding)
                ) {
                    composable(ROUTE_HOME) {
                        MainHomeScreen(
                            viewModel = mainViewModel,
                            myProfile = myProfile,
                            chatsState = chatsState,
                            chatPrefs = chatPrefs,
                            contactsState = contactsState,
                            statusesState = statusesState,
                            communitiesState = communitiesState,
                            callsState = callsState,
                            peerProfiles = peerProfiles,
                            selectedFilter = selectedFilter,
                            selectedFolder = selectedFolder,
                            networkQuality = networkQuality,
                            onOpenChat = { id -> navController.navigate("chat/$id") },
                            onOpenNewChat = { navController.navigate(ROUTE_NEW_CHAT) },
                            onOpenNewGroup = { navController.navigate(ROUTE_NEW_GROUP) },
                            onOpenSearch = { navController.navigate(ROUTE_SEARCH) },
                            onOpenArchived = { navController.navigate(ROUTE_ARCHIVED) },
                            onOpenStarred = { navController.navigate(ROUTE_STARRED) },
                            onOpenSettings = { navController.navigate(ROUTE_SETTINGS) },
                            onOpenQrScanner = { navController.navigate(ROUTE_QR_SCAN) },
                            onOpenScheduled = { navController.navigate(ROUTE_SCHEDULED) },
                            onOpenStatusEditor = { mode -> navController.navigate("status_editor/$mode") },
                            onOpenStatusViewer = { list, idx ->
                                val ownerUid = list.getOrNull(idx)?.ownerUid ?: uid
                                navController.navigate("status_viewer/$ownerUid/$idx")
                            },
                            onStartCall = { calleeUid, name, photo, type ->
                                mainViewModel.startCall(calleeUid, name, photo, type) { callId ->
                                    navController.navigate("active_call/$callId")
                                }
                            }
                        )
                    }

                    composable(
                        route = "chat/{chatId}",
                        arguments = listOf(navArgument("chatId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val chatId = backStackEntry.arguments?.getString("chatId").orEmpty()
                        val chat = allChats.firstOrNull { it.id == chatId }
                        val peerUid = chat?.memberUids?.firstOrNull { it != uid }.orEmpty()
                        val peer = peerProfiles[peerUid]
                        val chatVm: ChatViewModel = viewModel(
                            key = "${uid}_$chatId",
                            factory = viewModelFactory {
                                initializer { ChatViewModel(chatId, uid, chatRepo, aiRepo) }
                            }
                        )
                        ChatDetailScreen(
                            chat = chat,
                            prefs = chatPrefs[chatId],
                            myProfile = myProfile,
                            peerProfile = peer,
                            allChats = allChats,
                            contacts = contacts,
                            peerProfiles = peerProfiles,
                            mainViewModel = mainViewModel,
                            chatViewModel = chatVm,
                            enterIsSend = settings.enterIsSend,
                            onBack = { navController.popBackStack() },
                            onOpenInfo = {
                                if (chat?.chatType == "DIRECT" && peerUid.isNotBlank()) {
                                    navController.navigate("contact_info/$chatId/$peerUid")
                                } else {
                                    navController.navigate("group_info/$chatId")
                                }
                            },
                            onOpenMediaGallery = { navController.navigate("media_gallery/$chatId") },
                            onStartCall = { calleeUid, name, photo, type ->
                                mainViewModel.startCall(calleeUid, name, photo, type) { callId ->
                                    navController.navigate("active_call/$callId")
                                }
                            }
                        )
                    }

                    composable(ROUTE_NEW_CHAT) {
                        NewChatScreen(
                            viewModel = mainViewModel,
                            myProfile = myProfile,
                            contacts = contacts,
                            friendRequests = (friendRequestsState as? UiState.Success)?.data.orEmpty(),
                            onBack = { navController.popBackStack() },
                            onOpenChat = { id ->
                                navController.popBackStack()
                                navController.navigate("chat/$id")
                            },
                            onOpenNewGroup = { navController.navigate(ROUTE_NEW_GROUP) },
                            onOpenQr = { navController.navigate(ROUTE_QR_SCAN) }
                        )
                    }

                    composable(ROUTE_NEW_GROUP) {
                        NewGroupScreen(
                            viewModel = mainViewModel,
                            contacts = contacts,
                            onBack = { navController.popBackStack() },
                            onGroupCreated = { id ->
                                navController.popBackStack()
                                navController.navigate("chat/$id")
                            }
                        )
                    }

                    composable(
                        route = "contact_info/{chatId}/{targetUid}",
                        arguments = listOf(
                            navArgument("chatId") { type = NavType.StringType },
                            navArgument("targetUid") { type = NavType.StringType }
                        )
                    ) { entry ->
                        val cId = entry.arguments?.getString("chatId").orEmpty()
                        val targetUid = entry.arguments?.getString("targetUid").orEmpty()
                        ContactInfoScreen(
                            peer = peerProfiles[targetUid],
                            contactEntry = contacts.firstOrNull { it.contactUid == targetUid },
                            prefs = chatPrefs[cId],
                            chatId = cId,
                            viewModel = mainViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenMediaGallery = { navController.navigate("media_gallery/$cId") }
                        )
                    }

                    composable(
                        route = "group_info/{chatId}",
                        arguments = listOf(navArgument("chatId") { type = NavType.StringType })
                    ) { entry ->
                        val cId = entry.arguments?.getString("chatId").orEmpty()
                        val chat = allChats.firstOrNull { it.id == cId }
                        if (chat != null) {
                            GroupInfoScreen(
                                chat = chat,
                                contacts = contacts,
                                peerProfiles = peerProfiles,
                                viewModel = mainViewModel,
                                onBack = { navController.popBackStack() },
                                onOpenMediaGallery = { navController.navigate("media_gallery/$cId") },
                                onLeftGroup = {
                                    navController.popBackStack(ROUTE_HOME, inclusive = false)
                                }
                            )
                        }
                    }

                    composable(
                        route = "media_gallery/{chatId}",
                        arguments = listOf(navArgument("chatId") { type = NavType.StringType })
                    ) { entry ->
                        val cId = entry.arguments?.getString("chatId").orEmpty()
                        val chatVm: ChatViewModel = viewModel(
                            key = "${uid}_$cId",
                            factory = viewModelFactory { initializer { ChatViewModel(cId, uid, chatRepo, aiRepo) } }
                        )
                        val msgs = (chatVm.messagesState.collectAsState().value as? UiState.Success)?.data.orEmpty()
                        MediaGalleryScreen(messages = msgs, onBack = { navController.popBackStack() })
                    }

                    composable(ROUTE_QR_SCAN) {
                        QrShareAndScanScreen(
                            myProfile = myProfile,
                            viewModel = mainViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenChat = { id ->
                                navController.popBackStack()
                                navController.navigate("chat/$id")
                            }
                        )
                    }

                    composable(
                        route = "status_editor/{mode}",
                        arguments = listOf(navArgument("mode") { type = NavType.StringType })
                    ) { entry ->
                        StatusEditorScreen(
                            initialMode = entry.arguments?.getString("mode") ?: "TEXT",
                            viewModel = mainViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = "status_viewer/{ownerUid}/{idx}",
                        arguments = listOf(
                            navArgument("ownerUid") { type = NavType.StringType },
                            navArgument("idx") { type = NavType.IntType }
                        )
                    ) { entry ->
                        val ownerUid = entry.arguments?.getString("ownerUid").orEmpty()
                        val idx = entry.arguments?.getInt("idx") ?: 0
                        val userStatuses = statuses.filter { it.ownerUid == ownerUid }
                        StatusViewerScreen(
                            statuses = userStatuses,
                            startIndex = idx,
                            myProfile = myProfile,
                            viewModel = mainViewModel,
                            onClose = { navController.popBackStack() },
                            onReplyOpenChat = { chatId ->
                                navController.popBackStack()
                                navController.navigate("chat/$chatId")
                            }
                        )
                    }

                    composable(
                        route = "active_call/{callId}",
                        arguments = listOf(navArgument("callId") { type = NavType.StringType })
                    ) { entry ->
                        val callId = entry.arguments?.getString("callId").orEmpty()
                        ActiveCallScreen(
                            callId = callId,
                            currentUserId = uid,
                            turnServerUrl = settings.turnServerUrl,
                            socialRepo = socialRepo,
                            onCallEnded = { navController.popBackStack() }
                        )
                    }

                    composable(ROUTE_SEARCH) {
                        GlobalSearchScreen(
                            chats = allChats,
                            contacts = contacts,
                            peerProfiles = peerProfiles,
                            currentUserId = uid,
                            onBack = { navController.popBackStack() },
                            onOpenChat = { id -> navController.navigate("chat/$id") },
                            onOpenContactDirect = { otherUid ->
                                mainViewModel.openOrCreateDirectChat(otherUid) { id -> navController.navigate("chat/$id") }
                            }
                        )
                    }

                    composable(ROUTE_ARCHIVED) {
                        ArchivedChatsScreen(
                            chats = allChats,
                            chatPrefs = chatPrefs,
                            peerProfiles = peerProfiles,
                            viewModel = mainViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenChat = { id -> navController.navigate("chat/$id") }
                        )
                    }

                    composable(ROUTE_STARRED) {
                        StarredMessagesScreen(
                            chats = allChats,
                            viewModel = mainViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenChat = { id -> navController.navigate("chat/$id") }
                        )
                    }

                    composable(ROUTE_SCHEDULED) {
                        ScheduledAndRemindersScreen(
                            scheduled = scheduledMessages,
                            reminders = reminders,
                            onBack = { navController.popBackStack() },
                            onOpenChat = { id -> navController.navigate("chat/$id") }
                        )
                    }

                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            viewModel = mainViewModel,
                            myProfile = myProfile,
                            privateInfo = privateInfo,
                            settings = settings,
                            blockedUsers = (blockedState as? UiState.Success)?.data.orEmpty(),
                            devices = (devicesState as? UiState.Success)?.data.orEmpty(),
                            onBack = { navController.popBackStack() },
                            onEditProfile = { navController.navigate(ROUTE_PROFILE_EDIT) },
                            onOpenQr = { navController.navigate(ROUTE_QR_SCAN) },
                            onSignedOut = {}
                        )
                    }

                    composable(ROUTE_PROFILE_EDIT) {
                        ProfileSetupScreen(
                            existingProfile = myProfile,
                            onSaveProfile = { name, username, about, phone, uri ->
                                mainViewModel.saveProfile(name, username, about, phone, uri) {
                                    navController.popBackStack()
                                }
                            }
                        )
                    }
                }
            }

            // Fullscreen incoming call overlay when ringing
            incomingCall?.let { ringing ->
                IncomingCallScreen(
                    call = ringing,
                    onAccept = {
                        scope.launch {
                            socialRepo.updateCallSdpOrStatus(ringing.id, mapOf("status" to "ACTIVE"))
                            navController.navigate("active_call/${ringing.id}")
                        }
                    },
                    onDecline = {
                        mainViewModel.declineIncomingCall(ringing.id)
                    }
                )
            }
        }
    }
}
