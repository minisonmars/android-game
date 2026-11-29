package com.sparkbots

/**
 * Stages 4 to 6: the coast, the islands and the Rust Raiders' fortress.
 *
 * Extra map letters: j wooden jetty  u dune grass (wild robots)  F palm tree  O boat  i crate
 * J jungle tree  g jungle grass (wild robots)  t old stone floor  x old stone wall  y stone lever
 * N rusty metal wall  l rusty metal floor
 */
object Outfits3 {
    val SURFER = Art.Outfit(Pal.SKY, Pal.YELLOW, Pal.GOLD, Pal.ORANGE)
    val SAILOR = Art.Outfit(Pal.WHITE, Pal.BLUE, Pal.BROWN, Pal.NAVY)
    val MARLA = Art.Outfit(Pal.NAVY, Pal.WHITE, Pal.RED, Pal.NAVY)
    val FISHER = Art.Outfit(Pal.YELLOW, Pal.YELLOW, Pal.DARKGREY, Pal.DARKGREEN)
    val LIFEGUARD = Art.Outfit(Pal.RED, Pal.RED, Pal.GOLD, Pal.YELLOW)
    val EXPLORER = Art.Outfit(Pal.TAN, Pal.TAN, Pal.BROWN, Pal.BROWN)
    val FUSE = Art.Outfit(Pal.LIME, Pal.WHITE, Pal.WHITE, Pal.PURPLE)
    val GRIMWRENCH = Art.Outfit(Pal.INK, Pal.DARKRED, Pal.ORANGE, Pal.INK)
    val BOSUN = Art.Outfit(Pal.ORANGE, Pal.DARKGREY, Pal.INK, Pal.BROWN)
}

/** The lever puzzle in the Clockwork Ruins. */
object RuinsPuzzle {
    val LEVERS = listOf(Triple(2, 14, "SUN"), Triple(5, 16, "GEAR"), Triple(10, 16, "STAR"), Triple(13, 14, "MOON"))
    val ORDER = listOf("SUN", "GEAR", "STAR", "MOON")
    var step = 0
}

/** Questions the stone guardian asks. Answers are mostly things people tell you on your travels. */
private class Question(val q: String, val opts: List<String>, val right: Int)

private val QUIZ = listOf(
    Question("What woke up the very first Sparkbots?", listOf("THE GREAT SPARK", "A BIG MAGNET", "A CUP OF TEA"), 0),
    Question("HEAT beats FROST and which other type?", listOf("MAGNET", "SPARK", "SONIC"), 1),
    Question("Who paid for Baron Volt's tower?", listOf("PROF WREN", "MEDIC MAY", "GRIMWRENCH"), 2),
    Question("Which robots never dodge, but hit the hardest?", listOf("LIGHT", "MIDDLE", "HEAVY"), 2),
    Question("Where do you repair your robots for free?", listOf("REPAIR BAY", "THE ARENA", "THE BEACH"), 0),
    Question("SONIC beats HEAT and which other type?", listOf("FROST", "IMPACT", "SPARK"), 0),
    Question("What does a LINK CHIP do?", listOf("MAKES FRIENDS", "MAKES TOAST", "MAKES RAIN"), 0)
)

/** A little picture of the boat crossing the sea. */
class Voyage(val to: String) : Step() {
    private var n = 0
    override fun begin(g: Game) { n = 0; g.fade = 0f; g.audio.sfx(Sfx.DOOR) }
    override fun update(g: Game) { n++; if (n > 150 || (n > 40 && (g.input.pressed(Btn.A) || g.tapAt(0, 0, 160, 144)))) done = true }
    override fun draw(g: Game, s: Gfx) {
        s.clear(Pal.SKY)
        s.rect(0, 70, 160, 74, Pal.BLUE)
        for (k in 0 until 7) {
            val y = 76 + k * 10
            val off = (n * (1 + k % 2) + k * 23) % 40
            for (x in -40 until 160 step 40) s.rect(x + off, y, 10, 1, Pal.SKY)
        }
        s.rect(20, 24, 18, 6, Pal.WHITE); s.rect(26, 20, 10, 4, Pal.WHITE)
        s.rect(112, 34, 22, 6, Pal.WHITE); s.rect(118, 30, 10, 4, Pal.WHITE)
        val bx = 10 + n * 110 / 150
        val bob = if ((n / 10) % 2 == 0) 0 else 1
        s.rect(bx + 14, 40 + bob, 2, 24, Pal.BROWN)
        s.rect(bx + 16, 42 + bob, 14, 16, Pal.WHITE)
        s.rect(bx + 16, 42 + bob, 14, 3, Pal.RED)
        s.rect(bx, 64 + bob, 38, 8, Pal.INK)
        s.rect(bx + 2, 64 + bob, 34, 6, Pal.BROWN)
        s.rect(bx + 2, 64 + bob, 34, 2, Pal.WHITE)
        s.image(Art.person(Art.HERO, 3, 0), bx + 2, 49 + bob)
        s.box(0, 112, 160, 32)
        s.textCentre("SAILING TO", 80, 118, Pal.DARKGREY)
        s.textCentre(to, 80, 129, Pal.NAVY)
    }
}

/** Sails to another map, with a little boat scene on the way. */
suspend fun SequenceScope<Step>.sail(to: String, x: Int, y: Int) {
    fadeOut()
    yield(Voyage(Maps.NAMES[to] ?: to))
    act { it.world.enter(to, x, y, 1) }
    fadeIn()
}

object Stages {
    val NAMES = mapOf(
        "shore" to "SALTSPRAY SHORE", "port" to "PORT COGWELL", "bay_port" to "REPAIR BAY", "arena_port" to "PORT ARENA",
        "isle" to "SPROCKET ISLE", "bay_isle" to "REPAIR BAY", "jungle" to "RUSTLEAF JUNGLE", "ruins" to "CLOCKWORK RUINS",
        "rock" to "RUST ROCK", "fortress" to "RUST FORTRESS", "hall" to "GRIMWRENCH'S HALL"
    )
    val INDOOR = setOf("bay_port", "bay_isle", "arena_port", "fortress", "hall")

    fun song(id: String): Song? = when (id) {
        "port", "isle", "bay_port", "bay_isle", "arena_port" -> Song.TOWN
        "shore", "jungle", "rock" -> Song.ROUTE
        "ruins", "fortress", "hall" -> Song.CAVE
        else -> null
    }

    fun scene(id: String): Scene? = when (id) {
        "shore", "port", "isle" -> Scene.BEACH
        "jungle", "ruins" -> Scene.JUNGLE
        "rock", "fortress", "hall" -> Scene.FORTRESS
        else -> null
    }

    /** Builds one of these maps. Returns false if [id] isn't one of them. */
    fun build(b: MB, id: String): Boolean {
        when (id) {
            "shore" -> b.shore()
            "port" -> b.port()
            "bay_port" -> { b.warp(4, 7, "port", 4, 5); b.warp(5, 7, "port", 5, 5); b.bayPeople("port", 4, 5) }
            "arena_port" -> { b.warp(4, 7, "port", 14, 5); b.warp(5, 7, "port", 15, 5); b.arena(4) }
            "isle" -> b.isle()
            "bay_isle" -> { b.warp(4, 7, "isle", 4, 5); b.warp(5, 7, "isle", 5, 5); b.bayPeople("isle", 4, 5) }
            "jungle" -> b.jungle()
            "ruins" -> b.ruins()
            "rock" -> b.rock()
            "fortress" -> b.fortress()
            "hall" -> b.hall()
            else -> return false
        }
        return true
    }

    val ROWS: Map<String, List<String>> = mapOf(
        "shore" to listOf(
            "FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF",
            "F*.......uuu......*...........*........F",
            "F..uuuuu.uuu....F.....uuuuu......F.....F",
            "F..uuuuu............F.uuuuu.F.......o..F",
            "FssuuuuussssFsssssssssuuuuussssssssssssF",
            "FsSssssssssssssssssssssssssssssssssssSsF",
            "========================================",
            "========================================",
            "FssssssssssssuuuuussssssssssssuuuuuusssF",
            "FsosssssFssssuuuuusFssssssFsssuuuuuusFsF",
            "FssssssssssssuuuuussssssosssssuuuuuusssF",
            "~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~",
            "~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~",
            "~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~"
        ),
        "port" to listOf(
            "TTTTTTTTTTTTTTTTTTTT",
            "T*........*.......*T",
            "T.QQQQQQ....AAAAAA.T",
            "T.QQQQQQ....AAAAAA.T",
            "T.#wDDw#....#wDDw#.T",
            "T*..==........==..*T",
            "T...==.S......==...T",
            "===================T",
            "=================i=T",
            "T.RRRR...==...UUUU.T",
            "T.RRRR..o==...UUUU.T",
            "T.#dw#...==.S.#wd#.T",
            "TissssssssssssssssiT",
            "~~~~~jj~~jj~~~jj~~~~",
            "~~~~~jj~~jj~~~jj~~~~",
            "~~~~~jj~~jj~~~jj~~~~",
            "~~~~OOOO~jj~~OOOO~~~",
            "~~~~~~~~~~~~~~~~~~~~"
        ),
        "isle" to listOf(
            "FFFFFFFFF==FFFFFFFFF",
            "F*.......==.......*F",
            "F.QQQQQQ.==.VVVVVV.F",
            "F.QQQQQQ.==.VVVVVV.F",
            "F.#wDDw#.==.#wdw#..F",
            "F...==...==........F",
            "F...==.*.==.*......F",
            "F.RRRR...==...UUUU.F",
            "F.RRRR...==...UUUU.F",
            "F.#dw#...==...#wd#.F",
            "FssssssssssSssssFssF",
            "FFsssssFssssssssssFF",
            "FssssssssssssFsssssF",
            "~~~~~~~~~jj~~~~~~~~~",
            "~~~~~~~~~jj~~~~~~~~~",
            "~~~~~~~~~jj~~~~~~~~~",
            "~~~~~~~OOOOOO~~~~~~~",
            "~~~~~~~~~~~~~~~~~~~~"
        ),
        "jungle" to listOf(
            "JJJJJJJJJ==JJJJJJJJJ",
            "J........==S.....J.J",
            "J.ggggg..==..ggggg.J",
            "J.ggggg.J==..ggggg.J",
            "J.ggggg..==..ggggg.J",
            "J.ggggg..==..ggggg.J",
            "J........==........J",
            "JJJJJJJ..==..JJJJJJJ",
            "J.o......==..JJJJJJJ",
            "J........==........J",
            "J.gggggg.==J....o..J",
            "J.gggggg.==.gggggg.J",
            "J.gggggg.==.gggggg.J",
            "J.gggggg.==.gggggg.J",
            "J........==.gggggg.J",
            "JJJJJJ...==........J",
            "J........==.....J..J",
            "J~~~~~~~~bb~~~~~~~~J",
            "J~~~~~~~~bb~~~~~~~~J",
            "J...J....==...JJJJJJ",
            "J......J.==........J",
            "J..ggggg.==..ggggg.J",
            "J..ggggg.==o.ggggg.J",
            "J..ggggg.==..ggggg.J",
            "J..ggggg.==..ggggg.J",
            "J........==..ggggg.J",
            "J..gggg..==........J",
            "J..gggg..==.J......J",
            "J.......S==........J",
            "JJJJJJJJJ==JJJJJJJJJ"
        ),
        "ruins" to listOf(
            "xxxxxxxxxxxxxxxx",
            "xKtxttttttttxtKx",
            "xttttttttttttttx",
            "xttxttttttttxttx",
            "xttttttttttttttx",
            "xttttttttttttttx",
            "xxxxxxxtxxxxxxxx",
            "xxxxxxttttxxxxxx",
            "xxxxxxttttxxxxxx",
            "xxxxxxttttxxxxxx",
            "xttttttttttttttx",
            "xttttttttttttttx",
            "xxxxxxxGGxxxxxxx",
            "xttttttttttttttx",
            "xtyttttttttttytx",
            "xttttttttttttttx",
            "xttttyttttyttttx",
            "xttttttStttttttx",
            "xttttttttttttttx",
            "xxxxxxxttxxxxxxx"
        ),
        "rock" to listOf(
            "BBBBBBBBBBBBBBBBBBBB",
            "BaaaNNNNNNNNNNNNaaaB",
            "BaaaNNNNNDDNNNNNaaaB",
            "BaaaaaaaallaaaaaaoaB",
            "BaoaaaaaallaaiaaaaaB",
            "BaaaaaaaallaaaaaaaaB",
            "BaaiiaaaallaaaaaaaaB",
            "BaaaaaaaallaaaaiiaaB",
            "Ba;;;;aaallaaa;;;;aB",
            "Ba;;;;iaajjaSa;;;;aB",
            "Ba;;;;aaajjaaaaaaoaB",
            "BaaaaaaaajjaaaaaaaaB",
            "~~~~~~~OOjjOO~~~~~~~",
            "~~~~~~~~~~~~~~~~~~~~",
            "~~~~~~~~~~~~~~~~~~~~",
            "~~~~~~~~~~~~~~~~~~~~"
        ),
        "fortress" to listOf(
            "NNNNNNNNNDNNNNNNNNNNN",
            "NlllNlllllllllllllNlN",
            "NlNNNlNNNNNNNNNlNlNlN",
            "NlllllNlllllllNlNlNlN",
            "NlNNNNNlNNNNNNNlNlNlN",
            "NlNlllllNlllllllNlllN",
            "NlNNNlNlNlNNNNNNNlNlN",
            "NlllllNlNlllllNlllllN",
            "NNNNNNNlNNNNNlNNNNNNN",
            "NlNlllNlNlllNlllllllN",
            "NlNlNlNlNNNlNNNNNNNlN",
            "NlNlNlNlllllllllllNlN",
            "NlNlNlNlNNNNNNNNNNNlN",
            "NlllNlllNlllNlllllllN",
            "NlNNNNNNNlNlNlNNNNNlN",
            "NlllNlllllNlllNlNlllN",
            "NlNlNlNNNNNNlNNlNlNNN",
            "NlNlNlNlllllllllNlNlN",
            "NlNlNlNNNlNlNNNlNlNlN",
            "NlllNlllllNlllNlllllN",
            "NNNNNNNNNeNNNNNNNNNNN"
        ),
        "hall" to listOf(
            "NNNNNNNNNNNN",
            "NNNNNNNNNNNN",
            "NKllllllllKN",
            "NllllrrllllN",
            "NllllllllllN",
            "NllillllillN",
            "NllillllillN",
            "NllillllillN",
            "NllillllillN",
            "NllllllllllN",
            "NllllllllllN",
            "NNNNNeeNNNNN"
        )
    )
}

// ---------- Stage 4: Saltspray Shore ----------

fun MB.shore() {
    warp(0, 6, "emberton", 18, 9); warp(0, 7, "emberton", 18, 10)
    warp(39, 6, "port", 1, 7); warp(39, 7, "port", 1, 8)
    enc(Dex.PINCHER, 20, 23, 22); enc(Dex.BUOYBOT, 20, 23, 16); enc(Dex.SUBMARIX, 20, 23, 14); enc(Dex.WINGLET, 20, 23, 10)
    enc(Dex.DUSTDISC, 20, 22, 10); enc(Dex.CHIRPO, 20, 22, 8); enc(Dex.MAGNIX, 21, 23, 8); enc(Dex.ANCHORON, 22, 24, 5)
    enc(Dex.COPTOPS, 20, 22, 7)
    sign(2, 5, "SALTSPRAY SHORE. EAST: PORT COGWELL.")
    sign(37, 5, "PORT COGWELL: Mind the seagulls. They steal bolts.")
    item("sh_super", 1, 4, Item.SUPERCHIP, 3)
    item("sh_big", 38, 1, Item.BIGKIT, 2)
    item("sh_jump", 14, 1, Item.JUMP, 2)
    item("sh_v3", 38, 10, Item.V3KIT, 1)
    m.npcs.add(Npc("item_anchor", 35, 9, isItem = true, visible = { it.onMission("anchor") && !it.has("got_anchor") }, script = {
        act { it.player.set("got_anchor") }
        jingle(Song.ITEM)
        say("You found FINN'S LUCKY ANCHOR, half buried in the dune grass!")
    }))
    trainer("surf", 10, 9, 0, Outfits3.SURFER, "SURFER SKY", listOf(Dex.SUBMARIX to 21, Dex.WINGLET to 21),
        "Surf's up! Well, it's a bit flat today. Battle's up instead!", "Wiped out. Totally tubular though.", 300)
    trainer("bella", 5, 9, 1, Outfits.GIRL, "BUILDER BELLA", listOf(Dex.COMPACTO to 21, Dex.PINCHER to 22),
        "Don't step on my sandcastle! It has a moat AND a car park.", "My castle survived. My robots didn't.", 290)
    trainer("angler", 22, 10, 0, Outfits3.FISHER, "ANGLER AL", listOf(Dex.BUOYBOT to 22, Dex.SUBMARIX to 22),
        "I've been fishing for robots all day. You'll do!", "The one that got away. That's you.", 310)
    trainer("sid", 33, 5, 2, Outfits3.SURFER, "SWIMMER SID", listOf(Dex.PINCHER to 22, Dex.FROSTJAW to 22, Dex.DUSTDISC to 22),
        "I swim a hundred lengths every morning. Of the paddling pool.", "I need a little lie down on my towel.", 320)
    trainer("guards", 28, 2, 0, Outfits3.LIFEGUARD, "LIFEGUARDS LEN AND LIN", listOf(Dex.BUOYBOT to 22, Dex.SIRENIX to 22, Dex.WINGLET to 23),
        "LEN: No running by the sea! LIN: Unless it's a robot battle! BOTH: 2-ON-2!", "LEN: You're a strong swimmer. LIN: And battler!", 420, doubles = true)
    trainer("look1", 36, 6, 2, Outfits2.RAIDER, "RAIDER LOOKOUTS", listOf(Dex.SCRAPJAW to 23, Dex.PINCHER to 22, Dex.MAGNIX to 23),
        "Nobody gets into Port Cogwell! The RUST RAIDERS run the docks now. It's 2-ON-2, so there!",
        "Run! Tell the BOSUN on the docks!", 380, rematch = false, doubles = true, visible = { !it.has("beat_look1") })
    npc("look2", 36, 7, Outfits2.RAIDER, visible = { !it.has("beat_look1") }) {
        say("RAIDER GRUNT: I'm the lookout's lookout. Talk to my partner.")
    }
}

// ---------- Stage 4: Port Cogwell ----------

fun MB.port() {
    warp(0, 7, "shore", 38, 6); warp(0, 8, "shore", 38, 7)
    warp(4, 4, "bay_port", 4, 6); warp(5, 4, "bay_port", 5, 6)
    warp(14, 4, "arena_port", 4, 6); warp(15, 4, "arena_port", 5, 6)
    sign(7, 6, "PORT COGWELL. Ships, shops and salty sea air.")
    sign(12, 11, "THE DOCKS. Ferries to SPROCKET ISLE (when the Raiders aren't in the way).")
    talker("pt1", 11, 8, Outfits.MAN, "The RUST RAIDERS came by sea last week. Now nobody can use the docks!",
        "They're loading stolen robots onto their ship. CAPTAIN MARLA is stuck at the end of the pier.", wander = true)
    talker("pt2", 3, 5, Outfits.KID, "The stripy tent is the PORT ARENA. Only the best trainers in Voltaria climb that ladder!", wander = true)
    talker("pt3", 16, 6, Outfits3.SAILOR, "Sailor's tip: SONIC robots love the sea air. Or maybe they just like shouting over the waves.")
    npc("finn", 7, 12, Outfits3.FISHER) {
        when {
            p.missionDone("anchor") -> say("FISHER FINN: With my lucky anchor back, I caught three fish today! Well, three boots. Still lucky!")
            p.has("got_anchor") -> {
                say("FISHER FINN: My LUCKY ANCHOR! You found it! I've had it since I was a boy.", "FISHER FINN: Here, these are for you.")
                give(Item.SUPERCHIP, 3)
                give(Item.BIGKIT, 2)
                finishMission("anchor")
            }
            p.onMission("anchor") -> say("FISHER FINN: I dropped it somewhere in the dune grass on Saltspray Shore. Right at the far end, near the port.")
            else -> {
                say("FISHER FINN: Oh, woe! I lost my LUCKY ANCHOR when the Raiders chased me along Saltspray Shore.",
                    "FISHER FINN: It's only a little silver one. Could you look for it?")
                startMission("anchor")
            }
        }
    }
    npc("keeper", 16, 12, Outfits.HIKER) {
        val spark = p.team.firstOrNull { it.species.type == PType.SPARK && it.level >= 24 }
        when {
            p.missionDone("lamp") -> say("KEEPER KIT: The lighthouse shines all night now. The ships say thank you. Well, they flash their lights.")
            p.onMission("lamp") && spark != null -> {
                say("KEEPER KIT: ${spark.name}! Could you give the lamp a little ZAP? ...", "FZZZT! The lighthouse lamp blazes into life!",
                    "KEEPER KIT: Wonderful! Here's your reward.")
                act { it.player.bolts += 1500 }
                say("You got 1500 bolts!")
                give(Item.V3KIT, 1)
                finishMission("lamp")
            }
            p.onMission("lamp") -> say("KEEPER KIT: I need a SPARK robot of level 24 or more. VOLTBACK, ZIPPIT, WINGLET... any of them!")
            else -> {
                say("KEEPER KIT: The Raiders pinched the lighthouse battery! Without it, the ships can't see the rocks at night.",
                    "KEEPER KIT: A strong SPARK robot could start the lamp up again. Level 24 or more should do it.")
                startMission("lamp")
            }
        }
    }
    // The Raiders on the piers
    trainer("pr1", 5, 14, 0, Outfits2.RAIDER, "RAIDER GRUNT", listOf(Dex.SCRAPJAW to 24, Dex.SUBMARIX to 24),
        "This pier is RAIDER property! Says so on this sign I made. With crayons.", Raiders.LOSE[1], 360,
        rematch = false, visible = { !it.has("beat_pr1") })
    trainer("pr2", 15, 14, 0, Outfits2.RAIDER, "RAIDER GRUNT", listOf(Dex.PINCHER to 24, Dex.FURNOX to 24, Dex.SCRAPJAW to 25),
        "We're loading robots onto the Raider ship. It's called the RUSTY BUCKET. Good name, eh?", Raiders.LOSE[2], 380,
        rematch = false, visible = { !it.has("beat_pr2") })
    trainer("bosun", 9, 14, 0, Outfits3.BOSUN, "RAIDER BOSUN BRASS", listOf(Dex.ANCHORON to 25, Dex.SCRAPJAW to 25, Dex.BUOYBOT to 25, Dex.IRONHULK to 26),
        "Ahoy, landlubber! I'm BOSUN BRASS. Me and my crewmate guard this pier for BOSS GRIMWRENCH. 2-ON-2, YARR!",
        "Abandon pier! Back to the ship, crew!", 600, rematch = false, doubles = true, visible = { !it.has("beat_bosun") }, onWin = {
            say("BOSUN BRASS: You haven't seen the last of us. The Boss's fortress is out at sea where nobody can find it!",
                "The Raiders jumped on their ship and sailed away. The stolen robots were left behind on the pier, and they all ran home!")
        })
    npc("bosun2", 10, 14, Outfits2.RAIDER, visible = { !it.has("beat_bosun") }) {
        say("RAIDER GRUNT: I'm the crewmate. I do the YARRs. YARR! Talk to the Bosun.")
    }
    // Captain Marla, the fourth boss
    npc("marla", 10, 16, Outfits3.MARLA, dir = 1, boss = true, visible = { !it.has("beat_marla") }) {
        val left = listOf("pr1", "pr2").count { !p.has("beat_$it") }
        if (left > 0) {
            say("CAPTAIN MARLA: Thank you for getting past the Bosun! But there are still $left Raider${if (left > 1) "s" else ""} on the other piers.",
                "CAPTAIN MARLA: Clear them all out, then come and see me.")
            return@npc
        }
        say("CAPTAIN MARLA: The docks are free! You've done what my whole crew couldn't.",
            "CAPTAIN MARLA: I'm the harbour master here, and I don't give the PORT BADGE away for free. Let's see how you battle at sea!")
        val won = fight(g, BattleKind.BOSS, "CAPTAIN MARLA", Outfits3.MARLA,
            listOf(Dex.SUBMARIX to 26, Dex.BUOYBOT to 26, Dex.PINCHER to 27, Dex.ANCHORON to 28),
            "Shiver my circuits! What a battle!", 1500, Scene.BEACH)
        if (won) {
            act { it.player.set("beat_marla"); it.player.set("badge_4") }
            jingle(Song.BADGE)
            say("CAPTAIN MARLA: You battle like a true sea dog. Take the PORT BADGE!", "You got the PORT BADGE!",
                "CAPTAIN MARLA: Those Raiders sailed past SPROCKET ISLE. There's an old inventor there called DR FUSE who knows these seas.",
                "CAPTAIN MARLA: SKIPPER NELL's ferry is running again. She's on the right-hand pier.")
            act { it.autosave() }
        }
    }
    m.npcs.add(Npc("marla2", 10, 16, Outfits3.MARLA, 1, visible = { it.has("beat_marla") }, script = {
        say("CAPTAIN MARLA: SKIPPER NELL will take you to SPROCKET ISLE. Fair winds, ${p.name}!")
    }))
    npc("nell", 14, 15, Outfits3.SAILOR, dir = 1) {
        if (!p.has("badge_4")) {
            say("SKIPPER NELL: No sailing while the Raiders are about. CAPTAIN MARLA's orders!"); return@npc
        }
        say("SKIPPER NELL: All aboard for SPROCKET ISLE! It's a lovely little island with a big jungle.")
        if (yesNo("Sail to SPROCKET ISLE?")) sail("isle", 9, 14) else say("SKIPPER NELL: I'll be here when you're ready!")
    }
}

// ---------- Stage 5: Sprocket Isle ----------

fun MB.isle() {
    warp(9, 0, "jungle", 9, 28); warp(10, 0, "jungle", 10, 28)
    warp(4, 4, "bay_isle", 4, 6); warp(5, 4, "bay_isle", 5, 6)
    sign(11, 10, "SPROCKET ISLE. NORTH: RUSTLEAF JUNGLE AND THE CLOCKWORK RUINS.")
    talker("is1", 6, 7, Outfits.LADY, "The CLOCKWORK RUINS were built by the very first robots, long before people came to the island.",
        "DR FUSE lives up there. She says the ruins are a giant clock. Nobody knows what it's counting down to.", wander = true)
    talker("is2", 13, 6, Outfits.KID, "There's a stone robot in the ruins that asks questions! If you get one wrong it goes BZZT.", wander = true)
    talker("is3", 3, 11, Outfits3.SAILOR, "I saw the Raider ship sail into the storm clouds to the north. Nobody sails into that storm. Nobody sensible, anyway.")
    npc("eva", 15, 11, Outfits3.EXPLORER) {
        val n = p.count("got_map_")
        when {
            p.missionDone("maps") -> say("EXPLORER EVA: My map is finished! It shows the whole jungle. And a picnic spot. Mostly the picnic spot.")
            p.onMission("maps") && n >= 3 -> {
                say("EXPLORER EVA: All three MAP PIECES! Let me stick them together... perfect!", "EXPLORER EVA: You're a real explorer. Have these!")
                act { it.player.bolts += 1200 }
                say("You got 1200 bolts!")
                give(Item.V3KIT, 1)
                give(Item.SUPERCHIP, 3)
                finishMission("maps")
            }
            p.onMission("maps") -> say("EXPLORER EVA: You've found $n of the 3 MAP PIECES. They're rolled up like little scrolls, somewhere in Rustleaf Jungle.")
            else -> {
                say("EXPLORER EVA: I'm making a map of Rustleaf Jungle, but a cheeky PARROTRON flew off with three pieces of it!",
                    "EXPLORER EVA: It dropped them all over the jungle. Could you find the three MAP PIECES for me?")
                startMission("maps")
            }
        }
    }
    npc("nell2", 10, 15, Outfits3.SAILOR, dir = 1) {
        val opts = mutableListOf("PORT COGWELL")
        if (p.has("compass")) opts += "RUST ROCK"
        opts += "STAY HERE"
        say("SKIPPER NELL: Where to?" + if (!p.has("compass")) " I can't find RUST ROCK in that storm without a special compass." else "")
        val a = ask("Sail where?", *opts.toTypedArray())
        when (opts[a]) {
            "PORT COGWELL" -> sail("port", 14, 14)
            "RUST ROCK" -> {
                say("SKIPPER NELL: Into the storm? With that STORM COMPASS, I'll find the way. Hold on to your hat!")
                sail("rock", 9, 11)
            }
            else -> say("SKIPPER NELL: Right you are. I'll wait here.")
        }
    }
}

// ---------- Stage 5: Rustleaf Jungle ----------

fun MB.jungle() {
    warp(9, 29, "isle", 9, 1); warp(10, 29, "isle", 10, 1)
    warp(9, 0, "ruins", 7, 18); warp(10, 0, "ruins", 8, 18)
    enc(Dex.VINEVOLT, 25, 28, 18); enc(Dex.PARROTRON, 25, 27, 18); enc(Dex.SKITTLEG, 25, 27, 14); enc(Dex.ROBOROVER, 25, 27, 10)
    enc(Dex.TOTEMATIC, 26, 28, 6); enc(Dex.CHIRPO, 25, 27, 8); enc(Dex.MOONROVER, 26, 28, 8); enc(Dex.DIGDOZER, 26, 28, 6)
    enc(Dex.EMBERBUG, 25, 27, 8); enc(Dex.BLASTOFF, 25, 27, 6)
    sign(8, 28, "RUSTLEAF JUNGLE. Watch out for falling coconuts. And robots.")
    sign(11, 1, "NORTH: THE CLOCKWORK RUINS.")
    for ((k, pos) in listOf(Pair(2, 4), Pair(17, 13), Pair(4, 26)).withIndex()) {
        val id = "map_${k + 1}"
        m.npcs.add(Npc("item_$id", pos.first, pos.second, isItem = true, visible = { it.onMission("maps") && !it.has("got_$id") }, script = {
            act { it.player.set("got_$id") }
            jingle(Song.ITEM)
            say("You found a MAP PIECE! (${g.player.count("got_map_")} of 3)")
        }))
    }
    item("j_super", 18, 1, Item.SUPERCHIP, 3)
    item("j_big", 1, 20, Item.BIGKIT, 3)
    item("j_jump", 18, 9, Item.JUMP, 2)
    item("j_v3", 1, 9, Item.V3KIT, 1)
    trainer("jk1", 7, 9, 3, Outfits3.EXPLORER, "EXPLORER ERROL", listOf(Dex.ROBOROVER to 26, Dex.VINEVOLT to 27),
        "I've explored every corner of this jungle! Except the corners. Corners are scary.", "Lost again. Story of my life.", 380)
    trainer("jk2", 12, 20, 2, Outfits.RANGER, "RANGER ROWAN", listOf(Dex.PARROTRON to 27, Dex.TOTEMATIC to 27, Dex.SKITTLEG to 26),
        "The jungle is full of wild robots. And me. I'm quite wild too.", "You're wilder than me!", 400)
    trainer("jk3", 15, 15, 0, Outfits.TINKER, "BUG CATCHER BO", listOf(Dex.SKITTLEG to 27, Dex.EMBERBUG to 27, Dex.SKITTLEG to 27),
        "I catch robot bugs! Not real bugs. Real bugs are icky.", "Squished! Not icky though.", 380)
    trainer("jk4", 4, 16, 0, Outfits.DJ, "TWINS KIP AND KAT", listOf(Dex.PARROTRON to 27, Dex.VINEVOLT to 27, Dex.COPTOPS to 27, Dex.BLASTOFF to 27),
        "KIP: Jungle twins! KAT: Jungle battle! KIP: You say that every time. KAT: 2-ON-2!", "KIP: That went badly. KAT: Very badly.", 500, doubles = true)
    trainer("jgrunt", 11, 6, 2, Outfits2.RAIDER, "RAIDER GRUNT", listOf(Dex.SCRAPJAW to 28, Dex.RUSTWING to 28),
        "The Boss sent me to watch DR FUSE. She's building something. Something the Boss wants!", Raiders.LOSE[0], 420,
        rematch = false, visible = { !it.has("beat_jgrunt") })
}

// ---------- Stage 5: Clockwork Ruins ----------

fun MB.ruins() {
    warp(7, 19, "jungle", 9, 1); warp(8, 19, "jungle", 10, 1)
    m.gateFlag = "ruins_gate"
    m.gateText = "A heavy stone gate. Four levers stand in the hall behind you."
    sign(7, 17, "Carved in stone: WHEN THE SUN WAKES, THE GEAR TURNS. THEN THE STAR COMES OUT, AND THE MOON SAYS GOODNIGHT.")
    for ((x, y, name) in RuinsPuzzle.LEVERS) {
        onTile(x, y) {
            if (p.has("ruins_gate")) { say("The $name lever is stuck down. The gate is already open."); return@onTile }
            say("A stone lever with a $name carved on it.")
            if (!yesNo("Pull the $name lever?")) return@onTile
            if (RuinsPuzzle.ORDER[RuinsPuzzle.step] == name) {
                RuinsPuzzle.step++
                act { it.audio.sfx(Sfx.CLICK) }
                if (RuinsPuzzle.step >= RuinsPuzzle.ORDER.size) {
                    act { it.player.set("ruins_gate"); it.audio.sfx(Sfx.DOOR) }
                    say("CLICK... CLUNK... RUMBLE! The stone gate slides open!")
                    act { it.autosave() }
                } else say("CLICK! The lever stays down.")
            } else {
                RuinsPuzzle.step = 0
                act { it.audio.sfx(Sfx.ERROR) }
                say("CLUNK! Every lever springs back up. That wasn't the right order.")
            }
        }
    }
    onTile(1, 1) { say(*Lore.RUINS.toTypedArray()) }
    onTile(14, 1) { say("The crystals hum in time, like the ticking of a giant clock.") }
    trainer("rk1", 3, 10, 3, Outfits3.EXPLORER, "PROFESSOR PIP", listOf(Dex.TOTEMATIC to 28, Dex.PROTOCOG to 28),
        "These ruins are older than old! Older than my socks, even.", "Fascinating. I lost. Fascinating.", 420)
    trainer("rk2", 12, 11, 2, Outfits.GUARD, "RUIN GUARD RIA", listOf(Dex.TOTEMATIC to 28, Dex.ANCHORON to 28, Dex.VINEVOLT to 29),
        "Nobody touches the ancient levers without battling me first! ...You already touched them? Oh.", "Fine. Touch whatever you like.", 440)
    // The stone guardian's quiz
    m.npcs.add(Npc("guardian", 7, 6, robot = Dex.get(Dex.TOTEMATIC), visible = { !it.has("quiz_ok") }, script = {
        say("STONE GUARDIAN: BZZT. HALT. ONLY THE WISE MAY MEET THE KEEPER OF THE RUINS.",
            "STONE GUARDIAN: ANSWER THREE QUESTIONS. GET ONE WRONG AND YOU MUST START AGAIN.")
        if (!yesNo("Answer the guardian's questions?")) say("STONE GUARDIAN: COME BACK WHEN YOU ARE READY. BZZT.") else {
            var right = 0
            for ((i, q) in QUIZ.shuffled().take(3).withIndex()) {
                val a = ask("QUESTION ${i + 1}: ${q.q}", *q.opts.toTypedArray())
                if (a != q.right) {
                    act { it.audio.sfx(Sfx.ERROR) }
                    say("STONE GUARDIAN: BZZT! WRONG. THE ANSWER WAS ${q.opts[q.right]}. TRY AGAIN ANOTHER TIME.")
                    break
                }
                act { it.audio.sfx(Sfx.SELECT) }
                say("STONE GUARDIAN: CORRECT.")
                right++
            }
            if (right == 3) {
                act { it.player.set("quiz_ok"); it.audio.sfx(Sfx.DOOR) }
                jingle(Song.ITEM)
                say("STONE GUARDIAN: YOU ARE WISE. YOU MAY PASS. BZZT. The guardian shuffles out of the way.")
                act { it.autosave() }
            }
        }
    }))
    // Dr Fuse, the fifth boss
    npc("fuse", 7, 2, Outfits3.FUSE, boss = true, visible = { !it.has("beat_fuse") }) {
        say("DR FUSE: A visitor! And you got past my guardian! I built its quiz myself. Did you like the one about tea?",
            "DR FUSE: These ruins are a giant clock built by the first robots. It counts the years until the GREAT SPARK returns.",
            "DR FUSE: And by my sums, that's very soon. GRIMWRENCH knows it too. That's why he wants the heart of the storm.",
            "DR FUSE: Before I tell you any more, show me you can handle it. 2-ON-2, my favourite!")
        val won = fight(g, BattleKind.BOSS, "DR FUSE", Outfits3.FUSE,
            listOf(Dex.VINEVOLT to 30, Dex.PROTOCOG to 30, Dex.PARROTRON to 31, Dex.TOTEMATIC to 31, Dex.VALKYRIX to 32),
            "Marvellous! Simply marvellous!", 2000, Scene.JUNGLE, doubles = true)
        if (won) {
            act { it.player.set("beat_fuse"); it.player.set("badge_5") }
            jingle(Song.BADGE)
            say("DR FUSE: You're the one, I'm sure of it. Here's the GEAR BADGE!", "You got the GEAR BADGE!",
                "DR FUSE: GRIMWRENCH's fortress is on RUST ROCK, inside a storm that never stops. Under it sleeps STORMHEART, the heart of the GREAT SPARK.",
                "DR FUSE: If he cages it, he'll have the power to switch every robot in Voltaria on or off. We can't let that happen!")
            act { it.player.set("compass") }
            jingle(Song.ITEM)
            say("DR FUSE: Take my STORM COMPASS. It always points to RUST ROCK, even in the storm.", "You got the STORM COMPASS!",
                "DR FUSE: SKIPPER NELL can sail you there now. Repair your robots first. And good luck!")
            act { it.autosave() }
        }
    }
    m.npcs.add(Npc("fuse2", 7, 2, Outfits3.FUSE, 0, visible = { it.has("beat_fuse") }, script = {
        if (p.has("saved")) say("DR FUSE: STORMHEART is safe, and the great clock has started counting again. See you in a thousand years!")
        else say("DR FUSE: The STORM COMPASS points to RUST ROCK. SKIPPER NELL at the dock will take you!")
    }))
}

// ---------- Stage 6: Rust Rock ----------

fun MB.rock() {
    warp(9, 2, "fortress", 9, 19); warp(10, 2, "fortress", 9, 19)
    enc(Dex.SCRAPJAW, 30, 33, 20); enc(Dex.RUSTWING, 30, 33, 18); enc(Dex.ANCHORON, 31, 33, 12); enc(Dex.LOCOMOTO, 31, 33, 10)
    enc(Dex.TANKTON, 31, 34, 8); enc(Dex.IRONHULK, 31, 33, 10); enc(Dex.BOOMBLOX, 30, 33, 10); enc(Dex.VALKYRIX, 32, 34, 5)
    sign(12, 9, "RUST ROCK. KEEP OUT. THIS MEANS YOU. (Signed, the RUST RAIDERS)")
    for (x in 9..10) trigger(x, 6, { !it.has("rival_6") }) { rivalBattle(g, 6, Scene.FORTRESS) }
    item("r_super", 2, 3, Item.SUPERCHIP, 3)
    item("r_big", 17, 11, Item.BIGKIT, 3)
    trainer("rg1", 6, 5, 3, Outfits2.RAIDER, "RAIDER GRUNT", listOf(Dex.SCRAPJAW to 31, Dex.RUSTWING to 31, Dex.ANCHORON to 31),
        "How did you get through the storm?! Nobody gets through the storm!", Raiders.LOSE[0], 480, rematch = false)
    trainer("rg2", 14, 4, 2, Outfits2.RAIDER, "RAIDER GRUNTS", listOf(Dex.LOCOMOTO to 31, Dex.RUSTWING to 31, Dex.SCRAPJAW to 32),
        "Two of us against one of you! That's 2-ON-2, and that's not fair! ...On you, I mean!", Raiders.LOSE[1], 560, rematch = false, doubles = true)
    npc("nell3", 10, 12, Outfits3.SAILOR, dir = 1) {
        say("SKIPPER NELL: I'll wait here with the boat. Brrr, what a storm!")
        if (yesNo("Sail back to SPROCKET ISLE?")) sail("isle", 9, 14)
    }
}

// ---------- Stage 6: The Rust Fortress (a maze) ----------

fun MB.fortress() {
    warp(9, 20, "rock", 9, 3)
    warp(9, 0, "hall", 5, 10)
    // Grunts standing right in the way. They run off once beaten.
    trainer("fg1", 12, 16, 0, Outfits2.RAIDER, "RAIDER GRUNT", listOf(Dex.SCRAPJAW to 33, Dex.IRONHULK to 33),
        "INTRUDER! Wait, are you the new cleaner? No? Then BATTLE!", "I'm going to hide in the cupboard now.", 500, rematch = false, visible = { !it.has("beat_fg1") })
    trainer("fg2", 19, 11, 0, Outfits2.RAIDER, "RAIDER GRUNT", listOf(Dex.RUSTWING to 33, Dex.FURNOX to 33, Dex.SCRAPJAW to 34),
        "This maze took us AGES to build. We still get lost in it. Battle!", "Left, right, left... I give up.", 520, rematch = false, visible = { !it.has("beat_fg2") })
    trainer("fg3", 15, 3, 0, Outfits3.BOSUN, "BOSUN BRASS", listOf(Dex.ANCHORON to 34, Dex.SCRAPJAW to 34, Dex.LODESTOMP to 34),
        "YOU again! You sank my plans at the port. Well, you won't sink me twice. YARR!", "Sunk twice. That's a new record.", 700, rematch = false, visible = { !it.has("beat_fg3") })
    // Raiders hiding in dead ends, plus things to find
    trainer("fg4", 13, 3, 3, Outfits2.RAIDER, "RAIDER COOK", listOf(Dex.FURNOX to 33, Dex.LOCOMOTO to 33),
        "I cook for the whole gang. Rusty stew, every day. Nobody likes it. Battle!", "Fine. Tomorrow it's pizza.", 460, rematch = false)
    trainer("fg5", 15, 7, 2, Outfits2.RAIDER, "RAIDER GUARD", listOf(Dex.TANKTON to 34, Dex.RUSTWING to 33),
        "I'm guarding this dead end. Very important dead end.", "Guard duty is boring anyway.", 480, rematch = false)
    item("fo_super", 1, 9, Item.SUPERCHIP, 3)
    item("fo_big", 17, 11, Item.BIGKIT, 3)
    item("fo_v3", 3, 1, Item.V3KIT, 1)
    item("fo_jump", 19, 17, Item.JUMP, 2)
    item("fo_kit", 7, 17, Item.BIGKIT, 2)
    onTile(9, 18) { say("A scratched note: TURN RIGHT, THEN KEEP LOOKING UP. SIGNED, A LOST GRUNT.") }
}

// ---------- Stage 6: Grimwrench's hall ----------

fun MB.hall() {
    warp(5, 11, "fortress", 9, 1); warp(6, 11, "fortress", 9, 1)
    npc("vex2", 5, 7, Outfits2.VEX, dir = 0, boss = true, visible = { !it.has("beat_vex2") }) {
        say("ADMIN VEX: YOU. The kid from the cave. You've been a thorn in our side all the way across Voltaria.",
            "ADMIN VEX: The Boss is about to wake STORMHEART. I won't let you spoil it now. 2-ON-2!")
        val won = fight(g, BattleKind.BOSS, "ADMIN VEX", Outfits2.VEX,
            listOf(Dex.SCRAPJAW to 35, Dex.FROSTJAW to 35, Dex.RUSTWING to 36, Dex.GLACIOMECH to 36),
            "No! Not again!", 2500, Scene.FORTRESS, doubles = true)
        if (won) {
            act { it.player.set("beat_vex2") }
            say("ADMIN VEX: ...You know what? I only joined for the free overalls. I'm out.", "ADMIN VEX stomped off down the stairs.")
            act { it.autosave() }
        }
    }
    npc("grim", 6, 2, Outfits3.GRIMWRENCH, dir = 0, boss = true, visible = { !it.has("beat_grim") }) {
        if (!p.has("beat_vex2")) { say("BOSS GRIMWRENCH: VEX! Deal with this child. I'm busy."); return@npc }
        say("BOSS GRIMWRENCH: So. The kid who beat my grunts, my Bosun, my tower AND my number two.",
            "BOSS GRIMWRENCH: Under this rock sleeps STORMHEART, the heart of the GREAT SPARK. With it, every robot in Voltaria will do as I say.",
            "BOSS GRIMWRENCH: No more friends. No more feelings. Just obedient, tidy machines. Perfect!",
            "BOSS GRIMWRENCH: Your robots like you? How sweet. Let's see how much that helps you now!")
        fun r(id: Int, lv: Int, mark: Int, gad: String? = null) = Robot(Dex.get(id), lv).apply {
            this.mark = mark; if (gad != null) Gadgets.all.firstOrNull { it.id == gad }?.let { fit(it) }; heal()
        }
        val team = listOf(r(Dex.SCRAPJAW, 37, 2), r(Dex.ANCHORON, 37, 2, "mace"), r(Dex.DIGDOZER, 38, 2),
            r(Dex.RUSTWING, 38, 3, "jets"), r(Dex.TANKTON, 40, 3, "rockets"))
        val won = fightRobots(g, BattleKind.BOSS, "BOSS GRIMWRENCH", Outfits3.GRIMWRENCH, team,
            "Impossible! Beaten by FRIENDSHIP?!", 5000, Scene.FORTRESS)
        if (won) {
            act { it.player.set("beat_grim"); it.player.set("badge_6") }
            jingle(Song.BADGE)
            say("BOSS GRIMWRENCH: My robots... they stopped fighting. They wanted YOU to win.",
                "BOSS GRIMWRENCH: Maybe robots aren't meant to be bossed about. Maybe... neither am I. Take this. I don't deserve it.",
                "You got GRIMWRENCH's RUST BADGE!")
            act { it.audio.sfx(Sfx.ENCOUNTER) }
            say("The whole fortress shakes! Thunder rumbles beneath your feet...",
                "A glowing robot rises up through the floor, crackling with lightning. It's STORMHEART, the heart of the GREAT SPARK!",
                "STORMHEART looks at you, then at your robots. It seems to be smiling.")
            stormheart(g)
            act { it.player.set("saved") }
            yield(Ending())
            act { it.autosave() }
        }
    }
    m.npcs.add(Npc("grim2", 6, 2, Outfits3.GRIMWRENCH, 0, visible = { it.has("beat_grim") }, script = {
        say("GRIMWRENCH: The Raiders are giving back every robot we took. Then we're going to fix the lighthouse. And say sorry. Lots.")
    }))
    m.npcs.add(Npc("stormheart", 5, 4, robot = Dex.get(Dex.STORMHEART),
        visible = { it.has("beat_grim") && !it.owned.contains(Dex.STORMHEART) }, script = {
            say("STORMHEART crackles gently. It's waiting for you.")
            stormheart(g)
        }))
}

/** The legendary battle with STORMHEART. */
suspend fun SequenceScope<Step>.stormheart(g: Game) {
    if (!yesNo("Battle STORMHEART?")) { say("STORMHEART hums patiently."); return }
    act { it.audio.sfx(Sfx.ENCOUNTER) }
    say("STORMHEART: KRRRAKA-BOOM!")
    battleIntro()
    val bs = BattleStep(BattleSetup(BattleKind.LEGEND, listOf(Robot(Dex.get(Dex.STORMHEART), 40)), Scene.FORTRESS))
    yield(bs)
    afterBattle(g, bs.outcome)
    when (bs.outcome) {
        Outcome.BEFRIEND -> say("The storm outside stops. For the first time in a thousand years, the sun shines on Rust Rock.")
        Outcome.WIN -> say("STORMHEART powered down, then flickered back to life. It's still here. Maybe try a LINK CHIP next time?")
        Outcome.RUN -> say("STORMHEART is still crackling quietly.")
        else -> {}
    }
}
