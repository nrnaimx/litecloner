package com.litecloner.app.feature.shortcut

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.litecloner.core.model.CloneRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Pins a Home screen shortcut using the cloned app's real icon + a small mint copy badge.
 */
object ShortcutHelper {
    suspend fun requestPinShortcut(
        context: Context,
        record: CloneRecord,
        appDrawable: Drawable?
    ): Boolean = withContext(Dispatchers.IO) {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            return@withContext false
        }

        val badgeNum = record.instanceIndex + 1
        val bitmap = buildBadgedBitmap(appDrawable, badgeNum)

        val launchIntent = Intent(context, ShortcutLaunchActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            putExtra(ShortcutLaunchActivity.EXTRA_CLONE_ID, record.cloneId)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        val shortcut = ShortcutInfoCompat.Builder(context, "clone_${record.cloneId}")
            .setShortLabel(record.displayLabel)
            .setLongLabel(record.displayLabel)
            .setIcon(IconCompat.createWithBitmap(bitmap))
            .setIntent(launchIntent)
            .build()

        ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
    }

    private fun buildBadgedBitmap(drawable: Drawable?, badgeNumber: Int): Bitmap {
        val size = 192
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        if (drawable != null) {
            val pad = 12
            drawable.setBounds(pad, pad, size - pad, size - pad)
            drawable.draw(canvas)
        } else {
            val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#4F46E5") }
            canvas.drawCircle(size / 2f, size / 2f, size * 0.42f, fallbackPaint)
        }

        // Small mint circle badge with copy number at top-left (matching Clonova style)
        val radius = 30f
        val cx = 36f
        val cy = 36f
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#101018") }
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#4AD4B0") }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0A1F1A")
            textSize = 32f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }

        canvas.drawCircle(cx, cy, radius + 4f, borderPaint)
        canvas.drawCircle(cx, cy, radius, badgePaint)
        val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(badgeNumber.toString(), cx, textY, textPaint)

        return bitmap
    }
}
