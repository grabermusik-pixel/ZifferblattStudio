package de.grabermusik.zifferblatt.model

import kotlin.random.Random

/** Benannte Farben für die Farbauswahl auf der Uhr. */
object Palette {
    val colors: List<Pair<String, Int>> = listOf(
        "Weiß" to 0xFFFFFFFF, "Hellgrau" to 0xFFB0BEC5, "Grau" to 0xFF607D8B, "Anthrazit" to 0xFF263238,
        "Schwarz" to 0xFF000000, "Nachtblau" to 0xFF0D1B2A, "Marine" to 0xFF1A237E, "Blau" to 0xFF2979FF,
        "Himmelblau" to 0xFF40C4FF, "Türkis" to 0xFF1DE9B6, "Petrol" to 0xFF00695C, "Grün" to 0xFF00C853,
        "Limette" to 0xFFC6FF00, "Oliv" to 0xFF556B2F, "Gelb" to 0xFFFFEA00, "Gold" to 0xFFFFC107,
        "Orange" to 0xFFFF9100, "Kupfer" to 0xFFB87333, "Rot" to 0xFFFF1744, "Weinrot" to 0xFF7B1E3A,
        "Pink" to 0xFFFF4081, "Magenta" to 0xFFD500F9, "Violett" to 0xFF7C4DFF, "Aubergine" to 0xFF311B92,
        "Creme" to 0xFFFFF3E0, "Sand" to 0xFFD7CCC8, "Braun" to 0xFF4E342E, "Mint" to 0xFFB9F6CA,
    ).map { it.first to it.second.toInt() }

    fun nameOf(color: Int): String = colors.firstOrNull { it.second == color }?.first ?: Geo.hex(color)

    private fun c(name: String): Int = colors.first { it.first == name }.second

    val white = c("Weiß")
    val black = c("Schwarz")
}

object Presets {

    private fun slots(vararg pairs: Pair<SlotPos, SlotKind>): List<SlotKind> {
        val map = pairs.toMap()
        return SlotPos.entries.map { map[it] ?: SlotKind.EMPTY }
    }

    private fun col(name: String): Int = Palette.colors.first { it.first == name }.second

    private fun arcs(tr: ArcKind, br: ArcKind, bl: ArcKind, tl: ArcKind) = listOf(tr, br, bl, tl)

    private fun st(
        id: String, name: String, style: FaceStyle, bg1: Long, bg2: Long, accent: Long,
        text: Long = 0xFFFFFFFF, digits: Long = 0xFFFFFFFF, hand: Long = 0xFFFFFFFF, second: Long = 0xFFFF3B30,
    ) = Design(
        id = id, name = name, style = style, bg1 = bg1.toInt(), bg2 = bg2.toInt(), accent = accent.toInt(),
        textColor = text.toInt(), digitalColor = digits.toInt(), handColor = hand.toInt(), secondColor = second.toInt(),
    )

    /** Fertige Stile mit eigenem Aufbau (animiert, Farben frei änderbar). */
    val styles: List<Design> = listOf(
        st("s19", "Drehringe", FaceStyle.DREHRINGE, 0xFF000000, 0xFF101418, 0xFFFF9100, digits = 0xFFFFFFFF, text = 0xFFB0BEC5, second = 0xFF78909C),
        st("s1", "Lichtkeil", FaceStyle.LICHTKEIL, 0xFF0A1220, 0xFF000000, 0xFF2F7BFF),
        st("s2", "Speichen", FaceStyle.SPEICHEN, 0xFF050505, 0xFF1A1A1A, 0xFFFF3B30),
        st("s3", "Retro Einzeiger", FaceStyle.RETRO, 0xFFE9E4DF, 0xFFBDB6AF, 0xFFE0603A, text = 0xFF1A1A1A, hand = 0xFF111111, second = 0xFFE0603A),
        st("s4", "Aquarell", FaceStyle.AQUARELL, 0xFF2B3A55, 0xFFE8A898, 0xFFB08A3C),
        st("s5", "Triade", FaceStyle.TRIADE, 0xFF2E2E2E, 0xFFE8E8E8, 0xFF707070),
        st("s6", "Schallplatte", FaceStyle.SCHALLPLATTE, 0xFF000000, 0xFFEDEDED, 0xFFFFFFFF, second = 0xFFE53935),
        st("s7", "Wirbel", FaceStyle.WIRBEL, 0xFF000000, 0xFF1C1C1C, 0xFFFFFFFF, text = 0xFF9E9E9E),
        st("s8", "Spirale", FaceStyle.SPIRALE, 0xFF555555, 0xFFE2E2E2, 0xFFFFFFFF, text = 0xFF111111),
        st("s9", "Vier Felder", FaceStyle.VIER_FELDER, 0xFF000000, 0xFF1E1408, 0xFFFF9E80, digits = 0xFFF5F0E6, second = 0xFFD7E89A),
        st("s10", "Umriss", FaceStyle.UMRISS, 0xFF050505, 0xFF000000, 0xFFFF3B30, second = 0xFFFF3B30),
        st("s11", "LCD-Anzeige", FaceStyle.LCD, 0xFF161B21, 0xFFC9CCB9, 0xFF5FA8E8, text = 0xFF22261F),
        st("s12", "Ringe", FaceStyle.RINGE, 0xFF061214, 0xFF0D2A2C, 0xFF5B8FC7, hand = 0xFFA8F0D8, second = 0xFF7A2550),
        st("s13", "Streifen", FaceStyle.STREIFEN, 0xFF000000, 0xFF111111, 0xFF8FA9CC, text = 0xFFFFFFFF, hand = 0xFFF2F2F2),
        st("s14", "Anzeigetafel", FaceStyle.ANZEIGETAFEL, 0xFF020602, 0xFF000000, 0xFF39FF6A),
        st("s15", "Tortenstück", FaceStyle.TORTE, 0xFF000000, 0xFF000000, 0xFF5FE3C0, text = 0xFFB8F5E4, digits = 0xFF5FE3C0, second = 0xFF5FE3C0),
        st("s16", "Gleitend", FaceStyle.GLEITEND, 0xFF02060A, 0xFF000000, 0xFF35B8FF, text = 0xFF9FD8FF),
        st("s17", "Punktmatrix", FaceStyle.PUNKTMATRIX, 0xFF000000, 0xFF000000, 0xFFFFFFFF),
        st("s18", "Finsternis", FaceStyle.FINSTERNIS, 0xFF2F4030, 0xFFD9D2B0, 0xFFFFFFFF, text = 0xFFF2F2F2, second = 0xFF111111),
    )

    /** Vorlagen als Startpunkt; id/name werden beim Anlegen ersetzt. */
    val all: List<Design> = listOf(
        Design(
            id = "p1", name = "Klassik",
            bgStyle = BgStyle.RADIAL, bg1 = col("Anthrazit"), bg2 = col("Schwarz"),
            indexStyle = IndexStyle.MIXED, bezel = Bezel.RING,
            handStyle = HandStyle.CLASSIC, secondColor = col("Rot"), accent = col("Rot"),
            slots = slots(SlotPos.BOTTOM to SlotKind.DATE), aodStyle = AodStyle.TIME_INDEX,
        ),
        Design(
            id = "p2", name = "Minimal",
            bgStyle = BgStyle.SOLID, bg1 = col("Schwarz"), indexStyle = IndexStyle.DOTS,
            handStyle = HandStyle.NEEDLE, secondMode = SecondMode.OFF, centerCap = false,
            aodStyle = AodStyle.TIME_ONLY,
        ),
        Design(
            id = "p3", name = "Sport Digital",
            bgStyle = BgStyle.LINEAR, bg1 = col("Nachtblau"), bg2 = col("Schwarz"),
            analog = false, digital = true, digitalSize = DigitalSize.L, font = FontStyle.CONDENSED,
            digitalBold = true, digitalColor = col("Limette"), indexStyle = IndexStyle.NONE,
            accent = col("Limette"), slotFrame = SlotFrame.OUTLINE,
            slots = slots(
                SlotPos.TOP_LEFT to SlotKind.HEART, SlotPos.TOP_RIGHT to SlotKind.STEPS,
                SlotPos.BOTTOM_LEFT to SlotKind.BATTERY, SlotPos.BOTTOM_RIGHT to SlotKind.COMPLICATION,
            ),
            lineBottom = LineKind.DATE_SHORT, animSecondsArc = true,
        ),
        Design(
            id = "p4", name = "Neon",
            bgStyle = BgStyle.SOLID, bg1 = col("Schwarz"), pattern = Pattern.RINGS,
            analog = false, digital = true, digitalFormat = DigitalFormat.STACKED, digitalSize = DigitalSize.XL,
            font = FontStyle.BLACK, digitalColor = col("Magenta"), accent = col("Türkis"),
            indexStyle = IndexStyle.NONE, animPulse = true, animOrbit = true, aodStyle = AodStyle.TIME_ONLY,
        ),
        Design(
            id = "p5", name = "Hybrid",
            bgStyle = BgStyle.RADIAL, bg1 = col("Marine"), bg2 = col("Schwarz"),
            indexStyle = IndexStyle.TICKS_60, handStyle = HandStyle.MODERN,
            digital = true, digitalPos = DigitalPos.BOTTOM, digitalSize = DigitalSize.S,
            accent = col("Himmelblau"), secondColor = col("Orange"),
            slots = slots(SlotPos.TOP to SlotKind.COMPLICATION, SlotPos.LEFT to SlotKind.STEPS, SlotPos.RIGHT to SlotKind.BATTERY),
        ),
        Design(
            id = "p6", name = "Cockpit",
            bgStyle = BgStyle.SOLID, bg1 = col("Anthrazit"), pattern = Pattern.GRID, bezel = Bezel.TRACK,
            indexStyle = IndexStyle.NUM_12, handStyle = HandStyle.SWORD, handColor = col("Creme"),
            indexColor = col("Creme"), secondColor = col("Orange"), accent = col("Orange"),
            slotFrame = SlotFrame.FILLED,
            slots = slots(
                SlotPos.TOP to SlotKind.WEATHER, SlotPos.LEFT to SlotKind.HEART,
                SlotPos.RIGHT to SlotKind.DATE, SlotPos.BOTTOM to SlotKind.COMPLICATION,
            ),
            aodStyle = AodStyle.FULL,
        ),
        Design(
            id = "p7", name = "Römer",
            bgStyle = BgStyle.RADIAL, bg1 = col("Creme"), bg2 = col("Sand"), bezel = Bezel.DOUBLE,
            indexStyle = IndexStyle.ROMAN, indexColor = col("Braun"), handStyle = HandStyle.SKELETON,
            handColor = col("Braun"), secondColor = col("Weinrot"), accent = col("Weinrot"),
            textColor = col("Braun"), font = FontStyle.SERIF, lineBottom = LineKind.DATE_LONG,
        ),
        Design(
            id = "p8", name = "Sternenhimmel",
            bgStyle = BgStyle.LINEAR, bg1 = col("Aubergine"), bg2 = col("Nachtblau"), pattern = Pattern.STARS,
            indexStyle = IndexStyle.NUM_4, handStyle = HandStyle.ARROW, secondColor = col("Gold"),
            accent = col("Gold"), animTilt = true, lineTop = LineKind.WEATHER,
            slots = slots(SlotPos.BOTTOM to SlotKind.DATE),
        ),
        Design(
            id = "p9", name = "Info-Zentrale",
            bgStyle = BgStyle.SOLID, bg1 = col("Schwarz"), analog = false, digital = true,
            digitalSize = DigitalSize.M, font = FontStyle.MONO, indexStyle = IndexStyle.NONE,
            accent = col("Grün"), slotFrame = SlotFrame.OUTLINE,
            slots = SlotPos.entries.map {
                when (it) {
                    SlotPos.TOP -> SlotKind.COMPLICATION
                    SlotPos.TOP_RIGHT -> SlotKind.STEPS
                    SlotPos.BOTTOM_RIGHT -> SlotKind.BATTERY
                    SlotPos.BOTTOM -> SlotKind.COMPLICATION
                    SlotPos.BOTTOM_LEFT -> SlotKind.HEART
                    SlotPos.TOP_LEFT -> SlotKind.WEATHER
                    else -> SlotKind.EMPTY
                }
            },
            lineTop = LineKind.DATE_SHORT, lineBottom = LineKind.COMPLICATION, aodStyle = AodStyle.FULL,
        ),
        Design(
            id = "p11", name = "Foto",
            photo = PhotoMode.MULTI, photoDim = PhotoDim.LIGHT,
            bgStyle = BgStyle.LINEAR, bg1 = col("Petrol"), bg2 = col("Nachtblau"),
            analog = false, digital = true, digitalPos = DigitalPos.BOTTOM, digitalSize = DigitalSize.M,
            digitalBold = true, indexStyle = IndexStyle.NONE, lineTop = LineKind.DATE_LONG,
            aodStyle = AodStyle.TIME_ONLY,
        ),
        Design(
            id = "p12", name = "Aktiv",
            bgStyle = BgStyle.SOLID, bg1 = col("Schwarz"), analog = false, digital = true,
            digitalSize = DigitalSize.S, font = FontStyle.CONDENSED, digitalBox = true, digitalExtras = true,
            accent = col("Himmelblau"),
            indexStyle = IndexStyle.NONE, slotRing = true, slotColors = true,
            slots = slots(
                SlotPos.TOP_LEFT to SlotKind.BATTERY, SlotPos.TOP_RIGHT to SlotKind.COMPLICATION,
                SlotPos.LEFT to SlotKind.STEPS, SlotPos.RIGHT to SlotKind.HEART,
                SlotPos.BOTTOM_LEFT to SlotKind.WEATHER, SlotPos.BOTTOM_RIGHT to SlotKind.COMPLICATION,
            ),
            aodStyle = AodStyle.TIME_ONLY,
        ),
        Design(
            id = "p13", name = "Bögen",
            bgStyle = BgStyle.SOLID, bg1 = col("Schwarz"), analog = false, digital = true,
            digitalSize = DigitalSize.M, digitalBold = true, digitalBox = true, digitalColor = col("Pink"),
            accent = col("Pink"), indexStyle = IndexStyle.NONE, slotRing = true,
            slots = slots(SlotPos.TOP to SlotKind.STEPS, SlotPos.BOTTOM to SlotKind.WEATHER),
            arcs = arcs(ArcKind.HEART, ArcKind.STEPS, ArcKind.BATTERY, ArcKind.DAY),
            aodStyle = AodStyle.TIME_ONLY,
        ),
        Design(
            id = "p14", name = "Sport Analog",
            bgStyle = BgStyle.SOLID, bg1 = col("Schwarz"), indexStyle = IndexStyle.NUM_12, innerTrack = true,
            handStyle = HandStyle.MODERN, secondColor = col("Orange"), accent = col("Orange"),
            arcs = arcs(ArcKind.HEART, ArcKind.STEPS, ArcKind.BATTERY, ArcKind.DAY), aodStyle = AodStyle.TIME_INDEX,
        ),
        Design(
            id = "p15", name = "Formen",
            bgStyle = BgStyle.SOLID, bg1 = col("Schwarz"), indexStyle = IndexStyle.SHAPES,
            handStyle = HandStyle.BATON, handColor = col("Weiß"), secondColor = col("Gold"),
            accent = col("Rot"), slots = slots(SlotPos.BOTTOM to SlotKind.COMPLICATION), aodStyle = AodStyle.TIME_INDEX,
        ),
        Design(
            id = "p16", name = "Strudel",
            bgStyle = BgStyle.RADIAL, bg1 = col("Oliv"), bg2 = col("Schwarz"), pattern = Pattern.SWIRL,
            accent = col("Limette"), analog = false, digital = true, digitalFormat = DigitalFormat.STACKED,
            digitalSize = DigitalSize.XL, font = FontStyle.CONDENSED, digitalBold = true, digitalColor = col("Limette"),
            indexStyle = IndexStyle.NONE, slotFrame = SlotFrame.FILLED,
            slots = slots(SlotPos.LEFT to SlotKind.COMPLICATION, SlotPos.RIGHT to SlotKind.COMPLICATION),
            aodStyle = AodStyle.TIME_ONLY,
        ),
        Design(
            id = "p17", name = "Bunt",
            bgStyle = BgStyle.SOLID, bg1 = col("Schwarz"), analog = false, digital = true,
            digitalFormat = DigitalFormat.STACKED, digitalSize = DigitalSize.XL, font = FontStyle.BLACK,
            rainbow = true, indexStyle = IndexStyle.NONE, accent = col("Violett"),
            slots = slots(SlotPos.TOP_LEFT to SlotKind.DATE), aodStyle = AodStyle.TIME_ONLY,
        ),
        Design(
            id = "p18", name = "Kunst",
            photo = PhotoMode.MULTI, photoShape = PhotoShape.FRAME,
            bgStyle = BgStyle.SOLID, bg1 = col("Schwarz"), analog = false, digital = true,
            digitalPos = DigitalPos.EDGE, digitalSize = DigitalSize.L, digitalColor = col("Mint"),
            textColor = col("Mint"), accent = col("Mint"), indexStyle = IndexStyle.NONE,
            slots = slots(SlotPos.LEFT to SlotKind.DATE, SlotPos.BOTTOM to SlotKind.WEEKDAY),
            aodStyle = AodStyle.TIME_ONLY,
        ),
        Design(
            id = "p19", name = "Navigator",
            bgStyle = BgStyle.RADIAL, bg1 = col("Anthrazit"), bg2 = col("Schwarz"), bezel = Bezel.TRACK,
            indexStyle = IndexStyle.TICKS_60, analog = false, digital = true, digitalSize = DigitalSize.M,
            digitalExtras = true, accent = col("Mint"), textColor = col("Mint"), slotFrame = SlotFrame.OUTLINE,
            slots = slots(SlotPos.BOTTOM_LEFT to SlotKind.WEEK, SlotPos.BOTTOM_RIGHT to SlotKind.STEPS),
            lineTop = LineKind.WEATHER, animSecondsArc = true, aodStyle = AodStyle.FULL,
        ),
        Design(
            id = "p10", name = "Regenbogen",
            bgStyle = BgStyle.SWEEP, bg1 = col("Violett"), bg2 = col("Türkis"), pattern = Pattern.RAYS,
            indexStyle = IndexStyle.TICKS_12, handStyle = HandStyle.BATON, secondMode = SecondMode.TICK,
            secondColor = col("Gelb"), accent = col("Gelb"), animSpinner = true,
        ),
    )

    private inline fun <reified E : Enum<E>> Random.pick(): E = enumValues<E>().let { it[nextInt(it.size)] }

    /** Erzeugt ein stimmiges Zufalls-Zifferblatt. */
    fun random(id: String, name: String, rnd: Random = Random.Default): Design {
        val darks = listOf("Schwarz", "Nachtblau", "Anthrazit", "Marine", "Aubergine", "Petrol", "Braun", "Weinrot").map(::col)
        val lights = listOf("Weiß", "Creme", "Sand", "Hellgrau", "Mint").map(::col)
        val brights = listOf(
            "Blau", "Himmelblau", "Türkis", "Grün", "Limette", "Gelb", "Gold", "Orange", "Rot", "Pink", "Magenta", "Violett",
        ).map(::col)

        val lightTheme = rnd.nextInt(6) == 0
        val bg1 = if (lightTheme) lights.random(rnd) else darks.random(rnd)
        val bg2 = if (lightTheme) lights.random(rnd) else darks.random(rnd)
        val fg = if (lightTheme) col("Anthrazit") else lights.random(rnd)
        val accent = brights.random(rnd)
        val second = brights.random(rnd)

        val mode = rnd.nextInt(10) // 0-4 analog, 5-7 digital, 8-9 hybrid
        val analog = mode <= 4 || mode >= 8
        val digital = mode >= 5

        val dataKinds = SlotKind.entries.filter { it != SlotKind.EMPTY }
        val free = when {
            analog && !digital -> listOf(SlotPos.TOP, SlotPos.BOTTOM, SlotPos.LEFT, SlotPos.RIGHT)
            !analog -> listOf(SlotPos.TOP_LEFT, SlotPos.TOP_RIGHT, SlotPos.BOTTOM_LEFT, SlotPos.BOTTOM_RIGHT, SlotPos.TOP, SlotPos.BOTTOM)
            else -> listOf(SlotPos.TOP, SlotPos.LEFT, SlotPos.RIGHT)
        }.shuffled(rnd).take(rnd.nextInt(0, 4))
        val kinds = dataKinds.shuffled(rnd)
        val slotList = SlotPos.entries.map { pos ->
            val i = free.indexOf(pos)
            if (i >= 0) kinds[i] else SlotKind.EMPTY
        }

        return Design(
            id = id, name = name,
            bgStyle = rnd.pick(), bg1 = bg1, bg2 = bg2,
            photo = if (rnd.nextInt(8) == 0) rnd.pick() else PhotoMode.OFF, photoDim = rnd.pick(),
            pattern = if (rnd.nextBoolean()) Pattern.NONE else rnd.pick(),
            bezel = if (rnd.nextBoolean()) Bezel.NONE else rnd.pick(),
            indexStyle = if (analog) IndexStyle.entries.filter { it != IndexStyle.NONE }.random(rnd)
            else listOf(IndexStyle.NONE, IndexStyle.TICKS_60, IndexStyle.DOTS).random(rnd),
            indexColor = fg,
            analog = analog, handStyle = rnd.pick(), handColor = fg,
            secondMode = rnd.pick(), secondColor = second, centerCap = rnd.nextBoolean(),
            digital = digital,
            digitalPos = if (analog) listOf(DigitalPos.TOP, DigitalPos.BOTTOM).random(rnd) else DigitalPos.CENTER,
            digitalSize = if (analog) DigitalSize.S else listOf(DigitalSize.L, DigitalSize.XL, DigitalSize.M).random(rnd),
            digitalFormat = if (analog) DigitalFormat.HM else rnd.pick(),
            font = rnd.pick(), digitalBold = rnd.nextBoolean(), digitalColor = if (rnd.nextBoolean()) fg else accent,
            slots = slotList, slotFrame = rnd.pick(),
            lineTop = if (rnd.nextInt(4) == 0 && slotList[SlotPos.TOP.ordinal] == SlotKind.EMPTY) rnd.pick() else LineKind.NONE,
            lineBottom = if (rnd.nextInt(3) == 0 && slotList[SlotPos.BOTTOM.ordinal] == SlotKind.EMPTY) rnd.pick() else LineKind.NONE,
            textColor = fg, accent = accent,
            animSecondsArc = rnd.nextInt(4) == 0, animOrbit = rnd.nextInt(5) == 0,
            animPulse = rnd.nextInt(5) == 0, animSpinner = rnd.nextInt(6) == 0, animTilt = rnd.nextInt(5) == 0,
            aodStyle = rnd.pick(),
            slotRing = rnd.nextBoolean(), slotColors = rnd.nextInt(3) == 0,
            innerTrack = analog && rnd.nextInt(4) == 0,
            digitalBox = digital && rnd.nextInt(3) == 0,
            digitalExtras = digital && !analog && rnd.nextInt(3) == 0,
            rainbow = digital && !analog && rnd.nextInt(5) == 0,
            arcs = if (rnd.nextInt(3) == 0) ArcPos.entries.map { if (rnd.nextBoolean()) rnd.pick<ArcKind>() else ArcKind.NONE }
            else List(4) { ArcKind.NONE },
        )
    }
}
