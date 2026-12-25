package com.example

import android.Manifest
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.game.AppScreen
import com.example.game.GameViewModel
import com.example.game.data.GameRepository
import com.example.game.data.SettingsStore
import com.example.game.ui.AuthScreen
import com.example.game.ui.GameHudScreen
import com.example.game.ui.LobbyScreen
import com.example.game.ui.MainMenuScreen
import com.example.game.ui.ResultsScreen
import com.example.game.ui.SettingsOverlay
import com.example.game.ui.signOutUser
import com.example.ui.theme.RealmHuntersTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.firestoreSettings

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Enforce LANDSCAPE ONLY (supports both landscape left & landscape right)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        setContent {
            RealmHuntersTheme {
                RealmHuntersApp()
            }
        }
    }
}

@Composable
private fun RealmHuntersApp() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedGameHost(
                currentUserId = user.uid,
                displayName = user.displayName,
            )
        }
    }
}

@Composable
private fun AuthenticatedGameHost(
    currentUserId: String,
    displayName: String?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: GameViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId).apply {
                    runCatching {
                        firestoreSettings = firestoreSettings {
                            setLocalCacheSettings(
                                PersistentCacheSettings.newBuilder()
                                    .setSizeBytes(40L * 1024L * 1024L)
                                    .build()
                            )
                        }
                    }
                }
                GameViewModel(
                    appContext = app,
                    repository = GameRepository(db),
                    settingsStore = SettingsStore(app),
                    currentUserId = currentUserId,
                    initialDisplayName = displayName,
                )
            }
        }
    )

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showSettings by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Ask for RECORD_AUDIO ONLY when the player explicitly enables microphone / PTT!
    var pendingMicToggle by remember { mutableStateOf(false) }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (pendingMicToggle) {
            viewModel.toggleMic(granted)
            pendingMicToggle = false
        }
    }

    val hasMicPermission = {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
    val onMicAction = {
        if (hasMicPermission()) {
            viewModel.toggleMic(true)
        } else {
            pendingMicToggle = true
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearError()
        }
    }
    LaunchedEffect(state.infoBanner) {
        state.infoBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearInfo()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (state.screen) {
            AppScreen.MENU -> MainMenuScreen(
                state = state,
                onCreateRoom = { mapId, pass, maxP -> viewModel.createRoom(mapId, pass, maxP) },
                onJoinRoom = { code, pass -> viewModel.joinRoom(code, pass) },
                onSelectColor = { viewModel.selectCharacterColor(it) },
                onSelectMap = { viewModel.selectMenuMap(it) },
                onOpenSettings = { showSettings = true },
                onReconnect = { viewModel.reconnectLastRoom() },
            )
            AppScreen.LOBBY -> LobbyScreen(
                state = state,
                currentUserId = currentUserId,
                onToggleReady = { viewModel.toggleReady() },
                onStartMatch = { viewModel.startRound() },
                onSelectMap = { viewModel.selectMenuMap(it) },
                onToggleMic = onMicAction,
                onToggleSpeaker = { viewModel.toggleSpeaker() },
                onToggleMutePlayer = { viewModel.toggleMutePlayer(it) },
                onOpenSettings = { showSettings = true },
                onLeaveRoom = { viewModel.leaveRoom() },
            )
            AppScreen.GAME -> GameHudScreen(
                viewModel = viewModel,
                state = state,
                onToggleMic = onMicAction,
                onPttChanged = { held ->
                    if (held && !hasMicPermission()) {
                        pendingMicToggle = false
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else {
                        viewModel.setPttHeld(held, hasMicPermission())
                    }
                },
                onToggleSpeaker = { viewModel.toggleSpeaker() },
                onOpenSettings = { showSettings = true },
                onLeaveRoom = { viewModel.leaveRoom() },
            )
            AppScreen.RESULTS -> ResultsScreen(
                state = state,
                currentUserId = currentUserId,
                onRematch = { viewModel.startRound() },
                onReturnLobby = { viewModel.returnToLobby() },
            )
        }

        if (showSettings) {
            SettingsOverlay(
                settings = state.settings,
                onChange = { viewModel.updateSettings(it) },
                onTestSound = { viewModel.testSpeakerSound() },
                onSignOut = {
                    showSettings = false
                    viewModel.leaveRoom()
                    signOutUser(credentialManager, scope)
                },
                onDismiss = { showSettings = false },
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp),
        ) { data ->
            Snackbar(
                action = {
                    TextButton(onClick = { data.dismiss() }) { Text("OK") }
                }
            ) { Text(data.visuals.message) }
        }
    }
}
