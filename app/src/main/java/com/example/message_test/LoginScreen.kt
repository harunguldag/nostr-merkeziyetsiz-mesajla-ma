package com.example.message_test

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.message_test.ui.theme.*

@Composable
fun LoginScreen(onLogin: (String) -> Unit) {
    var username by remember { mutableStateOf("") }

    LiquidGlassBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Glowing title
            Text(
                text = "Nostr Chat",
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                color = GlassCyan,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            Text(
                text = "Şifreli • Merkeziyetsiz",
                fontSize = 14.sp,
                color = GlassTextSecondary,
                modifier = Modifier.padding(bottom = 48.dp)
            )

            // Glass input card
            GlassCard(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        "Giriş Yap",
                        color = GlassTextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    GlassInputField(
                        value = username,
                        onValueChange = { username = it },
                        placeholder = "Kullanıcı adı girin",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    GlassButton(
                        onClick = { if (username.isNotBlank()) onLogin(username) },
                        enabled = username.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text("Sohbete Başla", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
