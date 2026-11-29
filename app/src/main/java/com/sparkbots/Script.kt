package com.sparkbots

/**
 * The game runs "scripts": plain step-by-step code (talking, menus, battles) written with Kotlin
 * sequences. Each yielded Step runs for as many frames as it needs (for example until the
 * player presses A), then the script carries on from where it was.
 */
abstract class Step {
    var done = false
    open fun begin(g: Game) {}
    abstract fun update(g: Game)
    open fun draw(g: Game, s: Gfx) {}
    fun start(g: Game) { done = false; begin(g) }
}

typealias Script = suspend SequenceScope<Step>.() -> Unit

class Runner(script: Script) {
    private val it = sequence<Step> { script() }.iterator()
    var current: Step? = null
        private set

    /** Returns true once the whole script has finished. */
    fun update(g: Game): Boolean {
        var guard = 0
        while (true) {
            val c = current
            if (c == null || c.done) {
                if (!it.hasNext()) { current = null; return true }
                val n = it.next()
                current = n
                n.start(g)
                if (++guard > 200) return false
                continue
            }
            c.update(g)
            return false
        }
    }

    fun draw(g: Game, s: Gfx) { current?.draw(g, s) }
}

/** Does something straight away. */
class Do(val fn: (Game) -> Unit) : Step() {
    override fun begin(g: Game) { fn(g); done = true }
    override fun update(g: Game) { done = true }
}

class Wait(val frames: Int) : Step() {
    private var n = 0
    override fun begin(g: Game) { n = 0 }
    override fun update(g: Game) { if (++n >= frames) done = true }
}

/** Fades the screen to black (out) or back (in). */
class Fade(val out: Boolean, val frames: Int = 12) : Step() {
    private var n = 0
    override fun begin(g: Game) { n = 0 }
    override fun update(g: Game) {
        n++
        val t = (n.toFloat() / frames).coerceIn(0f, 1f)
        g.fade = if (out) t else 1f - t
        if (n >= frames) done = true
    }
}

/** Waits until a jingle has finished playing. */
class WaitMusic : Step() {
    private var n = 0
    override fun begin(g: Game) { n = 0 }
    override fun update(g: Game) { n++; if (n > 10 && !g.audio.jinglePlaying()) done = true; if (n > 600) done = true }
}

/** A text box at the bottom of the screen, shown one page (3 lines) at a time. */
class Say(text: String, val auto: Int = 0) : Step() {
    private val pages: List<List<String>> = Font.wrap(text, 24).chunked(3)
    private var page = 0
    private var shown = 0
    private var timer = 0

    override fun begin(g: Game) { page = 0; shown = 0; timer = 0 }

    override fun update(g: Game) {
        val total = pages[page].sumOf { it.length }
        val tapped = g.tapAt(0, 0, 160, 144)
        if (shown < total) {
            shown += if (g.fastText || g.input.held(Btn.A) || g.input.held(Btn.B)) 5 else 2
            if (g.input.pressed(Btn.A) || g.input.pressed(Btn.B) || tapped) shown = total
            return
        }
        timer++
        val next = g.input.pressed(Btn.A) || g.input.pressed(Btn.B) || tapped || (auto > 0 && timer >= auto)
        if (next) {
            if (page < pages.size - 1) { page++; shown = 0; timer = 0; g.audio.sfx(Sfx.BLIP) } else done = true
        }
    }

    override fun draw(g: Game, s: Gfx) {
        s.box(0, 96, 160, 48)
        var left = shown
        for ((i, line) in pages[page].withIndex()) {
            val n = left.coerceIn(0, line.length)
            s.text(line.substring(0, n), 8, 103 + i * 11)
            left -= line.length
        }
        if (shown >= pages[page].sumOf { it.length } && (g.frame / 15) % 2 == 0L) s.moreArrow(147, 134)
    }
}

/** A question with a list of answers in a box above the text box. */
class Ask(val question: String, val options: List<String>, val cancel: Int = options.size - 1) : Step() {
    var answer = 0
    private var cursor = 0
    private val lines = Font.wrap(question, 24).take(3)

    override fun begin(g: Game) { cursor = 0 }

    override fun update(g: Game) {
        val inp = g.input
        if (inp.repeat(Btn.UP)) { cursor = (cursor + options.size - 1) % options.size; g.audio.sfx(Sfx.BLIP) }
        if (inp.repeat(Btn.DOWN)) { cursor = (cursor + 1) % options.size; g.audio.sfx(Sfx.BLIP) }
        val tap = g.tapIn(boxX(), boxY() + 6, boxW(), options.size * 11, 11)
        if (tap >= 0) { cursor = tap; answer = tap; g.audio.sfx(Sfx.SELECT); done = true; return }
        if (inp.pressed(Btn.A)) { answer = cursor; g.audio.sfx(Sfx.SELECT); done = true }
        else if (inp.pressed(Btn.B) && cancel >= 0) { answer = cancel; g.audio.sfx(Sfx.BLIP); done = true }
    }

    private fun boxW() = (options.maxOf { it.length } * Font.W + 20).coerceAtLeast(40)
    private fun boxX() = 160 - boxW()
    private fun boxY() = 96 - (options.size * 11 + 10)

    override fun draw(g: Game, s: Gfx) {
        s.box(0, 96, 160, 48)
        for ((i, line) in lines.withIndex()) s.text(line, 8, 103 + i * 11)
        val w = boxW()
        val x = boxX()
        val y = boxY()
        s.box(x, y, w, options.size * 11 + 10)
        for ((i, o) in options.withIndex()) {
            if (i == cursor) s.cursor(x + 6, y + 6 + i * 11)
            s.text(o, x + 13, y + 6 + i * 11)
        }
    }
}

/**
 * A full-screen or boxed list to pick from. [row] draws one row. Returns the picked index,
 * or -1 if the player backed out with B.
 */
class Picker(
    var title: String,
    var count: () -> Int,
    val rowH: Int = 11,
    val x: Int = 0, val y: Int = 0, val w: Int = 160, val h: Int = 144,
    val canCancel: Boolean = true,
    val header: Int = 16,
    var footer: ((Gfx, Int) -> Unit)? = null,
    val row: (s: Gfx, i: Int, x: Int, y: Int, selected: Boolean) -> Unit
) : Step() {
    var answer = -1
    var cursor = 0
    private var top = 0
    private val visible get() = ((h - header - 6 - footerH) / rowH).coerceAtLeast(1)
    var footerH = 0

    override fun begin(g: Game) {
        answer = -1
        cursor = cursor.coerceIn(0, (count() - 1).coerceAtLeast(0))
    }

    override fun update(g: Game) {
        val n = count()
        val inp = g.input
        if (n > 0) {
            if (inp.repeat(Btn.UP)) { cursor = (cursor + n - 1) % n; g.audio.sfx(Sfx.BLIP) }
            if (inp.repeat(Btn.DOWN)) { cursor = (cursor + 1) % n; g.audio.sfx(Sfx.BLIP) }
            if (inp.repeat(Btn.LEFT)) { cursor = (cursor - visible).coerceAtLeast(0); g.audio.sfx(Sfx.BLIP) }
            if (inp.repeat(Btn.RIGHT)) { cursor = (cursor + visible).coerceAtMost(n - 1); g.audio.sfx(Sfx.BLIP) }
        }
        if (cursor < top) top = cursor
        if (cursor >= top + visible) top = cursor - visible + 1
        val tap = g.tapIn(x, y + header, w, visible * rowH, rowH)
        if (tap >= 0 && top + tap < n) {
            cursor = top + tap; answer = cursor; g.audio.sfx(Sfx.SELECT); done = true; return
        }
        if (inp.pressed(Btn.A) && n > 0) { answer = cursor; g.audio.sfx(Sfx.SELECT); done = true }
        else if (inp.pressed(Btn.B) && canCancel) { answer = -1; g.audio.sfx(Sfx.BLIP); done = true }
    }

    override fun draw(g: Game, s: Gfx) {
        s.box(x, y, w, h)
        if (title.isNotEmpty()) {
            s.rect(x + 3, y + 3, w - 6, 11, Pal.NAVY)
            s.text(title, x + 7, y + 5, Pal.WHITE)
        }
        val n = count()
        if (cursor < top) top = cursor
        if (cursor >= top + visible) top = (cursor - visible + 1).coerceAtLeast(0)
        for (k in 0 until visible) {
            val i = top + k
            if (i >= n) break
            val ry = y + header + k * rowH
            if (i == cursor) s.cursor(x + 5, ry + (rowH - 7) / 2)
            row(s, i, x + 12, ry, i == cursor)
        }
        if (top > 0) s.rect(x + w - 9, y + header - 2, 5, 1, Pal.RED)
        if (top + visible < n) s.moreArrow(x + w - 10, y + h - 7 - footerH)
        footer?.invoke(s, cursor)
    }
}

/** Keeps something drawn behind later steps (for menus that stay on screen under questions). */
class PushLayer(val draw: (Gfx) -> Unit) : Step() {
    override fun begin(g: Game) { g.layers.add(draw); done = true }
    override fun update(g: Game) { done = true }
}

class PopLayer : Step() {
    override fun begin(g: Game) { if (g.layers.isNotEmpty()) g.layers.removeAt(g.layers.size - 1); done = true }
    override fun update(g: Game) { done = true }
}

// ---------- Little helpers so scripts read like a story ----------

suspend fun SequenceScope<Step>.say(vararg pages: String) { for (p in pages) yield(Say(p)) }
suspend fun SequenceScope<Step>.ask(q: String, vararg opts: String): Int { val a = Ask(q, opts.toList()); yield(a); return a.answer }
suspend fun SequenceScope<Step>.yesNo(q: String): Boolean = ask(q, "YES", "NO") == 0
suspend fun SequenceScope<Step>.wait(frames: Int) = yield(Wait(frames))
suspend fun SequenceScope<Step>.act(fn: (Game) -> Unit) = yield(Do(fn))
suspend fun SequenceScope<Step>.fadeOut() = yield(Fade(true))
suspend fun SequenceScope<Step>.fadeIn() = yield(Fade(false))
suspend fun SequenceScope<Step>.pick(p: Picker): Int { yield(p); return p.answer }
/** Plays a jingle. The text carries on straight away, so there's no pause while it plays. */
suspend fun SequenceScope<Step>.jingle(song: Song) { yield(Do { it.audio.jingle(song) }) }
