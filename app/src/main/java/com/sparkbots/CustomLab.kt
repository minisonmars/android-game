package com.sparkbots

import org.json.JSONObject

/**
 * The Custom Lab in Sparkton: robot parts dropped in battle are mixed and matched into a brand new
 * robot. HEAD gives the face, BODY gives the power type, CORE and ARMOUR, ARMS give POWER and
 * LEGS give SPEED and the weight class.
 */
enum class PartSlot(val label: String) { HEAD("HEAD"), BODY("BODY"), ARMS("ARMS"), LEGS("LEGS") }

class CustomSpec(val id: Int, val name: String, val head: Int, val body: Int, val arms: Int, val legs: Int) {
    fun species(): Species {
        val h = Dex.get(head); val b = Dex.get(body); val a = Dex.get(arms); val l = Dex.get(legs)
        fun boost(v: Int) = (v * 1.08f).toInt()
        val learn = (b.learn + a.learn).sortedBy { it.first }.distinctBy { it.second }
        val look = Look(b.look.body, h.look.head, h.look.eyes, h.look.top, a.look.arms, l.look.legs,
            b.look.main, a.look.second, h.look.eye)
        return Species(id, name, b.type, l.wclass, boost(b.hp), boost(a.atk), boost(b.def), boost(l.spd), learn, look,
            0, 72, "Built at the Custom Lab from ${h.name}, ${b.name}, ${a.name} and ${l.name} parts. One of a kind!")
    }

    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name).put("h", head).put("b", body).put("a", arms).put("l", legs)

    companion object {
        fun fromJson(o: JSONObject) = CustomSpec(o.getInt("id"), o.getString("name"), o.getInt("h"), o.getInt("b"), o.getInt("a"), o.getInt("l"))

        /** Name ideas: the front of one robot's name and the back of another's. */
        fun names(parts: List<Int>): List<String> {
            fun mix(x: Int, y: Int): String {
                val a = Dex.get(x).name.filter { it.isLetter() }; val b = Dex.get(y).name.filter { it.isLetter() }
                return (a.take((a.length + 1) / 2) + b.takeLast(b.length / 2)).take(9)
            }
            val (h, b, a, l) = parts
            val taken = Dex.all.map { it.name }.toSet() + Dex.custom.values.map { it.name }
            return listOf(mix(h, b), mix(b, l), mix(a, h), mix(l, a))
                .map { if (it in taken) it.take(6) + "-C" else it }.distinct().take(3)
        }
    }
}

const val LAB_FEE = 600

/** Sometimes a beaten robot drops a part for the Custom Lab. */
suspend fun SequenceScope<Step>.partDrop(g: Game, foes: List<Robot>, kind: BattleKind) {
    val c = when (kind) { BattleKind.WILD -> 0.2f; BattleKind.TRAINER -> 0.45f; BattleKind.BOSS -> 1f; else -> 0f }
    val pool = foes.filter { !it.species.legendary && it.species.id < 100 }
    if (pool.isEmpty() || !chance(c)) return
    val sp = pool.random().species
    val slot = PartSlot.values().random()
    act { it.player.addPart(sp.id, slot); it.audio.sfx(Sfx.SELECT) }
    say("You found a broken ${sp.name} ${slot.label} in the scrap!")
    if (!g.player.has("parthint")) {
        act { it.player.set("parthint") }
        say("Robot parts are kept safe for you. IZZY at the CUSTOM LAB in Sparkton can build them into a new robot.")
    }
}

fun MB.customLab() {
    npc("izzy", 4, 2, Outfits.TINKER) {
        if (p.onMission("parcel")) {
            say("INVENTOR IZZY: A parcel from your Gran? Ooh! It's a cake shaped like a spanner! She remembered my birthday!",
                "INVENTOR IZZY: Here, have some spare parts as a thank-you.")
            act { val r = Dex.all.filter { !it.legendary }; repeat(2) { _ -> it.player.addPart(r.random().id, PartSlot.values().random()) } }
            say("You got 2 robot parts!")
            finishMission("parcel")
        }
        if (p.has("got_toolbox") && p.onMission("toolbox")) {
            say("INVENTOR IZZY: My TOOLBOX! You got it back from those Rust Raiders! You're a hero!",
                "INVENTOR IZZY: The next robot I build for you is FREE. No arguments!")
            act { it.player.set("freebuild") }
            finishMission("toolbox")
        }
        say("INVENTOR IZZY: Welcome to my Custom Lab! Bring me a HEAD, a BODY, some ARMS and some LEGS, and I'll build you a robot nobody else has.")
        if (!p.has("m_toolbox")) {
            say("INVENTOR IZZY: Well, I WOULD, but the RUST RAIDERS broke in last night and stole my toolbox!",
                "INVENTOR IZZY: One of them ran off into Frostpine Woods. If you get it back, I'll build your next robot for free.",
                "INVENTOR IZZY: Until then, I'll make do with my spare screwdriver.")
            startMission("toolbox")
        }
        while (true) {
            when (ask("INVENTOR IZZY: What shall we do?", "BUILD A ROBOT", "MY PARTS", "HOW IT WORKS", "LEAVE")) {
                0 -> buildCustom(g)
                1 -> showParts(g)
                2 -> say("INVENTOR IZZY: The HEAD decides the face. The BODY decides the power type, CORE and ARMOUR.",
                    "INVENTOR IZZY: The ARMS decide POWER, and the LEGS decide SPEED and whether it's LIGHT, MIDDLE or HEAVY.",
                    "INVENTOR IZZY: It learns moves from the BODY and ARMS robots. Custom robots get a little bonus to every stat, too!",
                    "INVENTOR IZZY: Parts drop when you win battles. Bosses always drop one. My fee is $LAB_FEE bolts.")
                else -> { say("INVENTOR IZZY: Bye! Bring me more bits!"); return@npc }
            }
        }
    }
    talker("helper", 7, 4, Outfits.AIDE, "I sweep up the leftover screws. There are SO many screws.", wander = true)
}

private suspend fun SequenceScope<Step>.showParts(g: Game) {
    val p = g.player
    val rows = PartSlot.values().flatMap { sl -> p.partsFor(sl).map { Triple(sl, it.first, it.second) } }
    if (rows.isEmpty()) { say("INVENTOR IZZY: You haven't got any parts yet. Win some battles!"); return }
    val pk = Picker("MY PARTS", { rows.size }, rowH = 12, header = 17) { s, i, x, y, _ ->
        val (sl, sp, n) = rows[i]
        s.image(Art.typeIcon(Dex.get(sp).type), x, y + 1)
        s.text("${Dex.get(sp).name} ${sl.label}", x + 12, y + 2)
        s.textRight("x$n", 152, y + 2, Pal.DARKGREY)
    }
    pick(pk)
}

private suspend fun SequenceScope<Step>.buildCustom(g: Game) {
    val p = g.player
    val missing = PartSlot.values().filter { p.partsFor(it).isEmpty() }
    if (missing.isNotEmpty()) {
        say("INVENTOR IZZY: You still need: ${missing.joinToString(", ") { it.label }}. Parts drop when you win battles!")
        return
    }
    val chosen = IntArray(4)
    for (sl in PartSlot.values()) {
        val list = p.partsFor(sl)
        var shownFor = -1
        var preview: android.graphics.Bitmap? = null
        val pk = Picker("PICK ${sl.label}", { list.size }, rowH = 12, header = 17,
            footer = { s, i ->
                s.box(0, 96, 160, 48)
                if (shownFor != i) {
                    val c = chosen.copyOf(); c[sl.ordinal] = list[i].first
                    for (k in sl.ordinal + 1 until 4) c[k] = c[sl.ordinal]
                    if (sl.ordinal == 0) for (k in 1 until 4) c[k] = list[i].first
                    preview = Art.robotPreview(CustomSpec(-1, "?", c[0], c[1], c[2], c[3]).species()); shownFor = i
                }
                preview?.let { s.image(it, 114, 101) }
                val sp = Dex.get(list[i].first)
                val info = when (sl) {
                    PartSlot.HEAD -> "Gives the face."
                    PartSlot.BODY -> "${sp.type.label} type. CORE ${sp.hp}, ARMOUR ${sp.def}."
                    PartSlot.ARMS -> "POWER ${sp.atk}."
                    PartSlot.LEGS -> "${sp.wclass.label}. SPEED ${sp.spd}."
                }
                for ((k, l) in Font.wrap(info, 17).take(3).withIndex()) s.text(l, 7, 102 + k * 10)
            }
        ) { s, i, x, y, _ ->
            s.image(Art.typeIcon(Dex.get(list[i].first).type), x, y + 1)
            s.text(Dex.get(list[i].first).name, x + 12, y + 2)
            s.textRight("x${list[i].second}", 152, y + 2, Pal.DARKGREY)
        }
        pk.footerH = 48
        val i = pick(pk)
        if (i < 0) { say("INVENTOR IZZY: No rush. Come back when you've decided."); return }
        chosen[sl.ordinal] = list[i].first
    }
    val trial = CustomSpec(-1, "?", chosen[0], chosen[1], chosen[2], chosen[3]).species()
    val pic = Art.robotPreview(trial)
    yield(PushLayer { s ->
        s.rect(0, 0, 160, 144, Pal.NAVY)
        s.imageScaled(pic, 4, 10, 80, 80)
        s.text(trial.type.label, 92, 14, Pal.WHITE)
        s.text(trial.wclass.label, 92, 26, Pal.WHITE)
        s.text("CORE   ${trial.hp}", 92, 42, Pal.WHITE)
        s.text("POWER  ${trial.atk}", 92, 52, Pal.WHITE)
        s.text("ARMOUR ${trial.def}", 92, 62, Pal.WHITE)
        s.text("SPEED  ${trial.spd}", 92, 72, Pal.WHITE)
    })
    val names = CustomSpec.names(chosen.toList())
    val n = ask("INVENTOR IZZY: Ooh, look at it! What shall we call it?", *(names + "CANCEL").toTypedArray())
    if (n >= names.size) { yield(PopLayer()); say("INVENTOR IZZY: Okay, I'll take it apart again. Your parts are safe."); return }
    val fee = if (p.has("freebuild")) 0 else LAB_FEE
    if (p.bolts < fee) {
        yield(PopLayer()); g.audio.sfx(Sfx.ERROR)
        say("INVENTOR IZZY: Building it costs $LAB_FEE bolts, and you've got ${p.bolts}. Sorry!"); return
    }
    if (!yesNo(if (fee == 0) "Build ${names[n]} for FREE?" else "Build ${names[n]} for $fee bolts?")) { yield(PopLayer()); return }
    val lv = ((p.team.maxOfOrNull { it.level } ?: 8) - 3).coerceIn(5, Robot.MAX_LEVEL)
    var robot: Robot? = null
    act {
        val pl = it.player
        pl.bolts -= fee
        pl.flags.remove("freebuild")
        for (sl in PartSlot.values()) pl.usePart(chosen[sl.ordinal], sl)
        val spec = CustomSpec(100 + pl.customs.size, names[n], chosen[0], chosen[1], chosen[2], chosen[3])
        pl.register(spec)
        val r = Robot(Dex.get(spec.id), lv)
        pl.add(r)
        robot = r
    }
    say("Bzzzt... whirr... clank clank... DING!")
    jingle(Song.FRIEND)
    yield(PopLayer())
    val r = robot!!
    say("${r.name} (L$lv) ${if (p.team.contains(r)) "joined your team" else "went to the Robot Dock"}!",
        "INVENTOR IZZY: My best work yet! Look after it.")
    act { it.autosave() }
}
