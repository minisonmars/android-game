package com.sparkbots

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/** Something BattleStep can run and draw: a normal battle or a 2-on-2 one. */
interface BattleView {
    val runner: Runner
    fun draw(s: Gfx)
}

/**
 * A 2-ON-2 battle: two robots on each side at once. Each of your robots picks a move and a target,
 * then everyone acts in speed order (QUICK moves first). Knocked-out robots are replaced at the end
 * of the turn while there are robots left on the bench.
 */
class DoubleBattle(val g: Game, val setup: BattleSetup, val step: BattleStep) : BattleView {
    private val p = g.player
    private val enemies = setup.enemies
    private val mine = arrayOfNulls<Robot>(2)
    private val theirs = arrayOfNulls<Robot>(2)
    private var nextFoe = 0
    private val stages = HashMap<Robot, IntArray>()
    private val shownHp = HashMap<Robot, Float>()
    private val joined = HashSet<Robot>()
    private var turns = 0

    // Drawing state
    private var flash: Robot? = null
    private var flashN = 0
    private var lunge: Robot? = null
    private var lungeD = 0
    private var drop: Robot? = null
    private var dropD = 0
    private var fx: PType? = null
    private var fxX = 0
    private var fxY = 0
    private var fxFrame = 0
    private var trainerX = -1
    private var shake = 0
    private var showFoes = false
    private var showMine = false

    override val runner = Runner { main() }

    private fun st(r: Robot) = stages.getOrPut(r) { IntArray(3) }
    private fun stageMul(s: Int) = if (s >= 0) 1f + 0.35f * s else 1f / (1f - 0.35f * s)
    private fun speed(r: Robot) = r.spd * stageMul(st(r)[2])
    private fun isMine(r: Robot) = mine.any { it === r }
    private fun aliveMine() = mine.filterNotNull().filter { !it.fainted }
    private fun aliveFoes() = theirs.filterNotNull().filter { !it.fainted }
    private fun label(r: Robot) = if (isMine(r)) r.name else "${setup.trainer}'s ${r.name}"

    // ---------- The battle script ----------

    private suspend fun SequenceScope<Step>.main() {
        g.audio.play(if (setup.kind == BattleKind.BOSS) Song.BOSS else Song.BATTLE)
        for (r in enemies) p.seen.add(r.species.id)
        trainerX = 112
        say("${setup.trainer} wants to battle!", "It's a 2-ON-2 BATTLE! Two robots each, all at once!")
        yield(Anim(16) { trainerX = 112 + it * 3 })
        trainerX = -1
        chooseLeads()
        theirs[0] = enemies[0]; theirs[1] = enemies.getOrNull(1); nextFoe = 2
        for (r in enemies) shownHp[r] = r.hp.toFloat()
        showFoes = true
        say("${setup.trainer} sends out ${enemies[0].name}" + (theirs[1]?.let { " and ${it.name}!" } ?: "!"))
        showMine = true
        for (r in mine.filterNotNull()) { shownHp[r] = r.hp.toFloat(); joined.add(r) }
        say("Go, " + mine.filterNotNull().joinToString(" and ") { it.name } + "!")
        while (true) {
            if (playTurn()) break
        }
        g.audio.play(null)
    }

    private suspend fun SequenceScope<Step>.chooseLeads() {
        val able = p.team.indices.filter { !p.team[it].fainted }
        yield(PushLayer { s -> drawLineup(s) })
        val picked = ArrayList<Int>()
        for (n in 0 until 2) {
            if (able.size - picked.size == 1) { picked += able.first { it !in picked }; break }
            val pk = Picker(if (n == 0) "PICK YOUR FIRST ROBOT" else "AND YOUR SECOND ROBOT", { p.team.size }, rowH = 14, y = 58, h = 86,
                canCancel = false, header = 17) { s, i, x, y, _ ->
                val r = p.team[i]
                s.image(Art.typeIcon(r.species.type), x, y + 2)
                s.text(r.name, x + 12, y + 3, if (r.fainted || i in picked) Pal.GREY else Pal.INK)
                s.text("L${r.level}", x + 74, y + 3)
                val f = r.hp.toFloat() / r.maxHp
                s.bar(x + 98, y + 5, 40, f, s.hpColour(f), 2)
            }
            pk.cursor = able.first { it !in picked }
            while (true) {
                val c = pick(pk)
                if (c >= 0 && !p.team[c].fainted && c !in picked) { picked += c; break }
                say(if (c in picked) "That robot is already picked!" else "That robot is out of power. Pick another!")
            }
        }
        yield(PopLayer())
        mine[0] = p.team[picked[0]]; mine[1] = picked.getOrNull(1)?.let { p.team[it] }
    }

    private fun drawLineup(s: Gfx) {
        s.box(0, 0, 160, 58)
        s.rect(3, 3, 154, 11, Pal.NAVY)
        s.text("${setup.trainer}'S TEAM".take(24), 7, 5, Pal.WHITE)
        val slot = 152 / maxOf(enemies.size, 1)
        for ((i, r) in enemies.withIndex()) {
            val cx = 4 + slot * i + slot / 2
            s.imageScaled(Art.robot(r.species, r.mark), cx - 11, 15, 22, 22)
            s.image(Art.typeIcon(r.species.type), cx - 13, 37)
            s.text("L${r.level}", cx - 2, 38)
            s.textCentre(r.species.wclass.label.take(1) + " " + r.species.type.label.take(3), cx, 47, Pal.DARKGREY)
        }
    }

    private sealed class Act(val actor: Robot) {
        class Fight(actor: Robot, val slot: Int, val target: Robot?) : Act(actor)
        class Swap(actor: Robot, val index: Int) : Act(actor)
        class UseItem(actor: Robot, val item: Item, val target: Int) : Act(actor)
    }

    private val TIRED = Move("tired", "TIRED TAP", PType.IMPACT, 25, 100, 1, desc = "Used when out of power.")

    private fun moveOf(a: Act.Fight) = if (a.slot >= 0) a.actor.allMoves()[a.slot].move else TIRED
    private fun targetsFoe(m: Move) = m.kind == MoveKind.HIT || m.kind == MoveKind.QUICK ||
        m.kind == MoveKind.LOWER_ATK || m.kind == MoveKind.LOWER_DEF || m.kind == MoveKind.LOWER_SPD

    /** Returns true when the battle is over. */
    private suspend fun SequenceScope<Step>.playTurn(): Boolean {
        turns++
        val acts = ArrayList<Act>()
        val swapping = HashSet<Int>()
        for (r in aliveMine()) {
            val a = chooseAction(r, swapping)
            if (a is Act.Swap) swapping += a.index
            acts += a
        }
        for (r in aliveFoes()) acts += foeAction(r)
        // Swaps and items first, then QUICK moves, then the fastest
        val order = acts.sortedWith(compareByDescending<Act> { if (it is Act.Fight) 0 else 2 }
            .thenByDescending { if (it is Act.Fight && moveOf(it).kind == MoveKind.QUICK) 1 else 0 }
            .thenByDescending { speed(it.actor) + Random.nextFloat() })
        for (a in order) {
            if (a.actor.fainted) continue
            if (!isMine(a.actor) && theirs.none { it === a.actor }) continue
            when (a) {
                is Act.Swap -> {
                    val k = mine.indexOfFirst { it === a.actor }
                    say("Come back, ${a.actor.name}!")
                    val r = p.team[a.index]
                    mine[k] = r; shownHp[r] = r.hp.toFloat(); stages.remove(r); joined.add(r)
                    say("Go, ${r.name}!")
                }
                is Act.UseItem -> {
                    p.bag[a.item.ordinal]--
                    val r = p.team[a.target]
                    val before = r.hp
                    when (a.item) {
                        Item.KIT -> r.hp = min(r.maxHp, r.hp + 30)
                        Item.BIGKIT -> r.hp = min(r.maxHp, r.hp + 100)
                        Item.JUMP -> r.hp = r.maxHp / 2
                        else -> {}
                    }
                    g.audio.sfx(Sfx.HEAL)
                    yield(hpAnim(r))
                    say(if (a.item == Item.JUMP) "${r.name} is back up and running!" else "${r.name} was repaired by ${r.hp - before} HP.")
                }
                is Act.Fight -> {
                    val over = useMove(a)
                    if (over) return true
                }
            }
        }
        return refill()
    }

    private suspend fun SequenceScope<Step>.chooseAction(r: Robot, swapping: Set<Int>): Act {
        while (true) {
            val m = ActionMenu(r.name)
            yield(m)
            when (m.answer) {
                0 -> {
                    if (r.allMoves().all { it.pp <= 0 }) return Act.Fight(r, -1, aliveFoes().firstOrNull())
                    val foes = aliveFoes()
                    val mm = MoveMenu(r, foes.first())
                    yield(mm)
                    if (mm.answer < 0) continue
                    if (r.allMoves()[mm.answer].pp <= 0) { say("No power left for that move!"); continue }
                    val move = r.allMoves()[mm.answer].move
                    var target: Robot? = foes.first()
                    if (targetsFoe(move) && foes.size > 1) {
                        val t = ask("${move.name} on which robot?", foes[0].name, foes[1].name, "BACK")
                        if (t == 2) continue
                        target = foes[t]
                    }
                    return Act.Fight(r, mm.answer, target)
                }
                1 -> {
                    val item = pickItem(g, battle = true) ?: continue
                    if (item == Item.CHIP || item == Item.SUPERCHIP) { say("You can't make friends with someone else's robot!"); continue }
                    val t = pickTeam(g, "USE ON WHICH ROBOT?", true)
                    if (t < 0) continue
                    val target = p.team[t]
                    if (item == Item.JUMP && !target.fainted) { say("${target.name} still has power."); continue }
                    if (item != Item.JUMP && (target.fainted || target.hp >= target.maxHp)) {
                        say(if (target.fainted) "${target.name} needs a JUMP STARTER." else "${target.name} is already fully repaired.")
                        continue
                    }
                    return Act.UseItem(r, item, t)
                }
                2 -> {
                    val t = pickTeam(g, "SWAP ${r.name} FOR?", true)
                    if (t < 0) continue
                    val c = p.team[t]
                    if (mine.any { it === c }) { say("${c.name} is already battling!"); continue }
                    if (t in swapping) { say("${c.name} is already coming in!"); continue }
                    if (c.fainted) { say("${c.name} has no power left!"); continue }
                    return Act.Swap(r, t)
                }
                else -> say("No running away from a 2-ON-2 battle!")
            }
        }
    }

    private fun foeAction(r: Robot): Act {
        val ok = r.allMoves().indices.filter { r.allMoves()[it].pp > 0 }
        val targets = aliveMine()
        if (ok.isEmpty()) return Act.Fight(r, -1, targets.randomOrNull())
        val smart = if (setup.kind == BattleKind.TRAINER) 0.65f else 0.8f
        if (!chance(smart)) return Act.Fight(r, ok.random(), targets.randomOrNull())
        var best = Act.Fight(r, ok[0], targets.firstOrNull())
        var bestScore = -1f
        for (i in ok) for (t in targets) {
            val m = r.allMoves()[i].move
            val score = when (m.kind) {
                MoveKind.HIT, MoveKind.QUICK -> m.power * m.type.against(t.species.type) *
                    (if (m.type == r.species.type) 1.25f else 1f) * m.accuracy / 100f * (if (t.hp < t.maxHp / 3) 1.3f else 1f)
                MoveKind.REPAIR -> if (r.hp < r.maxHp / 2) 70f else 0f
                MoveKind.RAISE_ATK, MoveKind.RAISE_DEF, MoveKind.RAISE_SPD -> if (turns <= 2) 40f + Random.nextInt(20) else 10f
                else -> if (turns <= 2) 30f + Random.nextInt(20) else 10f
            } * (0.85f + Random.nextFloat() * 0.3f)
            if (score > bestScore) { bestScore = score; best = Act.Fight(r, i, t) }
        }
        return best
    }

    /** Returns true if the battle ended. */
    private suspend fun SequenceScope<Step>.useMove(a: Act.Fight): Boolean {
        val user = a.actor
        val mineSide = isMine(user)
        val move = moveOf(a)
        if (a.slot >= 0) user.allMoves()[a.slot].pp--
        val selfMove = !targetsFoe(move)
        val side = if (mineSide) aliveFoes() else aliveMine()
        val target = if (selfMove) user else (a.target?.takeIf { it in side } ?: side.firstOrNull()) ?: return false
        say("${label(user)} used ${move.name}!")
        lunge = user
        yield(Anim(8) { lungeD = if (it < 4) it * 3 else (8 - it) * 3 })
        lunge = null; lungeD = 0
        if (!selfMove) {
            val hitChance = move.accuracy / 100f * (1f - target.species.wclass.dodge)
            if (!chance(hitChance)) {
                g.audio.sfx(Sfx.MISS)
                say(if (target.species.wclass == WClass.LIGHT && chance(0.6f)) "${target.name} dodged out of the way!" else "It missed!")
                if (chance(0.4f)) say(Quips.MISS.random())
                return false
            }
        }
        when (move.kind) {
            MoveKind.HIT, MoveKind.QUICK -> {
                val eff = move.type.against(target.species.type)
                val stab = if (move.type == user.species.type) 1.25f else 1f
                val crit = chance(0.0625f)
                val atk = user.atk * stageMul(st(user)[0])
                val def = target.def * stageMul(st(target)[1])
                val base = ((2f * user.level / 5f + 2f) * move.power * atk / max(1f, def)) / 50f + 2f
                val dmg = max(1, (base * eff * stab * (if (crit) 1.5f else 1f) * (0.85f + Random.nextFloat() * 0.15f)).toInt())
                val (cx, cy) = centre(target)
                fx = move.type; fxX = cx; fxY = cy; fxFrame = 0
                yield(Anim(18) { fxFrame = it })
                fx = null
                target.hp = max(0, target.hp - dmg)
                g.audio.sfx(if (eff > 1f || crit) Sfx.SUPER else if (eff < 1f) Sfx.WEAK else Sfx.HIT)
                if (eff > 1f || crit) shake = 10
                flash = target
                yield(Anim(18) { flashN = 18 - it })
                flash = null
                yield(hpAnim(target))
                if (crit) say("A lucky hit!")
                if (eff > 1f) { say("It's super effective!"); if (chance(0.3f)) say(Quips.SUPER.random()) }
                else if (eff < 1f) say("It's not very effective...")
            }
            MoveKind.REPAIR -> {
                val before = user.hp
                user.hp = min(user.maxHp, user.hp + user.maxHp / 2)
                g.audio.sfx(Sfx.HEAL)
                yield(hpAnim(user))
                say(if (user.hp == before) "But it was already fully repaired!" else "${user.name} oiled up its joints!")
            }
            else -> {
                val raise = move.kind == MoveKind.RAISE_ATK || move.kind == MoveKind.RAISE_DEF || move.kind == MoveKind.RAISE_SPD
                val idx = when (move.kind) { MoveKind.RAISE_ATK, MoveKind.LOWER_ATK -> 0; MoveKind.RAISE_DEF, MoveKind.LOWER_DEF -> 1; else -> 2 }
                val stats = st(target)
                val statName = listOf("POWER", "ARMOUR", "SPEED")[idx]
                val old = stats[idx]
                stats[idx] = clampStage(stats[idx] + if (raise) 1 else -1)
                if (stats[idx] == old) say("${target.name}'s $statName won't go any ${if (raise) "higher" else "lower"}!")
                else { g.audio.sfx(if (raise) Sfx.UP else Sfx.DOWN); say("${target.name}'s $statName went ${if (raise) "up" else "down"}!") }
            }
        }
        if (target.fainted) return powerDown(target)
        return false
    }

    /** A robot ran out of power. Returns true if that ended the battle. */
    private suspend fun SequenceScope<Step>.powerDown(r: Robot): Boolean {
        g.audio.sfx(Sfx.FAINT)
        drop = r
        yield(Anim(16) { dropD = it * 3 })
        drop = null; dropD = 0
        if (isMine(r)) {
            mine[mine.indexOfFirst { it === r }] = null
            say("${r.name} powered down!", Quips.MY_FAINT.random().replace("#", r.name))
            if (p.team.none { !it.fainted }) {
                g.audio.play(null)
                say("${setup.trainer}: " + Quips.TRAINER_GLOATS.random(), "You have no robots with power left!", "You hurry back to the Repair Bay...")
                step.outcome = Outcome.LOSE
                return true
            }
        } else {
            theirs[theirs.indexOfFirst { it === r }] = null
            say("${setup.trainer}'s ${r.name} powered down!")
            giveXp(r)
            if (aliveFoes().isEmpty() && nextFoe >= enemies.size) {
                g.audio.play(null)
                g.audio.jingle(Song.VICTORY)
                say("You beat ${setup.trainer}!")
                if (setup.winLine.isNotEmpty()) say(setup.winLine)
                if (setup.prize > 0) { p.bolts += setup.prize; say("You got ${setup.prize} bolts!") }
                step.outcome = Outcome.WIN
                return true
            }
        }
        return false
    }

    /** Fills empty places at the end of a turn. Returns true if the battle is over. */
    private suspend fun SequenceScope<Step>.refill(): Boolean {
        for (k in 0..1) if (theirs[k] == null && nextFoe < enemies.size) {
            val r = enemies[nextFoe++]
            theirs[k] = r; shownHp[r] = r.hp.toFloat()
            say("${setup.trainer}: " + Quips.TRAINER_LOSES_ONE.random(), "${setup.trainer} sends out ${r.name}!")
        }
        for (k in 0..1) if (mine[k] == null) {
            val bench = p.team.indices.filter { !p.team[it].fainted && mine.none { m -> m === p.team[it] } }
            if (bench.isEmpty()) continue
            var t: Int
            while (true) {
                t = pickTeam(g, "WHO GOES IN NEXT?", false)
                if (t in bench) break
                say(if (t >= 0 && p.team[t].fainted) "That robot has no power left!" else "That robot is already battling!")
            }
            val r = p.team[t]
            mine[k] = r; shownHp[r] = r.hp.toFloat(); stages.remove(r); joined.add(r)
            say("Go, ${r.name}!")
        }
        return false
    }

    private suspend fun SequenceScope<Step>.giveXp(f: Robot) {
        val bonus = if (setup.kind == BattleKind.TRAINER) 1.5f else 2f
        val amount = max(1, (f.species.xp * f.level / 6f * bonus).toInt())
        for (r in joined.filter { !it.fainted && it in p.team }) {
            if (r.level >= Robot.MAX_LEVEL) continue
            r.xp += amount
            say("${r.name} got $amount experience points!")
            while (r.level < Robot.MAX_LEVEL && r.xp >= r.xpNeeded()) {
                val oldMax = r.maxHp
                r.level++
                r.hp += r.maxHp - oldMax
                shownHp[r] = r.hp.toFloat()
                g.audio.jingle(Song.LEVEL)
                say("${r.name} grew to level ${r.level}!")
                for (m in r.movesAt(r.level)) learnMove(g, r, m)
            }
        }
        joined.clear()
        joined.addAll(mine.filterNotNull())
    }

    private fun hpAnim(r: Robot): Step = Anim(30) {
        val cur = shownHp[r] ?: r.hp.toFloat()
        shownHp[r] = if (it == 29) r.hp.toFloat() else cur + (r.hp - cur) * 0.18f
    }

    // ---------- Drawing ----------

    private fun spot(r: Robot): Pair<Int, Int> {
        val k = mine.indexOfFirst { it === r }
        if (k >= 0) return if (k == 0) 0 to 52 else 40 to 56
        val e = theirs.indexOfFirst { it === r }
        return if (e == 0) 80 to 2 else 118 to 8
    }

    private fun centre(r: Robot): Pair<Int, Int> { val (x, y) = spot(r); return x + 20 to y + 22 }

    override fun draw(s: Gfx) {
        val sc = setup.scene
        val sx = if (shake > 0) { shake--; if (shake % 2 == 0) 2 else -2 } else 0
        s.rect(0, 0, 160, 96, sc.sky)
        s.rect(0, 40, 160, 56, sc.ground)
        ellipse(s, 120 + sx, 46, 38, 6, sc.pad)
        ellipse(s, 40 + sx, 92, 40, 6, sc.pad)
        if (showFoes) for (r in theirs) if (r != null) drawOne(s, r, false, sx)
        if (trainerX >= 0 && setup.outfit != null) s.imageScaled(Art.person(setup.outfit, 0, 0), trainerX, 14, 32, 32)
        if (showMine) for (r in mine) if (r != null) drawOne(s, r, true, sx)
        fx?.let { drawFx(s, it, fxX, fxY, fxFrame) }
        if (showFoes) {
            val list = theirs.filterNotNull()
            if (list.isNotEmpty()) {
                s.box(2, 2, 74, 6 + list.size * 15)
                for ((k, r) in list.withIndex()) {
                    val y = 5 + k * 15
                    s.text(r.species.name.take(8), 6, y)
                    s.textRight("L${r.level}", 73, y)
                    val f = (shownHp[r] ?: r.hp.toFloat()) / r.maxHp
                    s.bar(6, y + 8, 66, f, s.hpColour(f), 3)
                }
            }
        }
        if (showMine) {
            val list = mine.filterNotNull()
            if (list.isNotEmpty()) {
                s.box(82, 54, 76, 6 + list.size * 20)
                for ((k, r) in list.withIndex()) {
                    val y = 57 + k * 20
                    s.text(r.species.name.take(8), 86, y)
                    s.textRight("L${r.level}", 155, y)
                    val shown = shownHp[r] ?: r.hp.toFloat()
                    val f = shown / r.maxHp
                    s.bar(86, y + 9, 30, f, s.hpColour(f), 3)
                    s.textRight("${shown.toInt().coerceAtLeast(0)}/${r.maxHp}", 155, y + 8)
                }
            }
        }
    }

    private fun drawOne(s: Gfx, r: Robot, mineSide: Boolean, sx: Int) {
        if (flash === r && (flashN / 3) % 2 == 1) return
        var (x, y) = spot(r)
        if (lunge === r) x += if (mineSide) lungeD else -lungeD
        if (drop === r) y += dropD
        Art.drawRobot(s, r, x + sx, y, flip = mineSide)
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
        val c = when (t) { PType.HEAT -> Pal.ORANGE; PType.FROST -> Pal.WHITE; PType.SPARK -> Pal.YELLOW
            PType.MAGNET -> Pal.GREY; PType.IMPACT -> Pal.YELLOW; PType.SONIC -> Pal.PINK }
        repeat(10) {
            val ang = r.nextDouble() * Math.PI * 2
            val d = (f + r.nextInt(8)) % 20
            s.rect(cx + (Math.cos(ang) * d).toInt() - 1, cy + (Math.sin(ang) * d).toInt() - 1, 3, 3, c)
        }
    }
}
