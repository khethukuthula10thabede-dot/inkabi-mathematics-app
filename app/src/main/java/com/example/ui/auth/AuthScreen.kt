package com.example.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.LoginRoleChoice
import com.example.data.MAX_FAILED_ATTEMPTS
import com.example.data.PLATFORM_MOTTO
import com.example.data.PLATFORM_NAME
import com.example.data.PLATFORM_SLOGAN
import com.example.data.attemptAutoSignIn
import com.example.data.onGoogleSignInClicked
import com.example.ui.components.InkabiSloganBackground
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.InkWhite
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.NavyTint
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.TextSecondary
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@Composable
fun AuthScreen(
    uiState: AuthUiState,
    authViewModel: AuthViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    // Attempt silent Google sign-in once on startup
    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser != null) {
            authViewModel.verifyAuthenticatedSession(context, isAutoCheck = true)
        } else {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { authViewModel.verifyAuthenticatedSession(context, isAutoCheck = true) },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    InkabiSloganBackground(darkMode = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Hero Logo Emblem
            Surface(
                shape = CircleShape,
                color = InkWhite,
                border = BorderStroke(3.dp, GoldBright),
                shadowElevation = 10.dp,
                modifier = Modifier.size(116.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.inkabi_logo),
                    contentDescription = "INKABI MATHEMATICS 23RD Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = PLATFORM_NAME,
                style = MaterialTheme.typography.headlineMedium,
                color = InkWhite,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = PLATFORM_MOTTO,
                style = MaterialTheme.typography.labelLarge,
                color = GoldBright,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = GoldPrimary.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, GoldBright.copy(alpha = 0.5f))
            ) {
                Text(
                    text = PLATFORM_SLOGAN,
                    style = MaterialTheme.typography.bodySmall,
                    color = GoldSoft,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            Spacer(Modifier.height(24.dp))

            // Main Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = InkWhite),
                border = BorderStroke(1.dp, GoldBright.copy(alpha = 0.45f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (uiState.selectedRole == null) {
                        Text(
                            text = "Select Your Role",
                            style = MaterialTheme.typography.headlineSmall,
                            color = NavyDeep
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Your role is strictly verified against the server database. Unauthorized access is blocked.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(18.dp))

                        RoleChoiceCard(
                            title = "Admin",
                            subtitle = "Protected platform administration & account control",
                            icon = Icons.Default.AdminPanelSettings,
                            testTag = "role_admin_card",
                            onClick = { authViewModel.selectRole(LoginRoleChoice.ADMIN) }
                        )
                        Spacer(Modifier.height(12.dp))
                        RoleChoiceCard(
                            title = "Teacher",
                            subtitle = "Assigned classrooms, live lessons, tests & marks",
                            icon = Icons.Default.SupervisorAccount,
                            testTag = "role_teacher_card",
                            onClick = { authViewModel.selectRole(LoginRoleChoice.TEACHER) }
                        )
                        Spacer(Modifier.height(12.dp))
                        RoleChoiceCard(
                            title = "Student",
                            subtitle = "Enrolled classes, whiteboard, results & Class Reps",
                            icon = Icons.Default.School,
                            testTag = "role_student_card",
                            onClick = { authViewModel.selectRole(LoginRoleChoice.STUDENT) }
                        )

                        Spacer(Modifier.height(16.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = "Protected",
                                tint = GoldPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "7-attempt lockout • 1 active device per student",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    } else {
                        val chosen = uiState.selectedRole
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { authViewModel.clearRoleSelection() },
                                modifier = Modifier.testTag("back_to_roles_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Change role",
                                    tint = NavyPrimary
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${chosen.label} Sign-In",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = NavyDeep
                                )
                                Text(
                                    text = chosen.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        OutlinedTextField(
                            value = uiState.emailInput,
                            onValueChange = authViewModel::updateEmail,
                            label = { Text("Authorized Email") },
                            placeholder = { Text("name@example.com") },
                            leadingIcon = {
                                Icon(Icons.Default.AlternateEmail, contentDescription = "Email")
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_email_input")
                        )

                        Spacer(Modifier.height(12.dp))

                        OutlinedTextField(
                            value = uiState.usernameInput,
                            onValueChange = authViewModel::updateUsername,
                            label = { Text("Username") },
                            placeholder = { Text("Issued by Admin") },
                            leadingIcon = {
                                Icon(Icons.Default.Person, contentDescription = "Username")
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_username_input")
                        )

                        Spacer(Modifier.height(10.dp))

                        // Security disclosure: Google Sign-In handles cryptographic authentication
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = NavyTint,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Secure sign-in",
                                    tint = NavyPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Verified with Google Sign-In — no passwords are stored in plain text. Your email, username, role, and device ID are checked against Firestore.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NavyPrimary
                                )
                            }
                        }

                        AnimatedVisibility(visible = !uiState.errorMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ErrorContainer,
                                border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = if (uiState.deviceBlocked) Icons.Default.Devices else Icons.Default.Warning,
                                        contentDescription = "Security alert",
                                        tint = ErrorCrimson,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = uiState.errorMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ErrorCrimson,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(18.dp))

                        val busy = uiState.isLoading || uiState.isVerifying
                        Button(
                            onClick = {
                                val currentUser = Firebase.auth.currentUser
                                val entered = uiState.emailInput.trim().lowercase()
                                if (currentUser != null && (entered.isBlank() || currentUser.email?.lowercase() == entered)) {
                                    authViewModel.verifyAuthenticatedSession(context)
                                } else {
                                    authViewModel.setLoading(true)
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = { authViewModel.verifyAuthenticatedSession(context) },
                                        onAuthError = { msg -> authViewModel.setError(msg) },
                                        scope = scope,
                                        onAuthCancelled = { authViewModel.setLoading(false) }
                                    )
                                }
                            },
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NavyPrimary,
                                contentColor = InkWhite
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("google_sign_in_button")
                        ) {
                            if (busy) {
                                CircularProgressIndicator(
                                    color = GoldBright,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("Verifying Account...")
                            } else {
                                Text(
                                    text = if (Firebase.auth.currentUser != null) {
                                        "Verify & Enter ${chosen.label} Portal"
                                    } else {
                                        "Sign in with Google"
                                    },
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        if (Firebase.auth.currentUser != null) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { authViewModel.signOut(context) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("switch_google_account_button")
                            ) {
                                Text("Use a different Google account")
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { authViewModel.clearRoleSelection() }) {
                            Text("Protected: Lockout after $MAX_FAILED_ATTEMPTS failed attempts", fontSize = 11.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            Text(
                text = "Installable Android App • Powered by Cloud Firestore",
                style = MaterialTheme.typography.labelSmall,
                color = InkWhite.copy(alpha = 0.65f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun RoleChoiceCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = NavyTint.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, SlateBorder)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = NavyPrimary,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = GoldBright,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = NavyDeep,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}
