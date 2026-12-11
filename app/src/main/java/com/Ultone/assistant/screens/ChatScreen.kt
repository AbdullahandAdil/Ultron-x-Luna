
package com.ultone.assistant.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultone.assistant.data.AIService
import com.ultone.assistant.data.AppPreferences
import com.ultone.assistant.data.Persona
import com.ultone.assistant.voice.StreamingSpeech
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.Call
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference

private val ChatGold = Color(0xFFD9AE50)
private val ChatDark = Color(0xFF080B14)
private val ChatCard = Color(0xFF111C2C)

private data class ChatMessage(
    val text: String,
    val isUser: Boolean
)

// SAVE CHAT HISTORY

private fun saveChatHistory(
    context: Context,
    persona: Persona,
    messages: List<ChatMessage>
) {
    try {
        val jsonArray = JSONArray()

        messages.forEach { chatMessage ->
            jsonArray.put(
                JSONObject()
                    .put("text", chatMessage.text)
                    .put("isUser", chatMessage.isUser)
            )
        }

        context.getSharedPreferences(
            "ultone_chat_history",
            Context.MODE_PRIVATE
        ).edit()
            .putString(
                "chat_${persona.name}",
                jsonArray.toString()
            )
            .apply()

    } catch (e: Exception) {
        e.printStackTrace()
    }
}

// LOAD CHAT HISTORY

private fun loadChatHistory(
    context: Context,
    persona: Persona
): List<ChatMessage> {
    return try {
        val savedData = context.getSharedPreferences(
            "ultone_chat_history",
            Context.MODE_PRIVATE
        ).getString("chat_${persona.name}", null)

        if (savedData.isNullOrBlank()) {
            emptyList()
        } else {
            val jsonArray = JSONArray(savedData)
            val result = mutableListOf<ChatMessage>()

            for (i in 0 until jsonArray.length()) {
                val item = jsonArray.getJSONObject(i)

                result.add(
                    ChatMessage(
                        text = item.optString("text", ""),
                        isUser = item.optBoolean("isUser", false)
                    )
                )
            }

            result
        }

    } catch (e: Exception) {
        emptyList()
    }
}

@Composable
fun ChatScreen(
    selectedPersona: Persona,
    userName: String
) {
    val context = LocalContext.current.applicationContext

    val themeColor = when (selectedPersona) {
        Persona.ULTRON -> Color(0xFF24DFFF)
        Persona.LUNA -> Color(0xFFBD65FF)
    }

    var message by remember {
        mutableStateOf("")
    }

    var isSending by remember {
        mutableStateOf(false)
    }

    var stopRequested by remember {
        mutableStateOf(false)
    }

    var attachmentMenuExpanded by remember {
        mutableStateOf(false)
    }

    var voiceEnabled by remember {
        mutableStateOf(AppPreferences.isVoiceEnabled(context))
    }

    var selectedImageBytes by remember {
        mutableStateOf<ByteArray?>(null)
    }

    var selectedImageMime by remember {
        mutableStateOf("image/jpeg")
    }

    var selectedImageBitmap by remember {
        mutableStateOf<Bitmap?>(null)
    }

    val messages = remember(context, selectedPersona) {
        mutableStateListOf<ChatMessage>().apply {
            addAll(loadChatHistory(context, selectedPersona))
        }
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // GEMINI TTS

    val speech = remember(context, selectedPersona) {
        StreamingSpeech(context, selectedPersona)
    }

    DisposableEffect(speech) {
        onDispose {
            speech.release()
        }
    }

    // ACTIVE GEMINI REQUEST

    val activeCall = remember {
        AtomicReference<Call?>(null)
    }

    var sendJob by remember {
        mutableStateOf<Job?>(null)
    }

    // STOP GENERATION AND AUDIO

    fun stopGeneration() {
        stopRequested = true

        activeCall.getAndSet(null)?.cancel()

        speech.stop()

        sendJob?.cancel()
        sendJob = null

        isSending = false

        saveChatHistory(
            context,
            selectedPersona,
            messages
        )
    }

    // GALLERY PICKER

    val galleryLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.PickVisualMedia()
        ) { uri ->

            if (uri != null) {
                try {
                    val mime = context.contentResolver
                        .getType(uri) ?: "image/jpeg"

                    val allowedTypes = setOf(
                        "image/jpeg",
                        "image/png",
                        "image/webp",
                        "image/gif"
                    )

                    if (mime !in allowedTypes) {
                        throw Exception("Unsupported image format")
                    }

                    val bytes = context.contentResolver
                        .openInputStream(uri)
                        ?.use { it.readBytes() }
                        ?: throw Exception("Unable to read image")

                    if (bytes.isEmpty()) {
                        throw Exception("Image is empty")
                    }

                    if (bytes.size > 15 * 1024 * 1024) {
                        throw Exception(
                            "Image must be smaller than 15 MB"
                        )
                    }

                    val bitmap = BitmapFactory.decodeByteArray(
                        bytes, 0, bytes.size
                    ) ?: throw Exception("Invalid image")

                    selectedImageBytes = bytes
                    selectedImageMime = mime
                    selectedImageBitmap = bitmap

                } catch (error: Exception) {
                    Toast.makeText(
                        context,
                        error.message ?: "Image selection failed",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }

    // CAMERA

    val cameraLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.TakePicturePreview()
        ) { bitmap ->

            if (bitmap != null) {
                try {
                    val output = java.io.ByteArrayOutputStream()

                    bitmap.compress(
                        Bitmap.CompressFormat.JPEG,
                        90,
                        output
                    )

                    selectedImageBytes = output.toByteArray()
                    selectedImageMime = "image/jpeg"
                    selectedImageBitmap = bitmap

                } catch (error: Exception) {
                    Toast.makeText(
                        context,
                        "Camera image failed",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }

    // VOICE INPUT

    val voiceLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->

            if (result.resultCode == android.app.Activity.RESULT_OK) {
                val spokenText = result.data
                    ?.getStringArrayListExtra(
                        RecognizerIntent.EXTRA_RESULTS
                    )
                    ?.firstOrNull()

                if (!spokenText.isNullOrBlank()) {
                    message = if (message.isBlank()) {
                        spokenText
                    } else {
                        "$message $spokenText"
                    }
                }
            }
        }

    // OPEN VOICE INPUT

    fun openVoiceInput() {
        try {
            val intent = Intent(
                RecognizerIntent.ACTION_RECOGNIZE_SPEECH
            ).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )

                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE,
                    Locale.getDefault().toLanguageTag()
                )

                putExtra(
                    RecognizerIntent.EXTRA_PROMPT,
                    "Speak your message"
                )
            }

            voiceLauncher.launch(intent)

        } catch (error: Exception) {
            Toast.makeText(
                context,
                "Voice input is not available.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // GREETING

    LaunchedEffect(selectedPersona, userName) {
        if (messages.isEmpty()) {
            messages.add(
                ChatMessage(
                    text = "Hello ${userName.ifBlank { "Boss" }}! I'm ${selectedPersona.name}. How can I help you today?",
                    isUser = false
                )
            )

            saveChatHistory(context, selectedPersona, messages)
        }
    }

    // AUTO SCROLL

    LaunchedEffect(
        messages.size,
        messages.lastOrNull()?.text,
        isSending
    ) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    // SEND MESSAGE

    fun sendMessage() {
        val userMessage = message.trim()
        val imageToSend = selectedImageBytes
        val mimeToSend = selectedImageMime

        if (
            (userMessage.isEmpty() && imageToSend == null) ||
            isSending
        ) {
            return
        }

        stopRequested = false
        voiceEnabled = AppPreferences.isVoiceEnabled(context)

        val displayMessage = buildString {
            if (userMessage.isNotBlank()) {
                append(userMessage)
            }

            if (imageToSend != null) {
                if (isNotEmpty()) append("\n\n")
                append("📷 Image attached")
            }
        }

        messages.add(
            ChatMessage(
                text = displayMessage,
                isUser = true
            )
        )

        val aiMessageIndex = messages.size

        messages.add(
            ChatMessage(
                text = "",
                isUser = false
            )
        )

        saveChatHistory(context, selectedPersona, messages)

        message = ""
        selectedImageBytes = null
        selectedImageBitmap = null
        isSending = true

        // Start a fresh TTS session for this response.
        speech.start()

        sendJob = scope.launch {

            // Audio completion ke liye wait status.
            var waitingForSpeech = false

            try {
                AIService.streamReply(
                    context = context,
                    message = userMessage,
                    persona = selectedPersona,
                    imageBytes = imageToSend,
                    imageMimeType = mimeToSend,
                    onCallCreated = { call ->
                        activeCall.set(call)

                        if (stopRequested) {
                            call.cancel()
                        }
                    }
                ).collect { chunk ->

                    // TEXT TO GEMINI TTS

                    if (voiceEnabled && !stopRequested) {
                        speech.addText(chunk)
                    }

                    // STREAMING TEXT DISPLAY

                    val pieces = Regex(
                        "\\S+\\s*|\\s+"
                    ).findAll(chunk).map {
                        it.value
                    }

                    for (piece in pieces) {
                        if (stopRequested) break

                        val currentMessage =
                            messages[aiMessageIndex]

                        messages[aiMessageIndex] =
                            currentMessage.copy(
                                text = currentMessage.text + piece
                            )

                        delay(35L)
                    }
                }

                // WAIT UNTIL GEMINI AUDIO FINISHES

                if (!stopRequested && voiceEnabled) {
                    waitingForSpeech = true

                    speech.finish(
                        onComplete = {
                            scope.launch {
                                isSending = false
                            }
                        },
                        onError = { voiceError ->
                            scope.launch {
                                if (aiMessageIndex in messages.indices) {
                                    val currentMessage =
                                        messages[aiMessageIndex]

                                    messages[aiMessageIndex] =
                                        currentMessage.copy(
                                            text = currentMessage.text +
                                                "\n\n[Voice error: $voiceError]"
                                        )

                                    saveChatHistory(
                                        context,
                                        selectedPersona,
                                        messages
                                    )
                                }
                            }
                        }
                    )
                }

                saveChatHistory(
                    context,
                    selectedPersona,
                    messages
                )

            } catch (error: CancellationException) {
                speech.stop()

                saveChatHistory(
                    context,
                    selectedPersona,
                    messages
                )

                throw error

            } catch (error: Exception) {
                speech.stop()

                if (!stopRequested) {
                    val errorMessage = error.message
                        ?: "Something went wrong. Please try again."

                    val currentMessage =
                        messages[aiMessageIndex]

                    val updatedText =
                        if (currentMessage.text.isBlank()) {
                            "Error: $errorMessage"
                        } else {
                            currentMessage.text +
                                "\n\n[Connection error: $errorMessage]"
                        }

                    messages[aiMessageIndex] =
                        currentMessage.copy(text = updatedText)
                }

                saveChatHistory(
                    context,
                    selectedPersona,
                    messages
                )

            } finally {
                activeCall.set(null)

                // Audio chal rahi ho to Stop button mat hatao.
                if (!waitingForSpeech) {
                    isSending = false
                }

                sendJob = null
            }
        }
    }

    // MAIN SCREEN

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChatDark)
            .imePadding()
            .navigationBarsPadding()
    ) {

        // HEADER

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 20.dp,
                    vertical = 15.dp
                )
        ) {
            Text(
                text = "${selectedPersona.name} CHAT",
                color = ChatGold,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )

            Spacer(modifier = Modifier.height(5.dp))

            Text(
                text = if (isSending) {
                    "${selectedPersona.name} is responding..."
                } else {
                    "Your personal conversation space"
                },
                color = themeColor,
                fontSize = 12.sp
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .height(1.dp)
                .background(Color(0xFF29384A))
        )

        // CHAT AREA

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 15.dp),
            contentPadding = PaddingValues(
                top = 20.dp,
                bottom = 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(messages) { chatMessage ->

                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn()
                ) {
                    ChatBubble(
                        text = chatMessage.text,
                        isUser = chatMessage.isUser,
                        themeColor = themeColor,
                        personaName = selectedPersona.name,
                        isStreaming = isSending &&
                            !chatMessage.isUser &&
                            chatMessage === messages.lastOrNull()
                    )
                }
            }
        }

        // IMAGE PREVIEW

        AnimatedVisibility(
            visible = selectedImageBitmap != null
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = 16.dp,
                        vertical = 5.dp
                    )
                    .clip(RoundedCornerShape(15.dp))
                    .background(ChatCard)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                selectedImageBitmap?.let { bitmap ->
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Selected image",
                        modifier = Modifier
                            .size(65.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        "Image attached",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )

                    Text(
                        "Ready to send",
                        color = Color.Gray,
                        fontSize = 11.sp
                    )
                }

                TextButton(
                    onClick = {
                        selectedImageBytes = null
                        selectedImageBitmap = null
                    }
                ) {
                    Text(
                        "Remove",
                        color = Color(0xFFFF6B6B)
                    )
                }
            }
        }

        // CHAT COMPOSER

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 12.dp,
                    vertical = 10.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {

            // ATTACHMENT MENU

            Box {
                FilledTonalButton(
                    onClick = {
                        attachmentMenuExpanded = true
                    },
                    enabled = !isSending,
                    modifier = Modifier.size(48.dp),
                    shape = CircleShape,
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = ChatCard,
                        contentColor = themeColor
                    )
                ) {
                    Text(
                        "+",
                        fontSize = 27.sp,
                        fontWeight = FontWeight.Normal
                    )
                }

                DropdownMenu(
                    expanded = attachmentMenuExpanded,
                    onDismissRequest = {
                        attachmentMenuExpanded = false
                    },
                    modifier = Modifier.background(ChatCard)
                ) {
                    DropdownMenuItem(
                        text = {
                            Text("🖼 Gallery", color = Color.White)
                        },
                        onClick = {
                            attachmentMenuExpanded = false
                            galleryLauncher.launch(
                                PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                )
                            )
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Text("📷 Camera", color = Color.White)
                        },
                        onClick = {
                            attachmentMenuExpanded = false
                            cameraLauncher.launch(null)
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Text("🎙 Voice input", color = Color.White)
                        },
                        onClick = {
                            attachmentMenuExpanded = false
                            openVoiceInput()
                        }
                    )
                }
            }

            // MESSAGE INPUT

            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(26.dp))
                    .background(ChatCard)
                    .border(
                        width = 1.dp,
                        color = themeColor.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(26.dp)
                    )
                    .padding(
                        horizontal = 16.dp,
                        vertical = 13.dp
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = message,
                    onValueChange = {
                        message = it
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(max = 110.dp),
                    textStyle = TextStyle(
                        color = Color.White,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    ),
                    cursorBrush = SolidColor(themeColor),
                    maxLines = 5,
                    decorationBox = { innerTextField ->
                        Box {
                            if (message.isEmpty()) {
                                Text(
                                    "Message...",
                                    color = Color.Gray,
                                    fontSize = 13.sp
                                )
                            }

                            innerTextField()
                        }
                    }
                )
            }

            // SEND / STOP BUTTON

            Button(
                onClick = {
                    if (isSending) {
                        stopGeneration()
                    } else {
                        sendMessage()
                    }
                },
                enabled = isSending ||
                    message.isNotBlank() ||
                    selectedImageBytes != null,
                modifier = Modifier.size(50.dp),
                shape = CircleShape,
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isSending) {
                        Color(0xFFFF5555)
                    } else {
                        themeColor
                    },
                    contentColor = Color.Black,
                    disabledContainerColor = themeColor.copy(
                        alpha = 0.35f
                    ),
                    disabledContentColor = Color.Black.copy(
                        alpha = 0.5f
                    )
                )
            ) {
                Text(
                    text = if (isSending) "■" else "➤",
                    fontSize = if (isSending) 21.sp else 23.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

// CHAT BUBBLE

@Composable
private fun ChatBubble(
    text: String,
    isUser: Boolean,
    themeColor: Color,
    personaName: String,
    isStreaming: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) {
            Arrangement.End
        } else {
            Arrangement.Start
        }
    ) {
        Column(
            modifier = Modifier.widthIn(max = 300.dp),
            horizontalAlignment = if (isUser) {
                Alignment.End
            } else {
                Alignment.Start
            }
        ) {
            Text(
                text = if (isUser) "YOU" else personaName,
                color = if (isUser) {
                    Color(0xFFB9C6D6)
                } else {
                    themeColor
                },
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
                modifier = Modifier.padding(
                    horizontal = 7.dp,
                    vertical = 5.dp
                )
            )

            Surface(
                color = if (isUser) {
                    themeColor.copy(alpha = 0.13f)
                } else {
                    ChatCard
                },
                shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = if (isUser) 18.dp else 5.dp,
                    bottomEnd = if (isUser) 5.dp else 18.dp
                ),
                modifier = Modifier.border(
                    width = 1.dp,
                    color = themeColor.copy(
                        alpha = if (isUser) 0.35f else 0.18f
                    ),
                    shape = RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isUser) 18.dp else 5.dp,
                        bottomEnd = if (isUser) 5.dp else 18.dp
                    )
                )
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = if (text.isEmpty() && isStreaming) {
                            "..."
                        } else {
                            text
                        },
                        color = Color.White,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    if (isStreaming && text.isNotEmpty()) {
                        Text(
                            text = " ▍",
                            color = themeColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
