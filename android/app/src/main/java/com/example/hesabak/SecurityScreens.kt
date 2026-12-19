package com.example.hesabak

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.security.MessageDigest

fun sha256(input: String): String {
    val md = MessageDigest.getInstance("SHA-256")
    return md.digest(input.toByteArray()).joinToString("") { "%02x".format(it) }
}

@Composable
fun PinLockScreen(savedHash: String, onUnlock: () -> Unit) {
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("🔐", fontSize = 64.sp)
        Spacer(Modifier.height(16.dp))
        Text("برنامه قفل است", style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("رمز ۴ رقمی خود را وارد کنید",
            style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = input,
            onValueChange = {
                if (it.length <= 4 && it.all { c -> c.isDigit() }) {
                    input = it
                    error = false
                }
            },
            label = { Text("رمز ۴ رقمی") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            isError = error,
            modifier = Modifier.fillMaxWidth()
        )
        if (error) {
            Spacer(Modifier.height(4.dp))
            Text("رمز اشتباه است", color = RedMain, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = {
                if (input.length == 4 && sha256(input) == savedHash) {
                    onUnlock()
                } else {
                    error = true
                    input = ""
                }
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(12.dp),
            enabled = input.length == 4
        ) { Text("باز کردن") }
    }
}

@Composable
fun PinSetupDialog(
    hasExistingPin: Boolean,
    savedHash: String,
    onSave: (String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var mode by remember { mutableStateOf(if (hasExistingPin) "menu" else "set") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var currentPin by remember { mutableStateOf("") }
    var pendingAction by remember { mutableStateOf("set") }
    var error by remember { mutableStateOf<String?>(null) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("🔐 قفل برنامه") },
            text = {
                Column {
                    when (mode) {
                        "menu" -> Text("رمز فعال است. چه کاری می‌خواهید انجام دهید؟")
                        "verify" -> {
                            Text("رمز فعلی را وارد کنید:")
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = currentPin,
                                onValueChange = {
                                    if (it.length <= 4 && it.all { c -> c.isDigit() }) {
                                        currentPin = it; error = null
                                    }
                                },
                                label = { Text("رمز فعلی") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                isError = error != null,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (error != null) Text(error!!, color = RedMain,
                                style = MaterialTheme.typography.bodySmall)
                        }
                        "set" -> {
                            Text("رمز جدید ۴ رقمی را وارد کنید:")
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = newPin,
                                onValueChange = {
                                    if (it.length <= 4 && it.all { c -> c.isDigit() }) newPin = it
                                },
                                label = { Text("رمز جدید") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        "confirm" -> {
                            Text("رمز جدید را دوباره وارد کنید:")
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = confirmPin,
                                onValueChange = {
                                    if (it.length <= 4 && it.all { c -> c.isDigit() }) {
                                        confirmPin = it; error = null
                                    }
                                },
                                label = { Text("تکرار رمز") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                isError = error != null,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (error != null) Text(error!!, color = RedMain,
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                when (mode) {
                    "menu" -> {
                        Row {
                            TextButton(onClick = {
                                pendingAction = "delete"
                                mode = "verify"
                                currentPin = ""; error = null
                            }) { Text("حذف رمز", color = RedMain) }
                            Spacer(Modifier.width(8.dp))
                            TextButton(onClick = {
                                pendingAction = "set"
                                mode = "verify"
                                currentPin = ""; error = null
                            }) { Text("تغییر رمز") }
                        }
                    }
                    "verify" -> {
                        TextButton(
                            onClick = {
                                if (sha256(currentPin) == savedHash) {
                                    if (pendingAction == "delete") onDelete()
                                    else { mode = "set"; newPin = ""; currentPin = "" }
                                } else {
                                    error = "رمز اشتباه است"; currentPin = ""
                                }
                            },
                            enabled = currentPin.length == 4
                        ) { Text("تایید") }
                    }
                    "set" -> {
                        TextButton(
                            onClick = { mode = "confirm"; confirmPin = "" },
                            enabled = newPin.length == 4
                        ) { Text("مرحله بعد") }
                    }
                    "confirm" -> {
                        TextButton(
                            onClick = {
                                if (confirmPin == newPin) onSave(sha256(newPin))
                                else { error = "رمزها یکسان نیستند"; confirmPin = "" }
                            },
                            enabled = confirmPin.length == 4
                        ) { Text("ذخیره") }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text("لغو") }
            }
        )
    }
}

@Composable
fun AccountDialog(
    userSession: UserSession,
    hasAccount: Boolean,
    savedUsername: String?,
    savedPasswordHash: String?,
    onLogin: (String, String) -> Unit,
    onLogout: () -> Unit,
    onDismiss: () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        when {
            userSession.loggedIn -> {
                AlertDialog(
                    onDismissRequest = onDismiss,
                    title = { Text("👤 حساب کاربری") },
                    text = {
                        Column {
                            Text("کاربر فعلی:", style = MaterialTheme.typography.bodyMedium,
                                color = Color.Gray)
                            Spacer(Modifier.height(6.dp))
                            Text(userSession.username ?: "",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary)
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = onLogout) {
                            Text("خروج از حساب", color = RedMain)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = onDismiss) { Text("بستن") }
                    }
                )
            }
            hasAccount -> {
                var username by remember { mutableStateOf("") }
                var password by remember { mutableStateOf("") }
                var error by remember { mutableStateOf<String?>(null) }

                AlertDialog(
                    onDismissRequest = onDismiss,
                    title = { Text("👤 ورود به حساب") },
                    text = {
                        Column {
                            Text("نام کاربری و رمز خود را وارد کنید",
                                style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = it; error = null },
                                label = { Text("نام کاربری") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it; error = null },
                                label = { Text("رمز عبور") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                isError = error != null,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (error != null) {
                                Spacer(Modifier.height(4.dp))
                                Text(error!!, color = RedMain,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                when {
                                    username != savedUsername -> error = "نام کاربری اشتباه است"
                                    sha256(password) != savedPasswordHash ->
                                        error = "رمز عبور اشتباه است"
                                    else -> onLogin(username, sha256(password))
                                }
                            },
                            enabled = username.isNotBlank() && password.isNotBlank()
                        ) { Text("ورود") }
                    },
                    dismissButton = {
                        TextButton(onClick = onDismiss) { Text("لغو") }
                    }
                )
            }
            else -> {
                var username by remember { mutableStateOf("") }
                var password by remember { mutableStateOf("") }
                var password2 by remember { mutableStateOf("") }
                var error by remember { mutableStateOf<String?>(null) }

                AlertDialog(
                    onDismissRequest = onDismiss,
                    title = { Text("👤 ثبت حساب کاربری") },
                    text = {
                        Column {
                            Text("حساب کاربری برای ذخیره تنظیمات شخصی",
                                style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = it; error = null },
                                label = { Text("نام کاربری") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it; error = null },
                                label = { Text("رمز عبور") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = password2,
                                onValueChange = { password2 = it; error = null },
                                label = { Text("تکرار رمز عبور") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                isError = error != null,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (error != null) {
                                Spacer(Modifier.height(4.dp))
                                Text(error!!, color = RedMain,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                when {
                                    username.isBlank() -> error = "نام کاربری را وارد کنید"
                                    password.isBlank() -> error = "رمز عبور را وارد کنید"
                                    password != password2 -> error = "رمزها یکسان نیستند"
                                    else -> onLogin(username, sha256(password))
                                }
                            },
                            enabled = username.isNotBlank() && password.isNotBlank() &&
                                    password == password2
                        ) { Text("ثبت‌نام") }
                    },
                    dismissButton = {
                        TextButton(onClick = onDismiss) { Text("لغو") }
                    }
                )
            }
        }
    }
}
