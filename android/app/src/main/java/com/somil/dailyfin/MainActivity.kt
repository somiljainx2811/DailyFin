package com.somil.dailyfin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object Core {
    init { System.loadLibrary("finjni") }
    external fun split(amount: Long, weights: LongArray): LongArray
    external fun settle(balances: LongArray): LongArray
    external fun rank(sizes: LongArray, paise: LongArray): LongArray
}

fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
fun paise(s: String): Long? = if (s.isBlank()) 0L else
    runCatching { s.trim().toBigDecimal().movePointRight(2).longValueExact() }.getOrNull()?.takeIf { it in 0..1_000_000_000 }
fun rs(p: Long) = "₹" + java.math.BigDecimal.valueOf(p, 2).toPlainString()

private val Teal = Color(0xFF0F766E)
private val Good = Color(0xFF16A34A)
private val Light = lightColorScheme(primary = Teal, secondaryContainer = Color(0xFFCCFBF1), background = Color(0xFFF4F7F6))
private val Dark = darkColorScheme(primary = Color(0xFF5EEAD4), secondaryContainer = Color(0xFF134E4A))

class MainActivity : ComponentActivity() {
    private lateinit var db: JSONObject
    private var tick by mutableIntStateOf(0)

    private fun save() {
        val tmp = File(filesDir, "data.tmp")
        tmp.writeText(db.toString())
        tmp.renameTo(File(filesDir, "data.json"))
        tick++
    }

    private fun spent(t: JSONObject): Long = t.getJSONArray("exp").objects().filter { !it.optBoolean("repay") }.sumOf { e ->
        val p = e.getJSONObject("paid")
        p.keys().asSequence().sumOf { p.getLong(it) }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        enableEdgeToEdge()
        val f = File(filesDir, "data.json")
        db = if (f.exists()) JSONObject(f.readText()) else JSONObject("""{"trips":[],"shop":[]}""")
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) Dark else Light) {
                var trip by rememberSaveable { mutableIntStateOf(-1) }
                var page by rememberSaveable { mutableIntStateOf(0) }
                val tab = rememberSaveable { mutableIntStateOf(0) }
                BackHandler(trip >= 0 || page == 1) { if (trip >= 0) trip = -1 else page = 0 }
                Scaffold(bottomBar = {
                    if (trip < 0) NavigationBar {
                        NavigationBarItem(page == 0, { page = 0 }, { Text("🧳") }, label = { Text("Trips") })
                        NavigationBarItem(page == 1, { page = 1 }, { Text("🛒") }, label = { Text("Shopping") })
                    }
                }) { pad ->
                    key(trip, page) {
                        val scroll = rememberScrollState()
                        Column(Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad).imePadding().verticalScroll(scroll).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            key(tick) {
                                if (trip >= 0) Trip(db.getJSONArray("trips").getJSONObject(trip), tab) {
                                    val i = trip
                                    trip = -1
                                    db.getJSONArray("trips").remove(i)
                                    save()
                                }
                                else if (page == 1) Shop()
                                else Home { tab.intValue = 0; trip = it }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable fun Header(title: String, big: String, note: String) =
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Teal, Color(0xFF1E40AF)))).padding(24.dp)) {
            Text(title, color = Color.White.copy(alpha = .85f))
            Text(big, color = Color.White, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Text(note, color = Color.White.copy(alpha = .85f))
        }
    @Composable fun Panel(title: String, content: @Composable ColumnScope.() -> Unit) =
        ElevatedCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                content()
            }
        }
    @Composable fun Avatar(name: String) {
        val colors = listOf(0xFF0F766E, 0xFF7C3AED, 0xFFDB2777, 0xFFEA580C, 0xFF2563EB)
        Box(Modifier.size(36.dp).clip(CircleShape).background(Color(colors[Math.floorMod(name.hashCode(), colors.size)])),
            contentAlignment = Alignment.Center) { Text(name.take(1).uppercase(), color = Color.White) }
    }
    @Composable fun Line(name: String, content: @Composable RowScope.() -> Unit) =
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Avatar(name)
            content()
        }
    @Composable fun Field(label: String, value: String, m: Modifier = Modifier.fillMaxWidth(), number: Boolean = false, set: (String) -> Unit) =
        OutlinedTextField(value, set, m, label = { Text(label) }, singleLine = true, shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text))
    @Composable fun Main(label: String, action: () -> Unit) =
        Button(action, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) { Text(label) }
    @Composable fun Delete(label: String = "✕", action: () -> Unit) {
        var sure by remember { mutableStateOf(false) }
        TextButton({ if (sure) action() else sure = true }) { Text(if (sure) "Confirm?" else label) }
    }

    @Composable fun Home(open: (Int) -> Unit) {
        val trips = db.getJSONArray("trips").objects()
        Header("DailyFin", rs(trips.sumOf { spent(it) }), "spent across ${trips.size} trip(s)")
        trips.forEachIndexed { i, t ->
            ElevatedCard({ open(i) }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Avatar(t.getString("name"))
                    Column(Modifier.weight(1f)) {
                        Text(t.getString("name"), fontWeight = FontWeight.Bold)
                        Text("${t.getJSONArray("people").length()} people")
                    }
                    Text(rs(spent(t)), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }
        }
        var name by remember { mutableStateOf("") }
        Panel("Plan a new trip") {
            Field("Trip name", name) { name = it }
            Main("Create trip") {
                if (name.isNotBlank()) {
                    db.getJSONArray("trips").put(JSONObject().put("name", name.trim()).put("budget", 0L)
                        .put("people", JSONArray()).put("exp", JSONArray()))
                    save()
                }
            }
        }
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable fun Trip(t: JSONObject, tab: MutableIntState, deleteTrip: () -> Unit) {
        val people = t.getJSONArray("people")
        val names = (0 until people.length()).map { people.getString(it) }
        val exp = t.getJSONArray("exp")
        val balance = LongArray(names.size)
        exp.objects().forEach { e ->
            names.indices.forEach { i -> balance[i] += e.getJSONObject("paid").optLong("$i") - e.getJSONObject("share").optLong("$i") }
        }
        fun add(desc: String, paid: Map<Int, Long>, share: Map<Int, Long>, repay: Boolean = false) {
            fun json(m: Map<Int, Long>) = JSONObject().also { o -> m.forEach { (k, v) -> o.put("$k", v) } }
            exp.put(JSONObject().put("d", desc).put("paid", json(paid)).put("share", json(share)).put("repay", repay))
            save()
        }
        val total = spent(t)
        val budget = t.getLong("budget")
        Header(t.getString("name"), rs(total), when {
            budget <= 0 -> "${names.size} people"
            total <= budget -> "${rs(budget - total)} left of ${rs(budget)}"
            else -> "Over budget by ${rs(total - budget)}"
        })
        if (budget > 0) LinearProgressIndicator(progress = { (total.toFloat() / budget).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(8.dp))
        TabRow(tab.intValue, containerColor = Color.Transparent) {
            listOf("Add", "Balances", "History", "People").forEachIndexed { i, s ->
                Tab(tab.intValue == i, { tab.intValue = i }, text = { Text(s, maxLines = 1) })
            }
        }
        when (tab.intValue) {
            0 -> if (names.isEmpty()) Panel("Add people first") { Main("Add people") { tab.intValue = 3 } } else {
                var kind by remember { mutableStateOf("🍔") }
                var desc by remember { mutableStateOf("") }
                var error by remember { mutableStateOf("") }
                var custom by remember { mutableStateOf(false) }
                val paid = remember { mutableStateListOf(*Array(names.size) { "" }) }
                val owes = remember { mutableStateListOf(*Array(names.size) { "" }) }
                val inside = remember { mutableStateListOf(*Array(names.size) { true }) }
                val sum = paid.sumOf { paise(it) ?: 0L }
                val count = inside.count { it }
                Panel("What was it?") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("🍔", "🚕", "🏨", "🛍️", "🎟️", "✨").forEach { k -> FilterChip(kind == k, { kind = k }, { Text(k) }) }
                    }
                    Field("Description", desc) { desc = it }
                }
                Panel("Who paid?") {
                    names.forEachIndexed { i, n ->
                        Line(n) {
                            Text(n, Modifier.weight(1f))
                            Field("₹", paid[i], Modifier.width(140.dp), true) { paid[i] = it }
                        }
                    }
                }
                Panel("Who shares it?") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        names.forEachIndexed { i, n -> FilterChip(inside[i], { inside[i] = !inside[i] }, { Text(if (inside[i]) "✓ $n" else n) }) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Unequal amounts", Modifier.weight(1f))
                        Switch(custom, { custom = it })
                    }
                    if (custom) names.forEachIndexed { i, n -> if (inside[i]) Field("$n owes ₹", owes[i], number = true) { owes[i] = it } }
                    else if (sum > 0 && count > 0) Text("${rs(sum)} ÷ $count = about ${rs(sum / count)} each", color = MaterialTheme.colorScheme.primary)
                }
                if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
                Main("Save expense") {
                    val p = paid.map { paise(it) }
                    val x = names.indices.map { if (inside[it]) paise(owes[it]) else 0L }
                    if (p.any { it == null } || (custom && x.any { it == null })) error = "Check the amounts"
                    else {
                        val share = if (custom) x.map { it!! }.toLongArray()
                            else Core.split(sum, LongArray(names.size) { if (inside[it]) 1L else 0L })
                        if (sum <= 0 || share.isEmpty() || share.sum() != sum) error = "Paid and shared totals must match"
                        else add("$kind ${desc.ifBlank { "Expense" }}", names.indices.associateWith { p[it]!! }, names.indices.associateWith { share[it] })
                    }
                }
            }
            1 -> {
                Panel("Balances") {
                    names.forEachIndexed { i, n ->
                        Line(n) {
                            Text(n, Modifier.weight(1f))
                            val b = balance[i]
                            Text(if (b > 0) "gets ${rs(b)}" else if (b < 0) "owes ${rs(-b)}" else "settled",
                                color = if (b < 0) MaterialTheme.colorScheme.error else Good, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Panel("Settle up") {
                    val s = Core.settle(balance)
                    if (s.isEmpty()) Text("🎉 All settled")
                    for (k in s.indices step 3) {
                        val from = s[k].toInt(); val to = s[k + 1].toInt(); val amt = s[k + 2]
                        Line(names[from]) {
                            Text("${names[from]} → ${names[to]}\n${rs(amt)}", Modifier.weight(1f))
                            FilledTonalButton({ add("🤝 ${names[from]} repaid ${names[to]}", mapOf(from to amt), mapOf(to to amt), true) }) { Text("Paid") }
                        }
                    }
                }
            }
            2 -> {
                if (exp.length() == 0) Panel("No expenses yet") { Text("Saved expenses appear here.") }
                (exp.length() - 1 downTo 0).forEach { i ->
                    val e = exp.getJSONObject(i)
                    fun who(key: String) = names.indices.filter { e.getJSONObject(key).optLong("$it") > 0 }.joinToString { names[it] }
                    Panel(e.getString("d")) {
                        Text("Paid by ${who("paid")}\nFor ${who("share")}")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(rs(names.indices.sumOf { e.getJSONObject("paid").optLong("$it") }), Modifier.weight(1f),
                                style = MaterialTheme.typography.titleLarge)
                            Delete("Delete") { exp.remove(i); save() }
                        }
                    }
                }
            }
            else -> {
                var person by remember { mutableStateOf("") }
                var limit by remember { mutableStateOf("") }
                Panel("People") {
                    names.forEach { n -> Line(n) { Text(n) } }
                    Field("Name", person) { person = it }
                    Main("Add person") { if (person.isNotBlank()) { people.put(person.trim()); save() } }
                }
                Panel("Trip budget") {
                    Field("Budget ₹", limit, number = true) { limit = it }
                    Main("Set budget") { if (limit.isNotBlank()) paise(limit)?.let { t.put("budget", it); save() } }
                }
                Delete("Delete this trip", deleteTrip)
            }
        }
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable fun Shop() {
        val groups = db.getJSONArray("shop")
        Header("Shopping mode", "Best value", "ranked by unit price as you shop")
        groups.objects().forEachIndexed { gi, g ->
            val u = g.getString("unit")
            val opts = g.getJSONArray("opts")
            val list = opts.objects()
            fun per(o: JSONObject) = o.getLong("paise").toDouble() / o.getLong("size")
            Panel("${g.getString("g")} ($u)") {
                val order = Core.rank(list.map { it.getLong("size") }.toLongArray(), list.map { it.getLong("paise") }.toLongArray())
                order.forEachIndexed { rank, i ->
                    val o = list[i.toInt()]
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(listOf("🥇", "🥈", "🥉").getOrElse(rank) { "${rank + 1}." }, Modifier.width(36.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${o.getString("n")} · ${o.getLong("size")}$u · ${rs(o.getLong("paise"))}", fontWeight = FontWeight.Bold)
                            Text("₹${"%.2f".format(per(o))} per 100$u")
                        }
                        Delete { opts.remove(i.toInt()); save() }
                    }
                }
                if (order.size > 1) {
                    val save = 100 * (1 - per(list[order.first().toInt()]) / per(list[order.last().toInt()]))
                    Text("Top pick is ${"%.1f".format(save)}% cheaper than the last", color = Good)
                }
                var n by remember { mutableStateOf("") }
                var size by remember { mutableStateOf("") }
                var price by remember { mutableStateOf("") }
                Field("Brand", n) { n = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field("Total $u", size, Modifier.weight(1f), true) { size = it }
                    Field("Total ₹", price, Modifier.weight(1f), true) { price = it }
                }
                Main("Add and rank") {
                    val s = size.toLongOrNull(); val p = paise(price)
                    if (s != null && s in 1..1_000_000_000 && p != null && p > 0) {
                        opts.put(JSONObject().put("n", n.trim()).put("size", s).put("paise", p)); save()
                    }
                }
                Delete("Delete ${g.getString("g")}") { groups.remove(gi); save() }
            }
        }
        var name by remember { mutableStateOf("") }
        var unit by remember { mutableStateOf("g") }
        Panel("New product type") {
            Field("e.g. Chips", name) { name = it }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("g", "ml", "pc").forEach { u -> FilterChip(unit == u, { unit = u }, { Text(u) }) }
            }
            Main("Add type") {
                if (name.isNotBlank()) { groups.put(JSONObject().put("g", name.trim()).put("unit", unit).put("opts", JSONArray())); save() }
            }
        }
    }
}