
package com.ultone.assistant.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import com.ultone.assistant.AppPage

private val NavGold = Color(0xFFD9AE50)
private val NavBackground = Color(0xFF111C2C)
private val NavMuted = Color(0xFF9299A5)

@Composable
fun BottomNavigationBar(
    selectedPage: AppPage,
    onPageSelected: (AppPage) -> Unit,
    onVoiceClick: () -> Unit = {}
) {
    val items = listOf(
        Triple(AppPage.HOME, "⌂", "Home"),
        Triple(AppPage.CHAT, "▤", "Chat"),
        Triple(AppPage.AGENTS, "✧", "Agents"),
        Triple(AppPage.HISTORY, "◷", "History")
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(NavBackground)
            .padding(horizontal = 5.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {

        // HOME AND CHAT

        items.take(2).forEach { item ->
            NavigationItem(
                item = item,
                selected = selectedPage == item.first,
                modifier = Modifier.weight(1f)
            ) {
                onPageSelected(item.first)
            }
        }

        // CENTER VOICE BUTTON

        Column(
            modifier = Modifier
                .weight(1f)
                .clickable {
                    onVoiceClick()
                }
                .padding(vertical = 1.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(53.dp)
                    .background(
                        NavGold,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "Tap to Speak",
                    tint = Color(0xFF080B14),
                    modifier = Modifier.size(29.dp)
                )
            }

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = "Speak",
                color = NavGold,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // AGENTS AND HISTORY

        items.drop(2).forEach { item ->
            NavigationItem(
                item = item,
                selected = selectedPage == item.first,
                modifier = Modifier.weight(1f)
            ) {
                onPageSelected(item.first)
            }
        }
    }
}

@Composable
private fun NavigationItem(
    item: Triple<AppPage, String, String>,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = item.second,
            color = if (selected) NavGold else NavMuted,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(3.dp))

        Text(
            text = item.third,
            color = if (selected) NavGold else Color.LightGray,
            fontSize = 9.sp,
            fontWeight = if (selected) {
                FontWeight.Bold
            } else {
                FontWeight.Normal
            }
        )

        if (selected) {
            Spacer(modifier = Modifier.height(3.dp))

            Box(
                modifier = Modifier
                    .width(18.dp)
                    .height(2.dp)
                    .background(
                        NavGold,
                        RoundedCornerShape(2.dp)
                    )
            )
        }
    }
}
