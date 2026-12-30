package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auth.signOutUser
import com.example.core.configureAppCheck
import com.example.ui.AuthScreen
import com.example.ui.CreateStoryScreen
import com.example.ui.LibraryScreen
import com.example.ui.MainTab
import com.example.ui.StoryViewModel
import com.example.ui.StudioScreen
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.Story3DAITheme
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // CRITICAL: Configure Firebase App Check with launch intent before UI / ViewModels / Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            Story3DAITheme {
                AppRoot()
            }
        }
    }
}

@Composable
private fun AppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            AuthenticatedStoryApp(currentUserId = uid)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedStoryApp(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: StoryViewModel = viewModel(
        key = currentUserId,
        factory = StoryViewModel.provideFactory(context)
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusMessage, uiState.errorMessage) {
        uiState.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        } ?: uiState.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    BackHandler(enabled = uiState.activeTab != MainTab.CREATE) {
        viewModel.selectTab(MainTab.CREATE)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = StudioObsidian,
            contentWindowInsets = WindowInsets.navigationBars,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "Vishal AI",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = StudioSurface
                    ),
                    actions = {
                        IconButton(
                            onClick = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "साइन आउट करें",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                )
            },
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = StudioSurface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = StudioSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        MainTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = uiState.activeTab == tab,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = when (tab) {
                                            MainTab.CREATE -> Icons.Rounded.AutoAwesome
                                            MainTab.STUDIO -> Icons.Rounded.MovieCreation
                                            MainTab.LIBRARY -> Icons.Rounded.VideoLibrary
                                        },
                                        contentDescription = tab.labelHi()
                                    )
                                },
                                label = { Text(tab.labelHi()) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = StudioObsidian,
                                    selectedTextColor = SaffronPrimary,
                                    indicatorColor = SaffronPrimary
                                ),
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = StudioSurface) {
                        MainTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = uiState.activeTab == tab,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = when (tab) {
                                            MainTab.CREATE -> Icons.Rounded.AutoAwesome
                                            MainTab.STUDIO -> Icons.Rounded.MovieCreation
                                            MainTab.LIBRARY -> Icons.Rounded.VideoLibrary
                                        },
                                        contentDescription = tab.labelHi()
                                    )
                                },
                                label = { Text(tab.labelHi()) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (uiState.activeTab) {
                        MainTab.CREATE -> CreateStoryScreen(
                            uiState = uiState,
                            onScriptChange = viewModel::updateDraftScript,
                            onDurationChange = viewModel::updateDraftDuration,
                            onStyleChange = viewModel::updateDraftStyle,
                            onGenerateClick = viewModel::generateStoryboardFromDraft
                        )

                        MainTab.STUDIO -> StudioScreen(
                            uiState = uiState,
                            mediaStore = viewModel.mediaStore,
                            onSelectSection = viewModel::selectStudioSection,
                            onGoToCreate = { viewModel.selectTab(MainTab.CREATE) },
                            onGenerateCharacterPortrait = viewModel::generateCharacterPortrait,
                            onSaveCharacter = viewModel::updateCharacter,
                            onAddCharacter = viewModel::addCharacter,
                            onGenerateSceneImage = viewModel::generateSceneImage,
                            onGenerateAllMissing = viewModel::generateAllMissingAssets,
                            onToggleAnimate = viewModel::toggleSceneAnimate,
                            onSaveScene = viewModel::updateScene,
                            onAddSceneAfter = viewModel::addSceneAfter,
                            onDeleteScene = viewModel::deleteScene,
                            onPreviewNarration = viewModel::previewHindiNarration,
                            onToggleMusicPreview = viewModel::toggleMusicPreview,
                            onUpdateAudioSettings = viewModel::updateAudioSubtitleSettings,
                            onExportMp4 = viewModel::exportMp4,
                            onShowMessage = viewModel::showMessage
                        )

                        MainTab.LIBRARY -> LibraryScreen(
                            projectsState = projectsState,
                            mediaStore = viewModel.mediaStore,
                            imageRevision = uiState.imageRevision,
                            onOpenProject = viewModel::openProject,
                            onDeleteProject = viewModel::deleteProject,
                            onCreateNewClick = { viewModel.selectTab(MainTab.CREATE) }
                        )
                    }
                }
            }
        }
    }
}

private fun MainTab.labelHi(): String = when (this) {
    MainTab.CREATE -> "बनाएं"
    MainTab.STUDIO -> "स्टूडियो"
    MainTab.LIBRARY -> "लाइब्रेरी"
}
