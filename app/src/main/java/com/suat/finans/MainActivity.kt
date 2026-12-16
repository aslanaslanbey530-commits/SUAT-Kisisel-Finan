package com.suat.finans

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.MessageDigest
import java.security.SecureRandom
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
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Refresh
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
import java.util.TimeZone
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

private data class Entry(
    val id: Long, val title: String, val amount: Double, val income: Boolean,
    val date: String, val category: String = "Diğer", val account: String = "Nakit",
    val dueDate: String = "", val paid: Boolean = true,
    val installmentCount: Int = 1, val installmentMonthly: Double = 0.0
)

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FinanceApp() }
    }
}

private val navy = Color(0xFF090E1B)
private val teal = Color(0xFF20D6C2)
private val red = Color(0xFFFF718B)
private val pale = Color(0xFF090E1B)
private val gold = Color(0xFFFFC66D)
private val ink = Color(0xFFF1F5FF)
private val panel = Color(0xFF151D31)
private val muted = Color(0xFF8995AD)
private val tr = Locale("tr", "TR")
private fun money(v: Double) = NumberFormat.getCurrencyInstance(tr).format(v)
private fun today(): String = SimpleDateFormat("dd.MM.yyyy", tr).format(Date())
private fun parseDate(s: String): Date? = try { SimpleDateFormat("dd.MM.yyyy", tr).apply { isLenient = false }.parse(s) } catch (_: Exception) { null }
private fun datePickerMillis(s: String): Long {
    val parts = s.split(".")
    if (parts.size != 3) return System.currentTimeMillis()
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear(); set(parts[2].toInt(), parts[1].toInt() - 1, parts[0].toInt(), 12, 0, 0)
    }.timeInMillis
}
private fun dateFromPickerMillis(millis: Long): String = SimpleDateFormat("dd.MM.yyyy", tr).apply {
    timeZone = TimeZone.getTimeZone("UTC")
}.format(Date(millis))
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
    context.getSharedPreferences("suat_finans", Context.MODE_PRIVATE).edit().putString("entries", a.toString()).apply()
}

private fun migratePin(context: Context) {
    val prefs = context.getSharedPreferences("suat_finans", Context.MODE_PRIVATE)
    val legacy = prefs.getString("pin", null)
    if (!legacy.isNullOrBlank() && prefs.getString("pin_hash", null).isNullOrBlank()) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = MessageDigest.getInstance("SHA-256").digest(salt + legacy.toByteArray(Charsets.UTF_8))
        prefs.edit().putString("pin_salt", salt.joinToString("") { "%02x".format(it) })
            .putString("pin_hash", hash.joinToString("") { "%02x".format(it) }).putInt("pin_length", legacy.length).remove("pin").apply()
    }
}
private fun pinConfigured(context: Context): Boolean {
    migratePin(context)
    return !context.getSharedPreferences("suat_finans", 0).getString("pin_hash", null).isNullOrBlank()
}
private fun storePin(context: Context, pin: String) {
    val prefs = context.getSharedPreferences("suat_finans", 0)
    if (pin.isBlank()) { prefs.edit().remove("pin_hash").remove("pin_salt").remove("pin_length").remove("pin").apply(); return }
    val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
    val hash = MessageDigest.getInstance("SHA-256").digest(salt + pin.toByteArray(Charsets.UTF_8))
    prefs.edit().putString("pin_salt", salt.joinToString("") { "%02x".format(it) })
        .putString("pin_hash", hash.joinToString("") { "%02x".format(it) }).putInt("pin_length", pin.length).remove("pin").apply()
}
private fun verifyPin(context: Context, pin: String): Boolean {
    migratePin(context)
    val prefs = context.getSharedPreferences("suat_finans", 0)
    val saltHex = prefs.getString("pin_salt", null) ?: return false
    val expected = prefs.getString("pin_hash", null) ?: return false
    val salt = saltHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    val actual = MessageDigest.getInstance("SHA-256").digest(salt + pin.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
    return MessageDigest.isEqual(actual.toByteArray(), expected.toByteArray())
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FinanceApp() {
    val context = LocalContext.current
    var entries by remember { mutableStateOf(load(context)) }
    var page by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Entry?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var pinEnabled by remember { mutableStateOf(pinConfigured(context)) }
    val securityPrefs = context.getSharedPreferences("suat_finans", 0)
    val needsInitialPinSetup = !pinEnabled && !securityPrefs.getBoolean("security_setup_done", false)
    var unlocked by remember { mutableStateOf(!pinEnabled && !needsInitialPinSetup) }
    var pinInput by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var biometricEnabled by remember { mutableStateOf(context.getSharedPreferences("suat_finans", 0).getBoolean("biometric_enabled", false)) }
    val activity = context as? FragmentActivity
    val biometricAvailable = remember(activity) { activity != null && BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS }
    val biometricPrompt = remember(activity) {
        activity?.let { host -> BiometricPrompt(host, ContextCompat.getMainExecutor(context), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { unlocked = true; pinInput = ""; message = "Güvenli giriş başarılı." }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) { message = errString.toString() }
            override fun onAuthenticationFailed() { message = "Biyometrik doğrulama başarısız." }
        }) }
    }
    fun launchBiometric() {
        val prompt = biometricPrompt ?: run { message = "Biyometrik giriş kullanılamıyor."; return }
        val info = BiometricPrompt.PromptInfo.Builder().setTitle("SUAT FİNANS güvenli giriş")
            .setSubtitle("Parmak izi veya cihaz biyometrisiyle doğrulayın")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL).build()
        prompt.authenticate(info)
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

    MaterialTheme(colorScheme = darkColorScheme(primary = teal, secondary = gold, background = pale, surface = panel, onBackground = ink, onSurface = ink)) {
        if (!unlocked) {
            if (!pinEnabled) {
                PinSetupScreen(onSave = { newPin -> storePin(context, newPin); securityPrefs.edit().putBoolean("security_setup_done", true).apply(); pinEnabled = true; unlocked = true; message = "PIN güvenli şekilde kaydedildi." })
            } else {
                LockScreen(pinInput, { pinInput = it }, { if (verifyPin(context, it)) { unlocked = true; pinInput = ""; message = "" } else { pinInput = ""; message = "PIN hatalı. Tekrar deneyin." } },
                    biometricEnabled && biometricAvailable, { launchBiometric() }, message)
            }
            return@MaterialTheme
        }
        Scaffold(
            topBar = { TopAppBar(colors = TopAppBarDefaults.topAppBarColors(containerColor = pale, titleContentColor = ink), title = { Column { Text("SUAT FİNANS", fontWeight = FontWeight.ExtraBold, letterSpacing = 1.8.sp, color = ink); Text("SSA PREMIUM FINANCE", fontSize = 10.sp, color = muted, letterSpacing = 1.5.sp) } }) },
            bottomBar = { NavigationBar(containerColor = Color(0xFF11182A), contentColor = ink) {
                NavigationBarItem(selected = page == 0, onClick = { page = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Özet") })
                NavigationBarItem(selected = page == 1, onClick = { page = 1 }, icon = { Icon(Icons.Default.ReceiptLong, null) }, label = { Text("İşlemler") })
                NavigationBarItem(selected = page == 2, onClick = { page = 2 }, icon = { Icon(Icons.Default.BarChart, null) }, label = { Text("Raporlar") })
                NavigationBarItem(selected = page == 3, onClick = { page = 3 }, icon = { Icon(Icons.Default.CreditCard, null) }, label = { Text("Kartlar") })
                NavigationBarItem(selected = page == 4, onClick = { page = 4 }, icon = { Icon(Icons.Default.Settings, null) }, label = { Text("Ayarlar") })
                NavigationBarItem(selected = page == 5, onClick = { page = 5 }, icon = { Icon(Icons.Default.CurrencyExchange, null) }, label = { Text("Piyasa") })
            } },
            floatingActionButton = { if (page <= 1) FloatingActionButton(onClick = { editing = null; showForm = true }) { Icon(Icons.Default.Add, "İşlem ekle") } }
        ) { padding ->
            when (page) {
                0 -> Dashboard(entries, Modifier.padding(padding), onEdit = { editing = it; showForm = true })
                1 -> Transactions(entries, Modifier.padding(padding), onEdit = { editing = it; showForm = true }, onDelete = { e -> entries = entries.filterNot { it.id == e.id }; save(context, entries) })
                2 -> Reports(entries, Modifier.padding(padding))
                3 -> CardsPage(entries, Modifier.padding(padding))
                4 -> SettingsPage(pinEnabled, biometricEnabled, biometricAvailable, onSetPin = { newPin ->
                    storePin(context, newPin); pinEnabled = newPin.isNotBlank(); context.getSharedPreferences("suat_finans", 0).edit().putBoolean("security_setup_done", true).apply(); message = if (newPin.isBlank()) "PIN kilidi kapatıldı." else "PIN güvenli şekilde kaydedildi."
                }, onBiometricChange = { enabled -> biometricEnabled = enabled; context.getSharedPreferences("suat_finans", 0).edit().putBoolean("biometric_enabled", enabled).apply() }, onExport = { exportCsv.launch("suat-finans-rapor.csv") }, onBackup = { backup.launch("suat-finans-yedek.json") }, onRestore = { restore.launch(arrayOf("application/json", "text/json", "*/*")) }, modifier = Modifier.padding(padding))
                5 -> MarketPage(Modifier.padding(padding))
            }
        }
        if (showForm) EntryDialog(editing, categories = (listOf("Maaş", "Kira", "Kredi", "Fatura", "Market", "Ulaşım", "Sağlık", "Eğitim", "Diğer") + entries.map { it.category }).distinct(), accounts = (listOf("Nakit", "Banka", "Kredi Kartı") + entries.map { it.account }).distinct(), onDismiss = { showForm = false }, onSave = { entry ->
            entries = if (editing == null) listOf(entry) + entries else entries.map { if (it.id == entry.id) entry else it }
            save(context, entries); showForm = false
        })
        if (message.isNotBlank()) AlertDialog(onDismissRequest = { message = "" }, confirmButton = { TextButton(onClick = { message = "" }) { Text("Tamam") } }, text = { Text(message) })
    }
}


private data class MarketRate(val code: String, val name: String, val tryValue: Double)
private data class MarketSnapshot(val date: String, val rates: List<MarketRate>)

private suspend fun fetchReferenceRates(): MarketSnapshot = withContext(Dispatchers.IO) {
    val endpoints = listOf(
        "https://api.frankfurter.dev/v1/latest?base=TRY&symbols=USD,EUR,GBP",
        "https://api.frankfurter.app/latest?from=TRY&to=USD,EUR,GBP"
    )
    var lastError: Exception? = null
    for (endpoint in endpoints) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 15000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "SUAT-Finans-Android/4.1")
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) throw IllegalStateException("HTTP $status: ${body.take(180)}")
            val json = JSONObject(body)
            val rates = json.optJSONObject("rates") ?: throw IllegalStateException("Servis yanıtında rates alanı yok.")
            val names = mapOf("USD" to "Amerikan Doları", "EUR" to "Euro", "GBP" to "İngiliz Sterlini")
            val values = listOf("USD", "EUR", "GBP").mapNotNull { code ->
                val foreignPerTry = rates.optDouble(code, 0.0)
                if (foreignPerTry > 0.0 && foreignPerTry.isFinite()) MarketRate(code, names[code] ?: code, 1.0 / foreignPerTry) else null
            }
            if (values.size != 3) throw IllegalStateException("Servis USD/EUR/GBP kurlarının tamamını döndürmedi.")
            return@withContext MarketSnapshot(json.optString("date", ""), values)
        } catch (e: Exception) {
            lastError = e
        } finally {
            connection?.disconnect()
        }
    }
    throw IllegalStateException("Kur kaynaklarının ikisi de başarısız. ${lastError?.javaClass?.simpleName}: ${lastError?.message ?: "Bilinmeyen hata"}", lastError)
}

@Composable
private fun MarketPage(modifier: Modifier = Modifier) {
    var snapshot by remember { mutableStateOf<MarketSnapshot?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf("Döviz") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        loading = true
        try { snapshot = fetchReferenceRates(); error = "" }
        catch (e: Exception) { error = e.message ?: "Kur servisine ulaşılamıyor. İnternet bağlantınızı kontrol edip yenileyin." }
        finally { loading = false }
    }

    LazyColumn(modifier.fillMaxSize().background(pale).padding(horizontal = 16.dp), contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("PİYASA TAKİP", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = ink)
                    Text("Döviz referans kurları", fontSize = 11.sp, color = muted)
                }
                IconButton(onClick = { scope.launch {
                    loading = true
                    try { snapshot = fetchReferenceRates(); error = "" }
                    catch (e: Exception) { error = e.message ?: "Kur verisi alınamadı. Daha sonra tekrar deneyin." }
                    finally { loading = false }
                } }) { Icon(Icons.Default.Refresh, contentDescription = "Kurları yenile", tint = teal) }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Genel", "Döviz", "Altın", "Kripto", "Emtia", "Favoriler").forEach { tab ->
                    FilterChip(selected = selected == tab, onClick = { selected = tab }, label = { Text(tab) })
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("VERİ KAYNAĞI", color = teal, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    Text("Frankfurter · ECB referans kuru", color = ink, fontWeight = FontWeight.SemiBold)
                    Text("Bunlar anlık serbest piyasa alış/satış fiyatı değildir; günlük referans kurudur. Gün içi değişim yüzdesi ve banka makası sunulmaz.", color = muted, fontSize = 11.sp)
                    Text("Veri tarihi: ${snapshot?.date ?: "Henüz alınmadı"}", color = muted, fontSize = 11.sp)
                }
            }
        }
        if (selected == "Döviz" || selected == "Genel" || selected == "Favoriler") {
            if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = teal) }
            if (error.isNotBlank()) item { Text(error, color = red, fontSize = 12.sp) }
            items(snapshot?.rates ?: emptyList()) { rate ->
                Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(18.dp)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF20314A)) {
                            Text(rate.code, Modifier.padding(horizontal = 12.dp, vertical = 10.dp), color = teal, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(rate.name, color = ink, fontWeight = FontWeight.SemiBold)
                            Text("1 ${rate.code} / TRY", color = muted, fontSize = 11.sp)
                        }
                        Text(money(rate.tryValue), color = ink, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("$selected takibi", color = ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("Bu kategori için doğrulanmış veri sağlayıcısı henüz bağlanmadı. Yanlış veya örnek fiyat gösterilmez.", color = muted, fontSize = 12.sp)
                    }
                }
            }
        }
        item { Text("Bu ekran yatırım tavsiyesi vermez. Veri sağlayıcısının yayın takvimine bağlıdır.", color = muted, fontSize = 10.sp) }
    }
}

@Composable
private fun PinSetupScreen(onSave: (String) -> Unit) {
    var pin by remember { mutableStateOf("") }; var confirm by remember { mutableStateOf("") }; var error by remember { mutableStateOf("") }
    AuthPanel(title = "İlk Kurulum", subtitle = "SUAT Finans için 6 haneli PIN belirleyin.") {
        OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(6) }, label = { Text("6 haneli PIN") }, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), singleLine = true)
        OutlinedTextField(confirm, { confirm = it.filter(Char::isDigit).take(6) }, label = { Text("PIN tekrar") }, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), singleLine = true)
        if (error.isNotBlank()) Text(error, color = red)
        Button(onClick = { if (pin.length == 6 && pin == confirm) onSave(pin) else error = "PIN'ler aynı olmalı ve 6 rakam içermeli." }, modifier = Modifier.fillMaxWidth()) { Text("PIN oluştur ve devam et") }
    }
}

@Composable
private fun LockScreen(value: String, onValue: (String) -> Unit, onUnlock: (String) -> Unit, biometric: Boolean, onBiometric: () -> Unit, error: String) {
    AuthPanel(title = "Güvenli Giriş", subtitle = "SUAT FİNANS · SSA PREMIUM") {
        Icon(Icons.Default.Lock, null, tint = teal, modifier = Modifier.size(38.dp))
        Text("PIN Kodunu Girin", fontSize = 19.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(value, { onValue(it.filter(Char::isDigit).take(8)) }, label = { Text("PIN kodu") }, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), singleLine = true)
        Button(onClick = { onUnlock(value) }, modifier = Modifier.fillMaxWidth(), enabled = value.length in 4..8) { Text("Kilidi Aç") }
        if (biometric) OutlinedButton(onClick = onBiometric, modifier = Modifier.fillMaxWidth()) { Text("◉  Biyometrik ile Giriş") }
        if (error.isNotBlank()) Text(error, color = red)
    }
}

@Composable
private fun AuthPanel(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF080D1B), Color(0xFF11152F), Color(0xFF061B2A)))).padding(24.dp), contentAlignment = Alignment.Center) {
        Card(colors = CardDefaults.cardColors(containerColor = panel.copy(alpha = .96f)), shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp), content = {
                Text("SSA", fontSize = 42.sp, fontWeight = FontWeight.Black, color = teal)
                Text("SUAT FİNANS 4.0", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = ink)
                Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ink)
                Text(subtitle, color = muted, fontSize = 12.sp)
                content()
            })
        }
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
    val upcoming = planned.filter { (daysBetween(it.dueDate) ?: Int.MAX_VALUE) >= 0 }.sortedBy { parseDate(it.dueDate) }
    val overdue = planned.filter { (daysBetween(it.dueDate) ?: Int.MAX_VALUE) < 0 }
    val greeting = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 5..11 -> "Günaydın"
        in 12..17 -> "İyi günler"
        else -> "İyi akşamlar"
    }
    val dateLabel = SimpleDateFormat("EEEE, d MMMM", tr).format(Date())
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(tr) else it.toString() }

    LazyColumn(
        modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF080E1D), pale, Color(0xFF0D1728)))
        ),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(greeting + ",", color = muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text("Finansal kontrol sende.", color = ink, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                    Text(dateLabel, color = muted, fontSize = 11.sp)
                }
                Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF172B40), border = androidx.compose.foundation.BorderStroke(1.dp, teal.copy(alpha = .25f))) {
                    Text("SSA", Modifier.padding(horizontal = 15.dp, vertical = 12.dp), color = teal, fontSize = 17.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = navy),
                elevation = CardDefaults.cardElevation(8.dp)
            ) {
                Box(
                    Modifier.fillMaxWidth().background(
                        Brush.linearGradient(listOf(Color(0xFF172B4D), Color(0xFF14536A), Color(0xFF087F83), Color(0xFF123B50)))
                    ).padding(21.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("TOPLAM NET BAKİYE", color = Color.White.copy(.75f), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                                Text("Gerçekleşen finansal durum", color = Color.White.copy(.62f), fontSize = 10.sp)
                            }
                            Surface(color = Color.White.copy(.14f), shape = RoundedCornerShape(50)) {
                                Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Box(Modifier.size(6.dp).background(Color(0xFF7DFFD9), RoundedCornerShape(50)))
                                    Text("ÖZET", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                }
                            }
                        }
                        Text(money(balance), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            Surface(Modifier.weight(1f), color = Color.White.copy(.13f), shape = RoundedCornerShape(16.dp)) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Icon(Icons.Default.ArrowDownward, null, tint = Color(0xFF8BFFE0), modifier = Modifier.size(14.dp))
                                        Text("TOPLAM GELİR", color = Color.White.copy(.72f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Text(money(income), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                                }
                            }
                            Surface(Modifier.weight(1f), color = Color.White.copy(.13f), shape = RoundedCornerShape(16.dp)) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Icon(Icons.Default.ArrowUpward, null, tint = Color(0xFFFFA2B2), modifier = Modifier.size(14.dp))
                                        Text("TOPLAM GİDER", color = Color.White.copy(.72f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Text(money(expense), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                                }
                            }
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
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(Modifier.weight(1f), color = Color(0xFF142A2D), shape = RoundedCornerShape(15.dp)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.CalendarMonth, null, tint = gold, modifier = Modifier.size(18.dp))
                        Column {
                            Text("VADESİ GELEN", color = muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Text("${upcoming.size} işlem", color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Surface(Modifier.weight(1f), color = Color(0xFF301D2B), shape = RoundedCornerShape(15.dp)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.CreditCard, null, tint = red, modifier = Modifier.size(18.dp))
                        Column {
                            Text("GECİKEN", color = muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Text("${overdue.size} işlem", color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = panel)) {
                Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Gelir / gider dengesi", color = ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("Gerçekleşen toplamların karşılaştırması", color = muted, fontSize = 10.sp)
                        }
                        Surface(color = Color(0xFF203B43), shape = RoundedCornerShape(9.dp)) {
                            Text("ANALİZ", Modifier.padding(horizontal = 9.dp, vertical = 6.dp), color = teal, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Gelir", color = muted, fontSize = 11.sp)
                            Text(money(income), color = ink, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                            Box(Modifier.fillMaxWidth().height(9.dp).background(Color(0xFF29334A), RoundedCornerShape(20.dp))) {
                                Box(Modifier.fillMaxWidth((income / maxFlow).toFloat().coerceIn(0f,1f)).fillMaxHeight().background(Brush.horizontalGradient(listOf(Color(0xFF23C6A5), Color(0xFF0A8F91))), RoundedCornerShape(20.dp)))
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Gider", color = muted, fontSize = 11.sp)
                            Text(money(expense), color = ink, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                            Box(Modifier.fillMaxWidth().height(9.dp).background(Color(0xFF29334A), RoundedCornerShape(20.dp))) {
                                Box(Modifier.fillMaxWidth((expense / maxFlow).toFloat().coerceIn(0f,1f)).fillMaxHeight().background(Brush.horizontalGradient(listOf(Color(0xFFFF9B83), red)), RoundedCornerShape(20.dp)))
                            }
                        }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("NAKİT AKIŞI ÖNGÖRÜSÜ", color = ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = .7.sp)
                        Text("Vadesi gelen bekleyen işlemlerin etkisi", color = muted, fontSize = 10.sp)
                    }
                    Icon(Icons.Default.BarChart, null, tint = teal)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf(7, 15, 30, 60, 90).forEach { horizon ->
                        val movement = planned.filter { (daysBetween(it.dueDate) ?: Int.MAX_VALUE) in 0..horizon }.sumOf { if (it.income) it.amount else -it.amount }
                        val projected = balance + movement
                        Card(Modifier.weight(1f), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = panel)) {
                            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 3.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("${horizon}G", color = muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text(if (projected < 0) "−" else "+", color = if (projected < 0) red else teal, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(compactMoney(projected), color = ink, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Vadesi yaklaşanlar", color = ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("Bekleyen tahsilat ve ödemeler", color = muted, fontSize = 10.sp)
                }
                Surface(color = Color(0xFF3A2C1E), shape = RoundedCornerShape(10.dp)) {
                    Text("${upcoming.size} KAYIT", Modifier.padding(horizontal = 9.dp, vertical = 6.dp), color = gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (upcoming.isEmpty()) item {
            DarkPanel { Text("Bekleyen vadeli işlem yok. Yeni gelir veya gider ekleyerek nakit akışını takip edebilirsin.", color = muted, fontSize = 12.sp) }
        }
        items(upcoming.take(5), key = { "due-${it.id}" }) { EntryCard(it, onEdit = { onEdit(it) }, onDelete = null) }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("SON İŞLEMLER", color = ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = .8.sp)
                Text("${entries.size} kayıt", color = muted, fontSize = 10.sp)
            }
        }
        if (entries.isEmpty()) item { DarkPanel { Text("Henüz işlem kaydı yok. + düğmesine dokunarak ilk gelir veya giderini ekleyebilirsin.", color = muted, fontSize = 12.sp) } }
        items(entries.take(5), key = { "recent-${it.id}" }) { EntryCard(it, onEdit = { onEdit(it) }, onDelete = null) }
    }
}

@Composable
private fun PremiumMetric(label: String, value: Double, color: Color, symbol: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = panel), elevation = CardDefaults.cardElevation(2.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(symbol, color = color, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(label, color = muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = .4.sp)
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
private fun CardsPage(entries: List<Entry>, modifier: Modifier = Modifier) {
    val accounts = entries.map { it.account }.filter { it.isNotBlank() }.distinct()
    val totalSpent = entries.filter { !it.income && it.paid && it.account.contains("kart", true) }.sumOf { it.amount }
    LazyColumn(modifier.fillMaxSize().background(pale), contentPadding = PaddingValues(18.dp, 16.dp, 18.dp, 28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("BANKALAR & KARTLAR", color = muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("Finansal hesapların", color = ink, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                Text("Banka hesapları, kart hareketleri ve limit takibi", color = muted, fontSize = 12.sp)
            }
        }
        item {
            Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF172A4D), Color(0xFF26336A), Color(0xFF087F83))), RoundedCornerShape(26.dp)).padding(22.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("SUAT FİNANS · PREMIUM", color = Color.White.copy(.8f), fontSize = 10.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold)
                        Icon(Icons.Default.CreditCard, null, tint = Color.White, modifier = Modifier.size(25.dp))
                    }
                    Text("KART HARCAMALARI", color = Color.White.copy(.72f), fontSize = 10.sp, letterSpacing = 1.5.sp)
                    Text(money(totalSpent), color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Kayıtlı işlemlerdeki gerçekleşen kart giderleri", color = Color.White.copy(.72f), fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(color = Color.White.copy(.14f), shape = RoundedCornerShape(12.dp)) { Text("${accounts.size} HESAP", Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                        Surface(color = Color.White.copy(.14f), shape = RoundedCornerShape(12.dp)) { Text("${entries.count { !it.income && it.account.contains("kart", true) }} KART İŞLEMİ", Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
        item { Text("HESAPLAR", color = muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp) }
        if (accounts.isEmpty()) item { DarkPanel { Text("Henüz hesap tanımlanmamış. İşlem eklerken banka veya kart adını hesap alanına yazdığınızda burada listelenir.", color = muted, fontSize = 12.sp) } }
        items(accounts) { account ->
            val accountIncome = entries.filter { it.account == account && it.income && it.paid }.sumOf { it.amount }
            val accountExpense = entries.filter { it.account == account && !it.income && it.paid }.sumOf { it.amount }
            val isCard = account.contains("kart", true)
            Box(Modifier.fillMaxWidth().background(Brush.linearGradient(if (isCard) listOf(Color(0xFF281B49), Color(0xFF173B56), Color(0xFF0E5B61)) else listOf(Color(0xFF202B45), Color(0xFF263D5A), Color(0xFF174E59))), RoundedCornerShape(22.dp)).padding(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (isCard) "KREDİ KARTI" else "BANKA / NAKİT HESABI", color = Color.White.copy(.72f), fontSize = 9.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold)
                        Icon(if (isCard) Icons.Default.CreditCard else Icons.Default.Home, null, tint = Color.White)
                    }
                    Text(account, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text(money(accountIncome - accountExpense), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Giriş  ${money(accountIncome)}", color = Color.White.copy(.78f), fontSize = 10.sp)
                        Text("Çıkış  ${money(accountExpense)}", color = Color.White.copy(.78f), fontSize = 10.sp)
                    }
                }
            }
        }
        item { Text("Bilgi: Banka limitleri otomatik alınmaz. Bankanın gösterdiği limit bilgisi için kart limit mutabakatı ayrıca tanımlanmalıdır.", color = muted, fontSize = 11.sp) }
    }
}

@Composable
private fun DarkPanel(content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), content = content)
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
    Card(colors = CardDefaults.cardColors(containerColor = panel)) { Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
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
    var showDatePicker by remember { mutableStateOf(false) }
    var typeChosen by remember(existing) { mutableStateOf(existing != null) }

    if (existing == null && !typeChosen) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Yeni işlem") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Hangi işlem türünü eklemek istiyorsunuz?")
                    Button(
                        onClick = { income = true; typeChosen = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = teal, contentColor = navy)
                    ) {
                        Icon(Icons.Filled.ArrowDownward, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("GELİR EKLE")
                    }
                    Button(
                        onClick = { income = false; typeChosen = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB84B67))
                    ) {
                        Icon(Icons.Filled.ArrowUpward, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("GİDER EKLE")
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } }
        )
    } else {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (existing == null) "Yeni işlem" else "İşlemi düzenle") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("İşlem türü:", color = Color.Gray)
                FilterChip(selected = income, onClick = { income = true }, label = { Text("Gelir") })
                FilterChip(selected = !income, onClick = { income = false }, label = { Text("Gider") })
            }
            OutlinedTextField(title, { title = it }, label = { Text("Açıklama") }, singleLine = true)
            OutlinedTextField(amount, { amount = it }, label = { Text("Tutar (₺)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
            OutlinedTextField(
                value = date,
                onValueChange = {},
                readOnly = true,
                label = { Text("İşlem tarihi") },
                trailingIcon = {
                    IconButton(onClick = { showDatePicker = true }) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = "Tarih seç")
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            if (showDatePicker) {
                val pickerState = rememberDatePickerState(initialSelectedDateMillis = datePickerMillis(date))
                DatePickerDialog(
                    onDismissRequest = { showDatePicker = false },
                    confirmButton = {
                        TextButton(onClick = {
                            pickerState.selectedDateMillis?.let { date = dateFromPickerMillis(it) }
                            showDatePicker = false
                        }) { Text("Tarihi seç") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDatePicker = false }) { Text("Vazgeç") }
                    }
                ) { DatePicker(state = pickerState) }
            }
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
            Card(colors = CardDefaults.cardColors(containerColor = panel)) { Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(month, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Gelir", color = teal); Text(money(inc), color = teal, fontWeight = FontWeight.SemiBold) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Gider", color = red); Text(money(exp), color = red, fontWeight = FontWeight.SemiBold) }
                HorizontalDivider(color = Color(0xFF29334A))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Net", fontWeight = FontWeight.Bold); Text(money(inc-exp), color = if (inc-exp < 0) red else teal, fontWeight = FontWeight.Bold) }
            } }
        }
        if (months.isEmpty()) item { Text("Rapor oluşturmak için işlem ekleyin.", color = Color.Gray) }
        item { Text("Kategori dağılımı · Gider", fontWeight = FontWeight.Bold, fontSize = 18.sp) }
        val cats = entries.filter { !it.income && it.paid }.groupBy { it.category }.mapValues { it.value.sumOf { e -> e.amount } }.toList().sortedByDescending { it.second }
        items(cats) { (name, total) -> Card(colors = CardDefaults.cardColors(containerColor = panel)) { Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) { Text(name); Text(money(total), fontWeight = FontWeight.SemiBold) } } }
    }
}

@Composable
private fun SettingsPage(pinEnabled: Boolean, biometricEnabled: Boolean, biometricAvailable: Boolean, onSetPin: (String) -> Unit, onBiometricChange: (Boolean) -> Unit, onExport: () -> Unit, onBackup: () -> Unit, onRestore: () -> Unit, modifier: Modifier = Modifier) {
    var newPin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    LazyColumn(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Ayarlar ve veri güvenliği", fontWeight = FontWeight.Bold, fontSize = 20.sp) }
        item { Card(colors = CardDefaults.cardColors(containerColor = panel)) { Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("PIN kilidi", fontWeight = FontWeight.Bold)
            Text(if (pinEnabled) "PIN koruması açık." else "PIN koruması kapalı.", color = Color.Gray)
            OutlinedTextField(newPin, { newPin = it.filter(Char::isDigit).take(6) }, label = { Text("Yeni PIN (6 rakam)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), singleLine = true)
            OutlinedTextField(confirm, { confirm = it.filter(Char::isDigit).take(6) }, label = { Text("PIN tekrar") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), singleLine = true)
            if (error.isNotBlank()) Text(error, color = red)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { if (newPin.length == 6 && newPin == confirm) { onSetPin(newPin); newPin = ""; confirm = ""; error = "" } else error = "PIN 6 rakam olmalı ve eşleşmeli." }) { Text("PIN kaydet") }
                OutlinedButton(onClick = { onSetPin(""); newPin = ""; confirm = "" }) { Text("PIN kaldır") }
            }
        } } }
        item { Card(colors = CardDefaults.cardColors(containerColor = panel)) { Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Biyometrik giriş", fontWeight = FontWeight.Bold)
            Text(if (biometricAvailable) "Cihaz biyometrik doğrulamayı destekliyor." else "Bu cihazda uygun biyometrik doğrulama kullanılamıyor.", color = muted, fontSize = 12.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Parmak izi / yüz tanıma"); Switch(checked = biometricEnabled, onCheckedChange = onBiometricChange, enabled = biometricAvailable && pinEnabled) }
            Text("Biyometri kapalıysa 6 haneli PIN ile giriş yapabilirsiniz.", color = muted, fontSize = 11.sp)
        } } }
        item { Card(colors = CardDefaults.cardColors(containerColor = panel)) { Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
    fun q(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
    val out = StringBuilder("\uFEFFTarih;Açıklama;Tür;Kategori;Hesap;Tutar;Vade;Durum\r\n")
    entries.forEach { e ->
        out.append(
            listOf(
                q(e.date), q(e.title), q(if (e.income) "Gelir" else "Gider"),
                q(e.category), q(e.account), e.amount.toString().replace('.', ','),
                q(e.dueDate), q(if (e.paid) "Tamamlandı" else "Bekliyor")
            ).joinToString(";")
        ).append("\r\n")
    }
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