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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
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

fun toPersianDigits(input: String): String {
    val map = mapOf(
        '0' to '۰', '1' to '۱', '2' to '۲', '3' to '۳', '4' to '۴',
        '5' to '۵', '6' to '۶', '7' to '۷', '8' to '۸', '9' to '۹'
    )
    return input.map { map[it] ?: it }.joinToString("")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { KharjdanApp() }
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
fun KharjdanApp() {
    val appContext = LocalContext.current
    var darkMode by remember { mutableStateOf(true) }
    val store = remember { TransactionStore(appContext) }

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
            onToggleDark = { darkMode = it }
        )
    }
}

@Composable
fun KharjdanTopBar() {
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
                Text("خرج‌دان", color = Color.White,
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

    LaunchedEffect(Unit) {
        transactions.clear(); transactions.addAll(store.transactions.first())
        checks.clear(); checks.addAll(store.checks.first())
        notes.clear(); notes.addAll(store.notes.first())
        insurances.clear(); insurances.addAll(store.insurances.first())
        calendarType = store.calendarType.first()
        currency = store.currency.first()
        notifSettings = store.notificationSettings.first()
    }

    LaunchedEffect(Unit) {
        store.pinHash.collect { hash ->
            pinHash = hash
            if (!pinLoaded) {
                if (hash == null) pinVerified = true
                pinLoaded = true
            }
        }
    }

    LaunchedEffect(Unit) {
        store.userSession.collect { userSession = it }
    }

    LaunchedEffect(Unit) {
        store.passwordHash.collect { passwordHash = it }
    }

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

    if (!pinLoaded) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (pinHash != null && !pinVerified) {
        PinLockScreen(
            savedHash = pinHash ?: "",
            onUnlock = { pinVerified = true }
        )
        return
    }

    Scaffold(
        topBar = { KharjdanTopBar() },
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
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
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
                            "title" to "خرج‌دان - ${tx.title}",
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
    var searchQuery by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf<String?>(null) }

    val today = LocalDate.now()
    val startDate = when (searchRange) {
        DateRange.DAY -> today
        DateRange.WEEK -> today.minusDays(7)
        DateRange.MONTH -> today.minusDays(30)
        DateRange.YEAR -> today.minusDays(365)
    }

    val filtered = transactions.filter { tx ->
        val inDate = !tx.date.isBefore(startDate) && !tx.date.isAfter(today)
        val inSearch = searchQuery.isBlank() ||
                tx.title.contains(searchQuery, ignoreCase = true) ||
                tx.category.contains(searchQuery, ignoreCase = true)
        val inCategory = categoryFilter == null || tx.category == categoryFilter
        inDate && inSearch && inCategory
    }

    val income = filtered.filter { it.isIncome }.sumOf { it.amount }
    val expense = filtered.filter { !it.isIncome }.sumOf { it.amount }
    val maxVal = maxOf(income, expense, 1L)

    val count = filtered.size
    val avgAmount = if (count > 0) filtered.sumOf { it.amount } / count else 0L
    val maxAmount = filtered.maxOfOrNull { it.amount } ?: 0L
    val minAmount = filtered.minOfOrNull { it.amount } ?: 0L

    val availableCategories = transactions
        .map { it.category }
        .filter { it.isNotBlank() }
        .distinct()

    val trendData: List<Float> = when (searchRange) {
        DateRange.DAY -> listOf(expense.toFloat())
        DateRange.WEEK -> (0..6).map { i ->
            val d = today.minusDays((6 - i).toLong())
            filtered.filter { it.date == d && !it.isIncome }
                .sumOf { it.amount }.toFloat()
        }
        DateRange.MONTH -> (0..29).map { i ->
            val d = today.minusDays((29 - i).toLong())
            filtered.filter { it.date == d && !it.isIncome }
                .sumOf { it.amount }.toFloat()
        }
        DateRange.YEAR -> (0..11).map { i ->
            val mDate = today.minusMonths((11 - i).toLong())
            filtered.filter {
                !it.isIncome &&
                        it.date.monthValue == mDate.monthValue &&
                        it.date.year == mDate.year
            }.sumOf { it.amount }.toFloat()
        }
    }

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
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("🔍 جستجو در عنوان و دسته‌بندی") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Text("✖", fontSize = 16.sp)
                        }
                    }
                }
            )
        }

        if (availableCategories.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = categoryFilter == null,
                            onClick = { categoryFilter = null },
                            label = { Text("همه") }
                        )
                    }
                    items(availableCategories) { cat ->
                        FilterChip(
                            selected = categoryFilter == cat,
                            onClick = { categoryFilter = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }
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
                    Text("📈 آمار کلی",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        StatBox("تعداد", "$count تراکنش", Modifier.weight(1f))
                        StatBox("میانگین",
                            formatMoney(displayAmount(avgAmount, currency)),
                            Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        StatBox("بیشترین",
                            formatMoney(displayAmount(maxAmount, currency)),
                            Modifier.weight(1f))
                        StatBox("کمترین",
                            formatMoney(displayAmount(minAmount, currency)),
                            Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(8.dp))
                    Row {
                        Text("جمع درآمد: ",
                            style = MaterialTheme.typography.bodyMedium)
                        Text(formatMoney(displayAmount(income, currency)) +
                                " " + currencyLabel(currency),
                            fontWeight = FontWeight.Bold, color = GreenBright)
                    }
                    Row {
                        Text("جمع هزینه: ",
                            style = MaterialTheme.typography.bodyMedium)
                        Text(formatMoney(displayAmount(expense, currency)) +
                                " " + currencyLabel(currency),
                            fontWeight = FontWeight.Bold, color = BlueBright)
                    }
                    Row {
                        Text("موجودی: ",
                            style = MaterialTheme.typography.bodyMedium)
                        Text(formatMoney(displayAmount(income - expense, currency)) +
                                " " + currencyLabel(currency),
                            fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (trendData.isNotEmpty() && trendData.any { it > 0f }) {
            item {
                Card(modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("📈 روند هزینه‌ها",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold)
                        Text(
                            when (searchRange) {
                                DateRange.DAY -> "امروز"
                                DateRange.WEEK -> "۷ روز اخیر"
                                DateRange.MONTH -> "۳۰ روز اخیر"
                                DateRange.YEAR -> "۱۲ ماه اخیر"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                        Spacer(Modifier.height(12.dp))
                        VicoLineChart(
                            data = trendData,
                            modifier = Modifier.fillMaxWidth().height(180.dp)
                        )
                    }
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
                }
            }
        }
    }
}

@Composable
fun StatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
        Text(value, style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold)
    }
}

@Composable
fun VicoLineChart(data: List<Float>, modifier: Modifier = Modifier) {
    if (data.isEmpty()) return
    val modelProducer = remember { CartesianChartModelProducer() }
    LaunchedEffect(data) {
        modelProducer.runTransaction {
            lineSeries {
                series(*data.toTypedArray())
            }
        }
    }
    CartesianChartHost(
        chart = rememberCartesianChart(
            rememberLineCartesianLayer()
        ),
        modelProducer = modelProducer,
        modifier = modifier
    )
}

@Composable
fun MonthlyScreen(
    transactions: List<Transaction>,
    calendarType: CalendarType,
    currency: Currency
) {
    val currentYear = DateConverter.currentYear(calendarType)
    var selectedYear by remember { mutableStateOf(currentYear) }
    var expandedMonth by remember { mutableStateOf<Int?>(null) }

    val expensesByMonth: Map<Int, List<Transaction>> = transactions
        .filter { !it.isIncome }
        .filter { tx ->
            val (y, _, _) = DateConverter.components(tx.date, calendarType)
            y == selectedYear
        }
        .groupBy { tx ->
            val (_, m, _) = DateConverter.components(tx.date, calendarType)
            m.coerceIn(1, 12)
        }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text("📅 تعهدات ماهیانه",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold)
        }
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = { selectedYear--; expandedMonth = null }) {
                    Text("◀️")
                }
                Text("سال $selectedYear",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center)
                IconButton(onClick = { selectedYear++; expandedMonth = null }) {
                    Text("▶️")
                }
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
                    containerColor = if (isExpanded) LightBlueExpanded
                    else MaterialTheme.colorScheme.surface
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(DateConverter.getMonthName(month, calendarType),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isExpanded) Color.White
                            else MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.weight(1f))
                        Column(horizontalAlignment = Alignment.End) {
                            Text("جمع هزینه",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isExpanded) Color.White else Color.Gray)
                            Text(formatMoney(displayAmount(total, currency)) +
                                    " " + currencyLabel(currency),
                                fontWeight = FontWeight.Bold,
                                color = if (isExpanded) Color.White else BlueBright)
                        }
                    }
                    if (isExpanded) {
                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider(color = Color.White.copy(alpha = 0.5f))
                        Spacer(Modifier.height(8.dp))
                        if (expenses.isEmpty()) {
                            Text("هزینه‌ای در این ماه ثبت نشده",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White)
                        } else {
                            expenses.forEach { tx ->
                                Row(
                                    modifier = Modifier.fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tx.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White)
                                        Text(tx.category,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.8f))
                                    }
                                    Text(formatMoney(displayAmount(tx.amount, currency)) +
                                            " " + currencyLabel(currency),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = RedMain)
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
fun DateStepper(
    calendarType: CalendarType,
    date: LocalDate,
    onDateChange: (LocalDate) -> Unit
) {
    val (year, month, day) = DateConverter.components(date, calendarType)
    val maxDay = DateConverter.getDaysInMonth(year, month, calendarType)

    Card(modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)) {
        Column(modifier = Modifier.padding(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("سال", style = MaterialTheme.typography.labelMedium)
                IconButton(onClick = {
                    DateConverter.fromComponents(year - 1, month, day, calendarType)
                        ?.let { onDateChange(it) }
                }) { Text("◀", fontSize = 18.sp) }
                Text(year.toString(), fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = {
                    DateConverter.fromComponents(year + 1, month, day, calendarType)
                        ?.let { onDateChange(it) }
                }) { Text("▶", fontSize = 18.sp) }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("ماه", style = MaterialTheme.typography.labelMedium)
                IconButton(onClick = {
                    val nm = if (month == 1) 12 else month - 1
                    val ny = if (month == 1) year - 1 else year
                    DateConverter.fromComponents(ny, nm, day, calendarType)
                        ?.let { onDateChange(it) }
                }) { Text("◀", fontSize = 18.sp) }
                Text(DateConverter.getMonthName(month, calendarType),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall)
                IconButton(onClick = {
                    val nm = if (month == 12) 1 else month + 1
                    val ny = if (month == 12) year + 1 else year
                    DateConverter.fromComponents(ny, nm, day, calendarType)
                        ?.let { onDateChange(it) }
                }) { Text("▶", fontSize = 18.sp) }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("روز", style = MaterialTheme.typography.labelMedium)
                IconButton(onClick = {
                    if (day > 1) DateConverter.fromComponents(year, month, day - 1,
                        calendarType)?.let { onDateChange(it) }
                }) { Text("◀", fontSize = 18.sp) }
                Text(day.toString().padStart(2, '0'),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = {
                    if (day < maxDay) DateConverter.fromComponents(year, month,
                        day + 1, calendarType)?.let { onDateChange(it) }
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
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("تاریخ یادآور") },
            text = {
                Column {
                    Text("تاریخ یادآوری را انتخاب کنید (ساعت ۹ صبح)",
                        style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(12.dp))
                    DateStepper(calendarType, date) { date = it }
                }
            },
            confirmButton = {
                TextButton(onClick = { onConfirm(date) }) { Text("تایید") }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text("لغو") }
            }
        )
    }
}

@Composable
fun NotificationSettingsDialog(
    initial: NotificationSettings,
    onSave: (NotificationSettings) -> Unit,
    onDismiss: () -> Unit
) {
    var enabled by remember { mutableStateOf(initial.enabled) }
    var intervalValue by remember { mutableStateOf(initial.intervalValue.toString()) }
    var intervalUnit by remember { mutableStateOf(initial.intervalUnit) }
    var totalShows by remember { mutableStateOf(initial.totalShows.toString()) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("🔔 تنظیمات اعلان‌ها") },
            text = {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("فعال‌سازی اعلان‌ها", modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.Medium)
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }
                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(12.dp))
                    Text("فاصله زمانی تکرار:", fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = intervalValue,
                            onValueChange = { intervalValue = it.filter { c -> c.isDigit() } },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number),
                            label = { Text("عدد") }
                        )
                        FilterChip(
                            selected = intervalUnit == "MINUTE",
                            onClick = { intervalUnit = "MINUTE" },
                            label = { Text("دقیقه") }
                        )
                        FilterChip(
                            selected = intervalUnit == "HOUR",
                            onClick = { intervalUnit = "HOUR" },
                            label = { Text("ساعت") }
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("تعداد نمایش:", fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = totalShows,
                        onValueChange = { totalShows = it.filter { c -> c.isDigit() } },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number),
                        label = { Text("چند بار نمایش داده شود؟") }
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("۱ = فقط یک بار، ۳ = سه بار با فاصله زمانی بالا",
                        style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val value = (intervalValue.toIntOrNull() ?: 1).coerceAtLeast(1)
                    val shows = (totalShows.toIntOrNull() ?: 1).coerceAtLeast(1)
                    onSave(NotificationSettings(
                        enabled = enabled,
                        intervalValue = value,
                        intervalUnit = intervalUnit,
                        totalShows = shows
                    ))
                }) { Text("ذخیره") }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text("لغو") }
            }
        )
    }
}

@Composable
fun CalendarTypeDialog(
    current: CalendarType,
    onSelect: (CalendarType) -> Unit,
    onDismiss: () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("📅 نوع تقویم") },
            text = {
                Column {
                    Text("تاریخ‌ها به این تقویم نمایش داده می‌شوند",
                        style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    Spacer(Modifier.height(12.dp))
                    CalendarType.values().forEach { cal ->
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .clickable { onSelect(cal) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = current == cal,
                                onClick = { onSelect(cal) }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                when (cal) {
                                    CalendarType.GREGORIAN -> "میلادی"
                                    CalendarType.JALALI -> "شمسی"
                                    CalendarType.HIJRI -> "قمری"
                                },
                                fontWeight = if (current == cal) FontWeight.Bold
                                else FontWeight.Normal
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text("بستن") }
            }
        )
    }
}

@Composable
fun CurrencyDialog(
    current: Currency,
    onSelect: (Currency) -> Unit,
    onDismiss: () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("💵 واحد پول") },
            text = {
                Column {
                    Text("ثبت و نمایش مبالغ با این واحد انجام می‌شود",
                        style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    Spacer(Modifier.height(12.dp))
                    Currency.values().forEach { c ->
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .clickable { onSelect(c) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = current == c,
                                onClick = { onSelect(c) }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                when (c) {
                                    Currency.TOMAN -> "تومان"
                                    Currency.RIAL -> "ریال"
                                },
                                fontWeight = if (current == c) FontWeight.Bold
                                else FontWeight.Normal
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text("بستن") }
            }
        )
    }
}

@Composable
fun SettingsScreen(
    darkMode: Boolean,
    onToggleDark: (Boolean) -> Unit,
    calendarType: CalendarType,
    currency: Currency,
    notificationSettings: NotificationSettings,
    savedPin: String?,
    onSetPin: (String) -> Unit,
    onDeletePin: () -> Unit,
    userSession: UserSession,
    savedPasswordHash: String?,
    onLogin: (String, String) -> Unit,
    onLogout: () -> Unit,
    onCalendarChange: (CalendarType) -> Unit,
    onCurrencyChange: (Currency) -> Unit,
    onNotificationSettingsChange: (NotificationSettings) -> Unit
) {
    var showNotifDialog by remember { mutableStateOf(false) }
    var showUpdateDetailsDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showContactDialog by remember { mutableStateOf(false) }
    var showSupportDialog by remember { mutableStateOf(false) }
    var showPinSetup by remember { mutableStateOf(false) }
    var showAccountDialog by remember { mutableStateOf(false) }
    var showCalendarDialog by remember { mutableStateOf(false) }
    var showCurrencyDialog by remember { mutableStateOf(false) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("⚙️ تنظیمات",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold)
                    Card(
                        modifier = Modifier.clickable { showAccountDialog = true },
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = 12.dp, vertical = 8.dp
                            ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("👤", fontSize = 16.sp)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (userSession.loggedIn)
                                    userSession.username ?: "حساب"
                                else "ورود",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🌙 حالت تاریک", modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.Medium)
                        Switch(checked = darkMode, onCheckedChange = onToggleDark)
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth()
                        .clickable { showPinSetup = true },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🔐", fontSize = 20.sp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("قفل برنامه",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (savedPin != null) "فعال" else "غیرفعال",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray
                            )
                        }
                        Text("◀️", fontSize = 16.sp)
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth()
                        .clickable { showCalendarDialog = true },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("📅", fontSize = 20.sp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("نوع تقویم",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium)
                            Text(
                                when (calendarType) {
                                    CalendarType.GREGORIAN -> "میلادی"
                                    CalendarType.JALALI -> "شمسی"
                                    CalendarType.HIJRI -> "قمری"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray
                            )
                        }
                        Text("◀️", fontSize = 16.sp)
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth()
                        .clickable { showCurrencyDialog = true },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("💵", fontSize = 20.sp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("واحد پول",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium)
                            Text(
                                when (currency) {
                                    Currency.TOMAN -> "تومان"
                                    Currency.RIAL -> "ریال"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray
                            )
                        }
                        Text("◀️", fontSize = 16.sp)
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth()
                        .clickable { showNotifDialog = true },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🔔", fontSize = 20.sp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("اعلان‌ها",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (notificationSettings.enabled)
                                    "${toPersianDigits(notificationSettings.totalShows.toString())} بار، هر " +
                                            "${toPersianDigits(notificationSettings.intervalValue.toString())} " +
                                            (if (notificationSettings.intervalUnit == "MINUTE")
                                                "دقیقه" else "ساعت")
                                else "غیرفعال",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray
                            )
                        }
                        Text("◀️", fontSize = 16.sp)
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth()
                        .clickable { showUpdateDetailsDialog = true },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("📋", fontSize = 20.sp)
                        Spacer(Modifier.width(12.dp))
                        Text("جزئیات به‌روزرسانی",
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium)
                        Text("◀️", fontSize = 16.sp)
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth()
                        .clickable { showAboutDialog = true },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("ℹ️", fontSize = 20.sp)
                        Spacer(Modifier.width(12.dp))
                        Text("درباره خرج‌دان",
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium)
                        Text("◀️", fontSize = 16.sp)
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth()
                        .clickable { showContactDialog = true },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("📞", fontSize = 20.sp)
                        Spacer(Modifier.width(12.dp))
                        Text("ارتباط با سازنده",
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium)
                        Text("◀️", fontSize = 16.sp)
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth()
                        .clickable { showSupportDialog = true },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("💝", fontSize = 20.sp)
                        Spacer(Modifier.width(12.dp))
                        Text("حمایت مالی",
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium)
                        Text("◀️", fontSize = 16.sp)
                    }
                }
            }

            if (userSession.loggedIn) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Button(
                            onClick = onLogout,
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RedMain
                            )
                        ) {
                            Text("🚪 خروج از حساب کاربری",
                                fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (showPinSetup) {
            PinSetupDialog(
                hasExistingPin = savedPin != null,
                savedHash = savedPin ?: "",
                onSave = { newHash -> onSetPin(newHash); showPinSetup = false },
                onDelete = { onDeletePin(); showPinSetup = false },
                onDismiss = { showPinSetup = false }
            )
        }

        if (showAccountDialog) {
            AccountDialog(
                userSession = userSession,
                hasAccount = savedPasswordHash != null,
                savedUsername = userSession.username,
                savedPasswordHash = savedPasswordHash,
                onLogin = { username, passHash ->
                    onLogin(username, passHash)
                    showAccountDialog = false
                },
                onLogout = {
                    onLogout()
                    showAccountDialog = false
                },
                onDismiss = { showAccountDialog = false }
            )
        }

        if (showCalendarDialog) {
            CalendarTypeDialog(
                current = calendarType,
                onSelect = { cal ->
                    onCalendarChange(cal)
                    showCalendarDialog = false
                },
                onDismiss = { showCalendarDialog = false }
            )
        }

        if (showCurrencyDialog) {
            CurrencyDialog(
                current = currency,
                onSelect = { c ->
                    onCurrencyChange(c)
                    showCurrencyDialog = false
                },
                onDismiss = { showCurrencyDialog = false }
            )
        }

        if (showNotifDialog) {
            NotificationSettingsDialog(
                initial = notificationSettings,
                onSave = { newSettings ->
                    onNotificationSettingsChange(newSettings)
                    showNotifDialog = false
                },
                onDismiss = { showNotifDialog = false }
            )
        }

        if (showUpdateDetailsDialog) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                AlertDialog(
                    onDismissRequest = { showUpdateDetailsDialog = false },
                    title = { Text("📋 جزئیات به‌روزرسانی") },
                    text = {
                        Column {
                            Text("نسخه ۳.۱", fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(10.dp))
                            Text("• جستجوی متنی در تراکنش‌ها",
                                style = MaterialTheme.typography.bodyMedium)
                            Text("• فیلتر بر اساس دسته‌بندی",
                                style = MaterialTheme.typography.bodyMedium)
                            Text("• آمار کامل (تعداد، میانگین، بیشترین، کمترین)",
                                style = MaterialTheme.typography.bodyMedium)
                            Text("• نمودار خطی Vico برای روند هزینه",
                                style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(10.dp))
                            Text("نسخه ۳.۰",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(6.dp))
                            Text("• قفل برنامه با رمز ۴ رقمی",
                                style = MaterialTheme.typography.bodyMedium)
                            Text("• حساب کاربری با ورود/خروج",
                                style = MaterialTheme.typography.bodyMedium)
                            Text("• بیمه‌نامه‌ها با یادآور",
                                style = MaterialTheme.typography.bodyMedium)
                            Text("• آمار دلار و طلا (آنلاین)",
                                style = MaterialTheme.typography.bodyMedium)
                            Text("• تقویم شمسی با مناسبت‌ها",
                                style = MaterialTheme.typography.bodyMedium)
                            Text("• تغییر نام به خرج‌دان",
                                style = MaterialTheme.typography.bodyMedium)
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showUpdateDetailsDialog = false }) {
                            Text("بستن")
                        }
                    }
                )
            }
        }

        if (showAboutDialog) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                AlertDialog(
                    onDismissRequest = { showAboutDialog = false },
                    title = { Text("ℹ️ درباره خرج‌دان") },
                    text = {
                        Column {
                            Text("نسخه ۳.۱ - مدیریت مالی شخصی",
                                style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(12.dp))
                            Text("سازنده:",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray)
                            Spacer(Modifier.height(4.dp))
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text("t.me/majidm2m2m",
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showAboutDialog = false }) {
                            Text("بستن")
                        }
                    }
                )
            }
        }

        if (showContactDialog) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                AlertDialog(
                    onDismissRequest = { showContactDialog = false },
                    title = { Text("📞 ارتباط با سازنده") },
                    text = {
                        Column {
                            Text("شماره تماس:",
                                style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(6.dp))
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text("09146444450",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("برای پیشنهاد، انتقاد یا رفع اشکال با ما در تماس باشید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray)
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showContactDialog = false }) {
                            Text("بستن")
                        }
                    }
                )
            }
        }

        if (showSupportDialog) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                AlertDialog(
                    onDismissRequest = { showSupportDialog = false },
                    title = { Text("💝 حمایت مالی") },
                    text = {
                        Column {
                            Text(
                                "با حمایت مالی خود ما را در پیشبرد اهداف برنامه و " +
                                        "برنامه‌های کاربردی دیگر جهت رفاه حال تمام " +
                                        "کاربران عزیز یاری کنید.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(12.dp))
                            Text("با تشکر",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(12.dp))
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("شماره کارت:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer)
                                    Spacer(Modifier.height(4.dp))
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text("6037998142256808",
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text("بنام مجید مهدی پور",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showSupportDialog = false }) {
                            Text("بستن")
                        }
                    }
                )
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
        mutableStateOf(existing?.let {
            displayAmount(it.amount, currency).toString()
        } ?: "")
    }
    var category by remember {
        mutableStateOf(existing?.category?.takeIf { it.isNotBlank() }
            ?: defaultCategory(isIncome))
    }
    var date by remember { mutableStateOf(existing?.date ?: LocalDate.now()) }
    var showDatePicker by remember { mutableStateOf(false) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = {
                Text(when {
                    existing != null -> "ویرایش تراکنش"
                    isIncome -> "افزودن درآمد"
                    else -> "افزودن هزینه"
                })
            },
            text = {
                Column {
                    Text("نوع", fontWeight = FontWeight.Medium,
                        style = MaterialTheme.typography.bodyMedium)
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
                    OutlinedTextField(
                        value = title, onValueChange = { title = it },
                        label = { Text("عنوان") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it.filter { c -> c.isDigit() } },
                        label = { Text("مبلغ (${currencyLabel(currency)})") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = DateConverter.format(date, calendarType),
                        onValueChange = {}, readOnly = true,
                        label = { Text("تاریخ") },
                        modifier = Modifier.fillMaxWidth(),
                        trailingIcon = {
                            IconButton(onClick = { showDatePicker = true }) {
                                Text("📅", fontSize = 18.sp)
                            }
                        }
                    )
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
            dismissButton = {
                TextButton(onClick = onDismiss) { Text("لغو") }
            }
        )
    }

    if (showDatePicker) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            AlertDialog(
                onDismissRequest = { showDatePicker = false },
                title = { Text("انتخاب تاریخ") },
                text = { DateStepper(calendarType, date) { date = it } },
                confirmButton = {
                    TextButton(onClick = { showDatePicker = false }) { Text("تایید") }
                }
            )
        }
    }
}
