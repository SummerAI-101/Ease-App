package com.healthdiary.app.ui.notes

import android.content.Context
import android.graphics.*
import com.healthdiary.app.R

internal object NoteAiPaper {
    fun resource(template: Int): Int? = when(template) {
        0 -> R.drawable.note_paper_v256_cream
        1 -> R.drawable.note_paper_v256_travel
        2 -> R.drawable.note_paper_v256_botanical
        4 -> R.drawable.note_paper_v256_picnic
        5 -> R.drawable.note_paper_v256_cat
        6 -> R.drawable.note_paper_v256_night
        7 -> R.drawable.note_paper_v256_archive
        11 -> R.drawable.note_paper_v256_annual
        8 -> R.drawable.note_paper_ai_garden
        9 -> R.drawable.note_paper_ai_ocean
        10 -> R.drawable.note_paper_ai_cafe
        else -> null
    }
    private val cache=object: android.util.LruCache<Int,Bitmap>(24*1024*1024) {
        override fun sizeOf(key: Int,value: Bitmap)=value.allocationByteCount
    }
    fun draw(context: Context,c: Canvas,template: Int,w: Float,h: Float): Boolean {
        if (template in ActiveNoteTemplateIds) {
            drawNoteStationery(c, template, w, h)
            return true
        }
        val id=resource(template) ?: return false
        val image=synchronized(cache) {
            cache.get(id) ?: BitmapFactory.decodeResource(context.resources,id).also { cache.put(id,it) }
        }
        c.drawBitmap(image,null,RectF(0f,0f,w,h),Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return true
    }
}
