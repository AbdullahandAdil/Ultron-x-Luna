
package com.ultone.assistant.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultone.assistant.R
import com.ultone.assistant.data.Persona
import kotlinx.coroutines.delay
import java.util.Calendar

private val Gold = Color(0xFFFFD36E)
private val Dark = Color(0xFF080B14)
private val CardDark = Color(0xFF101827)
private val UltronCyan = Color(0xFF08C7F5)
private val LunaPurple = Color(0xFFB64CFF)
private val MutedText = Color(0xFF929DB2)

@Composable
fun CustomizeScreen(
    selectedPersona: Persona,
    userName: String,
    onPersonaSelected: (Persona) -> Unit,
    onNameChanged: (String) -> Unit,
    onSave: () -> Unit,
    onSettingsClick: () -> Unit
) {
    var chosenPersona by remember {
        mutableStateOf<Persona?>(null)
    }

    var currentHour by remember {
        mutableIntStateOf(
            Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        )
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            currentHour =
                Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        }
    }

    val greeting = when (currentHour) {
        in 5..11 -> "Good Morning"
        in 12..16 -> "Good Afternoon"
        in 17..20 -> "Good Evening"
        else -> "Good Night"
    }

    val greetingIcon = when (currentHour) {
        in 5..16 -> "☀️"
        in 17..20 -> "🌇"
        else -> "🌙"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Dark)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        // HEADER

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = "☰",
                    color = Color.White,
                    fontSize = 27.sp
                )
            }

            Image(
                painter = painterResource(R.drawable.app_logo),
                contentDescription = "App Logo",
                modifier = Modifier.size(48.dp)
            )

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterEnd
            ) {
                IconButton(onClick = onSettingsClick) {
                    Text(
                        text = "⚙",
                        color = Gold,
                        fontSize = 28.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(5.dp))

        Text(
            text = "PERSONAL AI ASSISTANT",
            color = Gold,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.5.sp,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(28.dp))

        // MAIN HEADING

        Text(
            text = "CHOOSE YOUR PERSONALITY",
            color = Color(0xFFE7ECF8),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.7.sp,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(9.dp))

        Text(
            text = "One assistant. Two unique personalities.",
            color = MutedText,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(22.dp))

        // PERSONA CARDS

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PersonaChoiceCard(
                modifier = Modifier.weight(1f),
                persona = Persona.ULTRON,
                selected = chosenPersona == Persona.ULTRON,
                imageId = R.drawable.ultron_character,
                subtitle = "Professional • Intelligent • Powerful",
                accent = UltronCyan,
                onClick = {
                    chosenPersona = Persona.ULTRON
                    onPersonaSelected(Persona.ULTRON)
                }
            )

            PersonaChoiceCard(
                modifier = Modifier.weight(1f),
                persona = Persona.LUNA,
                selected = chosenPersona == Persona.LUNA,
                imageId = R.drawable.luna_character,
                subtitle = "Caring • Intelligent • Friendly",
                accent = LunaPurple,
                onClick = {
                    chosenPersona = Persona.LUNA
                    onPersonaSelected(Persona.LUNA)
                }
            )
        }

        Spacer(modifier = Modifier.height(25.dp))

        // GREETING PREVIEW

        GreetingPreviewCard(
            greeting = greeting,
            icon = greetingIcon,
            userName = userName
        )

        Spacer(modifier = Modifier.height(24.dp))

        // NAME INPUT

        Text(
            text = "WHAT SHOULD I CALL YOU?",
            color = Color(0xFFE7ECF8),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(11.dp))

        BasicTextField(
            value = userName,
            onValueChange = onNameChanged,
            singleLine = true,
            textStyle = TextStyle(
                color = Color(0xFFE7ECF8),
                fontSize = 17.sp
            ),
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    CardDark,
                    RoundedCornerShape(16.dp)
                )
                .border(
                    1.dp,
                    Color(0xFF344158),
                    RoundedCornerShape(16.dp)
                )
                .padding(
                    horizontal = 17.dp,
                    vertical = 17.dp
                ),
            decorationBox = { innerTextField ->
                Box {
                    if (userName.isEmpty()) {
                        Text(
                            text = "Enter your name",
                            color = MutedText,
                            fontSize = 17.sp
                        )
                    }
                    innerTextField()
                }
            }
        )

        Spacer(modifier = Modifier.height(23.dp))

        // SAVE BUTTON

        Button(
            onClick = {
                if (chosenPersona != null) {
                    onSave()
                }
            },
            enabled = chosenPersona != null,
            modifier = Modifier
                .fillMaxWidth()
                .height(55.dp)
                .shadow(
                    elevation = 9.dp,
                    shape = RoundedCornerShape(17.dp),
                    ambientColor = Gold.copy(alpha = 0.20f),
                    spotColor = Gold.copy(alpha = 0.25f)
                ),
            colors = ButtonDefaults.buttonColors(
                containerColor = Gold,
                contentColor = Color(0xFF15100A),
                disabledContainerColor = Color(0xFF394052),
                disabledContentColor = Color(0xFF929DB2)
            ),
            shape = RoundedCornerShape(17.dp)
        ) {
            Text(
                text = "SAVE & CONTINUE",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
        }

        Spacer(modifier = Modifier.height(27.dp))

        // FOOTER

        Text(
            text = "TOGETHER, ALWAYS...",
            color = Gold,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )

        Spacer(modifier = Modifier.height(9.dp))

        Text(
            text = "One Assistant. Two Personalities. Endless Possibilities.",
            color = MutedText,
            fontSize = 11.sp,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(22.dp))
    }
}


// PERSONA CARD

@Composable
private fun PersonaChoiceCard(
    modifier: Modifier,
    persona: Persona,
    selected: Boolean,
    imageId: Int,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit
) {
    val lift by animateDpAsState(
        targetValue = if (selected) (-5).dp else 0.dp,
        animationSpec = tween(300),
        label = "cardLift"
    )

    val borderWidth by animateDpAsState(
        targetValue = if (selected) 2.dp else 1.dp,
        animationSpec = tween(300),
        label = "cardBorderWidth"
    )

    val borderColor by animateColorAsState(
        targetValue = if (selected) accent else Color(0xFF293449),
        animationSpec = tween(300),
        label = "cardBorderColor"
    )

    val elevation by animateDpAsState(
        targetValue = if (selected) 12.dp else 3.dp,
        animationSpec = tween(300),
        label = "cardElevation"
    )

    Column(
        modifier = modifier
            .offset(y = lift)
            .shadow(
                elevation = elevation,
                shape = RoundedCornerShape(22.dp),
                ambientColor = accent.copy(alpha = 0.20f),
                spotColor = accent.copy(alpha = 0.25f)
            )
            .border(
                width = borderWidth,
                color = borderColor,
                shape = RoundedCornerShape(22.dp)
            )
            .background(
                Color(0xFF0D1523),
                RoundedCornerShape(22.dp)
            )
            .clickable(onClick = onClick)
            .padding(9.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Image(
            painter = painterResource(imageId),
            contentDescription = persona.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(13.dp))
        )

        Spacer(modifier = Modifier.height(11.dp))

        Text(
            text = persona.name,
            color = accent,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )

        Spacer(modifier = Modifier.height(7.dp))

        // TWO-LINE SUBTITLE TO PREVENT CLIPPING

        Text(
            text = subtitle,
            color = Color(0xFFE0E5F0),
            fontSize = 10.sp,
            lineHeight = 14.sp,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 28.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        Button(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (selected) accent else Color(0xFF26344A),
                contentColor = if (selected) Color.Black else Color.White
            ),
            shape = RoundedCornerShape(13.dp)
        ) {
            Text(
                text = if (selected) "✓ SELECTED" else "SELECT",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )
        }
    }
}


// GREETING PREVIEW CARD

@Composable
private fun GreetingPreviewCard(
    greeting: String,
    icon: String,
    userName: String
) {
    val gradient = Brush.linearGradient(
        colors = listOf(
            UltronCyan,
            LunaPurple,
            Gold
        )
    )

    val floatingTransition = rememberInfiniteTransition(
        label = "greetingFloat"
    )

    val floatingOffset by floatingTransition.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "greetingOffset"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = floatingOffset
            }
            .background(
                gradient,
                RoundedCornerShape(24.dp)
            )
            .padding(1.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF101D31),
                            Color(0xFF171225)
                        )
                    ),
                    RoundedCornerShape(23.dp)
                )
                .padding(
                    horizontal = 14.dp,
                    vertical = 17.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "GREETING PREVIEW",
                color = MutedText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.8.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = icon,
                fontSize = 34.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "$greeting, ${userName.ifBlank { "Boss" }}!",
                color = Gold,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(9.dp))

            Text(
                text = "Your assistant is ready for you.",
                color = MutedText,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
