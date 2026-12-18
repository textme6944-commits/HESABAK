package com.example.hesabak

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.time.LocalDate

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewScreen(url: String, title: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val webView = remember {
        WebView(context).apply {
            webViewClient = WebViewClient()
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.userAgentString =
                "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36"
            loadUrl(url)
        }
    }

    DisposableEffect(Unit) {
        onDispose { webView.destroy() }
    }

    BackHandler {
        if (webView.canGoBack()) webView.goBack() else onBack()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Text("⬅️", fontSize = 20.sp) }
            Text(title, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
        }
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { webView }
        )
    }
}

@Composable
fun MarketTool(onBack: () -> Unit) {
    var active by remember { mutableStateOf<String?>(null) }
    when (active) {
        null -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) { Text("⬅️", fontSize = 20.sp) }
                        Text("📊 آمار دلار و طلا",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold)
                    }
                }
                item {
                    MarketCard(
                        icon = "💵",
                        title = "دلار و ارزها",
                        subtitle = "مشاهده نرخ لحظه‌ای از arzdigital.com"
                    ) { active = "dollar" }
                }
                item {
                    MarketCard(
                        icon = "🥇",
                        title = "طلا و سکه",
                        subtitle = "مشاهده نرخ لحظه‌ای از arzdigital.com"
                    ) { active = "gold" }
                }
            }
        }
        "dollar" -> WebViewScreen(
            url = "https://arzdigital.com/currencies/",
            title = "💵 دلار و ارزها",
            onBack = { active = null }
        )
        "gold" -> WebViewScreen(
            url = "https://arzdigital.com/gold/",
            title = "🥇 طلا و سکه",
            onBack = { active = null }
        )
    }
}

@Composable
fun MarketCard(
    icon: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(icon, fontSize = 32.sp)
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray)
            }
            Text("◀️", fontSize = 18.sp)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CalendarTool(onBack: () -> Unit) {
    val context = LocalContext.current
    val today = LocalDate.now()
    val (jy, jm, jd) = DateConverter.gregorianToJalali(
        today.year, today.monthValue, today.dayOfMonth
    )
    val shamsiDate = "$jd ${DateConverter.getMonthName(jm, CalendarType.JALALI)} $jy"

    val webView = remember {
        WebView(context).apply {
            webViewClient = WebViewClient()
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.userAgentString =
                "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36"
            loadUrl("https://www.time.ir/")
        }
    }

    DisposableEffect(Unit) {
        onDispose { webView.destroy() }
    }

    BackHandler {
        if (webView.canGoBack()) webView.goBack() else onBack()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Text("⬅️", fontSize = 20.sp) }
            Text("📅 تقویم شمسی",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
        }
        AndroidView(
            modifier = Modifier.fillMaxWidth().weight(1f),
            factory = { webView }
        )
        Card(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("امروز: $shamsiDate",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.height(4.dp))
                Text("مناسبت‌های امروز را در صفحه بالا ببینید",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                        .copy(alpha = 0.8f))
            }
        }
    }
}
