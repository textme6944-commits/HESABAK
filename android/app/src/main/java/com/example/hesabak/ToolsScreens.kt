package com.example.hesabak

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

data class ToolItem(val icon: String, val title: String, val id: String)

@Composable
fun ToolsScreen(
    calendarType: CalendarType,
    currency: Currency,
    checks: List<Check>,
    notes: List<Note>,
    insurances: List<Insurance>,
    onChecksChange: (List<Check>) -> Unit,
    onNotesChange: (List<Note>) -> Unit,
    onInsurancesChange: (List<Insurance>) -> Unit
) {
    var activeTool by remember { mutableStateOf<String?>(null) }

    if (activeTool == null) {
        ToolsMenuScreen(onToolClick = { activeTool = it })
    } else {
        BackHandler { activeTool = null }
        when (activeTool) {
            "date" -> DateConversionTool(calendarType, onBack = { activeTool = null })
            "checks" -> ChecksTool(
                checks = checks, calendarType = calendarType,
                currency = currency, onChecksChange = onChecksChange,
                onBack = { activeTool = null }
            )
            "notes" -> NotesTool(
                notes = notes, onNotesChange = onNotesChange,
                onBack = { activeTool = null }
            )
            "insurance" -> InsuranceTool(
                insurances = insurances, calendarType = calendarType,
                currency = currency, onInsurancesChange = onInsurancesChange,
                onBack = { activeTool = null }
            )
            "calculator" -> CalculatorTool(onBack = { activeTool = null })
            "market" -> MarketTool(onBack = { activeTool = null })
            "calendar" -> CalendarTool(onBack = { activeTool = null })
        }
    }
}

@Composable
fun ToolsMenuScreen(onToolClick: (String) -> Unit) {
    val tools = listOf(
        ToolItem("📅", "تبدیل تاریخ", "date"),
        ToolItem("💳", "چک‌ها", "checks"),
        ToolItem("🛡️", "بیمه‌نامه", "insurance"),
        ToolItem("📝", "یادداشت", "notes"),
        ToolItem("🧮", "ماشین حساب", "calculator"),
        ToolItem("📊", "دلار و طلا", "market"),
        ToolItem("🗓️", "تقویم", "calendar")
    )

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        // ✅ وسط‌چین
        Text("🛠️ ابزارها",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(16.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(tools) { tool ->
                ToolGridCard(tool.icon, tool.title) { onToolClick(tool.id) }
            }
        }
    }
}

@Composable
fun ToolGridCard(icon: String, title: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .aspectRatio(1f)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(icon, fontSize = 44.sp)
            Spacer(Modifier.height(6.dp))
            Text(title,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2)
        }
    }
}

@Composable
fun DateConversionTool(initialCalendar: CalendarType, onBack: () -> Unit) {
    var sourceCal by remember { mutableStateOf(initialCalendar) }
    var targetCal by remember {
        mutableStateOf(
            if (initialCalendar == CalendarType.JALALI) CalendarType.GREGORIAN
            else CalendarType.JALALI
        )
    }
    var sourceDate by remember { mutableStateOf(LocalDate.now()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Text("⬅️", fontSize = 20.sp) }
                Text("📅 تبدیل تاریخ",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold)
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("از تقویم:", fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CalendarType.values().forEach { cal ->
                            FilterChip(
                                selected = sourceCal == cal,
                                onClick = { sourceCal = cal },
                                label = {
                                    Text(when (cal) {
                                        CalendarType.GREGORIAN -> "میلادی"
                                        CalendarType.JALALI -> "شمسی"
                                        CalendarType.HIJRI -> "قمری"
                                    })
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    DateStepper(sourceCal, sourceDate) { sourceDate = it }
                    Spacer(Modifier.height(16.dp))
                    Text("به تقویم:", fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CalendarType.values().forEach { cal ->
                            FilterChip(
                                selected = targetCal == cal,
                                onClick = { targetCal = cal },
                                label = {
                                    Text(when (cal) {
                                        CalendarType.GREGORIAN -> "میلادی"
                                        CalendarType.JALALI -> "شمسی"
                                        CalendarType.HIJRI -> "قمری"
                                    })
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("نتیجه:",
                                style = MaterialTheme.typography.labelMedium,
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
fun ChecksTool(
    checks: List<Check>,
    calendarType: CalendarType,
    currency: Currency,
    onChecksChange: (List<Check>) -> Unit,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingCheck by remember { mutableStateOf<Check?>(null) }
    var checkToDelete by remember { mutableStateOf<Check?>(null) }
    var reminderCheck by remember { mutableStateOf<Check?>(null) }

    val context = LocalContext.current
    val filtered = checks.filter { if (selectedTab == 0) it.isIssued else !it.isIssued }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Text("⬅️", fontSize = 20.sp) }
                Text("💳 چک‌ها",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold)
            }
        }
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text("صادر شده") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = { Text("دریافت شده") },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Button(
                onClick = { showAddDialog = true; editingCheck = null },
                modifier = Modifier.fillMaxWidth()
            ) { Text("➕ افزودن چک") }
        }
        if (filtered.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)) {
                    Text("هنوز چکی ثبت نشده",
                        modifier = Modifier.padding(16.dp), color = Color.Gray)
                }
            }
        } else {
            items(filtered.reversed()) { c ->
                CheckRow(
                    c, calendarType, currency,
                    onEdit = { editingCheck = c; showAddDialog = true },
                    onDelete = { checkToDelete = c },
                    onSetReminder = { reminderCheck = c }
                )
            }
        }
    }

    if (showAddDialog) {
        AddCheckDialog(
            isIssued = selectedTab == 0,
            existing = editingCheck,
            calendarType = calendarType,
            currency = currency,
            onDismiss = { showAddDialog = false; editingCheck = null },
            onConfirm = { title, amountToman, date ->
                if (editingCheck != null) {
                    val idx = checks.indexOf(editingCheck)
                    if (idx >= 0) onChecksChange(
                        checks.toMutableList().also {
                            it[idx] = editingCheck!!.copy(
                                title = title, amount = amountToman, date = date
                            )
                        }
                    )
                } else {
                    onChecksChange(checks + Check(
                        id = System.currentTimeMillis(),
                        title = title, amount = amountToman, date = date,
                        isIssued = selectedTab == 0
                    ))
                }
                showAddDialog = false; editingCheck = null
            }
        )
    }

    if (checkToDelete != null) {
        CompositionLocalProvider(
            androidx.compose.ui.platform.LocalLayoutDirection provides
                    androidx.compose.ui.unit.LayoutDirection.Rtl
        ) {
            AlertDialog(
                onDismissRequest = { checkToDelete = null },
                title = { Text("حذف چک") },
                text = { Text("آیا از حذف «${checkToDelete!!.title}» اطمینان دارید؟") },
                confirmButton = {
                    TextButton(onClick = {
                        onChecksChange(checks - checkToDelete!!)
                        checkToDelete = null
                    }) { Text("بله") }
                },
                dismissButton = {
                    TextButton(onClick = { checkToDelete = null }) { Text("خیر") }
                }
            )
        }
    }

    if (reminderCheck != null) {
        ReminderDateDialog(
            calendarType = calendarType,
            initialDate = LocalDate.now().plusDays(1),
            onDismiss = { reminderCheck = null },
            onConfirm = { targetDate ->
                val c = reminderCheck!!
                val triggerMs = targetDate.atTime(9, 0)
                    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                val delayMs = triggerMs - System.currentTimeMillis()
                if (delayMs > 0) {
                    val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                        .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                        .setInputData(workDataOf(
                            "title" to "مالی تک - چک ${c.title}",
                            "content" to "یادآور چک: ${c.title}"
                        ))
                        .build()
                    WorkManager.getInstance(context).enqueue(request)
                    val idx = checks.indexOf(c)
                    if (idx >= 0) {
                        onChecksChange(
                            checks.toMutableList().also {
                                it[idx] = c.copy(reminderAt = triggerMs)
                            }
                        )
                    }
                }
                reminderCheck = null
            }
        )
    }
}

@Composable
fun CheckRow(
    check: Check,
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
            Text(text = if (check.isIssued) "📤" else "📥", fontSize = 24.sp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(check.title, style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium)
                Text(DateConverter.formatShort(check.date, calendarType),
                    style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                if (check.reminderAt != null) {
                    val rd = Instant.ofEpochMilli(check.reminderAt)
                        .atZone(ZoneId.systemDefault()).toLocalDate()
                    Text("🔔 ${DateConverter.formatShort(rd, calendarType)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatMoney(displayAmount(check.amount, currency)) +
                            " " + currencyLabel(currency),
                    color = if (check.isIssued) RedMain else GreenBright,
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
fun AddCheckDialog(
    isIssued: Boolean,
    existing: Check?,
    calendarType: CalendarType,
    currency: Currency,
    onDismiss: () -> Unit,
    onConfirm: (String, Long, LocalDate) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var amount by remember {
        mutableStateOf(existing?.let { displayAmount(it.amount, currency).toString() } ?: "")
    }
    var date by remember { mutableStateOf(existing?.date ?: LocalDate.now()) }
    var showDatePicker by remember { mutableStateOf(false) }

    CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides
                androidx.compose.ui.unit.LayoutDirection.Rtl
    ) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = {
                Text(when {
                    existing != null -> "ویرایش چک"
                    isIssued -> "افزودن چک صادر شده"
                    else -> "افزودن چک دریافت شده"
                })
            },
            text = {
                Column {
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
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
                        if (tomanAmt > 0) onConfirm(title, tomanAmt, date)
                    }
                }) { Text("ذخیره") }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text("لغو") }
            }
        )
    }

    if (showDatePicker) {
        CompositionLocalProvider(
            androidx.compose.ui.platform.LocalLayoutDirection provides
                    androidx.compose.ui.unit.LayoutDirection.Rtl
        ) {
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

@Composable
fun NotesTool(
    notes: List<Note>,
    onNotesChange: (List<Note>) -> Unit,
    onBack: () -> Unit
) {
    var editingNote by remember { mutableStateOf<Note?>(null) }
    var isAddingNew by remember { mutableStateOf(false) }

    when {
        editingNote != null || isAddingNew -> {
            BackHandler { editingNote = null; isAddingNew = false }
            NoteEditorScreen(
                note = editingNote,
                onSave = { title, content ->
                    if (editingNote != null) {
                        val idx = notes.indexOf(editingNote)
                        if (idx >= 0) onNotesChange(
                            notes.toMutableList().also {
                                it[idx] = editingNote!!.copy(title = title, content = content)
                            }
                        )
                    } else {
                        onNotesChange(notes + Note(
                            id = System.currentTimeMillis(),
                            title = title, content = content
                        ))
                    }
                    editingNote = null; isAddingNew = false
                },
                onDelete = {
                    if (editingNote != null) onNotesChange(notes - editingNote!!)
                    editingNote = null; isAddingNew = false
                },
                onCancel = { editingNote = null; isAddingNew = false }
            )
        }
        else -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) { Text("⬅️", fontSize = 20.sp) }
                        Text("📝 یادداشت‌ها",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold)
                    }
                }
                item {
                    Button(
                        onClick = { isAddingNew = true },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("➕ افزودن یادداشت") }
                }
                if (notes.isEmpty()) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)) {
                            Text("هنوز یادداشتی ثبت نشده",
                                modifier = Modifier.padding(16.dp), color = Color.Gray)
                        }
                    }
                } else {
                    items(notes.reversed()) { n ->
                        Card(
                            modifier = Modifier.fillMaxWidth()
                                .clickable { editingNote = n },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("📝", fontSize = 24.sp)
                                Spacer(Modifier.width(12.dp))
                                Text(n.title, modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium)
                                Text("◀️", fontSize = 16.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NoteEditorScreen(
    note: Note?,
    onSave: (String, String) -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit
) {
    var title by remember { mutableStateOf(note?.title ?: "") }
    var content by remember { mutableStateOf(note?.content ?: "") }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onCancel) { Text("⬅️", fontSize = 20.sp) }
            Text(if (note != null) "ویرایش یادداشت" else "یادداشت جدید",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold)
        }
        OutlinedTextField(
            value = title, onValueChange = { title = it },
            label = { Text("عنوان") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = content, onValueChange = { content = it },
            label = { Text("متن یادداشت") },
            modifier = Modifier.fillMaxWidth().weight(1f),
            maxLines = 20
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { if (title.isNotBlank()) onSave(title, content) },
                modifier = Modifier.weight(1f)
            ) { Text("💾 ذخیره") }
            if (note != null) {
                Button(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = RedMain)
                ) { Text("🗑️ حذف") }
            }
        }
    }

    if (showDeleteConfirm) {
        CompositionLocalProvider(
            androidx.compose.ui.platform.LocalLayoutDirection provides
                    androidx.compose.ui.unit.LayoutDirection.Rtl
        ) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                title = { Text("حذف یادداشت") },
                text = { Text("آیا از حذف این یادداشت اطمینان دارید؟") },
                confirmButton = {
                    TextButton(onClick = {
                        showDeleteConfirm = false; onDelete()
                    }) { Text("بله") }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirm = false }) { Text("خیر") }
                }
            )
        }
    }
}

@Composable
fun CalculatorTool(onBack: () -> Unit) {
    var display by remember { mutableStateOf("0") }
    var currentInput by remember { mutableStateOf("") }
    var previousValue by remember { mutableStateOf<Double?>(null) }
    var pendingOp by remember { mutableStateOf<Char?>(null) }
    var justEvaluated by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
            as android.content.ClipboardManager

    fun calculate(a: Double, b: Double, op: Char): Double? = when (op) {
        '+' -> a + b; '-' -> a - b; '×' -> a * b
        '÷' -> if (b == 0.0) null else a / b
        else -> null
    }

    fun formatNumber(d: Double): String {
        return if (d == d.toLong().toDouble()) d.toLong().toString()
        else {
            val s = String.format("%.6f", d).trimEnd('0').trimEnd('.')
            if (s.isEmpty()) "0" else s
        }
    }

    fun inputDigit(d: Char) {
        errorMsg = null
        if (justEvaluated) { currentInput = ""; justEvaluated = false }
        if (d == '.') {
            if (currentInput.contains('.')) return
            currentInput = if (currentInput.isEmpty()) "0." else currentInput + "."
        } else {
            if (currentInput == "0") currentInput = d.toString()
            else if (currentInput.length < 15) currentInput += d
        }
        display = if (currentInput.isEmpty()) "0" else currentInput
    }

    fun inputOp(op: Char) {
        errorMsg = null
        val currentVal = currentInput.toDoubleOrNull()
        if (currentVal == null && previousValue == null) return
        if (currentVal != null && previousValue != null && pendingOp != null) {
            val result = calculate(previousValue!!, currentVal, pendingOp!!)
            if (result == null) { errorMsg = "خطا: تقسیم بر صفر"; return }
            previousValue = result
            display = formatNumber(result)
        } else if (currentVal != null) previousValue = currentVal
        pendingOp = op; currentInput = ""; justEvaluated = false
    }

    fun inputPercent() {
        errorMsg = null
        val currentVal = currentInput.toDoubleOrNull() ?: return
        val result = currentVal / 100.0
        currentInput = result.toString(); display = formatNumber(result)
    }

    fun inputEquals() {
        errorMsg = null
        val currentVal = currentInput.toDoubleOrNull()
        if (currentVal != null && previousValue != null && pendingOp != null) {
            val result = calculate(previousValue!!, currentVal, pendingOp!!)
            if (result == null) { errorMsg = "خطا: تقسیم بر صفر"; return }
            display = formatNumber(result)
            currentInput = result.toString()
            previousValue = null; pendingOp = null; justEvaluated = true
        }
    }

    fun clearAll() {
        display = "0"; currentInput = ""; previousValue = null
        pendingOp = null; justEvaluated = false; errorMsg = null
    }

    fun backspace() {
        if (justEvaluated) return
        currentInput = currentInput.dropLast(1)
        display = if (currentInput.isEmpty()) "0" else currentInput
    }

    fun copyResult() {
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("calc", display))
        android.widget.Toast.makeText(context, "نتیجه کپی شد",
            android.widget.Toast.LENGTH_SHORT).show()
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Text("⬅️", fontSize = 20.sp) }
            Text("🧮 ماشین حساب",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        Card(
            modifier = Modifier.fillMaxWidth().height(120.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.End
            ) {
                if (pendingOp != null && previousValue != null) {
                    Text("${formatNumber(previousValue!!)} $pendingOp",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                            .copy(alpha = 0.7f))
                }
                Text(
                    display,
                    style = if (display.length > 12) MaterialTheme.typography.headlineSmall
                    else MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    textAlign = TextAlign.End
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall,
                        color = RedMain)
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        val btnMod = Modifier.weight(1f).height(56.dp).padding(2.dp)

        Row(modifier = Modifier.fillMaxWidth()) {
            CalcBtn("C", btnMod, RedMain) { clearAll() }
            CalcBtn("⌫", btnMod, OrangeBright) { backspace() }
            CalcBtn("%", btnMod, OrangeBright) { inputPercent() }
            CalcBtn("÷", btnMod, BlueBright) { inputOp('÷') }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            CalcBtn("7", btnMod) { inputDigit('7') }
            CalcBtn("8", btnMod) { inputDigit('8') }
            CalcBtn("9", btnMod) { inputDigit('9') }
            CalcBtn("×", btnMod, BlueBright) { inputOp('×') }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            CalcBtn("4", btnMod) { inputDigit('4') }
            CalcBtn("5", btnMod) { inputDigit('5') }
            CalcBtn("6", btnMod) { inputDigit('6') }
            CalcBtn("-", btnMod, BlueBright) { inputOp('-') }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            CalcBtn("1", btnMod) { inputDigit('1') }
            CalcBtn("2", btnMod) { inputDigit('2') }
            CalcBtn("3", btnMod) { inputDigit('3') }
            CalcBtn("+", btnMod, BlueBright) { inputOp('+') }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            CalcBtn("0", btnMod) { inputDigit('0') }
            CalcBtn(".", btnMod) { inputDigit('.') }
            CalcBtn("=", btnMod, GreenBright) { inputEquals() }
            CalcBtn("📋", btnMod, CobaltBlue) { copyResult() }
        }
    }
}

@Composable
fun CalcBtn(
    text: String,
    modifier: Modifier,
    bgColor: Color? = null,
    onClick: () -> Unit
) {
    if (bgColor == null) {
        Button(
            onClick = onClick,
            modifier = modifier,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            contentPadding = PaddingValues(0.dp)
        ) { Text(text, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
    } else {
        Button(
            onClick = onClick,
            modifier = modifier,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = bgColor),
            contentPadding = PaddingValues(0.dp)
        ) { Text(text, fontSize = 20.sp, fontWeight = FontWeight.Bold,
            color = Color.White) }
    }
}
