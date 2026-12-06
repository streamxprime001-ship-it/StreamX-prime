package com.nuvio.app.prime

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class PrimeOverlayMode {
    NONE,
    LIVE_TV_FULLSCREEN,
    VAULT_18_PLUS,
    MOVIE_REQUEST,
    ADMIN_PANEL
}

@Composable
fun PrimeQuickHubOverlay(
    session: PrimeUserSession
) {
    var hubExpanded by remember { mutableStateOf(false) }
    var activeModal by remember { mutableStateOf(PrimeOverlayMode.NONE) }
    var availableUpdate by remember { mutableStateOf<PrimeUpdateInfo?>(null) }
    var updateCheckToast by remember { mutableStateOf<String?>(null) }
    val hubScope = rememberCoroutineScope()

    LaunchedEffect(session.uid) {
        availableUpdate = PrimeAutoUpdater.checkForUpdate(session.idToken)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Compact translucent edge pill so it never blocks MovieBox/Netflix hero banners
        if (activeModal == PrimeOverlayMode.NONE) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 42.dp, end = 10.dp),
                horizontalAlignment = Alignment.End
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xCC1E1B4B))
                        .border(1.dp, Color(0x80FBBF24), CircleShape)
                        .clickable { hubExpanded = !hubExpanded }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (hubExpanded) "✕ PRIME" else "⚡ PRIME",
                        color = Color(0xFFFFD54F),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                if (hubExpanded) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(
                        modifier = Modifier
                            .width(210.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xEE0F172A))
                            .border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(18.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "StreamX ➔ PRIME",
                            color = Color(0xFFFFD54F),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        Text(
                            text = "✓ 800+ Plugins Saved Offline",
                            color = Color(0xFF34D399),
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                        HorizontalDivider(color = Color(0x22FFFFFF))

                        PrimeHubMenuButton("📺 Live TV (Full Screen)") {
                            hubExpanded = false
                            activeModal = PrimeOverlayMode.LIVE_TV_FULLSCREEN
                        }
                        PrimeHubMenuButton("🔒 18+ Vault (PIN Lock)") {
                            hubExpanded = false
                            activeModal = PrimeOverlayMode.VAULT_18_PLUS
                        }
                        PrimeHubMenuButton("🎬 Request Movie / Drama") {
                            hubExpanded = false
                            activeModal = PrimeOverlayMode.MOVIE_REQUEST
                        }
                        PrimeHubMenuButton("🔄 Check Online Update") {
                            updateCheckToast = "Checking..."
                            hubScope.launch {
                                val found = PrimeAutoUpdater.checkForUpdate(session.idToken)
                                if (found != null) {
                                    updateCheckToast = null
                                    hubExpanded = false
                                    availableUpdate = found
                                } else {
                                    updateCheckToast = "✓ App is Up to Date (v${PrimeAutoUpdater.CURRENT_APP_VERSION})"
                                }
                            }
                        }
                        if (!updateCheckToast.isNullOrBlank()) {
                            Text(
                                text = updateCheckToast!!,
                                color = Color(0xFF38BDF8),
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                        }
                        PrimeHubMenuButton("🛡️ Admin Panel (PIN)") {
                            hubExpanded = false
                            activeModal = PrimeOverlayMode.ADMIN_PANEL
                        }
                    }
                }
            }
        }

        if (availableUpdate != null) {
            PrimeUpdateDialog(
                info = availableUpdate!!,
                onDismiss = { availableUpdate = null }
            )
        }

        when (activeModal) {
            PrimeOverlayMode.NONE -> Unit
            PrimeOverlayMode.LIVE_TV_FULLSCREEN -> {
                PrimeFullScreenLiveTvModal(
                    onClose = { activeModal = PrimeOverlayMode.NONE }
                )
            }
            PrimeOverlayMode.VAULT_18_PLUS -> {
                PrimeAdult18VaultModal(
                    onClose = { activeModal = PrimeOverlayMode.NONE }
                )
            }
            PrimeOverlayMode.MOVIE_REQUEST -> {
                PrimeMovieRequestModal(
                    session = session,
                    onClose = { activeModal = PrimeOverlayMode.NONE }
                )
            }
            PrimeOverlayMode.ADMIN_PANEL -> {
                PrimeAdminPinGuard(
                    sectionTitle = "StreamX Prime Admin Panel",
                    onBack = { activeModal = PrimeOverlayMode.NONE }
                ) {
                    PrimeAdminDashboardModal(
                        session = session,
                        onClose = { activeModal = PrimeOverlayMode.NONE }
                    )
                }
            }
        }
    }
}

@Composable
private fun PrimeHubMenuButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x1FFFFFFF))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Text(text = label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun PrimeFullScreenLiveTvModal(
    onClose: () -> Unit
) {
    val channels = PrimeEngineManager.loadedLiveChannels
    val categories = remember(channels) { listOf("All") + channels.map { it.category }.distinct() }
    var selectedCategory by remember { mutableStateOf("All") }
    var activeChannel by remember { mutableStateOf(channels.firstOrNull()) }
    var controlsVisible by remember { mutableStateOf(true) }
    var showChannelDrawer by remember { mutableStateOf(true) }
    val uriHandler = LocalUriHandler.current

    // Auto-hide controls after 3.5 seconds of playback; tap anywhere on screen to bring back Back & controls
    LaunchedEffect(controlsVisible, activeChannel, showChannelDrawer) {
        if (controlsVisible && !showChannelDrawer) {
            delay(3500)
            controlsVisible = false
        }
    }

    val filtered = remember(selectedCategory, channels) {
        if (selectedCategory == "All") channels else channels.filter { it.category == selectedCategory }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                controlsVisible = !controlsVisible
            }
    ) {
        // Full-Screen Live TV Stage
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF172038), Color(0xFF05070B))
                    )
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "📺 ${activeChannel?.name ?: "Select a Live Channel"}",
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${activeChannel?.category ?: "Live TV"} • ${activeChannel?.badge ?: "HD"} • Ad-Free Stream",
                color = Color(0xFF34D399),
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(18.dp))
            if (activeChannel != null) {
                Button(
                    onClick = {
                        runCatching { uriHandler.openUri(activeChannel!!.streamUrl) }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("▶ Launch Full-Screen HD Stream", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Tap anywhere on screen to hide or show Back & Channel controls",
                color = Color(0xFF64748B),
                fontSize = 11.sp
            )
        }

        // Auto-hiding Top Bar (Back Button + Channel Drawer Toggle)
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xCC090D16))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x33FFFFFF))
                        .clickable { onClose() }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text("← Back", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }

                Text(
                    text = "StreamX PRIME • Live TV",
                    color = Color(0xFFFFD54F),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF4F46E5))
                        .clickable { showChannelDrawer = !showChannelDrawer }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = if (showChannelDrawer) "Full Screen" else "Channels",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Collapsible Bottom/Side Channel List so user can switch channels or hide for pure fullscreen
        AnimatedVisibility(
            visible = controlsVisible && showChannelDrawer,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.46f)
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .background(Color(0xF20D121F))
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .padding(14.dp)
            ) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 10.dp)
                ) {
                    items(categories) { cat ->
                        val isSel = cat == selectedCategory
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (isSel) Color(0xFFFFD54F) else Color(0x26FFFFFF))
                                .clickable { selectedCategory = cat }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = cat,
                                color = if (isSel) Color.Black else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filtered) { ch ->
                        val isCurrent = ch == activeChannel
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isCurrent) Color(0x336366F1) else Color(0x14FFFFFF))
                                .border(
                                    1.dp,
                                    if (isCurrent) Color(0xFF818CF8) else Color.Transparent,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    activeChannel = ch
                                    showChannelDrawer = false
                                }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(ch.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(ch.category, color = Color(0xFF94A3B8), fontSize = 11.sp)
                            }
                            Text(
                                text = ch.badge,
                                color = Color(0xFFFFD54F),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrimeAdult18VaultModal(onClose: () -> Unit) {
    var pinInput by remember { mutableStateOf("") }
    var isUnlocked by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF507090E))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF131826))
                .border(1.dp, Color(0x4DF43F5E), RoundedCornerShape(22.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!isUnlocked) {
                Text("🔞 18+ SECRET VAULT", color = Color(0xFFFB7185), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Hidden from main home screen. Enter your secret 18+ PIN to access.",
                    color = Color(0xFF94A3B8),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { pinInput = it; errorMsg = null },
                    label = { Text("Enter 18+ Secret PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFFFB7185),
                        unfocusedBorderColor = Color(0x33FFFFFF)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (!errorMsg.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(errorMsg!!, color = Color(0xFFF87171), fontSize = 12.sp)
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onClose, modifier = Modifier.weight(1f)) {
                        Text("Close", color = Color.White)
                    }
                    Button(
                        onClick = {
                            if (pinInput.trim() == PrimeFirebaseRepository.remoteConfig.adultPinDefault) {
                                isUnlocked = true
                            } else {
                                errorMsg = "Wrong 18+ PIN."
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Unlock 18+", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Text("🔞 18+ Private Sources Active", color = Color(0xFF34D399), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(10.dp))
                PrimeEngineManager.adult18Repositories.forEach { (repoName, _) ->
                    Text("• $repoName (Cached Offline)", color = Color.White, fontSize = 13.sp)
                }
                Spacer(modifier = Modifier.height(14.dp))
                Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
                    Text("Lock & Return to Home")
                }
            }
        }
    }
}

@Composable
private fun PrimeMovieRequestModal(session: PrimeUserSession, onClose: () -> Unit) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Movie / Web Series") }
    var language by remember { mutableStateOf("Hindi / Urdu Dubbed") }
    var feedback by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF007090E))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF131826))
                .border(1.dp, Color(0x4D818CF8), RoundedCornerShape(22.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("🎬 Request Movie / Drama", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text("Directly sent to Tariq Ahmad", color = Color(0xFF94A3B8), fontSize = 12.sp)
            Spacer(modifier = Modifier.height(14.dp))

            val colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = Color(0xFF818CF8),
                unfocusedBorderColor = Color(0x33FFFFFF)
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Movie, Drama, or Channel Name") },
                colors = colors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = language,
                onValueChange = { language = it },
                label = { Text("Preferred Language (Hindi / Urdu / Punjabi)") },
                colors = colors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            if (!feedback.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(feedback!!, color = Color(0xFF34D399), fontSize = 12.sp, textAlign = TextAlign.Center)
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onClose, modifier = Modifier.weight(1f)) {
                    Text("Close", color = Color.White)
                }
                Button(
                    onClick = {
                        if (title.isBlank()) {
                            feedback = "Please enter a title first."
                            return@Button
                        }
                        sending = true
                        scope.launch {
                            PrimeEngineManager.submitMovieRequest(session, title, category, language)
                                .onSuccess {
                                    feedback = "Request sent! It will be added soon."
                                    title = ""
                                }
                                .onFailure { feedback = "Error: ${it.message}" }
                            sending = false
                        }
                    },
                    enabled = !sending,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1)),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (sending) "Sending..." else "Send Request", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PrimeAdminDashboardModal(session: PrimeUserSession, onClose: () -> Unit) {
    var users by remember { mutableStateOf<List<PendingUserItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        users = PrimeEngineManager.fetchAllUsersForAdmin(session.idToken)
        loading = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF507090E))
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF131826))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("🛡️ Tariq Ahmad Admin Control", color = Color(0xFFFFD54F), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = onClose) { Text("Close", color = Color.White) }
            }
            Spacer(modifier = Modifier.height(10.dp))
            if (loading) {
                CircularProgressIndicator(color = Color.White)
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(users) { u ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF1E2538))
                                .padding(12.dp)
                        ) {
                            Text("${u.name} (${u.status.uppercase()})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Email: ${u.email} | Phone: ${u.phone}", color = Color(0xFF94A3B8), fontSize = 11.sp)
                            if (u.tid.isNotBlank()) {
                                Text("Easypaisa TID: ${u.tid}", color = Color(0xFF38BDF8), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            if (PrimeEngineManager.updateUserStatusByAdmin(session.idToken, u.uid, "approved")) {
                                                users = PrimeEngineManager.fetchAllUsersForAdmin(session.idToken)
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                                ) {
                                    Text("Approve VIP", color = Color.White, fontSize = 12.sp)
                                }
                                Button(
                                    onClick = {
                                        scope.launch {
                                            if (PrimeEngineManager.updateUserStatusByAdmin(session.idToken, u.uid, "blocked")) {
                                                users = PrimeEngineManager.fetchAllUsersForAdmin(session.idToken)
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                                ) {
                                    Text("Block", color = Color.White, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
