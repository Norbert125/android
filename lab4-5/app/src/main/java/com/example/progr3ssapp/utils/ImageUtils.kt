package com.example.progr3ssapp.utils

import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import android.util.Base64
import com.example.progr3ssapp.R
import com.google.android.material.color.MaterialColors
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.shape.ShapeAppearanceModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

private const val JPEG_QUALITY = 85

// Megjelenítéshez ennél nagyobb avatar felesleges, de nem is engedjük a memóriát elszállni
private const val DISPLAY_MAX_SIZE = 1024

/** A backend profileImageBase64 mezőjéből bitmap; üres vagy hibás adatnál null. */
fun decodeBase64Bitmap(base64: String?): Bitmap? {
    if (base64.isNullOrBlank()) return null
    // Egyes válaszok "data:image/jpeg;base64," előtaggal jönnek
    val payload = base64.substringAfter("base64,")
    return try {
        val bytes = Base64.decode(payload, Base64.DEFAULT)
        decodeSampled(bytes, DISPLAY_MAX_SIZE)
    } catch (e: IllegalArgumentException) {
        null
    }
}

/**
 * A képet legfeljebb maxSize hosszú oldalúra kicsinyíti és JPEG-be tömöríti.
 * A dekódolás inSampleSize-zal történik, így egy hatalmas fotó sem fogyasztja el a memóriát.
 */
fun downscaleToJpeg(bytes: ByteArray, maxSize: Int = 512): ByteArray {
    val decoded = decodeSampled(bytes, maxSize)
        ?: throw IllegalArgumentException("A kép nem dekódolható")

    val longest = maxOf(decoded.width, decoded.height)
    val scaled = if (longest > maxSize) {
        val ratio = maxSize.toFloat() / longest
        Bitmap.createScaledBitmap(
            decoded,
            (decoded.width * ratio).toInt().coerceAtLeast(1),
            (decoded.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    } else {
        decoded
    }

    // A kamerás fotók EXIF-ben tárolják az elforgatást, ezt a JPEG újratömörítés elveszíti
    val degrees = exifRotationDegrees(bytes)
    val upright = if (degrees != 0f) {
        Bitmap.createBitmap(
            scaled, 0, 0, scaled.width, scaled.height,
            Matrix().apply { postRotate(degrees) }, true
        )
    } else {
        scaled
    }

    val out = ByteArrayOutputStream()
    upright.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
    return out.toByteArray()
}

/** Az EXIF orientációból a szükséges forgatás fokban; olvashatatlan adatnál 0. */
private fun exifRotationDegrees(bytes: ByteArray): Float {
    return try {
        val orientation = ExifInterface(ByteArrayInputStream(bytes))
            .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    } catch (e: Exception) {
        0f
    }
}

/** Először csak a méretet olvassa ki, majd a legnagyobb 2-hatvány mintavétellel dekódol, ami még nem esik maxSize alá. */
private fun decodeSampled(bytes: ByteArray, maxSize: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    val longest = maxOf(bounds.outWidth, bounds.outHeight)
    var sample = 1
    while (longest / (sample * 2) >= maxSize) sample *= 2

    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
}

/** Kör alakú avatar: a sugár a méret fele (PILL), így nem kell fix méretet megadni. */
fun ShapeableImageView.makeCircular() {
    shapeAppearanceModel = shapeAppearanceModel.toBuilder()
        .setAllCornerSizes(ShapeAppearanceModel.PILL)
        .build()
}

/**
 * Az avatart a base64 képből tölti be, hiba vagy üres adat esetén a profil ikont mutatja.
 * A dekódolás a főszálon akasztana, ezért a háttérben fut; a scope a nézet életciklusához kötött,
 * így a nézet megszűnése után nem ér hozzá az ImageView-hoz.
 */
fun ShapeableImageView.bindAvatar(base64: String?, scope: CoroutineScope) {
    // Egy ImageView-hoz egyszerre egy dekódolás tartozik: a régebbi nem írhatja felül az újabb eredményt
    (tag as? Job)?.cancel()
    tag = null

    if (base64.isNullOrBlank()) {
        showPlaceholderAvatar()
        return
    }
    tag = scope.launch {
        val bitmap = withContext(Dispatchers.Default) { decodeBase64Bitmap(base64) }
        if (bitmap != null) {
            imageTintList = null
            setImageBitmap(bitmap)
        } else {
            showPlaceholderAvatar()
        }
    }
}

private fun ShapeableImageView.showPlaceholderAvatar() {
    setImageResource(R.drawable.ic_profile)
    // A vektor ikon fekete, ezért a témához igazított színre festjük
    imageTintList = ColorStateList.valueOf(
        MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant)
    )
}
