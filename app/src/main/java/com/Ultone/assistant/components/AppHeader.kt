
package com.ultone.assistant.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultone.assistant.AppPage
import com.ultone.assistant.R

private val HeaderBackground = Color(0xFF080B14)
private val HeaderGold = Color(0xFFFFD36E)
private val HeaderLine = Color(0xFF263448)

@Composable
fun AppHeader(
    onNavigate: (AppPage) -> Unit,
    onSettingsClick: () -> Unit
) {
    var menuExpanded by remember {
        mutableStateOf(false)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(HeaderBackground)
    ) {

        // MAIN HEADER

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {

            // LEFT MENU

            Box(
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                IconButton(
                    onClick = {
                        menuExpanded = true
                    }
                ) {
                    Text(
                        text = "☰",
                        color = Color.White,
                        fontSize = 34.sp
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = {
                        menuExpanded = false
                    },
                    modifier = Modifier.background(
                        Color(0xFF111C2C)
                    )
                ) {
                    val menuItems = listOf(
                        "Home" to AppPage.HOME,
                        "Chat" to AppPage.CHAT,
                        "Agents" to AppPage.AGENTS,
                        "History" to AppPage.HISTORY,
                        "About" to AppPage.ABOUT,
                        "Settings" to AppPage.SETTINGS
                    )

                    menuItems.forEach { item ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = item.first,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onNavigate(item.second)
                            }
                        )
                    }
                }
            }

            // CENTER CROWN LOGO

            Image(
                painter = painterResource(
                    id = R.drawable.app_logo
                ),
                contentDescription = "Ultron x Luna Logo",
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(96.dp)
            )

            // RIGHT SETTINGS

            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                Text(
                    text = "⚙",
                    color = HeaderGold,
                    fontSize = 36.sp
                )
            }
        }

        // HEADER BOTTOM LINE

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .height(1.dp)
                .background(HeaderLine)
        )
    }
}
