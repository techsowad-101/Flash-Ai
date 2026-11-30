package com.flash.assistant

import android.app.Application
import com.flash.assistant.core.ai.AssistantEngine
import com.flash.assistant.core.ai.GeminiBrain
import com.flash.assistant.core.firebase.FirebaseInitManager
import com.flash.assistant.core.license.LicenseManager
import com.flash.assistant.core.memory.MemoryRepository
import com.flash.assistant.core.phone.PhoneController
import com.flash.assistant.core.voice.GeminiLiveClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class FlashApplication : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    lateinit var geminiBrain: GeminiBrain
        private set
    lateinit var phoneController: PhoneController
        private set
    lateinit var memoryRepository: MemoryRepository
        private set
    lateinit var liveClient: GeminiLiveClient
        private set
    lateinit var licenseManager: LicenseManager
        private set
    lateinit var assistantEngine: AssistantEngine
        private set

    override fun onCreate() {
        super.onCreate()
        // Guarantee FirebaseApp is initialized before any service or engine accesses Firebase.
        // Note: App Check configuration stays strictly in MainActivity.onCreate() with launch Intent.
        FirebaseInitManager.ensureFirebaseInitialized(this)

        geminiBrain = GeminiBrain(this)
        phoneController = PhoneController(this)
        memoryRepository = MemoryRepository(this, appScope)
        liveClient = GeminiLiveClient(this, appScope, geminiBrain, phoneController)
        licenseManager = LicenseManager(this)
        assistantEngine = AssistantEngine(
            context = this,
            scope = appScope,
            phoneController = phoneController,
            liveClient = liveClient,
            memoryRepository = memoryRepository,
            geminiBrain = geminiBrain
        )
    }

    override fun onTerminate() {
        super.onTerminate()
        liveClient.release()
    }
}
