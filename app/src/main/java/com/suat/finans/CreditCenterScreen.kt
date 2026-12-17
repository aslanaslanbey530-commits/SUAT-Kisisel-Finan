package com.suat.finans

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.util.Locale

private data class LoanQuote(val bank:String,val rate:Double,val monthly:Double,val total:Double)
private fun loanMoney(v:Double)=NumberFormat.getCurrencyInstance(Locale("tr","TR")).format(v)
private fun loanNumber(s:String)=s.trim().replace(".","").replace(',','.').toDoubleOrNull() ?: 0.0
private fun loanPayment(principal:Double,monthlyRate:Double,months:Int):Double {
 if(principal<=0||months<=0)return 0.0
 if(monthlyRate<=0)return principal/months
 val factor=Math.pow(1.0+monthlyRate,months.toDouble())
 return principal*monthlyRate*factor/(factor-1.0)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CreditCenterScreen(modifier:Modifier=Modifier) {
 var type by remember { mutableStateOf("İhtiyaç") }
 var amountText by remember { mutableStateOf("100000") }
 var monthsText by remember { mutableStateOf("12") }
 var rateText by remember { mutableStateOf("3,99") }
 var bankText by remember { mutableStateOf("") }
 var quoteRate by remember { mutableStateOf("") }
 var quotes by remember { mutableStateOf(listOf<LoanQuote>()) }
 var message by remember { mutableStateOf("") }
 val amount=loanNumber(amountText)
 val months=monthsText.toIntOrNull()?.coerceIn(1,360) ?: 0
 val rate=loanNumber(rateText)
 val monthly=loanPayment(amount,rate/100.0,months)
 val total=monthly*months
 LazyColumn(modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp,12.dp,16.dp,32.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
  item {
   Column(verticalArrangement=Arrangement.spacedBy(5.dp)) {
    Text("FİNANSÇIM · KREDİ MERKEZİ",color=Color(0xFF20D6C2),fontSize=10.sp,fontWeight=FontWeight.Bold,letterSpacing=1.8.sp)
    Text("Kredi hesapla & karşılaştır",fontSize=24.sp,fontWeight=FontWeight.ExtraBold,color=Color(0xFFF1F5FF))
    Text("İhtiyaç, taşıt ve konut kredileri için kendi tekliflerini hesapla.",fontSize=12.sp,color=Color(0xFF8995AD))
   }
  }
  item {
   Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF151D31)),shape=RoundedCornerShape(22.dp)) {
    Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
     Text("KREDİ HESAPLAMA",fontWeight=FontWeight.Bold,color=Color(0xFFFFC66D),fontSize=11.sp)
     Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) { listOf("İhtiyaç","Taşıt","Konut").forEach { FilterChip(selected=type==it,onClick={type=it},label={Text(it)}) } }
     OutlinedTextField(amountText,{amountText=it},modifier=Modifier.fillMaxWidth(),label={Text("Kredi tutarı (TL)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true)
     OutlinedTextField(monthsText,{monthsText=it.filter(Char::isDigit).take(3)},modifier=Modifier.fillMaxWidth(),label={Text("Vade (ay)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),singleLine=true)
     OutlinedTextField(rateText,{rateText=it},modifier=Modifier.fillMaxWidth(),label={Text("Aylık faiz oranı (%)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true)
     Text("Faiz oranını bankanın yazılı teklifinden gir. Vergi, tahsis ücreti, sigorta ve diğer masraflar bu yaklaşık hesaba dahil değildir.",color=Color(0xFF8995AD),fontSize=11.sp)
    }
   }
  }
  item {
   Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF173B38)),shape=RoundedCornerShape(22.dp)) {
    Column(Modifier.fillMaxWidth().padding(17.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
     Text("TAHMİNİ ÖDEME PLANI",color=Color(0xFF9CE8D5),fontSize=10.sp,fontWeight=FontWeight.Bold)
     Text(loanMoney(monthly),fontSize=29.sp,fontWeight=FontWeight.ExtraBold,color=Color.White)
     Text("Aylık taksit",color=Color.White.copy(.75f),fontSize=12.sp)
     HorizontalDivider(color=Color.White.copy(.2f))
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Toplam geri ödeme",color=Color.White.copy(.8f));Text(loanMoney(total),color=Color.White,fontWeight=FontWeight.Bold)}
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Toplam faiz",color=Color.White.copy(.8f));Text(loanMoney((total-amount).coerceAtLeast(0.0)),color=Color(0xFFFFC66D),fontWeight=FontWeight.Bold)}
     Text("Hesaplama eşit taksitli standart anüite formülüdür; bankanın kesin ödeme planı değildir.",color=Color.White.copy(.7f),fontSize=10.sp)
    }
   }
  }
  item {
   Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF151D31)),shape=RoundedCornerShape(20.dp)) {
    Column(Modifier.fillMaxWidth().padding(15.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
     Text("BANKA TEKLİFİ EKLE & KIYASLA",fontWeight=FontWeight.Bold,color=Color(0xFFFFC66D),fontSize=11.sp)
     OutlinedTextField(bankText,{bankText=it},modifier=Modifier.fillMaxWidth(),label={Text("Banka adı")},singleLine=true)
     OutlinedTextField(quoteRate,{quoteRate=it},modifier=Modifier.fillMaxWidth(),label={Text("Bankanın aylık faiz oranı (%)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true)
     Button(onClick={
      val r=loanNumber(quoteRate)
      if(bankText.isBlank()||r<=0||amount<=0||months<=0) message="Banka, tutar, vade ve geçerli faiz oranını gir."
      else {val p=loanPayment(amount,r/100.0,months);quotes=quotes+LoanQuote(bankText.trim(),r,p,p*months);bankText="";quoteRate="";message="Teklif karşılaştırmaya eklendi."}
     },modifier=Modifier.fillMaxWidth()){Text("Teklifi karşılaştırmaya ekle")}
     if(message.isNotBlank()) Text(message,color=Color(0xFF9CE8D5),fontSize=11.sp)
    }
   }
  }
  if(quotes.isNotEmpty()) {
   item { Text("KAYITLI TEKLİFLER · DÜŞÜK TOPLAM ÖDEMEDEN YÜKSEĞE",color=Color(0xFF8995AD),fontSize=10.sp,fontWeight=FontWeight.Bold) }
   items(quotes.sortedBy{it.total}) { q ->
    Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF151D31))) {
     Column(Modifier.fillMaxWidth().padding(13.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
      Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(q.bank,fontWeight=FontWeight.Bold,color=Color(0xFFF1F5FF));Text("%"+String.format(Locale("tr","TR"),"%.2f",q.rate),color=Color(0xFFFFC66D))}
      Text("Aylık taksit: "+loanMoney(q.monthly),color=Color(0xFF20D6C2))
      Text("Toplam: "+loanMoney(q.total),color=Color(0xFFF1F5FF),fontWeight=FontWeight.Bold)
      TextButton(onClick={quotes=quotes.filterNot{it==q}}){Text("Teklifi sil")}
     }
    }
   }
  }
  item { Text("Önemli: Bu ekran kredi onayı veya bankalardan canlı sorgulama yapmaz. Banka faizleri kullanıcı tarafından girilir; onay ve nihai maliyet bankanın değerlendirmesine bağlıdır.",color=Color(0xFF8995AD),fontSize=11.sp) }
 }
}
