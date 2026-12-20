package com.zerotoempire.game

import android.content.Context
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/** Cache partagé des feuilles FX 4x2 (512 px) pour éviter un décodage par instance. */
internal object SpriteSheets {
    private val cache = mutableMapOf<Int, ImageBitmap>()

    fun bitmap(context: Context, @DrawableRes resId: Int): ImageBitmap =
        cache.getOrPut(resId) {
            BitmapFactory.decodeResource(context.resources, resId).asImageBitmap()
        }
}
