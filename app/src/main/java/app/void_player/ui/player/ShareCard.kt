package app.void_player.ui.player

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import androidx.core.content.FileProvider
import app.void_player.data.Song
import app.void_player.ui.albumArtUri
import java.io.File
import java.io.FileOutputStream

object ShareCard {
    fun share(context: Context, song: Song, lines: List<String>) {
        val bitmap = render(context, song, lines)
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "void-lyrics-${song.id}.png")
        FileOutputStream(file).use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        val uri: Uri = FileProvider.getUriForFile(
            context, "app.void_player.fileprovider", file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, null))
    }

    private fun render(context: Context, song: Song, lines: List<String>): Bitmap {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.BLACK)

        val artwork = runCatching {
            context.contentResolver.openInputStream(albumArtUri(song.albumId))?.use {
                BitmapFactory.decodeStream(it)
            }
        }.getOrNull()
        if (artwork != null) {
            val dest = RectF(90f, 90f, 990f, 990f)
            canvas.save()
            val path = android.graphics.Path().apply {
                addRoundRect(dest, 48f, 48f, android.graphics.Path.Direction.CW)
            }
            canvas.clipPath(path)
            canvas.drawBitmap(artwork, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 56f
            isFakeBoldText = true
        }
        val artistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.LTGRAY
            textSize = 42f
        }
        val lyricPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 46f
        }
        var y = 1070f
        canvas.drawText(song.title.take(34), 90f, y, titlePaint)
        y += 58f
        canvas.drawText(song.artist.take(40), 90f, y, artistPaint)
        y += 76f
        for (line in lines.take(3)) {
            canvas.drawText(line.take(38), 90f, y, lyricPaint)
            y += 60f
        }
        val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.GRAY
            textSize = 36f
        }
        canvas.drawText("Void", 90f, height - 48f, logoPaint)
        return bitmap
    }
}
