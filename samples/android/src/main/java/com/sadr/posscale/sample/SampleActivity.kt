package com.sadr.posscale.sample

import android.content.pm.PackageManager
import android.os.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sadr.posscale.sdk.*
import java.util.Locale

/** Independent developer sample. All scale access uses the public ScaleClient. */
class SampleActivity : ComponentActivity() {
    private lateinit var client: ScaleClient
    private var visible=false
    private var awaiting=false
    private var lastReply=ScaleReply(error="NOT_CONNECTED")
    private var nextPollAt=0L
    private var generation=0L
    private val startupGate=StartupDisplayGate()
    private var startupWaiting by mutableStateOf(true)
    private var startupConnecting by mutableStateOf(true)
    private var latestReading: ScaleReading?=null
    private var frameEpoch by mutableIntStateOf(0)
    private var drawnEpoch=-1
    private var knownCommands by mutableStateOf<Int?>(null)
    private var english by mutableStateOf(false)
    private var reading by mutableStateOf<ScaleReading?>(null)
    private var connected by mutableStateOf(false)
    private var readError by mutableStateOf<String?>("NOT_CONNECTED")
    private var result by mutableStateOf("")
    private var commandBusy by mutableStateOf(false)
    private var manual by mutableStateOf("")
    private val handler=Handler(Looper.getMainLooper())

    // Preserve the hardware-accepted 100 ms read / 50 ms expiry cadence.
    // Structural state equality avoids recomposition for unchanged visible values.
    private val poll=object: Runnable {
        override fun run() {
            if(!visible) return
            val now=SystemClock.elapsedRealtime()
            if(!client.isConnected) lastReply=ScaleReply(error="NOT_CONNECTED")
            display(lastReply)
            if(client.isConnected && !awaiting && now>=nextPollAt) {
                awaiting=true
                nextPollAt=now+100
                val g=generation
                client.read { reply ->
                    if(visible && generation==g) {
                        awaiting=false
                        lastReply=reply
                        display(reply)
                    }
                }
            }
            handler.postDelayed(this,50)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        client=ScaleClient(this)
        english=savedInstanceState?.getBoolean("english") ?: false
        manual=savedInstanceState?.getString("manual").orEmpty()
        setContent { SampleScreen() }
    }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("english",english)
        outState.putString("manual",manual)
        super.onSaveInstanceState(outState)
    }
    override fun onStart() {
        super.onStart()
        visible=true
        startupGate.reset()
        startupConnecting=true
        frameEpoch++
        startupWaiting=true
        knownCommands=null
        generation++
        awaiting=false
        lastReply=ScaleReply(error="NOT_CONNECTED")
        nextPollAt=0L
        client.connect()
        handler.post(poll)
    }
    override fun onStop() {
        visible=false
        generation++
        handler.removeCallbacks(poll)
        client.close()
        awaiting=false
        commandBusy=false
        lastReply=ScaleReply(error="NOT_CONNECTED")
        display(lastReply)
        super.onStop()
    }

    private fun markContentDrawn(epoch: Int) {
        if(!visible || drawnEpoch==epoch) return
        drawnEpoch=epoch
        handler.post {
            if(visible && frameEpoch==epoch) startupGate.frameDrawn(SystemClock.elapsedRealtime())
        }
    }

    private fun display(reply: ScaleReply) {
        connected=client.isConnected
        val s=if(connected) reply.reading?.withoutStaleWeight(SystemClock.elapsedRealtime()) else null
        latestReading=s
        // Timestamps are used for exact freshness, not as Compose render keys.
        reading=s?.copy(sampleElapsedRealtimeMs=null)
        if(s!=null) knownCommands=s.commandMask
        if(visible) {
            val now=SystemClock.elapsedRealtime()
            startupWaiting=startupGate.update(now,s?.sampleElapsedRealtimeMs,
                s?.status=="SERVICE_MODE" || s?.status=="OVERLOAD")
            startupConnecting=startupGate.connecting(now)
        }
        readError=if(s==null) reply.error ?: "NOT_CONNECTED" else null
    }
    private fun t(fa: String,en: String)=if(english) en else fa
    private fun valid()=!startupWaiting && reading?.weightGrams!=null
    private fun manualGrams()=manual.mapNotNull { it.digitToIntOrNull() }.joinToString("").toIntOrNull()?.takeIf { it in 1..9990 }
    private fun supported(op: String,s: ScaleReading?)=when(op) {
        "ZERO"->s?.supportsZero==true
        "TARE"->s?.supportsTare==true
        "CLEAR_TARE"->s?.supportsClearTare==true
        "MANUAL_TARE"->s?.supportsManualTare==true
        else->false
    }
    private fun canCommand(op: String)=connected && valid() && !commandBusy && supported(op,reading)
    private fun bindAgain() {
        result=if(client.connect()) "BIND_REQUESTED" else "BIND_FAILED"
    }
    private fun send(op: String) {
        if(!visible || !canCommand(op) || latestReading?.isFreshAt(SystemClock.elapsedRealtime())!=true) return
        val grams=if(op=="MANUAL_TARE") manualGrams() ?: return else null
        if(checkSelfPermission(SdkWire.CONTROL_PERMISSION)!=PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(SdkWire.CONTROL_PERMISSION),42)
            result="GRANT_AND_PRESS_AGAIN"
            return
        }
        val g=generation
        commandBusy=true
        val callback=ScaleCallback { reply ->
            if(visible && generation==g) {
                commandBusy=false
                result=if(reply.accepted) "QUEUED" else reply.error ?: "REJECTED"
            }
        }
        when(op) {
            "ZERO"->client.zero(callback)
            "TARE"->client.tare(callback)
            "CLEAR_TARE"->client.clearTare(callback)
            "MANUAL_TARE"->client.manualTare(grams!!,callback)
        }
    }

    private fun message(code: String?)=when(code) {
        null,""->""
        "NOT_CONNECTED","DISCONNECTED"->t("ارتباط SDK برقرار نیست","SDK not connected")
        "BIND_REQUESTED"->t("درخواست اتصال ارسال شد","Binding requested")
        "BIND_FAILED"->t("برنامه اصلی صدر را نصب یا به‌روزرسانی کنید","Install or update SADR Manager")
        "GRANT_AND_PRESS_AGAIN"->t("مجوز کنترل را بدهید، سپس دوباره کلید را بزنید.","Grant control permission, then press again.")
        "QUEUED"->t("فرمان در صف ارسال است؛ نتیجه را روی ترازو بررسی کنید.","Command queued; observe the physical result.")
        "TIMEOUT"->t("پاسخ دریافت نشد؛ نتیجه فرمان ممکن است نامشخص باشد.","Timeout; command result may be unknown.")
        else->code
    }
    private fun linkLabel(code: String?)=when(code) {
        "RESPONDING"->t("پاسخ‌گو","Responding")
        "WAITING_FOR_SCALE"->t("در انتظار ترازو","Waiting for scale")
        "NO_FRESH_DATA"->t("بدون داده معتبر","No fresh data")
        "DISCONNECTED"->t("قطع","Disconnected")
        else->"—"
    }

    @Composable
    private fun SampleScreen() {
        val dark=isSystemInDarkTheme()
        val colors=if(dark) darkColorScheme(primary=Color(0xFF82CFFF),secondary=Color(0xFFAAC9D9),
            background=Color(0xFF101820),surface=Color(0xFF1A2631))
        else lightColorScheme(primary=Color(0xFF145E85),secondary=Color(0xFF406676),
            background=Color(0xFFF0F4F7),surface=Color.White)
        CompositionLocalProvider(LocalLayoutDirection provides if(english) LayoutDirection.Ltr else LayoutDirection.Rtl) {
            MaterialTheme(colorScheme=colors,typography=SadrTypography) {
                Surface(modifier=Modifier.fillMaxSize(),color=colors.background) {
                    Column(Modifier.safeDrawingPadding().fillMaxSize()) {
                        Row(Modifier.fillMaxWidth().background(colors.surface).padding(horizontal=16.dp,vertical=6.dp),
                            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                            Surface(color=Color.White,shape=MaterialTheme.shapes.small) {
                                Image(painterResource(R.drawable.sadr_logo),contentDescription="SADR",
                                    modifier=Modifier.size(108.dp,44.dp).padding(4.dp),contentScale=ContentScale.Fit)
                            }
                            Column(Modifier.weight(1f),horizontalAlignment=Alignment.End,
                                verticalArrangement=Arrangement.spacedBy(2.dp)) {
                                Text(t("نمونه SDK ترازو صدر","SADR Android SDK Sample"),
                                    style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold,
                                    textAlign=TextAlign.End)
                                Text("${BuildConfig.VERSION_NAME} • IPC v${SdkWire.VERSION}",
                                    style=MaterialTheme.typography.bodySmall.copy(textDirection=TextDirection.Ltr),
                                    color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1)
                            }
                            TextButton(onClick={english=!english},contentPadding=PaddingValues(horizontal=8.dp)) {
                                Text(t("EN","فارسی"))
                            }
                        }
                        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal=12.dp)) {
                            val wide=maxWidth>=720.dp
                            if(wide) Row(Modifier.fillMaxSize().padding(vertical=8.dp),
                                horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                Column(Modifier.weight(1.4f),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                                    WeightCard(true)
                                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                                        verticalArrangement=Arrangement.spacedBy(8.dp)) { Commands() }
                                }
                                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                                    verticalArrangement=Arrangement.spacedBy(8.dp)) { ConnectionCard() }
                            } else Column(Modifier.fillMaxSize().padding(vertical=8.dp),
                                verticalArrangement=Arrangement.spacedBy(8.dp)) {
                                WeightCard(false)
                                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                                    verticalArrangement=Arrangement.spacedBy(8.dp)) { Commands();ConnectionCard() }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun WeightCard(wide: Boolean) {
        val s=reading
        val fresh=!startupWaiting && s?.weightGrams!=null
        val stable=fresh && s?.stable==true
        val overload=!startupWaiting && connected && s?.serviceActive==true && s.usbOpen && s.status=="OVERLOAD"
        val number=when {
            fresh->String.format(Locale.US,"%.3f",s!!.weightGrams!!/1000.0)
            overload->"OUT"
            else->"---.---"
        }
        val green=Color(0xFF76E3A1)
        val amber=Color(0xFFFFD580)
        val state=when {
            startupConnecting->t("در حال اتصال…","Connecting…")
            stable->t("وزن پایدار","Stable weight")
            fresh->t("وزن ناپایدار","Unstable weight")
            overload->t("خارج از محدوده","Out of range")
            s?.status=="SERVICE_MODE"->t("حالت سرویس ترازو","Scale service mode")
            else->t("وزن معتبر در دسترس نیست","No fresh weight")
        }
        Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF0D1923)),
            modifier=Modifier.fillMaxWidth().drawWithContent {
                val epoch=frameEpoch
                drawContent()
                markContentDrawn(epoch)
            }) {
            Column(Modifier.fillMaxWidth().padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally,
                verticalArrangement=Arrangement.spacedBy(6.dp)) {
                Text(t("وزن لحظه‌ای","LIVE WEIGHT"),color=Color(0xFFB5CEDD),style=MaterialTheme.typography.labelLarge)
                Text(number,style=TextStyle(fontSize=if(wide) 76.sp else 52.sp,fontFamily=FontFamily.Monospace,
                    fontWeight=FontWeight.SemiBold,textDirection=TextDirection.Ltr,textAlign=TextAlign.Center),
                    color=if(fresh) green else Color(0xFFCAD5DD),maxLines=1,modifier=Modifier.fillMaxWidth())
                Text(t("کیلوگرم","kg"),color=Color(0xFFB5CEDD))
                Text(state,color=if(stable) green else amber,style=MaterialTheme.typography.bodyMedium)
            }
        }
    }
    @Composable
    private fun Commands() {
        val s=reading
        val mask=knownCommands
        val available=listOf("ZERO","TARE","CLEAR_TARE").filterIndexed { index,_ -> mask==null || (mask and (1 shl index))!=0 }
        Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(t("فرمان‌های SDK","SDK commands"),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                if(available.isNotEmpty()) Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    for(op in available) FilledTonalButton(onClick={send(op)},enabled=canCommand(op),modifier=Modifier.weight(1f),
                        contentPadding=PaddingValues(horizontal=4.dp,vertical=8.dp)) {
                        Text(when(op) {"ZERO"->t("صفر","Zero");"TARE"->t("پارسنگ","Tare");else->t("حذف پارسنگ","Clear tare")},
                            textAlign=TextAlign.Center)
                    }
                }
                if(mask==null || (mask and 8)!=0) Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value=manual,onValueChange={manual=it.filter {c->c.digitToIntOrNull()!=null}.take(4)},
                        singleLine=true,label={Text(t("پارسنگ دستی (گرم)","Manual tare (g)"))},
                        enabled=canCommand("MANUAL_TARE"),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),
                        modifier=Modifier.weight(1f))
                    Button(onClick={send("MANUAL_TARE")},enabled=canCommand("MANUAL_TARE")&&manualGrams()!=null) {
                        Text(t("اعمال","Apply"))
                    }
                }
                if(mask==0) Text(t("این مدل فرمان کنترلی ندارد.","This model has no control commands."),
                    style=MaterialTheme.typography.bodySmall)

                if(commandBusy) Text(t("در انتظار پاسخ فرمان…","Waiting for command reply…"),style=MaterialTheme.typography.bodySmall)
                if(result.isNotBlank()) Text(message(result),style=MaterialTheme.typography.bodySmall)
            }
        }
    }
    @Composable
    private fun ConnectionCard() {
        val s=reading
        Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(t("وضعیت ارتباط","Connection status"),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                ValueRow("SDK / IPC",if(connected) t("متصل","Connected") else t("قطع","Disconnected"))
                ValueRow(t("سرویس","Service"),if(s==null) "—" else if(s.serviceActive) t("فعال","Running") else t("متوقف","Stopped"))
                ValueRow("USB",if(s==null) "—" else if(s.usbOpen) t("باز","Open") else t("بسته","Closed"))
                ValueRow(t("ترازو","Scale"),linkLabel(s?.linkState))
                ValueRow(t("مدل","Model"),s?.model ?: "—")
                ValueRow(t("پایداری سخت‌افزاری","Hardware stability"),s?.hardwareStable?.let {if(it) t("پایدار","Stable") else t("ناپایدار","Unstable")} ?: "—")
                if(!startupConnecting && readError!=null) Text(message(readError),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick={bindAgain()},enabled=!startupConnecting && !connected,modifier=Modifier.fillMaxWidth()) {
                    Text(t("اتصال مجدد SDK","Reconnect SDK"))
                }
                Text(t("نمونه مستقل توسعه‌دهندگان؛ ارتباط فقط از طریق SDK عمومی است.","Independent developer sample; public SDK only."),
                    style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    @Composable
    private fun ValueRow(label: String,value: String) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
            Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value,Modifier.weight(1f),textAlign=TextAlign.End,fontWeight=FontWeight.Medium)
        }
    }
}
