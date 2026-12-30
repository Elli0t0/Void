package app.void_player.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.void_player.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ArtCache : LruCache<String, Bitmap>(
    (Runtime.getRuntime().maxMemory() / 8).toInt()
) {
    override fun sizeOf(key: String, value: Bitmap): Int =
        value.allocationByteCount
}

/** Song artwork: cached, loadThumbnail (API 29+), embedded fallback. */
@Composable
fun Artwork(
    song: Song,
    size: Dp,
    modifier: Modifier = Modifier,
    keepOld: Boolean = false,
    decodePx: Int? = null,
    corner: Dp = 10.dp
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val requestedPx = (size.value * density).toInt()
    val px = decodePx ?: when {
        requestedPx <= 128 -> 128
        requestedPx <= 256 -> 256
        requestedPx <= 512 -> 512
        else -> 1024
    }
    val key = "${song.id}-$px"
    val exact = remember(key) { ArtCache.get(key) }
    val cachedBitmap = remember(key) {
        exact ?: ArtCache.get("${song.id}-1024")
            ?: ArtCache.get("${song.id}-512")
            ?: ArtCache.get("${song.id}-256")
            ?: ArtCache.get("${song.id}-128")
    }
    var held by remember {
        mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
    }
    var loading by remember(key) {
        mutableStateOf(exact == null)
    }
    var loaded by remember(key) {
        mutableStateOf(cachedBitmap?.asImageBitmap())
    }
    val bitmap = loaded ?: if (keepOld && loading) held else null
    androidx.compose.runtime.SideEffect {
        if (loaded != null) held = loaded
    }
    LaunchedEffect(key) {
        if (exact != null) {
            loaded = exact.asImageBitmap()
            loading = false
        } else {
            val loadedBitmap = withContext(Dispatchers.IO) {
                val uri = Uri.parse(
                    "content://media/external/audio/media/${song.id}"
                )
                val loaded = runCatching {
                    if (Build.VERSION.SDK_INT >= 29) {
                        context.contentResolver
                            .loadThumbnail(uri, Size(px, px), null)
                    } else {
                        null
                    }
                }.getOrNull() ?: runCatching {
                    embeddedBitmap(context, uri, px)
                }.getOrNull()
                loaded?.also { ArtCache.put(key, it) }?.asImageBitmap()
            }
            if (loadedBitmap != null) loaded = loadedBitmap
            loading = false
        }
    }
    val imageAlpha by androidx.compose.animation.core
        .animateFloatAsState(
            targetValue = if (bitmap != null) 1f else 0f,
            animationSpec = androidx.compose.animation.core
                .tween(220),
            label = "artworkFade"
        )
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        val image = bitmap
        if (image != null) {
            androidx.compose.foundation.Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size).graphicsLayer {
                    alpha = if (cachedBitmap != null || keepOld) {
                        1f
                    } else {
                        imageAlpha
                    }
                }
            )
        } else {
            Icon(
                Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun embeddedBitmap(
    context: android.content.Context,
    uri: Uri,
    px: Int
): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        val bytes = retriever.embeddedPicture ?: return null
        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= px &&
            bounds.outHeight / (sample * 2) >= px
        ) {
            sample *= 2
        }
        BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply {
                inSampleSize = sample
            }
        )
    } finally {
        retriever.release()
    }
}

suspend fun preloadArtwork(
    context: android.content.Context,
    song: Song,
    px: Int = 512
) {
    val key = "${song.id}-$px"
    if (ArtCache.get(key) != null) return
    withContext(Dispatchers.IO) {
        val uri = Uri.parse(
            "content://media/external/audio/media/${song.id}"
        )
        val loaded = runCatching {
            if (Build.VERSION.SDK_INT >= 29) {
                context.contentResolver
                    .loadThumbnail(uri, Size(px, px), null)
            } else {
                null
            }
        }.getOrNull() ?: runCatching {
            embeddedBitmap(context, uri, px)
        }.getOrNull()
        loaded?.also { ArtCache.put(key, it) }
    }
}
