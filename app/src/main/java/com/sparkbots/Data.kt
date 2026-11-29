package com.sparkbots

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Power types, in a circle. Each one is strong against the next two and weak against the two before:
 * HEAT melts FROST and overloads SPARK. FROST freezes SPARK circuits and makes MAGNETS brittle.
 * SPARK scrambles MAGNETS and zaps IMPACT fists. MAGNET catches IMPACT and pulls SONIC speakers apart.
 * IMPACT smashes SONIC speakers and stamps out HEAT. SONIC shakes HEAT engines apart and shatters FROST.
 */
enum class PType(val label: String, val colour: Int, val dark: Int) {
    HEAT("HEAT", Pal.ORANGE, Pal.DARKRED),
    FROST("FROST", Pal.SKY, Pal.BLUE),
    SPARK("SPARK", Pal.YELLOW, Pal.GOLD),
    MAGNET("MAGNET", Pal.PURPLE, Pal.NAVY),
    IMPACT("IMPACT", Pal.LIGHTGREY, Pal.DARKGREY),
    SONIC("SONIC", Pal.PINK, Pal.PURPLE);

    private fun step(target: PType) = (target.ordinal - ordinal + 6) % 6

    /** The two types this type hits extra hard. */
    val strongVs: List<PType> get() = values().filter { step(it) == 1 || step(it) == 2 }
    /** The two types that hit this type extra hard. */
    val weakTo: List<PType> get() = values().filter { it.step(this) == 1 || it.step(this) == 2 }

    /** Damage multiplier when a move of this type hits a robot of type [target]. */
    fun against(target: PType): Float = when (step(target)) {
        1, 2 -> 2f
        4, 5 -> 0.5f
        else -> 1f
    }
}

/** Weight classes, like boxing: light ones dodge, heavy ones hit hard but move last. */
enum class WClass(val label: String, val dodge: Float, val size: Int) {
    LIGHT("LIGHT", 0.15f, 26),
    MIDDLE("MIDDLE", 0.06f, 33),
    HEAVY("HEAVY", 0.0f, 40)
}

enum class MoveKind { HIT, QUICK, RAISE_ATK, RAISE_DEF, RAISE_SPD, LOWER_ATK, LOWER_DEF, LOWER_SPD, REPAIR }

class Move(
    val id: String, val name: String, val type: PType, val power: Int, val accuracy: Int, val pp: Int,
    val kind: MoveKind = MoveKind.HIT, val desc: String = ""
)

object Moves {
    val all = listOf(
        // Impact
        Move("bonk", "BONK", PType.IMPACT, 35, 100, 35, desc = "A friendly bonk."),
        Move("piston", "PISTON PUNCH", PType.IMPACT, 60, 95, 20, desc = "A springy punch."),
        Move("gearcrush", "GEAR CRUSH", PType.IMPACT, 90, 85, 10, desc = "Heavy spinning gears."),
        Move("dash", "QUICK DASH", PType.IMPACT, 40, 100, 25, MoveKind.QUICK, "Always goes first."),
        // Heat
        Move("puff", "WARM PUFF", PType.HEAT, 35, 100, 30, desc = "A puff of warm steam."),
        Move("flamejet", "FLAME JET", PType.HEAT, 60, 95, 20, desc = "A jet of bright flame."),
        Move("magmafist", "MAGMA FIST", PType.HEAT, 90, 85, 10, desc = "A glowing hot fist."),
        // Frost
        Move("chill", "CHILL BREEZE", PType.FROST, 35, 100, 30, desc = "A frosty breeze."),
        Move("icespike", "ICE SPIKE", PType.FROST, 60, 95, 20, desc = "Throws a spike of ice."),
        Move("blizzard", "BLIZZARD BEAM", PType.FROST, 90, 85, 10, desc = "A beam of swirling snow."),
        // Spark
        Move("zap", "ZAP", PType.SPARK, 35, 100, 30, desc = "A tiny tingly zap."),
        Move("sparkshot", "SPARK SHOT", PType.SPARK, 60, 95, 20, desc = "Shoots a ball of sparks."),
        Move("thunder", "THUNDER COIL", PType.SPARK, 90, 85, 10, desc = "A crackling coil blast."),
        // Magnet
        Move("tug", "MAGNET TUG", PType.MAGNET, 35, 100, 30, desc = "Tugs the foe off balance."),
        Move("magnobeam", "MAGNO BEAM", PType.MAGNET, 60, 95, 20, desc = "A beam that pulls hard."),
        Move("ironstorm", "IRON STORM", PType.MAGNET, 90, 85, 10, desc = "A storm of flying bolts."),
        // Sonic
        Move("beep", "BEEP", PType.SONIC, 35, 100, 30, desc = "A loud little beep."),
        Move("buzz", "BUZZ WAVE", PType.SONIC, 60, 95, 20, desc = "A wobbly buzzing wave."),
        Move("boom", "SONIC BOOM", PType.SONIC, 90, 85, 10, desc = "A huge booming blast."),
        // Boosts and tricks
        Move("overclock", "OVERCLOCK", PType.SPARK, 0, 100, 15, MoveKind.RAISE_ATK, "Raises own POWER."),
        Move("polish", "POLISH", PType.IMPACT, 0, 100, 15, MoveKind.RAISE_DEF, "Raises own ARMOUR."),
        Move("turbo", "TURBO", PType.HEAT, 0, 100, 15, MoveKind.RAISE_SPD, "Raises own SPEED."),
        Move("honk", "SILLY HONK", PType.SONIC, 0, 100, 20, MoveKind.LOWER_ATK, "Lowers foe's POWER."),
        Move("fizz", "STATIC FIZZ", PType.SPARK, 0, 95, 20, MoveKind.LOWER_DEF, "Lowers foe's ARMOUR."),
        Move("frostbite", "COLD SNAP", PType.FROST, 0, 95, 20, MoveKind.LOWER_SPD, "Lowers foe's SPEED."),
        Move("oilup", "OIL UP", PType.IMPACT, 0, 100, 8, MoveKind.REPAIR, "Repairs half its HP."),
        // Legendary moves
        Move("aurora", "AURORA RAY", PType.FROST, 110, 90, 8, desc = "A dazzling ray of light."),
        Move("solar", "SOLAR FLARE", PType.HEAT, 110, 90, 8, desc = "As bright as the sun."),
        Move("storm", "STORM CALL", PType.SPARK, 110, 90, 8, desc = "Calls down the thunder of the GREAT SPARK.")
    )
    private val byId by lazy { (all + Gadgets.all.map { it.move }).associateBy { it.id } }
    fun get(id: String): Move = byId[id] ?: all[0]
}

/** How a robot is drawn: picked parts and colours. */
class Look(
    val body: Int, val head: Int, val eyes: Int, val top: Int, val arms: Int, val legs: Int,
    val main: Int, val second: Int, val eye: Int = Pal.SKY
)

class Species(
    val id: Int, val name: String, val type: PType, val wclass: WClass,
    val hp: Int, val atk: Int, val def: Int, val spd: Int,
    val learn: List<Pair<Int, String>>, val look: Look,
    val befriend: Int, val xp: Int, val desc: String, val legendary: Boolean = false
)

object Dex {
    // Body: 0 box, 1 round, 2 tall, 3 tank.  Head: 0 square, 1 dome, 2 none, 3 wedge.
    // Eyes: 0 two dots, 1 visor, 2 one big eye.  Top: 0 none, 1 antenna, 2 two antennas, 3 fins, 4 crown.
    // Arms: 0 none, 1 thin, 2 big fists, 3 cannons.  Legs: 0 legs, 1 wheels, 2 treads, 3 hover jets.
    val all = listOf(
        Species(1, "ZIPPIT", PType.SPARK, WClass.LIGHT, 38, 52, 38, 90,
            listOf(1 to "zap", 1 to "dash", 6 to "overclock", 11 to "sparkshot", 18 to "fizz", 26 to "thunder"),
            Look(1, 1, 0, 1, 1, 1, Pal.YELLOW, Pal.BLUE), 190, 55, "A zippy little bot that fizzes when it is happy."),
        Species(2, "EMBERBUG", PType.HEAT, WClass.LIGHT, 36, 56, 36, 86,
            listOf(1 to "puff", 1 to "dash", 7 to "turbo", 12 to "flamejet", 20 to "honk", 28 to "magmafist"),
            Look(1, 2, 0, 2, 0, 3, Pal.ORANGE, Pal.RED), 190, 55, "Glows like a lantern on cold nights."),
        Species(3, "CHIRPO", PType.SONIC, WClass.LIGHT, 40, 48, 40, 92,
            listOf(1 to "beep", 3 to "honk", 8 to "dash", 13 to "buzz", 21 to "turbo", 29 to "boom"),
            Look(2, 3, 2, 3, 1, 0, Pal.PINK, Pal.WHITE), 200, 52, "Sings little songs it learned from birds."),
        Species(4, "FLURRIX", PType.FROST, WClass.LIGHT, 38, 50, 42, 88,
            listOf(1 to "chill", 1 to "dash", 7 to "frostbite", 12 to "icespike", 19 to "turbo", 27 to "blizzard"),
            Look(1, 1, 1, 3, 0, 3, Pal.SKY, Pal.WHITE), 190, 55, "Floats about leaving a trail of snowflakes."),
        Species(5, "GEARPUP", PType.IMPACT, WClass.MIDDLE, 55, 66, 58, 62,
            listOf(1 to "bonk", 4 to "polish", 9 to "piston", 15 to "dash", 21 to "oilup", 27 to "gearcrush"),
            Look(0, 0, 0, 3, 2, 0, Pal.LIGHTGREY, Pal.RED), 120, 64, "Loyal and bouncy. Wags its gear tail."),
        Species(6, "MAGNIX", PType.MAGNET, WClass.MIDDLE, 58, 62, 64, 56,
            listOf(1 to "tug", 5 to "polish", 10 to "magnobeam", 16 to "fizz", 22 to "oilup", 28 to "ironstorm"),
            Look(0, 0, 2, 2, 3, 1, Pal.PURPLE, Pal.RED), 120, 64, "Paper clips follow it everywhere."),
        Species(7, "VOLTBACK", PType.SPARK, WClass.MIDDLE, 56, 68, 56, 64,
            listOf(1 to "zap", 1 to "bonk", 8 to "overclock", 12 to "sparkshot", 19 to "piston", 27 to "thunder"),
            Look(3, 3, 1, 2, 1, 0, Pal.YELLOW, Pal.DARKGREY), 120, 64, "Stores lightning in the coils on its back."),
        Species(8, "FROSTJAW", PType.FROST, WClass.MIDDLE, 60, 64, 60, 58,
            listOf(1 to "chill", 1 to "bonk", 8 to "frostbite", 13 to "icespike", 20 to "polish", 27 to "blizzard"),
            Look(0, 3, 0, 3, 2, 2, Pal.TEAL, Pal.WHITE), 120, 64, "Its icy grin is friendlier than it looks."),
        Species(9, "IRONHULK", PType.IMPACT, WClass.HEAVY, 82, 84, 82, 30,
            listOf(1 to "bonk", 1 to "polish", 10 to "piston", 17 to "oilup", 24 to "gearcrush"),
            Look(3, 0, 1, 0, 2, 2, Pal.GREY, Pal.YELLOW), 50, 80, "Slow, steady and as strong as a digger."),
        Species(10, "FURNOX", PType.HEAT, WClass.HEAVY, 80, 88, 76, 32,
            listOf(1 to "puff", 1 to "bonk", 9 to "flamejet", 16 to "polish", 24 to "magmafist"),
            Look(3, 1, 0, 3, 2, 2, Pal.RED, Pal.ORANGE), 50, 80, "Its tummy is a cosy little furnace."),
        Species(11, "BOOMBLOX", PType.SONIC, WClass.HEAVY, 84, 82, 78, 28,
            listOf(1 to "beep", 1 to "honk", 10 to "buzz", 17 to "polish", 25 to "boom"),
            Look(0, 2, 2, 1, 3, 2, Pal.PINK, Pal.NAVY), 50, 80, "A walking speaker. Loves dancing."),
        Species(12, "LODESTOMP", PType.MAGNET, WClass.HEAVY, 86, 80, 84, 26,
            listOf(1 to "tug", 1 to "polish", 9 to "magnobeam", 17 to "oilup", 25 to "ironstorm"),
            Look(3, 0, 5, 7, 2, 0, Pal.NAVY, Pal.PURPLE), 50, 80, "Each stomp makes nearby spoons jump."),
        Species(13, "AURORA-X", PType.FROST, WClass.HEAVY, 90, 92, 88, 68,
            listOf(1 to "icespike", 1 to "frostbite", 1 to "polish", 20 to "blizzard", 26 to "aurora"),
            Look(2, 1, 1, 4, 1, 3, Pal.WHITE, Pal.SKY, Pal.PINK), 20, 140,
            "A legend of the Crystal Cave. Its body shimmers like the northern lights.", legendary = true),
        Species(14, "SOLARION", PType.HEAT, WClass.MIDDLE, 86, 96, 80, 76,
            listOf(1 to "flamejet", 1 to "turbo", 1 to "overclock", 20 to "magmafist", 25 to "solar"),
            Look(1, 3, 1, 4, 3, 3, Pal.GOLD, Pal.ORANGE, Pal.RED), 20, 140,
            "A legend said to carry a tiny sun in its chest.", legendary = true),
        // Wave 2: original robots that nod to classic kinds of film and game robots.
        Species(15, "COMPACTO", PType.IMPACT, WClass.LIGHT, 40, 54, 44, 80,
            listOf(1 to "bonk", 1 to "polish", 7 to "dash", 12 to "piston", 20 to "oilup", 28 to "gearcrush"),
            Look(0, 5, 4, 0, 4, 7, Pal.TAN, Pal.BROWN), 180, 56, "Tidies up rubbish into neat little cubes. Keeps the shiny bits."),
        Species(16, "BLEEPDOME", PType.SPARK, WClass.LIGHT, 38, 50, 42, 88,
            listOf(1 to "beep", 1 to "zap", 6 to "fizz", 11 to "sparkshot", 19 to "overclock", 27 to "thunder"),
            Look(6, 1, 2, 1, 0, 1, Pal.WHITE, Pal.BLUE), 190, 55, "Talks only in bleeps and whistles. Everyone understands it anyway."),
        Species(17, "PROTOCOG", PType.SONIC, WClass.MIDDLE, 54, 58, 60, 62,
            listOf(1 to "beep", 1 to "polish", 8 to "honk", 13 to "buzz", 20 to "oilup", 28 to "boom"),
            Look(2, 0, 0, 0, 1, 0, Pal.GOLD, Pal.TAN), 120, 64, "Speaks six million languages, and worries in all of them."),
        Species(18, "BIGBOLT", PType.IMPACT, WClass.HEAVY, 88, 86, 80, 26,
            listOf(1 to "bonk", 1 to "polish", 10 to "piston", 17 to "oilup", 25 to "gearcrush"),
            Look(2, 1, 1, 0, 2, 0, Pal.GREY, Pal.DARKGREY), 50, 82, "A gentle giant from the sky. Loves comics and squirrels."),
        Species(19, "ROBOROVER", PType.MAGNET, WClass.LIGHT, 40, 52, 40, 88,
            listOf(1 to "tug", 1 to "dash", 7 to "honk", 12 to "magnobeam", 19 to "turbo", 27 to "ironstorm"),
            Look(0, 3, 0, 7, 0, 0, Pal.GREY, Pal.PURPLE), 190, 55, "A loyal robot dog. Fetches bolts, but won't give them back."),
        Species(20, "WHEELWARP", PType.HEAT, WClass.MIDDLE, 54, 66, 54, 70,
            listOf(1 to "puff", 1 to "dash", 8 to "turbo", 13 to "flamejet", 20 to "piston", 28 to "magmafist"),
            Look(4, 3, 1, 3, 1, 1, Pal.RED, Pal.BLUE), 110, 66, "Folds up into a race car when it's in a hurry. Always in a hurry."),
        Species(21, "VALKYRIX", PType.SPARK, WClass.HEAVY, 80, 90, 76, 40,
            listOf(1 to "zap", 1 to "polish", 9 to "sparkshot", 16 to "overclock", 24 to "thunder"),
            Look(0, 6, 5, 8, 3, 3, Pal.WHITE, Pal.BLUE, Pal.YELLOW), 40, 86, "A giant battle suit with a tiny, very brave pilot robot inside."),
        Species(22, "DUSTDISC", PType.FROST, WClass.LIGHT, 36, 46, 44, 94,
            listOf(1 to "chill", 1 to "dash", 6 to "frostbite", 11 to "icespike", 18 to "turbo", 26 to "blizzard"),
            Look(1, 2, 3, 0, 0, 1, Pal.SKY, Pal.DARKGREY), 200, 52, "Zooms round floors hoovering up crumbs. Bumps into everything."),
        Species(23, "SCREENIE", PType.SONIC, WClass.MIDDLE, 56, 60, 56, 64,
            listOf(1 to "beep", 1 to "fizz", 8 to "honk", 12 to "buzz", 19 to "sparkshot", 27 to "boom"),
            Look(0, 4, 0, 2, 1, 0, Pal.TEAL, Pal.PINK), 120, 64, "Its face is a TV. It shows cartoons when it's happy."),
        Species(24, "PUNCHTRON", PType.IMPACT, WClass.MIDDLE, 56, 72, 56, 60,
            listOf(1 to "bonk", 1 to "dash", 7 to "polish", 12 to "piston", 19 to "turbo", 27 to "gearcrush"),
            Look(0, 0, 5, 8, 2, 0, Pal.RED, Pal.BLUE), 110, 66, "A retired boxing robot. Still bounces on its toes."),
        Species(25, "GLACIOMECH", PType.FROST, WClass.HEAVY, 86, 82, 86, 26,
            listOf(1 to "chill", 1 to "polish", 9 to "icespike", 16 to "frostbite", 24 to "blizzard"),
            Look(3, 0, 4, 0, 6, 7, Pal.WHITE, Pal.SKY), 50, 82, "Built to dig through glaciers. Now it mostly makes snow cones."),
        // Wave 3: robots that are also vehicles
        Species(26, "COPTOPS", PType.SONIC, WClass.LIGHT, 36, 50, 38, 94,
            listOf(1 to "beep", 1 to "dash", 7 to "honk", 12 to "buzz", 19 to "turbo", 27 to "boom"),
            Look(5, 6, 0, 5, 0, 6, Pal.ORANGE, Pal.DARKGREY), 190, 55, "A little helicopter bot. Its propeller goes WHUP WHUP WHUP when it's excited."),
        Species(27, "DIGDOZER", PType.IMPACT, WClass.HEAVY, 86, 88, 82, 24,
            listOf(1 to "bonk", 1 to "polish", 10 to "piston", 17 to "oilup", 25 to "gearcrush"),
            Look(4, 0, 5, 6, 6, 7, Pal.YELLOW, Pal.DARKGREY), 50, 82, "Digs tunnels for fun. Has never once found the other side of the world."),
        Species(28, "LOCOMOTO", PType.HEAT, WClass.HEAVY, 84, 86, 80, 30,
            listOf(1 to "puff", 1 to "bonk", 9 to "flamejet", 16 to "turbo", 24 to "magmafist"),
            Look(6, 5, 0, 0, 0, 7, Pal.RED, Pal.GOLD), 50, 82, "A steam train robot. Says CHOO CHOO instead of hello. Every time."),
        Species(29, "SUBMARIX", PType.FROST, WClass.MIDDLE, 58, 60, 62, 58,
            listOf(1 to "chill", 1 to "tug", 8 to "frostbite", 13 to "icespike", 20 to "polish", 28 to "blizzard"),
            Look(5, 6, 2, 5, 4, 3, Pal.TEAL, Pal.YELLOW), 120, 64, "A submarine bot from the icy lakes. Blows bubbles when it's thinking."),
        Species(30, "MOONROVER", PType.MAGNET, WClass.MIDDLE, 56, 60, 62, 60,
            listOf(1 to "tug", 1 to "beep", 8 to "polish", 13 to "magnobeam", 20 to "oilup", 28 to "ironstorm"),
            Look(4, 4, 1, 2, 4, 4, Pal.LIGHTGREY, Pal.PURPLE), 120, 64, "Built to explore the moon. Got lost on the way and liked it here."),
        Species(31, "SKITTLEG", PType.SPARK, WClass.LIGHT, 36, 54, 38, 90,
            listOf(1 to "zap", 1 to "dash", 6 to "fizz", 11 to "sparkshot", 18 to "overclock", 26 to "thunder"),
            Look(1, 2, 3, 1, 4, 4, Pal.YELLOW, Pal.NAVY), 190, 55, "Scuttles on eight thin legs. Totally harmless, but it does make people jump."),
        Species(32, "BLASTOFF", PType.HEAT, WClass.LIGHT, 34, 58, 34, 96,
            listOf(1 to "puff", 1 to "dash", 7 to "turbo", 12 to "flamejet", 20 to "fizz", 28 to "magmafist"),
            Look(7, 6, 0, 3, 5, 3, Pal.WHITE, Pal.RED), 180, 56, "A pocket rocket. Counts down from ten before every single move."),
        Species(33, "SIRENIX", PType.SONIC, WClass.MIDDLE, 56, 62, 58, 64,
            listOf(1 to "beep", 1 to "bonk", 7 to "honk", 12 to "buzz", 20 to "dash", 27 to "boom"),
            Look(4, 0, 1, 6, 1, 1, Pal.NAVY, Pal.WHITE), 120, 64, "A patrol car bot that keeps the roads tidy. NEE-NAW!"),
        Species(34, "TANKTON", PType.MAGNET, WClass.HEAVY, 88, 82, 88, 22,
            listOf(1 to "tug", 1 to "polish", 9 to "magnobeam", 17 to "oilup", 25 to "ironstorm"),
            Look(4, 3, 5, 8, 3, 7, Pal.DARKGREEN, Pal.BROWN), 50, 82, "Rolls along very slowly and very proudly. Its cannons fire confetti."),
        Species(35, "WINGLET", PType.SPARK, WClass.MIDDLE, 54, 62, 52, 72,
            listOf(1 to "zap", 1 to "dash", 8 to "overclock", 12 to "sparkshot", 20 to "turbo", 28 to "thunder"),
            Look(5, 1, 4, 0, 5, 1, Pal.SKY, Pal.WHITE), 110, 66, "A little aeroplane bot. Does loop-the-loops when nobody is watching."),
        // Wave 4: robots of the coast, the islands and Rust Rock
        Species(36, "PINCHER", PType.IMPACT, WClass.LIGHT, 40, 58, 46, 84,
            listOf(1 to "bonk", 1 to "dash", 7 to "polish", 12 to "piston", 20 to "turbo", 28 to "gearcrush"),
            Look(1, 2, 0, 0, 4, 4, Pal.RED, Pal.ORANGE), 180, 56, "A crab robot that walks sideways everywhere. Even into battle."),
        Species(37, "BUOYBOT", PType.SONIC, WClass.MIDDLE, 58, 60, 60, 60,
            listOf(1 to "beep", 1 to "chill", 8 to "honk", 13 to "buzz", 20 to "oilup", 28 to "boom"),
            Look(6, 1, 2, 6, 1, 3, Pal.RED, Pal.WHITE), 120, 64, "Bobs about in the harbour, flashing its light to say hello to boats."),
        Species(38, "ANCHORON", PType.MAGNET, WClass.HEAVY, 90, 84, 86, 22,
            listOf(1 to "tug", 1 to "polish", 9 to "magnobeam", 17 to "oilup", 25 to "ironstorm"),
            Look(3, 0, 5, 0, 2, 7, Pal.NAVY, Pal.GREY), 50, 84, "Drops its anchor arm and refuses to budge. Very stubborn, very loyal."),
        Species(39, "VINEVOLT", PType.SPARK, WClass.MIDDLE, 54, 66, 54, 70,
            listOf(1 to "zap", 1 to "tug", 8 to "fizz", 13 to "sparkshot", 20 to "overclock", 28 to "thunder"),
            Look(2, 3, 3, 7, 1, 4, Pal.LIME, Pal.DARKGREEN), 110, 66, "Swings through the jungle on its cables, humming quietly to itself."),
        Species(40, "TOTEMATIC", PType.IMPACT, WClass.HEAVY, 88, 84, 88, 24,
            listOf(1 to "bonk", 1 to "polish", 10 to "piston", 17 to "oilup", 25 to "gearcrush"),
            Look(7, 0, 1, 4, 2, 0, Pal.TAN, Pal.GOLD), 45, 86, "An ancient guard robot from the ruins. Older than anyone's great-great-gran."),
        Species(41, "PARROTRON", PType.SONIC, WClass.LIGHT, 38, 56, 38, 92,
            listOf(1 to "beep", 1 to "dash", 6 to "honk", 11 to "buzz", 19 to "turbo", 27 to "boom"),
            Look(1, 3, 0, 8, 5, 0, Pal.GREEN, Pal.RED), 180, 56, "Copies every sound it hears. Its favourite is the kettle."),
        Species(42, "SCRAPJAW", PType.HEAT, WClass.MIDDLE, 58, 70, 56, 60,
            listOf(1 to "puff", 1 to "bonk", 8 to "turbo", 13 to "flamejet", 20 to "piston", 28 to "magmafist"),
            Look(0, 3, 5, 8, 6, 2, Pal.ORANGE, Pal.DARKGREY), 110, 68, "Built by the Rust Raiders out of old bins. Grumpy on the outside, soft on the inside."),
        Species(43, "RUSTWING", PType.MAGNET, WClass.LIGHT, 38, 56, 40, 94,
            listOf(1 to "tug", 1 to "dash", 7 to "fizz", 12 to "magnobeam", 20 to "turbo", 28 to "ironstorm"),
            Look(5, 6, 4, 0, 5, 3, Pal.BROWN, Pal.ORANGE), 170, 58, "A rusty little jet. It squeaks when it turns, so it can never sneak up on anyone."),
        Species(44, "STORMHEART", PType.SPARK, WClass.HEAVY, 96, 98, 90, 70,
            listOf(1 to "thunder", 1 to "overclock", 1 to "polish", 20 to "sparkshot", 30 to "storm"),
            Look(2, 1, 1, 4, 3, 3, Pal.WHITE, Pal.YELLOW, Pal.SKY), 15, 160,
            "The heart of the GREAT SPARK itself. Thunder rumbles whenever it laughs.", legendary = true)
    )
    private val byId = all.associateBy { it.id }
    /** Robots built at the Custom Lab (ids from 100). Filled in when a save is loaded. */
    val custom = HashMap<Int, Species>()
    fun get(id: Int): Species = byId[id] ?: custom[id] ?: all[0]
    const val ZIPPIT = 1; const val EMBERBUG = 2; const val CHIRPO = 3; const val FLURRIX = 4
    const val GEARPUP = 5; const val MAGNIX = 6; const val VOLTBACK = 7; const val FROSTJAW = 8
    const val IRONHULK = 9; const val FURNOX = 10; const val BOOMBLOX = 11; const val LODESTOMP = 12
    const val AURORAX = 13; const val SOLARION = 14
    const val COMPACTO = 15; const val BLEEPDOME = 16; const val PROTOCOG = 17; const val BIGBOLT = 18
    const val ROBOROVER = 19; const val WHEELWARP = 20; const val VALKYRIX = 21; const val DUSTDISC = 22
    const val SCREENIE = 23; const val PUNCHTRON = 24; const val GLACIOMECH = 25
    const val COPTOPS = 26; const val DIGDOZER = 27; const val LOCOMOTO = 28; const val SUBMARIX = 29; const val MOONROVER = 30
    const val SKITTLEG = 31; const val BLASTOFF = 32; const val SIRENIX = 33; const val TANKTON = 34; const val WINGLET = 35
    const val PINCHER = 36; const val BUOYBOT = 37; const val ANCHORON = 38; const val VINEVOLT = 39; const val TOTEMATIC = 40
    const val PARROTRON = 41; const val SCRAPJAW = 42; const val RUSTWING = 43; const val STORMHEART = 44
}

/** Upgrade slots bought at a Workshop. */
enum class Stat(val label: String) { HP("CORE"), ATK("POWER"), DEF("ARMOUR"), SPD("SPEED") }

class MoveSlot(val move: Move, var pp: Int)

/** One robot that belongs to someone. */
class Robot(val species: Species, var level: Int) {
    var nick: String = species.name
    var xp: Int = xpFor(level)
    val upgrades = IntArray(4)
    val moves = ArrayList<MoveSlot>()
    /** Fitted gadgets, each with its own move. */
    val gear = ArrayList<Pair<Gadget, MoveSlot>>()
    /** 1 = original, 2 = V2, 3 = V3. */
    var mark = 1
    var hp: Int = 0

    init {
        for ((lv, id) in species.learn) if (lv <= level) learn(Moves.get(id))
        hp = maxHp
    }

    val name get() = if (mark > 1) "$nick V$mark" else nick

    private val markMul get() = when (mark) { 2 -> 1.12f; 3 -> 1.25f; else -> 1f }
    fun gadgetBonus(s: Stat) = gear.filter { it.first.stat == s }.sumOf { it.first.bonus }
    /** Gadget slots: light 1 (small gadgets only), middle 1, heavy 2. V3 adds one more. */
    val slots get() = (if (species.wclass == WClass.HEAVY) 2 else 1) + (if (mark >= 3) 1 else 0)
    fun canCarry(g: Gadget) = species.wclass != WClass.LIGHT || g.small

    private fun calc(base: Int, s: Stat) =
        ((2 * base * level) / 100 * markMul).toInt() + 5 + upgrades[s.ordinal] * (2 + level / 8) + gadgetBonus(s)

    val maxHp get() = ((2 * species.hp * level) / 100 * markMul).toInt() + level + 12 + upgrades[0] * (3 + level / 5) + gadgetBonus(Stat.HP)

    /** Learned moves plus gadget moves. */
    fun allMoves(): List<MoveSlot> = moves + gear.map { it.second }

    fun fit(g: Gadget) { gear.add(g to MoveSlot(g.move, g.move.pp)) }
    val atk get() = calc(species.atk, Stat.ATK)
    val def get() = calc(species.def, Stat.DEF)
    val spd get() = calc(species.spd, Stat.SPD)
    val fainted get() = hp <= 0

    fun learn(m: Move): Boolean {
        if (moves.any { it.move.id == m.id }) return false
        if (moves.size >= 4) moves.removeAt(0)
        moves.add(MoveSlot(m, m.pp))
        return true
    }

    fun heal() {
        hp = maxHp
        for (s in allMoves()) s.pp = s.move.pp
    }

    fun xpNeeded() = xpFor(level + 1)

    /** Moves this robot learns on reaching [lv]. */
    fun movesAt(lv: Int) = species.learn.filter { it.first == lv }.map { Moves.get(it.second) }

    fun toJson(): JSONObject = JSONObject().apply {
        put("s", species.id); put("lv", level); put("xp", xp); put("hp", hp); put("nick", nick)
        put("up", JSONArray(upgrades.toList()))
        put("mv", JSONArray(moves.map { JSONObject().put("id", it.move.id).put("pp", it.pp) }))
        put("mark", mark)
        put("gad", JSONArray(gear.map { JSONObject().put("id", it.first.id).put("pp", it.second.pp) }))
    }

    companion object {
        const val MAX_LEVEL = 50
        fun xpFor(lv: Int) = if (lv <= 1) 0 else (lv * lv * lv * 4) / 5

        fun fromJson(o: JSONObject): Robot {
            val r = Robot(Dex.get(o.getInt("s")), o.getInt("lv"))
            r.xp = o.optInt("xp", r.xp)
            r.nick = o.optString("nick", r.species.name)
            val up = o.optJSONArray("up")
            if (up != null) for (i in 0 until min(4, up.length())) r.upgrades[i] = up.getInt(i)
            val mv = o.optJSONArray("mv")
            if (mv != null && mv.length() > 0) {
                r.moves.clear()
                for (i in 0 until mv.length()) {
                    val m = mv.getJSONObject(i)
                    r.moves.add(MoveSlot(Moves.get(m.getString("id")), m.getInt("pp")))
                }
            }
            r.mark = o.optInt("mark", 1).coerceIn(1, 3)
            val gad = o.optJSONArray("gad")
            if (gad != null) for (i in 0 until gad.length()) {
                val j = gad.getJSONObject(i)
                val gd = Gadgets.get(j.getString("id")) ?: continue
                r.gear.add(gd to MoveSlot(gd.move, j.optInt("pp", gd.move.pp)))
            }
            r.hp = o.optInt("hp", r.maxHp).coerceIn(0, r.maxHp)
            return r
        }
    }
}

/** Gadgets fitted at a Workshop. Each adds a move and a stat boost. [tier]: 1 Rivet, 2 Sparkton, 3 Emberton. */
class Gadget(val id: String, val name: String, val price: Int, val tier: Int, val move: Move, val stat: Stat, val bonus: Int,
             val melee: Boolean, val icon: Int, val desc: String) {
    /** Small gadgets are the only ones a LIGHT robot can carry. */
    val small get() = tier == 1
}

object Gadgets {
    val all = listOf(
        Gadget("sword", "ROBO SWORD", 600, 1, Move("g_sword", "SABRE SLASH", PType.IMPACT, 70, 95, 15, desc = "A swish of a foam-edged sword."),
            Stat.SPD, 4, true, 0, "A light sword. Adds SABRE SLASH and +SPEED."),
        Gadget("gloves", "ROCKET GLOVES", 500, 1, Move("g_gloves", "ROCKET PUNCH", PType.IMPACT, 45, 100, 20, MoveKind.QUICK, "A fist on a spring. Goes first."),
            Stat.ATK, 3, true, 1, "Springy fists. Adds ROCKET PUNCH, which always goes first."),
        Gadget("foam", "FOAM BLASTER", 600, 1, Move("g_foam", "FOAM BLAST", PType.SONIC, 65, 95, 15, desc = "A noisy blast of bubbly foam."),
            Stat.ATK, 3, false, 2, "Shoots fizzy foam. Adds FOAM BLAST (SONIC) and +POWER."),
        Gadget("laser", "LASER CANNON", 1500, 2, Move("g_laser", "LASER BEAM", PType.SPARK, 85, 90, 10, desc = "A dazzling beam of light."),
            Stat.ATK, 5, false, 3, "Pew pew! Adds LASER BEAM (SPARK) and +POWER."),
        Gadget("iceaxe", "ICE AXE", 1300, 2, Move("g_iceaxe", "FROST CHOP", PType.FROST, 80, 95, 10, desc = "A frosty chop."),
            Stat.ATK, 4, true, 4, "A chilly axe. Adds FROST CHOP and +POWER."),
        Gadget("goo", "GOO BLASTER", 1300, 2, Move("g_goo", "GOO SPLAT", PType.MAGNET, 70, 95, 15, desc = "Sticky magnetic goo. Yuck!"),
            Stat.DEF, 4, false, 5, "Splats sticky goo. Adds GOO SPLAT (MAGNET) and +ARMOUR."),
        Gadget("shield", "ROBO SHIELD", 1100, 2, Move("g_shield", "SHIELD UP", PType.IMPACT, 0, 100, 10, MoveKind.RAISE_DEF, "Hides behind the shield."),
            Stat.DEF, 8, true, 6, "A big shiny shield. Adds SHIELD UP and lots of ARMOUR."),
        Gadget("flamer", "FLAMETHROWER", 2500, 3, Move("g_flamer", "FLAME SPRAY", PType.HEAT, 90, 85, 10, desc = "Whoosh! A spray of cartoon flames."),
            Stat.ATK, 6, false, 7, "Toasty! Adds FLAME SPRAY (HEAT) and +POWER."),
        Gadget("rockets", "ROCKET LAUNCHER", 2800, 3, Move("g_rockets", "FOAM ROCKETS", PType.IMPACT, 100, 80, 8, desc = "A salvo of squishy foam rockets."),
            Stat.ATK, 6, false, 8, "Fires foam rockets. Adds FOAM ROCKETS, a huge hit."),
        Gadget("hammer", "MEGA HAMMER", 2500, 3, Move("g_hammer", "HAMMER BONK", PType.IMPACT, 95, 85, 8, desc = "BONK!"),
            Stat.HP, 10, true, 9, "A very big hammer. Adds HAMMER BONK and +CORE."),
        Gadget("mace", "MAGNA MACE", 2500, 3, Move("g_mace", "MAGNA MACE", PType.MAGNET, 90, 85, 10, desc = "A spiky magnetic ball on a chain."),
            Stat.ATK, 5, true, 10, "Swings a magnet ball. Adds MAGNA MACE (MAGNET) and +POWER."),
        Gadget("bass", "BASS CANNON", 2500, 3, Move("g_bass", "BASS DROP", PType.SONIC, 90, 85, 10, desc = "The bass drops. So does the foe."),
            Stat.ATK, 5, false, 11, "A huge speaker. Adds BASS DROP (SONIC) and +POWER."),
        Gadget("jets", "JET BOOSTERS", 2000, 3, Move("g_jets", "JET DASH", PType.HEAT, 50, 100, 15, MoveKind.QUICK, "Zooms in first."),
            Stat.SPD, 10, false, 12, "Rocket boots! Adds JET DASH, which goes first, and lots of SPEED.")
    )
    private val byId = all.associateBy { it.id }
    fun get(id: String) = byId[id]
}

enum class Item(val label: String, val price: Int, val desc: String) {
    KIT("REPAIR KIT", 40, "Repairs 30 HP."),
    BIGKIT("BIG REPAIR KIT", 120, "Repairs 100 HP."),
    JUMP("JUMP STARTER", 200, "Wakes up a powered-down robot with half HP."),
    CHIP("LINK CHIP", 80, "Offer it to a tired wild robot to make friends."),
    SUPERCHIP("SUPER CHIP", 200, "A better Link Chip. Makes friends more easily."),
    V2KIT("V2 KIT", 500, "Turns a level 12+ robot into its V2 form at a Workshop."),
    V3KIT("V3 KIT", 1500, "Turns a level 22+ V2 robot into its V3 form at a Workshop.")
}

/** Everything that is saved. */
class Player {
    init { Dex.custom.clear() }
    var name = "SAM"
    var rival = "BIFF"
    /** Robot parts for the Custom Lab: "speciesId:slot" -> how many. */
    val parts = HashMap<String, Int>()
    val customs = ArrayList<CustomSpec>()
    fun addPart(sp: Int, slot: PartSlot) { val k = "$sp:${slot.ordinal}"; parts[k] = (parts[k] ?: 0) + 1 }
    fun partsFor(slot: PartSlot) = parts.filter { it.value > 0 && it.key.endsWith(":${slot.ordinal}") }
        .map { it.key.substringBefore(":").toInt() to it.value }.sortedBy { it.first }
    fun usePart(sp: Int, slot: PartSlot) { val k = "$sp:${slot.ordinal}"; parts[k] = (parts[k] ?: 1) - 1; if (parts[k]!! <= 0) parts.remove(k) }
    fun register(c: CustomSpec) { customs.add(c); Dex.custom[c.id] = c.species() }
    val team = ArrayList<Robot>()
    val dock = ArrayList<Robot>()
    val bag = IntArray(Item.values().size)
    var bolts = 300
    val flags = HashSet<String>()
    val seen = HashSet<Int>()
    val owned = HashSet<Int>()
    var map = "home"
    var x = 4
    var y = 4
    var dir = 0
    var healMap = "rivet"
    var healX = 10
    var healY = 8
    var steps = 0L
    var playFrames = 0L

    fun has(f: String) = f in flags
    fun set(f: String) { flags.add(f) }
    fun count(prefix: String) = flags.count { it.startsWith(prefix) }

    fun add(r: Robot): Boolean {
        owned.add(r.species.id); seen.add(r.species.id)
        return if (team.size < 6) { team.add(r); true } else { dock.add(r); false }
    }

    fun firstAble(): Robot? = team.firstOrNull { !it.fainted }
    fun healAll() = team.forEach { it.heal() }
    /** Trainers you've beaten in the wild want a rematch again (after resting at a Repair Bay). */
    fun refreshRematches() { flags.removeAll { it.startsWith("again_") } }

    fun toJson(): JSONObject = JSONObject().apply {
        put("name", name); put("rival", rival); put("bolts", bolts); put("map", map); put("x", x); put("y", y); put("dir", dir)
        put("healMap", healMap); put("healX", healX); put("healY", healY); put("steps", steps); put("time", playFrames)
        put("team", JSONArray(team.map { it.toJson() }))
        put("dock", JSONArray(dock.map { it.toJson() }))
        put("bag", JSONArray(bag.toList()))
        put("flags", JSONArray(flags.toList()))
        put("seen", JSONArray(seen.toList()))
        put("owned", JSONArray(owned.toList()))
        put("parts", JSONObject(parts as Map<*, *>))
        put("customs", JSONArray(customs.map { it.toJson() }))
    }

    companion object {
        fun fromJson(o: JSONObject): Player {
            val p = Player()
            p.name = o.optString("name", "SAM")
            p.rival = o.optString("rival", "BIFF")
            p.bolts = o.optInt("bolts", 0)
            p.map = o.optString("map", "home"); p.x = o.optInt("x", 4); p.y = o.optInt("y", 4); p.dir = o.optInt("dir", 0)
            p.healMap = o.optString("healMap", "rivet"); p.healX = o.optInt("healX", 10); p.healY = o.optInt("healY", 8)
            p.steps = o.optLong("steps", 0); p.playFrames = o.optLong("time", 0)
            o.optJSONArray("customs")?.let { a -> for (i in 0 until a.length()) p.register(CustomSpec.fromJson(a.getJSONObject(i))) }
            o.optJSONObject("parts")?.let { j -> for (k in j.keys()) p.parts[k] = j.getInt(k) }
            o.optJSONArray("team")?.let { a -> for (i in 0 until a.length()) p.team.add(Robot.fromJson(a.getJSONObject(i))) }
            o.optJSONArray("dock")?.let { a -> for (i in 0 until a.length()) p.dock.add(Robot.fromJson(a.getJSONObject(i))) }
            o.optJSONArray("bag")?.let { a -> for (i in 0 until min(a.length(), p.bag.size)) p.bag[i] = a.getInt(i) }
            o.optJSONArray("flags")?.let { a -> for (i in 0 until a.length()) p.flags.add(a.getString(i)) }
            o.optJSONArray("seen")?.let { a -> for (i in 0 until a.length()) p.seen.add(a.getInt(i)) }
            o.optJSONArray("owned")?.let { a -> for (i in 0 until a.length()) p.owned.add(a.getInt(i)) }
            return p
        }
    }
}

fun chance(p: Float) = Random.nextFloat() < p
fun clampStage(s: Int) = max(-3, min(3, s))
