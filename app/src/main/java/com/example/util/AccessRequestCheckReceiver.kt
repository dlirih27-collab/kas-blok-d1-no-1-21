package com.example.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.R
import com.example.data.AccessRequest
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class AccessRequestCheckReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    if (!AccessRequestNotifier.isTreasurerDevice(context) || !AccessRequestNotifier.isBgCheckEnabled(context)) {
      return
    }
    if (Firebase.auth.currentUser == null) {
      AccessRequestNotifier.clearTreasurerSession(context)
      return
    }

    val pendingResult = goAsync()
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
      try {
        val dbId = context.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(dbId)
        val snap =
          db.collection("accessRequests")
            .whereEqualTo("status", "pending")
            .get()
            .await()
        val requests =
          snap.documents.mapNotNull { doc ->
            doc.toObject(
              AccessRequest::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          }
        AccessRequestNotifier.notifyIfNewPending(context, requests)
      } catch (_: Exception) {
        // Offline or non-treasurer account: ignore silently and retry next cycle
      } finally {
        AccessRequestNotifier.rescheduleIfEnabled(context)
        pendingResult.finish()
      }
    }
  }
}
