package com.healthdiary.app.ui.components

import androidx.compose.foundation.shape.GenericShape
import com.healthdiary.app.ui.icons.EaseIcons

/** Equal-size camera and add halves share a gently pinched, symmetric outline. */
internal val QuickActionCapsuleShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    moveTo(h * .46f, 0f)
    cubicTo(w * .43f, 0f, w * .44f, h * .045f, w * .5f, h * .045f)
    cubicTo(w * .56f, h * .045f, w * .57f, 0f, w - h * .45f, 0f)
    cubicTo(w - h * .12f, 0f, w, h * .12f, w, h * .48f)
    cubicTo(w, h * .86f, w - h * .12f, h, w - h * .45f, h)
    cubicTo(w * .57f, h, w * .56f, h * .955f, w * .5f, h * .955f)
    cubicTo(w * .44f, h * .955f, w * .43f, h, h * .46f, h)
    cubicTo(h * .13f, h, 0f, h * .86f, 0f, h * .50f)
    cubicTo(0f, h * .14f, h * .13f, 0f, h * .46f, 0f)
    close()
}

internal object QuickActionArtwork {
    val Camera = EaseIcons.PhotoCamera
    val Food = EaseIcons.RiceBowl
    val Water = EaseIcons.WaterDrop
    val Exercise = EaseIcons.FitnessCenter
    val Weight = EaseIcons.MonitorWeight
    val Ai = EaseIcons.AutoAwesome
    val Records = listOf(Food, Water, Exercise, Weight, Ai)
    val Album = EaseIcons.PhotoLibrary
    val FlipCamera = EaseIcons.Cameraswitch
    val Flash = EaseIcons.Bolt
}
