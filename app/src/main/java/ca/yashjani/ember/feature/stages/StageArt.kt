package ca.yashjani.ember.feature.stages

import androidx.annotation.DrawableRes
import ca.yashjani.ember.R

@DrawableRes
fun stageIllustration(number: Int): Int = when (number) {
    1 -> R.drawable.stage_1_fed
    2 -> R.drawable.stage_2_reserves
    3 -> R.drawable.stage_3_glycogen
    4 -> R.drawable.stage_4_switch
    5 -> R.drawable.stage_5_liver
    6 -> R.drawable.stage_6_brain
    else -> R.drawable.stage_7_extended
}
