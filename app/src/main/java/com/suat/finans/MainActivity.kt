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

private data class Entry(val id: Long, val title: String, val amount: Double, val income: Boolean, val date: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FinanceApp() }
    }
}

private fun fmt(v: Double) = NumberFormat.getCurrencyInstance(Locale("tr", "TR")).format(v)

private fun load(context: Context): List<Entry> {
    val raw = context.getSharedPreferences("suat_finans", Context.MODE_PRIVATE).getString("entries", "[]") ?: "[]"
    return try {
        val a = JSONArray(raw)
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            Entry(o.getLong("id"), o.getString("title"), o.getDouble("amount"), o.getBoolean("income"), o.getString("date"))
        }.sortedByDescending { it.id }
    } catch (_: Exception) { emptyList() }
}

private fun save(context: Context, entries: List<Entry>) {
    val a = JSONArray()
    entries.forEach { e ->
        a.put(JSONObject().put("id", e.id).put("title", e.title).put("amount", e.amount)
            .put("income", e.income).put("date", e.date))
    }
    context.getSharedPreferences("suat_finans", Context.MODE_PRIVATE).edit().putString("entries", a.toString()).apply()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FinanceApp() {
    val context = LocalContext.current
    var entries by remember { mutableStateOf(load(context)) }
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var income by remember { mutableStateOf(true) }
    var showForm by remember { mutableStateOf(false) }
    val totalIncome = entries.filter { it.income }.sumOf { it.amount }
    val totalExpense = entries.filterNot { it.income }.sumOf { it.amount }

    MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF123B5D), secondary = Color(0xFF168A75))) {
        Scaffold(
            topBar = { TopAppBar(title = { Column {
                Text("SUAT FİNANS", fontWeight = FontWeight.Bold)
                Text("Kişisel gelir-gider yönetimi", fontSize = 12.sp, color = Color.Gray)
            } }) },
            floatingActionButton = {
                FloatingActionButton(onClick = { showForm = true }) { Icon(Icons.Default.Add, contentDescription = "İşlem ekle") }
            }
        ) { padding ->
            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF123B5D)), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.fillMaxWidth().padding(20.dp)) {
                            Text("TOPLAM NET BAKİYE", color = Color.White.copy(alpha = .75f), fontSize = 12.sp)
                            Text(fmt(totalIncome - totalExpense), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                            Text("Kaydedilen işlemlere göre", color = Color.White.copy(alpha = .7f), fontSize = 12.sp)
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Metric("TOPLAM GELİR", totalIncome, Color(0xFF168A75), Modifier.weight(1f))
                        Metric("TOPLAM GİDER", totalExpense, Color(0xFFC65353), Modifier.weight(1f))
                    }
                }
                item { Text("Son işlemler", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                if (entries.isEmpty()) {
                    item { Card { Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Henüz işlem yok", fontWeight = FontWeight.SemiBold)
                        Text("İlk gelir veya giderini eklemek için + düğmesine bas.", color = Color.Gray)
                    } } }
                } else {
                    items(entries, key = { it.id }) { e ->
                        Card {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(e.title, fontWeight = FontWeight.SemiBold)
                                    Text(e.date, color = Color.Gray, fontSize = 12.sp)
                                }
                                Text((if (e.income) "+" else "−") + fmt(e.amount),
                                    color = if (e.income) Color(0xFF168A75) else Color(0xFFC65353), fontWeight = FontWeight.Bold)
                                IconButton(onClick = { entries = entries.filterNot { it.id == e.id }; save(context, entries) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Sil")
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(72.dp)) }
            }
        }
        if (showForm) {
            AlertDialog(
                onDismissRequest = { showForm = false },
                title = { Text("Yeni işlem") },
                text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = income, onClick = { income = true }, label = { Text("Gelir") })
                        FilterChip(selected = !income, onClick = { income = false }, label = { Text("Gider") })
                    }
                    OutlinedTextField(title, { title = it }, label = { Text("Açıklama") }, singleLine = true)
                    OutlinedTextField(amount, { amount = it }, label = { Text("Tutar (₺)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                } },
                confirmButton = { TextButton(onClick = {
                    val parsed = amount.replace(".", "").replace(",", ".").toDoubleOrNull()
                    if (title.isNotBlank() && parsed != null && parsed > 0) {
                        val date = SimpleDateFormat("dd.MM.yyyy", Locale("tr", "TR")).format(Date())
                        entries = listOf(Entry(System.currentTimeMillis(), title.trim(), parsed, income, date)) + entries
                        save(context, entries); title = ""; amount = ""; showForm = false
                    }
                }) { Text("Kaydet") } },
                dismissButton = { TextButton(onClick = { showForm = false }) { Text("Vazgeç") } }
            )
        }
    }
}

@Composable
private fun Metric(label: String, value: Double, color: Color, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text(label, fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(fmt(value), fontSize = 17.sp, color = color, fontWeight = FontWeight.Bold)
        }
    }
}
