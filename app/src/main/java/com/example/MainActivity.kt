package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.BlueprintRepository
import com.example.panels.data.PanelRepository
import com.example.panels.ui.PanelEditorScreen
import com.example.panels.ui.PanelScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.ElectroPlanoTheme
import com.example.viewmodel.EditorViewModel
import com.example.viewmodel.HomeViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ElectroPlanoTheme {
                ElectroPlanoApp()
            }
        }
    }
}

@Composable
private fun ElectroPlanoApp() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedFlow(
                currentUserId = user.uid,
                displayName = user.displayName.orEmpty(),
                email = user.email.orEmpty()
            )
        }
    }
}

@Composable
private fun AuthenticatedFlow(
    currentUserId: String,
    displayName: String,
    email: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var activeBlueprintId by remember { mutableStateOf<String?>(null) }
    var activePanelId by remember { mutableStateOf<String?>(null) }
    var showPanels by remember { mutableStateOf(false) }

    val homeViewModel: HomeViewModel = viewModel(
        key = "home_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                HomeViewModel(BlueprintRepository(db), currentUserId)
            }
        }
    )

    val panelRepository = remember(context) {
        val appContext = context.applicationContext
        val db = FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
        PanelRepository(db)
    }

    AnimatedContent(
        targetState = listOf(activeBlueprintId, activePanelId, showPanels, currentUserId),
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "app_route"
    ) { route ->
        val bpId = route[0]
        val panelId = route[1]
        val panelsOpen = route[2] == true
        if (bpId == null && panelId != null) {
            PanelEditorScreen(
                panelId = panelId,
                repository = panelRepository,
                onBack = { activePanelId = null }
            )
        } else if (bpId == null && panelsOpen) {
            PanelScreen(
                repository = panelRepository,
                blueprints = (homeViewModel.blueprintsState.value as? UiState.Success)?.data.orEmpty(),
                onBack = { showPanels = false },
                onOpenPanel = { id -> activePanelId = id }
            )
        } else if (bpId == null) {
            HomeScreen(
                viewModel = homeViewModel,
                userDisplayName = displayName,
                userEmail = email,
                onOpenBlueprint = { id -> activeBlueprintId = id },
                onOpenPanels = { showPanels = true },
                onSignOut = { signOut(credentialManager, scope) }
            )
        } else {
            val editorViewModel: EditorViewModel = viewModel(
                key = "editor_${currentUserId}_$bpId",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                        EditorViewModel(BlueprintRepository(db), currentUserId, bpId)
                    }
                }
            )
            EditorScreen(
                viewModel = editorViewModel,
                userDisplayName = displayName,
                onBack = { activeBlueprintId = null }
            )
        }
    }
}
