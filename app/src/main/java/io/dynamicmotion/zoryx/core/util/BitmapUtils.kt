package io.dynamicmotion.zoryx.core.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.drawable.Drawable
import java.io.ByteArrayOutputStream

object BitmapUtils {
    
    /**
     * Converts a Drawable to a Bitmap.
     * Crops to center square to maintain aspect ratio.
     */
    fun drawableToBitmap(
        drawable: Drawable, 
        sizeDp: Int, 
        density: Float,
        useAlpha: Boolean = true
    ): Bitmap {
        val sizePx = (sizeDp * density).toInt()
        val config = if (useAlpha) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565
        
        // First, get the intrinsic dimensions
        val intrinsicWidth = drawable.intrinsicWidth.takeIf { it > 0 } ?: sizePx
        val intrinsicHeight = drawable.intrinsicHeight.takeIf { it > 0 } ?: sizePx
        
        // Create bitmap at intrinsic size first
        val sourceBitmap = Bitmap.createBitmap(intrinsicWidth, intrinsicHeight, config)
        val sourceCanvas = Canvas(sourceBitmap)
        drawable.setBounds(0, 0, intrinsicWidth, intrinsicHeight)
        drawable.draw(sourceCanvas)
        
        // Crop to center square
        val croppedBitmap = cropToCenterSquare(sourceBitmap)
        
        // Scale to target size
        val scaledBitmap = Bitmap.createScaledBitmap(croppedBitmap, sizePx, sizePx, true)
        
        // Recycle intermediate bitmaps
        if (sourceBitmap != croppedBitmap) {
            sourceBitmap.recycle()
        }
        if (croppedBitmap != scaledBitmap) {
            croppedBitmap.recycle()
        }
        
        return scaledBitmap
    }
    
    /**
     * Crops a bitmap to center square.
     * Preserves aspect ratio for circular display.
     */
    fun cropToCenterSquare(bitmap: Bitmap): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        
        // Already square
        if (width == height) return bitmap
        
        // Crop to center square
        val size = minOf(width, height)
        val x = (width - size) / 2
        val y = (height - size) / 2
        
        return Bitmap.createBitmap(bitmap, x, y, size, size)
    }
    
    /**
     * Scales a bitmap maintaining aspect ratio and cropping to center.
     */
    fun scaleAndCropCenter(bitmap: Bitmap, targetSizePx: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        
        // Calculate scale to cover target size
        val scale = maxOf(
            targetSizePx.toFloat() / width,
            targetSizePx.toFloat() / height
        )
        
        val scaledWidth = (width * scale).toInt()
        val scaledHeight = (height * scale).toInt()
        
        // Scale first
        val scaledBitmap = Bitmap.createScaledBitmap(bitmap, scaledWidth, scaledHeight, true)
        
        // Then crop to center
        val croppedBitmap = cropToCenterSquare(scaledBitmap)
        
        // Final scale to exact size
        val finalBitmap = if (croppedBitmap.width != targetSizePx) {
            val result = Bitmap.createScaledBitmap(croppedBitmap, targetSizePx, targetSizePx, true)
            if (scaledBitmap != bitmap) scaledBitmap.recycle()
            if (croppedBitmap != result) croppedBitmap.recycle()
            result
        } else {
            croppedBitmap
        }
        
        return finalBitmap
    }
    
    /**
     * Checks if a drawable has transparency.
     */
    fun hasTransparency(drawable: Drawable): Boolean {
        return drawable.opacity != android.graphics.PixelFormat.OPAQUE
    }
    
    fun safeRecycle(bitmap: Bitmap?) {
        try {
            bitmap?.recycle()
        } catch (e: Exception) {
            // Ignore
        }
    }
}