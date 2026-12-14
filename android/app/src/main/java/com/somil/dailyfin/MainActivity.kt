package com.somil.dailyfin

import android.os.Bundle
import android.widget.Toast
import androidx.activity.*
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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

fun now() = System.currentTimeMillis()
fun day(t: Long) = if (t == 0L) "Earlier" else java.text.SimpleDateFormat("d MMM", java.util.Locale.ENGLISH).format(java.util.Date(t))
fun per100(o: JSONObject) = o.getLong("paise").toDouble() / o.getLong("size")
fun ranked(g: JSONObject): List<Pair<Int, JSONObject>> {
    val l = g.getJSONArray("opts").objects()
    return Core.rank(l.map { it.getLong("size") }.toLongArray(), l.map { it.getLong("paise") }.toLongArray())
        .map { it.toInt() to l[it.toInt()] }
}
fun total(o: JSONObject) = o.keys().asSequence().sumOf { o.getLong(it) }
fun spent(t: JSONObject) = t.getJSONArray("exp").objects().filter { !it.optBoolean("repay") }.sumOf { total(it.getJSONObject("paid")) }
fun names(t: JSONObject) = t.getJSONArray("people").let { a -> (0 until a.length()).map { a.getString(it) } }
fun balances(t: JSONObject) = LongArray(names(t).size) { i ->
    t.getJSONArray("exp").objects().sumOf { it.getJSONObject("paid").optLong("$i") - it.getJSONObject("share").optLong("$i") }
}
fun signed(p: Long) = if (p < 0) "-" + rs(-p) else "+" + rs(p)

class MainActivity : ComponentActivity() {
    private lateinit var db: JSONObject
    private var tick by mutableIntStateOf(0)
    private var screen by mutableStateOf("home")
    private var trip by mutableIntStateOf(-1)
    private var category by mutableIntStateOf(0)

    private fun save() {
        val tmp = File(filesDir, "data.tmp")
        tmp.writeText(db.toString())
        tmp.renameTo(File(filesDir, "data.json"))
        tick++
    }
    private fun trips() = db.getJSONArray("trips").objects()
    private fun groups() = db.getJSONArray("shop").objects()
    private fun savings() = groups().sumOf { g ->
        val r = ranked(g)
        if (r.size < 2) 0L else ((per100(r.last().second) - per100(r.first().second)) * r.first().second.getLong("size")).toLong()
    }
    private fun open(i: Int) { trip = i; screen = "trips" }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        val f = File(filesDir, "data.json")
        db = if (f.exists()) JSONObject(f.readText()) else JSONObject("""{"trips":[],"shop":[]}""")
        setContent {
            MaterialTheme(Palette) {
                BackHandler(screen != "home") {
                    if (screen == "expense") screen = "trips" else if (screen == "trips" && trip >= 0) trip = -1 else screen = "home"
                }
                Scaffold(bottomBar = {
                    NavigationBar(containerColor = Surface1) {
                        listOf(Triple("home", "Home", Icons.Default.Home), Triple("trips", "Trips", Icons.Default.Place),
                            Triple("shop", "Shop", Icons.Default.ShoppingCart), Triple("history", "History", Icons.Default.DateRange)
                        ).forEach { (id, label, icon) ->
                            NavigationBarItem(screen == id || (id == "trips" && screen == "expense"),
                                { if (id == "trips") trip = -1; screen = id }, { Icon(icon, label) }, label = { Text(label) })
                        }
                    }
                }) { pad ->
                    key(screen, trip) {
                        val scroll = rememberScrollState()
                        Column(Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad).imePadding().verticalScroll(scroll).padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            key(tick) {
                                when {
                                    screen == "home" -> Home()
                                    screen == "shop" -> Shop()
                                    screen == "history" -> History()
                                    screen == "expense" -> AddExpense(trips()[trip])
                                    trip >= 0 -> TripScreen(trips()[trip])
                                    else -> TripList()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable fun Head(title: String, sub: String, back: (() -> Unit)? = null) =
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (back != null) IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Column { Txt(title, 20, bold = true); Txt(sub, 12, Muted) }
        }

    @Composable fun TripCard(i: Int, t: JSONObject) = Panel {
        Column(Modifier.clickable { open(i) }) {
            ItemRow(Icons.Default.Place, t.getString("name"), "${names(t).size} people", rs(spent(t)))
            balances(t).firstOrNull()?.let { Txt("Your balance ${signed(it)}", 12, Accent, true, Modifier.padding(top = 10.dp)) }
        }
    }

    @Composable fun Home() {
        val mine = trips().mapNotNull { balances(it).firstOrNull() }
        Head("Welcome back", "Make money go further.")
        Panel(Hero) {
            Txt("YOUR TOTAL BALANCE", 10, Lime, true)
            Txt(signed(mine.sum()), 32, bold = true)
            Txt("↑ ${rs(mine.filter { it > 0 }.sum())} owed to you    ↓ ${rs(-mine.filter { it < 0 }.sum())} you owe", 12, Lime)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf<Triple<String, androidx.compose.ui.graphics.vector.ImageVector, () -> Unit>>(Triple("New trip", Icons.Default.Add, { trip = -1; screen = "trips" }),
                Triple("Add expense", Icons.Default.Edit, { if (trips().isEmpty()) { trip = -1; screen = "trips" } else { trip = trips().lastIndex; screen = "expense" } }),
                Triple("Compare", Icons.Default.ShoppingCart, { screen = "shop" })
            ).forEach { (label, icon, go) ->
                Box(Modifier.weight(1f)) { Panel { Column(Modifier.fillMaxWidth().clickable { go() }) { IconBox(icon); Txt(label, 12, bold = true, m = Modifier.padding(top = 8.dp)) } } }
            }
        }
        Txt("Your trips", 16, bold = true)
        trips().withIndex().toList().takeLast(3).reversed().forEach { TripCard(it.index, it.value) }
        Panel(Soft) { Txt("✨ A little saving adds up", bold = true); Txt("Compare unit prices in shopping mode before you buy.", 12) }
        val goal = db.optLong("goal")
        if (goal > 0) Panel { Bar("Savings goal", savings(), goal) }
    }

    @Composable fun TripList() {
        Head("Trips", "${trips().size} saved")
        trips().forEachIndexed { i, t -> TripCard(i, t) }
        var name by remember { mutableStateOf("") }
        Panel {
            Field("New trip name", name) { name = it }
            Main("Create trip") {
                if (name.isNotBlank()) {
                    db.getJSONArray("trips").put(JSONObject().put("name", name.trim()).put("budget", 0L).put("t", now())
                        .put("people", JSONArray()).put("exp", JSONArray()))
                    trip = trips().lastIndex
                    save()
                }
            }
        }
    }

    @Composable fun TripScreen(t: JSONObject) {
        val names = names(t)
        val bal = balances(t)
        val exp = t.getJSONArray("exp")
        var panel by remember { mutableStateOf(if (names.isEmpty()) "members" else "") }
        Head(t.getString("name"), "${names.size} people") { trip = -1 }
        Panel(Hero) {
            Txt("TRIP TOTAL", 10, Lime, true)
            Txt(rs(spent(t)), 28, bold = true)
            bal.firstOrNull()?.let { Txt("Your balance ${signed(it)}", 13, Lime, true) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("+ Add expense", true) { if (names.isEmpty()) panel = "members" else screen = "expense" }
            Chip("Members", panel == "members") { panel = if (panel == "members") "" else "members" }
            Chip("Settle up", panel == "settle") { panel = if (panel == "settle") "" else "settle" }
        }
        if (panel == "members") Panel {
            names.forEachIndexed { i, n -> ItemRow(Icons.Default.Person, n, if (i == 0) "You" else "Member", signed(bal[i])) }
            var person by remember { mutableStateOf("") }
            Field(if (names.isEmpty()) "Your name first" else "Person name", person) { person = it }
            Main("Add person") { if (person.isNotBlank()) { t.getJSONArray("people").put(person.trim()); save() } }
        }
        if (panel == "settle") Panel {
            val s = Core.settle(bal)
            if (s.isEmpty()) Txt("All settled 🎉")
            for (k in s.indices step 3) {
                val from = s[k].toInt(); val to = s[k + 1].toInt(); val amt = s[k + 2]
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Txt("${names[from]} pays ${names[to]} ${rs(amt)}", m = Modifier.weight(1f))
                    Chip("Paid", false) {
                        exp.put(JSONObject().put("d", "${names[from]} repaid ${names[to]}").put("t", now()).put("repay", true)
                            .put("paid", JSONObject().put("$from", amt)).put("share", JSONObject().put("$to", amt)))
                        save()
                    }
                }
            }
        }
        Txt("Recent expenses", 16, bold = true)
        (exp.length() - 1 downTo 0).forEach { i ->
            val e = exp.getJSONObject(i)
            val paid = e.getJSONObject("paid")
            val share = e.getJSONObject("share")
            Panel {
                ItemRow(Icons.AutoMirrored.Filled.List, e.getString("d"),
                    "${names.indices.count { share.optLong("$it") > 0 }} of ${names.size} people", rs(total(paid)))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Txt(names.indices.filter { paid.optLong("$it") > 0 }.joinToString(" + ") { "${names[it]} ${rs(paid.getLong("$it"))}" },
                        11, Muted, m = Modifier.weight(1f))
                    Delete { exp.remove(i); save() }
                }
            }
        }
        Panel {
            var limit by remember { mutableStateOf("") }
            if (t.getLong("budget") > 0) Bar("Trip budget", spent(t), t.getLong("budget"))
            Field("Set budget ₹", limit, number = true) { limit = it }
            Chip("Save budget", false) { if (limit.isNotBlank()) paise(limit)?.let { t.put("budget", it); save() } }
        }
        Delete("Delete this trip") { val i = trip; trip = -1; db.getJSONArray("trips").remove(i); save() }
    }

    @Composable fun AddExpense(t: JSONObject) {
        val names = names(t)
        var desc by remember { mutableStateOf("") }
        var mode by remember { mutableStateOf("Equal") }
        var error by remember { mutableStateOf("") }
        val paid = remember { mutableStateListOf(*Array(names.size) { "" }) }
        val value = remember { mutableStateListOf(*Array(names.size) { "" }) }
        val inside = remember { mutableStateListOf(*Array(names.size) { true }) }
        val sum = paid.sumOf { paise(it) ?: 0L }
        // Percent and shares are read with two decimals, the same way as money.
        val entered = names.indices.map { if (inside[it]) paise(value[it]) else 0L }
        val weights = LongArray(names.size) { if (!inside[it]) 0L else if (mode == "Equal") 1L else entered[it] ?: 0L }
        val share = if (mode == "Exact") weights
            else if (mode == "Percent" && weights.sum() != 10000L) LongArray(0)
            else Core.split(sum, weights)

        Head("Add expense", t.getString("name")) { screen = "trips" }
        Panel {
            Field("What was it for?", desc) { desc = it }
            Row { Txt("Amount", color = Muted, m = Modifier.weight(1f)); Txt(rs(sum), 22, bold = true) }
        }
        Panel {
            Txt("Paid by", 14, bold = true)
            names.forEachIndexed { i, n ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Txt(n, m = Modifier.weight(1f))
                    Field("₹", paid[i], Modifier.width(130.dp), true) { paid[i] = it }
                }
            }
        }
        Panel {
            Txt("Split between · ${inside.count { it }} of ${names.size}", 14, bold = true)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Equal", "Exact", "Percent", "Shares").forEach { m -> Chip(m, mode == m) { mode = m } }
            }
            names.forEachIndexed { i, n ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(inside[i], { inside[i] = it })
                    Txt(n, m = Modifier.weight(1f))
                    if (mode != "Equal" && inside[i]) Field(if (mode == "Exact") "₹" else if (mode == "Percent") "%" else "shares",
                        value[i], Modifier.width(100.dp).padding(end = 8.dp), true) { value[i] = it }
                    Txt(if (!inside[i]) "Not included" else rs(share.getOrElse(i) { 0L }), 12, if (inside[i]) Accent else Muted)
                }
            }
        }
        if (error.isNotEmpty()) Txt(error, color = MaterialTheme.colorScheme.error)
        Main("Save expense") {
            val p = paid.map { paise(it) }
            if (p.any { it == null } || entered.any { it == null }) error = "Check the amounts"
            else if (sum <= 0 || share.isEmpty() || share.sum() != sum) error = "Split must add up to ${rs(sum)} (percent to 100)"
            else {
                fun json(v: (Int) -> Long) = JSONObject().also { o -> names.indices.forEach { o.put("$it", v(it)) } }
                t.getJSONArray("exp").put(JSONObject().put("d", desc.ifBlank { "Expense" }).put("t", now())
                    .put("paid", json { p[it]!! }).put("share", json { share[it] }))
                Toast.makeText(this, "Expense saved", Toast.LENGTH_SHORT).show()
                screen = "trips"
                save()
            }
        }
    }

    @Composable fun Shop() {
        val groups = groups()
        val at = category.coerceIn(0, maxOf(0, groups.lastIndex))
        var newType by remember { mutableStateOf(groups.isEmpty()) }
        Head("Shopping mode", "Compare while you shop")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            groups.forEachIndexed { i, g -> Chip(g.getString("g"), i == at) { category = i; newType = false } }
            Chip("+ New category", newType) { newType = !newType }
        }
        if (newType) Panel {
            var name by remember { mutableStateOf("") }
            var unit by remember { mutableStateOf("g") }
            Field("e.g. Chips", name) { name = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("g", "ml", "pc").forEach { u -> Chip(u, unit == u) { unit = u } } }
            Main("Create category") {
                if (name.isNotBlank()) {
                    db.getJSONArray("shop").put(JSONObject().put("g", name.trim()).put("unit", unit).put("opts", JSONArray()))
                    category = groups.size
                    save()
                }
            }
        }
        val g = groups.getOrNull(at) ?: return
        val u = g.getString("unit")
        val opts = g.getJSONArray("opts")
        val list = ranked(g)
        Txt(g.getString("g"), 18, bold = true)
        Txt("${list.size} products · lowest unit price first", 11, Muted)
        list.forEachIndexed { rank, (i, o) ->
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Chip("0${rank + 1}", rank == 0) {}
                    Column(Modifier.weight(1f)) { Txt(o.getString("n"), 14, bold = true); Txt("${o.getLong("size")} $u · ${rs(o.getLong("paise"))}", 12, Muted) }
                    Delete { opts.remove(i); save() }
                }
                Txt((if (rank == 0) "BEST VALUE  " else "") + "₹${"%.2f".format(per100(o))} / 100 $u", 16, if (rank == 0) Accent else Muted, true)
            }
        }
        var adding by remember { mutableStateOf(false) }
        if (adding) Panel {
            var n by remember { mutableStateOf("") }
            var size by remember { mutableStateOf("") }
            var price by remember { mutableStateOf("") }
            Field("Product name", n) { n = it }
            Field("Total $u", size, number = true) { size = it }
            Field("Total price ₹", price, number = true) { price = it }
            Main("Add and rank") {
                val s = size.toLongOrNull(); val p = paise(price)
                if (s != null && s in 1..1_000_000_000 && p != null && p > 0) {
                    opts.put(JSONObject().put("n", n.ifBlank { "Product" }).put("size", s).put("paise", p).put("t", now())); save()
                }
            }
        } else Main("+ Add product") { adding = true }
        if (list.size > 1) Txt("✨ ${list[0].second.getString("n")} is about ${"%.1f".format(100 * (1 - per100(list[0].second) / per100(list[1].second)))}% cheaper than the next.", 12, Accent, true)
        Delete("Delete category") { db.getJSONArray("shop").remove(at); category = 0; save() }
    }

    @Composable fun History() {
        var filter by remember { mutableStateOf("All") }
        Head("Your activity", "History & savings")
        Panel(Hero) {
            Txt("SAVINGS SNAPSHOT", 10, Lime, true)
            Txt("${rs(savings())} saved", 27, bold = true)
            Txt("Estimated: best pick against the costliest you compared", 12, Lime)
            Txt("${groups().count { it.getJSONArray("opts").length() > 1 }} comparisons    ${trips().size} trips", 12, Lime, true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("All", "Trips", "Shopping").forEach { f -> Chip(f, filter == f) { filter = f } } }
        val rows = mutableListOf<Pair<Long, List<String>>>()
        if (filter != "Shopping") trips().forEach { t ->
            rows += t.optLong("t") to listOf(t.getString("name"), "Trip created", "${names(t).size} people")
            t.getJSONArray("exp").objects().forEach { rows += it.optLong("t") to listOf(it.getString("d"), t.getString("name"), rs(total(it.getJSONObject("paid")))) }
        }
        if (filter != "Trips") groups().forEach { g ->
            val o = g.getJSONArray("opts").objects()
            if (o.isNotEmpty()) rows += o.maxOf { it.optLong("t") } to listOf("${g.getString("g")} comparison", "Shopping mode", "${o.size} products")
        }
        Panel {
            if (rows.isEmpty()) Txt("Nothing yet", color = Muted)
            rows.sortedByDescending { it.first }.forEach { (time, r) ->
                ItemRow(if (r[1] == "Shopping mode") Icons.Default.ShoppingCart else Icons.AutoMirrored.Filled.List, r[0], "${r[1]} · ${day(time)}", r[2])
            }
        }
        Panel(Soft) {
            var goal by remember { mutableStateOf("") }
            if (db.optLong("goal") > 0) Bar("Savings goal", savings(), db.optLong("goal"))
            Field("Set savings goal ₹", goal, number = true) { goal = it }
            Chip("Save goal", true) { if (goal.isNotBlank()) paise(goal)?.let { db.put("goal", it); save() } }
        }
    }
}
