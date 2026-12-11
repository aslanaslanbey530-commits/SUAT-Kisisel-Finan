package com.suat.finans

import android.Manifest
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class Entry(
    val id: Long, val title: String, val amount: Double, val income: Boolean,
    val date: String, val category: String = "Diğer", val account: String = "Nakit",
    val dueDate: String = "", val paid: Boolean = true,
    val installmentCount: Int = 1, val installmentMonthly: Double = 0.0
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FinanceApp() }
    }
}

private val navy = Color(0xFF101D36)
private val teal = Color(0xFF16B8A6)
private val red = Color(0xFFE66A78)
private val pale = Color(0xFFF2F5FA)
private val gold = Color(0xFFFFC66D)
private val ink = Color(0xFF18243A)
private val tr = Locale("tr", "TR")
private fun money(v: Double) = NumberFormat.getCurrencyInstance(tr).format(v)
private fun today(): String = SimpleDateFormat("dd.MM.yyyy", tr).format(Date())
private fun parseDate(s: String): Date? = try { SimpleDateFormat("dd.MM.yyyy", tr).apply { isLenient = false }.parse(s) } catch (_: Exception) { null }
private fun daysBetween(date: String): Int? = parseDate(date)?.let { ((it.time - System.currentTimeMillis()) / 86400000L).toInt() }

private data class FinanceCard(val id: Long, val bank: String, val name: String, val limit: Double, val bankAvailable: Double)

private object SecureStore {
    private const val ALIAS = "suat_finans_aes_v1"
    private fun key(): SecretKey {
        val ks = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }
    fun encrypt(value: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
    }
    fun decrypt(value: String): String {
        val bytes = Base64.decode(value, Base64.NO_WRAP)
        val iv = bytes.copyOfRange(0, 12)
        val payload = bytes.copyOfRange(12, bytes.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(payload), Charsets.UTF_8)
    }
}

private fun load(context: Context): List<Entry> {
    val prefs = context.getSharedPreferences("suat_finans", Context.MODE_PRIVATE)
    val encrypted = prefs.getString("entries_secure", null)
    val raw = try { if (encrypted != null) SecureStore.decrypt(encrypted) else prefs.getString("entries", "[]") ?: "[]" } catch (_: Exception) { prefs.getString("entries", "[]") ?: "[]" }
    return try {
        val a = JSONArray(raw)
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            Entry(o.optLong("id", System.currentTimeMillis() + i), o.optString("title", "İşlem"),
                o.optDouble("amount", 0.0), o.optBoolean("income", false), o.optString("date", today()),
                o.optString("category", "Diğer"), o.optString("account", "Ana Hesap"),
                o.optString("dueDate", ""), o.optBoolean("paid", !o.optBoolean("planned", false)),
                o.optInt("installmentCount", 1), o.optDouble("installmentMonthly", 0.0))
        }.sortedByDescending { it.id }
    } catch (_: Exception) { emptyList() }
}

private fun save(context: Context, entries: List<Entry>) {
    val a = JSONArray()
    entries.forEach { e -> a.put(JSONObject().put("id", e.id).put("title", e.title).put("amount", e.amount)
        .put("income", e.income).put("date", e.date).put("category", e.category).put("account", e.account)
        .put("dueDate", e.dueDate).put("paid", e.paid).put("planned", !e.paid)
        .put("installmentCount", e.installmentCount).put("installmentMonthly", e.installmentMonthly)) }
    val prefs = context.getSharedPreferences("suat_finans", Context.MODE_PRIVATE)
    try { prefs.edit().putString("entries_secure", SecureStore.encrypt(a.toString())).remove("entries").apply() }
    catch (_: Exception) { prefs.edit().putString("entries", a.toString()).apply() }
}

private fun loadCards(context: Context): List<FinanceCard> = try {
    val raw = context.getSharedPreferences("suat_finans", 0).getString("cards_secure", null) ?: return emptyList()
    val a = JSONArray(SecureStore.decrypt(raw))
    (0 until a.length()).map { val o = a.getJSONObject(it); FinanceCard(o.optLong("id"), o.optString("bank"), o.optString("name"), o.optDouble("limit"), o.optDouble("bankAvailable")) }
} catch (_: Exception) { emptyList() }

private fun saveCards(context: Context, cards: List<FinanceCard>) {
    val a = JSONArray(); cards.forEach { a.put(JSONObject().put("id", it.id).put("bank", it.bank).put("name", it.name).put("limit", it.limit).put("bankAvailable", it.bankAvailable)) }
    try { context.getSharedPreferences("suat_finans", 0).edit().putString("cards_secure", SecureStore.encrypt(a.toString())).apply() } catch (_: Exception) { }
}

private fun notifyFinance(context: Context, title: String, body: String, id: Int) {
    try {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(NotificationChannel("suat_finans_alerts", "SUAT Finans uyarıları", NotificationManager.IMPORTANCE_HIGH))
        val builder = if (Build.VERSION.SDK_INT >= 26) android.app.Notification.Builder(context, "suat_finans_alerts") else android.app.Notification.Builder(context)
        builder.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(body).setAutoCancel(true)
        manager.notify(id, builder.build())
    } catch (_: Exception) { }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FinanceApp() {
    val context = LocalContext.current
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) { if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
    var entries by remember { mutableStateOf(load(context)) }
    var cards by remember { mutableStateOf(loadCards(context)) }
    var page by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Entry?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf(context.getSharedPreferences("suat_finans", 0).getString("pin", "") ?: "") }
    var unlocked by remember { mutableStateOf(pin.isBlank()) }
    var pinInput by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    LaunchedEffect(entries) {
        val dueSoon = entries.filter { !it.paid && it.dueDate.isNotBlank() && (daysBetween(it.dueDate) ?: 999) in 0..1 }
        dueSoon.take(3).forEachIndexed { index, e -> notifyFinance(context, "SUAT Finans · Yaklaşan vade", "${e.account}: ${e.title} · ${money(e.amount)} · ${e.dueDate}", 4100 + index) }
    }

    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) try { context.contentResolver.openOutputStream(uri)?.use { it.write(csv(entries).toByteArray(Charsets.UTF_8)) }; message = "CSV raporu kaydedildi." } catch (_: Exception) { message = "Dosya kaydedilemedi." }
    }
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) try { context.contentResolver.openOutputStream(uri)?.use { it.write(backupJson(entries).toByteArray(Charsets.UTF_8)) }; message = "Yedek başarıyla oluşturuldu." } catch (_: Exception) { message = "Yedek oluşturulamadı." }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) try { val restored = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }; if (restored != null) { val list = parseBackup(restored); entries = list; save(context, list); message = "Yedek geri yüklendi." } } catch (_: Exception) { message = "Yedek dosyası okunamadı." }
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = navy, secondary = teal, background = pale, surface = Color.White)) {
        if (!unlocked) {
            PinScreen(pinInput, { pinInput = it }, { if (it == pin) unlocked = true else message = "PIN hatalı." }, message)
            return@MaterialTheme
        }
        Scaffold(
            topBar = { TopAppBar(title = { Column { Text("SUAT FİNANS", fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp, color = navy); Text("Finansal kontrol merkeziniz", fontSize = 11.sp, color = Color(0xFF7C8799)) } }) },
            bottomBar = { NavigationBar {
                NavigationBarItem(selected = page == 0, onClick = { page = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Özet") })
                NavigationBarItem(selected = page == 1, onClick = { page = 1 }, icon = { Icon(Icons.Default.ReceiptLong, null) }, label = { Text("İşlemler") })
                NavigationBarItem(selected = page == 2, onClick = { page = 2 }, icon = { Icon(Icons.Default.BarChart, null) }, label = { Text("Raporlar") })
                NavigationBarItem(selected = page == 3, onClick = { page = 3 }, icon = { Icon(Icons.Default.CreditCard, null) }, label = { Text("Kartlar") })
                NavigationBarItem(selected = page == 4, onClick = { page = 4 }, icon = { Icon(Icons.Default.Settings, null) }, label = { Text("Ayarlar") })
            } },
            floatingActionButton = { if (page <= 1) FloatingActionButton(onClick = { editing = null; showForm = true }) { Icon(Icons.Default.Add, "İşlem ekle") } }
        ) { padding ->
            when (page) {
                0 -> Dashboard(entries, Modifier.padding(padding), onEdit = { editing = it; showForm = true })
                1 -> Transactions(entries, Modifier.padding(padding), onEdit = { editing = it; showForm = true }, onDelete = { e -> entries = entries.filterNot { it.id == e.id }; save(context, entries) })
                2 -> Reports(entries, Modifier.padding(padding))
                3 -> CardsPage(cards, entries, onSave = { cards = it; saveCards(context, it) }, modifier = Modifier.padding(padding))
                else -> SettingsPage(pin.isNotBlank(), onSetPin = { newPin ->
                    pin = newPin; context.getSharedPreferences("suat_finans", 0).edit().putString("pin", newPin).apply(); message = if (newPin.isBlank()) "PIN kilidi kapatıldı." else "PIN kaydedildi."
                }, onExport = { exportCsv.launch("suat-finans-rapor.csv") }, onBackup = { backup.launch("suat-finans-yedek.json") }, onRestore = { restore.launch(arrayOf("application/json", "text/json", "*/*")) }, modifier = Modifier.padding(padding))
            }
        }
        if (showForm) EntryDialog(editing, categories = (listOf("Maaş", "Kira", "Kredi", "Fatura", "Market", "Ulaşım", "Sağlık", "Eğitim", "Diğer") + entries.map { it.category }).distinct(), accounts = (listOf("Nakit", "Banka", "Kredi Kartı") + entries.map { it.account }).distinct(), onDismiss = { showForm = false }, onSave = { entry ->
            entries = if (editing == null) listOf(entry) + entries else entries.map { if (it.id == entry.id) entry else it }
            save(context, entries); showForm = false
        })
        if (message.isNotBlank()) AlertDialog(onDismissRequest = { message = "" }, confirmButton = { TextButton(onClick = { message = "" }) { Text("Tamam") } }, text = { Text(message) })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CardsPage(cards: List<FinanceCard>, entries: List<Entry>, onSave: (List<FinanceCard>) -> Unit, modifier: Modifier = Modifier) {
    var bank by remember { mutableStateOf("") }; var name by remember { mutableStateOf("") }
    var limit by remember { mutableStateOf("") }; var bankFree by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    LazyColumn(modifier.fillMaxSize().background(pale).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { Text("Kredi kartı yönetimi", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = navy); Text("Kart limitleri, harcamalar ve banka limiti mutabakatı", color = Color.Gray, fontSize = 12.sp) }
        items(cards, key = { it.id }) { card ->
            val spent = entries.filter { !it.income && it.account.contains(card.name, true) }.sumOf { it.amount }
            val available = (card.limit - spent).coerceAtLeast(0.0)
            val diff = available - card.bankAvailable
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(card.bank, fontWeight = FontWeight.Bold, color = navy); Text(card.name, color = teal, fontWeight = FontWeight.SemiBold) }
                    Text("Toplam limit: ${money(card.limit)}", color = ink)
                    Text("Uygulama kullanılabilir: ${money(available)}", fontWeight = FontWeight.Bold, color = teal)
                    Text("Banka kullanılabilir: ${money(card.bankAvailable)}", color = ink)
                    Text("Limit farkı: ${money(diff)}", color = if (kotlin.math.abs(diff) > 0.01) red else teal, fontWeight = FontWeight.Bold)
                    Text("Kayıtlı harcama: ${money(spent)} · Bu değer, kart adıyla eşleşen gider kayıtlarından hesaplanır.", color = Color.Gray, fontSize = 10.sp)
                    TextButton(onClick = { onSave(cards.filterNot { it.id == card.id }) }) { Text("Kartı sil", color = red) }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Yeni kart tanımla", fontWeight = FontWeight.Bold, color = navy)
                    OutlinedTextField(bank, { bank = it }, label = { Text("Banka") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(name, { name = it }, label = { Text("Kart adı (işlemde hesap alanıyla aynı olmalı)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(limit, { limit = it }, label = { Text("Toplam kart limiti (TL)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(bankFree, { bankFree = it }, label = { Text("Bankanın gösterdiği kullanılabilir limit") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (error.isNotBlank()) Text(error, color = red, fontSize = 12.sp)
                    Button(onClick = {
                        fun num(v: String) = v.trim().replace(".", "").replace(',', '.').toDoubleOrNull()
                        val l = num(limit); val b = num(bankFree)
                        if (bank.isBlank() || name.isBlank() || l == null || b == null || l <= 0 || b < 0) error = "Banka, kart adı ve geçerli limitleri girin."
                        else { onSave(cards + FinanceCard(System.currentTimeMillis(), bank.trim(), name.trim(), l, b)); bank = ""; name = ""; limit = ""; bankFree = ""; error = "" }
                    }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("Kartı kaydet") }
                }
            }
        }
        item { Text("Not: Banka limit bilgisi otomatik çekilmez; bankanın gösterdiği tutarı buraya girerek uygulama hesabıyla farkını karşılaştırırsınız.", color = Color.Gray, fontSize = 11.sp) }
    }
}

@Composable
private fun PinScreen(value: String, onValue: (String) -> Unit, onUnlock: (String) -> Unit, error: String) {
    Column(Modifier.fillMaxSize().background(pale).padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Default.Lock, null, tint = navy, modifier = Modifier.size(48.dp))
        Text("SUAT FİNANS", fontSize = 25.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(value, onValue, label = { Text("PIN kodu") }, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), singleLine = true)
        Button(onClick = { onUnlock(value) }, modifier = Modifier.padding(top = 12.dp)) { Text("Kilidi aç") }
        if (error.isNotBlank()) Text(error, color = red)
    }
}

@Composable
private fun Dashboard(entries: List<Entry>, modifier: Modifier = Modifier, onEdit: (Entry) -> Unit) {
    val income = entries.filter { it.income && it.paid }.sumOf { it.amount }
    val expense = entries.filter { !it.income && it.paid }.sumOf { it.amount }
    val balance = income - expense
    val planned = entries.filter { !it.paid && it.dueDate.isNotBlank() }
    val maxFlow = maxOf(income, expense, 1.0)
    val monthRows = entries.filter { it.paid && it.date.takeLast(7) == today().takeLast(7) }
    val monthIncome = monthRows.filter { it.income }.sumOf { it.amount }
    val monthExpense = monthRows.filterNot { it.income }.sumOf { it.amount }
    LazyColumn(modifier.fillMaxSize().background(pale), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = navy), elevation = CardDefaults.cardElevation(8.dp)) {
                Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF172B4D), Color(0xFF174F68), Color(0xFF087F83)))).padding(22.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("TOPLAM NET BAKİYE", color = Color.White.copy(.76f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                            Surface(color = Color.White.copy(.14f), shape = RoundedCornerShape(50)) { Text("●  CANLI ÖZET", Modifier.padding(horizontal = 10.dp, vertical = 6.dp), color = Color(0xFFB9FFF0), fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                        }
                        Text(money(balance), color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                        Text("Gerçekleşen gelir ve giderlerin net toplamı", color = Color.White.copy(.72f), fontSize = 11.sp)
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            Surface(color = Color.White.copy(.12f), shape = RoundedCornerShape(14.dp)) { Column(Modifier.weight(1f).padding(11.dp)) { Text("GELİR", color = Color.White.copy(.7f), fontSize = 10.sp); Text(money(income), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp) } }
                            Surface(color = Color.White.copy(.12f), shape = RoundedCornerShape(14.dp)) { Column(Modifier.weight(1f).padding(11.dp)) { Text("GİDER", color = Color.White.copy(.7f), fontSize = 10.sp); Text(money(expense), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp) } }
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PremiumMetric("BU AY GELİR", monthIncome, teal, "↗", Modifier.weight(1f))
                PremiumMetric("BU AY GİDER", monthExpense, red, "↘", Modifier.weight(1f))
            }
        }
        item {
            Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column { Text("Gelir / gider dengesi", color = ink, fontWeight = FontWeight.Bold, fontSize = 16.sp); Text("Toplam gerçekleşen tutarlar", color = Color(0xFF8993A4), fontSize = 11.sp) }
                        Surface(color = Color(0xFFEAF7F5), shape = RoundedCornerShape(10.dp)) { Text("ANALİZ", Modifier.padding(horizontal = 10.dp, vertical = 6.dp), color = teal, fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Gelir", color = Color(0xFF8791A1), fontSize = 11.sp); Text(money(income), color = ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Box(Modifier.fillMaxWidth().height(9.dp).background(Color(0xFFE9EEF4), RoundedCornerShape(20.dp))) { Box(Modifier.fillMaxWidth((income / maxFlow).toFloat().coerceIn(0f,1f)).fillMaxHeight().background(Brush.horizontalGradient(listOf(Color(0xFF23C6A5), Color(0xFF0A8F91))), RoundedCornerShape(20.dp))) }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Gider", color = Color(0xFF8791A1), fontSize = 11.sp); Text(money(expense), color = ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Box(Modifier.fillMaxWidth().height(9.dp).background(Color(0xFFE9EEF4), RoundedCornerShape(20.dp))) { Box(Modifier.fillMaxWidth((expense / maxFlow).toFloat().coerceIn(0f,1f)).fillMaxHeight().background(Brush.horizontalGradient(listOf(Color(0xFFFF9B83), red)), RoundedCornerShape(20.dp))) }
                        }
                    }
                }
            }
        }
        item {
            Text("NAKİT AKIŞI ÖNGÖRÜSÜ", color = Color(0xFF788497), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(7, 15, 30, 60, 90).forEach { horizon ->
                    val movement = planned.filter { (daysBetween(it.dueDate) ?: Int.MAX_VALUE) in 0..horizon }.sumOf { if (it.income) it.amount else -it.amount }
                    val projected = balance + movement
                    Card(Modifier.weight(1f), shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 11.dp, horizontal = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${horizon}G", color = Color(0xFF8791A1), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(if (projected < 0) "−" else "+", color = if (projected < 0) red else teal, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text(compactMoney(projected), color = ink, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column { Text("Vadesi yaklaşanlar", color = ink, fontSize = 17.sp, fontWeight = FontWeight.Bold); Text("Bekleyen tahsilat ve ödemeler", color = Color(0xFF8791A1), fontSize = 11.sp) }
                Surface(color = Color(0xFFFFF4E4), shape = RoundedCornerShape(10.dp)) { Text("${planned.size} KAYIT", Modifier.padding(horizontal = 9.dp, vertical = 6.dp), color = Color(0xFFB87925), fontSize = 9.sp, fontWeight = FontWeight.Bold) }
            }
        }
        val upcoming = planned.filter { (daysBetween(it.dueDate) ?: Int.MAX_VALUE) >= 0 }.sortedBy { parseDate(it.dueDate) }
        if (upcoming.isEmpty()) item { Text("Bekleyen vadeli işlem yok.", color = Color.Gray, fontSize = 12.sp) }
        items(upcoming.take(5), key = { "due-${it.id}" }) { EntryCard(it, onEdit = { onEdit(it) }, onDelete = null) }
        item { Text("SON İŞLEMLER", color = Color(0xFF788497), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp) }
        items(entries.take(5), key = { "recent-${it.id}" }) { EntryCard(it, onEdit = { onEdit(it) }, onDelete = null) }
    }
}

@Composable
private fun PremiumMetric(label: String, value: Double, color: Color, symbol: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(2.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(symbol, color = color, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(label, color = Color(0xFF8791A1), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = .4.sp)
            }
            Text(money(value), color = ink, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        }
    }
}

private fun compactMoney(value: Double): String = when {
    kotlin.math.abs(value) >= 1_000_000 -> String.format(tr, "%.1fM", value / 1_000_000)
    kotlin.math.abs(value) >= 10_000 -> String.format(tr, "%.0fB", value / 1_000)
    else -> String.format(tr, "%.0f", value)
}

@Composable
private fun Transactions(entries: List<Entry>, modifier: Modifier = Modifier, onEdit: (Entry) -> Unit, onDelete: (Entry) -> Unit) {
    var filter by remember { mutableIntStateOf(0) }
    val shown = when (filter) { 1 -> entries.filter { it.income }; 2 -> entries.filterNot { it.income }; else -> entries }
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
            listOf("Tümü", "Gelir", "Gider").forEachIndexed { i, label -> FilterChip(selected = filter == i, onClick = { filter = i }, label = { Text(label) }) }
        }
        if (shown.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Kayıt bulunamadı.", color = Color.Gray) }
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 90.dp)) { items(shown, key = { it.id }) { e -> EntryCard(e, { onEdit(e) }, { onDelete(e) }) } }
    }
}

@Composable
private fun EntryCard(e: Entry, onEdit: () -> Unit, onDelete: (() -> Unit)?) {
    Card { Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(e.title, fontWeight = FontWeight.SemiBold)
            Text("${e.date}  •  ${e.category}  •  ${e.account}", color = Color.Gray, fontSize = 11.sp)
            if (e.installmentCount > 1) Text("${e.installmentCount} taksit · aylık ${money(e.installmentMonthly)}", color = teal, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            if (e.dueDate.isNotBlank()) Text("Vade: ${e.dueDate} · ${if (e.paid) "Tamamlandı" else "Bekliyor"}", color = if (e.paid) teal else red, fontSize = 11.sp)
        }
        Text((if (e.income) "+" else "−") + money(e.amount), color = if (e.income) teal else red, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, "Düzenle") }
        if (onDelete != null) IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "Sil", tint = red) }
    } }
}

@Composable
private fun Metric(label: String, value: Double, color: Color, modifier: Modifier = Modifier) {
    Card(modifier = modifier) { Column(Modifier.fillMaxWidth().padding(14.dp)) { Text(label, fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.SemiBold); Spacer(Modifier.height(6.dp)); Text(money(value), fontSize = 16.sp, color = color, fontWeight = FontWeight.Bold) } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntryDialog(existing: Entry?, categories: List<String>, accounts: List<String>, onDismiss: () -> Unit, onSave: (Entry) -> Unit) {
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var amount by remember(existing) { mutableStateOf(existing?.amount?.toString()?.replace('.', ',') ?: "") }
    var income by remember(existing) { mutableStateOf(existing?.income ?: true) }
    var date by remember(existing) { mutableStateOf(existing?.date ?: today()) }
    var category by remember(existing) { mutableStateOf(existing?.category ?: "Diğer") }
    var account by remember(existing) { mutableStateOf(existing?.account ?: "Nakit") }
    var dueDate by remember(existing) { mutableStateOf(existing?.dueDate ?: "") }
    var paid by remember(existing) { mutableStateOf(existing?.paid ?: true) }
    var installment by remember(existing) { mutableStateOf((existing?.installmentCount ?: 1) > 1) }
    var installmentCount by remember(existing) { mutableIntStateOf(existing?.installmentCount ?: 2) }
    var error by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (existing == null) "Yeni işlem" else "İşlemi düzenle") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { FilterChip(selected = income, onClick = { income = true }, label = { Text("Gelir") }); FilterChip(selected = !income, onClick = { income = false }, label = { Text("Gider") }) }
            OutlinedTextField(title, { title = it }, label = { Text("Açıklama") }, singleLine = true)
            OutlinedTextField(amount, { amount = it }, label = { Text("Tutar (₺)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
            OutlinedTextField(date, { date = it }, label = { Text("İşlem tarihi (gg.aa.yyyy)") }, singleLine = true)
            OutlinedTextField(category, { category = it }, label = { Text("Kategori") }, singleLine = true)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                categories.forEach { item -> FilterChip(selected = category == item, onClick = { category = item }, label = { Text(item) }) }
            }
            OutlinedTextField(account, { account = it }, label = { Text("Ödeme kanalı / banka / kart adı") }, singleLine = true)
            val amountValue = amount.trim().replace(".", "").replace(',', '.').toDoubleOrNull() ?: 0.0
            if (!income && account.contains("kart", ignoreCase = true)) {
                Text("Kredi kartı harcaması", color = navy, fontWeight = FontWeight.Bold)
                if (amountValue < 1000.0) {
                    installment = false
                    Text("1.000 TL altı harcamalarda taksit yapılamaz. Tek çekim uygulanır.", color = red, fontSize = 12.sp)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Tek çekim")
                        Switch(checked = installment, onCheckedChange = { installment = it })
                        Text("Taksitli")
                    }
                    if (installment) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Taksit sayısı")
                            listOf(2, 3, 4, 5, 6, 9, 12).forEach { n ->
                                FilterChip(selected = installmentCount == n, onClick = { installmentCount = n }, label = { Text("$n") })
                            }
                        }
                        Text("Aylık taksit: ${money(amountValue / installmentCount)}", color = teal, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                accounts.forEach { item -> FilterChip(selected = account == item, onClick = { account = item }, label = { Text(item) }) }
            }
            OutlinedTextField(dueDate, { dueDate = it }, label = { Text("Vade tarihi (isteğe bağlı)") }, singleLine = true)
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = paid, onCheckedChange = { paid = it }); Text("Ödendi / tahsil edildi") }
            if (error.isNotBlank()) Text(error, color = red, fontSize = 12.sp)
        } }, confirmButton = { TextButton(onClick = {
            val normalized = amount.trim().replace(".", "").replace(',', '.')
            val parsed = normalized.toDoubleOrNull()
            if (title.isBlank() || parsed == null || parsed <= 0) error = "Açıklama ve geçerli bir tutar girin."
            else if (parseDate(date) == null || (dueDate.isNotBlank() && parseDate(dueDate) == null)) error = "Tarihleri gg.aa.yyyy biçiminde girin."
            else if (!income && account.contains("kart", ignoreCase = true) && parsed < 1000.0 && installment) error = "1.000 TL altı harcamalar taksitlendirilemez."
            else onSave(Entry(existing?.id ?: System.currentTimeMillis(), title.trim(), parsed, income, date.trim(), category.ifBlank { "Diğer" }.trim(), account.ifBlank { "Nakit" }.trim(), dueDate.trim(), paid, if (!income && account.contains("kart", true) && installment && parsed >= 1000.0) installmentCount else 1, if (!income && account.contains("kart", true) && installment && parsed >= 1000.0) parsed / installmentCount else 0.0))
        }) { Text("Kaydet") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } })
}

@Composable
private fun Reports(entries: List<Entry>, modifier: Modifier = Modifier) {
    val months = entries.groupBy { it.date.takeLast(7) }.toSortedMap(compareByDescending { it })
    LazyColumn(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Finansal raporlar", fontWeight = FontWeight.Bold, fontSize = 20.sp) }
        item { Text("Ödenmiş / tahsil edilmiş işlemler üzerinden hesaplanır.", color = Color.Gray, fontSize = 12.sp) }
        items(months.keys.toList()) { month ->
            val rows = months[month].orEmpty().filter { it.paid }
            val inc = rows.filter { it.income }.sumOf { it.amount }; val exp = rows.filterNot { it.income }.sumOf { it.amount }
            Card { Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(month, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Gelir", color = teal); Text(money(inc), color = teal, fontWeight = FontWeight.SemiBold) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Gider", color = red); Text(money(exp), color = red, fontWeight = FontWeight.SemiBold) }
                Divider()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Net", fontWeight = FontWeight.Bold); Text(money(inc-exp), color = if (inc-exp < 0) red else teal, fontWeight = FontWeight.Bold) }
            } }
        }
        if (months.isEmpty()) item { Text("Rapor oluşturmak için işlem ekleyin.", color = Color.Gray) }
        item { Text("Kategori dağılımı · Gider", fontWeight = FontWeight.Bold, fontSize = 18.sp) }
        val cats = entries.filter { !it.income && it.paid }.groupBy { it.category }.mapValues { it.value.sumOf { e -> e.amount } }.toList().sortedByDescending { it.second }
        items(cats) { (name, total) -> Card { Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) { Text(name); Text(money(total), fontWeight = FontWeight.SemiBold) } } }
    }
}

@Composable
private fun SettingsPage(pinEnabled: Boolean, onSetPin: (String) -> Unit, onExport: () -> Unit, onBackup: () -> Unit, onRestore: () -> Unit, modifier: Modifier = Modifier) {
    var newPin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    LazyColumn(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Ayarlar ve veri güvenliği", fontWeight = FontWeight.Bold, fontSize = 20.sp) }
        item { Card { Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("PIN kilidi", fontWeight = FontWeight.Bold)
            Text(if (pinEnabled) "PIN koruması açık." else "PIN koruması kapalı.", color = Color.Gray)
            OutlinedTextField(newPin, { newPin = it.filter(Char::isDigit).take(8) }, label = { Text("Yeni PIN (4-8 rakam)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), singleLine = true)
            OutlinedTextField(confirm, { confirm = it.filter(Char::isDigit).take(8) }, label = { Text("PIN tekrar") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), singleLine = true)
            if (error.isNotBlank()) Text(error, color = red)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { if (newPin.length in 4..8 && newPin == confirm) { onSetPin(newPin); newPin = ""; confirm = ""; error = "" } else error = "PIN 4-8 rakam olmalı ve eşleşmeli." }) { Text("PIN kaydet") }
                OutlinedButton(onClick = { onSetPin(""); newPin = ""; confirm = "" }) { Text("PIN kaldır") }
            }
        } } }
        item { Card { Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Dışa aktarma ve yedekleme", fontWeight = FontWeight.Bold)
            Button(onClick = onExport, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.FileDownload, null); Spacer(Modifier.width(8.dp)); Text("Excel uyumlu CSV dışa aktar") }
            OutlinedButton(onClick = onBackup, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.FileDownload, null); Spacer(Modifier.width(8.dp)); Text("Tam JSON yedeği oluştur") }
            OutlinedButton(onClick = onRestore, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.FileUpload, null); Spacer(Modifier.width(8.dp)); Text("JSON yedeğini geri yükle") }
            Text("Not: Geri yükleme mevcut işlem listesinin yerine yedek içeriğini koyar.", color = Color.Gray, fontSize = 11.sp)
        } } }
        item { Text("Veriler bu cihazda yerel olarak saklanır. Uygulamayı kaldırmadan önce düzenli yedek alın.", color = Color.Gray, fontSize = 12.sp) }
    }
}

private fun csv(entries: List<Entry>): String {
    fun q(s: String) = "\"${s.replace("\"", "\"\"")}\""
    val out = StringBuilder("\uFEFFTarih;Açıklama;Tür;Kategori;Hesap;Tutar;Vade;Durum\r\n")
    entries.forEach { e -> out.append(listOf(q(e.date), q(e.title), q(if (e.income) "Gelir" else "Gider"), q(e.category), q(e.account), e.amount.toString().replace('.', ','), q(e.dueDate), q(if (e.paid) "Tamamlandı" else "Bekliyor")).joinToString(";")).append("\r\n") }
    return out.toString()
}

private fun backupJson(entries: List<Entry>) = JSONObject().put("app", "SUAT FINANS").put("version", 3).put("entries", JSONArray().also { a -> entries.forEach { e -> a.put(JSONObject().put("id", e.id).put("title", e.title).put("amount", e.amount).put("income", e.income).put("date", e.date).put("category", e.category).put("account", e.account).put("dueDate", e.dueDate).put("paid", e.paid).put("planned", !e.paid)
        .put("installmentCount", e.installmentCount).put("installmentMonthly", e.installmentMonthly)) } }).toString()

private fun parseBackup(raw: String): List<Entry> {
    val root = JSONObject(raw)
    val a = root.optJSONArray("entries") ?: JSONArray()
    return (0 until a.length()).map { i -> val o = a.getJSONObject(i); Entry(o.optLong("id", System.currentTimeMillis()+i), o.optString("title", "İşlem"), o.optDouble("amount", 0.0), o.optBoolean("income", false), o.optString("date", today()), o.optString("category", "Diğer"), o.optString("account", "Ana Hesap"), o.optString("dueDate", ""), o.optBoolean("paid", !o.optBoolean("planned", false)),
                o.optInt("installmentCount", 1), o.optDouble("installmentMonthly", 0.0)) }.sortedByDescending { it.id }
}
