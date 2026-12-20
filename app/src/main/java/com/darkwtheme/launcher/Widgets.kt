package com.darkwtheme.launcher

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Bosh ekranga qo'yish mumkin bo'lgan vidjetlar. wide = butun qatorni egallaydi. */
data class WidgetDef(val id: String, val title: String, val desc: String, val wide: Boolean)

val ALL_WIDGETS = listOf(
    WidgetDef("battery", "Batareya", "Zaryad foizi va zaryadlanish holati", false),
    WidgetDef("storage", "Xotira", "Ichki xotira va RAM bandligi", false),
    WidgetDef("year", "Yangi yilgacha", "Necha kun qoldi va yil necha foiz o'tdi", false),
    WidgetDef("stopwatch", "Sekundomer", "Bosing: boshlash/to'xtatish. Bosib turing: nolga", false),
    WidgetDef("week", "Hafta kalendari", "Shu haftaning kunlari, bugun yoritilgan", true),
    WidgetDef("quote", "Kun hikmati", "Har kuni yangi maqol", true),
)

/** Har bir sana uchun bittadan, jami 366 ta hikmat (oxirgisi faqat 29-fevral uchun). Hikmat faqat o'z sanasida chiqadi. */
private val QUOTES = listOf(
    "Ilm — o'lmas boylik.",
    "Mehnatning tagi — rohat.",
    "Yetti o'lchab, bir kes.",
    "Sabr tagi — sariq oltin.",
    "Birlashgan — o'zar, birlashmagan — to'zar.",
    "Oz-oz o'rganib dono bo'lur, qatra-qatra yig'ilib daryo bo'lur.",
    "Bugungi ishni ertaga qoldirma.",
    "Ish — odamning ko'rki.",
    "Har kun — yangi imkoniyat.",
    "Tinch suv — tub bilan, yaxshi odam — dil bilan.",
    "Yaxshi so'z — jon ozig'i.",
    "Qo'rqma, boshla: yo'l yurgan bilan bo'ladi.",
    "Ona yurt — oltin beshik.",
    "Hunar — hunardan unar.",
    "Hunarmand kishi hech qachon och qolmas.",
    "Yaxshi odam yurtning ko'rki.",
    "Mehnat qilsang, rohat ko'rarsan.",
    "Sabrli odam maqsadiga yetar.",
    "Sabr — qiyinchilik kaliti.",
    "Bilim — eng yengil yuk, eng og'ir boylik.",
    "Bugun nima ekkan bo'lsang, ertaga shuni o'rasan.",
    "Katta yo'l birinchi qadamdan boshlanadi.",
    "Kichik qadamlar ham seni oldinga olib boradi.",
    "Har bir tong — yangi sahifa.",
    "Xato qilishdan qo'rqma, to'xtab qolishdan qo'rq.",
    "Yiqilish — mag'lubiyat emas, o'rganish.",
    "Orzu qilish bilan emas, harakat qilish bilan erishiladi.",
    "Maqsadsiz yo'l — manzilsiz safar.",
    "Vaqt — eng qimmat mehmon, uni behuda kutma.",
    "Vaqtni qadrlagan, umrni qadrlaydi.",
    "Kechikkan ish — kechikkan baxt.",
    "Bir ish boshlasang, oxiriga yetkaz.",
    "Boshlash — yarim g'alaba.",
    "Intizom — erkinlikning poydevori.",
    "Odatlaring seni yo'nalishga soladi.",
    "Har kuni ozgina yaxshilanish — yil oxirida katta o'zgarish.",
    "Sog'lik — katta boylik.",
    "Tani sog' — ruhi sog'.",
    "Erta yotib erta turgan, ishda ham oldin yurgan.",
    "Ozgina bo'lsa ham har kuni harakat qil.",
    "Suv ich, ko'proq kul, kamroq xafa bo'l.",
    "Tinch uyqu — eng yaxshi dori.",
    "Kulgi — jon uchun shifo.",
    "Ovqatni me'yorida yesang, umr uzayadi.",
    "Ruhingga ham dam ber, u ham charchaydi.",
    "Sog'liging yaxshi kunlarda qadrla.",
    "Yaxshi niyat — yarim davlat.",
    "Halol mehnat — halol non.",
    "Halollik — eng ishonchli kapital.",
    "Rostgo'y odam hech qachon sharmanda bo'lmas.",
    "Rost gapirgan — yo'ldan adashmas.",
    "Va'daga vafo — odamning ko'rki.",
    "So'zing — sening yuzing.",
    "Yolg'on bilan uzoqqa bormaysan.",
    "Insofli bo'l, insof — yuragingning tinchligi.",
    "Birovning haqidan qo'rq.",
    "Yaxshilik qil, daryoga tashla: baliq biladi, baliq bilmasa Xoliq biladi.",
    "Yaxshilik qilgan yaxshilik ko'rar.",
    "Yomonlikdan qoch, yaxshilikka intil.",
    "Odob — ilmdan avval.",
    "Odobli bola — ota-onaning ko'zi nuri.",
    "Katta bilan katta, kichik bilan kichik bo'l.",
    "Katta-kichikni hurmat qilgan hurmat topadi.",
    "Ustozni hurmat qil — ilm shundan.",
    "Ota-ona rozi bo'lsa, Alloh rozi.",
    "Ona duosi — qo'rg'on.",
    "Ota — tog', ona — bog'.",
    "Onaning bir qadami — jannatning bir qadami.",
    "Oila — baxtning beshigi.",
    "Ahil oila — mustahkam qal'a.",
    "Uy ichida tinchlik bo'lsa, tashqarida kuch bo'ladi.",
    "Farzandga ilm ber, boylik emas.",
    "Bolaga tarbiya — eng yaxshi meros.",
    "Do'st — qiyinchilikda bilinadi.",
    "Yaxshi do'st — hayotning ikkinchi qanoti.",
    "Do'st achitib gapirar, dushman kuldirib.",
    "Do'stlikni asrash — topishdan qiyinroq.",
    "Eski do'st — yangi ikkitadan afzal.",
    "Do'st ko'p bo'lsa, yo'l qisqa bo'ladi.",
    "Do'stingni ayt, kimligingni aytaman.",
    "Mehmon — otangdek aziz.",
    "Mehmon kelsa, baraka keladi.",
    "Qo'shni haqi — Xudo haqi.",
    "Qo'shning tinch — sen tinch.",
    "Mehribonlik — qalblar kaliti.",
    "Ochiq chehra — sadaqa.",
    "Tabassum — eng arzon, eng qimmat sovg'a.",
    "Salom — tinchlik va do'stlik boshlanishi.",
    "Shukr qilgan — to'q, nolagan — och.",
    "Qanoat — tuganmas boylik.",
    "Bor narsangga shukr qil, yo'q narsangga intil.",
    "Qanoatli odam doim to'q.",
    "Boylik — qo'lda, baxt — dilda.",
    "Pul ketar, obro' qolar.",
    "Obro' — umrlik boylik.",
    "Tejamkorlik — uyning ko'rki.",
    "Qatra-qatra suv — daryo, tanga-tanga pul — boylik.",
    "Qarz — og'ir yuk, uni vaqtida to'la.",
    "Kamtarlik — odamning bezagi.",
    "Kamtar bo'l, ammo qadringni bil.",
    "Maqtanchoq — yolg'iz qolar.",
    "Kibr — odamning dushmani.",
    "Mag'rur bo'lma, g'ururli bo'l.",
    "Ulug'lik — kamtarlikda.",
    "Ko'p gapirma, ko'p eshit.",
    "Kam gapir, ko'p ish qil.",
    "Og'ir gap — ichingda, yengil gap — dilingda.",
    "Tilingni tiy, boshing omon bo'lur.",
    "Til — shirin bo'lsa, ilon inidan chiqar.",
    "Yaxshi so'z bilan yurak ochilar.",
    "Avval o'yla, keyin gapir.",
    "Jim turish ham javobdir.",
    "Jahl kelsa, aql ketar.",
    "Jahl — dushman, sabr — do'st.",
    "G'azab bilan boshlangan ish nadomat bilan tugaydi.",
    "Achchiq so'z — yara, shirin so'z — malham.",
    "Kechirim — kuchlilar fazilati.",
    "Kechirishni bilgan odam yengil yuradi.",
    "Ranjish bilan umr qisqaradi.",
    "Yuragingda kek saqlama.",
    "Zararni unut, saboqni eslab qol.",
    "Ertangi kunga umid bilan qara.",
    "Umid — yo'lni yoritadigan chiroq.",
    "Qorong'ulik eng chuqur bo'lganda tong yaqin.",
    "Qiyinchilik — kuchli bo'lish uchun imtihon.",
    "Qiyinchiliksiz muvaffaqiyat bo'lmaydi.",
    "Tog' ham bir kunda yiqilmas.",
    "Har bir buyuk ish mayda ishlardan boshlanadi.",
    "Yengilgan emas, taslim bo'lgan mag'lub.",
    "Yiqilsang, turishni bil.",
    "Yetti marta yiqilib, sakkizinchi marta tur.",
    "Ishonch — yarim kuch.",
    "O'zingga ishon — dunyo ham ishonadi.",
    "O'zingni boshqalar bilan emas, kechagi o'zing bilan solishtir.",
    "Hasad qilma, o'rnak ol.",
    "Birovning yutug'iga quvon, sening ham vaqting keladi.",
    "Muvaffaqiyat — tayyorgarlik va imkoniyat uchrashuvi.",
    "Tayyorgarlik — g'alabaning yarmi.",
    "Rejasiz ish — boshsiz tana.",
    "Reja tuz, so'ng harakat qil.",
    "Avval o'ylab ko'r, so'ng qadam tashla.",
    "Maslahatli to'y tarqamas.",
    "Kengash qilgan kemaga ega bo'lar.",
    "Bir kishining aqli — bir, ikki kishiniki — ikki.",
    "Odam odamga ko'zgu.",
    "Jamoa bilan ishlash — kuchni ko'paytiradi.",
    "Birga bo'lsak, qiyin ishlar ham oson.",
    "Bir qo'l bilan qarsak chalinmas.",
    "Kuch — birlikda.",
    "Ko'pchilik bilan ish bitirsang, g'alaba yaqin.",
    "Yurt tinch — el tinch.",
    "Vatan — eng muqaddas tuyg'u.",
    "Vatanni sevgan — mehnatni sevgan.",
    "Yurtga xizmat — olijanoblik.",
    "Millatning kuchi — uning ilmida.",
    "Til — millatning joni.",
    "Ona tilini asra, u sening ildizing.",
    "Kitob — bilim xazinasi.",
    "Kitob o'qigan — ko'p narsa bilgan.",
    "Yaxshi kitob — eng sodiq do'st.",
    "Bir kitob bir hayot o'rgatadi.",
    "Har kuni kamida bir sahifa o'qi.",
    "O'qish — aqlning ozig'i.",
    "Savol bergan adashmaydi.",
    "So'rab o'rgangan — xor bo'lmas.",
    "O'rganishdan hech qachon uyalma.",
    "Bilmaslik uyat emas, bilishni xohlamaslik uyat.",
    "O'rganganing oz bo'lsa ham, boshqalarga o'rgat.",
    "Ustoz — ikkinchi ota.",
    "Ilm ulashgan sari ko'payadi.",
    "Fikringni charxla, aqling o'tkir bo'lur.",
    "Aql — eng katta boylik.",
    "Aqlli — maslahat tinglar, aqlsiz — o'zinikini qilar.",
    "Donolik — jim turishni bilishda.",
    "Donishmand ko'p ko'rgan emas, ko'p o'ylagan.",
    "Hayot — eng katta maktab.",
    "Tajriba — eng yaxshi ustoz.",
    "Tajribali odam xatoni oldindan ko'radi.",
    "Xatodan o'rgan, takrorlama.",
    "Xato — o'sish belgisi.",
    "Mukammallikni emas, rivojlanishni izla.",
    "Bugun kechagidan yaxshiroq bo'l.",
    "Har kuni bir yangi narsa o'rgan.",
    "O'sish — noqulaylik doirasidan chiqishda.",
    "Qulay joyda katta ish bitmaydi.",
    "Tavakkal qilmagan — yutmagan.",
    "Jasorat — qo'rquvga qaramay harakat qilish.",
    "Jasur odam bir o'lar, qo'rqoq ming marta.",
    "Qo'rquv — faqat ko'zingdagi tuman.",
    "Yo'lga chiq, yo'l o'zi ko'rsatadi.",
    "Birinchi qadam eng og'iri, keyin oson.",
    "Boshlamagan ishning oxiri yo'q.",
    "Harakatdagi odamga baraka yog'ar.",
    "Baraka — halol mehnatda.",
    "Dangasa — hech narsaga erisha olmas.",
    "Dangasalik — o'zingga qilingan eng katta zulm.",
    "Mehnatsevar kishi hech qachon qashshoq bo'lmas.",
    "Terlamasdan non topilmas.",
    "Tirishqoq — tog'ni ham ko'chirar.",
    "Tirishqoqlik — iste'dod ustidan g'alaba qiladi.",
    "Sabr bilan ish qilgan g'alaba qozonar.",
    "Sabr — kuchsizlik emas, kuchning boshqa nomi.",
    "Sabr qil, hamma narsaning o'z vaqti bor.",
    "Hamma narsa o'z vaqtida pishadi.",
    "Shoshilgan ishda xato ko'p.",
    "Sekin yur, ammo to'xtama.",
    "Sekinroq bo'lsa ham, to'g'ri yur.",
    "Oldinga qarab yur, orqaga faqat saboq olish uchun qara.",
    "O'tmish — saboq, kelajak — umid, bugun — imkoniyat.",
    "Kecha o'tdi, ertaga noma'lum, bugun esa seniki.",
    "Bugunni yaxshi yasha, ertaga o'zi yaxshi bo'ladi.",
    "Har kuning bayram bo'lsin, har lahzang qadrli.",
    "Hayot qisqa — yaxshi ishlarga sarfla.",
    "Umr — suvdek oqar, ushlab qololmaysan, ammo mazmun berasan.",
    "Yashash — nafas olish emas, foyda keltirishdir.",
    "Foydali odam — yuz yil yashar.",
    "Yaxshi nom — eng katta meros.",
    "Yaxshi nom bilan o'lgan — o'lmagan.",
    "Ezgu ish izsiz ketmaydi.",
    "Ezgulik — qalbning nuri.",
    "Yaxshilik qil, kutma.",
    "Qo'lingdan kelsa, birovga yordam ber.",
    "Yordam bergan qo'l — baxtli qo'l.",
    "Berish — olishdan zavqliroq.",
    "Saxiy qo'l hech qachon bo'sh qolmas.",
    "Sadaqa — baloni qaytaradi.",
    "Ehtiyojmandga yordam — dilga shifo.",
    "Mehr — mehr bilan javob topadi.",
    "Mehr berganingga mehr qaytadi.",
    "Yurakdan chiqqan so'z yurakka yetadi.",
    "Sevgi — eng katta kuch.",
    "Sevgi bilan qilingan ish mukammal bo'ladi.",
    "Sevgan ish — mehnat emas, huzur.",
    "Qalbing nimani istasa, shuni qil.",
    "Ishingni sev, charchamaysan.",
    "Qilayotgan ishingdan zavq ol.",
    "Quvonch — kichik narsalarda.",
    "Kichik quvonchlarni sezish — baxtning sirlaridan biri.",
    "Baxt — tashqarida emas, ichkarida.",
    "Baxtni izlama, uni yarat.",
    "Baxt — oddiy kunlarning qadrini bilishda.",
    "Tinchlik — eng katta ne'mat.",
    "Tinch qalb — eng yaxshi yostiq.",
    "Ichki xotirjamlik — tashqi boylikdan ustun.",
    "Qalbni tozala — hayot yorishadi.",
    "Fikring toza bo'lsa, ishing ham toza.",
    "Yaxshi o'ylagan — yaxshilik ko'rar.",
    "Musbat fikr — kuchli qurol.",
    "Gaping bilan emas, ishing bilan ko'rsat.",
    "Ish — eng yaxshi so'z.",
    "Gapirish oson, bajarish — mardlik.",
    "So'zdan ko'ra amal kuchli.",
    "Aytgan — qilar, qilgan — bitar.",
    "Ishning ko'zini bilgan — oldinda yurar.",
    "Mas'uliyat — ulg'ayish belgisi.",
    "Mas'uliyatli odam — ishonchli odam.",
    "O'z ishingga o'zing javobgarsan.",
    "Bahona izlama, yechim izla.",
    "Muammoga emas, yechimga e'tibor qarat.",
    "Har bir qiyinchilikda yashirin imkoniyat bor.",
    "Muammo — o'sish pillapoyasi.",
    "Eshik yopilsa, boshqasi ochiladi.",
    "Bir yo'l to'silsa, yuz yo'l bor.",
    "Ijodkor odam doim yo'l topar.",
    "Yangi g'oya — yangi dunyo.",
    "Tasavvur — bilimdan ustun.",
    "Fikr qil, orzu qil, harakat qil.",
    "Orzularing katta bo'lsin, qadamlaring mustahkam.",
    "Katta orzu qil, kichik qadam tashla.",
    "Maqsading aniq bo'lsa, yo'l o'zi topiladi.",
    "Maqsadga erishish — izchillikda.",
    "Izchillik — muvaffaqiyatning siri.",
    "Sabot bilan qilingan ish samara beradi.",
    "Qat'iyat — tog'ni ham yengadi.",
    "Qat'iyatli odamga yo'l ochiq.",
    "To'xtamagan — yetgan.",
    "Oxirigacha chidagan — g'alaba qozongan.",
    "Yo'l ko'p, lekin sen o'zingnikini tanla.",
    "Yo'lingni tanla, so'ng uni ishonch bilan bos.",
    "Haqiqat — oxir-oqibat yuzaga chiqar.",
    "Adolat — mamlakat tayanchi.",
    "Adolatli bo'l, o'zingga ham, boshqaga ham.",
    "Haq gap achchiq bo'lsa ham, to'g'ri.",
    "Haqiqat oldida hamma teng.",
    "Rostlik — kuchlilar fazilati.",
    "O'z so'zingga sodiq qol.",
    "Ishonch topish qiyin, yo'qotish oson.",
    "Ishonchni asra, u oynadek nozik.",
    "Sir — sandiqdagi oltin.",
    "Yaxshi odamlar bilan yur, yaxshi bo'lasan.",
    "Atrofingdagilarga qarab o'sasan.",
    "Ilhom bergan odamlar bilan bo'l.",
    "Yaxshi suhbat — ruhga ozuqa.",
    "Yaxshi suhbatdosh — hayot ziynati.",
    "Tinglashni bil — odamni anglaysan.",
    "Yaxshi tinglovchi — yaxshi suhbatdosh.",
    "Odamlarga hukm qilma, ularni tushunishga harakat qil.",
    "Har kimning o'z kurashi bor, mehribon bo'l.",
    "Boshqalarning zaif joyiga emas, yaxshi tomoniga qara.",
    "Tanqidni tinglashni bil, undan foyda ol.",
    "Maqtovga mag'rurlanma, tanqidga xafa bo'lma.",
    "O'zingni bil — dunyoni bilasan.",
    "O'zini bilgan — Xudoni bilar.",
    "O'zingga yaxshi munosabatda bo'l.",
    "Dam ol, lekin to'xtab qolma.",
    "Kuchni tejash ham san'at.",
    "Ish bilan dam o'rtasida muvozanat saqla.",
    "Hayot — muvozanat.",
    "O'rtacha yo'l — eng ishonchli yo'l.",
    "Me'yor — hamma narsada go'zal.",
    "Ortiqcha narsa ortiqcha qayg'u keltiradi.",
    "Kamroq narsa bilan to'qroq yasha.",
    "Oddiylik — eng yuksak go'zallik.",
    "Tabiat — eng buyuk ustoz.",
    "Tabiatni asra, u seni asraydi.",
    "Daraxt ekkan — o'lmas.",
    "Bir tup daraxt — bir avlodga soya.",
    "Ko'katlar ko'zga, suv jonga huzur.",
    "Suvni isrof qilma, u hayot manbai.",
    "Yerga mehr ko'rsat, u senga baraka beradi.",
    "Yer — onamiz, uni asrash — burchimiz.",
    "Bahor kelsa, qalblar ham yashnar.",
    "Tong otganda hamma narsa yangidan boshlanadi.",
    "Quyosh har kuni chiqadi, sen ham tur.",
    "Kecha qanchalik qorong'u bo'lmasin, tong albatta keladi.",
    "Yomg'irdan keyin kamalak chiqadi.",
    "Qish qancha uzoq bo'lmasin, bahor keladi.",
    "Kuz — mevalarning, tajribalarning pishgan fasli.",
    "Katta daraxt ham bir urug'dan unadi.",
    "Kichik chumoli ham katta yuk ko'taradi.",
    "Ari kabi mehnatsevar bo'l.",
    "Arslonning bolasi — arslon.",
    "Kuchli bo'l, lekin mehribon ham bo'l.",
    "Mardning so'zi — bir.",
    "Mardlik — qo'rquvni yengish.",
    "O'zingdan kuchlini ham, kuchsizni ham hurmat qil.",
    "Sabrli bo'lish — mardlikning yarmi.",
    "Oxirgi g'alaba — sabr qilganniki.",
    "Yo'lda yiqilganni turg'iz.",
    "Hamma narsa o'tadi, yaxshisi ham, yomoni ham.",
    "Bu kunlar ham o'tadi.",
    "Bugungi qiyinchilik — ertangi kuch.",
    "Qiyin damlar kuchli odamlar yaratadi.",
    "Ertangi kun yangi umidlar bilan keladi.",
    "Yangi kun — yangi imkoniyat, yangi kuch.",
    "Yaxshi kun — shukr bilan, yomon kun — sabr bilan.",
    "Alloh sabr qilganlar bilan.",
    "Tavakkal qil, lekin harakatni unutma.",
    "Tavakkal — harakat qilib, natijani Xudodan kutish.",
    "Yaxshi niyat qil, yaxshi ish ko'r, yaxshi umid qil.",
    "Har bir ishni Bismillah bilan boshla.",
    "Xudoga shukr de, bor narsa baraka topadi.",
    "Duo — qalbning tinchlik yo'li.",
    "Duo qil, harakat qil, sabr qil.",
    "Ota-onang duosini ol.",
    "Ota-onaga yaxshilik — eng katta ibodat.",
    "Qarilarni hurmat qil, o'zing ham qari bo'lasan.",
    "Bolalarga mehr ber, ular kelajakning egasi.",
    "Kelajak — bugungi tarbiyaga bog'liq.",
    "Yoshlik — ilm uchun qimmatli fasl.",
    "Yoshlikda olingan ilm — toshga o'yilgan naqsh.",
    "Ilmli yosh — kelajakning tayanchi.",
    "Yosh ulg'ayadi, nomi qoladi.",
    "Yaxshi ish qil, yaxshi nom qoldir.",
    "Yangi yil — yangi umid, yangi imkoniyat.",
    "To'rt yilda bir marta keladigan bu kun — vaqtning noyob in'omi. Uni oddiy kun qilib o'tkazma: qadrdonlaringga qo'ng'iroq qil, kechiktirib yurgan yaxshi ishingni bugun bajar. Ehtimol, keyingi uchrashuv to'rt yildan keyin bo'lar.", // faqat 29-fevral (kabisa kuni) uchun
)

/** Bayram va mashhur kunlar uchun maxsus hikmatlar (oy*100 + kun). Shu sanada oddiy hikmat o'rniga chiqadi. */
private val SPECIAL_DAYS = mapOf(
    101 to "Yangi yil — yangi umid, yangi imkoniyat. Ezgu niyat bilan boshlangan yil ezgu ishlar bilan o'tadi. Eskidan ibrat ol, kelajakka ishonch bilan qadam tashla, har kuningni foydali ish bilan bezab o'tkaz.",
    114 to "Vatanni asrash — eng sharafli burch. Himoyachilari bor yurt doim obod, tinch va baxtli bo'ladi. Yurt tinchligi uchun mardlik ko'rsatgan har bir insonga ta'zim, bugungi osoyishta kunlarning qadriga yetaylik.",
    214 to "Bobur tug'ilgan kun: Vatan sog'inchi eng sof she'rni yaratadi. Yurtini sevgan so'zini ham sevadi, so'zini sevgan esa dunyoga mehr bilan qaraydi. Yurtdan uzoqda ham yurak Vatan bilan birga uradi.",
    308 to "Ayol — oilaning nuri, yurtning tayanchi, farzandning birinchi ustozi. Ularning mehri bilan uylar to'kin, dillar yorug' bo'ladi. Onalar, opa-singillar, qizlar — bayramingiz muborak, har doim baxtli bo'ling!",
    322 to "Mirzo Ulug'bek tug'ilgan kun: ilm yulduzlar yo'lini ham yoritadi. Bilim izlagan hech qachon adashmaydi, chunki haqiqat sabrli va tinimsiz izlanuvchiga o'zini ochadi. Ilm yo'lida charchamagan osmonni ham zabt etadi.",
    321 to "Navro'z — tabiat uyg'onadi, qalblar yangilanadi. Eski xafaliklar qishga qolib ketsin, ko'ngil ham bahordek ochilsin. Bu kun mehr, birlik va ezgulik kuni: qo'shnilar bilan dasturxon ulashing, kattalarning duosini oling!",
    422 to "Yer — onamiz: uni asrasang, u seni boqadi. Bir tup daraxt ekkan kishi kelajakka soya qoldiradi. Suvni tejab, tabiatni toza saqlash ertangi avlodlar oldidagi eng katta qarzimizdir.",
    509 to "Xotira va qadrlash kuni: o'tganlarni yod et, tiriklarni qadrla. Bugungi tinch osmon uchun qanchadan-qancha qadrdonlarimiz jonini bergan. Keksalarga mehr ko'rsat, ularning duosi va hurmatini hech qachon unutma.",
    601 to "Bolalar — kelajak bog'ining gullari. Ularning kulgisi bor uyda baraka, chehrasi yorug' yurtda kelajak porloq bo'ladi. Har bir bolaga mehr, e'tibor va yaxshi ta'lim ber — ertangi kuningni shu bilan quryapsan.",
    901 to "Mustaqillik — eng buyuk ne'mat. Erk va tinchlikning qadriga yetaylik, chunki ularning har biri ajdodlarimizning orzusi va ko'p yillik kurashi samarasidir. Ozod Vatan farzandi bo'lish ham baxt, ham katta mas'uliyat!",
    1001 to "Ustoz — ota qatori. Bir harf o'rgatganga umr bo'yi minnatdor bo'l, chunki chiroq yoqqan o'zi ham nur topadi. Ustozlar va murabbiylar — bayramingiz muborak! Sizning mehnatingiz bilan millat ilm egallaydi.",
    1021 to "Til — millatning ruhi, xalqning ko'zgusi. Ona tilini sevgan o'z yurtini sevadi, uning boyligini asrab, kelajak avlodga yetkazadi. Toza, go'zal va ravon so'zlash har birimizning milliy burchimizdir.",
    1208 to "Qonun ustun bo'lgan yurtda adolat va osoyishtalik hukm suradi. Har kim o'z haq-huquqini bilsa va o'zgalarning huquqini hurmat qilsa, jamiyat mustahkam bo'ladi. Konstitutsiya — erkin va farovon hayot kafolati.",
    1231 to "Yil oxiri: o'tganga shukr qil, kelayotganga umid bilan boq. Bu yil nimani o'rgandim, kimga yaxshilik qildim, deb o'ylab ko'r. Xato va yutuqlaringdan saboq ol, yangi yilni ezgu niyat bilan kutib ol.",
)

/** Bayram va mashhur kunlarning sarlavhalari (oy*100 + kun). */
private val SPECIAL_TITLES = mapOf(
    101 to "Yangi yil", 114 to "Vatan himoyachilari kuni", 214 to "Zahiriddin Muhammad Bobur tug'ilgan kuni",
    308 to "Xalqaro xotin-qizlar kuni", 321 to "Navro'z bayrami", 322 to "Mirzo Ulug'bek tug'ilgan kuni",
    422 to "Yer kuni", 509 to "Xotira va qadrlash kuni", 601 to "Bolalar himoyasi kuni",
    901 to "Mustaqillik kuni", 1001 to "Ustoz va murabbiylar kuni", 1021 to "O'zbek tili bayrami",
    1208 to "Konstitutsiya kuni", 1231 to "Yil yakuni",
)

private fun specialTitle(d: LocalDate): String? {
    if (d.monthValue == 2 && d.dayOfMonth == 29) return "Kabisa kuni"
    SPECIAL_TITLES[d.monthValue * 100 + d.dayOfMonth]?.let { return it }
    return runCatching {
        val h = java.time.chrono.HijrahDate.from(d)
        val m = h.get(java.time.temporal.ChronoField.MONTH_OF_YEAR)
        val day = h.get(java.time.temporal.ChronoField.DAY_OF_MONTH)
        when {
            m == 10 && day == 1 -> "Ramazon hayiti"
            m == 12 && day == 10 -> "Qurbon hayiti"
            else -> null
        }
    }.getOrNull()
}

/** Hijriy kalendar bo'yicha o'zgaruvchan bayramlar (Ramazon va Qurbon hayiti). Aniq kun ±1 farq qilishi mumkin. */
private fun hijriSpecial(d: LocalDate): String? = runCatching {
    val h = java.time.chrono.HijrahDate.from(d)
    val m = h.get(java.time.temporal.ChronoField.MONTH_OF_YEAR)
    val day = h.get(java.time.temporal.ChronoField.DAY_OF_MONTH)
    when {
        m == 10 && day == 1 -> "Ramazon hayiti muborak! Ro'za tutgan, sabr qilgan qalblar bugun quvonchga to'lsin. Kechirimli bo'l, mehribon bo'l, qarindoshlarning xabarini ol — bayram ana shunda haqiqiy bayram bo'ladi."
        m == 12 && day == 10 -> "Qurbon hayiti muborak! Ulashgan kishining davlati ortadi, dili yorishadi. Bugun muhtojning dasturxoniga ham ulush yetkaz, qo'ni-qo'shni va yaqinlaringni yo'qla — saxovat insonni ulug' qiladi."
        else -> null
    }
}.getOrNull()

/** Bosh sahifaga joylangan vidjet egallaydigan qatorlar soni (butun kenglikda). */
const val WIDGET_ROWS = 2

/** Vidjet egallaydigan kataklar kalitlari (sahifa * 1000 + katak). */
fun widgetKeys(page: Int, row: Int): List<Int> =
    (row until row + WIDGET_ROWS).flatMap { r -> (0 until HOME_COLS).map { c -> page * PAGE_MUL + r * HOME_COLS + c } }

/**
 * Erkin joylangan vidjetlarning haqiqiy joyini topadi. Saqlangan joy to'g'ri va band bo'lmasa saqlanadi,
 * aks holda birinchi bo'sh qatorga tushadi. Qaytadi: (id -> sahifa*1000+qator, sahifalar soni).
 */
fun resolvePlaced(
    ids: List<String>,
    stored: Map<String, Int>,
    rows: Int,
    zoneBlocked: Set<Int>,
    minPages: Int,
): Pair<Map<String, Int>, Int> {
    var pages = minPages.coerceAtLeast(1)
    val used = HashSet<Int>(zoneBlocked)
    val out = LinkedHashMap<String, Int>()
    val pending = ArrayList<String>()
    for (id in ids) {
        val v = stored[id]
        if (v == null) { pending.add(id); continue }
        val pg = v / PAGE_MUL
        val row = v % PAGE_MUL
        val keys = widgetKeys(pg, row)
        val ok = pg in 0 until MAX_HOME_PAGES && row >= 0 && row + WIDGET_ROWS <= rows && keys.none { it in used }
        if (ok) {
            used.addAll(keys)
            out[id] = v
            if (pg >= pages) pages = pg + 1
        } else {
            pending.add(id)
        }
    }
    if (rows >= WIDGET_ROWS) {
        for (id in pending) {
            var pg = 0
            var placed = false
            while (!placed && pg < MAX_HOME_PAGES) {
                if (pg >= pages) pages = pg + 1
                for (row in 0..(rows - WIDGET_ROWS)) {
                    val keys = widgetKeys(pg, row)
                    if (keys.none { it in used }) {
                        used.addAll(keys)
                        out[id] = pg * PAGE_MUL + row
                        placed = true
                        break
                    }
                }
                pg++
            }
        }
    }
    return out to pages
}

private val UZ: Locale = Locale.forLanguageTag("uz")

/** Vidjetlarni 2 ustunli qatorlarga joylaydi: keng vidjet o'z qatorida, tor vidjetlar juft-juft. */
private fun packRows(defs: List<WidgetDef>): List<List<WidgetDef>> {
    val rows = mutableListOf<List<WidgetDef>>()
    val buf = mutableListOf<WidgetDef>()
    for (d in defs) {
        if (d.wide) {
            if (buf.isNotEmpty()) { rows.add(buf.toList()); buf.clear() }
            rows.add(listOf(d))
        } else {
            buf.add(d)
            if (buf.size == 2) { rows.add(buf.toList()); buf.clear() }
        }
    }
    if (buf.isNotEmpty()) rows.add(buf.toList())
    return rows
}

@Composable
fun HomeWidgets(vm: LauncherViewModel) {
    val defs = ALL_WIDGETS.filter { it.id in vm.widgets && it.id !in vm.placed }
    if (defs.isEmpty()) return
    val rows = remember(defs) { packRows(defs) }
    Column(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        rows.forEach { r ->
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                r.forEach { d ->
                    Box(Modifier.weight(1f).fillMaxHeight()) { WidgetBody(vm, d.id) }
                }
                if (r.size == 1 && !r[0].wide) Box(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun WidgetBody(vm: LauncherViewModel, id: String, placed: Boolean = false) {
    when (id) {
        "battery" -> BatteryWidget()
        "storage" -> StorageWidget()
        "year" -> YearWidget()
        "stopwatch" -> StopwatchWidget(vm, placed)
        "week" -> WeekWidget()
        "quote" -> QuoteWidget()
    }
}

/* ---------- umumiy bo'laklar ---------- */
@Composable
private fun WCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color.Black.copy(alpha = 0.38f))
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)), RoundedCornerShape(22.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.Center,
        content = content,
    )
}

@Composable
private fun WLabel(text: String) {
    Text(
        text.uppercase(),
        color = Gray, fontSize = 10.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun WBar(frac: Float) {
    Box(
        Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
            .background(Color.White.copy(alpha = 0.15f))
    ) {
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(frac.coerceIn(0f, 1f))
                .clip(RoundedCornerShape(3.dp)).background(Color.White)
        )
    }
}

/* ---------- 1) Batareya ---------- */
@Composable
private fun BatteryWidget() {
    val ctx = LocalContext.current
    var pct by remember { mutableStateOf(-1) }
    var charging by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (i != null) {
                val l = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val sc = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                pct = if (l >= 0 && sc > 0) l * 100 / sc else -1
                val st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL
            }
            delay(10_000)
        }
    }
    WCard(Modifier.fillMaxSize()) {
        WLabel("Batareya")
        Text(
            if (pct >= 0) "$pct%" else "—",
            color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Light,
        )
        Text(if (charging) "Zaryadlanmoqda" else "Zaryad", color = LightGray, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        WBar(if (pct >= 0) pct / 100f else 0f)
    }
}

/* ---------- 2) Xotira ---------- */
private fun gb(b: Long): String = String.format(Locale.US, "%.1f", b / 1073741824.0)

@Composable
private fun StorageWidget() {
    val ctx = LocalContext.current
    var diskFrac by remember { mutableStateOf(0f) }
    var ramFrac by remember { mutableStateOf(0f) }
    var diskText by remember { mutableStateOf("") }
    var ramText by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (true) {
            runCatching {
                val st = StatFs(Environment.getDataDirectory().path)
                val total = st.totalBytes
                val used = total - st.availableBytes
                diskFrac = if (total > 0) used.toFloat() / total else 0f
                diskText = "${gb(used)} / ${gb(total)} GB"
                val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                val mi = ActivityManager.MemoryInfo()
                am.getMemoryInfo(mi)
                val ramUsed = mi.totalMem - mi.availMem
                ramFrac = if (mi.totalMem > 0) ramUsed.toFloat() / mi.totalMem else 0f
                ramText = "${gb(ramUsed)} / ${gb(mi.totalMem)} GB"
            }
            delay(5_000)
        }
    }
    WCard(Modifier.fillMaxSize()) {
        WLabel("Xotira")
        Text("Ichki  $diskText", color = LightGray, fontSize = 11.sp)
        Spacer(Modifier.height(3.dp))
        WBar(diskFrac)
        Spacer(Modifier.height(8.dp))
        Text("RAM  $ramText", color = LightGray, fontSize = 11.sp)
        Spacer(Modifier.height(3.dp))
        WBar(ramFrac)
    }
}

/* ---------- 3) Yangi yilgacha ---------- */
@Composable
private fun YearWidget() {
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            today = LocalDate.now()
            delay(60_000)
        }
    }
    val left = ChronoUnit.DAYS.between(today, LocalDate.of(today.year + 1, 1, 1))
    val passed = today.dayOfYear * 100 / today.lengthOfYear()
    WCard(Modifier.fillMaxSize()) {
        WLabel("Yangi yilgacha")
        Text("$left kun", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Light)
        Text("${today.year}-yil $passed% o'tdi", color = LightGray, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        WBar(passed / 100f)
    }
}

/* ---------- 4) Sekundomer ---------- */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StopwatchWidget(vm: LauncherViewModel, placed: Boolean) {
    var now by remember { mutableStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(vm.swRunning) {
        while (vm.swRunning) {
            now = SystemClock.elapsedRealtime()
            delay(100)
        }
    }
    val ms = vm.swAccum + if (vm.swRunning) (now - vm.swStart).coerceAtLeast(0L) else 0L
    val m = ms / 60000
    val s = ms / 1000 % 60
    val t = ms / 100 % 10
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val mod = if (placed) {
        Modifier.fillMaxSize().clickable(interactionSource = src, indication = null) { vm.swToggle() }
    } else {
        Modifier.fillMaxSize().combinedClickable(
            indication = null,
            interactionSource = src,
            onClick = { vm.swToggle() },
            onLongClick = { vm.swReset() },
        )
    }
    WCard(mod) {
        WLabel("Sekundomer")
        Text(
            String.format(Locale.US, "%02d:%02d.%d", m, s, t),
            color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Light,
        )
        Text(
            when {
                vm.swRunning -> "Bosing: to'xtatish"
                ms > 0 && placed -> "Bosing: davom ettirish"
                ms > 0 -> "Bosing: davom · ushlab turing: nol"
                else -> "Bosing: boshlash"
            },
            color = LightGray, fontSize = 11.sp,
        )
        if (placed && !vm.swRunning && ms > 0) {
            Spacer(Modifier.height(4.dp))
            Text(
                "Nolga qaytarish",
                color = Color.White, fontSize = 12.sp,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { vm.swReset() }.padding(vertical = 4.dp, horizontal = 2.dp),
            )
        }
    }
}

/* ---------- 5) Hafta kalendari ---------- */
private val DAY_NAMES = listOf("Du", "Se", "Ch", "Pa", "Ju", "Sh", "Ya")

@Composable
private fun WeekWidget() {
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            today = LocalDate.now()
            delay(60_000)
        }
    }
    val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
    val title = today.format(DateTimeFormatter.ofPattern("MMMM yyyy", UZ))
    WCard(Modifier.fillMaxSize()) {
        WLabel(title)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (i in 0 until 7) {
                val day = monday.plusDays(i.toLong())
                val isToday = day == today
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(DAY_NAMES[i], color = Gray, fontSize = 10.sp)
                    Spacer(Modifier.height(4.dp))
                    Box(
                        Modifier.size(32.dp).clip(CircleShape)
                            .background(if (isToday) Color.White else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            day.dayOfMonth.toString(),
                            color = if (isToday) Color.Black else Color.White,
                            fontSize = 14.sp,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}

/* ---------- 6) Kun hikmati ---------- */
@Composable
private fun QuoteWidget() {
    // Hikmat har kuni soat 00:00 da avtomatik almashadi.
    var today by remember { mutableStateOf(LocalDate.now()) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // Sana/vaqt o'zgarganda (00:00 yoki qo'lda o'zgartirilganda) darhol yangilanadi.
    androidx.compose.runtime.DisposableEffect(ctx) {
        val r = object : android.content.BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) { today = LocalDate.now() }
        }
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ctx.registerReceiver(r, f)
        onDispose { runCatching { ctx.unregisterReceiver(r) } }
    }
    // Ekran uyqudan qaytganda ham darhol tekshiriladi.
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        today = LocalDate.now()
    }
    LaunchedEffect(Unit) {
        while (true) {
            today = LocalDate.now()
            val untilMidnight = today.plusDays(1)
                .atStartOfDay(java.time.ZoneId.systemDefault())
                .toInstant().toEpochMilli() - System.currentTimeMillis()
            // Yarim kechagacha kutadi; qurilma uxlab qolgan bo'lsa ham eng ko'pi bilan 1 daqiqada tekshiradi.
            delay(untilMidnight.coerceIn(1_000L, 60_000L))
        }
    }
    // Oxirgi ikki so'z orasiga bo'linmas probel qo'yiladi: yakka so'z keyingi qatorga tushib qolmaydi.
    // Hikmat sanaga (oy va kun) bog'langan: kabisa yilida ham boshqa kunga siljimaydi va takrorlanmaydi.
    val idx = if (today.monthValue == 2 && today.dayOfMonth == 29) 365
        else LocalDate.of(2025, today.monthValue, today.dayOfMonth).dayOfYear - 1
    val q = (SPECIAL_DAYS[today.monthValue * 100 + today.dayOfMonth] ?: hijriSpecial(today) ?: QUOTES[idx]).let { t ->
        val i = t.lastIndexOf(' ')
        if (i > 0) t.substring(0, i) + '\u00A0' + t.substring(i + 1) else t
    }
    val title = specialTitle(today)
    val gold = Color(0xFFE6C27A)
    val long = q.length > 110
    WCard(Modifier.fillMaxSize()) {
        // Sarlavha: oddiy kunda "Kun hikmati", bayramda bayram nomi (oltin rangda).
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("✦", color = gold, fontSize = 10.sp)
            Spacer(Modifier.width(6.dp))
            Text(
                (title ?: "Kun hikmati").uppercase(),
                color = if (title != null) gold else Gray,
                fontSize = 10.sp, letterSpacing = 1.8.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(8.dp))
        // Chap tomonda oltin chiziq, matn esa serif kursiv shriftda.
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(
                Modifier.width(2.dp).fillMaxHeight().clip(RoundedCornerShape(1.dp))
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(gold, gold.copy(alpha = 0.15f))))
            )
            Spacer(Modifier.width(10.dp))
            Text(
                q,
                color = Color(0xFFF2F2F2),
                fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                fontWeight = FontWeight.Normal,
                fontSize = if (long) 13.sp else 17.sp,
                lineHeight = if (long) 19.sp else 25.sp,
                letterSpacing = 0.2.sp,
                textAlign = TextAlign.Start,
            )
        }
    }
}


/* ---------- Bosh sahifaga erkin joylangan vidjet ---------- */
/**
 * Vidjetni bosib turish: o'ng yuqorida ✕ chiqadi (bosilsa olib tashlanadi, 3-4 soniyadan keyin yashirinadi).
 * Bosib turib sudrash: tepa-pastga qatorga, yon tomonga surilsa qo'shni sahifaga o'tadi,
 * ekranning tepasidan chiqarib tashlansa ham olib tashlanadi. Band joyga tushsa, eng yaqin bo'sh joyga siljiydi.
 */
@Composable
fun PlacedWidget(
    vm: LauncherViewModel,
    id: String,
    page: Int,
    row: Int,
    cellHpx: Float,
    onPressed: (Boolean) -> Unit,
    onDragging: (Boolean) -> Unit,
    onDrop: (String, Int, Float, Float) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    var off by remember { mutableStateOf(Offset.Zero) }
    var dragging by remember { mutableStateOf(false) }
    var showX by remember { mutableStateOf(false) }
    LaunchedEffect(showX, dragging) {
        if (showX && !dragging) {
            delay(3500)
            showX = false
        }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .offset { IntOffset(off.x.roundToInt(), (row * cellHpx + off.y).roundToInt()) }
            .height(with(density) { (cellHpx * WIDGET_ROWS).toDp() })
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        onPressed(ev.changes.any { it.pressed })
                    }
                }
            }
            .pointerInput(id, page, row, cellHpx) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        dragging = true
                        showX = true
                        onDragging(true)
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        off += amount
                    },
                    onDragEnd = {
                        val top = row * cellHpx + off.y
                        val dx = off.x
                        // Faqat bosib turilgan bo'lsa ✕ qoladi; ko'chirilgan bo'lsa yashirinadi
                        if (off.getDistance() > 24f) showX = false
                        dragging = false
                        onDragging(false)
                        off = Offset.Zero
                        onDrop(id, page, top, dx)
                    },
                    onDragCancel = {
                        dragging = false
                        onDragging(false)
                        off = Offset.Zero
                    },
                )
            }
            .graphicsLayer {
                val sc = if (dragging) 1.03f else 1f
                scaleX = sc
                scaleY = sc
                alpha = if (dragging) 0.85f else 1f
            }
    ) {
        // Vidjetlar orasida aniq bo'sh joy qoladi (tepa va pastdan 8dp), shuning uchun bir-biriga yopishib ko'rinmaydi
        Box(Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 8.dp)) { WidgetBody(vm, id, placed = true) }
        if (showX) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.dp, end = 2.dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE5484D))
                    .clickable { vm.toggleWidget(id, false) },
                contentAlignment = Alignment.Center,
            ) {
                Text("✕", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
