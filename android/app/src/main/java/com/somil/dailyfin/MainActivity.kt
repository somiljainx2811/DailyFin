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

class MainActivity : ComponentActivity() {
    private lateinit var db: JSONObject
    private var tick by mutableIntStateOf(0)

    private fun save() {
        val tmp = File(filesDir, "data.tmp")
        tmp.writeText(db.toString())
        tmp.renameTo(File(filesDir, "data.json"))
        tick++
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val f = File(filesDir, "data.json")
        db = if (f.exists()) JSONObject(f.readText()) else JSONObject("""{"trips":[],"shop":[]}""")
        setContent {
            MaterialTheme {
                var trip by rememberSaveable { mutableIntStateOf(-1) }
                var shopping by rememberSaveable { mutableStateOf(false) }
                BackHandler(trip >= 0 || shopping) { trip = -1; shopping = false }
                key(tick, trip, shopping) {
                    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (shopping) Shop()
                        else if (trip >= 0) Trip(db.getJSONArray("trips").getJSONObject(trip))
                        else {
                            Title("Trips")
                            db.getJSONArray("trips").objects().forEachIndexed { i, t ->
                                Card(Modifier.fillMaxWidth().clickable { trip = i }) { Text(t.getString("name"), Modifier.padding(16.dp)) }
                            }
                            var name by remember { mutableStateOf("") }
                            Field("New trip name", name) { name = it }
                            Button({ if (name.isNotBlank()) {
                                db.getJSONArray("trips").put(JSONObject().put("name", name.trim()).put("budget", 0L)
                                    .put("people", JSONArray()).put("exp", JSONArray()))
                                save()
                            } }) { Text("Add trip") }
                            OutlinedButton({ shopping = true }) { Text("Shopping mode") }
                        }
                    }
                }
            }
        }
    }

    @Composable fun Title(s: String) = Text(s, style = MaterialTheme.typography.titleLarge)
    @Composable fun Field(label: String, value: String, m: Modifier = Modifier.fillMaxWidth(), set: (String) -> Unit) =
        OutlinedTextField(value, set, m, label = { Text(label) }, singleLine = true)
    @Composable fun Delete(action: () -> Unit) {
        var sure by remember { mutableStateOf(false) }
        TextButton({ if (sure) action() else sure = true }) { Text(if (sure) "Tap to confirm" else "Delete") }
    }

    @Composable fun Trip(t: JSONObject) {
        val people = t.getJSONArray("people")
        val names = (0 until people.length()).map { people.getString(it) }
        val exp = t.getJSONArray("exp")
        val balance = LongArray(names.size)
        var spent = 0L
        exp.objects().forEach { e ->
            names.indices.forEach { i -> balance[i] += e.getJSONObject("paid").optLong("$i") - e.getJSONObject("share").optLong("$i") }
            if (!e.optBoolean("repay")) names.indices.forEach { spent += e.getJSONObject("paid").optLong("$it") }
        }
        fun add(desc: String, paid: Map<Int, Long>, share: Map<Int, Long>, repay: Boolean = false) {
            fun json(m: Map<Int, Long>) = JSONObject().also { o -> m.forEach { (k, v) -> o.put("$k", v) } }
            exp.put(JSONObject().put("d", desc).put("paid", json(paid)).put("share", json(share)).put("repay", repay))
            save()
        }

        Title(t.getString("name"))
        val budget = t.getLong("budget")
        Text("Spent ${rs(spent)}" + if (budget > 0) ", left ${rs(budget - spent)}" else "")
        var limit by remember { mutableStateOf("") }
        Field("Trip budget ₹", limit) { limit = it }
        TextButton({ paise(limit)?.let { t.put("budget", it); save() } }) { Text("Set budget") }

        var person by remember { mutableStateOf("") }
        Field("Person name", person) { person = it }
        Button({ if (person.isNotBlank()) { people.put(person.trim()); save() } }) { Text("Add person") }

        if (names.isNotEmpty()) {
            Title("New expense")
            var desc by remember { mutableStateOf("") }
            var error by remember { mutableStateOf("") }
            val paid = remember { mutableStateListOf(*Array(names.size) { "" }) }
            val exact = remember { mutableStateListOf(*Array(names.size) { "" }) }
            val shares = remember { mutableStateListOf(*Array(names.size) { true }) }
            Field("What was it?", desc) { desc = it }
            Text("Tick who shares it. Fill “owes” only for unequal splits, for everyone who shares.")
            names.forEachIndexed { i, n ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(shares[i], { shares[i] = it })
                    Text(n, Modifier.weight(1f))
                    Field("paid ₹", paid[i], Modifier.weight(1f)) { paid[i] = it }
                    Field("owes ₹", exact[i], Modifier.weight(1f)) { exact[i] = it }
                }
            }
            Text(error, color = MaterialTheme.colorScheme.error)
            Button({
                val p = paid.map { paise(it) }
                val x = exact.map { paise(it) }
                if (p.any { it == null } || x.any { it == null }) { error = "Check the amounts"; return@Button }
                val sum = p.sumOf { it!! }
                val share = if (exact.any { it.isNotBlank() }) x.map { it!! }.toLongArray()
                    else Core.split(sum, LongArray(names.size) { if (shares[it]) 1L else 0L })
                if (sum <= 0 || share.isEmpty() || share.sum() != sum) error = "Paid and owed totals must match"
                else add(desc.ifBlank { "Expense" }, names.indices.associateWith { p[it]!! }, names.indices.associateWith { share[it] })
            }) { Text("Save expense") }

            Title("Settle up")
            val s = Core.settle(balance)
            if (s.isEmpty()) Text("All settled")
            for (k in s.indices step 3) {
                val from = s[k].toInt(); val to = s[k + 1].toInt(); val amt = s[k + 2]
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${names[from]} pays ${names[to]} ${rs(amt)}", Modifier.weight(1f))
                    TextButton({ add("${names[from]} repaid ${names[to]}", mapOf(from to amt), mapOf(to to amt), true) }) { Text("Paid") }
                }
            }
        }

        Title("History")
        (exp.length() - 1 downTo 0).forEach { i ->
            val e = exp.getJSONObject(i)
            Row(verticalAlignment = Alignment.CenterVertically) {
                val amt = names.indices.sumOf { e.getJSONObject("paid").optLong("$it") }
                Text("${e.getString("d")}: ${rs(amt)}", Modifier.weight(1f))
                Delete { exp.remove(i); save() }
            }
        }
    }

    @Composable fun Shop() {
        Title("Shopping mode")
        val groups = db.getJSONArray("shop")
        var group by remember { mutableStateOf("") }
        var unit by remember { mutableStateOf("g") }
        Field("New product type (e.g. Chips)", group) { group = it }
        Row {
            listOf("g", "ml", "pc").forEach { u -> FilterChip(unit == u, { unit = u }, { Text(u) }) }
            Button({ if (group.isNotBlank()) {
                groups.put(JSONObject().put("g", group.trim()).put("unit", unit).put("opts", JSONArray())); save()
            } }) { Text("Add type") }
        }
        groups.objects().forEach { g ->
            val u = g.getString("unit")
            val opts = g.getJSONArray("opts")
            val list = opts.objects()
            Title("${g.getString("g")} ($u)")
            Core.rank(list.map { it.getLong("size") }.toLongArray(), list.map { it.getLong("paise") }.toLongArray())
                .forEachIndexed { rank, i ->
                    val o = list[i.toInt()]
                    val per = o.getLong("paise").toDouble() / o.getLong("size")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${rank + 1}. ${o.getString("n")} ${o.getLong("size")}$u ${rs(o.getLong("paise"))} (₹${"%.2f".format(per)}/100$u)", Modifier.weight(1f))
                        Delete { opts.remove(i.toInt()); save() }
                    }
                }
            var n by remember { mutableStateOf("") }
            var size by remember { mutableStateOf("") }
            var price by remember { mutableStateOf("") }
            Field("Brand", n) { n = it }
            Row {
                Field("Total $u", size, Modifier.weight(1f)) { size = it }
                Field("Total ₹", price, Modifier.weight(1f)) { price = it }
            }
            TextButton({
                val s = size.toLongOrNull(); val p = paise(price)
                if (s != null && s in 1..1_000_000_000 && p != null && p > 0) {
                    opts.put(JSONObject().put("n", n.trim()).put("size", s).put("paise", p)); save()
                }
            }) { Text("Add and rank") }
        }
    }
}
