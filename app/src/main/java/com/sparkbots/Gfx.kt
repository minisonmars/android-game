package com.sparkbots

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect

/** The game's colours: bright, chunky 8-bit style. */
object Pal {
    const val CLEAR = 0x00000000
    const val INK = 0xFF181020.toInt()
    const val WHITE = 0xFFF8F8F0.toInt()
    const val CREAM = 0xFFF8F0D0.toInt()
    const val GREY = 0xFF9898A8.toInt()
    const val DARKGREY = 0xFF585868.toInt()
    const val LIGHTGREY = 0xFFC8C8D8.toInt()
    const val RED = 0xFFE83838.toInt()
    const val DARKRED = 0xFF982020.toInt()
    const val ORANGE = 0xFFF88820.toInt()
    const val YELLOW = 0xFFF8D830.toInt()
    const val GOLD = 0xFFD8A020.toInt()
    const val GREEN = 0xFF48C040.toInt()
    const val DARKGREEN = 0xFF287828.toInt()
    const val LIME = 0xFF98E048.toInt()
    const val TEAL = 0xFF20B0A0.toInt()
    const val SKY = 0xFF68C8F8.toInt()
    const val BLUE = 0xFF3868E8.toInt()
    const val NAVY = 0xFF202868.toInt()
    const val PURPLE = 0xFF9848D8.toInt()
    const val PINK = 0xFFF878B8.toInt()
    const val BROWN = 0xFF905828.toInt()
    const val TAN = 0xFFE0B878.toInt()
    const val SKIN = 0xFFF8C898.toInt()
    const val HPGREEN = 0xFF30D058.toInt()
    const val HPYELLOW = 0xFFF8C020.toInt()
    const val HPRED = 0xFFF03030.toInt()

    fun shade(c: Int, f: Float): Int {
        val a = c ushr 24
        val r = (((c shr 16) and 255) * f).toInt().coerceIn(0, 255)
        val g = (((c shr 8) and 255) * f).toInt().coerceIn(0, 255)
        val b = ((c and 255) * f).toInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun mix(c: Int, d: Int, t: Float): Int {
        fun ch(s: Int) = (((c shr s) and 255) * (1 - t) + ((d shr s) and 255) * t).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
}

/** A 5x7 pixel font, upper case (lower case letters are shown as capitals). */
object Font {
    const val W = 6   // glyph width including spacing
    const val H = 7

    private const val DATA = """
A
.###.
#...#
#...#
#####
#...#
#...#
#...#
B
####.
#...#
#...#
####.
#...#
#...#
####.
C
.###.
#...#
#....
#....
#....
#...#
.###.
D
###..
#..#.
#...#
#...#
#...#
#..#.
###..
E
#####
#....
#....
####.
#....
#....
#####
F
#####
#....
#....
####.
#....
#....
#....
G
.###.
#...#
#....
#.###
#...#
#...#
.####
H
#...#
#...#
#...#
#####
#...#
#...#
#...#
I
.###.
..#..
..#..
..#..
..#..
..#..
.###.
J
..###
...#.
...#.
...#.
...#.
#..#.
.##..
K
#...#
#..#.
#.#..
##...
#.#..
#..#.
#...#
L
#....
#....
#....
#....
#....
#....
#####
M
#...#
##.##
#.#.#
#.#.#
#...#
#...#
#...#
N
#...#
#...#
##..#
#.#.#
#..##
#...#
#...#
O
.###.
#...#
#...#
#...#
#...#
#...#
.###.
P
####.
#...#
#...#
####.
#....
#....
#....
Q
.###.
#...#
#...#
#...#
#.#.#
#..#.
.##.#
R
####.
#...#
#...#
####.
#.#..
#..#.
#...#
S
.####
#....
#....
.###.
....#
....#
####.
T
#####
..#..
..#..
..#..
..#..
..#..
..#..
U
#...#
#...#
#...#
#...#
#...#
#...#
.###.
V
#...#
#...#
#...#
#...#
#...#
.#.#.
..#..
W
#...#
#...#
#...#
#.#.#
#.#.#
#.#.#
.#.#.
X
#...#
#...#
.#.#.
..#..
.#.#.
#...#
#...#
Y
#...#
#...#
.#.#.
..#..
..#..
..#..
..#..
Z
#####
....#
...#.
..#..
.#...
#....
#####
0
.###.
#...#
#..##
#.#.#
##..#
#...#
.###.
1
..#..
.##..
..#..
..#..
..#..
..#..
.###.
2
.###.
#...#
....#
...#.
..#..
.#...
#####
3
####.
....#
....#
.###.
....#
....#
####.
4
...#.
..##.
.#.#.
#..#.
#####
...#.
...#.
5
#####
#....
####.
....#
....#
#...#
.###.
6
.###.
#....
#....
####.
#...#
#...#
.###.
7
#####
....#
...#.
..#..
.#...
.#...
.#...
8
.###.
#...#
#...#
.###.
#...#
#...#
.###.
9
.###.
#...#
#...#
.####
....#
....#
.###.
.
.....
.....
.....
.....
.....
.##..
.##..
,
.....
.....
.....
.....
.##..
..#..
.#...
!
..#..
..#..
..#..
..#..
..#..
.....
..#..
?
.###.
#...#
....#
...#.
..#..
.....
..#..
'
..#..
..#..
.#...
.....
.....
.....
.....
"
.#.#.
.#.#.
.....
.....
.....
.....
.....
-
.....
.....
.....
.###.
.....
.....
.....
+
.....
..#..
..#..
#####
..#..
..#..
.....
:
.....
.##..
.##..
.....
.##..
.##..
.....
/
....#
....#
...#.
..#..
.#...
#....
#....
(
...#.
..#..
.#...
.#...
.#...
..#..
...#.
)
.#...
..#..
...#.
...#.
...#.
..#..
.#...
%
##..#
##..#
...#.
..#..
.#...
#..##
#..##
&
.##..
#..#.
#.#..
.#...
#.#.#
#..#.
.##.#
>
.#...
..#..
...#.
....#
...#.
..#..
.#...
<
...#.
..#..
.#...
#....
.#...
..#..
...#.
=
.....
.....
#####
.....
#####
.....
.....
*
.....
#.#.#
.###.
#####
.###.
#.#.#
.....
"""

    private val glyphs = HashMap<Char, Bitmap>()
    private val paints = HashMap<Int, Paint>()

    init {
        val lines = DATA.lines().filter { it.isNotEmpty() }
        var i = 0
        while (i + 7 < lines.size) {
            val ch = lines[i][0]
            val b = Bitmap.createBitmap(5, 7, Bitmap.Config.ARGB_8888)
            for (y in 0 until 7) {
                val row = lines[i + 1 + y]
                for (x in 0 until 5) if (x < row.length && row[x] == '#') b.setPixel(x, y, Pal.WHITE)
            }
            glyphs[ch] = b
            i += 8
        }
    }

    fun paint(colour: Int): Paint = paints.getOrPut(colour) {
        Paint().apply { colorFilter = PorterDuffColorFilter(colour, PorterDuff.Mode.SRC_IN); isFilterBitmap = false }
    }

    fun glyph(c: Char): Bitmap? = glyphs[c.uppercaseChar()]

    /** Splits text into lines of at most [max] characters, breaking at spaces. "\n" forces a new line. */
    fun wrap(text: String, max: Int): List<String> {
        val out = ArrayList<String>()
        for (para in text.split('\n')) {
            var line = StringBuilder()
            for (word in para.split(' ')) {
                if (line.isEmpty()) line.append(word)
                else if (line.length + 1 + word.length <= max) line.append(' ').append(word)
                else { out.add(line.toString()); line = StringBuilder(word) }
                while (line.length > max) { out.add(line.substring(0, max)); line = StringBuilder(line.substring(max)) }
            }
            out.add(line.toString())
        }
        return out
    }
}

/** Drawing on the low-resolution game screen (160 x 144 pixels). */
class Gfx {
    companion object {
        const val W = 160
        const val H = 144
    }

    val bitmap: Bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    private val fill = Paint().apply { isAntiAlias = false }
    private val bmpPaint = Paint().apply { isFilterBitmap = false }
    private val src = Rect()
    private val dst = Rect()

    fun clear(c: Int) = canvas.drawColor(c)

    fun rect(x: Int, y: Int, w: Int, h: Int, c: Int) {
        fill.color = c
        canvas.drawRect(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat(), fill)
    }

    fun outline(x: Int, y: Int, w: Int, h: Int, c: Int) {
        rect(x, y, w, 1, c); rect(x, y + h - 1, w, 1, c); rect(x, y, 1, h, c); rect(x + w - 1, y, 1, h, c)
    }

    fun pixel(x: Int, y: Int, c: Int) = rect(x, y, 1, 1, c)

    fun image(b: Bitmap, x: Int, y: Int, flip: Boolean = false) {
        if (!flip) {
            canvas.drawBitmap(b, x.toFloat(), y.toFloat(), bmpPaint)
        } else {
            canvas.save()
            canvas.scale(-1f, 1f, x + b.width / 2f, 0f)
            canvas.drawBitmap(b, x.toFloat(), y.toFloat(), bmpPaint)
            canvas.restore()
        }
    }

    /** Draws an image scaled by a whole number (or with flipping), keeping pixels sharp. */
    fun imageScaled(b: Bitmap, x: Int, y: Int, w: Int, h: Int, flip: Boolean = false, alpha: Int = 255) {
        src.set(0, 0, b.width, b.height)
        dst.set(x, y, x + w, y + h)
        bmpPaint.alpha = alpha
        if (flip) {
            canvas.save()
            canvas.scale(-1f, 1f, x + w / 2f, 0f)
            canvas.drawBitmap(b, src, dst, bmpPaint)
            canvas.restore()
        } else canvas.drawBitmap(b, src, dst, bmpPaint)
        bmpPaint.alpha = 255
    }

    /** Draws a white-on-clear image (like a font glyph) scaled and coloured in. */
    fun imageScaledTinted(b: Bitmap, x: Int, y: Int, w: Int, h: Int, colour: Int) {
        src.set(0, 0, b.width, b.height)
        dst.set(x, y, x + w, y + h)
        canvas.drawBitmap(b, src, dst, Font.paint(colour))
    }

    fun text(s: String, x: Int, y: Int, c: Int = Pal.INK) {
        val p = Font.paint(c)
        var cx = x
        for (ch in s) {
            val g = Font.glyph(ch)
            if (g != null) canvas.drawBitmap(g, cx.toFloat(), y.toFloat(), p)
            cx += Font.W
        }
    }

    fun textShadow(s: String, x: Int, y: Int, c: Int, shadow: Int = Pal.INK) {
        text(s, x + 1, y + 1, shadow)
        text(s, x, y, c)
    }

    fun textCentre(s: String, cx: Int, y: Int, c: Int = Pal.INK) = text(s, cx - (s.length * Font.W - 1) / 2, y, c)

    fun textRight(s: String, rx: Int, y: Int, c: Int = Pal.INK) = text(s, rx - (s.length * Font.W - 1), y, c)

    /** A window with a chunky double border, like old handheld games. */
    fun box(x: Int, y: Int, w: Int, h: Int, bg: Int = Pal.WHITE, frame: Int = Pal.NAVY) {
        rect(x, y, w, h, frame)
        rect(x + 1, y + 1, w - 2, h - 2, Pal.SKY)
        rect(x + 2, y + 2, w - 4, h - 4, frame)
        rect(x + 3, y + 3, w - 6, h - 6, bg)
    }

    /** The little pointing arrow used in menus. */
    fun cursor(x: Int, y: Int, c: Int = Pal.INK) {
        for (i in 0 until 4) rect(x + i, y + i, 1, 7 - 2 * i, c)
    }

    /** A small down arrow that says "press A for more". */
    fun moreArrow(x: Int, y: Int, c: Int = Pal.RED) {
        rect(x, y, 5, 1, c); rect(x + 1, y + 1, 3, 1, c); rect(x + 2, y + 2, 1, 1, c)
    }

    fun bar(x: Int, y: Int, w: Int, frac: Float, colour: Int, h: Int = 3) {
        rect(x - 1, y - 1, w + 2, h + 2, Pal.INK)
        rect(x, y, w, h, Pal.DARKGREY)
        val f = (w * frac.coerceIn(0f, 1f)).toInt()
        if (f > 0) rect(x, y, f, h, colour)
    }

    fun hpColour(frac: Float) = when {
        frac > 0.5f -> Pal.HPGREEN
        frac > 0.2f -> Pal.HPYELLOW
        else -> Pal.HPRED
    }
}
