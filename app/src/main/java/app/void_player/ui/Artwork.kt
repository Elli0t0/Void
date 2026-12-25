package app.void_player.ui

import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.void_player.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Song artwork: loadThumbnail (API 29+), embedded picture fallback. */
@Composable
fun Artwork(song: Song, size: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var bitmap by remember(song.id) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(song.id) {
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(
                    "content://media/external/audio/media/${song.id}"
                )
                if (Build.VERSION.SDK_INT >= 29) {
                    context.contentResolver
                        .loadThumbnail(uri, Size(512, 512), null)
                        .asImageBitmap()
                } else {
                    embeddedPicture(context, uri)
                }
            }.getOrNull() ?: runCatching {
                embeddedPicture(
                    context,
                    Uri.parse("content://media/external/audio/media/${song.id}")
                )
            }.getOrNull()
        }
    }
    val shape = RoundedCornerShape(10.dp)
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
                modifier = Modifier.size(size)
            )
        } else {
            Icon(
                Icons.Filled.Star,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun embeddedPicture(
    context: android.content.Context,
    uri: Uri
): ImageBitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        val bytes = retriever.embeddedPicture ?: return null
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } finally {
        retriever.release()
    }
}
