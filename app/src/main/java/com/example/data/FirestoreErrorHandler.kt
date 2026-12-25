package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE
}

object FirestoreErrorHandler {
    private const val TAG = "FirestoreSync"

    fun handleFirestoreError(
        error: Throwable,
        operationType: OperationType,
        path: String
    ): IllegalStateException {
        val currentUser = try {
            Firebase.auth.currentUser
        } catch (_: Exception) {
            null
        }
        val providerArray = JSONArray()
        currentUser?.providerData?.forEach { info ->
            providerArray.put(
                JSONObject().apply {
                    put("providerId", info.providerId)
                    put("hasEmail", !info.email.isNullOrBlank())
                }
            )
        }
        val payload = JSONObject().apply {
            put("error", error.message ?: error::class.java.simpleName)
            put("operationType", operationType.name)
            put("path", path)
            put(
                "authInfo",
                JSONObject().apply {
                    put("isSignedIn", currentUser != null)
                    put("userId", currentUser?.uid ?: "")
                    put("providerCount", providerArray.length())
                    put("providers", providerArray)
                }
            )
        }
        Log.e(TAG, payload.toString(), error)
        return IllegalStateException("Falha na sincronização (${operationType.name}): ${error.message}", error)
    }
}
