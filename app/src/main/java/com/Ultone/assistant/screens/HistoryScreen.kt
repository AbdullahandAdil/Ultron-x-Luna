
package com.ultone.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val HistoryBg = Color(0xFF080B14)
private val HistoryCard = Color(0xFF111827)
private val HistoryGold = Color(0xFFD9AE50)
private val HistoryText = Color(0xFFE8EDF7)
private val HistoryMuted = Color(0xFF8993A6)

@Composable
fun HistoryScreen() {

    var selectedFilter by remember {
        mutableStateOf("All")
    }

    var searchQuery by remember {
        mutableStateOf("")
    }

    val filters = listOf(
        "All",
        "Chats",
        "Agents",
        "Phone"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(HistoryBg)
            .padding(horizontal = 18.dp)
    ) {

        Spacer(modifier = Modifier.height(22.dp))

        // HEADER

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {

            Column {

                Text(
                    text = "HISTORY",
                    color = HistoryGold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 3.sp
                )

                Spacer(modifier = Modifier.height(5.dp))

                Text(
                    text = "Activity Center",
                    color = HistoryText,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(
                modifier = Modifier
                    .size(46.dp)
                    .background(
                        HistoryCard,
                        CircleShape
                    )
                    .border(
                        1.dp,
                        HistoryGold.copy(alpha = 0.45f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {

                Icon(
                    imageVector = Icons.Default.AccessTime,
                    contentDescription = "History",
                    tint = HistoryGold,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // SEARCH BAR

        OutlinedTextField(
            value = searchQuery,
            onValueChange = {
                searchQuery = it
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(
                    text = "Search your history...",
                    color = HistoryMuted
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = HistoryMuted
                )
            },
            trailingIcon = {

                if (searchQuery.isNotEmpty()) {

                    IconButton(
                        onClick = {
                            searchQuery = ""
                        }
                    ) {

                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear",
                            tint = HistoryMuted
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = HistoryText,
                unfocusedTextColor = HistoryText,
                focusedBorderColor = HistoryGold,
                unfocusedBorderColor = Color(0xFF293448),
                cursorColor = HistoryGold,
                focusedContainerColor = HistoryCard,
                unfocusedContainerColor = HistoryCard
            )
        )

        Spacer(modifier = Modifier.height(20.dp))

        // FILTER TITLE

        Text(
            text = "FILTER BY",
            color = HistoryMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )

        Spacer(modifier = Modifier.height(11.dp))

        // FILTER BUTTONS

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            filters.forEach { filter ->

                val selected = selectedFilter == filter

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(
                            if (selected) {
                                HistoryGold.copy(alpha = 0.16f)
                            } else {
                                HistoryCard
                            },
                            RoundedCornerShape(10.dp)
                        )
                        .border(
                            1.dp,
                            if (selected) {
                                HistoryGold
                            } else {
                                Color(0xFF293448)
                            },
                            RoundedCornerShape(10.dp)
                        )
                        .clickable {
                            selectedFilter = filter
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {

                    Text(
                        text = filter,
                        color = if (selected) {
                            HistoryGold
                        } else {
                            HistoryMuted
                        },
                        fontSize = 12.sp,
                        fontWeight = if (selected) {
                            FontWeight.Bold
                        } else {
                            FontWeight.Medium
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // ACTIVITY TITLE

        Text(
            text = "YOUR ACTIVITY",
            color = HistoryText,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )

        Spacer(modifier = Modifier.height(14.dp))

        // EMPTY HISTORY AREA

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {

            EmptyHistoryState(
                selectedFilter = selectedFilter,
                searchQuery = searchQuery
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun EmptyHistoryState(
    selectedFilter: String,
    searchQuery: String
) {

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                HistoryCard,
                RoundedCornerShape(20.dp)
            )
            .border(
                1.dp,
                Color(0xFF293448),
                RoundedCornerShape(20.dp)
            )
            .padding(
                horizontal = 22.dp,
                vertical = 34.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        // ICON

        Box(
            modifier = Modifier
                .size(76.dp)
                .background(
                    HistoryGold.copy(alpha = 0.10f),
                    CircleShape
                )
                .border(
                    1.dp,
                    HistoryGold.copy(alpha = 0.35f),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {

            Icon(
                imageVector = Icons.Default.AccessTime,
                contentDescription = null,
                tint = HistoryGold,
                modifier = Modifier.size(36.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // EMPTY TITLE

        Text(
            text = if (searchQuery.isNotBlank()) {
                "No Results Found"
            } else {
                "No Activity Yet"
            },
            color = HistoryText,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(9.dp))

        // EMPTY DESCRIPTION

        val description = when {

            searchQuery.isNotBlank() ->
                "No matching activity was found."

            selectedFilter == "Chats" ->
                "Your conversations with ULTRON and LUNA will appear here."

            selectedFilter == "Agents" ->
                "Your AI Agents' completed tasks will appear here."

            selectedFilter == "Phone" ->
                "Your phone actions will appear here when activity tracking is enabled."

            else ->
                "Your chats, agent tasks and phone activity will appear here."
        }

        Text(
            text = description,
            color = HistoryMuted,
            fontSize = 13.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(20.dp))

        // PRIVACY LABEL

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {

            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = HistoryGold,
                modifier = Modifier.size(14.dp)
            )

            Spacer(modifier = Modifier.width(7.dp))

            Text(
                text = "Your activity stays private",
                color = HistoryGold,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
