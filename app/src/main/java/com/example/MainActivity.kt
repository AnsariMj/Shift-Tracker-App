package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.AppDatabase
import com.example.data.AppThemeMode
import com.example.data.PayrollSettings
import com.example.data.SettingsDataStore
import com.example.firebase.FirestoreShiftRepository
import com.example.firebase.configureAppCheck
import com.example.ui.ShiftLedgerScreen
import com.example.ui.ShiftLedgerViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutFromGoogle
import com.example.ui.theme.ShiftLedgerTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    setContent {
      val context = LocalContext.current
      val settingsDataStore = remember(context) { SettingsDataStore(context.applicationContext) }
      val localSettings by
        settingsDataStore.settingsFlow.collectAsStateWithLifecycle(initialValue = PayrollSettings())
      val systemDark = isSystemInDarkTheme()
      val isDark =
        when (localSettings.themeMode) {
          AppThemeMode.SYSTEM -> systemDark
          AppThemeMode.LIGHT -> false
          AppThemeMode.DARK -> true
        }

      LaunchedEffect(isDark) {
        val barStyle =
          if (isDark) {
            SystemBarStyle.dark(Color.TRANSPARENT)
          } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
          }
        enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
      }

      ShiftLedgerTheme(darkTheme = isDark) {
        AppContent(
          isDarkTheme = isDark,
          settingsDataStore = settingsDataStore,
        )
      }
    }
  }
}

@Composable
private fun AppContent(
  isDarkTheme: Boolean,
  settingsDataStore: SettingsDataStore,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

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
    val uid = user.uid
    key(uid) {
      val viewModel: ShiftLedgerViewModel =
        viewModel(
          key = uid,
          factory =
            viewModelFactory {
              initializer {
                val app =
                  checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                  }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ShiftLedgerViewModel(
                  firestoreRepository = FirestoreShiftRepository(db),
                  legacyDatabase = AppDatabase.getInstance(app),
                  settingsDataStore = settingsDataStore,
                  currentUserId = uid,
                  currentUserEmail = user.email,
                  currentUserName = user.displayName,
                )
              }
            },
        )
      ShiftLedgerScreen(
        viewModel = viewModel,
        isDarkTheme = isDarkTheme,
        onSignOut = {
          signOutFromGoogle(
            credentialManager = credentialManager,
            scope = scope,
            onSignOutComplete = { currentUser = Firebase.auth.currentUser },
          )
        },
      )
    }
  }
}
