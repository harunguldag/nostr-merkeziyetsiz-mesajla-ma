package com.example.message_test

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.message_test.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

/**
 * App-exclusive Global Chat screen.
 * Messages here are NOT visible in other Nostr clients.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalChatScreen(
    viewModel: GlobalChatViewModel,
    onBack: () -> Unit
) {
    val messages by viewModel.messages.collectAsState()
    val inputText by viewModel.inputText.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LiquidGlassDiagonalGradient)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Glass Top Bar
            GlassTopBar(
                title = "Genel Sohbet",
                subtitle = "Uygulama İçi",
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri", tint = GlassTextPrimary)
                    }
                }
            )

            // Messages
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (isLoading && messages.isEmpty()) {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = GlassCyan
                    )
                } else if (messages.isEmpty()) {
                    Text(
                        text = "Henüz mesaj yok.\nİlk mesajı siz gönderin! 👋",
                        modifier = Modifier.align(Alignment.Center),
                        color = GlassTextSecondary
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(messages, key = { it.id }) { message ->
                            GlobalChatMessageBubble(message = message)
                        }
                    }
                }
            }

            // Bottom input bar — glass surface
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GlassSurfaceLight)
                    .border(width = 0.5.dp, color = GlassBorderSubtle)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassInputField(
                    value = inputText,
                    onValueChange = { viewModel.onInputTextChanged(it) },
                    placeholder = "Mesaj yaz...",
                    modifier = Modifier.weight(1f),
                    maxLines = 3
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = { viewModel.sendMessage() },
                    enabled = inputText.isNotBlank()
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Gönder",
                        tint = if (inputText.isNotBlank()) GlassCyan else GlassTextMuted
                    )
                }
            }
        }
    }
}

@Composable
fun GlobalChatMessageBubble(message: GlobalChatMessageUI) {
    val alignment = if (message.isMe) Alignment.End else Alignment.Start

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        // Sender name (only for others' messages)
        if (!message.isMe) {
            Text(
                text = message.senderName,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = GlassCyan,
                modifier = Modifier.padding(start = 8.dp, bottom = 2.dp)
            )
        }

        GlassBubble(
            isMe = message.isMe,
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            Text(
                text = message.content,
                color = if (message.isMe) GlassBgStart else GlassTextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = formatGlobalTimestamp(message.timestamp),
                fontSize = 10.sp,
                color = if (message.isMe) GlassBgStart.copy(alpha = 0.6f) else GlassTextMuted,
                modifier = Modifier.align(Alignment.End)
            )
        }
    }
}

private fun formatGlobalTimestamp(timestamp: Long): String {
    val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    return sdf.format(Date(timestamp * 1000))
}
