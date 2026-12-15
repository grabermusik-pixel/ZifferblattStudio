# Zifferblatt Studio

Wear-OS-App, mit der man direkt auf der Uhr eigene Zifferblätter entwirft und installiert.

- **Voraussetzung:** Wear OS 6 oder neuer (z. B. Pixel Watch mit aktuellem System). Die App nutzt
  Watch Face Push; ältere Uhren unterstützen das nicht.
- **Bauen:** `./gradlew :app:assembleDebug` oder per GitHub Actions (`.github/workflows/build.yml`).
  Jeder Push auf `main` erzeugt ein Release mit `ZifferblattStudio.apk`.
- **Installieren:** APK per ADB über WLAN auf die Uhr spielen (`adb install ZifferblattStudio.apk`).

## Aufbau

| Ordner | Inhalt |
| --- | --- |
| `model/` | Datenmodell eines Zifferblatts, Vorlagen, Zufallsgenerator |
| `wff/` | Erzeugt das Watch-Face-Format-Dokument aus einem Design |
| `render/` | Zeichnet Vorschau, Hintergrund-, Zeiger- und Animationsbilder |
| `install/` | Baut das Zifferblatt-Paket auf der Uhr, signiert, prüft und installiert es |
| `ui/` | Oberfläche (Compose für Wear OS) |

## Fremde Bestandteile

- `PackPackage.kt`, `Signer.kt` und die Bibliotheken unter `jniLibs/` stammen aus Googles
  Beispielprojekt Androidify bzw. dem Projekt Pack (Apache-Lizenz 2.0).
