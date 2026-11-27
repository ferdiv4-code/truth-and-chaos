@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.truthandchaos

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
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
private val OMUTED = Color(0xFFAAA9C2)

data class Player(val id: Int, val name: String)
data class Session(val code: String, val playerId: Int, val token: String)
data class RoomState(
    val code: String,
    val status: String,
    val hostId: Int,
    val round: Int,
    val score: Int,
    val spinSeq: Int,
    val active: String,
    val kind: String,
    val prompt: String,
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
    var shownKind by mutableStateOf("Ready")
    var shownPrompt by mutableStateOf("Spin to begin!")
    private var shownSeq = -1
    private var pollJob: Job? = null

    private fun sync(r: RoomState) {
        shownActive = r.active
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
        shownKind = "Ready"
        shownPrompt = "Spin to begin!"
    }

    private fun applyState(r: JSONObject) {
        val ro = r.optJSONObject("room") ?: return
        val list = ArrayList<Player>()
        val ps = r.optJSONArray("players")
        if (ps != null) {
            for (i in 0 until ps.length()) {
                val p = ps.getJSONObject(i)
                list.add(Player(p.optInt("id"), p.optString("name")))
            }
        }
        val st = RoomState(
            code = ro.optString("code"),
            status = ro.optString("status"),
            hostId = ro.optInt("host_id"),
            round = ro.optInt("round"),
            score = ro.optInt("score"),
            spinSeq = ro.optInt("spin_seq"),
            active = ro.optString("active"),
            kind = ro.optString("kind", "Ready"),
            prompt = ro.optString("prompt"),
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
        applyState(r)
        startPolling()
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (true) {
                delay(3000)
                val s = session ?: break
                try {
                    val r = Api.call("state", mapOf("code" to s.code, "token" to s.token))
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
    fun done() = request("done") { applyState(it) }
    fun pass() = request("pass") { applyState(it) }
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
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (vm.room == null) onExit() else vm.leave() }) {
                Icon(Icons.Default.ArrowBack, "Back")
            }
            Text(
                if (room == null) "Play online" else "Room ${room.code}",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
        }
        if (vm.error.isNotEmpty()) {
            Text(vm.error, color = Color(0xFFFF6B6B), fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
        }
        if (room == null) {
            Text("Play with friends", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Create a room and share the code, or join a friend's room.", color = OMUTED)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(20) },
                label = { Text("Your name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { vm.create(name.trim()) },
                enabled = name.isNotBlank() && !vm.busy,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text("CREATE ROOM") }
            Spacer(Modifier.height(24.dp))
            Text("Or join a friend's room", color = OMUTED)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = codeInput,
                onValueChange = { codeInput = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(6) },
                label = { Text("Room code") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { vm.join(name.trim(), codeInput) },
                enabled = name.isNotBlank() && codeInput.length >= 4 && !vm.busy,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text("JOIN ROOM") }
            if (vm.busy) {
                Spacer(Modifier.height(12.dp))
                Text("Connecting…", color = OMUTED)
            }
        } else if (room.status != "playing") {
            LobbyView(vm, room)
        } else {
            PlayView(vm, room)
        }
    }
}

@Composable
private fun LobbyView(vm: OnlineVm, room: RoomState) {
    val isHost = vm.session?.playerId == room.hostId
    Column(Modifier.fillMaxSize()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = OCARD),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("ROOM CODE", color = OMUTED, fontSize = 12.sp, letterSpacing = 2.sp)
                Text(room.code, fontSize = 44.sp, fontWeight = FontWeight.Black, color = OPINK, letterSpacing = 6.sp)
                Text("Share this code with your friends", color = OMUTED, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Players (${room.players.size}/20)", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        LazyColumn(Modifier.weight(1f)) {
            items(room.players) { p ->
                Text(
                    p.name + if (p.id == room.hostId) "  (host)" else "",
                    fontSize = 17.sp,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }
        }
        if (isHost) {
            Button(
                onClick = { vm.start() },
                enabled = room.players.size >= 2 && !vm.busy,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text(if (room.players.size >= 2) "START GAME" else "WAITING FOR PLAYERS…") }
        } else {
            Text("Waiting for the host to start the game…", color = OMUTED)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { vm.leave() }, modifier = Modifier.fillMaxWidth()) { Text("LEAVE ROOM") }
    }
}

@Composable
private fun PlayView(vm: OnlineVm, room: RoomState) {
    val animated by animateFloatAsState(vm.angle, tween(1600), label = "spin")
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            OStat("ROUND", room.round.toString())
            OStat("SCORE", room.score.toString())
            OStat("PLAYERS", room.players.size.toString())
        }
        Spacer(Modifier.height(16.dp))
        Text(if (vm.spinning) "BOTTLE IS CHOOSING…" else "WHO'S NEXT?", color = OMUTED, letterSpacing = 2.sp)
        Spacer(Modifier.height(16.dp))
        Box(Modifier.size(170.dp).background(OPURPLE.copy(.18f), CircleShape), contentAlignment = Alignment.Center) {
            Text("🍾", fontSize = 80.sp, modifier = Modifier.rotate(animated))
        }
        Spacer(Modifier.height(16.dp))
        Text(
            if (vm.shownActive.isEmpty()) "Spin to start" else vm.shownActive,
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold,
            color = OPINK
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { vm.spin() },
            enabled = !vm.spinning && !vm.busy,
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) { Text(if (vm.spinning) "SPINNING…" else "SPIN THE BOTTLE") }
        Spacer(Modifier.height(16.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = OCARD),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(18.dp)) {
                Text(vm.shownKind.uppercase(), color = Color(0xFFFFB35C), fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(vm.shownPrompt, fontSize = 18.sp)
                Spacer(Modifier.height(10.dp))
                Text("Passing is always okay. Keep it fun and respectful.", fontSize = 12.sp, color = OMUTED)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { vm.pass() },
                enabled = !vm.spinning && vm.shownKind != "Ready",
                modifier = Modifier.weight(1f)
            ) { Text("PASS / SKIP") }
            Button(
                onClick = { vm.done() },
                enabled = !vm.spinning && vm.shownKind != "Ready",
                modifier = Modifier.weight(1f)
            ) { Text("DONE +1") }
        }
        Spacer(Modifier.height(12.dp))
        Text("In the room: " + room.players.joinToString(", ") { it.name }, color = OMUTED, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { vm.leave() }, modifier = Modifier.fillMaxWidth()) { Text("LEAVE ROOM") }
    }
}

@Composable
private fun OStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = OMUTED, fontSize = 11.sp)
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}
