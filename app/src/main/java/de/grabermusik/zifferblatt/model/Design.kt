package de.grabermusik.zifferblatt.model

/*
 * Datenmodell eines Zifferblatts. Reines Kotlin ohne Android-Abhängigkeiten,
 * damit Modell und WFF-Erzeugung auch außerhalb der Uhr getestet werden können.
 */

enum class BgStyle(val label: String) {
    SOLID("Einfarbig"), LINEAR("Verlauf gerade"), RADIAL("Verlauf rund"), SWEEP("Verlauf Kegel")
}

enum class PhotoMode(val label: String) {
    OFF("Kein Foto"), SINGLE("Ein Foto"), MULTI("Mehrere, wechselnd")
}

enum class PhotoShape(val label: String) {
    FULL("Ganzer Hintergrund"), FRAME("Bild im Rahmen"), CIRCLE("Runder Ausschnitt")
}

enum class PhotoDim(val label: String, val alpha: Int) {
    NONE("Keine", 0), LIGHT("Leicht", 90), STRONG("Stark", 150)
}

enum class Pattern(val label: String) {
    NONE("Kein Muster"), RINGS("Ringe"), DOTS("Punkte"), GRID("Gitter"),
    RAYS("Strahlen"), STARS("Sterne"), WAVES("Wellen"), SWIRL("Strudel")
}

enum class Bezel(val label: String) {
    NONE("Kein Rand"), RING("Ring"), DOUBLE("Doppelring"), TRACK("Minutenbahn")
}

enum class IndexStyle(val label: String) {
    NONE("Kein Index"), TICKS_12("12 Striche"), TICKS_60("60 Striche"), DOTS("Punkte"),
    NUM_4("Zahlen 12-3-6-9"), NUM_12("Alle Zahlen"), ROMAN("Römisch"), MIXED("Striche + Zahlen"),
    SHAPES("Bunte Formen")
}

enum class HandStyle(val label: String) {
    CLASSIC("Klassisch"), MODERN("Modern"), SWORD("Schwert"), NEEDLE("Nadel"),
    BATON("Balken"), SKELETON("Skelett"), ARROW("Pfeil")
}

enum class SecondMode(val label: String) { OFF("Aus"), SWEEP("Gleitend"), TICK("Tickend") }

enum class DigitalPos(val label: String) { CENTER("Mitte"), TOP("Oben"), BOTTOM("Unten"), EDGE("Am Rand gebogen") }

enum class DigitalSize(val label: String, val px: Int) {
    S("Klein", 60), M("Mittel", 84), L("Groß", 108), XL("Riesig", 132)
}

enum class DigitalFormat(val label: String) {
    HM("Stunden:Minuten"), HMS("Mit Sekunden"), STACKED("Gestapelt")
}

/** [family] ist der Android-Name für die Vorschau, die wff-Werte gehen ins Zifferblatt. */
enum class FontStyle(
    val label: String, val family: String,
    val wffFamily: String = "SYNC_TO_DEVICE", val wffWeight: String = "NORMAL", val wffWidth: String = "NORMAL",
) {
    SANS("Standard", "sans-serif"),
    LIGHT("Dünn", "sans-serif-light", wffWeight = "LIGHT"),
    CONDENSED("Schmal", "sans-serif-condensed", wffWidth = "CONDENSED"),
    SERIF("Serifen", "serif", wffFamily = "serif"),
    MONO("Schreibmaschine", "monospace", wffFamily = "monospace"),
    BLACK("Extra fett", "sans-serif-black", wffWeight = "BLACK"),
}

/** Fertige Gestaltungsstile mit eigenem Aufbau; STANDARD ist der frei kombinierbare Baukasten. */
enum class FaceStyle(val label: String) {
    STANDARD("Baukasten (alles frei)"),
    LICHTKEIL("Lichtkeil"), SPEICHEN("Speichen"), RETRO("Retro Einzeiger"), AQUARELL("Aquarell"),
    TRIADE("Triade"), SCHALLPLATTE("Schallplatte"), WIRBEL("Wirbel"), SPIRALE("Spirale"),
    VIER_FELDER("Vier Felder"), UMRISS("Umriss"), LCD("LCD-Anzeige"), RINGE("Ringe"),
    STREIFEN("Streifen"), ANZEIGETAFEL("Anzeigetafel"), TORTE("Tortenstück"), GLEITEND("Gleitend"),
    PUNKTMATRIX("Punktmatrix"), FINSTERNIS("Finsternis"), DREHRINGE("Drehringe"),
}

enum class HourMode(val label: String, val wff: String) {
    SYSTEM("Wie Uhr", "SYNC_TO_DEVICE"), H12("12 Stunden", "12"), H24("24 Stunden", "24")
}

enum class SlotPos(val label: String, val angleDeg: Int) {
    TOP("Oben", -90), TOP_RIGHT("Oben rechts", -45), RIGHT("Rechts", 0),
    BOTTOM_RIGHT("Unten rechts", 45), BOTTOM("Unten", 90), BOTTOM_LEFT("Unten links", 135),
    LEFT("Links", 180), TOP_LEFT("Oben links", 225)
}

enum class SlotKind(val label: String, val caption: String, val sample: String) {
    EMPTY("Leer", "", ""),
    COMPLICATION("Andere App (wählbar)", "APP", "12"),
    STEPS("Schritte", "SCHRITTE", "6240"),
    HEART("Puls", "PULS", "68"),
    BATTERY("Akku", "AKKU %", "82"),
    DATE("Datum", "", "15"),
    WEEKDAY("Wochentag", "TAG", "Di"),
    WEEK("Kalenderwoche", "KW", "51"),
    SECONDS("Sekunden", "SEK", "32"),
    WEATHER("Temperatur", "WETTER", "4°"),
    NOTIFICATIONS("Benachrichtigungen", "NEU", "3"),
    DAY_OF_YEAR("Tag im Jahr", "JAHRESTAG", "349")
}

/** Fortschrittsbögen am äußeren Rand, je Viertel einer. */
enum class ArcKind(val label: String, val sample: String, val fraction: Float) {
    NONE("Kein Bogen", "", 0f),
    STEPS("Schritte", "6240", 0.62f),
    HEART("Puls", "68", 0.34f),
    BATTERY("Akku", "82%", 0.82f),
    SECONDS("Sekunden", "32", 0.53f),
    DAY("Tagesfortschritt", "Tag", 0.42f),
}

enum class ArcPos(val label: String, val startDeg: Int) {
    TOP_RIGHT("Bogen oben rechts", 20), BOTTOM_RIGHT("Bogen unten rechts", 110),
    BOTTOM_LEFT("Bogen unten links", 200), TOP_LEFT("Bogen oben links", 290)
}

enum class SlotFrame(val label: String) { NONE("Ohne Rahmen"), OUTLINE("Umrandet"), FILLED("Gefüllt") }

enum class LineKind(val label: String, val sample: String) {
    NONE("Leer", ""),
    DATE_LONG("Datum lang", "Dienstag, 15. Dez."),
    DATE_SHORT("Datum kurz", "Di. 15.12."),
    STEPS("Schritte", "6240 Schritte"),
    HEART("Puls", "68 bpm"),
    BATTERY("Akku", "Akku 82%"),
    WEATHER("Wetter", "4° Bewölkt"),
    COMPLICATION("Andere App (wählbar)", "Nächster Termin")
}

enum class AodStyle(val label: String) {
    FULL("Alles gedimmt"), TIME_INDEX("Zeit + Index"), TIME_ONLY("Nur Uhrzeit")
}

data class Design(
    val id: String,
    val name: String,
    val style: FaceStyle = FaceStyle.STANDARD,
    /** Flüssige Animationen; aus = Bewegung im Sekundentakt (spart Akku). */
    val motion: Boolean = true,
    // Hintergrund
    val bgStyle: BgStyle = BgStyle.SOLID,
    val bg1: Int = 0xFF101418.toInt(),
    val bg2: Int = 0xFF000000.toInt(),
    val photo: PhotoMode = PhotoMode.OFF,
    val photoDim: PhotoDim = PhotoDim.LIGHT,
    val photoShape: PhotoShape = PhotoShape.FULL,
    val pattern: Pattern = Pattern.NONE,
    val bezel: Bezel = Bezel.NONE,
    val innerTrack: Boolean = false,
    // Index
    val indexStyle: IndexStyle = IndexStyle.TICKS_12,
    val indexColor: Int = 0xFFFFFFFF.toInt(),
    // Analog
    val analog: Boolean = true,
    val handStyle: HandStyle = HandStyle.CLASSIC,
    val handColor: Int = 0xFFFFFFFF.toInt(),
    val secondMode: SecondMode = SecondMode.SWEEP,
    val secondColor: Int = 0xFFFF5252.toInt(),
    val centerCap: Boolean = true,
    // Digital
    val digital: Boolean = false,
    val digitalPos: DigitalPos = DigitalPos.CENTER,
    val digitalSize: DigitalSize = DigitalSize.L,
    val digitalFormat: DigitalFormat = DigitalFormat.HM,
    val font: FontStyle = FontStyle.SANS,
    val digitalBold: Boolean = false,
    val hourMode: HourMode = HourMode.SYSTEM,
    val digitalColor: Int = 0xFFFFFFFF.toInt(),
    val rainbow: Boolean = false,
    val digitalBox: Boolean = false,
    val digitalExtras: Boolean = false,
    // Infofelder (Reihenfolge wie SlotPos) und Textzeilen
    val slots: List<SlotKind> = List(SlotPos.entries.size) { SlotKind.EMPTY },
    val slotFrame: SlotFrame = SlotFrame.NONE,
    val slotRing: Boolean = false,
    val slotColors: Boolean = false,
    val arcs: List<ArcKind> = List(ArcPos.entries.size) { ArcKind.NONE },
    val arcLabels: Boolean = true,
    val lineTop: LineKind = LineKind.NONE,
    val lineBottom: LineKind = LineKind.NONE,
    val textColor: Int = 0xFFFFFFFF.toInt(),
    val accent: Int = 0xFF40C4FF.toInt(),
    // Bewegung
    val animSecondsArc: Boolean = false,
    val animOrbit: Boolean = false,
    val animPulse: Boolean = false,
    val animSpinner: Boolean = false,
    val animTilt: Boolean = false,
    // Always-on
    val aodStyle: AodStyle = AodStyle.TIME_INDEX,
) {
    fun slot(pos: SlotPos): SlotKind = slots.getOrElse(pos.ordinal) { SlotKind.EMPTY }

    fun withSlot(pos: SlotPos, kind: SlotKind): Design =
        copy(slots = List(SlotPos.entries.size) { if (it == pos.ordinal) kind else slots.getOrElse(it) { SlotKind.EMPTY } })

    fun arc(pos: ArcPos): ArcKind = arcs.getOrElse(pos.ordinal) { ArcKind.NONE }

    fun withArc(pos: ArcPos, kind: ArcKind): Design =
        copy(arcs = List(ArcPos.entries.size) { if (it == pos.ordinal) kind else arcs.getOrElse(it) { ArcKind.NONE } })

    val hasArcs: Boolean get() = arcs.any { it != ArcKind.NONE }

    val hasMotion: Boolean
        get() = animSecondsArc || animOrbit || animPulse || animSpinner || animTilt ||
            (analog && secondMode != SecondMode.OFF)
}

/** Gemeinsame Geometrie (450er-Raster) für Vorschau, Bilder und WFF. */
object Geo {
    const val SIZE = 450
    const val C = 225f
    const val SLOT_D = 84
    const val SLOT_R = 124f
    const val LINE_X = 100
    const val LINE_W = 250
    const val LINE_H = 32
    const val LINE_TOP_Y = 26
    const val LINE_BOTTOM_Y = 392
    const val LINE_FONT = 21
    const val HAND_W = 60
    const val TILT_PAD = 20

    fun slotCenterX(pos: SlotPos): Float = C + SLOT_R * Math.cos(Math.toRadians(pos.angleDeg.toDouble())).toFloat()
    fun slotCenterY(pos: SlotPos): Float = C + SLOT_R * Math.sin(Math.toRadians(pos.angleDeg.toDouble())).toFloat()
    fun slotX(pos: SlotPos): Int = Math.round(slotCenterX(pos) - SLOT_D / 2f)
    fun slotY(pos: SlotPos): Int = Math.round(slotCenterY(pos) - SLOT_D / 2f)

    fun digitalCenterY(pos: DigitalPos): Int = when (pos) {
        DigitalPos.CENTER, DigitalPos.EDGE -> 225
        DigitalPos.TOP -> 150
        DigitalPos.BOTTOM -> 300
    }

    /** Tatsächliche Schriftgröße der Digitaluhr. */
    fun digitalFontPx(d: Design): Int = when (d.digitalFormat) {
        DigitalFormat.HMS -> Math.round(d.digitalSize.px * 0.72f)
        DigitalFormat.STACKED -> Math.round(d.digitalSize.px * 0.82f)
        DigitalFormat.HM -> d.digitalSize.px
    }

    const val ARC_D = 426
    const val ARC_SPAN = 50

    fun hasProgress(kind: SlotKind, d: Design): Boolean = when (kind) {
        SlotKind.STEPS, SlotKind.BATTERY, SlotKind.SECONDS -> true
        SlotKind.HEART, SlotKind.WEATHER, SlotKind.DAY_OF_YEAR, SlotKind.WEEKDAY, SlotKind.DATE -> d.slotRing
        else -> false
    }

    /**
     * Infofelder mit passender System-Quelle werden als App-Feld angelegt: Sie zeigen zuerst den
     * gewählten Wert und lassen sich auf der Uhr gegen jede andere App tauschen.
     */
    fun providerFor(kind: SlotKind): Pair<String, String>? = when (kind) {
        SlotKind.STEPS -> "STEP_COUNT" to "SHORT_TEXT"
        SlotKind.HEART -> "HEART_RATE" to "SHORT_TEXT"
        SlotKind.BATTERY -> "WATCH_BATTERY" to "RANGED_VALUE"
        SlotKind.DATE -> "DAY_AND_DATE" to "SHORT_TEXT"
        SlotKind.WEEKDAY -> "DAY_OF_WEEK" to "SHORT_TEXT"
        SlotKind.NOTIFICATIONS -> "UNREAD_NOTIFICATION_COUNT" to "SHORT_TEXT"
        else -> null
    }

    /** Farbe eines Infofelds: je Wert eigene Farbe oder die Akzentfarbe. */
    fun slotColor(kind: SlotKind, d: Design): Int {
        if (!d.slotColors) return d.accent
        return when (kind) {
            SlotKind.STEPS -> 0xFF69F0AE.toInt()
            SlotKind.HEART -> 0xFFFF5252.toInt()
            SlotKind.BATTERY -> 0xFFFFD740.toInt()
            SlotKind.WEATHER -> 0xFF40C4FF.toInt()
            SlotKind.SECONDS -> 0xFFB388FF.toInt()
            SlotKind.DATE, SlotKind.WEEKDAY -> 0xFFFF80AB.toInt()
            else -> d.accent
        }
    }

    fun arcColor(index: Int, d: Design): Int = if (!d.slotColors) d.accent else
        listOf(0xFF69F0AE, 0xFFFF5252, 0xFFFFD740, 0xFF40C4FF)[index % 4].toInt()

    /** Bunte Ziffern (Regenbogen). */
    val rainbowColors: List<Int> = listOf(0xFFFF5252, 0xFFFFD740, 0xFF69F0AE, 0xFF40C4FF, 0xFFB388FF).map { it.toInt() }

    /** Rand des Index, rückt nach innen, wenn außen Bögen oder ein Rand liegen. */
    fun indexOuter(d: Design): Float = when {
        d.hasArcs -> 196f
        d.bezel != Bezel.NONE -> 202f
        else -> 212f
    }

    /** Ersetzt Umlaute usw., damit der Name im Paket nur einfache Zeichen enthält. */
    fun asciiName(name: String): String {
        val map = mapOf('ä' to "ae", 'ö' to "oe", 'ü' to "ue", 'Ä' to "Ae", 'Ö' to "Oe", 'Ü' to "Ue", 'ß' to "ss")
        val sb = StringBuilder()
        name.forEach { ch ->
            when {
                map.containsKey(ch) -> sb.append(map[ch])
                ch.code in 32..126 -> sb.append(ch)
                else -> sb.append('_')
            }
        }
        val s = sb.toString().trim()
        return (if (s.isEmpty()) "Zifferblatt" else s).take(60)
    }

    fun hex(color: Int): String = "#" + String.format("%08X", color)

    /** Font-Attribute für das Zifferblatt. */
    fun fontAttrs(font: FontStyle, bold: Boolean): String {
        val weight = if (bold) "BOLD" else font.wffWeight
        return "family=\"${font.wffFamily}\" weight=\"$weight\" width=\"${font.wffWidth}\""
    }
}
