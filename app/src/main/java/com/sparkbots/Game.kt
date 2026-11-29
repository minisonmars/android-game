package com.sparkbots

import android.app.AlertDialog
import android.content.Context
import android.text.InputFilter
import android.text.InputType
import android.widget.EditText
import org.json.JSONObject
import java.io.File

object Btn {
    const val UP = 0; const val DOWN = 1; const val LEFT = 2; const val RIGHT = 3
    const val A = 4; const val B = 5; const val START = 6
    const val COUNT = 7
}

/** Button state, updated once per game frame from touch and keys. */
class Input {
    val touch = BooleanArray(Btn.COUNT)
    val keys = BooleanArray(Btn.COUNT)
    private val pulse = BooleanArray(Btn.COUNT)
    private val now = BooleanArray(Btn.COUNT)
    private val before = BooleanArray(Btn.COUNT)
    private val frames = IntArray(Btn.COUNT)
    private var pendingTapX = -1
    private var pendingTapY = -1
    var tapX = -1; private set
    var tapY = -1; private set

    /** A one-frame press (for the Back button). */
    fun pulse(b: Int) { pulse[b] = true }
    fun tap(x: Int, y: Int) { pendingTapX = x; pendingTapY = y }

    fun tick() {
        for (i in 0 until Btn.COUNT) {
            before[i] = now[i]
            now[i] = touch[i] || keys[i] || pulse[i]
            pulse[i] = false
            frames[i] = if (now[i]) frames[i] + 1 else 0
        }
        tapX = pendingTapX; tapY = pendingTapY
        pendingTapX = -1; pendingTapY = -1
    }

    fun held(b: Int) = now[b]
    fun pressed(b: Int) = now[b] && !before[b]
    fun repeat(b: Int) = pressed(b) || (frames[b] >= 20 && frames[b] % 5 == 0)
}

class Game(val activity: MainActivity) {
    val gfx = Gfx()
    val input = Input()
    val audio = Audio()
    var player = Player()
    val world = World(this)
    private var runner: Runner? = null
    val layers = ArrayList<(Gfx) -> Unit>()
    var frame = 0L
    var fade = 0f
    var inWorld = false
    var fastText = false
    var devMode = false
    var noWild = false
    private val prefs = activity.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val saveFile = File(activity.filesDir, "save.json")

    init {
        audio.musicOn = prefs.getBoolean("music", true)
        audio.soundOn = prefs.getBoolean("sound", true)
        fastText = prefs.getBoolean("fastText", false)
        devMode = prefs.getBoolean("dev", false)
        when (activity.intent?.getStringExtra("smoke")) {
            "battle" -> this.run { smokeBattle() }
            "doubles" -> this.run { smokeBattle(doubles = true) }
            "rival" -> this.run { smokeRival() }
            "gallery" -> this.run { yield(Gallery()) }
            "workshop" -> this.run { smokeWorkshop() }
            "evolve" -> this.run { smokeWorkshop(evolve = true) }
            else -> {
                val smoke = activity.intent?.getStringExtra("smoke") ?: ""
                if (smoke.startsWith("map:")) this.run { smokeMap(smoke) } else this.run { titleScreen() }
            }
        }
    }

    /** Only for the automatic emulator test: a quick battle with a made-up team that is never saved. */
    var testMode = false
        private set

    private suspend fun SequenceScope<Step>.smokeBattle(doubles: Boolean = false) {
        testMode = true
        player = Player().apply {
            add(Robot(Dex.get(Dex.ZIPPIT), 12).apply { mark = 2; fit(Gadgets.get("sword")!!); heal() })
            add(Robot(Dex.get(Dex.FURNOX), 24).apply { mark = 3; fit(Gadgets.get("flamer")!!); fit(Gadgets.get("rockets")!!); fit(Gadgets.get("shield")!!); heal() })
            bag[Item.CHIP.ordinal] = 5; bag[Item.KIT.ordinal] = 3; set("starter")
        }
        act { it.world.enter("route1", 10, 24, 1) }
        wait(30)
        val b = BattleStep(BattleSetup(BattleKind.TRAINER, listOf(Robot(Dex.get(Dex.MAGNIX), 10), Robot(Dex.get(Dex.FROSTJAW), 10)),
            Scene.WOODS, "SKIER JO", Outfits.SKIER, "Brrr!", 100, doubles))
        yield(b)
        say("Test battle finished: ${b.outcome}")
    }

    /** Only for the automatic emulator test: the Emberton Workshop with plenty of bolts and kits. */
    private suspend fun SequenceScope<Step>.smokeRival() {
        testMode = true
        player = Player().apply {
            rival = "BIFF"; add(Robot(Dex.get(Dex.ZIPPIT), 5)); listOf("met_prof", "starter", "starter_1", "m_lostbot", "m_parcel", "md_parcel").forEach { set(it) }
        }
        act { it.world.enter("lab", 4, 4, 1) }
        wait(20)
        rivalBattle(this@Game, 1, Scene.TOWN)
        missionsMenu(this@Game)
    }

    private suspend fun SequenceScope<Step>.smokeMap(spec: String) {
        testMode = true
        val parts = spec.split(":")
        val (_, id, x, y) = parts
        player = Player().apply {
            add(Robot(Dex.get(Dex.IRONHULK), 30)); add(Robot(Dex.get(Dex.ZIPPIT), 30)); add(Robot(Dex.get(Dex.FURNOX), 30))
            listOf("met_prof", "starter", "gate1", "gate2", "gate3", "badge_1", "badge_2").forEach { set(it) }
            parts.getOrNull(4)?.split(",")?.filter { it.isNotEmpty() }?.forEach { set(it) }
        }
        noWild = true
        if (id == "customlab") player.apply {
            bolts = 5000
            for (sp in listOf(Dex.ZIPPIT, Dex.FURNOX, Dex.MAGNIX, Dex.CHIRPO)) for (sl in PartSlot.values()) addPart(sp, sl)
        }
        act { it.world.enter(id, x.toInt(), y.toInt(), 1) }
    }

    private suspend fun SequenceScope<Step>.smokeWorkshop(evolve: Boolean = false) {
        testMode = true
        player = Player().apply {
            add(Robot(Dex.get(Dex.IRONHULK), 25)); add(Robot(Dex.get(Dex.ZIPPIT), 12))
            bolts = 9000; bag[Item.V2KIT.ordinal] = 2; bag[Item.V3KIT.ordinal] = 1; set("starter")
        }
        act { it.world.enter("bay_ember", 8, 4, 1) }
        wait(30)
        if (evolve) evolveMenu(this@Game) else workshop(this@Game)
        say("Test workshop finished")
    }

    fun run(s: Script) { runner = Runner(s) }
    val busy get() = runner != null

    fun tick() {
        input.tick()
        frame++
        val r = runner
        if (r != null) {
            if (r.update(this)) { if (runner === r) runner = null; layers.clear() }
        } else if (inWorld) world.update()
        if (inWorld) player.playFrames++
    }

    fun draw() {
        val s = gfx
        if (inWorld) world.draw(s) else s.clear(Pal.INK)
        for (l in layers) l(s)
        runner?.draw(this, s)
        if (fade > 0f) s.rect(0, 0, Gfx.W, Gfx.H, ((fade.coerceIn(0f, 1f) * 255).toInt() shl 24) or 0x101018)
    }

    fun tapAt(x: Int, y: Int, w: Int, h: Int): Boolean =
        input.tapX >= x && input.tapX < x + w && input.tapY >= y && input.tapY < y + h

    /** Which row of a list was tapped, or -1. */
    fun tapIn(x: Int, y: Int, w: Int, h: Int, rowH: Int): Int =
        if (tapAt(x, y, w, h)) (input.tapY - y) / rowH else -1

    // ---------- Saving ----------

    fun hasSave() = saveFile.exists()

    fun save(): Boolean = if (testMode) false else try {
        val tmp = File(activity.filesDir, "save.tmp")
        tmp.writeText(player.toJson().toString())
        tmp.renameTo(saveFile)
    } catch (e: Exception) { false }

    /** Saves quietly when it's safe (walking around, not in the middle of something). */
    fun autosave() { if (inWorld && player.team.isNotEmpty()) save() }

    fun load(): Boolean = try {
        player = Player.fromJson(JSONObject(saveFile.readText()))
        true
    } catch (e: Exception) { false }

    fun saveSettings() {
        prefs.edit().putBoolean("music", audio.musicOn).putBoolean("sound", audio.soundOn)
            .putBoolean("fastText", fastText).putBoolean("dev", devMode).apply()
        if (!audio.musicOn) audio.play(null) else if (inWorld) audio.play(world.map.song)
    }

    fun openUpdates() = Updater.showDialog(activity)

    fun onPause() {
        if (inWorld && !busy) save()
        audio.pause()
    }

    // ---------- Title and new game ----------

    private suspend fun SequenceScope<Step>.titleScreen() {
        act { it.audio.play(Song.TITLE) }
        while (true) {
            val t = Title()
            yield(t)
            when (t.answer) {
                Title.CONTINUE -> {
                    if (!load()) { say("Sorry, the saved game couldn't be loaded."); continue }
                    fadeOut()
                    act { it.world.enter(it.player.map, it.player.x, it.player.y, it.player.dir) }
                    fadeIn()
                    return
                }
                Title.NEW -> {
                    if (hasSave() && !yesNo("Start a new adventure? Your old saved game will be replaced.")) continue
                    newGame()
                    return
                }
                Title.SETTINGS -> settings(this@Game)
            }
        }
    }

    private suspend fun SequenceScope<Step>.newGame() {
        fadeOut()
        act { it.player = Player(); it.fade = 1f }
        yield(Intro())
        val name = NameStep()
        yield(name)
        act { it.player.name = name.result }
        yield(RivalIntro())
        val rname = NameStep("THEIR NAME?", RIVAL_NAMES.shuffled().take(4) + "TYPE MY OWN", "Your rival's name")
        yield(rname)
        act { it.player.rival = rname.result }
        yield(Intro2(name.result))
        act { it.world.enter("home", 7, 2, 0) }
        fadeIn()
        say("GRAN: Morning, ${player.name}! Professor Wren is waiting for you at the lab, the one with the blue roof.",
            "GRAN: Today's the day you get your very own robot!")
        act { it.save() }
    }
}

/** The title screen with its menu. */
class Title : Step() {
    companion object { const val CONTINUE = 0; const val NEW = 1; const val SETTINGS = 2 }
    var answer = NEW
    private var c = 0
    private var n = 0
    private var options = listOf<Pair<String, Int>>()
    private var version = ""
    private var secretTaps = 0
    private var secretMsg = 0

    override fun begin(g: Game) {
        options = (if (g.hasSave()) listOf("CONTINUE" to CONTINUE) else emptyList()) + listOf("NEW GAME" to NEW, "SETTINGS" to SETTINGS)
        c = 0; n = 0
        g.fade = 0f
        version = Updater.installedVersion(g.activity)
        Updater.checkInBackground(g.activity)
    }

    override fun update(g: Game) {
        n++
        val i = g.input
        if (i.repeat(Btn.UP)) { c = (c + options.size - 1) % options.size; g.audio.sfx(Sfx.BLIP) }
        if (i.repeat(Btn.DOWN)) { c = (c + 1) % options.size; g.audio.sfx(Sfx.BLIP) }
        // Secret: tap the bottom line 7 times to switch dev mode on or off
        if (g.tapAt(0, 122, 160, 22)) {
            secretTaps++
            if (secretTaps >= 7) {
                secretTaps = 0
                g.devMode = !g.devMode
                g.saveSettings()
                g.audio.sfx(Sfx.UP)
                secretMsg = 120
            }
        }
        if (secretMsg > 0) secretMsg--
        val tap = g.tapIn(40, 92, 80, options.size * 11, 11)
        if (tap in options.indices) { c = tap; answer = options[c].second; g.audio.sfx(Sfx.SELECT); done = true; return }
        if (i.pressed(Btn.A) || i.pressed(Btn.START)) { answer = options[c].second; g.audio.sfx(Sfx.SELECT); done = true }
    }

    override fun draw(g: Game, s: Gfx) {
        s.clear(Pal.NAVY)
        // Stars
        for (k in 0 until 24) {
            val x = (k * 53 + (n / 4)) % 160; val y = (k * 29) % 88
            s.pixel(x, y, if ((k + n / 10) % 3 == 0) Pal.YELLOW else Pal.SKY)
        }
        // Logo
        val title = "SPARKBOTS"
        val x0 = 80 - title.length * 12 / 2
        for ((i, ch) in title.withIndex()) {
            val glyph = Font.glyph(ch) ?: continue
            val bob = if (((n / 6) + i) % 9 == 0) -1 else 0
            s.imageScaledTinted(glyph, x0 + i * 12 + 2, 14 + bob + 2, 10, 14, Pal.INK)
            s.imageScaledTinted(glyph, x0 + i * 12, 14 + bob, 10, 14, if (i % 2 == 0) Pal.YELLOW else Pal.ORANGE)
        }
        s.textCentre("A ROBOT BATTLING ADVENTURE", 80, 34, Pal.SKY)
        // Robots
        val bounce = (n / 12) % 2
        s.image(Art.robot(Dex.get(Dex.ZIPPIT)), 14, 44 + bounce)
        s.image(Art.robot(Dex.get(Dex.GEARPUP)), 60, 44 + (1 - bounce))
        s.image(Art.robot(Dex.get(Dex.FURNOX)), 106, 44 + bounce)
        // Menu
        for ((k, o) in options.withIndex()) {
            val y = 92 + k * 11
            if (k == c) s.cursor(48, y, Pal.YELLOW)
            s.text(o.first, 56, y, Pal.WHITE)
        }
        val v = Updater.available(g.activity)
        if (secretMsg > 0) {
            s.rect(0, 124, 160, 20, Pal.PURPLE)
            s.textCentre(if (g.devMode) "DEV MODE ON" else "DEV MODE OFF", 80, 126, Pal.WHITE)
            s.textCentre("SEE MENU IN THE GAME", 80, 136, Pal.WHITE)
        } else if (v != null) {
            s.rect(0, 124, 160, 11, Pal.ORANGE)
            s.textCentre("VERSION $v IS READY", 80, 126, Pal.INK)
            s.textCentre("SETTINGS > UPDATES", 80, 136, Pal.ORANGE)
        } else s.textCentre("VERSION $version", 80, 134, Pal.GREY)
    }
}

/** Professor Wren's welcome, on a dark screen. */
class Intro : Step() {
    private val say = Say("PROF WREN: Hello there! Welcome to VOLTARIA, the land of SPARKBOTS, where friendly robots live everywhere. " +
        "I'm PROFESSOR WREN. I study robots! " + Lore.SPARK + " Before we begin... what's your name?")
    override fun begin(g: Game) { g.fade = 0f; g.audio.play(Song.TOWN); say.start(g) }
    override fun update(g: Game) { say.update(g); if (say.done) done = true }
    override fun draw(g: Game, s: Gfx) {
        s.clear(Pal.INK)
        s.imageScaled(Art.person(Outfits.PROF, 0, 0), 64, 30, 32, 32)
        say.draw(g, s)
    }
}

class Intro2(val name: String) : Step() {
    private val say = Say("PROF WREN: $name! What a great name. Robots can be your friends, your team mates and your helpers. " +
        "Let's find you a robot of your own. Your adventure starts now!")
    override fun begin(g: Game) { say.start(g) }
    override fun update(g: Game) { say.update(g); if (say.done) done = true }
    override fun draw(g: Game, s: Gfx) {
        s.clear(Pal.INK)
        s.imageScaled(Art.person(Art.HERO, 0, 0), 64, 30, 32, 32)
        say.draw(g, s)
    }
}

/** Choose a name from a list, or type one. */
/** Professor Wren introduces your rival: their grandchild, and your next-door neighbour. */
class RivalIntro : Step() {
    private val say = Say("PROF WREN: And this is my grandchild, your next-door neighbour. They've wanted a robot of their own for YEARS. " +
        "They can be a little... competitive. Now, what was their name again?")
    override fun begin(g: Game) { say.start(g) }
    override fun update(g: Game) { say.update(g); if (say.done) done = true }
    override fun draw(g: Game, s: Gfx) {
        s.clear(Pal.INK)
        s.imageScaled(Art.person(Outfits2.RIVAL, 0, 0), 64, 30, 32, 32)
        say.draw(g, s)
    }
}

class NameStep(val title: String = "YOUR NAME?", private val names: List<String> = listOf("SAM", "ALEX", "JO", "KIT", "TYPE MY OWN"),
               val dialogTitle: String = "Your name") : Step() {
    var result = names[0]
    private var c = 0
    private var waiting = false

    override fun begin(g: Game) { c = 0; waiting = false }

    override fun update(g: Game) {
        if (waiting) return
        val i = g.input
        if (i.repeat(Btn.UP)) { c = (c + names.size - 1) % names.size; g.audio.sfx(Sfx.BLIP) }
        if (i.repeat(Btn.DOWN)) { c = (c + 1) % names.size; g.audio.sfx(Sfx.BLIP) }
        val tap = g.tapIn(40, 40, 80, names.size * 12, 12)
        if (tap in names.indices) c = tap
        if (tap in names.indices || i.pressed(Btn.A)) {
            g.audio.sfx(Sfx.SELECT)
            if (c < names.size - 1) { result = names[c]; done = true; return }
            waiting = true
            val edit = EditText(g.activity).apply {
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
                filters = arrayOf(InputFilter.LengthFilter(8))
                hint = "Up to 8 letters"
            }
            AlertDialog.Builder(g.activity).setTitle(dialogTitle).setView(edit)
                .setPositiveButton("OK") { _, _ ->
                    val t = edit.text.toString().uppercase().filter { it.isLetterOrDigit() || it == ' ' }.trim().take(8)
                    if (t.isNotEmpty()) { result = t; done = true } else waiting = false
                }
                .setNegativeButton("Cancel") { _, _ -> waiting = false }
                .setOnCancelListener { waiting = false }
                .show()
        }
    }

    override fun draw(g: Game, s: Gfx) {
        s.clear(Pal.INK)
        s.box(30, 20, 100, 16 + names.size * 12 + 8)
        s.textCentre(title, 80, 26)
        for ((k, nm) in names.withIndex()) {
            val y = 42 + k * 12
            if (k == c) s.cursor(38, y)
            s.text(nm, 46, y)
        }
    }
}

/** Only for the automatic emulator test: every robot on one screen (V1 on top, V3 below for a few). */
class Gallery : Step() {
    override fun update(g: Game) {}
    override fun draw(g: Game, s: Gfx) {
        s.clear(Pal.WHITE)
        for ((i, sp) in Dex.all.withIndex()) s.imageScaled(Art.robot(sp), (i % 8) * 20, (i / 8) * 20, 20, 20)
        for ((i, sp) in Dex.all.takeLast(8).withIndex()) s.imageScaled(Art.robot(sp, 3), i * 20, 104, 20, 20)
    }
}
