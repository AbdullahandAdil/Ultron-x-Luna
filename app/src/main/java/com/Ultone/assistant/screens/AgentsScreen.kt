
package com.ultone.assistant

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val AgentBackground = Color(0xFF080B14)
private val AgentCard = Color(0xFF111827)
private val AgentWhite = Color(0xFFF5F7FF)
private val AgentMuted = Color(0xFF9AA7BB)
private val AgentGold = Color(0xFFD9AE50)

private data class AgentInfo(
    val name: String,
    val gender: String,
    val role: String,
    val description: String,
    val initials: String
)

private data class TeamInfo(
    val name: String,
    val subtitle: String,
    val color: Color,
    val agents: List<AgentInfo>
)

private val agentTeams = listOf(

    TeamInfo(
        name = "KNOWLEDGE DUO",
        subtitle = "Research & Islamic Knowledge",
        color = Color(0xFF24BFFF),
        agents = listOf(
            AgentInfo(
                "ORION", "Male",
                "Research Specialist",
                "Deep research, web search, fact checking, source verification, comparisons and detailed reports.",
                "OR"
            ),
            AgentInfo(
                "AYRA", "Female",
                "Islamic Knowledge Specialist",
                "Quran, Tafsir, Hadith, Fiqh, Islamic questions and references from authentic sources.",
                "AY"
            )
        )
    ),

    TeamInfo(
        name = "TECH TITANS",
        subtitle = "Development & Technology",
        color = Color(0xFF35D58A),
        agents = listOf(
            AgentInfo(
                "BYTE", "Male",
                "Full Stack Developer",
                "Website development, frontend, backend, databases, APIs, Android apps and deployment.",
                "BY"
            ),
            AgentInfo(
                "NOVA", "Female",
                "Universal Programmer",
                "Programming languages, debugging, software tools, technical problems, security and privacy.",
                "NV"
            )
        )
    ),

    TeamInfo(
        name = "CREATIVE STUDIO",
        subtitle = "Images, Graphics & Videos",
        color = Color(0xFFBD65FF),
        agents = listOf(
            AgentInfo(
                "PIXEL", "Male",
                "Image Creator",
                "AI images, logos, posters, banners, thumbnails, wedding cards and graphic design.",
                "PX"
            ),
            AgentInfo(
                "MIRA", "Female",
                "Video Creator",
                "Video ideas, scene planning, animation, image-to-video, editing and voice-over.",
                "MR"
            )
        )
    ),

    TeamInfo(
        name = "SOCIAL FORCE",
        subtitle = "Social Media Management",
        color = Color(0xFFFF9B42),
        agents = listOf(
            AgentInfo(
                "ECHO", "Male",
                "YouTube Manager",
                "YouTube videos, Shorts, titles, descriptions, tags, thumbnails and channel analytics.",
                "EC"
            ),
            AgentInfo(
                "ZIVA", "Female",
                "Instagram Manager",
                "Instagram Reels, captions, hashtags, covers, account management and engagement.",
                "ZV"
            )
        )
    ),

    TeamInfo(
        name = "LIFE GUARDIANS",
        subtitle = "Personal Planning & Fitness",
        color = Color(0xFFFF5E72),
        agents = listOf(
            AgentInfo(
                "TITAN", "Male",
                "Personal Planner",
                "Daily routine, reminders, goals, priorities, pending tasks and progress tracking.",
                "TI"
            ),
            AgentInfo(
                "ZARA", "Female",
                "Fitness & Nutrition Specialist",
                "Workout plans, nutrition, meal planning, water reminders and fitness progress.",
                "ZA"
            )
        )
    )
)

// Connect this set to the real task manager later.
// An Agent appears as WORKING only while its task is active.
private val workingAgentNames = emptySet<String>()

@Composable
fun AgentsScreen() {

    var expandedTeam by remember {
        mutableStateOf("KNOWLEDGE DUO")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AgentBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {

        Spacer(Modifier.height(18.dp))

        // HEADER
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "AI AGENTS",
                    color = AgentWhite,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.5.sp
                )

                Text(
                    text = "Your Personal AI Team",
                    color = AgentMuted,
                    fontSize = 12.sp
                )
            }

            Surface(
                color = AgentGold.copy(alpha = 0.12f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "10 AGENTS",
                    color = AgentGold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(
                        horizontal = 12.dp,
                        vertical = 9.dp
                    )
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        // COMMANDERS
        Text(
            text = "CHIEF COMMANDERS",
            color = AgentGold,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp
        )

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CommanderCard(
                name = "ULTRON",
                role = "Chief Commander",
                initials = "U",
                color = Color(0xFF24DFFF),
                modifier = Modifier.weight(1f)
            )

            CommanderCard(
                name = "LUNA",
                role = "Chief Coordinator",
                initials = "L",
                color = Color(0xFFBD65FF),
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(25.dp))

        // TEAM SECTION
        Text(
            text = "SPECIALIST TEAMS",
            color = AgentGold,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp
        )

        Spacer(Modifier.height(12.dp))

        agentTeams.forEach { team ->

            TeamCard(
                team = team,
                expanded = expandedTeam == team.name,
                onClick = {
                    expandedTeam =
                        if (expandedTeam == team.name) {
                            ""
                        } else {
                            team.name
                        }
                }
            )

            Spacer(Modifier.height(12.dp))
        }

        Spacer(Modifier.height(15.dp))

        // FOOTER
        Text(
            text = "POWERED BY ULTRON x LUNA",
            color = AgentMuted,
            fontSize = 10.sp,
            letterSpacing = 2.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(25.dp))
    }
}

@Composable
private fun CommanderCard(
    name: String,
    role: String,
    initials: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = AgentCard
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.15f))
                    .border(1.dp, color, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    color = color,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Black
                )
            }

            Spacer(Modifier.height(9.dp))

            Text(
                text = name,
                color = color,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black
            )

            Spacer(Modifier.height(3.dp))

            Text(
                text = role,
                color = AgentMuted,
                fontSize = 10.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun TeamCard(
    team: TeamInfo,
    expanded: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .border(
                width = 1.dp,
                color = if (expanded) {
                    team.color.copy(alpha = 0.65f)
                } else {
                    Color(0xFF263247)
                },
                shape = RoundedCornerShape(17.dp)
            )
            .clickable { onClick() },
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(
            containerColor = AgentCard
        )
    ) {

        Column(
            modifier = Modifier.padding(14.dp)
        ) {

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(team.color.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = team.name.take(1),
                        color = team.color,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = team.name,
                        color = team.color,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.6.sp
                    )

                    Spacer(Modifier.height(3.dp))

                    Text(
                        text = team.subtitle,
                        color = AgentMuted,
                        fontSize = 10.sp
                    )

                    Text(
                        text = "2 SPECIALISTS",
                        color = AgentMuted,
                        fontSize = 9.sp
                    )
                }

                Text(
                    text = if (expanded) "−" else "+",
                    color = team.color,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (expanded) {

                Spacer(Modifier.height(15.dp))

                team.agents.forEach { agent ->

                    AgentProfile(
                        agent = agent,
                        color = team.color
                    )

                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
private fun AgentProfile(
    agent: AgentInfo,
    color: Color
) {
    val isWorking = agent.name in workingAgentNames

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF080F1D))
            .padding(12.dp),
        verticalAlignment = Alignment.Top
    ) {

        // AGENT AVATAR
        Box(
            modifier = Modifier
                .size(43.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.16f))
                .border(1.dp, color.copy(alpha = 0.7f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = agent.initials,
                color = color,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black
            )
        }

        Spacer(Modifier.width(11.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = agent.name,
                    color = AgentWhite,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black
                )

                Spacer(Modifier.width(6.dp))

                Text(
                    text = agent.gender,
                    color = AgentMuted,
                    fontSize = 9.sp
                )
            }

            Spacer(Modifier.height(3.dp))

            Text(
                text = agent.role,
                color = color,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(7.dp))

            Text(
                text = agent.description,
                color = AgentMuted,
                fontSize = 10.sp,
                lineHeight = 15.sp
            )

            Spacer(Modifier.height(9.dp))

            // WORKING / IDLE STATUS
            Surface(
                color = if (isWorking) {
                    Color(0xFF123C2C)
                } else {
                    Color(0xFF252E3D)
                },
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = if (isWorking) "● WORKING" else "● IDLE",
                    color = if (isWorking) {
                        Color(0xFF48E49A)
                    } else {
                        AgentMuted
                    },
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(
                        horizontal = 9.dp,
                        vertical = 5.dp
                    )
                )
            }
        }
    }
}
