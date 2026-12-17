package com.healthdiary.app.data.fonts

/** Keep old files usable by saved artwork while removing retired choices from the app. */
object FontChoicePolicy {
    val retired = setOf(
        "baocanmou", "chironheihk", "huninn", "bpmfhuninn", "wdxllubrifontsc", "wuhanhero",
        "zhaohua_title", "jianghu_gufeng", "xingqiu_feiyang", "gbaib_marker", "maoken_tangyuan",
        "lxgw_wenkai", "smiley_sans", "dymon_hand", "lemi_milk"
    )
    fun selectable(id: String) = id !in retired
    fun interfaceId(id: String) = id.takeIf(::selectable) ?: BundledFonts.NEOXIHEI
}
