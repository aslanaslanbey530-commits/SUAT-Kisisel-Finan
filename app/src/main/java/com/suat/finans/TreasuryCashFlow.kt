package com.suat.finans

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val tcNavy = Color(0xFF0B1220)
private val tcPanel = Color(0xFF17243A)
private val tcGold = Color(0xFFFFC66D)
private val tcTeal = Color(0xFF20D6C2)
private val tcRed = Color(0xFFFF718B)
private val tcMuted = Color(0xFFAAB6C9)
private val tcLocale = Locale("tr", "TR")
private fun tcMoney(v: Double) = NumberFormat.getCurrencyInstance(tcLocale).format(v)
private fun tcDate(d: Date) = SimpleDateFormat("dd.MM.yyyy", tcLocale).format(d)
private fun tcParse(s: String): Date? = try { SimpleDateFormat("dd.MM.yyyy", tcLocale).apply { isLenient = false }.parse(s) } catch (_: Exception) { null }

private data class TreasuryAccount(val id: Long, val name: String, val type: String, val currency: String, val balance: Double)
private data class TreasuryFlow(val id: Long, val title: String, val counterparty: String, val amount: Double, val incoming: Boolean, val due: String, val category: String, val account: String, val paid: Boolean)
private data class TreasuryProjection(val date: String, val incoming: Double, val outgoing: Double, val closing: Double)

private fun loadTreasury(context: Context, uid: String): Pair<List<TreasuryAccount>, List<TreasuryFlow>> {
    val raw = context.getSharedPreferences("suat_finans_$uid", 0).getString("treasury_cashflow_v1", null) ?: return emptyList<TreasuryAccount>() to emptyList()
    return try {
        val root = JSONObject(raw)
        val aa = root.optJSONArray("accounts") ?: JSONArray()
        val ff = root.optJSONArray("flows") ?: JSONArray()
        val accounts = (0 until aa.length()).map { val o=aa.getJSONObject(it); TreasuryAccount(o.optLong("id"),o.optString("name"),o.optString("type"),o.optString("currency","TRY"),o.optDouble("balance")) }
        val flows = (0 until ff.length()).map { val o=ff.getJSONObject(it); TreasuryFlow(o.optLong("id"),o.optString("title"),o.optString("counterparty"),o.optDouble("amount"),o.optBoolean("incoming"),o.optString("due"),o.optString("category"),o.optString("account"),o.optBoolean("paid")) }
        accounts to flows
    } catch (_: Exception) { emptyList<TreasuryAccount>() to emptyList() }
}
private fun saveTreasury(context: Context, uid: String, accounts: List<TreasuryAccount>, flows: List<TreasuryFlow>) {
    val a=JSONArray(); accounts.forEach { a.put(JSONObject().put("id",it.id).put("name",it.name).put("type",it.type).put("currency",it.currency).put("balance",it.balance)) }
    val f=JSONArray(); flows.forEach { f.put(JSONObject().put("id",it.id).put("title",it.title).put("counterparty",it.counterparty).put("amount",it.amount).put("incoming",it.incoming).put("due",it.due).put("category",it.category).put("account",it.account).put("paid",it.paid)) }
    context.getSharedPreferences("suat_finans_$uid",0).edit().putString("treasury_cashflow_v1",JSONObject().put("accounts",a).put("flows",f).toString()).apply()
}

@Composable
fun TreasuryCashFlowPage(context: Context, uid: String, modifier: Modifier = Modifier) {
    val loaded = remember(uid) { loadTreasury(context, uid) }
    var accounts by remember(uid) { mutableStateOf(loaded.first) }
    var flows by remember(uid) { mutableStateOf(loaded.second) }
    var horizon by remember { mutableIntStateOf(30) }
    var showAccount by remember { mutableStateOf(false) }
    var showFlow by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) }
    fun persist(a: List<TreasuryAccount> = accounts, f: List<TreasuryFlow> = flows) { accounts=a; flows=f; saveTreasury(context,uid,a,f) }
    fun currentBalance(account: TreasuryAccount): Double = if (account.currency == "TRY") account.balance + flows.filter { it.paid && it.account == account.name }.sumOf { if (it.incoming) it.amount else -it.amount } else account.balance
    val totalCash = accounts.filter { it.currency == "TRY" }.sumOf { currentBalance(it) }
    val today = Calendar.getInstance().time
    val horizonDays = (0..horizon).map { offset -> Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR,offset) }.time }
    val pending = flows.filter { !it.paid && tcParse(it.due) != null }
    val daily = horizonDays.map { day ->
        val key=tcDate(day)
        val items=pending.filter { tcParse(it.due)?.let { d -> tcDate(d)==key || (d.before(today) && key==tcDate(today)) } == true }
        Triple(key,items.filter { it.incoming }.sumOf { it.amount },items.filter { !it.incoming }.sumOf { it.amount })
    }
    var running=totalCash
    val projected=daily.map { (date,inc,exp) -> running += inc-exp; TreasuryProjection(date,inc,exp,running) }
    val totalIn=daily.sumOf { it.second }; val totalOut=daily.sumOf { it.third }
    val low=projected.minOfOrNull { it.closing } ?: totalCash
    val firstNegative=projected.firstOrNull { it.closing < 0.0 }
    val firstLimit=projected.firstOrNull { it.closing < 20000.0 }

    LazyColumn(modifier.fillMaxSize().padding(horizontal=14.dp),contentPadding=PaddingValues(top=14.dp,bottom=110.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            Column(verticalArrangement=Arrangement.spacedBy(5.dp)) {
                Text("FİNANSÇIM  /  TREASURY",color=tcGold,fontSize=11.sp,fontWeight=FontWeight.Bold,letterSpacing=1.5.sp)
                Text("Nakit Akış Yönetimi",color=Color.White,fontSize=25.sp,fontWeight=FontWeight.ExtraBold)
                Text("Banka ve kasa pozisyonu • vadeli tahsilat • ödeme planı • günlük likidite",color=tcMuted,fontSize=12.sp)
            }
        }
        item {
            Card(colors=CardDefaults.cardColors(containerColor=tcPanel),shape=RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(15.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                    Text("MEVCUT NAKİT POZİSYONU",color=tcGold,fontSize=11.sp,fontWeight=FontWeight.Bold)
                    Text(tcMoney(totalCash),color=Color.White,fontSize=27.sp,fontWeight=FontWeight.ExtraBold)
                    Text("${accounts.size} hesap • açılış bakiyesi bir kez girilir; tamamlanan hareketler bakiyeye otomatik işlenir.",color=tcMuted,fontSize=11.sp)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        Button(onClick={showAccount=true},modifier=Modifier.weight(1f),colors=ButtonDefaults.buttonColors(containerColor=tcGold,contentColor=tcNavy)){ Icon(Icons.Default.Add,null); Text("Hesap ekle") }
                        OutlinedButton(onClick={showFlow=true},modifier=Modifier.weight(1f)){ Icon(Icons.Default.Add,null); Text("Akış kaydı") }
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                listOf(7,15,30,60,90).forEach { d -> FilterChip(selected=horizon==d,onClick={horizon=d},label={Text("$d gün")}) }
            }
        }
        item {
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                TreasuryMetric("Beklenen tahsilat",tcMoney(totalIn),tcTeal,Modifier.weight(1f))
                TreasuryMetric("Planlanan ödeme",tcMoney(totalOut),tcRed,Modifier.weight(1f))
            }
        }
        item {
            Card(colors=CardDefaults.cardColors(containerColor=tcPanel),shape=RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(15.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text("$horizon GÜNLÜK KAPANIŞ TAHMİNİ",color=tcGold,fontWeight=FontWeight.Bold,fontSize=11.sp)
                    Text(tcMoney(projected.lastOrNull()?.closing ?: totalCash),color=Color.White,fontSize=25.sp,fontWeight=FontWeight.ExtraBold)
                    HorizontalDivider(color=tcMuted.copy(alpha=.25f))
                    Text("En düşük tahmini bakiye: ${tcMoney(low)}",color=if(low<20000)tcRed else tcTeal,fontWeight=FontWeight.Bold)
                    Text(if(firstNegative!=null) "Nakit açığı riski: ${firstNegative.date} tarihinde bakiye negatife düşüyor." else if(firstLimit!=null) "Uyarı: 20.000 TL altına ilk düşüş ${firstLimit.date}." else "Seçilen dönemde 20.000 TL altına düşüş görünmüyor.",color=if(firstLimit!=null)tcRed else tcTeal,fontSize=12.sp)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                FilterChip(selected=selectedTab==0,onClick={selectedTab=0},label={Text("Günlük akış")})
                FilterChip(selected=selectedTab==1,onClick={selectedTab=1},label={Text("Hesaplar")})
                FilterChip(selected=selectedTab==2,onClick={selectedTab=2},label={Text("Tahsilat / ödeme")})
            }
        }
        if(selectedTab==0) {
            item { Text("GÜNLÜK NAKİT TAKVİMİ",color=tcGold,fontWeight=FontWeight.Bold,fontSize=11.sp) }
            items(projected) { row ->
                Card(colors=CardDefaults.cardColors(containerColor=tcPanel),shape=RoundedCornerShape(13.dp)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                        Column { Text(row.date,color=Color.White,fontWeight=FontWeight.Bold); Text("Giriş ${tcMoney(row.incoming)}  •  Çıkış ${tcMoney(row.outgoing)}",color=tcMuted,fontSize=10.sp) }
                        Text(tcMoney(row.closing),color=if(row.closing<20000)tcRed else tcTeal,fontWeight=FontWeight.Bold)
                    }
                }
            }
        } else if(selectedTab==1) {
            item { Text("KASA VE BANKA HESAPLARI",color=tcGold,fontWeight=FontWeight.Bold,fontSize=11.sp) }
            items(accounts) { a ->
                Card(colors=CardDefaults.cardColors(containerColor=tcPanel),shape=RoundedCornerShape(13.dp)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
                        Icon(Icons.Default.AccountBalance,null,tint=tcGold)
                        Column(Modifier.weight(1f).padding(start=9.dp)) { Text(a.name,color=Color.White,fontWeight=FontWeight.Bold); Text("${a.type} • ${a.currency} • ${if(a.currency == "TRY") "Güncel bakiye" else "Açılış bakiyesi"}",color=tcMuted,fontSize=11.sp) }
                        Text(tcMoney(currentBalance(a)),color=tcTeal,fontWeight=FontWeight.Bold)
                        TextButton(onClick={persist(accounts.filterNot{it.id==a.id},flows)}) { Text("Sil",color=tcRed) }
                    }
                }
            }
            if(accounts.isEmpty()) item { Text("Henüz hesap eklenmedi. Nakit pozisyonunu görmek için kasa ve banka bakiyelerini ekle.",color=tcMuted) }
        } else {
            item { Text("VADELİ TAHSİLAT VE ÖDEME LİSTESİ",color=tcGold,fontWeight=FontWeight.Bold,fontSize=11.sp) }
            items(flows.sortedBy { tcParse(it.due)?.time ?: Long.MAX_VALUE }) { f ->
                Card(colors=CardDefaults.cardColors(containerColor=tcPanel),shape=RoundedCornerShape(13.dp)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
                        Icon(if(f.incoming)Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,null,tint=if(f.incoming)tcTeal else tcRed)
                        Column(Modifier.weight(1f).padding(start=8.dp)) {
                            Text(f.title,color=Color.White,fontWeight=FontWeight.Bold)
                            Text("${f.counterparty} • ${f.category} • ${f.due}",color=tcMuted,fontSize=10.sp)
                            Text(if(f.paid)"Tamamlandı" else "Bekliyor • ${f.account}",color=tcMuted,fontSize=10.sp)
                        }
                        Column(horizontalAlignment=Alignment.End) {
                            Text(tcMoney(f.amount),color=if(f.incoming)tcTeal else tcRed,fontWeight=FontWeight.Bold)
                            TextButton(onClick={persist(f=flows.map{if(it.id==f.id)it.copy(paid=!it.paid) else it})}) { Text(if(f.paid)"Beklet" else "Ödendi",fontSize=10.sp) }
                        }
                    }
                }
            }
            if(flows.isEmpty()) item { Text("Henüz tahsilat veya ödeme kaydı yok. Akış kaydı düğmesinden ekleyebilirsin.",color=tcMuted) }
        }
    }
    if(showAccount) TreasuryAccountDialog(onDismiss={showAccount=false},onSave={name,type,currency,balance -> persist(accounts+TreasuryAccount(System.currentTimeMillis(),name,type,currency,balance));showAccount=false})
    if(showFlow) TreasuryFlowDialog(accountNames=accounts.map{it.name},onDismiss={showFlow=false},onSave={title,party,amount,incoming,due,category,account -> persist(f=flows+TreasuryFlow(System.currentTimeMillis(),title,party,amount,incoming,due,category,account,false));showFlow=false})
}

@Composable
private fun TreasuryMetric(title:String,value:String,color:Color,modifier:Modifier=Modifier) {
    Card(modifier=modifier,colors=CardDefaults.cardColors(containerColor=tcPanel),shape=RoundedCornerShape(15.dp)) { Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){Text(title,color=tcMuted,fontSize=10.sp);Text(value,color=color,fontSize=15.sp,fontWeight=FontWeight.Bold)} }
}

@Composable
private fun TreasuryAccountDialog(onDismiss:()->Unit,onSave:(String,String,String,Double)->Unit) {
    var name by remember{mutableStateOf("")}; var type by remember{mutableStateOf("Banka")}; var currency by remember{mutableStateOf("TRY")}; var balance by remember{mutableStateOf("")}
    AlertDialog(onDismissRequest=onDismiss,title={Text("Kasa / banka hesabı")},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name,{name=it},label={Text("Hesap adı / banka")},singleLine=true)
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){ listOf("Banka","Kasa").forEach{FilterChip(selected=type==it,onClick={type=it},label={Text(it)})} }
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){ listOf("TRY","USD","EUR").forEach{FilterChip(selected=currency==it,onClick={currency=it},label={Text(it)})} }
            OutlinedTextField(balance,{balance=it},label={Text("Mevcut bakiye")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true)
        }
    },confirmButton={TextButton(onClick={val n=balance.trim().replace(".","").replace(',','.').toDoubleOrNull();if(name.isNotBlank()&&n!=null)onSave(name,type,currency,n)}){Text("Kaydet")}},dismissButton={TextButton(onClick=onDismiss){Text("Vazgeç")}})
}

@Composable
private fun TreasuryFlowDialog(accountNames:List<String>,onDismiss:()->Unit,onSave:(String,String,Double,Boolean,String,String,String)->Unit) {
    var title by remember{mutableStateOf("")};var party by remember{mutableStateOf("")};var amount by remember{mutableStateOf("")};var incoming by remember{mutableStateOf(true)};var due by remember{mutableStateOf(tcDate(Date()))};var category by remember{mutableStateOf("Cari")};var account by remember{mutableStateOf(accountNames.firstOrNull() ?: "Genel")}
    AlertDialog(onDismissRequest=onDismiss,title={Text("Tahsilat / ödeme planı")},text={
        Column(verticalArrangement=Arrangement.spacedBy(7.dp)) {
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){FilterChip(selected=incoming,onClick={incoming=true},label={Text("Tahsilat")});FilterChip(selected=!incoming,onClick={incoming=false},label={Text("Ödeme")})}
            OutlinedTextField(title,{title=it},label={Text("İşlem açıklaması")},singleLine=true)
            OutlinedTextField(party,{party=it},label={Text("Cari / kurum / kişi")},singleLine=true)
            OutlinedTextField(amount,{amount=it},label={Text("Tutar (TL)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true)
            OutlinedTextField(due,{due=it},label={Text("Vade (gg.aa.yyyy)")},singleLine=true)
            OutlinedTextField(category,{category=it},label={Text("Kategori (çek, kredi, maaş, vergi...)")},singleLine=true)
            OutlinedTextField(account,{account=it},label={Text("İlgili hesap")},singleLine=true)
        }
    },confirmButton={TextButton(onClick={val n=amount.trim().replace(".","").replace(',','.').toDoubleOrNull();if(title.isNotBlank()&&n!=null&&n>0&&tcParse(due)!=null)onSave(title,party,n,incoming,due,category,account)}){Text("Kaydet")}},dismissButton={TextButton(onClick=onDismiss){Text("Vazgeç")}})
}
