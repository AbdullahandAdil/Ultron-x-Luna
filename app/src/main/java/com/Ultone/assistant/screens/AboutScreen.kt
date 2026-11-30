
package com.ultone.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val AboutBg = Color(0xFF080B14)
private val AboutCard = Color(0xFF111827)
private val AboutGold = Color(0xFFD9AE50)
private val AboutText = Color(0xFFE8EDF7)
private val AboutMuted = Color(0xFF8993A6)
private val AboutCyan = Color(0xFF24DFFF)
private val AboutPurple = Color(0xFFBD65FF)

@Composable
fun AboutScreen() {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AboutBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {

        Spacer(modifier = Modifier.height(24.dp))

        // HEADER

        Text(
            text = "ABOUT",
            color = AboutGold,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 3.sp
        )

        Spacer(modifier = Modifier.height(5.dp))

        Text(
            text = "ULTRON x LUNA",
            color = AboutText,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(22.dp))

        // APP IDENTITY CARD

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    AboutCard,
                    RoundedCornerShape(22.dp)
                )
                .border(
                    1.dp,
                    AboutGold.copy(alpha = 0.35f),
                    RoundedCornerShape(22.dp)
                )
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Box(
                modifier = Modifier
                    .size(92.dp)
                    .background(
                        Color(0xFF080B14),
                        CircleShape
                    )
                    .border(
                        1.dp,
                        AboutGold.copy(alpha = 0.65f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {

                Text(
                    text = "♛",
                    color = AboutGold,
                    fontSize = 54.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "ULTRON x LUNA",
                color = AboutGold,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Your Personal AI Assistant",
                color = AboutText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Two personalities. One intelligent system. One shared memory.",
                color = AboutMuted,
                fontSize = 12.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // OUR COMMANDERS

        SectionTitle("OUR COMMANDERS")

        Spacer(modifier = Modifier.height(12.dp))

        CommanderCard(
            name = "ULTRON",
            role = "CHIEF COMMANDER",
            description = "Professional, strategic and technology-focused. Leads technical decisions and manages AI Agents.",
            color = AboutCyan,
            symbol = "U"
        )

        Spacer(modifier = Modifier.height(12.dp))

        CommanderCard(
            name = "LUNA",
            role = "CHIEF COORDINATOR",
            description = "Friendly, intelligent and supportive. Understands requests, coordinates teams and checks results.",
            color = AboutPurple,
            symbol = "L"
        )

        Spacer(modifier = Modifier.height(24.dp))

        // AI AGENT SYSTEM

        SectionTitle("AI AGENT SYSTEM")

        Spacer(modifier = Modifier.height(12.dp))

        InfoCard(
            title = "10 SPECIALIZED AGENTS",
            description = "Five dedicated teams work together to handle different categories of tasks."
        )

        Spacer(modifier = Modifier.height(10.dp))

        TeamCard(
            number = "01",
            name = "KNOWLEDGE DUO",
            members = "ORION  •  AYRA",
            color = Color(0xFF55A8FF)
        )

        TeamCard(
            number = "02",
            name = "TECH TITANS",
            members = "BYTE  •  NOVA",
            color = Color(0xFF45D69A)
        )

        TeamCard(
            number = "03",
            name = "CREATIVE STUDIO",
            members = "PIXEL  •  MIRA",
            color = AboutPurple
        )

        TeamCard(
            number = "04",
            name = "SOCIAL FORCE",
            members = "ECHO  •  ZIVA",
            color = Color(0xFFFFA34D)
        )

        TeamCard(
            number = "05",
            name = "LIFE GUARDIANS",
            members = "TITAN  •  ZARA",
            color = Color(0xFFFF6464)
        )

        Spacer(modifier = Modifier.height(24.dp))

        // CORE FEATURES

        SectionTitle("CORE CONCEPT")

        Spacer(modifier = Modifier.height(12.dp))

        InfoCard(
            title = "SHARED MEMORY",
            description = "ULTRON and LUNA use one common memory system to maintain conversation context."
        )

        Spacer(modifier = Modifier.height(10.dp))

        InfoCard(
            title = "ONE ACTIVE PERSONA",
            description = "Only one Commander operates as the active personality at a time."
        )

        Spacer(modifier = Modifier.height(10.dp))

        InfoCard(
            title = "MULTI-LANGUAGE",
            description = "Designed to support communication in multiple languages."
        )

        Spacer(modifier = Modifier.height(24.dp))

        // PRIVACY

        SectionTitle("PRIVACY & CONTROL")

        Spacer(modifier = Modifier.height(12.dp))

        InfoCard(
            title = "YOUR DEVICE, YOUR CONTROL",
            description = "Phone actions and sensitive operations should follow your permissions and approval."
        )

        Spacer(modifier = Modifier.height(10.dp))

        InfoCard(
            title = "YOUR API KEYS",
            description = "The app is planned to use API keys managed by you. Keep private keys secure."
        )

        Spacer(modifier = Modifier.height(24.dp))

        // APP INFORMATION

        SectionTitle("APP INFORMATION")

        Spacer(modifier = Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    AboutCard,
                    RoundedCornerShape(16.dp)
                )
                .padding(16.dp)
        ) {

            AppInfoRow(
                label = "Application",
                value = "ULTRON x LUNA"
            )

            AppInfoRow(
                label = "Version",
                value = "1.0.0"
            )

            AppInfoRow(
                label = "Platform",
                value = "Android"
            )

            AppInfoRow(
                label = "Package",
                value = "com.ultone.assistant"
            )
        }

        Spacer(modifier = Modifier.height(25.dp))

        // FOOTER

        Text(
            text = "POWERED BY INTELLIGENCE",
            color = AboutGold,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Together, Always...",
            color = AboutMuted,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(25.dp))
    }
}

@Composable
private fun SectionTitle(title: String) {

    Text(
        text = title,
        color = AboutGold,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.5.sp
    )
}

@Composable
private fun CommanderCard(
    name: String,
    role: String,
    description: String,
    color: Color,
    symbol: String
) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                AboutCard,
                RoundedCornerShape(17.dp)
            )
            .border(
                1.dp,
                color.copy(alpha = 0.35f),
                RoundedCornerShape(17.dp)
            )
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Box(
            modifier = Modifier
                .size(54.dp)
                .background(
                    color.copy(alpha = 0.12f),
                    CircleShape
                )
                .border(
                    1.dp,
                    color.copy(alpha = 0.55f),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {

            Text(
                text = symbol,
                color = color,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {

            Text(
                text = name,
                color = color,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = role,
                color = AboutGold,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )

            Spacer(modifier = Modifier.height(7.dp))

            Text(
                text = description,
                color = AboutMuted,
                fontSize = 11.sp,
                lineHeight = 17.sp
            )
        }
    }
}

@Composable
private fun InfoCard(
    title: String,
    description: String
) {

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                AboutCard,
                RoundedCornerShape(15.dp)
            )
            .border(
                1.dp,
                Color(0xFF293448),
                RoundedCornerShape(15.dp)
            )
            .padding(16.dp)
    ) {

        Text(
            text = title,
            color = AboutText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = description,
            color = AboutMuted,
            fontSize = 11.sp,
            lineHeight = 18.sp
        )
    }
}

@Composable
private fun TeamCard(
    number: String,
    name: String,
    members: String,
    color: Color
) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 9.dp)
            .background(
                AboutCard,
                RoundedCornerShape(13.dp)
            )
            .border(
                1.dp,
                color.copy(alpha = 0.25f),
                RoundedCornerShape(13.dp)
            )
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Text(
            text = number,
            color = color,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {

            Text(
                text = name,
                color = AboutText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = members,
                color = AboutMuted,
                fontSize = 10.sp
            )
        }

        Text(
            text = "2 AGENTS",
            color = color,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun AppInfoRow(
    label: String,
    value: String
) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {

        Text(
            text = label,
            color = AboutMuted,
            fontSize = 11.sp
        )

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = value,
            color = AboutText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End
        )
    }
}
