package com.suat.finans

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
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

private val bankNames = listOf("Ziraat Bankası","Halkbank","VakıfBank","İş Bankası","Garanti BBVA","Yapı Kredi","Akbank","QNB","DenizBank","TEB","ING","Kuveyt Türk","Türkiye Finans","Albaraka Türk","Şekerbank","Fibabanka","Anadolubank","HSBC","Odeabank","Enpara","Alternatif Bank","Burgan Bank","Diğer")
private fun bfMoney(v:Double)=NumberFormat.getCurrencyInstance(Locale("tr","TR")).format(v)
private fun bfNum(v:String)=v.trim().replace(".","").replace(',','.').toDoubleOrNull() ?: 0.0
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
 val cardLimit=data.cards.sumOf{it.limit}; val cardDebt=data.cards.sumOf{it.debt}; val kmhLimit=data.accounts.sumOf{it.kmhLimit}; val kmhDebt=data.accounts.sumOf{it.kmhDebt}; val loanDebt=data.loans.sumOf{it.remaining}
 LazyColumn(modifier.fillMaxSize().padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp),contentPadding=PaddingValues(bottom=90.dp)) {
  item{Text("BANKA & BORÇ MERKEZİ",fontWeight=FontWeight.ExtraBold,fontSize=19.sp)}
  item{Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF18243A))){Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
   Text("TOPLAM KAYITLI BORÇ",color=Color.LightGray,fontSize=10.sp);Text(bfMoney(cardDebt+kmhDebt+loanDebt),fontSize=25.sp,color=Color(0xFFFF718B),fontWeight=FontWeight.Bold)
   Text("Kart borcu: "+bfMoney(cardDebt)+"  |  KMH: "+bfMoney(kmhDebt));Text("Kalan kredi anaparası: "+bfMoney(loanDebt))
   Text("Kart limiti: "+bfMoney(cardLimit)+"  |  Kullanılabilir: "+bfMoney((cardLimit-cardDebt).coerceAtLeast(0.0)))
   Text("Kart kullanım oranı: "+(if(cardLimit>0) String.format(Locale("tr","TR"),"%.1f%%",cardDebt/cardLimit*100) else "Limit girilmedi"))
   Text("KMH limiti: "+bfMoney(kmhLimit)+"  |  Kullanılan: "+bfMoney(kmhDebt))
   Text("Aylık kredi taksiti: "+bfMoney(data.loans.sumOf{it.installment}))
   Text("Bu ekran yalnızca sizin girdiğiniz kayıtları toplar; bankalardan otomatik veri çekmez.",fontSize=10.sp,color=Color.Gray)
  }}}
  item {
   Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF13243B))) {
    Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
     Text("TEST BANKA VERİLERİ",fontWeight=FontWeight.Bold,color=Color(0xFFFFC85A),fontSize=12.sp)
     Text("Banka gruplarını, hesap/kart/KMH/kredi toplamlarını denemek için örnek kayıtlar ekler. [TEST] kayıtları gerçek verilerden ayrıdır.",fontSize=10.sp,color=Color.LightGray)
     OutlinedButton(onClick={
      val demoAccounts=listOf(
       BFAccount("TEST-A1","Ziraat Bankası","[TEST] Vadesiz TL",125000.0,50000.0,12000.0),
       BFAccount("TEST-A2","İş Bankası","[TEST] Maaş hesabı",68500.0,25000.0,0.0),
       BFAccount("TEST-A3","Garanti BBVA","[TEST] Birikim hesabı",210000.0,0.0,0.0))
      val demoCards=listOf(
       BFCard("TEST-C1","Ziraat Bankası","[TEST] Bankkart",100000.0,12400.0,9800.0,1960.0,"25.12.2026"),
       BFCard("TEST-C2","İş Bankası","[TEST] Maximum",150000.0,28600.0,21400.0,4280.0,"28.12.2026"),
       BFCard("TEST-C3","Garanti BBVA","[TEST] Bonus",200000.0,18350.0,12000.0,2400.0,"05.01.2027"),
       BFCard("TEST-C4","Ziraat Bankası","[TEST] Bankkart ek kart",50000.0,3200.0,3200.0,640.0,"25.12.2026"))
      val demoLoans=listOf(
       BFLoan("TEST-L1","Ziraat Bankası","[TEST] İhtiyaç kredisi","İhtiyaç",84000.0,7200.0,3.25,"10.01.2027",12),
       BFLoan("TEST-L2","İş Bankası","[TEST] Taşıt kredisi","Taşıt",215000.0,14500.0,2.95,"15.01.2027",18),
       BFLoan("TEST-L3","Garanti BBVA","[TEST] Konut kredisi","Konut",680000.0,22500.0,2.49,"20.01.2027",36))
      save(data.copy(accounts=(data.accounts.filterNot{it.id.startsWith("TEST-")}+demoAccounts),cards=(data.cards.filterNot{it.id.startsWith("TEST-")}+demoCards),loans=(data.loans.filterNot{it.id.startsWith("TEST-")}+demoLoans)))
     },modifier=Modifier.fillMaxWidth()){Text("ÖRNEK BANKA / KART / KREDİ VERİSİ YÜKLE")}
     TextButton(onClick={save(data.copy(accounts=data.accounts.filterNot{it.id.startsWith("TEST-")},cards=data.cards.filterNot{it.id.startsWith("TEST-")},loans=data.loans.filterNot{it.id.startsWith("TEST-")}))},modifier=Modifier.fillMaxWidth()){Text("TEST BANKA VERİLERİNİ TEMİZLE",color=Color(0xFFFF718B))}
    }
   }
  }
  item{Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf("Hesaplar","Kartlar","Krediler","Kredi Hesapla").forEachIndexed{i,s->FilterChip(selected=tab==i,onClick={tab=i},label={Text(s)})}}}
  if(tab!=3)item{Button(onClick={clear();form=true},modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.Add,null);Text(if(tab==0)"Banka hesabı ekle" else if(tab==1)"Kredi kartı ekle" else "Kredi ekle")}}
  if(tab==3) item { CreditCenterScreen(Modifier.fillMaxWidth().height(700.dp)) }
  if(tab==0) data.accounts.groupBy{it.bank}.toSortedMap().forEach{(bankName,rows)->
   item(key="account-group-$bankName"){Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF172A43))){Column(Modifier.fillMaxWidth().padding(13.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){Text(bankName,fontWeight=FontWeight.ExtraBold,fontSize=16.sp,color=Color(0xFFFFC85A));Text("${rows.size} hesap · Toplam bakiye ${bfMoney(rows.sumOf{it.balance})}",fontSize=12.sp);Text("KMH borcu ${bfMoney(rows.sumOf{it.kmhDebt})} / Limit ${bfMoney(rows.sumOf{it.kmhLimit})}",fontSize=11.sp,color=Color.LightGray)}}}
   items(rows,key={it.id}){x->Card{Column(Modifier.padding(12.dp)){Text(x.title,fontWeight=FontWeight.Bold);Text("Bakiye "+bfMoney(x.balance));Text("KMH "+bfMoney(x.kmhDebt)+" / "+bfMoney(x.kmhLimit));Row{TextButton(onClick={save(data.copy(accounts=data.accounts.filterNot{it.id==x.id}))}){Icon(Icons.Default.Delete,null);Text("Sil")}}}}}
  }
  if(tab==1) data.cards.groupBy{it.bank}.toSortedMap().forEach{(bankName,rows)->
   item(key="card-group-$bankName"){Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF172A43))){Column(Modifier.fillMaxWidth().padding(13.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){Text(bankName,fontWeight=FontWeight.ExtraBold,fontSize=16.sp,color=Color(0xFFFFC85A));Text("${rows.size} kart · Toplam borç ${bfMoney(rows.sumOf{it.debt})}",fontSize=12.sp);Text("Toplam limit ${bfMoney(rows.sumOf{it.limit})} · Kullanılabilir ${bfMoney(rows.sumOf{(it.limit-it.debt).coerceAtLeast(0.0)})}",fontSize=11.sp,color=Color.LightGray)}}}
   items(rows,key={it.id}){x->Card{Column(Modifier.padding(12.dp)){Text(x.title,fontWeight=FontWeight.Bold);Text("Güncel borç "+bfMoney(x.debt)+" · Dönem borcu "+bfMoney(x.statement));Text("Limit "+bfMoney(x.limit)+" · Kullanılabilir "+bfMoney((x.limit-x.debt).coerceAtLeast(0.0)));Text("Asgari "+bfMoney(x.minimum)+" · Son ödeme "+x.due);if(x.limit>0)LinearProgressIndicator(progress={(x.debt/x.limit).coerceIn(0.0,1.0).toFloat()});Row{TextButton(onClick={payId=x.id;v1=""}){Text("Ödeme gir")};TextButton(onClick={save(data.copy(cards=data.cards.filterNot{it.id==x.id}))}){Text("Sil")}}}}}
  }
  if(tab==2) data.loans.groupBy{it.bank}.toSortedMap().forEach{(bankName,rows)->
   item(key="loan-group-$bankName"){Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF172A43))){Column(Modifier.fillMaxWidth().padding(13.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){Text(bankName,fontWeight=FontWeight.ExtraBold,fontSize=16.sp,color=Color(0xFFFFC85A));Text("${rows.size} kredi · Kalan anapara ${bfMoney(rows.sumOf{it.remaining})}",fontSize=12.sp);Text("Aylık taksit toplamı ${bfMoney(rows.sumOf{it.installment})}",fontSize=11.sp,color=Color.LightGray)}}}
   items(rows,key={it.id}){x->Card{Column(Modifier.padding(12.dp)){Text(x.title+" ("+x.type+")",fontWeight=FontWeight.Bold);Text("Kalan anapara "+bfMoney(x.remaining));Text("Taksit "+bfMoney(x.installment)+" · Faiz %"+x.rate+" · Kalan "+x.count);Text("Sonraki ödeme "+x.due);TextButton(onClick={payId=x.id;v1=""}){Text("Taksit ödemesi gir")};TextButton(onClick={save(data.copy(loans=data.loans.filterNot{it.id==x.id}))}){Text("Sil")}}}}
  }
  if((tab==0&&data.accounts.isEmpty())||(tab==1&&data.cards.isEmpty())||(tab==2&&data.loans.isEmpty()))item{Text("Henüz kayıt yok.",color=Color.Gray)}
 }
 if(form) AlertDialog(onDismissRequest={form=false},title={Text("Yeni "+if(tab==0)"banka hesabı" else if(tab==1)"kredi kartı" else "kredi")},text={
  Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
   var expanded by remember{mutableStateOf(false)}
   ExposedDropdownMenuBox(expanded=expanded,onExpandedChange={expanded=!expanded}){OutlinedTextField(bank,{expanded=true},readOnly=true,label={Text("Banka")},modifier=Modifier.menuAnchor().fillMaxWidth());ExposedDropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){bankNames.forEach{DropdownMenuItem(text={Text(it)},onClick={bank=it;expanded=false})}}}
   OutlinedTextField(title,{title=it},label={Text("Hesap / kart / kredi adı")})
   if(tab==0){OutlinedTextField(v1,{v1=it},label={Text("Bakiye")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal));OutlinedTextField(v2,{v2=it},label={Text("KMH limiti")});OutlinedTextField(v3,{v3=it},label={Text("KMH kullanılan")})}
   if(tab==1){OutlinedTextField(v1,{v1=it},label={Text("Kart limiti")});OutlinedTextField(v2,{v2=it},label={Text("Güncel borç")});OutlinedTextField(v3,{v3=it},label={Text("Dönem borcu")});OutlinedTextField(v4,{v4=it},label={Text("Asgari ödeme")});OutlinedTextField(due,{due=it},label={Text("Son ödeme tarihi")})}
   if(tab==2){OutlinedTextField(loanType,{loanType=it},label={Text("Kredi türü: İhtiyaç / Konut / Taşıt")});OutlinedTextField(v1,{v1=it},label={Text("Kalan anapara")});OutlinedTextField(v2,{v2=it},label={Text("Aylık taksit")});OutlinedTextField(v3,{v3=it},label={Text("Faiz oranı (%)")});OutlinedTextField(count,{count=it},label={Text("Kalan taksit")});OutlinedTextField(due,{due=it},label={Text("Sonraki ödeme tarihi")})}
  }
 },confirmButton={TextButton(onClick={val id=System.currentTimeMillis().toString();if(title.isNotBlank()){if(tab==0)save(data.copy(accounts=data.accounts+BFAccount(id,bank,title,bfNum(v1),bfNum(v2),bfNum(v3))));if(tab==1)save(data.copy(cards=data.cards+BFCard(id,bank,title,bfNum(v1),bfNum(v2),bfNum(v3),bfNum(v4),due)));if(tab==2)save(data.copy(loans=data.loans+BFLoan(id,bank,title,loanType,bfNum(v1),bfNum(v2),bfNum(v3),due,count.toIntOrNull()?:0)))};form=false}){Text("Kaydet")}},dismissButton={TextButton(onClick={form=false}){Text("Vazgeç")}})
 if(payId!=null) AlertDialog(onDismissRequest={payId=null},title={Text("Ödeme kaydı")},text={OutlinedTextField(v1,{v1=it},label={Text("Ödenen tutar (TL)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))},confirmButton={TextButton(onClick={val p=bfNum(v1);val id=payId;if(p>0&&id!=null){if(tab==1)save(data.copy(cards=data.cards.map{if(it.id==id)it.copy(debt=(it.debt-p).coerceAtLeast(0.0),statement=(it.statement-p).coerceAtLeast(0.0),minimum=(it.minimum-p).coerceAtLeast(0.0))else it}));if(tab==2)save(data.copy(loans=data.loans.map{if(it.id==id)it.copy(remaining=(it.remaining-p).coerceAtLeast(0.0),count=(it.count-1).coerceAtLeast(0))else it}))};payId=null}){Text("Kaydet")}},dismissButton={TextButton(onClick={payId=null}){Text("İptal")}})
}
