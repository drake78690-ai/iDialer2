package com.example.idialer.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.idialer.data.IDialerStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ContactImageCache {
    private val cache = object : LruCache<String, Bitmap>(16 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun clearFor(uriStr: String) {
        cache.remove("$uriStr|160")
        cache.remove("$uriStr|600")
    }

    suspend fun load(context: Context, uriStr: String, reqSize: Int): ImageBitmap? =
        withContext(Dispatchers.IO) {
            val cacheKey = "$uriStr|$reqSize"
            cache.get(cacheKey)?.let { return@withContext it.asImageBitmap() }

            val decoded = runCatching {
                val uri = Uri.parse(uriStr)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                var sample = 1
                while (bounds.outWidth / sample > reqSize * 2 || bounds.outHeight / sample > reqSize * 2) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            }.getOrNull()

            if (decoded != null) {
                cache.put(cacheKey, decoded)
                decoded.asImageBitmap()
            } else {
                null
            }
        }
}

@Composable
fun CachedContactAvatar(
    name: String,
    number: String,
    sizeDp: Int,
    refreshKey: Int = 0
) {
    val context = LocalContext.current
    val uriStr = remember(number, refreshKey) { IDialerStore.getContactPhoto(context, number) }
    var bitmap by remember(uriStr, refreshKey) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(uriStr, refreshKey) {
        bitmap = if (uriStr != null) ContactImageCache.load(context, uriStr, 160) else null
    }

    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(sizeDp.dp).clip(CircleShape)
        )
    } else {
        MonogramAvatar(name = name, size = sizeDp.dp)
    }
}
