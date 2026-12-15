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

enum class PhotoDim(val label: String, val alpha: Int) {
    NONE("Keine", 0), LIGHT("Leicht", 90), STRONG("Stark", 150)
}

enum class Pattern(val label: String) {
    NONE("Kein Muster"), RINGS("Ringe"), DOTS("Punkte"), GRID("Gitter"),
    RAYS("Strahlen"), STARS("Sterne"), WAVES("Wellen")
}

enum class Bezel(val label: String) {
    NONE("Kein Rand"), RING("Ring"), DOUBLE("Doppelring"), TRACK("Minutenbahn")
}

enum class IndexStyle(val label: String) {
    NONE("Kein Index"), TICKS_12("12 Striche"), TICKS_60("60 Striche"), DOTS("Punkte"),
    NUM_4("Zahlen 12-3-6-9"), NUM_12("Alle Zahlen"), ROMAN("Römisch"), MIXED("Striche + Zahlen")
}

enum class HandStyle(val label: String) {
    CLASSIC("Klassisch"), MODERN("Modern"), SWORD("Schwert"), NEEDLE("Nadel"),
    BATON("Balken"), SKELETON("Skelett"), ARROW("Pfeil")
}

enum class SecondMode(val label: String) { OFF("Aus"), SWEEP("Gleitend"), TICK("Tickend") }

enum class DigitalPos(val label: String) { CENTER("Mitte"), TOP("Oben"), BOTTOM("Unten") }

enum class DigitalSize(val label: String, val px: Int) {
    S("Klein", 60), M("Mittel", 84), L("Groß", 108), XL("Riesig", 132)
}

enum class DigitalFormat(val label: String) {
    HM("Stunden:Minuten"), HMS("Mit Sekunden"), STACKED("Gestapelt")
}

enum class FontStyle(val label: String, val family: String) {
    SANS("Standard", "SYNC_TO_DEVICE"), LIGHT("Dünn", "sans-serif-light"),
    CONDENSED("Schmal", "sans-serif-condensed"), SERIF("Serifen", "serif"),
    MONO("Schreibmaschine", "monospace"), BLACK("Extra fett", "sans-serif-black")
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
    // Hintergrund
    val bgStyle: BgStyle = BgStyle.SOLID,
    val bg1: Int = 0xFF101418.toInt(),
    val bg2: Int = 0xFF000000.toInt(),
    val photo: PhotoMode = PhotoMode.OFF,
    val photoDim: PhotoDim = PhotoDim.LIGHT,
    val pattern: Pattern = Pattern.NONE,
    val bezel: Bezel = Bezel.NONE,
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
    // Infofelder (Reihenfolge wie SlotPos) und Textzeilen
    val slots: List<SlotKind> = List(SlotPos.entries.size) { SlotKind.EMPTY },
    val slotFrame: SlotFrame = SlotFrame.NONE,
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
        DigitalPos.CENTER -> 225
        DigitalPos.TOP -> 150
        DigitalPos.BOTTOM -> 300
    }

    /** Tatsächliche Schriftgröße der Digitaluhr. */
    fun digitalFontPx(d: Design): Int = when (d.digitalFormat) {
        DigitalFormat.HMS -> Math.round(d.digitalSize.px * 0.72f)
        DigitalFormat.STACKED -> Math.round(d.digitalSize.px * 0.82f)
        DigitalFormat.HM -> d.digitalSize.px
    }

    fun hasProgress(kind: SlotKind): Boolean =
        kind == SlotKind.STEPS || kind == SlotKind.BATTERY || kind == SlotKind.SECONDS

    fun hex(color: Int): String = "#" + String.format("%08X", color)
}
