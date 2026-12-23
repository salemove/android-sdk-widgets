package com.glia.widgets.filepreview.data.source.local

import android.graphics.Bitmap
import androidx.collection.ArrayMap

/**
 * Synchronized, because logout can clear it from a background thread while a screen reads it.
 *
 * @hide
 */
class InAppBitmapCache private constructor() {

    private val bitmapsById: ArrayMap<String?, Bitmap?> = ArrayMap()

    @Synchronized
    fun putBitmap(id: String?, bitmap: Bitmap?) {
        bitmapsById[id] = bitmap
    }

    @Synchronized
    fun getBitmapById(id: String?): Bitmap? = bitmapsById[id]

    @Synchronized
    fun clear() {
        bitmapsById.clear()
    }

    /**
     * @hide
     */
    companion object {
        private val instance: InAppBitmapCache = InAppBitmapCache()

        @JvmStatic
        fun getInstance(): InAppBitmapCache = instance
    }
}
