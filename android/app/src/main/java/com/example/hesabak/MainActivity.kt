package com.example.hesabak

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HesabakApp()
        }
    }
}

enum class DateRange { DAY, WEEK, MONTH, YEAR }

data class Transaction(
    val id: Long,
    val title: String,
    val amount: Long,
    val isIncome: Boolean,
    val date: LocalDate
)

@Composable
fun HesabakApp() {
    val systemDark = isSystemInDarkTheme()
    var darkMode by remember { mutableStateOf(systemDark) }

    val colorScheme = if (darkMode) darkColorScheme(
        primary = Color(0xFF60AD5E),
        onPrimary = Color.Black,
        secondary = Color(0xFF5E92F3),
        onSecondary = Color.Black,
        background = Color(0xFF0D1B0D),
        surface = Color(0xFF1B2E1B),
        onSurface = Color(0xFFE0E0E0)
    ) else lightColorScheme(
        primary = Color(0xFF2E7D32),
        onPrimary = Color.White,
        secondary = Color(0xFF1565C0),
        onSecondary = Color.White,
        background = Color(0xFFF1F8E9),
        surface = Color.White,
        onSurface = Color(0xFF1B1B1B)
    )

    MaterialTheme(colorScheme = colorScheme) {
        MainScreen(darkMode = darkMode, onToggleDark = { darkMode = it })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(darkMode: Boolean, onToggleDark: (Boolean) -> Unit) {
    var selectedTab by remember { mutableStateOf(0) }
    val transactions = remember { mutableStateListOf<Transaction>() }
    var showAddDialog by remember { mutableStateOf(false) }
    var addIncome by remember { mutableStateOf(false) }
    var searchRange by remember { mutableStateOf(DateRange.MONTH) }

    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("حسابک") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Text("🏠", fontSize = 20.sp) },
                    label = { Text("خانه") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Text("📊", fontSize = 20.sp) },
                    label = { Text("گزارش") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Text("⚙️", fontSize = 20.sp) },
                    label = { Text("تنظیمات") }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (selectedTab) {
                0 -> HomeScreen(
                    transactions = transactions,
                    onAddIncome = { addIncome = true; showAddDialog = true },
                    onAddExpense = { addIncome = false; showAddDialog = true }
                )
                1 -> ReportsScreen(
                    transactions = transactions,
                    searchRange = searchRange,
                    onRangeChange = { searchRange = it }
                )
                2 -> SettingsScreen(
                    darkMode = darkMode,
                    onToggleDark = onToggleDark
                )
            }
        }
    }

    if (showAddDialog) {
        AddTransactionDialog(
            isIncome = addIncome,
            onDismiss = { showAddDialog = false },
            onConfirm = { title, amount ->
                transactions.add(
                    Transaction(
                        id = System.currentTimeMillis(),
                        title = title,
                        amount = amount,
                        isIncome = addIncome,
                        date = LocalDate.now()
                    )
                )
                showAddDialog = false
            }
        )
    }
}

@Composable
fun HomeScreen(
    transactions: List<Transaction>,
    onAddIncome: () -> Unit,
    onAddExpense: () -> Unit
) {
    val totalIncome = transactions.filter { it.isIncome }.sumOf { it.amount }
    val totalExpense = transactions.filter { !it.isIncome }.sumOf { it.amount }
    val balance = totalIncome - totalExpense
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("خلاصه مالی", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.height(8.dp))
                Text("موجودی: ${formatMoney(balance)} تومان", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text("درآمد: ${formatMoney(totalIncome)} | هزینه: ${formatMoney(totalExpense)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onAddExpense,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) { Text("افزودن هزینه") }
            Button(
                onClick = onAddIncome,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
            ) { Text("افزودن درآمد") }
        }

        Button(
            onClick = {
                val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                    .setInitialDelay(10, TimeUnit.SECONDS)
                    .build()
                WorkManager.getInstance(context).enqueue(request)
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("🔔 تست یادآور (۱۰ ثانیه بعد)") }

        if (transactions.isEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text("هنوز تراکنشی ثبت نشده", modifier = Modifier.padding(16.dp))
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(transactions.reversed()) { tx ->
                    TransactionRow(tx)
                }
            }
        }
    }
}

@Composable
fun TransactionRow(tx: Transaction) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (tx.isIncome) "⬆️" else "⬇️",
                fontSize = 24.sp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(tx.title, style = MaterialTheme.typography.bodyLarge)
                Text(tx.date.toString(), style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            }
            Text(
                text = (if (tx.isIncome) "+" else "-") + formatMoney(tx.amount),
                color = if (tx.isIncome) Color(0xFF2E7D32) else Color(0xFFC62828),
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

@Composable
fun ReportsScreen(
    transactions: List<Transaction>,
    searchRange: DateRange,
    onRangeChange: (DateRange) -> Unit
) {
    val today = LocalDate.now()
    val startDate = when (searchRange) {
        DateRange.DAY -> today
        DateRange.WEEK -> today.minusDays(7)
        DateRange.MONTH -> today.minusDays(30)
        DateRange.YEAR -> today.minusDays(365)
    }
    val filtered = transactions.filter { !it.date.isBefore(startDate) && !it.date.isAfter(today) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("گزارش‌ها", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DateRange.values().forEach { range ->
                FilterChip(
                    selected = searchRange == range,
                    onClick = { onRangeChange(range) },
                    label = {
                        Text(when (range) {
                            DateRange.DAY -> "روز"
                            DateRange.WEEK -> "هفته"
                            DateRange.MONTH -> "ماه"
                            DateRange.YEAR -> "سال"
                        })
                    }
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("تعداد: ${filtered.size} تراکنش", style = MaterialTheme.typography.bodyMedium)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filtered.reversed()) { tx ->
                TransactionRow(tx)
            }
        }
    }
}

@Composable
fun SettingsScreen(darkMode: Boolean, onToggleDark: (Boolean) -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("تنظیمات", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(16.dp))

        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("حالت تاریک", modifier = Modifier.weight(1f))
                Switch(checked = darkMode, onCheckedChange = onToggleDark)
            }
        }

        Spacer(Modifier.height(12.dp))

        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("درباره حسابک", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text("نسخه 1.0 - مدیریت مالی شخصی", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun AddTransactionDialog(
    isIncome: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, Long) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isIncome) "افزودن درآمد" else "افزودن هزینه") },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it.filter { c -> c.isDigit() } },
                    label = { Text("مبلغ (تومان)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val amt = amount.toLongOrNull() ?: 0
                    if (title.isNotBlank() && amt > 0) {
                        onConfirm(title, amt)
                    }
                }
            ) { Text("ذخیره") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("لغو") }
        }
    )
}

fun formatMoney(amount: Long): String {
    return String.format("%,d", amount).replace(",", "،")
}
