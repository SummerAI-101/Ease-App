package com.healthdiary.app.ui.posters

import com.healthdiary.app.R

/** Standalone food artwork, separate from the illustrations accompanying persona labels. */
internal fun energyFoodIllustration(food:EnergyFood):Int = when(food) {
    EnergyFood.RICE -> R.drawable.report_clay_rice
    EnergyFood.TEA -> R.drawable.report_clay_tea
    EnergyFood.CAKE -> R.drawable.report_clay_cake
    EnergyFood.CHICKEN -> R.drawable.report_clay_chicken
}
