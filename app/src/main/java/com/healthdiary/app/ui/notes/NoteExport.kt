package com.healthdiary.app.ui.notes

import android.graphics.Bitmap
import android.os.Build

/**
 * 把 Compose 图层导出的位图变成**一定能压缩**的软件位图。
 *
 * `GraphicsLayer.toImageBitmap()` 正常给的就是 ARGB_8888 软件位图，但这个前提
 * 一旦因为 Compose 版本或硬件加速策略变化而不成立，表现是**导出直接失败**，
 * 而且堆栈落在 `bitmap.compress` 里、看不出跟显卡有关。这里显式转一次，
 * 代价只有一次拷贝。
 *
 * ⚠️ `Bitmap.Config.HARDWARE` 是 API 26 才有的常量，所以先判版本。
 */
fun Bitmap.ensureSoftware(): Bitmap =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && config == Bitmap.Config.HARDWARE) {
        copy(Bitmap.Config.ARGB_8888, false) ?: this
    } else {
        this
    }
