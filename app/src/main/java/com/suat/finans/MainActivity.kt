package com.suat.finans

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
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
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class FinanceEntry(
    val id: Long,
    val title: String,
    val amount: Double,
    val isIncome: Boolean,
    val entryDate: String,
    val account: String = "Ana Hesap",
    val dueDate: String = "",
    val isPlanned: Boolean = false
)

private data class FinanceAccount(val id: Long, val name: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SuatFinanceApp() }
    }
}

private fun money(value: Double): String =
    NumberFormat.getCurrencyInstance(Locale("tr", "TR")).format(value)

private fun todayText(): String =
    SimpleDateFormat("dd.MM.yyyy", Locale("tr", "TR")).format(Date())

private fun loadEntries(context: Context): List<FinanceEntry> {
    val raw = context.getSharedPreferences("suat_finans", Context.MODE_PRIVATE)
        .getString("entries", "[]") ?: "[]"
    return try {
        val array = JSONArray(raw)
        (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            // V1 kayıtlarında account/dueDate/isPlanned alanları yoktu.
            // optString/optBoolean varsayılanları eski kayıtları korur.
            FinanceEntry(
                id = item.getLong("id"),
                title = item.getString("title"),
                amount = item.getDouble("amount"),
                isIncome = item.getBoolean("income"),
                entryDate = item.getString("date"),
                account = item.optString("account", "Ana Hesap").ifBlank { "Ana Hesap" },
                dueDate = item.optString("dueDate", ""),
                isPlanned = item.optBoolean("planned", false)
            )
        }.sortedByDescending { it.id }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun saveEntries(context: Context, entries: List<FinanceEntry>) {
    val array = JSONArray()
    entries.forEach { entry ->
        array.put(
            JSONObject()
                .put("id", entry.id)
                .put("title", entry.title)
                .put("amount", entry.amount)
                .put("income", entry.isIncome)
                .put("date", entry.entryDate)
                .put("account", entry.account)
                .put("dueDate", entry.dueDate)
                .put("planned", entry.isPlanned)
        )
    }
    context.getSharedPreferences("suat_finans", Context.MODE_PRIVATE)
        .edit().putString("entries", array.toString()).apply()
}

private fun loadAccounts(context: Context): List<FinanceAccount> {
    val raw = context.getSharedPreferences("suat_finans", Context.MODE_PRIVATE)
        .getString("accounts", null) ?: return listOf(FinanceAccount(1L, "Ana Hesap"))
    return try {
        val array = JSONArray(raw)
        (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            FinanceAccount(item.getLong("id"), item.getString("name"))
        }.ifEmpty { listOf(FinanceAccount(1L, "Ana Hesap")) }
    } catch (_: Exception) {
        listOf(FinanceAccount(1L, "Ana Hesap"))
    }
}

private fun saveAccounts(context: Context, accounts: List<FinanceAccount>) {
    val array = JSONArray()
    accounts.forEach { account ->
        array.put(JSONObject().put("id", account.id).put("name", account.name))
    }
    context.getSharedPreferences("suat_finans", Context.MODE_PRIVATE)
        .edit().putString("accounts", array.toString()).apply()
}

private fun daysUntil(dateText: String): Int? {
    return try {
        val format = SimpleDateFormat("dd.MM.yyyy", Locale("tr", "TR")).apply {
            isLenient = false
        }
        val target = format.parse(dateText) ?: return null
        val start = format.parse(todayText()) ?: return null
        ((target.time - start.time) / 86_400_000L).toInt()
    } catch (_: Exception) {
        null
    }
}

private fun plannedMovement(entries: List<FinanceEntry>, horizon: Int): Double =
    entries.filter { it.isPlanned && it.dueDate.isNotBlank() }.sumOf { entry ->
        val days = daysUntil(entry.dueDate)
        if (days != null && days in 0..horizon) {
            if (entry.isIncome) entry.amount else -entry.amount
        } else 0.0
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SuatFinanceApp() {
    val context = LocalContext.current
    var entries by remember { mutableStateOf(loadEntries(context)) }
    var accounts by remember { mutableStateOf(loadAccounts(context)) }
    var tab by remember { mutableIntStateOf(0) }
    var showEntryDialog by remember { mutableStateOf(false) }
    var showAccountDialog by remember { mutableStateOf(false) }

    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var selectedAccount by remember { mutableStateOf(accounts.first().name) }
    var isIncome by remember { mutableStateOf(true) }
    var dueDate by remember { mutableStateOf("") }
    var isPlanned by remember { mutableStateOf(false) }
    var newAccountName by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf("") }

    val actualIncome = entries.filter { it.isIncome && !it.isPlanned }.sumOf { it.amount }
    val actualExpense = entries.filter { !it.isIncome && !it.isPlanned }.sumOf { it.amount }
    val actualBalance = actualIncome - actualExpense

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF123B5D),
            secondary = Color(0xFF168A75),
            background = Color(0xFFF7F4F8),
            surface = Color.White
        )
    ) {
        Scaffold(
            topBar = {
                TopAppBar(title = {
                    Column {
                        Text("SUAT FİNANS", fontWeight = FontWeight.Bold)
                        Text("Kişisel finans yönetimi · 2.0", fontSize = 12.sp, color = Color.Gray)
                    }
                })
            },
            floatingActionButton = {
                FloatingActionButton(onClick = {
                    if (tab == 2) showAccountDialog = true else showEntryDialog = true
                }) {
                    Icon(Icons.Default.Add, contentDescription = "Ekle")
                }
            },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = tab == 0, onClick = { tab = 0 },
                        icon = { Text("⌂") }, label = { Text("Özet") }
                    )
                    NavigationBarItem(
                        selected = tab == 1, onClick = { tab = 1 },
                        icon = { Text("₺") }, label = { Text("İşlemler") }
                    )
                    NavigationBarItem(
                        selected = tab == 2, onClick = { tab = 2 },
                        icon = { Text("▤") }, label = { Text("Hesaplar") }
                    )
                    NavigationBarItem(
                        selected = tab == 3, onClick = { tab = 3 },
                        icon = { Text("◷") }, label = { Text("Nakit akışı") }
                    )
                }
            },
            containerColor = Color(0xFFF7F4F8)
        ) { padding ->
            when (tab) {
                0 -> Dashboard(
                    entries, accounts, actualBalance, actualIncome, actualExpense,
                    Modifier.padding(padding)
                )
                1 -> TransactionList(
                    entries, Modifier.padding(padding),
                    onDelete = { id ->
                        entries = entries.filterNot { it.id == id }
                        saveEntries(context, entries)
                    }
                )
                2 -> AccountList(accounts, entries, Modifier.padding(padding))
                else -> ForecastScreen(entries, actualBalance, Modifier.padding(padding))
            }
        }

        if (showEntryDialog) {
            AlertDialog(
                onDismissRequest = { showEntryDialog = false; formError = "" },
                title = { Text("Yeni finans kaydı") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = isIncome,
                                onClick = { isIncome = true },
                                label = { Text("Gelir") }
                            )
                            FilterChip(
                                selected = !isIncome,
                                onClick = { isIncome = false },
                                label = { Text("Gider") }
                            )
                        }
                        OutlinedTextField(
                            value = title, onValueChange = { title = it },
                            label = { Text("Açıklama") }, singleLine = true
                        )
                        OutlinedTextField(
                            value = amount, onValueChange = { amount = it },
                            label = { Text("Tutar (₺)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
                        var accountExpanded by remember { mutableStateOf(false) }
                        Box {
                            OutlinedButton(
                                onClick = { accountExpanded = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Hesap: $selectedAccount")
                            }
                            DropdownMenu(
                                expanded = accountExpanded,
                                onDismissRequest = { accountExpanded = false }
                            ) {
                                accounts.forEach { account ->
                                    DropdownMenuItem(
                                        text = { Text(account.name) },
                                        onClick = {
                                            selectedAccount = account.name
                                            accountExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = dueDate, onValueChange = { dueDate = it },
                            label = { Text("Vade tarihi (GG.AA.YYYY)") },
                            singleLine = true
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = isPlanned,
                                onCheckedChange = { isPlanned = it }
                            )
                            Text("Beklenen tahsilat / planlı ödeme", fontSize = 12.sp)
                        }
                        if (formError.isNotBlank()) {
                            Text(formError, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val parsedAmount = amount.replace(".", "").replace(",", ".").toDoubleOrNull()
                        val dateValid = dueDate.isBlank() || daysUntil(dueDate) != null
                        formError = when {
                            title.isBlank() -> "Açıklama gir."
                            parsedAmount == null || parsedAmount <= 0 -> "Geçerli bir tutar gir."
                            !dateValid -> "Vade tarihini GG.AA.YYYY biçiminde gir."
                            isPlanned && dueDate.isBlank() -> "Planlı kayıt için vade tarihi gerekli."
                            else -> ""
                        }
                        if (formError.isBlank() && parsedAmount != null) {
                            entries = listOf(
                                FinanceEntry(
                                    id = System.currentTimeMillis(),
                                    title = title.trim(),
                                    amount = parsedAmount,
                                    isIncome = isIncome,
                                    entryDate = todayText(),
                                    account = selectedAccount,
                                    dueDate = dueDate.trim(),
                                    isPlanned = isPlanned
                                )
                            ) + entries
                            saveEntries(context, entries)
                            title = ""
                            amount = ""
                            dueDate = ""
                            isPlanned = false
                            isIncome = true
                            showEntryDialog = false
                        }
                    }) { Text("Kaydet") }
                },
                dismissButton = {
                    TextButton(onClick = { showEntryDialog = false; formError = "" }) {
                        Text("Vazgeç")
                    }
                }
            )
        }

        if (showAccountDialog) {
            AlertDialog(
                onDismissRequest = { showAccountDialog = false },
                title = { Text("Banka / kasa hesabı ekle") },
                text = {
                    OutlinedTextField(
                        value = newAccountName,
                        onValueChange = { newAccountName = it },
                        label = { Text("Hesap adı") },
                        singleLine = true
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val name = newAccountName.trim()
                        if (name.isNotBlank() && accounts.none { it.name.equals(name, true) }) {
                            accounts = accounts + FinanceAccount(System.currentTimeMillis(), name)
                            saveAccounts(context, accounts)
                            selectedAccount = name
                        }
                        newAccountName = ""
                        showAccountDialog = false
                    }) { Text("Ekle") }
                },
                dismissButton = {
                    TextButton(onClick = { showAccountDialog = false }) { Text("Vazgeç") }
                }
            )
        }
    }
}

@Composable
private fun Dashboard(
    entries: List<FinanceEntry>,
    accounts: List<FinanceAccount>,
    balance: Double,
    income: Double,
    expense: Double,
    modifier: Modifier
) {
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF123B5D)),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text("TOPLAM NET BAKİYE", color = Color.White.copy(alpha = .75f), fontSize = 12.sp)
                    Text(money(balance), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    Text("Gerçekleşen kayıtlar", color = Color.White.copy(alpha = .7f), fontSize = 12.sp)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Metric("TOPLAM GELİR", income, Color(0xFF168A75), Modifier.weight(1f))
                Metric("TOPLAM GİDER", expense, Color(0xFFC65353), Modifier.weight(1f))
            }
        }
        item { Text("Nakit akışı tahmini", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(7, 15, 30).forEach { horizon ->
                    val projected = balance + plannedMovement(entries, horizon)
                    Card(Modifier.weight(1f)) {
                        Column(Modifier.padding(8.dp)) {
                            Text("$horizon gün", color = Color.Gray, fontSize = 11.sp)
                            Text(
                                money(projected), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                color = if (projected < 0) Color(0xFFC65353) else Color(0xFF168A75)
                            )
                        }
                    }
                }
            }
        }
        item { Text("Banka ve kasa bakiyeleri", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        items(accounts, key = { it.id }) { account ->
            val accountBalance = entries
                .filter { it.account == account.name && !it.isPlanned }
                .sumOf { if (it.isIncome) it.amount else -it.amount }
            Card {
                Row(
                    Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(account.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text(
                        money(accountBalance), fontWeight = FontWeight.Bold,
                        color = if (accountBalance < 0) Color(0xFFC65353) else Color(0xFF168A75)
                    )
                }
            }
        }
        item { Text("Son işlemler", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        items(entries.take(5), key = { it.id }) { EntryCard(it) }
    }
}

@Composable
private fun TransactionList(
    entries: List<FinanceEntry>,
    modifier: Modifier,
    onDelete: (Long) -> Unit
) {
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item { Text("Tüm işlemler", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        if (entries.isEmpty()) item { Text("Henüz kayıt yok.", color = Color.Gray) }
        items(entries, key = { it.id }) { entry ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { EntryCard(entry) }
                IconButton(onClick = { onDelete(entry.id) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Sil")
                }
            }
        }
    }
}

@Composable
private fun EntryCard(entry: FinanceEntry) {
    Card(shape = RoundedCornerShape(13.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(entry.title, fontWeight = FontWeight.SemiBold)
                Text(entry.account, color = Color.Gray, fontSize = 11.sp)
                Text(
                    if (entry.isPlanned) "Planlı · Vade: ${entry.dueDate}" else entry.entryDate,
                    color = Color.Gray, fontSize = 11.sp
                )
            }
            Text(
                (if (entry.isIncome) "+" else "−") + money(entry.amount),
                color = if (entry.isIncome) Color(0xFF168A75) else Color(0xFFC65353),
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun AccountList(
    accounts: List<FinanceAccount>,
    entries: List<FinanceEntry>,
    modifier: Modifier
) {
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { Text("Banka ve kasa hesapları", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        item { Text("Yeni hesap eklemek için + düğmesine bas.", color = Color.Gray, fontSize = 12.sp) }
        items(accounts, key = { it.id }) { account ->
            val actual = entries.filter { it.account == account.name && !it.isPlanned }
                .sumOf { if (it.isIncome) it.amount else -it.amount }
            val planned = entries.filter { it.account == account.name && it.isPlanned }
                .sumOf { if (it.isIncome) it.amount else -it.amount }
            Card {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(account.name, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("Gerçekleşen net bakiye", color = Color.Gray, fontSize = 11.sp)
                    Text(money(actual), fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Text("Planlı net hareket: ${money(planned)}", color = Color.Gray, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun ForecastScreen(
    entries: List<FinanceEntry>,
    balance: Double,
    modifier: Modifier
) {
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { Text("7 / 15 / 30 / 60 / 90 günlük nakit akışı", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        item {
            Text(
                "Tahmin, yalnızca planlı olarak işaretlenen ve geçerli vade tarihi girilen kayıtlara dayanır.",
                color = Color.Gray, fontSize = 12.sp
            )
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF123B5D))) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("BUGÜNKÜ NET BAKİYE", color = Color.White.copy(alpha = .75f), fontSize = 12.sp)
                    Text(money(balance), color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        items(listOf(7, 15, 30, 60, 90)) { horizon ->
            val movement = plannedMovement(entries, horizon)
            val projected = balance + movement
            Card {
                Column(Modifier.fillMaxWidth().padding(15.dp)) {
                    Text("$horizon günlük tahmin", fontWeight = FontWeight.Bold)
                    Text("Beklenen net hareket: ${money(movement)}", color = Color.Gray, fontSize = 12.sp)
                    Text(
                        money(projected), fontSize = 21.sp, fontWeight = FontWeight.Bold,
                        color = if (projected < 0) Color(0xFFC65353) else Color(0xFF168A75)
                    )
                }
            }
        }
        item { Text("Vadeli planlı kayıtlar", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
        val future = entries.filter { it.isPlanned && it.dueDate.isNotBlank() }
            .sortedBy { daysUntil(it.dueDate) ?: Int.MAX_VALUE }
        if (future.isEmpty()) item { Text("Henüz vadeli planlı kayıt yok.", color = Color.Gray) }
        items(future, key = { it.id }) { EntryCard(it) }
    }
}

@Composable
private fun Metric(label: String, value: Double, color: Color, modifier: Modifier) {
    Card(modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(13.dp)) {
            Text(label, fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(5.dp))
            Text(money(value), fontSize = 16.sp, color = color, fontWeight = FontWeight.Bold)
        }
    }
}
