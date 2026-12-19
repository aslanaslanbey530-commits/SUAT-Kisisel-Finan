package com.suat.finans

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.*
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private data class FinanceDemoRow(
    val id: Int, val title: String, val amount: Double, val income: Boolean,
    val category: String, val account: String, val date: String, val paid: Boolean
)

private fun financeDemoRows(): List<FinanceDemoRow> {
    val templates = listOf(
        FinanceDemoRow(0, "Maaş tahsilatı", 68500.0, true, "Maaş", "Banka", "", true),
        FinanceDemoRow(0, "Serbest meslek geliri", 18400.0, true, "Ek gelir", "Banka", "", true),
        FinanceDemoRow(0, "Kira geliri", 16500.0, true, "Kira", "Banka", "", true),
        FinanceDemoRow(0, "Vadeli hesap faizi", 2150.0, true, "Faiz", "Banka", "", true),
        FinanceDemoRow(0, "Elektrik faturası", 1320.0, false, "Fatura", "Banka", "", true),
        FinanceDemoRow(0, "Doğalgaz faturası", 2180.0, false, "Fatura", "Banka", "", true),
        FinanceDemoRow(0, "Su faturası", 430.0, false, "Fatura", "Banka", "", true),
        FinanceDemoRow(0, "Market alışverişi", 2450.0, false, "Market", "Kredi Kartı", "", true),
        FinanceDemoRow(0, "Akaryakıt", 1950.0, false, "Ulaşım", "Kredi Kartı", "", true),
        FinanceDemoRow(0, "Restoran harcaması", 980.0, false, "Yeme içme", "Kredi Kartı", "", true),
        FinanceDemoRow(0, "Kredi taksiti", 12750.0, false, "Kredi", "Banka", "", true),
        FinanceDemoRow(0, "Kredi kartı ödemesi", 8400.0, false, "Kart", "Banka", "", true),
        FinanceDemoRow(0, "Sağlık harcaması", 1750.0, false, "Sağlık", "Kredi Kartı", "", true),
        FinanceDemoRow(0, "Eğitim ödemesi", 3200.0, false, "Eğitim", "Banka", "", true),
        FinanceDemoRow(0, "Telefon faturası", 690.0, false, "Fatura", "Banka", "", true),
        FinanceDemoRow(0, "Online alışveriş", 2890.0, false, "Alışveriş", "Kredi Kartı", "", true),
        FinanceDemoRow(0, "Yatırım hesabına aktarım", 5000.0, false, "Yatırım", "Banka", "", true),
        FinanceDemoRow(0, "Danışmanlık geliri", 9200.0, true, "Ek gelir", "Banka", "", true),
        FinanceDemoRow(0, "Sigorta primi", 3650.0, false, "Sigorta", "Banka", "", true),
        FinanceDemoRow(0, "Giyim harcaması", 2350.0, false, "Giyim", "Kredi Kartı", "", true)
    )
    return (0 until 200).map { i ->
        val t = templates[i % templates.size]
        val day = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -(i % 180)) }
        val date = SimpleDateFormat("dd.MM.yyyy", Locale("tr", "TR")).format(day.time)
        val amount = t.amount * (0.82 + ((i * 17) % 37) / 100.0)
        t.copy(id = i + 1, title = t.title + " · Örnek " + (i + 1), amount = amount, date = date, paid = i % 9 != 0)
    }
}

private fun demoMoney(value: Double): String =
    NumberFormat.getCurrencyInstance(Locale("tr", "TR")).format(value)

@Composable
fun DemoTransactionsPage(modifier: Modifier = Modifier) {
    val rows = remember { financeDemoRows() }
    val income = rows.filter { it.income && it.paid }.sumOf { it.amount }
    val expense = rows.filter { !it.income && it.paid }.sumOf { it.amount }
    var filter by remember { mutableIntStateOf(0) }
    val shown = when (filter) {
        1 -> rows.filter { it.income }
        2 -> rows.filterNot { it.income }
        else -> rows
    }
    LazyColumn(
        modifier = modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF07112B), Color(0xFF111B3C), Color(0xFF1A1040)))
        ).padding(horizontal = 15.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF182B59)),
                shape = RoundedCornerShape(22.dp),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF00E5FF))
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("DEMO / ÖRNEK VERİ", color = Color(0xFFFFD000), fontWeight = FontWeight.Black, fontSize = 13.sp)
                    Text("200 örnek finans işlemi", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "Bu kayıtlar eğitim ve deneme içindir. Gerçek hesap hareketlerine, bakiyene ve raporlarına eklenmez.",
                        color = Color(0xFFE0EAFF), fontSize = 14.sp, lineHeight = 20.sp
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f).background(Color(0xFF064D48), RoundedCornerShape(14.dp)).padding(12.dp)) {
                            Text("Örnek gelir", color = Color(0xFF70FFD0), fontSize = 13.sp)
                            Text(demoMoney(income), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f).background(Color(0xFF5A203C), RoundedCornerShape(14.dp)).padding(12.dp)) {
                            Text("Örnek gider", color = Color(0xFFFFB4CC), fontSize = 13.sp)
                            Text(demoMoney(expense), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Tümü", "Gelir", "Gider").forEachIndexed { index, label ->
                    FilterChip(selected = filter == index, onClick = { filter = index }, label = { Text(label, fontSize = 14.sp) })
                }
            }
        }
        item {
            Text("Gösterilen: ${shown.size} / 200 işlem", color = Color(0xFFE0EAFF), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        items(shown, key = { it.id }) { row ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF121F40)),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(0.7.dp, Color(0xFF4568B5))
            ) {
                Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(42.dp).background(
                            if (row.income) Color(0xFF00A878).copy(alpha = .22f) else Color(0xFFFF477E).copy(alpha = .20f),
                            RoundedCornerShape(13.dp)
                        ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (row.income) "↗" else "↘", color = if (row.income) Color(0xFF70FFD0) else Color(0xFFFF91B1), fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(row.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text("${row.date} · ${row.category}", color = Color(0xFFD0DDF4), fontSize = 12.sp)
                        Text("${row.account} · ${if (row.paid) "Tamamlandı" else "Bekliyor"}", color = if (row.paid) Color(0xFF70FFD0) else Color(0xFFFFD000), fontSize = 12.sp)
                    }
                    Text(
                        (if (row.income) "+" else "−") + demoMoney(row.amount),
                        color = if (row.income) Color(0xFF70FFD0) else Color(0xFFFF91B1),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}
