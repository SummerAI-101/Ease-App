package com.healthdiary.app.ui.fonts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.healthdiary.app.data.fonts.BundledFonts
import com.healthdiary.app.data.fonts.FontRepository
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.DesignRow
import com.healthdiary.app.ui.components.DesignSection
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.icons.EaseIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareFontSettings() {
    val context = LocalContext.current
    val repository = FontRepository.get(context)
    val version by repository.changes.collectAsState()
    val localFonts = remember(version) { repository.localIds() }
    LaunchedEffect(repository, localFonts) {
        localFonts.forEach { repository.refresh(it) }
    }
    var choosingTitle by remember { mutableStateOf<Boolean?>(null) }
    val colors = MaterialTheme.colorScheme

    fun displayName(id: String): String = when {
        id == "system" -> "系统字体"
        id.startsWith("local_") -> repository.displayName(id)
        else -> BundledFonts.choices.firstOrNull { it.id == id }?.label.orEmpty().ifBlank { "系统字体" }
    }

    Column(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().background(colors.primaryContainer.copy(alpha = .45f), RoundedCornerShape(16.dp))
            .padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("把日子装进餐盘", style = MaterialTheme.typography.titleLarge, fontFamily = BundledFonts.shareFamily(true))
            Text("午餐 · 鸡肉饭和青菜", style = MaterialTheme.typography.bodyMedium,
                fontFamily = BundledFonts.shareFamily(false), color = colors.onSurfaceVariant)
            Text("486 kcal", style = MaterialTheme.typography.titleMedium,
                fontFamily = BundledFonts.shareFamily(false), color = colors.primary)
        }
        DesignSection("分享图排版")
        DesignRow(EaseIcons.TextFields, "标题字体", displayName(BundledFonts.shareTitleId)) { choosingTitle = true }
        DesignRow(EaseIcons.MenuBook, "正文字体", displayName(BundledFonts.shareBodyId)) { choosingTitle = false }
    }
    choosingTitle?.let { titleRole ->
        val selected = if (titleRole) BundledFonts.shareTitleId else BundledFonts.shareBodyId
        AppBottomSheet(onDismiss = { choosingTitle = null }, scrollable = true) {
            SheetHeader(if (titleRole) "标题字体" else "正文字体", { choosingTitle = null })
            Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 20.dp).selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FontSampleRow("系统字体", selected == "system", FontFamily.Default, subtitle = "简洁无衬线系统默认") {
                    BundledFonts.saveShareFont(context, titleRole, "system")
                    choosingTitle = null
                }
                BundledFonts.choices.filter { titleRole || it.reading }.forEach { choice ->
                    FontSampleRow(choice.label, choice.id == selected, BundledFonts.family(choice.id), subtitle = choice.subtitle) {
                        BundledFonts.saveShareFont(context, titleRole, choice.id)
                        choosingTitle = null
                    }
                }
                if (localFonts.isNotEmpty()) {
                    DesignSection("我的导入字体")
                    localFonts.forEach { localId ->
                        FontSampleRow(repository.displayName(localId), localId == selected, repository.family(localId)) {
                            repository.loadCached(localId)
                            BundledFonts.saveShareFont(context, titleRole, localId)
                            choosingTitle = null
                        }
                    }
                }
            }
        }
    }
}

