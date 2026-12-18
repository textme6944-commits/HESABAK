package com.example.hesabak

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.concurrent.TimeUnit

// ---------- رنگ‌ها ----------
val GreenMain = Color(0xFF2E7D32)
val GreenLight = Color(0xFF60AD5E)
val GreenSoft = Color(0xFFE8F5E9)
val GreenBright = Color(0xFF43A047)
val BlueMain = Color(0xFF1565C0)
val BlueLight = Color(0xFF5E92F3)
val BlueSoft = Color(0xFFE3F2FD)
val BlueBright = Color(0xFF1E88E5)
val RedMain = Color(0xFFC62828)
val BgLight = Color(0xFFF1F8E9)
val BgDark = Color(0xFF0D1B0D)
val SurfDark = Color(0xFF1B2E1B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { HesabakApp() }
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
        primary = GreenLight,
        onPrimary = Color.Black,
        primaryContainer = GreenMain,
        onPrimaryContainer = Color.White,
        secondary = BlueLight,
        onSecondary = Color.Black,
        secondaryContainer = BlueMain,
        onSecondaryContainer = Color.White,
        background = BgDark,
        surface = SurfDark,
        onSurface = Color(0xFFE8F5E9),
        error = RedMain
    ) else lightColorScheme(
        primary = GreenBright,
        onPrimary = Color.White,
        primaryContainer = GreenSoft,
        onPrimaryContainer = GreenMain,
        secondary = BlueBright,
        onSecondary = Color.White,
        secondaryContainer = BlueSoft,
        onSecondaryContainer = BlueMain,
        background = BgLight,
        surface = Color.White,
        onSurface = Color(0xFF1B1B1B),
        error = RedMain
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
    var editingTx: Transaction? by remember { mutableStateOf(null) }
    var addIncome by remember { mutableStateOf(false) }
    var searchRange by remember { mutableStateOf(DateRange.MONTH) }
    var loaded by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { TransactionStore(context) }

    // بارگذاری از حافظه (فقط یک بار)
    LaunchedEffect(Unit) {
        store.transactions.collect { saved ->
            if (!loaded) {
                transactions.clear()
                transactions.addAll(saved)
                loaded = true
            }
        }
    }

    // درخواست مجوز نوتیفیکیشن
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

    // تابع کمکی برای ذخیره
    fun persist() {
        scope.launch { store.save(transactions.toList()) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("💰", fontSize = 22.sp)
                        Spacer(Modifier.width(8.dp))
                        Text("حسابک", fontWeight = FontWeight.Bold)
                    }
                },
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
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (selectedTab) {
                0 -> HomeScreen(
                    transactions = transactions,
                    onAddIncome = { addIncome = true; editingTx = null; showAddDialog = true },
                    onAddExpense = { addIncome = false; editingTx = null; showAddDialog = true },
                    onEdit = { editingTx = it; addIncome = it.isIncome; showAddDialog = true },
                    onDelete = {
                        transactions.remove(it)
                        persist()
                    }
                )
                1 -> ReportsScreen(
                    transactions = transactions,
                    searchRange = searchRange,
                    onRangeChange = { searchRange = it }
                )
                2 -> SettingsScreen(darkMode = darkMode, onToggleDark = onToggleDark)
            }
        }
    }

    if (showAddDialog) {
        AddTransactionDialog(
            isIncome = addIncome,
            existing = editingTx,
            onDismiss = { showAddDialog = false; editingTx = null },
            onConfirm = { title, amount ->
                if (editingTx != null) {
                    val idx = transactions.indexOf(editingTx)
                    if (idx >= 0) {
                        transactions[idx] = editingTx!!.copy(title = title, amount = amount)
                    }
                } else {
                    transactions.add(
                        Transaction(
                            id = System.currentTimeMillis(),
                            title = title,
                            amount = amount,
                            isIncome = addIncome,
                            date = LocalDate.now()
                        )
                    )
                }
                persist()
                showAddDialog = false
                editingTx = null
            }
        )
    }
}

@Composable
fun HomeScreen(
    transactions: List<Transaction>,
    onAddIncome: () -> Unit,
    onAddExpense: () -> Unit,
    onEdit: (Transaction) -> Unit,
    onDelete: (Transaction) -> Unit
) {
    val totalIncome = transactions.filter { it.isIncome }.sumOf { it.amount }
    val totalExpense = transactions.filter { !it.isIncome }.sumOf { it.amount }
    val balance = totalIncome - totalExpense
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // کارت خلاصه
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        "موجودی کل",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        formatMoney(balance) + " تومان",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "⬆️ درآمد",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                formatMoney(totalIncome),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "⬇️ هزینه",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                formatMoney(totalExpense),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }

        // دکمه‌های افزودن
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onAddExpense,
                    modifier = Modifier.weight(1f).height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) { Text("➕ هزینه", fontWeight = FontWeight.Bold) }
                Button(
                    onClick = onAddIncome,
                    modifier = Modifier.weight(1f).height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary
                    )
                ) { Text("➕ درآمد", fontWeight = FontWeight.Bold) }
            }
        }

        // یادآور
        item { ReminderCard(context = context) }

        // عنوان لیست
        item {
            Text(
                "تراکنش‌های اخیر",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        // لیست
        if (transactions.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        "هنوز تراکنشی ثبت نشده",
                        modifier = Modifier.padding(16.dp),
                        color = Color.Gray
                    )
                }
            }
        } else {
            items(transactions.reversed()) { tx ->
                TransactionRow(
                    tx = tx,
                    onEdit = { onEdit(tx) },
                    onDelete = { onDelete(tx) }
                )
            }
        }
    }
}

@Composable
fun ReminderCard(context: android.content.Context) {
    var showDialog by remember { mutableStateOf(false) }
    var selectedMinutes by remember { mutableStateOf(1) }
    var selectedHours by remember { mutableStateOf(0) }
    var selectedDays by remember { mutableStateOf(0) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("🔔", fontSize = 24.sp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("یادآور", fontWeight = FontWeight.Bold)
                Text(
                    "زمان‌بندی اعلان تا ۶ ماه",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Button(onClick = { showDialog = true }) { Text("تنظیم") }
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("زمان‌بندی یادآور") },
            text = {
                Column {
                    Text("چند وقت بعد یادآوری شود؟")
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = selectedDays.toString(),
                            onValueChange = {
                                selectedDays = it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0
                            },
                            label = { Text("روز") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        OutlinedTextField(
                            value = selectedHours.toString(),
                            onValueChange = {
                                selectedHours = it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0
                            },
                            label = { Text("ساعت") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        OutlinedTextField(
                            value = selectedMinutes.toString(),
                            onValueChange = {
                                selectedMinutes = it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0
                            },
                            label = { Text("دقیقه") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "حداکثر ۶ ماه",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val totalMinutes = (selectedDays * 24 * 60L) +
                            (selectedHours * 60L) + selectedMinutes
                    if (totalMinutes > 0 && totalMinutes <= 6L * 30 * 24 * 60) {
                        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                            .setInitialDelay(totalMinutes, TimeUnit.MINUTES)
                            .setInputData(
                                workDataOf(
                                    "title" to "حسابک",
                                    "content" to "یادآور: هزینه‌هایت را ثبت کن!"
                                )
                            )
                            .build()
                        WorkManager.getInstance(context).enqueue(request)
                        showDialog = false
                    }
                }) { Text("تنظیم") }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("لغو") }
            }
        )
    }
}

@Composable
fun TransactionRow(tx: Transaction, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = if (tx.isIncome) "⬆️" else "⬇️", fontSize = 24.sp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    tx.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    tx.date.toString(),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = (if (tx.isIncome) "+" else "-") + formatMoney(tx.amount),
                    color = if (tx.isIncome) GreenBright else RedMain,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold
                )
                Row {
                    TextButton(
                        onClick = onEdit,
                        contentPadding = PaddingValues(4.dp)
                    ) { Text("✏️", fontSize = 16.sp) }
                    TextButton(
                        onClick = onDelete,
                        contentPadding = PaddingValues(4.dp)
                    ) { Text("🗑️", fontSize = 16.sp) }
                }
            }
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
    val filtered = transactions.filter {
        !it.date.isBefore(startDate) && !it.date.isAfter(today)
    }
    val income = filtered.filter { it.isIncome }.sumOf { it.amount }
    val expense = filtered.filter { !it.isIncome }.sumOf { it.amount }
    val maxVal = maxOf(income, expense, 1L)

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                "📊 گزارش‌ها",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }

        item {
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
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "مقایسه درآمد و هزینه",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(16.dp))

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(60.dp)
                                    .height(
                                        (income.toFloat() / maxVal * 150)
                                            .dp.coerceAtLeast(4.dp)
                                    )
                                    .background(GreenBright, RoundedCornerShape(8.dp))
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "درآمد",
                                fontWeight = FontWeight.Bold,
                                color = GreenBright
                            )
                            Text(
                                formatMoney(income),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(60.dp)
                                    .height(
                                        (expense.toFloat() / maxVal * 150)
                                            .dp.coerceAtLeast(4.dp)
                                    )
                                    .background(BlueBright, RoundedCornerShape(8.dp))
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "هزینه",
                                fontWeight = FontWeight.Bold,
                                color = BlueBright
                            )
                            Text(
                                formatMoney(expense),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                "تعداد: ${filtered.size} تراکنش",
                fontWeight = FontWeight.Bold
            )
        }

        items(filtered.reversed()) { tx ->
            TransactionRow(tx = tx, onEdit = {}, onDelete = {})
        }
    }
}

@Composable
fun SettingsScreen(darkMode: Boolean, onToggleDark: (Boolean) -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text(
            "⚙️ تنظیمات",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(16.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "🌙 حالت تاریک",
                    modifier = Modifier.weight(1f),
                    fontWeight = FontWeight.Medium
                )
                Switch(checked = darkMode, onCheckedChange = onToggleDark)
            }
        }

        Spacer(Modifier.height(12.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "👤 درباره حسابک",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "نسخه 1.0 - مدیریت مالی شخصی",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "سازنده:",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )
                Text(
                    "t.me/majidm2m2m",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun AddTransactionDialog(
    isIncome: Boolean,
    existing: Transaction?,
    onDismiss: () -> Unit,
    onConfirm: (String, Long) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var amount by remember { mutableStateOf(existing?.amount?.toString() ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    existing != null -> "ویرایش تراکنش"
                    isIncome -> "افزودن درآمد"
                    else -> "افزودن هزینه"
                }
            )
        },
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
            TextButton(onClick = {
                val amt = amount.toLongOrNull() ?: 0
                if (title.isNotBlank() && amt > 0) onConfirm(title, amt)
            }) { Text("ذخیره") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("لغو") }
        }
    )
}

fun formatMoney(amount: Long): String {
    return String.format("%,d", amount).replace(",", "،")
}
