package com.igor.biblia.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

/** Arte compartilhável de um versículo (1:1 ou 9:16), desenhada localmente. */
object VerseArt {
    data class Backdrop(val name: String, val colors: IntArray)
    data class Face(val name: String, val typeface: Typeface)

    val backdrops = listOf(
        Backdrop("Aurora", intArrayOf(0xFF1E3A5F.toInt(), 0xFF3D7EA6.toInt())),
        Backdrop("Crepúsculo", intArrayOf(0xFF3B1F4A.toInt(), 0xFFC45C26.toInt())),
        Backdrop("Oliveira", intArrayOf(0xFF1F3D2B.toInt(), 0xFF6B8F5A.toInt())),
        Backdrop("Areia", intArrayOf(0xFF8A6A3B.toInt(), 0xFFD7C4A3.toInt())),
        Backdrop("Noite", intArrayOf(0xFF0E1116.toInt(), 0xFF1C2A4A.toInt())),
        Backdrop("Vinhedo", intArrayOf(0xFF4A1020.toInt(), 0xFF8B3A4A.toInt())),
        Backdrop("Marfim", intArrayOf(0xFFF4E6C8.toInt(), 0xFFE8D5B0.toInt())),
        Backdrop("Céu", intArrayOf(0xFF87B8D9.toInt(), 0xFFE8F1F8.toInt())),
    )
    val faces = listOf(
        Face("Serif", Typeface.SERIF),
        Face("Sans", Typeface.SANS_SERIF),
        Face("Clássica", Typeface.create(Typeface.SERIF, Typeface.BOLD)),
    )

    fun render(text: String, ref: String, translation: String, width: Int, height: Int, colors: IntArray, face: Typeface): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), colors[0], colors[1], Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null
        val light = isLight(colors[0]) && isLight(colors[1])
        val fg = if (light) 0xFF2A2218.toInt() else 0xFFF7F1E8.toInt()
        val sub = if (light) 0xFF5A4A38.toInt() else 0xFFD8CFC2.toInt()
        val pad = width * 0.1f
        val maxW = (width - pad * 2).toInt().coerceAtLeast(100)
        val body = "“$text”"
        var size = width * 0.055f
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
        tp.typeface = Typeface.create(face, Typeface.ITALIC)
        tp.color = fg
        var layout: StaticLayout
        while (true) {
            tp.textSize = size
            layout = StaticLayout.Builder.obtain(body, 0, body.length, tp, maxW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(0f, 1.18f)
                .build()
            if (layout.height < height * 0.62f || size < width * 0.026f) break
            size *= 0.9f
        }
        val top = (height - layout.height) / 2f - height * 0.04f
        c.save()
        c.translate((width - layout.width) / 2f, top)
        layout.draw(c)
        c.restore()
        paint.color = sub
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.create(face, Typeface.BOLD)
        paint.textSize = width * 0.032f
        c.drawText(ref, width / 2f, top + layout.height + width * 0.07f, paint)
        paint.typeface = Typeface.create(face, Typeface.NORMAL)
        paint.textSize = width * 0.022f
        paint.color = sub
        c.drawText(translation, width / 2f, height - pad * 0.65f, paint)
        return bmp
    }

    private fun isLight(color: Int): Boolean {
        val r = (color shr 16 and 0xFF) / 255f
        val g = (color shr 8 and 0xFF) / 255f
        val b = (color and 0xFF) / 255f
        return 0.299f * r + 0.587f * g + 0.114f * b > 0.65f
    }

    fun share(ctx: Context, bmp: Bitmap) {
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        val f = File(dir, "versiculo.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 92, it) }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        val i = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(i, "Compartilhar versículo"))
    }

    fun save(ctx: Context, bmp: Bitmap): Boolean {
        return runCatching {
            val name = "versiculo_${System.currentTimeMillis()}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= 29) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/BibliaEstudo")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@runCatching false
            ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 92, it) }
                ?: return@runCatching false
            if (Build.VERSION.SDK_INT >= 29) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                ctx.contentResolver.update(uri, values, null, null)
            }
            Toast.makeText(ctx, "Salvo em Imagens/BibliaEstudo", Toast.LENGTH_SHORT).show()
            true
        }.getOrElse {
            Toast.makeText(ctx, "Não foi possível salvar. Tente compartilhar.", Toast.LENGTH_SHORT).show()
            false
        }
    }
}
