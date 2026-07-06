package com.example.message_test

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.message_test.ui.theme.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.scale
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    private val viewModel: ChatViewModel by viewModels()
    private val globalChatViewModel: GlobalChatViewModel by viewModels()
    private val groupChatViewModel: GroupChatViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Message_testTheme {
                var activeChatKey by remember { mutableStateOf<String?>(null) }
                var activeChatName by remember { mutableStateOf("") }
                var showContactRequests by remember { mutableStateOf(false) }
                var showGlobalChat by remember { mutableStateOf(false) }
                var activeGroupId by remember { mutableStateOf<String?>(null) }
                var activeGroupName by remember { mutableStateOf("") }
                val myUsername by viewModel.myUsername.collectAsState()

                when {
                    showGlobalChat -> {
                        GlobalChatScreen(
                            viewModel = globalChatViewModel,
                            onBack = { showGlobalChat = false }
                        )
                    }
                    showContactRequests -> {
                        ContactRequestsScreen(
                            viewModel = viewModel,
                            onBack = { showContactRequests = false }
                        )
                    }
                    activeGroupId != null -> {
                        GroupChatScreen(
                            viewModel = groupChatViewModel,
                            groupName = activeGroupName,
                            onBack = {
                                activeGroupId = null
                                activeGroupName = ""
                            }
                        )
                    }
                    activeChatKey == null -> {
                        HomeScreen(
                            viewModel = viewModel,
                            onChatSelected = { contact ->
                                viewModel.openChat(contact)
                                activeChatKey = contact.pubKeyHex
                                activeChatName = contact.name
                            },
                            onShowRequests = { showContactRequests = true },
                            onGlobalChatSelected = { showGlobalChat = true },
                            onGroupSelected = { group ->
                                groupChatViewModel.openGroup(group.groupId)
                                activeGroupId = group.groupId
                                activeGroupName = group.name
                            },
                            onSettingsSelected = { activeChatKey = "SETTINGS" }
                        )
                    }
                    activeChatKey == "SETTINGS" -> {
                        SettingsScreen(
                            viewModel = viewModel,
                            onBack = { activeChatKey = null }
                        )
                    }
                    else -> {
                        ChatDetailScreen(
                            viewModel = viewModel,
                            contactName = activeChatName,
                            contactPubKey = activeChatKey ?: "",
                            myUsername = myUsername ?: "Ben",
                            onBack = {
                                activeChatKey = null
                                activeChatName = ""
                                viewModel.currentChatPubHex
                            }
                        )
                    }
                }
            }
        }
    }
}

// ─── HOME SCREEN ───
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: ChatViewModel,
    onChatSelected: (ChatContact) -> Unit,
    onShowRequests: () -> Unit,
    onGlobalChatSelected: () -> Unit,
    onGroupSelected: (com.example.message_test.data.GroupEntity) -> Unit,
    onSettingsSelected: () -> Unit
) {
    val contacts by viewModel.contacts.collectAsState()
    val pendingRequests by viewModel.pendingRequests.collectAsState()
    val pendingGroupInvites by viewModel.pendingGroupInvites.collectAsState()
    val groups by viewModel.groups.collectAsState()
    val myUsername by viewModel.myUsername.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var showFabMenu by remember { mutableStateOf(false) }

    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val myKey = viewModel.myPubKey

    val totalPendingCount = pendingRequests.size + pendingGroupInvites.size

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End) {
                if (showFabMenu) {
                    // Create Group mini-FAB
                    GlassSmallFAB(
                        onClick = {
                            showCreateGroupDialog = true
                            showFabMenu = false
                        },
                        containerColor = GlassCyan,
                        modifier = Modifier.padding(bottom = 12.dp)
                    ) {
                        Icon(Icons.Default.Group, contentDescription = "Grup Oluştur")
                    }
                    // Add Contact mini-FAB
                    GlassSmallFAB(
                        onClick = {
                            showAddDialog = true
                            showFabMenu = false
                        },
                        containerColor = GlassViolet,
                        modifier = Modifier.padding(bottom = 12.dp)
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = "Kişi Ekle")
                    }
                }
                // Main FAB
                GlassFAB(
                    onClick = { showFabMenu = !showFabMenu }
                ) {
                    Icon(
                        if (showFabMenu) Icons.Default.Close else Icons.Default.Add,
                        contentDescription = "Menü"
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LiquidGlassDiagonalGradient)
                .padding(padding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Glass Header
                GlassTopBar(
                    title = "Sohbetler",
                    actions = {
                        // Pending Requests Badge
                        if (totalPendingCount > 0) {
                            BadgedBox(
                                badge = {
                                    Badge(containerColor = GlassError) {
                                        Text("$totalPendingCount")
                                    }
                                }
                            ) {
                                IconButton(onClick = onShowRequests) {
                                    Icon(
                                        Icons.Default.PersonAdd,
                                        contentDescription = "İstekler",
                                        tint = GlassTextPrimary
                                    )
                                }
                            }
                        }
                        // Settings Button
                        IconButton(onClick = onSettingsSelected) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = "Ayarlar",
                                tint = GlassTextPrimary
                            )
                        }
                    }
                )

                // Scrollable content
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    // Global Chat Card
                    item {
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .clickable { onGlobalChatSelected() }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GlassIconAvatar(
                                    icon = Icons.Default.Public,
                                    backgroundColor = GlassCyan.copy(alpha = 0.15f),
                                    iconTint = GlassCyan,
                                    glowColor = GlassCyanGlow
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Genel Sohbet",
                                        color = GlassTextPrimary,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "Uygulama İçi • Katılmak için dokun",
                                        color = GlassCyan,
                                        fontSize = 12.sp
                                    )
                                }
                                Icon(
                                    Icons.Default.ArrowForward,
                                    contentDescription = null,
                                    tint = GlassTextSecondary
                                )
                            }
                        }
                    }

                    // Groups Section
                    if (groups.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "Gruplar",
                                color = GlassTextSecondary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                        items(groups) { group ->
                            GroupItem(group = group, onClick = { onGroupSelected(group) })
                        }
                    }

                    // Private Chats Section
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Özel Sohbetler",
                            color = GlassTextSecondary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }

                    if (contacts.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        Icons.Default.Chat,
                                        contentDescription = null,
                                        tint = GlassTextMuted,
                                        modifier = Modifier.size(64.dp)
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text("Henüz sohbet yok.", color = GlassTextSecondary)
                                    Text("(+) ile yeni kişi ekle.", color = GlassTextMuted, fontSize = 12.sp)
                                }
                            }
                        }
                    } else {
                        items(contacts) { contact ->
                            ContactItem(contact, onClick = { onChatSelected(contact) })
                        }
                    }
                }
            }
        }
    }

    // Add Contact Dialog
    if (showAddDialog) {
        AddContactDialog(
            myPubKey = myKey,
            onDismiss = { showAddDialog = false },
            onAdd = { key, name ->
                viewModel.addContact(key, name)
                showAddDialog = false
            }
        )
    }

    // Create Group Dialog
    if (showCreateGroupDialog) {
        CreateGroupDialog(
            onDismiss = { showCreateGroupDialog = false },
            onCreate = { groupName ->
                viewModel.createGroup(groupName)
                showCreateGroupDialog = false
                Toast.makeText(context, "Grup oluşturuldu!", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

// ─── USERNAME DIALOG ───
@Composable
fun UsernameDialog(
    currentUsername: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var username by remember { mutableStateOf(currentUsername) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassBgEnd,
        title = { Text("Kullanıcı Adı Ayarla", color = GlassTextPrimary) },
        text = {
            Column {
                Text(
                    "Bu kullanıcı adı sadece bu uygulama içinde görünür. Diğer Nostr uygulamalarındaki profilinizi etkilemez.",
                    fontSize = 12.sp,
                    color = GlassTextSecondary
                )
                Spacer(modifier = Modifier.height(16.dp))
                GlassInputField(
                    value = username,
                    onValueChange = { username = it },
                    placeholder = "Kullanıcı Adı",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            GlassButton(
                onClick = { onSave(username) },
                enabled = username.isNotBlank()
            ) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal", color = GlassTextSecondary)
            }
        }
    )
}

// ─── SETTINGS SCREEN ───
@Composable
fun SettingsScreen(
    viewModel: ChatViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val myUsername by viewModel.myUsername.collectAsState()
    val clipboardManager = LocalClipboardManager.current

    var showUsernameDialog by remember { mutableStateOf(false) }
    var showResetKeyDialog by remember { mutableStateOf(false) }
    var showResetAppDialog by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    val backButtonScale = remember { Animatable(1f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LiquidGlassDiagonalGradient)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Glass Header
            GlassTopBar(
                title = "Ayarlar",
                navigationIcon = {
                    IconButton(
                        onClick = {
                            coroutineScope.launch {
                                backButtonScale.animateTo(1.3f, animationSpec = tween(100))
                                backButtonScale.animateTo(0.9f, animationSpec = tween(100))
                                backButtonScale.animateTo(1f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                                onBack()
                            }
                        },
                        modifier = Modifier.scale(backButtonScale.value)
                    ) {
                        Icon(
                            Icons.Default.ArrowBack, 
                            contentDescription = "Geri", 
                            tint = GlassTextPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            )

            Column(modifier = Modifier.padding(16.dp)) {
                // Name Change Button
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clickable { showUsernameDialog = true }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = GlassCyan)
                        Spacer(modifier = Modifier.width(16.dp))
                        Text("İsim Değiştir", color = GlassTextPrimary)
                    }
                }

                // Copy Hex Code Button
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clickable {
                            clipboardManager.setText(AnnotatedString(viewModel.myPubKey))
                            Toast.makeText(context, "Hex Kodu kopyalandı!", Toast.LENGTH_SHORT).show()
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, tint = GlassCyan)
                        Spacer(modifier = Modifier.width(16.dp))
                        Text("Hex Kodunu Kopyala", color = GlassTextPrimary)
                    }
                }

                // Hex Code Change Button
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clickable { showResetKeyDialog = true }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = GlassViolet)
                        Spacer(modifier = Modifier.width(16.dp))
                        Text("Hex Kodunu Değiştir", color = GlassTextPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Reset App Button — danger
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .border(1.dp, GlassError.copy(alpha = 0.3f), GlassShape)
                        .clickable { showResetAppDialog = true },
                    shape = GlassShape,
                    colors = CardDefaults.cardColors(containerColor = GlassError.copy(alpha = 0.1f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null, tint = GlassError)
                        Spacer(modifier = Modifier.width(16.dp))
                        Text("Uygulamayı Sıfırla", color = GlassError)
                    }
                }
            }
        }
    }

    // Dialogs
    if (showUsernameDialog) {
        UsernameDialog(
            currentUsername = myUsername ?: "",
            onDismiss = { showUsernameDialog = false },
            onSave = { username ->
                viewModel.setUsername(username)
                showUsernameDialog = false
                Toast.makeText(context, "Kullanıcı adı güncellendi!", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showResetKeyDialog) {
        AlertDialog(
            onDismissRequest = { showResetKeyDialog = false },
            containerColor = GlassBgEnd,
            title = { Text("Hex Kodunu Değiştir", color = GlassTextPrimary) },
            text = { Text("Mevcut hex kodunuz değiştirilecek ve yeni bir kimlik oluşturulacak. Devam etmek istiyor musunuz?", color = GlassTextSecondary) },
            confirmButton = {
                GlassButton(onClick = {
                    viewModel.resetHexKey()
                    showResetKeyDialog = false
                    Toast.makeText(context, "Hex kodu değiştirildi!", Toast.LENGTH_SHORT).show()
                }) { Text("Değiştir") }
            },
            dismissButton = {
                TextButton(onClick = { showResetKeyDialog = false }) { Text("İptal", color = GlassTextSecondary) }
            }
        )
    }

    if (showResetAppDialog) {
        AlertDialog(
            onDismissRequest = { showResetAppDialog = false },
            containerColor = GlassBgEnd,
            title = { Text("Uygulamayı Sıfırla", color = GlassTextPrimary) },
            text = { Text("TÜM verileriniz silinecek ve uygulama ilk indirme durumuna dönecek. Bu işlem geri alınamaz!", color = GlassTextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.resetApp()
                        showResetAppDialog = false
                        Toast.makeText(context, "Uygulama sıfırlandı!", Toast.LENGTH_LONG).show()
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GlassError)
                ) { Text("Sıfırla") }
            },
            dismissButton = {
                TextButton(onClick = { showResetAppDialog = false }) { Text("İptal", color = GlassTextSecondary) }
            }
        )
    }
}

// ─── CONTACT REQUESTS SCREEN ───
@Composable
fun ContactRequestsScreen(
    viewModel: ChatViewModel,
    onBack: () -> Unit
) {
    val pendingRequests by viewModel.pendingRequests.collectAsState()
    val pendingGroupInvites by viewModel.pendingGroupInvites.collectAsState()
    val pendingOutgoingContacts by viewModel.pendingOutgoingContacts.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LiquidGlassDiagonalGradient)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Glass Header
            GlassTopBar(
                title = "İstek Yöneticisi",
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Geri", tint = GlassTextPrimary)
                    }
                }
            )

            if (pendingRequests.isEmpty() && pendingGroupInvites.isEmpty() && pendingOutgoingContacts.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = GlassTextMuted,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Bekleyen istek yok.", color = GlassTextSecondary)
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.padding(16.dp)) {
                    // Sent Requests Section
                    if (pendingOutgoingContacts.isNotEmpty()) {
                        item {
                            Text(
                                "Gönderilen İstekler",
                                color = GlassCyan,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                        items(pendingOutgoingContacts) { contact ->
                            SentRequestItem(contact = contact)
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }

                    // Group Invites Section
                    if (pendingGroupInvites.isNotEmpty()) {
                        item {
                            Text(
                                "Grup Davetleri",
                                color = GlassCyan,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                        items(pendingGroupInvites) { invite ->
                            GroupInviteItem(
                                invite = invite,
                                onAccept = { viewModel.acceptGroupInvite(invite) },
                                onReject = { viewModel.rejectGroupInvite(invite) }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }

                    // Contact Requests Section
                    if (pendingRequests.isNotEmpty()) {
                        item {
                            if (pendingGroupInvites.isNotEmpty() || pendingOutgoingContacts.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(16.dp))
                            }
                            Text(
                                "Gelen İstekler",
                                color = GlassViolet,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                        items(pendingRequests) { request ->
                            ContactRequestItem(
                                request = request,
                                onAccept = { viewModel.acceptContactRequest(request.fromPubKeyHex) },
                                onReject = { viewModel.rejectContactRequest(request.fromPubKeyHex) }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                }
            }
        }
    }
}

// ─── ITEM COMPOSABLES ───

@Composable
fun GroupInviteItem(
    invite: GroupInvite,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconAvatar(
                icon = Icons.Default.Group,
                backgroundColor = GlassCyan.copy(alpha = 0.15f),
                iconTint = GlassCyan,
                glowColor = GlassCyanGlow
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(invite.groupName, color = GlassTextPrimary, fontWeight = FontWeight.Bold)
                Text(
                    text = "Davet eden: ${invite.fromPubKeyHex.take(12)}...",
                    color = GlassTextSecondary,
                    fontSize = 12.sp
                )
                Text(
                    text = "Grup ID: ${invite.groupId.take(12)}...",
                    color = GlassTextMuted,
                    fontSize = 11.sp
                )
            }
            IconButton(onClick = onAccept) {
                Icon(Icons.Default.Check, contentDescription = "Kabul Et", tint = GlassSuccess)
            }
            IconButton(onClick = onReject) {
                Icon(Icons.Default.Close, contentDescription = "Reddet", tint = GlassError)
            }
        }
    }
}

@Composable
fun ContactRequestItem(
    request: ContactRequest,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassAvatar(
                letter = request.name.take(1).uppercase(),
                backgroundColor = GlassViolet.copy(alpha = 0.2f),
                textColor = GlassViolet,
                glowColor = GlassVioletGlow
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(request.name, color = GlassTextPrimary, fontWeight = FontWeight.Bold)
                Text(
                    text = request.fromPubKeyHex.take(12) + "...",
                    color = GlassTextSecondary,
                    fontSize = 12.sp
                )
            }
            IconButton(onClick = onAccept) {
                Icon(Icons.Default.Check, contentDescription = "Kabul Et", tint = GlassSuccess)
            }
            IconButton(onClick = onReject) {
                Icon(Icons.Default.Close, contentDescription = "Reddet", tint = GlassError)
            }
        }
    }
}

@Composable
fun SentRequestItem(contact: ChatContact) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassAvatar(
                letter = contact.name.take(1).uppercase(),
                backgroundColor = GlassViolet.copy(alpha = 0.1f),
                textColor = GlassViolet.copy(alpha = 0.5f),
                glowColor = GlassVioletGlow.copy(alpha = 0.3f)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(contact.name, color = GlassTextPrimary, fontWeight = FontWeight.Bold)
                Text(
                    text = contact.pubKeyHex.take(12) + "...",
                    color = GlassTextSecondary,
                    fontSize = 12.sp
                )
                Text(
                    text = "İstek gönderildi",
                    color = GlassCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Icon(Icons.Default.Schedule, contentDescription = "Pending", tint = GlassTextMuted)
        }
    }
}

@Composable
fun ContactItem(contact: ChatContact, onClick: () -> Unit) {
    val isPending = contact.isPending && !contact.isApproved

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassAvatar(
            letter = contact.name.take(1).uppercase(),
            backgroundColor = if (isPending) GlassViolet.copy(alpha = 0.1f) else GlassViolet.copy(alpha = 0.25f),
            textColor = if (isPending) GlassViolet.copy(alpha = 0.5f) else GlassViolet,
            glowColor = if (isPending) GlassVioletGlow.copy(alpha = 0.3f) else GlassVioletGlow
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                contact.name,
                color = if (isPending) GlassTextSecondary else GlassTextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = contact.pubKeyHex.take(12) + "...",
                color = GlassTextMuted,
                fontSize = 14.sp
            )
            if (isPending) {
                Text(
                    text = "İstek gönderildi",
                    color = GlassCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        if (isPending) {
            Icon(Icons.Default.Schedule, contentDescription = "Pending", tint = GlassTextMuted)
        }
    }
}

@Composable
fun GroupItem(group: com.example.message_test.data.GroupEntity, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassIconAvatar(
            icon = Icons.Default.Group,
            backgroundColor = GlassCyan.copy(alpha = 0.12f),
            iconTint = GlassCyan,
            glowColor = GlassCyanGlow
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(group.name, color = GlassTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(
                text = group.groupId.take(12) + "...",
                color = GlassTextMuted,
                fontSize = 12.sp
            )
        }
        Icon(Icons.Default.ArrowForward, contentDescription = null, tint = GlassTextMuted)
    }
}

// ─── DIALOGS ───

@Composable
fun AddContactDialog(myPubKey: String, onDismiss: () -> Unit, onAdd: (String, String) -> Unit) {
    var key by remember { mutableStateOf("") }
    val context = LocalContext.current

    val barcodeLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        if (result.contents != null) {
            key = result.contents
            Toast.makeText(context, "Süreç tamamlandı", Toast.LENGTH_SHORT).show()
            onAdd(key, "")
        }
    }

    val qrBitmap = remember(myPubKey) {
        generateQrBitmap(myPubKey)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassBgEnd,
        title = { Text("Yeni Sohbet", color = GlassTextPrimary) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GlassInputField(
                    value = key,
                    onValueChange = { key = it.trim() },
                    placeholder = "Hex PubKey veya Scan QR",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                GlassButton(
                    onClick = {
                        val options = ScanOptions()
                        options.setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                        options.setPrompt("Bir Nostr Hex QR kodu okutun")
                        options.setCameraId(0)
                        options.setBeepEnabled(false)
                        options.setOrientationLocked(false)
                        barcodeLauncher.launch(options)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan QR")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Scan QR")
                }

                if (qrBitmap != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Senin QR Kodun", color = GlassTextSecondary, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "My QR Code",
                        modifier = Modifier
                            .size(150.dp)
                            .background(Color.White, GlassSmallShape)
                            .padding(8.dp)
                    )
                }
            }
        },
        confirmButton = {
            GlassButton(
                onClick = { onAdd(key, "") },
                enabled = key.isNotBlank()
            ) {
                Text("Ekle")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal", color = GlassTextSecondary)
            }
        }
    )
}

fun generateQrBitmap(text: String): Bitmap? {
    if (text.isEmpty()) return null
    return try {
        val size = 512
        val bitMatrix = MultiFormatWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
        for (x in 0 until size) {
            for (y in 0 until size) {
                bitmap.setPixel(x, y, if (bitMatrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE)
            }
        }
        bitmap
    } catch (e: Exception) {
        null
    }
}

@Composable
fun CreateGroupDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var groupName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassBgEnd,
        title = { Text("Grup Oluştur", color = GlassTextPrimary) },
        text = {
            Column {
                Text(
                    "Grubunuz için bir isim girin. Grup oluşturulduktan sonra kullanıcı ekleyebilirsiniz.",
                    fontSize = 12.sp,
                    color = GlassTextSecondary
                )
                Spacer(modifier = Modifier.height(16.dp))
                GlassInputField(
                    value = groupName,
                    onValueChange = { groupName = it },
                    placeholder = "Grup Adı",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            GlassButton(
                onClick = { onCreate(groupName) },
                enabled = groupName.isNotBlank()
            ) {
                Text("Oluştur")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal", color = GlassTextSecondary)
            }
        }
    )
}

// ─── CHAT DETAIL SCREEN ───
@Composable
fun ChatDetailScreen(viewModel: ChatViewModel, contactName: String, contactPubKey: String, myUsername: String, onBack: () -> Unit) {
    val messages by viewModel.messages.collectAsState()
    val inputText by viewModel.inputText.collectAsState()
    val listState = rememberLazyListState()
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LiquidGlassDiagonalGradient)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Glass Chat Header
            GlassTopBar(
                title = contactName,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Geri", tint = GlassTextPrimary)
                    }
                },
                actions = {
                    IconButton(onClick = {
                        clipboardManager.setText(AnnotatedString(contactPubKey))
                        Toast.makeText(context, "Hex Kodu kopyalandı!", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Kopyala", tint = GlassTextPrimary)
                    }
                }
            )

            // Messages
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    MessageBubble(message = msg, contactName = contactName, myUsername = myUsername)
                }
            }

            // Input
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GlassSurfaceLight)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassInputField(
                    value = inputText,
                    onValueChange = { viewModel.onInputTextChanged(it) },
                    placeholder = "Mesaj...",
                    modifier = Modifier.weight(1f),
                    maxLines = 3
                )
                Spacer(modifier = Modifier.width(8.dp))
                GlassButton(
                    onClick = { viewModel.sendMsg() },
                    enabled = inputText.isNotBlank()
                ) {
                    Text("Gönder")
                }
            }
        }
    }
}

// ─── GROUP CHAT SCREEN ───
@Composable
fun GroupChatScreen(viewModel: GroupChatViewModel, groupName: String, onBack: () -> Unit) {
    val messages by viewModel.messages.collectAsState()
    val inputText by viewModel.inputText.collectAsState()
    val myUsername by viewModel.myUsername.collectAsState()
    val listState = rememberLazyListState()
    var showAddMemberDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LiquidGlassDiagonalGradient)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Group Chat Header
            GlassTopBar(
                title = groupName,
                subtitle = "Grup",
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Geri", tint = GlassTextPrimary)
                    }
                },
                actions = {
                    IconButton(onClick = { showAddMemberDialog = true }) {
                        Icon(Icons.Default.PersonAdd, contentDescription = "Kullanıcı Ekle", tint = GlassCyan)
                    }
                }
            )

            // Messages
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    Icons.Default.Group,
                                    contentDescription = null,
                                    tint = GlassTextMuted,
                                    modifier = Modifier.size(64.dp)
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text("Henüz mesaj yok.", color = GlassTextSecondary)
                                Text("Gruba mesaj gönderin!", color = GlassTextMuted, fontSize = 12.sp)
                            }
                        }
                    }
                } else {
                    items(messages, key = { it.id }) { msg ->
                        GroupMessageBubble(message = msg)
                    }
                }
            }

            // Input
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GlassSurfaceLight)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassInputField(
                    value = inputText,
                    onValueChange = { viewModel.onInputTextChanged(it) },
                    placeholder = "Mesaj...",
                    modifier = Modifier.weight(1f),
                    maxLines = 3
                )
                Spacer(modifier = Modifier.width(8.dp))
                GlassButton(
                    onClick = { viewModel.sendMessage() },
                    enabled = inputText.isNotBlank()
                ) {
                    Text("Gönder")
                }
            }
        }
    }

    // Add Member Dialog
    if (showAddMemberDialog) {
        AddGroupMemberDialog(
            onDismiss = { showAddMemberDialog = false },
            onAdd = { pubKeyHex ->
                viewModel.addMember(pubKeyHex)
                showAddMemberDialog = false
                Toast.makeText(context, "Grup daveti gönderildi!", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

@Composable
fun AddGroupMemberDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var hexCode by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassBgEnd,
        title = { Text("Kullanıcı Ekle", color = GlassTextPrimary) },
        text = {
            Column {
                Text(
                    "Eklemek istediğiniz kullanıcının hex kodunu girin. Kullanıcıya grup daveti gönderilecek.",
                    fontSize = 12.sp,
                    color = GlassTextSecondary
                )
                Spacer(modifier = Modifier.height(16.dp))
                GlassInputField(
                    value = hexCode,
                    onValueChange = { hexCode = it.trim() },
                    placeholder = "Hex Kod",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            GlassButton(
                onClick = { onAdd(hexCode) },
                enabled = hexCode.isNotBlank()
            ) {
                Text("Ekle")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal", color = GlassTextSecondary)
            }
        }
    )
}

// ─── MESSAGE BUBBLES ───

@Composable
fun GroupMessageBubble(message: GroupMessage) {
    val dateFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    val time = try {
        dateFormat.format(Date(message.timestamp * 1000))
    } catch (e: Exception) {
        "--:--"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(4.dp),
        horizontalAlignment = if (message.isMe) Alignment.End else Alignment.Start
    ) {
        // Sender name
        Text(
            text = message.senderName,
            color = if (message.isMe) GlassViolet else GlassCyan,
            fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )

        GlassBubble(
            isMe = message.isMe,
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            Text(
                text = message.content,
                color = if (message.isMe) GlassBgStart else GlassTextPrimary,
                fontSize = 16.sp
            )
            Text(
                text = time,
                color = if (message.isMe) GlassBgStart.copy(alpha = 0.6f) else GlassTextMuted,
                fontSize = 10.sp,
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(top = 4.dp)
            )
        }
    }
}

@Composable
fun MessageBubble(message: Message, contactName: String = "", myUsername: String = "") {
    val dateFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    val time = try {
        dateFormat.format(Date(message.timestamp * 1000))
    } catch (e: Exception) {
        "--:--"
    }

    val displayName = if (message.isMe) myUsername.ifBlank { "Ben" } else contactName.ifBlank { "Anonim" }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(4.dp),
        horizontalAlignment = if (message.isMe) Alignment.End else Alignment.Start
    ) {
        // Username
        Text(
            text = displayName,
            color = if (message.isMe) GlassViolet else GlassCyan,
            fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )

        GlassBubble(
            isMe = message.isMe,
            modifier = Modifier.widthIn(max = 260.dp)
        ) {
            Text(
                text = message.content,
                color = if (message.isMe) GlassBgStart else GlassTextPrimary,
                fontSize = 16.sp
            )
            Text(
                text = time,
                color = if (message.isMe) GlassBgStart.copy(alpha = 0.6f) else GlassTextMuted,
                fontSize = 10.sp,
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(top = 4.dp)
            )
        }
    }
}
