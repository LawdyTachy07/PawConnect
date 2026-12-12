package com.example.pawconnect.UserManagement.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pawconnect.UserManagement.data.UserProfile
import com.example.pawconnect.UserManagement.logic.AccountValidator
import com.example.pawconnect.UserManagement.logic.AuthViewModel
import com.example.pawconnect.ui.theme.PawConnectColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LoginScreen(
    authViewModel: AuthViewModel,
    onNavigateToRegister: (initialRole: String) -> Unit,
    onLoginSuccess: (UserProfile) -> Unit
) {
    val uiState by authViewModel.uiState.collectAsState()
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()
    val passwordBringIntoViewRequester = remember { BringIntoViewRequester() }

    var selectedRole by remember { mutableStateOf("user") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var rememberMe by remember { mutableStateOf(false) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }

    fun attemptLogin() {
        val eErr = AccountValidator.email(email)
        val pErr = if (password.isBlank()) "Password is required." else null
        emailError = eErr
        passwordError = pErr
        if (eErr == null && pErr == null) {
            focusManager.clearFocus()
            authViewModel.login(email, password, selectedRole, onLoginSuccess)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PawConnectColors.HeaderBlue)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        modifier = Modifier.size(40.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = PawConnectColors.PrimaryBlue
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Pets,
                                contentDescription = null,
                                tint = PawConnectColors.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = PawConnectColors.White, fontWeight = FontWeight.ExtraBold)) {
                                append("Paw")
                            }
                            withStyle(SpanStyle(color = PawConnectColors.SoftBlue, fontWeight = FontWeight.ExtraBold)) {
                                append("Connect")
                            }
                        },
                        fontSize = 22.sp
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Your trusted pet adoption, shop & care hub",
                    color = PawConnectColors.SoftBlue,
                    fontSize = 13.sp
                )
            }

            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = PawConnectColors.White,
                shadowElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 22.dp)
                ) {
                    Text(
                        text = "WELCOME BACK",
                        color = PawConnectColors.PrimaryBlue,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Sign in to PawConnect",
                        color = PawConnectColors.TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Continue your journey with your pets and community.",
                        color = PawConnectColors.TextSecondary,
                        fontSize = 13.sp
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = PawConnectColors.LightBlue
                    ) {
                        Row(
                            modifier = Modifier.padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            RolePill(
                                selected = selectedRole == "user",
                                label = "User",
                                icon = Icons.Outlined.Person,
                                onClick = {
                                    selectedRole = "user"
                                    authViewModel.clearMessages()
                                },
                                modifier = Modifier.weight(1f)
                            )
                            RolePill(
                                selected = selectedRole == "business",
                                label = "Business",
                                icon = Icons.Outlined.GridView,
                                onClick = {
                                    selectedRole = "business"
                                    authViewModel.clearMessages()
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text("Email address", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = PawConnectColors.TextPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            emailError = null
                            authViewModel.clearMessages()
                            infoMessage = null
                        },
                        placeholder = { Text("name@email.com", fontSize = 13.sp, color = PawConnectColors.TextSecondary) },
                        leadingIcon = {
                            Text("@", color = PawConnectColors.PrimaryBlue, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        },
                        isError = emailError != null,
                        supportingText = emailError?.let { err ->
                            { Text(text = err, color = PawConnectColors.Error, fontSize = 11.sp) }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = PawConnectColors.Border,
                            focusedBorderColor = PawConnectColors.PrimaryBlue
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .bringIntoViewRequester(passwordBringIntoViewRequester)
                    ) {
                        Text("Password", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = PawConnectColors.TextPrimary)
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                passwordError = null
                                authViewModel.clearMessages()
                                infoMessage = null
                                coroutineScope.launch {
                                    passwordBringIntoViewRequester.bringIntoView()
                                }
                            },
                            placeholder = { Text("Enter your password", fontSize = 13.sp, color = PawConnectColors.TextSecondary) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .background(PawConnectColors.PrimaryBlue, CircleShape)
                                )
                            },
                            trailingIcon = {
                                TextButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Text(
                                        text = if (passwordVisible) "Hide" else "Show",
                                        color = PawConnectColors.PrimaryBlue,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            },
                            isError = passwordError != null,
                            supportingText = passwordError?.let { err ->
                                { Text(text = err, color = PawConnectColors.Error, fontSize = 11.sp) }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedBorderColor = PawConnectColors.Border,
                                focusedBorderColor = PawConnectColors.PrimaryBlue
                            ),
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { attemptLogin() }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusEvent { state ->
                                    if (state.isFocused) {
                                        coroutineScope.launch {
                                            passwordBringIntoViewRequester.bringIntoView()
                                        }
                                    }
                                }
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { rememberMe = !rememberMe }
                        ) {
                            Checkbox(
                                checked = rememberMe,
                                onCheckedChange = { rememberMe = it },
                                colors = CheckboxDefaults.colors(checkedColor = PawConnectColors.PrimaryBlue),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Remember me", color = PawConnectColors.TextSecondary, fontSize = 12.sp)
                        }
                        Text(
                            text = "Forgot password?",
                            color = PawConnectColors.PrimaryBlue,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable {
                                infoMessage = "Password reset link can be sent to your registered email."
                            }
                        )
                    }

                    uiState.errorMessage?.let { error ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(text = error, color = PawConnectColors.Error, fontSize = 12.sp)
                    }

                    infoMessage?.let { info ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(text = info, color = PawConnectColors.PrimaryBlue, fontSize = 12.sp)
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Button(
                        onClick = { attemptLogin() },
                        enabled = !uiState.isLoading,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PawConnectColors.ButtonBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        if (uiState.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = PawConnectColors.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = if (selectedRole == "user") "Login as User" else "Login as Business",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = PawConnectColors.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = PawConnectColors.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                    HorizontalDivider(color = PawConnectColors.Border.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "New to PawConnect?",
                        color = PawConnectColors.TextSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                authViewModel.clearMessages()
                                onNavigateToRegister("user")
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, PawConnectColors.Border),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = PawConnectColors.ChipBlue,
                                contentColor = PawConnectColors.PrimaryBlue
                            ),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Create User account",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                authViewModel.clearMessages()
                                onNavigateToRegister("business")
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, PawConnectColors.Border),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = PawConnectColors.ChipBlue,
                                contentColor = PawConnectColors.PrimaryBlue
                            ),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Create Business account",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun RolePill(
    selected: Boolean,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(11.dp),
        color = if (selected) PawConnectColors.White else Color.Transparent,
        shadowElevation = if (selected) 2.dp else 0.dp
    ) {
        Row(
            modifier = Modifier.padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) PawConnectColors.PrimaryBlue else PawConnectColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = if (selected) PawConnectColors.TextPrimary else PawConnectColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}