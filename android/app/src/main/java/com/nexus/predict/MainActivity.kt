package com.nexus.predict

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext

// ── data (mirrors the web dashboard sample fixtures) ──
enum class Sport { Football, Basketball }
data class Match(
    val id: Int, val sport: Sport, val league: String, val time: String, val live: Boolean,
    val home: String, val away: String, val homeCode: String, val awayCode: String,
    val homeScore: Int? = null, val awayScore: Int? = null,
    val market: String, val pick: String, val confidence: Int, val odds: String, val reason: String,
)

val MATCHES = listOf(
    Match(1, Sport.Football, "ENGLISH PREMIER LEAGUE", "Today · 17:30", false, "Arsenal", "Brighton", "ARS", "BHA", market = "Match result", pick = "Arsenal or Draw", confidence = 76, odds = "1.42", reason = "Illustrative insight: stronger recent home performance and chance creation."),
    Match(2, Sport.Football, "SPANISH LA LIGA", "Today · 20:00", false, "Real Madrid", "Sevilla", "RMA", "SEV", market = "Total goals", pick = "Over 1.5 goals", confidence = 81, odds = "1.31", reason = "Illustrative insight: both teams have shown attacking output in this sample."),
    Match(3, Sport.Basketball, "NBA · REGULAR SEASON", "Today · 22:30", false, "Boston Celtics", "Miami Heat", "BOS", "MIA", market = "Point spread", pick = "Boston -4.5", confidence = 72, odds = "1.90", reason = "Illustrative insight: matchup profile and home-court advantage."),
    Match(4, Sport.Football, "ITALIAN SERIE A", "LIVE · 62'", true, "Inter", "Lazio", "INT", "LAZ", 1, 0, market = "Total goals", pick = "Under 3.5 goals", confidence = 69, odds = "1.55", reason = "Demo live-state card only. Connect a verified live feed for real match state."),
    Match(5, Sport.Basketball, "NCAA · MEN", "Today · 23:00", false, "Duke", "North Carolina", "DUK", "UNC", market = "Game total", pick = "Over 145.5 points", confidence = 67, odds = "1.87", reason = "Illustrative insight based on a demo matchup profile, not current team data."),
    Match(6, Sport.Football, "GERMAN BUNDESLIGA", "Tomorrow · 14:30", false, "Bayern Munich", "Mainz", "BAY", "MAI", market = "Asian handicap", pick = "Bayern -1.0", confidence = 79, odds = "1.72", reason = "Illustrative insight: projected territory and attacking depth."),
)

val TABS = listOf("Overview", "Predictions", "Live Scores", "Analytics", "Saved Picks")

// ── theme colors (NEXUS dark / light) ──
data class Palette(val bg: Color, val card: Color, val ink: Color, val muted: Color, val accent: Color, val cyan: Color)
val DarkP = Palette(Color(0xFF090611), Color(0xFF151020), Color(0xFFF7F1FF), Color(0xFFB8A9CA), Color(0xFFF4B73F), Color(0xFF22D3EE))
val LightP = Palette(Color(0xFFEEF0FB), Color(0xFFFFFFFF), Color(0xFF1A1030), Color(0xFF6B6480), Color(0xFF9333EA), Color(0xFF0891B2))

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NexusApp() }
    }
}

@Composable
fun NexusApp() {
    var light by remember { mutableStateOf(false) }
    val p = if (light) LightP else DarkP
    Surface(color = p.bg) {
        Column(Modifier.fillMaxSize()) {
            TopBar(p, light) { light = !light }
            MainBody(p)
        }
    }
}

@Composable
fun TopBar(p: Palette, light: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(p.card).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(38.dp).background(Color(0xFFA855F7), RoundedCornerShape(50)),
            contentAlignment = Alignment.Center,
        ) { Text("N", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
        Spacer(Modifier.width(10.dp))
        Column {
            Text("NEXUS PREDICT AI", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = p.ink)
            Text("YOUR EDGE STARTS HERE", fontSize = 10.sp, color = p.muted)
        }
        Spacer(Modifier.weight(1f))
        Text("DEMO", color = p.cyan, fontSize = 10.sp, modifier = Modifier.border(1.dp, p.cyan, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp))
        Spacer(Modifier.width(8.dp))
        Text(if (light) "🌙" else "☀️", fontSize = 18.sp, modifier = Modifier.clickable { onToggle() }.padding(6.dp))
    }
}

@Composable
fun MainBody(p: Palette) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("nexus_predict", 0) }
    var saved by remember { mutableStateOf(prefs.getStringSet("saved", setOf("2"))!!.mapNotNull { it.toIntOrNull() }.toSet()) }
    val save = { id: Int ->
        saved = if (id in saved) saved - id else saved + id
        prefs.edit().putStringSet("saved", saved.map { it.toString() }.toSet()).apply()
    }
    var tab by remember { mutableStateOf("Overview") }
    var sport by remember { mutableStateOf("All") }
    var liveOnly by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Match?>(null) }

    val visible = MATCHES.filter { m ->
        (sport == "All" || m.sport.name == sport) && (!liveOnly || m.live) &&
            (tab != "Saved Picks" || m.id in saved) &&
            "${m.home} ${m.away} ${m.league}".contains(query, ignoreCase = true)
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
        // welcome
        Text("See the game", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = p.ink)
        Text("before it happens.", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = p.accent)
        Text("Sports intelligence, matchup insights and a clearer view of every prediction.", fontSize = 12.sp, color = p.muted, modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))

        // stats grid
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCard(p, "Tracked", saved.size.toString(), Modifier.weight(1f))
            StatCard(p, "Fixtures", "06", Modifier.weight(1f))
            StatCard(p, "Live", MATCHES.count { it.live }.toString(), Modifier.weight(1f))
        }

        // tab row
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TABS.forEach { t ->
                val active = t == tab
                Text(t, fontSize = 11.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    color = if (active) p.bg else p.muted,
                    modifier = Modifier.background(if (active) p.accent else p.card, RoundedCornerShape(50))
                        .clickable { tab = t }.padding(horizontal = 10.dp, vertical = 7.dp))
            }
        }

        // filters
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("All", "Football", "Basketball").forEach { s ->
                val active = s == sport
                Text(s, fontSize = 11.sp,
                    color = if (active) p.bg else p.ink,
                    modifier = Modifier.background(if (active) p.ink else p.card, RoundedCornerShape(50))
                        .clickable { sport = s }.padding(horizontal = 10.dp, vertical = 6.dp))
            }
            Spacer(Modifier.weight(1f))
            Text(if (liveOnly) "● LIVE ONLY" else "○ LIVE ONLY", fontSize = 10.sp, color = if (liveOnly) p.accent else p.muted,
                modifier = Modifier.clickable { liveOnly = !liveOnly }.padding(6.dp))
        }

        OutlinedTextField(
            value = query, onValueChange = { query = it },
            placeholder = { Text("Search teams or leagues", fontSize = 12.sp, color = p.muted) },
            singleLine = true, textStyle = LocalTextStyle.current.copy(fontSize = 13.sp, color = p.ink),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )

        // match cards
        Text(if (tab == "Saved Picks") "YOUR SAVED PICKS" else "TODAY'S MATCH INSIGHTS", fontSize = 11.sp, color = p.muted, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
        if (visible.isEmpty()) {
            Text("No matches found — try another sport or search term.", color = p.muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 24.dp))
        } else {
            visible.forEach { m -> MatchCard(p, m, m.id in saved, { save(m.id) }, { selected = m }) }
        }

        Text("© 2026 NEXUS PREDICT AI · Demo environment — predictions are estimates, not guarantees.", fontSize = 10.sp, color = p.muted, modifier = Modifier.padding(top = 18.dp, bottom = 10.dp))
    }

    selected?.let { m -> DetailDialog(p, m, m.id in saved, { save(m.id) }, { selected = null }) }
}

@Composable
fun StatCard(p: Palette, label: String, value: String, mod: Modifier = Modifier) {
    Column(mod.background(p.card, RoundedCornerShape(12.dp)).padding(12.dp)) {
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = p.accent)
        Text(label, fontSize = 10.sp, color = p.muted)
    }
}

@Composable
fun MatchCard(p: Palette, m: Match, saved: Boolean, onSave: () -> Unit, onOpen: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(p.card, RoundedCornerShape(14.dp))
            .clickable { onOpen() }.padding(14.dp).padding(bottom = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (m.live) "🔴 LIVE" else m.time, fontSize = 10.sp, color = if (m.live) Color(0xFFFF718D) else p.muted)
            Spacer(Modifier.weight(1f))
            Text(m.league, fontSize = 10.sp, color = p.muted)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TeamBadge(p, m.homeCode)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(m.home + (m.homeScore?.let { "  $it" } ?: ""), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = p.ink)
                Text(m.away + (m.awayScore?.let { "  $it" } ?: ""), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = p.ink)
            }
            Text(if (saved) "❤️" else "🤍", fontSize = 16.sp, modifier = Modifier.clickable { onSave() }.padding(6.dp))
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${m.market} · ${m.pick}", fontSize = 12.sp, color = p.accent, fontWeight = FontWeight.SemiBold)
                Text("Confidence ${m.confidence}% · odds ${m.odds}", fontSize = 10.sp, color = p.muted)
            }
            Box(Modifier.size(34.dp).background(p.card, RoundedCornerShape(50)).border(2.dp, p.accent, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                Text("${m.confidence}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.accent)
            }
        }
    }
    Spacer(Modifier.height(10.dp))
}

@Composable
fun TeamBadge(p: Palette, code: String) {
    Box(Modifier.size(34.dp).background(Color(0xFF30104D), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
        Text(code.take(3), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE9D5FF))
    }
}

@Composable
fun DetailDialog(p: Palette, m: Match, saved: Boolean, onSave: () -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = p.card,
        titleContentColor = p.ink,
        textContentColor = p.muted,
        title = { Text("MATCH BREAKDOWN", fontSize = 12.sp, color = p.muted) },
        text = {
            Column {
                Text(m.league, fontSize = 11.sp, color = p.muted)
                Text("${m.home} vs ${m.away}", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = p.ink, modifier = Modifier.padding(vertical = 6.dp))
                Text("TOP INSIGHT", fontSize = 10.sp, color = p.muted)
                Text(m.pick, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = p.accent)
                LinearProgressIndicator(
                    progress = { m.confidence / 100f },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    color = p.accent, trackColor = p.bg,
                )
                Text("Illustrative confidence: ${m.confidence}% · odds ${m.odds}", fontSize = 11.sp, color = p.muted)
                Text(m.reason, fontSize = 11.sp, color = p.muted, modifier = Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = {
            Text(if (saved) "❤️ SAVED — tap to remove" else "🤍 Track this prediction", color = p.accent, fontSize = 12.sp,
                modifier = Modifier.clickable { onSave() }.padding(6.dp))
        },
        dismissButton = { Text("CLOSE", color = p.muted, fontSize = 12.sp, modifier = Modifier.clickable { onClose() }.padding(6.dp)) },
    )
}
