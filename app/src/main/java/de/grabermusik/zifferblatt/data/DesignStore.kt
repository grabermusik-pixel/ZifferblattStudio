package de.grabermusik.zifferblatt.data

import android.content.Context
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
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/** Speichert die eigenen Zifferblätter als JSON-Datei im App-Speicher der Uhr. */
class DesignStore(context: Context) {

    private val file = File(context.filesDir, "designs.json")

    fun load(): List<Design> {
        if (!file.exists()) return emptyList()
        return try {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).mapNotNull { runCatching { fromJson(arr.getJSONObject(it)) }.getOrNull() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun save(designs: List<Design>) {
        val arr = JSONArray()
        designs.forEach { arr.put(toJson(it)) }
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(file)
    }

    private inline fun <reified E : Enum<E>> JSONObject.en(key: String, default: E): E =
        enumValues<E>().firstOrNull { it.name == optString(key) } ?: default

    private fun toJson(d: Design): JSONObject = JSONObject().apply {
        put("id", d.id); put("name", d.name); put("style", d.style.name); put("motion", d.motion)
        put("bgStyle", d.bgStyle.name); put("bg1", d.bg1); put("bg2", d.bg2)
        put("photo", d.photo.name); put("photoDim", d.photoDim.name); put("photoShape", d.photoShape.name)
        put("innerTrack", d.innerTrack); put("rainbow", d.rainbow); put("digitalBox", d.digitalBox)
        put("digitalExtras", d.digitalExtras); put("slotRing", d.slotRing); put("slotColors", d.slotColors)
        put("arcLabels", d.arcLabels)
        put("arcs", JSONArray().apply { d.arcs.forEach { put(it.name) } })
        put("pattern", d.pattern.name); put("bezel", d.bezel.name)
        put("indexStyle", d.indexStyle.name); put("indexColor", d.indexColor)
        put("analog", d.analog); put("handStyle", d.handStyle.name); put("handColor", d.handColor)
        put("secondMode", d.secondMode.name); put("secondColor", d.secondColor); put("centerCap", d.centerCap)
        put("digital", d.digital); put("digitalPos", d.digitalPos.name); put("digitalSize", d.digitalSize.name)
        put("digitalFormat", d.digitalFormat.name); put("font", d.font.name); put("digitalBold", d.digitalBold)
        put("hourMode", d.hourMode.name); put("digitalColor", d.digitalColor)
        put("slots", JSONArray().apply { d.slots.forEach { put(it.name) } })
        put("slotFrame", d.slotFrame.name); put("lineTop", d.lineTop.name); put("lineBottom", d.lineBottom.name)
        put("textColor", d.textColor); put("accent", d.accent)
        put("animSecondsArc", d.animSecondsArc); put("animOrbit", d.animOrbit); put("animPulse", d.animPulse)
        put("animSpinner", d.animSpinner); put("animTilt", d.animTilt)
        put("aodStyle", d.aodStyle.name)
    }

    private fun fromJson(o: JSONObject): Design {
        val def = Design(id = o.getString("id"), name = o.optString("name", "Zifferblatt"))
        val slotArr = o.optJSONArray("slots")
        val slots = SlotPos.entries.map { pos ->
            val name = slotArr?.optString(pos.ordinal)
            SlotKind.entries.firstOrNull { it.name == name } ?: SlotKind.EMPTY
        }
        return def.copy(
            style = o.en("style", def.style), motion = o.optBoolean("motion", true),
            bgStyle = o.en("bgStyle", def.bgStyle), bg1 = o.optInt("bg1", def.bg1), bg2 = o.optInt("bg2", def.bg2),
            photo = o.en("photo", def.photo), photoDim = o.en("photoDim", def.photoDim),
            photoShape = o.en("photoShape", def.photoShape), innerTrack = o.optBoolean("innerTrack"),
            rainbow = o.optBoolean("rainbow"), digitalBox = o.optBoolean("digitalBox"),
            digitalExtras = o.optBoolean("digitalExtras"), slotRing = o.optBoolean("slotRing"),
            slotColors = o.optBoolean("slotColors"), arcLabels = o.optBoolean("arcLabels", true),
            arcs = ArcPos.entries.map { pos ->
                val n = o.optJSONArray("arcs")?.optString(pos.ordinal)
                ArcKind.entries.firstOrNull { it.name == n } ?: ArcKind.NONE
            },
            pattern = o.en("pattern", def.pattern), bezel = o.en("bezel", def.bezel),
            indexStyle = o.en("indexStyle", def.indexStyle), indexColor = o.optInt("indexColor", def.indexColor),
            analog = o.optBoolean("analog", def.analog), handStyle = o.en("handStyle", def.handStyle),
            handColor = o.optInt("handColor", def.handColor), secondMode = o.en("secondMode", def.secondMode),
            secondColor = o.optInt("secondColor", def.secondColor), centerCap = o.optBoolean("centerCap", def.centerCap),
            digital = o.optBoolean("digital", def.digital), digitalPos = o.en("digitalPos", def.digitalPos),
            digitalSize = o.en("digitalSize", def.digitalSize), digitalFormat = o.en("digitalFormat", def.digitalFormat),
            font = o.en("font", def.font), digitalBold = o.optBoolean("digitalBold", def.digitalBold),
            hourMode = o.en("hourMode", def.hourMode), digitalColor = o.optInt("digitalColor", def.digitalColor),
            slots = slots, slotFrame = o.en("slotFrame", def.slotFrame),
            lineTop = o.en("lineTop", def.lineTop), lineBottom = o.en("lineBottom", def.lineBottom),
            textColor = o.optInt("textColor", def.textColor), accent = o.optInt("accent", def.accent),
            animSecondsArc = o.optBoolean("animSecondsArc"), animOrbit = o.optBoolean("animOrbit"),
            animPulse = o.optBoolean("animPulse"), animSpinner = o.optBoolean("animSpinner"),
            animTilt = o.optBoolean("animTilt"), aodStyle = o.en("aodStyle", def.aodStyle),
        )
    }
}
