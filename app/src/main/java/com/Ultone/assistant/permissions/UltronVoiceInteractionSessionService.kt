
package com.ultone.assistant.permissions

import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import android.util.Log

class UltronVoiceInteractionSessionService :
    VoiceInteractionSessionService() {

    override fun onNewSession(
        args: Bundle?
    ): VoiceInteractionSession {

        Log.d(
            "UltronVoiceSession",
            "New voice interaction session created"
        )

        return UltronVoiceInteractionSession(this)
    }
}

class UltronVoiceInteractionSession(
    service: UltronVoiceInteractionSessionService
) : VoiceInteractionSession(service) {

    override fun onCreate() {
        super.onCreate()

        Log.d(
            "UltronVoiceSession",
            "Voice interaction session started"
        )
    }

    override fun onDestroy() {
        Log.d(
            "UltronVoiceSession",
            "Voice interaction session destroyed"
        )

        super.onDestroy()
    }
}
