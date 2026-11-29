package com.sparkbots

import kotlin.math.max

/** Menus and full-screen pages: team, robot details, bag, shop, workshop, dock and Robodex. */

fun drawRobotRow(s: Gfx, r: Robot, x: Int, y: Int, h: Int = 20) {
    s.imageScaled(Art.robot(r.species, r.mark), x, y + (h - 18) / 2, 18, 18)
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
    val list = Item.values().filter { p.bag[it.ordinal] > 0 && (!battle || (it != Item.V2KIT && it != Item.V3KIT)) }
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
        Art.drawRobot(s, r, 8, 19)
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
        s.text("GEAR ${r.gear.size}/${r.slots}", 116, 78, Pal.DARKGREY)
        for ((k, gd) in r.gear.withIndex()) s.image(Art.gadgetIcon(gd.first.icon), 116 + k * 11, 88)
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
    val labels = listOf("TEAM", "BAG", "MISSIONS", "ROBODEX", p.name, "SAVE", "SETTINGS") + (if (g.devMode) listOf("DEV MODE") else emptyList()) + "CLOSE"
    val menu = Picker("", { labels.size }, rowH = 12, x = 92, y = 0, w = 68, h = labels.size * 12 + 12, header = 6) { s, i, x, y, _ ->
        s.text(labels[i], x, y + 2)
    }
    while (true) {
        val choice = pick(menu)
        if (choice >= 0 && labels[choice] == "DEV MODE") { if (devMenu(g)) return; continue }
        when (if (choice >= 0) labels[choice] else "CLOSE") {
            "TEAM" -> teamMenu(g)
            "BAG" -> bagMenu(g)
            "MISSIONS" -> missionsMenu(g)
            "ROBODEX" -> robodex(g)
            p.name -> {
                val secs = p.playFrames / 60
                say("${p.name}: bolts ${p.bolts}. Badges ${p.count("badge_")} of 6. " +
                    "Robots befriended ${p.owned.size}. Played ${secs / 3600}h ${(secs / 60) % 60}m.")
            }
            "SAVE" -> {
                if (yesNo("Save your adventure?")) {
                    val ok = g.save()
                    g.audio.sfx(if (ok) Sfx.HEAL else Sfx.ERROR)
                    say(if (ok) "${p.name} saved the game." else "Sorry, the game could not be saved.")
                }
            }
            "SETTINGS" -> settings(g)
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
        Item.V2KIT, Item.V3KIT -> say("Take the ${item.label} to MAC at any Workshop to fit it.")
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
        if (item == Item.V2KIT || item == Item.V3KIT) { say(item.desc); continue }
        val t = pickTeam(g, "USE ON WHICH ROBOT?", true)
        if (t < 0) continue
        useItemOutside(g, item, g.player.team[t])
    }
}

suspend fun SequenceScope<Step>.robodex(g: Game) {
    val p = g.player
    val list = Dex.all + p.customs.map { Dex.get(it.id) }
    val pk = Picker("ROBODEX  ${list.count { p.owned.contains(it.id) }}/${list.size}", { list.size }, rowH = 12, header = 17) { s, i, x, y, _ ->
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
        s.text("STRONG:", 54, 39, Pal.DARKGREEN)
        for ((k, t) in sp.type.strongVs.withIndex()) s.image(Art.typeIcon(t), 98 + k * 11, 38)
        s.text("WEAK:", 54, 49, Pal.RED)
        for ((k, t) in sp.type.weakTo.withIndex()) s.image(Art.typeIcon(t), 98 + k * 11, 48)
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

/** Which Workshop you are in: 1 Rivet, 2 Sparkton, 3 Emberton. Better gadgets in later towns. */
fun workshopTier(g: Game) = when (g.world.map.id) { "bay_spark" -> 2; "bay_ember", "bay_port", "bay_isle" -> 3; else -> 1 }

suspend fun SequenceScope<Step>.workshop(g: Game) {
    say("MAC: Welcome to the Workshop! Upgrade parts, gadgets, or a whole new V2 or V3 body. What'll it be?")
    while (true) {
        when (ask("MAC: What do you need?", "UPGRADE PARTS", "GADGETS", "V2 / V3", "LEAVE")) {
            0 -> statUpgrades(g)
            1 -> gadgetShop(g)
            2 -> evolveMenu(g)
            else -> { say("MAC: Happy tinkering!"); return }
        }
    }
}

suspend fun SequenceScope<Step>.statUpgrades(g: Game) {
    val p = g.player
    while (true) {
        val t = pickTeam(g, "UPGRADE WHICH ROBOT?", true)
        if (t < 0) return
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

private fun moveLine(m: Move) = when (m.kind) {
    MoveKind.HIT -> "${m.type.label} POWER ${m.power}"
    MoveKind.QUICK -> "${m.type.label} ${m.power} FIRST"
    else -> "STATUS MOVE"
}

suspend fun SequenceScope<Step>.gadgetShop(g: Game) {
    val p = g.player
    val tier = workshopTier(g)
    if (tier == 1) say("MAC: Gadgets give a new move and a stat boost. Light robots carry 1 SMALL gadget, middle robots 1 of any size, heavy robots 2. Bigger gadgets are sold in later towns.")
    while (true) {
        val t = pickTeam(g, "GADGETS FOR WHO?", true)
        if (t < 0) return
        val r = p.team[t]
        while (true) {
            val n = maxOf(r.slots, r.gear.size)
            val pk = Picker("${r.name}  SLOTS ${r.gear.size}/$n", { n + 1 }, rowH = 14, header = 18,
                footer = { s, i ->
                    s.box(0, 108, 160, 36)
                    s.imageScaled(Art.robot(r.species, r.mark), 116, 104, 40, 40)
                    val msg = when {
                        i >= n -> "Pick another robot."
                        i < r.gear.size -> r.gear[i].first.desc
                        else -> "An empty slot. Tap to buy a gadget for it."
                    }
                    for ((k, l) in Font.wrap(msg, 17).take(3).withIndex()) s.text(l, 7, 113 + k * 10)
                }
            ) { s, i, x, y, _ ->
                when {
                    i >= n -> s.text("DONE", x, y + 3)
                    i < r.gear.size -> { s.image(Art.gadgetIcon(r.gear[i].first.icon), x, y + 1); s.text(r.gear[i].first.name, x + 13, y + 3) }
                    else -> s.text("- EMPTY -", x + 13, y + 3, Pal.DARKGREY)
                }
            }
            pk.footerH = 36
            val i = pick(pk)
            if (i < 0 || i >= n) break
            if (i < r.gear.size) {
                val gd = r.gear[i].first
                yield(PushLayer { s -> pk.draw(g, s) })
                val yes = yesNo("Take off the ${gd.name}? You get ${gd.price / 2} bolts back.")
                yield(PopLayer())
                if (!yes) continue
                r.gear.removeAt(i)
                r.hp = r.hp.coerceAtMost(r.maxHp)
                p.bolts += gd.price / 2
                g.audio.sfx(Sfx.CLICK)
                say("MAC: Off it comes. Here's ${gd.price / 2} bolts.")
                continue
            }
            val list = Gadgets.all.filter { it.tier <= tier }
            val shop = Picker("BUY   BOLTS ${p.bolts}", { list.size }, rowH = 12, header = 17,
                footer = { s, k ->
                    val gd = list[k]
                    s.box(0, 104, 160, 40)
                    s.text(moveLine(gd.move) + if (gd.melee) "  MELEE" else "", 7, 109, Pal.BLUE)
                    for ((j, l) in Font.wrap(gd.desc, 24).take(2).withIndex()) s.text(l, 7, 120 + j * 10)
                }
            ) { s, k, x, y, _ ->
                val gd = list[k]
                val owned = r.gear.any { it.first.id == gd.id }
                val fits = r.canCarry(gd)
                s.image(Art.gadgetIcon(gd.icon), x, y + 1)
                s.text(gd.name, x + 13, y + 2, if (owned || !fits) Pal.GREY else Pal.INK)
                s.textRight(if (owned) "FITTED" else if (!fits) "TOO BIG" else "${gd.price}", 152, y + 2, Pal.DARKGREY)
            }
            shop.footerH = 40
            val k = pick(shop)
            if (k < 0) continue
            val gd = list[k]
            if (!r.canCarry(gd)) { say("MAC: That's too big for a LIGHT robot. It'd fall flat on its face! Light robots can only carry SMALL gadgets."); continue }
            if (r.gear.any { it.first.id == gd.id }) { say("MAC: It's already got one of those. Two would just look silly."); continue }
            if (p.bolts < gd.price) { g.audio.sfx(Sfx.ERROR); say("MAC: That's ${gd.price} bolts. Your pockets say no."); continue }
            yield(PushLayer { s -> shop.draw(g, s) })
            val yes = yesNo("Fit the ${gd.name} to ${r.name} for ${gd.price} bolts?")
            yield(PopLayer())
            if (!yes) continue
            p.bolts -= gd.price
            val oldMax = r.maxHp
            r.fit(gd)
            r.hp += r.maxHp - oldMax
            g.audio.sfx(Sfx.UP)
            say("Bzzt, clunk... ${r.name} now has a ${gd.name}! It learned ${gd.move.name}.")
        }
    }
}

/** Flashes between the old and new body. */
class EvolveStep(val r: Robot, val from: Int) : Step() {
    private var n = 0
    override fun begin(g: Game) { n = 0; g.audio.sfx(Sfx.UP) }
    override fun update(g: Game) { n++; if (n % 20 == 0 && n < 120) g.audio.sfx(Sfx.CLICK); if (n >= 150) done = true }
    override fun draw(g: Game, s: Gfx) {
        s.rect(0, 0, 160, 144, Pal.NAVY)
        val mark = if (n < 120 && (n / maxOf(2, 12 - n / 12)) % 2 == 0) from else r.mark
        val b = Art.robot(r.species, mark)
        if (n in 90 until 130) s.imageScaledTinted(b, 40, 30, 80, 80, Pal.WHITE) else s.imageScaled(b, 40, 30, 80, 80)
        if (n >= 130) s.textCentre("${r.name}!", 80, 120, Pal.WHITE)
    }
}

suspend fun SequenceScope<Step>.evolveMenu(g: Game) {
    val p = g.player
    say("MAC: Bring me a V2 KIT and a level 12 robot and I'll build it a shiny new body. V3 needs a V3 KIT and level 22. Kits are in the Shop.")
    val t = pickTeam(g, "REBUILD WHICH ROBOT?", true)
    if (t < 0) return
    val r = p.team[t]
    if (r.mark >= 3) { say("MAC: ${r.name} is already V3. That's the top model!"); return }
    val kit = if (r.mark == 1) Item.V2KIT else Item.V3KIT
    val need = if (r.mark == 1) 12 else 22
    if (r.level < need) { say("MAC: ${r.name} needs to be level $need first. It's only level ${r.level}."); return }
    if (p.bag[kit.ordinal] <= 0) { g.audio.sfx(Sfx.ERROR); say("MAC: You'll need a ${kit.label}. The Shop sells them for ${kit.price} bolts."); return }
    if (!yesNo("Use a ${kit.label} to rebuild ${r.name} as V${r.mark + 1}?")) return
    p.bag[kit.ordinal]--
    val from = r.mark
    val oldMax = r.maxHp
    val oldName = r.name
    r.mark++
    r.hp += r.maxHp - oldMax
    say("Whirr... clank... BZZZT!")
    fadeOut()
    yield(PushLayer { s -> s.rect(0, 0, 160, 144, Pal.NAVY) })
    fadeIn()
    yield(EvolveStep(r, from))
    yield(PushLayer { s -> s.rect(0, 0, 160, 144, Pal.NAVY); s.imageScaled(Art.robot(r.species, r.mark), 40, 30, 80, 80) })
    jingle(Song.LEVEL)
    say("$oldName became ${r.name}! All its stats went up." + if (r.mark == 3) " It also has room for one more gadget." else "")
    yield(PopLayer())
    fadeOut()
    yield(PopLayer())
    fadeIn()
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
