package com.sparkbots

import kotlin.math.max

/** Menus and full-screen pages: team, robot details, bag, shop, workshop, dock and Robodex. */

fun drawRobotRow(s: Gfx, r: Robot, x: Int, y: Int, h: Int = 20) {
    s.imageScaled(Art.robot(r.species), x, y + (h - 18) / 2, 18, 18)
    s.text(r.name, x + 22, y + 2, if (r.fainted) Pal.GREY else Pal.INK)
    s.text("L${r.level}", x + 92, y + 2)
    s.image(Art.typeIcon(r.species.type), x + 122, y + 1)
    val f = r.hp.toFloat() / r.maxHp
    s.bar(x + 23, y + 13, 50, f, s.hpColour(f), 2)
    s.text("${r.hp}/${r.maxHp}", x + 80, y + 11, Pal.DARKGREY)
}

/** Picks a team member. Returns the index, or -1 if cancelled. */
suspend fun SequenceScope<Step>.pickTeam(g: Game, title: String, cancel: Boolean): Int {
    val p = g.player
    val pk = Picker(title, { p.team.size }, rowH = 20, canCancel = cancel, header = 17) { s, i, x, y, _ ->
        drawRobotRow(s, p.team[i], x, y)
    }
    return pick(pk)
}

/** Picks something from the bag. Returns null if cancelled. */
suspend fun SequenceScope<Step>.pickItem(g: Game, battle: Boolean): Item? {
    val p = g.player
    val list = Item.values().filter { p.bag[it.ordinal] > 0 }
    if (list.isEmpty()) { say("Your bag is empty."); return null }
    val pk = Picker("BAG   BOLTS ${p.bolts}", { list.size }, rowH = 12, header = 17,
        footer = { s, i -> s.box(0, 112, 160, 32); for ((k, l) in Font.wrap(list[i].desc, 24).take(2).withIndex()) s.text(l, 7, 117 + k * 10) }
    ) { s, i, x, y, _ ->
        s.text(list[i].label, x, y + 2)
        s.textRight("x${p.bag[list[i].ordinal]}", 152, y + 2)
    }
    pk.footerH = 32
    val i = pick(pk)
    return if (i < 0) null else list[i]
}

/** The full robot details page. */
class Summary(val r: Robot) : Step() {
    override fun update(g: Game) {
        if (g.input.pressed(Btn.A) || g.input.pressed(Btn.B) || g.tapAt(0, 0, 160, 144)) { g.audio.sfx(Sfx.BLIP); done = true }
    }

    override fun draw(g: Game, s: Gfx) {
        s.box(0, 0, 160, 144)
        s.rect(3, 3, 154, 11, r.species.type.dark)
        s.text("${r.name}", 7, 5, Pal.WHITE)
        s.textRight("L${r.level}", 153, 5, Pal.WHITE)
        s.rect(6, 17, 44, 44, Pal.mix(r.species.type.colour, Pal.WHITE, 0.6f))
        s.image(Art.robot(r.species), 8, 19)
        s.image(Art.typeIcon(r.species.type), 54, 18)
        s.text(r.species.type.label, 66, 19)
        s.text(r.species.wclass.label + " CLASS", 54, 29, Pal.DARKGREY)
        s.text("HP ${r.hp}/${r.maxHp}", 54, 39)
        val lo = Robot.xpFor(r.level)
        val hi = r.xpNeeded()
        s.text(if (r.level >= Robot.MAX_LEVEL) "MAX LEVEL" else "NEXT LV ${hi - r.xp}", 54, 49, Pal.DARKGREY)
        s.bar(55, 58, 98, if (r.level >= Robot.MAX_LEVEL) 1f else (r.xp - lo).toFloat() / max(1, hi - lo), Pal.SKY, 2)
        val stats = listOf(r.maxHp, r.atk, r.def, r.spd)
        for ((k, st) in Stat.values().withIndex()) {
            val y = 66 + k * 10
            s.text(st.label, 8, y)
            s.textRight("${stats[k]}", 76, y)
            for (u in 0 until 5) s.rect(82 + u * 6, y + 1, 4, 5, if (u < r.upgrades[k]) Pal.ORANGE else Pal.LIGHTGREY)
        }
        s.text("DODGE ${(r.species.wclass.dodge * 100).toInt()}%", 116, 66, Pal.DARKGREY)
        for ((k, m) in r.moves.withIndex()) {
            val y = 108 + k * 8
            s.image(Art.typeIcon(m.move.type), 7, y - 1)
            s.text(m.move.name, 19, y)
            s.textRight("${m.pp}/${m.move.pp}", 153, y, Pal.DARKGREY)
        }
    }
}

/** The menu opened with START in the world. */
suspend fun SequenceScope<Step>.startMenu(g: Game) {
    val p = g.player
    val labels = listOf("TEAM", "BAG", "ROBODEX", p.name, "SAVE", "SETTINGS") + (if (g.devMode) listOf("DEV MODE") else emptyList()) + "CLOSE"
    val menu = Picker("", { labels.size }, rowH = 12, x = 92, y = 0, w = 68, h = labels.size * 12 + 12, header = 6) { s, i, x, y, _ ->
        s.text(labels[i], x, y + 2)
    }
    while (true) {
        val choice = pick(menu)
        if (choice >= 0 && labels[choice] == "DEV MODE") { if (devMenu(g)) return; continue }
        when (choice) {
            0 -> teamMenu(g)
            1 -> bagMenu(g)
            2 -> robodex(g)
            3 -> {
                val secs = p.playFrames / 60
                say("${p.name}: bolts ${p.bolts}. Badges ${p.count("badge_")} of 3. " +
                    "Robots befriended ${p.owned.size}. Played ${secs / 3600}h ${(secs / 60) % 60}m.")
            }
            4 -> {
                if (yesNo("Save your adventure?")) {
                    val ok = g.save()
                    g.audio.sfx(if (ok) Sfx.HEAL else Sfx.ERROR)
                    say(if (ok) "${p.name} saved the game." else "Sorry, the game could not be saved.")
                }
            }
            5 -> settings(g)
            else -> return
        }
    }
}

suspend fun SequenceScope<Step>.settings(g: Game) {
    while (true) {
        val labels = listOf(
            "MUSIC: " + if (g.audio.musicOn) "ON" else "OFF",
            "SOUNDS: " + if (g.audio.soundOn) "ON" else "OFF",
            "TEXT: " + if (g.fastText) "FAST" else "NORMAL",
            "UPDATES",
            "BACK"
        )
        val pk = Picker("SETTINGS", { labels.size }, rowH = 13, x = 0, y = 0, w = 160, h = 96, header = 17) { s, i, x, y, _ ->
            s.text(labels[i], x, y + 2)
        }
        when (pick(pk)) {
            0 -> { g.audio.musicOn = !g.audio.musicOn; g.saveSettings() }
            1 -> { g.audio.soundOn = !g.audio.soundOn; g.saveSettings() }
            2 -> { g.fastText = !g.fastText; g.saveSettings() }
            3 -> act { it.openUpdates() }
            else -> return
        }
    }
}

suspend fun SequenceScope<Step>.teamMenu(g: Game, atBay: Boolean = false) {
    val p = g.player
    val pk = Picker("YOUR TEAM", { p.team.size }, rowH = 20, header = 17) { s, i, x, y, _ -> drawRobotRow(s, p.team[i], x, y) }
    while (true) {
        val i = pick(pk)
        if (i < 0) return
        val r = p.team[i]
        yield(PushLayer { s -> pk.draw(g, s) })
        val opts = mutableListOf("DETAILS", "MOVE UP", "USE ITEM", "BACK")
        val a = ask("What about ${r.name}?", *opts.toTypedArray())
        yield(PopLayer())
        when (opts[a]) {
            "DETAILS" -> yield(Summary(r))
            "MOVE UP" -> if (i > 0) { p.team.removeAt(i); p.team.add(i - 1, r); pk.cursor = i - 1 }
            else say("${r.name} is already first. The first robot goes into battle first.")
            "USE ITEM" -> {
                val item = pickItem(g, battle = false) ?: continue
                useItemOutside(g, item, r)
            }
        }
    }
}

suspend fun SequenceScope<Step>.useItemOutside(g: Game, item: Item, r: Robot) {
    val p = g.player
    when (item) {
        Item.CHIP, Item.SUPERCHIP -> say("Link Chips are for making friends with wild robots during a battle.")
        Item.JUMP -> if (!r.fainted) say("${r.name} still has power.") else {
            r.hp = r.maxHp / 2; p.bag[item.ordinal]--; g.audio.sfx(Sfx.HEAL); say("${r.name} is back up and running!")
        }
        else -> if (r.fainted) say("${r.name} needs a JUMP STARTER first.") else if (r.hp >= r.maxHp) say("${r.name} is already fully repaired.") else {
            val before = r.hp
            r.hp = minOf(r.maxHp, r.hp + if (item == Item.KIT) 30 else 100)
            p.bag[item.ordinal]--
            g.audio.sfx(Sfx.HEAL)
            say("${r.name} was repaired by ${r.hp - before} HP.")
        }
    }
}

suspend fun SequenceScope<Step>.bagMenu(g: Game) {
    while (true) {
        val item = pickItem(g, battle = false) ?: return
        if (item == Item.CHIP || item == Item.SUPERCHIP) { say(item.desc + " Use it in a battle."); continue }
        val t = pickTeam(g, "USE ON WHICH ROBOT?", true)
        if (t < 0) continue
        useItemOutside(g, item, g.player.team[t])
    }
}

suspend fun SequenceScope<Step>.robodex(g: Game) {
    val p = g.player
    val list = Dex.all
    val pk = Picker("ROBODEX  ${p.owned.size}/${list.size}", { list.size }, rowH = 12, header = 17) { s, i, x, y, _ ->
        val sp = list[i]
        s.text(String.format("%02d", sp.id), x, y + 2, Pal.DARKGREY)
        when {
            p.owned.contains(sp.id) -> { s.image(Art.typeIcon(sp.type), x + 16, y + 1); s.text(sp.name, x + 28, y + 2) }
            p.seen.contains(sp.id) -> s.text(sp.name, x + 28, y + 2, Pal.GREY)
            else -> s.text("?????", x + 28, y + 2, Pal.GREY)
        }
        if (sp.legendary) s.text("*", x + 132, y + 2, Pal.GOLD)
    }
    while (true) {
        val i = pick(pk)
        if (i < 0) return
        val sp = list[i]
        if (!p.seen.contains(sp.id)) { say("You haven't met this robot yet."); continue }
        yield(DexEntry(sp, p.owned.contains(sp.id)))
    }
}

class DexEntry(val sp: Species, val owned: Boolean) : Step() {
    override fun update(g: Game) {
        if (g.input.pressed(Btn.A) || g.input.pressed(Btn.B) || g.tapAt(0, 0, 160, 144)) { g.audio.sfx(Sfx.BLIP); done = true }
    }
    override fun draw(g: Game, s: Gfx) {
        s.box(0, 0, 160, 144)
        s.rect(3, 3, 154, 11, sp.type.dark)
        s.text("${String.format("%02d", sp.id)} ${sp.name}", 7, 5, Pal.WHITE)
        s.rect(6, 17, 44, 44, Pal.mix(sp.type.colour, Pal.WHITE, 0.6f))
        s.image(if (owned) Art.robot(sp) else Art.silhouette(sp), 8, 19)
        s.image(Art.typeIcon(sp.type), 54, 18)
        s.text(sp.type.label, 66, 19)
        s.text(sp.wclass.label + " CLASS", 54, 29, Pal.DARKGREY)
        s.text("STRONG VS ${sp.type.beats.label}", 54, 39, Pal.DARKGREEN)
        val weak = PType.values().first { it.beats == sp.type }
        s.text("WEAK VS ${weak.label}", 54, 49, Pal.RED)
        if (owned) {
            for ((k, l) in Font.wrap(sp.desc, 24).take(6).withIndex()) s.text(l, 8, 68 + k * 10)
        } else s.text("Make friends to learn more.", 8, 68, Pal.GREY)
    }
}

// ---------- Repair Bay services ----------

suspend fun SequenceScope<Step>.shop(g: Game) {
    val p = g.player
    val items = Item.values().toList()
    val pk = Picker("SHOP   BOLTS ${p.bolts}", { items.size }, rowH = 12, header = 17,
        footer = { s, i -> s.box(0, 112, 160, 32); for ((k, l) in Font.wrap(items[i].desc, 24).take(2).withIndex()) s.text(l, 7, 117 + k * 10) }
    ) { s, i, x, y, _ ->
        s.text(items[i].label, x, y + 2)
        s.textRight("${items[i].price}", 152, y + 2)
    }
    pk.footerH = 32
    while (true) {
        pk.title = "SHOP   BOLTS ${p.bolts}"
        val i = pick(pk)
        if (i < 0) { say("Come back soon!"); return }
        val it = items[i]
        yield(PushLayer { s -> pk.draw(g, s) })
        val n = ask("How many ${it.label}S?", "1", "5", "10", "NONE")
        yield(PopLayer())
        val qty = listOf(1, 5, 10, 0)[n]
        if (qty == 0) continue
        val cost = it.price * qty
        if (cost > p.bolts) { g.audio.sfx(Sfx.ERROR); say("You don't have enough bolts for that."); continue }
        p.bolts -= cost
        p.bag[it.ordinal] += qty
        g.audio.sfx(Sfx.CLICK)
        say("Here you go! $qty ${it.label}${if (qty > 1) "S" else ""} for $cost bolts.")
    }
}

fun upgradeCost(r: Robot, st: Stat) = 60 + r.upgrades[st.ordinal] * 60

suspend fun SequenceScope<Step>.workshop(g: Game) {
    val p = g.player
    say("MAC: Welcome to the Workshop! I can fit upgrade parts to your robots. Each one makes a stat stronger, up to 5 per stat.")
    while (true) {
        val t = pickTeam(g, "UPGRADE WHICH ROBOT?", true)
        if (t < 0) { say("MAC: Happy tinkering!"); return }
        val r = p.team[t]
        while (true) {
            val stats = Stat.values()
            val values = { k: Int -> listOf(r.maxHp, r.atk, r.def, r.spd)[k] }
            val pk = Picker("${r.name}  BOLTS ${p.bolts}", { stats.size + 1 }, rowH = 16, header = 18,
                footer = { s, i ->
                    s.box(0, 108, 160, 36)
                    val msg = when {
                        i >= stats.size -> "Pick another robot."
                        i == 0 -> "CORE: more HP, so it lasts longer."
                        i == 1 -> "POWER: hits harder."
                        i == 2 -> "ARMOUR: takes less damage."
                        else -> "SPEED: moves first more often."
                    }
                    for ((k, l) in Font.wrap(msg, 24).take(2).withIndex()) s.text(l, 7, 114 + k * 10)
                }
            ) { s, i, x, y, _ ->
                if (i >= stats.size) s.text("DONE", x, y + 4) else {
                    val st = stats[i]
                    s.text(st.label, x, y + 4)
                    s.textRight("${values(i)}", x + 66, y + 4)
                    for (u in 0 until 5) s.rect(x + 72 + u * 5, y + 5, 3, 5, if (u < r.upgrades[i]) Pal.ORANGE else Pal.LIGHTGREY)
                    s.textRight(if (r.upgrades[i] >= 5) "MAX" else "${upgradeCost(r, st)}", 152, y + 4, Pal.DARKGREY)
                }
            }
            pk.footerH = 36
            val i = pick(pk)
            if (i < 0 || i >= stats.size) break
            val st = stats[i]
            if (r.upgrades[i] >= 5) { say("MAC: That's as good as it gets!"); continue }
            val cost = upgradeCost(r, st)
            if (p.bolts < cost) { g.audio.sfx(Sfx.ERROR); say("MAC: That part costs $cost bolts. Battle some more and come back!"); continue }
            yield(PushLayer { s -> pk.draw(g, s) })
            val yes = yesNo("Fit a ${st.label} part for $cost bolts?")
            yield(PopLayer())
            if (!yes) continue
            p.bolts -= cost
            val oldMax = r.maxHp
            r.upgrades[i]++
            if (st == Stat.HP) r.hp += r.maxHp - oldMax
            g.audio.sfx(Sfx.UP)
            say("Clink, clank, whirr... ${r.name}'s ${st.label} went up!")
        }
    }
}

/** The Robot Dock: swap robots between your team and storage. */
suspend fun SequenceScope<Step>.dock(g: Game) {
    val p = g.player
    say("The ROBOT DOCK whirs into life. Robots here rest and recharge.")
    while (true) {
        val a = ask("ROBOT DOCK", "TAKE OUT", "PUT IN", "DONE")
        if (a == 2) return
        if (a == 0) {
            if (p.dock.isEmpty()) { say("There are no robots in the dock."); continue }
            if (p.team.size >= 6) { say("Your team is full. Put a robot in first."); continue }
            val pk = Picker("DOCK (${p.dock.size})", { p.dock.size }, rowH = 20, header = 17) { s, i, x, y, _ -> drawRobotRow(s, p.dock[i], x, y) }
            val i = pick(pk)
            if (i < 0) continue
            val r = p.dock.removeAt(i)
            r.heal()
            p.team.add(r)
            g.audio.sfx(Sfx.SELECT)
            say("${r.name} joined your team.")
        } else {
            if (p.team.size <= 1) { say("You need at least one robot with you!"); continue }
            val t = pickTeam(g, "PUT IN WHICH ROBOT?", true)
            if (t < 0) continue
            val r = p.team.removeAt(t)
            r.heal()
            p.dock.add(r)
            g.audio.sfx(Sfx.SELECT)
            say("${r.name} is resting in the dock.")
        }
    }
}
