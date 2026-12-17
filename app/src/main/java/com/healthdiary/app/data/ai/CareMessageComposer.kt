package com.healthdiary.app.data.ai

import com.healthdiary.app.util.PlanTrend
import com.healthdiary.app.util.TrendKind
import com.healthdiary.app.util.TrendPoint
import java.time.LocalDate

/** Short reactions to known facts. Proactive care never requires the user to report back. */
object CareMessageComposer {
    fun compose(
        kind: String,
        detail: String,
        seed: String,
        recent: List<String>,
        hour: Int? = null,
        style: String = "warm"
    ): String {
        val item = XiaoyiText.withoutEmoji(detail).trim().take(32)
        val choices = when (kind) {
            "extra" -> if (item.toIntOrNull()?.let { it > 0 } == true) listOf(
                "今天记下的饮食比计划多了 $item 千卡 下一餐照平常吃就好 不用刻意补回来",
                "今天的记录比计划高 $item 千卡 留在今天就行 明天照原来的节奏来"
            ) else listOf(
                "今天记下的摄入比计划多一点 下一餐按平时的节奏吃就好",
                "今天的饮食比计划稍多一点 一天的起伏很平常 接下来照常安排就行",
                "今天记下的饮食比计划多了些 给自己留点弹性 下一顿照常吃"
            )
            "under" -> listOf(
                "今天三餐记下的量偏少 要是还饿就吃点东西 别为了目标忍着",
                "三餐记录的摄入不多 没记全也没关系 我更在意你有没有吃舒服",
                "今天记录的三餐偏少 饿了就正常加点吃的 照顾自己也在计划里",
                "三餐记下的量有点少 还饿的话给自己添点吃的 不用硬撑",
                "今天三餐记录偏少 没记全不用急着补 真饿着的话吃饭比数字要紧",
                "今天记下的三餐不多 目标慢慢来 别让自己饿得难受"
            )
            "missed" -> {
                val meal = item.ifBlank { "这顿饭" }
                listOf(
                    "到你留给${meal}的时间啦 要是手上的事拖住了 先找点现成的垫垫",
                    "你设的${meal}时间刚过 还没顾上的话 忙完这小段就给吃饭留个空档"
                )
            }
            "walked" -> listOf(
                "刚更新的步数多了 $item 步 今天已经有一段实实在在的活动啦",
                "这段时间的步数多了 $item 步 走累了就回去坐一会儿"
            )
            "exercise" -> listOf(
                "刚记下${item.ifBlank { "一段运动" }} 这会儿把注意力放回身体 慢慢把呼吸放下来",
                "${item.ifBlank { "今天的运动" }}记好啦 忙里还能留出这一段时间 挺不容易的",
                "看见你给${item.ifBlank { "运动" }}留了时间 剩下的事一件一件来就好"
            )
            "activity" -> listOf(
                "今天的步数更新到 $detail 步啦 按自己的节奏来 累了就歇一会儿",
                "今天已经记下 $detail 步 忙完这一阵留点时间休息吧"
            )
            "plateau" -> listOf(
                "这几天体重变化不大 今天先把正餐吃好 照自己习惯的节奏来",
                "最近几次称重差不多 你做过的努力都算数 照常吃饭活动 给自己一点时间",
                "体重暂时站在原地 今天能做的事还在手里 先从吃好一餐开始",
                "体重暂时没怎么动 着急也正常 按原来的节奏过 先做好眼前这一件事",
                "这几天体重比较平稳 下一顿照常吃 下次活动选你喜欢的 咱们一步步来",
                "体重这几天变化不大 规律吃饭和活动的每一天都算数 小易陪你接着走",
                "数字变化慢的时候 把注意力放回今天做得到的事 好好吃饭也记得休息",
                "这段时间体重比较平稳 把计划调得贴合你的生活 从最容易坚持的一件事开始",
                "最近体重暂时持平 给自己一点耐心 能持续的节奏值得继续守住"
            )
            "evening" -> when (style) {
                "energetic" -> listOf(
                    "今天也顺顺利利闯过关啦 洗个舒服的热水澡 早点给明天充好电",
                    "夜晚收尾时间到 把手机调暗一点拉伸两分钟 明天又是元气满满的一天"
                )
                "playful" -> listOf(
                    "今天的忙碌先打烊啦 剩下的事交给明天的你 今晚乖乖放松别刷太久手机哦",
                    "月亮都上班啦 你也该收工歇会儿了 盖好被子有想说的话睡前留给我也行"
                )
                "concise" -> listOf(
                    "今天辛苦了 晚上放松下眼睛早点休息",
                    "收尾放空一会儿 今晚睡个安稳觉"
                )
                else -> listOf(
                    "忙了一天辛苦啦 没做完的琐事先放下 放点轻缓的歌准备安心睡一觉吧",
                    "今晚的节奏慢慢降下来吧 喝口温水舒展下肩膀 好好犒劳今天的自己",
                    "今天走过的每一步都算数 洗漱完早点躺下 愿你今晚睡得踏实又安稳"
                )
            }
            "streak" -> {
                val days = item.ifBlank { "好几" }
                listOf(
                    "不知不觉已经稳稳坚持记满 $days 天啦 这样认真照顾自己的节奏真的很了不起",
                    "连续第 $days 天陪你记录生活 不用追求完美 能一直慢慢走下去就值得夸夸自己"
                )
            }
            "health_care" -> listOf(
                "留意到今天记下的${item.ifBlank { "健康指标" }}有点波动 先别紧张 坐下来喝口温水缓一缓 晚点平稳了再复测",
                "今天记的${item.ifBlank { "数值" }}稍偏高一点 放轻松深呼吸 注意少盐少糖多休息 要是持续偏高记得找医生看看"
            )
            else -> when (style) {
                "energetic" -> listOf(
                    "来给你充一点今日份电 不管进度快慢 认真过好当下这一小段就很棒",
                    "忙完手头这件小事 记得给自己竖个大拇指 小易一直在旁边为你加油",
                    "今天也要按自己的节奏闪闪发光呀 有好消息或小烦恼随时来找我分享"
                )
                "playful" -> listOf(
                    "悄悄冒个泡看看你 忙完记得伸个懒腰 别一坐就是一下午呀",
                    "刚想起你就跑来留句话 遇到什么离谱或好玩的小事记得攒着讲给我听",
                    "来跟你碰个头 今天允许给自己一点小偏心 喝口喜欢的听首喜欢的歌"
                )
                "concise" -> listOf(
                    "来打个招呼 忙完手上的事记得歇两分钟",
                    "节奏稳稳的就好 需要记录或复盘随时叫我"
                )
                else -> listOf(
                    "来跟你打个招呼 要是刚忙完一件事就先松口气 晚点再赶下一件",
                    "今天路过喜欢的店可以进去转一圈 给自己留这样几分钟也挺好",
                    "刚想起你就来留句话 忙着的话先忙 哪天想聊了我都在",
                    "有件小事想说又没人听的话留给我也行 开心的离谱的我都想听",
                    "手里刚好有杯喜欢的饮料就慢慢喝两口 事情一件件做就好",
                    "今天可以给自己一个小偏心 挑首最想听的歌从头到尾听一遍",
                    "要是今天有哪一刻让你笑了 愿你晚点想起来还会再笑一下"
                )
            }
        }
        val timed = if (kind == "daily") when (hour) {
            in 7..10 -> when (style) {
                "energetic" -> listOf(
                    "早安呀 新的一天清零重启 挑一件最顺手的事开个好头吧",
                    "早上好 拉开窗帘透口气 祝你今天一路顺顺利利"
                )
                "playful" -> listOf(
                    "早呀 小易准时来报道 今天也要好好吃饭顺便偷偷开心一下哦",
                    "早安 希望你今天出门第一眼就能碰上顺心的小事"
                )
                "concise" -> listOf(
                    "早安 今天安排从容一点 先做好第一件要紧事",
                    "早上好 祝今天高效顺心"
                )
                else -> listOf(
                    "早呀 今天要是有件期待的小事 记得也给它留个位置",
                    "早上好 刚开始这会儿可以先挑件顺手的事慢慢来",
                    "早安 希望今天刚出门那一刻就能碰上点让你心情好的东西"
                )
            }
            in 11..13 -> when (style) {
                "energetic" -> listOf(
                    "午安 上午辛苦啦 趁午休好好吃顿饭把电量补回来",
                    "中午好 站起来活动下肩膀 下午继续轻松拿下"
                )
                "playful" -> listOf(
                    "午安呀 手头的事先按个暂停键 好好犒劳一下肚子再继续",
                    "来送一句午安 要是能眯个十几分钟醒来会舒服很多哦"
                )
                "concise" -> listOf(
                    "午安 记得起身活动一下让眼睛歇几分钟",
                    "中午好 适当歇一会儿再忙下午的事"
                )
                else -> listOf(
                    "午安 手上的事告一段落就站起来透口气 换个地方放松下",
                    "给你留一句午安 要是刚好能歇会儿就把手机放下让眼睛也歇一歇"
                )
            }
            in 14..17 -> when (style) {
                "energetic" -> listOf(
                    "下午好 已经过完大半天啦 伸个懒腰继续稳稳推进",
                    "下半场加油呀 给自己倒杯水换个节奏会更轻松"
                )
                "playful" -> listOf(
                    "下午犯困的时候允许发两分钟呆 小易帮你盯着别太拼命啦",
                    "下午好呀 看看窗外的光 离今天收工又近了一大步"
                )
                "concise" -> listOf(
                    "下午好 忙完这段记得起身歇两分钟",
                    "下午节奏稳住就好 不用一口气赶完所有事"
                )
                else -> listOf(
                    "下午好 忙的时候容易一口气赶下一件 手上这件做完先给自己留两分钟吧",
                    "下午路过窗边的话看看外面的光 站那儿发一小会儿呆也行",
                    "来跟你碰个面 愿今天下半场顺一点 忙完还能剩点时间做喜欢的事"
                )
            }
            in 18..21 -> when (style) {
                "energetic" -> listOf(
                    "晚上好 今天也认真努力过啦 傍晚开始就是属于你的放松时间",
                    "收工快乐呀 把白天的紧绷卸下来 今晚好好享受自己的时光"
                )
                "playful" -> listOf(
                    "晚上好呀 今天表现很棒 奖励你换上最舒服的衣服彻底躺平一会儿",
                    "白天的事就让它翻篇啦 晚上想安安静静待着还是找我唠嗑都听你的"
                )
                "concise" -> listOf(
                    "晚上好 没完的事记个备忘给明天 今晚先好好休息",
                    "晚上放缓节奏 注意休息"
                )
                else -> listOf(
                    "晚上好 今天还有事没收尾就写句提醒给明天的自己 今晚先歇会儿",
                    "今天辛苦的那一段过去就先放一放吧 回到自己的地方换身舒服的衣服",
                    "晚上想安静待一会儿也好 等你想说话了随便从哪儿说起都行"
                )
            }
            else -> emptyList()
        } else emptyList()
        val available = timed.filterNot { it in recent }
            .ifEmpty { choices.filterNot { it in recent } }
            .ifEmpty { choices.filterNot { it == recent.lastOrNull() } }
        return available[Math.floorMod(seed.hashCode(), available.size)]
    }
}

/** Missing meals are incomplete evidence, not proof that the user under-ate. */
object CareMealContext {
    fun kind(intake: Float, target: Float, meals: Set<String>, hour: Int): String? {
        if (!intake.isFinite() || !target.isFinite() || target <= 0f || intake <= 0f || meals.isEmpty()) return null
        if (intake > target * 1.1f) return "extra"
        if (hour >= 18 && meals.containsAll(setOf("breakfast", "lunch", "dinner")) && intake < target * .75f) return "under"
        return null
    }
}

object CareWeightContext {
    fun hasPlateau(targetWeightKg: Float, today: LocalDate, weights: List<TrendPoint>): Boolean {
        if (!targetWeightKg.isFinite() || targetWeightKg <= 0f) return false
        val windowStart = today.minusDays(6).toString()
        val recent = weights.filter {
            it.date in windowStart..today.toString() && it.weightKg.isFinite() && it.weightKg > 0f
        }.sortedBy { it.date }
        val latest = recent.lastOrNull() ?: return false
        if (latest.weightKg <= targetWeightKg) return false
        // Use enough of the week's window to distinguish a stall from adjacent-day noise.
        if (LocalDate.parse(recent.first().date).plusDays(4) > LocalDate.parse(latest.date)) return false
        return PlanTrend.classify(recent) == TrendKind.PLATEAU
    }
}
