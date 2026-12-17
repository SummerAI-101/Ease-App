package com.healthdiary.app.ui.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.TextUnit
import com.healthdiary.app.data.fonts.BundledFonts

/** Export typography is independent of the user's global interface font choice. */
@Composable
fun ShareText(text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified, fontStyle: FontStyle? = null, fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null, letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null, textAlign: TextAlign? = null, lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip, softWrap: Boolean = true, maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1, onTextLayout: ((TextLayoutResult) -> Unit)? = null, style: TextStyle = LocalTextStyle.current,
    titleRole: Boolean = isShareTitle(fontSize, style)) {
    val family = BundledFonts.shareFamily(titleRole)
    EaseText(text, modifier, color, fontSize, fontStyle,
        if (family == BundledFonts.title) FontWeight.Normal else fontWeight, family, letterSpacing,
        textDecoration, textAlign, lineHeight, overflow, softWrap, maxLines, minLines, onTextLayout, style)
}

internal fun isShareTitle(fontSize: TextUnit, style: TextStyle): Boolean {
    val size = if (fontSize == TextUnit.Unspecified) style.fontSize else fontSize
    return size.isSp && size.value >= 22f
}

/** The camera stays handwritten even when the global interface uses the system font. */
@Composable
fun CameraHandText(text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified, textAlign: TextAlign? = null) {
    EaseText(text, modifier, color, fontSize, textAlign = textAlign)
}
