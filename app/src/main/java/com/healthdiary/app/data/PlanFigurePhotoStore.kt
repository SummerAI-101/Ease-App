package com.healthdiary.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Local, account-separated appearance. Imports use BackgroundStore's atomic validated copy. */
class PlanFigurePhotoStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("plan_figure_appearance", Context.MODE_PRIVATE)
    private val mutableRevision = MutableStateFlow(0L)
    val revision = mutableRevision.asStateFlow()
    private fun photo(owner: String): BackgroundStore {
        require(owner.matches(Regex("[a-f0-9]{64}")))
        return BackgroundStore(context, "plan_figure_$owner")
    }
    fun mode(owner: String): String {
        photo(owner)
        return prefs.getString(owner, "auto").orEmpty()
    }
    fun exists(owner: String) = photo(owner).exists()
    fun select(owner: String, mode: String) {
        photo(owner)
        require(mode in listOf("auto", "male", "female", "custom"))
        require(mode != "custom" || exists(owner))
        check(prefs.edit().putString(owner, mode).commit())
        mutableRevision.value++
    }
    fun save(owner: String, uri: Uri): Boolean {
        if(!photo(owner).save(uri)) return false
        select(owner, "custom")
        return true
    }
    fun decode(owner: String): Bitmap? {
        val stored = photo(owner)
        val bitmap = stored.decode(2_000_000L) ?: return null
        val orientation = runCatching { ExifInterface(stored.path).getAttributeInt(
            ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }.getOrDefault(1)
        val matrix = Matrix()
        when(orientation) {
            2 -> matrix.setScale(-1f,1f)
            3 -> matrix.setRotate(180f)
            4 -> matrix.setScale(1f,-1f)
            5 -> { matrix.setRotate(90f); matrix.postScale(-1f,1f) }
            6 -> matrix.setRotate(90f)
            7 -> { matrix.setRotate(-90f); matrix.postScale(-1f,1f) }
            8 -> matrix.setRotate(-90f)
            else -> return trimTransparentMargins(bitmap)
        }
        val oriented=Bitmap.createBitmap(bitmap,0,0,bitmap.width,bitmap.height,matrix,true).also {
            if(it !== bitmap) bitmap.recycle()
        }
        return trimTransparentMargins(oriented)
    }

    /** Only trim empty alpha margins for display; the original import remains untouched. */
    private fun trimTransparentMargins(bitmap: Bitmap): Bitmap {
        if(!bitmap.hasAlpha()) return bitmap
        val pixels=IntArray(bitmap.width*bitmap.height)
        bitmap.getPixels(pixels,0,bitmap.width,0,0,bitmap.width,bitmap.height)
        var left=bitmap.width;var right=-1;var top=bitmap.height;var bottom=-1
        pixels.forEachIndexed { index,pixel ->
            if((pixel ushr 24)>32) {
                val x=index%bitmap.width;val y=index/bitmap.width
                if(x<left) left=x
                if(x>right) right=x
                if(y<top) top=y
                if(y>bottom) bottom=y
            }
        }
        if(right<left) return bitmap
        val padding=maxOf(4,minOf(bitmap.width,bitmap.height)/64)
        left=(left-padding).coerceAtLeast(0);top=(top-padding).coerceAtLeast(0)
        right=(right+padding+1).coerceAtMost(bitmap.width);bottom=(bottom+padding+1).coerceAtMost(bitmap.height)
        if(left==0 && top==0 && right==bitmap.width && bottom==bitmap.height) return bitmap
        return Bitmap.createBitmap(bitmap,left,top,right-left,bottom-top).also { if(it!==bitmap) bitmap.recycle() }
    }
}
