@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.truthandchaos

import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.random.Random

private val OCARD = Color(0xFF19182B)
private val OPURPLE = Color(0xFF9B5CFF)
private val OPINK = Color(0xFFFF4FA3)
private val OORANGE = Color(0xFFFFB35C)
private val OGREEN = Color(0xFF4ADE80)
private val OMUTED = Color(0xFFAAA9C2)
private val OERROR = Color(0xFFFF6B6B)

data class Player(val id: Int, val name: String, val score: Int)
data class Session(val code: String, val playerId: Int, val token: String)
data class ChatMsg(val id: Int, val playerId: Int, val name: String, val text: String, val kind: String, val round: Int)
data class RoomState(
    val code: String,
    val status: String,
    val hostId: Int,
    val activeId: Int,
    val round: Int,
    val spinSeq: Int,
    val active: String,
    val kind: String,
    val prompt: String,
    val votes: Int,
    val needed: Int,
    val voted: Boolean,
    val players: List<Player>
)

class OnlineVm(private val scope: CoroutineScope) {
    var session by mutableStateOf<Session?>(null)
    var room by mutableStateOf<RoomState?>(null)
    var error by mutableStateOf("")
    var busy by mutableStateOf(false)
    var angle by mutableFloatStateOf(0f)
    var spinning by mutableStateOf(false)
    var shownActive by mutableStateOf("")
    var shownActiveId by mutableIntStateOf(0)
    var shownKind by mutableStateOf("Ready")
    var shownPrompt by mutableStateOf("Spin to begin!")
    var tab by mutableIntStateOf(0)
    var unread by mutableIntStateOf(0)
    val chat: SnapshotStateList<ChatMsg> = mutableStateListOf()
    private var lastChatId = 0
    private var seeded = false
    private var shownSeq = -1
    private var pollJob: Job? = null

    private fun sync(r: RoomState) {
        shownActive = r.active
        shownActiveId = r.activeId
        shownKind = r.kind
        shownPrompt = r.prompt
    }

    private fun resetLocal() {
        pollJob?.cancel()
        session = null
        room = null
        shownSeq = -1
        spinning = false
        shownActive = ""
        shownActiveId = 0
        shownKind = "Ready"
        shownPrompt = "Spin to begin!"
        chat.clear()
        lastChatId = 0
        seeded = false
        tab = 0
        unread = 0
    }

    private fun applyState(r: JSONObject) {
        val ro = r.optJSONObject("room") ?: return
        val list = ArrayList<Player>()
        val ps = r.optJSONArray("players")
        if (ps != null) {
            for (i in 0 until ps.length()) {
                val p = ps.getJSONObject(i)
                list.add(Player(p.optInt("id"), p.optString("name"), p.optInt("score")))
            }
        }
        val cs = r.optJSONArray("chat")
        if (cs != null) {
            val myId = session?.playerId ?: -1
            for (i in 0 until cs.length()) {
                val c = cs.getJSONObject(i)
                val id = c.optInt("id")
                if (id > lastChatId) {
                    lastChatId = id
                    chat.add(ChatMsg(id, c.optInt("pid"), c.optString("name"), c.optString("msg"), c.optString("kind"), c.optInt("round")))
                    if (seeded && tab != 1 && c.optInt("pid") != myId && c.optString("kind") != "system") unread++
                }
            }
            while (chat.size > 200) chat.removeAt(0)
        }
        val st = RoomState(
            code = ro.optString("code"),
            status = ro.optString("status"),
            hostId = ro.optInt("host_id"),
            activeId = ro.optInt("active_id"),
            round = ro.optInt("round"),
            spinSeq = ro.optInt("spin_seq"),
            active = ro.optString("active"),
            kind = ro.optString("kind", "Ready"),
            prompt = ro.optString("prompt"),
            votes = ro.optInt("votes"),
            needed = ro.optInt("needed"),
            voted = r.optBoolean("voted"),
            players = list
        )
        room = st
        if (st.status != "playing") {
            shownSeq = -1
            return
        }
        if (shownSeq == -1) {
            shownSeq = st.spinSeq
            sync(st)
            return
        }
        if (st.spinSeq != shownSeq) {
            shownSeq = st.spinSeq
            spinning = true
            angle += 1440f + Random.nextInt(360, 1080)
            scope.launch {
                delay(1650)
                spinning = false
                room?.let { sync(it) }
            }
        } else if (!spinning) {
            sync(st)
        }
    }

    private fun request(action: String, extra: Map<String, String> = emptyMap(), onOk: (JSONObject) -> Unit = {}) {
        scope.launch {
            busy = true
            try {
                val p = HashMap<String, String>(extra)
                val s = session
                if (s != null) {
                    p["code"] = s.code
                    p["token"] = s.token
                    p["since"] = lastChatId.toString()
                }
                val r = Api.call(action, p)
                if (r.optBoolean("ok")) {
                    error = ""
                    onOk(r)
                } else {
                    error = r.optString("error", "Something went wrong")
                    if (r.optBoolean("gone")) resetLocal()
                }
            } catch (e: ApiError) {
                error = e.message ?: "Server error"
            } catch (e: Exception) {
                error = "Can't reach the server. Check your internet and try again."
            }
            busy = false
        }
    }

    private fun startSession(r: JSONObject) {
        session = Session(r.optString("code"), r.optInt("player_id"), r.optString("token"))
        shownSeq = -1
        chat.clear()
        lastChatId = 0
        seeded = false
        unread = 0
        tab = 0
        applyState(r)
        seeded = true
        startPolling()
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (true) {
                delay(3000)
                val s = session ?: break
                try {
                    val r = Api.call(
                        "state",
                        mapOf("code" to s.code, "token" to s.token, "since" to lastChatId.toString())
                    )
                    if (r.optBoolean("ok")) {
                        applyState(r)
                    } else if (r.optBoolean("gone")) {
                        error = r.optString("error", "You left the room.")
                        resetLocal()
                        break
                    }
                } catch (e: Exception) {
                    // temporary network problem: try again on the next tick
                }
            }
        }
    }

    fun create(name: String) = request("create", mapOf("name" to name)) { startSession(it) }
    fun join(name: String, code: String) = request("join", mapOf("name" to name, "code" to code)) { startSession(it) }
    fun start() = request("start") { applyState(it) }
    fun pass() = request("pass") { applyState(it) }
    fun endGame() = request("endgame") { applyState(it) }
    fun rate(value: Int) = request("rate", mapOf("value" to value.toString())) { applyState(it) }
    fun sendChat(text: String, asAnswer: Boolean) {
        val extra = HashMap<String, String>()
        extra["msg"] = text
        if (asAnswer) extra["answer"] = "1"
        request("chat", extra) { applyState(it) }
    }

    fun spin() {
        val kind = listOf("Truth", "Dare", "Chaos").random()
        val prompt = when (kind) {
            "Truth" -> TRUTHS.random()
            "Dare" -> DARES.random()
            else -> CHAOS.random()
        }
        request("spin", mapOf("kind" to kind, "prompt" to prompt)) { applyState(it) }
    }

    fun leave() {
        val s = session
        scope.launch {
            if (s != null) {
                try {
                    Api.call("leave", mapOf("code" to s.code, "token" to s.token))
                } catch (e: Exception) {
                    // ignore: leaving locally anyway
                }
            }
            error = ""
            resetLocal()
        }
    }
}

@Composable
fun OnlineGame(onExit: () -> Unit) {
    val scope = rememberCoroutineScope()
    val vm = remember { OnlineVm(scope) }
    var name by remember { mutableStateOf("") }
    var codeInput by remember { mutableStateOf("") }
    val room = vm.room
    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (vm.room == null) onExit() else vm.leave() }) {
                Icon(Icons.Default.ArrowBack, "Back")
            }
            Text(
                if (room == null) "Play online" else "Room ${room.code}",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                modifier = Modifier.weight(1f)
            )
            if (room != null) {
                Text("${room.players.size} online", color = OGREEN, fontSize = 13.sp)
            }
        }
        if (vm.error.isNotEmpty()) {
            Text(vm.error, color = OERROR, fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
        }
        if (room == null) {
            EntryView(vm, name, { name = it }, codeInput, { codeInput = it })
        } else {
            val playing = room.status == "playing"
            val titles = if (playing) listOf("GAME", "CHAT", "SCORES") else listOf("LOBBY", "CHAT")
            val t = if (vm.tab < titles.size) vm.tab else 0
            val myId = vm.session?.playerId ?: -1
            TabRow(selectedTabIndex = t, containerColor = Color.Transparent) {
                titles.forEachIndexed { i, title ->
                    Tab(
                        selected = t == i,
                        onClick = {
                            vm.tab = i
                            if (i == 1) vm.unread = 0
                        },
                        text = {
                            Text(
                                if (i == 1 && vm.unread > 0) "CHAT (${vm.unread})" else title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (t == 1) {
                    ChatView(vm, myId)
                } else if (!playing) {
                    LobbyView(vm, room)
                } else if (t == 0) {
                    GameView(vm, room)
                } else {
                    ScoresView(vm, room)
                }
            }
        }
    }
}

@Composable
private fun EntryView(vm: OnlineVm, name: String, onName: (String) -> Unit, code: String, onCode: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(8.dp))
        Text("🌍 Play with friends", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
        Text(
            "Spin the bottle together from different phones. Answer in the chat, and your friends give you points.",
            color = OMUTED,
            fontSize = 14.sp
        )
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { onName(it.take(20)) },
            label = { Text("Your name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = OCARD),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Start a new room", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("You get a 4-letter code to share with friends.", color = OMUTED, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { vm.create(name.trim()) },
                    enabled = name.isNotBlank() && !vm.busy,
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) { Text("CREATE ROOM") }
            }
        }
        Spacer(Modifier.height(12.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = OCARD),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Join a friend's room", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = code,
                    onValueChange = { onCode(it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(6)) },
                    label = { Text("Room code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { vm.join(name.trim(), code) },
                    enabled = name.isNotBlank() && code.length >= 4 && !vm.busy,
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) { Text("JOIN ROOM") }
            }
        }
        if (vm.busy) {
            Spacer(Modifier.height(12.dp))
            Text("Connecting…", color = OMUTED)
        }
    }
}

@Composable
private fun Avatar(name: String, size: Int, highlight: Boolean) {
    val letter = if (name.isEmpty()) "?" else name.substring(0, 1).uppercase()
    Box(
        Modifier.size(size.dp).background(if (highlight) OPINK else OPURPLE, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(letter, fontWeight = FontWeight.Bold, fontSize = (size * 0.45f).sp, color = Color.White)
    }
}

@Composable
private fun LobbyView(vm: OnlineVm, room: RoomState) {
    val ctx = LocalContext.current
    val isHost = vm.session?.playerId == room.hostId
    Column(Modifier.fillMaxSize()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = OCARD),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("ROOM CODE", color = OMUTED, fontSize = 12.sp, letterSpacing = 2.sp)
                Text(room.code, fontSize = 44.sp, fontWeight = FontWeight.Black, color = OPINK, letterSpacing = 6.sp)
                OutlinedButton(onClick = {
                    val i = Intent(Intent.ACTION_SEND)
                    i.type = "text/plain"
                    i.putExtra(Intent.EXTRA_TEXT, "Join my Truth & Chaos room! Open the app, tap Play online, and enter code: ${room.code}")
                    ctx.startActivity(Intent.createChooser(i, "Share room code"))
                }) { Text("SHARE CODE") }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Players (${room.players.size}/20)", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        LazyColumn(Modifier.weight(1f)) {
            items(room.players, key = { it.id }) { p ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(p.name, 36, p.id == room.hostId)
                    Spacer(Modifier.width(12.dp))
                    Text(p.name, fontSize = 17.sp, modifier = Modifier.weight(1f))
                    if (p.id == room.hostId) Text("HOST", color = OPINK, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (isHost) {
            Button(
                onClick = { vm.start() },
                enabled = room.players.size >= 2 && !vm.busy,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text(if (room.players.size >= 2) "START GAME" else "WAITING FOR PLAYERS…") }
        } else {
            Text("Waiting for the host to start the game…", color = OMUTED, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { vm.leave() }, modifier = Modifier.fillMaxWidth()) { Text("LEAVE ROOM") }
    }
}

@Composable
private fun GameView(vm: OnlineVm, room: RoomState) {
    val myId = vm.session?.playerId ?: -1
    val isActive = myId == vm.shownActiveId
    val isHost = myId == room.hostId
    val roundOn = vm.shownKind != "Ready"
    val animated by animateFloatAsState(vm.angle, tween(1600), label = "spin")
    var answer by remember { mutableStateOf("") }
    LaunchedEffect(room.round) { answer = "" }
    val answerMsg = vm.chat.lastOrNull { it.kind == "answer" && it.round == room.round }
    val me = room.players.firstOrNull { it.id == myId }
    val kindColor = when (vm.shownKind) {
        "Truth" -> Color(0xFFB48CFF)
        "Dare" -> OORANGE
        "Chaos" -> OPINK
        else -> OMUTED
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            OStat("ROUND", room.round.toString())
            OStat("YOUR SCORE", (me?.score ?: 0).toString())
            OStat("VOTES", if (roundOn && !vm.spinning) "${room.votes}/${room.needed}" else "-")
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.size(120.dp).background(OPURPLE.copy(.18f), CircleShape), contentAlignment = Alignment.Center) {
            Text("🍾", fontSize = 56.sp, modifier = Modifier.rotate(animated))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (vm.spinning) "BOTTLE IS CHOOSING…" else if (vm.shownActive.isEmpty()) "Spin to start" else if (isActive) "It's YOU, ${vm.shownActive}!" else "${vm.shownActive}'s turn",
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold,
            color = OPINK,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        if (!roundOn || vm.spinning) {
            Button(
                onClick = { vm.spin() },
                enabled = !vm.spinning && !vm.busy,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text(if (vm.spinning) "SPINNING…" else "SPIN THE BOTTLE") }
            Spacer(Modifier.height(10.dp))
        }
        Card(
            colors = CardDefaults.cardColors(containerColor = OCARD),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    if (vm.spinning) "…" else if (roundOn) vm.shownKind.uppercase() else "READY",
                    color = kindColor,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(if (vm.spinning) "Get ready…" else vm.shownPrompt, fontSize = 18.sp)
            }
        }
        if (roundOn && !vm.spinning) {
            Spacer(Modifier.height(12.dp))
            if (isActive) {
                OutlinedTextField(
                    value = answer,
                    onValueChange = { answer = it.take(300) },
                    label = { Text("Type your answer (or what you did)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        vm.sendChat(answer.trim(), true)
                        answer = ""
                    },
                    enabled = answer.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("SEND ANSWER") }
                Spacer(Modifier.height(6.dp))
                Text("Your friends will give you points. You can't score yourself.", color = OMUTED, fontSize = 12.sp, textAlign = TextAlign.Center)
                OutlinedButton(onClick = { vm.pass() }, modifier = Modifier.fillMaxWidth()) { Text("PASS (no points)") }
            } else {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF2A2012)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp)) {
                        if (answerMsg != null) {
                            Text("💬 ${answerMsg.name}'s answer", color = OORANGE, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(answerMsg.text, fontSize = 17.sp)
                        } else {
                            Text("Waiting for ${vm.shownActive} to answer…", color = OMUTED)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (room.voted) {
                    Text("✅ Your vote is in. Waiting for the others (${room.votes}/${room.needed})", color = OGREEN, textAlign = TextAlign.Center)
                } else {
                    Text("Did ${vm.shownActive} do it well?", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { vm.rate(1) },
                            enabled = !vm.busy,
                            modifier = Modifier.weight(1f).height(50.dp)
                        ) { Text("👍 GIVE +1") }
                        OutlinedButton(
                            onClick = { vm.rate(0) },
                            enabled = !vm.busy,
                            modifier = Modifier.weight(1f).height(50.dp)
                        ) { Text("👎 NO POINT") }
                    }
                }
                if (isHost) {
                    TextButton(onClick = { vm.pass() }) { Text("End this round (host)", color = OMUTED, fontSize = 12.sp) }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ScoresView(vm: OnlineVm, room: RoomState) {
    val myId = vm.session?.playerId ?: -1
    val isHost = myId == room.hostId
    val sorted = room.players.sortedByDescending { it.score }
    val max = maxOf(1, sorted.firstOrNull()?.score ?: 1)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text("🏆 Leaderboard", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Text("Points come from the other players after each turn.", color = OMUTED, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        sorted.forEachIndexed { i, p ->
            Card(
                colors = CardDefaults.cardColors(containerColor = OCARD),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            ) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            when (i) {
                                0 -> "🥇"
                                1 -> "🥈"
                                2 -> "🥉"
                                else -> "${i + 1}."
                            },
                            fontSize = 20.sp,
                            modifier = Modifier.width(38.dp)
                        )
                        Text(
                            p.name + if (p.id == myId) " (you)" else "",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text("${p.score} pts", color = OPINK, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth().height(6.dp).background(Color(0x22FFFFFF), RoundedCornerShape(3.dp))) {
                        Box(
                            Modifier.fillMaxWidth(p.score.toFloat() / max.toFloat()).height(6.dp)
                                .background(OPURPLE, RoundedCornerShape(3.dp))
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (isHost) {
            OutlinedButton(onClick = { vm.endGame() }, modifier = Modifier.fillMaxWidth()) { Text("END GAME (back to lobby)") }
            Spacer(Modifier.height(8.dp))
        }
        OutlinedButton(onClick = { vm.leave() }, modifier = Modifier.fillMaxWidth()) { Text("LEAVE ROOM") }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ChatView(vm: OnlineVm, myId: Int) {
    var text by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    LaunchedEffect(vm.chat.size) {
        if (vm.chat.isNotEmpty()) listState.animateScrollToItem(vm.chat.size - 1)
    }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState) {
            items(vm.chat, key = { it.id }) { m -> ChatBubble(m, m.playerId == myId) }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(300) },
                placeholder = { Text("Type a message…") },
                modifier = Modifier.weight(1f),
                maxLines = 3
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    vm.sendChat(text.trim(), false)
                    text = ""
                },
                enabled = text.isNotBlank()
            ) { Text("SEND") }
        }
    }
}

@Composable
private fun ChatBubble(m: ChatMsg, mine: Boolean) {
    if (m.kind == "system") {
        Text(
            m.text,
            color = OMUTED,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
        )
    } else {
        val isAnswer = m.kind == "answer"
        Column(
            Modifier.fillMaxWidth().padding(vertical = 3.dp),
            horizontalAlignment = if (mine) Alignment.End else Alignment.Start
        ) {
            Text(
                if (isAnswer) m.name + "  ·  ANSWER" else m.name,
                color = if (isAnswer) OORANGE else OMUTED,
                fontSize = 11.sp
            )
            Box(
                Modifier.widthIn(max = 290.dp)
                    .background(
                        if (isAnswer) Color(0xFF3A2A12) else if (mine) OPURPLE else OCARD,
                        RoundedCornerShape(14.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(m.text, fontSize = 15.sp)
            }
        }
    }
}

@Composable
private fun OStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = OMUTED, fontSize = 11.sp)
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}
