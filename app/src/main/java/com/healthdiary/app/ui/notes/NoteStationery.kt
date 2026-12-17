package com.healthdiary.app.ui.notes

import androidx.compose.ui.graphics.Color
import java.time.LocalDate

/** Each layout has an intentional palette; legacy color IDs remain stored for compatibility. */
internal fun stationeryTone(templateId: Int): NotePaperTone {
    val colors = when (normalizeTemplateId(templateId)) {
        T_CALENDAR -> longArrayOf(0xFFF8EEE8, 0xFFC89280, 0xFF916354)
        T_RULED -> longArrayOf(0xFFF0F3EB, 0xFFB8C8AD, 0xFF6C8065)
        T_POSTMARK -> longArrayOf(0xFFF7F0E3, 0xFFC7B28C, 0xFF8D7755)
        T_STICKY -> longArrayOf(0xFFF4F1E9, 0xFFC9C0AF, 0xFF8B7E6A)
        T_RECEIPT -> longArrayOf(0xFFFAF2EB, 0xFFD0B6A4, 0xFF967760)
        T_QUOTE -> longArrayOf(0xFFF2EDF5, 0xFFC7B6D0, 0xFF877192)
        T_GRID -> longArrayOf(0xFFEDF2F6, 0xFFB6C9D8, 0xFF69849A)
        100 -> longArrayOf(0xFFFFFDF9, 0xFFD8D2C7, 0xFF69645D)
        101 -> longArrayOf(0xFFF0F7FE, 0xFFBBCFE5, 0xFF38628A)
        102 -> longArrayOf(0xFFFFF5E5, 0xFFF1A459, 0xFF90472B)
        103 -> longArrayOf(0xFFF2F7F0, 0xFFA8C7AF, 0xFF42634A)
        104 -> longArrayOf(0xFFFFFCF3, 0xFFD0BD9B, 0xFF645775)
        105 -> longArrayOf(0xFFF4FBFA, 0xFF9ACAC7, 0xFF3E6767)
        106 -> longArrayOf(0xFFF7F4FB, 0xFFC9BBD9, 0xFF685B81)
        107 -> longArrayOf(0xFFFAFAF8, 0xFFCBCBC6, 0xFF3B3C39)
        108 -> longArrayOf(0xFFFFF3F6, 0xFFE6BEC8, 0xFF854F65)
        else -> longArrayOf(0xFFFCF6E9, 0xFFD3C09A, 0xFF94805B)
    }
    return NotePaperTone(0, Color(colors[0]), Color(colors[1]), Color(colors[2]), Color(colors[0]))
}

/** Stable for a saved date, including after a restart; adjacent days have different details. */
internal fun journalDay(date: String): Int = runCatching { LocalDate.parse(date).dayOfYear }.getOrDefault(1)

