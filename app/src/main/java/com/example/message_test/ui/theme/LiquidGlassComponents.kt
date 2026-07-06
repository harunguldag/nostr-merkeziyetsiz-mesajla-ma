package com.example.message_test.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ─── Shapes ───
val GlassShape = RoundedCornerShape(20.dp)
val GlassBubbleShape = RoundedCornerShape(18.dp)
val GlassInputShape = RoundedCornerShape(24.dp)
val GlassSmallShape = RoundedCornerShape(14.dp)

// ─── Background Gradient ───
val LiquidGlassGradient = Brush.verticalGradient(
    colors = listOf(GlassBgStart, GlassBgEnd)
)

val LiquidGlassDiagonalGradient = Brush.linearGradient(
    colors = listOf(GlassBgStart, Color(0xFF111B33), GlassBgEnd),
    start = Offset.Zero,
    end = Offset.Infinite
)

val MyBubbleGradient = Brush.horizontalGradient(
    colors = listOf(GlassBubbleMineStart, GlassBubbleMineEnd)
)

// ─── Reusable Composables ───

/** Full-screen gradient background wrapper */
@Composable
fun LiquidGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LiquidGlassDiagonalGradient),
        content = content
    )
}

/** Frosted glass card with subtle border */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier
            .border(1.dp, GlassBorderSubtle, GlassShape),
        shape = GlassShape,
        colors = CardDefaults.cardColors(containerColor = GlassSurface),
        content = content
    )
}

/** Glass-styled top bar with rounded bottom corners */
@Composable
fun GlassTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    navigationIcon: @Composable (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val topBarShape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(topBarShape)
            .background(GlassSurfaceLight)
            .border(width = 0.5.dp, color = GlassBorderSubtle, shape = topBarShape)
            .statusBarsPadding()
            .padding(start = 8.dp, end = 8.dp, top = 2.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        navigationIcon?.invoke()
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = if (navigationIcon != null) 4.dp else 16.dp)
        ) {
            Text(
                title,
                color = GlassTextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Normal
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    color = GlassCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Light
                )
            }
        }
        actions()
    }
}

/** Glass-styled text input field */
@Composable
fun GlassInputField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Mesaj...",
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    label: (@Composable () -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        placeholder = { Text(placeholder, color = GlassTextMuted) },
        singleLine = singleLine,
        maxLines = maxLines,
        label = label,
        shape = GlassInputShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = GlassTextPrimary,
            unfocusedTextColor = GlassTextPrimary,
            focusedContainerColor = GlassSurface,
            unfocusedContainerColor = GlassSurface,
            focusedBorderColor = GlassCyan.copy(alpha = 0.5f),
            unfocusedBorderColor = GlassBorderSubtle,
            cursorColor = GlassCyan
        )
    )
}

/** Primary gradient button */
@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = GlassInputShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = GlassCyan,
            contentColor = GlassBgStart,
            disabledContainerColor = GlassCyan.copy(alpha = 0.3f),
            disabledContentColor = GlassBgStart.copy(alpha = 0.5f)
        ),
        content = content
    )
}

/** Secondary glass-styled button */
@Composable
fun GlassSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = GlassInputShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = GlassSurface,
            contentColor = GlassTextPrimary,
            disabledContainerColor = GlassSurface.copy(alpha = 0.3f),
            disabledContentColor = GlassTextMuted
        ),
        content = content
    )
}

/** Glowing FAB */
@Composable
fun GlassFAB(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    FloatingActionButton(
        onClick = onClick,
        modifier = modifier,
        containerColor = GlassViolet,
        contentColor = Color.White,
        shape = RoundedCornerShape(18.dp),
        content = icon
    )
}

/** Small mini-FAB */
@Composable
fun GlassSmallFAB(
    onClick: () -> Unit,
    containerColor: Color = GlassCyan,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    SmallFloatingActionButton(
        onClick = onClick,
        modifier = modifier
            .border(1.dp, containerColor.copy(alpha = 0.3f), RoundedCornerShape(14.dp)),
        containerColor = containerColor.copy(alpha = 0.85f),
        contentColor = GlassBgStart,
        shape = RoundedCornerShape(14.dp),
        content = icon
    )
}

/** Glowing avatar circle */
@Composable
fun GlassAvatar(
    letter: String,
    modifier: Modifier = Modifier,
    size: Dp = 50.dp,
    backgroundColor: Color = GlassViolet.copy(alpha = 0.25f),
    textColor: Color = GlassViolet,
    glowColor: Color = GlassVioletGlow
) {
    Box(
        modifier = modifier
            .size(size)
            .border(1.5.dp, glowColor, CircleShape)
            .background(backgroundColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = letter,
            color = textColor,
            fontSize = (size.value * 0.4f).sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/** Icon avatar for groups etc. */
@Composable
fun GlassIconAvatar(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 50.dp,
    backgroundColor: Color = GlassCyan.copy(alpha = 0.15f),
    iconTint: Color = GlassCyan,
    glowColor: Color = GlassCyanGlow
) {
    Box(
        modifier = modifier
            .size(size)
            .border(1.5.dp, glowColor, CircleShape)
            .background(backgroundColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(size * 0.55f)
        )
    }
}

/** Glass message bubble */
@Composable
fun GlassBubble(
    isMe: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .let {
                if (isMe)
                    it
                        .clip(GlassBubbleShape)
                        .background(GlassBubbleMineStart)
                        .border(0.5.dp, GlassCyan.copy(alpha = 0.2f), GlassBubbleShape)
                else
                    it
                        .clip(GlassBubbleShape)
                        .background(GlassBubbleTheirs)
                        .border(0.5.dp, GlassBorderSubtle, GlassBubbleShape)
            }
            .padding(12.dp)
    ) {
        Column(content = content)
    }
}
