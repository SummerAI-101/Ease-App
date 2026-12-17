@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.profile

import com.healthdiary.app.ui.icons.EaseIcons
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.healthdiary.app.data.ai.AiProviders
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.components.EaseText as Text

@Composable
internal fun AiValueGuide(onDismiss: () -> Unit) {
    AppBottomSheet(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth().heightIn(max = 600.dp).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetHeader("模型选择指南", onDismiss)
            Text("请使用服务商签发的 API Key 第三方 AI 用量由服务商计费 自在模式填写后即可直接使用", style = MaterialTheme.typography.bodySmall)
            DesignNotice("日常拍照", "免费入门可选智谱 GLM-4.6V-Flash；低价稳定可选百炼 Qwen3.7-Flash、Gemini 3.5 Flash-Lite 或 OpenAI GPT-6 Luna。")
            DesignNotice("复杂图片与旗舰", "多菜餐盘、菜单和营养标签推荐 Qwen4 Max、GLM-5.4、GPT-6.1 Terra、Gemini 4 Hydrogen 或 Kimi K3.1 Pro；拍成分表也可专选 Qwen3.5-OCR。")
            DesignNotice("小易聊天与文字记录", "可以选择纯文本模型。若还要用拍照识别，在拍照页另外选择支持图片的模型。")
            DesignSection("申请 API Key")
            Text("点选服务商 直接打开官方密钥管理页；登录后创建并复制 Key", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            GuideLinks(listOf(
                Triple("智谱 GLM", "创建 API Key", "https://bigmodel.cn/usercenter/proj-mgmt/apikeys"),
                Triple("阿里云百炼 · 千问", "北京地域 · 与内置预设对应", "https://bailian.console.aliyun.com/cn-beijing/model/settings/api-key"),
                Triple("DeepSeek", "创建 API Key", "https://platform.deepseek.com/api_keys"),
                Triple("硅基流动", "创建 API Key", "https://cloud.siliconflow.cn/account/ak")
            ))
            DesignSection("第一次配置")
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .4f), RoundedCornerShape(16.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                listOf("申请密钥" to "从上方官方入口注册、创建并复制 API Key。",
                    "粘贴 Key" to "返回 AI 服务，选同一家服务商并粘贴，预设会填好兼容地址。",
                    "选择模型并保存" to "拍照要选支持图片的模型，再点底部“保存设置”。",
                    "测试模型" to "选择「测试文字」或「测试文字与图片」，检查账号和当前模型能否正常调用。"
                ).forEachIndexed { index, (title, detail) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                        Box(Modifier.size(24.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = .12f), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                            Text("${index + 1}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            DesignSection("官方模型目录")
            GuideLinks(AiProviders.list.filter { it.docsUrl.isNotEmpty() }.map {
                Triple(it.label, "查看可用模型和费用", it.docsUrl)
            })
            Text("资料核对于 2026-12-13 · 已清理下线与停新旧型号，实际费用与额度以服务商控制台为准", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, bottom = 20.dp))
        }
    }
}

@Composable
private fun GuideLinks(links: List<Triple<String, String, String>>) {
    val uri = LocalUriHandler.current
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surfaceVariant.copy(alpha = .4f))) {
        links.forEachIndexed { index, (title, subtitle, url) ->
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = colors.outlineVariant.copy(alpha = .4f))
            Row(Modifier.fillMaxWidth().clickable(role = androidx.compose.ui.semantics.Role.Button) {
                runCatching { uri.openUri(url) }.onFailure { EaseToast.showError("无法打开链接 请检查浏览器设置") }
            }.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(title, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
                Icon(EaseIcons.OpenInNew, null, Modifier.size(18.dp), tint = colors.primary)
            }
        }
    }
}
