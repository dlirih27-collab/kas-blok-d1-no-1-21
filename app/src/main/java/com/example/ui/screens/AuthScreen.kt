package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.data.PublicTreasurySummary
import com.example.ui.components.PrivacyPolicyDialog
import com.example.ui.theme.BankingNumberStyle
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald800
import com.example.ui.theme.Emerald900
import com.example.util.CurrencyFormat
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun AuthScreen(
  onAuthSuccess: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember { CredentialManager.create(context) }

  var isLoading by remember { mutableStateOf(false) }
  var isCheckingAutoSignIn by remember { mutableStateOf(true) }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var showPrivacyDialog by remember { mutableStateOf(false) }
  var publicSummary by remember { mutableStateOf<PublicTreasurySummary?>(null) }
  var isPublicSummaryLoaded by remember { mutableStateOf(false) }

  DisposableEffect(context) {
    val dbId = context.getString(R.string.firestore_database_id)
    val registration =
      runCatching {
          FirebaseFirestore.getInstance(dbId)
            .collection("appMeta")
            .document("publicSummary")
            .addSnapshotListener { snap, _ ->
              isPublicSummaryLoaded = true
              publicSummary =
                if (snap != null && snap.exists()) {
                  snap.toObject(
                    PublicTreasurySummary::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                  )
                } else {
                  null
                }
            }
        }
        .getOrNull()
    onDispose {
      registration?.remove()
    }
  }

  LaunchedEffect(Unit) {
    attemptAutoSignIn(
      context = context,
      credentialManager = credentialManager,
      onAuthSuccess = {
        isCheckingAutoSignIn = false
        onAuthSuccess()
      },
      onUnauthenticated = { isCheckingAutoSignIn = false },
      scope = scope,
    )
  }

  val triggerGoogleLogin: () -> Unit = {
    if (!isLoading && !isCheckingAutoSignIn) {
      errorMessage = null
      isLoading = true
      onGoogleSignInClicked(
        context = context,
        credentialManager = credentialManager,
        onAuthSuccess = {
          isLoading = false
          onAuthSuccess()
        },
        onAuthError = { msg ->
          isLoading = false
          errorMessage = msg
        },
        scope = scope,
        onAuthCancelled = { isLoading = false },
      )
    }
  }

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(Emerald900, Emerald800, MaterialTheme.colorScheme.background)
          )
        )
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(20.dp),
    contentAlignment = Alignment.Center,
  ) {
    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      shape = RoundedCornerShape(28.dp),
      elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
      modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp),
    ) {
      Column(
        modifier =
          Modifier
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Surface(
          color = Color.White,
          shape = CircleShape,
          shadowElevation = 4.dp,
          modifier = Modifier.size(84.dp),
        ) {
          Image(
            painter = painterResource(id = R.drawable.logo_blok_d1),
            contentDescription = "Logo Resmi Warga Blok D1",
            contentScale = ContentScale.Crop,
            modifier = Modifier.padding(3.dp).clip(CircleShape),
          )
        }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
          )
          Text(
            text = stringResource(R.string.tagline_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }

        // Public Current Balance Preview Card (ONLY current balance before login)
        Surface(
          color = Emerald900,
          shape = RoundedCornerShape(20.dp),
          modifier =
            Modifier
              .fillMaxWidth()
              .border(1.dp, Emerald100.copy(alpha = 0.28f), RoundedCornerShape(20.dp))
              .testTag("public_balance_preview_card"),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Default.AccountBalanceWallet,
                contentDescription = null,
                tint = Emerald100,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text =
                  publicSummary?.let { "SALDO KAS BLOK D1 (${it.currentYear})" }
                    ?: "SALDO KAS BLOK D1 SAAT INI",
                style = MaterialTheme.typography.labelMedium,
                color = Emerald100.copy(alpha = 0.9f),
                fontWeight = FontWeight.SemiBold,
              )
            }

            if (!isPublicSummaryLoaded) {
              Text(
                text = "Memuat saldo...",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.85f),
              )
            } else if (publicSummary != null) {
              Text(
                text = CurrencyFormat.formatRupiah(publicSummary!!.currentBalance),
                style = BankingNumberStyle.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold),
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("public_balance_amount_text"),
              )
            } else {
              Text(
                text = "Saldo belum tersinkron",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.85f),
              )
            }

            Surface(
              color = Color.White.copy(alpha = 0.14f),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
              ) {
                Icon(
                  imageVector = Icons.Default.Lock,
                  contentDescription = null,
                  tint = Emerald100,
                  modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text = "Ingin melihat rincian dana? Harap Login",
                  style = MaterialTheme.typography.labelMedium,
                  color = Color.White,
                  textAlign = TextAlign.Center,
                )
              }
            }
          }
        }

        Button(
          onClick = triggerGoogleLogin,
          enabled = !isLoading && !isCheckingAutoSignIn,
          shape = RoundedCornerShape(16.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          modifier =
            Modifier
              .fillMaxWidth()
              .height(54.dp)
              .testTag("google_sign_in_button"),
        ) {
          if (isLoading || isCheckingAutoSignIn) {
            CircularProgressIndicator(
              modifier = Modifier.size(22.dp),
              color = Color.White,
              strokeWidth = 2.5.dp,
            )
            Spacer(Modifier.width(10.dp))
            Text(if (isCheckingAutoSignIn) "Memeriksa sesi..." else "Memproses...")
          } else {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Login,
              contentDescription = null,
              modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = "Login Google · Lihat Rincian Dana",
              style = MaterialTheme.typography.titleMedium,
            )
          }
        }

        if (errorMessage != null) {
          Surface(
            color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = errorMessage!!,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.error,
              modifier = Modifier.padding(12.dp),
            )
          }
        }

        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FeatureHintRow(
            icon = Icons.Default.Home,
            title = "Pilih Nomor Rumah Sekali Saja",
            subtitle = "Login Google, pilih rumah (D1-01 s/d D1-21), langsung masuk lihat kas tanpa tunggu persetujuan",
          )
          FeatureHintRow(
            icon = Icons.Default.GroupAdd,
            title = "Bisa Beberapa Email per Rumah",
            subtitle = "Anggota keluarga satu rumah boleh memakai akun Google masing-masing",
          )
          FeatureHintRow(
            icon = Icons.Default.CloudSync,
            title = "Transparan & Khusus Bendahara",
            subtitle = "Semua warga dapat memantau rincian iuran & mutasi; hanya Bendahara yang dapat mengubah data",
          )
        }

        Text(
          text = stringResource(R.string.google_sign_in_desc),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )

        TextButton(
          onClick = { showPrivacyDialog = true },
          modifier = Modifier.testTag("auth_privacy_policy_button"),
        ) {
          Text(
            text = "Kebijakan Privasi Aplikasi",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
  }

  if (showPrivacyDialog) {
    PrivacyPolicyDialog(onDismiss = { showPrivacyDialog = false })
  }
}

@Composable
private fun FeatureHintRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
    shape = RoundedCornerShape(14.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(11.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
        shape = CircleShape,
        modifier = Modifier.size(34.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(7.dp),
        )
      }
      Column {
        Text(
          text = title,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
