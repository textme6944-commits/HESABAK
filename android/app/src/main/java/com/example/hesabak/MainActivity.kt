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
import androidx.compose.foundation.clickable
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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

val GreenBright = Color(0xFF43A047)
val BlueBright = Color(0xFF1E88E5)
val RedMain = Color(0xFFC62828)
val BgLight = Color(0xFFF1F8E9)
val BgDark = Color(0xFF0D1B0D)
val SurfDark = Color(0xFF1B2E1B)
val GreenSoft = Color(0xFFE8F5E9)
val BlueSoft = Color(0xFFE3F2FD)
val OrangeBright = Color(0xFFF57C00)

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
    val category: String = "",
    val reminderAt: Long? = null
)

fun defaultCategory(isIncome: Boolean): String =
    if (isIncome) "حقوق" else "قسط"

fun categoryList(isIncome: Boolean): List<String> =
    if (isIncome) listOf("حقوق", "مطالبات")
    else listOf("قسط", "وام", "تعهد مالی")

@Composable
fun HesabakApp() {
    val systemDark = isSystemInDarkTheme()
    var darkMode by remember { mutableStateOf(systemDark) }
    val colorScheme = if (darkMode) darkColorScheme(
        primary = Color(0xFF66BB6A), onPrimary = Color.Black,
        primaryContainer = GreenBright, onPrimaryContainer = Color.White,
        secondary = Color(0xFF64B5F6), onSecondary = Color.Black,
        secondaryContainer = BlueBright, onSecondaryContainer = Color.White,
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
    var currency by remember { mutableStateOf(Currency.TOMAN) }
    var loaded by remember { mutableStateOf(false) }
    var loadedCal by remember { mutableStateOf(false) }
    var loadedCur by remember { mutableStateOf(false) }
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
            if (!loaded) { transactions.clear(); transactions.addAll(saved); loaded = true }
        }
    }
    LaunchedEffect(Unit) {
        store.calendarType.collect { cal ->
            if (!loadedCal) { calendarType = cal; loadedCal = true }
        }
    }
    LaunchedEffect(Unit) {
        store.currency.collect { c ->
            if (!loadedCur) { currency = c; loadedCur = true }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    fun persist() { scope.launch { store.saveTransactions(transactions.toList()) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically) {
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
                    icon = { Text("🏠", fontSize = 18.sp) }, label = { Text("خانه", fontSize = 11.sp) })
                NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 },
                    icon = { Text("📊", fontSize = 18.sp) }, label = { Text("گزارش", fontSize = 11.sp) })
                NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 },
                    icon = { Text("📅", fontSize = 18.sp) }, label = { Text("ماهانه", fontSize = 11.sp) })
                NavigationBarItem(selected = selectedTab == 3, onClick = { selectedTab = 3 },
                    icon = { Text("🛠️", fontSize = 18.sp) }, label = { Text("ابزارها", fontSize = 11.sp) })
                NavigationBarItem(selected = selectedTab == 4, onClick = { selectedTab = 4 },
                    icon = { Text("⚙️", fontSize = 18.sp) }, label = { Text("تنظیمات", fontSize = 11.sp) })
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (selectedTab) {
                0 -> HomeScreen(
                    transactions = transactions,
                    calendarType = calendarType,
                    currency = currency,
                    onAddIncome = { addIncome = true; editingTx = null; showAddDialog = true },
                    onAddExpense = { addIncome = false; editingTx = null; showAddDialog = true },
                    onEdit = { editingTx = it; addIncome = it.isIncome; showAddDialog = true },
                    onDelete = { txToDelete = it },
                    onSetReminder = { reminderTx = it }
                )
                1 -> ReportsScreen(transactions, searchRange, calendarType, currency, onRangeChange = { searchRange = it })
                2 -> MonthlyScreen(transactions, calendarType, currency)
                3 -> ToolsScreen(calendarType)
                4 -> SettingsScreen(darkMode, onToggleDark, calendarType, currency,
                    onCalendarChange = { calendarType = it; scope.launch { store.saveCalendarType(it) } },
                    onCurrencyChange = { currency = it; scope.launch { store.saveCurrency(it) } })
            }
        }
    }

    if (showAddDialog) {
        AddTransactionDialog(
            isIncome = addIncome,
            existing = editingTx,
            calendarType = calendarType,
            currency = currency,
            onDismiss = { showAddDialog = false; editingTx = null },
            onConfirm = { title, amountToman, date, category ->
                if (editingTx != null) {
                    val idx = transactions.indexOf(editingTx)
                    if (idx >= 0) transactions[idx] = editingTx!!.copy(
                        title = title, amount = amountToman, date = date, category = category
                    )
                } else {
                    transactions.add(Transaction(
                        id = System.currentTimeMillis(), title = title,
                        amount = amountToman, isIncome = addIncome,
                        date = date, category = category
                    ))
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
            dismissButton = { TextButton(onClick = { txToDelete = null }) { Text("خیر") } }
        )
    }

    if (reminderTx != null) {
        ReminderDateDialog(
            calendarType = calendarType,
            initialDate = LocalDate.now().plusDays(1),
            onDismiss = { reminderTx = null },
            onConfirm = { targetDate ->
                val tx = reminderTx!!
                val targetTime = targetDate.atTime(9, 0)
                val triggerMs = targetTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                val delayMs = triggerMs - System.currentTimeMillis()
                if (delayMs > 0) {
                    val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                        .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                        .setInputData(workDataOf(
                            "title" to "حسابک - ${tx.title}",
                            "content" to "یادآور: ${tx.title} (${tx.category})"
                        ))
                        .build()
                    WorkManager.getInstance(context).enqueue(request)
                    val idx = transactions.indexOf(tx)
                    if (idx >= 0) {
                        transactions[idx] = tx.copy(reminderAt = triggerMs)
                        persist()
                    }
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
    currency: Currency,
    onAddIncome: () -> Unit,
    onAddExpense: () -> Unit,
    onEdit: (Transaction) -> Unit,
    onDelete: (Transaction) -> Unit,
    onSetReminder: (Transaction) -> Unit
) {
    val totalIncome = transactions.filter { it.isIncome }.sumOf { it.amount }
    val totalExpense = transactions.filter { !it.isIncome }.sumOf { it.amount }
    val balance = totalIncome - totalExpense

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
                        Text("موجودی کل", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(formatMoney(displayAmount(balance, currency)) + " " + currencyLabel(currency),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("⬆️ ${formatMoney(displayAmount(totalIncome, currency))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("⬇️ ${formatMoney(displayAmount(totalExpense, currency))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer)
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
                TransactionRow(tx, calendarType, currency,
                    { onEdit(tx) }, { onDelete(tx) }, { onSetReminder(tx) })
            }
        }
    }
}

@Composable
fun TransactionRow(
    tx: Transaction,
    calendarType: CalendarType,
    currency: Currency,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSetReminder: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text = if (tx.isIncome) "⬆️" else "⬇️", fontSize = 24.sp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(tx.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Row {
                    Text(DateConverter.formatShort(tx.date, calendarType),
                        style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    if (tx.category.isNotBlank()) {
                        Text("  •  ${tx.category}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                }
                if (tx.reminderAt != null) {
                    val rd = Instant.ofEpochMilli(tx.reminderAt).atZone(ZoneId.systemDefault()).toLocalDate()
                    Text("🔔 ${DateConverter.formatShort(rd, calendarType)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = (if (tx.isIncome) "+" else "-") + formatMoney(displayAmount(tx.amount, currency)),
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
fun ReportsScreen(
    transactions: List<Transaction>,
    searchRange: DateRange,
    calendarType: CalendarType,
    currency: Currency,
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
                        label = { Text(when (range) {
                            DateRange.DAY -> "روز"; DateRange.WEEK -> "هفته"
                            DateRange.MONTH -> "ماه"; DateRange.YEAR -> "سال"
                        }) })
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
                            Box(modifier = Modifier.width(60.dp)
                                .height((income.toFloat() / maxVal * 150).dp.coerceAtLeast(4.dp))
                                .background(GreenBright, RoundedCornerShape(8.dp)))
                            Spacer(Modifier.height(4.dp))
                            Text("درآمد", fontWeight = FontWeight.Bold, color = GreenBright)
                            Text(formatMoney(displayAmount(income, currency)), style = MaterialTheme.typography.bodySmall)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Box(modifier = Modifier.width(60.dp)
                                .height((expense.toFloat() / maxVal * 150).dp.coerceAtLeast(4.dp))
                                .background(BlueBright, RoundedCornerShape(8.dp)))
                            Spacer(Modifier.height(4.dp))
                            Text("هزینه", fontWeight = FontWeight.Bold, color = BlueBright)
                            Text(formatMoney(displayAmount(expense, currency)), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        item { Text("تعداد: ${filtered.size} تراکنش", fontWeight = FontWeight.Bold) }
        items(filtered.reversed()) { tx ->
            TransactionRow(tx, calendarType, currency, {}, {}, {})
        }
    }
}

@Composable
fun MonthlyScreen(transactions: List<Transaction>, calendarType: CalendarType, currency: Currency) {
    val currentYear = DateConverter.currentYear(calendarType)
    var selectedYear by remember { mutableStateOf(currentYear) }
    var expandedMonth by remember { mutableStateOf<Int?>(null) }

    // فقط هزینه‌ها، گروه‌بندی بر اساس ماه
    val expensesByMonth: Map<Int, List<Transaction>> = transactions
        .filter { !it.isIncome }
        .filter { tx ->
            val (y, _, _) = DateConverter.components(tx.date, calendarType)
            y == selectedYear
        }
        .groupBy { tx ->
            val (_, m, _) = DateConverter.components(tx.date, calendarType)
            m
        }

    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("📅 تعهدات ماهیانه", style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = { selectedYear--; expandedMonth = null }) { Text("◀️") }
                Text("سال $selectedYear", fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                IconButton(onClick = { selectedYear++; expandedMonth = null }) { Text("▶️") }
            }
        }
        items((1..12).toList()) { month ->
            val expenses = expensesByMonth[month] ?: emptyList()
            val total = expenses.sumOf { it.amount }
            val isExpanded = expandedMonth == month

            Card(
                modifier = Modifier.fillMaxWidth().clickable {
                    expandedMonth = if (isExpanded) null else month
                },
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isExpanded) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surface
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(DateConverter.getMonthName(month, calendarType),
                            fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.weight(1f))
                        Column(horizontalAlignment = Alignment.End) {
                            Text("جمع هزینه", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                            Text(formatMoney(displayAmount(total, currency)) + " " + currencyLabel(currency),
                                fontWeight = FontWeight.Bold, color = BlueBright)
                        }
                    }
                    if (isExpanded) {
                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider()
                        Spacer(Modifier.height(8.dp))
                        if (expenses.isEmpty()) {
                            Text("هزینه‌ای در این ماه ثبت نشده",
                                style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                        } else {
                            expenses.forEach { tx ->
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tx.title, style = MaterialTheme.typography.bodyMedium)
                                        Text(tx.category, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                    }
                                    Text(formatMoney(displayAmount(tx.amount, currency)) + " " + currencyLabel(currency),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold, color = BlueBright)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ToolsScreen(initialCalendar: CalendarType) {
    var sourceCal by remember { mutableStateOf(initialCalendar) }
    var targetCal by remember {
        mutableStateOf(if (initialCalendar == CalendarType.JALALI) CalendarType.GREGORIAN else CalendarType.JALALI)
    }
    var sourceDate by remember { mutableStateOf(LocalDate.now()) }

    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("🛠️ ابزارها", style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("تبدیل تاریخ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))

                    Text("از تقویم:", fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CalendarType.values().forEach { cal ->
                            FilterChip(selected = sourceCal == cal, onClick = { sourceCal = cal },
                                label = { Text(when (cal) {
                                    CalendarType.GREGORIAN -> "میلادی"
                                    CalendarType.JALALI -> "شمسی"
                                    CalendarType.HIJRI -> "قمری"
                                }) })
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                    DateStepper(sourceCal, sourceDate) { sourceDate = it }

                    Spacer(Modifier.height(16.dp))
                    Text("به تقویم:", fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CalendarType.values().forEach { cal ->
                            FilterChip(selected = targetCal == cal, onClick = { targetCal = cal },
                                label = { Text(when (cal) {
                                    CalendarType.GREGORIAN -> "میلادی"
                                    CalendarType.JALALI -> "شمسی"
                                    CalendarType.HIJRI -> "قمری"
                                }) })
                        }
                    }
                    Spacer(Modifier.height(16.dp))

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("نتیجه:", style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Spacer(Modifier.height(4.dp))
                            Text(DateConverter.format(sourceDate, targetCal),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Spacer(Modifier.height(4.dp))
                            val (y, m, d) = DateConverter.components(sourceDate, targetCal)
                            Text("${d} ${DateConverter.getMonthName(m, targetCal)} $y",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DateStepper(calendarType: CalendarType, date: LocalDate, onDateChange: (LocalDate) -> Unit) {
    val (year, month, day) = DateConverter.components(date, calendarType)
    val maxDay = DateConverter.getDaysInMonth(year, month, calendarType)

    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
        Column(modifier = Modifier.padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth()) {
                Text("سال", style = MaterialTheme.typography.labelMedium)
                IconButton(onClick = {
                    DateConverter.fromComponents(year - 1, month, day, calendarType)?.let { onDateChange(it) }
                }) { Text("◀", fontSize = 18.sp) }
                Text(year.toString(), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = {
                    DateConverter.fromComponents(year + 1, month, day, calendarType)?.let { onDateChange(it) }
                }) { Text("▶", fontSize = 18.sp) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth()) {
                Text("ماه", style = MaterialTheme.typography.labelMedium)
                IconButton(onClick = {
                    val nm = if (month == 1) 12 else month - 1
                    val ny = if (month == 1) year - 1 else year
                    DateConverter.fromComponents(ny, nm, day, calendarType)?.let { onDateChange(it) }
                }) { Text("◀", fontSize = 18.sp) }
                Text(DateConverter.getMonthName(month, calendarType),
                    fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                IconButton(onClick = {
                    val nm = if (month == 12) 1 else month + 1
                    val ny = if (month == 12) year + 1 else year
                    DateConverter.fromComponents(ny, nm, day, calendarType)?.let { onDateChange(it) }
                }) { Text("▶", fontSize = 18.sp) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth()) {
                Text("روز", style = MaterialTheme.typography.labelMedium)
                IconButton(onClick = {
                    if (day > 1) DateConverter.fromComponents(year, month, day - 1, calendarType)?.let { onDateChange(it) }
                }) { Text("◀", fontSize = 18.sp) }
                Text(day.toString().padStart(2, '0'), fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = {
                    if (day < maxDay) DateConverter.fromComponents(year, month, day + 1, calendarType)?.let { onDateChange(it) }
                }) { Text("▶", fontSize = 18.sp) }
            }
        }
    }
}

@Composable
fun ReminderDateDialog(
    calendarType: CalendarType,
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    var date by remember { mutableStateOf(initialDate) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تاریخ یادآور") },
        text = {
            Column {
                Text("تاریخ یادآوری را انتخاب کنید (ساعت ۹ صبح)", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))
                DateStepper(calendarType, date) { date = it }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(date) }) { Text("تایید") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("لغو") } }
    )
}

@Composable
fun SettingsScreen(
    darkMode: Boolean,
    onToggleDark: (Boolean) -> Unit,
    calendarType: CalendarType,
    currency: Currency,
    onCalendarChange: (CalendarType) -> Unit,
    onCurrencyChange: (Currency) -> Unit
) {
    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("⚙️ تنظیمات", style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("🌙 حالت تاریک", modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    Switch(checked = darkMode, onCheckedChange = onToggleDark)
                }
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("📅 نوع تقویم", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text("تاریخ‌ها به این تقویم نمایش داده می‌شوند",
                        style = MaterialTheme.typography.bodySmall, color = Color.Gray)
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
        }
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("💵 واحد پول", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text("ثبت و نمایش مبالغ با این واحد انجام می‌شود",
                        style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Currency.values().forEach { c ->
                            FilterChip(selected = currency == c, onClick = { onCurrencyChange(c) },
                                label = { Text(when (c) {
                                    Currency.TOMAN -> "تومان"
                                    Currency.RIAL -> "ریال"
                                }) })
                        }
                    }
                }
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("👤 درباره حسابک", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("نسخه 2.0 - مدیریت مالی شخصی", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("سازنده:", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    Text("t.me/majidm2m2m", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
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
}

@Composable
fun AddTransactionDialog(
    isIncome: Boolean,
    existing: Transaction?,
    calendarType: CalendarType,
    currency: Currency,
    onDismiss: () -> Unit,
    onConfirm: (String, Long, LocalDate, String) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var amount by remember {
        mutableStateOf(existing?.let { displayAmount(it.amount, currency).toString() } ?: "")
    }
    var category by remember { mutableStateOf(existing?.category?.takeIf { it.isNotBlank() } ?: defaultCategory(isIncome)) }
    var date by remember { mutableStateOf(existing?.date ?: LocalDate.now()) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(when { existing != null -> "ویرایش تراکنش"; isIncome -> "افزودن درآمد"; else -> "افزودن هزینه" }) },
        text = {
            Column {
                Text("نوع", fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    categoryList(isIncome).forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, fontSize = 12.sp) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))

                OutlinedTextField(value = title, onValueChange = { title = it },
                    label = { Text("عنوان") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))

                OutlinedTextField(value = amount,
                    onValueChange = { amount = it.filter { c -> c.isDigit() } },
                    label = { Text("مبلغ (${currencyLabel(currency)})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))

                OutlinedTextField(value = DateConverter.format(date, calendarType),
                    onValueChange = {}, readOnly = true,
                    label = { Text("تاریخ") },
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = {
                        IconButton(onClick = { showDatePicker = true }) { Text("📅", fontSize = 18.sp) }
                    })
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val displayAmt = amount.toLongOrNull() ?: 0
                if (title.isNotBlank() && displayAmt > 0) {
                    val tomanAmt = toToman(displayAmt, currency)
                    if (tomanAmt > 0) onConfirm(title, tomanAmt, date, category)
                }
            }) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("لغو") } }
    )

    if (showDatePicker) {
        AlertDialog(
            onDismissRequest = { showDatePicker = false },
            title = { Text("انتخاب تاریخ") },
            text = { DateStepper(calendarType, date) { date = it } },
            confirmButton = { TextButton(onClick = { showDatePicker = false }) { Text("تایید") } }
        )
    }
}
