package com.flash.assistant.core.firebase

import android.content.Context
import android.content.Intent
import android.util.Log
import com.flash.assistant.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

data class FirebaseInitStatus(
    val isFirebaseInitialized: Boolean = false,
    val isAppCheckConfigured: Boolean = false,
    val errorMessage: String? = null,
    val debugTokenInjected: Boolean = false
) {
    val isReadyForAi: Boolean
        get() = isFirebaseInitialized && isAppCheckConfigured && errorMessage == null
}

/**
 * Coordinates safe FirebaseApp initialization (process-wide) and App Check setup (in MainActivity).
 * Prevents Gemini AI / Gemini Live from starting before FirebaseApp and App Check are ready.
 */
object FirebaseInitManager {
    private val _status = MutableStateFlow(FirebaseInitStatus())
    val status: StateFlow<FirebaseInitStatus> = _status.asStateFlow()

    @Synchronized
    fun ensureFirebaseInitialized(context: Context): Boolean {
        val appContext = context.applicationContext ?: context
        return try {
            if (FirebaseApp.getApps(appContext).isNotEmpty()) {
                _status.value = _status.value.copy(
                    isFirebaseInitialized = true,
                    errorMessage = null
                )
                return true
            }

            var initialized = FirebaseApp.initializeApp(appContext)
            if (initialized == null) {
                val options = buildOptionsFromResources(appContext)
                if (options != null) {
                    initialized = FirebaseApp.initializeApp(appContext, options)
                    Log.i(TAG, "FirebaseApp initialized via resource FirebaseOptions fallback.")
                }
            }

            val ok = initialized != null || FirebaseApp.getApps(appContext).isNotEmpty()
            _status.value = _status.value.copy(
                isFirebaseInitialized = ok,
                errorMessage = if (ok) null else "Firebase configuration missing for ${appContext.packageName}."
            )
            ok
        } catch (e: Exception) {
            Log.e(TAG, "FirebaseApp initialization failed", e)
            _status.value = _status.value.copy(
                isFirebaseInitialized = false,
                errorMessage = e.localizedMessage ?: "FirebaseApp initialization failed."
            )
            false
        }
    }

    @Synchronized
    fun configureAppCheck(context: Context, intent: Intent?) {
        val appContext = context.applicationContext ?: context
        if (!ensureFirebaseInitialized(appContext)) {
            Log.e(TAG, "Skipping App Check setup because FirebaseApp is not initialized.")
            return
        }

        try {
            var tokenInjected = _status.value.debugTokenInjected
            if (BuildConfig.DEBUG) {
                val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)

                if (!debugToken.isNullOrEmpty()) {
                    val persistenceKey = FirebaseApp.getInstance().persistenceKey
                    val prefs = appContext.getSharedPreferences(
                        "$DEBUG_STORE_PREFIX$persistenceKey",
                        Context.MODE_PRIVATE
                    )
                    // Synchronous commit() ensures the secret is written before DebugAppCheckProviderFactory reads it.
                    prefs.edit()
                        .putString(DEBUG_SECRET_KEY, debugToken)
                        .commit()
                    tokenInjected = true
                    Log.d(TAG, "App Check debug secret configured successfully.")
                } else {
                    Log.w(TAG, "No debug token found in Intent extra.")
                }

                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            } else {
                val resId = appContext.resources.getIdentifier(
                    RECAPTCHA_SITE_KEY_RES,
                    "string",
                    appContext.packageName
                )
                if (resId != 0) {
                    val siteKey = appContext.getString(resId)
                    if (siteKey.isNotBlank()) {
                        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                            RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                        )
                        Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                    } else {
                        Log.e(TAG, "recaptcha_site_key resource string is blank.")
                        _status.value = _status.value.copy(
                            isAppCheckConfigured = false,
                            errorMessage = "App Check site key is blank."
                        )
                        return
                    }
                } else {
                    Log.e(TAG, "recaptcha_site_key string resource not found in package.")
                    _status.value = _status.value.copy(
                        isAppCheckConfigured = false,
                        errorMessage = "App Check site key resource is missing."
                    )
                    return
                }
            }

            _status.value = _status.value.copy(
                isFirebaseInitialized = true,
                isAppCheckConfigured = true,
                errorMessage = null,
                debugTokenInjected = tokenInjected
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize Firebase App Check", e)
            _status.value = _status.value.copy(
                isAppCheckConfigured = false,
                errorMessage = e.localizedMessage ?: "Failed to initialize Firebase App Check."
            )
        }
    }

    /**
     * Ensures FirebaseApp is initialized before any Firebase.ai call.
     * Returns an actionable error Result if FirebaseApp or App Check is unavailable.
     */
    fun verifyReadyForAi(context: Context): Result<Unit> {
        val appContext = context.applicationContext ?: context
        if (!ensureFirebaseInitialized(appContext)) {
            val msg = _status.value.errorMessage
                ?: "Firebase is not initialized for ${appContext.packageName}. Please restart the app or tap Retry."
            return Result.failure(IllegalStateException(msg))
        }
        val current = _status.value
        if (!current.isAppCheckConfigured && !current.errorMessage.isNullOrBlank()) {
            return Result.failure(IllegalStateException(current.errorMessage))
        }
        return Result.success(Unit)
    }

    private fun buildOptionsFromResources(context: Context): FirebaseOptions? {
        fun readRes(name: String): String? {
            val id = context.resources.getIdentifier(name, "string", context.packageName)
            if (id == 0) return null
            return context.getString(id).takeIf { it.isNotBlank() }
        }

        val appId = readRes("google_app_id") ?: return null
        val apiKey = readRes("google_api_key") ?: return null
        val projectId = readRes("project_id")
        val senderId = readRes("gcm_defaultSenderId")
        val storageBucket = readRes("google_storage_bucket")

        val builder = FirebaseOptions.Builder()
            .setApplicationId(appId)
            .setApiKey(apiKey)
        if (projectId != null) builder.setProjectId(projectId)
        if (senderId != null) builder.setGcmSenderId(senderId)
        if (storageBucket != null) builder.setStorageBucket(storageBucket)
        return builder.build()
    }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    FirebaseInitManager.configureAppCheck(context, intent)
}
