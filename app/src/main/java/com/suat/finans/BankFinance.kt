package com.suat.finans

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private val bankNames = listOf("Ziraat Bankası","Halkbank","VakıfBank","İş Bankası","Garanti BBVA","Yapı Kredi","Akbank","QNB","DenizBank","TEB","ING","Kuveyt Türk","Türkiye Finans","Albaraka Türk","Şekerbank","Fibabanka","Anadolubank","HSBC","Odeabank","Enpara","Alternatif Bank","Burgan Bank","Diğer")
private fun bfMoney(v:Double)=NumberFormat.getCurrencyInstance(Locale("tr","TR")).format(v)
private fun bfNum(v:String)=v.trim().replace(".","").replace(',','.').toDoubleOrNull() ?: 0.0
private val bfNavy=Color(0xFF0A1020)
private val bfPanel=Color(0xFF17243A)
private val bfPanel2=Color(0xFF1D2D46)
private val bfGold=Color(0xFFFFC66D)
private val bfTeal=Color(0xFF20D6C2)
private val bfRed=Color(0xFFFF718B)
private val bfText=Color(0xFFF1F5FF)
private val bfMuted=Color(0xFFAAB6C9)
private data class BFAccount(val id:String,val bank:String,val title:String,val balance:Double,val kmhLimit:Double,val kmhDebt:Double)
private data class BFCard(val id:String,val bank:String,val title:String,val limit:Double,val debt:Double,val statement:Double,val minimum:Double,val due:String)
private data class BFLoan(val id:String,val bank:String,val title:String,val type:String,val remaining:Double,val installment:Double,val rate:Double,val due:String,val count:Int)
private data class BFData(val accounts:List<BFAccount>,val cards:List<BFCard>,val loans:List<BFLoan>)
private fun bfLoad(c:Context,uid:String):BFData {
 val raw=c.getSharedPreferences("suat_finans_$uid",0).getString("banking_v1",null) ?: return BFData(emptyList(),emptyList(),emptyList())
 return try {
  val o=JSONObject(raw); val a=o.optJSONArray("a")?:JSONArray(); val b=o.optJSONArray("b")?:JSONArray(); val l=o.optJSONArray("l")?:JSONArray()
  BFData((0 until a.length()).map{val x=a.getJSONObject(it);BFAccount(x.optString("id"),x.optString("bank"),x.optString("title"),x.optDouble("balance"),x.optDouble("kmhLimit"),x.optDouble("kmhDebt"))},
   (0 until b.length()).map{val x=b.getJSONObject(it);BFCard(x.optString("id"),x.optString("bank"),x.optString("title"),x.optDouble("limit"),x.optDouble("debt"),x.optDouble("statement"),x.optDouble("minimum"),x.optString("due"))},
   (0 until l.length()).map{val x=l.getJSONObject(it);BFLoan(x.optString("id"),x.optString("bank"),x.optString("title"),x.optString("type"),x.optDouble("remaining"),x.optDouble("installment"),x.optDouble("rate"),x.optString("due"),x.optInt("count"))})
 } catch(_:Exception){BFData(emptyList(),emptyList(),emptyList())}
}
private fun bfSave(c:Context,d:BFData,uid:String) {
 val o=JSONObject()
 o.put("a",JSONArray().also{a->d.accounts.forEach{x->a.put(JSONObject().put("id",x.id).put("bank",x.bank).put("title",x.title).put("balance",x.balance).put("kmhLimit",x.kmhLimit).put("kmhDebt",x.kmhDebt))}})
 o.put("b",JSONArray().also{a->d.cards.forEach{x->a.put(JSONObject().put("id",x.id).put("bank",x.bank).put("title",x.title).put("limit",x.limit).put("debt",x.debt).put("statement",x.statement).put("minimum",x.minimum).put("due",x.due))}})
 o.put("l",JSONArray().also{a->d.loans.forEach{x->a.put(JSONObject().put("id",x.id).put("bank",x.bank).put("title",x.title).put("type",x.type).put("remaining",x.remaining).put("installment",x.installment).put("rate",x.rate).put("due",x.due).put("count",x.count))}})
 c.getSharedPreferences("suat_finans_$uid",0).edit().putString("banking_v1",o.toString()).apply()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BankFinancePage(context:Context,uid:String,modifier:Modifier=Modifier) {
 var data by remember(uid) { mutableStateOf(bfLoad(context,uid)) }
 var tab by remember { mutableIntStateOf(0) }
 var form by remember { mutableStateOf(false) }
 var payId by remember { mutableStateOf<String?>(null) }
 var bank by remember { mutableStateOf(bankNames.first()) }
 var title by remember { mutableStateOf("") }
 var v1 by remember { mutableStateOf("") }; var v2 by remember { mutableStateOf("") }; var v3 by remember { mutableStateOf("") }; var v4 by remember { mutableStateOf("") }
 var due by remember { mutableStateOf("") }; var loanType by remember { mutableStateOf("İhtiyaç") }; var count by remember { mutableStateOf("1") }
 fun save(d:BFData){data=d;bfSave(context,d,uid)}
 fun clear(){bank=bankNames.first();title="";v1="";v2="";v3="";v4="";due="";loanType="İhtiyaç";count="1";payId=null}
 val cardLimit=data.cards.sumOf{it.limit}; val cardDebt=data.cards.sumOf{it.debt}
 val kmhLimit=data.accounts.sumOf{it.kmhLimit}; val kmhDebt=data.accounts.sumOf{it.kmhDebt}
 val loanDebt=data.loans.sumOf{it.remaining}; val monthlyLoans=data.loans.sumOf{it.installment}
 val totalDebt=cardDebt+kmhDebt+loanDebt
 val availableCard=(cardLimit-cardDebt).coerceAtLeast(0.0)
 val usedRate=if(cardLimit>0) cardDebt/cardLimit*100 else 0.0
 val banks=(data.accounts.map{it.bank}+data.cards.map{it.bank}+data.loans.map{it.bank}).distinct().sorted()
 LazyColumn(modifier.fillMaxSize().background(bfNavy).padding(horizontal=14.dp),verticalArrangement=Arrangement.spacedBy(11.dp),contentPadding=PaddingValues(top=14.dp,bottom=110.dp)) {
  item {
   Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
    Text("FİNANSÇIM  /  BANKACILIK",color=bfTeal,fontSize=10.sp,fontWeight=FontWeight.Bold,letterSpacing=1.5.sp)
    Text("Banka & Borç Merkezi",color=bfText,fontSize=23.sp,fontWeight=FontWeight.ExtraBold)
    Text("Hesaplarını, kartlarını ve kredilerini banka bazında tek ekranda izle.",color=bfMuted,fontSize=12.sp)
   }
  }
  item {
   Card(colors=CardDefaults.cardColors(containerColor=bfPanel),shape=RoundedCornerShape(22.dp)) {
    Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
     Text("TOPLAM KAYITLI BORÇ",color=bfMuted,fontSize=11.sp,fontWeight=FontWeight.Bold,letterSpacing=1.sp)
     Text(bfMoney(totalDebt),fontSize=29.sp,color=bfRed,fontWeight=FontWeight.ExtraBold)
     HorizontalDivider(color=Color.White.copy(alpha=.12f))
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
      Column(Modifier.weight(1f)){Text("Kart borcu",color=bfMuted,fontSize=10.sp);Text(bfMoney(cardDebt),color=bfText,fontSize=13.sp,fontWeight=FontWeight.Bold)}
      Column(Modifier.weight(1f)){Text("KMH borcu",color=bfMuted,fontSize=10.sp);Text(bfMoney(kmhDebt),color=bfText,fontSize=13.sp,fontWeight=FontWeight.Bold)}
      Column(Modifier.weight(1f)){Text("Kredi anaparası",color=bfMuted,fontSize=10.sp);Text(bfMoney(loanDebt),color=bfText,fontSize=13.sp,fontWeight=FontWeight.Bold)}
     }
     HorizontalDivider(color=Color.White.copy(alpha=.12f))
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Kart limiti",color=bfMuted,fontSize=12.sp);Text(bfMoney(cardLimit),color=bfText,fontSize=12.sp,fontWeight=FontWeight.SemiBold)}
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Kullanılabilir kart limiti",color=bfMuted,fontSize=12.sp);Text(bfMoney(availableCard),color=bfTeal,fontSize=12.sp,fontWeight=FontWeight.Bold)}
     if(cardLimit>0){LinearProgressIndicator(progress={(usedRate/100).coerceIn(0.0,1.0).toFloat()},modifier=Modifier.fillMaxWidth(),color=bfRed,trackColor=Color.White.copy(alpha=.12f));Text("Kart kullanım oranı  %"+String.format(Locale("tr","TR"),"%.1f",usedRate),color=bfMuted,fontSize=11.sp)}
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("KMH limit / kullanılan",color=bfMuted,fontSize=12.sp);Text(bfMoney(kmhLimit)+" / "+bfMoney(kmhDebt),color=bfText,fontSize=11.sp,fontWeight=FontWeight.SemiBold)}
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Aylık kredi taksitleri",color=bfMuted,fontSize=12.sp);Text(bfMoney(monthlyLoans),color=bfGold,fontSize=12.sp,fontWeight=FontWeight.Bold)}
     Text("Yalnızca uygulamaya senin girdiğin kayıtlar gösterilir; bankalardan otomatik veri çekilmez.",color=bfMuted,fontSize=10.sp,lineHeight=15.sp)
    }
   }
  }
  item {
   Card(colors=CardDefaults.cardColors(containerColor=bfPanel2),shape=RoundedCornerShape(18.dp)) {
    Column(Modifier.fillMaxWidth().padding(13.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
     Text("DENEME VERİLERİ",fontWeight=FontWeight.Bold,color=bfGold,fontSize=12.sp)
     Text("Örnek banka, hesap, kart ve kredi kayıtları [TEST] etiketiyle eklenir; gerçek işlemlerden ve bakiyelerden ayrı tutulur.",fontSize=11.sp,color=bfMuted,lineHeight=16.sp)
     OutlinedButton(onClick={
      val demoAccounts=listOf(BFAccount("TEST-A1","Ziraat Bankası","[TEST] Vadesiz TL",125000.0,50000.0,12000.0),BFAccount("TEST-A2","İş Bankası","[TEST] Maaş hesabı",68500.0,25000.0,0.0),BFAccount("TEST-A3","Garanti BBVA","[TEST] Birikim hesabı",210000.0,0.0,0.0))
      val demoCards=listOf(BFCard("TEST-C1","Ziraat Bankası","[TEST] Bankkart",100000.0,12400.0,9800.0,1960.0,"25.12.2026"),BFCard("TEST-C2","İş Bankası","[TEST] Maximum",150000.0,28600.0,21400.0,4280.0,"28.12.2026"),BFCard("TEST-C3","Garanti BBVA","[TEST] Bonus",200000.0,18350.0,12000.0,2400.0,"05.01.2027"),BFCard("TEST-C4","Ziraat Bankası","[TEST] Bankkart ek kart",50000.0,3200.0,3200.0,640.0,"25.12.2026"))
      val demoLoans=listOf(BFLoan("TEST-L1","Ziraat Bankası","[TEST] İhtiyaç kredisi","İhtiyaç",84000.0,7200.0,3.25,"10.01.2027",12),BFLoan("TEST-L2","İş Bankası","[TEST] Taşıt kredisi","Taşıt",215000.0,14500.0,2.95,"15.01.2027",18),BFLoan("TEST-L3","Garanti BBVA","[TEST] Konut kredisi","Konut",680000.0,22500.0,2.49,"20.01.2027",36))
      save(data.copy(accounts=data.accounts.filterNot{it.id.startsWith("TEST-")}+demoAccounts,cards=data.cards.filterNot{it.id.startsWith("TEST-")}+demoCards,loans=data.loans.filterNot{it.id.startsWith("TEST-")}+demoLoans))
     },modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(12.dp)){Text("ÖRNEK BANKA VERİSİ YÜKLE",fontWeight=FontWeight.Bold)}
     TextButton(onClick={save(data.copy(accounts=data.accounts.filterNot{it.id.startsWith("TEST-")},cards=data.cards.filterNot{it.id.startsWith("TEST-")},loans=data.loans.filterNot{it.id.startsWith("TEST-")}))},modifier=Modifier.fillMaxWidth()){Text("TEST BANKA VERİLERİNİ TEMİZLE",color=bfRed)}
    }
   }
  }
  item {
   Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
    Text("BANKA GÖRÜNÜMÜ",color=bfGold,fontSize=11.sp,fontWeight=FontWeight.ExtraBold,letterSpacing=1.2.sp)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
     listOf("Bankalar","Hesaplar","Kartlar","Krediler","Hesapla","Vade").forEachIndexed{i,s->
      FilterChip(selected=tab==i,onClick={tab=i},label={Text(s,fontSize=11.sp,fontWeight=FontWeight.SemiBold)},modifier=Modifier.weight(1f))
     }
    }
   }
  }
  if(tab in 1..3)item {
   Button(onClick={clear();form=true},modifier=Modifier.fillMaxWidth().heightIn(min=50.dp),shape=RoundedCornerShape(14.dp),colors=ButtonDefaults.buttonColors(containerColor=bfTeal,contentColor=bfNavy)) {
    Icon(Icons.Default.Add,null);Spacer(Modifier.width(7.dp));Text(if(tab==1)"Banka hesabı ekle" else if(tab==2)"Kredi kartı ekle" else "Kredi ekle",fontWeight=FontWeight.Bold)
   }
  }
  if(tab==4)item { CreditCenterScreen(Modifier.fillMaxWidth().height(760.dp)) }
  if(tab==5)item {
   val today=LocalDate.now()
   val fmt=DateTimeFormatter.ofPattern("dd.MM.yyyy")
   val dueRows=(data.cards.mapNotNull { x -> try { val d=LocalDate.parse(x.due,fmt); Triple(d,"Kredi kartı · ${x.bank} · ${x.title}",x.minimum) } catch(_:Exception){null} } +
    data.loans.mapNotNull { x -> try { val d=LocalDate.parse(x.due,fmt); Triple(d,"Kredi taksiti · ${x.bank} · ${x.title}",x.installment) } catch(_:Exception){null} }).sortedBy{it.first}
   val overdue=dueRows.filter{it.first.isBefore(today)}
   val next7=dueRows.filter{!it.first.isBefore(today)&&ChronoUnit.DAYS.between(today,it.first)<=7}
   Card(colors=CardDefaults.cardColors(containerColor=bfPanel),shape=RoundedCornerShape(18.dp)) {
    Column(Modifier.fillMaxWidth().padding(15.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
     Text("ÖDEME TAKVİMİ",color=bfGold,fontWeight=FontWeight.ExtraBold,fontSize=12.sp)
     Text("Yaklaşan ve geçmiş tarihli kart/kredi ödemeleri",color=bfMuted,fontSize=11.sp)
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Gecikmiş kayıt",color=bfMuted);Text("${overdue.size}",color=bfRed,fontWeight=FontWeight.Bold)}
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Önümüzdeki 7 gün",color=bfMuted);Text("${next7.size}",color=bfGold,fontWeight=FontWeight.Bold)}
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Listelenen ödeme toplamı",color=bfMuted);Text(bfMoney(dueRows.sumOf{it.third}),color=bfTeal,fontWeight=FontWeight.Bold)}
    }
   }
   if(dueRows.isEmpty()) {
    Text("Vade takvimini görmek için kart ve kredi kayıtlarına gg.AA.yyyy biçiminde ödeme tarihi gir.",color=bfMuted,fontSize=12.sp)
   } else {
    dueRows.forEach { entry ->
     val days=ChronoUnit.DAYS.between(today,entry.first)
     Card(colors=CardDefaults.cardColors(containerColor=bfPanel2),shape=RoundedCornerShape(14.dp)) {
      Column(Modifier.fillMaxWidth().padding(13.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
       Text(entry.second,color=bfText,fontWeight=FontWeight.Bold,fontSize=13.sp)
       Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
        Text(entry.first.format(fmt),color=bfMuted,fontSize=11.sp)
        Text(if(days<0) "${-days} gün gecikmiş" else if(days==0L) "Bugün" else "${days} gün kaldı",color=if(days<0)bfRed else if(days<=7)bfGold else bfTeal,fontWeight=FontWeight.Bold,fontSize=11.sp)
       }
       Text("Planlanan ödeme: ${bfMoney(entry.third)}",color=bfText,fontSize=12.sp)
      }
     }
    }
   }
  }
  if(tab==0 && banks.isNotEmpty()) {
   banks.forEach { bankName ->
    val accounts=data.accounts.filter{it.bank==bankName};val cards=data.cards.filter{it.bank==bankName};val loans=data.loans.filter{it.bank==bankName}
    item(key="bank-$bankName") {
     Card(colors=CardDefaults.cardColors(containerColor=bfPanel),shape=RoundedCornerShape(18.dp)) {
      Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
       Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)) {
        Surface(shape=RoundedCornerShape(12.dp),color=bfTeal.copy(alpha=.14f)){Icon(Icons.Default.AccountBalance,null,tint=bfTeal,modifier=Modifier.padding(9.dp).size(21.dp))}
        Column(Modifier.weight(1f)){Text(bankName,color=bfText,fontSize=16.sp,fontWeight=FontWeight.ExtraBold);Text("${accounts.size} hesap · ${cards.size} kart · ${loans.size} kredi",color=bfMuted,fontSize=10.sp)}
        Text(bfMoney(cards.sumOf{it.debt}+accounts.sumOf{it.kmhDebt}+loans.sumOf{it.remaining}),color=bfRed,fontSize=12.sp,fontWeight=FontWeight.Bold)
       }
       if(accounts.isNotEmpty()) {
        HorizontalDivider(color=Color.White.copy(alpha=.1f))
        Text("HESAPLAR",color=bfGold,fontSize=10.sp,fontWeight=FontWeight.Bold)
        accounts.forEach{x->Column(verticalArrangement=Arrangement.spacedBy(2.dp)){Text(x.title,color=bfText,fontSize=13.sp,fontWeight=FontWeight.SemiBold);Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Bakiye",color=bfMuted,fontSize=11.sp);Text(bfMoney(x.balance),color=bfTeal,fontSize=12.sp,fontWeight=FontWeight.Bold)};if(x.kmhLimit>0||x.kmhDebt>0)Text("KMH kullanılan / limit: ${bfMoney(x.kmhDebt)} / ${bfMoney(x.kmhLimit)}",color=bfMuted,fontSize=10.sp)}}
       }
       if(cards.isNotEmpty()) {
        HorizontalDivider(color=Color.White.copy(alpha=.1f))
        Text("KREDİ KARTLARI",color=bfGold,fontSize=10.sp,fontWeight=FontWeight.Bold)
        cards.forEach{x->Column(verticalArrangement=Arrangement.spacedBy(3.dp)){Text(x.title,color=bfText,fontSize=13.sp,fontWeight=FontWeight.SemiBold);Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Borç",color=bfMuted,fontSize=11.sp);Text(bfMoney(x.debt),color=bfRed,fontSize=12.sp,fontWeight=FontWeight.Bold)};Text("Limit ${bfMoney(x.limit)} · Kullanılabilir ${bfMoney((x.limit-x.debt).coerceAtLeast(0.0))}",color=bfMuted,fontSize=10.sp);if(x.due.isNotBlank())Text("Son ödeme: ${x.due} · Asgari: ${bfMoney(x.minimum)}",color=bfMuted,fontSize=10.sp)}}
       }
       if(loans.isNotEmpty()) {
        HorizontalDivider(color=Color.White.copy(alpha=.1f))
        Text("KREDİLER",color=bfGold,fontSize=10.sp,fontWeight=FontWeight.Bold)
        loans.forEach{x->Column(verticalArrangement=Arrangement.spacedBy(3.dp)){Text(x.title+" · "+x.type,color=bfText,fontSize=13.sp,fontWeight=FontWeight.SemiBold);Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Kalan anapara",color=bfMuted,fontSize=11.sp);Text(bfMoney(x.remaining),color=bfRed,fontSize=12.sp,fontWeight=FontWeight.Bold)};Text("Aylık taksit ${bfMoney(x.installment)} · Kalan ${x.count} taksit · Sonraki: ${x.due}",color=bfMuted,fontSize=10.sp)}}
       }
      }
     }
    }
   }
  }
  if(tab==0 && banks.isEmpty())item { Card(colors=CardDefaults.cardColors(containerColor=bfPanel)){Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){Text("Henüz banka kaydı yok.",color=bfText,fontWeight=FontWeight.Bold,fontSize=16.sp);Text("Örnek verileri yükleyerek ekranı deneyebilir veya Hesaplar, Kartlar ve Krediler sekmelerinden kendi kayıtlarını ekleyebilirsin.",color=bfMuted,fontSize=12.sp);Button(onClick={tab=1},modifier=Modifier.fillMaxWidth()){Text("İlk banka hesabını ekle")}}} }
  if(tab==1)data.accounts.groupBy{it.bank}.toSortedMap().forEach{(bankName,rows)->
   item(key="account-group-$bankName"){Card(colors=CardDefaults.cardColors(containerColor=bfPanel2),shape=RoundedCornerShape(15.dp)){Column(Modifier.fillMaxWidth().padding(13.dp)){Text(bankName,color=bfGold,fontWeight=FontWeight.Bold,fontSize=15.sp);Text("${rows.size} hesap · Toplam bakiye ${bfMoney(rows.sumOf{it.balance})}",color=bfText,fontSize=12.sp);Text("KMH borcu ${bfMoney(rows.sumOf{it.kmhDebt})} / Limit ${bfMoney(rows.sumOf{it.kmhLimit})}",color=bfMuted,fontSize=11.sp)}}}
   items(rows,key={it.id}){x->Card(colors=CardDefaults.cardColors(containerColor=bfPanel),shape=RoundedCornerShape(14.dp)){Column(Modifier.fillMaxWidth().padding(13.dp)){Text(x.title,color=bfText,fontWeight=FontWeight.Bold);Text("Bakiye "+bfMoney(x.balance),color=bfTeal);Text("KMH "+bfMoney(x.kmhDebt)+" / "+bfMoney(x.kmhLimit),color=bfMuted,fontSize=11.sp);TextButton(onClick={save(data.copy(accounts=data.accounts.filterNot{it.id==x.id}))}){Icon(Icons.Default.Delete,null);Text("Sil")}}}}
  }
  if(tab==2)data.cards.groupBy{it.bank}.toSortedMap().forEach{(bankName,rows)->
   item(key="card-group-$bankName"){Card(colors=CardDefaults.cardColors(containerColor=bfPanel2),shape=RoundedCornerShape(15.dp)){Column(Modifier.fillMaxWidth().padding(13.dp)){Text(bankName,color=bfGold,fontWeight=FontWeight.Bold,fontSize=15.sp);Text("${rows.size} kart · Toplam borç ${bfMoney(rows.sumOf{it.debt})}",color=bfText,fontSize=12.sp);Text("Limit ${bfMoney(rows.sumOf{it.limit})} · Kullanılabilir ${bfMoney(rows.sumOf{(it.limit-it.debt).coerceAtLeast(0.0)})}",color=bfMuted,fontSize=11.sp)}}}
   items(rows,key={it.id}){x->Card(colors=CardDefaults.cardColors(containerColor=bfPanel),shape=RoundedCornerShape(14.dp)){Column(Modifier.fillMaxWidth().padding(13.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){Text(x.title,color=bfText,fontWeight=FontWeight.Bold);Text("Güncel borç "+bfMoney(x.debt)+" · Dönem borcu "+bfMoney(x.statement),color=bfText,fontSize=12.sp);Text("Limit "+bfMoney(x.limit)+" · Kullanılabilir "+bfMoney((x.limit-x.debt).coerceAtLeast(0.0)),color=bfMuted,fontSize=11.sp);Text("Asgari "+bfMoney(x.minimum)+" · Son ödeme "+x.due,color=bfMuted,fontSize=11.sp);if(x.limit>0)LinearProgressIndicator(progress={(x.debt/x.limit).coerceIn(0.0,1.0).toFloat()},modifier=Modifier.fillMaxWidth(),color=bfRed);Row{TextButton(onClick={payId=x.id;v1=""}){Text("Ödeme gir")};TextButton(onClick={save(data.copy(cards=data.cards.filterNot{it.id==x.id}))}){Text("Sil",color=bfRed)}}}}}
  }
  if(tab==3)data.loans.groupBy{it.bank}.toSortedMap().forEach{(bankName,rows)->
   item(key="loan-group-$bankName"){Card(colors=CardDefaults.cardColors(containerColor=bfPanel2),shape=RoundedCornerShape(15.dp)){Column(Modifier.fillMaxWidth().padding(13.dp)){Text(bankName,color=bfGold,fontWeight=FontWeight.Bold,fontSize=15.sp);Text("${rows.size} kredi · Kalan anapara ${bfMoney(rows.sumOf{it.remaining})}",color=bfText,fontSize=12.sp);Text("Aylık taksit toplamı ${bfMoney(rows.sumOf{it.installment})}",color=bfMuted,fontSize=11.sp)}}}
   items(rows,key={it.id}){x->Card(colors=CardDefaults.cardColors(containerColor=bfPanel),shape=RoundedCornerShape(14.dp)){Column(Modifier.fillMaxWidth().padding(13.dp)){Text(x.title+" ("+x.type+")",color=bfText,fontWeight=FontWeight.Bold);Text("Kalan anapara "+bfMoney(x.remaining),color=bfRed);Text("Taksit "+bfMoney(x.installment)+" · Faiz %"+x.rate+" · Kalan "+x.count,color=bfMuted,fontSize=11.sp);Text("Sonraki ödeme "+x.due,color=bfMuted,fontSize=11.sp);TextButton(onClick={payId=x.id;v1=""}){Text("Taksit ödemesi gir")};TextButton(onClick={save(data.copy(loans=data.loans.filterNot{it.id==x.id}))}){Text("Sil",color=bfRed)}}}}
  }
  if((tab==1&&data.accounts.isEmpty())||(tab==2&&data.cards.isEmpty())||(tab==3&&data.loans.isEmpty()))item{Text("Bu kategoride henüz kayıt yok.",color=bfMuted,fontSize=13.sp)}
 }
 if(form) AlertDialog(onDismissRequest={form=false},title={Text("Yeni "+if(tab==1)"banka hesabı" else if(tab==2)"kredi kartı" else "kredi")},text={
  Column(verticalArrangement=Arrangement.spacedBy(7.dp)){
   var expanded by remember{mutableStateOf(false)}
   ExposedDropdownMenuBox(expanded=expanded,onExpandedChange={expanded=!expanded}){OutlinedTextField(bank,{expanded=true},readOnly=true,label={Text("Banka")},modifier=Modifier.menuAnchor().fillMaxWidth());ExposedDropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){bankNames.forEach{DropdownMenuItem(text={Text(it)},onClick={bank=it;expanded=false})}}}
   OutlinedTextField(title,{title=it},label={Text("Hesap / kart / kredi adı")},modifier=Modifier.fillMaxWidth())
   if(tab==1){OutlinedTextField(v1,{v1=it},label={Text("Bakiye")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth());OutlinedTextField(v2,{v2=it},label={Text("KMH limiti")},modifier=Modifier.fillMaxWidth());OutlinedTextField(v3,{v3=it},label={Text("KMH kullanılan")},modifier=Modifier.fillMaxWidth())}
   if(tab==2){OutlinedTextField(v1,{v1=it},label={Text("Kart limiti")},modifier=Modifier.fillMaxWidth());OutlinedTextField(v2,{v2=it},label={Text("Güncel borç")},modifier=Modifier.fillMaxWidth());OutlinedTextField(v3,{v3=it},label={Text("Dönem borcu")},modifier=Modifier.fillMaxWidth());OutlinedTextField(v4,{v4=it},label={Text("Asgari ödeme")},modifier=Modifier.fillMaxWidth());OutlinedTextField(due,{due=it},label={Text("Son ödeme tarihi")},modifier=Modifier.fillMaxWidth())}
   if(tab==3){OutlinedTextField(loanType,{loanType=it},label={Text("Kredi türü: İhtiyaç / Konut / Taşıt")},modifier=Modifier.fillMaxWidth());OutlinedTextField(v1,{v1=it},label={Text("Kalan anapara")},modifier=Modifier.fillMaxWidth());OutlinedTextField(v2,{v2=it},label={Text("Aylık taksit")},modifier=Modifier.fillMaxWidth());OutlinedTextField(v3,{v3=it},label={Text("Faiz oranı (%)")},modifier=Modifier.fillMaxWidth());OutlinedTextField(count,{count=it},label={Text("Kalan taksit")},modifier=Modifier.fillMaxWidth());OutlinedTextField(due,{due=it},label={Text("Sonraki ödeme tarihi")},modifier=Modifier.fillMaxWidth())}
  }
 },confirmButton={TextButton(onClick={val id=System.currentTimeMillis().toString();if(title.isNotBlank()){if(tab==1)save(data.copy(accounts=data.accounts+BFAccount(id,bank,title,bfNum(v1),bfNum(v2),bfNum(v3))));if(tab==2)save(data.copy(cards=data.cards+BFCard(id,bank,title,bfNum(v1),bfNum(v2),bfNum(v3),bfNum(v4),due)));if(tab==3)save(data.copy(loans=data.loans+BFLoan(id,bank,title,loanType,bfNum(v1),bfNum(v2),bfNum(v3),due,count.toIntOrNull()?:0)))};form=false}){Text("Kaydet")}},dismissButton={TextButton(onClick={form=false}){Text("Vazgeç")}})
 if(payId!=null) AlertDialog(onDismissRequest={payId=null},title={Text("Ödeme kaydı")},text={OutlinedTextField(v1,{v1=it},label={Text("Ödenen tutar (TL)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))},confirmButton={TextButton(onClick={val p=bfNum(v1);val id=payId;if(p>0&&id!=null){if(tab==2)save(data.copy(cards=data.cards.map{if(it.id==id)it.copy(debt=(it.debt-p).coerceAtLeast(0.0),statement=(it.statement-p).coerceAtLeast(0.0),minimum=(it.minimum-p).coerceAtLeast(0.0))else it}));if(tab==3)save(data.copy(loans=data.loans.map{if(it.id==id)it.copy(remaining=(it.remaining-p).coerceAtLeast(0.0),count=(it.count-1).coerceAtLeast(0))else it}))};payId=null}){Text("Kaydet")}},dismissButton={TextButton(onClick={payId=null}){Text("İptal")}})
}
