
package com.ultone.assistant.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import com.ultone.assistant.data.AIConversationMessage
import com.ultone.assistant.data.AIService
import com.ultone.assistant.data.Persona
import com.ultone.assistant.data.SecureChatHistoryStorage
import com.ultone.assistant.voice.AssistantSpeechController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.Call
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicReference

private val ChatGold = Color(0xFFD9AE50)
private val ChatDark = Color(0xFF080B14)
private val ChatCard = Color(0xFF111C2C)

private data class ChatMessage(
    val text: String,
    val isUser: Boolean
)

// SAVE ENCRYPTED CHAT HISTORY

private fun saveChatHistory(
    context: Context,
    persona: Persona,
    messages: List<ChatMessage>
) {
    try {
        val array = JSONArray()

        messages.forEach {
            array.put(
                JSONObject()
                    .put("text", it.text)
                    .put("isUser", it.isUser)
            )
        }

        SecureChatHistoryStorage.save(
            context,
            persona,
            array.toString()
        )

    } catch (error: Exception) {
        error.printStackTrace()
    }
}

// LOAD AND MIGRATE CHAT HISTORY

private fun loadChatHistory(
    context: Context,
    persona: Persona
): List<ChatMessage> {

    fun parseHistory(saved: String): List<ChatMessage> {
        val array = JSONArray(saved)
        val result = mutableListOf<ChatMessage>()

        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)

            result.add(
                ChatMessage(
                    text = item.optString("text", ""),
                    isUser = item.optBoolean("isUser", false)
                )
            )
        }

        return result
    }

    return try {

        val secureHistory = SecureChatHistoryStorage.load(
            context,
            persona
        )

        if (!secureHistory.isNullOrBlank()) {
            return parseHistory(secureHistory)
        }

        val oldPreferences = context.getSharedPreferences(
            "ultone_chat_history",
            Context.MODE_PRIVATE
        )

        val oldKey = "chat_${persona.name}"

        val oldHistory = oldPreferences.getString(
            oldKey,
            null
        )

        if (oldHistory.isNullOrBlank()) {
            emptyList()
        } else {

            val oldMessages = parseHistory(oldHistory)

            SecureChatHistoryStorage.save(
                context,
                persona,
                oldHistory
            )

            val verified = SecureChatHistoryStorage.load(
                context,
                persona
            )

            if (verified == oldHistory) {
                oldPreferences.edit()
                    .remove(oldKey)
                    .apply()
            }

            oldMessages
        }

    } catch (error: Exception) {
        error.printStackTrace()
        emptyList()
    }
}

// PREPARE RECENT CONVERSATION FOR GEMINI

private fun getConversationContext(
    messages: List<ChatMessage>
): List<AIConversationMessage> {

    return messages
        .filter { it.text.isNotBlank() }
        .takeLast(10)
        .map {
            AIConversationMessage(
                text = it.text,
                isUser = it.isUser
            )
        }
}

@Composable
fun ChatScreen(
    selectedPersona: Persona,
    userName: String
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()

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

    var attachmentMenuExpanded by remember {
        mutableStateOf(false)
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

    // SPEECH STATE

    var speechStatus by remember {
        mutableStateOf("Voice ready when model is available")
    }

    var speechJob by remember {
        mutableStateOf<Job?>(null)
    }

    val speechController = remember(context) {
        AssistantSpeechController(context) { status ->
            speechStatus = status
        }
    }

    // RELEASE VOICE ENGINE WHEN CHAT SCREEN IS DESTROYED

    DisposableEffect(speechController) {
        onDispose {
            speechJob?.cancel()
            speechController.stop()

            CoroutineScope(
                SupervisorJob() + Dispatchers.IO
            ).launch {
                speechController.release()
            }
        }
    }

    val messages = remember(context, selectedPersona) {
        mutableStateListOf<ChatMessage>().apply {
            addAll(
                loadChatHistory(
                    context,
                    selectedPersona
                )
            )
        }
    }

    val listState = rememberLazyListState()

    val activeImageCall = remember {
        AtomicReference<Call?>(null)
    }

    var imageJob by remember {
        mutableStateOf<Job?>(null)
    }

    // STOP CURRENT SPEECH

    fun stopAssistantSpeech() {
        speechJob?.cancel()
        speechJob = null
        speechController.stop()
    }

    // SPEAK ONLY THE COMPLETED ASSISTANT RESPONSE

    fun speakCompletedReply(answerIndex: Int) {
        if (answerIndex !in messages.indices) return

        val answerText = messages[answerIndex].text.trim()

        if (
            answerText.isBlank() ||
            answerText.startsWith("Error:")
        ) {
            return
        }

        stopAssistantSpeech()

        speechJob = scope.launch {
            speechController.speak(
                text = answerText,
                persona = selectedPersona
            )
        }
    }

    // FIRST GREETING

    LaunchedEffect(selectedPersona, userName) {
        if (messages.isEmpty()) {
            messages.add(
                ChatMessage(
                    text = "Hello ${userName.ifBlank { "Boss" }}! I'm ${selectedPersona.name}. How can I help you today?",
                    isUser = false
                )
            )

            saveChatHistory(
                context,
                selectedPersona,
                messages
            )
        }
    }

    // AUTO SCROLL

    LaunchedEffect(
        messages.size,
        messages.lastOrNull()?.text
    ) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(
                messages.lastIndex
            )
        }
    }

    // GALLERY PICKER

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->

        if (uri != null) {
            try {
                val mime = context.contentResolver
                    .getType(uri) ?: "image/jpeg"

                val allowed = setOf(
                    "image/jpeg",
                    "image/png",
                    "image/webp",
                    "image/gif"
                )

                if (mime !in allowed) {
                    throw Exception(
                        "Abhi sirf image files supported hain."
                    )
                }

                val bytes = context.contentResolver
                    .openInputStream(uri)
                    ?.use { it.readBytes() }
                    ?: throw Exception(
                        "Image read nahi ho saki"
                    )

                if (
                    bytes.isEmpty() ||
                    bytes.size > 15 * 1024 * 1024
                ) {
                    throw Exception(
                        "Image 15 MB se chhoti honi chahiye"
                    )
                }

                val bitmap = BitmapFactory.decodeByteArray(
                    bytes,
                    0,
                    bytes.size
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

    // CHECK MEDIA ACCESS AND OPEN GALLERY

    fun openGallery() {

        val preferences = context.getSharedPreferences(
            "ultron_media_settings",
            Context.MODE_PRIVATE
        )

        val mediaMode = preferences.getString(
            "media_access_mode",
            "PICK"
        ) ?: "PICK"

        if (mediaMode == "DENIED") {
            Toast.makeText(
                context,
                "Media access denied. Permissions Setup se Pick ya Allow All select karein.",
                Toast.LENGTH_LONG
            ).show()

            return
        }

        galleryLauncher.launch(
            PickVisualMediaRequest(
                ActivityResultContracts
                    .PickVisualMedia.ImageOnly
            )
        )
    }

    // CAMERA

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->

        if (bitmap != null) {
            try {
                val output =
                    java.io.ByteArrayOutputStream()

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

    // SEND TEXT THROUGH GEMINI API

    fun sendTextMessage() {

        val userText = message.trim()

        if (userText.isBlank() || isSending) {
            return
        }

        stopAssistantSpeech()

        val conversationHistory = getConversationContext(
            messages.toList()
        )

        messages.add(
            ChatMessage(userText, true)
        )

        val answerIndex = messages.size

        messages.add(
            ChatMessage("", false)
        )

        saveChatHistory(
            context,
            selectedPersona,
            messages
        )

        message = ""
        isSending = true

        imageJob = scope.launch {
            try {

                AIService.streamReply(
                    context = context,
                    message = userText,
                    persona = selectedPersona,
                    conversationHistory = conversationHistory,
                    onCallCreated = { call ->
                        activeImageCall.set(call)
                    }
                ).collect { chunk ->

                    if (answerIndex in messages.indices) {

                        val old = messages[answerIndex]

                        messages[answerIndex] = old.copy(
                            text = old.text + chunk
                        )
                    }
                }

                saveChatHistory(
                    context,
                    selectedPersona,
                    messages
                )

                // SPEAK AFTER COMPLETE GEMINI RESPONSE
                speakCompletedReply(answerIndex)

            } catch (error: CancellationException) {
                throw error

            } catch (error: Exception) {

                if (answerIndex in messages.indices) {

                    val old = messages[answerIndex]

                    messages[answerIndex] = old.copy(
                        text = "Error: ${error.message ?: "Request failed"}"
                    )
                }

                saveChatHistory(
                    context,
                    selectedPersona,
                    messages
                )

            } finally {

                activeImageCall.set(null)
                isSending = false
                imageJob = null
            }
        }
    }

    // SEND IMAGE USING GEMINI API

    fun sendImageMessage() {

        val userText = message.trim()
        val imageBytes = selectedImageBytes ?: return
        val imageMime = selectedImageMime

        if (isSending) return

        stopAssistantSpeech()

        val conversationHistory = getConversationContext(
            messages.toList()
        )

        val displayText = buildString {

            if (userText.isNotBlank()) {
                append(userText)
            }

            if (isNotEmpty()) {
                append("\n\n")
            }

            append("📷 Image attached")
        }

        messages.add(
            ChatMessage(displayText, true)
        )

        val answerIndex = messages.size

        messages.add(
            ChatMessage("", false)
        )

        saveChatHistory(
            context,
            selectedPersona,
            messages
        )

        message = ""
        selectedImageBytes = null
        selectedImageBitmap = null

        isSending = true

        imageJob = scope.launch {
            try {

                AIService.streamReply(
                    context = context,
                    message = userText,
                    persona = selectedPersona,
                    imageBytes = imageBytes,
                    imageMimeType = imageMime,
                    conversationHistory = conversationHistory,
                    onCallCreated = { call ->
                        activeImageCall.set(call)
                    }
                ).collect { chunk ->

                    if (answerIndex in messages.indices) {

                        val old = messages[answerIndex]

                        messages[answerIndex] = old.copy(
                            text = old.text + chunk
                        )
                    }
                }

                saveChatHistory(
                    context,
                    selectedPersona,
                    messages
                )

                // SPEAK AFTER COMPLETE IMAGE RESPONSE
                speakCompletedReply(answerIndex)

            } catch (error: CancellationException) {
                throw error

            } catch (error: Exception) {

                if (answerIndex in messages.indices) {

                    val old = messages[answerIndex]

                    messages[answerIndex] = old.copy(
                        text = "Error: ${error.message ?: "Request failed"}"
                    )
                }

                saveChatHistory(
                    context,
                    selectedPersona,
                    messages
                )

            } finally {

                activeImageCall.set(null)
                isSending = false
                imageJob = null
            }
        }
    }

    // SEND MESSAGE

    fun sendMessage() {

        if (selectedImageBytes != null) {
            sendImageMessage()
        } else {
            sendTextMessage()
        }
    }

    // STOP GENERATION

    fun stopGeneration() {

        activeImageCall.getAndSet(null)?.cancel()

        imageJob?.cancel()
        imageJob = null

        stopAssistantSpeech()

        isSending = false

        saveChatHistory(
            context,
            selectedPersona,
            messages
        )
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {

                Column(
                    modifier = Modifier.weight(1f)
                ) {

                    Text(
                        text = "${selectedPersona.name} CHAT",
                        color = ChatGold,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )

                    Spacer(
                        modifier = Modifier.height(5.dp)
                    )

                    Text(
                        text = if (isSending) {
                            "${selectedPersona.name} is responding..."
                        } else {
                            speechStatus
                        },
                        color = themeColor,
                        fontSize = 12.sp
                    )
                }

                if (speechJob?.isActive == true) {
                    TextButton(
                        onClick = {
                            stopAssistantSpeech()
                        }
                    ) {
                        Text(
                            "Stop Voice",
                            color = Color(0xFFFF7777),
                            fontSize = 12.sp
                        )
                    }
                }
            }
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

                Spacer(
                    modifier = Modifier.width(12.dp)
                )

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
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            // ATTACHMENT MENU

            Box {

                FilledTonalButton(
                    onClick = {
                        attachmentMenuExpanded = true
                    },
                    enabled = !isSending,
                    modifier = Modifier.size(46.dp),
                    shape = CircleShape,
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = ChatCard,
                        contentColor = themeColor
                    )
                ) {

                    Text(
                        "+",
                        fontSize = 27.sp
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
                            Text(
                                "🖼 Gallery",
                                color = Color.White
                            )
                        },
                        onClick = {
                            attachmentMenuExpanded = false
                            openGallery()
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Text(
                                "📷 Camera",
                                color = Color.White
                            )
                        },
                        onClick = {
                            attachmentMenuExpanded = false
                            cameraLauncher.launch(null)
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
                modifier = Modifier.size(48.dp),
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
                        modifier = Modifier.weight(
                            1f,
                            fill = false
                        )
                    )

                    if (isStreaming && text.isNotEmpty()) {

                        Text(
                            " ▍",
                            color = themeColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
