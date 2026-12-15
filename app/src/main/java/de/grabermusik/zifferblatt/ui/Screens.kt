package de.grabermusik.zifferblatt.ui

import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyListScope
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.RadioButton
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import de.grabermusik.zifferblatt.install.FaceInstaller
import de.grabermusik.zifferblatt.model.Design
import de.grabermusik.zifferblatt.model.Palette
import de.grabermusik.zifferblatt.model.Presets
import de.grabermusik.zifferblatt.render.FaceRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ------------------------------------------------------------- Bausteine

private data class PreviewKey(val design: Design, val ambient: Boolean, val pixels: Int)

private val previewCache = LruCache<PreviewKey, ImageBitmap>(40)

@Composable
private fun ListScreen(content: ScalingLazyListScope.() -> Unit) {
    val state = rememberScalingLazyListState()
    ScalingLazyColumn(modifier = Modifier.fillMaxSize(), state = state, content = content)
}

/** Runde Vorschau eines Designs. */
@Composable
private fun FacePreview(design: Design, ambient: Boolean, pixels: Int, modifier: Modifier = Modifier) {
    // Gezeichnet wird im Hintergrund und nur einmal je Design; die Liste bleibt dabei flüssig.
    val key = PreviewKey(design, ambient, pixels)
    val image by produceState(initialValue = previewCache.get(key), key) {
        val cached = previewCache.get(key)
        value = cached ?: withContext(Dispatchers.Default) {
            FaceRenderer.preview(design, ambient, pixels).asImageBitmap()
        }.also { previewCache.put(key, it) }
    }
    val shown = image
    if (shown != null) {
        Image(bitmap = shown, contentDescription = "Vorschau " + design.name, modifier = modifier.clip(CircleShape))
    } else {
        Box(modifier.clip(CircleShape).background(Color(0xFF1C1C1C)))
    }
}

@Composable
private fun DesignRow(design: Design, secondary: String?, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        icon = { FacePreview(design, ambient = false, pixels = 80, modifier = Modifier.size(40.dp)) },
        secondaryLabel = if (secondary != null) ({ Text(secondary) }) else null,
        label = { Text(design.name) },
    )
}

private fun describe(d: Design): String {
    if (d.style != de.grabermusik.zifferblatt.model.FaceStyle.STANDARD) return "Stil: " + d.style.label
    val type = when {
        d.analog && d.digital -> "Analog + Digital"
        d.analog -> "Analog"
        else -> "Digital"
    }
    return if (d.hasMotion) "$type, bewegt" else type
}

// ----------------------------------------------------------------- Start

@Composable
fun HomeScreen(vm: StudioViewModel, onTemplates: () -> Unit, onOpen: () -> Unit) {
    ListScreen {
        item { ListHeader { Text("Zifferblatt Studio") } }
        item {
            Button(
                onClick = onTemplates,
                modifier = Modifier.fillMaxWidth(),
                secondaryLabel = { Text("${Presets.styles.size + Presets.all.size} Startpunkte") },
                label = { Text("Neu aus Vorlage") },
            )
        }
        item {
            FilledTonalButton(
                onClick = {
                    vm.createRandom()
                    onOpen()
                },
                modifier = Modifier.fillMaxWidth(),
                secondaryLabel = { Text("Überrasch mich") },
                label = { Text("Zufällig erzeugen") },
            )
        }
        if (vm.designs.isNotEmpty()) {
            item { ListHeader { Text("Meine Zifferblätter") } }
            items(vm.designs.size) { i ->
                val d = vm.designs[i]
                DesignRow(d, describe(d)) {
                    vm.open(d.id)
                    onOpen()
                }
            }
        }
    }
}

@Composable
fun TemplatesScreen(vm: StudioViewModel, onCreated: () -> Unit) {
    ListScreen {
        item { ListHeader { Text("Stile (animiert)") } }
        items(Presets.styles.size) { i ->
            val p = Presets.styles[i]
            DesignRow(p, p.style.label) {
                vm.createFrom(p)
                onCreated()
            }
        }
        item { ListHeader { Text("Baukasten-Vorlagen") } }
        items(Presets.all.size) { i ->
            val p = Presets.all[i]
            DesignRow(p, describe(p)) {
                vm.createFrom(p)
                onCreated()
            }
        }
    }
}

// ---------------------------------------------------------------- Editor

@Composable
fun EditorScreen(
    vm: StudioViewModel,
    onChoice: (String) -> Unit,
    onColor: (String) -> Unit,
    onPreview: () -> Unit,
    onInstall: () -> Unit,
    onClose: () -> Unit,
) {
    val design = vm.current
    if (design == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        // Auch ohne Erlaubnis installieren; dann wird das Zifferblatt von Hand ausgewählt.
        vm.applyToWatch()
        onInstall()
    }
    fun applyNow() {
        if (vm.canSetActive()) {
            vm.applyToWatch()
            onInstall()
        } else {
            permission.launch(FaceInstaller.PERMISSION_SET_ACTIVE)
        }
    }

    ListScreen {
        item {
            FacePreview(
                design, ambient = false, pixels = 300,
                modifier = Modifier.size(150.dp).clickable(onClick = onPreview),
            )
        }
        item { Text(design.name + " · antippen für Vollbild", textAlign = TextAlign.Center) }
        item {
            Button(onClick = { applyNow() }, modifier = Modifier.fillMaxWidth(), label = { Text("Auf Uhr anwenden") })
        }
        val editorItems = EditorSpec.itemsFor(design)
        items(editorItems.size) { i ->
            when (val item = editorItems[i]) {
                is HeaderItem -> ListHeader { Text(item.title) }
                is ToggleItem -> SwitchButton(
                    checked = item.get(design),
                    onCheckedChange = { vm.update(item.set(design, it)) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(item.title) },
                )
                is ChoiceItem -> FilledTonalButton(
                    onClick = { onChoice(item.key) },
                    modifier = Modifier.fillMaxWidth(),
                    secondaryLabel = { Text(item.options.getOrElse(item.get(design)) { "" }) },
                    label = { Text(item.title) },
                )
                is ColorItem -> FilledTonalButton(
                    onClick = { onColor(item.key) },
                    modifier = Modifier.fillMaxWidth(),
                    icon = { Swatch(item.get(design)) },
                    secondaryLabel = { Text(Palette.nameOf(item.get(design))) },
                    label = { Text(item.title) },
                )
            }
        }
        item { ListHeader { Text("Design") } }
        item {
            Button(onClick = { applyNow() }, modifier = Modifier.fillMaxWidth(), label = { Text("Auf Uhr anwenden") })
        }
        item {
            FilledTonalButton(
                onClick = { vm.reroll() },
                modifier = Modifier.fillMaxWidth(),
                secondaryLabel = { Text("Ersetzt alle Einstellungen") },
                label = { Text("Neu würfeln") },
            )
        }
        item {
            FilledTonalButton(
                onClick = { vm.duplicate() },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Duplizieren") },
            )
        }
        item {
            var confirm by remember { mutableStateOf(false) }
            FilledTonalButton(
                onClick = {
                    if (confirm) {
                        vm.delete()
                        onClose()
                    } else {
                        confirm = true
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(if (confirm) "Wirklich löschen?" else "Löschen") },
            )
        }
    }
}

@Composable
private fun Swatch(color: Int) {
    Box(
        Modifier.size(24.dp).clip(CircleShape).background(Color(color)).border(1.dp, Color.Gray, CircleShape),
    )
}

@Composable
fun ChoiceScreen(vm: StudioViewModel, key: String) {
    val design = vm.current ?: return
    val item = EditorSpec.choice(key) ?: return
    val selected = item.get(design)
    ListScreen {
        item { FacePreview(design, ambient = false, pixels = 220, modifier = Modifier.size(110.dp)) }
        item { ListHeader { Text(item.title) } }
        items(item.options.size) { i ->
            RadioButton(
                selected = i == selected,
                onSelect = { vm.update(item.set(design, i)) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(item.options[i]) },
            )
        }
    }
}

@Composable
fun ColorScreen(vm: StudioViewModel, key: String, onDone: () -> Unit) {
    val design = vm.current ?: return
    val item = EditorSpec.color(key) ?: return
    val selected = item.get(design)
    ListScreen {
        item { ListHeader { Text(item.title) } }
        items(Palette.colors.size) { i ->
            val (name, color) = Palette.colors[i]
            RadioButton(
                selected = color == selected,
                onSelect = {
                    vm.update(item.set(design, color))
                    onDone()
                },
                modifier = Modifier.fillMaxWidth(),
                icon = { Swatch(color) },
                label = { Text(name) },
            )
        }
    }
}

@Composable
fun PreviewScreen(vm: StudioViewModel) {
    val design = vm.current ?: return
    var ambient by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Color.Black).clickable { ambient = !ambient }, contentAlignment = Alignment.Center) {
        FacePreview(design, ambient = ambient, pixels = 450, modifier = Modifier.fillMaxSize())
        Text(
            if (ambient) "Always-on" else "Tippen: Always-on",
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
            color = Color.Gray,
        )
    }
}

// ----------------------------------------------------------- Installation

@Composable
fun InstallScreen(vm: StudioViewModel, onClose: () -> Unit) {
    val state = vm.install
    ListScreen {
        when (state) {
            is InstallUi.Idle, is InstallUi.Working -> {
                item { ListHeader { Text("Zifferblatt wird gebaut") } }
                item {
                    Text(
                        (state as? InstallUi.Working)?.step?.plus(" …") ?: "Vorbereiten …",
                        textAlign = TextAlign.Center,
                    )
                }
            }
            is InstallUi.Done -> {
                item { ListHeader { Text("Fertig") } }
                item {
                    Text(
                        if (state.active) {
                            "„${state.name}“ ist jetzt dein Zifferblatt."
                        } else {
                            "„${state.name}“ ist installiert. Zifferblatt gedrückt halten und es in der Auswahl antippen."
                        },
                        textAlign = TextAlign.Center,
                    )
                }
                if (state.photo) {
                    item {
                        Text(
                            "Fotos wählen: Zifferblatt gedrückt halten, dann Anpassen. Bis dahin steht ein Platzhalter.",
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                item {
                    Text(
                        "Felder „Andere App“: Zifferblatt gedrückt halten, dann Anpassen.",
                        textAlign = TextAlign.Center,
                        color = Color.Gray,
                    )
                }
                item {
                    Button(
                        onClick = {
                            vm.clearInstall()
                            onClose()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("OK") },
                    )
                }
            }
            is InstallUi.Failed -> {
                item { ListHeader { Text("Hat nicht geklappt") } }
                item { Text("Schritt: ${state.step}", textAlign = TextAlign.Center) }
                item { Text(state.detail, textAlign = TextAlign.Center, color = Color.Gray) }
                item {
                    Button(
                        onClick = {
                            vm.clearInstall()
                            onClose()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Zurück") },
                    )
                }
            }
        }
    }
}
