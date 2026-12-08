package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.NurKalemDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.model.AppPreferences
import com.example.data.remote.CloudSyncRepository
import com.example.data.remote.OcrAiService
import com.example.features.notifications.ReminderNotificationManager
import com.example.integration.risale.IncomingBridgeEvent
import com.example.integration.risale.RisaleDeepLinkContract
import com.example.security.E2eeCryptoManager
import com.example.security.configureAppCheck
import com.example.ui.auth.AuthScreen
import com.example.ui.theme.NurKalemTheme
import com.example.ui.workspace.NurKalemWorkspace
import com.example.ui.workspace.WorkspaceViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val _incomingBridgeEvent = MutableStateFlow<IncomingBridgeEvent?>(null)
    private val incomingBridgeEvent: StateFlow<IncomingBridgeEvent?> = _incomingBridgeEvent.asStateFlow()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1 (MANDATORY): Configure Firebase App Check with launch Intent BEFORE any UI/ViewModel/Firebase call
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        handleIncomingIntent(intent)

        val prefsRepo = PreferencesRepository(applicationContext)

        setContent {
            val prefs by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(initialValue = AppPreferences())
            NurKalemTheme(themeMode = prefs.themeMode) {
                NurKalemRoot(
                    incomingEventFlow = incomingBridgeEvent,
                    onConsumeIncomingEvent = { _incomingBridgeEvent.value = null }
                )
            }
        }

        lifecycleScope.launch(Dispatchers.IO) {
            ReminderNotificationManager.ensureChannel(applicationContext)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val parsed = RisaleDeepLinkContract.parseIncomingIntent(intent)
        if (parsed != null) {
            _incomingBridgeEvent.value = parsed
        }
    }
}

@Composable
private fun NurKalemRoot(
    incomingEventFlow: StateFlow<IncomingBridgeEvent?>,
    onConsumeIncomingEvent: () -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        // Key composition & ViewModel by uid so signing out or switching accounts cleanly recreates listeners
        key(uid) {
            val workspaceViewModel: WorkspaceViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val firestore = FirebaseFirestore.getInstance(databaseId)
                        val cloudRepo = CloudSyncRepository(firestore)
                        val noteDao = NurKalemDatabase.getInstance(app).noteDao()
                        val prefsRepo = PreferencesRepository(app)
                        WorkspaceViewModel(
                            currentUserId = uid,
                            cloudRepo = cloudRepo,
                            noteDao = noteDao,
                            prefsRepo = prefsRepo,
                            cryptoManager = E2eeCryptoManager(),
                            ocrService = OcrAiService()
                        )
                    }
                }
            )

            val pendingEvent by incomingEventFlow.collectAsStateWithLifecycle()
            LaunchedEffect(pendingEvent) {
                val event = pendingEvent
                if (event != null) {
                    workspaceViewModel.handleIncomingBridgeEvent(event)
                    onConsumeIncomingEvent()
                }
            }

            NurKalemWorkspace(viewModel = workspaceViewModel)
        }
    }
}
