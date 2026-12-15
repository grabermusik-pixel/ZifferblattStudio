package de.grabermusik.zifferblatt.install

import android.content.Context
import android.content.pm.PackageManager
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.wear.watchfacepush.WatchFacePushManagerFactory
import com.android.developers.androidify.watchface.creator.PackPackage
import com.google.android.wearable.watchface.validator.client.DwfValidatorFactory
import de.grabermusik.zifferblatt.model.Design
import de.grabermusik.zifferblatt.render.FaceRenderer
import de.grabermusik.zifferblatt.wff.WffBuilder
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Baut aus einem Design ein Watch-Face-Format-Paket direkt auf der Uhr und übergibt es
 * über Watch Face Push an das System.
 */
class FaceInstaller(private val context: Context) {

    sealed interface Result {
        /** Installiert; [active] sagt, ob es auch gleich als aktives Zifferblatt gesetzt wurde. */
        data class Done(val active: Boolean) : Result
        data class Failed(val step: String, val detail: String) : Result
    }

    fun canSetActive(): Boolean =
        ContextCompat.checkSelfPermission(context, PERMISSION_SET_ACTIVE) == PackageManager.PERMISSION_GRANTED

    suspend fun install(d: Design, onStep: (String) -> Unit): Result = withContext(Dispatchers.Default) {
        var step = "Bilder zeichnen"
        try {
            onStep(step)
            val images = FaceRenderer.packageImages(d)

            step = "Paket bauen"
            onStep(step)
            val facePackage = context.packageName + ".watchfacepush.z" + d.id.filter { it.isLetterOrDigit() }.lowercase()
            val versionCode = (System.currentTimeMillis() / 1000L).toInt()
            val pack = PackPackage(WffBuilder.manifestXml(facePackage, d.name, versionCode, WffBuilder.formatVersion(d)))
            pack.resources.add(PackPackage.Resource.fromStringContents("raw", "watchface.xml", WffBuilder.build(d)))
            pack.resources.add(PackPackage.Resource.fromStringContents("xml", "watch_face_info.xml", WffBuilder.watchFaceInfoXml()))
            pack.resources.add(PackPackage.Resource.fromStringContents("values", "strings.xml", WffBuilder.stringsXml(d)))
            images.forEach { (name, bytes) ->
                pack.resources.add(PackPackage.Resource.fromByteArrayContents("drawable", "$name.png", bytes))
            }
            val signed = signApk(pack.compileApk())
            val apk = File(context.cacheDir, "zifferblatt.apk")
            apk.writeBytes(signed)

            step = "Prüfen"
            onStep(step)
            val validation = DwfValidatorFactory.create().validate(apk, context.packageName)
            if (validation.failures().isNotEmpty()) {
                val text = validation.failures().joinToString("; ") { it.name() + ": " + it.failureMessage() }
                return@withContext Result.Failed(step, text)
            }
            val token = validation.validationToken()

            step = "Installieren"
            onStep(step)
            val manager = WatchFacePushManagerFactory.createWatchFacePushManager(context)
            val listed = manager.listWatchFaces()
            val details = ParcelFileDescriptor.open(apk, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                val existing = listed.installedWatchFaceDetails.firstOrNull()
                if (existing == null && listed.remainingSlotCount > 0) {
                    manager.addWatchFace(fd, token)
                } else if (existing != null) {
                    manager.updateWatchFace(existing.slotId, fd, token)
                } else {
                    throw IllegalStateException("Kein freier Zifferblatt-Platz auf der Uhr")
                }
            }

            var active = runCatching { manager.isWatchFaceActive(details.packageName) }.getOrDefault(false)
            if (!active && canSetActive()) {
                step = "Aktivieren"
                onStep(step)
                active = runCatching { manager.setWatchFaceAsActive(details.slotId) }
                    .onFailure { Log.w(TAG, "Aktivieren nicht möglich", it) }
                    .isSuccess
            }
            Result.Done(active)
        } catch (t: Throwable) {
            Log.e(TAG, "Fehler bei: $step", t)
            Result.Failed(step, t.javaClass.simpleName + ": " + (t.message ?: "ohne Meldung"))
        }
    }

    companion object {
        private const val TAG = "FaceInstaller"
        const val PERMISSION_SET_ACTIVE = "com.google.wear.permission.SET_PUSHED_WATCH_FACE_AS_ACTIVE"
    }
}
