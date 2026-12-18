@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.truthandchaos

import android.os.Bundle
import android.media.AudioManager
import android.media.ToneGenerator
import android.media.AudioTrack
import android.media.AudioAttributes
import android.media.AudioFormat
import android.os.VibrationEffect
import android.os.Vibrator
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

private val BG=Color(0xFF080A12); private val PANEL=Color(0xFF141827); private val PANEL2=Color(0xFF1C2233); private val VIOLET=Color(0xFF9B6DFF); private val HOT=Color(0xFFFF4D9D); private val GOLD=Color(0xFFFFC857); private val MUTE=Color(0xFF9BA6BC); private val WHITE=Color(0xFFF7F8FC)
private object GameFeedback {
    private var music: AudioTrack? = null
    fun startMusic() {
        if (music?.playState == AudioTrack.PLAYSTATE_PLAYING) return
        try {
            if (music == null) {
                val rate = 22050
                val count = rate * 4
                val samples = ShortArray(count)
                for (i in 0 until count) {
                    val t = i.toDouble() / rate
                    val fade = (0.5 - 0.5 * kotlin.math.cos(2.0 * Math.PI * t / 4.0))
                    val wave = kotlin.math.sin(2.0 * Math.PI * 110.0 * t) * 0.30 +
                        kotlin.math.sin(2.0 * Math.PI * 164.81 * t) * 0.22 +
                        kotlin.math.sin(2.0 * Math.PI * 220.0 * t) * 0.16
                    samples[i] = (wave * fade * 1800).toInt().toShort()
                }
                music = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                music?.write(samples, 0, samples.size)
                music?.setLoopPoints(0, samples.size, -1)
            }
            music?.play()
        } catch (_: Exception) { music?.release(); music = null }
    }
    fun stopMusic() { try { music?.pause(); music?.flush() } catch (_: Exception) {} }
    private var tone: ToneGenerator? = null
    fun init() { if (tone == null) try { tone = ToneGenerator(AudioManager.STREAM_MUSIC, 70) } catch (_: Throwable) { tone = null } }
    fun sound(type: String) {
        init()
        if (tone == null) return
        val toneType = when (type) {
            "spin" -> ToneGenerator.TONE_DTMF_5
            "success" -> ToneGenerator.TONE_PROP_ACK
            "pass" -> ToneGenerator.TONE_PROP_NACK
            "tap" -> ToneGenerator.TONE_PROP_BEEP
            "reveal" -> ToneGenerator.TONE_PROP_PROMPT
            else -> ToneGenerator.TONE_PROP_BEEP
        }
        try { tone?.startTone(toneType, if (type == "spin") 180 else 100) } catch (_: Throwable) {}
    }
    fun release() { try { tone?.release() } catch (_: Throwable) {}; tone = null; try { music?.release() } catch (_: Throwable) {}; music = null }
}
class MainActivity:ComponentActivity(){override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);GameFeedback.init();setContent{App()}} override fun onDestroy(){GameFeedback.release();super.onDestroy()}}
@Composable fun App(){
 var page by remember{mutableStateOf("home")}; var exitDialog by remember{mutableStateOf(false)}; var soundOn by remember{mutableStateOf(true)}; var musicOn by remember{mutableStateOf(true)}; var names by remember{mutableStateOf(listOf("Player 1","Player 2"))}; var categories by remember{mutableStateOf(setOf("Funny","Friends","Party","Chaos","After Dark"))}; var adult by remember{mutableStateOf(true)}
 var active by remember{mutableStateOf("Player 1")}; var prompt by remember{mutableStateOf("Tap spin and let the chaos begin.")}; var kind by remember{mutableStateOf("READY")}; var score by remember{mutableIntStateOf(0)}; var round by remember{mutableIntStateOf(0)}; var angle by remember{mutableFloatStateOf(0f)}; var spinning by remember{mutableStateOf(false)}; val scope=rememberCoroutineScope()
 val context=LocalContext.current
 LaunchedEffect(musicOn) { if (musicOn) GameFeedback.startMusic() else GameFeedback.stopMusic() }
 BackHandler {
   if (exitDialog) exitDialog = false
   else when (page) {
     "home" -> exitDialog = true
     "game" -> { page = "setup"; if (soundOn) GameFeedback.sound("tap") }
     "setup", "online", "friends", "settings" -> { page = "home"; if (soundOn) GameFeedback.sound("tap") }
     else -> page = "home"
   }
 }
 if (exitDialog) AlertDialog(onDismissRequest={exitDialog=false}, title={Text("Leave the party?")}, text={Text("Are you sure you want to exit Truth & Chaos?")}, confirmButton={TextButton(onClick={exitDialog=false; (context as? ComponentActivity)?.finish()}){Text("EXIT",color=HOT)}}, dismissButton={TextButton(onClick={exitDialog=false}){Text("STAY",color=VIOLET)}})
 val truths=TRUTHS+(if(adult) ADULT_TRUTHS else emptyList()); val dares=DARES+(if(adult) ADULT_DARES else emptyList()); val chaos=CHAOS+(if(adult) ADULT_CHAOS else emptyList())
 val ambient = rememberInfiniteTransition(label="ambient")
 val hue by ambient.animateFloat(initialValue=0f,targetValue=1f,animationSpec=infiniteRepeatable(tween(5200,easing=LinearEasing),RepeatMode.Reverse),label="ambientGlow")
 MaterialTheme(colorScheme=darkColorScheme(primary=VIOLET,secondary=HOT,background=BG,surface=PANEL,onSurface=WHITE,onBackground=WHITE)){Surface(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(BG, Color(0xFF101020), BG))),color=BG){ Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(if(hue<0.5f) HOT.copy(alpha=0.06f+hue*0.08f) else VIOLET.copy(alpha=0.06f+(1f-hue)*0.08f), BG),radius=900f))){ when(page){
 "home"->Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=22.dp),verticalArrangement=Arrangement.SpaceBetween){Column{Spacer(Modifier.height(28.dp));Row(verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(52.dp).background(Brush.linearGradient(listOf(HOT,VIOLET)),RoundedCornerShape(17.dp)),contentAlignment=Alignment.Center){Text("⚡",fontSize=28.sp)};Spacer(Modifier.width(12.dp));Column{Text("TRUTH & CHAOS",fontSize=22.sp,fontWeight=FontWeight.Black,letterSpacing=1.sp);Text("THE PARTY STARTS HERE",fontSize=10.sp,color=MUTE,letterSpacing=2.sp)}};Spacer(Modifier.height(28.dp));Text("Make it a night\nto remember.",fontSize=38.sp,lineHeight=42.sp,fontWeight=FontWeight.Black,color=WHITE);Text("Big laughs. Bold questions. Your rules.",color=MUTE,fontSize=14.sp);Spacer(Modifier.height(22.dp));Card(colors=CardDefaults.cardColors(containerColor=PANEL),shape=RoundedCornerShape(22.dp)){Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("AFTER DARK",color=HOT,fontWeight=FontWeight.Black,letterSpacing=2.sp);Text("18+ mode is on",fontSize=18.sp,fontWeight=FontWeight.Bold);Text("Mature party prompts · consent-first",fontSize=12.sp,color=MUTE)};Switch(adult,{adult=it},colors=SwitchDefaults.colors(checkedThumbColor=HOT,checkedTrackColor=HOT.copy(.35f)))}};Spacer(Modifier.height(22.dp));Text("CHOOSE YOUR PLAY",fontSize=11.sp,color=MUTE,fontWeight=FontWeight.Bold,letterSpacing=2.sp);Spacer(Modifier.height(10.dp));HomeTile("OFFLINE PARTY","Play together on one phone", "🎲",VIOLET){page="setup"};Spacer(Modifier.height(10.dp));HomeTile("ONLINE ROOMS","Bring your friends together", "🌐",HOT){page="online"};Spacer(Modifier.height(10.dp));Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){SmallTile("Friends","👥",Modifier.weight(1f)){page="friends"};SmallTile("Settings","⚙️",Modifier.weight(1f)){page="settings"}};Spacer(Modifier.height(24.dp))};Text("18+ is for adults. Everyone can pass any prompt.",fontSize=11.sp,color=MUTE,textAlign=TextAlign.Center,modifier=Modifier.fillMaxWidth().padding(bottom=12.dp))}
 "setup"->Column(Modifier.fillMaxSize().padding(18.dp)){TopBar("Party setup"){page="home"};Text("Who's playing?",fontSize=29.sp,fontWeight=FontWeight.Black);Text("Add names or edit the ones already here.",color=MUTE,fontSize=13.sp);Spacer(Modifier.height(12.dp));LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)){itemsIndexed(names){index,name->Card(colors=CardDefaults.cardColors(containerColor=PANEL),shape=RoundedCornerShape(16.dp)){Row(Modifier.padding(8.dp),verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(34.dp).background(VIOLET.copy(.18f),CircleShape),contentAlignment=Alignment.Center){Text("${index+1}",fontWeight=FontWeight.Bold,color=VIOLET)};Spacer(Modifier.width(8.dp));OutlinedTextField(name,{value->names=names.toMutableList().also{it[index]=value}},modifier=Modifier.weight(1f),singleLine=true,label={Text("Player name")},shape=RoundedCornerShape(12.dp));IconButton(onClick={if(names.size>2)names=names.filterIndexed{idx,_->idx!=index}}){Icon(Icons.Default.Close,"Remove",tint=HOT)}}}};item{Spacer(Modifier.height(4.dp));OutlinedButton(onClick={if(names.size<20)names=names+"Player ${names.size+1}"},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(14.dp)){Icon(Icons.Default.Add,null);Text(" Add player (up to 20)")};Spacer(Modifier.height(12.dp));Text("CATEGORIES",fontSize=11.sp,color=MUTE,fontWeight=FontWeight.Bold,letterSpacing=2.sp);FlowRow(horizontalArrangement=Arrangement.spacedBy(7.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){listOf("Funny","Friends","Couples","Crushes","Deep","Party","Chaos","Flirty","Spicy","After Dark").forEach{cat->FilterChip(cat in categories,{categories=if(cat in categories)categories-cat else categories+cat},label={Text(cat)},colors=FilterChipDefaults.filterChipColors(selectedContainerColor=VIOLET.copy(.25f),selectedLabelColor=WHITE))}};Spacer(Modifier.height(8.dp));Text("After Dark prompts are mature, non-explicit and consent-first. Passing is always allowed.",color=MUTE,fontSize=12.sp)}};Button(onClick={page="game";score=0;round=0;kind="READY";prompt="Tap spin and let the chaos begin."},enabled=names.count{it.isNotBlank()}>=2&&categories.isNotEmpty(),modifier=Modifier.fillMaxWidth().height(54.dp),shape=RoundedCornerShape(16.dp)){Text("LET'S PLAY  ✦",fontWeight=FontWeight.Black)} }
 "game"->Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),horizontalAlignment=Alignment.CenterHorizontally){TopBar("Party mode"){page="setup"};Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){StatBox("ROUND",round.toString());StatBox("POINTS",score.toString());StatBox("PLAYERS",names.count{it.isNotBlank()}.toString())};Spacer(Modifier.height(24.dp));Text(if(spinning)"THE BOTTLE IS SPINNING" else "WHO'S IN THE HOT SEAT?",color=MUTE,fontSize=11.sp,letterSpacing=2.sp,fontWeight=FontWeight.Bold);Spacer(Modifier.height(14.dp));val spin by animateFloatAsState(angle,tween(1600),label="spin");val pulse by rememberInfiniteTransition(label="bottlePulse").animateFloat(initialValue=0.94f,targetValue=1.06f,animationSpec=infiniteRepeatable(tween(900,easing=FastOutSlowInEasing),RepeatMode.Reverse),label="pulseScale");Box(Modifier.size(190.dp).scale(if(spinning)1f else pulse).background(Brush.radialGradient(listOf(HOT.copy(.22f),VIOLET.copy(.35f),PANEL)),CircleShape).border(1.dp,VIOLET.copy(.45f),CircleShape),contentAlignment=Alignment.Center){Text("🍾",fontSize=90.sp,modifier=Modifier.rotate(spin))};Spacer(Modifier.height(14.dp));Text(active,fontSize=32.sp,fontWeight=FontWeight.Black,color=HOT);Button(onClick={if(!spinning)scope.launch{spinning=true;if(soundOn)GameFeedback.sound("spin");angle+=1440f+Random.nextInt(360,1080);delay(1650);if(soundOn)GameFeedback.sound("reveal");active=names.filter{it.isNotBlank()}.random();kind=listOf("TRUTH","DARE","CHAOS").random();prompt=when(kind){"TRUTH"->truths.random();"DARE"->dares.random();else->chaos.random()};round++;spinning=false}},enabled=!spinning,modifier=Modifier.fillMaxWidth().height(54.dp),shape=RoundedCornerShape(16.dp)){Text(if(spinning)"SPINNING…" else "SPIN THE BOTTLE  ↻",fontWeight=FontWeight.Black)};Spacer(Modifier.height(14.dp));AnimatedVisibility(visible=true,enter=fadeIn(tween(350))+slideInVertically(initialOffsetY={it/5})){Card(colors=CardDefaults.cardColors(containerColor=PANEL),shape=RoundedCornerShape(24.dp),modifier=Modifier.fillMaxWidth()){Column(Modifier.padding(20.dp)){Text(kind,color=GOLD,fontWeight=FontWeight.Black,letterSpacing=2.sp);Spacer(Modifier.height(10.dp));Text(prompt,fontSize=20.sp,lineHeight=28.sp,fontWeight=FontWeight.SemiBold);Spacer(Modifier.height(12.dp));Text("Your comfort comes first. Pass any time.",fontSize=12.sp,color=MUTE)}}};Spacer(Modifier.height(12.dp));Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){OutlinedButton(onClick={if(soundOn)GameFeedback.sound("pass");prompt="Skipped—no pressure. Spin again!";kind="READY"},modifier=Modifier.weight(1f),shape=RoundedCornerShape(14.dp)){Text("PASS")};Button(onClick={if(soundOn)GameFeedback.sound("success");score++;prompt="Nice! Ready for the next round?";kind="READY"},modifier=Modifier.weight(1f),shape=RoundedCornerShape(14.dp)){Text("DONE +1")}}}
 "online"->OnlineGame{page="home"}
 "friends"->Column(Modifier.fillMaxSize().padding(18.dp)){TopBar("Friends"){page="home"};Card(colors=CardDefaults.cardColors(containerColor=PANEL),shape=RoundedCornerShape(20.dp)){Column(Modifier.padding(18.dp)){Text("YOUR CREW",fontWeight=FontWeight.Black,fontSize=22.sp);Text("Search, requests and profiles need the connected backend.",color=MUTE,fontSize=13.sp);Spacer(Modifier.height(12.dp));OutlinedTextField("",{},label={Text("Search username")},modifier=Modifier.fillMaxWidth())}}}
 "settings"->Column(Modifier.fillMaxSize().padding(18.dp)){TopBar("Settings"){page="home"};Text("GAME PREFERENCES",color=MUTE,fontSize=11.sp,letterSpacing=2.sp,fontWeight=FontWeight.Bold);Card(colors=CardDefaults.cardColors(containerColor=PANEL),shape=RoundedCornerShape(20.dp)){Column(Modifier.padding(12.dp)){ListItem(headlineContent={Text("After Dark · 18+")},supportingContent={Text("Mature prompts (adult users only)")},trailingContent={Switch(adult,{adult=it})});HorizontalDivider(color=WHITE.copy(.08f));ListItem(headlineContent={Text("Game sound effects")},supportingContent={Text("Spin, reveal and action sounds")},trailingContent={Switch(soundOn,{soundOn=it;if(it)GameFeedback.sound("success")})});HorizontalDivider(color=WHITE.copy(.08f));ListItem(headlineContent={Text("Ambient game music")},supportingContent={Text("Soft looping background soundtrack")},trailingContent={Switch(musicOn,{musicOn=it})});HorizontalDivider(color=WHITE.copy(.08f));ListItem(headlineContent={Text("Visual theme")},supportingContent={Text("Midnight neon · violet & hot pink")});HorizontalDivider(color=WHITE.copy(.08f));ListItem(headlineContent={Text("Respect & consent")},supportingContent={Text("Passing is always okay. No pressure.")})}}}
 }}}}}
@Composable private fun HomeTile(title:String,subtitle:String,emoji:String,tint:Color,onClick:()->Unit){Card(onClick=onClick,colors=CardDefaults.cardColors(containerColor=PANEL),shape=RoundedCornerShape(20.dp),modifier=Modifier.fillMaxWidth()){Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(48.dp).background(tint.copy(.18f),RoundedCornerShape(15.dp)),contentAlignment=Alignment.Center){Text(emoji,fontSize=24.sp)};Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text(title,fontWeight=FontWeight.Black,fontSize=16.sp);Text(subtitle,color=MUTE,fontSize=12.sp)};Icon(Icons.Default.ArrowForward,null,tint=tint)}}}
@Composable private fun SmallTile(title:String,emoji:String,modifier:Modifier,onClick:()->Unit){Card(onClick=onClick,modifier=modifier,colors=CardDefaults.cardColors(containerColor=PANEL),shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally){Text(emoji,fontSize=22.sp);Text(title,fontWeight=FontWeight.Bold)}}}
@Composable private fun TopBar(title:String,back:()->Unit){Row(Modifier.fillMaxWidth().padding(bottom=18.dp),verticalAlignment=Alignment.CenterVertically){IconButton(onClick=back){Icon(Icons.Default.ArrowBack,"Back",tint=WHITE)};Text(title,fontWeight=FontWeight.Black,fontSize=21.sp)}}
@Composable private fun StatBox(label:String,value:String){Card(colors=CardDefaults.cardColors(containerColor=PANEL),shape=RoundedCornerShape(14.dp)){Column(Modifier.padding(horizontal=18.dp,vertical=10.dp),horizontalAlignment=Alignment.CenterHorizontally){Text(label,fontSize=10.sp,color=MUTE,letterSpacing=1.sp);Text(value,fontSize=20.sp,fontWeight=FontWeight.Black)}}}
