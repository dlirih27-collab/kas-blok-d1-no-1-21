package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.data.TreasuryRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.MainBankingShell
import com.example.ui.theme.KasBlokD1Theme
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ThemePreferences
import com.example.util.AccessRequestNotifier
import com.example.viewmodel.TreasuryViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
  private var openApprovalsTrigger by mutableIntStateOf(0)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    com.example.util.DuesReminderScheduler.rescheduleIfEnabled(this)
    AccessRequestNotifier.rescheduleIfEnabled(this)
    if (intent?.getStringExtra(AccessRequestNotifier.EXTRA_OPEN_TARGET) ==
      AccessRequestNotifier.TARGET_APPROVALS
    ) {
      openApprovalsTrigger++
    }
    enableEdgeToEdge()
    setContent {
      val context = LocalContext.current
      var themeMode by remember { mutableStateOf(ThemePreferences.load(context)) }
      KasBlokD1Theme(themeMode = themeMode) {
        KasBlokD1App(
          themeMode = themeMode,
          openApprovalsTrigger = openApprovalsTrigger,
          onThemeModeChange = { next ->
            themeMode = next
            ThemePreferences.save(context, next)
          },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    if (intent.getStringExtra(AccessRequestNotifier.EXTRA_OPEN_TARGET) ==
      AccessRequestNotifier.TARGET_APPROVALS
    ) {
      openApprovalsTrigger++
    }
  }
}

@Composable
fun KasBlokD1App(
  themeMode: ThemeMode = ThemeMode.SYSTEM,
  openApprovalsTrigger: Int = 0,
  onThemeModeChange: (ThemeMode) -> Unit = {},
) {
  val auth = Firebase.auth
  val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
  val user = currentUser

  if (user == null) {
    AuthScreen(onAuthSuccess = {})
  } else {
    val uid = user.uid
    val email = user.email
    val displayName = user.displayName
    key(uid) {
      val viewModel: TreasuryViewModel =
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
                TreasuryViewModel(
                  repository = TreasuryRepository(db = db, auth = auth),
                  currentUserId = uid,
                  currentUserEmail = email,
                  currentUserName = displayName,
                )
              }
            },
        )
      MainBankingShell(
        viewModel = viewModel,
        themeMode = themeMode,
        openApprovalsTrigger = openApprovalsTrigger,
        onThemeModeChange = onThemeModeChange,
      )
    }
  }
}
