package de.grabermusik.zifferblatt.wff

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import de.grabermusik.zifferblatt.model.Design
import de.grabermusik.zifferblatt.model.FaceStyle
import de.grabermusik.zifferblatt.model.FontStyle
import de.grabermusik.zifferblatt.model.Geo
import de.grabermusik.zifferblatt.model.HourMode
import de.grabermusik.zifferblatt.model.SlotPos
import de.grabermusik.zifferblatt.render.FaceRenderer
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Fertige Stile. Jeder Stil beschreibt seine Szene einmal (Ebenen, Texte, Bögen, Zeiger);
 * daraus entstehen sowohl das Watch-Face-Dokument als auch die Vorschau.
 */
object StyleFaces {

    // ------------------------------------------------------------------ Szene

    /** Bewegter Wert: Ausdruck fürs Zifferblatt und Wert für die Vorschau. */
    class Anim(val expr: String, val preview: Float)

    sealed class El(val aod: Boolean)

    class ImgEl(
        val name: String, val x: Int, val y: Int, val w: Int, val h: Int,
        aod: Boolean = false,
        val angle: Anim? = null, val dx: Anim? = null, val dy: Anim? = null, val alpha: Anim? = null,
        val draw: (Canvas) -> Unit,
    ) : El(aod)

    class TxtEl(
        val x: Int, val y: Int, val w: Int, val h: Int,
        val size: Float, val color: Int,
        val template: String, val params: List<String>, val preview: String,
        val align: String = "CENTER",
        val weight: String = "NORMAL", val width: String = "NORMAL", val italic: Boolean = false,
        val font: FontStyle? = null,
        val bitmap: String? = null,
        val outline: Int? = null,
        val upper: Boolean = false,
        aod: Boolean = false,
        val dx: Anim? = null, val dy: Anim? = null, val alpha: Anim? = null,
        /** Nur im Always-on-Modus sichtbar. */
        val aodOnly: Boolean = false,
    ) : El(aod || aodOnly)

    class ArcEl(
        val cx: Int, val cy: Int, val d: Int, val start: Float, val end: Anim,
        val color: Int, val thick: Float, val round: Boolean = true, aod: Boolean = false,
    ) : El(aod)

    class RectEl(
        val x: Int, val y: Int, val w: Int, val h: Int, val color: Int, val width: Anim?, aod: Boolean = false,
    ) : El(aod)

    class HandsEl(
        val hour: ((Canvas) -> Unit)?, val minute: ((Canvas) -> Unit)?, val second: ((Canvas) -> Unit)?,
        val smooth: Boolean,
    ) : El(true)

    /** Elemente, die die Stunde zeigen: werden für 12 und 24 Stunden je einmal gebaut. */
    class HourEl(val build: (Boolean) -> List<El>) : El(false)

    class SlotEl(val pos: SlotPos) : El(false)

    /** App-Feld als Text: zeigt zuerst [provider], auf der Uhr gegen jede App tauschbar. */
    class CompEl(
        val slot: Int, val x: Int, val y: Int, val w: Int, val h: Int,
        val provider: Pair<String, String>?, val size: Float, val color: Int,
        val align: String, val weight: String, val font: FontStyle?, val preview: String,
    ) : El(false)

    class BFont(val name: String, val chars: String, val w: Int, val h: Int, val draw: (Canvas, Char, Int) -> Unit)

    class Scene(
        val bg: (Canvas) -> Unit,
        val bgAod: (Canvas) -> Unit,
        val els: List<El>,
        val fonts: List<BFont> = emptyList(),
        val clock: String = "DIGITAL",
    )

    private const val S = 450
    private const val C = 225f
    private const val HAND_W = 60

    private fun secs(d: Design) = if (d.motion) "([SECOND] + [MILLISECOND] * 0.001)" else "[SECOND]"
    private fun hour(is24: Boolean) = if (is24) "[HOUR_0_23_Z]" else "[HOUR_1_12_Z]"
    private const val PCT = "&quot;%&quot;"

    // ------------------------------------------------------------- Zeichnen

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }

    private fun stroke(color: Int, width: Float, round: Boolean = true) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = if (round) Paint.Cap.ROUND else Paint.Cap.BUTT
        strokeJoin = Paint.Join.ROUND
    }

    private fun a(color: Int, alpha: Int): Int = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))

    private fun mix(c1: Int, c2: Int, t: Float): Int = Color.argb(
        255,
        (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * t).toInt(),
        (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * t).toInt(),
        (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * t).toInt(),
    )

    private fun lum(c: Int): Float = (0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)) / 255f
    private fun contrast(c: Int): Int = if (lum(c) > 0.55f) 0xFF111111.toInt() else 0xFFFFFFFF.toInt()

    private fun polar(r: Float, deg: Float, cx: Float = C, cy: Float = C): Pair<Float, Float> {
        val rad = Math.toRadians(deg.toDouble() - 90.0)
        return Pair(cx + r * cos(rad).toFloat(), cy + r * sin(rad).toFloat())
    }

    private fun radial(c: Canvas, deg: Float, r1: Float, r2: Float, p: Paint) {
        val (x1, y1) = polar(r1, deg)
        val (x2, y2) = polar(r2, deg)
        c.drawLine(x1, y1, x2, y2, p)
    }

    private fun weightNum(w: String): Int = when (w) {
        "THIN" -> 100
        "EXTRA_LIGHT", "ULTRA_LIGHT" -> 200
        "LIGHT" -> 300
        "MEDIUM" -> 500
        "SEMI_BOLD" -> 600
        "BOLD" -> 700
        "EXTRA_BOLD", "ULTRA_BOLD" -> 800
        "BLACK" -> 900
        else -> 400
    }

    private fun paintFor(size: Float, color: Int, weight: String, width: String, italic: Boolean, font: FontStyle?) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            val base = if (font == null || font == FontStyle.SANS) Typeface.DEFAULT else Typeface.create(font.family, Typeface.NORMAL)
            typeface = Typeface.create(base, weightNum(weight), italic)
            if (width == "CONDENSED") textScaleX = 0.78f
            if (italic) textSkewX = -0.22f
        }

    /** Text zentriert an (cx, cy) – nur für statische Beschriftungen in Hintergrundbildern. */
    private fun label(c: Canvas, text: String, cx: Float, cy: Float, size: Float, color: Int, weight: String = "NORMAL") {
        val p = paintFor(size, color, weight, "NORMAL", false, null)
        p.textAlign = Paint.Align.CENTER
        c.drawText(text, cx, cy - (p.descent() + p.ascent()) / 2f, p)
    }

    private fun bitmap(w: Int, h: Int, draw: (Canvas) -> Unit): Bitmap {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        draw(Canvas(b))
        return b
    }

    // -------------------------------------------------------- Bitmap-Schriften

    private val DOT_ROWS: Map<Char, List<String>> = mapOf(
        '0' to listOf(".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."),
        '1' to listOf("..#..", ".##..", "..#..", "..#..", "..#..", "..#..", ".###."),
        '2' to listOf(".###.", "#...#", "....#", "...#.", "..#..", ".#...", "#####"),
        '3' to listOf(".###.", "#...#", "....#", "..##.", "....#", "#...#", ".###."),
        '4' to listOf("...#.", "..##.", ".#.#.", "#..#.", "#####", "...#.", "...#."),
        '5' to listOf("#####", "#....", "####.", "....#", "....#", "#...#", ".###."),
        '6' to listOf("..##.", ".#...", "#....", "####.", "#...#", "#...#", ".###."),
        '7' to listOf("#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#..."),
        '8' to listOf(".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###."),
        '9' to listOf(".###.", "#...#", "#...#", ".####", "....#", "...#.", ".##.."),
        ':' to listOf(".....", ".....", "..#..", ".....", "..#..", ".....", "....."),
    )

    private val DOTS = BFont("dots", "0123456789:", 66, 84) { c, ch, col ->
        val rows = DOT_ROWS[ch] ?: return@BFont
        val p = fill(col)
        rows.forEachIndexed { r, line ->
            line.forEachIndexed { col, v -> if (v == '#') c.drawCircle(9f + col * 12f, 6f + r * 12f, 4.3f, p) }
        }
    }

    private val SEGMENTS: Map<Char, String> = mapOf(
        '0' to "abcdef", '1' to "bc", '2' to "abdeg", '3' to "abcdg", '4' to "bcfg",
        '5' to "acdfg", '6' to "acdefg", '7' to "abc", '8' to "abcdefg", '9' to "abcdfg", '-' to "g",
    )

    /** Sieben-Segment-Ziffer in ein Rechteck 50 x 90 zeichnen. */
    private fun segDigit(c: Canvas, segs: String, p: Paint) {
        val t = 9f
        fun hseg(x1: Float, x2: Float, y: Float) = Path().apply {
            moveTo(x1, y); lineTo(x1 + t / 2, y - t / 2); lineTo(x2 - t / 2, y - t / 2); lineTo(x2, y)
            lineTo(x2 - t / 2, y + t / 2); lineTo(x1 + t / 2, y + t / 2); close()
        }
        fun vseg(x: Float, y1: Float, y2: Float) = Path().apply {
            moveTo(x, y1); lineTo(x + t / 2, y1 + t / 2); lineTo(x + t / 2, y2 - t / 2); lineTo(x, y2)
            lineTo(x - t / 2, y2 - t / 2); lineTo(x - t / 2, y1 + t / 2); close()
        }
        val l = 8f; val r = 44f; val top = 6f; val mid = 45f; val bot = 84f
        if ('a' in segs) c.drawPath(hseg(l + 2, r - 2, top), p)
        if ('b' in segs) c.drawPath(vseg(r, top + 2, mid - 2), p)
        if ('c' in segs) c.drawPath(vseg(r, mid + 2, bot - 2), p)
        if ('d' in segs) c.drawPath(hseg(l + 2, r - 2, bot), p)
        if ('e' in segs) c.drawPath(vseg(l, mid + 2, bot - 2), p)
        if ('f' in segs) c.drawPath(vseg(l, top + 2, mid - 2), p)
        if ('g' in segs) c.drawPath(hseg(l + 2, r - 2, mid), p)
    }

    private val LCD = BFont("lcd", "0123456789:.-", 54, 90) { c, ch, col ->
        val p = fill(col)
        when (ch) {
            ':' -> {
                c.drawRect(22f, 26f, 32f, 36f, p)
                c.drawRect(22f, 56f, 32f, 66f, p)
            }
            '.' -> c.drawRect(22f, 76f, 32f, 86f, p)
            else -> segDigit(c, SEGMENTS[ch] ?: "", p)
        }
    }

    private fun drawBitmapText(c: Canvas, font: BFont, text: String, x: Float, yTop: Float, size: Float, color: Int, spacing: Float = 0f) {
        val s = size / font.h
        var cx = x
        text.forEach { ch ->
            if (font.chars.indexOf(ch) >= 0) {
                c.save()
                c.translate(cx, yTop)
                c.scale(s, s)
                font.draw(c, ch, color)
                c.restore()
            }
            cx += font.w * s + spacing
        }
    }

    // ----------------------------------------------------------- Bausteine

    /** Text, zentriert an (cx, cy). */
    private fun T(
        cx: Int, cy: Int, w: Int, size: Float, color: Int, template: String, params: List<String>, preview: String,
        weight: String = "NORMAL", aod: Boolean = false, align: String = "CENTER", font: FontStyle? = null,
        width: String = "NORMAL", italic: Boolean = false, bitmap: String? = null, outline: Int? = null,
        upper: Boolean = false, dx: Anim? = null, dy: Anim? = null, alpha: Anim? = null, aodOnly: Boolean = false,
    ): TxtEl {
        val h = (size * 1.35f).toInt()
        val x = when (align) {
            "START" -> cx
            "END" -> cx - w
            else -> cx - w / 2
        }
        return TxtEl(
            x, cy - h / 2, w, h, size, color, template, params, preview, align, weight, width, italic, font,
            bitmap, outline, upper, aod, dx, dy, alpha, aodOnly,
        )
    }

    private val STEPS = "STEP_COUNT" to "SHORT_TEXT"
    private val HEART = "HEART_RATE" to "SHORT_TEXT"
    private val BATTERY = "WATCH_BATTERY" to "RANGED_VALUE"
    private val SUN = "SUNRISE_SUNSET" to "SHORT_TEXT"
    private val DATE = "DAY_AND_DATE" to "SHORT_TEXT"
    private val UNREAD = "UNREAD_NOTIFICATION_COUNT" to "SHORT_TEXT"

    /** App-Feld, zentriert an (cx, cy). */
    private fun F(
        slot: Int, cx: Int, cy: Int, w: Int, size: Float, color: Int, provider: Pair<String, String>?, preview: String,
        align: String = "CENTER", weight: String = "NORMAL", font: FontStyle? = null,
    ): CompEl {
        val h = (size * 1.4f).toInt()
        val x = when (align) {
            "START" -> cx
            "END" -> cx - w
            else -> cx - w / 2
        }
        return CompEl(slot, x, cy - h / 2, w, h, provider, size, color, align, weight, font, preview)
    }

    private fun full(name: String, aod: Boolean = false, angle: Anim? = null, dx: Anim? = null, dy: Anim? = null, alpha: Anim? = null, draw: (Canvas) -> Unit) =
        ImgEl(name, 0, 0, S, S, aod, angle, dx, dy, alpha, draw)

    private fun ticks(c: Canvas, color: Int, r1: Float, r2: Float, big: Float, w1: Float = 1.6f, w2: Float = 3f, every: Int = 5) {
        for (i in 0 until 60) {
            if (i % every == 0) radial(c, i * 6f, big, r2, stroke(color, w2, false))
            else radial(c, i * 6f, r1, r2, stroke(a(color, 150), w1, false))
        }
    }

    private fun lineHand(color: Int, width: Float, len: Float, tail: Float = 0f): (Canvas) -> Unit = { c ->
        c.drawLine(HAND_W / 2f, C + tail, HAND_W / 2f, C - len, stroke(color, width))
    }

    private fun cap(color: Int, ring: Boolean, r: Float = 9f, inner: Int = Color.BLACK): ImgEl =
        ImgEl("cap", 205, 205, 40, 40, aod = true) { c ->
            if (ring) {
                c.drawCircle(20f, 20f, r, fill(inner))
                c.drawCircle(20f, 20f, r, stroke(color, 3.5f))
            } else {
                c.drawCircle(20f, 20f, r, fill(color))
            }
        }

    // ---------------------------------------------------------------- Stile

    fun clockType(d: Design): String = scene(d).clock

    fun scene(d: Design): Scene = when (d.style) {
        FaceStyle.LICHTKEIL -> lichtkeil(d)
        FaceStyle.SPEICHEN -> speichen(d)
        FaceStyle.RETRO -> retro(d)
        FaceStyle.AQUARELL -> aquarell(d)
        FaceStyle.TRIADE -> triade(d)
        FaceStyle.SCHALLPLATTE -> schallplatte(d)
        FaceStyle.WIRBEL -> wirbel(d)
        FaceStyle.SPIRALE -> spirale(d)
        FaceStyle.VIER_FELDER -> vierFelder(d)
        FaceStyle.UMRISS -> umriss(d)
        FaceStyle.LCD -> lcd(d)
        FaceStyle.RINGE -> ringe(d)
        FaceStyle.STREIFEN -> streifen(d)
        FaceStyle.ANZEIGETAFEL -> anzeigetafel(d)
        FaceStyle.TORTE -> torte(d)
        FaceStyle.GLEITEND -> gleitend(d)
        FaceStyle.PUNKTMATRIX -> punktmatrix(d)
        FaceStyle.DREHRINGE -> drehringe(d)
        FaceStyle.FINSTERNIS, FaceStyle.STANDARD -> finsternis(d)
    }

    private val black: (Canvas) -> Unit = { it.drawColor(Color.BLACK) }

    // 1 – riesige dünne Ziffern, rotierender Lichtkeil
    private fun lichtkeil(d: Design): Scene {
        val sec = secs(d)
        val bg: (Canvas) -> Unit = { c ->
            c.drawRect(0f, 0f, 450f, 450f, Paint().apply { shader = RadialGradient(C, C, C, d.bg1, d.bg2, Shader.TileMode.CLAMP) })
            for (i in 0..40) {
                val t = i / 40f
                radial(c, -55f + i * 2.75f, 196f, 212f, stroke(a(d.textColor, (40 + 215 * t).toInt()), 3f, false))
                radial(c, 125f + i * 2.75f, 196f, 212f, stroke(a(d.textColor, (255 - 215 * t).toInt()), 3f, false))
            }
        }
        val els = mutableListOf<El>()
        els += full("wedge", angle = Anim("$sec * 6", 192f)) { c ->
            c.clipPath(Path().apply { addCircle(C, C, 214f, Path.Direction.CW) })
            val box = RectF(C - 330f, C - 330f, C + 330f, C + 330f)
            for (i in 0 until 60) c.drawArc(box, -90f + i * 1.2f, 1.4f, true, fill(a(d.accent, (i * 4))))
        }
        els += T(225, 102, 300, 46f, d.textColor, "%s %s", listOf("[MONTH_S]", "[DAY]"), "Dez 15", weight = "LIGHT", upper = true)
        els += HourEl { is24 ->
            listOf(
                T(268, 228, 268, 200f, d.digitalColor, "%s", listOf(hour(is24)), "10", weight = "THIN", align = "END", aod = true),
            )
        }
        els += T(196, 228, 254, 200f, d.digitalColor, "%s", listOf("[MINUTE_Z]"), "08", weight = "THIN", align = "START", aod = true)
        els += T(225, 350, 330, 44f, d.textColor, "%s", listOf("[DAY_OF_WEEK_F]"), "DIENSTAG", weight = "LIGHT", upper = true)
        els += F(1, 225, 396, 160, 22f, d.textColor, null, "")
        return Scene(bg, black, els)
    }

    // 2 – Speichen, Stunde oben, Minute unten, vier Werte
    private fun speichen(d: Design): Scene {
        val sec = secs(d)
        val bg: (Canvas) -> Unit = { c ->
            c.drawColor(d.bg1)
            c.drawRect(0f, 0f, 450f, 450f, Paint().apply { shader = RadialGradient(C, C, C, d.bg2, d.bg1, Shader.TileMode.CLAMP) })
            for (i in 0 until 12) radial(c, i * 30f + 0f, 128f, 200f, stroke(a(d.textColor, 130), 2f, false))
            ticks(c, d.textColor, 204f, 213f, 200f, 1.5f, 2.5f)
            c.drawLine(28f, C, 422f, C, stroke(a(d.textColor, 230), 3f, false))
        }
        val els = mutableListOf<El>()
        els += full("marker", angle = Anim("$sec * 6", 192f)) { c ->
            c.drawRoundRect(RectF(C - 5f, 4f, C + 5f, 26f), 4f, 4f, fill(d.secondColor))
        }
        els += T(225, 92, 220, 30f, d.textColor, "%s %s", listOf("[MONTH_S]", "[DAY]"), "Dez 15")
        els += HourEl { is24 -> listOf(T(225, 158, 220, 120f, d.digitalColor, "%s", listOf(hour(is24)), "10", weight = "MEDIUM", aod = true)) }
        els += T(225, 296, 220, 120f, d.digitalColor, "%s", listOf("[MINUTE_Z]"), "08", weight = "MEDIUM", aod = true)
        els += F(1, 98, 196, 120, 24f, d.textColor, BATTERY, "86%")
        els += F(2, 352, 196, 120, 24f, d.textColor, SUN, "18:49")
        els += F(3, 98, 256, 120, 24f, d.textColor, STEPS, "6412")
        els += F(4, 352, 256, 120, 24f, d.textColor, HEART, "72")
        els += T(225, 368, 160, 26f, d.textColor, "%s", listOf("[DAY_OF_WEEK_S]"), "DI", upper = true)
        return Scene(bg, black, els)
    }

    // 3 – helles Blatt, ein Zeiger für die Stunde, roter Punkt für die Minute
    private fun retro(d: Design): Scene {
        val sec = secs(d)
        val bg: (Canvas) -> Unit = { c ->
            c.drawRect(0f, 0f, 450f, 450f, Paint().apply {
                shader = RadialGradient(C - 40f, C - 60f, 330f, d.bg1, mix(d.bg1, d.bg2, 0.5f), Shader.TileMode.CLAMP)
            })
        }
        val els = mutableListOf<El>()
        els += HourEl { is24 ->
            listOf(T(275, 140, 260, 46f, d.textColor, "%s:%s", listOf(hour(is24), "[MINUTE_Z]"), "10:08", bitmap = "dots", aod = true))
        }
        els += F(1, 240, 272, 190, 24f, d.textColor, STEPS, "1213", align = "START", font = FontStyle.MONO)
        els += F(2, 240, 312, 190, 24f, d.textColor, DATE, "15 Di", align = "START", font = FontStyle.MONO)
        els += F(3, 240, 352, 190, 24f, d.textColor, BATTERY, "63%", align = "START", font = FontStyle.MONO)
        els += full("minute_dot", aod = true, angle = Anim("([MINUTE] + $sec / 60) * 6", 51f)) { c ->
            c.drawCircle(C, 40f, 15f, fill(d.secondColor))
        }
        els += HandsEl(lineHand(d.handColor, 6f, 225f), null, null, d.motion)
        els += cap(d.handColor, ring = false, r = 15f)
        return Scene(bg, black, els, listOf(DOTS), clock = "ANALOG")
    }

    // 4 – Aquarell mit langsam fließenden Farben
    private fun aquarell(d: Design): Scene {
        val sec = secs(d)
        val cols = listOf(d.bg1, d.bg2, d.accent)
        fun blobs(c: Canvas, seed: Int, n: Int, maxA: Int) {
            val rnd = Random(seed)
            repeat(n) {
                val x = rnd.nextFloat() * 450f
                val y = rnd.nextFloat() * 450f
                val r = 50f + rnd.nextFloat() * 150f
                val col = cols[rnd.nextInt(cols.size)]
                c.drawCircle(x, y, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(x, y, r, intArrayOf(a(col, maxA), a(col, maxA / 2), a(col, 0)), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
                })
            }
        }
        val bg: (Canvas) -> Unit = { c ->
            c.drawColor(mix(d.bg2, Color.WHITE, 0.3f))
            blobs(c, 11, 70, 170)
            val rnd = Random(5)
            repeat(40) {
                val x = rnd.nextFloat() * 450f
                val y = rnd.nextFloat() * 450f
                c.drawLine(x, y, x + 30f, y + 70f, stroke(a(Color.WHITE, 40), 1.5f))
            }
        }
        val els = mutableListOf<El>()
        els += full("flow", angle = Anim("$sec * 1", 32f), alpha = Anim("170 + 60 * sin($sec * 0.105)", 200f)) { c -> blobs(c, 23, 30, 200) }
        els += full("dots", aod = true) { c ->
            for (i in 0 until 12) {
                val (x, y) = polar(210f, i * 30f)
                c.drawCircle(x, y, 5.5f, fill(d.handColor))
            }
        }
        els += T(300, 228, 120, 30f, d.textColor, "%s. %s", listOf("[DAY]", "[MONTH_S]"), "15. Dez", font = FontStyle.SERIF)
        els += F(1, 225, 330, 150, 24f, d.textColor, null, "", font = FontStyle.SERIF)
        els += HandsEl(lineHand(d.handColor, 5f, 105f), lineHand(d.handColor, 4f, 195f), lineHand(d.handColor, 2f, 210f, 30f), d.motion)
        els += cap(d.handColor, ring = true, r = 10f, inner = d.bg1)
        return Scene(bg, black, els, clock = "ANALOG")
    }

    // 5 – drei Flächen, die helle wandert langsam
    private fun triade(d: Design): Scene {
        val sec = secs(d)
        val dark = d.bg1
        val bg: (Canvas) -> Unit = { c -> c.drawColor(dark) }
        val els = mutableListOf<El>()
        els += full("light", angle = Anim("10 * sin($sec * 0.105)", 4f)) { c -> c.drawCircle(395f, 120f, 255f, fill(d.bg2)) }
        els += full("mid", angle = Anim("-6 * sin($sec * 0.07)", -2f)) { c -> c.drawCircle(330f, 500f, 250f, fill(d.accent)) }
        els += HourEl { is24 -> listOf(T(150, 160, 180, 110f, d.digitalColor, "%s", listOf(hour(is24)), "02", weight = "BOLD", aod = true)) }
        els += T(165, 268, 180, 110f, d.digitalColor, "%s", listOf("[MINUTE_Z]"), "27", weight = "BOLD", aod = true)
        els += T(266, 300, 60, 34f, d.digitalColor, "%s", listOf("[SECOND_Z]"), "44", weight = "BOLD")
        els += T(225, 372, 260, 30f, d.digitalColor, "%s, %s. %s", listOf("[DAY_OF_WEEK_S]", "[DAY]", "[MONTH_S]"), "Di, 15. Dez", weight = "MEDIUM")
        els += T(68, 208, 80, 30f, 0xFFFF5A5A.toInt(), "♥", emptyList(), "♥")
        els += F(1, 68, 246, 90, 28f, d.digitalColor, HEART, "97")
        els += T(68, 274, 80, 18f, d.digitalColor, "bpm", emptyList(), "bpm")
        els += F(2, 335, 112, 110, 28f, dark, BATTERY, "48%")
        els += F(3, 298, 214, 100, 28f, dark, SUN, "18:49")
        els += F(4, 385, 250, 90, 26f, dark, STEPS, "7513")
        return Scene(bg, black, els)
    }

    // 6 – drehende Schallplatte
    private fun schallplatte(d: Design): Scene {
        val sec = secs(d)
        val bg: (Canvas) -> Unit = { c ->
            c.drawColor(d.bg1)
            ticks(c, d.textColor, 207f, 212f, 198f, 1.5f, 3f)
            c.drawCircle(C, C, 192f, fill(0xFF0A0A0A.toInt()))
            val rnd = Random(3)
            var r = 80f
            while (r < 190f) {
                c.drawCircle(C, C, r, stroke(a(Color.WHITE, 10 + rnd.nextInt(22)), 1f))
                r += 2.3f
            }
            val box = RectF(C - 190f, C - 190f, C + 190f, C + 190f)
            for (k in listOf(20f, 200f)) {
                for (i in 0 until 30) c.drawArc(box, k + i, 1.2f, true, fill(a(Color.WHITE, (if (i < 15) i else 30 - i) * 2)))
            }
            c.drawCircle(C, C, 80f, fill(0xFF0A0A0A.toInt()))
        }
        val els = mutableListOf<El>()
        els += full("label", angle = Anim("$sec * 36", 72f)) { c ->
            c.drawCircle(C, C, 74f, fill(d.bg2))
            c.drawCircle(C, C, 60f, stroke(a(Color.BLACK, 40), 2f))
            c.drawArc(RectF(C - 48f, C - 48f, C + 48f, C + 48f), -150f, 120f, false, stroke(a(Color.BLACK, 70), 3f))
            c.drawArc(RectF(C - 38f, C - 38f, C + 38f, C + 38f), 30f, 80f, false, stroke(a(d.secondColor, 150), 3f))
            c.drawCircle(C, C, 7f, fill(d.secondColor))
        }
        els += HourEl { is24 ->
            listOf(T(94, 228, 120, 32f, d.textColor, "%s:%s", listOf(hour(is24), "[MINUTE_Z]"), "12:32", font = FontStyle.MONO, aod = true))
        }
        els += T(356, 228, 120, 32f, d.textColor, "%s %s", listOf("[DAY_OF_WEEK_S]", "[DAY]"), "DI 15", font = FontStyle.MONO, upper = true)
        els += F(1, 225, 118, 130, 28f, d.textColor, BATTERY, "86%")
        els += F(2, 225, 340, 140, 28f, d.textColor, STEPS, "6412")
        els += HandsEl(lineHand(d.handColor, 5f, 118f, 14f), lineHand(d.handColor, 5f, 172f, 14f), lineHand(d.secondColor, 2f, 190f, 40f), d.motion)
        return Scene(bg, black, els, clock = "ANALOG")
    }

    // 7 – verwischte, kreisende Zahlen
    private fun wirbel(d: Design): Scene {
        val sec = secs(d)
        val bg: (Canvas) -> Unit = { c ->
            c.drawRect(0f, 0f, 450f, 450f, Paint().apply { shader = RadialGradient(C, C, C, d.bg1, d.bg2, Shader.TileMode.CLAMP) })
            c.drawCircle(C, C, 150f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(C, C, 150f, intArrayOf(Color.BLACK, Color.BLACK, a(Color.BLACK, 0)), floatArrayOf(0f, 0.7f, 1f), Shader.TileMode.CLAMP)
            })
        }
        val els = mutableListOf<El>()
        els += full("ring", angle = Anim("$sec * 6", 192f)) { c ->
            for (h in 1..12) {
                for (k in 8 downTo 0) {
                    c.save()
                    c.rotate(h * 30f - k * 1.6f, C, C)
                    label(c, h.toString(), C, 46f, 58f, a(d.textColor, if (k == 0) 230 else 28), "BLACK")
                    c.restore()
                }
            }
        }
        els += T(225, 150, 200, 26f, d.textColor, "%s %s", listOf("[DAY_OF_WEEK_S]", "[DAY]"), "Di 15")
        els += F(1, 225, 300, 150, 24f, d.textColor, null, "")
        fun tipHand(len: Float, w: Float): (Canvas) -> Unit = { c ->
            c.drawLine(HAND_W / 2f, C + 20f, HAND_W / 2f, C - len * 0.62f, stroke(0xFF3A3A3A.toInt(), w))
            c.drawLine(HAND_W / 2f, C - len * 0.62f, HAND_W / 2f, C - len, stroke(d.handColor, w))
        }
        els += HandsEl(tipHand(110f, 10f), tipHand(185f, 8f), null, d.motion)
        els += cap(0xFF3A3A3A.toInt(), ring = false, r = 8f)
        return Scene(bg, black, els, clock = "ANALOG")
    }

    // 8 – Zifferblatt im Zifferblatt, Ringe drehen gegeneinander
    private fun spirale(d: Design): Scene {
        val sec = secs(d)
        fun ring(c: Canvas, r: Float, size: Float, line: Float) {
            for (h in 1..12) {
                c.save()
                c.rotate(h * 30f, C, C)
                label(c, h.toString(), C, C - r, size, d.textColor)
                c.restore()
            }
            if (line > 0) c.drawCircle(C, C, line, stroke(a(d.textColor, 200), 2f))
        }
        val bg: (Canvas) -> Unit = { c ->
            c.drawRect(0f, 0f, 450f, 450f, Paint().apply { shader = RadialGradient(C, C, C, d.bg2, d.bg1, Shader.TileMode.CLAMP) })
            ring(c, 188f, 64f, 150f)
        }
        val els = mutableListOf<El>()
        els += full("ring1", angle = Anim("-($sec) * 1", -32f)) { c -> ring(c, 122f, 42f, 96f) }
        els += full("ring2", angle = Anim("$sec * 2", 64f)) { c -> ring(c, 76f, 26f, 60f) }
        els += full("ring3", angle = Anim("-($sec) * 4", -128f)) { c -> ring(c, 46f, 15f, 0f) }
        els += F(1, 225, 292, 110, 18f, d.handColor, null, "")
        els += full("vignette") { c ->
            c.drawCircle(C, C, 70f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(C, C, 70f, intArrayOf(Color.BLACK, a(Color.BLACK, 120), a(Color.BLACK, 0)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
            })
        }
        val second: (Canvas) -> Unit = { c ->
            c.drawLine(HAND_W / 2f, C + 25f, HAND_W / 2f, C - 160f, stroke(d.handColor, 2f))
            c.drawCircle(HAND_W / 2f, C - 140f, 6f, fill(d.handColor))
        }
        els += HandsEl(lineHand(d.handColor, 7f, 110f), lineHand(d.handColor, 5f, 175f), second, d.motion)
        els += cap(d.handColor, ring = true, r = 10f, inner = d.bg1)
        return Scene(bg, black, els, clock = "ANALOG")
    }

    // 9 – Wochentag, große Zeit, vier Werte und ein App-Feld
    private fun vierFelder(d: Design): Scene {
        val sec = secs(d)
        val bg: (Canvas) -> Unit = { c ->
            c.drawRect(0f, 0f, 450f, 450f, Paint().apply { shader = RadialGradient(C, 60f, 380f, d.bg2, d.bg1, Shader.TileMode.CLAMP) })
        }
        val els = mutableListOf<El>()
        els += T(225, 82, 330, 44f, d.accent, "%s", listOf("[DAY_OF_WEEK_F]"), "DIENSTAG", weight = "BOLD", upper = true)
        els += T(225, 125, 240, 30f, d.textColor, "%s. %s", listOf("[DAY]", "[MONTH_S]"), "15. Dez")
        els += HourEl { is24 -> listOf(T(212, 220, 200, 140f, d.digitalColor, "%s", listOf(hour(is24)), "16", weight = "MEDIUM", aod = true)) }
        els += T(212, 330, 200, 120f, d.secondColor, "%s", listOf("[MINUTE_Z]"), "15", weight = "MEDIUM", aod = true)
        els += ImgEl("pulse_dot", 52, 196, 18, 18, alpha = Anim("140 + 115 * sin($sec * 3.14)", 255f)) { c -> c.drawCircle(9f, 9f, 8f, fill(0xFFFF8A3D.toInt())) }
        els += T(102, 188, 100, 18f, a(d.textColor, 170), "Schritte", emptyList(), "Schritte")
        els += F(1, 102, 216, 110, 26f, d.textColor, STEPS, "3412")
        els += T(108, 292, 80, 30f, 0xFFFF4D4D.toInt(), "♥", emptyList(), "♥")
        els += F(2, 108, 326, 90, 26f, d.textColor, HEART, "55")
        els += SlotEl(SlotPos.RIGHT)
        els += T(350, 300, 80, 18f, a(d.textColor, 170), "Neu", emptyList(), "Neu")
        els += F(3, 350, 328, 90, 26f, d.textColor, UNREAD, "1")
        return Scene(bg, black, els)
    }

    // 10 – Stunde als Umriss, Minute fett und kursiv
    private fun umriss(d: Design): Scene {
        val sec = secs(d)
        val bg: (Canvas) -> Unit = { c ->
            c.drawColor(d.bg1)
            var y = 10f
            while (y < 450f) {
                var x = 10f
                while (x < 450f) {
                    c.drawCircle(x, y, 1.3f, fill(a(d.textColor, 40)))
                    x += 22f
                }
                y += 22f
            }
            ticks(c, d.textColor, 205f, 212f, 198f, 1.4f, 2.4f)
        }
        val els = mutableListOf<El>()
        els += full("marker", angle = Anim("$sec * 6", 192f)) { c ->
            c.drawRoundRect(RectF(C - 16f, 2f, C + 16f, 12f), 4f, 4f, fill(d.secondColor))
        }
        els += HourEl { is24 ->
            listOf(
                T(178, 158, 260, 210f, 0x00000000, "%s", listOf(hour(is24)), "10", weight = "BOLD", width = "CONDENSED",
                    italic = true, outline = d.textColor, aod = true),
            )
        }
        els += T(262, 302, 280, 230f, d.digitalColor, "%s", listOf("[MINUTE_Z]"), "08", weight = "BLACK", width = "CONDENSED", italic = true, aod = true)
        els += T(335, 155, 90, 34f, d.textColor, "%s", listOf("[DAY]"), "15")
        els += T(335, 190, 90, 22f, d.textColor, "%s", listOf("[MONTH_S]"), "Dez")
        els += F(1, 130, 320, 120, 30f, d.textColor, BATTERY, "86%")
        return Scene(bg, black, els)
    }

    // 11 – LCD-Anzeigen mit Zeigerinstrumenten
    private fun lcd(d: Design): Scene {
        val lcdBg = d.bg2
        val ink = d.textColor
        val gauges = listOf(150f to 162f, 300f to 162f)
        val bg: (Canvas) -> Unit = { c ->
            c.drawRect(0f, 0f, 450f, 450f, Paint().apply { shader = RadialGradient(C, C, C, mix(d.bg1, Color.WHITE, 0.08f), d.bg1, Shader.TileMode.CLAMP) })
            c.drawCircle(C, C, 213f, stroke(d.accent, 3f))
            fun panel(l: Float, t: Float, r: Float, b: Float) {
                c.drawRoundRect(RectF(l - 3, t - 3, r + 3, b + 3), 12f, 12f, fill(a(d.accent, 200)))
                c.drawRoundRect(RectF(l, t, r, b), 10f, 10f, fill(lcdBg))
            }
            gauges.forEach { (gx, gy) ->
                panel(gx - 56, gy - 56, gx + 56, gy + 56)
                for (i in 0..24) {
                    val ang = -120f + i * 10f
                    val (x1, y1) = polar(if (i % 4 == 0) 34f else 39f, ang, gx, gy)
                    val (x2, y2) = polar(46f, ang, gx, gy)
                    c.drawLine(x1, y1, x2, y2, stroke(a(ink, 200), if (i % 4 == 0) 2f else 1f, false))
                }
                label(c, "0", gx - 26, gy + 22, 12f, ink)
                label(c, "50", gx, gy - 24, 12f, ink)
                label(c, "100", gx + 26, gy + 22, 12f, ink)
            }
            label(c, "SCHRITTE %", gauges[0].first, gauges[0].second + 38, 10f, ink, "BOLD")
            label(c, "AKKU %", gauges[1].first, gauges[1].second + 38, 10f, ink, "BOLD")
            panel(78f, 252f, 220f, 334f)
            panel(230f, 252f, 372f, 334f)
            panel(160f, 358f, 290f, 412f)
            label(c, "— ZEIT —", 149f, 240f, 13f, d.accent, "BOLD")
            label(c, "— WERTE —", 301f, 240f, 13f, d.accent, "BOLD")
            label(c, "— DATUM —", 225f, 346f, 13f, d.accent, "BOLD")
            drawBitmapText(c, LCD, "88:88", 88f, 260f, 40f, a(ink, 22))
        }
        val els = mutableListOf<El>()
        listOf("[STEP_PERCENT]", "[BATTERY_PERCENT]").forEachIndexed { i, src ->
            val (gx, gy) = gauges[i]
            els += ImgEl("needle$i", (gx - 50).toInt(), (gy - 50).toInt(), 100, 100,
                angle = Anim("-120 + clamp($src, 0, 100) * 2.4", if (i == 0) 30f else 75f)) { c ->
                c.drawLine(50f, 54f, 50f, 12f, stroke(ink, 3f))
                c.drawCircle(50f, 50f, 5f, fill(ink))
            }
        }
        els += HourEl { is24 ->
            listOf(T(149, 281, 130, 40f, ink, "%s:%s", listOf(hour(is24), "[MINUTE_Z]"), "20:25", bitmap = "lcd", aod = true))
        }
        els += T(112, 318, 50, 22f, ink, "%s", listOf("[DAY]"), "15", bitmap = "lcd")
        els += T(180, 318, 70, 22f, ink, "%s", listOf("[SECOND_Z]"), "16", bitmap = "lcd")
        els += F(1, 238, 268, 130, 18f, ink, STEPS, "3245", align = "START", font = FontStyle.MONO)
        els += F(2, 238, 293, 130, 18f, ink, HEART, "85", align = "START", font = FontStyle.MONO)
        els += F(3, 238, 318, 130, 18f, ink, BATTERY, "86%", align = "START", font = FontStyle.MONO)
        els += T(225, 372, 120, 20f, ink, "%s.%s.", listOf("[DAY_Z]", "[MONTH_Z]"), "15.12.", font = FontStyle.MONO)
        els += T(225, 397, 120, 16f, ink, "%s", listOf("[DAY_OF_WEEK_F]"), "DIENSTAG", upper = true, weight = "BOLD")
        return Scene(bg, black, els, listOf(LCD))
    }

    // 12 – konzentrische Ringe für Minute und Sekunde
    private fun ringe(d: Design): Scene {
        val sec = secs(d)
        val bg: (Canvas) -> Unit = { c ->
            c.drawRect(0f, 0f, 450f, 450f, Paint().apply { shader = RadialGradient(C, C, C, d.bg2, d.bg1, Shader.TileMode.CLAMP) })
            c.drawCircle(C, C, 204f, stroke(d.secondColor, 22f, false))
            c.drawCircle(C, C, 180f, stroke(a(d.accent, 45), 9f))
            c.drawCircle(C, C, 162f, stroke(a(d.handColor, 45), 9f))
            c.drawRoundRect(RectF(190f, 140f, 260f, 146f), 3f, 3f, fill(a(d.handColor, 60)))
        }
        val els = mutableListOf<El>()
        els += ArcEl(225, 225, 360, 0f, Anim("([MINUTE] + $sec / 60) * 6", 51f), d.accent, 9f)
        els += ArcEl(225, 225, 324, 0f, Anim("$sec * 6", 192f), d.handColor, 9f)
        els += T(225, 120, 120, 26f, d.textColor, "%s%s", listOf("[BATTERY_PERCENT]", PCT), "86%")
        els += RectEl(190, 140, 70, 6, d.handColor, Anim("clamp([BATTERY_PERCENT], 0, 100) * 0.7", 60f))
        els += HourEl { is24 -> listOf(T(262, 228, 200, 130f, d.digitalColor, "%s", listOf(hour(is24)), "10", weight = "THIN", align = "END", aod = true)) }
        els += T(266, 200, 120, 64f, d.digitalColor, "%s", listOf("[MINUTE_Z]"), "08", weight = "LIGHT", align = "START", aod = true)
        els += T(268, 250, 100, 30f, d.digitalColor, "%s", listOf("[SECOND_Z]"), "32", weight = "LIGHT", align = "START")
        els += T(225, 305, 260, 30f, d.textColor, "%s %s. %s", listOf("[DAY_OF_WEEK_S]", "[DAY]", "[MONTH_S]"), "Di 15. Dez")
        els += F(1, 225, 345, 160, 22f, d.textColor, null, "")
        return Scene(bg, black, els)
    }

    // 13 – senkrechte Streifen, jede Ziffer in ihrem Streifen, Streifen wiegen sich
    private fun streifen(d: Design): Scene {
        val sec = secs(d)
        val colors = listOf(d.textColor, d.accent, d.bg1, d.handColor)
        val tops = listOf(150f, 0f, 0f, 120f)
        val bottoms = listOf(450f, 430f, 450f, 380f)
        val bg: (Canvas) -> Unit = { c -> c.drawColor(d.bg2) }
        val els = mutableListOf<El>()
        for (i in 0 until 4) {
            val anim = Anim("12 * sin($sec * 0.21 + ${i * 1.3})", (12 * sin(32 * 0.21 + i * 1.3)).toFloat())
            els += ImgEl("stripe$i", i * 112, -15, 114, 480, dy = anim) { c ->
                c.drawRoundRect(RectF(1f, tops[i], 113f, bottoms[i] + 30f), 56f, 56f, fill(colors[i]))
            }
        }
        val xs = listOf(57, 169, 281, 393)
        els += HourEl { is24 ->
            (0..1).map { k ->
                listOf(
                    T(xs[k], 228, 112, 190f, contrast(colors[k]), "%s", listOf("subText(${hour(is24)}, $k, ${k + 1})"), "10"[k].toString(),
                        weight = "BLACK", width = "CONDENSED",
                        dy = Anim("12 * sin($sec * 0.21 + ${k * 1.3})", (12 * sin(32 * 0.21 + k * 1.3)).toFloat())),
                    T(xs[k], 228, 112, 190f, Color.WHITE, "%s", listOf("subText(${hour(is24)}, $k, ${k + 1})"), "10"[k].toString(),
                        weight = "BLACK", width = "CONDENSED", aodOnly = true),
                )
            }.flatten()
        }
        for (k in 0..1) {
            val i = k + 2
            els += T(xs[i], 228, 112, 190f, contrast(colors[i]), "%s", listOf("subText([MINUTE_Z], $k, ${k + 1})"), "08"[k].toString(),
                weight = "BLACK", width = "CONDENSED",
                dy = Anim("12 * sin($sec * 0.21 + ${i * 1.3})", (12 * sin(32 * 0.21 + i * 1.3)).toFloat()))
            els += T(xs[i], 228, 112, 190f, Color.WHITE, "%s", listOf("subText([MINUTE_Z], $k, ${k + 1})"), "08"[k].toString(),
                weight = "BLACK", width = "CONDENSED", aodOnly = true)
        }
        els += T(169, 92, 110, 34f, contrast(colors[1]), "%s°", listOf("[WEATHER.TEMPERATURE]"), "4°", weight = "BOLD", width = "CONDENSED")
        els += F(1, 62, 112, 90, 22f, contrast(d.bg2), null, "", weight = "BOLD")
        els += T(281, 80, 112, 30f, contrast(colors[2]), "%s %s", listOf("[DAY]", "[MONTH_S]"), "15 DEZ", weight = "BOLD", width = "CONDENSED", upper = true)
        els += T(281, 112, 112, 24f, contrast(colors[2]), "%s", listOf("[DAY_OF_WEEK_S]"), "DI", weight = "BOLD", upper = true)
        els += ArcEl(281, 368, 70, 0f, Anim("clamp([BATTERY_PERCENT], 0, 100) * 3.6", 310f), contrast(colors[2]), 6f)
        els += T(281, 370, 70, 18f, contrast(colors[2]), "%s%s", listOf("[BATTERY_PERCENT]", PCT), "86%", weight = "BOLD")
        return Scene(bg, black, els)
    }

    // 14 – grüne Anzeigetafel mit Kacheln
    private fun anzeigetafel(d: Design): Scene {
        val sec = secs(d)
        val g = d.accent
        data class P(val l: Float, val t: Float, val r: Float, val b: Float, val label: String)
        val panels = listOf(
            P(72f, 105f, 152f, 150f, "AKKU"), P(162f, 105f, 288f, 150f, "DATUM"), P(298f, 105f, 378f, 150f, "NEU"),
            P(52f, 205f, 112f, 252f, "MONAT"), P(120f, 200f, 312f, 257f, "STUNDE : MINUTE"), P(320f, 205f, 382f, 252f, "SEK"),
            P(72f, 305f, 152f, 350f, "TEMP °C"), P(162f, 305f, 288f, 350f, "SCHRITTE"), P(298f, 305f, 378f, 350f, "PULS"),
        )
        val bg: (Canvas) -> Unit = { c ->
            c.drawColor(d.bg1)
            c.drawCircle(C, C, 230f, Paint().apply { shader = RadialGradient(C, C, 230f, a(g, 40), a(g, 0), Shader.TileMode.CLAMP) })
            panels.forEach { p ->
                c.drawRoundRect(RectF(p.l, p.t, p.r, p.b), 6f, 6f, fill(mix(d.bg1, g, 0.06f)))
                c.drawRoundRect(RectF(p.l, p.t, p.r, p.b), 6f, 6f, stroke(a(g, 90), 1.5f))
                label(c, p.label, (p.l + p.r) / 2f, p.t - 11f, 11f, a(g, 170), "BOLD")
            }
            label(c, "ANZEIGETAFEL", C, 272f, 10f, a(g, 120), "BOLD")
        }
        val els = mutableListOf<El>()
        els += ImgEl("glow", 110, 190, 212, 77, alpha = Anim("90 + 60 * sin($sec * 3.14)", 140f)) { c ->
            c.drawRoundRect(RectF(4f, 4f, 208f, 73f), 10f, 10f, stroke(a(g, 160), 4f))
        }
        els += T(112, 128, 76, 30f, g, "%s", listOf("[BATTERY_PERCENT]"), "86", bitmap = "lcd")
        els += T(225, 128, 120, 30f, g, "%s.%s", listOf("[DAY_Z]", "[MONTH_Z]"), "15.12", bitmap = "lcd")
        els += F(1, 338, 128, 78, 24f, g, UNREAD, "15", weight = "BOLD")
        els += T(82, 229, 60, 20f, g, "%s", listOf("[MONTH_S]"), "DEZ", weight = "BOLD", upper = true)
        els += HourEl { is24 -> listOf(T(216, 229, 186, 46f, g, "%s:%s", listOf(hour(is24), "[MINUTE_Z]"), "08:06", bitmap = "lcd", aod = true)) }
        els += T(351, 229, 60, 34f, g, "%s", listOf("[SECOND_Z]"), "45", bitmap = "lcd")
        els += T(112, 328, 76, 30f, g, "%s", listOf("[WEATHER.TEMPERATURE]"), "28", bitmap = "lcd")
        els += T(225, 328, 120, 30f, g, "%s", listOf("[STEP_COUNT]"), "7099", bitmap = "lcd")
        els += T(338, 328, 76, 30f, g, "%s", listOf("[HEART_RATE]"), "115", bitmap = "lcd")
        return Scene(bg, black, els, listOf(LCD))
    }

    // 15 – Tortenstück zeigt die Minuten
    private fun torte(d: Design): Scene {
        val sec = secs(d)
        val bg: (Canvas) -> Unit = { c ->
            c.drawColor(d.bg1)
            ticks(c, d.accent, 202f, 210f, 190f, 1.4f, 3f)
        }
        val els = mutableListOf<El>()
        els += ArcEl(225, 225, 316, 0f, Anim("([MINUTE] + $sec / 60) * 6", 51f), d.accent, 112f, round = false)
        els += F(1, 225, 150, 120, 24f, d.textColor, BATTERY, "86%")
        els += HourEl { is24 -> listOf(T(200, 228, 200, 140f, d.digitalColor, "%s", listOf(hour(is24)), "10", weight = "BOLD", aod = true)) }
        els += T(322, 228, 60, 22f, d.textColor, "%s", listOf("[DAY_OF_WEEK_S]"), "DI", upper = true)
        els += T(380, 228, 70, 40f, d.digitalColor, "%s", listOf("[DAY]"), "21")
        els += T(225, 318, 120, 16f, a(d.textColor, 180), "Schritte", emptyList(), "Schritte")
        els += F(2, 225, 346, 150, 32f, d.digitalColor, STEPS, "0")
        els += HandsEl(null, null, lineHand(d.secondColor, 2.5f, 205f), d.motion)
        return Scene(bg, { c -> c.drawColor(Color.BLACK); ticks(c, a(d.accent, 150), 202f, 210f, 190f, 1.4f, 3f) }, els, clock = "ANALOG")
    }

    // 16 – Ziffernreihen, die beim Wechsel weitergleiten
    private fun gleitend(d: Design): Scene {
        val bg: (Canvas) -> Unit = { c ->
            c.drawColor(d.bg1)
            c.drawCircle(C, 190f, 130f, Paint().apply { shader = RadialGradient(C, 190f, 130f, a(d.accent, 70), a(d.accent, 0), Shader.TileMode.CLAMP) })
            c.drawRect(120f, 362f, 330f, 365f, Paint().apply {
                shader = LinearGradient(120f, 0f, 330f, 0f, intArrayOf(a(d.accent, 0), d.accent, a(d.accent, 0)), null, Shader.TileMode.CLAMP)
            })
        }
        val sizesH = listOf(22f, 30f, 44f, 112f)
        val sizesM = listOf(22f, 28f, 36f, 66f)
        val alphas = listOf(50, 100, 170, 255)
        val minSlide = if (d.motion) "([SECOND] == 59 ? -[MILLISECOND] * 0.05 : 0)" else null
        val hourSlide = if (d.motion) "([MINUTE] == 59 ? ([SECOND] == 59 ? -[MILLISECOND] * 0.07 : 0) : 0)" else null
        val hourOffs = listOf(0, 98, 150, 192)
        val minOffs = listOf(0, 68, 112, 148)
        fun pad(v: String) = listOf("($v) &lt; 10 ? &quot;0&quot; : &quot;&quot;", v)
        fun row(cy: Int, offs: List<Int>, sizes: List<Float>, slide: String?, expr: (Int) -> String, previewVal: (Int) -> String, padded: Boolean, aodCenter: Boolean): List<El> =
            (-3..3).map { k ->
                val spacing = 70
                val off = offs[kotlin.math.abs(k)] * (if (k < 0) -1 else 1)
                val idx = 3 - kotlin.math.abs(k)
                val center = k == 0
                val color = if (center) d.accent else a(d.textColor, alphas[idx])
                val p = if (padded) pad(expr(k)) else listOf("&quot;&quot;", expr(k))
                T(225 + off, cy, spacing + 40, sizes[idx], color, "%s%s", p, previewVal(k),
                    weight = if (center) "BOLD" else "MEDIUM", aod = center && aodCenter,
                    dx = slide?.let { Anim(it, 0f) })
            }
        val els = mutableListOf<El>()
        els += T(225, 108, 120, 22f, d.accent, "%s", listOf("[SECOND_Z]"), "32", weight = "BOLD")
        els += HourEl { is24 ->
            if (is24) row(185, hourOffs, sizesH, hourSlide, { k -> "([HOUR_0_23] + $k + 24) % 24" }, { k -> "%02d".format((13 + k + 24) % 24) }, true, true)
            else row(185, hourOffs, sizesH, hourSlide, { k -> "(([HOUR_1_12] + $k + 11) % 12) + 1" }, { k -> "%02d".format(((1 + k + 11) % 12) + 1) }, true, true)
        }
        els += row(272, minOffs, sizesM, minSlide, { k -> "([MINUTE] + $k + 60) % 60" }, { k -> "%02d".format((37 + k + 60) % 60) }, true, true)
        els += T(225, 340, 260, 28f, d.textColor, "%s %s. %s", listOf("[DAY_OF_WEEK_S]", "[DAY]", "[MONTH_S]"), "DO 10. SEPT", weight = "BOLD", upper = true)
        els += F(1, 225, 392, 160, 22f, d.textColor, null, "")
        return Scene(bg, black, els)
    }

    // 17 – Ziffern aus Punkten
    private fun punktmatrix(d: Design): Scene {
        val sec = secs(d)
        val dotsBg: (Canvas) -> Unit = { c ->
            for (i in 0 until 12) {
                val (x, y) = polar(192f, i * 30f)
                c.drawCircle(x, y, 7f, fill(a(d.textColor, 70)))
            }
        }
        val bg: (Canvas) -> Unit = { c -> c.drawColor(d.bg1); dotsBg(c) }
        val els = mutableListOf<El>()
        els += full("sec_dot", angle = Anim("$sec * 6", 192f)) { c -> c.drawCircle(C, 33f, 8f, fill(d.accent)) }
        els += HourEl { is24 -> listOf(T(225, 165, 240, 110f, d.digitalColor, "%s", listOf(hour(is24)), "03", bitmap = "dots", aod = true)) }
        els += T(225, 292, 240, 110f, d.digitalColor, "%s", listOf("[MINUTE_Z]"), "30", bitmap = "dots", aod = true)
        els += T(358, 228, 70, 34f, a(d.textColor, 200), "%s", listOf("[SECOND_Z]"), "32", bitmap = "dots")
        els += T(225, 380, 120, 26f, a(d.textColor, 200), "%s", listOf("[DAY]"), "15", bitmap = "dots")
        els += F(1, 92, 228, 90, 22f, d.textColor, null, "")
        return Scene(bg, { c -> c.drawColor(Color.BLACK); dotsBg(c) }, els, listOf(DOTS))
    }

    // 18 – Licht und Schatten folgen dem Minutenzeiger
    private fun finsternis(d: Design): Scene {
        val sec = secs(d)
        val bg: (Canvas) -> Unit = { c ->
            c.drawRect(0f, 0f, 450f, 450f, Paint().apply { shader = SweepGradient(C, C, intArrayOf(d.bg1, mix(d.bg1, Color.WHITE, 0.25f), d.bg1), null) })
        }
        val els = mutableListOf<El>()
        els += full("light", angle = Anim("([MINUTE] + $sec / 60) * 6", 51f)) { c ->
            c.drawArc(RectF(-120f, -120f, 570f, 570f), -90f, 180f, true, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = SweepGradient(C, C, intArrayOf(mix(d.bg2, Color.WHITE, 0.2f), d.bg2, mix(d.bg2, Color.BLACK, 0.15f), d.bg2), null)
            })
        }
        els += full("numbers", aod = true) { c ->
            for (h in 1..12) {
                val (x, y) = polar(150f, h * 30f)
                label(c, h.toString(), x, y, 30f, d.textColor)
            }
        }
        els += F(1, 225, 300, 130, 22f, d.textColor, null, "")
        els += HandsEl(lineHand(d.handColor, 5f, 55f), lineHand(d.secondColor, 4f, 210f, 0f), null, d.motion)
        els += cap(d.handColor, ring = true, r = 9f, inner = d.secondColor)
        return Scene(bg, black, els, clock = "ANALOG")
    }

    // 19 – drei drehende Zahlenringe; die aktuelle Zeit steht rechts im markierten Fenster
    private fun drehringe(d: Design): Scene {
        val sec = secs(d)
        val rH = 72f
        val rM = 132f
        val rS = 188f
        val bandTop = 209f
        val bandBottom = 241f
        /** Zahlenring: Zahl n steht im Bild bei n * (360 / count) Grad und ist so gedreht,
         *  dass sie aufrecht und waagerecht steht, sobald sie rechts (90°) ankommt. */
        fun ring(c: Canvas, r: Float, count: Int, first: Int, size: Float, color: Int, pad: Boolean) {
            val step = 360f / count
            for (i in 0 until count) {
                val n = first + i
                val ang = n * step
                val (x, y) = polar(r, ang)
                c.save()
                c.rotate(ang - 90f, x, y)
                val p = paintFor(size, color, "MEDIUM", "NORMAL", false, null)
                p.textAlign = Paint.Align.CENTER
                c.drawText(if (pad) "%02d".format(n % count) else n.toString(), x, y - (p.descent() + p.ascent()) / 2f, p)
                c.restore()
            }
        }
        val bg: (Canvas) -> Unit = { c ->
            c.drawRect(0f, 0f, 450f, 450f, Paint().apply { shader = RadialGradient(C, C, C, d.bg2, d.bg1, Shader.TileMode.CLAMP) })
            listOf(102f, 162f, 214f).forEach { c.drawCircle(C, C, it, stroke(a(d.textColor, 45), 1.5f)) }
        }
        // Wechsel: Stunde und Minute rücken in der letzten Sekunde weich weiter
        val minStep = if (d.motion) "([SECOND] == 59 ? [MILLISECOND] * 0.001 : 0)" else "0"
        val hourStep = if (d.motion) "([MINUTE] == 59 ? ([SECOND] == 59 ? [MILLISECOND] * 0.001 : 0) : 0)" else "0"
        val els = mutableListOf<El>()
        els += full("ring_s", angle = Anim("90 - $sec * 6", 90f - 32f * 6f)) { c -> ring(c, rS, 60, 0, 15f, d.secondColor, true) }
        els += full("ring_m", angle = Anim("90 - ([MINUTE] + $minStep) * 6", 90f - 8f * 6f)) { c -> ring(c, rM, 60, 0, 11.5f, d.textColor, true) }
        els += full("ring_h", angle = Anim("90 - ([HOUR_1_12] + $hourStep) * 30", 90f - 10f * 30f)) { c -> ring(c, rH, 12, 1, 24f, d.digitalColor, false) }
        // Ablesefenster mit hervorgehobener aktueller Zeit
        els += full("window", aod = true) { c ->
            c.drawRoundRect(RectF(C + 40f, bandTop, 446f, bandBottom), 16f, 16f, fill(a(d.accent, 60)))
            c.drawRoundRect(RectF(C + 40f, bandTop, 446f, bandBottom), 16f, 16f, stroke(d.accent, 2f))
            listOf(rH, rM).forEach { r -> c.drawRoundRect(RectF(C + r - 21f, bandTop + 3f, C + r + 21f, bandBottom - 3f), 12f, 12f, fill(d.bg1)) }
            c.drawCircle(C + 30f, C, 5f, fill(d.accent))
        }
        els += ImgEl("window_s", (C + rS - 22f).toInt(), (bandTop + 2f).toInt(), 44, 28) { c ->
            c.drawRoundRect(RectF(1f, 1f, 43f, 27f), 12f, 12f, fill(d.bg1))
        }
        els += HourEl { is24 ->
            listOf(T((C + rH).toInt(), 225, 44, 26f, d.accent, "%s", listOf(if (is24) "[HOUR_0_23]" else "[HOUR_1_12]"), "10", weight = "BOLD", aod = true))
        }
        els += T((C + rM).toInt(), 225, 44, 24f, d.accent, "%s", listOf("[MINUTE_Z]"), "08", weight = "BOLD", aod = true)
        els += T((C + rS).toInt(), 225, 44, 24f, d.accent, "%s", listOf("[SECOND_Z]"), "32", weight = "BOLD")
        // App-Felder in der Mitte
        els += F(1, 225, 204, 72, 15f, d.textColor, DATE, "Di 15")
        els += F(2, 225, 246, 72, 15f, d.textColor, BATTERY, "82%")
        return Scene(bg, black, els)
    }

    // --------------------------------------------------------- Ausgabe WFF

    private fun flatten(els: List<El>, is24: Boolean): List<El> = els.flatMap { if (it is HourEl) flatten(it.build(is24), is24) else listOf(it) }

    /** Bilder, die das Dokument verwendet (ohne Endung). */
    fun imageNames(d: Design): List<String> {
        val sc = scene(d)
        val out = mutableListOf("preview", "bg", "bg_aod")
        flatten(sc.els, false).forEach { el ->
            when (el) {
                is ImgEl -> out += "img_" + el.name
                is HandsEl -> {
                    if (el.hour != null) out += "hand_h"
                    if (el.minute != null) out += "hand_m"
                    if (el.second != null) out += "hand_s"
                }
                else -> Unit
            }
        }
        sc.fonts.forEach { f -> f.chars.indices.forEach { out += "bf_${f.name}_$it" } }
        return out.distinct()
    }

    fun packageImages(d: Design): Map<String, ByteArray> {
        val sc = scene(d)
        val out = LinkedHashMap<String, ByteArray>()
        fun put(name: String, b: Bitmap) {
            out[name] = FaceRenderer.png(b)
            b.recycle()
        }
        put("preview", preview(d, false, S))
        put("bg", bitmap(S, S, sc.bg))
        put("bg_aod", bitmap(S, S, sc.bgAod))
        flatten(sc.els, false).forEach { el ->
            when (el) {
                is ImgEl -> if (!out.containsKey("img_" + el.name)) put("img_" + el.name, bitmap(el.w, el.h, el.draw))
                is HandsEl -> {
                    el.hour?.let { put("hand_h", bitmap(HAND_W, S, it)) }
                    el.minute?.let { put("hand_m", bitmap(HAND_W, S, it)) }
                    el.second?.let { put("hand_s", bitmap(HAND_W, S, it)) }
                }
                else -> Unit
            }
        }
        sc.fonts.forEach { f ->
            f.chars.forEachIndexed { i, ch -> put("bf_${f.name}_$i", bitmap(f.w, f.h) { f.draw(it, ch, Color.WHITE) }) }
        }
        return out
    }

    fun build(d: Design): String {
        val sc = scene(d)
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<WatchFace width=\"450\" height=\"450\">\n")
        sb.append("  <Metadata key=\"CLOCK_TYPE\" value=\"${sc.clock}\"/>\n")
        sb.append("  <Metadata key=\"PREVIEW_TIME\" value=\"10:08:32\"/>\n")
        if (sc.fonts.isNotEmpty()) {
            sb.append("  <BitmapFonts>\n")
            sc.fonts.forEach { f ->
                sb.append("    <BitmapFont name=\"${f.name}\">\n")
                f.chars.forEachIndexed { i, ch ->
                    sb.append("      <Character name=\"${WffBuilder.escape(ch.toString())}\" resource=\"bf_${f.name}_$i\" width=\"${f.w}\" height=\"${f.h}\"/>\n")
                }
                sb.append("    </BitmapFont>\n")
            }
            sb.append("  </BitmapFonts>\n")
        }
        sb.append("  <Scene backgroundColor=\"#FF000000\">\n")
        sb.append("    <PartImage x=\"0\" y=\"0\" width=\"450\" height=\"450\" name=\"bg\">\n")
        sb.append("      <Variant mode=\"AMBIENT\" target=\"alpha\" value=\"0\"/>\n      <Image resource=\"bg\"/>\n    </PartImage>\n")
        sb.append("    <PartImage x=\"0\" y=\"0\" width=\"450\" height=\"450\" name=\"bg_aod\" alpha=\"0\">\n")
        sb.append("      <Variant mode=\"AMBIENT\" target=\"alpha\" value=\"255\"/>\n      <Image resource=\"bg_aod\"/>\n    </PartImage>\n")
        sc.els.forEach { emit(sb, d, it, "    ") }
        sb.append("  </Scene>\n</WatchFace>\n")
        return sb.toString()
    }

    private fun ambient(sb: StringBuilder, indent: String, aod: Boolean) {
        sb.append("$indent<Variant mode=\"AMBIENT\" target=\"alpha\" value=\"${if (aod) 220 else 0}\"/>\n")
    }

    private fun emit(sb: StringBuilder, d: Design, el: El, ind: String) {
        when (el) {
            is ImgEl -> {
                sb.append("$ind<PartImage x=\"${el.x}\" y=\"${el.y}\" width=\"${el.w}\" height=\"${el.h}\" name=\"${el.name}\">\n")
                ambient(sb, "$ind  ", el.aod)
                el.angle?.let { sb.append("$ind  <Transform target=\"angle\" value=\"${it.expr}\"/>\n") }
                el.dx?.let { sb.append("$ind  <Transform target=\"x\" value=\"${el.x} + (${it.expr})\"/>\n") }
                el.dy?.let { sb.append("$ind  <Transform target=\"y\" value=\"${el.y} + (${it.expr})\"/>\n") }
                el.alpha?.let { sb.append("$ind  <Transform target=\"alpha\" value=\"clamp(${it.expr}, 0, 255)\"/>\n") }
                sb.append("$ind  <Image resource=\"img_${el.name}\"/>\n$ind</PartImage>\n")
            }
            is TxtEl -> {
                val hidden = if (el.aodOnly) " alpha=\"0\"" else ""
                sb.append("$ind<PartText x=\"${el.x}\" y=\"${el.y}\" width=\"${el.w}\" height=\"${el.h}\"$hidden>\n")
                ambient(sb, "$ind  ", el.aod)
                el.dx?.let { sb.append("$ind  <Transform target=\"x\" value=\"${el.x} + (${it.expr})\"/>\n") }
                el.dy?.let { sb.append("$ind  <Transform target=\"y\" value=\"${el.y} + (${it.expr})\"/>\n") }
                el.alpha?.let { sb.append("$ind  <Transform target=\"alpha\" value=\"clamp(${it.expr}, 0, 255)\"/>\n") }
                sb.append("$ind  <Text align=\"${el.align}\" ellipsis=\"FALSE\">\n")
                // Eine Vorlage braucht mindestens einen Parameter: feste Texte als Zeichenkette übergeben.
                val tpl = if (el.params.isEmpty()) {
                    StringBuilder("<Template><![CDATA[%s]]><Parameter expression=\"&quot;${WffBuilder.escape(el.template)}&quot;\"/>")
                } else {
                    StringBuilder("<Template><![CDATA[${el.template}]]>").also { b ->
                        el.params.forEach { b.append("<Parameter expression=\"$it\"/>") }
                    }
                }
                tpl.append("</Template>")
                var inner = tpl.toString()
                if (el.upper) inner = "<Upper>$inner</Upper>"
                if (el.bitmap != null) {
                    sb.append("$ind    <BitmapFont family=\"${el.bitmap}\" size=\"${el.size}\" color=\"${Geo.hex(el.color)}\">$inner</BitmapFont>\n")
                } else {
                    val font = el.font
                    val family = font?.wffFamily ?: "SYNC_TO_DEVICE"
                    val slant = if (el.italic) "ITALIC" else "NORMAL"
                    if (el.outline != null) inner = "<Outline color=\"${Geo.hex(el.outline)}\" width=\"3\">$inner</Outline>"
                    sb.append("$ind    <Font family=\"$family\" size=\"${el.size}\" weight=\"${el.weight}\" width=\"${el.width}\" slant=\"$slant\" color=\"${Geo.hex(el.color)}\">$inner</Font>\n")
                }
                sb.append("$ind  </Text>\n$ind</PartText>\n")
            }
            is ArcEl -> {
                sb.append("$ind<PartDraw x=\"0\" y=\"0\" width=\"450\" height=\"450\">\n")
                ambient(sb, "$ind  ", el.aod)
                sb.append("$ind  <Arc centerX=\"${el.cx}\" centerY=\"${el.cy}\" width=\"${el.d}\" height=\"${el.d}\" startAngle=\"${el.start}\" endAngle=\"${el.start + 1}\">\n")
                sb.append("$ind    <Stroke color=\"${Geo.hex(el.color)}\" thickness=\"${el.thick}\" cap=\"${if (el.round) "ROUND" else "BUTT"}\"/>\n")
                sb.append("$ind    <Transform target=\"endAngle\" value=\"${el.start} + (${el.end.expr})\"/>\n")
                sb.append("$ind  </Arc>\n$ind</PartDraw>\n")
            }
            is RectEl -> {
                sb.append("$ind<PartDraw x=\"${el.x}\" y=\"${el.y}\" width=\"${el.w}\" height=\"${el.h}\">\n")
                ambient(sb, "$ind  ", el.aod)
                sb.append("$ind  <Rectangle x=\"0\" y=\"0\" width=\"${el.w}\" height=\"${el.h}\">\n")
                sb.append("$ind    <Fill color=\"${Geo.hex(el.color)}\"/>\n")
                el.width?.let { sb.append("$ind    <Transform target=\"width\" value=\"${it.expr}\"/>\n") }
                sb.append("$ind  </Rectangle>\n$ind</PartDraw>\n")
            }
            is HandsEl -> {
                val x = (S - HAND_W) / 2
                val geo = "x=\"$x\" y=\"0\" width=\"$HAND_W\" height=\"450\" pivotX=\"0.5\" pivotY=\"0.5\""
                sb.append("$ind<AnalogClock x=\"0\" y=\"0\" width=\"450\" height=\"450\">\n")
                sb.append("$ind  <Variant mode=\"AMBIENT\" target=\"alpha\" value=\"220\"/>\n")
                if (el.hour != null) sb.append("$ind  <HourHand resource=\"hand_h\" $geo/>\n")
                if (el.minute != null) sb.append("$ind  <MinuteHand resource=\"hand_m\" $geo/>\n")
                if (el.second != null) {
                    sb.append("$ind  <SecondHand resource=\"hand_s\" $geo>\n")
                    sb.append("$ind    <Variant mode=\"AMBIENT\" target=\"alpha\" value=\"0\"/>\n")
                    if (el.smooth) sb.append("$ind    <Sweep frequency=\"15\"/>\n") else sb.append("$ind    <Tick duration=\"0.2\" strength=\"0.5\"/>\n")
                    sb.append("$ind  </SecondHand>\n")
                }
                sb.append("$ind</AnalogClock>\n")
            }
            is HourEl -> when (d.hourMode) {
                HourMode.H24 -> el.build(true).forEach { emit(sb, d, it, ind) }
                HourMode.H12 -> el.build(false).forEach { emit(sb, d, it, ind) }
                HourMode.SYSTEM -> {
                    sb.append("$ind<Group x=\"0\" y=\"0\" width=\"450\" height=\"450\" name=\"hour_switch\">\n")
                    sb.append("$ind  <Condition>\n$ind    <Expressions>\n")
                    sb.append("$ind      <Expression name=\"is24\"><![CDATA[[IS_24_HOUR_MODE] == 1]]></Expression>\n")
                    sb.append("$ind    </Expressions>\n$ind    <Compare expression=\"is24\">\n")
                    el.build(true).forEach { emit(sb, d, it, "$ind      ") }
                    sb.append("$ind    </Compare>\n$ind    <Default>\n")
                    el.build(false).forEach { emit(sb, d, it, "$ind      ") }
                    sb.append("$ind    </Default>\n$ind  </Condition>\n$ind</Group>\n")
                }
            }
            is SlotEl -> WffBuilder.roundComplication(sb, d, el.pos, 0)
            is CompEl -> WffBuilder.textComplication(
                sb, ind, "f${el.slot}", "feld_${el.slot}", el.x, el.y, el.w, el.h, el.provider,
                "family=\"${el.font?.wffFamily ?: "SYNC_TO_DEVICE"}\" weight=\"${el.weight}\" width=\"NORMAL\" slant=\"NORMAL\"",
                el.size, el.color, el.align, 0,
            )
        }
    }

    // ------------------------------------------------------------- Vorschau

    fun preview(d: Design, ambient: Boolean, sizePx: Int): Bitmap = bitmap(sizePx, sizePx) { c ->
        val sc = scene(d)
        c.scale(sizePx / 450f, sizePx / 450f)
        c.clipPath(Path().apply { addCircle(C, C, C, Path.Direction.CW) })
        if (ambient) sc.bgAod(c) else sc.bg(c)
        val fonts = sc.fonts.associateBy { it.name }
        flatten(sc.els, false).forEach { el ->
            if (ambient && !el.aod) return@forEach
            if (!ambient && el is TxtEl && el.aodOnly) return@forEach
            when (el) {
                is ImgEl -> {
                    c.save()
                    c.translate(el.x + (el.dx?.preview ?: 0f), el.y + (el.dy?.preview ?: 0f))
                    el.angle?.let { c.rotate(it.preview, el.w / 2f, el.h / 2f) }
                    val alpha = el.alpha?.preview?.toInt()?.coerceIn(0, 255) ?: 255
                    if (alpha < 255) c.saveLayerAlpha(0f, 0f, el.w.toFloat(), el.h.toFloat(), alpha)
                    c.clipRect(0f, 0f, el.w.toFloat(), el.h.toFloat())
                    el.draw(c)
                    if (alpha < 255) c.restore()
                    c.restore()
                }
                is TxtEl -> previewText(c, el, fonts)
                is ArcEl -> {
                    val r = el.d / 2f
                    c.drawArc(RectF(el.cx - r, el.cy - r, el.cx + r, el.cy + r), el.start - 90f, el.end.preview, false, stroke(el.color, el.thick, el.round))
                }
                is RectEl -> c.drawRect(el.x.toFloat(), el.y.toFloat(), el.x + (el.width?.preview ?: el.w.toFloat()), (el.y + el.h).toFloat(), fill(el.color))
                is HandsEl -> {
                    fun hand(draw: ((Canvas) -> Unit)?, deg: Float) {
                        if (draw == null) return
                        c.save()
                        c.rotate(deg, C, C)
                        c.translate(C - HAND_W / 2f, 0f)
                        draw(c)
                        c.restore()
                    }
                    hand(el.hour, (10f + 8f / 60f) * 30f)
                    hand(el.minute, 8f * 6f + 32f / 10f)
                    if (!ambient) hand(el.second, 32f * 6f)
                }
                is SlotEl -> {
                    val cx = Geo.slotCenterX(el.pos)
                    val cy = Geo.slotCenterY(el.pos)
                    c.drawCircle(cx, cy, 40f, fill(0xFF1E1E1E.toInt()))
                    label(c, "APP", cx, cy - 12f, 14f, d.accent)
                    label(c, "12", cx, cy + 10f, 24f, d.textColor)
                }
                is CompEl -> if (el.preview.isNotEmpty()) {
                    previewText(c, TxtEl(el.x, el.y, el.w, el.h, el.size, el.color, "", emptyList(), el.preview, el.align, el.weight, font = el.font), fonts)
                }
                is HourEl -> Unit
            }
        }
    }

    private fun previewText(c: Canvas, t: TxtEl, fonts: Map<String, BFont>) {
        val text = if (t.upper) t.preview.uppercase() else t.preview
        val dx = t.dx?.preview ?: 0f
        val dy = t.dy?.preview ?: 0f
        val bf = t.bitmap?.let { fonts[it] }
        if (bf != null) {
            val s = t.size / bf.h
            val w = text.length * bf.w * s
            val x = when (t.align) {
                "START" -> t.x.toFloat()
                "END" -> t.x + t.w - w
                else -> t.x + (t.w - w) / 2f
            }
            drawBitmapText(c, bf, text, x + dx, t.y + (t.h - t.size) / 2f + dy, t.size, t.color)
            return
        }
        val p = paintFor(t.size, t.color, t.weight, t.width, t.italic, t.font)
        val x = when (t.align) {
            "START" -> { p.textAlign = Paint.Align.LEFT; t.x.toFloat() }
            "END" -> { p.textAlign = Paint.Align.RIGHT; (t.x + t.w).toFloat() }
            else -> { p.textAlign = Paint.Align.CENTER; t.x + t.w / 2f }
        }
        val y = t.y + t.h / 2f - (p.descent() + p.ascent()) / 2f
        if (t.outline != null) {
            p.color = t.outline
            p.style = Paint.Style.STROKE
            p.strokeWidth = 3f
        }
        c.drawText(text, x + dx, y + dy, p)
    }
}
