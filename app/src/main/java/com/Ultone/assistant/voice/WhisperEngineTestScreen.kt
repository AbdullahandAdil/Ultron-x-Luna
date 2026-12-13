
package com.ultone.assistant.voice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun WhisperEngineTestScreen() {

    var testResult by remember {
        mutableStateOf("Abhi test nahi hua.")
    }

    var testing by remember {
        mutableStateOf(false)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.Top
    ) {

        Text(
            text = "WHISPER ENGINE TEST",
            style = MaterialTheme.typography.headlineSmall
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Stage 1: Native Library Check",
            style = MaterialTheme.typography.bodyLarge
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                testing = true
                testResult = WhisperNative.testEngine()
                testing = false
            },
            enabled = !testing,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (testing) "TESTING..." 
                else "TEST NATIVE ENGINE"
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "TEST RESULT",
            style = MaterialTheme.typography.titleMedium
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = testResult,
            style = MaterialTheme.typography.bodyLarge
        )
    }
}
