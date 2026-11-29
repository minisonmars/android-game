package com.sparkbots

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

enum class BattleKind { WILD, TRAINER, BOSS, LEGEND }
enum class Outcome { WIN, LOSE, RUN, BEFRIEND }

/** Where the battle happens, for the background colours. */
enum class Scene(val sky: Int, val ground: Int, val pad: Int) {
    MEADOW(0xFFB8E8F8.toInt(), 0xFF88D060.toInt(), 0xFF58A840.toInt()),
    WOODS(0xFFD8ECF8.toInt(), 0xFFF0F8FF.toInt(), 0xFFB8D0E8.toInt()),
    CAVE(0xFF3A3058.toInt(), 0xFF5A5070.toInt(), 0xFF443C58.toInt()),
    RIDGE(0xFFF8C890.toInt(), 0xFFA07050.toInt(), 0xFF7A5038.toInt()),
    TOWER(0xFF282C60.toInt(), 0xFF9898A8.toInt(), 0xFF686878.toInt()),
    TOWN(0xFFB8E8F8.toInt(), 0xFFE0C890.toInt(), 0xFFC0A060.toInt()),
    BEACH(0xFFA8E0F8.toInt(), 0xFFF0D890.toInt(), 0xFFD8B868.toInt()),
    JUNGLE(0xFFB8E8C8.toInt(), 0xFF5A9A40.toInt(), 0xFF3A7A30.toInt()),
    FORTRESS(0xFF3A2A38.toInt(), 0xFF7A5A48.toInt(), 0xFF5A3A30.toInt())
}

class BattleSetup(
    val kind: BattleKind,
    val enemies: List<Robot>,
    val scene: Scene,
    val trainer: String = "",
    val outfit: Art.Outfit? = null,
    val winLine: String = "",
    val prize: Int = 0,
    val doubles: Boolean = false,
    /** A friendly battle: losing doesn't send you to a Repair Bay. */
    val friendly: Boolean = false
)

/** A battle as one step of a world script. */
class BattleStep(val setup: BattleSetup) : Step() {
    var outcome = Outcome.WIN
    private var battle: BattleView? = null
    override fun begin(g: Game) {
        val two = setup.doubles && setup.enemies.size >= 2 && g.player.team.count { !it.fainted } >= 2
        battle = if (two) DoubleBattle(g, setup, this) else Battle(g, setup, this)
    }
    override fun update(g: Game) { if (battle!!.runner.update(g)) done = true }
    override fun draw(g: Game, s: Gfx) {
        val b = battle ?: return
        b.draw(s)
        for (l in g.layers) l(s)   // menus kept on screen during the battle (like the team preview)
        b.runner.draw(g, s)
    }
}

/** Runs a function every frame for a number of frames (for animations). */
class Anim(val frames: Int, val fn: (Int) -> Unit) : Step() {
    private var n = 0
    override fun begin(g: Game) { n = 0 }
    override fun update(g: Game) { fn(n); n++; if (n >= frames) done = true }
}

class Battle(val g: Game, val setup: BattleSetup, val step: BattleStep) : BattleView {
    private val p = g.player
    private val enemies = setup.enemies
    private var pi = p.team.indexOfFirst { !it.fainted }.coerceAtLeast(0)
    private var ei = 0
    private val me get() = p.team[pi]
    private val foe get() = enemies[ei]
    private val pSt = IntArray(3)
    private val eSt = IntArray(3)
    private val joined = HashSet<Robot>()
    private var turns = 0

    // What is drawn
    private var pShown = false
    private var eShown = false
    private var pHp = 0f
    private var eHp = 0f
    private var pDx = 0; private var eDx = 0; private var pDy = 0; private var eDy = 0
    private var pFlash = 0; private var eFlash = 0
    private var eScale = 1f
    private var chip: Pair<Int, Int>? = null
    private var trainerX = -1
    private var fx: PType? = null
    private var fxFrame = 0
    private var fxOnFoe = true
    private var shake = 0

    override val runner = Runner { main() }

    private val isWild get() = setup.kind == BattleKind.WILD || setup.kind == BattleKind.LEGEND

    // ---------- The battle script ----------

    private suspend fun SequenceScope<Step>.main() {
        g.audio.play(if (setup.kind == BattleKind.BOSS || setup.kind == BattleKind.LEGEND) Song.BOSS else Song.BATTLE)
        for (r in enemies) p.seen.add(r.species.id)
        eHp = foe.hp.toFloat()
        if (isWild) {
            eShown = true
            yield(Anim(24) { eDx = (24 - it) * 3 })
            eDx = 0
            if (setup.kind == BattleKind.LEGEND) say("The legendary ${foe.name} appeared!")
            else say("A wild ${foe.name} rolled up!")
        } else {
            trainerX = 112
            say("${setup.trainer} wants to battle!")
            yield(Anim(16) { trainerX = 112 + it * 3 })
            trainerX = -1
        }
        // See who you're up against, then pick who goes first
        pi = chooseLead()
        if (!isWild) {
            eShown = true
            say("${setup.trainer} sends out ${foe.name}!")
        }
        sendOut()
        while (true) {
            val act = chooseAction()
            val ended = turn(act)
            if (ended) break
        }
        g.audio.play(null)
    }

    /** Shows the other side's robots and lets you pick who battles first. */
    private suspend fun SequenceScope<Step>.chooseLead(): Int {
        val first = p.team.indexOfFirst { !it.fainted }.coerceAtLeast(0)
        if (p.team.count { !it.fainted } <= 1) return first
        val title = if (isWild) "WHO WILL YOU SEND?" else "PICK YOUR FIRST ROBOT"
        val pk = Picker(title, { p.team.size }, rowH = 14, x = 0, y = 58, w = 160, h = 86, canCancel = false, header = 17) { s, i, x, y, _ ->
            val r = p.team[i]
            s.image(Art.typeIcon(r.species.type), x, y + 2)
            s.text(r.name, x + 12, y + 3, if (r.fainted) Pal.GREY else Pal.INK)
            s.text("L${r.level}", x + 74, y + 3)
            val f = r.hp.toFloat() / r.maxHp
            s.bar(x + 98, y + 5, 40, f, s.hpColour(f), 2)
        }
        pk.cursor = first
        yield(PushLayer { s -> drawLineup(s) })
        var chosen: Int
        while (true) {
            chosen = pick(pk)
            if (chosen >= 0 && !p.team[chosen].fainted) break
            say("${p.team[chosen.coerceAtLeast(0)].name} is out of power. Pick another robot!")
        }
        yield(PopLayer())
        return chosen
    }

    /** The other side's team, so you can plan. */
    private fun drawLineup(s: Gfx) {
        s.box(0, 0, 160, 58)
        s.rect(3, 3, 154, 11, Pal.NAVY)
        s.text(if (isWild) "A WILD ROBOT!" else "${setup.trainer}'S TEAM".take(24), 7, 5, Pal.WHITE)
        val n = enemies.size
        val slot = 152 / maxOf(n, 1)
        for ((i, r) in enemies.withIndex()) {
            val cx = 4 + slot * i + slot / 2
            s.imageScaled(Art.robot(r.species, r.mark), cx - 11, 15, 22, 22)
            s.image(Art.typeIcon(r.species.type), cx - 13, 37)
            s.text("L${r.level}", cx - 2, 38)
            s.textCentre(r.species.wclass.label.take(1) + " " + r.species.type.label.take(3), cx, 47, Pal.DARKGREY)
        }
    }

    private suspend fun SequenceScope<Step>.sendOut() {
        pSt.fill(0)
        pHp = me.hp.toFloat()
        joined.add(me)
        pShown = true
        yield(Anim(12) { pDx = -(12 - it) * 4 })
        pDx = 0
        say("Go, ${me.name}!")
    }

    private sealed class Act {
        class Fight(val slot: Int) : Act()
        class Switch(val index: Int) : Act()
        class UseItem(val item: Item, val target: Int) : Act()
        object Run : Act()
    }

    private suspend fun SequenceScope<Step>.chooseAction(): Act {
        while (true) {
            val m = ActionMenu(me.name)
            yield(m)
            when (m.answer) {
                0 -> {
                    if (me.allMoves().all { it.pp <= 0 }) return Act.Fight(-1)
                    val mm = MoveMenu(me, foe)
                    yield(mm)
                    if (mm.answer < 0) continue
                    if (me.allMoves()[mm.answer].pp <= 0) { say("No power left for that move!"); continue }
                    return Act.Fight(mm.answer)
                }
                1 -> {
                    val item = pickItem(g, battle = true) ?: continue
                    if (item == Item.CHIP || item == Item.SUPERCHIP) {
                        if (!isWild) { say("You can't make friends with someone else's robot!"); continue }
                        return Act.UseItem(item, -1)
                    }
                    val t = pickTeam(g, "USE ON WHICH ROBOT?", true)
                    if (t < 0) continue
                    val r = p.team[t]
                    if (item == Item.JUMP && !r.fainted) { say("${r.name} still has power."); continue }
                    if (item != Item.JUMP && (r.fainted || r.hp >= r.maxHp)) {
                        say(if (r.fainted) "${r.name} needs a JUMP STARTER." else "${r.name} is already fully repaired.")
                        continue
                    }
                    return Act.UseItem(item, t)
                }
                2 -> {
                    val t = pickTeam(g, "SWAP IN WHICH ROBOT?", true)
                    if (t < 0) continue
                    if (t == pi) { say("${me.name} is already battling!"); continue }
                    if (p.team[t].fainted) { say("${p.team[t].name} has no power left!"); continue }
                    return Act.Switch(t)
                }
                else -> return Act.Run
            }
        }
    }

    private fun speed(r: Robot, st: IntArray) = r.spd * stageMul(st[2])
    private fun stageMul(s: Int) = if (s >= 0) 1f + 0.35f * s else 1f / (1f - 0.35f * s)

    /** Plays one turn. Returns true if the battle is over. */
    private suspend fun SequenceScope<Step>.turn(act: Act): Boolean {
        turns++
        val foeSlot = chooseFoeMove()
        return when (act) {
            is Act.Run -> {
                if (!isWild) { say("You can't run away from a battle with a mechanic!"); return false }
                val odds = if (me.species.wclass == WClass.LIGHT) 1f else 0.5f + 0.5f * speed(me, pSt) / max(1f, speed(foe, eSt))
                if (chance(odds)) {
                    g.audio.sfx(Sfx.DOOR)
                    say("You got away safely!")
                    step.outcome = Outcome.RUN
                    return true
                }
                say("Couldn't get away!")
                return useMove(false, foeSlot) == 1
            }
            is Act.Switch -> {
                say("Come back, ${me.name}!")
                yield(Anim(10) { pDx = -it * 5 })
                pShown = false
                pi = act.index
                sendOut()
                return useMove(false, foeSlot) == 1
            }
            is Act.UseItem -> {
                p.bag[act.item.ordinal]--
                if (act.item == Item.CHIP || act.item == Item.SUPERCHIP) {
                    if (befriend(act.item)) return true
                    return useMove(false, foeSlot) == 1
                }
                val r = p.team[act.target]
                val before = r.hp
                when (act.item) {
                    Item.KIT -> r.hp = min(r.maxHp, r.hp + 30)
                    Item.BIGKIT -> r.hp = min(r.maxHp, r.hp + 100)
                    Item.JUMP -> r.hp = r.maxHp / 2
                    else -> {}
                }
                g.audio.sfx(Sfx.HEAL)
                if (r === me) yield(hpAnim(true))
                say(if (act.item == Item.JUMP) "${r.name} is back up and running!" else "${r.name} was repaired by ${r.hp - before} HP.")
                return useMove(false, foeSlot) == 1
            }
            is Act.Fight -> {
                val mine = act.slot
                val myMove = if (mine >= 0) me.allMoves()[mine].move else TIRED
                val foeMove = if (foeSlot >= 0) foe.allMoves()[foeSlot].move else TIRED
                val iGoFirst = when {
                    myMove.kind == MoveKind.QUICK && foeMove.kind != MoveKind.QUICK -> true
                    foeMove.kind == MoveKind.QUICK && myMove.kind != MoveKind.QUICK -> false
                    else -> {
                        val a = speed(me, pSt); val b = speed(foe, eSt)
                        if (a == b) Random.nextBoolean() else a > b
                    }
                }
                val r1 = useMove(iGoFirst, if (iGoFirst) mine else foeSlot)
                if (r1 != 0) return r1 == 1
                return useMove(!iGoFirst, if (iGoFirst) foeSlot else mine) == 1
            }
        }
    }

    private val TIRED = Move("tired", "TIRED TAP", PType.IMPACT, 25, 100, 1, desc = "Used when out of power.")

    private fun chooseFoeMove(): Int {
        val r = foe
        val ok = r.allMoves().indices.filter { r.allMoves()[it].pp > 0 }
        if (ok.isEmpty()) return -1
        val target = me
        if (r.hp < r.maxHp * 0.35f && chance(0.5f)) {
            val rep = ok.firstOrNull { r.allMoves()[it].move.kind == MoveKind.REPAIR }
            if (rep != null) return rep
        }
        val smart = when (setup.kind) { BattleKind.WILD -> 0.4f; BattleKind.TRAINER -> 0.65f; else -> 0.8f }
        if (!chance(smart)) return ok.random()
        var best = ok[0]
        var bestScore = -1f
        for (i in ok) {
            val m = r.allMoves()[i].move
            val score = when (m.kind) {
                MoveKind.HIT, MoveKind.QUICK -> m.power * m.type.against(target.species.type) *
                    (if (m.type == r.species.type) 1.25f else 1f) * m.accuracy / 100f
                MoveKind.REPAIR -> if (r.hp < r.maxHp / 2) 70f else 0f
                MoveKind.RAISE_ATK, MoveKind.RAISE_DEF, MoveKind.RAISE_SPD -> if (turns <= 2) 40f + Random.nextInt(20) else 10f
                else -> if (turns <= 2) 35f + Random.nextInt(20) else 10f
            } * (0.85f + Random.nextFloat() * 0.3f)
            if (score > bestScore) { bestScore = score; best = i }
        }
        return best
    }

    /** One robot uses a move. Returns 0 to carry on, 1 if the battle ended, 2 if a new robot came in. */
    private suspend fun SequenceScope<Step>.useMove(mine: Boolean, slot: Int): Int {
        val user = if (mine) me else foe
        val target = if (mine) foe else me
        val uSt = if (mine) pSt else eSt
        val tSt = if (mine) eSt else pSt
        if (user.fainted) return 0
        val move = if (slot >= 0) user.allMoves()[slot].move else TIRED
        if (slot >= 0) user.allMoves()[slot].pp--
        val who = if (mine) user.name else (if (isWild) "Wild ${user.name}" else "${setup.trainer}'s ${user.name}")
        say("$who used ${move.name}!")

        // Lunge forward
        yield(Anim(8) { val d = if (it < 4) it * 3 else (8 - it) * 3; if (mine) pDx = d else eDx = -d })
        pDx = 0; eDx = 0

        val selfMove = move.kind == MoveKind.REPAIR || move.kind == MoveKind.RAISE_ATK ||
            move.kind == MoveKind.RAISE_DEF || move.kind == MoveKind.RAISE_SPD
        if (!selfMove) {
            val hitChance = move.accuracy / 100f * (1f - target.species.wclass.dodge)
            if (!chance(hitChance)) {
                g.audio.sfx(Sfx.MISS)
                yield(Anim(10) { val d = if (it < 5) it * 2 else (10 - it) * 2; if (mine) eDx = d else pDx = -d })
                eDx = 0; pDx = 0
                val name = if (mine) target.name else target.name
                say(if (target.species.wclass == WClass.LIGHT && chance(0.6f)) "$name dodged out of the way!" else "It missed!")
                if (chance(0.5f)) say(Quips.MISS.random())
                return 0
            }
        }
        when (move.kind) {
            MoveKind.HIT, MoveKind.QUICK -> {
                val eff = move.type.against(target.species.type)
                val stab = if (move.type == user.species.type) 1.25f else 1f
                val crit = chance(0.0625f)
                val a = user.atk * stageMul(uSt[0])
                val d = target.def * stageMul(tSt[1])
                val base = ((2f * user.level / 5f + 2f) * move.power * a / max(1f, d)) / 50f + 2f
                val dmg = max(1, (base * eff * stab * (if (crit) 1.5f else 1f) * (0.85f + Random.nextFloat() * 0.15f)).toInt())
                fx = move.type; fxOnFoe = mine; fxFrame = 0
                yield(Anim(18) { fxFrame = it })
                fx = null
                target.hp = max(0, target.hp - dmg)
                g.audio.sfx(if (eff > 1f || crit) Sfx.SUPER else if (eff < 1f) Sfx.WEAK else Sfx.HIT)
                if (eff > 1f || crit) shake = 10
                yield(Anim(18) { if (mine) eFlash = 18 - it else pFlash = 18 - it })
                eFlash = 0; pFlash = 0
                yield(hpAnim(!mine))
                if (crit) say("A lucky hit!")
                if (eff > 1f) { say("It's super effective!"); if (chance(0.4f)) say(Quips.SUPER.random()) }
                else if (eff < 1f) { say("It's not very effective..."); if (chance(0.4f)) say(Quips.WEAK.random()) }
            }
            MoveKind.REPAIR -> {
                val before = user.hp
                user.hp = min(user.maxHp, user.hp + user.maxHp / 2)
                g.audio.sfx(Sfx.HEAL)
                yield(hpAnim(mine))
                say(if (user.hp == before) "But it was already fully repaired!" else "${user.name} oiled up its joints!")
            }
            else -> {
                val raise = move.kind == MoveKind.RAISE_ATK || move.kind == MoveKind.RAISE_DEF || move.kind == MoveKind.RAISE_SPD
                val st = if (raise) uSt else tSt
                val idx = when (move.kind) { MoveKind.RAISE_ATK, MoveKind.LOWER_ATK -> 0; MoveKind.RAISE_DEF, MoveKind.LOWER_DEF -> 1; else -> 2 }
                val statName = listOf("POWER", "ARMOUR", "SPEED")[idx]
                val who2 = if (raise) user.name else target.name
                val old = st[idx]
                st[idx] = clampStage(st[idx] + if (raise) 1 else -1)
                if (st[idx] == old) say("$who2's $statName won't go any ${if (raise) "higher" else "lower"}!")
                else {
                    g.audio.sfx(if (raise) Sfx.UP else Sfx.DOWN)
                    fx = move.type; fxOnFoe = if (raise) !mine else mine; fxFrame = 0
                    yield(Anim(14) { fxFrame = it })
                    fx = null
                    say("$who2's $statName went ${if (raise) "up" else "down"}!")
                }
            }
        }
        // Did someone power down?
        if (target.fainted) return powerDown(!mine)
        return 0
    }

    private fun hpAnim(mine: Boolean): Step = Anim(30) {
        if (mine) pHp += (me.hp - pHp) * 0.18f else eHp += (foe.hp - eHp) * 0.18f
        if (it == 29) { if (mine) pHp = me.hp.toFloat() else eHp = foe.hp.toFloat() }
    }

    /** Handles a robot running out of power. Returns 1 if the battle is over, 2 if a new robot came in. */
    private suspend fun SequenceScope<Step>.powerDown(mineSide: Boolean): Int {
        g.audio.sfx(Sfx.FAINT)
        if (!mineSide) {
            yield(Anim(16) { eDy = it * 3 })
            eShown = false; eDy = 0
            say("${if (isWild) "Wild " else ""}${foe.name} powered down!")
            if (!isWild && ei + 1 < enemies.size) say("${setup.trainer}: " + Quips.TRAINER_LOSES_ONE.random())
            giveXp()
            if (ei + 1 < enemies.size) {
                ei++
                eSt.fill(0)
                eHp = foe.hp.toFloat()
                say("${setup.trainer} sends out ${foe.name}!")
                eShown = true
                yield(Anim(12) { eDx = (12 - it) * 4 })
                eDx = 0
                return 2
            }
            // Won
            g.audio.play(null)
            if (isWild) {
                val found = 2 + foe.level * 2
                p.bolts += found
                say("You found $found bolts nearby.")
            } else {
                g.audio.jingle(Song.VICTORY)
                say("You beat ${setup.trainer}!")
                if (setup.winLine.isNotEmpty()) say(setup.winLine)
                if (setup.prize > 0) { p.bolts += setup.prize; say("You got ${setup.prize} bolts!") }
            }
            step.outcome = Outcome.WIN
            return 1
        } else {
            yield(Anim(16) { pDy = it * 3 })
            pShown = false; pDy = 0
            say("${me.name} powered down!")
            say(Quips.MY_FAINT.random().replace("#", me.name))
            if (!isWild) say("${setup.trainer}: " + Quips.TRAINER_GLOATS.random())
            if (p.team.none { !it.fainted }) {
                g.audio.play(null)
                if (setup.friendly) say("You have no robots with power left!")
                else say("You have no robots with power left!", "You hurry back to the Repair Bay...")
                step.outcome = Outcome.LOSE
                return 1
            }
            var t: Int
            while (true) {
                t = pickTeam(g, "WHO GOES NEXT?", false)
                if (t >= 0 && !p.team[t].fainted) break
                say("That robot has no power left!")
            }
            pi = t
            sendOut()
            return 2
        }
    }

    private suspend fun SequenceScope<Step>.giveXp() {
        val f = foe
        val bonus = when (setup.kind) { BattleKind.WILD -> 1f; BattleKind.TRAINER -> 1.5f; else -> 2f }
        val amount = max(1, (f.species.xp * f.level / 6f * bonus).toInt())
        val list = joined.filter { !it.fainted && it in p.team }
        for (r in list) {
            if (r.level >= Robot.MAX_LEVEL) continue
            r.xp += amount
            say("${r.name} got $amount experience points!")
            while (r.level < Robot.MAX_LEVEL && r.xp >= r.xpNeeded()) {
                val oldMax = r.maxHp
                r.level++
                r.hp += r.maxHp - oldMax
                if (r === me) pHp = r.hp.toFloat()
                g.audio.jingle(Song.LEVEL)
                say("${r.name} grew to level ${r.level}!")
                for (m in r.movesAt(r.level)) learnMove(g, r, m)
            }
        }
        joined.clear()
        joined.add(me)
    }

    private suspend fun SequenceScope<Step>.befriend(item: Item): Boolean {
        val f = foe
        say("You offered ${f.name} a ${item.label}!")
        g.audio.sfx(Sfx.THROW)
        yield(Anim(20) {
            val t = it / 19f
            chip = Pair((40 + 88 * t).toInt(), (80 - 60 * t - 30 * (1 - (2 * t - 1) * (2 * t - 1))).toInt())
        })
        yield(Anim(12) { eScale = 1f - it / 12f })
        eScale = 0f
        val rate = f.species.befriend * (if (item == Item.SUPERCHIP) 1.8f else 1f)
        val a = (3f * f.maxHp - 2f * f.hp) * rate / (3f * f.maxHp)
        var odds = (a / 255f).coerceIn(0.02f, 1f)
        if (f.species.legendary) odds = max(odds, 0.08f + 0.3f * (1f - f.hp.toFloat() / f.maxHp))
        // Three wobbles, each a chance to wriggle free
        val each = Math.cbrt(odds.toDouble()).toFloat()
        var ok = true
        for (k in 0 until 3) {
            yield(Wait(12))
            g.audio.sfx(Sfx.WOBBLE)
            yield(Anim(12) { val c = chip!!; chip = Pair(128 + (if (it % 6 < 3) -2 else 2), c.second) })
            if (!chance(each)) { ok = false; break }
        }
        if (!ok) {
            chip = null
            yield(Anim(10) { eScale = it / 10f })
            eScale = 1f
            say(listOf("Oh no! It wriggled free!", "Almost! It wasn't ready to be friends.", "It shook its head and backed away.").random())
            return false
        }
        g.audio.sfx(Sfx.CLICK)
        yield(Wait(20))
        chip = null
        g.audio.play(null)
        g.audio.jingle(Song.FRIEND)
        say("${f.name} wants to be friends!")
        giveXpFriend()
        val r = Robot.fromJson(f.toJson())
        r.hp = max(1, r.hp)
        for (s in r.allMoves()) s.pp = s.move.pp
        val inTeam = p.add(r)
        say(if (inTeam) "${r.name} joined your team!" else "Your team is full, so ${r.name} went to the Robot Dock at the Repair Bay.")
        step.outcome = Outcome.BEFRIEND
        return true
    }

    private suspend fun SequenceScope<Step>.giveXpFriend() {
        // Making friends also teaches your robots a little
        val f = foe
        val amount = max(1, (f.species.xp * f.level / 12f).toInt())
        for (r in joined.filter { !it.fainted && it in p.team }) {
            if (r.level >= Robot.MAX_LEVEL) continue
            r.xp += amount
            while (r.level < Robot.MAX_LEVEL && r.xp >= r.xpNeeded()) {
                val oldMax = r.maxHp
                r.level++
                r.hp += r.maxHp - oldMax
                say("${r.name} grew to level ${r.level}!")
                for (m in r.movesAt(r.level)) learnMove(g, r, m)
            }
        }
    }

    // ---------- Drawing ----------

    override fun draw(s: Gfx) {
        val sc = setup.scene
        val sx = if (shake > 0) { shake--; if (shake % 2 == 0) 2 else -2 } else 0
        s.rect(0, 0, 160, 96, sc.sky)
        s.rect(0, 40, 160, 56, sc.ground)
        // Platforms
        ellipse(s, 130 + sx, 46, 28, 6, sc.pad)
        ellipse(s, 34 + sx, 92, 32, 7, sc.pad)

        // Enemy
        if (eShown && (eFlash == 0 || (eFlash / 3) % 2 == 0)) {
            val b = Art.robot(foe.species, foe.mark)
            if (eScale >= 1f) Art.drawRobot(s, foe, 110 + eDx + sx, 8 + eDy)
            else if (eScale > 0f) {
                val w = (40 * eScale).toInt().coerceAtLeast(1)
                s.imageScaled(b, 130 - w / 2 + sx, 48 - w, w, w)
            }
        }
        if (trainerX >= 0 && setup.outfit != null) {
            s.imageScaled(Art.person(setup.outfit, 0, 0), trainerX, 14, 32, 32)
        }
        chip?.let { (cx, cy) -> s.image(Art.itemBall, cx - 8, cy - 8) }
        // Player robot (facing the other way)
        if (pShown && (pFlash == 0 || (pFlash / 3) % 2 == 0)) {
            Art.drawRobot(s, me, 14 + pDx + sx, 54 + pDy, flip = true)
        }
        // Effects
        val t = fx
        if (t != null) drawFx(s, t, if (fxOnFoe) 130 else 34, if (fxOnFoe) 28 else 74, fxFrame)

        // Info boxes
        if (eShown || eFlash > 0) {
            s.box(2, 2, 98, 32)
            s.text(foe.name, 7, 6)
            s.textRight("L${foe.level}", 95, 6)
            s.image(Art.typeIcon(foe.species.type), 7, 14)
            s.text(foe.species.wclass.label, 19, 15, Pal.DARKGREY)
            if (p.owned.contains(foe.species.id)) s.rect(90, 15, 5, 5, Pal.RED)
            s.text("HP", 7, 24, Pal.DARKGREY)
            s.bar(21, 25, 72, eHp / foe.maxHp, s.hpColour(eHp / foe.maxHp))
        }
        if (pShown) {
            s.box(62, 54, 96, 41)
            s.text(me.name, 67, 58)
            s.textRight("L${me.level}", 153, 58)
            s.text("HP", 67, 68, Pal.DARKGREY)
            s.bar(81, 69, 70, pHp / me.maxHp, s.hpColour(pHp / me.maxHp))
            s.image(Art.typeIcon(me.species.type), 67, 76)
            s.textRight("${pHp.toInt().coerceAtLeast(0)}/${me.maxHp}", 153, 78)
            val lo = Robot.xpFor(me.level)
            val hi = me.xpNeeded()
            s.bar(68, 89, 84, if (me.level >= Robot.MAX_LEVEL) 1f else (me.xp - lo).toFloat() / max(1, hi - lo), Pal.SKY, 2)
        }
    }

    private fun ellipse(s: Gfx, cx: Int, cy: Int, rx: Int, ry: Int, c: Int) {
        for (dy in -ry..ry) {
            val f = 1f - (dy * dy).toFloat() / (ry * ry)
            val w = (rx * kotlin.math.sqrt(f.coerceAtLeast(0f))).toInt()
            s.rect(cx - w, cy + dy, w * 2, 1, c)
        }
    }

    private fun drawFx(s: Gfx, t: PType, cx: Int, cy: Int, f: Int) {
        val r = Random(f / 2 + t.ordinal * 50)
        when (t) {
            PType.HEAT -> repeat(10) {
                val x = cx + r.nextInt(-16, 17); val y = cy + 12 - ((f * 2 + r.nextInt(20)) % 30)
                s.rect(x, y, 3, 3, if (r.nextBoolean()) Pal.ORANGE else Pal.YELLOW); s.pixel(x + 1, y - 1, Pal.RED)
            }
            PType.FROST -> repeat(8) {
                val x = cx + r.nextInt(-18, 19); val y = cy - 18 + ((f * 2 + r.nextInt(30)) % 36)
                s.rect(x - 2, y, 5, 1, Pal.WHITE); s.rect(x, y - 2, 1, 5, Pal.WHITE); s.pixel(x, y, Pal.SKY)
            }
            PType.SPARK -> repeat(3) {
                var x = cx + r.nextInt(-14, 15); var y = cy - 20
                repeat(8) { s.rect(x, y, 2, 3, if (f % 4 < 2) Pal.YELLOW else Pal.WHITE); x += r.nextInt(-3, 4); y += 4 }
            }
            PType.MAGNET -> repeat(8) {
                val ang = (it * 45 + f * 12) * Math.PI / 180
                val d = 22 - f
                val x = cx + (Math.cos(ang) * d).toInt(); val y = cy + (Math.sin(ang) * d).toInt()
                s.rect(x - 1, y - 1, 3, 3, Pal.GREY); s.pixel(x, y, Pal.WHITE)
            }
            PType.IMPACT -> {
                val k = (f % 9)
                for (i in 0 until 8) {
                    val ang = i * Math.PI / 4
                    val x = cx + (Math.cos(ang) * (6 + k * 2)).toInt(); val y = cy + (Math.sin(ang) * (6 + k * 2)).toInt()
                    s.rect(x - 1, y - 1, 3, 3, if (i % 2 == 0) Pal.YELLOW else Pal.WHITE)
                }
            }
            PType.SONIC -> for (i in 0 until 3) {
                val rad = ((f * 2 + i * 8) % 24) + 4
                for (a in 0 until 24) {
                    val ang = a * Math.PI / 12
                    s.pixel(cx + (Math.cos(ang) * rad).toInt(), cy + (Math.sin(ang) * rad * 0.7).toInt(), Pal.PINK)
                }
            }
        }
    }
}

/** The FIGHT / BAG / TEAM / RUN box. */
class ActionMenu(val name: String) : Step() {
    var answer = 0
    companion object { var last = 0 }
    private var c = 0
    override fun begin(g: Game) { c = last }
    override fun update(g: Game) {
        val i = g.input
        if (i.pressed(Btn.LEFT) || i.pressed(Btn.RIGHT)) { c = c xor 1; g.audio.sfx(Sfx.BLIP) }
        if (i.pressed(Btn.UP) || i.pressed(Btn.DOWN)) { c = c xor 2; g.audio.sfx(Sfx.BLIP) }
        for (k in 0 until 4) {
            if (g.tapAt(88 + (k and 1) * 36, 98 + (k shr 1) * 22, 36, 22)) { c = k; answer = k; last = k; g.audio.sfx(Sfx.SELECT); done = true; return }
        }
        if (i.pressed(Btn.A)) { answer = c; last = c; g.audio.sfx(Sfx.SELECT); done = true }
    }
    override fun draw(g: Game, s: Gfx) {
        s.box(0, 96, 160, 48)
        s.text("WHAT WILL", 8, 103)
        s.text(name.take(12), 8, 114)
        s.text("DO?", 8, 125)
        s.box(86, 96, 74, 48)
        val labels = listOf("FIGHT", "BAG", "TEAM", "RUN")
        for (k in 0 until 4) {
            val x = 99 + (k and 1) * 32
            val y = 106 + (k shr 1) * 16
            if (k == c) s.cursor(x - 7, y)
            s.text(labels[k], x, y)
        }
    }
}

/** The list of moves (and gadget moves) with details of the one under the cursor. */
class MoveMenu(val r: Robot, val foe: Robot) : Step() {
    var answer = -1
    companion object { var last = 0 }
    private var c = 0
    private var top = 0
    private val list get() = r.allMoves()
    override fun begin(g: Game) { c = last.coerceIn(0, list.size - 1); answer = -1 }
    override fun update(g: Game) {
        val i = g.input
        val n = list.size
        if (i.repeat(Btn.UP)) { c = (c + n - 1) % n; g.audio.sfx(Sfx.BLIP) }
        if (i.repeat(Btn.DOWN)) { c = (c + 1) % n; g.audio.sfx(Sfx.BLIP) }
        if (c < top) top = c
        if (c >= top + 4) top = c - 3
        val tap = g.tapIn(0, 99, 100, minOf(4, n - top) * 10, 10)
        if (tap >= 0) { c = top + tap; answer = c; last = c; g.audio.sfx(Sfx.SELECT); done = true; return }
        if (i.pressed(Btn.A)) { answer = c; last = c; g.audio.sfx(Sfx.SELECT); done = true }
        if (i.pressed(Btn.B)) { answer = -1; g.audio.sfx(Sfx.BLIP); done = true }
    }
    override fun draw(g: Game, s: Gfx) {
        val l = list
        s.box(0, 96, 100, 48)
        for (k in 0 until 4) {
            val idx = top + k
            if (idx >= l.size) break
            val m = l[idx]
            if (idx == c) s.cursor(6, 101 + k * 10)
            val gadget = idx >= r.moves.size
            s.text(m.move.name, 13, 101 + k * 10, if (m.pp <= 0) Pal.GREY else if (gadget) Pal.BLUE else Pal.INK)
        }
        if (top > 0) s.rect(92, 99, 5, 1, Pal.RED)
        if (top + 4 < l.size) s.moreArrow(92, 138)
        s.box(98, 96, 62, 48)
        val m = l[c]
        s.image(Art.typeIcon(m.move.type), 104, 100)
        s.text(m.move.type.label, 115, 101)
        s.text("PP ${m.pp}/${m.move.pp}", 104, 111)
        val k = m.move.kind
        if (k == MoveKind.HIT || k == MoveKind.QUICK) {
            s.text("POW ${m.move.power}", 104, 121)
            val e = m.move.type.against(foe.species.type)
            if (e > 1f) s.text("GREAT!", 104, 131, Pal.DARKGREEN)
            else if (e < 1f) s.text("WEAK", 104, 131, Pal.RED)
        } else {
            s.text(when (k) {
                MoveKind.REPAIR -> "REPAIR"
                MoveKind.RAISE_ATK, MoveKind.RAISE_DEF, MoveKind.RAISE_SPD -> "BOOST"
                else -> "TRICK"
            }, 104, 121, Pal.BLUE)
        }
    }
}

/** Learning a new move, forgetting an old one if there are already four. */
suspend fun SequenceScope<Step>.learnMove(g: Game, r: Robot, m: Move) {
    if (r.moves.any { it.move.id == m.id }) return
    if (r.moves.size < 4) {
        r.moves.add(MoveSlot(m, m.pp))
        g.audio.sfx(Sfx.UP)
        say("${r.name} learned ${m.name}!")
        return
    }
    say("${r.name} wants to learn ${m.name}, but it already knows four moves.")
    if (!yesNo("Forget a move to make room for ${m.name}?")) { say("${r.name} did not learn ${m.name}."); return }
    val pk = Picker("FORGET WHICH MOVE?", { r.moves.size }, rowH = 12, x = 0, y = 0, w = 160, h = 96, header = 16) { s, i, x, y, _ ->
        val mv = r.moves[i].move
        s.image(Art.typeIcon(mv.type), x, y)
        s.text(mv.name, x + 12, y + 1)
    }
    val i = pick(pk)
    if (i < 0) { say("${r.name} did not learn ${m.name}."); return }
    val old = r.moves[i].move
    r.moves[i] = MoveSlot(m, m.pp)
    say("1, 2 and... poof! ${r.name} forgot ${old.name} and learned ${m.name}!")
}


/** Cheeky (but friendly) things people and the narrator say in battle. */
object Quips {
    val MISS = listOf(
        "Whoosh! The air took a real beating there.",
        "That move needs glasses.",
        "Somewhere, a cloud felt that.",
        "Nice practice swing!",
        "Missed by a mile. Well, a metre. Ish."
    )
    val SUPER = listOf(
        "Ouch! That'll need more than a plaster.",
        "Bonk! Somebody's going to need a lie down.",
        "That one's going in the highlights reel!",
        "Beep boop... that's robot for OW."
    )
    val WEAK = listOf(
        "It tickled. Mildly.",
        "Was that a move or a friendly pat?",
        "The other robot yawned.",
        "Maybe try a different type?"
    )
    val MY_FAINT = listOf(
        "# needs a little lie down.",
        "# is having a quick nap. Robot naps are very important.",
        "# says it meant to do that."
    )
    val TRAINER_LOSES_ONE = listOf(
        "That was just a warm-up! Honest!",
        "Fine. FINE. I've got more!",
        "I'm not cross. This is my happy face.",
        "Okay, that was quite good. Don't tell anyone I said that."
    )
    val TRAINER_GLOATS = listOf(
        "Ha! Did you see that? Did EVERYONE see that?",
        "Oops! Sorry. Not sorry. Bit sorry.",
        "Maybe pack a spare robot next time!",
        "I'd say good try, but I'm too busy celebrating."
    )
}
