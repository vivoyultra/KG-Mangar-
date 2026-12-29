package com.example.data.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.FirebaseApp

private const val TAG = "AppCheckInit"

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        Log.d(TAG, "Firebase initialized (App Check bypassed).")
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase", e)
    }
}

