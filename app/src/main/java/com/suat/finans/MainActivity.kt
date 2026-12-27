package com.suat.finans

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import android.os.Bundle
import android.os.Environment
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.ChevronRight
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Density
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
import com.google.firebase.auth.FirebaseAuth

private fun checkAndDownloadUpdate(context: Context, onMessage: (String) -> Unit) {
    Thread {
        fun report(message: String) {
            android.os.Handler(android.os.Looper.getMainLooper()).post { onMessage(message) }
        }
        try {
            val prefs = context.getSharedPreferences("finanscim_update", Context.MODE_PRIVATE)
            val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val previousId = prefs.getLong("download_id", -1L)
            if (previousId > 0L) {
                val query = DownloadManager.Query().setFilterById(previousId)
                manager.query(query).use { cursor ->
                    if (cursor.moveToFirst()) {
                        when (cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                            DownloadManager.STATUS_SUCCESSFUL -> {
                                val apkUri = manager.getUriForDownloadedFile(previousId)
                                    ?: throw IllegalStateException("İndirilen APK dosyasına erişilemiyor.")
                                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(apkUri, "application/vnd.android.package-archive")
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(installIntent)
                                report("İndirme tamamlandı. Android kurulum ekranını açtı; Güncelle seçeneğine dokun.")
                                return@Thread
                            }
                            DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PENDING, DownloadManager.STATUS_PAUSED -> {
                                report("Güncelleme hâlâ indiriliyor. İndirme bitince bu düğmeye tekrar bas; kurulum ekranını açacağım.")
                                return@Thread
                            }
                        }
                    }
                }
            }
            val connection = (URL("https://api.github.com/repos/aslanaslanbey530-commits/SUAT-Kisisel-Finan/releases/latest").openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000; readTimeout = 15000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "FINANSCIM-Android")
            }
            val body = try { connection.inputStream.bufferedReader().use { it.readText() } } finally { connection.disconnect() }
            val release = JSONObject(body)
            val assets = release.optJSONArray("assets") ?: JSONArray()
            val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
                .firstOrNull { it.optString("name").endsWith(".apk", true) }
                ?: throw IllegalStateException("Yayınlanan sürümde APK dosyası bulunamadı.")
            val url = apk.optString("browser_download_url")
            if (!url.startsWith("https://")) throw IllegalStateException("Güvenli indirme bağlantısı bulunamadı.")
            val request = DownloadManager.Request(Uri.parse(url))
                .setTitle("FİNANSÇIM güncellemesi")
                .setDescription("İndirme bitince FİNANSÇIM'a dönüp Güncellemeyi kontrol et düğmesine tekrar bas.")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "FINANSCIM-guncelleme.apk")
            val id = manager.enqueue(request)
            prefs.edit().putLong("download_id", id).apply()
            report("Yeni sürüm indiriliyor. İndirme tamamlanınca uygulamaya dön ve Güncellemeyi kontrol et düğmesine tekrar bas; kurulum ekranı açılacak.")
        } catch (e: Exception) {
            report("Güncelleme işlemi başlatılamadı: ${e.message ?: "Bağlantıyı kontrol et."}")
        }
    }.start()
}

private data class Entry(
    val id: Long, val title: String, val amount: Double, val income: Boolean,
    val date: String, val category: String = "Diğer", val account: String = "Nakit",
    val dueDate: String = "", val paid: Boolean = true,
    val installmentCount: Int = 1, val installmentMonthly: Double = 0.0
)

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AuthGate { FinanceApp() } }
    }
}

private data class FinancePalette(val id:String,val title:String,val navy:Color,val teal:Color,val red:Color,val pale:Color,val gold:Color,val ink:Color,val panel:Color,val muted:Color)
private val financePalettes = listOf(
    FinancePalette("gold","SSA Premium Gold",Color(0xFF090E1B),Color(0xFF20D6C2),Color(0xFFFF718B),Color(0xFF090E1B),Color(0xFFFFC66D),Color(0xFFF1F5FF),Color(0xFF151D31),Color(0xFF8995AD)),
    FinancePalette("blue","Gece Mavisi",Color(0xFF071426),Color(0xFF58A6FF),Color(0xFFFF718B),Color(0xFF071426),Color(0xFF8CC8FF),Color(0xFFEAF3FF),Color(0xFF102744),Color(0xFF91A9C5)),
    FinancePalette("turquoise","Antrasit Turkuaz",Color(0xFF10191D),Color(0xFF32D6C2),Color(0xFFFF7585),Color(0xFF10191D),Color(0xFF77E6D7),Color(0xFFEAF7F5),Color(0xFF1C2B30),Color(0xFF91AAA8)),
    FinancePalette("silver","Platin Gümüş",Color(0xFF171B24),Color(0xFFB8C7D9),Color(0xFFFF8292),Color(0xFF171B24),Color(0xFFE0E7EF),Color(0xFFF4F6FA),Color(0xFF272F3C),Color(0xFFA5AFBD)),
    FinancePalette("light","Açık Modern",Color(0xFFF2F5FA),Color(0xFF087F8C),Color(0xFFCB4059),Color(0xFFF2F5FA),Color(0xFF9A6A16),Color(0xFF172235),Color(0xFFFFFFFF),Color(0xFF64748B))
)
private var activePalette by mutableStateOf(financePalettes.first())
private val navy get() = activePalette.navy
private val teal get() = activePalette.teal
private val red get() = activePalette.red
private val pale get() = activePalette.pale
private val gold get() = activePalette.gold
private val ink get() = activePalette.ink
private val panel get() = activePalette.panel
private val muted get() = activePalette.muted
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
private fun daysBetween(date: String): Int? {
    val parsed = parseDate(date) ?: return null
    val target = Calendar.getInstance().apply {
        time = parsed
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    val current = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    return ((target.timeInMillis - current.timeInMillis) / 86400000L).toInt()
}

private fun financeTestEntries(): List<Entry> {
    val categories = listOf("Maaş","Faiz","Kira","Ek Gelir","Market","Fatura","Ulaşım","Sağlık","Eğitim","Kredi","Sigorta","Yeme İçme")
    val accounts = listOf("Nakit","Ziraat Bankası · Vadesiz","İş Bankası · Vadesiz","Garanti BBVA · Kredi Kartı","Yapı Kredi · Kredi Kartı","Akbank · KMH")
    val incomeTitles = listOf("Maaş tahsilatı","Faiz geliri","Kira geliri","Ek gelir tahsilatı")
    val expenseTitles = listOf("Market alışverişi","Elektrik faturası","Akaryakıt","Kredi taksiti","Restoran harcaması","Sağlık harcaması","Sigorta ödemesi")
    val todayCal = Calendar.getInstance()
    return (0 until 200).map { i ->
        val isIncome = i % 5 == 0 || i % 11 == 0
        val category = if (isIncome) listOf("Maaş","Faiz","Kira","Ek Gelir")[i % 4] else categories[4 + (i % 8)]
        val account = accounts[i % accounts.size]
        val amount = if (isIncome) 8500.0 + ((i * 137) % 52000) else 180.0 + ((i * 83) % 12800)
        val dateCal = (todayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -(i % 180)) }
        val date = SimpleDateFormat("dd.MM.yyyy", tr).format(dateCal.time)
        val paid = i % 9 != 0
        val dueCal = (dateCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 7 + (i % 20)) }
        val due = if (paid) "" else SimpleDateFormat("dd.MM.yyyy", tr).format(dueCal.time)
        Entry(
            System.currentTimeMillis() + i,
            "[TEST] " + if (isIncome) incomeTitles[i % incomeTitles.size] else expenseTitles[i % expenseTitles.size],
            amount, isIncome, date, category, account, due, paid,
            if (!isIncome && account.contains("Kredi Kartı") && amount >= 1000 && i % 3 == 0) 3 else 1,
            if (!isIncome && account.contains("Kredi Kartı") && amount >= 1000 && i % 3 == 0) amount / 3 else 0.0
        )
    }
}

private fun load(context: Context, uid: String): List<Entry> {
    val raw = context.getSharedPreferences("suat_finans_$uid", Context.MODE_PRIVATE).getString("entries", "[]") ?: "[]"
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

private fun save(context: Context, entries: List<Entry>, uid: String) {
    val a = JSONArray()
    entries.forEach { e -> a.put(JSONObject().put("id", e.id).put("title", e.title).put("amount", e.amount)
        .put("income", e.income).put("date", e.date).put("category", e.category).put("account", e.account)
        .put("dueDate", e.dueDate).put("paid", e.paid).put("planned", !e.paid)
        .put("installmentCount", e.installmentCount).put("installmentMonthly", e.installmentMonthly)) }
    context.getSharedPreferences("suat_finans_$uid", Context.MODE_PRIVATE).edit().putString("entries", a.toString()).apply()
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


@Composable
private fun AuthGate(content: @Composable () -> Unit) {
    val auth = remember { FirebaseAuth.getInstance() }
    var user by remember { mutableStateOf(auth.currentUser) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf("") }
    var registering by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        auth.currentUser?.reload()?.addOnCompleteListener {
            user = auth.currentUser?.takeIf { u -> u.isEmailVerified }
            if (auth.currentUser != null && user == null) auth.signOut()
        }
    }
    if (user != null && auth.currentUser?.isEmailVerified == true) { content(); return }
    MaterialTheme(colorScheme = darkColorScheme(primary = teal, secondary = gold, background = pale, surface = panel, onBackground = ink, onSurface = ink)) {
        Column(Modifier.fillMaxSize().background(navy).padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("FİNANSÇIM", color = teal, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(8.dp))
            Text(if (registering) "Yeni kullanıcı kaydı" else "Güvenli hesap girişi", color = ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(18.dp))
            if (registering) OutlinedTextField(fullName, { fullName = it }, label = { Text("Ad soyad") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(email, { email = it.trim() }, label = { Text("E-posta") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(password, { password = it }, label = { Text("Şifre (en az 6 karakter)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
            if (registering) OutlinedTextField(confirm, { confirm = it }, label = { Text("Şifre tekrar") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            Button(enabled = !busy && email.contains("@") && password.length >= 6 && (!registering || (confirm == password && fullName.isNotBlank())), onClick = {
                busy = true; message = ""
                if (registering) {
                    auth.createUserWithEmailAndPassword(email, password).addOnSuccessListener { result ->
                        val profile = com.google.firebase.auth.UserProfileChangeRequest.Builder().setDisplayName(fullName.trim()).build()
                        result.user?.updateProfile(profile)?.addOnCompleteListener {
                            result.user?.sendEmailVerification()?.addOnCompleteListener { task ->
                                busy = false
                                message = if (task.isSuccessful) "Hesap oluşturuldu. E-posta bağlantısını doğrula, ardından giriş yap." else "Doğrulama e-postası gönderilemedi: ${task.exception?.localizedMessage}"
                                auth.signOut()
                            }
                        } ?: run { busy = false; message = "Kullanıcı bilgisi alınamadı."; auth.signOut() }
                    }.addOnFailureListener { busy = false; message = it.localizedMessage ?: "Kayıt başarısız." }
                } else {
                    auth.signInWithEmailAndPassword(email, password).addOnSuccessListener { result ->
                        result.user?.reload()?.addOnCompleteListener {
                            busy = false
                            val current = auth.currentUser
                            if (current?.isEmailVerified == true) { user = current; message = "" }
                            else { auth.signOut(); message = "E-posta henüz doğrulanmamış. Gelen kutunu kontrol et." }
                        } ?: run { busy = false; message = "Hesap doğrulanamadı."; auth.signOut() }
                    }.addOnFailureListener { busy = false; message = it.localizedMessage ?: "Giriş başarısız." }
                }
            }, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "İşleniyor..." else if (registering) "Hesap oluştur" else "Giriş yap") }
            TextButton(onClick = { registering = !registering; message = ""; password = ""; confirm = "" }) { Text(if (registering) "Zaten hesabım var – giriş yap" else "Yeni kullanıcı kaydı oluştur") }
            TextButton(enabled = !busy && email.contains("@"), onClick = {
                busy = true
                auth.sendPasswordResetEmail(email).addOnCompleteListener { task ->
                    busy = false
                    message = if (task.isSuccessful) "Şifre yenileme bağlantısı e-postana gönderildi." else task.exception?.localizedMessage ?: "İşlem başarısız."
                }
            }) { Text("Şifremi unuttum") }
            if (message.isNotBlank()) { Spacer(Modifier.height(10.dp)); Text(message, color = gold, fontSize = 13.sp) }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FinanceApp() {
    val context = LocalContext.current
    val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
    var entries by remember(uid) { mutableStateOf(load(context, uid)) }
    var page by remember { mutableIntStateOf(0) }
    val prefs = context.getSharedPreferences("suat_finans_$uid", Context.MODE_PRIVATE)
    val savedTheme = prefs.getString("theme_id", "gold") ?: "gold"
    activePalette = financePalettes.firstOrNull { it.id == savedTheme } ?: financePalettes.first()
    var selectedTheme by remember(uid) { mutableStateOf(activePalette.id) }
    var fontScale by remember { mutableFloatStateOf(prefs.getFloat("font_scale", 1.15f)) }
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
        val info = BiometricPrompt.PromptInfo.Builder().setTitle("FİNANSÇIM güvenli giriş")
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
        if (uri != null) try { val restored = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }; if (restored != null) { val list = parseBackup(restored); entries = list; save(context, list, uid); message = "Yedek geri yüklendi." } } catch (_: Exception) { message = "Yedek dosyası okunamadı." }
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
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
        Scaffold(containerColor = navy,
            topBar = { TopAppBar(colors = TopAppBarDefaults.topAppBarColors(containerColor = navy, titleContentColor = ink), title = { Column { Text("FİNANSÇIM", fontWeight = FontWeight.ExtraBold, letterSpacing = 1.8.sp, color = ink); Text("SSA PREMIUM FINANCE", fontSize = 10.sp, color = muted, letterSpacing = 1.5.sp) } }) },
            bottomBar = {
                val navItems = listOf(
                    Triple(0, Icons.Default.Home, "Özet"),
                    Triple(10, Icons.Default.CalendarMonth, "Nakit Akış"),
                    Triple(1, Icons.Default.ReceiptLong, "İşlemler"),
                    Triple(9, Icons.Default.CalendarMonth, "Nakit Akış"),
                    Triple(2, Icons.Default.BarChart, "Raporlar"),
                    Triple(3, Icons.Default.CreditCard, "Kartlar"),
                    Triple(4, Icons.Default.Settings, "Ayarlar"),
                    Triple(5, Icons.Default.CurrencyExchange, "Piyasa"),
                    Triple(6, Icons.Default.AccountBalance, "Banka"),
                    Triple(7, Icons.Default.FileUpload, "Findeks"),
                    Triple(8, Icons.Default.FileDownload, "Demo 200")
                )
                Surface(color = Color(0xFF11182A), tonalElevation = 8.dp) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 5.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        navItems.forEach { (index, icon, label) ->
                            val selected = page == index
                            Surface(
                                onClick = { page = index },
                                color = if (selected) Color(0xFF263F83) else Color.Transparent,
                                shape = RoundedCornerShape(18.dp)
                            ) {
                                Column(
                                    Modifier.width(76.dp).height(58.dp).padding(horizontal = 3.dp, vertical = 5.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(icon, contentDescription = label, tint = if (selected) Color.White else Color(0xFFB8C2D6), modifier = Modifier.size(23.dp))
                                    Spacer(Modifier.height(3.dp))
                                    Text(label, color = if (selected) Color.White else Color(0xFFB8C2D6), fontSize = 10.sp, maxLines = 1, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                                }
                            }
                        }
                    }
                }
            },
            floatingActionButton = { if (page <= 1) FloatingActionButton(onClick = { editing = null; showForm = true }, containerColor = teal, contentColor = navy, shape = RoundedCornerShape(18.dp)) { Icon(Icons.Default.Add, "İşlem ekle") } }
        ) { padding ->
            when (page) {
                0 -> Dashboard(entries, Modifier.padding(padding), onEdit = { editing = it; showForm = true }, onNavigate = { page = it })
                1 -> Transactions(entries, Modifier.padding(padding), onEdit = { editing = it; showForm = true }, onDelete = { e -> entries = entries.filterNot { it.id == e.id }; save(context, entries, uid) }, onDemoClick = { page = 8 })
                2 -> Reports(entries, Modifier.padding(padding))
                3 -> CardsPage(entries, Modifier.padding(padding))
                4 -> SettingsPage(pinEnabled, biometricEnabled, biometricAvailable, fontScale = fontScale, selectedTheme = selectedTheme, onThemeChange = { id -> financePalettes.firstOrNull { it.id == id }?.let { activePalette = it; selectedTheme = id; prefs.edit().putString("theme_id", id).apply() } }, onFontScaleChange = { scale -> fontScale = scale; prefs.edit().putFloat("font_scale", scale).apply() }, onSetPin = { newPin ->
                    storePin(context, newPin); pinEnabled = newPin.isNotBlank(); context.getSharedPreferences("suat_finans", 0).edit().putBoolean("security_setup_done", true).apply(); message = if (newPin.isBlank()) "PIN kilidi kapatıldı." else "PIN güvenli şekilde kaydedildi."
                }, onBiometricChange = { enabled -> biometricEnabled = enabled; context.getSharedPreferences("suat_finans", 0).edit().putBoolean("biometric_enabled", enabled).apply() }, onExport = { exportCsv.launch("suat-finans-rapor.csv") }, onBackup = { backup.launch("suat-finans-yedek.json") }, onRestore = { restore.launch(arrayOf("application/json", "text/json", "*/*")) }, onUpdate = { checkAndDownloadUpdate(context) { message = it } }, onLoadDemo = { val samples = financeTestEntries(); entries = (entries.filterNot { it.title.startsWith("[TEST]") } + samples).sortedByDescending { it.id }; save(context, entries, uid); message = "200 test işlemi eklendi. Gerçek kayıtlar korunmuştur." }, onClearDemo = { entries = entries.filterNot { it.title.startsWith("[TEST]") }; save(context, entries, uid); message = "Test işlemleri kaldırıldı. Gerçek kayıtlar korundu." }, modifier = Modifier.padding(padding))
                5 -> MarketPage(Modifier.padding(padding))
                6 -> BankFinancePage(context, uid, Modifier.padding(padding))
                7 -> FindeksScreen(context, uid, Modifier.padding(padding))
                8 -> DemoTransactionsPage(Modifier.padding(padding))
                9 -> CashFlowForecastPage(entries, context, uid, Modifier.padding(padding))
                10 -> TreasuryCashFlowPage(context, uid, Modifier.padding(padding))
            }
        }
        }
        if (showForm) EntryDialog(editing, categories = (listOf("Maaş", "Kira", "Kredi", "Fatura", "Market", "Ulaşım", "Sağlık", "Eğitim", "Diğer") + entries.map { it.category }).distinct(), accounts = (listOf("Nakit", "Banka", "Kredi Kartı") + entries.map { it.account }).distinct(), onDismiss = { showForm = false }, onSave = { entry ->
            entries = if (editing == null) listOf(entry) + entries else entries.map { if (it.id == entry.id) entry else it }
            save(context, entries, uid); showForm = false
        })
        if (message.isNotBlank()) AlertDialog(onDismissRequest = { message = "" }, confirmButton = { TextButton(onClick = { message = "" }) { Text("Tamam") } }, text = { Text(message) })
    }
}


private data class MarketAsset(val symbol: String, val name: String, val priceTry: Double, val unit: String)
private data class MarketRate(val code: String, val name: String, val tryValue: Double)
private data class MarketSnapshot(val date: String, val rates: List<MarketRate>)

private suspend fun fetchTcmbRates(): MarketSnapshot = withContext(Dispatchers.IO) {
    val connection = (URL("https://www.tcmb.gov.tr/kurlar/today.xml").openConnection() as HttpURLConnection).apply {
        connectTimeout = 15000
        readTimeout = 15000
        requestMethod = "GET"
        setRequestProperty("Accept", "application/xml,text/xml")
        setRequestProperty("User-Agent", "SUAT-Finans-Android/5.0")
    }
    try {
        val status = connection.responseCode
        if (status !in 200..299) throw IllegalStateException("TCMB HTTP $status")
        val parser = Xml.newPullParser()
        parser.setInput(connection.inputStream, "UTF-8")
        val supportedCurrencies = linkedMapOf(
            "USD" to "Amerikan Doları", "EUR" to "Euro", "GBP" to "İngiliz Sterlini",
            "CHF" to "İsviçre Frangı", "CAD" to "Kanada Doları", "AUD" to "Avustralya Doları",
            "JPY" to "Japon Yeni", "SAR" to "Suudi Arabistan Riyali", "CNY" to "Çin Yuanı",
            "RUB" to "Rus Rublesi"
        )
        val values = mutableMapOf<String, Double>()
        var date = ""
        var currentCode = ""
        var currentUnit = 1.0
        var currentTag = ""
        var event = parser.eventType
        while (event != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
            when (event) {
                org.xmlpull.v1.XmlPullParser.START_TAG -> {
                    currentTag = parser.name
                    if (parser.name == "Tarih_Date") date = parser.getAttributeValue(null, "Tarih") ?: ""
                    if (parser.name == "Currency") {
                        currentCode = parser.getAttributeValue(null, "CurrencyCode") ?: ""
                        currentUnit = parser.getAttributeValue(null, "Unit")?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 1.0
                    }
                }
                org.xmlpull.v1.XmlPullParser.TEXT -> {
                    if (currentTag == "ForexSelling" && currentCode in supportedCurrencies.keys) {
                        parser.text.trim().replace(",", ".").toDoubleOrNull()
                            ?.let { it / currentUnit }?.takeIf { it > 0.0 && it.isFinite() }?.let { values[currentCode] = it }
                    }
                }
                org.xmlpull.v1.XmlPullParser.END_TAG -> {
                    if (parser.name == "Currency") currentCode = ""
                    currentTag = ""
                }
            }
            event = parser.next()
        }
        val rates = supportedCurrencies.mapNotNull { (code, name) ->
            values[code]?.let { MarketRate(code, name, it) }
        }
        if (rates.size < 10) throw IllegalStateException("TCMB 10 döviz satış kurunun tamamını sağlamadı; alınan: ${rates.size}/10")
        MarketSnapshot(date, rates)
    } finally { connection.disconnect() }
}

private suspend fun fetchLiveAssets(): List<MarketAsset> = withContext(Dispatchers.IO) {
    fun json(url: String): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 12000; c.readTimeout = 12000
            c.setRequestProperty("Accept", "application/json")
            val status = c.responseCode
            val body = (if (status in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) throw IllegalStateException("HTTP $status")
            return JSONObject(body)
        } finally { c.disconnect() }
    }
    val tcmb = fetchTcmbRates()
    val usdTry = tcmb.rates.first { it.code == "USD" }.tryValue
    val xauUsd = json("https://api.gold-api.com/price/XAU").optDouble("price", 0.0)
    if (xauUsd <= 0.0) throw IllegalStateException("Altın fiyatı alınamadı")
    val crypto = json("https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,ethereum,solana&vs_currencies=try")
    val result = mutableListOf(MarketAsset("XAU/GRAM", "24 ayar teorik gram altın", xauUsd * usdTry / 31.1034768, "TL / gram"))
    listOf(Triple("bitcoin", "BTC", "Bitcoin"), Triple("ethereum", "ETH", "Ethereum"), Triple("solana", "SOL", "Solana")).forEach { (id, symbol, name) ->
        val v = crypto.optJSONObject(id)?.optDouble("try", 0.0) ?: 0.0
        if (v > 0) result.add(MarketAsset(symbol, name, v, "TL"))
    }
    result
}

private suspend fun fetchReferenceRates(): MarketSnapshot = fetchTcmbRates()

@Composable
private fun MarketPage(modifier: Modifier = Modifier) {
    var snapshot by remember { mutableStateOf<MarketSnapshot?>(null) }
    var assets by remember { mutableStateOf<List<MarketAsset>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf("Genel") }
    val scope = rememberCoroutineScope()
    suspend fun refresh() {
        loading = true; error = ""
        try { snapshot = fetchReferenceRates(); assets = fetchLiveAssets() }
        catch (e: Exception) { error = "Piyasa verisi alınamadı: ${e.message ?: "Bağlantıyı kontrol edin."}" }
        finally { loading = false }
    }
    LaunchedEffect(Unit) { refresh() }
    LazyColumn(modifier.fillMaxSize().background(pale).padding(horizontal = 16.dp), contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column { Text("PİYASA TAKİP", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = ink); Text("Döviz · Altın · Kripto", fontSize = 11.sp, color = muted) }
            IconButton(onClick = { scope.launch { refresh() } }, enabled = !loading) { Icon(Icons.Default.Refresh, "Piyasayı yenile", tint = teal) }
        } }
        item { Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("Genel", "Döviz", "Altın", "Kripto").forEach { tab -> FilterChip(selected == tab, { selected = tab }, label = { Text(tab) }) } } }
        if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = teal) }
        if (error.isNotBlank()) item { Text(error, color = red, fontSize = 12.sp) }
        if (selected == "Genel" || selected == "Döviz") {
            item { Text("DÖVİZ · TCMB GÖSTERGE SATIŞ KURU", color = muted, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
            items(snapshot?.rates ?: emptyList()) { rate -> Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(16.dp)) {
                Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(rate.code, color = teal, fontWeight = FontWeight.Bold, modifier = Modifier.width(48.dp))
                    Column(Modifier.weight(1f)) { Text(rate.name, color = ink, fontWeight = FontWeight.SemiBold); Text("1 ${rate.code} / TRY · TCMB · ${snapshot?.date ?: ""}", color = muted, fontSize = 10.sp) }
                    Text(money(rate.tryValue), color = ink, fontWeight = FontWeight.Bold)
                }
            } }
        }
        if (selected == "Genel" || selected == "Altın" || selected == "Kripto") {
            item { Text(if (selected == "Kripto") "KRİPTO PARALAR" else "ALTIN", color = muted, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
            val shown = assets.filter { if (selected == "Altın") it.symbol == "XAU/GRAM" else if (selected == "Kripto") it.symbol != "XAU/GRAM" else true }
            items(shown) { asset -> Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(16.dp)) {
                Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(asset.name, color = ink, fontWeight = FontWeight.SemiBold); Text(asset.symbol + " · " + asset.unit, color = muted, fontSize = 10.sp) }
                    Text(money(asset.priceTry), color = gold, fontWeight = FontWeight.Bold)
                }
            } }
        }
        item { Text("Döviz: TCMB gösterge satış kuru (hafta sonu ve resmî tatillerde son iş günü). Altın: ons fiyatı × TCMB USD satış / 31,1034768; teorik gram fiyatıdır, kuyumcu fiyatı değildir. Kripto: CoinGecko spot fiyatı. Yatırım tavsiyesi değildir.", color = muted, fontSize = 10.sp) }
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
    AuthPanel(title = "Güvenli Giriş", subtitle = "FİNANSÇIM · SSA PREMIUM") {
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
                Text("FİNANSÇIM 4.0", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = ink)
                Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ink)
                Text(subtitle, color = muted, fontSize = 12.sp)
                content()
            })
        }
    }
}

@Composable
private fun Dashboard(entries: List<Entry>, modifier: Modifier = Modifier, onEdit: (Entry) -> Unit, onNavigate: (Int) -> Unit) {
    val income = entries.filter { it.income && it.paid }.sumOf { it.amount }
    val expense = entries.filter { !it.income && it.paid }.sumOf { it.amount }
    val balance = income - expense
    val planned = entries.filter { !it.paid && it.dueDate.isNotBlank() }
    val upcoming = planned.filter { (daysBetween(it.dueDate) ?: Int.MAX_VALUE) >= 0 }.sortedBy { parseDate(it.dueDate) }
    val overdue = planned.filter { (daysBetween(it.dueDate) ?: Int.MAX_VALUE) < 0 }
    val monthRows = entries.filter { it.paid && it.date.takeLast(7) == today().takeLast(7) }
    val monthIncome = monthRows.filter { it.income }.sumOf { it.amount }
    val monthExpense = monthRows.filterNot { it.income }.sumOf { it.amount }
    val bg = Color(0xFF030B19)
    val card = Color(0xFF0C1A30)
    val gold = Color(0xFFFFC85A)
    val cyan = Color(0xFF20D9F2)
    val green = Color(0xFF35D6A0)
    val coral = Color(0xFFFF718B)
    val paleText = Color(0xFFD6E2F2)
    val dateLabel = SimpleDateFormat("EEEE, d MMMM", tr).format(Date())
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(tr) else it.toString() }
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = when (hour) { in 5..11 -> "Günaydın"; in 12..17 -> "İyi günler"; else -> "İyi akşamlar" }

    var homeMarketRates by remember { mutableStateOf<List<MarketRate>>(emptyList()) }
    var homeMarketAssets by remember { mutableStateOf<List<MarketAsset>>(emptyList()) }
    var homeMarketLoading by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        homeMarketLoading = true
        try { homeMarketRates = fetchReferenceRates().rates } catch (_: Exception) { }
        try { homeMarketAssets = fetchLiveAssets() } catch (_: Exception) { }
        homeMarketLoading = false
    }

    LazyColumn(
        modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF020817), Color(0xFF07162A), Color(0xFF030B19)))),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        item {
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Text("♛", color = gold, fontSize = 28.sp)
                    Spacer(Modifier.width(7.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("FİNANSÇIM", color = gold, fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                        Text("Kişisel Finans & Kredi Asistanı", color = paleText, fontSize = 10.sp, letterSpacing = 1.sp)
                    }
                    Spacer(Modifier.width(7.dp))
                    Text("♛", color = gold, fontSize = 28.sp)
                }
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = gold.copy(alpha = .28f))
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("$greeting, Suat 👋", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(dateLabel, color = paleText, fontSize = 10.sp)
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(25.dp),
                colors = CardDefaults.cardColors(containerColor = card),
                border = androidx.compose.foundation.BorderStroke(1.3.dp, gold.copy(alpha = .8f)),
                elevation = CardDefaults.cardElevation(7.dp)
            ) {
                Column(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(Color(0xFF102644), Color(0xFF0B1C35), Color(0xFF14243B)))).padding(17.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("KAYITLI NET HAREKET", color = paleText, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                        Surface(color = gold.copy(alpha = .13f), shape = RoundedCornerShape(50), border = androidx.compose.foundation.BorderStroke(1.dp, gold.copy(alpha = .55f))) {
                            Text("GERÇEKLEŞEN", Modifier.padding(horizontal = 11.dp, vertical = 6.dp), color = gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(money(balance), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                            Text(if (balance >= 0) "▲ " + money(balance) + " net kayıt" else "▼ " + money(kotlin.math.abs(balance)) + " net açık", color = if (balance >= 0) green else coral, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Canvas(Modifier.width(112.dp).height(65.dp)) {
                            val values = listOf(.78f, .69f, .72f, .48f, .55f, .38f, .44f, .23f, .28f, .08f)
                            val pts = values.mapIndexed { i, v -> Offset(size.width * i / (values.size - 1), size.height * v) }
                            for (i in 0 until pts.lastIndex) drawLine(cyan, pts[i], pts[i + 1], strokeWidth = 3.2f, cap = StrokeCap.Round)
                            drawCircle(gold, radius = 4.5f, center = pts.last())
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DashboardMiniMetric("Toplam Gelir", money(income), green, Modifier.weight(1f))
                        DashboardMiniMetric("Toplam Gider", money(expense), coral, Modifier.weight(1f))
                        DashboardMiniMetric("Dönem Neti", money(balance), cyan, Modifier.weight(1f))
                    }
                    Text("Yalnızca uygulamaya kaydedilmiş gerçekleşen işlemler. Banka bakiyeleri ve net varlık toplamı değildir.", color = paleText, fontSize = 9.sp)
                }
            }
        }
        item {
            Text("FİNANSAL MERKEZ", color = gold, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                DashboardModule("Kredi Merkezi", "Kredileri hesapla ve karşılaştır", "🤝", gold, Modifier.weight(1f)) { onNavigate(6) }
                DashboardModule("Kredi Kartlarım", "Limit, borç ve ödemeler", "▣", Color(0xFF79BFFF), Modifier.weight(1f)) { onNavigate(3) }
            }
            Spacer(Modifier.height(9.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                DashboardModule("Banka & Borç", "Hesaplar, krediler ve borçlar", "🏦", cyan, Modifier.weight(1f)) { onNavigate(6) }
                DashboardModule("Findeks Analizi", "Kredi notu ve risk raporu", "◉", Color(0xFF65C8FF), Modifier.weight(1f)) { onNavigate(7) }
            }
            Spacer(Modifier.height(9.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                DashboardModule("Bütçe & Nakit Akışı", "Gelir, gider ve 90 günlük plan", "▥", green, Modifier.weight(1f)) { onNavigate(2) }
                DashboardModule("Yatırımlarım", "Borsa, döviz, altın ve varlıklar", "◈", gold, Modifier.weight(1f)) { onNavigate(5) }
            }
            Spacer(Modifier.height(9.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                DashboardModule("Hedeflerim", "Birikim ve finansal hedefler", "◎", Color(0xFFFF8CCB), Modifier.weight(1f)) { onNavigate(2) }
                DashboardModule("Raporlar", "Aylık ve yıllık finansal analiz", "▤", Color(0xFF8DBDFF), Modifier.weight(1f)) { onNavigate(2) }
            }
            Spacer(Modifier.height(9.dp))
            DashboardModule("200 Örnek İşlem", "Demo kayıtları · gerçek bakiyeden ayrı", "▤", gold, Modifier.fillMaxWidth()) { onNavigate(8) }
        }
        item {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF0B2340)), border = androidx.compose.foundation.BorderStroke(1.dp, cyan.copy(alpha = .42f))) {
                Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("▣", color = cyan, fontSize = 34.sp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("KREDİ VE BORÇ YÖNETİMİ", color = gold, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                        Text("Tüm finansal hesaplarını tek merkezden takip et.", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("Kredi, kart ve banka ekranlarına hızlı eriş.", color = paleText, fontSize = 10.sp)
                    }
                    TextButton(onClick = { onNavigate(6) }) { Text("Aç  →", color = gold, fontWeight = FontWeight.Bold) }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF101D32)), border = androidx.compose.foundation.BorderStroke(1.dp, cyan.copy(alpha = .55f))) {
                Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("PİYASA ÖZETİ", color = gold, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                            Text("Döviz · Altın · Kripto", color = paleText, fontSize = 10.sp)
                        }
                        TextButton(onClick = { onNavigate(5) }) { Text("Tümünü gör  →", color = cyan, fontWeight = FontWeight.Bold) }
                    }
                    if (homeMarketLoading && homeMarketRates.isEmpty() && homeMarketAssets.isEmpty()) {
                        LinearProgressIndicator(Modifier.fillMaxWidth(), color = cyan)
                        Text("Piyasa verileri yükleniyor…", color = paleText, fontSize = 10.sp)
                    } else {
                        val usd = homeMarketRates.firstOrNull { it.code == "USD" }
                        val eur = homeMarketRates.firstOrNull { it.code == "EUR" }
                        val goldAsset = homeMarketAssets.firstOrNull { it.symbol == "XAU/GRAM" }
                        val btc = homeMarketAssets.firstOrNull { it.symbol == "BTC" }
                        listOfNotNull(
                            usd?.let { Triple("USD", "Amerikan Doları", money(it.tryValue)) },
                            eur?.let { Triple("EUR", "Euro", money(it.tryValue)) },
                            goldAsset?.let { Triple("GRAM ALTIN", "Teorik gram altın", money(it.priceTry)) },
                            btc?.let { Triple("BTC", "Bitcoin", money(it.priceTry)) }
                        ).forEachIndexed { index, row ->
                            if (index > 0) HorizontalDivider(color = Color.White.copy(alpha = .08f))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(row.first, color = cyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Text(row.second, color = paleText, fontSize = 10.sp)
                                }
                                Text(row.third, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                        if (homeMarketRates.isEmpty() && homeMarketAssets.isEmpty()) Text("Piyasa verisi şu anda alınamadı. Ayrıntılar için Piyasa ekranını açın.", color = paleText, fontSize = 10.sp)
                    }
                    Text("Referans ve gösterge fiyatlarıdır; gecikmeli olabilir. Yatırım tavsiyesi değildir.", color = Color.Gray, fontSize = 9.sp)
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = card), border = androidx.compose.foundation.BorderStroke(1.dp, gold.copy(alpha = .3f))) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("FİNANSÇIM · KARAR DESTEĞİ", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Asgari nakit hedefi: 20.000 TL", color = gold, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Gerçek banka ve nakit açılış bakiyesi tanımlı değil. Bu nedenle nakit hedefinin karşılanıp karşılanmadığı henüz hesaplanamıyor.", color = paleText, fontSize = 11.sp)
                    Text("Vadesi geçmiş: ${overdue.size}  ·  Yaklaşan: ${upcoming.size}", color = if (overdue.isNotEmpty()) coral else green, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            Text("BU AYIN ÖZETİ", color = gold, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.3.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                DashboardMiniMetric("Aylık Gelir", money(monthIncome), green, Modifier.weight(1f))
                DashboardMiniMetric("Aylık Gider", money(monthExpense), coral, Modifier.weight(1f))
            }
        }
        item { Text("YAKLAŞAN ÖDEME VE TAHSİLATLAR", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        if (upcoming.isEmpty()) item {
            Card(colors = CardDefaults.cardColors(containerColor = card), shape = RoundedCornerShape(16.dp)) {
                Text("Bekleyen vadeli işlem bulunmuyor.", Modifier.padding(15.dp), color = paleText, fontSize = 11.sp)
            }
        }
        items(upcoming.take(4), key = { "due-${it.id}" }) { entry ->
            DashboardEntryRow(entry, onClick = { onEdit(entry) }, card = card, dark = Color.White, secondary = paleText, green = green, orange = coral)
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Son işlemler", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("${entries.size} kayıt", color = paleText, fontSize = 10.sp)
            }
        }
        if (entries.isEmpty()) item {
            Card(colors = CardDefaults.cardColors(containerColor = card), shape = RoundedCornerShape(16.dp)) {
                Text("İlk gelir veya giderini + düğmesiyle ekleyebilirsin.", Modifier.padding(15.dp), color = paleText, fontSize = 11.sp)
            }
        }
        items(entries.take(4), key = { "recent-${it.id}" }) { entry ->
            DashboardEntryRow(entry, onClick = { onEdit(entry) }, card = card, dark = Color.White, secondary = paleText, green = green, orange = coral)
        }
    }
}

@Composable
private fun DashboardMiniMetric(label: String, value: String, tint: Color, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF091426)), border = androidx.compose.foundation.BorderStroke(1.dp, tint.copy(alpha = .25f))) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(label, color = Color(0xFFAAB8CC), fontSize = 9.sp, maxLines = 1)
            Text(value, color = tint, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        }
    }
}

@Composable
private fun DashboardModule(title: String, subtitle: String, symbol: String, tint: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.height(116.dp),
        onClick = onClick,
        color = Color(0xFF0D1A2D),
        shape = RoundedCornerShape(17.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, tint.copy(alpha = .28f)),
        shadowElevation = 2.dp
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 11.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(symbol, color = tint, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(5.dp))
            Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Spacer(Modifier.height(3.dp))
            Text(subtitle, color = Color(0xFFAAB8CC), fontSize = 9.sp, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

@Composable
private fun DashboardEntryRow(
    entry: Entry,
    onClick: () -> Unit,
    card: Color,
    dark: Color,
    secondary: Color,
    green: Color,
    orange: Color
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(containerColor = card),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (entry.income) Color(0xFFE2F0E7) else Color(0xFFF5E8DF)
            ) {
                Icon(
                    if (entry.income) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                    contentDescription = if (entry.income) "Gelir" else "Gider",
                    tint = if (entry.income) green else orange,
                    modifier = Modifier.padding(10.dp).size(18.dp)
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(entry.title, color = dark, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(
                    listOf(entry.date, entry.category, entry.account).filter { it.isNotBlank() }.joinToString(" · "),
                    color = secondary,
                    fontSize = 10.sp,
                    maxLines = 1
                )
                if (entry.dueDate.isNotBlank() && !entry.paid) {
                    Text("Vade: ${entry.dueDate}", color = orange, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    (if (entry.income) "+" else "−") + money(entry.amount),
                    color = if (entry.income) green else orange,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
                Text(if (entry.paid) "Tamamlandı" else "Bekliyor", color = secondary, fontSize = 9.sp)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = "Detay", tint = secondary, modifier = Modifier.size(16.dp))
        }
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
                        Text("FİNANSÇIM · PREMIUM", color = Color.White.copy(.8f), fontSize = 10.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold)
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
private fun Transactions(entries: List<Entry>, modifier: Modifier = Modifier, onEdit: (Entry) -> Unit, onDelete: (Entry) -> Unit, onDemoClick: () -> Unit) {
    var filter by remember { mutableIntStateOf(0) }
    val shown = when (filter) { 1 -> entries.filter { it.income }; 2 -> entries.filterNot { it.income }; else -> entries }
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                listOf("Tümü", "Gelir", "Gider").forEachIndexed { i, label -> FilterChip(selected = filter == i, onClick = { filter = i }, label = { Text(label) }) }
            }
            TextButton(onClick = onDemoClick) { Text("200 Örnek", color = gold, fontWeight = FontWeight.Bold) }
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
            if (e.dueDate.isNotBlank()) Text("${if (e.income) if (e.paid) "Tahsil edildi" else "Tahsilat bekliyor" else if (e.paid) "Tediye edildi" else "Tediye bekliyor"}${if (e.dueDate.isNotBlank()) " · Vade: ${e.dueDate}" else ""}", color = if (e.paid) teal else red, fontSize = 11.sp)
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
        text = { Column(
            Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = paid, onCheckedChange = { paid = it }); Text(if (income) "Tahsil edildi" else "Tediye edildi") }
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
    val paid = entries.filter { it.paid }
    val months = paid.groupBy { it.date.takeLast(7) }.toSortedMap(compareByDescending { it })
    val incomeTotal = paid.filter { it.income }.sumOf { it.amount }
    val expenseTotal = paid.filterNot { it.income }.sumOf { it.amount }
    val incomeSources = paid.filter { it.income }.groupBy { it.category }.mapValues { it.value.sumOf { e -> e.amount } }.toList().sortedByDescending { it.second }
    val expenseCategories = paid.filterNot { it.income }.groupBy { it.category }.mapValues { it.value.sumOf { e -> e.amount } }.toList().sortedByDescending { it.second }
    val expenseChannels = paid.filterNot { it.income }.groupBy { it.account }.mapValues { it.value.sumOf { e -> e.amount } }.toList().sortedByDescending { it.second }
    val fmt = java.text.NumberFormat.getCurrencyInstance(java.util.Locale("tr","TR"))
    LazyColumn(modifier.fillMaxSize().padding(horizontal = 16.dp), contentPadding = PaddingValues(top = 14.dp, bottom = 110.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Finansal raporlar", fontWeight = FontWeight.Bold, fontSize = 22.sp) }
        item { Text("Gelirin kaynağı, harcamanın yeri ve ödeme kanalı.", color = muted, fontSize = 12.sp) }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("GENEL DURUM", color = gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Toplam gelir", color = teal); Text(fmt.format(incomeTotal), color = teal, fontWeight = FontWeight.Bold) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Toplam gider", color = red); Text(fmt.format(expenseTotal), color = red, fontWeight = FontWeight.Bold) }
                    HorizontalDivider(color = Color(0xFF29334A))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Net nakit hareketi", fontWeight = FontWeight.Bold); Text(fmt.format(incomeTotal-expenseTotal), color = if(incomeTotal>=expenseTotal) teal else red, fontWeight = FontWeight.Bold) }
                    Text("Yalnızca tahsil edilmiş ve ödenmiş işlemler dahil edilir.", color = muted, fontSize = 10.sp)
                }
            }
        }
        item { Text("GELİR NEREDEN GELDİ?", fontWeight = FontWeight.Bold, color = teal, fontSize = 13.sp) }
        if(incomeSources.isEmpty()) item { Text("Henüz gerçekleşmiş gelir kaydı yok.", color = muted, fontSize = 12.sp) }
        items(incomeSources) { (name,total) ->
            Card(colors = CardDefaults.cardColors(containerColor = panel)) { Row(Modifier.fillMaxWidth().padding(13.dp), horizontalArrangement = Arrangement.SpaceBetween) { Text(name, fontWeight = FontWeight.SemiBold); Text(fmt.format(total), color = teal, fontWeight = FontWeight.Bold) } }
        }
        item { Text("PARA NEREYE HARCANDI?", fontWeight = FontWeight.Bold, color = red, fontSize = 13.sp) }
        if(expenseCategories.isEmpty()) item { Text("Henüz gerçekleşmiş gider kaydı yok.", color = muted, fontSize = 12.sp) }
        items(expenseCategories) { (name,total) ->
            Card(colors = CardDefaults.cardColors(containerColor = panel)) { Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(name, fontWeight = FontWeight.SemiBold); Text(fmt.format(total), color = red, fontWeight = FontWeight.Bold) }
                LinearProgressIndicator(progress = { if(expenseTotal>0) (total/expenseTotal).toFloat().coerceIn(0f,1f) else 0f }, modifier = Modifier.fillMaxWidth(), color = red)
                Text(if(expenseTotal>0) "%"+String.format(java.util.Locale("tr","TR"),"%.1f",total/expenseTotal*100) else "%0", color = muted, fontSize = 10.sp)
            } }
        }
        item { Text("HANGİ HESAPTAN / KANALDAN HARCANDI?", fontWeight = FontWeight.Bold, color = gold, fontSize = 13.sp) }
        items(expenseChannels) { (name,total) ->
            Card(colors = CardDefaults.cardColors(containerColor = panel)) { Row(Modifier.fillMaxWidth().padding(13.dp), horizontalArrangement = Arrangement.SpaceBetween) { Text(name); Text(fmt.format(total), fontWeight = FontWeight.Bold) } }
        }
        item { Text("AYLIK ÖZET", fontWeight = FontWeight.Bold, fontSize = 14.sp) }
        items(months.keys.toList()) { month ->
            val rows = months[month].orEmpty()
            val inc = rows.filter { it.income }.sumOf { it.amount }
            val exp = rows.filterNot { it.income }.sumOf { it.amount }
            Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(month, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Gelir", color = teal); Text(fmt.format(inc), color = teal, fontWeight = FontWeight.SemiBold) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Gider", color = red); Text(fmt.format(exp), color = red, fontWeight = FontWeight.SemiBold) }
                    HorizontalDivider(color = Color(0xFF29334A))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Net", fontWeight = FontWeight.Bold); Text(fmt.format(inc-exp), color = if(inc>=exp) teal else red, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun SettingsPage(pinEnabled: Boolean, biometricEnabled: Boolean, biometricAvailable: Boolean, fontScale: Float, selectedTheme: String, onThemeChange: (String) -> Unit, onFontScaleChange: (Float) -> Unit, onSetPin: (String) -> Unit, onBiometricChange: (Boolean) -> Unit, onExport: () -> Unit, onBackup: () -> Unit, onRestore: () -> Unit, onUpdate: () -> Unit, onLoadDemo: () -> Unit, onClearDemo: () -> Unit, modifier: Modifier = Modifier) {
    var newPin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    LazyColumn(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Ayarlar ve veri güvenliği", fontWeight = FontWeight.Bold, fontSize = 20.sp) }
        item { Card(colors = CardDefaults.cardColors(containerColor = panel)) { Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("GÖRÜNÜM VE TEMA", fontWeight = FontWeight.Bold)
            Text("Tema tercihin bu kullanıcı hesabına özel kaydedilir.", color = muted, fontSize = 12.sp)
            financePalettes.forEach { palette ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Box(Modifier.size(34.dp).background(palette.navy, RoundedCornerShape(9.dp))) {
                            Box(Modifier.align(Alignment.Center).size(13.dp).background(palette.teal, RoundedCornerShape(50)))
                        }
                        Column { Text(palette.title, fontWeight = FontWeight.SemiBold); Text("Lacivert · vurgu renkleri", color = muted, fontSize = 10.sp) }
                    }
                    RadioButton(selected = selectedTheme == palette.id, onClick = { onThemeChange(palette.id) })
                }
            }
        } } }
        item { Card(colors = CardDefaults.cardColors(containerColor = panel)) { Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Yazı boyutu", fontWeight = FontWeight.Bold)
            Text("Uygulamadaki yazıların genel boyutunu ayarlayın.", color = muted, fontSize = 12.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Küçük" to 0.85f, "Normal" to 1.0f, "Büyük" to 1.15f, "Çok büyük" to 1.30f).forEach { (label, scale) ->
                    FilterChip(selected = fontScale == scale, onClick = { onFontScaleChange(scale) }, label = { Text(label) })
                }
            }
        } } }
        item { Card(colors = CardDefaults.cardColors(containerColor = panel)) { Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("TEST VERİLERİ · 200 İŞLEM", fontWeight = FontWeight.Bold, color = gold)
            Text("Raporlar, ana sayfa ve işlem listesi için örnek gelir/gider kayıtları ekler. Tüm örnek kayıtlar [TEST] etiketi taşır; gerçek kayıtların silinmez.", color = muted, fontSize = 11.sp)
            Button(onClick = onLoadDemo, modifier = Modifier.fillMaxWidth()) { Text("200 TEST İŞLEMİ YÜKLE / YENİLE") }
            OutlinedButton(onClick = onClearDemo, modifier = Modifier.fillMaxWidth()) { Text("TEST İŞLEMLERİNİ TEMİZLE") }
        } } }
        item { Card(colors = CardDefaults.cardColors(containerColor = panel)) { Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text("UYGULAMA GÜNCELLEMESİ", fontWeight = FontWeight.Bold); Text("Yeni sürümü kontrol edip indirme sayfasını açın.", color = muted, fontSize = 12.sp); Button(onClick = onUpdate, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Refresh, null); Spacer(Modifier.width(8.dp)); Text("Güncellemeyi kontrol et") } } } }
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
    fun q(s: String) = "\"${s.replace("\"", "\"\"")}\""
    val out = StringBuilder("\uFEFFTarih;Açıklama;Tür;Kategori;Hesap;Tutar;Vade;Durum\r\n")
    entries.forEach { e -> out.append(listOf(q(e.date), q(e.title), q(if (e.income) "Gelir" else "Gider"), q(e.category), q(e.account), e.amount.toString().replace('.', ','), q(e.dueDate), q(if (e.paid) "Tamamlandı" else "Bekliyor")).joinToString(";")).append("\r\n") }
    return out.toString()
}

private fun backupJson(entries: List<Entry>) = JSONObject().put("app", "FİNANSÇIM").put("version", 3).put("entries", JSONArray().also { a -> entries.forEach { e -> a.put(JSONObject().put("id", e.id).put("title", e.title).put("amount", e.amount).put("income", e.income).put("date", e.date).put("category", e.category).put("account", e.account).put("dueDate", e.dueDate).put("paid", e.paid).put("planned", !e.paid)
        .put("installmentCount", e.installmentCount).put("installmentMonthly", e.installmentMonthly)) } }).toString()

private fun parseBackup(raw: String): List<Entry> {
    val root = JSONObject(raw)
    val a = root.optJSONArray("entries") ?: JSONArray()
    return (0 until a.length()).map { i -> val o = a.getJSONObject(i); Entry(o.optLong("id", System.currentTimeMillis()+i), o.optString("title", "İşlem"), o.optDouble("amount", 0.0), o.optBoolean("income", false), o.optString("date", today()), o.optString("category", "Diğer"), o.optString("account", "Ana Hesap"), o.optString("dueDate", ""), o.optBoolean("paid", !o.optBoolean("planned", false)),
                o.optInt("installmentCount", 1), o.optDouble("installmentMonthly", 0.0)) }.sortedByDescending { it.id }
}


private data class CashFlowDay(val date: String, val income: Double, val expense: Double, val balance: Double)

@Composable
private fun CashFlowForecastPage(entries: List<Entry>, context: Context, uid: String, modifier: Modifier = Modifier) {
    val prefs = remember(uid) { context.getSharedPreferences("suat_finans_$uid", Context.MODE_PRIVATE) }
    var openingText by remember(uid) { mutableStateOf(prefs.getString("cash_opening_balance", "") ?: "") }
    var horizon by remember { mutableIntStateOf(30) }
    var savedMessage by remember { mutableStateOf("") }
    val opening = openingText.filter(Char::isDigit).toDoubleOrNull()
    val planned = entries.filter { !it.paid && it.dueDate.isNotBlank() && parseDate(it.dueDate) != null }
    val overdue = planned.filter { (daysBetween(it.dueDate) ?: 9999) < 0 }
    val days = remember(entries, opening, horizon) {
        val start = opening ?: 0.0
        var running = start
        (0..horizon).map { offset ->
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) }
            val date = SimpleDateFormat("dd.MM.yyyy", tr).format(cal.time)
            val dueToday = planned.filter { (daysBetween(it.dueDate) ?: 9999) == offset }
            val overdueToday = if (offset == 0) overdue else emptyList()
            val rows = dueToday + overdueToday
            val inc = rows.filter { it.income }.sumOf { it.amount }
            val exp = rows.filterNot { it.income }.sumOf { it.amount }
            running += inc - exp
            CashFlowDay(date, inc, exp, running)
        }
    }
    val totalIncome = days.sumOf { it.income }
    val totalExpense = days.sumOf { it.expense }
    val firstShortage = days.firstOrNull { it.balance < 20000.0 }
    val minBalance = days.minOfOrNull { it.balance } ?: (opening ?: 0.0)
    LazyColumn(
        modifier.fillMaxSize().padding(horizontal = 15.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("FİNANSÇIM · NAKİT AKIŞ MERKEZİ", color = gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                Text("Nakit akış tahmini", color = ink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                Text("Bekleyen tahsilat ve ödemelere göre ileri tarihli nakit görünümü.", color = muted, fontSize = 12.sp)
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("BUGÜNKÜ AÇILIŞ NAKDİ", color = gold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    OutlinedTextField(
                        value = openingText, onValueChange = { openingText = it.filter(Char::isDigit) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text("Banka + kasa toplamı (TL)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    Button(onClick = {
                        if (opening != null && opening >= 0.0) {
                            prefs.edit().putString("cash_opening_balance", opening.toLong().toString()).apply()
                            savedMessage = "Açılış nakdi kaydedildi."
                        } else savedMessage = "Geçerli ve sıfırdan küçük olmayan bir bakiye gir."
                    }, modifier = Modifier.fillMaxWidth()) { Text("Açılış nakdini kaydet") }
                    if (savedMessage.isNotBlank()) Text(savedMessage, color = teal, fontSize = 11.sp)
                    Text("Bu tutarı banka ve kasa bakiyelerinin toplamı olarak gir. Tahmin, bu tutardan başlar.", color = muted, fontSize = 10.sp)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(7, 15, 30, 60, 90).forEach { d ->
                    FilterChip(selected = horizon == d, onClick = { horizon = d }, label = { Text("$d gün") })
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("TAHMİNİ DÖNEM SONU NAKDİ", color = muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(if (opening == null) "Açılış nakdini gir" else money(days.lastOrNull()?.balance ?: opening), color = if ((days.lastOrNull()?.balance ?: 0.0) >= 20000.0) teal else red, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                    HorizontalDivider(color = muted.copy(alpha = .25f))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Beklenen tahsilat", color = muted); Text(money(totalIncome), color = teal, fontWeight = FontWeight.Bold) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Planlanan ödeme", color = muted); Text(money(totalExpense), color = red, fontWeight = FontWeight.Bold) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("En düşük tahmini nakit", color = muted); Text(money(minBalance), color = if (minBalance >= 20000.0) teal else red, fontWeight = FontWeight.Bold) }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = if (opening == null) panel else if (firstShortage == null) Color(0xFF173B38) else Color(0xFF492431)), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("20.000 TL MİNİMUM NAKİT UYARISI", color = gold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Text(
                        when {
                            opening == null -> "Açılış nakdi girilmeden risk tarihi hesaplanamaz."
                            firstShortage == null -> "Seçilen dönemde tahmini nakit 20.000 TL altına düşmüyor."
                            else -> "İlk risk tarihi: ${firstShortage.date} · Tahmini bakiye: ${money(firstShortage.balance)}"
                        },
                        color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp
                    )
                    if (overdue.isNotEmpty()) Text("Ayrıca ${overdue.size} adet vadesi geçmiş bekleyen işlem var; bugünkü nakit etkisine dahil edildi.", color = Color.White.copy(alpha = .8f), fontSize = 10.sp)
                }
            }
        }
        item { Text("GÜNLÜK NAKİT PROJEKSİYONU", color = gold, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
        items(days, key = { "cash-${it.date}" }) { day ->
            Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(day.date, color = ink, fontWeight = FontWeight.Bold)
                        Text(money(day.balance), color = if (day.balance >= 20000.0) teal else red, fontWeight = FontWeight.Bold)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Tahsilat: ${money(day.income)}", color = teal, fontSize = 10.sp)
                        Text("Ödeme: ${money(day.expense)}", color = red, fontSize = 10.sp)
                    }
                }
            }
        }
        item {
            Text("Önemli: Bu bir tahmindir. Yalnızca vadesi girilmiş ve henüz ödenmemiş işlemleri dikkate alır. Otomatik banka bağlantısı veya gelecekte oluşacak, henüz girilmemiş işlemler dahil değildir. Açılış nakdi doğru girilmelidir.", color = muted, fontSize = 10.sp)
        }
    }
}
