package com.trastealabs.tiempo.ui.scene

import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.trastealabs.tiempo.R
import com.trastealabs.tiempo.domain.SkyEffects
import com.trastealabs.tiempo.domain.SkyPhoto
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Las fotos del cielo (009), decodificadas al tamaño en que se pintan y guardadas en memoria: la que se ve, la del
 * fundido y las de la ventana del día ([capacity]). Una por actividad. Se decodifica con `inSampleSize` en `ARGB_8888` y
 * se sube a la GPU con `prepareToDraw()`. También guarda las últimas capas de luz ([light]), que cuestan más que una foto.
 *
 * [loader] es donde se preparan las escenas antes de enseñarlas (029); los tests ponen uno que no salta de hilo.
 */
class PhotoCache(
    context: Context,
    private val capacity: Int = 6,
    val loader: CoroutineDispatcher = Dispatchers.Default,
) {
    private val resources: Resources = context.applicationContext.resources

    private data class Key(val res: Int, val sample: Int)

    private val photos = object : LinkedHashMap<Key, ImageBitmap>(capacity, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, ImageBitmap>?) = size > capacity
    }

    /** [photo] para pintarla en [widthPx] × [heightPx] (cubriendo): lo más pequeña que no pierda detalle. */
    fun get(photo: SkyPhoto, widthPx: Int, heightPx: Int): ImageBitmap {
        val sample = sampleFor(PHOTO_WIDTH, PHOTO_HEIGHT, widthPx, heightPx)
        return load(resOf(photo), sample)
    }

    /**
     * [photo] para la escena de [widthPx] × [heightPx], a la mitad de sus píxeles como mucho (029): son degradados muy
     * suaves y, ampliada, no cambia más de 4 niveles sobre 255. Así ocupa 2,6 MB y no 10,4, también en pantallas grandes.
     */
    fun scene(photo: SkyPhoto, widthPx: Int, heightPx: Int): ImageBitmap =
        get(photo, minOf(widthPx, PHOTO_WIDTH) / 2, minOf(heightPx, PHOTO_HEIGHT) / 2)

    private data class LightKey(val effects: SkyEffects, val widthPx: Int, val heightPx: Int, val density: Float)

    private val lights = object : LinkedHashMap<LightKey, LightLayer>(LIGHTS, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<LightKey, LightLayer>?) = size > LIGHTS
    }

    /** La capa de luz de [effects] para una pantalla de [widthPx] × [heightPx]. Si otro hilo la está haciendo, la espera. */
    fun light(effects: SkyEffects, widthPx: Int, heightPx: Int, density: Float): LightLayer = synchronized(lights) {
        lights.getOrPut(LightKey(effects, widthPx, heightPx, density)) {
            val clouds = if (LightLayer.needsClouds(effects)) cloudLayer(heightPx) else null
            LightLayer(effects, widthPx.toFloat(), heightPx.toFloat(), density, clouds)
        }
    }

    /**
     * La capa de nubes de delante (P2), para [heightPx] de alto de pantalla. Se guarda a su resolución de cálculo, la
     * mitad de lo que ocupa en pantalla (es blanda y la app la estira): en pantallas pequeñas se reduce otro tanto.
     */
    fun cloudLayer(heightPx: Int): ImageBitmap {
        val sample = sampleFor(LAYER_WIDTH, LAYER_HEIGHT, 1, heightPx * 7 / 20)
        return load(R.drawable.sky_cloud_layer, sample)
    }

    /** Cuántas hay guardadas (tests). */
    val count: Int get() = synchronized(photos) { photos.size }

    private fun load(@DrawableRes res: Int, sample: Int): ImageBitmap = synchronized(photos) {
        photos.getOrPut(Key(res, sample)) {
            val options = BitmapFactory.Options().apply {
                inScaled = false
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bitmap = BitmapFactory.decodeResource(resources, res, options) ?: error("No se pudo leer la foto $res")
            bitmap.prepareToDraw()
            bitmap.asImageBitmap()
        }
    }

    companion object {
        /** Capas de luz guardadas: la que se ve y la del fundido. */
        private const val LIGHTS = 2

        /** El tamaño de las fotos que escribe `tools/build_skies.py`. */
        const val PHOTO_WIDTH = 1080
        const val PHOTO_HEIGHT = 2400
        /** La capa de nubes, a la mitad de su tamaño de pintar (2 anchos de pantalla por 0,7 de alto). */
        const val LAYER_WIDTH = 1080
        const val LAYER_HEIGHT = 793

        /** La mayor potencia de 2 que, al dividir la foto, aún la deja cubrir [w] × [h]. */
        fun sampleFor(photoW: Int, photoH: Int, w: Int, h: Int): Int {
            if (w <= 0 || h <= 0) return 1
            var sample = 1
            while (photoW / (sample * 2) >= w && photoH / (sample * 2) >= h) sample *= 2
            return sample
        }

        @DrawableRes
        fun resOf(photo: SkyPhoto): Int = when (photo) {
            SkyPhoto.CLEAR_COOL -> R.drawable.sky_despejado_frio
            SkyPhoto.CLEAR_MILD -> R.drawable.sky_despejado_templado
            SkyPhoto.CLEAR_HOT -> R.drawable.sky_despejado_calor
            SkyPhoto.SCORCHING -> R.drawable.sky_calor_fuerte
            SkyPhoto.CLOUDS -> R.drawable.sky_nubes
            SkyPhoto.FOG -> R.drawable.sky_niebla
            SkyPhoto.RAIN -> R.drawable.sky_lluvia
            SkyPhoto.STORM -> R.drawable.sky_tormenta
            SkyPhoto.SNOW -> R.drawable.sky_nieve
            SkyPhoto.GOLDEN_CLEAR -> R.drawable.sky_dorada_despejado
            SkyPhoto.GOLDEN_CLOUDS -> R.drawable.sky_dorada_nubes
            SkyPhoto.NIGHT_CLEAR -> R.drawable.sky_noche_despejada
            SkyPhoto.NIGHT_CLOUDS -> R.drawable.sky_noche_nubes
            SkyPhoto.NIGHT_RAIN -> R.drawable.sky_noche_lluvia
        }
    }
}
