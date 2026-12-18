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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.concurrent.TimeUnit

val GreenBright = Color(0xFF43A047)
val BlueBright = Color(0xFF1E88E5)
val RedMain = Color(0xFFC62828)
val BgLight = Color(0xFFF1F8E9)
val BgDark = Color(0xFF0D1B0D)
val SurfDark = Color(0xFF1B2E1B)
val GreenSoft = Color(0xFFE8F5E9)
val BlueSoft = Color(0xFFE3F2FD)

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
    val date: LocalDate,
    val reminderAt: Long? = null
)

@Composable
fun HesabakApp() {
    val systemDark = isSystemInDarkTheme()
    var darkMode by remember { mutableStateOf(systemDark) }
    val colorScheme = if (darkMode) darkColorScheme(
        primary = Color(0xFF66BB6A), onPrimary = Color.Black,
        primaryContainer = GreenBright, onPrimaryContainer = Color.White,
        secondary = Color(0xFF64B5F6), onSecondary = Color.Black,
        background = BgDark, surface = SurfDark, onSurface = Color(0xFFE8F5E9)
    ) else lightColorScheme(
        primary = GreenBright, onPrimary = Color.White,
        primaryContainer = GreenSoft, onPrimaryContainer = GreenBright,
        secondary = BlueBright, onSecondary = Color.White,
        secondaryContainer = BlueSoft, onSecondaryContainer = BlueBright,
        background = BgLight, surface = Color.White, onSurface = Color(0xFF1B1B1B)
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
    var calendarType by remember { mutableStateOf(CalendarType.GREGORIAN) }
    var loaded by remember { mutableStateOf(false) }
    var loadedCal by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingTx: Transaction? by remember { mutableStateOf(null) }
    var addIncome by remember { mutableStateOf(false) }
    var searchRange by remember { mutableStateOf(DateRange.MONTH) }
    var txToDelete by remember { mutableStateOf<Transaction?>(null) }
    var reminderTx by remember { mutableStateOf<Transaction?>(null) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { TransactionStore(context) }

    LaunchedEffect(Unit) {
        store.transactions.collect { saved ->
            if (!loaded) {
                transactions.clear(); transactions.addAll(saved); loaded = true
            }
        }
    }
    LaunchedEffect(Unit) {
        store.calendarType.collect { cal ->
            if (!loadedCal) { calendarType = cal; loadedCal = true }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    fun persist() { scope.launch { store.saveTransactions(transactions.toList()) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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
                NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 },
                    icon = { Text("🏠", fontSize = 20.sp) }, label = { Text("خانه") })
                NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 },
                    icon = { Text("📊", fontSize = 20.sp) }, label = { Text("گزارش") })
                NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 },
                    icon = { Text("📅", fontSize = 20.sp) }, label = { Text("ماهانه") })
                NavigationBarItem(selected = selectedTab == 3, onClick = { selectedTab = 3 },
                    icon = { Text("⚙️", fontSize = 20.sp) }, label = { Text("تنظیمات") })
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (selectedTab) {
                0 -> HomeScreen(
                    transactions = transactions,
                    calendarType = calendarType,
                    onAddIncome = { addIncome = true; editingTx = null; showAddDialog = true },
                    onAddExpense = { addIncome = false; editingTx = null; showAddDialog = true },
                    onEdit = { editingTx = it; addIncome = it.isIncome; showAddDialog = true },
                    onDelete = { txToDelete = it },
                    onSetReminder = { reminderTx = it }
                )
                1 -> ReportsScreen(transactions, searchRange, calendarType, onRangeChange = { searchRange = it })
                2 -> MonthlyScreen(transactions, calendarType)
                3 -> SettingsScreen(darkMode, onToggleDark, calendarType, onCalendarChange = {
                    calendarType = it
                    scope.launch { store.saveCalendarType(it) }
                })
            }
        }
    }

    if (showAddDialog) {
        AddTransactionDialog(
            isIncome = addIncome,
            existing = editingTx,
            calendarType = calendarType,
            onDismiss = { showAddDialog = false; editingTx = null },
            onConfirm = { title, amount, date ->
                if (editingTx != null) {
                    val idx = transactions.indexOf(editingTx)
                    if (idx >= 0) transactions[idx] = editingTx!!.copy(title = title, amount = amount, date = date)
                } else {
                    transactions.add(Transaction(System.currentTimeMillis(), title, amount, addIncome, date))
                }
                persist()
                showAddDialog = false; editingTx = null
            }
        )
    }

    if (txToDelete != null) {
        AlertDialog(
            onDismissRequest = { txToDelete = null },
            title = { Text("حذف تراکنش") },
            text = { Text("آیا از حذف «${txToDelete!!.title}» اطمینان دارید؟") },
            confirmButton = {
                TextButton(onClick = {
                    transactions.remove(txToDelete)
                    persist()
                    txToDelete = null
                }) { Text("بله") }
            },
            dismissButton = {
                TextButton(onClick = { txToDelete = null }) { Text("خیر") }
            }
        )
    }

    if (reminderTx != null) {
        ReminderDialog(
            onDismiss = { reminderTx = null },
            onConfirm = { delayMinutes ->
                val tx = reminderTx!!
                val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                    .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
                    .setInputData(workDataOf("title" to tx.title, "content" to "یادآور: ${tx.title}"))
                    .build()
                WorkManager.getInstance(context).enqueue(request)
                val idx = transactions.indexOf(tx)
                if (idx >= 0) {
                    transactions[idx] = tx.copy(reminderAt = System.currentTimeMillis() + delayMinutes * 60 * 1000)
                    persist()
                }
                reminderTx = null
            }
        )
    }
}

@Composable
fun HomeScreen(
    transactions: List<Transaction>,
    calendarType: CalendarType,
    onAddIncome: () -> Unit,
    onAddExpense: () -> Unit,
    onEdit: (Transaction) -> Unit,
    onDelete: (Transaction) -> Unit,
    onSetReminder: (Transaction) -> Unit
) {
    val totalIncome = transactions.filter { it.isIncome }.sumOf { it.amount }
    val totalExpense = transactions.filter { !it.isIncome }.sumOf { it.amount }
    val balance = totalIncome - totalExpense
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // کارت خلاصه - نصف ارتفاع قبلی
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("موجودی کل", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(formatMoney(balance), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("⬆️ ${formatMoney(totalIncome)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("⬇️ ${formatMoney(totalExpense)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
        }

        // دکمه‌های افزودن
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onAddExpense, modifier = Modifier.weight(1f).height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) { Text("➕ هزینه", fontWeight = FontWeight.Bold) }
                Button(onClick = onAddIncome, modifier = Modifier.weight(1f).height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                ) { Text("➕ درآمد", fontWeight = FontWeight.Bold) }
            }
        }

        item { ReminderCard(context = context) }

        item {
            Text("تراکنش‌های اخیر", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        if (transactions.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Text("هنوز تراکنشی ثبت نشده", modifier = Modifier.padding(16.dp), color = Color.Gray)
                }
            }
        } else {
            items(transactions.reversed()) { tx ->
                TransactionRow(tx, calendarType, { onEdit(tx) }, { onDelete(tx) }, { onSetReminder(tx) })
            }
        }
    }
}

@Composable
fun ReminderCard(context: android.content.Context) {
    var showDialog by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("🔔", fontSize = 24.sp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("یادآور", fontWeight = FontWeight.Bold)
                Text("زمان‌بندی اعلان تا ۶ ماه", style = MaterialTheme.typography.bodySmall)
            }
            Button(onClick = { showDialog = true }) { Text("تنظیم") }
        }
    }
    if (showDialog) {
        ReminderDialog(
            onDismiss = { showDialog = false },
            onConfirm = { delayMinutes ->
                val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                    .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
                    .setInputData(workDataOf("title" to "حسابک", "content" to "یادآور: هزینه‌هایت را ثبت کن!"))
                    .build()
                WorkManager.getInstance(context).enqueue(request)
                showDialog = false
            }
        )
    }
}

@Composable
fun ReminderDialog(onDismiss: () -> Unit, onConfirm: (Long) -> Unit) {
    var days by remember { mutableStateOf(0) }
    var hours by remember { mutableStateOf(0) }
    var minutes by remember { mutableStateOf(1) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("زمان‌بندی یادآور") },
        text = {
            Column {
                Text("چند وقت بعد یادآوری شود؟")
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = days.toString(),
                        onValueChange = { days = it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 },
                        label = { Text("روز") }, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(value = hours.toString(),
                        onValueChange = { hours = it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 },
                        label = { Text("ساعت") }, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(value = minutes.toString(),
                        onValueChange = { minutes = it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 },
                        label = { Text("دقیقه") }, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                Spacer(Modifier.height(8.dp))
                Text("حداکثر ۶ ماه", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val total = days * 24 * 60L + hours * 60L + minutes
                if (total > 0 && total <= 6L * 30 * 24 * 60) onConfirm(total)
            }) { Text("تنظیم") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("لغو") } }
    )
}

@Composable
fun TransactionRow(tx: Transaction, calendarType: CalendarType, onEdit: () -> Unit, onDelete: () -> Unit, onSetReminder: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text = if (tx.isIncome) "⬆️" else "⬇️", fontSize = 24.sp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(tx.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(DateConverter.format(tx.date, calendarType), style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                if (tx.reminderAt != null) {
                    Text("🔔 یادآور فعال", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = (if (tx.isIncome) "+" else "-") + formatMoney(tx.amount),
                    color = if (tx.isIncome) GreenBright else RedMain,
                    style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold
                )
                Row {
                    TextButton(onClick = onSetReminder, contentPadding = PaddingValues(4.dp)) { Text("🔔", fontSize = 14.sp) }
                    TextButton(onClick = onEdit, contentPadding = PaddingValues(4.dp)) { Text("✏️", fontSize = 14.sp) }
                    TextButton(onClick = onDelete, contentPadding = PaddingValues(4.dp)) { Text("🗑️", fontSize = 14.sp) }
                }
            }
        }
    }
}

@Composable
fun ReportsScreen(transactions: List<Transaction>, searchRange: DateRange, calendarType: CalendarType, onRangeChange: (DateRange) -> Unit) {
    val today = LocalDate.now()
    val startDate = when (searchRange) {
        DateRange.DAY -> today
        DateRange.WEEK -> today.minusDays(7)
        DateRange.MONTH -> today.minusDays(30)
        DateRange.YEAR -> today.minusDays(365)
    }
    val filtered = transactions.filter { !it.date.isBefore(startDate) && !it.date.isAfter(today) }
    val income = filtered.filter { it.isIncome }.sumOf { it.amount }
    val expense = filtered.filter { !it.isIncome }.sumOf { it.amount }
    val maxVal = maxOf(income, expense, 1L)

    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("📊 گزارش‌ها", style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DateRange.values().forEach { range ->
                    FilterChip(selected = searchRange == range, onClick = { onRangeChange(range) },
                        label = { Text(when (range) { DateRange.DAY -> "روز"; DateRange.WEEK -> "هفته"; DateRange.MONTH -> "ماه"; DateRange.YEAR -> "سال" }) })
                }
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("مقایسه درآمد و هزینه", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Box(modifier = Modifier.width(60.dp).height((income.toFloat() / maxVal * 150).dp.coerceAtLeast(4.dp)).background(GreenBright, RoundedCornerShape(8.dp)))
                            Spacer(Modifier.height(4.dp))
                            Text("درآمد", fontWeight = FontWeight.Bold, color = GreenBright)
                            Text(formatMoney(income), style = MaterialTheme.typography.bodySmall)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Box(modifier = Modifier.width(60.dp).height((expense.toFloat() / maxVal * 150).dp.coerceAtLeast(4.dp)).background(BlueBright, RoundedCornerShape(8.dp)))
                            Spacer(Modifier.height(4.dp))
                            Text("هزینه", fontWeight = FontWeight.Bold, color = BlueBright)
                            Text(formatMoney(expense), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        item { Text("تعداد: ${filtered.size} تراکنش", fontWeight = FontWeight.Bold) }
        items(filtered.reversed()) { tx ->
            TransactionRow(tx, calendarType, {}, {}, {})
        }
    }
}

@Composable
fun MonthlyScreen(transactions: List<Transaction>, calendarType: CalendarType) {
    val currentYear = DateConverter.currentYear(calendarType)
    var selectedYear by remember { mutableStateOf(currentYear) }

    // گروه‌بندی بر اساس تقویم انتخابی
    val grouped: Map<String, List<Transaction>> = when (calendarType) {
        CalendarType.GREGORIAN -> transactions.groupBy { "${it.date.year}-${it.date.monthValue.toString().padStart(2, '0')}" }
        CalendarType.JALALI -> transactions.groupBy {
            val (jy, jm, _) = DateConverter.gregorianToJalali(it.date.year, it.date.monthValue, it.date.dayOfMonth)
            "$jy-${jm.toString().padStart(2, '0')}"
        }
        CalendarType.HIJRI -> transactions.groupBy {
            val (hy, hm, _) = DateConverter.gregorianToHijri(it.date.year, it.date.monthValue, it.date.dayOfMonth)
            "$hy-${hm.toString().padStart(2, '0')}"
        }
    }

    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("📅 تعهدات ماهیانه", style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconButton(onClick = { selectedYear-- }) { Text("◀️") }
                Text("سال $selectedYear", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = { selectedYear++ }) { Text("▶️") }
            }
        }
        items((1..12).toList()) { month ->
            val key = "$selectedYear-${month.toString().padStart(2, '0')}"
            val txList = grouped[key] ?: emptyList()
            val income = txList.filter { it.isIncome }.sumOf { it.amount }
            val expense = txList.filter { !it.isIncome }.sumOf { it.amount }
            val balance = income - expense

            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(DateConverter.getMonthName(month, calendarType),
                            fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.weight(1f))
                        Text("${txList.size} مورد", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("⬆️ درآمد", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                            Text(formatMoney(income), fontWeight = FontWeight.Bold, color = GreenBright)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("⬇️ هزینه", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                            Text(formatMoney(expense), fontWeight = FontWeight.Bold, color = BlueBright)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("موجودی", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                            Text(formatMoney(balance), fontWeight = FontWeight.Bold)
                        }
                    }
                    if (txList.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider()
                        txList.forEach { tx ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(tx.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                Text(
                                    (if (tx.isIncome) "+" else "-") + formatMoney(tx.amount),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (tx.isIncome) GreenBright else RedMain
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(darkMode: Boolean, onToggleDark: (Boolean) -> Unit, calendarType: CalendarType, onCalendarChange: (CalendarType) -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("⚙️ تنظیمات", style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))

        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("🌙 حالت تاریک", modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                Switch(checked = darkMode, onCheckedChange = onToggleDark)
            }
        }
        Spacer(Modifier.height(12.dp))

        // نوع تقویم
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("📅 نوع تقویم", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text("تاریخ‌ها و ماه‌ها به این تقویم نمایش داده می‌شوند", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CalendarType.values().forEach { cal ->
                        FilterChip(selected = calendarType == cal, onClick = { onCalendarChange(cal) },
                            label = { Text(when (cal) {
                                CalendarType.GREGORIAN -> "میلادی"
                                CalendarType.JALALI -> "شمسی"
                                CalendarType.HIJRI -> "قمری"
                            }) })
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        // درباره
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("👤 درباره حسابک", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("نسخه 1.0 - مدیریت مالی شخصی", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Text("سازنده:", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                Text("t.me/majidm2m2m", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(12.dp))

        // ارتباط با سازنده
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("📞 ارتباط با سازنده", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("شماره تماس: ", style = MaterialTheme.typography.bodyMedium)
                    Text("09146444450", style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun AddTransactionDialog(isIncome: Boolean, existing: Transaction?, calendarType: CalendarType, onDismiss: () -> Unit, onConfirm: (String, Long, LocalDate) -> Unit) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var amount by remember { mutableStateOf(existing?.amount?.toString() ?: "") }
    var dateText by remember {
        mutableStateOf(existing?.let { DateConverter.format(it.date, calendarType) } ?: DateConverter.format(LocalDate.now(), calendarType))
    }
    var dateError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(when { existing != null -> "ویرایش تراکنش"; isIncome -> "افزودن درآمد"; else -> "افزودن هزینه" }) },
        text = {
            Column {
                OutlinedTextField(value = title, onValueChange = { title = it },
                    label = { Text("عنوان") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = amount,
                    onValueChange = { amount = it.filter { c -> c.isDigit() } },
                    label = { Text("مبلغ (تومان)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = dateText,
                    onValueChange = { dateText = it; dateError = false },
                    label = { Text("تاریخ (${DateConverter.formatHint(calendarType)})") },
                    isError = dateError,
                    modifier = Modifier.fillMaxWidth())
                if (dateError) Text("تاریخ نامعتبر است", color = RedMain, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val amt = amount.toLongOrNull() ?: 0
                val date = DateConverter.parse(dateText, calendarType)
                if (date == null) { dateError = true; return@TextButton }
                if (title.isNotBlank() && amt > 0) onConfirm(title, amt, date)
            }) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("لغو") } }
    )
}

fun formatMoney(amount: Long): String = String.format("%,d", amount).replace(",", "،")
