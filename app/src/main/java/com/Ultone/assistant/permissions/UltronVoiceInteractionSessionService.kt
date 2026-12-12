
package com.ultone.assistant.permissions

import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService

class UltronVoiceInteractionSessionService : VoiceInteractionSessionService() {

    override fun onNewSession(args: Bundle?): VoiceInteractionSession {
        return UltronVoiceInteractionSession(this)
    }
}

class UltronVoiceInteractionSession(
    service: UltronVoiceInteractionSessionService
) : VoiceInteractionSession(service)
