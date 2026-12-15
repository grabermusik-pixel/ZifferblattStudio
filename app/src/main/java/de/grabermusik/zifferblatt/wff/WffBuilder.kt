package de.grabermusik.zifferblatt.wff

import de.grabermusik.zifferblatt.model.AodStyle
import de.grabermusik.zifferblatt.model.ArcKind
import de.grabermusik.zifferblatt.model.ArcPos
import de.grabermusik.zifferblatt.model.DigitalPos
import de.grabermusik.zifferblatt.model.FaceStyle
import de.grabermusik.zifferblatt.model.HourMode
import de.grabermusik.zifferblatt.model.PhotoShape
import de.grabermusik.zifferblatt.model.Design
import de.grabermusik.zifferblatt.model.DigitalFormat
import de.grabermusik.zifferblatt.model.Geo
import de.grabermusik.zifferblatt.model.LineKind
import de.grabermusik.zifferblatt.model.PhotoDim
import de.grabermusik.zifferblatt.model.PhotoMode
import de.grabermusik.zifferblatt.model.SecondMode
import de.grabermusik.zifferblatt.model.SlotKind
import de.grabermusik.zifferblatt.model.SlotPos

/**
 * Erzeugt aus einem [Design] das Watch-Face-Format-Dokument (res/raw/watchface.xml).
 *
 * Alles Statische (Hintergrund, Muster, Index, Rahmen, Beschriftungen) liegt in Bildern,
 * die der FaceRenderer zeichnet. Hier entsteht nur, was sich bewegt oder Daten zeigt:
 * Zeiger, Digitaluhr, Werte, Fortschrittsbögen, Komplikationen und Animationen.
 */
object WffBuilder {

    /** Sekunden mit Nachkommastellen, für flüssige Bewegungen. */
    private const val SECS = "([SECOND] + [MILLISECOND] * 0.001)"
    private const val AMB_HIDE = "<Variant mode=\"AMBIENT\" target=\"alpha\" value=\"0\"/>"

    private val defaultProviders = listOf(
        "STEP_COUNT", "WATCH_BATTERY", "NEXT_EVENT", "DAY_AND_DATE",
        "SUNRISE_SUNSET", "WORLD_CLOCK", "UNREAD_NOTIFICATION_COUNT", "DAY_OF_WEEK",
    )

    fun usesAnalog(d: Design): Boolean = d.analog
    fun clockType(d: Design): String = if (d.style == FaceStyle.STANDARD) {
        if (usesAnalog(d)) "ANALOG" else "DIGITAL"
    } else StyleFaces.clockType(d)
    fun usesDigital(d: Design): Boolean = d.digital || !d.analog
    fun usesPhoto(d: Design): Boolean = d.photo != PhotoMode.OFF

    /** Fotos gibt es erst ab Formatversion 4 (Wear OS 6); sonst genügt Version 2. */
    fun formatVersion(d: Design): Int = if (d.style == FaceStyle.STANDARD && usesPhoto(d)) 4 else 2

    fun usesAodBackground(d: Design): Boolean = d.aodStyle != AodStyle.TIME_ONLY

    /** Namen der Bilder (ohne Endung), die das Dokument in res/drawable erwartet. */
    fun requiredImages(d: Design): List<String> {
        if (d.style != FaceStyle.STANDARD) return StyleFaces.imageNames(d)
        val out = mutableListOf("preview", "bg")
        if (usesPhoto(d)) out += "photo_default"
        if (usesPhoto(d) && d.photoShape != PhotoShape.FULL) out += "photo_mask"
        if (usesAodBackground(d)) out += "bg_aod"
        if (d.animTilt) out += "tilt"
        if (d.animSpinner) out += "spinner"
        if (usesAnalog(d)) {
            out += "hand_h"
            out += "hand_m"
            if (d.secondMode != SecondMode.OFF) out += "hand_s"
        }
        return out
    }

    fun stringsXml(d: Design): String {
        val sb = StringBuilder("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n")
        sb.append("  <string name=\"face_name\">").append(escape(Geo.asciiName(d.name))).append("</string>\n")
        SlotPos.entries.forEach { pos ->
            sb.append("  <string name=\"slot_").append(pos.ordinal).append("\">Feld ")
                .append(escape(pos.label)).append("</string>\n")
        }
        sb.append("  <string name=\"slot_line_top\">Zeile oben</string>\n")
        sb.append("  <string name=\"slot_line_bottom\">Zeile unten</string>\n")
        for (i in 1..6) sb.append("  <string name=\"feld_$i\">Feld $i</string>\n")
        sb.append("</resources>\n")
        return sb.toString()
    }

    fun watchFaceInfoXml(): String =
        "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<WatchFaceInfo>\n" +
            "  <Preview value=\"@drawable/preview\" />\n" +
            "  <Editable value=\"true\" />\n" +
            "</WatchFaceInfo>\n"

    fun manifestXml(packageName: String, label: String, versionCode: Int, formatVersion: Int): String =
        """<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="$packageName"
    android:versionCode="$versionCode"
    android:versionName="1.0">
  <uses-feature android:name="android.hardware.type.watch" />
  <uses-sdk android:minSdkVersion="33" />
  <application
      android:label="${escape(Geo.asciiName(label))}"
      android:hasCode="false">
    <meta-data
        android:name="com.google.android.wearable.standalone"
        android:value="true" />
    <property
        android:name="com.google.wear.watchface.format.version"
        android:value="$formatVersion" />
  </application>
</manifest>
"""

    fun build(d: Design): String {
        if (d.style != FaceStyle.STANDARD) return StyleFaces.build(d)
        val sb = StringBuilder()
        val infoAmbient = if (d.aodStyle == AodStyle.FULL) 150 else 0
        sb.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n")
        sb.append("<WatchFace width=\"450\" height=\"450\">\n")
        sb.append("  <Metadata key=\"CLOCK_TYPE\" value=\"")
            .append(clockType(d)).append("\"/>\n")
        sb.append("  <Metadata key=\"PREVIEW_TIME\" value=\"10:08:32\"/>\n")
        if (usesPhoto(d)) {
            sb.append("  <UserConfigurations>\n")
            sb.append("    <PhotosConfiguration id=\"photoConfig\" configType=\"")
                .append(if (d.photo == PhotoMode.MULTI) "MULTIPLE" else "SINGLE").append("\"/>\n")
            sb.append("  </UserConfigurations>\n")
        }
        sb.append("  <Scene backgroundColor=\"#FF000000\">\n")

        if (usesPhoto(d) && d.photoShape == PhotoShape.FULL) photoPart(sb, d)

        // Hintergrund aktiv / Always-on
        sb.append("    <PartImage x=\"0\" y=\"0\" width=\"450\" height=\"450\" name=\"bg\">\n")
        sb.append("      ").append(AMB_HIDE).append("\n")
        sb.append("      <Image resource=\"bg\"/>\n    </PartImage>\n")
        if (usesAodBackground(d)) {
            sb.append("    <PartImage x=\"0\" y=\"0\" width=\"450\" height=\"450\" name=\"bg_aod\" alpha=\"0\">\n")
            sb.append("      <Variant mode=\"AMBIENT\" target=\"alpha\" value=\"255\"/>\n")
            sb.append("      <Image resource=\"bg_aod\"/>\n    </PartImage>\n")
        }

        if (usesPhoto(d) && d.photoShape != PhotoShape.FULL) photoPart(sb, d)

        // Bewegung
        if (d.animTilt) {
            val pad = Geo.TILT_PAD
            val size = Geo.SIZE + 2 * pad
            sb.append("    <Group x=\"-$pad\" y=\"-$pad\" width=\"$size\" height=\"$size\" name=\"tilt\">\n")
            sb.append("      <Gyro x=\"clamp([ACCELEROMETER_ANGLE_X], -30, 30) / 30 * ${pad - 4}\" ")
                .append("y=\"clamp([ACCELEROMETER_ANGLE_Y], -30, 30) / 30 * ${pad - 4}\"/>\n")
            sb.append("      ").append(AMB_HIDE).append("\n")
            sb.append("      <PartImage x=\"0\" y=\"0\" width=\"$size\" height=\"$size\">\n")
            sb.append("        <Image resource=\"tilt\"/>\n      </PartImage>\n")
            sb.append("    </Group>\n")
        }
        if (d.animSpinner) {
            sb.append("    <PartImage x=\"0\" y=\"0\" width=\"450\" height=\"450\" name=\"spinner\">\n")
            sb.append("      <Transform target=\"angle\" value=\"360 - $SECS * 6\"/>\n")
            sb.append("      ").append(AMB_HIDE).append("\n")
            sb.append("      <Image resource=\"spinner\"/>\n    </PartImage>\n")
        }
        if (d.animPulse) {
            sb.append("    <PartDraw x=\"0\" y=\"0\" width=\"450\" height=\"450\" name=\"pulse\">\n")
            sb.append("      <Transform target=\"alpha\" value=\"140 + 100 * sin($SECS * 1.5708)\"/>\n")
            sb.append("      ").append(AMB_HIDE).append("\n")
            sb.append("      <Ellipse x=\"30\" y=\"30\" width=\"390\" height=\"390\">\n")
            sb.append("        <Stroke color=\"${Geo.hex(d.accent)}\" thickness=\"3\"/>\n")
            sb.append("      </Ellipse>\n    </PartDraw>\n")
        }
        if (d.animSecondsArc) {
            sb.append("    <PartDraw x=\"0\" y=\"0\" width=\"450\" height=\"450\" name=\"seconds_arc\">\n")
            sb.append("      ").append(AMB_HIDE).append("\n")
            sb.append("      <Arc centerX=\"225\" centerY=\"225\" width=\"438\" height=\"438\" startAngle=\"0\" endAngle=\"360\">\n")
            sb.append("        <Stroke color=\"${Geo.hex(d.accent)}\" thickness=\"6\" cap=\"ROUND\"/>\n")
            sb.append("        <Transform target=\"endAngle\" value=\"$SECS * 6\"/>\n")
            sb.append("      </Arc>\n    </PartDraw>\n")
        }
        if (d.animOrbit) {
            sb.append("    <PartDraw x=\"0\" y=\"0\" width=\"450\" height=\"450\" name=\"orbit\">\n")
            sb.append("      <Transform target=\"angle\" value=\"$SECS * 6\"/>\n")
            sb.append("      ").append(AMB_HIDE).append("\n")
            sb.append("      <Ellipse x=\"217\" y=\"14\" width=\"16\" height=\"16\">\n")
            sb.append("        <Fill color=\"${Geo.hex(d.accent)}\"/>\n")
            sb.append("      </Ellipse>\n    </PartDraw>\n")
        }

        // Randbögen
        arcs(sb, d, infoAmbient)

        // Textzeilen
        line(sb, d, d.lineTop, Geo.LINE_TOP_Y, "line_top", infoAmbient)
        line(sb, d, d.lineBottom, Geo.LINE_BOTTOM_Y, "line_bottom", infoAmbient)

        // Infofelder
        SlotPos.entries.forEach { pos ->
            when (val kind = d.slot(pos)) {
                SlotKind.EMPTY -> Unit
                SlotKind.COMPLICATION -> roundComplication(sb, d, pos, infoAmbient)
                else -> {
                    val prov = Geo.providerFor(kind)
                    if (prov != null) roundComplication(sb, d, pos, infoAmbient, prov, Geo.slotColor(kind, d))
                    else dataSlot(sb, d, pos, kind, infoAmbient)
                }
            }
        }

        // Ohne App-Feld ließe sich das Zifferblatt auf der Uhr nicht anpassen: dann ein leeres Feld anbieten.
        val hasAppField = d.lineTop == LineKind.COMPLICATION || d.lineBottom == LineKind.COMPLICATION ||
            SlotPos.entries.any { d.slot(it) == SlotKind.COMPLICATION || Geo.providerFor(d.slot(it)) != null }
        if (!hasAppField) {
            val free = listOf(SlotPos.BOTTOM, SlotPos.TOP, SlotPos.LEFT, SlotPos.RIGHT).firstOrNull { d.slot(it) == SlotKind.EMPTY }
                ?: SlotPos.BOTTOM
            val cx = Geo.slotCenterX(free).toInt()
            val cy = when {
                free == SlotPos.BOTTOM && d.lineBottom == LineKind.NONE -> 360
                free == SlotPos.TOP && d.lineTop == LineKind.NONE -> 90
                else -> Geo.slotCenterY(free).toInt()
            }
            textComplication(
                sb, "    ", "f1", "feld_1", cx - 70, cy - 16, 140, 32, null,
                Geo.fontAttrs(d.font, false), 22f, d.textColor, "CENTER", 0,
            )
        }

        // Digitaluhr
        if (usesDigital(d)) digital(sb, d)

        // Zeiger
        if (usesAnalog(d)) {
            val w = Geo.HAND_W
            val x = (Geo.SIZE - w) / 2
            val geo = "x=\"$x\" y=\"0\" width=\"$w\" height=\"450\" pivotX=\"0.5\" pivotY=\"0.5\""
            sb.append("    <AnalogClock x=\"0\" y=\"0\" width=\"450\" height=\"450\">\n")
            sb.append("      <Variant mode=\"AMBIENT\" target=\"alpha\" value=\"200\"/>\n")
            sb.append("      <HourHand resource=\"hand_h\" $geo/>\n")
            sb.append("      <MinuteHand resource=\"hand_m\" $geo/>\n")
            if (d.secondMode != SecondMode.OFF) {
                sb.append("      <SecondHand resource=\"hand_s\" $geo>\n")
                sb.append("        ").append(AMB_HIDE).append("\n")
                if (d.secondMode == SecondMode.SWEEP) {
                    sb.append("        <Sweep frequency=\"15\"/>\n")
                } else {
                    sb.append("        <Tick duration=\"0.2\" strength=\"0.5\"/>\n")
                }
                sb.append("      </SecondHand>\n")
            }
            sb.append("    </AnalogClock>\n")
            if (d.centerCap) {
                sb.append("    <PartDraw x=\"213\" y=\"213\" width=\"24\" height=\"24\" name=\"cap\">\n")
                sb.append("      <Variant mode=\"AMBIENT\" target=\"alpha\" value=\"200\"/>\n")
                sb.append("      <Ellipse x=\"0\" y=\"0\" width=\"24\" height=\"24\">\n")
                sb.append("        <Fill color=\"${Geo.hex(d.handColor)}\"/>\n      </Ellipse>\n")
                sb.append("      <Ellipse x=\"7\" y=\"7\" width=\"10\" height=\"10\">\n")
                sb.append("        <Fill color=\"#FF000000\"/>\n      </Ellipse>\n")
                sb.append("    </PartDraw>\n")
            }
        }

        sb.append("  </Scene>\n</WatchFace>\n")
        return sb.toString()
    }

    // ---------------------------------------------------------------- Digital

    /** Stundenquelle je nach 12/24-Einstellung; bei "Wie Uhr" beide mit Bedingung. */
    private fun withHour(sb: StringBuilder, indent: String, d: Design, body: (String, String) -> Unit) {
        when (d.hourMode) {
            HourMode.H24 -> body("[HOUR_0_23_Z]", indent)
            HourMode.H12 -> body("[HOUR_1_12_Z]", indent)
            HourMode.SYSTEM -> {
                sb.append("$indent<Group x=\"0\" y=\"0\" width=\"450\" height=\"450\" name=\"hour_switch\">\n")
                sb.append("$indent  <Condition>\n$indent    <Expressions>\n")
                sb.append("$indent      <Expression name=\"is24\"><![CDATA[[IS_24_HOUR_MODE] == 1]]></Expression>\n")
                sb.append("$indent    </Expressions>\n$indent    <Compare expression=\"is24\">\n")
                body("[HOUR_0_23_Z]", "$indent      ")
                sb.append("$indent    </Compare>\n$indent    <Default>\n")
                body("[HOUR_1_12_Z]", "$indent      ")
                sb.append("$indent    </Default>\n$indent  </Condition>\n$indent</Group>\n")
            }
        }
    }

    private fun font(d: Design, size: Int, color: Int, bold: Boolean): String =
        "<Font ${Geo.fontAttrs(d.font, bold)} size=\"$size\" " +
            "slant=\"NORMAL\" color=\"${Geo.hex(color)}\">"

    /** Uhrzeit als gebogener Text am rechten oberen Rand. */
    private fun edgeTime(sb: StringBuilder, d: Design) {
        val size = Math.round(d.digitalSize.px * 0.7f)
        sb.append("    <Group x=\"0\" y=\"0\" width=\"450\" height=\"450\" name=\"edge_time\">\n")
        sb.append("      <Variant mode=\"AMBIENT\" target=\"alpha\" value=\"200\"/>\n")
        withHour(sb, "      ", d) { hour, ind ->
            sb.append("$ind<PartText x=\"0\" y=\"0\" width=\"450\" height=\"450\">\n")
            sb.append("$ind  <TextCircular centerX=\"225\" centerY=\"225\" width=\"${450 - size - 24}\" height=\"${450 - size - 24}\" ")
                .append("startAngle=\"8\" endAngle=\"100\" direction=\"CLOCKWISE\" align=\"START\">\n")
            sb.append("$ind    ").append(font(d, size, d.digitalColor, d.digitalBold)).append("\n")
            sb.append("$ind      <Template><![CDATA[%s %s]]><Parameter expression=\"$hour\"/><Parameter expression=\"[MINUTE_Z]\"/></Template>\n")
            sb.append("$ind    </Font>\n$ind  </TextCircular>\n$ind</PartText>\n")
        }
        sb.append("    </Group>\n")
    }

    /** Jede Ziffer einzeln in eigener Farbe. */
    private fun rainbowTime(sb: StringBuilder, d: Design) {
        val size = Geo.digitalFontPx(d)
        val cy = Geo.digitalCenterY(d.digitalPos)
        val h = Math.round(size * 1.2f)
        val adv = Math.round(size * 0.62f)
        val colors = Geo.rainbowColors
        // (Quelle, Stelle, x-Mitte, y-Mitte)
        val stacked = d.digitalFormat == DigitalFormat.STACKED
        val off = Math.round(size * 0.46f)
        fun cells(hour: String): List<List<Any>> = if (stacked) listOf(
            listOf(hour, 0, 225 - adv / 2, cy - off), listOf(hour, 1, 225 + adv / 2, cy - off),
            listOf("[MINUTE_Z]", 0, 225 - adv / 2, cy + off), listOf("[MINUTE_Z]", 1, 225 + adv / 2, cy + off),
        ) else listOf(
            listOf(hour, 0, 225 - adv * 2 + adv / 4, cy), listOf(hour, 1, 225 - adv + adv / 4, cy),
            listOf("[MINUTE_Z]", 0, 225 + adv - adv / 4, cy), listOf("[MINUTE_Z]", 1, 225 + adv * 2 - adv / 4, cy),
        )
        sb.append("    <Group x=\"0\" y=\"0\" width=\"450\" height=\"450\" name=\"rainbow_time\">\n")
        sb.append("      <Variant mode=\"AMBIENT\" target=\"alpha\" value=\"200\"/>\n")
        withHour(sb, "      ", d) { hour, ind ->
            cells(hour).forEachIndexed { i, c ->
                val src = c[0] as String
                val pos = c[1] as Int
                val x = (c[2] as Int) - adv
                val y = (c[3] as Int) - h / 2
                sb.append("$ind<PartText x=\"$x\" y=\"$y\" width=\"${adv * 2}\" height=\"$h\">\n")
                sb.append("$ind  <Text align=\"CENTER\">\n")
                sb.append("$ind    ").append(font(d, size, colors[i % colors.size], d.digitalBold)).append("\n")
                sb.append("$ind      <Template><![CDATA[%s]]><Parameter expression=\"subText($src, $pos, ${pos + 1})\"/></Template>\n")
                sb.append("$ind    </Font>\n$ind  </Text>\n$ind</PartText>\n")
            }
            if (!stacked) {
                sb.append("$ind<PartText x=\"${225 - adv / 2}\" y=\"${cy - h / 2}\" width=\"$adv\" height=\"$h\">\n")
                sb.append("$ind  <Text align=\"CENTER\">\n$ind    ").append(font(d, size, d.digitalColor, d.digitalBold)).append("\n")
                sb.append("$ind      <Template><![CDATA[%s]]><Parameter expression=\"&quot;:&quot;\"/></Template>\n$ind    </Font>\n$ind  </Text>\n$ind</PartText>\n")
            }
        }
        sb.append("    </Group>\n")
    }

    /** Datum über und Sekunden unter der Digitaluhr. */
    private fun digitalExtras(sb: StringBuilder, d: Design) {
        val size = Geo.digitalFontPx(d)
        val cy = Geo.digitalCenterY(d.digitalPos)
        val top = cy - Math.round(size * 0.6f) - 26
        val bottom = cy + Math.round(size * 0.6f) + 2
        text(sb, "    ", 125, top, 200, 24, 18, d, d.textColor, "%s %s", listOf("[DAY_OF_WEEK_S]", "[DAY]"), 0, "digital_date")
        text(sb, "    ", 175, bottom, 100, 24, 17, d, d.accent, "%s", listOf("[SECOND_Z]"), 0, "digital_seconds")
    }

    private fun digital(sb: StringBuilder, d: Design) {
        if (d.digitalPos == DigitalPos.EDGE) {
            edgeTime(sb, d)
            return
        }
        if (d.digitalExtras) digitalExtras(sb, d)
        if (d.rainbow && d.digitalFormat != DigitalFormat.HMS) {
            rainbowTime(sb, d)
            return
        }
        val size = Geo.digitalFontPx(d)
        val cy = Geo.digitalCenterY(d.digitalPos)
        val h = Math.round(size * 1.2f)
        val font = "<Font ${Geo.fontAttrs(d.font, d.digitalBold)} size=\"$size\" " +
            "slant=\"NORMAL\" color=\"${Geo.hex(d.digitalColor)}\"/>"
        fun timeText(format: String, centerY: Int) {
            sb.append("      <TimeText format=\"$format\" hourFormat=\"${d.hourMode.wff}\" align=\"CENTER\" ")
                .append("x=\"0\" y=\"${centerY - h / 2}\" width=\"450\" height=\"$h\">\n")
            sb.append("        ").append(font).append("\n      </TimeText>\n")
        }
        sb.append("    <DigitalClock x=\"0\" y=\"0\" width=\"450\" height=\"450\">\n")
        sb.append("      <Variant mode=\"AMBIENT\" target=\"alpha\" value=\"200\"/>\n")
        when (d.digitalFormat) {
            DigitalFormat.HM -> timeText("hh:mm", cy)
            DigitalFormat.HMS -> timeText("hh:mm:ss", cy)
            DigitalFormat.STACKED -> {
                val off = Math.round(size * 0.46f)
                timeText("hh", cy - off)
                timeText("mm", cy + off)
            }
        }
        sb.append("    </DigitalClock>\n")
    }

    // ------------------------------------------------------------ Textzeilen

    private fun line(sb: StringBuilder, d: Design, kind: LineKind, y: Int, name: String, ambientAlpha: Int) {
        if (kind == LineKind.NONE) return
        val x = Geo.LINE_X
        val w = Geo.LINE_W
        val h = Geo.LINE_H
        if (kind == LineKind.COMPLICATION) {
            sb.append("    <ComplicationSlot x=\"$x\" y=\"$y\" width=\"$w\" height=\"$h\" slotId=\"$name\" ")
                .append("displayName=\"slot_$name\" supportedTypes=\"LONG_TEXT SHORT_TEXT EMPTY\">\n")
            sb.append("      <Variant mode=\"AMBIENT\" target=\"alpha\" value=\"$ambientAlpha\"/>\n")
            sb.append("      <DefaultProviderPolicy defaultSystemProvider=\"NEXT_EVENT\" defaultSystemProviderType=\"LONG_TEXT\"/>\n")
            sb.append("      <BoundingRoundBox x=\"0\" y=\"0\" width=\"$w\" height=\"$h\" cornerRadius=\"12\" outlinePadding=\"2\"/>\n")
            sb.append("      <Complication type=\"LONG_TEXT\">\n")
            sb.append("        <Condition>\n          <Expressions>\n")
            sb.append("            <Expression name=\"hasTitle\"><![CDATA[[COMPLICATION.TITLE] != null]]></Expression>\n")
            sb.append("          </Expressions>\n          <Compare expression=\"hasTitle\">\n")
            text(sb, "            ", 0, 0, w, h, Geo.LINE_FONT, d, d.textColor, "%s  %s",
                listOf("[COMPLICATION.TITLE]", "[COMPLICATION.TEXT]"), null)
            sb.append("          </Compare>\n          <Default>\n")
            text(sb, "            ", 0, 0, w, h, Geo.LINE_FONT, d, d.textColor, "%s", listOf("[COMPLICATION.TEXT]"), null)
            sb.append("          </Default>\n        </Condition>\n      </Complication>\n")
            sb.append("      <Complication type=\"SHORT_TEXT\">\n")
            text(sb, "        ", 0, 0, w, h, Geo.LINE_FONT, d, d.textColor, "%s", listOf("[COMPLICATION.TEXT]"), null)
            sb.append("      </Complication>\n    </ComplicationSlot>\n")
            return
        }
        val (template, params) = when (kind) {
            LineKind.DATE_LONG -> "%s, %s. %s" to listOf("[DAY_OF_WEEK_F]", "[DAY]", "[MONTH_S]")
            LineKind.DATE_SHORT -> "%s %s.%s." to listOf("[DAY_OF_WEEK_S]", "[DAY_Z]", "[MONTH_Z]")
            LineKind.STEPS -> "%s Schritte" to listOf("[STEP_COUNT]")
            LineKind.HEART -> "%s bpm" to listOf("[HEART_RATE]")
            LineKind.BATTERY -> "Akku %s%s" to listOf("[BATTERY_PERCENT]", "&quot;%&quot;")
            LineKind.WEATHER -> "%s° %s" to listOf("[WEATHER.TEMPERATURE]", "[WEATHER.CONDITION_NAME]")
            LineKind.NONE, LineKind.COMPLICATION -> "%s" to listOf("[DAY]")
        }
        text(sb, "    ", x, y, w, h, Geo.LINE_FONT, d, d.textColor, template, params, ambientAlpha, name)
    }

    // ------------------------------------------------------------ Infofelder

    private fun dataSlot(sb: StringBuilder, d: Design, pos: SlotPos, kind: SlotKind, ambientAlpha: Int) {
        val size = Geo.SLOT_D
        sb.append("    <Group x=\"${Geo.slotX(pos)}\" y=\"${Geo.slotY(pos)}\" width=\"$size\" height=\"$size\" name=\"slot_${pos.ordinal}\">\n")
        sb.append("      <Variant mode=\"AMBIENT\" target=\"alpha\" value=\"$ambientAlpha\"/>\n")
        if (Geo.hasProgress(kind, d)) {
            val expr = when (kind) {
                SlotKind.STEPS -> "clamp([STEP_PERCENT], 0, 100) * 3.6"
                SlotKind.BATTERY -> "clamp([BATTERY_PERCENT], 0, 100) * 3.6"
                SlotKind.HEART -> "clamp([HEART_RATE], 0, 200) / 200 * 360"
                SlotKind.WEATHER -> "(clamp([WEATHER.TEMPERATURE], -10, 40) + 10) / 50 * 360"
                SlotKind.DAY_OF_YEAR -> "[DAY_OF_YEAR] / 366 * 360"
                SlotKind.WEEKDAY -> "[DAY_OF_WEEK] / 7 * 360"
                SlotKind.DATE -> "[DAY] / 31 * 360"
                else -> "[SECOND] * 6"
            }
            progressArc(sb, "      ", Geo.slotColor(kind, d), expr, 0f)
        }
        val hasCaption = kind.caption.isNotEmpty() || kind == SlotKind.DATE
        val valueY = if (hasCaption) 28 else 22
        if (kind == SlotKind.DATE) {
            text(sb, "      ", 6, 12, size - 12, 20, 14, d, Geo.slotColor(kind, d), "%s", listOf("[DAY_OF_WEEK_S]"), null)
        }
        val (template, params) = when (kind) {
            SlotKind.STEPS -> "%s" to listOf("[STEP_COUNT]")
            SlotKind.HEART -> "%s" to listOf("[HEART_RATE]")
            SlotKind.BATTERY -> "%s" to listOf("[BATTERY_PERCENT]")
            SlotKind.DATE -> "%s" to listOf("[DAY]")
            SlotKind.WEEKDAY -> "%s" to listOf("[DAY_OF_WEEK_S]")
            SlotKind.WEEK -> "%s" to listOf("[WEEK_IN_YEAR]")
            SlotKind.SECONDS -> "%s" to listOf("[SECOND_Z]")
            SlotKind.WEATHER -> "%s°" to listOf("[WEATHER.TEMPERATURE]")
            SlotKind.NOTIFICATIONS -> "%s" to listOf("[UNREAD_NOTIFICATION_COUNT]")
            else -> "%s" to listOf("[DAY_OF_YEAR]")
        }
        text(sb, "      ", 4, valueY, size - 8, 40, 24, d, d.textColor, template, params, null)
        sb.append("    </Group>\n")
    }

    internal fun roundComplication(
        sb: StringBuilder, d: Design, pos: SlotPos, ambientAlpha: Int,
        fixedProvider: Pair<String, String>? = null, color: Int = d.accent,
    ) {
        val size = Geo.SLOT_D
        val provider = fixedProvider?.first ?: defaultProviders[pos.ordinal % defaultProviders.size]
        val providerType = fixedProvider?.second ?: "SHORT_TEXT"
        val tint = Geo.hex(d.textColor)
        sb.append("    <ComplicationSlot x=\"${Geo.slotX(pos)}\" y=\"${Geo.slotY(pos)}\" width=\"$size\" height=\"$size\" ")
            .append("slotId=\"${pos.ordinal}\" displayName=\"slot_${pos.ordinal}\" ")
            .append("supportedTypes=\"SHORT_TEXT RANGED_VALUE GOAL_PROGRESS SMALL_IMAGE MONOCHROMATIC_IMAGE EMPTY\">\n")
        sb.append("      <Variant mode=\"AMBIENT\" target=\"alpha\" value=\"$ambientAlpha\"/>\n")
        sb.append("      <DefaultProviderPolicy defaultSystemProvider=\"$provider\" defaultSystemProviderType=\"$providerType\"/>\n")
        sb.append("      <BoundingOval x=\"0\" y=\"0\" width=\"$size\" height=\"$size\" outlinePadding=\"2\"/>\n")

        // Kurztext: Symbol + Text, Titel + Text oder nur Text
        sb.append("      <Complication type=\"SHORT_TEXT\">\n")
        sb.append("        <Condition>\n          <Expressions>\n")
        sb.append("            <Expression name=\"hasIcon\"><![CDATA[[COMPLICATION.MONOCHROMATIC_IMAGE] != null]]></Expression>\n")
        sb.append("            <Expression name=\"hasTitle\"><![CDATA[[COMPLICATION.TITLE] != null]]></Expression>\n")
        sb.append("          </Expressions>\n          <Compare expression=\"hasIcon\">\n")
        sb.append("            <PartImage x=\"30\" y=\"9\" width=\"24\" height=\"24\" tintColor=\"$tint\">\n")
        sb.append("              <Image resource=\"[COMPLICATION.MONOCHROMATIC_IMAGE]\"/>\n            </PartImage>\n")
        text(sb, "            ", 6, 34, size - 12, 34, 22, d, d.textColor, "%s", listOf("[COMPLICATION.TEXT]"), null)
        sb.append("          </Compare>\n          <Compare expression=\"hasTitle\">\n")
        text(sb, "            ", 8, 12, size - 16, 22, 14, d, d.accent, "%s", listOf("[COMPLICATION.TITLE]"), null)
        text(sb, "            ", 6, 32, size - 12, 36, 22, d, d.textColor, "%s", listOf("[COMPLICATION.TEXT]"), null)
        sb.append("          </Compare>\n          <Default>\n")
        text(sb, "            ", 6, 22, size - 12, 40, 24, d, d.textColor, "%s", listOf("[COMPLICATION.TEXT]"), null)
        sb.append("          </Default>\n        </Condition>\n      </Complication>\n")

        // Wertebereich und Zielfortschritt: Bogen + Text oder Symbol
        fun rangeLike(type: String, expr: String) {
            sb.append("      <Complication type=\"$type\">\n")
            progressArc(sb, "        ", d.accent, expr, 0f)
            sb.append("        <Condition>\n          <Expressions>\n")
            sb.append("            <Expression name=\"hasText\"><![CDATA[[COMPLICATION.TEXT] != null]]></Expression>\n")
            sb.append("            <Expression name=\"hasIcon\"><![CDATA[[COMPLICATION.MONOCHROMATIC_IMAGE] != null]]></Expression>\n")
            sb.append("          </Expressions>\n          <Compare expression=\"hasText\">\n")
            text(sb, "            ", 10, 22, size - 20, 40, 22, d, d.textColor, "%s", listOf("[COMPLICATION.TEXT]"), null)
            sb.append("          </Compare>\n          <Compare expression=\"hasIcon\">\n")
            sb.append("            <PartImage x=\"24\" y=\"24\" width=\"36\" height=\"36\" tintColor=\"$tint\">\n")
            sb.append("              <Image resource=\"[COMPLICATION.MONOCHROMATIC_IMAGE]\"/>\n            </PartImage>\n")
            sb.append("          </Compare>\n        </Condition>\n      </Complication>\n")
        }
        rangeLike(
            "RANGED_VALUE",
            "(clamp([COMPLICATION.RANGED_VALUE_VALUE], [COMPLICATION.RANGED_VALUE_MIN], [COMPLICATION.RANGED_VALUE_MAX]) - " +
                "[COMPLICATION.RANGED_VALUE_MIN]) / ([COMPLICATION.RANGED_VALUE_MAX] - [COMPLICATION.RANGED_VALUE_MIN]) * 360",
        )
        rangeLike(
            "GOAL_PROGRESS",
            "clamp([COMPLICATION.GOAL_PROGRESS_VALUE], 0, [COMPLICATION.GOAL_PROGRESS_TARGET_VALUE]) / " +
                "[COMPLICATION.GOAL_PROGRESS_TARGET_VALUE] * 360",
        )

        sb.append("      <Complication type=\"SMALL_IMAGE\">\n")
        sb.append("        <PartImage x=\"14\" y=\"14\" width=\"56\" height=\"56\">\n")
        sb.append("          <Image resource=\"[COMPLICATION.SMALL_IMAGE]\"/>\n        </PartImage>\n")
        sb.append("      </Complication>\n")
        sb.append("      <Complication type=\"MONOCHROMATIC_IMAGE\">\n")
        sb.append("        <PartImage x=\"22\" y=\"22\" width=\"40\" height=\"40\" tintColor=\"$tint\">\n")
        sb.append("          <Image resource=\"[COMPLICATION.MONOCHROMATIC_IMAGE]\"/>\n        </PartImage>\n")
        sb.append("      </Complication>\n")
        sb.append("    </ComplicationSlot>\n")
    }

    private fun photoPart(sb: StringBuilder, d: Design) {
        // Foto-Hintergrund: Foto, darüber Abdunklung; "bg" enthält dann nur Muster, Index und Rahmen.
        val r = photoRect(d)
        val geo = "x=\"${r[0]}\" y=\"${r[1]}\" width=\"${r[2]}\" height=\"${r[3]}\""
        sb.append("    <Group x=\"0\" y=\"0\" width=\"450\" height=\"450\" name=\"photo\">\n")
        sb.append("      ").append(AMB_HIDE).append("\n")
        if (d.photoShape != PhotoShape.FULL) {
            sb.append("      <PartImage $geo renderMode=\"MASK\">\n")
            sb.append("        <Image resource=\"photo_mask\"/>\n      </PartImage>\n")
        }
        sb.append("      <PartImage $geo>\n")
        if (d.photo == PhotoMode.MULTI) {
            sb.append("        <Photos source=\"[CONFIGURATION.photoConfig]\" defaultImageResource=\"photo_default\" ")
                .append("change=\"ON_VISIBLE TAP\" changeAfterEvery=\"3\"/>\n")
        } else {
            sb.append("        <Photos source=\"[CONFIGURATION.photoConfig]\" defaultImageResource=\"photo_default\" change=\"TAP\"/>\n")
        }
        sb.append("      </PartImage>\n    </Group>\n")
        if (d.photoShape == PhotoShape.FULL && d.photoDim != PhotoDim.NONE) {
            sb.append("    <PartDraw x=\"0\" y=\"0\" width=\"450\" height=\"450\" name=\"photo_dim\" alpha=\"${d.photoDim.alpha}\">\n")
            sb.append("      ").append(AMB_HIDE).append("\n")
            sb.append("      <Rectangle x=\"0\" y=\"0\" width=\"450\" height=\"450\">\n")
            sb.append("        <Fill color=\"#FF000000\"/>\n      </Rectangle>\n    </PartDraw>\n")
        }
    }

    /**
     * Rechteckiges App-Feld, das den Wert als Text zeigt (für die fertigen Stile).
     * [provider] null = Feld ist zunächst leer und wird auf der Uhr belegt.
     */
    internal fun textComplication(
        sb: StringBuilder, ind: String, slotId: String, label: String,
        x: Int, y: Int, w: Int, h: Int, provider: Pair<String, String>?,
        fontAttrs: String, size: Float, color: Int, align: String, ambientAlpha: Int,
    ) {
        val font = "<Font $fontAttrs size=\"$size\" color=\"${Geo.hex(color)}\">"
        fun txt(i: String, tpl: String, params: List<String>, tx: Int = 0, tw: Int = w) {
            sb.append("$i<PartText x=\"$tx\" y=\"0\" width=\"$tw\" height=\"$h\">\n")
            sb.append("$i  <Text align=\"$align\" ellipsis=\"TRUE\">\n$i    $font<Template><![CDATA[$tpl]]>")
            params.forEach { sb.append("<Parameter expression=\"$it\"/>") }
            sb.append("</Template></Font>\n$i  </Text>\n$i</PartText>\n")
        }
        sb.append("$ind<ComplicationSlot x=\"$x\" y=\"$y\" width=\"$w\" height=\"$h\" slotId=\"$slotId\" displayName=\"$label\" ")
            .append("supportedTypes=\"SHORT_TEXT RANGED_VALUE GOAL_PROGRESS LONG_TEXT MONOCHROMATIC_IMAGE EMPTY\">\n")
        sb.append("$ind  <Variant mode=\"AMBIENT\" target=\"alpha\" value=\"$ambientAlpha\"/>\n")
        val (p, t) = provider ?: ("EMPTY" to "EMPTY")
        sb.append("$ind  <DefaultProviderPolicy defaultSystemProvider=\"$p\" defaultSystemProviderType=\"$t\"/>\n")
        sb.append("$ind  <BoundingRoundBox x=\"0\" y=\"0\" width=\"$w\" height=\"$h\" cornerRadius=\"${h / 2}\" outlinePadding=\"2\"/>\n")
        val tint = Geo.hex(color)
        val icon = (h * 0.8f).toInt()
        // Kurztext: mit Symbol (Symbol + Text), mit Titel (Text + Titel) oder nur Text
        sb.append("$ind  <Complication type=\"SHORT_TEXT\">\n$ind    <Condition>\n$ind      <Expressions>\n")
        sb.append("$ind        <Expression name=\"hasIcon\"><![CDATA[[COMPLICATION.MONOCHROMATIC_IMAGE] != null]]></Expression>\n")
        sb.append("$ind        <Expression name=\"hasTitle\"><![CDATA[[COMPLICATION.TITLE] != null]]></Expression>\n")
        sb.append("$ind      </Expressions>\n$ind      <Compare expression=\"hasIcon\">\n")
        val iconX = when (align) { "START" -> 0; "END" -> w - icon; else -> 0 }
        val textX = when (align) { "START" -> icon + 4; else -> 0 }
        val textW = when (align) { "START", "END" -> w - icon - 4; else -> w }
        if (align != "CENTER") {
            sb.append("$ind        <PartImage x=\"$iconX\" y=\"${(h - icon) / 2}\" width=\"$icon\" height=\"$icon\" tintColor=\"$tint\">\n")
            sb.append("$ind          <Image resource=\"[COMPLICATION.MONOCHROMATIC_IMAGE]\"/>\n$ind        </PartImage>\n")
        }
        txt("$ind        ", "%s", listOf("[COMPLICATION.TEXT]"), textX, textW)
        sb.append("$ind      </Compare>\n$ind      <Compare expression=\"hasTitle\">\n")
        txt("$ind        ", "%s %s", listOf("[COMPLICATION.TEXT]", "[COMPLICATION.TITLE]"))
        sb.append("$ind      </Compare>\n$ind      <Default>\n")
        txt("$ind        ", "%s", listOf("[COMPLICATION.TEXT]"))
        sb.append("$ind      </Default>\n$ind    </Condition>\n$ind  </Complication>\n")
        for (type in listOf("RANGED_VALUE", "GOAL_PROGRESS", "LONG_TEXT")) {
            sb.append("$ind  <Complication type=\"$type\">\n")
            txt("$ind    ", "%s", listOf("[COMPLICATION.TEXT]"))
            sb.append("$ind  </Complication>\n")
        }
        sb.append("$ind  <Complication type=\"MONOCHROMATIC_IMAGE\">\n")
        val ix = when (align) { "START" -> 0; "END" -> w - icon; else -> (w - icon) / 2 }
        sb.append("$ind    <PartImage x=\"$ix\" y=\"${(h - icon) / 2}\" width=\"$icon\" height=\"$icon\" tintColor=\"$tint\">\n")
        sb.append("$ind      <Image resource=\"[COMPLICATION.MONOCHROMATIC_IMAGE]\"/>\n$ind    </PartImage>\n$ind  </Complication>\n")
        sb.append("$ind</ComplicationSlot>\n")
    }

    // ------------------------------------------------------------- Randbögen

    fun arcValueExpr(kind: ArcKind): String = when (kind) {
        ArcKind.STEPS -> "clamp([STEP_PERCENT], 0, 100) / 100"
        ArcKind.HEART -> "clamp([HEART_RATE], 0, 200) / 200"
        ArcKind.BATTERY -> "clamp([BATTERY_PERCENT], 0, 100) / 100"
        ArcKind.SECONDS -> "[SECOND] / 60"
        ArcKind.DAY -> "([HOUR_0_23] * 60 + [MINUTE]) / 1440"
        ArcKind.NONE -> "0"
    }

    private fun arcs(sb: StringBuilder, d: Design, ambientAlpha: Int) {
        ArcPos.entries.forEach { pos ->
            val kind = d.arc(pos)
            if (kind == ArcKind.NONE) return@forEach
            val start = pos.startDeg
            val span = Geo.ARC_SPAN
            val color = Geo.arcColor(pos.ordinal, d)
            sb.append("    <PartDraw x=\"0\" y=\"0\" width=\"450\" height=\"450\" name=\"arc_${pos.ordinal}\">\n")
            sb.append("      <Variant mode=\"AMBIENT\" target=\"alpha\" value=\"$ambientAlpha\"/>\n")
            sb.append("      <Arc centerX=\"225\" centerY=\"225\" width=\"${Geo.ARC_D}\" height=\"${Geo.ARC_D}\" startAngle=\"$start\" endAngle=\"${start + span}\">\n")
            sb.append("        <Stroke color=\"${Geo.hex(color)}\" thickness=\"10\" cap=\"ROUND\"/>\n")
            sb.append("        <Transform target=\"endAngle\" value=\"$start + $span * ${arcValueExpr(kind)}\"/>\n")
            sb.append("      </Arc>\n    </PartDraw>\n")
            if (d.arcLabels) {
                val mid = Math.toRadians((start + span / 2.0) - 90.0)
                val cx = Math.round(225 + 166 * Math.cos(mid)).toInt()
                val cy = Math.round(225 + 166 * Math.sin(mid)).toInt()
                val (template, params) = when (kind) {
                    ArcKind.STEPS -> "%s" to listOf("[STEP_COUNT]")
                    ArcKind.HEART -> "%s" to listOf("[HEART_RATE]")
                    ArcKind.BATTERY -> "%s%s" to listOf("[BATTERY_PERCENT]", "&quot;%&quot;")
                    ArcKind.SECONDS -> "%s" to listOf("[SECOND_Z]")
                    else -> "%s:%s" to listOf("[HOUR_0_23_Z]", "[MINUTE_Z]")
                }
                text(sb, "    ", cx - 36, cy - 12, 72, 24, 17, d, color, template, params, ambientAlpha, "arc_label_${pos.ordinal}")
            }
        }
    }

    /** Fläche des Fotos (x, y, Breite, Höhe). */
    fun photoRect(d: Design): IntArray = when (d.photoShape) {
        PhotoShape.FULL -> intArrayOf(0, 0, 450, 450)
        PhotoShape.FRAME -> intArrayOf(150, 92, 150, 210)
        PhotoShape.CIRCLE -> intArrayOf(95, 95, 260, 260)
    }

    // --------------------------------------------------------------- Bausteine

    private fun progressArc(sb: StringBuilder, indent: String, color: Int, expr: String, start: Float) {
        val size = Geo.SLOT_D
        val c = size / 2
        val dia = size - 8
        sb.append("$indent<PartDraw x=\"0\" y=\"0\" width=\"$size\" height=\"$size\">\n")
        sb.append("$indent  <Arc centerX=\"$c\" centerY=\"$c\" width=\"$dia\" height=\"$dia\" startAngle=\"${start.toInt()}\" endAngle=\"360\">\n")
        sb.append("$indent    <Stroke color=\"${Geo.hex(color)}\" thickness=\"5\" cap=\"ROUND\"/>\n")
        sb.append("$indent    <Transform target=\"endAngle\" value=\"$expr\"/>\n")
        sb.append("$indent  </Arc>\n$indent</PartDraw>\n")
    }

    private fun text(
        sb: StringBuilder, indent: String, x: Int, y: Int, w: Int, h: Int, fontPx: Int, d: Design,
        color: Int, template: String, params: List<String>, ambientAlpha: Int?, name: String? = null,
    ) {
        sb.append("$indent<PartText x=\"$x\" y=\"$y\" width=\"$w\" height=\"$h\"")
        if (name != null) sb.append(" name=\"$name\"")
        sb.append(">\n")
        if (ambientAlpha != null) {
            sb.append("$indent  <Variant mode=\"AMBIENT\" target=\"alpha\" value=\"$ambientAlpha\"/>\n")
        }
        sb.append("$indent  <Text align=\"CENTER\" ellipsis=\"TRUE\">\n")
        sb.append("$indent    <Font ${Geo.fontAttrs(d.font, false)} size=\"$fontPx\" color=\"${Geo.hex(color)}\">\n")
        sb.append("$indent      <Template><![CDATA[$template]]>")
        params.forEach { sb.append("<Parameter expression=\"$it\"/>") }
        sb.append("</Template>\n")
        sb.append("$indent    </Font>\n$indent  </Text>\n$indent</PartText>\n")
    }

    internal fun escape(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;")
}
