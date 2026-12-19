package com.malitak.app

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
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

@Composable
fun InsuranceTool(
    insurances: List<Insurance>,
    calendarType: CalendarType,
    currency: Currency,
    onInsurancesChange: (List<Insurance>) -> Unit,
    onBack: () -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Insurance?>(null) }
    var toDelete by remember { mutableStateOf<Insurance?>(null) }
    var reminderTarget by remember { mutableStateOf<Insurance?>(null) }
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Text("⬅️", fontSize = 20.sp) }
                Text("🛡️ بیمه‌نامه‌ها",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold)
            }
        }
        item {
            Button(
                onClick = { showAdd = true; editing = null },
                modifier = Modifier.fillMaxWidth()
            ) { Text("➕ افزودن بیمه‌نامه") }
        }
        if (insurances.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)) {
                    Text("هنوز بیمه‌نامه‌ای ثبت نشده",
                        modifier = Modifier.padding(16.dp), color = Color.Gray)
                }
            }
        } else {
            items(insurances.reversed()) { ins ->
                Card(modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🛡️", fontSize = 24.sp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ins.title, fontWeight = FontWeight.Medium)
                            Text("${ins.type} • ${ins.company}",
                                style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                            Text(
                                "${DateConverter.formatShort(ins.startDate, calendarType)} → " +
                                        DateConverter.formatShort(ins.endDate, calendarType),
                                style = MaterialTheme.typography.bodySmall, color = Color.Gray
                            )
                            if (ins.reminderAt != null) {
                                val rd = java.time.Instant.ofEpochMilli(ins.reminderAt)
                                    .atZone(ZoneId.systemDefault()).toLocalDate()
                                Text("🔔 ${DateConverter.formatShort(rd, calendarType)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Row {
                            TextButton(
                                onClick = { reminderTarget = ins },
                                contentPadding = PaddingValues(4.dp)
                            ) { Text("🔔", fontSize = 14.sp) }
                            TextButton(
                                onClick = { editing = ins; showAdd = true },
                                contentPadding = PaddingValues(4.dp)
                            ) { Text("✏️", fontSize = 14.sp) }
                            TextButton(
                                onClick = { toDelete = ins },
                                contentPadding = PaddingValues(4.dp)
                            ) { Text("🗑️", fontSize = 14.sp) }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddInsuranceDialog(
            existing = editing,
            calendarType = calendarType,
            currency = currency,
            onDismiss = { showAdd = false; editing = null },
            onConfirm = { title, type, company, amount, start, end ->
                val newList = if (editing != null) {
                    insurances.map {
                        if (it.id == editing!!.id)
                            it.copy(title = title, type = type, company = company,
                                amount = amount, startDate = start, endDate = end)
                        else it
                    }
                } else {
                    insurances + Insurance(
                        id = System.currentTimeMillis(),
                        title = title, type = type, company = company,
                        amount = amount, startDate = start, endDate = end
                    )
                }
                onInsurancesChange(newList)
                showAdd = false; editing = null
            }
        )
    }

    if (toDelete != null) {
        CompositionLocalProvider(
            androidx.compose.ui.platform.LocalLayoutDirection provides
                    androidx.compose.ui.unit.LayoutDirection.Rtl
        ) {
            AlertDialog(
                onDismissRequest = { toDelete = null },
                title = { Text("حذف بیمه‌نامه") },
                text = { Text("آیا از حذف «${toDelete!!.title}» اطمینان دارید؟") },
                confirmButton = {
                    TextButton(onClick = {
                        onInsurancesChange(insurances - toDelete!!)
                        toDelete = null
                    }) { Text("بله") }
                },
                dismissButton = {
                    TextButton(onClick = { toDelete = null }) { Text("خیر") }
                }
            )
        }
    }

    if (reminderTarget != null) {
        ReminderDateDialog(
            calendarType = calendarType,
            initialDate = LocalDate.now().plusDays(1),
            onDismiss = { reminderTarget = null },
            onConfirm = { date ->
                val ins = reminderTarget!!
                val triggerMs = date.atTime(9, 0)
                    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                val delayMs = triggerMs - System.currentTimeMillis()
                if (delayMs > 0) {
                    val req = OneTimeWorkRequestBuilder<ReminderWorker>()
                        .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                        .setInputData(workDataOf(
                            "title" to "بیمه‌نامه: ${ins.title}",
                            "content" to "یادآور بیمه‌نامه ${ins.company}"
                        ))
                        .build()
                    WorkManager.getInstance(context).enqueue(req)
                    onInsurancesChange(
                        insurances.map {
                            if (it.id == ins.id) it.copy(reminderAt = triggerMs) else it
                        }
                    )
                }
                reminderTarget = null
            }
        )
    }
}

@Composable
fun AddInsuranceDialog(
    existing: Insurance?,
    calendarType: CalendarType,
    currency: Currency,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, Long, LocalDate, LocalDate) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var type by remember { mutableStateOf(existing?.type ?: "بیمه عمر") }
    var company by remember { mutableStateOf(existing?.company ?: "") }
    var amount by remember {
        mutableStateOf(existing?.let { displayAmount(it.amount, currency).toString() } ?: "")
    }
    var startDate by remember { mutableStateOf(existing?.startDate ?: LocalDate.now()) }
    var endDate by remember { mutableStateOf(existing?.endDate ?: LocalDate.now().plusYears(1)) }
    var pickStart by remember { mutableStateOf(false) }
    var pickEnd by remember { mutableStateOf(false) }

    val insuranceTypes = listOf(
        "بیمه عمر", "بیمه خودرو", "بیمه درمان",
        "بیمه آتش‌سوزی", "بیمه مسافرتی", "سایر"
    )

    CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides
                androidx.compose.ui.unit.LayoutDirection.Rtl
    ) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(if (existing != null) "ویرایش بیمه‌نامه" else "افزودن بیمه‌نامه") },
            text = {
                Column {
                    Text("نوع بیمه:", fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        insuranceTypes.take(3).forEach { t ->
                            FilterChip(
                                selected = type == t,
                                onClick = { type = t },
                                label = { Text(t, fontSize = 10.sp) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        insuranceTypes.drop(3).forEach { t ->
                            FilterChip(
                                selected = type == t,
                                onClick = { type = t },
                                label = { Text(t, fontSize = 10.sp) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))

                    OutlinedTextField(
                        value = title, onValueChange = { title = it },
                        label = { Text("عنوان") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))

                    OutlinedTextField(
                        value = company, onValueChange = { company = it },
                        label = { Text("شرکت بیمه") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))

                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it.filter { c -> c.isDigit() } },
                        label = { Text("مبلغ (${currencyLabel(currency)})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))

                    OutlinedTextField(
                        value = DateConverter.format(startDate, calendarType),
                        onValueChange = {}, readOnly = true,
                        label = { Text("تاریخ شروع") },
                        modifier = Modifier.fillMaxWidth(),
                        trailingIcon = {
                            IconButton(onClick = { pickStart = true }) { Text("📅", fontSize = 16.sp) }
                        }
                    )
                    Spacer(Modifier.height(6.dp))

                    OutlinedTextField(
                        value = DateConverter.format(endDate, calendarType),
                        onValueChange = {}, readOnly = true,
                        label = { Text("تاریخ پایان") },
                        modifier = Modifier.fillMaxWidth(),
                        trailingIcon = {
                            IconButton(onClick = { pickEnd = true }) { Text("📅", fontSize = 16.sp) }
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val displayAmt = amount.toLongOrNull() ?: 0
                        if (title.isNotBlank() && company.isNotBlank() && displayAmt > 0) {
                            val tomanAmt = toToman(displayAmt, currency)
                            if (tomanAmt > 0) {
                                onConfirm(title, type, company, tomanAmt, startDate, endDate)
                            }
                        }
                    }
                ) { Text("ذخیره") }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text("لغو") }
            }
        )
    }

    if (pickStart) {
        AlertDialog(
            onDismissRequest = { pickStart = false },
            title = { Text("تاریخ شروع") },
            text = { DateStepper(calendarType, startDate) { startDate = it } },
            confirmButton = {
                TextButton(onClick = { pickStart = false }) { Text("تایید") }
            }
        )
    }
    if (pickEnd) {
        AlertDialog(
            onDismissRequest = { pickEnd = false },
            title = { Text("تاریخ پایان") },
            text = { DateStepper(calendarType, endDate) { endDate = it } },
            confirmButton = {
                TextButton(onClick = { pickEnd = false }) { Text("تایید") }
            }
        )
    }
}
