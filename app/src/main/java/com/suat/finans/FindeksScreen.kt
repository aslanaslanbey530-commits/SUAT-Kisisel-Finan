package com.suat.finans

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private data class FindeksImport(val fileName: String, val pages: Int, val chars: Int, val text: String, val importedAt: String)

@Composable
fun FindeksScreen(context: Context, uid: String, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val prefs = remember(uid) { context.getSharedPreferences("finanscim_findeks_$uid", Context.MODE_PRIVATE) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var report by remember { mutableStateOf(prefs.getString("report_summary", null)) }
    var reportText by remember { mutableStateOf("") }
    var pageCount by remember { mutableIntStateOf(prefs.getInt("page_count", 0)) }
    var fileName by remember { mutableStateOf(prefs.getString("file_name", "") ?: "") }
    var importedAt by remember { mutableStateOf(prefs.getString("imported_at", "") ?: "") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            busy = true
            error = ""
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        PDFBoxResourceLoader.init(context.applicationContext)
                        val input = context.contentResolver.openInputStream(uri) ?: error("PDF dosyası açılamadı.")
                        val document = input.use { PDDocument.load(it) }
                        document.use {
                            require(!it.isEncrypted) { "Şifreli PDF desteklenmiyor. Şifresiz bir Findeks PDF'si yükleyin." }
                            val text = PDFTextStripper().getText(it)
                            require(text.isNotBlank()) { "PDF içinde seçilebilir metin bulunamadı. Taranmış PDF için OCR desteği gerekiyor." }
                            Triple(it.numberOfPages, text, queryDisplayName(context, uri))
                        }
                    }
                    val (pages, text, name) = result
                    val safeText = text.take(150000)
                    val stamp = java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", java.util.Locale("tr","TR")).format(java.util.Date())
                    val privateFile = File(context.filesDir, "findeks_${uid.hashCode()}_latest.txt")
                    privateFile.writeText(safeText, Charsets.UTF_8)
                    prefs.edit().putString("file_name", name).putInt("page_count", pages)
                        .putString("imported_at", stamp).putString("report_summary", "Metin çıkarıldı; alan doğrulaması bekliyor.")
                        .putString("text_file", privateFile.name).apply()
                    report = "Metin çıkarıldı; alan doğrulaması bekliyor."
                    reportText = safeText
                    pageCount = pages
                    fileName = name
                    importedAt = stamp
                } catch (t: Throwable) {
                    error = t.localizedMessage ?: "PDF okunamadı."
                } finally { busy = false }
            }
        }
    }
    LaunchedEffect(uid) {
        val path = prefs.getString("text_file", null)
        if (path != null) reportText = runCatching { File(context.filesDir, path).readText(Charsets.UTF_8) }.getOrDefault("")
    }
    LazyColumn(modifier.fillMaxSize().background(Color(0xFF090E1B)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("FİNANSÇIM", color = Color(0xFFFFC66D), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text("KREDİ RİSK VE FİNDEKS MERKEZİ", color = Color(0xFF8995AD), fontSize = 11.sp)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF151D31)), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Findeks raporunu yükle", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("Findeks tarafından oluşturulmuş PDF raporunu seç. Dosya uygulamanın özel alanında işlenir.", color = Color(0xFFB8C2D8))
                    Button(onClick = { picker.launch(arrayOf("application/pdf")) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text(if (busy) "PDF okunuyor..." else "GERÇEK FINDEKS PDF'Sİ SEÇ")
                    }
                    OutlinedButton(onClick = {
                        val stamp = java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", java.util.Locale("tr","TR")).format(java.util.Date())
                        val demoText = """FİNANSÇIM - KURGUSAL FINDEKS TEST RAPORU
BU BELGE RESMİ FINDEKS RAPORU DEĞİLDİR. TAMAMEN ÖRNEK TEST VERİSİDİR.
Rapor tarihi: $stamp
Ad Soyad: DEMO KULLANICI
Kredi notu: 1450 (temsili test değeri)
Toplam kredi limiti: 250000 TL
Toplam kredi borcu: 68400 TL
Kredi kartı limiti: 150000 TL
Kredi kartı borcu: 28400 TL
Açık krediler: 2
Gecikmiş hesap: 0
Son 12 ay ödeme performansı: Düzenli (temsili)
Bu veriler gerçek kişi veya gerçek Findeks kaydıyla ilişkili değildir."""
                        val privateFile = File(context.filesDir, "findeks_${uid.hashCode()}_latest.txt")
                        privateFile.writeText(demoText, Charsets.UTF_8)
                        prefs.edit().putString("file_name", "DEMO_FINDEKS_TEST_RAPORU.txt").putInt("page_count", 1)
                            .putString("imported_at", stamp).putString("report_summary", "DEMO RAPORU - RESMİ DEĞİLDİR")
                            .putString("text_file", privateFile.name).apply()
                        report = "DEMO RAPORU - RESMİ DEĞİLDİR"
                        reportText = demoText
                        pageCount = 1
                        fileName = "DEMO_FINDEKS_TEST_RAPORU.txt"
                        importedAt = stamp
                        error = ""
                    }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text("ÖRNEK FINDEKS TEST RAPORU YÜKLE")
                    }
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (error.isNotBlank()) Text(error, color = Color(0xFFFF718B))
                }
            }
        }
        if (report != null) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1D2D4B))) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("YÜKLENEN RAPOR", color = Color(0xFFFFC66D), fontWeight = FontWeight.Bold)
                        Text(fileName, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("$pageCount sayfa • $importedAt", color = Color(0xFFB8C2D8), fontSize = 12.sp)
                        Text(report ?: "", color = Color(0xFF54D6B0))
                        Text("Kredi notu ve borç alanları henüz otomatik sınıflandırılmadı. Aşağıdaki metin çıkarımı kontrol amaçlıdır.", color = Color(0xFFFFD68A), fontSize = 12.sp)
                    }
                }
            }
            item {
                Text("PDF'DEN ÇIKARILAN METİN ÖNİZLEMESİ", color = Color(0xFFFFC66D), fontWeight = FontWeight.Bold)
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF151D31))) {
                    Text(reportText.take(5000).ifBlank { "Metin bulunamadı." }, Modifier.padding(12.dp), color = Color(0xFFD9E1F2), fontSize = 11.sp)
                }
            }
            item {
                OutlinedButton(onClick = {
                    prefs.edit().clear().apply()
                    File(context.filesDir, "findeks_${uid.hashCode()}_latest.txt").delete()
                    report = null; reportText = ""; pageCount = 0; fileName = ""; importedAt = ""
                }, modifier = Modifier.fillMaxWidth()) { Text("RAPORU VE ÇIKARILAN VERİYİ SİL", color = Color(0xFFFF718B)) }
            }
        } else {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF151D31))) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Rapor yüklendiğinde", color = Color.White, fontWeight = FontWeight.Bold)
                        listOf("PDF metni ve sayfa sayısı okunacak", "Çıkarılan içerik kontrol için gösterilecek", "Sonraki aşamada kredi, limit ve gecikme alanları ayrıştırılacak").forEach {
                            Text("• $it", color = Color(0xFFB8C2D8), fontSize = 13.sp)
                        }
                    }
                }
            }
        }
        item {
            Text("Gizlilik: Rapor metni bu kullanıcı hesabının uygulama özel alanında tutulur. Bu ilk sürümde dosya ve metin için ek şifreleme henüz uygulanmamıştır; hassas raporlarla üretim kullanımı öncesi şifreleme eklenmelidir.", color = Color(0xFF8995AD), fontSize = 11.sp)
        }
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String {
    val cursor = context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
    return cursor?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "Findeks_Raporu.pdf"
}
