package com.healthdiary.app.ui.life

import android.graphics.*

/** Small native drawings stay crisp at every launcher size. */
internal object DoodleWidgetScene {
    fun draw(c: Canvas, w: Float, h: Float, style: Int, kind: String) {
        val ink = 0xFF55483D.toInt()
        val accent = intArrayOf(0xFFE9BA73.toInt(), 0xFFAFC8AD.toInt(), 0xFFBDB6DF.toInt())[Math.floorMod(style, 3)]
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFAEF.toInt() }
        c.drawRect(0f,0f,w,h,p)
        p.color = accent; p.alpha = 35
        c.drawCircle(w*.17f,h*.24f,h*.35f,p); c.drawCircle(w*.85f,h*.55f,h*.46f,p)
        p.alpha=255
        val unit=minOf(w/180f,h/130f)
        c.save(); c.translate(w*.57f,h*.08f); c.scale(unit,unit)
        p.style=Paint.Style.STROKE; p.strokeWidth=2.4f; p.strokeCap=Paint.Cap.ROUND; p.strokeJoin=Paint.Join.ROUND; p.color=ink
        fun line(a: Float,b: Float,x: Float,y: Float) = c.drawLine(a,b,x,y,p)
        // A tiny friend, with an oversized soft jumper and imperfect pen contours.
        p.style=Paint.Style.FILL; p.color=0xFFFFE3C3.toInt(); c.drawOval(RectF(12f,8f,40f,36f),p)
        p.style=Paint.Style.STROKE; p.color=ink; c.drawArc(RectF(11f,5f,41f,36f),175f,205f,false,p)
        c.drawCircle(23f,22f,.8f,p); c.drawCircle(33f,22f,.8f,p); c.drawArc(RectF(25f,24f,31f,29f),0f,170f,false,p)
        val body=Path().apply { moveTo(16f,36f); quadTo(4f,46f,8f,68f); quadTo(26f,74f,47f,67f); lineTo(40f,38f); close() }
        p.style=Paint.Style.FILL;p.color=accent;c.drawPath(body,p);p.style=Paint.Style.STROKE;p.color=ink;c.drawPath(body,p)
        line(18f,72f,15f,91f);line(35f,72f,42f,89f);line(15f,91f,5f,92f);line(42f,89f,52f,88f)
        line(11f,43f,-3f,56f);line(41f,43f,57f,34f)
        // The object gives each widget its own little story.
        p.color=ink
        when(kind) {
            "food" -> { c.drawArc(RectF(-26f,47f,4f,72f),0f,180f,false,p);line(-26f,59f,4f,59f);line(-20f,45f,-15f,36f);line(-10f,44f,-5f,35f) }
            "exercise" -> { line(-18f,49f,-18f,69f);line(-26f,54f,-26f,64f);line(-26f,59f,-8f,59f);line(-8f,50f,-8f,68f) }
            "day", "agenda" -> { c.drawRoundRect(RectF(49f,5f,77f,30f),3f,3f,p);line(49f,13f,77f,13f);line(56f,2f,56f,8f);line(70f,2f,70f,8f) }
            else -> { c.drawOval(RectF(48f,3f,83f,27f),p);line(55f,26f,51f,34f);line(51f,34f,64f,26f);c.drawCircle(59f,15f,1f,p);c.drawCircle(72f,15f,1f,p) }
        }
        p.color=accent;line(-32f,16f,-24f,19f);line(-28f,11f,-28f,23f)
        c.restore()
    }
}
