package com.sparkbots

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

/** A small pixel canvas used to build sprites and tiles. */
class Pix(val w: Int, val h: Int) {
    val px = IntArray(w * h)

    fun set(x: Int, y: Int, c: Int) { if (x in 0 until w && y in 0 until h) px[y * w + x] = c }
    fun get(x: Int, y: Int) = if (x in 0 until w && y in 0 until h) px[y * w + x] else 0
    fun rect(x: Int, y: Int, rw: Int, rh: Int, c: Int) { for (j in y until y + rh) for (i in x until x + rw) set(i, j, c) }
    fun fill(c: Int) = px.fill(c)

    fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float, c: Int) {
        for (j in 0 until h) for (i in 0 until w) {
            val dx = (i + 0.5f - cx) / rx
            val dy = (j + 0.5f - cy) / ry
            if (dx * dx + dy * dy <= 1f) set(i, j, c)
        }
    }

    /** Draws rows of characters, each looked up in [colours]. '.' is left alone. */
    fun art(x: Int, y: Int, rows: List<String>, colours: Map<Char, Int>, flip: Boolean = false) {
        for ((j, row) in rows.withIndex()) for ((i, ch) in row.withIndex()) {
            val c = colours[ch] ?: continue
            set(if (flip) x + row.length - 1 - i else x + i, y + j, c)
        }
    }

    /** Puts a dark outline around everything drawn so far. */
    fun outline(c: Int = Pal.INK) {
        val copy = px.copyOf()
        for (j in 0 until h) for (i in 0 until w) {
            if (copy[j * w + i] != 0) continue
            var n = false
            for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
                val x = i + dx; val y = j + dy
                if (x in 0 until w && y in 0 until h && copy[y * w + x] != 0 && copy[y * w + x] != c) n = true
            }
            if (n) px[j * w + i] = c
        }
    }

    fun bitmap(): Bitmap = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
}

object Art {
    const val T = 16

    // ---------- Map tiles ----------

    private val cache = HashMap<String, Bitmap>()

    /** Tile picture for a map character. [frame] animates water and lava. */
    fun tile(ch: Char, frame: Int, x: Int, y: Int): Bitmap {
        val variant = ((x * 7 + y * 13) and 3)
        val anim = if (ch == '~' || ch == 'L' || ch == 'K') frame % 2 else 0
        val key = "$ch$variant$anim"
        return cache.getOrPut(key) { makeTile(ch, variant, anim).bitmap() }
    }

    private fun speckle(p: Pix, base: Int, a: Int, b: Int, seed: Int, n: Int = 10) {
        p.fill(base)
        val r = Random(seed)
        repeat(n) { p.set(r.nextInt(16), r.nextInt(16), if (r.nextBoolean()) a else b) }
    }

    private fun grass(p: Pix, v: Int) {
        speckle(p, Pal.GREEN, Pal.LIME, Pal.DARKGREEN, 100 + v, 8)
        val r = Random(200 + v)
        repeat(2) {
            val x = r.nextInt(14); val y = r.nextInt(13) + 2
            p.set(x, y, Pal.DARKGREEN); p.set(x + 1, y - 1, Pal.DARKGREEN); p.set(x + 2, y, Pal.DARKGREEN)
        }
    }

    private fun makeTile(ch: Char, v: Int, anim: Int): Pix {
        val p = Pix(16, 16)
        when (ch) {
            '.' -> grass(p, v)
            ',', ';' -> {
                val base = if (ch == ',') Pal.DARKGREEN else 0xFF6A4A3A.toInt()
                val tip = if (ch == ',') Pal.LIME else Pal.ORANGE
                val mid = if (ch == ',') Pal.GREEN else 0xFF9A5A3A.toInt()
                p.fill(base)
                for (row in 0 until 2) for (col in 0 until 4) {
                    val bx = col * 4 + (row % 2) * 2; val by = row * 8 + 7
                    p.set(bx, by - 4, tip); p.set(bx + 2, by - 4, tip)
                    p.rect(bx, by - 3, 1, 4, mid); p.rect(bx + 2, by - 3, 1, 4, mid)
                    p.rect(bx + 1, by - 2, 1, 3, tip)
                }
            }
            '=' -> {
                speckle(p, Pal.TAN, 0xFFC89858.toInt(), Pal.CREAM, 300 + v, 9)
            }
            's' -> speckle(p, 0xFFF0D890.toInt(), Pal.CREAM, Pal.TAN, 400 + v, 8)
            'a' -> speckle(p, 0xFF8A6A5A.toInt(), 0xFF6A4A3A.toInt(), 0xFFAA8A6A.toInt(), 500 + v, 12)
            '~' -> {
                p.fill(Pal.BLUE)
                for (k in 0 until 3) {
                    val y = 3 + k * 5
                    val off = (k * 5 + anim * 3) % 16
                    for (i in 0 until 4) p.set((off + i) % 16, y, Pal.SKY)
                    p.set((off + 8) % 16, y + 2, Pal.SKY); p.set((off + 9) % 16, y + 2, Pal.SKY)
                }
            }
            'L' -> {
                p.fill(Pal.RED)
                val r = Random(600 + anim)
                repeat(14) { p.rect(r.nextInt(15), r.nextInt(15), 2, 1, if (r.nextBoolean()) Pal.ORANGE else Pal.YELLOW) }
            }
            'T', 'Y' -> {
                if (ch == 'T') grass(p, v) else speckle(p, Pal.WHITE, Pal.LIGHTGREY, Pal.CREAM, 700 + v, 10)
                val leaf = if (ch == 'T') Pal.DARKGREEN else 0xFF1E5A46.toInt()
                p.ellipse(8f, 7f, 7.5f, 6.8f, Pal.INK)
                p.ellipse(8f, 7f, 6.5f, 5.8f, leaf)
                p.ellipse(6f, 5f, 3.5f, 2.8f, if (ch == 'T') Pal.GREEN else 0xFF3E8A6A.toInt())
                p.set(5, 4, Pal.LIME); p.set(6, 4, Pal.LIME)
                if (ch == 'Y') { p.set(10, 3, Pal.WHITE); p.set(4, 9, Pal.WHITE); p.set(11, 8, Pal.WHITE) }
                p.rect(6, 12, 4, 4, Pal.INK); p.rect(7, 12, 2, 4, Pal.BROWN)
            }
            '*' -> {
                grass(p, v)
                val cols = listOf(Pal.RED, Pal.YELLOW, Pal.PINK, Pal.WHITE)
                for ((i, pos) in listOf(3 to 4, 11 to 3, 6 to 11, 12 to 12).withIndex()) {
                    val c = cols[(i + v) % 4]
                    p.set(pos.first, pos.second - 1, c); p.set(pos.first - 1, pos.second, c)
                    p.set(pos.first + 1, pos.second, c); p.set(pos.first, pos.second + 1, c)
                    p.set(pos.first, pos.second, Pal.YELLOW)
                }
            }
            'o' -> {
                grass(p, v)
                p.ellipse(8f, 9f, 7f, 6f, Pal.INK)
                p.ellipse(8f, 9f, 6f, 5f, Pal.GREY)
                p.ellipse(6f, 7f, 3f, 2f, Pal.LIGHTGREY)
            }
            'f' -> {
                grass(p, v)
                p.rect(0, 5, 16, 2, Pal.INK); p.rect(0, 10, 16, 2, Pal.INK)
                p.rect(0, 6, 16, 1, Pal.CREAM); p.rect(0, 11, 16, 1, Pal.CREAM)
                for (x in listOf(2, 12)) { p.rect(x - 1, 2, 4, 13, Pal.INK); p.rect(x, 3, 2, 11, Pal.WHITE) }
            }
            'G' -> {
                p.fill(Pal.TAN)
                p.rect(0, 2, 16, 13, Pal.INK)
                for (x in 1 until 16 step 3) p.rect(x, 3, 2, 11, Pal.GREY)
                p.rect(0, 4, 16, 2, Pal.DARKGREY); p.rect(0, 11, 16, 2, Pal.DARKGREY)
                p.rect(6, 6, 4, 4, Pal.YELLOW); p.rect(7, 7, 2, 2, Pal.INK)
            }
            '#', 'w', 'D', 'd' -> {
                p.fill(Pal.CREAM)
                for (y in listOf(4, 9, 14)) p.rect(0, y, 16, 1, Pal.TAN)
                p.rect(0, 15, 16, 1, Pal.BROWN)
                if (ch == 'w') {
                    p.rect(3, 3, 10, 9, Pal.INK); p.rect(4, 4, 8, 7, Pal.SKY)
                    p.rect(4, 4, 3, 2, Pal.WHITE); p.rect(7, 4, 1, 7, Pal.INK); p.rect(4, 7, 8, 1, Pal.INK)
                }
                if (ch == 'D' || ch == 'd') {
                    p.rect(3, 2, 10, 14, Pal.INK); p.rect(4, 3, 8, 13, Pal.BROWN)
                    p.rect(5, 4, 6, 5, 0xFFB07038.toInt()); p.set(10, 10, Pal.YELLOW)
                }
            }
            'A' -> { // arena: a stripy tent roof
                p.fill(Pal.RED)
                for (x in 0 until 16 step 8) p.rect(x, 0, 4, 16, Pal.YELLOW)
                p.rect(0, 15, 16, 1, Pal.DARKRED)
                p.set(3, 1, Pal.WHITE); p.set(11, 9, Pal.WHITE)
            }
            'R', 'U', 'Q', 'V' -> {
                val c = when (ch) { 'R' -> Pal.RED; 'U' -> Pal.BLUE; 'Q' -> Pal.DARKGREEN; else -> Pal.PURPLE }
                p.fill(c)
                for (y in 0 until 16 step 4) {
                    p.rect(0, y + 3, 16, 1, Pal.shade(c, 0.6f))
                    for (x in 0 until 16 step 6) p.set((x + y) % 16, y + 1, Pal.shade(c, 1.3f))
                }
            }
            'b' -> {
                p.fill(Pal.BLUE)
                p.rect(0, 0, 16, 16, 0xFFB07038.toInt())
                for (y in 0 until 16 step 4) p.rect(0, y, 16, 1, Pal.BROWN)
                p.rect(0, 0, 1, 16, Pal.INK); p.rect(15, 0, 1, 16, Pal.INK)
            }
            'S' -> {
                grass(p, v)
                p.rect(2, 2, 12, 9, Pal.INK); p.rect(3, 3, 10, 7, 0xFFB07038.toInt())
                p.rect(4, 5, 8, 1, Pal.BROWN); p.rect(4, 7, 6, 1, Pal.BROWN)
                p.rect(7, 11, 2, 5, Pal.INK)
            }
            'c' -> speckle(p, 0xFF5A5070.toInt(), 0xFF6A6090.toInt(), 0xFF443C58.toInt(), 800 + v, 12)
            'C' -> {
                p.fill(0xFF2C2440.toInt())
                val r = Random(900 + v)
                repeat(5) { p.rect(r.nextInt(13), r.nextInt(13), 3, 2, 0xFF483C68.toInt()) }
                p.rect(0, 15, 16, 1, Pal.INK)
            }
            'K' -> {
                speckle(p, 0xFF5A5070.toInt(), 0xFF6A6090.toInt(), 0xFF443C58.toInt(), 800 + v, 12)
                val c = if (anim == 0) Pal.SKY else Pal.PINK
                for ((x, h) in listOf(4 to 10, 8 to 13, 12 to 8)) {
                    p.rect(x - 2, 15 - h, 4, h, Pal.INK)
                    p.rect(x - 1, 16 - h, 2, h - 1, c)
                    p.set(x - 1, 16 - h, Pal.WHITE)
                }
            }
            '_' -> {
                p.fill(0xFFD8A060.toInt())
                for (y in 0 until 16 step 4) p.rect(0, y + 3, 16, 1, 0xFFB07840.toInt())
                p.set((v * 5) % 16, 1, 0xFFB07840.toInt())
            }
            'q' -> {
                p.fill(Pal.GREY)
                p.rect(0, 0, 16, 1, Pal.LIGHTGREY); p.rect(0, 0, 1, 16, Pal.LIGHTGREY)
                p.rect(0, 15, 16, 1, Pal.DARKGREY); p.rect(15, 0, 1, 16, Pal.DARKGREY)
                p.set(3, 3, Pal.DARKGREY); p.set(12, 3, Pal.DARKGREY); p.set(3, 12, Pal.DARKGREY); p.set(12, 12, Pal.DARKGREY)
            }
            'Z' -> {
                p.fill(Pal.NAVY)
                p.rect(0, 12, 16, 4, Pal.DARKGREY); p.rect(0, 12, 16, 1, Pal.LIGHTGREY)
                p.rect(3, 3, 10, 6, Pal.INK); p.rect(4, 4, 8, 4, if (v % 2 == 0) Pal.TEAL else Pal.PURPLE)
            }
            'I' -> { // indoor wall
                p.fill(0xFF88B8D8.toInt())
                for (x in 0 until 16 step 4) p.rect(x, 0, 1, 12, 0xFF6898B8.toInt())
                p.rect(0, 12, 16, 4, 0xFF805838.toInt()); p.rect(0, 12, 16, 1, Pal.INK)
            }
            'X' -> {
                p.fill(0xFFD8A060.toInt())
                p.rect(0, 2, 16, 12, Pal.INK); p.rect(0, 3, 16, 10, 0xFFE87848.toInt())
                p.rect(0, 3, 16, 2, Pal.CREAM)
            }
            'H' -> {
                p.fill(0xFFD8A060.toInt())
                p.rect(1, 1, 14, 14, Pal.INK); p.rect(2, 2, 12, 12, Pal.WHITE)
                p.rect(4, 4, 8, 6, Pal.TEAL); p.rect(7, 5, 2, 4, Pal.WHITE); p.rect(6, 6, 4, 2, Pal.WHITE)
                p.rect(4, 11, 3, 2, Pal.RED); p.rect(9, 11, 3, 2, Pal.HPGREEN)
            }
            'W' -> {
                p.fill(0xFFD8A060.toInt())
                p.rect(0, 4, 16, 9, Pal.INK); p.rect(1, 5, 14, 7, Pal.BROWN); p.rect(1, 5, 14, 2, 0xFFB07038.toInt())
                p.rect(3, 2, 2, 4, Pal.GREY); p.rect(2, 1, 4, 2, Pal.DARKGREY)
                p.rect(10, 1, 4, 4, Pal.INK); p.rect(11, 2, 2, 2, Pal.YELLOW)
            }
            'k' -> {
                p.fill(0xFF805838.toInt())
                p.rect(0, 0, 16, 16, Pal.INK); p.rect(1, 1, 14, 14, 0xFF805838.toInt())
                val cols = listOf(Pal.RED, Pal.BLUE, Pal.GREEN, Pal.YELLOW, Pal.PURPLE)
                for (row in 0 until 2) for (i in 0 until 6) p.rect(2 + i * 2, 2 + row * 7, 1, 5, cols[(i + row + v) % 5])
                p.rect(1, 7, 14, 1, Pal.INK)
            }
            'm' -> {
                p.fill(0xFFD8A060.toInt())
                p.rect(1, 3, 14, 10, Pal.INK); p.rect(2, 4, 12, 7, 0xFFB07038.toInt())
                p.rect(2, 11, 2, 3, Pal.INK); p.rect(12, 11, 2, 3, Pal.INK)
            }
            'z' -> {
                p.fill(0xFFD8A060.toInt())
                p.rect(1, 0, 14, 16, Pal.INK); p.rect(2, 1, 12, 14, Pal.WHITE)
                p.rect(3, 2, 10, 3, Pal.SKY); p.rect(2, 7, 12, 8, Pal.RED); p.rect(2, 7, 12, 1, Pal.PINK)
            }
            'r' -> {
                p.fill(0xFFD8A060.toInt())
                p.rect(1, 3, 14, 10, Pal.RED); p.rect(2, 4, 12, 8, Pal.ORANGE)
                for (x in 3 until 13 step 3) p.rect(x, 6, 1, 4, Pal.YELLOW)
            }
            'p' -> {
                p.fill(0xFFD8A060.toInt())
                p.ellipse(8f, 6f, 6f, 5f, Pal.INK); p.ellipse(8f, 6f, 5f, 4f, Pal.GREEN)
                p.rect(5, 10, 6, 5, Pal.INK); p.rect(6, 10, 4, 4, Pal.ORANGE)
            }
            'M' -> { // capsule pedestal in the lab
                p.fill(0xFFD8A060.toInt())
                p.rect(2, 6, 12, 9, Pal.INK); p.rect(3, 7, 10, 7, Pal.GREY)
                p.ellipse(8f, 6f, 5f, 5f, Pal.INK); p.ellipse(8f, 6f, 4f, 4f, Pal.RED); p.rect(4, 6, 8, 4, Pal.WHITE)
                p.rect(3, 6, 10, 1, Pal.INK)
            }
            'e' -> { // exit mat
                p.fill(0xFFD8A060.toInt())
                p.rect(2, 8, 12, 8, Pal.DARKGREEN); p.rect(3, 9, 10, 6, Pal.GREEN)
            }
            'h' -> { // cave hole / ladder down
                speckle(p, 0xFF5A5070.toInt(), 0xFF6A6090.toInt(), 0xFF443C58.toInt(), 800 + v, 12)
                p.ellipse(8f, 9f, 7f, 5f, Pal.INK)
            }
            'E' -> { // cave entrance in a rock face
                p.fill(Pal.DARKGREY)
                p.rect(0, 0, 16, 3, Pal.GREY)
                p.ellipse(8f, 12f, 6f, 9f, Pal.INK)
            }
            'j' -> { // wooden jetty
                p.fill(0xFFC08850.toInt())
                for (y in 0 until 16 step 4) { p.rect(0, y + 3, 16, 1, Pal.BROWN); p.set((y * 3 + v * 5) % 14 + 1, y + 1, 0xFFD8A060.toInt()) }
                p.set(2, 1, Pal.DARKGREY); p.set(13, 1, Pal.DARKGREY); p.set(2, 9, Pal.DARKGREY); p.set(13, 9, Pal.DARKGREY)
            }
            'u' -> { // dune grass on sand
                speckle(p, 0xFFF0D890.toInt(), Pal.CREAM, Pal.TAN, 400 + v, 6)
                for (row in 0 until 2) for (col in 0 until 4) {
                    val bx = col * 4 + (row % 2) * 2; val by = row * 8 + 7
                    p.rect(bx, by - 3, 1, 4, Pal.GREEN); p.rect(bx + 2, by - 4, 1, 5, Pal.DARKGREEN)
                    p.set(bx + 1, by - 2, Pal.LIME); p.set(bx + 1, by - 1, Pal.GREEN)
                }
            }
            'F' -> { // palm tree on sand
                speckle(p, 0xFFF0D890.toInt(), Pal.CREAM, Pal.TAN, 400 + v, 6)
                for (k in 0 until 9) p.rect(7 + (if (k < 4) 1 else 0), 6 + k, 3, 1, if (k % 2 == 0) Pal.BROWN else 0xFFB07038.toInt())
                p.rect(1, 3, 14, 3, Pal.INK); p.rect(2, 4, 12, 1, Pal.GREEN)
                p.rect(3, 1, 3, 7, Pal.INK); p.rect(4, 2, 1, 5, Pal.DARKGREEN)
                p.rect(10, 1, 3, 7, Pal.INK); p.rect(11, 2, 1, 5, Pal.DARKGREEN)
                p.rect(6, 0, 4, 3, Pal.INK); p.rect(7, 1, 2, 1, Pal.LIME)
                p.set(7, 6, Pal.BROWN); p.set(9, 6, Pal.BROWN)
            }
            'O' -> { // a boat in the water
                p.fill(Pal.BLUE)
                p.rect(0, 3, 16, 1, Pal.SKY)
                p.rect(0, 5, 16, 10, Pal.INK); p.rect(0, 6, 16, 8, 0xFFB07038.toInt())
                p.rect(0, 6, 16, 2, Pal.WHITE); p.rect(0, 11, 16, 1, Pal.BROWN)
                p.set(4 + v * 2, 9, Pal.INK); p.set(5 + v * 2, 9, Pal.SKY)
            }
            'i' -> { // wooden crate
                p.fill(if (v % 2 == 0) 0xFFC08850.toInt() else 0xFF8A6A5A.toInt())
                p.rect(1, 1, 14, 14, Pal.INK); p.rect(2, 2, 12, 12, 0xFFB07038.toInt())
                p.rect(2, 2, 12, 2, 0xFFD8A060.toInt()); p.rect(2, 12, 12, 2, Pal.BROWN)
                for (k in 0 until 10) { p.set(3 + k, 3 + k, Pal.BROWN); p.set(12 - k, 3 + k, Pal.BROWN) }
            }
            'J' -> { // jungle tree
                p.fill(0xFF3A7A30.toInt())
                p.ellipse(8f, 7f, 8f, 7.5f, Pal.INK)
                p.ellipse(8f, 7f, 7f, 6.5f, 0xFF1E5A2A.toInt())
                p.ellipse(5f, 5f, 3.5f, 3f, Pal.DARKGREEN); p.ellipse(11f, 6f, 3f, 2.5f, Pal.GREEN)
                p.set(4, 4, Pal.LIME); p.set(11, 5, Pal.LIME)
                p.rect(3, 9, 1, 6, Pal.GREEN); p.rect(12, 8, 1, 5, Pal.GREEN)
                p.rect(6, 13, 4, 3, Pal.INK); p.rect(7, 13, 2, 3, Pal.BROWN)
            }
            'g' -> { // tall jungle grass
                p.fill(0xFF2E6A2A.toInt())
                for (row in 0 until 2) for (col in 0 until 4) {
                    val bx = col * 4 + (row % 2) * 2; val by = row * 8 + 7
                    p.set(bx, by - 5, Pal.LIME); p.set(bx + 2, by - 4, Pal.TEAL)
                    p.rect(bx, by - 4, 1, 5, Pal.GREEN); p.rect(bx + 2, by - 3, 1, 4, Pal.TEAL)
                    p.rect(bx + 1, by - 2, 1, 3, Pal.LIME)
                }
            }
            't' -> { // old stone floor
                p.fill(0xFFC8B890.toInt())
                p.rect(0, 7, 16, 1, 0xFF9A8A68.toInt()); p.rect(7, 0, 1, 7, 0xFF9A8A68.toInt()); p.rect(12 - v, 8, 1, 8, 0xFF9A8A68.toInt())
                p.set(3, 3, 0xFFA89870.toInt()); p.set(10, 12, 0xFFA89870.toInt())
                if (v == 2) { p.set(2, 11, Pal.GREEN); p.set(3, 10, Pal.GREEN) }
            }
            'x' -> { // old stone wall with moss
                p.fill(0xFF8A7A60.toInt())
                for (y in 0 until 16 step 5) {
                    p.rect(0, y + 4, 16, 1, 0xFF5A4A38.toInt())
                    p.rect(((y / 5) % 2) * 6 + 3, y, 1, 4, 0xFF5A4A38.toInt()); p.rect(((y / 5) % 2) * 6 + 10, y, 1, 4, 0xFF5A4A38.toInt())
                }
                p.rect(0, 0, 16, 1, 0xFFA89870.toInt())
                if (v % 2 == 0) { p.rect(2, 0, 4, 2, Pal.GREEN); p.set(3, 2, Pal.DARKGREEN) }
            }
            'y' -> { // a stone lever
                p.fill(0xFFC8B890.toInt())
                p.rect(4, 8, 8, 7, Pal.INK); p.rect(5, 9, 6, 5, 0xFF8A7A60.toInt())
                p.rect(7, 1, 2, 8, Pal.INK); p.ellipse(8f, 2f, 2.5f, 2.5f, Pal.INK); p.ellipse(8f, 2f, 1.5f, 1.5f, Pal.GOLD)
                p.rect(6, 10, 4, 2, Pal.TEAL)
            }
            'N' -> { // rusty metal wall
                p.fill(0xFF7A4A30.toInt())
                p.rect(0, 0, 16, 1, 0xFFA86A40.toInt()); p.rect(0, 8, 16, 1, 0xFF4A2A1A.toInt()); p.rect(7, 0, 1, 16, 0xFF4A2A1A.toInt())
                for ((x, y) in listOf(2 to 3, 12 to 3, 2 to 12, 12 to 12)) p.set(x, y, 0xFFC88A50.toInt())
                val r = Random(1200 + v)
                repeat(4) { p.rect(r.nextInt(14), r.nextInt(14), 2, 2, Pal.ORANGE) }
            }
            'l' -> { // rusty metal floor
                p.fill(0xFF5A5058.toInt())
                for (k in 0 until 16 step 4) { p.rect(k, 0, 1, 16, 0xFF4A4048.toInt()); p.rect(0, k, 16, 1, 0xFF4A4048.toInt()) }
                val r = Random(1300 + v)
                repeat(3) { p.set(r.nextInt(16), r.nextInt(16), 0xFFA86A40.toInt()) }
            }
            'B' -> { // rock face / cliff
                p.fill(Pal.BROWN)
                val r = Random(1000 + v)
                repeat(6) { p.rect(r.nextInt(13), r.nextInt(14), 4, 1, 0xFF6A3A18.toInt()) }
                p.rect(0, 0, 16, 2, 0xFFB07038.toInt())
            }
            'n' -> speckle(p, 0xFFF0F8FF.toInt(), 0xFFD0E4F4.toInt(), Pal.WHITE, 1100 + v, 10)
            'v' -> {
                p.fill(0xFFD0E4F4.toInt())
                for (row in 0 until 2) for (col in 0 until 4) {
                    val bx = col * 4 + (row % 2) * 2; val by = row * 8 + 7
                    p.set(bx, by - 4, Pal.WHITE); p.set(bx + 2, by - 4, Pal.WHITE)
                    p.rect(bx, by - 3, 1, 4, Pal.TEAL); p.rect(bx + 2, by - 3, 1, 4, Pal.TEAL)
                    p.rect(bx + 1, by - 2, 1, 3, 0xFF1E5A46.toInt())
                }
            }
            'P' -> { // robot dock terminal
                p.fill(0xFFD8A060.toInt())
                p.rect(2, 1, 12, 14, Pal.INK); p.rect(3, 2, 10, 12, Pal.GREY)
                p.rect(4, 3, 8, 6, Pal.NAVY); p.rect(5, 4, 3, 1, Pal.HPGREEN); p.rect(5, 6, 5, 1, Pal.HPGREEN)
                p.rect(4, 11, 2, 2, Pal.RED); p.rect(7, 11, 2, 2, Pal.YELLOW); p.rect(10, 11, 2, 2, Pal.BLUE)
            }
            else -> p.fill(Pal.INK)
        }
        return p
    }

    // ---------- People ----------

    private val DOWN = listOf(
        "...kkkkkk...",
        "..kccccccк..",
        ".kccccccccк.",
        ".kkkkkkkkkk.",
        ".kssssssssk.",
        ".ksekssekks.",
        ".ksesssesk..",
        "..kssssssk..",
        "...kkkkkk...",
        "..kttttttk..",
        ".kstttttttsk",
        ".ksktttttksk",
        "..kkttttkk..",
        "...kpkkpk...",
        "...kpk.kpk..",
        "...kbk.kbk.."
    )
    private val UP = listOf(
        "...kkkkkk...",
        "..kccccccc..",
        ".kcccccccck.",
        ".kkkkkkkkkk.",
        ".khhhhhhhhk.",
        ".khhhhhhhhk.",
        ".khhhhhhhhk.",
        "..khhhhhhk..",
        "...kkkkkk...",
        "..kttttttk..",
        ".kstttttttsk",
        ".ksktttttksk",
        "..kkttttkk..",
        "...kpkkpk...",
        "...kpk.kpk..",
        "...kbk.kbk.."
    )
    private val SIDE = listOf(
        "...kkkkkk...",
        "..kcccccck..",
        ".kcccccccckk",
        ".kkkkkkkkkkk",
        ".khhsssssk..",
        ".khhssseksk.",
        ".khhsssessk.",
        "..khssssk...",
        "...kkkkk....",
        "...kttttk...",
        "..kttttstk..",
        "..ktttkstk..",
        "...kttttk...",
        "...kpkpk....",
        "...kpkpk....",
        "...kbkbk...."
    )

    class Outfit(val cap: Int, val shirt: Int, val hair: Int, val trousers: Int = Pal.NAVY, val skin: Int = Pal.SKIN)

    val HERO = Outfit(Pal.RED, Pal.BLUE, Pal.BROWN)

    /** dir: 0 down, 1 up, 2 left, 3 right. step: 0 standing, 1 or 2 walking. */
    fun person(o: Outfit, dir: Int, step: Int): Bitmap = cache.getOrPut("p${o.hashCode()}_${dir}_$step") {
        val p = Pix(16, 16)
        val cols = mapOf(
            'k' to Pal.INK, 'к' to Pal.INK, 'c' to o.cap, 's' to o.skin, 'e' to Pal.INK, 'h' to o.hair,
            't' to o.shirt, 'p' to o.trousers, 'b' to Pal.DARKGREY
        )
        val rows = (when (dir) { 0 -> DOWN; 1 -> UP; else -> SIDE }).toMutableList()
        if (step != 0) {
            // Shift one leg up for a walking pose
            if (dir <= 1) {
                rows[13] = if (step == 1) "...kpkkk...." else "....kkkpk..."
                rows[14] = if (step == 1) "...kpk.kk..." else "....kk.kpk.."
                rows[15] = if (step == 1) "...kbk......" else ".......kbk.."
            } else {
                rows[13] = "..kpk.kpk..."
                rows[14] = if (step == 1) ".kpk...kpk.." else "..kpk.kpk..."
                rows[15] = if (step == 1) ".kbk...kbk.." else "...kbkbk...."
            }
        }
        p.art(2, 0, rows, cols, flip = dir == 2)
        p.bitmap()
    }

    // ---------- Things on the map ----------

    val itemBall: Bitmap by lazy {
        val p = Pix(16, 16)
        p.ellipse(8f, 9f, 5.5f, 5.5f, Pal.INK)
        p.ellipse(8f, 9f, 4.5f, 4.5f, Pal.YELLOW)
        for (a in 0 until 6) {
            val ang = a * Math.PI / 3
            p.rect(8 + (Math.cos(ang) * 5).toInt() - 1, 9 + (Math.sin(ang) * 5).toInt() - 1, 2, 2, Pal.INK)
        }
        p.ellipse(8f, 9f, 2f, 2f, Pal.ORANGE)
        p.set(6, 6, Pal.WHITE)
        p.bitmap()
    }

    val bossMark: Bitmap by lazy {
        val p = Pix(8, 8)
        p.rect(3, 0, 2, 5, Pal.RED); p.rect(3, 6, 2, 2, Pal.RED)
        p.bitmap()
    }

    // ---------- Robots ----------

    private val robotCache = HashMap<Int, Bitmap>()

    /** A robot picture, 40 x 40 pixels, built from its parts list. */
    fun robot(s: Species, mark: Int = 1): Bitmap = robotCache.getOrPut(s.id * 10 + mark) { buildRobot(s, mark).bitmap() }

    /** A robot as it really looks: its V2/V3 form plus any gadgets fitted. */
    /** A robot picture that is not kept (for previews of robots still being built). */
    fun robotPreview(s: Species): Bitmap = buildRobot(s, 1).bitmap()

    fun drawRobot(g: Gfx, r: Robot, x: Int, y: Int, flip: Boolean = false) {
        g.image(robot(r.species, r.mark), x, y, flip)
        val sz = minOf(40, r.species.wclass.size + (r.mark - 1) * 3)
        for ((i, gear) in r.gear.withIndex()) {
            var gx = when (i) { 0 -> 20 + (sz * 0.38f).toInt(); 1 -> 20 - (sz * 0.38f).toInt() - 10; else -> 15 }
            val gy = if (i < 2) 40 - (sz * 0.62f).toInt() - 5 else 40 - sz - 6
            if (flip) gx = 40 - gx - 10
            g.image(gadgetIcon(gear.first.icon), x + gx, y + gy, flip = (i == 1) != flip)
        }
    }

    /** Small pictures of gadgets, 10 x 10. */
    fun gadgetIcon(icon: Int): Bitmap = cache.getOrPut("gad$icon") {
        val p = Pix(10, 10)
        when (icon) {
            0 -> { for (k in 0 until 7) p.rect(2 + k, 6 - k, 2, 2, Pal.LIGHTGREY); p.set(8, 0, Pal.WHITE); p.rect(1, 6, 3, 3, Pal.BROWN); p.rect(0, 6, 5, 1, Pal.GOLD) }
            1 -> { p.ellipse(5f, 5f, 4f, 4f, Pal.RED); p.rect(1, 7, 3, 3, Pal.WHITE); p.set(3, 3, Pal.PINK) }
            2 -> { p.rect(0, 3, 8, 4, Pal.PINK); p.rect(8, 4, 2, 2, Pal.WHITE); p.rect(2, 7, 2, 3, Pal.PURPLE) }
            3 -> { p.rect(0, 3, 9, 3, Pal.GREY); p.rect(9, 3, 1, 3, Pal.YELLOW); p.rect(1, 6, 3, 3, Pal.DARKGREY); p.rect(3, 2, 2, 1, Pal.RED) }
            4 -> { p.rect(4, 2, 2, 8, Pal.BROWN); p.rect(1, 0, 8, 3, Pal.SKY); p.rect(1, 3, 2, 2, Pal.SKY) }
            5 -> { p.rect(0, 3, 7, 4, Pal.DARKGREEN); p.ellipse(8f, 5f, 2f, 2.5f, Pal.LIME); p.rect(2, 7, 2, 3, Pal.DARKGREEN) }
            6 -> { p.rect(1, 0, 8, 6, Pal.BLUE); p.rect(2, 6, 6, 2, Pal.BLUE); p.rect(3, 8, 4, 1, Pal.BLUE); p.rect(4, 2, 2, 4, Pal.YELLOW) }
            7 -> { p.rect(0, 3, 6, 4, Pal.GREY); p.rect(6, 4, 1, 2, Pal.DARKGREY); p.rect(7, 3, 3, 4, Pal.ORANGE); p.set(9, 4, Pal.YELLOW); p.rect(1, 7, 3, 3, Pal.RED) }
            8 -> { p.rect(0, 2, 8, 5, Pal.DARKGREEN); p.rect(8, 3, 2, 3, Pal.RED); p.rect(1, 3, 6, 1, Pal.GREEN); p.rect(2, 7, 2, 3, Pal.DARKGREY) }
            9 -> { p.rect(4, 3, 2, 7, Pal.BROWN); p.rect(0, 0, 10, 4, Pal.GREY); p.rect(0, 0, 10, 1, Pal.LIGHTGREY) }
            10 -> { p.rect(0, 5, 4, 1, Pal.DARKGREY); p.ellipse(6.5f, 5f, 3f, 3f, Pal.PURPLE); p.set(6, 1, Pal.GREY); p.set(9, 5, Pal.GREY); p.set(6, 9, Pal.GREY) }
            11 -> { p.rect(1, 0, 8, 10, Pal.INK); p.ellipse(5f, 6f, 3f, 3f, Pal.GREY); p.ellipse(5f, 2f, 1.5f, 1.2f, Pal.GREY) }
            else -> { p.rect(1, 0, 3, 5, Pal.GREY); p.rect(6, 0, 3, 5, Pal.GREY); p.rect(1, 5, 3, 4, Pal.ORANGE); p.rect(6, 5, 3, 4, Pal.ORANGE); p.set(2, 8, Pal.YELLOW); p.set(7, 8, Pal.YELLOW) }
        }
        p.outline()
        p.bitmap()
    }

    fun silhouette(s: Species): Bitmap = robotCache.getOrPut(-s.id) {
        val p = buildRobot(s)
        for (i in p.px.indices) if (p.px[i] != 0) p.px[i] = Pal.INK
        p.bitmap()
    }

    private fun buildRobot(s: Species, mark: Int = 1): Pix {
        val L = s.look
        val size = minOf(40, s.wclass.size + (mark - 1) * 3)
        val p = Pix(40, 40)
        val scale = size / 40f
        val cx = 20f
        val ground = 39f
        fun sc(v: Float) = v * scale
        val main = L.main
        val dark = Pal.shade(main, 0.65f)
        val light = Pal.mix(main, Pal.WHITE, 0.45f)
        val sec = L.second

        // Body box sizes (in a 40-pixel design space, then scaled)
        val bw = sc(when (L.body) { 0 -> 22f; 1 -> 22f; 2 -> 16f; 4 -> 30f; 5 -> 28f; 6 -> 18f; 7 -> 24f; else -> 28f })
        val bh = sc(when (L.body) { 0 -> 15f; 1 -> 16f; 2 -> 18f; 4 -> 10f; 5 -> 12f; 6 -> 17f; 7 -> 17f; else -> 13f })
        val legH = sc(when (L.legs) { 0 -> 7f; 1 -> 6f; 2 -> 7f; 4 -> 8f; 5 -> 9f; 6 -> 6f; 7 -> 9f; else -> 6f })
        val bodyBottom = ground - legH
        val bodyTop = bodyBottom - bh
        val left = cx - bw / 2

        // Legs / wheels / treads / jets
        when (L.legs) {
            0 -> {
                val lw = maxOf(2f, sc(5f))
                p.rect((cx - bw / 4 - lw / 2).toInt(), bodyBottom.toInt(), lw.toInt(), legH.toInt(), Pal.DARKGREY)
                p.rect((cx + bw / 4 - lw / 2).toInt(), bodyBottom.toInt(), lw.toInt(), legH.toInt(), Pal.DARKGREY)
                p.rect((cx - bw / 4 - lw / 2 - 1).toInt(), (ground - 2).toInt(), (lw + 2).toInt(), 2, sec)
                p.rect((cx + bw / 4 - lw / 2 - 1).toInt(), (ground - 2).toInt(), (lw + 2).toInt(), 2, sec)
            }
            1 -> {
                val r = legH * 0.7f + 1
                for (wx in listOf(cx - bw / 3, cx + bw / 3)) {
                    p.ellipse(wx, ground - r, r, r, Pal.DARKGREY)
                    p.ellipse(wx, ground - r, r * 0.45f, r * 0.45f, sec)
                }
            }
            2 -> {
                p.rect((left - 1).toInt(), bodyBottom.toInt(), (bw + 2).toInt(), legH.toInt(), Pal.DARKGREY)
                var x = left
                while (x < left + bw) { p.rect(x.toInt(), (bodyBottom + 1).toInt(), 1, (legH - 2).toInt().coerceAtLeast(1), Pal.GREY); x += 3 }
            }
            4 -> for (k in 0 until 4) { // spider legs
                val sx = cx + (k - 1.5f) * bw / 4
                val ex = cx + (k - 1.5f) * bw / 2.4f
                val steps = legH.toInt().coerceAtLeast(2)
                for (j in 0..steps) p.rect((sx + (ex - sx) * j / steps).toInt(), (bodyBottom + j).toInt().coerceAtMost(ground.toInt()), 2, 1, Pal.DARKGREY)
                p.rect((ex - 1).toInt(), (ground - 1).toInt(), 3, 1, sec)
            }
            5 -> { // one big wheel
                val r = legH * 0.6f + 1
                p.rect((cx - 1).toInt(), bodyBottom.toInt(), 2, (legH - r).toInt().coerceAtLeast(1), Pal.DARKGREY)
                p.ellipse(cx, ground - r, r, r, Pal.DARKGREY)
                p.ellipse(cx, ground - r, r * 0.5f, r * 0.5f, sec)
            }
            6 -> { // skis
                for (lx in listOf(cx - bw / 4, cx + bw / 4)) p.rect((lx - 1).toInt(), bodyBottom.toInt(), 2, (legH - 2).toInt().coerceAtLeast(1), Pal.DARKGREY)
                p.rect((left - 3).toInt(), (ground - 2).toInt(), (bw + 6).toInt(), 2, sec)
                p.set((left + bw + 3).toInt(), (ground - 3).toInt(), sec)
            }
            7 -> { // big tank tracks
                val tw = bw + sc(6f)
                p.rect((cx - tw / 2).toInt(), bodyBottom.toInt(), tw.toInt(), legH.toInt(), Pal.INK)
                p.rect((cx - tw / 2 + 1).toInt(), (bodyBottom + 1).toInt(), (tw - 2).toInt(), (legH - 2).toInt().coerceAtLeast(1), Pal.DARKGREY)
                val r = (legH / 2 - 1).coerceAtLeast(1f)
                var x = cx - tw / 2 + r + 1
                while (x < cx + tw / 2 - r) { p.ellipse(x, bodyBottom + legH / 2, r, r, Pal.GREY); x += r * 2 + 1 }
            }
            else -> {
                p.rect((cx - bw / 4).toInt(), bodyBottom.toInt(), (bw / 2).toInt(), (legH / 2).toInt().coerceAtLeast(1), Pal.DARKGREY)
                p.ellipse(cx, ground - legH / 3, bw / 3, legH / 3 + 0.5f, Pal.ORANGE)
                p.ellipse(cx, ground - legH / 3, bw / 6, legH / 5 + 0.5f, Pal.YELLOW)
            }
        }

        // Arms
        val armY = bodyTop + bh * 0.25f
        when (L.arms) {
            1 -> for (side in listOf(-1, 1)) {
                val x0 = if (side < 0) left - sc(5f) else left + bw
                p.rect(x0.toInt(), armY.toInt(), sc(5f).toInt().coerceAtLeast(2), 2, Pal.DARKGREY)
                p.rect((if (side < 0) x0 - 1 else x0 + sc(5f) - 1).toInt(), (armY - 1).toInt(), 3, 4, sec)
            }
            2 -> for (side in listOf(-1, 1)) {
                val fw = sc(7f).coerceAtLeast(3f)
                val x0 = if (side < 0) left - fw else left + bw
                p.rect(x0.toInt(), armY.toInt(), fw.toInt(), sc(3f).toInt().coerceAtLeast(2), Pal.DARKGREY)
                p.ellipse(if (side < 0) x0 else x0 + fw, armY + sc(6f), fw * 0.7f, fw * 0.7f, sec)
            }
            3 -> for (side in listOf(-1, 1)) {
                val cw = sc(6f).coerceAtLeast(3f)
                val x0 = if (side < 0) left - cw else left + bw
                p.rect(x0.toInt(), (armY - sc(2f)).toInt(), cw.toInt(), sc(9f).toInt(), dark)
                p.rect(x0.toInt(), (armY - sc(2f)).toInt(), cw.toInt(), 2, sec)
            }
            4 -> for (side in listOf(-1, 1)) { // claws
                val aw = sc(6f).coerceAtLeast(3f)
                val x0 = if (side < 0) left - aw else left + bw
                p.rect(x0.toInt(), armY.toInt(), aw.toInt(), 2, Pal.DARKGREY)
                val tip = if (side < 0) x0 - 2 else x0 + aw
                p.rect(tip.toInt(), (armY - 2).toInt(), 3, 2, sec)
                p.rect(tip.toInt(), (armY + 2).toInt(), 3, 2, sec)
            }
            5 -> for (side in listOf(-1, 1)) { // wings
                val ww = sc(11f).coerceAtLeast(5f)
                for (j in 0 until ww.toInt()) {
                    val x = if (side < 0) left - j - 1 else left + bw + j
                    val hgt = ((ww - j) * 0.5f).toInt().coerceAtLeast(1)
                    p.rect(x.toInt(), (armY + j * 0.3f).toInt(), 1, hgt, if (j % 4 == 3) dark else sec)
                }
            }
            6 -> for (side in listOf(-1, 1)) { // drills
                val dw = sc(9f).coerceAtLeast(4f)
                for (j in 0 until dw.toInt()) {
                    val x = if (side < 0) left - j - 1 else left + bw + j
                    val hgt = (sc(6f) * (1f - j / dw)).toInt().coerceAtLeast(1)
                    p.rect(x.toInt(), (armY + sc(3f) - hgt / 2f).toInt(), 1, hgt, if (j % 2 == 0) Pal.GREY else Pal.LIGHTGREY)
                }
            }
        }

        // Body
        when (L.body) {
            1 -> {
                p.ellipse(cx, bodyTop + bh / 2, bw / 2, bh / 2, main)
                p.ellipse(cx - bw / 6, bodyTop + bh / 3, bw / 5, bh / 6, light)
            }
            4 -> { // car
                p.rect(left.toInt(), bodyTop.toInt(), bw.toInt(), bh.toInt(), main)
                p.rect((left + bw * 0.2f).toInt(), (bodyTop - sc(3f)).toInt(), (bw * 0.6f).toInt(), sc(4f).toInt().coerceAtLeast(2), main)
                p.rect((left + bw * 0.25f).toInt(), (bodyTop - sc(2f)).toInt(), (bw * 0.5f).toInt(), sc(2f).toInt().coerceAtLeast(1), Pal.SKY)
                p.rect(left.toInt(), (bodyTop + 2).toInt(), 2, 2, Pal.YELLOW)
                p.rect((left + bw - 2).toInt(), (bodyTop + 2).toInt(), 2, 2, Pal.RED)
                p.rect(left.toInt(), (bodyBottom - 2).toInt(), bw.toInt(), 2, dark)
            }
            5 -> { // jet
                p.ellipse(cx, bodyTop + bh / 2, bw / 2, bh / 2, main)
                p.ellipse(cx + bw / 6, bodyTop + bh / 3, bw / 5, bh / 6, light)
                for (j in 0 until sc(8f).toInt()) p.rect((left + 1).toInt(), (bodyTop - j).toInt(), (sc(6f) - j * 0.6f).toInt().coerceAtLeast(1), 1, sec)
            }
            6 -> { // barrel
                p.rect(left.toInt(), (bodyTop + 2).toInt(), bw.toInt(), (bh - 4).toInt(), main)
                p.ellipse(cx, bodyTop + 2, bw / 2, 2.5f, light)
                p.ellipse(cx, bodyBottom - 2, bw / 2, 2.5f, dark)
                p.rect(left.toInt(), (bodyTop + bh / 2).toInt(), bw.toInt(), 1, dark)
            }
            7 -> { // pyramid / rocket
                for (j in 0 until bh.toInt()) {
                    val w = bw * (0.3f + 0.7f * j / bh)
                    p.rect((cx - w / 2).toInt(), (bodyTop + j).toInt(), w.toInt().coerceAtLeast(1), 1, if (j < 2) light else main)
                }
                p.rect((cx - bw / 2).toInt(), (bodyBottom - 2).toInt(), bw.toInt(), 2, dark)
            }
            else -> {
                p.rect(left.toInt(), bodyTop.toInt(), bw.toInt(), bh.toInt(), main)
                p.rect(left.toInt(), bodyTop.toInt(), bw.toInt(), 2, light)
                p.rect(left.toInt(), (bodyBottom - 2).toInt(), bw.toInt(), 2, dark)
            }
        }
        // Chest panel
        val panelW = (bw * 0.45f).coerceAtLeast(4f)
        val panelH = (bh * 0.35f).coerceAtLeast(3f)
        p.rect((cx - panelW / 2).toInt(), (bodyTop + bh * 0.45f).toInt(), panelW.toInt(), panelH.toInt(), sec)
        p.rect((cx - panelW / 2 + 1).toInt(), (bodyTop + bh * 0.45f + 1).toInt(), maxOf(1, (panelW / 3).toInt()), 1, Pal.WHITE)
        if (s.legendary) p.ellipse(cx, bodyTop + bh * 0.62f, panelW / 3, panelH / 3, L.eye)

        // Head
        val hw = sc(when (L.head) { 0 -> 18f; 1 -> 18f; 2 -> 0f; 4 -> 20f; 5 -> 12f; 6 -> 16f; else -> 20f })
        val hh = sc(when (L.head) { 0 -> 12f; 1 -> 12f; 2 -> 0f; 4 -> 14f; 5 -> 14f; 6 -> 11f; else -> 11f })
        val headBottom = if (L.head == 2) bodyTop + bh * 0.45f else bodyTop + 1
        val headTop = if (L.head == 2) bodyTop else headBottom - hh
        val eyeCy: Float
        when (L.head) {
            0 -> {
                p.rect((cx - hw / 2).toInt(), headTop.toInt(), hw.toInt(), hh.toInt(), main)
                p.rect((cx - hw / 2).toInt(), headTop.toInt(), hw.toInt(), 2, light)
                eyeCy = headTop + hh * 0.5f
            }
            1 -> {
                p.ellipse(cx, headBottom, hw / 2, hh, main)
                p.ellipse(cx - hw / 5, headBottom - hh * 0.6f, hw / 6, hh / 5, light)
                eyeCy = headBottom - hh * 0.45f
            }
            2 -> eyeCy = bodyTop + bh * 0.25f
            4 -> { // TV screen
                p.rect((cx - hw / 2).toInt(), headTop.toInt(), hw.toInt(), hh.toInt(), dark)
                p.rect((cx - hw / 2 + 2).toInt(), (headTop + 2).toInt(), (hw - 4).toInt(), (hh - 4).toInt(), Pal.mix(L.eye, Pal.WHITE, 0.3f))
                p.rect((cx + hw / 2 - 3).toInt(), (headTop + hh - 2).toInt(), 1, 1, Pal.RED)
                eyeCy = headTop + hh * 0.45f
            }
            5 -> { // bucket
                p.rect((cx - hw / 2).toInt(), headTop.toInt(), hw.toInt(), hh.toInt(), main)
                p.rect((cx - hw / 2 - 1).toInt(), headTop.toInt(), (hw + 2).toInt(), 2, dark)
                p.rect((cx - hw / 2 + 1).toInt(), (headTop + 2).toInt(), 1, (hh - 3).toInt(), light)
                eyeCy = headTop + hh * 0.5f
            }
            6 -> { // glass cockpit
                p.ellipse(cx, headBottom, hw / 2, hh, Pal.mix(Pal.SKY, Pal.WHITE, 0.2f))
                p.ellipse(cx - hw / 5, headBottom - hh * 0.65f, hw / 8, hh / 6, Pal.WHITE)
                eyeCy = headBottom - hh * 0.4f
            }
            else -> {
                for (j in 0 until hh.toInt()) {
                    val t = j / hh
                    val w = hw * (0.55f + 0.45f * t)
                    p.rect((cx - w / 2).toInt(), (headTop + j).toInt(), w.toInt(), 1, main)
                }
                p.rect((cx - hw * 0.25f).toInt(), headTop.toInt(), (hw * 0.5f).toInt(), 1, light)
                eyeCy = headTop + hh * 0.55f
            }
        }

        // Top decoration
        val topY = if (L.head == 2) bodyTop else headTop
        when (L.top) {
            1 -> {
                p.rect(cx.toInt(), (topY - sc(6f)).toInt(), 1, sc(6f).toInt().coerceAtLeast(2), Pal.DARKGREY)
                p.ellipse(cx + 0.5f, topY - sc(7f), sc(2.5f).coerceAtLeast(1.5f), sc(2.5f).coerceAtLeast(1.5f), sec)
            }
            2 -> for (dx in listOf(-sc(5f), sc(5f))) {
                p.rect((cx + dx).toInt(), (topY - sc(5f)).toInt(), 1, sc(5f).toInt().coerceAtLeast(2), Pal.DARKGREY)
                p.rect((cx + dx - 1).toInt(), (topY - sc(6f) - 1).toInt(), 3, 2, sec)
            }
            3 -> {
                val fh = sc(6f).coerceAtLeast(3f)
                for (j in 0 until fh.toInt()) p.rect((cx - (fh - j) / 2).toInt(), (topY - fh + j).toInt(), ((fh - j)).toInt().coerceAtLeast(1), 1, sec)
            }
            4 -> {
                val cw = sc(14f)
                p.rect((cx - cw / 2).toInt(), (topY - sc(3f)).toInt(), cw.toInt(), sc(3f).toInt().coerceAtLeast(2), Pal.GOLD)
                for (k in 0 until 3) {
                    val px = cx - cw / 2 + k * cw / 2
                    p.rect((px - 1).toInt().coerceAtMost((cx + cw / 2 - 2).toInt()), (topY - sc(7f)).toInt(), 2, sc(4f).toInt().coerceAtLeast(2), Pal.GOLD)
                }
                p.set(cx.toInt(), (topY - sc(2f)).toInt(), L.eye)
            }
            5 -> { // propeller
                val pw = sc(22f)
                p.rect(cx.toInt(), (topY - sc(4f)).toInt(), 1, sc(4f).toInt().coerceAtLeast(2), Pal.DARKGREY)
                p.rect((cx - pw / 2).toInt(), (topY - sc(5f)).toInt(), pw.toInt(), 1, Pal.GREY)
                p.rect((cx - 1).toInt(), (topY - sc(5f) - 1).toInt(), 3, 2, sec)
            }
            6 -> { // siren light
                p.rect((cx - sc(4f)).toInt(), (topY - sc(3f)).toInt(), sc(4f).toInt().coerceAtLeast(2), sc(3f).toInt().coerceAtLeast(2), Pal.RED)
                p.rect(cx.toInt(), (topY - sc(3f)).toInt(), sc(4f).toInt().coerceAtLeast(2), sc(3f).toInt().coerceAtLeast(2), Pal.BLUE)
            }
            7 -> for (side in listOf(-1, 1)) { // pointy ears
                val ex = cx + side * sc(6f)
                val eh = sc(6f).toInt().coerceAtLeast(3)
                for (j in 0 until eh) p.rect((ex - (eh - j) / 3f).toInt(), (topY - eh + j).toInt(), ((eh - j) * 2 / 3).coerceAtLeast(1), 1, sec)
            }
            8 -> for (k in -2..2) { // spiky crest
                val h = (sc(6f) - kotlin.math.abs(k) * sc(1.2f)).toInt().coerceAtLeast(1)
                p.rect((cx + k * sc(2.5f)).toInt(), (topY - h).toInt(), 2, h, sec)
            }
        }

        // Eyes
        val ew = if (L.head == 2) bw else hw
        when (L.eyes) {
            3 -> for (dx in listOf(-ew * 0.28f, 0f, ew * 0.28f)) { // three little eyes
                val r = sc(2.2f).coerceAtLeast(1.3f)
                p.ellipse(cx + dx, eyeCy, r, r, Pal.WHITE)
                p.ellipse(cx + dx, eyeCy, r * 0.5f, r * 0.5f, L.eye)
            }
            5 -> for ((k, dx) in listOf(-ew * 0.22f, ew * 0.22f).withIndex()) { // fierce eyes with a frown
                val r = sc(2.8f).coerceAtLeast(1.6f)
                p.ellipse(cx + dx, eyeCy, r, r * 0.8f, Pal.YELLOW)
                p.ellipse(cx + dx, eyeCy + 0.5f, r * 0.45f, r * 0.45f, Pal.INK)
                val bw2 = (r * 2.4f).toInt().coerceAtLeast(3)
                for (j in 0 until bw2) p.set((cx + dx - r * 1.2f + j).toInt(), (eyeCy - r - 1 + if (k == 0) j * 0.5f else (bw2 - j) * 0.5f).toInt(), Pal.INK)
            }
            4 -> for (dx in listOf(-ew * 0.22f, ew * 0.22f)) { // goggles
                val r = sc(3.6f).coerceAtLeast(2f)
                p.ellipse(cx + dx, eyeCy, r, r, Pal.DARKGREY)
                p.ellipse(cx + dx, eyeCy, r * 0.7f, r * 0.7f, L.eye)
                p.set((cx + dx - r * 0.3f).toInt(), (eyeCy - r * 0.3f).toInt(), Pal.WHITE)
            }
            0 -> for (dx in listOf(-ew * 0.22f, ew * 0.22f)) {
                val r = sc(3f).coerceAtLeast(1.6f)
                p.ellipse(cx + dx, eyeCy, r, r, Pal.WHITE)
                p.ellipse(cx + dx + 0.5f, eyeCy + 0.5f, r * 0.55f, r * 0.55f, Pal.INK)
                p.set((cx + dx - r * 0.3f).toInt(), (eyeCy - r * 0.4f).toInt(), Pal.WHITE)
            }
            1 -> {
                val vw = ew * 0.7f
                val vh = sc(4f).coerceAtLeast(2f)
                p.rect((cx - vw / 2).toInt(), (eyeCy - vh / 2).toInt(), vw.toInt(), vh.toInt(), Pal.INK)
                p.rect((cx - vw / 2 + 1).toInt(), (eyeCy - vh / 2 + 1).toInt(), (vw - 2).toInt(), (vh - 2).toInt().coerceAtLeast(1), L.eye)
                p.rect((cx - vw / 2 + 2).toInt(), (eyeCy - vh / 2 + 1).toInt(), 2, 1, Pal.WHITE)
            }
            else -> {
                val r = sc(5f).coerceAtLeast(2.5f)
                p.ellipse(cx, eyeCy, r, r, Pal.WHITE)
                p.ellipse(cx, eyeCy, r * 0.6f, r * 0.6f, L.eye)
                p.ellipse(cx, eyeCy, r * 0.3f, r * 0.3f, Pal.INK)
                p.set((cx - r * 0.4f).toInt(), (eyeCy - r * 0.5f).toInt(), Pal.WHITE)
            }
        }
        // Smile
        val mouthY = (eyeCy + sc(4f).coerceAtLeast(2f)).toInt()
        val mw = maxOf(2, sc(4f).toInt())
        if (L.eyes == 5) p.rect((cx - mw / 2f).toInt(), mouthY, mw, 1, Pal.INK)
        else if (L.head != 2 || L.eyes != 2) {
            p.rect((cx - mw / 2f).toInt(), mouthY, mw, 1, Pal.INK)
            p.set((cx - mw / 2f - 1).toInt(), mouthY - 1, Pal.INK)
            p.set((cx + mw / 2f).toInt(), mouthY - 1, Pal.INK)
        }

        // V2: gold trim and shoulder pads. V3: a crest and a glowing outline too.
        if (mark >= 2) {
            p.rect(left.toInt(), (bodyBottom - 2).toInt(), bw.toInt(), 2, Pal.GOLD)
            p.rect((left - 2).toInt(), bodyTop.toInt(), 4, 3, Pal.GOLD)
            p.rect((left + bw - 2).toInt(), bodyTop.toInt(), 4, 3, Pal.GOLD)
        }
        if (mark >= 3) {
            val cy = (bodyTop + bh * 0.3f).toInt()
            p.set(cx.toInt() - 2, cy, Pal.GOLD); p.set(cx.toInt() - 1, cy + 1, Pal.GOLD); p.set(cx.toInt(), cy + 2, Pal.GOLD)
            p.set(cx.toInt() + 1, cy + 1, Pal.GOLD); p.set(cx.toInt() + 2, cy, Pal.GOLD)
        }
        p.outline()
        if (mark >= 3) p.outline(s.type.colour)
        return p
    }

    /** Small type badge: a coloured pill with a symbol drawn in pixels. */
    fun typeIcon(t: PType): Bitmap = cache.getOrPut("type${t.name}") {
        val p = Pix(9, 9)
        p.ellipse(4.5f, 4.5f, 4.5f, 4.5f, Pal.INK)
        p.ellipse(4.5f, 4.5f, 3.6f, 3.6f, t.colour)
        val k = t.dark
        when (t) {
            PType.HEAT -> { p.rect(4, 2, 1, 5, k); p.rect(3, 4, 3, 3, k); p.set(4, 5, Pal.YELLOW) }
            PType.FROST -> { p.rect(4, 2, 1, 5, k); p.rect(2, 4, 5, 1, k); p.set(3, 3, k); p.set(5, 5, k); p.set(5, 3, k); p.set(3, 5, k) }
            PType.SPARK -> { p.set(5, 2, k); p.set(4, 3, k); p.rect(3, 4, 3, 1, k); p.set(4, 5, k); p.set(3, 6, k) }
            PType.MAGNET -> { p.rect(2, 3, 1, 3, k); p.rect(6, 3, 1, 3, k); p.rect(2, 6, 5, 1, k) }
            PType.IMPACT -> { p.rect(3, 3, 3, 3, k); p.set(4, 2, k); p.set(4, 6, k); p.set(2, 4, k); p.set(6, 4, k) }
            PType.SONIC -> { p.rect(2, 4, 1, 1, k); p.rect(4, 3, 1, 3, k); p.rect(6, 2, 1, 5, k) }
        }
        p.bitmap()
    }

    fun dist(a: Float, b: Float) = sqrt(a * a + b * b)
    fun absf(a: Float) = abs(a)
}
