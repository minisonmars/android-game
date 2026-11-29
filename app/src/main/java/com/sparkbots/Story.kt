package com.sparkbots

/**
 * The story layer: your rival, the Rust Raiders gang, missions from people in town, and the lore
 * of Voltaria and the Great Spark.
 */
object Lore {
    const val SPARK = "Long ago, a giant lightning storm called the GREAT SPARK rolled over the land of VOLTARIA. " +
        "When the sky cleared, the old machines had woken up. They were the very first SPARKBOTS."
    val WREN_NOTES = listOf(
        "PROF WREN'S NOTES: Every Sparkbot has a tiny spark inside it, left over from the GREAT SPARK.",
        "That's why robots can feel happy, sleepy or grumpy, just like us. Mostly grumpy before breakfast.",
        "The oldest stories say the storm's heart split into a few very special robots. We call them the LEGENDARIES."
    )
    val CARVING = listOf(
        "An old carving in the crystal: WHEN THE SKY CRACKED WITH LIGHT, THE FIRST BOT OPENED ITS EYES.",
        "Below it, smaller: THE LIGHT THAT WOKE US MUST NEVER BE CAGED."
    )
    val RUINS = listOf(
        "Old writing on the wall: WE, THE FIRST ROBOTS, BUILT THIS CLOCK TO COUNT THE YEARS UNTIL THE STORM RETURNS.",
        "WHEN IT COMES, ITS HEART WILL SLEEP BENEATH THE RED ROCK. LET NO ONE CAGE IT, FOR IT BELONGS TO ALL OF US."
    )
    val HISTORIAN = listOf(
        "HISTORIAN HUGO: Sparkton was built on the very spot where the GREAT SPARK's first bolt hit the ground!",
        "HISTORIAN HUGO: That's why the street lamps here flicker in the shape of little robots. Probably.",
        "HISTORIAN HUGO: Some people want that old lightning for themselves. Nasty types in orange overalls..."
    )
}

object Outfits2 {
    val RIVAL = Art.Outfit(Pal.PURPLE, Pal.DARKGREY, Pal.ORANGE, Pal.INK)
    val RAIDER = Art.Outfit(Pal.DARKGREY, Pal.ORANGE, Pal.BROWN, Pal.BROWN)
    val VEX = Art.Outfit(Pal.RED, Pal.ORANGE, Pal.PURPLE, Pal.INK)
    val SCIENTIST = Art.Outfit(Pal.WHITE, Pal.WHITE, Pal.INK, Pal.TEAL)
    val COOK = Art.Outfit(Pal.WHITE, Pal.CREAM, Pal.BROWN, Pal.DARKGREY)
    val LIFTER = Art.Outfit(Pal.RED, Pal.RED, Pal.INK, Pal.NAVY)
}

/** Default names for your rival: first names of famous film baddies. */
val RIVAL_NAMES = listOf("BIFF", "HANS", "GASTON", "JAFAR", "SCUT", "ZURG", "DRAGO", "CRUELLA", "URSULA", "KHAN")

// ---------- Missions ----------

class Mission(val id: String, val title: String, val where: String, val desc: String)

object Missions {
    val all = listOf(
        Mission("lostbot", "FIND BOLTY", "RIVET VILLAGE", "A boy in Rivet lost his robot BOLTY. It likes the long grass in Copper Meadow."),
        Mission("parcel", "GRAN'S PARCEL", "YOUR HOUSE", "Take Gran's parcel to INVENTOR IZZY at the Custom Lab in Sparkton."),
        Mission("toolbox", "IZZY'S TOOLBOX", "SPARKTON", "The Rust Raiders stole Izzy's toolbox. A grunt ran into Frostpine Woods with it."),
        Mission("frost", "A FROSTY FRIEND", "SPARKTON", "Scientist Ada in Sparkton wants to see a FROST robot. Bring one in your team."),
        Mission("ice", "ICE FOR THE COOK", "EMBERTON", "The cook in Emberton needs an ICE CRYSTAL from the Crystal Cave."),
        Mission("heavy", "HEAVY LIFTING", "EMBERTON", "Lifter Lou in Emberton wants to meet a HEAVY robot of level 15 or more."),
        Mission("anchor", "THE LUCKY ANCHOR", "PORT COGWELL", "Fisher Finn lost his lucky anchor in the dune grass at the far end of Saltspray Shore."),
        Mission("lamp", "LIGHT THE LIGHTHOUSE", "PORT COGWELL", "Keeper Kit needs a SPARK robot of level 24 or more to start the lighthouse lamp."),
        Mission("maps", "THREE MAP PIECES", "SPROCKET ISLE", "Explorer Eva's map was scattered across Rustleaf Jungle. Find all 3 pieces.")
    )
    fun get(id: String) = all.first { it.id == id }
}

fun Player.onMission(id: String) = has("m_$id") && !has("md_$id")
fun Player.missionDone(id: String) = has("md_$id")

suspend fun SequenceScope<Step>.startMission(id: String) {
    val m = Missions.get(id)
    act { it.player.set("m_$id"); it.audio.sfx(Sfx.UP) }
    say("New mission: ${m.title}!", "(See MISSIONS in the MENU.)")
}

suspend fun SequenceScope<Step>.finishMission(id: String) {
    act { it.player.set("md_$id") }
    jingle(Song.ITEM)
    say("Mission complete: ${Missions.get(id).title}!")
}

suspend fun SequenceScope<Step>.give(item: Item, qty: Int) {
    act { it.player.bag[item.ordinal] += qty }
    say("You got ${if (qty > 1) "$qty ${item.label}S" else "a ${item.label}"}!")
}

suspend fun SequenceScope<Step>.missionsMenu(g: Game) {
    val p = g.player
    val list = Missions.all.filter { p.has("m_${it.id}") }.sortedBy { p.missionDone(it.id) }
    if (list.isEmpty()) { say("No missions yet. Talk to people in towns. Some of them need your help!"); return }
    val pk = Picker("MISSIONS  ${list.count { p.missionDone(it.id) }}/${Missions.all.size} DONE", { list.size }, rowH = 12, header = 17,
        footer = { s, i ->
            s.box(0, 100, 160, 44)
            val m = list[i]
            s.text(if (p.missionDone(m.id)) "DONE!" else m.where, 7, 105, if (p.missionDone(m.id)) Pal.DARKGREEN else Pal.BLUE)
            for ((k, l) in Font.wrap(m.desc, 24).take(3).withIndex()) s.text(l, 7, 115 + k * 9)
        }
    ) { s, i, x, y, _ ->
        val m = list[i]
        val done = p.missionDone(m.id)
        s.text(m.title, x, y + 2, if (done) Pal.GREY else Pal.INK)
        if (done) s.textRight("DONE", 152, y + 2, Pal.DARKGREEN)
    }
    pk.footerH = 44
    pick(pk)
}

// ---------- Your rival ----------

/** The starter that beats yours. */
fun rivalStarter(p: Player) = when {
    p.has("starter_${Dex.ZIPPIT}") -> Dex.FURNOX
    p.has("starter_${Dex.GEARPUP}") -> Dex.ZIPPIT
    else -> Dex.GEARPUP
}

private fun rivalTeam(p: Player, n: Int): List<Robot> {
    val s = rivalStarter(p)
    fun r(id: Int, lv: Int, mark: Int = 1) = Robot(Dex.get(id), lv).apply { this.mark = mark; heal() }
    return when (n) {
        1 -> listOf(r(s, 5))
        2 -> listOf(r(Dex.CHIRPO, 8), r(s, 10))
        3 -> listOf(r(Dex.MAGNIX, 12), r(Dex.FLURRIX, 12), r(s, 14))
        4 -> listOf(r(Dex.PROTOCOG, 16), r(Dex.ROBOROVER, 16), r(Dex.VOLTBACK, 16), r(s, 18, 2))
        5 -> listOf(r(Dex.WHEELWARP, 20), r(Dex.GLACIOMECH, 20), r(Dex.SCREENIE, 20), r(Dex.BLEEPDOME, 21), r(s, 23, 2))
        else -> listOf(r(Dex.WHEELWARP, 33, 2), r(Dex.GLACIOMECH, 33, 2), r(Dex.BUOYBOT, 33), r(Dex.VINEVOLT, 34),
            r(Dex.SCREENIE, 34, 2), r(s, 36, 3))
    }
}

private val RIVAL_HELLO = listOf(
    listOf("#: Hey! Wait for me! Grandpa Wren said I could pick a robot too!", "#: I'll take this one. It looks WAY tougher than yours. Let's battle!"),
    listOf("#: There you are, slowcoach! I've already been to Sparkton and back. Well, nearly.", "#: My robots have been training. Watch this!"),
    listOf("#: Did you hear? A gang in orange overalls is grabbing people's robots. The RUST RAIDERS!",
        "#: I'll sort them out. Right after I sort YOU out! It's 2-ON-2 this time!"),
    listOf("#: Look! My robot got rebuilt into a V2. Shiny, isn't it? Want to see what it can do?", "#: You're going to see anyway!"),
    listOf("#: You're going up there to face BARON VOLT? Not before you beat me!", "#: If you can't beat me, you're not ready. Simple as that."),
    listOf("#: I followed you through the storm! In a rowing boat. My arms are SO tired.",
        "#: GRIMWRENCH is in there. Before you go in, one last battle. For old times' sake. 2-ON-2!")
)
private val RIVAL_WIN = listOf(
    "#: What?! Beginner's luck!", "#: Hmph. My robot had a stone in its wheel.",
    "#: Okay, you're good. Not as good as me. But good.", "#: Right. That's it. I'm going to train SO hard. After a snack.",
    "#: ...You're ready. Go and get him. And come back in one piece, okay?",
    "#: You really are the best trainer in Voltaria. There, I said it. Now go and stop GRIMWRENCH! I'll guard the boat."
)

/** Walks a person one tile at a time to (tx, ty). */
class WalkNpc(val n: Npc, val tx: Int, val ty: Int) : Step() {
    override fun update(g: Game) {
        if (n.offX != 0) { n.offX += if (n.offX > 0) -2 else 2; return }
        if (n.offY != 0) { n.offY += if (n.offY > 0) -2 else 2; return }
        if (n.x == tx && n.y == ty) { done = true; return }
        val (d, ddx, ddy) = when {
            n.x < tx -> Triple(3, 1, 0); n.x > tx -> Triple(2, -1, 0)
            n.y < ty -> Triple(0, 0, 1); else -> Triple(1, 0, -1)
        }
        n.dir = d; n.x += ddx; n.y += ddy
        n.offX = -ddx * 16; n.offY = -ddy * 16
    }
}

private val DX = intArrayOf(0, 0, -1, 1)
private val DY = intArrayOf(1, -1, 0, 0)

/** Your rival runs up to you from a few tiles away. Returns them, so they can walk off again later. */
suspend fun SequenceScope<Step>.rivalArrives(g: Game): Npc? {
    val w = g.world; val m = w.map; val p = g.player
    for (dist in 4 downTo 2) for (d in listOf(0, 1, 2, 3)) {
        val clear = (1..dist).all { k ->
            val x = p.x + DX[d] * k; val y = p.y + DY[d] * k
            m.walkable(m.tile(x, y, p)) && w.npcAt(x, y) == null
        }
        if (!clear) continue
        val face = when (d) { 0 -> 1; 1 -> 0; 2 -> 3; else -> 2 }
        val n = Npc("rival_walk", p.x + DX[d] * dist, p.y + DY[d] * dist, Outfits2.RIVAL, face, script = {})
        m.npcs.add(n)
        act { it.audio.sfx(Sfx.ENCOUNTER) }
        say("${p.rival}: Hey! ${p.name}! Wait up!")
        yield(WalkNpc(n, p.x + DX[d], p.y + DY[d]))
        n.dir = face
        p.dir = d
        return n
    }
    return null
}

suspend fun SequenceScope<Step>.rivalLeaves(g: Game, n: Npc?) {
    if (n == null) return
    if (g.world.map.npcs.contains(n)) {
        yield(WalkNpc(n, n.homeX, n.homeY))
        act { it.world.map.npcs.remove(n) }
    }
}

/** Battles your rival for the [n]th time (1 to 5). */
suspend fun SequenceScope<Step>.rivalBattle(g: Game, n: Int, scene: Scene) {
    val p = g.player
    val name = p.rival
    val walker = rivalArrives(g)
    for (l in RIVAL_HELLO[n - 1]) say(l.replace("#", name))
    val team = rivalTeam(p, n)
    val prize = 80 + 120 * n
    if (n == 1) {
        // The first battle is just for fun: losing doesn't send you back to a Repair Bay
        battleIntro()
        val b = BattleStep(BattleSetup(BattleKind.TRAINER, team, scene, name, Outfits2.RIVAL, RIVAL_WIN[0].replace("#", name), prize, friendly = true))
        yield(b)
        act { it.player.healAll(); it.player.set("rival_1"); it.audio.play(it.world.map.song) }
        if (b.outcome != Outcome.WIN) say("$name: Ha! Told you mine was tougher!")
        say("$name: I'm going to be the best Sparkbot trainer in all of Voltaria. See you around, ${p.name}!")
        say("PROF WREN: Goodness, what a battle! I've repaired both your robots. Now, off you go!")
        rivalLeaves(g, walker)
        act { it.autosave() }
        return
    }
    val won = fightRobots(g, BattleKind.TRAINER, name, Outfits2.RIVAL, team, RIVAL_WIN[n - 1].replace("#", name), prize, scene, doubles = n >= 3)
    if (won) {
        act { it.player.set("rival_$n") }
        rivalLeaves(g, walker)
        act { it.autosave() }
    }
}

// ---------- Rust Raiders ----------

object Raiders {
    val HELLO = listOf(
        "We're the RUST RAIDERS! We take shiny things for BOSS GRIMWRENCH. And snacks. Mostly snacks.",
        "Hand over your robots! Or at least their nice bolts. Pretty please?",
        "Rust never sleeps! Well, I do. But not now!"
    )
    val LOSE = listOf("Rusted! BOSS GRIMWRENCH is going to be SO cross.", "Retreat! Tactical retreat! That means running!",
        "I'm telling my mum. She's a Raider too.")
}

// ---------- Story people and events, added to each map ----------

fun MB.storyRivet() {
    npc("kid", 5, 12, Outfits.KID) {
        when {
            p.missionDone("lostbot") -> say("BOLTY and me are best friends again! Oh, and I saw a robot made of crystals once, in a cave in the snowy woods.")
            p.has("bolty_found") -> {
                say("BOLTY! You found BOLTY! Thank you, thank you!", "Here, you can have my saved-up bolts. And these!")
                act { it.player.bolts += 300 }
                say("You got 300 bolts!")
                give(Item.KIT, 3)
                finishMission("lostbot")
            }
            p.onMission("lostbot") -> say("Have you found BOLTY yet? It's round and white with a big blue eye. It loves long grass.")
            !p.has("starter") -> say("I'd ask you to help me, but you haven't even got a robot yet!")
            else -> {
                say("My robot BOLTY ran off into Copper Meadow chasing a butterfly! I'm not allowed out there on my own.",
                    "Could you find BOLTY for me? Please?")
                startMission("lostbot")
            }
        }
    }
}

fun MB.storyRoute1() {
    m.npcs.add(Npc("bolty", 17, 27, robot = Dex.get(Dex.BLEEPDOME), visible = { it.onMission("lostbot") && !it.has("bolty_found") }, script = {
        say("It's BOLTY! It bleeps, spins round twice and rolls up next to you.")
        act { it.player.set("bolty_found"); it.audio.sfx(Sfx.SELECT) }
        say("BOLTY wants to go home. Take it back to the boy in Rivet Village!")
    }))
    trainer("grunt1", 2, 19, 0, Outfits2.RAIDER, "RAIDER GRUNT", listOf(Dex.EMBERBUG to 4, Dex.GEARPUP to 5),
        "Oi! This rusty gear is MINE now. Finders keepers! " + Raiders.HELLO[0], Raiders.LOSE[0], 90, rematch = false,
        visible = { !it.has("beat_grunt1") }, onWin = {
            act { it.player.set("gear_2") }
            jingle(Song.ITEM)
            say("The grunt dropped the rusty MILL GEAR and ran off!", "You got back a rusty MILL GEAR!")
        })
}

fun MB.storyHills() {
    for (x in 9..10) trigger(x, 29, { it.has("starter") && !it.has("rival_2") }) { rivalBattle(g, 2, Scene.MEADOW) }
    trainer("raid2", 14, 16, 0, Outfits2.RAIDER, "RAIDER GRUNTS", listOf(Dex.COMPACTO to 7, Dex.ROBOROVER to 7, Dex.GEARPUP to 8),
        "This path is closed! It's a RUST RAIDERS toll road. Pay 1000 bolts! ...No? Then it's 2-ON-2!",
        "Okay, okay, the road's open! Nobody tell the BOSS.", 200, rematch = false, doubles = true, visible = { !it.has("beat_raid2") })
    npc("raid2b", 15, 16, Outfits2.RAIDER, visible = { !it.has("beat_raid2") }) {
        say("RAIDER GRUNT: Talk to my partner. They do the talking. I do the standing.")
    }
}

fun MB.storySparkton() {
    talker("hist", 3, 6, Outfits.MAN, *Lore.HISTORIAN.toTypedArray())
    npc("ada", 15, 16, Outfits2.SCIENTIST) {
        when {
            p.missionDone("frost") -> say("SCIENTIST ADA: My FROST robot research is going brilliantly. Brrrilliantly!")
            p.onMission("frost") && p.team.any { it.species.type == PType.FROST } -> {
                val r = p.team.first { it.species.type == PType.FROST }
                say("SCIENTIST ADA: Ooh, ${r.name}! Look at those frosty circuits! Hold still, little one... scan complete!",
                    "SCIENTIST ADA: Thank you! Take these for your trouble.")
                give(Item.SUPERCHIP, 2)
                finishMission("frost")
            }
            p.onMission("frost") -> say("SCIENTIST ADA: Still looking for a FROST robot? FLURRIX and FROSTJAW live in Frostpine Woods.")
            else -> {
                say("SCIENTIST ADA: I study how the GREAT SPARK's power works in different robots.",
                    "SCIENTIST ADA: I need to scan a FROST robot. Could you bring one in your team?")
                startMission("frost")
            }
        }
    }
}

fun MB.storyRoute2() {
    for (y in 9..10) trigger(2, y, { it.has("rival_2") && !it.has("rival_3") }) { rivalBattle(g, 3, Scene.WOODS) }
    trainer("grunt_tb", 5, 17, 1, Outfits2.RAIDER, "RAIDER GRUNT", listOf(Dex.VOLTBACK to 10, Dex.MAGNIX to 11),
        "This toolbox? Never seen it before. It was like this when I stole it! I mean FOUND it!", Raiders.LOSE[1], 160,
        rematch = false, visible = { it.onMission("toolbox") && !it.has("got_toolbox") }, onWin = {
            act { it.player.set("got_toolbox") }
            jingle(Song.ITEM)
            say("You got IZZY'S TOOLBOX back!")
        })
}

fun MB.storyCave() {
    npc("vex", 7, 3, Outfits2.VEX, dir = 1, boss = true, visible = { !it.has("beat_vex") }) {
        say("ADMIN VEX: Well, well. A kid with a robot. How sweet.",
            "ADMIN VEX: I'm VEX, the RUST RAIDERS' number two. This crystal robot holds a piece of the GREAT SPARK.",
            "ADMIN VEX: BOSS GRIMWRENCH wants that power, and what the Boss wants, the Boss gets. Now shoo!")
        val won = fight(g, BattleKind.BOSS, "ADMIN VEX", Outfits2.VEX, listOf(Dex.FROSTJAW to 14, Dex.MAGNIX to 14, Dex.VOLTBACK to 15),
            "Grr! Fine. Keep your shiny crystal robot.", 500, Scene.CAVE)
        if (won) {
            act { it.player.set("beat_vex") }
            say("ADMIN VEX: Enjoy it while it lasts. The GREAT SPARK will be OURS one day. BOSS GRIMWRENCH never gives up!",
                "ADMIN VEX vanished in a puff of rusty smoke. Cough cough.")
            act { it.autosave() }
        }
    }
    m.npcs.add(Npc("item_icecrystal", 3, 6, isItem = true, visible = { it.onMission("ice") && !it.has("got_icecrystal") }, script = {
        act { it.player.set("got_icecrystal") }
        jingle(Song.ITEM)
        say("You found an ICE CRYSTAL! It's cold enough to make your fingers tingle.")
    }))
    onTile(5, 1) { say(*Lore.CARVING.toTypedArray()) }
}

fun MB.storyPass() {
    for (y in 7..8) trigger(33, y, { it.has("rival_3") && it.has("badge_2") && !it.has("rival_4") }) { rivalBattle(g, 4, Scene.WOODS) }
}

fun MB.storyEmberton() {
    npc("cook", 16, 5, Outfits2.COOK) {
        when {
            p.missionDone("ice") -> say("COOK CORA: The ice cream shop is open! Well, it's one bowl. But it's a start.")
            p.has("got_icecrystal") -> {
                say("COOK CORA: An ICE CRYSTAL! Now I can make Emberton's very first ice cream!", "COOK CORA: Here, this is for you.")
                give(Item.V2KIT, 1)
                finishMission("ice")
            }
            p.onMission("ice") -> say("COOK CORA: The ICE CRYSTAL should be deep in the Crystal Cave, in Frostpine Woods.")
            else -> {
                say("COOK CORA: Phew, it's SO hot in Emberton. I want to make ice cream, but everything melts!",
                    "COOK CORA: An ICE CRYSTAL from the Crystal Cave would stay frozen. Could you fetch me one?")
                startMission("ice")
            }
        }
    }
    npc("lifter", 3, 16, Outfits2.LIFTER) {
        val big = p.team.firstOrNull { it.species.wclass == WClass.HEAVY && it.level >= 15 }
        when {
            p.missionDone("heavy") -> say("LIFTER LOU: Me and that HEAVY robot of yours are lifting buddies now!")
            p.onMission("heavy") && big != null -> {
                say("LIFTER LOU: Look at the size of ${big.name}! Let's arm wrestle! ...Ow. Okay, you win.", "LIFTER LOU: Here's your reward!")
                act { it.player.bolts += 800 }
                say("You got 800 bolts!")
                give(Item.BIGKIT, 3)
                finishMission("heavy")
            }
            p.onMission("heavy") -> say("LIFTER LOU: Bring a HEAVY robot of level 15 or more. IRONHULK, FURNOX, BOOMBLOX... the big ones!")
            else -> {
                say("LIFTER LOU: I lift weights every day. Robots are the best weights. They don't mind!",
                    "LIFTER LOU: Bring me a HEAVY robot at level 15 or more and I'll make it worth your while.")
                startMission("heavy")
            }
        }
    }
}

fun MB.storyRidge() {
    for (x in 9..10) trigger(x, 6, { it.has("gate3") && it.has("rival_4") && !it.has("rival_5") }) { rivalBattle(g, 5, Scene.RIDGE) }
    trainer("grunt3", 16, 19, 2, Outfits2.RAIDER, "RAIDER GRUNT", listOf(Dex.BOOMBLOX to 15, Dex.EMBERBUG to 15),
        "A buzzing POWER CELL! BOSS GRIMWRENCH will give me a medal for this. A chocolate one!", Raiders.LOSE[2], 260,
        rematch = false, visible = { !it.has("beat_grunt3") }, onWin = {
            act { it.player.set("cell_2") }
            jingle(Song.ITEM)
            say("The grunt dropped a buzzing POWER CELL!", "You got a buzzing POWER CELL!")
        })
}
