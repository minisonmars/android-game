package com.sparkbots

import kotlin.random.Random

class Warp(val x: Int, val y: Int, val to: String, val tx: Int, val ty: Int)

class Trigger(val x: Int, val y: Int, val active: (Player) -> Boolean, val script: Script)

class Encounter(val species: Int, val min: Int, val max: Int, val weight: Int)

/** Someone (or something) standing on the map: a person, a robot, or an item to pick up. */
class Npc(
    val id: String,
    val homeX: Int, val homeY: Int,
    val outfit: Art.Outfit? = null,
    val faceDir: Int = 0,
    val wander: Boolean = false,
    val robot: Species? = null,
    val isItem: Boolean = false,
    val boss: Boolean = false,
    val visible: (Player) -> Boolean = { true },
    val script: Script
) {
    var x = homeX
    var y = homeY
    var dir = faceDir
    var offX = 0
    var offY = 0
    fun reset() { x = homeX; y = homeY; dir = faceDir; offX = 0; offY = 0 }
}

class GameMap(val id: String, val name: String, val song: Song, val scene: Scene, rows: List<String>) {
    val w = rows.maxOf { it.length }
    val h = rows.size
    private val tiles = Array(h) { y -> CharArray(w) { x -> rows[y].getOrElse(x) { 'T' } } }
    val warps = ArrayList<Warp>()
    val npcs = ArrayList<Npc>()
    val triggers = ArrayList<Trigger>()
    val signs = HashMap<Int, String>()
    val tileScripts = HashMap<Int, Script>()
    val encounters = ArrayList<Encounter>()
    var gateFlag = ""
    var gateText = "The gate is locked."
    var indoor = false

    fun key(x: Int, y: Int) = y * 1000 + x

    fun raw(x: Int, y: Int): Char = if (x in 0 until w && y in 0 until h) tiles[y][x] else '!'

    /** The tile, with the gate opened once its flag is set. */
    fun tile(x: Int, y: Int, p: Player): Char {
        val c = raw(x, y)
        return if (c == 'G' && gateFlag.isNotEmpty() && p.has(gateFlag)) '=' else c
    }

    fun walkable(c: Char) = c in WALK

    fun warpAt(x: Int, y: Int) = warps.firstOrNull { it.x == x && it.y == y }

    companion object {
        const val WALK = ".,;=sabcn*v_qerhDEjutlg"
        const val GRASS = ",;vug"
    }
}

class World(val g: Game) {
    lateinit var map: GameMap
    private val p get() = g.player

    // Player movement
    private var moving = false
    private var fromX = 0; private var fromY = 0
    private var progress = 0
    private var stepCount = 0
    private var heldFrames = 0
    private var bumpTimer = 0
    private var banner = 0
    private var lastDir = -1

    private val dx = intArrayOf(0, 0, -1, 1)
    private val dy = intArrayOf(1, -1, 0, 0)

    fun enter(id: String, x: Int, y: Int, dir: Int = p.dir) {
        map = Maps.build(g, id)
        p.map = id; p.x = x; p.y = y; p.dir = dir
        moving = false
        progress = 0
        for (n in map.npcs) n.reset()
        g.audio.play(map.song)
        banner = if (map.indoor) 0 else 120
        g.inWorld = true
    }

    fun npcAt(x: Int, y: Int): Npc? = map.npcs.firstOrNull { it.x == x && it.y == y && it.visible(p) }

    private fun free(x: Int, y: Int): Boolean = map.walkable(map.tile(x, y, p)) && npcAt(x, y) == null

    fun update() {
        if (bumpTimer > 0) bumpTimer--
        if (banner > 0) banner--
        wanderNpcs()
        val inp = g.input
        if (moving) {
            val run = inp.held(Btn.B)
            progress += if (run) 4 else 2
            if (progress >= 16) {
                moving = false
                progress = 0
                onStep()
            }
            return
        }
        if (inp.pressed(Btn.START)) { g.audio.sfx(Sfx.SELECT); g.run { startMenu(g) }; return }
        if (inp.pressed(Btn.A)) { interact(); return }
        val d = when {
            inp.held(Btn.UP) -> 1
            inp.held(Btn.DOWN) -> 0
            inp.held(Btn.LEFT) -> 2
            inp.held(Btn.RIGHT) -> 3
            else -> -1
        }
        if (d < 0) { heldFrames = 0; lastDir = -1; return }
        if (d != lastDir) { heldFrames = 0; lastDir = d }
        heldFrames++
        if (d != p.dir && heldFrames < 5) { p.dir = d; return }
        p.dir = d
        val nx = p.x + dx[d]; val ny = p.y + dy[d]
        if (free(nx, ny)) {
            fromX = p.x; fromY = p.y
            p.x = nx; p.y = ny
            moving = true
            progress = 0
            stepCount++
        } else if (bumpTimer == 0) {
            g.audio.sfx(Sfx.BUMP)
            bumpTimer = 18
        }
    }

    private fun onStep() {
        p.steps++
        val w = map.warpAt(p.x, p.y)
        if (w != null) {
            g.audio.sfx(Sfx.DOOR)
            g.run {
                fadeOut()
                act { it.world.enter(w.to, w.tx, w.ty); it.autosave() }
                fadeIn()
            }
            return
        }
        val t = map.triggers.firstOrNull { it.x == p.x && it.y == p.y && it.active(p) }
        if (t != null) { g.run(t.script); return }
        if (map.tile(p.x, p.y, p) in GameMap.GRASS && map.encounters.isNotEmpty() && p.team.isNotEmpty() && !g.noWild) {
            if (Random.nextInt(100) < 11) wildBattle()
        }
    }

    private fun wildBattle() {
        val total = map.encounters.sumOf { it.weight }
        var r = Random.nextInt(total)
        var e = map.encounters[0]
        for (x in map.encounters) { if (r < x.weight) { e = x; break }; r -= x.weight }
        val robot = Robot(Dex.get(e.species), Random.nextInt(e.min, e.max + 1))
        val scene = map.scene
        g.run {
            battleIntro()
            val b = BattleStep(BattleSetup(BattleKind.WILD, listOf(robot), scene))
            yield(b)
            afterBattle(g, b.outcome, listOf(robot), BattleKind.WILD)
        }
    }

    private fun interact() {
        val fx = p.x + dx[p.dir]; val fy = p.y + dy[p.dir]
        var n = npcAt(fx, fy)
        if (n == null && map.tile(fx, fy, p) == 'X') n = npcAt(fx + dx[p.dir], fy + dy[p.dir])
        if (n != null) {
            if (n.outfit != null && !n.isItem) n.dir = when (p.dir) { 0 -> 1; 1 -> 0; 2 -> 3; else -> 2 }
            g.run(n.script)
            return
        }
        val c = map.tile(fx, fy, p)
        val k = map.key(fx, fy)
        map.tileScripts[k]?.let { g.run(it); return }
        if (c == 'S') {
            val text = map.signs[k] ?: "The sign is too faded to read."
            g.run { say(text) }
            return
        }
        if (c == 'G') { g.run { say(map.gateText) }; return }
        if (c == '~' && !map.indoor) { g.run { say("The water sparkles. Robots don't like getting wet!") }; return }
        if (c == 'k') { g.run { say("Books about robots! \"How to Oil Your Bot\", \"Gears for Beginners\"...") }; return }
    }

    private fun wanderNpcs() {
        for (n in map.npcs) {
            if (n.offX != 0) n.offX += if (n.offX > 0) -2 else 2
            if (n.offY != 0) n.offY += if (n.offY > 0) -2 else 2
            if (!n.wander || n.offX != 0 || n.offY != 0 || !n.visible(p)) continue
            if (Random.nextInt(170) != 0) continue
            val d = Random.nextInt(4)
            n.dir = d
            val nx = n.x + dx[d]; val ny = n.y + dy[d]
            if (kotlin.math.abs(nx - n.homeX) > 2 || kotlin.math.abs(ny - n.homeY) > 2) continue
            if (!free(nx, ny) || (nx == p.x && ny == p.y) || (moving && nx == fromX && ny == fromY)) continue
            // Never wander into or next to a doorway, so nobody blocks the way in
            if (map.warps.any { kotlin.math.abs(it.x - nx) + kotlin.math.abs(it.y - ny) <= 1 }) continue
            n.x = nx; n.y = ny
            n.offX = -dx[d] * 16; n.offY = -dy[d] * 16
        }
    }

    // ---------- Drawing ----------

    fun playerPixel(): Pair<Int, Int> {
        if (!moving) return Pair(p.x * 16, p.y * 16)
        val ox = (p.x - fromX) * progress
        val oy = (p.y - fromY) * progress
        return Pair(fromX * 16 + ox, fromY * 16 + oy)
    }

    fun draw(s: Gfx) {
        val (ppx, ppy) = playerPixel()
        val mw = map.w * 16; val mh = map.h * 16
        val camX = if (mw <= 160) (mw - 160) / 2 else (ppx + 8 - 80).coerceIn(0, mw - 160)
        val camY = if (mh <= 144) (mh - 144) / 2 else (ppy + 8 - 72).coerceIn(0, mh - 144)
        s.clear(if (map.indoor) Pal.INK else Pal.DARKGREEN)
        val frame = (g.frame / 30).toInt()
        val x0 = Math.floorDiv(camX, 16); val y0 = Math.floorDiv(camY, 16)
        for (ty in y0..y0 + 10) for (tx in x0..x0 + 11) {
            if (tx < 0 || ty < 0 || tx >= map.w || ty >= map.h) continue
            s.image(Art.tile(map.tile(tx, ty, p), frame, tx, ty), tx * 16 - camX, ty * 16 - camY)
        }
        // People and things, top to bottom so nearer ones overlap
        val walkFrame = if (moving && progress < 8) 1 + (stepCount % 2) else 0
        val drawList = map.npcs.filter { it.visible(p) }.sortedBy { it.y }
        var playerDrawn = false
        for (n in drawList) {
            if (!playerDrawn && n.y > p.y) { drawPlayer(s, ppx - camX, ppy - camY, walkFrame); playerDrawn = true }
            val x = n.x * 16 + n.offX - camX
            val y = n.y * 16 + n.offY - camY
            when {
                n.isItem -> s.image(Art.itemBall, x, y + ((g.frame / 20) % 2).toInt())
                n.robot != null -> {
                    val bob = ((g.frame / 25) % 2).toInt()
                    s.imageScaled(Art.robot(n.robot), x - 4, y - 8 + bob, 24, 24)
                }
                n.outfit != null -> {
                    val step = if (n.offX != 0 || n.offY != 0) 1 + ((n.offX + n.offY) / 8 and 1) else 0
                    s.image(Art.person(n.outfit, n.dir, step), x, y - 2)
                    if (n.boss) s.image(Art.bossMark, x + 4, y - 11)
                }
            }
        }
        if (!playerDrawn) drawPlayer(s, ppx - camX, ppy - camY, walkFrame)

        if (banner > 0) {
            val y = if (banner > 100) -14 + (120 - banner) * 14 / 20 else if (banner < 20) -14 + banner * 14 / 20 else 0
            val w = map.name.length * Font.W + 14
            s.box(4, y + 2, w, 15)
            s.text(map.name, 11, y + 6)
        }
    }

    private fun drawPlayer(s: Gfx, x: Int, y: Int, step: Int) {
        s.image(Art.person(Art.HERO, p.dir, step), x, y - 2)
    }
}

/** The flashing screen before a battle. */
suspend fun SequenceScope<Step>.battleIntro() {
    act { it.audio.play(null); it.audio.sfx(Sfx.ENCOUNTER) }
    yield(object : Step() {
        var n = 0
        override fun begin(g: Game) { n = 0 }
        override fun update(g: Game) {
            n++
            g.fade = if ((n / 4) % 2 == 0) 0.85f else 0f
            if (n >= 28) { g.fade = 0f; done = true }
        }
    })
}

/** What happens after any battle: back to the map, or back to the Repair Bay after losing. */
suspend fun SequenceScope<Step>.afterBattle(g: Game, o: Outcome, foes: List<Robot> = emptyList(), kind: BattleKind = BattleKind.LEGEND) {
    if (o == Outcome.WIN) partDrop(g, foes, kind)
    if (o == Outcome.LOSE) {
        fadeOut()
        act {
            val p = it.player
            p.healAll()
            p.refreshRematches()
            it.world.enter(p.healMap, p.healX, p.healY, 0)
        }
        fadeIn()
        say("Your robots have been fully repaired. Be careful out there!")
        act { it.autosave() }
    } else {
        act { it.audio.play(it.world.map.song) }
    }
}
