package com.hostelapp.laundrynest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hostelapp.laundrynest.data.Role
import kotlinx.coroutines.delay

private val HeroTop = Color(0xFF0B3F4D)
private val HeroBottom = Color(0xFF127287)

/** Small washing-machine logo drawn with shapes (no image files needed). */
@Composable
fun AppLogo(size: Dp = 72.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.28f)).background(Color.White)
    ) {
        Box(
            Modifier.align(Alignment.TopStart)
                .padding(start = size * 0.16f, top = size * 0.13f)
                .size(size * 0.07f).background(Color(0xFFF2B01E), CircleShape)
        )
        Box(
            Modifier.align(Alignment.TopStart)
                .padding(start = size * 0.28f, top = size * 0.13f)
                .size(size * 0.07f).background(Color(0xFF9AD7E2), CircleShape)
        )
        Box(
            Modifier.align(Alignment.BottomCenter)
                .padding(bottom = size * 0.12f)
                .size(size * 0.58f).background(HeroTop, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(size * 0.38f).background(Color(0xFF7CD3E3), CircleShape))
        }
    }
}

@Composable
fun SplashScreen(onDone: () -> Unit) {
    LaunchedEffect(Unit) { delay(1400); onDone() }
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(HeroTop, HeroBottom))),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AppLogo(96.dp)
            Spacer(Modifier.height(20.dp))
            Text("LaundryNest", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(Modifier.height(6.dp))
            Text("Wash. Track. Collect.", color = Color(0xFFBFE6EE), letterSpacing = 1.5.sp)
        }
    }
}

@Composable
fun LoadingScreen() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun RoleToggle(role: Role, onChange: (Role) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(cs.surfaceVariant).padding(4.dp)
    ) {
        listOf(Role.STUDENT to "Student", Role.STAFF to "Staff", Role.ADMIN to "Admin").forEach { (r, label) ->
            val selected = role == r
            Box(
                Modifier.weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (selected) cs.primary else Color.Transparent)
                    .clickable { onChange(r) }
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    color = if (selected) cs.onPrimary else cs.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun LoginScreen(vm: AppViewModel) {
    var role by remember { mutableStateOf(Role.STUDENT) }
    var id by remember { mutableStateOf("") }
    var pw by remember { mutableStateOf("") }
    var showPw by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var showForgot by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current

    if (showForgot) {
        AlertDialog(
            onDismissRequest = { showForgot = false },
            title = { Text("Forgot your password?") },
            text = {
                Text(
                    when (role) {
                        Role.STUDENT ->
                            "Please ask the admin to reset it. The laundry staff of your hostel can help you reach the admin. " +
                                "Your password will be set back to your registration number. Then log in and change it from the menu."
                        Role.STAFF ->
                            "Please ask the admin to reset it. Your password will be set back to your staff ID. " +
                                "Then log in and change it from the menu."
                        else ->
                            "The admin password cannot be reset inside the app. Open the Firebase console, go to Authentication, " +
                                "delete the admin user, then add it again with the email admin@laundrynest.app and a new password. " +
                                "Then log in here as Admin."
                    }
                )
            },
            confirmButton = { TextButton(onClick = { showForgot = false }) { Text("OK") } }
        )
    }

    fun submit() {
        if (loading) return
        focus.clearFocus()
        loading = true
        error = null
        vm.login(id, pw, role) { err ->
            loading = false
            error = err
        }
    }

    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())) {

        // ----- header -----
        Box(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
                .background(Brush.verticalGradient(listOf(HeroTop, HeroBottom)))
                .statusBarsPadding()
                .padding(top = 28.dp, bottom = 80.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AppLogo(72.dp)
                Spacer(Modifier.height(14.dp))
                Text("LaundryNest", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.height(4.dp))
                Text("Hostel laundry, simplified", color = Color(0xFFBFE6EE))
            }
        }

        // ----- login card -----
        Card(
            modifier = Modifier.padding(horizontal = 20.dp).offset(y = (-48).dp).fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = cs.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Column {
                    Text("Welcome back", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "Log in to track your clothes",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant
                    )
                }

                RoleToggle(role) { role = it; error = null }

                OutlinedTextField(
                    value = id,
                    onValueChange = { id = it },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(
                            when (role) {
                                Role.STUDENT -> "Registration number"
                                Role.STAFF -> "Staff ID"
                                else -> "Admin ID"
                            }
                        )
                    },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (role == Role.STUDENT) KeyboardType.Number else KeyboardType.Text,
                        imeAction = ImeAction.Next
                    )
                )

                OutlinedTextField(
                    value = pw,
                    onValueChange = { pw = it },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Password") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    trailingIcon = {
                        TextButton(onClick = { showPw = !showPw }) { Text(if (showPw) "Hide" else "Show") }
                    },
                    visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() })
                )

                error?.let {
                    Text(it, color = cs.error, style = MaterialTheme.typography.bodyMedium)
                }

                Button(
                    onClick = { submit() },
                    enabled = !loading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Text(
                        if (loading) "Signing in..." else "Log in",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp
                    )
                }

                TextButton(
                    onClick = { showForgot = true },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) { Text("Forgot password?") }

                HorizontalDivider()

                Text(
                    when (role) {
                        Role.STUDENT ->
                            "Only registered university students can log in. Your starting password is your registration number. Please change it after logging in."
                        Role.STAFF ->
                            "Staff accounts are created by the admin. Your starting password is your staff ID."
                        else -> "Only the laundry admin can log in here."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
        }
    }
}
