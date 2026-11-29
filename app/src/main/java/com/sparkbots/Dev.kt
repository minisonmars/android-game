package com.sparkbots

/**
 * Dev / cheat mode for testing. Switch it on by tapping the bottom line of the title screen
 * 7 times; it then shows as DEV MODE in the in-game MENU.
 */
object DevSpots {
    /** Safe places to arrive on each map. */
    val SPOTS = listOf(
        Triple("home", 7, 2), Triple("lab", 4, 6), Triple("rivet", 10, 7), Triple("route1", 10, 27),
        Triple("hills", 10, 29), Triple("sparkton", 9, 12), Triple("customlab", 4, 5), Triple("route2", 2, 9), Triple("cave", 6, 9),
        Triple("pass", 2, 7), Triple("emberton", 9, 12), Triple("flats", 10, 29), Triple("ridge", 9, 27), Triple("tower", 5, 10),
        Triple("arena_rivet", 4, 5), Triple("arena_spark", 4, 5), Triple("arena_ember", 4, 5),
        Triple("shore", 2, 6), Triple("port", 9, 9), Triple("arena_port", 4, 5), Triple("isle", 9, 11), Triple("jungle", 9, 27),
        Triple("ruins", 8, 18), Triple("rock", 9, 9), Triple("fortress", 9, 19), Triple("hall", 5, 9)
    )
    /** Where each list's cursor was, so it stays put after you pick something. */
    var menuCursor = 0
    var robotCursor = 0
    var placeCursor = 0
    var gadgetCursor = 0
}

/** Returns true if the whole menu should close (after jumping to another place). */
suspend fun SequenceScope<Step>.devMenu(g: Game): Boolean {
    val p = g.player
    var labels = listOf<String>()
    val pk = Picker("DEV MODE", { labels.size }, rowH = 11, header = 17) { s, i, x, y, _ -> s.text(labels[i], x, y + 2) }
    while (true) {
        labels = listOf(
            "LEVEL UP ROBOT", "MAX UPGRADES", "SET V1 / V2 / V3", "FIT A GADGET", "REMOVE GADGETS", "REPAIR ALL", "+1000 BOLTS",
            "+10 OF EVERY ITEM", "GET ANY ROBOT", "GET 2 OF EVERY PART", "GO TO A PLACE", "SKIP TO A STAGE",
            "WILD ROBOTS: " + if (g.noWild) "OFF" else "ON",
            "DEV MODE OFF", "BACK"
        )
        pk.cursor = DevSpots.menuCursor
        val choice = pick(pk)
        DevSpots.menuCursor = pk.cursor
        when (labels.getOrNull(choice)) {
            "LEVEL UP ROBOT" -> {
                val t = pickTeam(g, "LEVEL UP WHO?", true)
                if (t < 0) continue
                val r = p.team[t]
                val a = ask("Level up ${r.name} (L${r.level}) by how much?", "+1", "+5", "+10", "CANCEL")
                val add = listOf(1, 5, 10, 0)[a]
                if (add == 0) continue
                var learned = 0
                repeat(add) {
                    if (r.level < Robot.MAX_LEVEL) {
                        val oldMax = r.maxHp
                        r.level++
                        r.hp += r.maxHp - oldMax
                        for (m in r.movesAt(r.level)) if (r.learn(m)) learned++
                    }
                }
                r.xp = Robot.xpFor(r.level)
                g.audio.sfx(Sfx.UP)
                say("${r.name} is now level ${r.level}." + if (learned > 0) " It learned $learned new move${if (learned > 1) "s" else ""}." else "")
            }
            "SET V1 / V2 / V3" -> {
                val t = pickTeam(g, "REBUILD WHO?", true)
                if (t < 0) continue
                val r = p.team[t]
                val a = ask("Make ${r.species.name} which version?", "V1", "V2", "V3", "CANCEL")
                if (a == 3) continue
                val oldMax = r.maxHp
                r.mark = a + 1
                r.hp = (r.hp + r.maxHp - oldMax).coerceIn(1, r.maxHp)
                g.audio.sfx(Sfx.UP)
                say("${r.species.name} is now ${if (a == 0) "the plain V1" else "V${a + 1}"}.")
            }
            "FIT A GADGET" -> {
                val t = pickTeam(g, "FIT A GADGET TO WHO?", true)
                if (t < 0) continue
                val r = p.team[t]
                val list = Gadgets.all
                val gp = Picker("FIT WHICH GADGET?", { list.size }, rowH = 12, header = 17) { s, i, x, y, _ ->
                    s.image(Art.gadgetIcon(list[i].icon), x, y + 1)
                    s.text(list[i].name, x + 13, y + 2, if (r.canCarry(list[i])) Pal.INK else Pal.GREY)
                    s.textRight(if (list[i].small) "SMALL" else "BIG", 152, y + 2, Pal.DARKGREY)
                }
                gp.cursor = DevSpots.gadgetCursor
                val i = pick(gp)
                DevSpots.gadgetCursor = gp.cursor
                if (i < 0) continue
                val gd = list[i]
                if (!r.canCarry(gd)) { say("${gd.name} is too big for a LIGHT robot."); continue }
                if (r.gear.any { it.first.id == gd.id }) { say("${r.name} already has one."); continue }
                if (r.gear.size >= r.slots) {
                    val old = r.gear.removeAt(0).first
                    say("${r.name} has no free slot, so the ${old.name} came off.")
                }
                val oldMax = r.maxHp
                r.fit(gd)
                r.hp = (r.hp + r.maxHp - oldMax).coerceIn(1, r.maxHp)
                g.audio.sfx(Sfx.UP)
                say("${r.name} now has a ${gd.name}.")
            }
            "REMOVE GADGETS" -> {
                val t = pickTeam(g, "REMOVE GADGETS FROM WHO?", true)
                if (t < 0) continue
                val r = p.team[t]
                r.gear.clear(); r.hp = r.hp.coerceAtMost(r.maxHp)
                g.audio.sfx(Sfx.CLICK)
                say("${r.name}'s gadgets are off.")
            }
            "MAX UPGRADES" -> {
                val t = pickTeam(g, "MAX UPGRADES FOR WHO?", true)
                if (t < 0) continue
                val r = p.team[t]
                val oldMax = r.maxHp
                for (i in 0 until 4) r.upgrades[i] = 5
                r.hp += r.maxHp - oldMax
                g.audio.sfx(Sfx.UP)
                say("${r.name} has every upgrade fitted. Shiny!")
            }
            "REPAIR ALL" -> { p.healAll(); p.dock.forEach { it.heal() }; g.audio.sfx(Sfx.HEAL); say("Everyone is fully repaired.") }
            "+1000 BOLTS" -> { p.bolts += 1000; g.audio.sfx(Sfx.CLICK); say("You now have ${p.bolts} bolts.") }
            "+10 OF EVERY ITEM" -> { for (it in Item.values()) p.bag[it.ordinal] += 10; g.audio.sfx(Sfx.CLICK); say("10 of every item added.") }
            "GET ANY ROBOT" -> {
                val list = Dex.all
                val dex = Picker("GET WHICH ROBOT?", { list.size }, rowH = 12, header = 17) { s, i, x, y, _ ->
                    s.image(Art.typeIcon(list[i].type), x, y + 1)
                    s.text(list[i].name, x + 12, y + 2)
                    s.text(list[i].wclass.label.take(1), x + 120, y + 2, Pal.DARKGREY)
                }
                dex.cursor = DevSpots.robotCursor
                val i = pick(dex)
                DevSpots.robotCursor = dex.cursor
                if (i < 0) continue
                val lv = (p.team.maxOfOrNull { it.level } ?: 5).coerceAtLeast(5)
                val r = Robot(list[i], lv)
                val inTeam = p.add(r)
                g.audio.sfx(Sfx.SELECT)
                say("${r.name} (L$lv) ${if (inTeam) "joined your team" else "went to the Robot Dock"}.")
            }
            "GET 2 OF EVERY PART" -> {
                for (sp in Dex.all) if (!sp.legendary) for (sl in PartSlot.values()) repeat(2) { p.addPart(sp.id, sl) }
                g.audio.sfx(Sfx.CLICK); say("2 of every robot part added. Visit the Custom Lab in Sparkton.")
            }
            "GO TO A PLACE" -> {
                val spots = DevSpots.SPOTS
                val pl = Picker("GO WHERE?", { spots.size }, rowH = 11, header = 17) { s, i, x, y, _ ->
                    s.text(Maps.NAMES[spots[i].first] ?: spots[i].first, x, y + 2)
                }
                pl.cursor = DevSpots.placeCursor
                val i = pick(pl)
                DevSpots.placeCursor = pl.cursor
                if (i < 0) continue
                val (m, x, y) = spots[i]
                fadeOut()
                act { it.world.enter(m, x, y, 0) }
                fadeIn()
                return true
            }
            "SKIP TO A STAGE" -> {
                val a = ask("Skip to which stage? Earlier tasks and bosses count as done.", "STAGE 2", "STAGE 3", "STAGE 4", "STAGE 5", "STAGE 6", "CANCEL")
                if (a == 5) continue
                val flags = mutableListOf("met_prof", "starter", "gear_1", "gear_2", "gear_3", "got_gear_1", "got_gear_2", "got_gear_3",
                    "gate1", "beat_flint", "badge_1", "beat_grunt1", "rival_1", "rival_2", "beat_raid2")
                if (a >= 1) flags += listOf("woods_mo", "woods_jo", "woods_lu", "beat_mo", "beat_jo", "beat_lu", "gate2", "beat_juniper", "badge_2", "rival_3", "rival_4", "beat_vex")
                if (a >= 2) flags += listOf("cell_1", "cell_2", "cell_3", "got_cell_1", "got_cell_2", "got_cell_3", "gate3",
                    "beat_zed", "beat_kay", "beat_baron", "badge_3", "champion", "beat_grunt3", "rival_5")
                if (a >= 3) flags += listOf("beat_look1", "beat_pr1", "beat_pr2", "beat_bosun", "beat_marla", "badge_4")
                if (a >= 4) flags += listOf("ruins_gate", "quiz_ok", "beat_jgrunt", "beat_fuse", "badge_5", "compass")
                p.flags.addAll(flags)
                if (p.team.isEmpty()) p.add(Robot(Dex.get(Dex.ZIPPIT), 5))
                g.audio.sfx(Sfx.UP)
                say("Done! Use GO TO A PLACE to jump ahead.")
            }
            labels[12] -> { g.noWild = !g.noWild; say(if (g.noWild) "Wild robots won't appear now." else "Wild robots are back.") }
            "DEV MODE OFF" -> { g.devMode = false; g.saveSettings(); say("Dev mode is off. Tap the bottom of the title screen 7 times to turn it back on."); return false }
            else -> return false
        }
    }
}
