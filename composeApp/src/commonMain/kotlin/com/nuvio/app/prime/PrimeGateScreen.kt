package com.nuvio.app.prime

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun PrimeGateScreen(
    firebaseApiKey: String,
    content: @Composable () -> Unit
) {
    var session by remember { mutableStateOf(PrimeFirebaseRepository.getSavedSession()) }
    var isSignUpMode by remember { mutableStateOf(false) }

    var nameInput by remember { mutableStateOf("") }
    var phoneInput by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var tidInput by remember { mutableStateOf("") }

    var isLoading by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val vaultProgress by PrimeVaultInstaller.progress.collectAsState()

    // Automatically refresh status in background if session already saved on this phone
    LaunchedEffect(session?.uid) {
        val current = session ?: return@LaunchedEffect
        PrimeFirebaseRepository.refreshStatusAndSubmitTid(current).onSuccess { refreshed ->
            session = refreshed
        }
    }

    if (session != null && session?.status?.equals("approved", ignoreCase = true) == true) {
        val activeSession = session!!
        LaunchedEffect(activeSession.uid) {
            PrimeVaultInstaller.ensureVaultInstalled(true)
            if (!PrimeEngineManager.vaultSyncedThisSession) {
                PrimeEngineManager.vaultSyncedThisSession = true
                PrimeEngineManager.syncLiveTvPlaylist(activeSession.idToken)
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            content()
            PrimeQuickHubOverlay(session = activeSession)

            // One-Time Initial Plugin & Catalog Installation Loading Screen
            if (vaultProgress.isInstalling) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xF507090E))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color(0xFF131826))
                            .border(1.dp, Color(0x4DFBBF24), RoundedCornerShape(24.dp))
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        PrimeEvolutionBrandHeader()
                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = "One-Time VIP Setup",
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Installing 800+ Plugins & Home Movies permanently on your device. This will not repeat again.",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        LinearProgressIndicator(
                            progress = { vaultProgress.progressFraction },
                            color = Color(0xFFFBBF24),
                            trackColor = Color(0xFF1E293B),
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = vaultProgress.statusText,
                            color = Color(0xFF34D399),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
        return
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedBorderColor = Color(0xFF818CF8),
        unfocusedBorderColor = Color(0x33FFFFFF),
        focusedLabelColor = Color(0xFFA5B4FC),
        unfocusedLabelColor = Color(0xFF94A3B8),
        cursorColor = Color.White
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF07090E), Color(0xFF0E1322), Color(0xFF07090E))
                )
            )
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xE6131826))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(26.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PrimeEvolutionBrandHeader()

            Spacer(modifier = Modifier.height(18.dp))

            if (session == null) {
                Text(
                    text = if (isSignUpMode) "Create VIP Account" else "Welcome Back",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isSignUpMode) "Register to unlock StreamX Prime" else "Sign in to your StreamX Prime account",
                    color = Color(0xFF94A3B8),
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (isSignUpMode) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it },
                        label = { Text("WhatsApp / Mobile Number") },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                OutlinedTextField(
                    value = emailInput,
                    onValueChange = { emailInput = it },
                    label = { Text("Email Address") },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = { passwordInput = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        Text(
                            text = if (passwordVisible) "Hide" else "Show",
                            color = Color(0xFFA5B4FC),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clickable { passwordVisible = !passwordVisible }
                                .padding(horizontal = 10.dp)
                        )
                    },
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (!statusMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = statusMessage!!,
                        color = if (isError) Color(0xFFF87171) else Color(0xFF34D399),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isError) Color(0x26EF4444) else Color(0x2610B981))
                            .padding(10.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        statusMessage = null
                        if (emailInput.isBlank() || passwordInput.length < 6) {
                            isError = true
                            statusMessage = "Please enter a valid email and at least 6-character password."
                            return@Button
                        }
                        if (isSignUpMode && (nameInput.isBlank() || phoneInput.isBlank())) {
                            isError = true
                            statusMessage = "Please enter your Full Name and WhatsApp number."
                            return@Button
                        }
                        isLoading = true
                        scope.launch {
                            val res = if (isSignUpMode) {
                                PrimeFirebaseRepository.signUp(firebaseApiKey, nameInput, phoneInput, emailInput, passwordInput)
                            } else {
                                PrimeFirebaseRepository.signIn(firebaseApiKey, emailInput, passwordInput)
                            }
                            isLoading = false
                            res.onSuccess { newSession ->
                                session = newSession
                            }.onFailure { err ->
                                isError = true
                                statusMessage = err.message ?: "Authentication failed"
                            }
                        }
                    },
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.height(22.dp).width(22.dp))
                    } else {
                        Text(
                            text = if (isSignUpMode) "Create Account & Continue" else "Sign In",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = if (isSignUpMode) "Already have an account? Sign In" else "Don't have an account? Sign Up",
                    color = Color(0xFFA5B4FC),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clickable {
                            isSignUpMode = !isSignUpMode
                            statusMessage = null
                        }
                        .padding(6.dp)
                )
            } else {
                // SECOND PAGE: PAYMENT & ADMIN APPROVAL GATE (Easypaisa Only)
                val currentSession = session!!
                val isBlocked = currentSession.status.equals("blocked", ignoreCase = true)

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (isBlocked) Color(0x33EF4444) else Color(0x33F59E0B))
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = if (isBlocked) "ACCOUNT BLOCKED" else "VIP APPROVAL PENDING",
                        color = if (isBlocked) Color(0xFFF87171) else Color(0xFFFBBF24),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = PrimeConfig.OWNER_NAME,
                    color = Color.White,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "Official StreamX Prime Subscription",
                    color = Color(0xFF94A3B8),
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF1A2236))
                        .border(1.dp, Color(0x4010B981), RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "EASYPAISA ACCOUNT ONLY",
                        color = Color(0xFF34D399),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = PrimeConfig.EASYPAISA_NUMBER,
                        color = Color.White,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Account Title: ${PrimeConfig.OWNER_NAME}",
                        color = Color(0xFFCBD5E1),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Fee: ${PrimeFirebaseRepository.remoteConfig.subscriptionFee}",
                        color = Color(0xFFFBBF24),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(PrimeConfig.EASYPAISA_NUMBER))
                            isError = false
                            statusMessage = "Easypaisa number ${PrimeConfig.EASYPAISA_NUMBER} copied!"
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Copy Easypaisa Number", color = Color(0xFF34D399), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = tidInput,
                    onValueChange = { tidInput = it },
                    label = { Text("Easypaisa Transaction ID (Optional)") },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (!statusMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = statusMessage!!,
                        color = if (isError) Color(0xFFF87171) else Color(0xFF34D399),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        val msg = "Assalam-o-Alaikum Tariq Ahmad, I want to activate my StreamX Prime VIP account.%0AName: ${currentSession.name}%0AEmail: ${currentSession.email}%0ATID: ${tidInput.ifBlank { "Sent" }}"
                        runCatching {
                            uriHandler.openUri("https://wa.me/${PrimeConfig.WHATSAPP_NUMBER}?text=$msg")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(
                        text = "Send Screenshot on WhatsApp (${PrimeConfig.EASYPAISA_NUMBER})",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            isLoading = true
                            scope.launch {
                                val res = PrimeFirebaseRepository.refreshStatusAndSubmitTid(currentSession, tidInput)
                                isLoading = false
                                res.onSuccess { updated ->
                                    session = updated
                                    if (!updated.status.equals("approved", ignoreCase = true)) {
                                        isError = false
                                        statusMessage = "Status: ${updated.status.uppercase()}. Admin will approve shortly."
                                    }
                                }.onFailure { err ->
                                    isError = true
                                    statusMessage = err.message ?: "Could not check status"
                                }
                            }
                        },
                        enabled = !isLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Text("Check Approval Status", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            PrimeFirebaseRepository.clearSession()
                            session = null
                            statusMessage = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(46.dp)
                    ) {
                        Text("Logout", color = Color(0xFF94A3B8), fontSize = 12.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0x1FFFFFFF)))
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Customer Support: ${PrimeConfig.SUPPORT_EMAIL}",
                color = Color(0xFF94A3B8),
                fontSize = 11.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PrimeEvolutionBrandHeader() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x1FFFFFFF))
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(10.dp))
                    .padding(horizontal = 9.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "StreamX",
                    color = Color(0xFF94A3B8),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }

            Text(
                text = " ➔ ",
                color = Color(0xFFFBBF24),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFF4F46E5), Color(0xFF9333EA))
                        )
                    )
                    .border(1.dp, Color(0x99FBBF24), RoundedCornerShape(12.dp))
                    .padding(horizontal = 11.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "StreamX ",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                    Text(
                        text = "PRIME",
                        color = Color(0xFFFFD54F),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Next-Gen Movies • Live TV • Ultra HD Cinema",
            color = Color(0xFF94A3B8),
            fontSize = 11.sp
        )
    }
}

@Composable
fun PrimeAuthWrapper(
    firebaseApiKey: String = "AIzaSyCCjWzeU8a89p4dcF8VlyDi7SJdFfbSdnY",
    content: @Composable () -> Unit
) {
    PrimeGateScreen(
        firebaseApiKey = firebaseApiKey,
        content = content
    )
}
