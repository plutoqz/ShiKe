package com.shike.app.core.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.shike.app.core.achievements.EvaluatedAchievement
import com.shike.app.core.database.journal.MomentWithDetails
import com.shike.app.core.database.journal.MoodType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Renders tactile Xuan-paper bookmark PNG cards (1080px wide) for moments or achievement seals,
 * saving directly into the device's Pictures/Shike gallery (100% local, zero sharing friction).
 */
object BookmarkCardExporter {

    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy.MM.dd", Locale.CHINA)

    suspend fun exportMomentBookmark(
        context: Context,
        detail: MomentWithDetails,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val width = 1080
            val padX = 96f
            val contentW = (width - padX * 2).toInt()
            val bodyText = detail.moment.content.ifBlank { detail.moment.clipTitle.orEmpty().ifBlank { "此时无声，胜有声。" } }

            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2C2925")
                textSize = 44f
                typeface = Typeface.SERIF
            }
            val bodyLayout = StaticLayout.Builder
                .obtain(bodyText, 0, bodyText.length, bodyPaint, contentW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(22f, 1.0f)
                .build()

            val reflectionText = detail.reflections.lastOrNull()?.let { "✦ ${it.dateKey} 回望：${it.content}" }
            val refPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#7A7368")
                textSize = 32f
                typeface = Typeface.SERIF
            }
            val refLayout = reflectionText?.let {
                StaticLayout.Builder
                    .obtain(it, 0, it.length, refPaint, contentW - 32)
                    .setLineSpacing(14f, 1.0f)
                    .build()
            }

            val height = (420 + bodyLayout.height + (refLayout?.height?.plus(60) ?: 0)).coerceIn(720, 2200)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            drawPaperBackdrop(canvas, width, height)

            // Header date & mood
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#B88652")
                textSize = 30f
                typeface = Typeface.SERIF
                letterSpacing = 0.08f
            }
            val moodText = MoodType.labelOf(detail.moment.mood)?.let { "  ·  $it" } ?: ""
            canvas.drawText("拾刻 · ${detail.moment.dateKey}$moodText", padX, 130f, headerPaint)

            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E2D8C8")
                strokeWidth = 2f
            }
            canvas.drawLine(padX, 162f, width - padX, 162f, linePaint)

            // Body
            canvas.save()
            canvas.translate(padX, 220f)
            bodyLayout.draw(canvas)
            canvas.restore()

            var cursorY = 220f + bodyLayout.height + 44f
            if (refLayout != null) {
                val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#B88652")
                    strokeWidth = 5f
                }
                canvas.drawLine(padX, cursorY, padX, cursorY + refLayout.height, barPaint)
                canvas.save()
                canvas.translate(padX + 28f, cursorY)
                refLayout.draw(canvas)
                canvas.restore()
                cursorY += refLayout.height + 40f
            }

            // Footer
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#9A9185")
                textSize = 26f
            }
            val place = detail.moment.placeName?.let { "📍 $it  ·  " } ?: ""
            canvas.drawText("${place}拾起此刻的光阴", padX, height - 84f, footerPaint)

            // Small wax seal mark at bottom right
            drawMiniSeal(canvas, width - padX - 34f, height - 92f, "刻")

            saveBitmapToGallery(context, bitmap, "Shike_Moment_${detail.moment.dateKey}_${System.currentTimeMillis()}.png")
        }
    }

    suspend fun exportAchievementBookmark(
        context: Context,
        item: EvaluatedAchievement,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val width = 1080
            val height = 1320
            val padX = 96f
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            drawPaperBackdrop(canvas, width, height)

            val centerX = width / 2f
            val sealCenterY = 340f
            val accentColor = Color.parseColor("#B88652")

            // Double engraved wax seal rings
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                style = Paint.Style.STROKE
                strokeWidth = 5f
            }
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1FB88652")
                style = Paint.Style.FILL
            }
            canvas.drawCircle(centerX, sealCenterY, 138f, fillPaint)
            canvas.drawCircle(centerX, sealCenterY, 138f, ringPaint)
            ringPaint.strokeWidth = 2.5f
            canvas.drawCircle(centerX, sealCenterY, 114f, ringPaint)

            val sealCharPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                textSize = 72f
                typeface = Typeface.SERIF
                textAlign = Paint.Align.CENTER
            }
            val sealLabel = item.def.category.label.take(1)
            canvas.drawText(sealLabel, centerX, sealCenterY + 26f, sealCharPaint)

            // Category & Grade pill text
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                textSize = 30f
                letterSpacing = 0.14f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("✦  拾刻人生成就 · ${item.currentGradeLabel}  ✦", centerX, 560f, subPaint)

            // Title
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2C2925")
                textSize = 68f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("「${item.displayTitle}」", centerX, 665f, titlePaint)

            // Description
            val contentW = (width - padX * 2).toInt()
            val descPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#6E675E")
                textSize = 34f
            }
            val descText = item.attestationNote.ifBlank { item.def.description }
            val descLayout = StaticLayout.Builder
                .obtain(descText, 0, descText.length, descPaint, contentW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(16f, 1.0f)
                .build()
            canvas.save()
            canvas.translate(padX, 740f)
            descLayout.draw(canvas)
            canvas.restore()

            // Poetic quote
            val quote = item.def.poeticQuote
            if (quote.isNotBlank()) {
                val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#8A7459")
                    textSize = 32f
                    typeface = Typeface.SERIF
                }
                val quoteLayout = StaticLayout.Builder
                    .obtain("“$quote”", 0, quote.length + 2, quotePaint, contentW)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setLineSpacing(14f, 1.0f)
                    .build()
                canvas.save()
                canvas.translate(padX, 940f)
                quoteLayout.draw(canvas)
                canvas.restore()
            }

            // Date footer
            val dateStr = item.achievedDate ?: item.unlockedAt?.let {
                Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(dateFormatter)
            } ?: "已达成"
            val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#9A9185")
                textSize = 28f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("印证于 $dateStr  ·  拾刻 Shike", centerX, height - 108f, datePaint)

            saveBitmapToGallery(context, bitmap, "Shike_Seal_${item.def.code}_${System.currentTimeMillis()}.png")
        }
    }

    private fun drawPaperBackdrop(canvas: Canvas, width: Int, height: Int) {
        canvas.drawColor(Color.parseColor("#FAF6EE"))
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DFD5C3")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(RectF(36f, 36f, width - 36f, height - 36f), 28f, 28f, borderPaint)
        borderPaint.strokeWidth = 1.2f
        canvas.drawRoundRect(RectF(50f, 50f, width - 50f, height - 50f), 20f, 20f, borderPaint)
    }

    private fun drawMiniSeal(canvas: Canvas, cx: Float, cy: Float, ch: String) {
        val sealPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B65A4F")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(RectF(cx - 24f, cy - 24f, cx + 24f, cy + 24f), 8f, 8f, sealPaint)
        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B65A4F")
            textSize = 26f
            typeface = Typeface.SERIF
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(ch, cx, cy + 10f, txt)
    }

    private fun saveBitmapToGallery(context: Context, bitmap: Bitmap, fileName: String): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Shike")
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("无法创建相册图片")
            context.contentResolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: error("无法写入相册图片")
            bitmap.recycle()
            return "Pictures/Shike/$fileName"
        } else {
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "Shike")
            dir.mkdirs()
            val file = File(dir, fileName)
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()
            return file.absolutePath
        }
    }
}
