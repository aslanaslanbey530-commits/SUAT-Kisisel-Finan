package com.suat.finans

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
    val dueDate: String = "", val paid: Boolean = true
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FinanceApp() }
    }
}

private val navy = Color(0xFF123B5D)
private val teal = Color(0xFF168A75)
private val red = Color(0xFFC65353)
private val pale = Color(0xFFF4F1F5)
private val tr = Locale("tr", "TR")
private fun money(v: Double) = NumberFormat.getCurrencyInstance(tr).format(v)
private fun today(): String = SimpleDateFormat("dd.MM.yyyy", tr).format(Date())
private fun parseDate(s: String): Date? = try { SimpleDateFormat("dd.MM.yyyy", tr).apply { isLenient = false }.parse(s) } catch (_: Exception) { null }
private fun daysBetween(date: String): Int? = parseDate(date)?.let { ((it.time - System.currentTimeMillis()) / 86400000L).toInt() }

private fun load(context: Context): List<Entry> {
    val raw = context.getSharedPreferences("suat_finans", Context.MODE_PRIVATE).getString("entries", "[]") ?: "[]"
    return try {
        val a = JSONArray(raw)
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            Entry(o.optLong("id", System.currentTimeMillis() + i), o.optString("title", "İşlem"),
                o.optDouble("amount", 0.0), o.optBoolean("income", false), o.optString("date", today()),
                o.optString("category", "Diğer"), o.optString("account", "Ana Hesap"),
                o.optString("dueDate", ""), o.optBoolean("paid", !o.optBoolean("planned", false)))
        }.sortedByDescending { it.id }
    } catch (_: Exception) { emptyList() }
}

private fun save(context: Context, entries: List<Entry>) {
    val a = JSONArray()
    entries.forEach { e -> a.put(JSONObject().put("id", e.id).put("title", e.title).put("amount", e.amount)
        .put("income", e.income).put("date", e.date).put("category", e.category).put("account", e.account)
        .put("dueDate", e.dueDate).put("paid", e.paid).put("planned", !e.paid)) }
    context.getSharedPreferences("suat_finans", Context.MODE_PRIVATE).edit().putString("entries", a.toString()).apply()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FinanceApp() {
    val context = LocalContext.current
    var entries by remember { mutableStateOf(load(context)) }
    var page by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Entry?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf(context.getSharedPreferences("suat_finans", 0).getString("pin", "") ?: "") }
    var unlocked by remember { mutableStateOf(pin.isBlank()) }
    var pinInput by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) try { context.contentResolver.openOutputStream(uri)?.use { it.write(csv(entries).toByteArray(Charsets.UTF_8)) }; message = "CSV raporu kaydedildi." } catch (_: Exception) { message = "Dosya kaydedilemedi." }
    }
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) try { context.contentResolver.openOutputStream(uri)?.use { it.write(backupJson(entries).toByteArray(Charsets.UTF_8)) }; message = "Yedek başarıyla oluşturuldu." } catch (_: Exception) { message = "Yedek oluşturulamadı." }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) try { val restored = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }; if (restored != null) { val list = parseBackup(restored); entries = list; save(context, list); message = "Yedek geri yüklendi." } } catch (_: Exception) { message = "Yedek dosyası okunamadı." }
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = navy, secondary = teal, background = pale)) {
        if (!unlocked) {
            PinScreen(pinInput, { pinInput = it }, { if (it == pin) unlocked = true else message = "PIN hatalı." }, message)
            return@MaterialTheme
        }
        Scaffold(
            topBar = { TopAppBar(title = { Column { Text("SUAT FİNANS", fontWeight = FontWeight.Bold); Text("Kişisel finans yönetimi", fontSize = 12.sp, color = Color.Gray) } }) },
            bottomBar = { NavigationBar {
                NavigationBarItem(selected = page == 0, onClick = { page = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Özet") })
                NavigationBarItem(selected = page == 1, onClick = { page = 1 }, icon = { Icon(Icons.Default.ReceiptLong, null) }, label = { Text("İşlemler") })
                NavigationBarItem(selected = page == 2, onClick = { page = 2 }, icon = { Icon(Icons.Default.BarChart, null) }, label = { Text("Raporlar") })
                NavigationBarItem(selected = page == 3, onClick = { page = 3 }, icon = { Icon(Icons.Default.Settings, null) }, label = { Text("Ayarlar") })
            } },
            floatingActionButton = { if (page <= 1) FloatingActionButton(onClick = { editing = null; showForm = true }) { Icon(Icons.Default.Add, "İşlem ekle") } }
        ) { padding ->
            when (page) {
                0 -> Dashboard(entries, Modifier.padding(padding), onEdit = { editing = it; showForm = true })
                1 -> Transactions(entries, Modifier.padding(padding), onEdit = { editing = it; showForm = true }, onDelete = { e -> entries = entries.filterNot { it.id == e.id }; save(context, entries) })
                2 -> Reports(entries, Modifier.padding(padding))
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
    val planned = entries.filter { !it.paid && it.dueDate.isNotBlank() }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Card(colors = CardDefaults.cardColors(containerColor = navy), shape = RoundedCornerShape(20.dp)) { Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Text("TOPLAM NET BAKİYE", color = Color.White.copy(alpha = .75f), fontSize = 12.sp)
            Text(money(income - expense), color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
            Text("Ödenmiş / tahsil edilmiş işlemler", color = Color.White.copy(alpha = .75f), fontSize = 12.sp)
        } } }
        item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Metric("TOPLAM GELİR", income, teal, Modifier.weight(1f)); Metric("TOPLAM GİDER", expense, red, Modifier.weight(1f)) } }
        item { Text("Nakit akışı tahmini", fontWeight = FontWeight.Bold, fontSize = 18.sp) }
        items(listOf(7, 15, 30, 60, 90)) { horizon ->
            val movement = planned.filter { (daysBetween(it.dueDate) ?: Int.MAX_VALUE) in 0..horizon }.sumOf { if (it.income) it.amount else -it.amount }
            Card { Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column { Text("$horizon günlük tahmin", fontWeight = FontWeight.SemiBold); Text("Bekleyen ${planned.count { (daysBetween(it.dueDate) ?: Int.MAX_VALUE) in 0..horizon }} işlem", color = Color.Gray, fontSize = 12.sp) }
                Text(money(income - expense + movement), color = if (income - expense + movement < 0) red else teal, fontWeight = FontWeight.Bold)
            } }
        }
        item { Text("Vadesi yaklaşan işlemler", fontWeight = FontWeight.Bold, fontSize = 18.sp) }
        val upcoming = planned.filter { (daysBetween(it.dueDate) ?: Int.MAX_VALUE) >= 0 }.sortedBy { parseDate(it.dueDate) }
        if (upcoming.isEmpty()) item { Text("Bekleyen vadeli işlem yok.", color = Color.Gray) }
        items(upcoming.take(8), key = { it.id }) { EntryCard(it, onEdit = { onEdit(it) }, onDelete = null) }
        item { Text("Son işlemler", fontWeight = FontWeight.Bold, fontSize = 18.sp) }
        items(entries.take(6), key = { "recent-${it.id}" }) { EntryCard(it, onEdit = { onEdit(it) }, onDelete = null) }
    }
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
            OutlinedTextField(account, { account = it }, label = { Text("Hesap (Nakit / Banka / Kart)") }, singleLine = true)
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
            else onSave(Entry(existing?.id ?: System.currentTimeMillis(), title.trim(), parsed, income, date.trim(), category.ifBlank { "Diğer" }.trim(), account.ifBlank { "Nakit" }.trim(), dueDate.trim(), paid))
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

private fun backupJson(entries: List<Entry>) = JSONObject().put("app", "SUAT FINANS").put("version", 3).put("entries", JSONArray().also { a -> entries.forEach { e -> a.put(JSONObject().put("id", e.id).put("title", e.title).put("amount", e.amount).put("income", e.income).put("date", e.date).put("category", e.category).put("account", e.account).put("dueDate", e.dueDate).put("paid", e.paid).put("planned", !e.paid)) } }).toString()

private fun parseBackup(raw: String): List<Entry> {
    val root = JSONObject(raw)
    val a = root.optJSONArray("entries") ?: JSONArray()
    return (0 until a.length()).map { i -> val o = a.getJSONObject(i); Entry(o.optLong("id", System.currentTimeMillis()+i), o.optString("title", "İşlem"), o.optDouble("amount", 0.0), o.optBoolean("income", false), o.optString("date", today()), o.optString("category", "Diğer"), o.optString("account", "Ana Hesap"), o.optString("dueDate", ""), o.optBoolean("paid", !o.optBoolean("planned", false))) }.sortedByDescending { it.id }
}
