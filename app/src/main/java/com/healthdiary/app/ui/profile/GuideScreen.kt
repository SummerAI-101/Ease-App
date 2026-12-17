package com.healthdiary.app.ui.profile

import com.healthdiary.app.ui.navigation.openTool
import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import com.healthdiary.app.ui.components.CharacterFace
import com.healthdiary.app.ui.components.Expression
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.CardTone
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.theme.BuddyAccent
import com.healthdiary.app.ui.theme.MistPurple
import com.healthdiary.app.ui.theme.PeriodCoral
import com.healthdiary.app.ui.theme.StoolBrown

/**
 * 一条「怎么做」。
 *
 * [steps] 是**可照做的步骤**，不是功能描述——指南的价值全在这儿。
 * 每一步都写成「点哪里 / 然后发生什么」，不写「支持 xx 功能」这种说明书腔。
 */
private data class GuideItem(
    val icon: EaseGlyph,
    val accent: Color,
    val title: String,
    /** 什么时候会用到它，一句话 */
    val scene: String,
    val steps: List<String>,
    /** 跳到那个功能，看完能立刻照着做 */
    val route: String,
    val actionLabel: String
)

/**
 * 使用指南：**教怎么用**。
 *
 * 每条都是「什么场景 → 分几步怎么做 → 现在就去试」。
 * 默认折叠，点开才展开步骤——一屏能放下更多条，找的时候也快。
 *
 * ⚠️ 条目要跟着功能走：App 里有的模块都得在这儿能找到（2026-10 补齐了
 * 身体数据 / 喝水 / 睡眠 / 便便 / 食物本 / 开销 / 笔记 / 食谱 / 拼贴 /
 * 行程 / 徽章 / 周报 / 小易 / 周期 / 亲密 / 搭子 / 云同步）。
 * 新加功能时**顺手在这里补一条**，否则指南会慢慢变成「只有一半功能」的旧文档。
 */
@Composable
fun GuideScreen(container: AppContainer, navController: NavController) {
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    val colors = MaterialTheme.colorScheme
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = "使用指南",
        onBack = { navController.popBackStack() },
        listState = listState
    ) { topInset ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset + 4.dp, bottom = 24.dp + navBottom),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                val introShape = RoundedCornerShape(20.dp)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(introShape)
                        .background(colors.primaryContainer.copy(alpha = 0.48f))
                        .border(0.75.dp, colors.primary.copy(alpha = 0.16f), introShape)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "快速查找每项功能怎么用",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurface
                        )
                        Text(
                            "点开任意一条看具体步骤，末尾有按钮直接跳到那个功能。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    CharacterFace(Expression.Smile, Modifier.size(64.dp))
                }
            }

            // ⚠️ 解构出来的变量不能叫 items：那会和 LazyListScope 的 items() 撞名，
            // 结果就是下面调不动那个函数
            Guide.SECTIONS.forEach { (section, entries) ->
                item(key = "section_$section") {
                    Text(
                        section,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.primary,
                        modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 2.dp)
                    )
                }
                items(entries, key = { it.title }) { g ->
                    GuideCard(g) { navController.openTool(container, g.route) }
                }
            }
        }
    }
}

/** 一条指南：标题 + 场景常显，步骤和跳转按钮折叠在里面 */
@Composable
private fun GuideCard(item: GuideItem, onGo: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(20.dp)

    Column(
        Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), cardShape)
            .padding(16.dp)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { open = !open },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(item.accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(item.icon, null, tint = item.accent, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall)
                Text(
                    item.scene,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                if (open) EaseIcons.ExpandLess else EaseIcons.ExpandMore,
                contentDescription = if (open) "收起" else "展开",
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(visible = open) {
            Column {
                Spacer(Modifier.height(10.dp))
                item.steps.forEachIndexed { i, step ->
                    Row(Modifier.padding(bottom = 7.dp)) {
                        // 序号：让人一眼看出「一共几步、走到哪儿了」
                        Box(
                            Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "${i + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            step,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onGo) { Text(item.actionLabel) }
                }
            }
        }
    }
}

/** 指南内容：按「你现在想干什么」组织，不按功能归类 */
private object Guide {

    private val SETUP = "快速上手"
    private val DAY = "日常记录"
    private val MORE = "更多工具"
    private val REVIEW = "报表"
    private val AI = "小易"
    private val CARE = "备份与同步"

    val SECTIONS: List<Pair<String, List<GuideItem>>> = listOf(
        // ================================================================
        // 快速上手
        // ================================================================
        SETUP to listOf(
            GuideItem(EaseIcons.Person, Color(0xFF5679CF), "填写个人档案", "跟着角色一步一步完成",
                listOf("填写昵称 性别和年龄", "滑动刻度尺设置身高和体重", "设定活动水平和每日目标后保存"), Routes.PROFILE_EDIT, "开始填写"),
            GuideItem(
                EaseIcons.Flag, Color(0xFFF59E0B),
                "定一个减脂计划",
                "AI 帮你算缺口和周期 · 也可以自己填",
                listOf(
                    "「我的」页 → 专属减肥计划",
                    "点「AI 定目标」，它会按你的档案算出每日缺口和到达目标的周期（需要先配置 AI 服务）。",
                    "左边还有个「换一组」，那个才是重新摇今天的用餐与运动清单，别和上面那个搞混。",
                    "不想用 AI 就自己改目标体重和每日缺口，效果一样。",
                    "计划定好后，首页会出现进度卡，每天的饮食和运动都对着它走。"
                ),
                Routes.PLAN,
                "去定计划"
            )
        ),

        // ================================================================
        // 日常记录
        // ================================================================
        DAY to listOf(
            GuideItem(
                EaseIcons.Restaurant, Color(0xFF3B82F6),
                "记一顿饭",
                "吃完随手记 · 十秒的事",
                listOf(
                    "饮食页找到对应的那一餐（早餐 / 午餐 / 晚餐 / 加餐）。",
                    "点那一栏的「添加」",
                    "打字搜食物名 · 选中后填克数",
                    "不确定克数就按直觉填，记个大概也比不记强。"
                ),
                Routes.DIET,
                "去记一笔"
            ),
            GuideItem(
                EaseIcons.PhotoCamera, Color(0xFF14B8A6),
                "拍照识别食物",
                "外卖、下馆子这种说不清配料的场合",
                listOf(
                    "饮食页点「添加」后选「拍照识别」",
                    "对着食物拍一张 · 尽量拍全 · 别逆光",
                    "等它列出食物和克数 · 逐条核对",
                    "识别错的可以点进去改克数，或者删掉手动加。",
                    "确认后才会计入当天摄入——没确认之前不会写进记录。",
                    "注意：这一步会把「你所选的那张照片」发给 AI 服务商；在「设置 → AI 与识别」里可以整个关掉。"
                ),
                Routes.DIET_SCAN,
                "去试一试"
            ),
            GuideItem(
                EaseIcons.AddCircle, Color(0xFF4C6FE0),
                "右下角加号：随手记一笔",
                "看不清在哪？它在底部导航正中间那格",
                listOf(
                    "首页 / 我的：点它弹出「记一笔」面板——记饮食 / 记体重 / 喝水 +250ml / 添加运动。",
                    "饮食页：点它直接进添加食物流程（餐段会按当前时间猜一个，能改）。",
                    "运动页：点它直接进添加运动记录",
                    "记到哪一天跟着你「正在看的日期」走，翻到前几天再记也不会记到今天。",
                    "面板打开时加号会转成叉，再点一下或者点面板外就收起。"
                ),
                Routes.HOME,
                "回首页试试"
            ),
            GuideItem(
                EaseIcons.MonitorWeight, Color(0xFF3B82F6),
                "记体重和身体数据",
                "体重、腰围、胸围和体脂率一起记",
                listOf(
                    "首页或「我的」页 → 身体数据",
                    "点记录入口新增一条：体重必填，腰围、胸围和体脂率选填；围度单位是厘米。",
                    "日历上有记录的日子会标出来，点某一天可以补记。",
                    "首页体重趋势读的是这里；胸围也保留在记录详情、完整备份里。"
                ),
                Routes.BODY,
                "去记一条"
            ),
            GuideItem(
                EaseIcons.WaterDrop, Color(0xFF06B6D4),
                "饮水记录",
                "首页卡片上的「+ 250 ml」点一下就能记",
                listOf(
                    "首页「今日喝水」卡片右下角有个「+ 250 ml」，点它直接记一笔，不用跳页。",
                    "想看今天都喝了什么、或者想记别的量，点卡片本身进喝水页。",
                    "喝水页顶部有一排常用杯量的快捷槽位，点一下就记；长按可以改这个槽位。",
                    "记错了：喝水页每条记录右边有删除按钮",
                    "达标线在「设置 → 常用 → 每日喝水目标」里改。"
                ),
                Routes.WATER,
                "去喝水页"
            ),
            GuideItem(
                EaseIcons.Nightlight, Color(0xFF8B5CF6),
                "记睡眠",
                "睡前醒来各看一眼 · 时长质量自动算",
                listOf(
                    "「我的」页 → 睡眠记录",
                    "填入睡时间和起床时间 · 时长会自己算出来",
                    "再给一个 1~5 的睡眠质量打分"
                ),
                Routes.SLEEP,
                "去记睡眠"
            ),
            GuideItem(
                EaseIcons.HealthAndSafety, StoolBrown,
                "记便便与肠道测评",
                "日历上看形态 · 自动生成肠道健康分析",
                listOf(
                    "「我的」页 → 便便记录，主页面就是日历。",
                    "点日历某一天记一条 · 选颜色和布里斯托形态",
                    "顶部切到「方案」标签，即可查看根据你的排便记录自动生成的肠道健康测评。"
                ),
                Routes.STOOL,
                "去记录"
            ),
            GuideItem(
                EaseIcons.FitnessCenter, Color(0xFF4CAF7A),
                "记运动和健身房打卡",
                "运动页点右下角加号 · 选择运动记录",
                listOf(
                    "在运动页点底部正中的「+」，直接进添加运动记录。",
                    "选项目（或自己填名字）、填时长，消耗会自动算。",
                    "去健身房那天，在运动页的「健身房打卡」上点一下。",
                    "打过会显示成已打卡；要取消就点它旁边那条，不会误删。"
                ),
                Routes.EXERCISE,
                "去运动页"
            ),
            GuideItem(
                EaseIcons.Restaurant, Color(0xFFEF4444),
                "把常吃的存起来：常吃食物",
                "省得每次重新搜",
                listOf(
                    "「我的」页 → 常吃食物",
                    "把你常吃的东西存成一条（名字、单位热量、常用份量）。",
                    "之后在添加食物的页面搜不到时，可以从常吃食物一键加进今天。",
                    "从拍照识别存进来的条目会带贴纸图（手动收藏的没有）；图片包含在完整备份中。"
                ),
                Routes.FOODBOOK,
                "去常吃食物"
            )
        ),

        // ================================================================
        // 更多工具
        // ================================================================
        MORE to listOf(
            GuideItem(EaseIcons.Share, Color(0xFF8C7250), "饮食分享与自由创作", "分享一键排好，自由创作再精调",
                listOf("先在饮食页选日期，再打开饮食分享。", "底部切换撕纸手账、拍立得日记、手写菜单等模板，预览即时变化。", "在内容里勾选食物、调整顺序、分享菜名与备注；这些调整不会修改原饮食记录。", "排版提供错落、双列和主图预设，文字与食物自动摆放。分享页不需要逐个拖动。", "需要拖动、缩放、旋转、自由加文字时，进入右上角“自由创作”。", "最后保存到相册或系统分享；预览与导出使用同一画面。"), Routes.DIET, "去饮食页"),
            GuideItem(
                EaseIcons.Payments, Color(0xFF10B981),
                "记一笔开销",
                "饮食里填的价格和手动记账会合在一起看",
                listOf(
                    "「我的」页 → 每日开销",
                    "记饮食时填的价格会自动进这张账，不用重复记。",
                    "别的花销点「+」手动记：填金额、选分类（可以自己加分类）、写备注。",
                    "收入也记在同一页，用「收入」方向，最后会算出当天结余。",
                    "右上角的自动记账图标可以打开设置；开启自动记录付款并允许通知读取后，会先记下金额，再点提醒补充分类和备注。"
                ),
                Routes.EXPENSES,
                "去记账"
            ),
            GuideItem(
                EaseIcons.TipsAndUpdates, Color(0xFF6366F1),
                "写点减脂心得：笔记",
                "想到什么写什么 · 日后翻回来有用",
                listOf(
                    "「我的」页 → 笔记",
                    "点「+」写一条 · 可以带上日期",
                    "笔记保存在本机，可导出完整备份。"
                ),
                Routes.NOTES,
                "去写一条"
            ),
            GuideItem(
                EaseIcons.Today, Color(0xFF6E8FC9),
                "安排好一天：今日行程与提醒",
                "把要做的事排进今天 · 到点提醒你",
                listOf(
                    "首页那张「今日行程」卡片点进去，也可以从「我的」页进。",
                    "点「+」加一条：写事情、设时间、选分类",
                    "每一条可以单独设提醒，比如「提前 5 分钟」。",
                    "回到「设置 → 常用 → 今日行程提醒」，打开总开关，提醒才会真的响。",
                    "国产手机的省电策略会杀后台提醒——开关打开后如果有提示，按提示把 Ease 设成「无限制」。"
                ),
                Routes.AGENDA,
                "去排今天"
            ),
            GuideItem(
                EaseIcons.MenuBook, Color(0xFF84CC16),
                "不知道吃什么：食谱收藏",
                "把自己的菜谱存下来",
                listOf(
                    "「我的」页 → 食谱收藏",
                    "点「+」新建一份 · 写名字、配料、做法",
                    "配料可以直接从食物库选，热量会跟着算出来。",
                    "另外饮食页右上角还有「食谱推荐」——内置的、按减脂目标配好的一日三餐，不用自己配。"
                ),
                Routes.RECIPES,
                "去食谱"
            ),
            GuideItem(
                EaseIcons.GridView, Color(0xFF14B8A6),
                "把今天做成一张图：饮食分享",
                "底部三项工具实时编辑 · 一键保存或分享",
                listOf(
                    "从饮食页打开饮食分享，即可实时预览当天的长图海报。",
                    "用底部的「换模板」「换内容」「换排版」切换风格、编辑标题与食物顺序、调整菜名与装饰。",
                    "确认预览效果后，点击底部按钮即可保存到相册或系统分享。"
                ),
                Routes.dietPoster(com.healthdiary.app.util.DateUtils.today()),
                "去做一张"
            ),
            GuideItem(
                EaseIcons.FavoriteBorder, MistPurple,
                "性生活",
                "支持双人同房与单人自慰 · 不参与 AI 分析",
                listOf(
                    "入口在「设置 → 私密记录 → 性生活」，默认不常驻首页与工具区。",
                    "主页是月历，支持记录双人同房（含保护措施）与单人自慰，点击记录可编辑或左滑删除。",
                    "顶栏「统计」可按近 30 天 / 近 90 天查看频率与方式分布。",
                    "本模块内容不参与任何 AI 分析；完整备份会包含文字记录。"
                ),
                Routes.INTIMACY,
                "去记录"
            )
        ),

        // ================================================================
        // 报表
        // ================================================================
        REVIEW to listOf(
            GuideItem(
                EaseIcons.Insights, Color(0xFF0EA5E9),
                "健康报告与数据报表",
                "日 / 周 / 月 / 自定义区间 · 跨维度洞察 · AI 复盘 · 海报",
                listOf(
                    "从「我的」页进「健康报告」或首页回看入口，全部统一到同一套报告页。",
                    "支持日 / 周 / 月与自定义区间，完整呈现体重、热量、运动、饮水睡眠与人格标签。",
                    "新增跨维度发现与高清长图海报分享；亲密记录不参与 AI 人格分析。"
                ),
                Routes.REPORTS,
                "去看健康报告"
            ),
            GuideItem(
                EaseIcons.TipsAndUpdates, Color(0xFF33691E),
                "首页顶部的广播是怎么来的",
                "它读你当天的真实数据 · 不是随机鸡汤",
                listOf(
                    "它在首页问候横幅的底部，一行字，每 15 秒换一句。",
                    "广播会自动跟着你的摄入量、有没有运动、连续打卡天数变。",
                    "不满意就点首页上那张卡片的文字区域重新生成。"
                ),
                Routes.HOME,
                "回首页看看"
            ),
            GuideItem(
                EaseIcons.EmojiEvents, Color(0xFFF59E0B),
                "我的徽章",
                "记录攒到一定程度会解锁",
                listOf(
                    "「我的」页顶部连续打卡那张卡，点它就进「我的徽章」。",
                    "徽章分主题和等级 · 达成后会自动弹出来",
                    "可以把最喜欢的那枚佩戴起来，显示在「我的」页昵称右边（三个位置可以同时戴）。",
                    "徽章和佩戴偏好保存在本机，包含在完整备份中。"
                ),
                Routes.BADGES,
                "去看徽章"
            ),
            GuideItem(
                EaseIcons.WaterDrop, PeriodCoral,
                "生理期与预测",
                "标记经期 · 日历上会自动预测下一次",
                listOf(
                    "入口在「我的」页靠后的位置，或「设置 → 私密记录 → 生理期」。",
                    "第一次进入会让你填周期天数和经期天数，可以跳过、之后再设。",
                    "点日历某一天就是标记 / 取消经期日；长按可以补记经量、痛经、症状、心情。",
                    "日历上虚线是预测的经期、紫色是易孕期、压深的紫是排卵日，页面上有图例。",
                    "想让每次进入都先验证身份，点顶栏右上角的齿轮打开「进入需要验证」。"
                ),
                Routes.PERIOD,
                "去记录"
            ),
        ),

        // ================================================================
        // 小易
        // ================================================================
        AI to listOf(
            GuideItem(
                EaseIcons.TipsAndUpdates, Color(0xFF6366F1),
                "配置 AI 服务（广播、分析、拍照识别都靠它）",
                "不填的话这些功能都用不了",
                listOf(
                    "「设置 → AI 与识别 → AI 设置」→「服务商 · API Key · 模型」。",
                    "先在「服务商」那一排预设里挑一个（智谱 / 硅基流动 / DeepSeek 等），点一下会自动填好 Base URL。",
                    "去那个服务商官网注册账号，在控制台里新建一个 API Key，复制过来。",
                    "粘到「API Key」后选择模型，点击底部“保存设置”；再用“测试文字与图片”检查连接。",
                    "打开“AI怎么选更省钱”查看官方资料和配置步骤。免费入门可选GLM-4.6V-Flash，付费省钱可先试Qwen3.7-Flash。",
                    "拍照识别还需要一个视觉模型：回到这一页把「模型名」换成带视觉能力的（字段说明里会写）。",
                    "换手机或者重装 App 后要重新填一次，Key 不会跟着备份走、也不会上云。"
                ),
                Routes.AI_SETTINGS,
                "去配置"
            ),
            GuideItem(
                EaseIcons.Forum, Color(0xFF3B82F6),
                "小易：说一句话就能记",
                "也能直接问「我这周吃了多少」",
                listOf(
                    "「我的」页 → 小易",
                    "直接打字，比如「刚吃了两个鸡蛋一杯牛奶」，它会解析成一条待确认的记录。",
                    "必须你点确认才会写进记录，解析错了直接丢掉就行。",
                    "也可以问问题，比如「我这周的热量缺口是多少」——它读的是你的本地数据摘要。",
                    "注意：这一项会把体重、今天吃过的食物、开销等一份摘要发给 AI 服务商，比其它功能发得多，详见隐私政策。"
                ),
                Routes.CHAT,
                "去试试"
            ),
            GuideItem(
                EaseIcons.TipsAndUpdates, Color(0xFFEF4444),
                "AI 没反应 / 一直转圈怎么办",
                "最常见的是免费模型排队 · 不是你配错了",
                listOf(
                    "先看提示文字：写着「请求太频繁 / 额度用尽」就是服务商在限流，等一两分钟再来。",
                    "免费模型高峰期经常这样，换成付费的或换个服务商就顺了。",
                    "写着「格式异常」多半是模型不支持图片——拍照识别必须用视觉模型。",
                    "广播不出来就先去这一页看看 Key 还在不在（重装后会清空）。",
                    "都不对的话，把模型换成别的再试一次，这是最快的排查方法。"
                ),
                Routes.AI_SETTINGS,
                "去看设置"
            )
        ),

        // ================================================================
        // 备份与同步
        // ================================================================
        CARE to listOf(
            GuideItem(
                EaseIcons.TipsAndUpdates, Color(0xFF10B981),
                "备份 · 换手机时用",
                "导出的是一个本地文件 · 不上传到任何服务器",
                listOf(
                    "「设置 → 本地数据 → 备份与恢复」",
                    "点「导出备份」，存成文件（可以发到微信 / 网盘）——文件里含图片，但不含任何密钥。",
                    "换手机后在新机上用「导入恢复」选这个文件。",
                    "导入前想清楚：它会覆盖新机上的现有数据",
                    "备份文件请妥善保管"
                ),
                Routes.SETTINGS_DATA,
                "去备份"
            ),
        )
    )
}
