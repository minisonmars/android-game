package com.sparkbots

/**
 * The world: every map, who stands where, and the story.
 *
 * Map letters: . grass  , long grass (wild robots)  = path  T tree  ~ water  * flowers  o rock
 * f fence  G gate  S sign  R/U/Q/V roofs  # wall  w window  D door  d painted door
 * n snow  v snowy long grass  Y snowy tree  B rock face  E cave mouth  c cave floor  C cave wall
 * K crystals  h way out  a ash  ; ash grass  L lava  b bridge  Z tower wall  q metal floor
 * Indoors: I wall  _ floor  e exit mat  k shelf  m table  z bed  p plant  X counter  H repair machine
 * P robot dock  W workbench  M robot capsule
 */
object Outfits {
    val GRAN = Art.Outfit(Pal.PURPLE, Pal.PINK, Pal.LIGHTGREY)
    val PROF = Art.Outfit(Pal.WHITE, Pal.WHITE, Pal.GREY, Pal.DARKGREY)
    val AIDE = Art.Outfit(Pal.TEAL, Pal.WHITE, Pal.INK)
    val MEDIC = Art.Outfit(Pal.PINK, Pal.WHITE, Pal.BROWN, Pal.PINK)
    val CLERK = Art.Outfit(Pal.BLUE, Pal.SKY, Pal.INK)
    val MECH = Art.Outfit(Pal.ORANGE, Pal.NAVY, Pal.BROWN)
    val KID = Art.Outfit(Pal.GREEN, Pal.YELLOW, Pal.BROWN)
    val GIRL = Art.Outfit(Pal.PINK, Pal.PURPLE, Pal.GOLD)
    val MAN = Art.Outfit(Pal.DARKGREY, Pal.TEAL, Pal.INK)
    val LADY = Art.Outfit(Pal.RED, Pal.LIME, Pal.ORANGE)
    val MILLER = Art.Outfit(Pal.TAN, Pal.BROWN, Pal.LIGHTGREY)
    val FLINT = Art.Outfit(Pal.YELLOW, Pal.ORANGE, Pal.INK, Pal.DARKGREY)
    val JUNIPER = Art.Outfit(Pal.DARKGREEN, Pal.TEAL, Pal.RED)
    val BARON = Art.Outfit(Pal.INK, Pal.PURPLE, Pal.LIGHTGREY, Pal.INK)
    val GUARD = Art.Outfit(Pal.NAVY, Pal.GREY, Pal.INK, Pal.NAVY)
    val HIKER = Art.Outfit(Pal.BROWN, Pal.GREEN, Pal.INK)
    val SKIER = Art.Outfit(Pal.SKY, Pal.RED, Pal.GOLD)
    val TINKER = Art.Outfit(Pal.YELLOW, Pal.PURPLE, Pal.BROWN)
    val WELDER = Art.Outfit(Pal.GREY, Pal.ORANGE, Pal.INK)
    val DJ = Art.Outfit(Pal.PINK, Pal.INK, Pal.PURPLE)
    val RANGER = Art.Outfit(Pal.DARKGREEN, Pal.BROWN, Pal.BROWN)
}

/** Builds one map. */
class MB(val g: Game, val m: GameMap) {
    val p get() = g.player

    fun warp(x: Int, y: Int, to: String, tx: Int, ty: Int) { m.warps.add(Warp(x, y, to, tx, ty)) }
    fun sign(x: Int, y: Int, text: String) { m.signs[m.key(x, y)] = text }
    fun onTile(x: Int, y: Int, s: Script) { m.tileScripts[m.key(x, y)] = s }
    fun trigger(x: Int, y: Int, active: (Player) -> Boolean, s: Script) { m.triggers.add(Trigger(x, y, active, s)) }
    fun enc(species: Int, min: Int, max: Int, weight: Int) { m.encounters.add(Encounter(species, min, max, weight)) }

    fun npc(id: String, x: Int, y: Int, o: Art.Outfit, dir: Int = 0, wander: Boolean = false, boss: Boolean = false,
            visible: (Player) -> Boolean = { true }, s: Script) {
        m.npcs.add(Npc(id, x, y, o, dir, wander, boss = boss, visible = visible, script = s))
    }

    fun talker(id: String, x: Int, y: Int, o: Art.Outfit, vararg lines: String, dir: Int = 0, wander: Boolean = false) =
        npc(id, x, y, o, dir, wander) { for (l in lines) say(l) }

    /** Something to pick up. A key item just sets a flag (like "gear_1"). */
    fun item(id: String, x: Int, y: Int, item: Item?, qty: Int = 1, keyName: String = "") {
        m.npcs.add(Npc("item_$id", x, y, isItem = true, visible = { !it.has("got_$id") }, script = {
            act { it.player.set("got_$id") }
            if (item != null) {
                act { it.player.bag[item.ordinal] += qty }
                jingle(Song.ITEM)
                say("You found ${if (qty > 1) "$qty ${item.label}S" else "a ${item.label}"}!")
            } else {
                act { it.player.set(id) }
                jingle(Song.ITEM)
                say("You found $keyName!")
            }
        }))
    }

    /** A mechanic who battles you once. */
    fun trainer(id: String, x: Int, y: Int, dir: Int, o: Art.Outfit, name: String, team: List<Pair<Int, Int>>,
                before: String, after: String, prize: Int, kind: BattleKind = BattleKind.TRAINER, boss: Boolean = false,
                visible: (Player) -> Boolean = { true }, rematch: Boolean = kind == BattleKind.TRAINER && !boss,
                doubles: Boolean = false, onWin: Script? = null) {
        npc(id, x, y, o, dir, boss = boss, visible = visible) {
            if (!p.has("beat_$id")) {
                say("$name: $before")
                val won = fight(g, kind, name, o, team, after, prize, m.scene, doubles)
                if (won) {
                    act { it.player.set("beat_$id"); it.player.set("again_$id") }
                    if (onWin != null) onWin()
                    act { it.autosave() }
                }
            } else if (rematch && !p.has("again_$id")) {
                say("$name: " + Rematch.LINES.random())
                if (!yesNo("Battle $name again?")) { say("$name: Scared? Fair enough. I'll be here!"); return@npc }
                val top = p.team.maxOfOrNull { it.level } ?: 5
                val boosted = team.map { (sp, lv) -> sp to maxOf(lv + 2, top - 1).coerceAtMost(Robot.MAX_LEVEL) }
                val won = fight(g, kind, name, o, boosted, Rematch.WIN.random(), prize + boosted.sumOf { it.second } * 3, m.scene, doubles)
                if (won) act { it.player.set("again_$id"); it.autosave() }
            } else say("$name: $after" + if (rematch) " Rest at a Repair Bay and I'll want a rematch!" else "")
        }
    }

    /** The Repair Bay helpers: repairs, shop and workshop. */
    fun bayPeople(town: String, outX: Int, outY: Int) {
        npc("medic", 4, 2, Outfits.MEDIC) {
            say("MEDIC MAY: Welcome to the Repair Bay! Shall I repair your robots? It's free!")
            if (yesNo("Repair your robots?")) {
                act { it.player.healAll(); it.player.refreshRematches(); it.player.healMap = town; it.player.healX = outX; it.player.healY = outY }
                act { it.audio.sfx(Sfx.HEAL) }
                jingle(Song.HEAL)
                say("MEDIC MAY: All done! Your robots are as good as new. Come back any time!")
                act { it.autosave() }
            } else say("MEDIC MAY: Okay. Take care out there!")
        }
        npc("clerk", 1, 2, Outfits.CLERK) {
            say("SHOPKEEPER: Hello! Need some supplies?")
            shop(g)
        }
        npc("mac", 8, 2, Outfits.MECH) { workshop(g) }
        onTile(5, 1) { dock(g) }
    }
}

suspend fun SequenceScope<Step>.fight(g: Game, kind: BattleKind, name: String, o: Art.Outfit?, team: List<Pair<Int, Int>>,
                                      winLine: String, prize: Int, scene: Scene, doubles: Boolean = false): Boolean =
    fightRobots(g, kind, name, o, team.map { Robot(Dex.get(it.first), it.second) }, winLine, prize, scene, doubles)

suspend fun SequenceScope<Step>.fightRobots(g: Game, kind: BattleKind, name: String, o: Art.Outfit?, team: List<Robot>,
                                            winLine: String, prize: Int, scene: Scene, doubles: Boolean = false): Boolean {
    battleIntro()
    val b = BattleStep(BattleSetup(kind, team, scene, name, o, winLine, prize, doubles))
    yield(b)
    afterBattle(g, b.outcome, team, kind)
    return b.outcome == Outcome.WIN
}

object Maps {
    val NAMES = mapOf(
        "home" to "YOUR HOUSE", "lab" to "WREN'S LAB", "rivet" to "RIVET VILLAGE", "bay_rivet" to "REPAIR BAY",
        "route1" to "COPPER MEADOW", "sparkton" to "SPARKTON", "bay_spark" to "REPAIR BAY", "route2" to "FROSTPINE WOODS",
        "cave" to "CRYSTAL CAVE", "emberton" to "EMBERTON", "bay_ember" to "REPAIR BAY", "ridge" to "MAGMA RIDGE",
        "tower" to "VOLT TOWER", "hills" to "COPPER HILLS", "pass" to "FROSTPINE PASS", "flats" to "CINDER FLATS",
        "customlab" to "CUSTOM LAB", "arena_rivet" to "RIVET ARENA", "arena_spark" to "SPARKTON ARENA", "arena_ember" to "EMBERTON ARENA"
    ) + Stages.NAMES

    fun build(g: Game, id: String): GameMap {
        val rows = ROWS[id] ?: Stages.ROWS[id] ?: BAY.takeIf { id.startsWith("bay_") } ?: ARENA.takeIf { id.startsWith("arena_") } ?: ROWS.getValue("rivet")
        val song = Stages.song(id) ?: when (id) {
            "rivet", "sparkton", "emberton", "home", "lab" -> Song.TOWN
            "bay_rivet", "bay_spark", "bay_ember", "arena_rivet", "arena_spark", "arena_ember" -> Song.TOWN
            "cave", "tower" -> Song.CAVE
            else -> Song.ROUTE
        }
        val scene = Stages.scene(id) ?: when (id) {
            "route2", "pass" -> Scene.WOODS; "cave" -> Scene.CAVE; "ridge", "flats" -> Scene.RIDGE; "tower" -> Scene.TOWER
            "route1", "hills" -> Scene.MEADOW; else -> Scene.TOWN
        }
        val m = GameMap(id, NAMES[id] ?: id.uppercase(), song, scene, rows)
        m.indoor = id in Stages.INDOOR || id in setOf("customlab", "home", "lab", "bay_rivet", "bay_spark", "bay_ember", "tower", "arena_rivet", "arena_spark", "arena_ember")
        val b = MB(g, m)
        when (id) {
            "home" -> home(b)
            "lab" -> lab(b)
            "rivet" -> rivet(b)
            "bay_rivet" -> { b.warp(4, 7, "rivet", 9, 12); b.warp(5, 7, "rivet", 10, 12); b.bayPeople("rivet", 9, 12) }
            "route1" -> route1(b)
            "sparkton" -> sparkton(b)
            "bay_spark" -> { b.warp(4, 7, "sparkton", 9, 9); b.warp(5, 7, "sparkton", 10, 9); b.bayPeople("sparkton", 9, 9) }
            "route2" -> route2(b)
            "cave" -> cave(b)
            "emberton" -> emberton(b)
            "bay_ember" -> { b.warp(4, 7, "emberton", 9, 9); b.warp(5, 7, "emberton", 10, 9); b.bayPeople("emberton", 9, 9) }
            "ridge" -> ridge(b)
            "tower" -> tower(b)
            "hills" -> hills(b)
            "customlab" -> { b.warp(4, 7, "sparkton", 13, 5); b.warp(5, 7, "sparkton", 13, 5); b.customLab() }
            "pass" -> pass(b)
            "flats" -> flats(b)
            "arena_rivet" -> { b.warp(4, 7, "rivet", 13, 16); b.warp(5, 7, "rivet", 14, 16); b.arena(1) }
            "arena_spark" -> { b.warp(4, 7, "sparkton", 14, 14); b.warp(5, 7, "sparkton", 15, 14); b.arena(2) }
            "arena_ember" -> { b.warp(4, 7, "emberton", 14, 14); b.warp(5, 7, "emberton", 15, 14); b.arena(3) }
            else -> Stages.build(b, id)
        }
        return m
    }

    private val BAY = listOf(
        "IIIIIIIIII",
        "k___HP___k",
        "__________",
        "XX______XX",
        "__________",
        "__________",
        "p________p",
        "____ee____"
    )

    private val ARENA = listOf(
        "IIIIIIIIII",
        "p__k__k__p",
        "__________",
        "m________m",
        "__________",
        "m________m",
        "p________p",
        "____ee____"
    )

    val ROWS: Map<String, List<String>> = mapOf(
        "arena_rivet" to ARENA, "arena_spark" to ARENA, "arena_ember" to ARENA,
        "customlab" to listOf(
            "IIIIIIIIII",
            "kMMM__MMMk",
            "__________",
            "_m______m_",
            "__________",
            "__________",
            "p________p",
            "____ee____"
        ),
        "hills" to listOf(
            "TTTTTTTTT==TTTTTTTTT",
            "T*.......==.......*T",
            "T.,,,,...==...,,,,.T",
            "T.,,,,...==...,,,,.T",
            "T........==........T",
            "T..S.....==.....o..T",
            "T..========........T",
            "T..==TTTTTTTTTTTTTTT",
            "T,,==,,,,,,.......*T",
            "T,,==,,,,,,....o...T",
            "T..==.......TTTTTTTT",
            "T..==.......T.....*T",
            "T..==..o....T.,,,..T",
            "T..==.......T.,,,..T",
            "T..==..............T",
            "T..=============...T",
            "TTTTTTTTTTTTTT==TTTT",
            "T*....,,,,,...==...T",
            "T.....,,,,,...==.o.T",
            "T~~~..,,,,,...==...T",
            "T~~~~.........==...T",
            "T~~~~..S......==,,,T",
            "T~~~..........==,,,T",
            "T........=======,,,T",
            "T........=======...T",
            "T..,,,,..==........T",
            "T..,,,,..==..,,,,..T",
            "T..,,,,..==..,,,,..T",
            "T........==........T",
            "T.S......==......*.T",
            "T........==........T",
            "TTTTTTTTT==TTTTTTTTT"
        ),
        "pass" to listOf(
            "YYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYY",
            "YnnnnnnnnnnnonnnnnnnnnnYnnnnnnYnnnnY",
            "Ynvvvn============nnnnnnnnnnnvYvvnnY",
            "Ynvvvn============nn~~~~~nnnnvYvvnnY",
            "Ynvvvn==nnnnnnYn==nn~~~~~nnnnvYvvnnY",
            "Ynnnnn==nvvvvvnn==nn~~~~~nnnnnYYYYnY",
            "YnSnnn==nvvvvvnn==nn~~~~~nnnnnnnnnnY",
            "========nvvvvvnn==nnnnnnnn==========",
            "========nvvvvvnn==Ynnnnnnn==========",
            "Ynnnnnnnnvvvvvnn==nvvvvvnn==YYnnnnnY",
            "Ynnnnnnnnnnnnnnn==nvvvvvnY==YYnnnSnY",
            "YnvvvvnnnnYYYYnn==nvvvvvnn==nvvvvvnY",
            "YnvvvvnnYnYYYYnn============nvvvvvnY",
            "YnvvvvnnnnYYYYnn============nvvvvvnY",
            "YnnnnonnnnYYYYnnnnnnnnnnnnnnnnnnnnnY",
            "YYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYY"
        ),
        "flats" to listOf(
            "BBBBBBBBB==BBBBBBBBB",
            "Baaaaaaaa==aSaaaaaaB",
            "Ba;;;;aaa==aa;;;;;aB",
            "Ba;;;;aaa==aa;;;;;aB",
            "Ba;;;;aaa==aa;;;;;aB",
            "Baaaaaaaa==aaaaaaaaB",
            "BaBBBBBBB==aaaaaoaaB",
            "Baaaaaaaa==aaaaaaaaB",
            "Baaaaaaaa==aLLLLLLaB",
            "Ba;;;;;aa==aLLLLLLaB",
            "Ba;;;;;aa==aLLLLLLaB",
            "Ba;;;;;aa=======aaaB",
            "Ba;;;;;aa=======aaaB",
            "BaaaaaaaaaaBBB==BBBB",
            "Baaoaaaaaaaaaa==aaaB",
            "Baaaaaaaaaaa;;==;;aB",
            "BLLLLLLLaaaa;;==;;aB",
            "BLLLLLLLaaaa;;==;;aB",
            "Baaaaaaaaaaa;;==;;aB",
            "BBBBBBBBBaaaaa==aaaB",
            "Baaaaaaaa=======aaaB",
            "Baaaaaaaa=======LLLB",
            "Ba;;;;;aa==aLLLLLLLB",
            "Ba;;;;;aa==aaaaaaaaB",
            "Ba;;;;;aa==aaaaaaaaB",
            "Ba;;;;;aa==aa;;;;;aB",
            "BaaaaaaaL==aa;;;;;aB",
            "BaaaaaaaL==aa;;;;;aB",
            "Baaaoaaaa==aaaaaaaaB",
            "BaaaaaaSa==aaaaaaoaB",
            "Baaaaaaaa==aaaaaaaaB",
            "BBBBBBBBB==BBBBBBBBB"
        ),
        "home" to listOf(
            "IIIIIIIIII",
            "kk____p__z",
            "__________",
            "__mm______",
            "__________",
            "__________",
            "p________p",
            "____ee____"
        ),
        "lab" to listOf(
            "IIIIIIIIII",
            "kkk_____kk",
            "______MMM_",
            "__________",
            "_mm_______",
            "__________",
            "p________p",
            "____ee____"
        ),
        "bay_rivet" to BAY, "bay_spark" to BAY, "bay_ember" to BAY,
        "rivet" to listOf(
            "TTTTTTTTT==TTTTTTTTT",
            "T*.......==.......*T",
            "T.RRRRR..==.UUUUUU.T",
            "T.RRRRR..==.UUUUUU.T",
            "T.#wDw#..==.#wwDw#.T",
            "T...=....==....=...T",
            "T...============...T",
            "T........==........T",
            "T.S......==.....*..T",
            "T......QQQQQQ......T",
            "T~~~...QQQQQQ..*...T",
            "T~~~~..#wDDw#......T",
            "T~~~~....==........T",
            "T~~~.......AAAAAAS.T",
            "T*.........AAAAAA..T",
            "T..*.......#wDDw#..T",
            "T..................T",
            "TTTTTTTTTTTTTTTTTTTT"
        ),
        "route1" to listOf(
            "TTTTTTTTT==TTTTTTTTT",
            "TTTTTTTTT==TTTTTTTTT",
            "TTTTTTTTT==TTTTTTTTT",
            "TTTTT....==....TTTTT",
            "TTfffffffGGfffffffTT",
            "T.VVVV...==........T",
            "T.VVVV...==..,,,,..T",
            "T.#wd#...==..,,,,..T",
            "T........==..,,,,..T",
            "T.S......==........T",
            "T,,,,....==....,,,.T",
            "T,,,,....==....,,,.T",
            "T,,,,....==....,,,.T",
            "T........==........T",
            "T....o...==...o....T",
            "T..,,,,,.==........T",
            "T..,,,,,.==...,,,,.T",
            "T..,,,,,.==...,,,,.T",
            "T........==...,,,,.T",
            "T.,,,....==........T",
            "T.,,,....==....*...T",
            "T*.......==.....*..T",
            "T..,,,,..==..,,,,..T",
            "T..,,,,..==..,,,,..T",
            "T..,,,,..==..,,,,..T",
            "T........==........T",
            "T.S......==......o.T",
            "T*.......==........T",
            "T........==........T",
            "TTTTTTTTT==TTTTTTTTT"
        ),
        "sparkton" to listOf(
            "TTTTTTTTTTTTTTTTTTTT",
            "T..*.........*.....T",
            "T.UUUUU....RRRRR...T",
            "T.UUUUU....RRRRR...T",
            "T.#wdw#....#wDw#...T",
            "T..................T",
            "T......QQQQQQ......T",
            "T......QQQQQQ......T",
            "T......#wDDw#......T",
            "T........===========",
            "T........===========",
            "T.S......==.AAAAAA.T",
            "T........==.AAAAAA.T",
            "T..*.....==.#wDDw#.T",
            "T........==..S.....T",
            "T*.......==.......*T",
            "T........==........T",
            "TTTTTTTTT==TTTTTTTTT"
        ),
        "route2" to listOf(
            "YYYYYYYYYYYYYYYYYYYYYYYYYYYYYY",
            "YYYYYBBBBBBYYYYYY~~YYYYYYYYYYY",
            "YnnnnBBBEBBnnnnnn~~nnnnnnnnnnY",
            "Ynvvvnnnnnnnvvvnn~~nnvvvvnnnnY",
            "Ynvvvnnnnnnnvvvnn~~nnvvvvnnnnY",
            "Ynnnnnnnnnnnnnnnn~~nnvvvvnnnnY",
            "YnnnnYnnnvvvnnnnn~~nnnnnnnnnnY",
            "YnnnnnnnnvvvnnnnY~~nnnnnnnnnnY",
            "Ynnnnnnnnnnnnnnnn~~nnnnnnnnnnY",
            "================Gbb===========",
            "================Gbb===========",
            "Ynnnnnnnnnnnnnnnn~~nnnnnnnnnnY",
            "Ynvvvvnnnnnnnnnnn~~nnnvvvnnnnY",
            "Ynvvvvnnnnnvvvnnn~~nnnvvvnnnnY",
            "Ynvvvvnnnnnvvvnnn~~nnnnnnnnnnY",
            "YnnnnnnYnnnvvvnnn~~nnnnnnYnnnY",
            "Ynnnnnnnnnnnnnnnn~~nnnnnnnnnnY",
            "YnnYnnnnnnYnnnnnn~~nnnnYnnnnnY",
            "YnnnnnnnnnnnnnnnY~~YnnnnnnnnnY",
            "YYYYYYYYYYYYYYYYYYYYYYYYYYYYYY"
        ),
        "cave" to listOf(
            "CCCCCCCCCCCCCC",
            "CCCCCKcccKCCCC",
            "CCCKcccccccKCC",
            "CCcccccccccccC",
            "CCcccKcccKcccC",
            "CCccccccccccCC",
            "CKcccccccccccC",
            "CCccccKcccccCC",
            "CCCcccccccccCC",
            "CCCCcccccccCCC",
            "CCCCCchcccCCCC",
            "CCCCCCCCCCCCCC"
        ),
        "emberton" to listOf(
            "TTTTTTTTT==TTTTTTTTT",
            "T........==........T",
            "T.RRRRR..==..VVVVV.T",
            "T.RRRRR..==..VVVVV.T",
            "T.#wdw#..==..#wdw#.T",
            "T........==........T",
            "T......QQQQQQ......T",
            "T......QQQQQQ......T",
            "T......#wDDw#......T",
            "================G===",
            "================G===",
            "T.S......==.AAAAAA.T",
            "T........==.AAAAAA.T",
            "T..*.....==.#wDDw#.T",
            "T........==.....S..T",
            "T*...........*.....T",
            "T..................T",
            "TTTTTTTTTTTTTTTTTTTT"
        ),
        "ridge" to listOf(
            "BBBBBBBBBBBBBBBBBBBB",
            "BBBBBBZZZZZZZZBBBBBB",
            "BBBBBBZZZZZZZZBBBBBB",
            "BBBBBBZZZDZZZZBBBBBB",
            "BBBBBBBBaGaBBBBBBBBB",
            "Baaaaaaaa=aaaaaaaaaB",
            "Ba;;;;aaa==aaa;;;;aB",
            "Ba;;;;aaa==aaa;;;;aB",
            "BaaaaaaLL==LLaaaaaaB",
            "BaoaaaaLL==LLaaaoaaB",
            "Baaaaaaaa==aaaaaaaaB",
            "Ba;;;aaaa==aaaa;;;aB",
            "Ba;;;aaaa==aaaa;;;aB",
            "Ba;;;aaaa==aaaa;;;aB",
            "BaaaaaaaaaaaaaaaaaaB",
            "BLLLLaaaa==aaaaLLLLB",
            "BLLLLaaaa==aaaaLLLLB",
            "Baaaaa;;;==;;;aaaaaB",
            "Baoaaa;;;==;;;aaaoaB",
            "Baaaaa;;;==;;;aaaaaB",
            "Baaaaaaaa==aaaaaaaaB",
            "Ba;;;;aaa==aaa;;;;aB",
            "Ba;;;;aaa==aaa;;;;aB",
            "BaaaaaaLL==LLaaaaaaB",
            "BaaaaaaLL==LLaaaaaaB",
            "Baaoaaaaa==aaaaaoaaB",
            "Baaaaaaaa==aaaaaaaaB",
            "Baaaaaaaa==aaaaaaaaB",
            "Baaaaaaaa==aaaaaaaaB",
            "BBBBBBBBB==BBBBBBBBB"
        ),
        "tower" to listOf(
            "ZZZZZZZZZZZZ",
            "ZqqqqqqqqqqZ",
            "ZqqqqqqqqqqZ",
            "ZqqZZqqZZqqZ",
            "ZqqqqqqqqqqZ",
            "ZqqqqqqqqqqZ",
            "ZZZZqqqqZZZZ",
            "ZqqqqqqqqqqZ",
            "ZqqqqqqqqqqZ",
            "ZqqqqqqqqqqZ",
            "ZqqqqqqqqqqZ",
            "ZZZZZeeZZZZZ"
        )
    )

    // ---------- Your house ----------

    private fun home(b: MB) = with(b) {
        warp(4, 7, "rivet", 4, 5); warp(5, 7, "rivet", 4, 5)
        npc("gran", 5, 3, Outfits.GRAN, dir = 0) {
            when {
                !p.has("starter") -> say("GRAN: Morning, ${p.name}! Professor Wren is waiting for you at the lab, the one with the blue roof.",
                    "GRAN: Today's the day you get your very own robot!")
                !p.has("badge_1") -> say("GRAN: Your robot looks happy! If it gets tired, take it to the REPAIR BAY with the green roof.")
                !p.has("saved") -> say("GRAN: I heard you've been beating bosses! I'm so proud of you, ${p.name}.")
                else -> say("GRAN: My grandchild, the Sparkbot Champion! Have a biscuit.")
            }
            if (p.has("starter") && !p.has("m_parcel")) {
                say("GRAN: Oh, before you go! Could you take this parcel to INVENTOR IZZY? She has a lab in Sparkton.",
                    "GRAN: It's a birthday cake. Don't eat it on the way!")
                startMission("parcel")
            }
            if (p.team.isNotEmpty() && p.team.any { it.hp < it.maxHp }) {
                say("GRAN: Oh, your robots look tired. Let me give them a polish.")
                act { it.player.healAll() }
                jingle(Song.HEAL)
                say("Your robots are fully repaired!")
            }
        }
        onTile(9, 1) { say("Your bed. Still a bit warm.") }
    }

    // ---------- Professor Wren's lab ----------

    private val STARTERS = listOf(Dex.ZIPPIT, Dex.GEARPUP, Dex.FURNOX)

    private fun lab(b: MB) = with(b) {
        warp(4, 7, "rivet", 15, 5); warp(5, 7, "rivet", 15, 5)
        npc("prof", 4, 2, Outfits.PROF) {
            when {
                !p.has("met_prof") -> {
                    say("PROF WREN: Ah, ${p.name}! Welcome to my lab. This land is full of friendly robots called SPARKBOTS.",
                        "PROF WREN: Robots come in three classes, just like boxers.",
                        "PROF WREN: LIGHT robots are quick and hard to hit. HEAVY robots are slow but very strong. MIDDLE robots are a bit of both.",
                        "PROF WREN: Every robot has a power type too. Each type is strong against two types and weak against two others.",
                        "PROF WREN: There are three capsules on the table. Pick the robot you like best!")
                    act { it.player.set("met_prof") }
                }
                !p.has("starter") -> say("PROF WREN: Go on, pick a capsule from the table!")
                !p.has("badge_1") -> say("PROF WREN: The MILLER in Copper Meadow needs help with his mill. Help him, and the gate to FOREMAN FLINT's yard will open.",
                    "PROF WREN: Beat FOREMAN FLINT and you can travel on to Sparkton!")
                !p.has("champion") -> say("PROF WREN: BARON VOLT wants to collect every robot in the land for his tower. Three bosses stand in your way. I believe in you!")
                !p.has("saved") -> say("PROF WREN: BOSS GRIMWRENCH is after the GREAT SPARK itself! Take the road east of Emberton to the coast. Be careful, ${p.name}.")
                else -> say("PROF WREN: Champion ${p.name}! Thank you for saving the robots. More robots are waiting to be discovered, I'm sure of it!")
            }
        }
        talker("aide", 1, 5, Outfits.AIDE,
            "AIDE: Type tip! Every type is strong against two types and weak against two others.",
            "AIDE: HEAT beats FROST and SPARK. FROST beats SPARK and MAGNET. SPARK beats MAGNET and IMPACT.",
            "AIDE: MAGNET beats IMPACT and SONIC. IMPACT beats SONIC and HEAT. SONIC beats HEAT and FROST. Phew!", wander = true)
        for ((i, sp) in STARTERS.withIndex()) {
            onTile(6 + i, 2) {
                val s = Dex.get(sp)
                if (!p.has("met_prof")) { say("A robot capsule. Better talk to the professor first."); return@onTile }
                if (p.has("starter")) { say("This capsule is empty now. Its robot went to a new home."); return@onTile }
                if (p.owned.contains(sp)) return@onTile
                act { it.player.seen.add(sp) }
                yield(DexEntry(s, true))
                if (yesNo("Choose ${s.name}, the ${s.wclass.label} ${s.type.label} robot?")) {
                    act {
                        val r = Robot(s, 5)
                        it.player.add(r)
                        it.player.set("starter")
                        it.player.set("starter_$sp")
                    }
                    jingle(Song.FRIEND)
                    say("${s.name} jumped out of the capsule and beeped happily!")
                    say("PROF WREN: A fine choice! Here, take these too.")
                    act { it.player.bag[Item.CHIP.ordinal] += 5; it.player.bag[Item.KIT.ordinal] += 3 }
                    jingle(Song.ITEM)
                    say("You got 5 LINK CHIPS and 3 REPAIR KITS!",
                        "PROF WREN: Wild robots live in the long grass. Battle one until it's tired, then offer it a LINK CHIP to make friends.",
                        "PROF WREN: Press MENU to see your team and bag, and to save your game.",
                        "PROF WREN: Now off you go! Copper Meadow is north of the village.")
                    act { it.autosave() }
                    rivalBattle(g, 1, Scene.TOWN)
                }
            }
        }
        onTile(0, 1) { say(*Lore.WREN_NOTES.toTypedArray()) }
    }

    // ---------- Rivet Village ----------

    private fun rivet(b: MB) = with(b) {
        warp(4, 4, "home", 4, 6); warp(15, 4, "lab", 4, 6)
        warp(9, 11, "bay_rivet", 4, 6); warp(10, 11, "bay_rivet", 5, 6)
        warp(9, 0, "route1", 9, 28); warp(10, 0, "route1", 10, 28)
        warp(13, 15, "arena_rivet", 4, 6); warp(14, 15, "arena_rivet", 5, 6)
        sign(2, 8, "RIVET VILLAGE. Where every robot story begins.")
        sign(17, 13, "RIVET POND. Please don't feed the ducks bolts.")
        for (x in 9..10) trigger(x, 1, { !it.has("starter") }) {
            say("PROF WREN: Wait, ${p.name}! Wild robots live in the long grass out there.",
                "PROF WREN: Come to my lab first and I'll give you a robot of your own. It's the one with the blue roof!")
            act { it.player.y = 2; it.player.dir = 0 }
        }
        talker("girl", 4, 15, Outfits.GIRL, "My robot polishes itself every morning. I wish I could do that!", wander = true)
        talker("man", 6, 14, Outfits.MAN,
            "Want to make your robots stronger? Battle to level them up, or visit MAC at the Workshop for upgrade parts.", wander = true)
        talker("fan", 16, 16, Outfits.KID, "The tent with the stripy roof is the ARENA! Beat five trainers in a row to win a prize.")
        storyRivet()
    }

    // ---------- Copper Meadow ----------

    private fun route1(b: MB) = with(b) {
        warp(9, 29, "rivet", 9, 1); warp(10, 29, "rivet", 10, 1)
        warp(9, 0, "hills", 9, 30); warp(10, 0, "hills", 10, 30)
        m.gateFlag = "gate1"
        m.gateText = "The gate is locked. A sign says: KEY WITH THE MILLER."
        enc(Dex.ZIPPIT, 2, 4, 28); enc(Dex.CHIRPO, 2, 4, 26); enc(Dex.EMBERBUG, 3, 5, 20); enc(Dex.GEARPUP, 3, 5, 16); enc(Dex.FLURRIX, 3, 4, 10)
        enc(Dex.BLEEPDOME, 3, 5, 8); enc(Dex.DUSTDISC, 3, 5, 8); enc(Dex.SKITTLEG, 3, 5, 6)
        sign(2, 9, "COPPER MEADOW. NORTH: THE OLD MILL AND SPARKTON.")
        sign(2, 26, "TIP: Press B while walking to run.")
        item("gear_1", 16, 11, null, keyName = "a shiny MILL GEAR")
        storyRoute1()
        item("gear_3", 17, 23, null, keyName = "a tiny MILL GEAR")
        item("r1kit", 1, 27, Item.KIT, 2)
        item("r1chip", 18, 16, Item.CHIP, 2)
        npc("miller", 6, 8, Outfits.MILLER) {
            val n = p.count("gear_")
            when {
                p.has("gate1") -> say("MILLER: The mill is turning again, thanks to you! The gate to the yard is open. Good luck with FOREMAN FLINT!")
                n >= 3 -> {
                    say("MILLER: You found all three MILL GEARS! Clink, clunk... the mill is turning again!",
                        "MILLER: As promised, I've opened the gate. FOREMAN FLINT is waiting in the yard. He's tough, so be ready!")
                    act { it.player.set("gate1"); it.audio.sfx(Sfx.DOOR) }
                    say("MILLER: Oh, and take these. They might help you make friends.")
                    act { it.player.bag[Item.CHIP.ordinal] += 3 }
                    jingle(Song.ITEM)
                    say("You got 3 LINK CHIPS!")
                    act { it.autosave() }
                }
                n == 0 -> say("MILLER: Oh dear, oh dear! The storm blew the three MILL GEARS out of my mill. They're somewhere in the meadow.",
                    "MILLER: If you find all three, I'll open the gate to the yard for you. Look for anything shiny!")
                else -> say("MILLER: You've found $n of the 3 MILL GEARS. Keep looking, they glint in the sun!")
            }
        }
        trainer("tom", 6, 14, 3, Outfits.MECH, "MECHANIC TOM", listOf(Dex.CHIRPO to 4, Dex.ZIPPIT to 4),
            "Oi! New kid! My robots have been practising their winning faces all week!", "Okay, your robot's got spark. I'm only a LITTLE bit jealous.", 80)
        trainer("pip", 14, 20, 2, Outfits.KID, "YOUNGSTER PIP", listOf(Dex.EMBERBUG to 5),
            "My EMBERBUG is so hot it makes toast just by looking at bread!", "Aww. EMBERBUG says it was letting you win. It wasn't.", 60)
        // Foreman Flint, the first boss
        for (x in 9..10) trigger(x, 3, { it.has("gate1") && !it.has("beat_flint") }) {
            say("FOREMAN FLINT: Stop right there! Nobody gets through my yard without a battle.",
                "FOREMAN FLINT: My robots are built tough. Tougher than my sandwiches, and those have BOLTS in.")
            val won = fight(g, BattleKind.BOSS, "FOREMAN FLINT", Outfits.FLINT, listOf(Dex.GEARPUP to 7, Dex.IRONHULK to 9),
                "Ha! You've got real talent, kid.", 300, Scene.MEADOW)
            if (won) {
                act { it.player.set("beat_flint"); it.player.set("badge_1") }
                jingle(Song.BADGE)
                say("FOREMAN FLINT: That was a great battle! Take this COG BADGE. It shows you beat me fair and square.",
                    "You got the COG BADGE!",
                    "FOREMAN FLINT: Sparkton is past the Copper Hills, to the north. Off you go!")
                act { it.autosave() }
            }
        }
        npc("flint", 10, 2, Outfits.FLINT, dir = 0, boss = true, visible = { !it.has("beat_flint") }) {
            if (!p.has("gate1")) say("FOREMAN FLINT: You can't get in, the gate's locked. Ask the MILLER.")
            else say("FOREMAN FLINT: Come a bit closer if you want a battle!")
        }
        m.npcs.add(Npc("flint2", 13, 3, Outfits.FLINT, 2, visible = { it.has("beat_flint") }, script = {
            say("FOREMAN FLINT: Sparkton's up north. Tell them FLINT sent you!")
        }))
    }

    // ---------- Sparkton ----------

    private fun sparkton(b: MB) = with(b) {
        storySparkton()
        warp(9, 8, "bay_spark", 4, 6); warp(10, 8, "bay_spark", 5, 6)
        warp(19, 9, "route2", 1, 9); warp(19, 10, "route2", 1, 10)
        warp(9, 17, "hills", 9, 1); warp(10, 17, "hills", 10, 1)
        warp(13, 4, "customlab", 4, 6)
        warp(14, 13, "arena_spark", 4, 6); warp(15, 13, "arena_spark", 5, 6)
        sign(2, 11, "SPARKTON. The town of a thousand sparks.")
        sign(13, 14, "EAST: FROSTPINE WOODS.")
        talker("sk1", 5, 5, Outfits.KID, "Got a LINK CHIP? Battle a wild robot until its HP is low, then offer the chip. Low HP means a better chance!", wander = true)
        talker("sk2", 6, 14, Outfits.MAN, "Light robots dodge a lot of attacks. Heavy robots never dodge, but they hit like a steam train!", wander = true)
        talker("sk3", 4, 13, Outfits.LADY, "The ranger in Frostpine Woods only lets strong trainers cross the bridge.",
            "She says you have to beat the three mechanics in the woods first.")
        talker("sk5", 17, 5, Outfits.TINKER, "The house with the red roof is the CUSTOM LAB. Bring robot parts from battles and Izzy builds you a brand new robot!")
        talker("sk4", 14, 5, Outfits.GIRL, "You can keep six robots with you. Any more go to the ROBOT DOCK in the Repair Bay.", wander = true)
    }

    // ---------- Frostpine Woods ----------

    private fun route2(b: MB) = with(b) {
        storyRoute2()
        warp(0, 9, "sparkton", 18, 9); warp(0, 10, "sparkton", 18, 10)
        warp(29, 9, "pass", 1, 7); warp(29, 10, "pass", 1, 8)
        warp(8, 2, "cave", 6, 9)
        m.gateFlag = "gate2"
        m.gateText = "The bridge gate is shut. The RANGER has the key."
        enc(Dex.FLURRIX, 7, 10, 22); enc(Dex.FROSTJAW, 8, 11, 18); enc(Dex.VOLTBACK, 8, 11, 18); enc(Dex.MAGNIX, 8, 10, 18)
        enc(Dex.ZIPPIT, 9, 11, 14); enc(Dex.GEARPUP, 9, 11, 10); enc(Dex.PROTOCOG, 9, 11, 10); enc(Dex.SCREENIE, 9, 11, 8)
        enc(Dex.SUBMARIX, 9, 11, 6); enc(Dex.MOONROVER, 9, 11, 6)
        item("r2kit", 2, 17, Item.KIT, 3)
        item("r2super", 27, 3, Item.SUPERCHIP, 2)
        item("r2chip", 13, 4, Item.CHIP, 3)
        item("r2big", 22, 14, Item.BIGKIT, 1)
        item("r2jump", 14, 16, Item.JUMP, 1)
        trainer("mo", 4, 6, 0, Outfits.HIKER, "HIKER MO", listOf(Dex.GEARPUP to 10, Dex.IRONHULK to 10),
            "I've climbed every hill in these woods. You look like a small hill. Battle!", "I've been flattened! By a small hill!", 160,
            onWin = { act { it.player.set("woods_mo") } })
        trainer("jo", 12, 12, 1, Outfits.SKIER, "SKIER JO", listOf(Dex.FLURRIX to 10, Dex.FROSTJAW to 11),
            "Whoosh! My robots are so cool, penguins ask THEM for advice!", "Brrr. You melted my cool. And my pride.", 170,
            onWin = { act { it.player.set("woods_jo") } })
        trainer("lu", 9, 16, 3, Outfits.TINKER, "TINKER LU", listOf(Dex.MAGNIX to 10, Dex.VOLTBACK to 11),
            "I built my robots myself! Mostly. There were a few spare screws left over...", "Ah. THAT'S what the spare screws were for.", 170,
            onWin = { act { it.player.set("woods_lu") } })
        npc("ranger", 15, 8, Outfits.RANGER) {
            val n = p.count("woods_")
            when {
                p.has("gate2") -> say("RANGER: The bridge is open. RANGER JUNIPER is waiting on the other side. She's the boss of these woods!")
                n >= 3 -> {
                    say("RANGER: You beat all three mechanics in the woods? Impressive!",
                        "RANGER: A promise is a promise. I'll open the bridge gate for you.")
                    act { it.player.set("gate2"); it.audio.sfx(Sfx.DOOR) }
                    say("RANGER: Be careful. RANGER JUNIPER's robots are as cold as a snowstorm. HEAT moves might help!")
                    act { it.autosave() }
                }
                else -> say("RANGER: Only strong trainers may cross this bridge.",
                    "RANGER: Beat the three mechanics in these woods: HIKER MO, SKIER JO and TINKER LU. You've beaten $n so far.")
            }
        }
        for (y in 9..10) trigger(22, y, { !it.has("beat_juniper") }) {
            say("RANGER JUNIPER: So you crossed my bridge! Every robot in these woods trusts me to keep them safe.",
                "RANGER JUNIPER: Show me you're a trainer they can trust too!")
            val won = fight(g, BattleKind.BOSS, "RANGER JUNIPER", Outfits.JUNIPER,
                listOf(Dex.FLURRIX to 13, Dex.MAGNIX to 13, Dex.FROSTJAW to 15), "You and your robots make a great team.", 600, Scene.WOODS)
            if (won) {
                act { it.player.set("beat_juniper"); it.player.set("badge_2") }
                jingle(Song.BADGE)
                say("RANGER JUNIPER: You've earned the PINE BADGE!", "You got the PINE BADGE!",
                    "RANGER JUNIPER: Emberton is east of here, over Frostpine Pass. But BARON VOLT is up to something at the top of Magma Ridge...",
                    "RANGER JUNIPER: He wants every robot in the land for his tower. Please stop him!")
                act { it.autosave() }
            }
        }
        npc("juniper", 24, 9, Outfits.JUNIPER, dir = 2, boss = true, visible = { !it.has("beat_juniper") }) {
            say("RANGER JUNIPER: Come closer, if you're brave enough!")
        }
        m.npcs.add(Npc("juniper2", 24, 8, Outfits.JUNIPER, 0, visible = { it.has("beat_juniper") }, script = {
            say("RANGER JUNIPER: Have you been to the CRYSTAL CAVE? There's a cave mouth in the rocks near the start of the woods.",
                "RANGER JUNIPER: Legend says a robot made of light lives inside.")
        }))
    }

    // ---------- Crystal Cave ----------

    private fun cave(b: MB) = with(b) {
        warp(6, 10, "route2", 8, 3)
        storyCave()
        m.npcs.add(Npc("aurorax", 7, 2, robot = Dex.get(Dex.AURORAX), visible = { !it.owned.contains(Dex.AURORAX) && it.has("beat_vex") }, script = {
            say("A shimmering robot hums softly among the crystals. Its body glows with every colour of the sky.")
            if (yesNo("Walk up to it?")) {
                act { it.audio.sfx(Sfx.ENCOUNTER) }
                say("AURORA-X: Vrrrmmm!")
                battleIntro()
                val bs = BattleStep(BattleSetup(BattleKind.LEGEND, listOf(Robot(Dex.get(Dex.AURORAX), 22)), Scene.CAVE))
                yield(bs)
                afterBattle(g, bs.outcome)
                when (bs.outcome) {
                    Outcome.BEFRIEND -> { say("The crystals around the cave twinkle happily."); act { it.autosave() } }
                    Outcome.WIN -> say("AURORA-X powered down, then slowly lit up again. It's still here. Maybe try a LINK CHIP next time?")
                    Outcome.RUN -> say("AURORA-X is still humming among the crystals.")
                    else -> {}
                }
            }
        }))

    }

    // ---------- Emberton ----------

    private fun emberton(b: MB) = with(b) {
        storyEmberton()
        warp(0, 9, "pass", 34, 7); warp(0, 10, "pass", 34, 8)
        warp(9, 8, "bay_ember", 4, 6); warp(10, 8, "bay_ember", 5, 6)
        warp(9, 0, "flats", 9, 30); warp(10, 0, "flats", 10, 30)
        warp(14, 13, "arena_ember", 4, 6); warp(15, 13, "arena_ember", 5, 6)
        warp(19, 9, "shore", 1, 6); warp(19, 10, "shore", 1, 7)
        m.gateFlag = "badge_3"
        m.gateText = "A sign on the gate: ROAD TO THE COAST CLOSED BY ORDER OF BARON VOLT."
        sign(2, 11, "EMBERTON. Warm hearts, warmer rocks.")
        sign(16, 14, "NORTH: CINDER FLATS, MAGMA RIDGE AND THE VOLT TOWER. EAST: SALTSPRAY SHORE.")
        talker("e1", 5, 5, Outfits.MAN, "The VOLT TOWER is at the top of Magma Ridge. BARON VOLT lives there.",
            "He wants to collect every robot in the land and keep them all in his tower! That's not fair on the robots.", wander = true)
        talker("e2", 6, 15, Outfits.LADY, "Heavy robots are slow, but WOW can they take a hit. Good for long battles!", wander = true)
        talker("e3", 4, 14, Outfits.KID, "The guard at the tower wants POWER CELLS. There are three hidden on Magma Ridge!")
    }

    // ---------- Magma Ridge ----------

    private fun ridge(b: MB) = with(b) {
        warp(9, 29, "flats", 9, 1); warp(10, 29, "flats", 10, 1)
        warp(9, 3, "tower", 5, 10)
        m.gateFlag = "gate3"
        m.gateText = "A heavy door blocks the way to the tower. The GUARD can open it."
        enc(Dex.EMBERBUG, 13, 15, 18); enc(Dex.FURNOX, 13, 16, 16); enc(Dex.IRONHULK, 14, 16, 16); enc(Dex.BOOMBLOX, 13, 16, 16)
        enc(Dex.LODESTOMP, 14, 16, 16); enc(Dex.MAGNIX, 13, 15, 10); enc(Dex.CHIRPO, 13, 15, 8)
        enc(Dex.VALKYRIX, 14, 16, 5); enc(Dex.BIGBOLT, 14, 16, 6); enc(Dex.TANKTON, 14, 16, 5)
        item("cell_1", 2, 13, null, keyName = "a glowing POWER CELL")
        storyRidge()
        item("cell_3", 3, 26, null, keyName = "a warm POWER CELL")
        item("rbig", 17, 7, Item.BIGKIT, 2)
        item("rjump", 1, 28, Item.JUMP, 1)
        item("rsuper", 18, 12, Item.SUPERCHIP, 2)
        trainer("bo", 5, 10, 3, Outfits.WELDER, "WELDER BO", listOf(Dex.FURNOX to 15, Dex.EMBERBUG to 15),
            "Sparks fly when I battle! Mostly onto my eyebrows. Ready?", "You put out my fire! My eyebrows thank you.", 240)
        trainer("rox", 14, 20, 2, Outfits.DJ, "DJ ROX", listOf(Dex.CHIRPO to 15, Dex.BOOMBLOX to 16),
            "Drop the beat, BOOMBLOX! No, not on my foot!", "You won and you've got rhythm? Unfair.", 240)
        npc("guard", 11, 5, Outfits.GUARD, dir = 2) {
            val n = p.count("cell_")
            when {
                p.has("gate3") -> say("GUARD: The tower door is open. BARON VOLT is at the very top. Good luck!")
                n >= 3 -> {
                    say("GUARD: Three POWER CELLS! That's exactly what the tower door needs.",
                        "GUARD: Honestly, I don't like what the Baron is doing either. Here, I'll open the door for you.")
                    act { it.player.set("gate3"); it.audio.sfx(Sfx.DOOR) }
                    say("GUARD: Inside are two of his guards and then the Baron himself. Repair your robots first!")
                    act { it.autosave() }
                }
                else -> say("GUARD: Halt! The tower door has no power. It needs three POWER CELLS.",
                    "GUARD: You've got $n. They glow, so they're easy to spot on the dark rocks.")
            }
        }
    }

    // ---------- Copper Hills (between Copper Meadow and Sparkton) ----------

    private fun hills(b: MB) = with(b) {
        storyHills()
        warp(9, 31, "route1", 9, 1); warp(10, 31, "route1", 10, 1)
        warp(9, 0, "sparkton", 9, 16); warp(10, 0, "sparkton", 10, 16)
        enc(Dex.ZIPPIT, 4, 6, 20); enc(Dex.CHIRPO, 4, 6, 20); enc(Dex.EMBERBUG, 4, 7, 18); enc(Dex.GEARPUP, 5, 7, 16)
        enc(Dex.FLURRIX, 5, 7, 14); enc(Dex.MAGNIX, 6, 8, 7); enc(Dex.VOLTBACK, 6, 8, 5)
        enc(Dex.COMPACTO, 5, 7, 10); enc(Dex.ROBOROVER, 5, 7, 8); enc(Dex.PUNCHTRON, 6, 8, 5)
        enc(Dex.COPTOPS, 5, 7, 6); enc(Dex.SIRENIX, 6, 8, 5)
        sign(3, 5, "COPPER HILLS. NORTH: SPARKTON.")
        sign(7, 21, "TIP: Trainers out here want a rematch every time you rest at a Repair Bay.")
        sign(2, 29, "COPPER HILLS. Mind the bumpy bits.")
        item("h_kit", 17, 11, Item.KIT, 2)
        item("h_chip", 18, 8, Item.CHIP, 3)
        item("h_jump", 18, 17, Item.JUMP, 1)
        item("h_big", 5, 22, Item.BIGKIT, 1)
        trainer("pam", 12, 9, 2, Outfits.LADY, "PICNICKER PAM", listOf(Dex.CHIRPO to 6, Dex.EMBERBUG to 6),
            "You stepped on my sandwich! That means we battle. Those are the rules.", "Fine. You can have a crust.", 90)
        trainer("ned", 12, 18, 2, Outfits.MAN, "COLLECTOR NED", listOf(Dex.GEARPUP to 7, Dex.ZIPPIT to 6, Dex.FLURRIX to 6),
            "I have 400 robot stickers. Want to see? No? Then BATTLE!", "I'll add you to my sticker book. Under 'ouch'.", 110)
        trainer("twins1", 6, 13, 3, Outfits.KID, "TWINS TIM AND TAM", listOf(Dex.BLEEPDOME to 7, Dex.DUSTDISC to 7, Dex.ZIPPIT to 7),
            "TIM: We do everything together! TAM: Even battles! BOTH: 2-ON-2!", "TIM: You beat both of us. TAM: At the same time!", 140, doubles = true)
        trainer("bea", 7, 28, 1, Outfits.GIRL, "SCOUT BEA", listOf(Dex.ZIPPIT to 7),
            "I've got a badge for knots, a badge for camping, and soon a badge for beating YOU!", "No badge today. I'll make one for losing nicely.", 80)
    }

    // ---------- Frostpine Pass (between Frostpine Woods and Emberton) ----------

    private fun pass(b: MB) = with(b) {
        storyPass()
        warp(0, 7, "route2", 28, 9); warp(0, 8, "route2", 28, 10)
        warp(35, 7, "emberton", 1, 9); warp(35, 8, "emberton", 1, 10)
        enc(Dex.FLURRIX, 11, 13, 20); enc(Dex.FROSTJAW, 11, 14, 18); enc(Dex.MAGNIX, 11, 13, 16); enc(Dex.VOLTBACK, 12, 14, 16)
        enc(Dex.CHIRPO, 11, 13, 12); enc(Dex.LODESTOMP, 12, 14, 6); enc(Dex.GLACIOMECH, 12, 14, 6); enc(Dex.WHEELWARP, 12, 14, 8)
        enc(Dex.WINGLET, 12, 14, 6); enc(Dex.BLASTOFF, 11, 13, 6)
        sign(2, 6, "FROSTPINE PASS. EAST: EMBERTON.")
        sign(33, 10, "EMBERTON: JUST AHEAD. Warm toes guaranteed.")
        item("p_super", 33, 2, Item.SUPERCHIP, 2)
        item("p_big", 3, 13, Item.BIGKIT, 2)
        item("p_chip", 14, 1, Item.CHIP, 3)
        item("p_jump", 33, 14, Item.JUMP, 1)
        trainer("sal", 10, 4, 0, Outfits.SKIER, "SNOWBOARDER SAL", listOf(Dex.FLURRIX to 12, Dex.ZIPPIT to 12),
            "Dude! I just did a triple spin. Then I fell over. Battle?", "Wipeout! Totally worth it though.", 180)
        trainer("gus", 19, 5, 3, Outfits.HIKER, "ICE FISHER GUS", listOf(Dex.FROSTJAW to 13, Dex.MAGNIX to 12),
            "Shh! You'll scare the fish. Actually there are no fish. I'm just bored. Battle!", "Still no fish. Still bored. Thanks though!", 190)
        trainer("ivy", 25, 11, 2, Outfits.LADY, "ARTIST IVY", listOf(Dex.CHIRPO to 12, Dex.VOLTBACK to 13, Dex.FLURRIX to 12),
            "I'm painting the snow. It's taking ages. White on white. Let's battle instead!", "I'll paint a picture of your win. Mostly white.", 200)
        trainer("duo2", 4, 9, 0, Outfits.SKIER, "SKI CLUB SAM AND SUE", listOf(Dex.FLURRIX to 13, Dex.GLACIOMECH to 13, Dex.FROSTJAW to 13),
            "Ski Club rules: we always battle in pairs. And we always wear matching hats!", "Our hats are still matching. That's something.", 260, doubles = true)
        trainer("max", 32, 9, 2, Outfits.KID, "ROBO FAN MAX", listOf(Dex.LODESTOMP to 13),
            "My robot is the BEST. My mum said so. Want to argue?", "Okay, your robot is the best TODAY.", 170)
    }

    // ---------- Cinder Flats (between Emberton and Magma Ridge) ----------

    private fun flats(b: MB) = with(b) {
        warp(9, 31, "emberton", 9, 1); warp(10, 31, "emberton", 10, 1)
        warp(9, 0, "ridge", 9, 28); warp(10, 0, "ridge", 10, 28)
        enc(Dex.EMBERBUG, 12, 14, 20); enc(Dex.FURNOX, 12, 15, 16); enc(Dex.BOOMBLOX, 12, 14, 16); enc(Dex.CHIRPO, 12, 14, 14)
        enc(Dex.VOLTBACK, 12, 14, 12); enc(Dex.IRONHULK, 13, 15, 10); enc(Dex.BIGBOLT, 13, 15, 6); enc(Dex.WHEELWARP, 12, 14, 8)
        enc(Dex.LOCOMOTO, 13, 15, 5); enc(Dex.DIGDOZER, 13, 15, 5)
        sign(7, 29, "CINDER FLATS. NORTH: MAGMA RIDGE.")
        sign(12, 1, "Don't touch the lava. It is NOT jelly.")
        item("f_super", 1, 1, Item.SUPERCHIP, 2)
        item("f_big", 18, 24, Item.BIGKIT, 2)
        item("f_v2", 17, 14, Item.V2KIT, 1)
        item("f_jump", 2, 18, Item.JUMP, 1)
        trainer("dex", 11, 14, 2, Outfits.WELDER, "STOKER DEX", listOf(Dex.FURNOX to 14, Dex.EMBERBUG to 13),
            "Is it hot in here or is it just my robots? It's my robots.", "Cooled off. Literally.", 220)
        trainer("mel", 8, 22, 3, Outfits.DJ, "SINGER MEL", listOf(Dex.BOOMBLOX to 14, Dex.CHIRPO to 14),
            "La la LAAA! That's my battle song. It's also my only song.", "That was my sad song. I have two now.", 220)
        trainer("duo3", 17, 19, 2, Outfits.WELDER, "FORGE BROS FIZZ AND FUZZ", listOf(Dex.FURNOX to 15, Dex.WHEELWARP to 15, Dex.BIGBOLT to 15),
            "FIZZ: Two hammers! FUZZ: Two anvils! FIZZ: Two... wait, what were we doing? FUZZ: BATTLING!", "FIZZ: We got hammered. FUZZ: Ha. Good one.", 300, doubles = true)
        trainer("roo", 11, 6, 2, Outfits.TINKER, "TINKER ROO", listOf(Dex.VOLTBACK to 14, Dex.IRONHULK to 15, Dex.GEARPUP to 14),
            "I'm cousins with TINKER LU. She says you're good. I say prove it!", "Okay, LU was right. Don't tell her I said that.", 240)
    }

    // ---------- Volt Tower ----------

    private fun tower(b: MB) = with(b) {
        warp(5, 11, "ridge", 9, 4); warp(6, 11, "ridge", 9, 4)
        trainer("zed", 2, 8, 3, Outfits.GUARD, "GUARD ZED", listOf(Dex.VOLTBACK to 17, Dex.MAGNIX to 18),
            "The Baron isn't seeing visitors! He's very busy. Polishing things.", "Okay, okay! Go up. Wipe your feet.", 300, rematch = false)
        trainer("kay", 9, 4, 2, Outfits.GUARD, "GUARD KAY", listOf(Dex.LODESTOMP to 18, Dex.ZIPPIT to 18),
            "You got past ZED? ZED can't even get past a revolving door!", "The Baron is just ahead. Tell him I tried. Really hard.", 300, rematch = false)
        npc("baron", 6, 1, Outfits.BARON, dir = 0, boss = true, visible = { !it.has("beat_baron") }) {
            if (!p.has("beat_zed") || !p.has("beat_kay")) {
                say("BARON VOLT: Who let you in? GUARDS! Deal with this child!", "(Beat both guards first.)")
                return@npc
            }
            say("BARON VOLT: So, you're the one who's been beating my friends.",
                "BARON VOLT: Robots are much better off in my tower, all lined up and polished. Every single one of them!",
                "BARON VOLT: If you think robots should be free to roam, you'll have to prove it in battle!", "BARON VOLT: Also, you're standing on my good carpet.")
            val won = fight(g, BattleKind.BOSS, "BARON VOLT", Outfits.BARON,
                listOf(Dex.VOLTBACK to 20, Dex.MAGNIX to 20, Dex.LODESTOMP to 21, Dex.SOLARION to 23),
                "Maybe... robots are happiest with friends, not in a tower.", 1000, Scene.TOWER)
            if (won) {
                act { it.player.set("beat_baron"); it.player.set("badge_3"); it.player.set("champion") }
                jingle(Song.BADGE)
                say("BARON VOLT: I see it now. Your robots battle so well because they like you.",
                    "BARON VOLT: I'll open the tower and let the robots go home. Take the VOLT BADGE. You've earned it.",
                    "You got the VOLT BADGE!")
                say("BARON VOLT: There's something you should know. I didn't dream up this tower on my own.",
                    "BARON VOLT: BOSS GRIMWRENCH of the RUST RAIDERS paid for it. He wanted every robot's spark stored in one place.",
                    "BARON VOLT: He's after the power of the GREAT SPARK itself. I'm afraid he's not finished. Not by a long way.")
                say("BARON VOLT: And there's one more thing. SOLARION has been watching you. It wants to go with you.")
                act {
                    val r = Robot(Dex.get(Dex.SOLARION), 25)
                    it.player.add(r)
                }
                jingle(Song.FRIEND)
                say("The legendary SOLARION joined you!")
                say("BARON VOLT: GRIMWRENCH's gang went east, to the coast. I've opened the road out of Emberton. Go and stop him!")
                act { it.autosave() }
            }
        }
        m.npcs.add(Npc("baron2", 6, 1, Outfits.BARON, 0, visible = { it.has("beat_baron") }, script = {
            say("BARON VOLT: The robots have all gone home. It's very quiet... I might get a robot friend of my own.",
                "BARON VOLT: Not to keep in a tower. Just to have tea with.")
        }))
    }
}

/** The thank-you screen after beating Boss Grimwrench. */
class Ending : Step() {
    private var n = 0
    private val lines = listOf(
        "THE END", "", "YOU SAVED", "VOLTARIA!", "", "STORMHEART IS SAFE", "AND THE RUST RAIDERS", "ARE SAYING SORRY.", "THANK YOU FOR PLAYING!"
    )
    override fun begin(g: Game) { n = 0; g.audio.play(Song.TITLE) }
    override fun update(g: Game) {
        n++
        if (n > 120 && (g.input.pressed(Btn.A) || g.input.pressed(Btn.B) || g.tapAt(0, 0, 160, 144))) {
            g.audio.play(g.world.map.song)
            done = true
        }
    }
    override fun draw(g: Game, s: Gfx) {
        s.clear(Pal.NAVY)
        val k = (n / 6).coerceAtMost(lines.size)
        for (i in 0 until k) s.textCentre(lines[i], 80, 18 + i * 11, if (i == 3) Pal.YELLOW else Pal.WHITE)
        val bob = ((n / 15) % 2)
        val list = listOf(Dex.ZIPPIT, Dex.GEARPUP, Dex.STORMHEART, Dex.SOLARION)
        for ((i, id) in list.withIndex()) s.imageScaled(Art.robot(Dex.get(id)), 12 + i * 36, 116 - if (i % 2 == bob) 2 else 0, 24, 24)
    }
}
