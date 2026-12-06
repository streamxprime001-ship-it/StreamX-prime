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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.launch

@Composable
fun PrimeAuthWrapper(
    content: @Composable () -> Unit
) {
    var session by remember { mutableStateOf(PrimeFirebaseRepository.currentSession) }

    if (session != null && session?.status?.equals("approved", ignoreCase = true) == true) {
        val activeSession = session!!
        LaunchedEffect(activeSession.uid) {
            if (!PrimeEngineManager.vaultSyncedThisSession) {
                PrimeEngineManager.vaultSyncedThisSession = true
                PrimeEngineManager.syncLiveTvPlaylist(activeSession.idToken)
                PrimeVaultInstaller.ensureVaultInstalled(true)
            }
        }
        Box(modifier = Modifier.fillMaxSize()) {
            content()
            PrimeQuickHubOverlay(session = activeSession)
        }
    } else if (session != null) {
        PrimePaymentApprovalScreen(
            session = session!!,
            onSessionUpdated = { session = it },
            onSignOut = {
                PrimeFirebaseRepository.currentSession = null
                session = null
            }
        )
    } else {
        PrimeLoginSignUpScreen(
            onAuthenticated = { session = it }
        )
    }
}

@Composable
fun PrimeEvolutionLogoHeader(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x26FFFFFF))
                    .border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = PrimeConfig.APP_PREVIOUS_NAME,
                    color = Color(0xFFB0B8C8),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Text(
                text = "➔",
                color = Color(0xFFFFC107),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.width(10.dp))

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFF4F46E5), Color(0xFF9333EA))
                        )
                    )
                    .border(1.5.dp, Color(0x80FBBF24), RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "StreamX ",
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "PRIME",
                        color = Color(0xFFFFD54F),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Next-Gen Movies • Live TV • Ultra HD Cinema",
            color = Color(0xFF94A3B8),
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PrimeLoginSignUpScreen(
    onAuthenticated: (PrimeUserSession) -> Unit
) {
    var isSignUpMode by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()
    val bgBrush = Brush.verticalGradient(
        colors = listOf(Color(0xFF07090E), Color(0xFF111625), Color(0xFF07090E))
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xCC131826))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(24.dp))
                .padding(22.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PrimeEvolutionLogoHeader()

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = if (isSignUpMode) "Create VIP Account" else "Welcome Back",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (isSignUpMode) "Register to unlock StreamX Prime" else "Sign in to your locked device account",
                color = Color(0xFF94A3B8),
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp, bottom = 18.dp)
            )

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = Color(0xFF818CF8),
                unfocusedBorderColor = Color(0x33FFFFFF),
                focusedLabelColor = Color(0xFF818CF8),
                unfocusedLabelColor = Color(0xFF94A3B8)
            )

            if (isSignUpMode) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full Name") },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("WhatsApp / Mobile Number") },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email Address") },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = errorMessage!!,
                    color = Color(0xFFF87171),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x26EF4444))
                        .padding(10.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = {
                    if (email.isBlank() || password.isBlank() || (isSignUpMode && name.isBlank())) {
                        errorMessage = "Please fill all required fields."
                        return@Button
                    }
                    isLoading = true
                    errorMessage = null
                    scope.launch {
                        val res = if (isSignUpMode) {
                            PrimeFirebaseRepository.signUp(name, email, phone, password)
                        } else {
                            PrimeFirebaseRepository.signIn(email, password)
                        }
                        isLoading = false
                        res.onSuccess { onAuthenticated(it) }
                            .onFailure { errorMessage = it.message }
                    }
                },
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                } else {
                    Text(
                        text = if (isSignUpMode) "Create Account & Continue" else "Sign In",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            TextButton(onClick = {
                isSignUpMode = !isSignUpMode
                errorMessage = null
            }) {
                Text(
                    text = if (isSignUpMode) "Already have an account? Sign In" else "Don't have an account? Sign Up",
                    color = Color(0xFFA5B4FC),
                    fontWeight = FontWeight.SemiBold
                )
            }

            HorizontalDivider(color = Color(0x22FFFFFF), modifier = Modifier.padding(vertical = 8.dp))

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
private fun PrimePaymentApprovalScreen(
    session: PrimeUserSession,
    onSessionUpdated: (PrimeUserSession) -> Unit,
    onSignOut: () -> Unit
) {
    val payInfo = PrimeFirebaseRepository.paymentInfo
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()

    var tidInput by remember { mutableStateOf(session.tid) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    val isBlocked = session.status.equals("blocked", ignoreCase = true)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF07090E))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF131826))
                .border(1.dp, Color(0x40FBBF24), RoundedCornerShape(24.dp))
                .padding(22.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PrimeEvolutionLogoHeader()

            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isBlocked) Color(0x33EF4444) else Color(0x33F59E0B))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (isBlocked) "ACCOUNT BLOCKED" else "VIP ACTIVATION REQUIRED",
                    color = if (isBlocked) Color(0xFFF87171) else Color(0xFFFBBF24),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "User: ${session.name}",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${session.email} • Single-Device Locked",
                color = Color(0xFF94A3B8),
                fontSize = 11.sp
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 1. Account Name (TARIQ AHMAD) -> 2. Easypaisa Payment -> 3. WhatsApp Option
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF1E2538))
                    .border(1.dp, Color(0x4D38BDF8), RoundedCornerShape(16.dp))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top: TARIQ AHMAD
                Text(
                    text = "ACCOUNT TITLE",
                    color = Color(0xFF94A3B8),
                    fontSize = 10.sp,
                    letterSpacing = 1.sp
                )
                Text(
                    text = payInfo.accountName,
                    color = Color(0xFFFFD54F),
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.8.sp
                )

                HorizontalDivider(color = Color(0x22FFFFFF), modifier = Modifier.padding(vertical = 10.dp))

                // Middle: Easypaisa Payment Only
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Method: ${payInfo.methodTitle} Only",
                        color = Color(0xFF34D399),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = payInfo.monthlyFee,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0F1420))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = payInfo.accountNumber,
                        color = Color(0xFF38BDF8),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "COPY",
                        color = Color.Black,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFFFD54F))
                            .clickable {
                                clipboard.setText(AnnotatedString(payInfo.accountNumber))
                                statusBanner = "Easypaisa number copied!"
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Bottom: WhatsApp Option
                Button(
                    onClick = {
                        val msg = "Assalam-o-Alaikum Tariq Ahmad! I want to activate StreamX Prime VIP.\nEmail: ${session.email}\nTID: ${tidInput.ifBlank { "Attached Screenshot" }}"
                        val waUrl = "https://wa.me/${payInfo.whatsappIntl}?text=${msg.encodeURLParameter()}"
                        runCatching { uriHandler.openUri(waUrl) }
                            .onFailure {
                                clipboard.setText(AnnotatedString(payInfo.whatsappDisplay))
                                statusBanner = "WhatsApp number copied: ${payInfo.whatsappDisplay}"
                            }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Text(
                        text = "WhatsApp Screenshot: ${payInfo.whatsappDisplay}",
                        color = Color.Black,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = payInfo.note,
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = tidInput,
                onValueChange = { tidInput = it },
                label = { Text("Enter Easypaisa Transaction ID (TID)") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFFFBBF24),
                    unfocusedBorderColor = Color(0x33FFFFFF),
                    focusedLabelColor = Color(0xFFFBBF24),
                    unfocusedLabelColor = Color(0xFF94A3B8)
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (!statusBanner.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = statusBanner!!,
                    color = Color(0xFF34D399),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = {
                    if (tidInput.isBlank()) {
                        statusBanner = "Please enter your Easypaisa TID first."
                        return@Button
                    }
                    isBusy = true
                    scope.launch {
                        PrimeFirebaseRepository.submitTid(session, tidInput)
                            .onSuccess {
                                onSessionUpdated(it)
                                statusBanner = "TID submitted! Send screenshot on WhatsApp for fast approval."
                            }
                            .onFailure { statusBanner = it.message }
                        isBusy = false
                    }
                },
                enabled = !isBusy && !isBlocked,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Submit Payment TID", color = Color.White, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = {
                    isBusy = true
                    scope.launch {
                        PrimeFirebaseRepository.refreshSession(session)
                            .onSuccess {
                                onSessionUpdated(it)
                                statusBanner = if (it.status.equals("approved", true)) "Approved!" else "Status: ${it.status} (Pending Admin Approval)"
                            }
                            .onFailure { statusBanner = it.message }
                        isBusy = false
                    }
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                if (isBusy) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text("Check Approval Status", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = onSignOut) {
                Text("Sign Out", color = Color(0xFFF87171))
            }

            Text(
                text = "Customer Support: ${PrimeConfig.SUPPORT_EMAIL}",
                color = Color(0xFF94A3B8),
                fontSize = 11.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
