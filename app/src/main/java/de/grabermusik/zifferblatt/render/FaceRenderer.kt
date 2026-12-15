package de.grabermusik.zifferblatt.render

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
import de.grabermusik.zifferblatt.model.AodStyle
import de.grabermusik.zifferblatt.model.Bezel
import de.grabermusik.zifferblatt.model.BgStyle
import de.grabermusik.zifferblatt.model.Design
import de.grabermusik.zifferblatt.model.DigitalFormat
import de.grabermusik.zifferblatt.model.FontStyle
import de.grabermusik.zifferblatt.model.Geo
import de.grabermusik.zifferblatt.model.HandStyle
import de.grabermusik.zifferblatt.model.IndexStyle
import de.grabermusik.zifferblatt.model.LineKind
import de.grabermusik.zifferblatt.model.Pattern
import de.grabermusik.zifferblatt.model.PhotoDim
import de.grabermusik.zifferblatt.model.SecondMode
import de.grabermusik.zifferblatt.model.SlotFrame
import de.grabermusik.zifferblatt.model.SlotKind
import de.grabermusik.zifferblatt.model.SlotPos
import de.grabermusik.zifferblatt.wff.WffBuilder
import java.io.ByteArrayOutputStream
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Zeichnet alle Bilder eines Zifferblatts: die statischen Ebenen für das WFF-Paket,
 * die Zeiger sowie die Vorschau, die im Editor und als preview.png verwendet wird.
 */
object FaceRenderer {

    enum class Hand { HOUR, MINUTE, SECOND }

    private const val S = Geo.SIZE
    private const val C = Geo.C
    private const val AOD_GRAY = 0xFF9E9E9E.toInt()

    // ------------------------------------------------------------ Hilfen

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

    private fun alpha(color: Int, a: Int): Int = Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))

    private fun typeface(font: FontStyle, bold: Boolean): Typeface {
        val base = if (font == FontStyle.SANS) Typeface.DEFAULT else Typeface.create(font.family, Typeface.NORMAL)
        return Typeface.create(base, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun textPaint(color: Int, size: Float, font: FontStyle, bold: Boolean = false) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            textAlign = Paint.Align.CENTER
            typeface = typeface(font, bold)
        }

    private fun drawCentered(c: Canvas, text: String, cx: Float, cy: Float, p: Paint) {
        c.drawText(text, cx, cy - (p.descent() + p.ascent()) / 2f, p)
    }

    private fun polar(r: Float, deg: Float, cx: Float = C, cy: Float = C): Pair<Float, Float> {
        val rad = Math.toRadians(deg.toDouble() - 90.0)
        return Pair(cx + r * cos(rad).toFloat(), cy + r * sin(rad).toFloat())
    }

    private fun radialLine(c: Canvas, deg: Float, r1: Float, r2: Float, p: Paint) {
        val (x1, y1) = polar(r1, deg)
        val (x2, y2) = polar(r2, deg)
        c.drawLine(x1, y1, x2, y2, p)
    }

    fun png(b: Bitmap): ByteArray {
        val out = ByteArrayOutputStream()
        b.compress(Bitmap.CompressFormat.PNG, 100, out)
        return out.toByteArray()
    }

    // ------------------------------------------------------------ Ebenen

    private fun drawFill(c: Canvas, d: Design) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        when (d.bgStyle) {
            BgStyle.SOLID -> p.color = d.bg1
            BgStyle.LINEAR -> p.shader = LinearGradient(0f, 0f, 0f, S.toFloat(), d.bg1, d.bg2, Shader.TileMode.CLAMP)
            BgStyle.RADIAL -> p.shader = RadialGradient(C, C, C, d.bg1, d.bg2, Shader.TileMode.CLAMP)
            BgStyle.SWEEP -> p.shader = SweepGradient(C, C, intArrayOf(d.bg1, d.bg2, d.bg1), null)
        }
        c.drawRect(0f, 0f, S.toFloat(), S.toFloat(), p)
    }

    /** Muster auf einer quadratischen Fläche der Kantenlänge [size]. */
    private fun drawPattern(c: Canvas, d: Design, pattern: Pattern, size: Float) {
        val m = size / 2f
        val line = stroke(alpha(d.accent, 46), 2f)
        val dot = fill(alpha(d.accent, 70))
        when (pattern) {
            Pattern.NONE -> Unit
            Pattern.RINGS -> {
                var r = 40f
                while (r < m) {
                    c.drawCircle(m, m, r, line)
                    r += 36f
                }
            }
            Pattern.DOTS -> {
                var y = m % 30f
                while (y < size) {
                    var x = m % 30f
                    while (x < size) {
                        c.drawCircle(x, y, 2.2f, dot)
                        x += 30f
                    }
                    y += 30f
                }
            }
            Pattern.GRID -> {
                var v = m % 30f
                while (v < size) {
                    c.drawLine(v, 0f, v, size, line)
                    c.drawLine(0f, v, size, v, line)
                    v += 30f
                }
            }
            Pattern.RAYS -> {
                for (i in 0 until 24) {
                    val (x, y) = polar(m * 1.5f, i * 15f, m, m)
                    c.drawLine(m, m, x, y, line)
                }
            }
            Pattern.STARS -> {
                val rnd = Random(d.id.hashCode())
                repeat(90) {
                    val x = rnd.nextFloat() * size
                    val y = rnd.nextFloat() * size
                    val r = 0.8f + rnd.nextFloat() * 2.2f
                    c.drawCircle(x, y, r, fill(alpha(Color.WHITE, 60 + rnd.nextInt(170))))
                }
            }
            Pattern.WAVES -> {
                var y = 20f
                while (y < size) {
                    val path = Path()
                    path.moveTo(0f, y)
                    var x = 0f
                    while (x < size) {
                        path.quadTo(x + 15f, y - 12f, x + 30f, y)
                        path.quadTo(x + 45f, y + 12f, x + 60f, y)
                        x += 60f
                    }
                    c.drawPath(path, line)
                    y += 34f
                }
            }
        }
    }

    private fun drawBezel(c: Canvas, d: Design, color: Int) {
        when (d.bezel) {
            Bezel.NONE -> Unit
            Bezel.RING -> c.drawCircle(C, C, 220f, stroke(alpha(color, 200), 4f))
            Bezel.DOUBLE -> {
                c.drawCircle(C, C, 221f, stroke(alpha(color, 200), 2.5f))
                c.drawCircle(C, C, 211f, stroke(alpha(color, 140), 1.5f))
            }
            Bezel.TRACK -> {
                c.drawCircle(C, C, 213f, stroke(alpha(color, 140), 1.5f))
                val p = stroke(alpha(color, 200), 2f, round = false)
                for (i in 0 until 60) radialLine(c, i * 6f, 214f, if (i % 5 == 0) 224f else 220f, p)
            }
        }
    }

    private val roman = listOf("XII", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI")

    private fun drawIndex(c: Canvas, d: Design, color: Int) {
        val outer = if (d.bezel == Bezel.NONE) 212f else 202f

        // Wo eine Textzeile steht, bleibt der Index frei.
        fun free(deg: Float): Boolean {
            val top = d.lineTop != LineKind.NONE && (deg <= 32f || deg >= 328f)
            val bottom = d.lineBottom != LineKind.NONE && deg in 148f..212f
            return !(top || bottom)
        }
        // Große Zahlen weichen einem Infofeld an derselben Stelle (wie ein Datumsfenster).
        fun slotFree(hour: Int): Boolean = when (hour) {
            0 -> d.slot(SlotPos.TOP) == SlotKind.EMPTY
            3 -> d.slot(SlotPos.RIGHT) == SlotKind.EMPTY
            6 -> d.slot(SlotPos.BOTTOM) == SlotKind.EMPTY
            9 -> d.slot(SlotPos.LEFT) == SlotKind.EMPTY
            else -> true
        }
        fun ticks60() {
            val big = stroke(color, 4f, round = false)
            val small = stroke(alpha(color, 170), 2f, round = false)
            for (i in 0 until 60) {
                if (!free(i * 6f)) continue
                if (i % 5 == 0) radialLine(c, i * 6f, outer - 20f, outer, big)
                else radialLine(c, i * 6f, outer - 8f, outer, small)
            }
        }
        fun numbers(hours: List<Int>, radius: Float, size: Float, labels: (Int) -> String, font: FontStyle) {
            val p = textPaint(color, size, font, bold = true)
            hours.filter { free(it * 30f) }.forEach { h ->
                val (x, y) = polar(radius, h * 30f)
                drawCentered(c, labels(h), x, y, p)
            }
        }
        val arabic: (Int) -> String = { if (it == 0) "12" else it.toString() }
        when (d.indexStyle) {
            IndexStyle.NONE -> Unit
            IndexStyle.TICKS_12 -> for (i in 0 until 12) {
                if (!free(i * 30f)) continue
                radialLine(c, i * 30f, outer - 24f, outer, stroke(color, if (i % 3 == 0) 8f else 5f, round = false))
            }
            IndexStyle.TICKS_60 -> ticks60()
            IndexStyle.DOTS -> for (i in 0 until 12) {
                if (!free(i * 30f)) continue
                val (x, y) = polar(outer - 10f, i * 30f)
                c.drawCircle(x, y, if (i % 3 == 0) 7f else 4.5f, fill(color))
            }
            IndexStyle.NUM_4 -> {
                numbers(listOf(0, 3, 6, 9).filter(::slotFree), outer - 26f, 46f, arabic, d.font)
                val p = stroke(alpha(color, 190), 4f, round = false)
                for (i in 0 until 12) if (i % 3 != 0 && free(i * 30f)) radialLine(c, i * 30f, outer - 18f, outer, p)
            }
            IndexStyle.NUM_12 -> numbers((0..11).filter(::slotFree), outer - 20f, 30f, arabic, d.font)
            IndexStyle.ROMAN -> numbers((0..11).filter(::slotFree), outer - 20f, 26f, { roman[it] }, FontStyle.SERIF)
            IndexStyle.MIXED -> {
                ticks60()
                numbers(listOf(0, 3, 6, 9).filter(::slotFree), outer - 46f, 38f, arabic, d.font)
            }
        }
    }

    /** Statische Teile der Infofelder: Rahmen, Bahn des Fortschrittsbogens, Beschriftung. */
    private fun drawSlotDecor(c: Canvas, d: Design, ambient: Boolean) {
        SlotPos.entries.forEach { pos ->
            val kind = d.slot(pos)
            if (kind == SlotKind.EMPTY) return@forEach
            val cx = Geo.slotX(pos) + Geo.SLOT_D / 2f
            val cy = Geo.slotY(pos) + Geo.SLOT_D / 2f
            if (ambient) {
                if (d.slotFrame != SlotFrame.NONE) c.drawCircle(cx, cy, 40f, stroke(alpha(AOD_GRAY, 120), 1.5f))
            } else {
                when (d.slotFrame) {
                    SlotFrame.NONE -> Unit
                    SlotFrame.OUTLINE -> c.drawCircle(cx, cy, 40f, stroke(alpha(d.textColor, 110), 2f))
                    SlotFrame.FILLED -> c.drawCircle(cx, cy, 41f, fill(0x70000000))
                }
                if (Geo.hasProgress(kind)) c.drawCircle(cx, cy, 38f, stroke(alpha(d.accent, 60), 5f))
            }
            if (kind.caption.isNotEmpty() && kind != SlotKind.COMPLICATION) {
                val p = textPaint(if (ambient) AOD_GRAY else d.accent, 11f, d.font, bold = true)
                drawCentered(c, kind.caption, cx, cy - 21f, p)
            }
        }
    }

    /** Platzhalter, solange noch kein eigenes Foto gewählt ist (auch in der Vorschau). */
    private fun drawPhotoPlaceholder(c: Canvas, d: Design) {
        drawFill(c, d)
        c.drawCircle(300f, 150f, 46f, fill(alpha(Color.WHITE, 70)))
        val far = Path().apply {
            moveTo(0f, 330f); lineTo(120f, 215f); lineTo(215f, 300f); lineTo(300f, 240f); lineTo(450f, 340f)
            lineTo(450f, 450f); lineTo(0f, 450f); close()
        }
        c.drawPath(far, fill(alpha(Color.WHITE, 40)))
        val near = Path().apply {
            moveTo(0f, 390f); lineTo(150f, 320f); lineTo(280f, 380f); lineTo(450f, 310f)
            lineTo(450f, 450f); lineTo(0f, 450f); close()
        }
        c.drawPath(near, fill(alpha(Color.WHITE, 55)))
    }

    private fun drawBackground(
        c: Canvas, d: Design, ambient: Boolean, withPattern: Boolean, withFill: Boolean = true,
    ) {
        if (ambient) {
            c.drawColor(Color.BLACK)
            if (d.aodStyle == AodStyle.TIME_ONLY) return
            drawIndex(c, d, AOD_GRAY)
            if (d.aodStyle == AodStyle.FULL) {
                drawBezel(c, d, AOD_GRAY)
                drawSlotDecor(c, d, ambient = true)
            }
            return
        }
        if (withFill) {
            if (WffBuilder.usesPhoto(d)) {
                drawPhotoPlaceholder(c, d)
                if (d.photoDim != PhotoDim.NONE) c.drawColor(alpha(Color.BLACK, d.photoDim.alpha))
            } else {
                drawFill(c, d)
            }
        }
        if (withPattern) drawPattern(c, d, d.pattern, S.toFloat())
        drawBezel(c, d, d.indexColor)
        drawIndex(c, d, d.indexColor)
        drawSlotDecor(c, d, ambient = false)
    }

    private fun tiltPattern(d: Design): Pattern = if (d.pattern == Pattern.NONE) Pattern.STARS else d.pattern

    private fun drawSpinner(c: Canvas, d: Design) {
        val box = RectF(C - 196f, C - 196f, C + 196f, C + 196f)
        for (i in 0 until 3) {
            c.drawArc(box, i * 120f, 70f, false, stroke(alpha(d.accent, 220 - i * 60), 4f))
            val (x, y) = polar(196f, i * 120f + 180f)
            c.drawCircle(x, y, 4f, fill(alpha(d.accent, 200)))
        }
    }

    // ------------------------------------------------------------- Zeiger

    private fun drawHand(c: Canvas, d: Design, hand: Hand, cx: Float, cy: Float) {
        if (hand == Hand.SECOND) {
            val p = stroke(d.secondColor, 3f)
            c.drawLine(cx, cy + 40f, cx, cy - 198f, p)
            c.drawCircle(cx, cy, 7f, fill(d.secondColor))
            return
        }
        val hour = hand == Hand.HOUR
        val len = if (hour) 112f else 180f
        val color = d.handColor
        when (d.handStyle) {
            HandStyle.CLASSIC -> {
                val w = if (hour) 16f else 11f
                val path = Path().apply {
                    moveTo(cx - w / 2, cy + 22f)
                    lineTo(cx - 2f, cy - len)
                    lineTo(cx + 2f, cy - len)
                    lineTo(cx + w / 2, cy + 22f)
                    close()
                }
                c.drawPath(path, fill(color))
            }
            HandStyle.MODERN -> {
                val w = if (hour) 14f else 10f
                c.drawLine(cx, cy, cx, cy - len * 0.3f, stroke(color, 4f))
                c.drawRoundRect(RectF(cx - w / 2, cy - len, cx + w / 2, cy - len * 0.25f), w / 2, w / 2, fill(color))
            }
            HandStyle.SWORD -> {
                val w = if (hour) 20f else 15f
                val path = Path().apply {
                    moveTo(cx, cy + 18f)
                    lineTo(cx - w / 2, cy - len * 0.62f)
                    lineTo(cx, cy - len)
                    lineTo(cx + w / 2, cy - len * 0.62f)
                    close()
                }
                c.drawPath(path, fill(color))
            }
            HandStyle.NEEDLE -> c.drawLine(cx, cy + 16f, cx, cy - len, stroke(color, if (hour) 6f else 3.5f))
            HandStyle.BATON -> {
                val w = if (hour) 11f else 8f
                c.drawRect(cx - w / 2, cy - len, cx + w / 2, cy + 18f, fill(color))
            }
            HandStyle.SKELETON -> {
                val w = if (hour) 15f else 11f
                c.drawLine(cx, cy, cx, cy - len * 0.22f, stroke(color, 3f))
                c.drawRoundRect(
                    RectF(cx - w / 2, cy - len, cx + w / 2, cy - len * 0.22f), w / 2, w / 2, stroke(color, 3f),
                )
            }
            HandStyle.ARROW -> {
                val head = if (hour) 24f else 18f
                c.drawLine(cx, cy + 16f, cx, cy - len + head, stroke(color, if (hour) 6f else 4f))
                val path = Path().apply {
                    moveTo(cx, cy - len)
                    lineTo(cx - head / 2, cy - len + head * 1.3f)
                    lineTo(cx + head / 2, cy - len + head * 1.3f)
                    close()
                }
                c.drawPath(path, fill(color))
            }
        }
    }

    // ------------------------------------------------- Bilder für das Paket

    private fun bitmap(w: Int, h: Int, draw: (Canvas) -> Unit): Bitmap {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        draw(Canvas(b))
        return b
    }

    /** Alle Bilder (Name ohne Endung -> PNG), die [WffBuilder.build] für dieses Design erwartet. */
    fun packageImages(d: Design): Map<String, ByteArray> {
        val out = LinkedHashMap<String, ByteArray>()
        WffBuilder.requiredImages(d).forEach { name ->
            val b = when (name) {
                "preview" -> preview(d, ambient = false, sizePx = S)
                "bg" -> bitmap(S, S) {
                    drawBackground(it, d, ambient = false, withPattern = !d.animTilt, withFill = !WffBuilder.usesPhoto(d))
                }
                "photo_default" -> bitmap(S, S) { drawPhotoPlaceholder(it, d) }
                "bg_aod" -> bitmap(S, S) { drawBackground(it, d, ambient = true, withPattern = false) }
                "tilt" -> (S + 2 * Geo.TILT_PAD).let { size ->
                    bitmap(size, size) { drawPattern(it, d, tiltPattern(d), size.toFloat()) }
                }
                "spinner" -> bitmap(S, S) { drawSpinner(it, d) }
                "hand_h" -> bitmap(Geo.HAND_W, S) { drawHand(it, d, Hand.HOUR, Geo.HAND_W / 2f, C) }
                "hand_m" -> bitmap(Geo.HAND_W, S) { drawHand(it, d, Hand.MINUTE, Geo.HAND_W / 2f, C) }
                else -> bitmap(Geo.HAND_W, S) { drawHand(it, d, Hand.SECOND, Geo.HAND_W / 2f, C) }
            }
            out[name] = png(b)
            b.recycle()
        }
        return out
    }

    // ------------------------------------------------------------ Vorschau

    /** Komplettes Zifferblatt um 10:08:32 mit Beispielwerten. */
    fun preview(d: Design, ambient: Boolean, sizePx: Int): Bitmap = bitmap(sizePx, sizePx) { c ->
        c.scale(sizePx / S.toFloat(), sizePx / S.toFloat())
        c.clipPath(Path().apply { addCircle(C, C, C, Path.Direction.CW) })
        drawBackground(c, d, ambient, withPattern = !d.animTilt)

        val seconds = 32f
        if (!ambient) {
            if (d.animTilt) {
                c.save()
                c.translate(-Geo.TILT_PAD.toFloat() + 6f, -Geo.TILT_PAD.toFloat() - 4f)
                drawPattern(c, d, tiltPattern(d), S + 2f * Geo.TILT_PAD)
                c.restore()
            }
            if (d.animSpinner) {
                c.save()
                c.rotate(360f - seconds * 6f, C, C)
                drawSpinner(c, d)
                c.restore()
            }
            if (d.animPulse) c.drawCircle(C, C, 195f, stroke(alpha(d.accent, 150), 3f))
            if (d.animSecondsArc) {
                c.drawArc(RectF(C - 219f, C - 219f, C + 219f, C + 219f), -90f, seconds * 6f, false, stroke(d.accent, 6f))
            }
            if (d.animOrbit) {
                val (x, y) = polar(203f, seconds * 6f)
                c.drawCircle(x, y, 8f, fill(d.accent))
            }
        }

        val showInfo = !ambient || d.aodStyle == AodStyle.FULL
        val infoAlpha = if (ambient) 150 else 255
        if (showInfo) {
            val lineX = Geo.LINE_X + Geo.LINE_W / 2f
            val linePaint = textPaint(alpha(d.textColor, infoAlpha), Geo.LINE_FONT.toFloat(), d.font)
            if (d.lineTop != LineKind.NONE) {
                drawCentered(c, d.lineTop.sample, lineX, Geo.LINE_TOP_Y + Geo.LINE_H / 2f, linePaint)
            }
            if (d.lineBottom != LineKind.NONE) {
                drawCentered(c, d.lineBottom.sample, lineX, Geo.LINE_BOTTOM_Y + Geo.LINE_H / 2f, linePaint)
            }
            SlotPos.entries.forEach { pos ->
                val kind = d.slot(pos)
                if (kind == SlotKind.EMPTY) return@forEach
                val cx = Geo.slotX(pos) + Geo.SLOT_D / 2f
                val cy = Geo.slotY(pos) + Geo.SLOT_D / 2f
                if (Geo.hasProgress(kind)) {
                    val sweep = if (kind == SlotKind.SECONDS) seconds * 6f else 225f
                    c.drawArc(
                        RectF(cx - 38f, cy - 38f, cx + 38f, cy + 38f), -90f, sweep, false,
                        stroke(alpha(d.accent, infoAlpha), 5f),
                    )
                }
                val hasCaption = kind.caption.isNotEmpty() || kind == SlotKind.DATE
                if (kind == SlotKind.DATE) {
                    drawCentered(c, "Di", cx, cy - 20f, textPaint(alpha(d.accent, infoAlpha), 14f, d.font))
                }
                if (kind == SlotKind.COMPLICATION) {
                    drawCentered(c, kind.caption, cx, cy - 19f, textPaint(alpha(d.accent, infoAlpha), 14f, d.font))
                }
                val valueCy = if (hasCaption) cy + 6f else cy
                drawCentered(c, kind.sample, cx, valueCy, textPaint(alpha(d.textColor, infoAlpha), 24f, d.font))
            }
        }

        val timeAlpha = if (ambient) 200 else 255
        if (WffBuilder.usesDigital(d)) {
            val size = Geo.digitalFontPx(d).toFloat()
            val cy = Geo.digitalCenterY(d.digitalPos).toFloat()
            val p = textPaint(alpha(d.digitalColor, timeAlpha), size, d.font, d.digitalBold)
            when (d.digitalFormat) {
                DigitalFormat.HM -> drawCentered(c, "10:08", C, cy, p)
                DigitalFormat.HMS -> drawCentered(c, "10:08:32", C, cy, p)
                DigitalFormat.STACKED -> {
                    drawCentered(c, "10", C, cy - size * 0.46f, p)
                    drawCentered(c, "08", C, cy + size * 0.46f, p)
                }
            }
        }
        if (WffBuilder.usesAnalog(d)) {
            fun rotated(deg: Float, hand: Hand) {
                c.save()
                c.rotate(deg, C, C)
                drawHand(c, d, hand, C, C)
                c.restore()
            }
            c.saveLayerAlpha(0f, 0f, S.toFloat(), S.toFloat(), timeAlpha)
            rotated((10f + 8f / 60f) * 30f, Hand.HOUR)
            rotated(8f * 6f + seconds / 10f, Hand.MINUTE)
            if (!ambient && d.secondMode != SecondMode.OFF) rotated(seconds * 6f, Hand.SECOND)
            if (d.centerCap) {
                c.drawCircle(C, C, 12f, fill(d.handColor))
                c.drawCircle(C, C, 5f, fill(Color.BLACK))
            }
            c.restore()
        }
    }
}
