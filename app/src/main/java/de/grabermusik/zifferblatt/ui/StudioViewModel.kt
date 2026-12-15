package de.grabermusik.zifferblatt.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.grabermusik.zifferblatt.data.DesignStore
import de.grabermusik.zifferblatt.install.FaceInstaller
import de.grabermusik.zifferblatt.model.Design
import de.grabermusik.zifferblatt.model.PhotoMode
import de.grabermusik.zifferblatt.model.Presets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

sealed interface InstallUi {
    data object Idle : InstallUi
    data class Working(val step: String) : InstallUi
    data class Done(val active: Boolean, val name: String, val photo: Boolean) : InstallUi
    data class Failed(val step: String, val detail: String) : InstallUi
}

class StudioViewModel(app: Application) : AndroidViewModel(app) {

    private val store = DesignStore(app)
    private val installer = FaceInstaller(app)

    val designs = mutableStateListOf<Design>()
    var currentId by mutableStateOf<String?>(null)
        private set
    var install by mutableStateOf<InstallUi>(InstallUi.Idle)
        private set

    val current: Design?
        get() = designs.firstOrNull { it.id == currentId }

    init {
        designs.addAll(store.load())
    }

    private fun newId(): String = "d" + java.lang.Long.toString(System.currentTimeMillis(), 36)

    private fun uniqueName(base: String): String {
        if (designs.none { it.name == base }) return base
        var n = 2
        while (designs.any { it.name == "$base $n" }) n++
        return "$base $n"
    }

    private fun persist() {
        val snapshot = designs.toList()
        viewModelScope.launch(Dispatchers.IO) { store.save(snapshot) }
    }

    fun open(id: String) {
        currentId = id
    }

    fun createFrom(preset: Design) {
        val d = preset.copy(id = newId(), name = uniqueName(preset.name))
        designs.add(0, d)
        currentId = d.id
        persist()
    }

    fun createRandom() {
        val d = Presets.random(newId(), uniqueName("Zufall"))
        designs.add(0, d)
        currentId = d.id
        persist()
    }

    /** Würfelt das aktuelle Design komplett neu, behält aber Platz und Namen. */
    fun reroll() {
        val cur = current ?: return
        update(Presets.random(cur.id, cur.name))
    }

    fun update(d: Design) {
        val i = designs.indexOfFirst { it.id == d.id }
        if (i >= 0) {
            designs[i] = d
            persist()
        }
    }

    fun duplicate() {
        val cur = current ?: return
        createFrom(cur)
    }

    fun delete() {
        val cur = current ?: return
        designs.remove(cur)
        currentId = null
        persist()
    }

    fun canSetActive(): Boolean = installer.canSetActive()

    fun applyToWatch() {
        val cur = current ?: return
        if (install is InstallUi.Working) return
        install = InstallUi.Working("Vorbereiten")
        viewModelScope.launch {
            val result = installer.install(cur) { step -> install = InstallUi.Working(step) }
            install = when (result) {
                is FaceInstaller.Result.Done -> InstallUi.Done(result.active, cur.name, cur.photo != PhotoMode.OFF)
                is FaceInstaller.Result.Failed -> InstallUi.Failed(result.step, result.detail)
            }
        }
    }

    fun clearInstall() {
        if (install !is InstallUi.Working) install = InstallUi.Idle
    }
}
