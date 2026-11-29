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
        Triple("arena_rivet", 4, 5), Triple("arena_spark", 4, 5), Triple("arena_ember", 4, 5)
    )
}

/** Returns true if the whole menu should close (after jumping to another place). */
suspend fun SequenceScope<Step>.devMenu(g: Game): Boolean {
    val p = g.player
    while (true) {
        val labels = listOf(
            "LEVEL UP ROBOT", "MAX UPGRADES", "REPAIR ALL", "+1000 BOLTS", "+10 OF EVERY ITEM",
            "GET ANY ROBOT", "GET 2 OF EVERY PART", "GO TO A PLACE", "SKIP TO A STAGE",
            "WILD ROBOTS: " + if (g.noWild) "OFF" else "ON",
            "DEV MODE OFF", "BACK"
        )
        val pk = Picker("DEV MODE", { labels.size }, rowH = 11, header = 17) { s, i, x, y, _ -> s.text(labels[i], x, y + 2) }
        when (pick(pk)) {
            0 -> {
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
            1 -> {
                val t = pickTeam(g, "MAX UPGRADES FOR WHO?", true)
                if (t < 0) continue
                val r = p.team[t]
                val oldMax = r.maxHp
                for (i in 0 until 4) r.upgrades[i] = 5
                r.hp += r.maxHp - oldMax
                g.audio.sfx(Sfx.UP)
                say("${r.name} has every upgrade fitted. Shiny!")
            }
            2 -> { p.healAll(); p.dock.forEach { it.heal() }; g.audio.sfx(Sfx.HEAL); say("Everyone is fully repaired.") }
            3 -> { p.bolts += 1000; g.audio.sfx(Sfx.CLICK); say("You now have ${p.bolts} bolts.") }
            4 -> { for (it in Item.values()) p.bag[it.ordinal] += 10; g.audio.sfx(Sfx.CLICK); say("10 of every item added.") }
            5 -> {
                val list = Dex.all
                val dex = Picker("GET WHICH ROBOT?", { list.size }, rowH = 12, header = 17) { s, i, x, y, _ ->
                    s.image(Art.typeIcon(list[i].type), x, y + 1)
                    s.text(list[i].name, x + 12, y + 2)
                    s.text(list[i].wclass.label.take(1), x + 120, y + 2, Pal.DARKGREY)
                }
                val i = pick(dex)
                if (i < 0) continue
                val lv = (p.team.maxOfOrNull { it.level } ?: 5).coerceAtLeast(5)
                val r = Robot(list[i], lv)
                val inTeam = p.add(r)
                g.audio.sfx(Sfx.SELECT)
                say("${r.name} (L$lv) ${if (inTeam) "joined your team" else "went to the Robot Dock"}.")
            }
            6 -> {
                for (sp in Dex.all) if (!sp.legendary) for (sl in PartSlot.values()) repeat(2) { p.addPart(sp.id, sl) }
                g.audio.sfx(Sfx.CLICK); say("2 of every robot part added. Visit the Custom Lab in Sparkton.")
            }
            7 -> {
                val spots = DevSpots.SPOTS
                val pl = Picker("GO WHERE?", { spots.size }, rowH = 11, header = 17) { s, i, x, y, _ ->
                    s.text(Maps.NAMES[spots[i].first] ?: spots[i].first, x, y + 2)
                }
                val i = pick(pl)
                if (i < 0) continue
                val (m, x, y) = spots[i]
                fadeOut()
                act { it.world.enter(m, x, y, 0) }
                fadeIn()
                return true
            }
            8 -> {
                val a = ask("Skip to which stage? Earlier tasks and bosses count as done.", "STAGE 2", "STAGE 3", "THE END", "CANCEL")
                if (a == 3) continue
                val flags = mutableListOf("met_prof", "starter", "gear_1", "gear_2", "gear_3", "got_gear_1", "got_gear_2", "got_gear_3",
                    "gate1", "beat_flint", "badge_1", "beat_grunt1", "rival_1", "rival_2", "beat_raid2")
                if (a >= 1) flags += listOf("woods_mo", "woods_jo", "woods_lu", "beat_mo", "beat_jo", "beat_lu", "gate2", "beat_juniper", "badge_2", "rival_3", "rival_4", "beat_vex")
                if (a >= 2) flags += listOf("cell_1", "cell_2", "cell_3", "got_cell_1", "got_cell_2", "got_cell_3", "gate3",
                    "beat_zed", "beat_kay", "beat_baron", "badge_3", "champion", "beat_grunt3", "rival_5")
                p.flags.addAll(flags)
                if (p.team.isEmpty()) p.add(Robot(Dex.get(Dex.ZIPPIT), 5))
                g.audio.sfx(Sfx.UP)
                say("Done! Use GO TO A PLACE to jump ahead.")
            }
            9 -> { g.noWild = !g.noWild; say(if (g.noWild) "Wild robots won't appear now." else "Wild robots are back.") }
            10 -> { g.devMode = false; g.saveSettings(); say("Dev mode is off. Tap the bottom of the title screen 7 times to turn it back on."); return false }
            else -> return false
        }
    }
}
