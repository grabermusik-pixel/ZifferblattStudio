package de.grabermusik.zifferblatt.wff

import de.grabermusik.zifferblatt.model.AodStyle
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
    fun usesDigital(d: Design): Boolean = d.digital || !d.analog
    fun usesPhoto(d: Design): Boolean = d.photo != PhotoMode.OFF

    /** Fotos gibt es erst ab Formatversion 4 (Wear OS 6); sonst genügt Version 2. */
    fun formatVersion(d: Design): Int = if (usesPhoto(d)) 4 else 2

    fun usesAodBackground(d: Design): Boolean = d.aodStyle != AodStyle.TIME_ONLY

    /** Namen der Bilder (ohne Endung), die das Dokument in res/drawable erwartet. */
    fun requiredImages(d: Design): List<String> {
        val out = mutableListOf("preview", "bg")
        if (usesPhoto(d)) out += "photo_default"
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
        sb.append("  <string name=\"face_name\">").append(escape(d.name)).append("</string>\n")
        SlotPos.entries.forEach { pos ->
            sb.append("  <string name=\"slot_").append(pos.ordinal).append("\">Feld ")
                .append(escape(pos.label)).append("</string>\n")
        }
        sb.append("  <string name=\"slot_line_top\">Zeile oben</string>\n")
        sb.append("  <string name=\"slot_line_bottom\">Zeile unten</string>\n")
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
      android:label="${escape(label)}"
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
        val sb = StringBuilder()
        val infoAmbient = if (d.aodStyle == AodStyle.FULL) 150 else 0
        sb.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n")
        sb.append("<WatchFace width=\"450\" height=\"450\">\n")
        sb.append("  <Metadata key=\"CLOCK_TYPE\" value=\"")
            .append(if (usesAnalog(d)) "ANALOG" else "DIGITAL").append("\"/>\n")
        sb.append("  <Metadata key=\"PREVIEW_TIME\" value=\"10:08:32\"/>\n")
        if (usesPhoto(d)) {
            sb.append("  <UserConfigurations>\n")
            sb.append("    <PhotosConfiguration id=\"photoConfig\" configType=\"")
                .append(if (d.photo == PhotoMode.MULTI) "MULTIPLE" else "SINGLE").append("\"/>\n")
            sb.append("  </UserConfigurations>\n")
        }
        sb.append("  <Scene backgroundColor=\"#FF000000\">\n")

        // Foto-Hintergrund: Foto, darüber Abdunklung; "bg" enthält dann nur Muster, Index und Rahmen.
        if (usesPhoto(d)) {
            sb.append("    <PartImage x=\"0\" y=\"0\" width=\"450\" height=\"450\" name=\"photo\">\n")
            sb.append("      ").append(AMB_HIDE).append("\n")
            if (d.photo == PhotoMode.MULTI) {
                sb.append("      <Photos source=\"[CONFIGURATION.photoConfig]\" defaultImageResource=\"photo_default\" ")
                    .append("change=\"ON_VISIBLE TAP\" changeAfterEvery=\"3\"/>\n")
            } else {
                sb.append("      <Photos source=\"[CONFIGURATION.photoConfig]\" defaultImageResource=\"photo_default\" change=\"TAP\"/>\n")
            }
            sb.append("    </PartImage>\n")
            if (d.photoDim != PhotoDim.NONE) {
                sb.append("    <PartDraw x=\"0\" y=\"0\" width=\"450\" height=\"450\" name=\"photo_dim\" alpha=\"${d.photoDim.alpha}\">\n")
                sb.append("      ").append(AMB_HIDE).append("\n")
                sb.append("      <Rectangle x=\"0\" y=\"0\" width=\"450\" height=\"450\">\n")
                sb.append("        <Fill color=\"#FF000000\"/>\n      </Rectangle>\n    </PartDraw>\n")
            }
        }

        // Hintergrund aktiv / Always-on
        sb.append("    <PartImage x=\"0\" y=\"0\" width=\"450\" height=\"450\" name=\"bg\">\n")
        sb.append("      ").append(AMB_HIDE).append("\n")
        sb.append("      <Image resource=\"bg\"/>\n    </PartImage>\n")
        if (usesAodBackground(d)) {
            sb.append("    <PartImage x=\"0\" y=\"0\" width=\"450\" height=\"450\" name=\"bg_aod\" alpha=\"0\">\n")
            sb.append("      <Variant mode=\"AMBIENT\" target=\"alpha\" value=\"255\"/>\n")
            sb.append("      <Image resource=\"bg_aod\"/>\n    </PartImage>\n")
        }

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

        // Textzeilen
        line(sb, d, d.lineTop, Geo.LINE_TOP_Y, "line_top", infoAmbient)
        line(sb, d, d.lineBottom, Geo.LINE_BOTTOM_Y, "line_bottom", infoAmbient)

        // Infofelder
        SlotPos.entries.forEach { pos ->
            when (val kind = d.slot(pos)) {
                SlotKind.EMPTY -> Unit
                SlotKind.COMPLICATION -> roundComplication(sb, d, pos, infoAmbient)
                else -> dataSlot(sb, d, pos, kind, infoAmbient)
            }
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

    private fun digital(sb: StringBuilder, d: Design) {
        val size = Geo.digitalFontPx(d)
        val cy = Geo.digitalCenterY(d.digitalPos)
        val h = Math.round(size * 1.2f)
        val font = "<Font family=\"${d.font.family}\" size=\"$size\" weight=\"${if (d.digitalBold) "BOLD" else "NORMAL"}\" " +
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
        if (Geo.hasProgress(kind)) {
            val expr = when (kind) {
                SlotKind.STEPS -> "clamp([STEP_PERCENT], 0, 100) * 3.6"
                SlotKind.BATTERY -> "clamp([BATTERY_PERCENT], 0, 100) * 3.6"
                else -> "[SECOND] * 6"
            }
            progressArc(sb, "      ", d.accent, expr, 0f)
        }
        val hasCaption = kind.caption.isNotEmpty() || kind == SlotKind.DATE
        val valueY = if (hasCaption) 28 else 22
        if (kind == SlotKind.DATE) {
            text(sb, "      ", 6, 12, size - 12, 20, 14, d, d.accent, "%s", listOf("[DAY_OF_WEEK_S]"), null)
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

    private fun roundComplication(sb: StringBuilder, d: Design, pos: SlotPos, ambientAlpha: Int) {
        val size = Geo.SLOT_D
        val provider = defaultProviders[pos.ordinal % defaultProviders.size]
        val tint = Geo.hex(d.textColor)
        sb.append("    <ComplicationSlot x=\"${Geo.slotX(pos)}\" y=\"${Geo.slotY(pos)}\" width=\"$size\" height=\"$size\" ")
            .append("slotId=\"${pos.ordinal}\" displayName=\"slot_${pos.ordinal}\" ")
            .append("supportedTypes=\"SHORT_TEXT RANGED_VALUE GOAL_PROGRESS SMALL_IMAGE MONOCHROMATIC_IMAGE EMPTY\">\n")
        sb.append("      <Variant mode=\"AMBIENT\" target=\"alpha\" value=\"$ambientAlpha\"/>\n")
        sb.append("      <DefaultProviderPolicy defaultSystemProvider=\"$provider\" defaultSystemProviderType=\"SHORT_TEXT\"/>\n")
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
        sb.append("$indent    <Font family=\"${d.font.family}\" size=\"$fontPx\" color=\"${Geo.hex(color)}\">\n")
        sb.append("$indent      <Template><![CDATA[$template]]>")
        params.forEach { sb.append("<Parameter expression=\"$it\"/>") }
        sb.append("</Template>\n")
        sb.append("$indent    </Font>\n$indent  </Text>\n$indent</PartText>\n")
    }

    private fun escape(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;")
}
