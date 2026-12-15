package de.grabermusik.zifferblatt.ui

import de.grabermusik.zifferblatt.model.AodStyle
import de.grabermusik.zifferblatt.model.ArcKind
import de.grabermusik.zifferblatt.model.ArcPos
import de.grabermusik.zifferblatt.model.PhotoShape
import de.grabermusik.zifferblatt.model.Bezel
import de.grabermusik.zifferblatt.model.BgStyle
import de.grabermusik.zifferblatt.model.Design
import de.grabermusik.zifferblatt.model.DigitalFormat
import de.grabermusik.zifferblatt.model.DigitalPos
import de.grabermusik.zifferblatt.model.DigitalSize
import de.grabermusik.zifferblatt.model.FaceStyle
import de.grabermusik.zifferblatt.model.FontStyle
import de.grabermusik.zifferblatt.model.HandStyle
import de.grabermusik.zifferblatt.model.HourMode
import de.grabermusik.zifferblatt.model.IndexStyle
import de.grabermusik.zifferblatt.model.LineKind
import de.grabermusik.zifferblatt.model.Pattern
import de.grabermusik.zifferblatt.model.PhotoDim
import de.grabermusik.zifferblatt.model.PhotoMode
import de.grabermusik.zifferblatt.model.SecondMode
import de.grabermusik.zifferblatt.model.SlotFrame
import de.grabermusik.zifferblatt.model.SlotKind
import de.grabermusik.zifferblatt.model.SlotPos

/** Beschreibt alle Einstellungen des Editors; die Oberfläche wird daraus erzeugt. */
sealed interface EditorItem {
    val title: String
}

class HeaderItem(override val title: String) : EditorItem

class ToggleItem(
    override val title: String,
    val get: (Design) -> Boolean,
    val set: (Design, Boolean) -> Design,
) : EditorItem

class ChoiceItem(
    val key: String,
    override val title: String,
    val options: List<String>,
    val get: (Design) -> Int,
    val set: (Design, Int) -> Design,
) : EditorItem

class ColorItem(
    val key: String,
    override val title: String,
    val get: (Design) -> Int,
    val set: (Design, Int) -> Design,
) : EditorItem

object EditorSpec {

    private inline fun <reified E : Enum<E>> choice(
        key: String,
        title: String,
        noinline label: (E) -> String,
        noinline get: (Design) -> E,
        noinline set: (Design, E) -> Design,
    ): ChoiceItem {
        val values = enumValues<E>()
        return ChoiceItem(key, title, values.map(label), { get(it).ordinal }, { d, i -> set(d, values[i]) })
    }

    private val styleChoice = ChoiceItem(
        "style", "Stil", FaceStyle.entries.map { it.label }, { it.style.ordinal }, { d, i -> d.copy(style = FaceStyle.entries[i]) },
    )

    /** Einstellungen für fertige Stile: Aufbau fest, Farben, Schrift und Bewegung frei. */
    val styleItems: List<EditorItem> = listOf(
        HeaderItem("Stil"),
        styleChoice,
        ToggleItem("Flüssige Animation", { it.motion }, { d, v -> d.copy(motion = v) }),
        HeaderItem("Farben"),
        ColorItem("bg1", "Hintergrund 1", { it.bg1 }, { d, v -> d.copy(bg1 = v) }),
        ColorItem("bg2", "Hintergrund 2", { it.bg2 }, { d, v -> d.copy(bg2 = v) }),
        ColorItem("accent", "Akzent", { it.accent }, { d, v -> d.copy(accent = v) }),
        ColorItem("digitalColor", "Ziffern", { it.digitalColor }, { d, v -> d.copy(digitalColor = v) }),
        ColorItem("textColor", "Text", { it.textColor }, { d, v -> d.copy(textColor = v) }),
        ColorItem("handColor", "Zeiger / Fläche", { it.handColor }, { d, v -> d.copy(handColor = v) }),
        ColorItem("secondColor", "Sekunde / Zweitfarbe", { it.secondColor }, { d, v -> d.copy(secondColor = v) }),
        HeaderItem("Zeit"),
        ChoiceItem("hourMode", "12/24 Stunden", HourMode.entries.map { it.label }, { it.hourMode.ordinal }, { d, i -> d.copy(hourMode = HourMode.entries[i]) }),
    )

    fun itemsFor(d: Design): List<EditorItem> = if (d.style == FaceStyle.STANDARD) items else styleItems

    val items: List<EditorItem> = buildList {
        add(HeaderItem("Stil"))
        add(styleChoice)
        add(HeaderItem("Hintergrund"))
        add(choice<BgStyle>("bgStyle", "Stil", { it.label }, { it.bgStyle }, { d, v -> d.copy(bgStyle = v) }))
        add(ColorItem("bg1", "Farbe 1", { it.bg1 }, { d, v -> d.copy(bg1 = v) }))
        add(ColorItem("bg2", "Farbe 2 (Verlauf)", { it.bg2 }, { d, v -> d.copy(bg2 = v) }))
        add(choice<PhotoMode>("photo", "Foto-Hintergrund", { it.label }, { it.photo }, { d, v -> d.copy(photo = v) }))
        add(choice<PhotoShape>("photoShape", "Foto-Form", { it.label }, { it.photoShape }, { d, v -> d.copy(photoShape = v) }))
        add(choice<PhotoDim>("photoDim", "Foto abdunkeln", { it.label }, { it.photoDim }, { d, v -> d.copy(photoDim = v) }))
        add(choice<Pattern>("pattern", "Muster", { it.label }, { it.pattern }, { d, v -> d.copy(pattern = v) }))
        add(choice<Bezel>("bezel", "Rand", { it.label }, { it.bezel }, { d, v -> d.copy(bezel = v) }))

        add(HeaderItem("Index"))
        add(choice<IndexStyle>("indexStyle", "Stil", { it.label }, { it.indexStyle }, { d, v -> d.copy(indexStyle = v) }))
        add(ColorItem("indexColor", "Farbe Index + Rand", { it.indexColor }, { d, v -> d.copy(indexColor = v) }))
        add(ToggleItem("Sekundenskala innen", { it.innerTrack }, { d, v -> d.copy(innerTrack = v) }))

        add(HeaderItem("Analog"))
        add(ToggleItem("Zeiger anzeigen", { it.analog }, { d, v -> d.copy(analog = v, digital = if (v) d.digital else true) }))
        add(choice<HandStyle>("handStyle", "Zeigerform", { it.label }, { it.handStyle }, { d, v -> d.copy(handStyle = v) }))
        add(ColorItem("handColor", "Zeigerfarbe", { it.handColor }, { d, v -> d.copy(handColor = v) }))
        add(choice<SecondMode>("secondMode", "Sekundenzeiger", { it.label }, { it.secondMode }, { d, v -> d.copy(secondMode = v) }))
        add(ColorItem("secondColor", "Farbe Sekunde", { it.secondColor }, { d, v -> d.copy(secondColor = v) }))
        add(ToggleItem("Mittelkappe", { it.centerCap }, { d, v -> d.copy(centerCap = v) }))

        add(HeaderItem("Digital"))
        add(ToggleItem("Digitaluhr anzeigen", { it.digital }, { d, v -> d.copy(digital = v, analog = if (v) d.analog else true) }))
        add(choice<DigitalFormat>("digitalFormat", "Format", { it.label }, { it.digitalFormat }, { d, v -> d.copy(digitalFormat = v) }))
        add(choice<DigitalPos>("digitalPos", "Position", { it.label }, { it.digitalPos }, { d, v -> d.copy(digitalPos = v) }))
        add(choice<DigitalSize>("digitalSize", "Größe", { it.label }, { it.digitalSize }, { d, v -> d.copy(digitalSize = v) }))
        add(choice<FontStyle>("font", "Schrift (auch Infos)", { it.label }, { it.font }, { d, v -> d.copy(font = v) }))
        add(ToggleItem("Fett", { it.digitalBold }, { d, v -> d.copy(digitalBold = v) }))
        add(ToggleItem("Bunte Ziffern", { it.rainbow }, { d, v -> d.copy(rainbow = v) }))
        add(ToggleItem("Kachel hinter Uhrzeit", { it.digitalBox }, { d, v -> d.copy(digitalBox = v) }))
        add(ToggleItem("Datum + Sekunden dazu", { it.digitalExtras }, { d, v -> d.copy(digitalExtras = v) }))
        add(choice<HourMode>("hourMode", "12/24 Stunden", { it.label }, { it.hourMode }, { d, v -> d.copy(hourMode = v) }))
        add(ColorItem("digitalColor", "Farbe Ziffern", { it.digitalColor }, { d, v -> d.copy(digitalColor = v) }))

        add(HeaderItem("Infofelder"))
        SlotPos.entries.forEach { pos ->
            add(
                ChoiceItem(
                    "slot${pos.ordinal}", pos.label, SlotKind.entries.map { it.label },
                    { it.slot(pos).ordinal }, { d, i -> d.withSlot(pos, SlotKind.entries[i]) },
                ),
            )
        }
        add(choice<SlotFrame>("slotFrame", "Rahmen", { it.label }, { it.slotFrame }, { d, v -> d.copy(slotFrame = v) }))
        add(ToggleItem("Fortschrittsringe", { it.slotRing }, { d, v -> d.copy(slotRing = v) }))
        add(ToggleItem("Farbe je Wert", { it.slotColors }, { d, v -> d.copy(slotColors = v) }))

        add(HeaderItem("Randbögen"))
        ArcPos.entries.forEach { pos ->
            add(
                ChoiceItem(
                    "arc${pos.ordinal}", pos.label, ArcKind.entries.map { it.label },
                    { it.arc(pos).ordinal }, { d, i -> d.withArc(pos, ArcKind.entries[i]) },
                ),
            )
        }
        add(ToggleItem("Werte an den Bögen", { it.arcLabels }, { d, v -> d.copy(arcLabels = v) }))

        add(HeaderItem("Textzeilen"))
        add(choice<LineKind>("lineTop", "Zeile oben", { it.label }, { it.lineTop }, { d, v -> d.copy(lineTop = v) }))
        add(choice<LineKind>("lineBottom", "Zeile unten", { it.label }, { it.lineBottom }, { d, v -> d.copy(lineBottom = v) }))
        add(ColorItem("textColor", "Textfarbe", { it.textColor }, { d, v -> d.copy(textColor = v) }))
        add(ColorItem("accent", "Akzentfarbe", { it.accent }, { d, v -> d.copy(accent = v) }))

        add(HeaderItem("Bewegung"))
        add(ToggleItem("Sekundenbogen am Rand", { it.animSecondsArc }, { d, v -> d.copy(animSecondsArc = v) }))
        add(ToggleItem("Umlaufender Punkt", { it.animOrbit }, { d, v -> d.copy(animOrbit = v) }))
        add(ToggleItem("Pulsierender Ring", { it.animPulse }, { d, v -> d.copy(animPulse = v) }))
        add(ToggleItem("Drehender Ring", { it.animSpinner }, { d, v -> d.copy(animSpinner = v) }))
        add(ToggleItem("Muster folgt Handgelenk", { it.animTilt }, { d, v -> d.copy(animTilt = v) }))

        add(HeaderItem("Always-on"))
        add(choice<AodStyle>("aodStyle", "Anzeige im Ruhemodus", { it.label }, { it.aodStyle }, { d, v -> d.copy(aodStyle = v) }))
    }

    fun choice(key: String): ChoiceItem? = (styleItems + items).filterIsInstance<ChoiceItem>().firstOrNull { it.key == key }
    fun color(key: String): ColorItem? = (styleItems + items).filterIsInstance<ColorItem>().firstOrNull { it.key == key }
}
