package com.healthdiary.app.data.ai

/** Personal settings carried by an ordinary chat turn, including values from the old settings sheet. */
internal data class ChatPreferences(
    val name: String = "",
    val tone: String = "warm",
    val voice: String = "",
    val memories: List<String> = emptyList()
) {
    fun apply(change: PreferenceChange, nickname: String): Pair<ChatPreferences, String> = when (change) {
        is PreferenceChange.Name -> copy(name = change.value) to
            if (change.value.isEmpty()) "好，恢复默认称呼了。" else "好，以后就叫你${change.value}。"
        is PreferenceChange.Voice -> {
            val preset = tones.entries.firstOrNull { it.value.second.matches(change.value) }
            val next = copy(tone = preset?.key ?: "warm", voice = if (preset == null) change.value else "")
            next to if (preset == null) "好，以后聊天就按「${change.value}」来。" else "好，以后我会${preset.value.first}。"
        }
        PreferenceChange.ResetVoice -> copy(tone = "warm", voice = "") to "好，之后用默认的温柔语气。"
        is PreferenceChange.Remember -> copy(memories = (memories + change.value).distinctBy { it.removePrefix("我") }.takeLast(20)) to
            "记住了，你说的是「${change.value}」。"
        is PreferenceChange.Forget -> {
            val exact = memories.firstOrNull { it.removePrefix("我") == change.value.removePrefix("我") }
            val matches = exact?.let(::listOf) ?: memories.filter { change.value in it }
            when (matches.size) {
                0 -> this to "长期偏好里没有找到「${change.value}」。"
                1 -> copy(memories = memories - matches.single()) to "好，已从长期偏好里移除「${matches.single()}」。"
                else -> this to "有几条都提到了「${change.value}」。想忘掉哪条？可以说「忘掉」加上完整的那一句。\n" +
                    matches.joinToString("\n") { "· $it" }
            }
        }
        PreferenceChange.ClearMemories -> copy(memories = emptyList()) to "好，长期偏好已经清空了。"
        PreferenceChange.Recall -> this to buildString {
            val address = name.ifBlank { nickname }
            append(if (address.isBlank()) "你还没告诉我想怎么称呼你。" else "我会叫你$address。")
            append(if (voice.isNotBlank()) "你希望我「$voice」。" else "聊天时我会${tones[tone]?.first ?: tones.getValue("warm").first}。")
            if (memories.isEmpty()) append("目前还没有记下长期偏好。")
            else append(memories.joinToString("\n", prefix = "\n我还记得这些偏好。\n") { "· $it" })
        }
    }
}

private val tones = mapOf(
    "warm" to ("温柔一点" to Regex("(?:温柔陪伴|温柔|温和|暖心)(?:一?[点些])?")),
    "energetic" to ("多给你打气" to Regex("(?:元气打气|元气|活泼|多鼓励我|多给我打气)(?:一?[点些])?")),
    "playful" to ("俏皮一点" to Regex("(?:俏皮黏人|俏皮|调皮|幽默|有趣)(?:一?[点些])?")),
    "concise" to ("简短一点" to Regex("(?:清爽少话|简短|简洁|简练|直接|精简|简明|短)(?:一?[点些])?|少说(?:一?点)?|只说重点"))
)

internal sealed interface PreferenceChange {
    data class Name(val value: String) : PreferenceChange
    data class Voice(val value: String) : PreferenceChange
    data class Remember(val value: String) : PreferenceChange
    data class Forget(val value: String) : PreferenceChange
    data object ClearMemories : PreferenceChange
    data object ResetVoice : PreferenceChange
    data object Recall : PreferenceChange
}

internal object ChatPreferenceRequests {
    data class Parsed(val changes: List<PreferenceChange>, val standalone: Boolean)

    private val recall = Regex("(?:你(?:现在|还)?(?:都)?记(?:得|住|着)(?:了)?(?:关于我|我)?(?:的)?(?:哪些|什么|多少)?(?:偏好|事|习惯|忌口|称呼)?(?:吗)?|(?:你|我)(?:现在)?的(?:聊天)?设定(?:是什么|有哪些)|我(?:有)?哪些偏好|你(?:现在)?怎么称呼我|你(?:现在)?用什么语气(?:跟我聊天)?)")
    private val voice = Regex("(?:以后|今后|平时)?(?:请|希望|我希望|我想让)?(?:你)?(?:以后|平时)?(?:跟我|和我)?(?:聊天时?|回答(?:我|时)?|回复(?:我|时)?|说话|讲话|说得|语气)(?:可以|请|用|要|改成|换成)?(.{1,60}?)(?:吧|就好|就行)?")
    private val persona = Regex("(?:以后|今后)?(?:我希望|希望|请)?(?:你(?:以后)?(?:的(?:聊天)?设定是|当我的|做我的|是(?:我的|一个|一位)|作为我的)|把你的(?:聊天)?设定改成)(.{1,60})")
    private val like = Regex("(?:以后|今后|请|我希望)?(?:你)?(?:以后)?(像.{1,32}一样)(?:跟我|和我)?(?:说话|聊天|交流)")
    private val durable = Regex("我(?:一直|平时|通常|从来)?(?:不吃|不喝|爱吃|喜欢吃|喜欢喝|不喜欢吃|不爱吃|忌口|习惯|偏爱|喜欢在)[\\p{L}·]{1,25}")
    private val remember = Regex("(?:请|帮我)?记住[：: ]*(.{1,40})")
    private val forget = Regex("(?:请|帮我)?(?:忘掉|忘记|删除偏好)[：: ]*(.{1,40}?)(?:这(?:一)?条(?:偏好|记忆)?|这个偏好|这件事)?")
    private val contextual = Regex("如果|假如|假设|比如|例如|举例|假装|台词|这一次|仅这次|这次|本次|这句话|翻译|怎么说|「|」|“|”|\"")
    private val question = Regex("什么|怎么|哪些|为什么|是不是|会不会|好不好|[吗呢？?]")
    private val transient = Regex("今天|昨天|明天|今晚|刚才|这顿|这餐|这次|提醒|体重|血压|血糖|千卡|公斤|分钟|[0-9]")
    private val explicitStyle = Regex("(?:以后|今后|平时)?(?:你)?(?:的)?(?:聊天风格|语气|说话风格)(?:是|用|改成|换成)(.{1,60})")

    fun fromReply(text: String, turn: ChatTurn): List<PreferenceChange> {
        if (contextual.containsMatchIn(text)) return emptyList()
        return buildList {
            val nameRequest = Regex("叫我|称呼我|我叫|我(?:的)?(?:昵称|名字|称呼)|叫做|叫作|喊我|被叫")
            val voiceRequest = Regex("以后|今后|每次|语气|口吻|你的设定|你.{0,6}(?:说话|聊天|回复|回答)|跟我聊|和我聊")
            if (turn.callMe.length in 1..20 && turn.callMe in text && nameRequest.containsMatchIn(text))
                add(PreferenceChange.Name(turn.callMe))
            if (turn.chatVoice.length in 1..60 && turn.chatVoice in text && voiceRequest.containsMatchIn(text))
                add(PreferenceChange.Voice(turn.chatVoice))
        }
    }

    fun parse(text: String): Parsed? {
        val message = text.trim().removePrefix("小易，").removePrefix("小艺，")
        val quotedTarget = Regex("""(忘掉|忘记|删除偏好|以后叫我|叫我)[「“"]([^」”"\n]{1,40})[」”"][。！!]?""")
        quotedTarget.matchEntire(message)?.let {
            val action = clause(it.groupValues[1] + it.groupValues[2]) ?: return null
            return Parsed(listOf(action), true)
        }
        // Keep quoted, hypothetical and one-off instructions in the conversation itself.
        if (contextual.containsMatchIn(message)) return null
        val clauses = message.replace(Regex("记住[，,：:]\\s*"), "记住")
            .split(Regex("[，,。！!；;\n]+")).map { it.trim() }.filter { it.isNotEmpty() }
        val changes = clauses.mapNotNull(::clause)
        return if (changes.isEmpty()) null else Parsed(changes, changes.size == clauses.size)
    }

    private fun clause(raw: String): PreferenceChange? {
        val text = raw.trimEnd('？', '?', '～', '~')
        if (recall.matches(text)) return PreferenceChange.Recall
        if (raw.endsWith('?') || raw.endsWith('？') || question.containsMatchIn(text)) return null
        when (text) {
            "恢复默认称呼", "忘掉我的称呼", "忘记我的称呼" -> return PreferenceChange.Name("")
            "恢复默认语气", "恢复默认设定", "忘掉我的语气设定" -> return PreferenceChange.ResetVoice
            "清空所有偏好", "清空长期偏好", "忘掉所有偏好", "忘记所有偏好" -> return PreferenceChange.ClearMemories
        }
        forget.matchEntire(text)?.let { return PreferenceChange.Forget(it.groupValues[1].trim()) }
        val content = remember.matchEntire(text)?.groupValues?.get(1)?.trim() ?: text
        CompanionMessages.nameCommand(content)?.let { return PreferenceChange.Name(it) }
        persona.matchEntire(content)?.let { return PreferenceChange.Voice("作为" + it.groupValues[1]) }
        like.matchEntire(content)?.let { return PreferenceChange.Voice(it.groupValues[1] + "聊天") }
        explicitStyle.matchEntire(content)?.let { return PreferenceChange.Voice(it.groupValues[1]) }
        voice.matchEntire(content)?.let {
            val value = it.groupValues[1].trim()
            if (tones.values.any { tone -> tone.second.matches(value) }) return PreferenceChange.Voice(value)
        }
        if (transient.containsMatchIn(content)) return null
        if (durable.matches(content) || (content != text && content.startsWith("我") &&
                Regex("^我(?:不爱|爱|喜欢|不喜欢|习惯|偏好|偏爱|对.{1,10}过敏|乳糖不耐受)").containsMatchIn(content)))
            return PreferenceChange.Remember(content)
        return null
    }
}
