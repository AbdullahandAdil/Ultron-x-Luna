
package com.ultone.assistant.permissions

import android.service.voice.VoiceInteractionService
import android.util.Log

class UltronVoiceInteractionService : VoiceInteractionService() {

    override fun onReady() {
        super.onReady()

        Log.d(
            "UltronVoiceService",
            "Voice interaction service is ready"
        )
    }

    override fun onShutdown() {
        Log.d(
            "UltronVoiceService",
            "Voice interaction service is shutting down"
        )

        super.onShutdown()
    }
}
