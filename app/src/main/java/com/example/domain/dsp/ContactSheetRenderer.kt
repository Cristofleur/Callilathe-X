package com.example.domain.dsp

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import com.example.domain.model.NegativeAsset
import com.example.domain.model.NegativeFlag
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * M3.7 Contact sheet PNG renderer for photographic sessions.
 * Includes filename, star rating, flag/reject badge, reference marker, and decode status.
 */
object ContactSheetRenderer {

  fun render(
    title: String,
    items: List<Pair<NegativeAsset, Bitmap>>,
    columns: Int = 3,
    cellWidth: Int = 320,
    cellHeight: Int = 360,
  ): Bitmap {
    val cols = columns.coerceIn(1, 5)
    val rows = max(1, ceil(items.size / cols.toFloat()).toInt())
    val headerH = 72
    val pad = 16
    val totalW = pad + cols * (cellWidth + pad)
    val totalH = headerH + pad + rows * (cellHeight + pad)

    val out = Bitmap.createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.drawColor(Color.rgb(16, 13, 20))

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(231, 215, 181)
      textSize = 26f
      isFakeBoldText = true
    }
    val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(200, 194, 184)
      textSize = 14f
    }
    val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      textSize = 13f
      isFakeBoldText = true
    }
    val borderPaint = Paint().apply {
      style = Paint.Style.STROKE
      strokeWidth = 2f
      color = Color.rgb(74, 58, 92)
    }

    canvas.drawText(title.uppercase(), pad.toFloat(), 44f, titlePaint)
    canvas.drawText("${items.size} FRAMES  ·  OFFLINE CONTACT SHEET", pad.toFloat(), 64f, metaPaint)

    items.forEachIndexed { idx, (asset, bmp) ->
      val r = idx / cols
      val c = idx % cols
      val x0 = pad + c * (cellWidth + pad)
      val y0 = headerH + pad + r * (cellHeight + pad)
      val imgH = cellHeight - 54

      // Cell background
      canvas.drawRect(
        x0.toFloat(),
        y0.toFloat(),
        (x0 + cellWidth).toFloat(),
        (y0 + cellHeight).toFloat(),
        Paint().apply { color = Color.rgb(26, 21, 32) },
      )
      // Aspect-fit thumbnail
      if (!bmp.isRecycled && bmp.width > 0 && bmp.height > 0) {
        val scale = min((cellWidth - 12f) / bmp.width, (imgH - 12f) / bmp.height)
        val dw = (bmp.width * scale).toInt()
        val dh = (bmp.height * scale).toInt()
        val dx = x0 + (cellWidth - dw) / 2
        val dy = y0 + (imgH - dh) / 2
        canvas.drawBitmap(bmp, null, Rect(dx, dy, dx + dw, dy + dh), Paint(Paint.FILTER_BITMAP_FLAG))
      }

      canvas.drawRect(x0.toFloat(), y0.toFloat(), (x0 + cellWidth).toFloat(), (y0 + cellHeight).toFloat(), borderPaint)
      val textY = y0 + imgH + 18f
      canvas.drawText(asset.displayName.take(24), (x0 + 8).toFloat(), textY, metaPaint)

      val stars = "★".repeat(asset.rating.coerceIn(0, 5)) + "☆".repeat((5 - asset.rating.coerceIn(0, 5)))
      val flagLabel = when (asset.flag) {
        NegativeFlag.PICK -> "PICK"
        NegativeFlag.REJECT -> "REJECT"
        NegativeFlag.NONE -> if (asset.isReference) "REF" else ""
      }
      badgePaint.color = when (asset.flag) {
        NegativeFlag.PICK -> Color.rgb(102, 200, 117)
        NegativeFlag.REJECT -> Color.rgb(232, 93, 117)
        NegativeFlag.NONE -> Color.rgb(243, 77, 173)
      }
      canvas.drawText(stars, (x0 + 8).toFloat(), textY + 20f, metaPaint)
      if (flagLabel.isNotEmpty()) {
        canvas.drawText(flagLabel, (x0 + cellWidth - 68).toFloat(), textY + 20f, badgePaint)
      }
    }
    return out
  }
}
