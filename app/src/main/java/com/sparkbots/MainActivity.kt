package com.sparkbots

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min

class MainActivity : Activity() {
    lateinit var game: Game
    private lateinit var view: GameView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        game = Game(this)
        view = GameView(this, game)
        val root = FrameLayout(this).apply {
            setBackgroundColor(0xFF101830.toInt())
            addView(view)
        }
        root.fitSystemBars()
        setContentView(root)
        hideBars()
    }

    private fun hideBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.insetsController?.let {
                it.hide(WindowInsets.Type.systemBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideBars()
    }

    override fun onResume() {
        super.onResume()
        game.audio.start()
        view.resume()
    }

    override fun onPause() {
        super.onPause()
        game.onPause()
        view.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        game.audio.stop()
    }

    @Deprecated("Back works as the B button")
    override fun onBackPressed() {
        game.input.pulse(Btn.B)
    }

    private fun keyButton(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> Btn.UP
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> Btn.DOWN
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> Btn.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> Btn.RIGHT
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_Z, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_SPACE -> Btn.A
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_X, KeyEvent.KEYCODE_ESCAPE -> Btn.B
        KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_M, KeyEvent.KEYCODE_TAB -> Btn.START
        else -> -1
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val b = keyButton(keyCode)
        if (b >= 0) { if (event.repeatCount == 0) game.input.pulse(b); game.input.keys[b] = true; return true }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        val b = keyButton(keyCode)
        if (b >= 0) { game.input.keys[b] = false; return true }
        return super.onKeyUp(keyCode, event)
    }
}

/** Pads a screen so nothing sits under the status bar, navigation bar or camera cut-out. */
fun View.fitSystemBars() {
    setOnApplyWindowInsetsListener { v, insets ->
        if (Build.VERSION.SDK_INT >= 30) {
            val i = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            v.setPadding(i.left, i.top, i.right, i.bottom)
        } else {
            @Suppress("DEPRECATION")
            v.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
        }
        insets
    }
    requestApplyInsets()
}

/** Shows the game screen at the top and big touch buttons below, like a handheld console. */
class GameView(context: Context, val game: Game) : View(context) {
    private val screen = Rect()
    private val src = Rect(0, 0, Gfx.W, Gfx.H)
    private val pixelPaint = Paint().apply { isFilterBitmap = false }
    private val paint = Paint().apply { isAntiAlias = true }
    private var running = false
    private var last = 0L
    private var acc = 0.0

    // Control positions
    private var padX = 0f; private var padY = 0f; private var padR = 0f
    private var aX = 0f; private var aY = 0f; private var bX = 0f; private var bY = 0f; private var btnR = 0f
    private val startRect = RectF()
    private val shown = BooleanArray(Btn.COUNT)

    init {
        isFocusable = true
        isHapticFeedbackEnabled = true
    }

    fun resume() { running = true; last = System.nanoTime(); acc = 0.0; invalidate() }
    fun pause() { running = false }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        var s = w / Gfx.W.toFloat()
        if (Gfx.H * s > h * 0.56f) s = h * 0.56f / Gfx.H
        val whole = floor(s)
        if (whole >= 1 && whole >= s * 0.86f) s = whole
        val gw = (Gfx.W * s).toInt(); val gh = (Gfx.H * s).toInt()
        val left = (w - gw) / 2
        val top = (h * 0.02f).toInt().coerceAtMost(24)
        screen.set(left, top, left + gw, top + gh)
        val ct = screen.bottom.toFloat()
        val ch = h - ct
        padR = min(w * 0.19f, ch * 0.30f)
        padX = w * 0.27f
        padY = ct + ch * 0.44f
        btnR = min(w * 0.085f, ch * 0.13f)
        aX = w * 0.85f; aY = ct + ch * 0.36f
        bX = w * 0.64f; bY = ct + ch * 0.50f
        val sw = w * 0.2f; val sh = btnR * 0.75f
        startRect.set(w / 2f - sw / 2, ct + ch * 0.84f - sh / 2, w / 2f + sw / 2, ct + ch * 0.84f + sh / 2)
    }

    override fun onDraw(canvas: Canvas) {
        val now = System.nanoTime()
        if (running) {
            acc += (now - last) / 1e9
            if (acc > 0.1) acc = 0.1
            var steps = 0
            while (acc >= 1.0 / 60 && steps < 4) { game.tick(); acc -= 1.0 / 60; steps++ }
        }
        last = now
        game.draw()
        canvas.drawColor(0xFF101830.toInt())
        // Screen bezel
        paint.color = 0xFF2A3050.toInt()
        val pad = screen.width() * 0.02f
        canvas.drawRoundRect(screen.left - pad, screen.top - pad, screen.right + pad, screen.bottom + pad, pad * 2, pad * 2, paint)
        canvas.drawBitmap(game.gfx.bitmap, src, screen, pixelPaint)
        drawControls(canvas)
        if (running) postInvalidateOnAnimation()
    }

    private fun drawControls(c: Canvas) {
        val held = game.input
        // D-pad
        val arm = padR * 0.36f
        paint.color = 0xFF080C18.toInt()
        c.drawRoundRect(padX - arm, padY - padR, padX + arm, padY + padR, arm * 0.4f, arm * 0.4f, paint)
        c.drawRoundRect(padX - padR, padY - arm, padX + padR, padY + arm, arm * 0.4f, arm * 0.4f, paint)
        paint.color = 0xFF3A4060.toInt()
        val inset = arm * 0.12f
        c.drawRoundRect(padX - arm + inset, padY - padR + inset, padX + arm - inset, padY + padR - inset, arm * 0.35f, arm * 0.35f, paint)
        c.drawRoundRect(padX - padR + inset, padY - arm + inset, padX + padR - inset, padY + arm - inset, arm * 0.35f, arm * 0.35f, paint)
        paint.color = 0xFF5868A0.toInt()
        val hl = padR * 0.62f
        if (held.touch[Btn.UP]) c.drawRoundRect(padX - arm + inset, padY - padR + inset, padX + arm - inset, padY - hl * 0.3f, arm * 0.3f, arm * 0.3f, paint)
        if (held.touch[Btn.DOWN]) c.drawRoundRect(padX - arm + inset, padY + hl * 0.3f, padX + arm - inset, padY + padR - inset, arm * 0.3f, arm * 0.3f, paint)
        if (held.touch[Btn.LEFT]) c.drawRoundRect(padX - padR + inset, padY - arm + inset, padX - hl * 0.3f, padY + arm - inset, arm * 0.3f, arm * 0.3f, paint)
        if (held.touch[Btn.RIGHT]) c.drawRoundRect(padX + hl * 0.3f, padY - arm + inset, padX + padR - inset, padY + arm - inset, arm * 0.3f, arm * 0.3f, paint)
        // Arrow marks
        paint.color = 0xFF9098C0.toInt()
        val t = arm * 0.35f
        val far = padR * 0.72f
        triangle(c, padX, padY - far - t, padX - t, padY - far + t * 0.4f, padX + t, padY - far + t * 0.4f)
        triangle(c, padX, padY + far + t, padX - t, padY + far - t * 0.4f, padX + t, padY + far - t * 0.4f)
        triangle(c, padX - far - t, padY, padX - far + t * 0.4f, padY - t, padX - far + t * 0.4f, padY + t)
        triangle(c, padX + far + t, padY, padX + far - t * 0.4f, padY - t, padX + far - t * 0.4f, padY + t)

        button(c, aX, aY, btnR, 0xFFE83860.toInt(), "A", held.touch[Btn.A])
        button(c, bX, bY, btnR, 0xFFE83860.toInt(), "B", held.touch[Btn.B])
        // Start / menu
        paint.color = 0xFF080C18.toInt()
        c.drawRoundRect(startRect, startRect.height() / 2, startRect.height() / 2, paint)
        paint.color = if (held.touch[Btn.START]) 0xFF7880B0.toInt() else 0xFF4A5070.toInt()
        val r2 = RectF(startRect).apply { inset(startRect.height() * 0.1f, startRect.height() * 0.1f) }
        c.drawRoundRect(r2, r2.height() / 2, r2.height() / 2, paint)
        pixelLabel(c, "MENU", startRect.centerX(), startRect.bottom + startRect.height() * 0.55f, startRect.height() * 0.42f, 0xFF9098C0.toInt())
    }

    private fun triangle(c: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
        val p = android.graphics.Path()
        p.moveTo(x1, y1); p.lineTo(x2, y2); p.lineTo(x3, y3); p.close()
        c.drawPath(p, paint)
    }

    private fun button(c: Canvas, x: Float, y: Float, r: Float, col: Int, label: String, down: Boolean) {
        paint.color = 0xFF080C18.toInt()
        c.drawCircle(x, y + r * 0.08f, r * 1.04f, paint)
        paint.color = if (down) Pal.shade(col, 0.75f) else col
        c.drawCircle(x, y + if (down) r * 0.05f else 0f, r * 0.94f, paint)
        if (!down) {
            paint.color = Pal.mix(col, Pal.WHITE, 0.35f)
            c.drawCircle(x - r * 0.3f, y - r * 0.32f, r * 0.22f, paint)
        }
        pixelLabel(c, label, x, y + r * 1.55f, r * 0.42f, 0xFF9098C0.toInt())
    }

    /** Draws a word in the game's pixel font, centred, [h] tall. */
    private fun pixelLabel(c: Canvas, s: String, cx: Float, cy: Float, h: Float, col: Int) {
        val px = h / Font.H
        val w = s.length * Font.W * px - px
        var x = cx - w / 2
        val y = cy - h / 2
        val p = Font.paint(col)
        val r = RectF()
        for (ch in s) {
            val g = Font.glyph(ch)
            if (g != null) { r.set(x, y, x + 5 * px, y + 7 * px); c.drawBitmap(g, null, r, p) }
            x += Font.W * px
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val act = e.actionMasked
        // Taps on the game screen (for menus)
        if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_POINTER_DOWN) {
            val i = e.actionIndex
            val x = e.getX(i); val y = e.getY(i)
            if (screen.contains(x.toInt(), y.toInt())) {
                game.input.tap(((x - screen.left) * Gfx.W / screen.width()).toInt(), ((y - screen.top) * Gfx.H / screen.height()).toInt())
            }
        }
        val state = BooleanArray(Btn.COUNT)
        for (i in 0 until e.pointerCount) {
            if ((act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_POINTER_UP) && i == e.actionIndex) continue
            if (act == MotionEvent.ACTION_CANCEL) continue
            val x = e.getX(i); val y = e.getY(i)
            val dx = x - padX; val dy = y - padY
            val d = hypot(dx, dy)
            if (d < padR * 1.45f && d > padR * 0.12f) {
                if (abs(dx) > abs(dy)) state[if (dx < 0) Btn.LEFT else Btn.RIGHT] = true
                else state[if (dy < 0) Btn.UP else Btn.DOWN] = true
                continue
            }
            val da = hypot(x - aX, y - aY); val db = hypot(x - bX, y - bY)
            if (da < btnR * 1.5f && da <= db) { state[Btn.A] = true; continue }
            if (db < btnR * 1.5f) { state[Btn.B] = true; continue }
            val sr = RectF(startRect).apply { inset(-startRect.width() * 0.2f, -startRect.height() * 0.8f) }
            if (sr.contains(x, y)) state[Btn.START] = true
        }
        var newPress = false
        for (b in 0 until Btn.COUNT) {
            if (state[b] && !shown[b]) { newPress = true; game.input.pulse(b) }
            shown[b] = state[b]
            game.input.touch[b] = state[b]
        }
        if (newPress) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        return true
    }
}
