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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

val GreenBright = Color(0xFF43A047)
val BlueBright = Color(0xFF1E88E5)
val CobaltBlue = Color(0xFF0047AB)
val RedMain = Color(0xFFC62828)
val BgLight = Color(0xFFF1F8E9)
val BgDark = Color(0xFF0D1B0D)
val SurfDark = Color(0xFF1B2E1B)
val GreenSoft = Color(0xFFE8F5E9)
val BlueSoft = Color(0xFFE3F2FD)
val LightBlueExpanded = Color(0xFFBBDEFB)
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

data class Check(
    val id: Long,
    val title: String,
    val amount: Long,
    val date: LocalDate,
    val isIssued: Boolean,
    val reminderAt: Long? = null
)

data class Note(
    val id: Long,
    val title: String,
    val content: String
)

fun defaultCategory(isIncome: Boolean): String =
    if (isIncome) "حقوق" else "قسط"

fun categoryList(isIncome: Boolean): List<String> =
    if (isIncome) listOf("حقوق", "مطالبات")
    else listOf("قسط", "وام", "تعهد مالی")

@Composable
fun HesabakApp() {
    var darkMode by remember { mutableStateOf(true) }
    val store = remember { TransactionStore(LocalContext.current) }

    LaunchedEffect(Unit) {
        darkMode = store.darkModeDefault.first()
    }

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
        MainScreen(
            darkMode = darkMode,
            onToggleDark = {
                darkMode = it
                // ذخیره در DataStore (به‌صورت غیرهمگام)
            }
        )
    }
}

@Composable
fun HesabakTopBar() {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = LocalDateTime.now()
        }
    }

    val (jy, jm, jd) = DateConverter.gregorianToJalali(
        now.year, now.monthValue, now.dayOfMonth
    )
    val dateStr = "$jd ${DateConverter.getMonthName(jm, CalendarType.JALALI)}"
    val timeStr = String.format("%02d:%02d", now.hour, now.minute)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CobaltBlue)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(dateStr, color = Color.White, fontSize = 13.sp,
                fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("💰", fontSize = 18.sp)
                Spacer(Modifier.width(6.dp))
                Text("حسابک", color = Color.White,
                    fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            Spacer(Modifier.weight(1f))
            Text(timeStr, color = Color.White, fontSize = 13.sp,
                fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun MainScreen(darkMode: Boolean, onToggleDark: (Boolean) -> Unit) {
    var selectedTab by remember { mutableStateOf(0) }
    val transactions = remember { mutableStateListOf<Transaction>() }
    val checks = remember { mutableStateListOf<Check>() }
    val notes = remember { mutableStateListOf<Note>() }
    val insurances = remember { mutableStateListOf<Insurance>() }
    var calendarType by remember { mutableStateOf(CalendarType.GREGORIAN) }
    var currency by remember { mutableStateOf(Currency.TOMAN) }
    var notifSettings by remember { mutableStateOf(NotificationSettings()) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingTx: Transaction? by remember { mutableStateOf(null) }
    var addIncome by remember { mutableStateOf(false) }
    var searchRange by remember { mutableStateOf(DateRange.MONTH) }
    var txToDelete by remember { mutableStateOf<Transaction?>(null) }
    var reminderTx by remember { mutableStateOf<Transaction?>(null) }

    var pinHash by remember { mutableStateOf<String?>(null) }
    var pinLoaded by remember { mutableStateOf(false) }
    var pinVerified by remember { mutableStateOf(false) }

    var userSession by remember { mutableStateOf(UserSession(null, false)) }
    var passwordHash by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { TransactionStore(context) }

    // بارگذاری اولیه همه داده‌ها
    LaunchedEffect(Unit) {
        transactions.clear(); transactions.addAll(store.transactions.first())
        checks.clear(); checks.addAll(store.checks.first())
        notes.clear(); notes.addAll(store.notes.first())
        insurances.clear(); insurances.addAll(store.insurances.first())
        calendarType = store.calendarType.first()
        currency = store.currency.first()
        notifSettings = store.notificationSettings.first()
    }

    // جمع‌آوری PIN
    LaunchedEffect(Unit) {
        store.pinHash.collect { hash ->
            pinHash = hash
            if (!pinLoaded) {
                if (hash == null) pinVerified = true
                pinLoaded = true
            }
        }
    }

    // جمع‌آوری session کاربر
    LaunchedEffect(Unit) {
        store.userSession.collect { userSession = it }
    }

    LaunchedEffect(Unit) {
        store.passwordHash.collect { passwordHash = it }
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

    fun persist() {
        scope.launch { store.saveTransactions(transactions.toList()) }
    }

    // حالت بارگذاری
    if (!pinLoaded) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    // صفحه قفل
    if (pinHash != null && !pinVerified) {
        PinLockScreen(
            savedHash = pinHash ?: "",
            onUnlock = { pinVerified = true }
        )
        return
    }

    Scaffold(
        topBar = { HesabakTopBar() },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Text("🏠", fontSize = 18.sp) },
                    label = { Text("خانه", fontSize = 11.sp) })
                NavigationBarItem(selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Text("📊", fontSize = 18.sp) },
                    label = { Text("گزارش", fontSize = 11.sp) })
                NavigationBarItem(selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Text("📅", fontSize = 18.sp) },
                    label = { Text("ماهانه", fontSize = 11.sp) })
                NavigationBarItem(selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Text("🛠️", fontSize = 18.sp) },
                    label = { Text("ابزارها", fontSize = 11.sp) })
                NavigationBarItem(selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    icon = { Text("⚙️", fontSize = 18.sp) },
                    label = { Text("تنظیمات", fontSize = 11.sp) })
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
                1 -> ReportsScreen(transactions, searchRange, currency,
                    onRangeChange = { searchRange = it })
                2 -> MonthlyScreen(transactions, calendarType, currency)
                3 -> ToolsScreen(
                    calendarType = calendarType,
                    currency = currency,
                    checks = checks,
                    notes = notes,
                    insurances = insurances,
                    onChecksChange = { newList ->
                        checks.clear(); checks.addAll(newList)
                        scope.launch { store.saveChecks(newList) }
                    },
                    onNotesChange = { newList ->
                        notes.clear(); notes.addAll(newList)
                        scope.launch { store.saveNotes(newList) }
                    },
                    onInsurancesChange = { newList ->
                        insurances.clear(); insurances.addAll(newList)
                        scope.launch { store.saveInsurances(newList) }
                    }
                )
                4 -> SettingsScreen(
                    darkMode = darkMode,
                    onToggleDark = onToggleDark,
                    calendarType = calendarType,
                    currency = currency,
                    notificationSettings = notifSettings,
                    savedPin = pinHash,
                    onSetPin = { newHash ->
                        pinHash = newHash
                        scope.launch { store.savePin(newHash) }
                    },
                    onDeletePin = {
                        pinHash = null
                        scope.launch { store.clearPin() }
                    },
                    userSession = userSession,
                    savedPasswordHash = passwordHash,
                    onLogin = { username, passHash ->
                        userSession = UserSession(username, true)
                        passwordHash = passHash
                        scope.launch { store.saveUser(username, passHash) }
                    },
                    onLogout = {
                        userSession = userSession.copy(loggedIn = false)
                        scope.launch { store.logout() }
                    },
                    onCalendarChange = {
                        calendarType = it
                        scope.launch { store.saveCalendarType(it) }
                    },
                    onCurrencyChange = {
                        currency = it
                        scope.launch { store.saveCurrency(it) }
                    },
                    onNotificationSettingsChange = { new ->
                        notifSettings = new
                        scope.launch { store.saveNotificationSettings(new) }
                    }
                )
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
                    persist(); txToDelete = null
                }) { Text("بله") }
            },
            dismissButton = {
                TextButton(onClick = { txToDelete = null }) { Text("خیر") }
            }
        )
    }

    if (reminderTx != null) {
        ReminderDateDialog(
            calendarType = calendarType,
            initialDate = LocalDate.now().plusDays(1),
            onDismiss = { reminderTx = null },
            onConfirm = { targetDate ->
                val tx = reminderTx!!
                val triggerMs = targetDate.atTime(9, 0)
                    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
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
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("موجودی کل",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(formatMoney(displayAmount(balance, currency)) +
                                " " + currencyLabel(currency),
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
        item {
            Text("تراکنش‌های اخیر",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
        }
        if (transactions.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)) {
                    Text("هنوز تراکنشی ثبت نشده",
                        modifier = Modifier.padding(16.dp), color = Color.Gray)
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
    Card(modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = if (tx.isIncome) "⬆️" else "⬇️", fontSize = 24.sp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(tx.title, style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium)
                Row {
                    Text(DateConverter.formatShort(tx.date, calendarType),
                        style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    if (tx.category.isNotBlank()) {
                        Text("  •  ${tx.category}",
                            style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                }
                if (tx.reminderAt != null) {
                    val rd = Instant.ofEpochMilli(tx.reminderAt)
                        .atZone(ZoneId.systemDefault()).toLocalDate()
                    Text("🔔 ${DateConverter.formatShort(rd, calendarType)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = (if (tx.isIncome) "+" else "-") +
                            formatMoney(displayAmount(tx.amount, currency)),
                    color = if (tx.isIncome) GreenBright else RedMain,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold
                )
                Row {
                    TextButton(onClick = onSetReminder,
                        contentPadding = PaddingValues(4.dp)) {
                        Text("🔔", fontSize = 14.sp)
                    }
                    TextButton(onClick = onEdit,
                        contentPadding = PaddingValues(4.dp)) {
                        Text("✏️", fontSize = 14.sp)
                    }
                    TextButton(onClick = onDelete,
                        contentPadding = PaddingValues(4.dp)) {
                        Text("🗑️", fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun ReportsScreen(
    transactions: List<Transaction>,
    searchRange: DateRange,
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
            Text("📊 گزارش‌ها",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold)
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
            Card(modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("مقایسه درآمد و هزینه",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(modifier = Modifier.width(60.dp)
                                .height((income.toFloat() / maxVal * 150)
                                    .dp.coerceAtLeast(4.dp))
                                .background(GreenBright, RoundedCornerShape(8.dp)))
                            Spacer(Modifier.height(4.dp))
                            Text("درآمد", fontWeight = FontWeight.Bold,
                                color = GreenBright)
                            Text(formatMoney(displayAmount(income, currency)),
                                style = MaterialTheme.typography.bodySmall)
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(modifier = Modifier.width(60.dp)
                                .height((expense.toFloat() / maxVal * 150)
                                    .dp.coerceAtLeast(4.dp))
                                .background(BlueBright, RoundedCornerShape(8.dp)))
                            Spacer(Modifier.height(4.dp))
                            Text("هزینه", fontWeight = FontWeight.Bold,
                                color = BlueBright)
                            Text(formatMoney(displayAmount(expense, currency)),
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(8.dp))
                    Row {
                        Text("جمع درآمد: ",
                            style = MaterialTheme.typography.bodyMedium)
                        Text(formatMoney(displayAmount(income, currency)) +
                                " " + currencyLabel(currency),
                            fontWeight = FontWeight.Bold, color = GreenBright
