@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.truthandchaos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

private val BG=Color(0xFF090914); private val CARD=Color(0xFF19182B); private val PURPLE=Color(0xFF9B5CFF); private val PINK=Color(0xFFFF4FA3); private val MUTED=Color(0xFFAAA9C2)
class MainActivity:ComponentActivity(){override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent{App()}}}
@Composable fun App(){
 var page by remember{mutableStateOf("home")}; var names by remember{mutableStateOf(listOf("Player 1","Player 2"))}; var chosen by remember{mutableStateOf(setOf("Funny","Friends","Party","Chaos"))}; var adult by remember{mutableStateOf(false)}
 var active by remember{mutableStateOf("Player 1")}; var prompt by remember{mutableStateOf("Spin to begin!")}; var kind by remember{mutableStateOf("Ready")}; var score by remember{mutableIntStateOf(0)}; var round by remember{mutableIntStateOf(0)}; var angle by remember{mutableFloatStateOf(0f)}; var spinning by remember{mutableStateOf(false)}; val scope=rememberCoroutineScope()
 val truths=TRUTHS
 val dares=DARES
 val chaos=CHAOS
 MaterialTheme(colorScheme=darkColorScheme(primary=PURPLE,secondary=PINK,background=BG,surface=CARD,onBackground=Color.White,onSurface=Color.White)) { Surface(Modifier.fillMaxSize(),color=BG){
 when(page){
 "home"->Column(Modifier.fillMaxSize().padding(22.dp),verticalArrangement=Arrangement.SpaceBetween){Column{Spacer(Modifier.height(24.dp));Text("TRUTH",fontSize=43.sp,fontWeight=FontWeight.Black,letterSpacing=3.sp);Text("& CHAOS",fontSize=43.sp,fontWeight=FontWeight.Black,color=PINK,letterSpacing=3.sp);Text("ONE QUESTION. ONE DARE. ZERO EXCUSES.",fontSize=11.sp,color=MUTED);Spacer(Modifier.height(34.dp));Text("Choose your chaos",fontSize=25.sp,fontWeight=FontWeight.Bold);Text("Play your way—with your people.",color=MUTED)};Column(verticalArrangement=Arrangement.spacedBy(12.dp)){ActionCard("PLAY OFFLINE","No account or internet required",Icons.Default.PlayArrow,PURPLE){page="setup"};ActionCard("PLAY ONLINE","Private rooms with friends",Icons.Default.Public,PINK){page="online"};Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){MiniCard("Friends",Icons.Default.People,Modifier.weight(1f)){page="friends"};MiniCard("Settings",Icons.Default.Settings,Modifier.weight(1f)){page="settings"}}};Text("Made for good friends and questionable answers.",color=MUTED,fontSize=12.sp,textAlign=TextAlign.Center,modifier=Modifier.fillMaxWidth())}
 "setup"->Column(Modifier.fillMaxSize().padding(16.dp)){Header("Set up game"){page="home"};var entry by remember{mutableStateOf("")};Text("Players (${names.size})",fontSize=20.sp,fontWeight=FontWeight.Bold);Row(verticalAlignment=Alignment.CenterVertically){OutlinedTextField(entry,{entry=it},label={Text("Player name")},modifier=Modifier.weight(1f),singleLine=true);Spacer(Modifier.width(8.dp));Button(onClick={if(entry.isNotBlank()&&names.size<20){names=names+entry.trim();entry=""}}){Text("Add")}};LazyColumn(Modifier.weight(1f)){items(names){n->ListItem(headlineContent={Text(n)},trailingContent={IconButton(onClick={if(names.size>2)names=names-n else names=listOf("Player 1","Player 2")}){Icon(Icons.Default.Close,"Remove")}})};item{Column(Modifier.fillMaxWidth()){Text("Categories",fontSize=20.sp,fontWeight=FontWeight.Bold);Text("Select categories",color=MUTED);FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf("Funny","Friends","Couples","Crushes","Deep","Party","Chaos","Never Have I Ever","Flirty","Spicy").forEach{c->FilterChip(c in chosen,{chosen=if(c in chosen)chosen-c else chosen+c},label={Text(c)})}};Spacer(Modifier.height(12.dp));Card(colors=CardDefaults.cardColors(containerColor=CARD),modifier=Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){Text("After Dark · 18+",color=PINK,fontWeight=FontWeight.Bold);Text("Separate optional mature mode. Adults only; everyone must consent. Safe dares and passing are always allowed.",fontSize=12.sp,color=MUTED);Row(verticalAlignment=Alignment.CenterVertically){Checkbox(adult,{adult=it});Text("Enable 18+ mode")}}}}}};Button(onClick={page="game";score=0;round=0;kind="Ready";prompt="Spin to begin!"},enabled=names.size>=2&&chosen.isNotEmpty(),modifier=Modifier.fillMaxWidth()){Text("START GAME")}}
 "game"->Column(Modifier.fillMaxSize().padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally){Header("Offline game"){page="home"};Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Stat("ROUND",round.toString());Stat("SCORE",score.toString());Stat("PLAYERS",names.size.toString())};Spacer(Modifier.height(20.dp));Text(if(spinning)"BOTTLE IS CHOOSING…" else "WHO'S NEXT?",color=MUTED,letterSpacing=2.sp);Spacer(Modifier.height(20.dp));val animated by animateFloatAsState(angle,tween(1600),label="spin");Box(Modifier.size(190.dp).background(PURPLE.copy(.18f),CircleShape),contentAlignment=Alignment.Center){Text("🍾",fontSize=90.sp,modifier=Modifier.rotate(animated))};Spacer(Modifier.height(20.dp));Text(active,fontSize=30.sp,fontWeight=FontWeight.ExtraBold,color=PINK);Button(onClick={if(!spinning)scope.launch{spinning=true;angle+=1440f+Random.nextInt(360,1080);delay(1650);active=names.random();kind=listOf("Truth","Dare","Chaos").random();prompt=when(kind){"Truth"->truths.random();"Dare"->dares.random();else->chaos.random()};round++;spinning=false}},enabled=!spinning,modifier=Modifier.fillMaxWidth().height(54.dp)){Text(if(spinning)"SPINNING…" else "SPIN THE BOTTLE")};Spacer(Modifier.height(16.dp));Card(colors=CardDefaults.cardColors(containerColor=CARD),shape=RoundedCornerShape(20.dp),modifier=Modifier.fillMaxWidth()){Column(Modifier.padding(18.dp)){Text(kind.uppercase(),color=Color(0xFFFFB35C),fontWeight=FontWeight.Bold);Spacer(Modifier.height(8.dp));Text(prompt,fontSize=18.sp);Spacer(Modifier.height(10.dp));Text("Passing is always okay. Keep it fun and respectful.",fontSize=12.sp,color=MUTED)}};Spacer(Modifier.height(12.dp));Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){OutlinedButton(onClick={prompt="Skipped. No pressure—spin again.";kind="Ready"},modifier=Modifier.weight(1f)){Text("PASS / SKIP")};Button(onClick={score++;prompt="Ready for the next round?";kind="Ready"},modifier=Modifier.weight(1f)){Text("DONE +1")}}}
 "online"->OnlineGame{page="home"}
 "friends"->Column(Modifier.fillMaxSize().padding(16.dp)){Header("Friends"){page="home"};var q by remember{mutableStateOf("")};OutlinedTextField(q,{q=it},label={Text("Search username")},leadingIcon={Icon(Icons.Default.Search,null)},modifier=Modifier.fillMaxWidth());Spacer(Modifier.height(16.dp));Text("Friend requests, profiles, and online status become active after backend integration.",color=MUTED);Card(colors=CardDefaults.cardColors(containerColor=CARD)){Column(Modifier.padding(14.dp)){Text("Friend features",fontWeight=FontWeight.Bold);Text("Search · Requests · Presence · Profiles · Invite to games",color=MUTED)}}}
 "chat"->Column(Modifier.fillMaxSize().padding(16.dp)){Header("Messages"){page="online"};Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){Text("Your chats will show here once the backend is connected.",color=MUTED,textAlign=TextAlign.Center)};OutlinedTextField("",{},label={Text("Message")},modifier=Modifier.fillMaxWidth())}
 "settings"->Column(Modifier.fillMaxSize().padding(16.dp)){Header("Settings"){page="home"};ListItem(headlineContent={Text("After Dark 18+ mode")},supportingContent={Text("Separate adult-only opt-in category")},trailingContent={Switch(adult,{adult=it})});ListItem(headlineContent={Text("Theme")},supportingContent={Text("Dark neon theme")});ListItem(headlineContent={Text("Account & privacy")},supportingContent={Text("Online features will be configured with backend")})}
 }
 }}}
@Composable private fun ActionCard(title:String,sub:String,icon:androidx.compose.ui.graphics.vector.ImageVector,tint:Color,onClick:()->Unit){Card(onClick=onClick,colors=CardDefaults.cardColors(containerColor=CARD),shape=RoundedCornerShape(20.dp),modifier=Modifier.fillMaxWidth()){Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(48.dp).background(tint.copy(alpha=.15f),CircleShape),contentAlignment=Alignment.Center){Icon(icon,null,tint=tint)};Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text(title,fontWeight=FontWeight.ExtraBold,fontSize=17.sp);Text(sub,color=MUTED,fontSize=12.sp)};Icon(Icons.Default.ArrowForward,null,tint=tint)}}}
@Composable private fun MiniCard(title:String,icon:androidx.compose.ui.graphics.vector.ImageVector,modifier:Modifier,onClick:()->Unit){Card(onClick=onClick,modifier=modifier,colors=CardDefaults.cardColors(containerColor=CARD)){Column(Modifier.padding(14.dp),horizontalAlignment=Alignment.CenterHorizontally){Icon(icon,null,tint=PURPLE);Text(title,fontWeight=FontWeight.Bold)}}}
@Composable private fun Header(title:String,back:()->Unit){Row(Modifier.fillMaxWidth().padding(bottom=12.dp),verticalAlignment=Alignment.CenterVertically){IconButton(onClick=back){Icon(Icons.Default.ArrowBack,"Back")};Text(title,fontWeight=FontWeight.Bold,fontSize=20.sp)}}
@Composable private fun Stat(label:String,value:String){Column(horizontalAlignment=Alignment.CenterHorizontally){Text(label,color=MUTED,fontSize=11.sp);Text(value,fontSize=18.sp,fontWeight=FontWeight.Bold)}}
