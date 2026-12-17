package com.healthdiary.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.healthdiary.app.R
import com.healthdiary.app.ui.theme.LocalMemberSkin
import com.healthdiary.app.ui.theme.MemberSkin

internal enum class Expression(val ease: Int) {
    Tears(R.drawable.face_ease_tears),
    Sad(R.drawable.face_ease_sad),
    Calm(R.drawable.face_ease_calm),
    Smile(R.drawable.face_ease_smile),
    Laugh(R.drawable.face_ease_laugh),
    Angry(R.drawable.face_ease_angry),
    Sleepy(R.drawable.face_ease_sleepy),
    Wave(R.drawable.face_ease_wave),
    Wink(R.drawable.face_ease_wink)
}

@Composable
internal fun CharacterFace(expression: Expression, modifier: Modifier = Modifier, description: String? = null) {
    val image = when (LocalMemberSkin.current) {
        MemberSkin.XIAOYI, null -> expression.ease
    }
    Image(painterResource(image), description, modifier)
}
