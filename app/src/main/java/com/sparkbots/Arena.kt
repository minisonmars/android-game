package com.sparkbots

/**
 * Arenas: one in each town. Beat five trainers in a row (no repairs in between) to win a prize.
 * The ladder can be run again and again. Opponents grow with your team, so it stays a challenge.
 */
object Rematch {
    val LINES = listOf(
        "You again! My robots have been training. Mostly napping, but napping HARD.",
        "Rematch! I've polished every bolt. Twice.",
        "I've been thinking about our last battle. And crying a bit. Rematch?",
        "My robots did push-ups all week. Robot push-ups. Very clanky.",
        "Back for more? Good, because I've got a NEW plan. It's the old plan, but louder."
    )
    val WIN = listOf("Beaten again! I need a new hobby. Maybe knitting.", "How do you keep DOING that?",
        "Okay, okay. Next time for sure. Probably. Maybe.")
}

private class Rung(val name: String, val outfit: Art.Outfit, val hello: String, val lose: String)

private object Ladders {
    val NAMES = listOf("ROOKIE", "CHALLENGER", "ACE", "MASTER")
    val TIER = listOf(
        listOf(
            Rung("ROOKIE RAY", Outfits.KID, "First fight of the ladder! I'm the warm-up. Literally, I'm quite warm.", "Warm-up over!"),
            Rung("CADET LIZ", Outfits.GIRL, "My robot has a cape. It doesn't do anything. It's just cool.", "The cape didn't help."),
            Rung("BOLT BOY BEN", Outfits.MAN, "They call me BOLT BOY. Mostly my nan does.", "Nan will still be proud."),
            Rung("SPARKY SUE", Outfits.LADY, "Two down? Lucky! Luck runs out, you know.", "Mine ran out first."),
            Rung("RIVET CHAMP ROD", Outfits.MECH, "I'm the Rivet Arena champ! Five years running. Well, walking.", "A new champ! Take your prize!")
        ),
        listOf(
            Rung("TRAINER TESS", Outfits.GIRL, "Welcome to the Sparkton ladder. It's taller than it looks.", "Watch your step on the next rung!"),
            Rung("GADGET GARY", Outfits.TINKER, "My robots have extra bits. Some of them are even useful!", "Not useful enough."),
            Rung("COOL KAI", Outfits.SKIER, "I'm so cool I keep my robots in the fridge.", "Defrosted."),
            Rung("LOUD LOLA", Outfits.DJ, "I'M NOT SHOUTING, THIS IS JUST MY VOICE!", "okay i'll be quiet now"),
            Rung("SPARKTON CHAMP VIV", Outfits.CLERK, "You've climbed all the way up. Impressive! Now climb past me.", "Brilliant battling! The prize is yours.")
        ),
        listOf(
            Rung("ACE ARLO", Outfits.WELDER, "The Emberton ladder is the hardest in the land. No pressure!", "Okay, some pressure."),
            Rung("ACE NINA", Outfits.RANGER, "My robots trained on the hottest rocks in the ridge.", "Toasted."),
            Rung("ACE OTTO", Outfits.HIKER, "I've never lost here. Well, once. Twice. Lots.", "Lots plus one."),
            Rung("ACE PIA", Outfits.GUARD, "One more after me. If you get past me. Which you won't.", "...Which you did."),
            Rung("GRAND CHAMP GRIT", Outfits.FLINT, "The top of the ladder! Only the best get this far.", "You're the real deal. Here's your prize!")
        ),
        listOf(
            Rung("MASTER MO", Outfits3.SAILOR, "Welcome to the MASTER ladder. Every trainer here has sailed the seven seas. Well, the one sea.", "Shipwrecked!"),
            Rung("MASTER DOT", Outfits3.SURFER, "I battle like I surf. Badly at first, then brilliantly!", "Still in the 'badly' bit."),
            Rung("MASTER REX", Outfits.WELDER, "My robots have every gadget going. Even a cup holder.", "The cup holder didn't help."),
            Rung("MASTER JUNE", Outfits3.LIFEGUARD, "Nobody's got past me this week. Well, nobody's tried.", "Okay, someone has now."),
            Rung("ARENA LEGEND LUX", Outfits3.MARLA, "You made it to the very top of the toughest ladder in Voltaria. Let's make it a battle to remember!", "A new ARENA LEGEND! The prize is yours!")
        )
    )
    val POOL = listOf(
        listOf(Dex.ZIPPIT, Dex.EMBERBUG, Dex.CHIRPO, Dex.FLURRIX, Dex.GEARPUP, Dex.MAGNIX, Dex.BLEEPDOME, Dex.DUSTDISC, Dex.COMPACTO, Dex.SKITTLEG, Dex.COPTOPS),
        listOf(Dex.ZIPPIT, Dex.EMBERBUG, Dex.CHIRPO, Dex.FLURRIX, Dex.GEARPUP, Dex.MAGNIX, Dex.VOLTBACK, Dex.FROSTJAW, Dex.IRONHULK,
            Dex.ROBOROVER, Dex.PROTOCOG, Dex.SCREENIE, Dex.PUNCHTRON, Dex.SIRENIX, Dex.SUBMARIX, Dex.MOONROVER, Dex.WINGLET),
        listOf(Dex.GEARPUP, Dex.MAGNIX, Dex.VOLTBACK, Dex.FROSTJAW, Dex.IRONHULK, Dex.FURNOX, Dex.BOOMBLOX, Dex.LODESTOMP,
            Dex.WHEELWARP, Dex.BIGBOLT, Dex.GLACIOMECH, Dex.VALKYRIX, Dex.DIGDOZER, Dex.LOCOMOTO, Dex.TANKTON, Dex.BLASTOFF),
        listOf(Dex.PINCHER, Dex.BUOYBOT, Dex.ANCHORON, Dex.VINEVOLT, Dex.TOTEMATIC, Dex.PARROTRON, Dex.SCRAPJAW, Dex.RUSTWING,
            Dex.VALKYRIX, Dex.GLACIOMECH, Dex.TANKTON, Dex.WHEELWARP, Dex.SUBMARIX, Dex.LODESTOMP, Dex.FURNOX, Dex.WINGLET)
    )
    val BASE = listOf(7, 13, 19, 26)
    val SIZES = listOf(listOf(1, 2, 2, 2, 3), listOf(2, 2, 3, 3, 4), listOf(3, 3, 3, 4, 4), listOf(3, 4, 4, 4, 5))

    /** Builds one opponent's team. Later rungs are stronger, and the champion's robots carry gadgets. */
    fun team(tier: Int, rung: Int, top: Int): List<Robot> {
        val lv = maxOf(BASE[tier - 1] + rung, top - 2 + rung / 2).coerceAtMost(Robot.MAX_LEVEL)
        val pool = POOL[tier - 1].shuffled()
        return (0 until SIZES[tier - 1][rung]).map { k ->
            val r = Robot(Dex.get(pool[k % pool.size]), if (k == SIZES[tier - 1][rung] - 1) lv + 1 else lv)
            if (tier >= 2 && rung >= 3) {
                val gad = Gadgets.all.filter { it.tier <= tier && r.canCarry(it) }.random()
                if (r.gear.size < r.slots) r.fit(gad)
            }
            if (tier >= 3 && rung == 4 && r.level >= 22) r.mark = 2
            r.heal()
            r
        }
    }
}

fun MB.arena(tier: Int) {
    val name = Ladders.NAMES[tier - 1]
    npc("host", 4, 2, Art.Outfit(Pal.GOLD, Pal.RED, Pal.INK)) {
        val wins = p.count("arenawin_${tier}_")
        val first = !p.has("arena_$tier")
        say("HOST HAL: Welcome to the $name LADDER! Beat five trainers in a row and the prize is yours.",
            "HOST HAL: No repairs between battles, but you can stop after any win." + if (wins > 0) " You've won here $wins time${if (wins > 1) "s" else ""}!" else "")
        if (p.team.none { it.hp > 0 }) { say("HOST HAL: Your robots need a repair first. Pop to the Repair Bay!"); return@npc }
        if (!yesNo("Climb the $name LADDER?")) { say("HOST HAL: Come back when you're ready!"); return@npc }
        val rungs = Ladders.TIER[tier - 1]
        for ((i, r) in rungs.withIndex()) {
            val top = p.team.maxOfOrNull { it.level } ?: 5
            say("HOST HAL: Battle ${i + 1} of 5! Up next: ${r.name}!", "${r.name}: ${r.hello}")
            if (i == 4) say("HOST HAL: The champion battles 2-ON-2! Two of your robots at once!")
            val won = fightRobots(g, BattleKind.TRAINER, r.name, r.outfit, Ladders.team(tier, i, top), r.lose,
                40 * tier + i * 20 * tier, Scene.TOWN, doubles = i == 4)
            if (!won) return@npc
            if (i < rungs.size - 1) {
                val left = p.team.count { it.hp > 0 }
                val keep = ask("HOST HAL: ${i + 1} down, ${4 - i} to go! $left robot${if (left != 1) "s" else ""} still standing.",
                    "KEEP GOING", "STOP HERE")
                if (keep != 0) { say("HOST HAL: Good battling! Come back and try again any time."); return@npc }
            }
        }
        jingle(Song.BADGE)
        val bonus = 300 * tier
        act { it.player.bolts += bonus; it.player.set("arenawin_${tier}_${it.player.count("arenawin_${tier}_")}") }
        if (first) {
            val prize = when (tier) { 1 -> Item.V2KIT; 2 -> Item.V3KIT; 3 -> Item.SUPERCHIP; else -> Item.V3KIT }
            val qty = when (tier) { 3 -> 5; 4 -> 3; else -> 1 }
            act { it.player.set("arena_$tier"); it.player.bag[prize.ordinal] += qty }
            say("HOST HAL: A new $name CHAMPION! Here's $bonus bolts, plus a special first-time prize.",
                "You got ${if (qty > 1) "$qty ${prize.label}S" else "a ${prize.label}"}!")
        } else say("HOST HAL: Champion again! Here's $bonus bolts.")
        act { it.autosave() }
    }
    talker("fan1", 1, 4, Outfits.KID, "I come here every day to cheer. I don't know who for. EVERYONE!", wander = true)
    talker("fan2", 8, 4, Outfits.LADY, "The ladder trainers get tougher as your robots get stronger. Sneaky!")
}
