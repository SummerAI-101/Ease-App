package com.healthdiary.app.data.sync

import java.util.UUID

/**
 * 参与同步的模块。
 *
 * [wire] 是**线上协议里的名字**，必须和 `EaseBackend/app.py` 的 `MODULES` 完全一致，
 * 改一边就得改另一边（服务端对未知模块名是直接 400，不会静默丢弃，所以拼错了会立刻发现）。
 */
enum class SyncModule(val wire: String) {
    WATER("water"),
    STOOL("stool"),
    BODY("body"),

    FOOD("food"),
    EXERCISE("exercise"),
    SLEEP("sleep"),
    NAP("nap"),

    /**
     * 亲密记录。**「进入验证」是本地功能，不因同步而改变**：
     * 那个开关存在本机 DataStore、走系统锁屏验证，和同步是两条独立的线。
     * 传输走 HTTPS；服务端只存密码的哈希，看不到原文。
     */
    INTIMACY("intimacy"),

    /**
     * 减肥计划。
     *
     * ⚠️ 它的同步单元是**一整个计划**（计划 + 条目 + 打卡记录序列化成一个文档），
     * 不是逐条——原因见 `ExercisePlanEntity.uid` 的注释。
     */
    PLAN("plan"),

    // ---- 下面这批是「配置 / 收藏 / 文本」类数据 ----
    // 它们不像健康记录那样天天变，但丢了是实打实的「换了手机就白攒了」：
    // 食物本、常吃、菜谱是用户自己攒出来的内容，档案和开销则直接影响新设备能不能用。

    FOOD_BOOK("food_book"),

    FAVORITE("favorite"),

    NOTE("note"),

    EXPENSE("expense"),

    /**
     * 贴纸日历的放置记录。
     *
     * ⚠️ `imagePath` 指向本机文件，**不上传**（同饮食记录的贴纸图）。
     * 另一台设备上这条记录在、图不在，界面显示占位图标。
     */
    STICKER("sticker"),

    /**
     * AI 对话历史。
     *
     * ⚠️ 同步它意味着**提问与回复的原文会存到服务端**。此前隐私文案写的是
     * 「对话纯本地」，已一并改掉。传输走 HTTPS，服务端只存密码哈希、看不到账号原文。
     */
    CHAT("chat"),

    /**
     * 菜谱。
     *
     * ⚠️ 同步单元是**一整份菜谱**（菜谱 + 配料子表序列化成一个文档），同 [PLAN]。
     * 配料里的 `foodId` 是本地自增 id，跨设备没意义，传输时换成**食物名**、
     * 落地时再按名字查回来。
     */
    RECIPE("recipe"),

    /**
     * 个人档案（单例，固定 id = 1）。
     *
     * 也走「一份文档」的路子，但 uid 是**固定常量**（[PROFILE_UID]）而不是随机值：
     * 全库只有这一条，两台设备都必须认成同一条，否则会拉出两份档案来。
     */
    PROFILE("profile");

    companion object {
        /**
         * 档案记录在协议里的固定 id。
         *
         * 不能用 `newSyncId()`：随机 uid 会让「手机 A 的档案」和「平板 B 的档案」
         * 变成两条互不相干的记录，两边各改各的，永远合不到一起。
         */
        const val PROFILE_UID = "profile-singleton"

        fun fromWire(value: String?): SyncModule? = entries.firstOrNull { it.wire == value }
    }
}

/**
 * 一条记录的**跨设备稳定标识**。
 *
 * 为什么不能用 Room 的自增 `id`：那是每台设备各自从 1 开始的，
 * 手机 A 的「第 5 杯水」和手机 B 的「第 5 杯水」会被服务端当成同一条记录互相覆盖。
 * uid 是随机 UUID，不重复，且**永远不变**（编辑记录不换 uid，只有删掉重建才换）。
 *
 * 存在实体构造参数的默认值里，所以正常 `WaterLogEntity(...)` 会自动带上，
 * 不需要每个调用点都记得写。
 *
 * ⚠️ **反过来说，`copy()` 会原样保留 uid**。而本项目里「修改一条记录」的既有写法是
 * 「读出来 → 改 → `copy(id = 0)` 重新 insert」——那种情况必须换成
 * `asNewRecord()`（它会换 uid、盖新时间戳），否则新记录会顶着旧记录的 uid 传上去，
 * 服务端按 uid 合并，等于把旧记录改掉了。
 */
fun newSyncId(): String = UUID.randomUUID().toString()

/** 内置菜谱 uid 的前缀。见 [builtinRecipeUid] */
const val BUILTIN_RECIPE_PREFIX = "builtin-recipe-"

/**
 * 内置菜谱的**确定性** uid：同一份内置菜谱在所有设备上算出同一个值。
 *
 * ## 为什么不能给内置菜谱用随机 uid
 *
 * 内置菜谱是**每台设备新装时各自灌进去的**（[com.healthdiary.app.data.SeedData]）。
 * 随机 uid 让「手机 A 的番茄鸡蛋汤」和「平板 B 的番茄鸡蛋汤」变成两条互不相干的记录，
 * 而服务端是按 uid 合并的——于是**每装一次新设备，云端就多攒一份**，
 * 装过 N 台设备后云端就有 8×N 条菜谱，每台设备下载完都会看到一堆同名菜谱。
 *
 * 固定成同一个 uid 之后，所有设备认成同一条，LWW 自然收敛成一份。道理同
 * [SyncModule.PROFILE_UID]——那条注释讲的是同一个坑。
 *
 * ⚠️ 用菜名当 uid 的一部分是刻意的：菜名对所有设备都一样，本来就写在客户端代码里，
 * 不是用户数据；换成哈希只会让线上排查时看不懂这条记录是什么。
 *
 * ⚠️ 判断「是不是内置」不要用 [isBuiltinRecipeUid] 去猜语义——那是给迁移和清理用的。
 * 业务上区分内置/自建看 `createdAt == 0`（内置的从 [com.healthdiary.app.data.SeedData]
 * 灌入时从不盖时间戳），比 uid 前缀更准。
 */
fun builtinRecipeUid(name: String): String = BUILTIN_RECIPE_PREFIX + name

/** 这个 uid 是不是内置菜谱的确定性 uid */
fun isBuiltinRecipeUid(uid: String): Boolean = uid.startsWith(BUILTIN_RECIPE_PREFIX)

/**
 * 记录被修改的时刻（epoch 毫秒）。
 *
 * 服务端按它做「新的覆盖旧的」：两台设备都改过同一条时，晚的那个赢。
 * ⚠️ 盖的是**设备本地时间**。用户手动改过系统时间的话这个顺序会失真——
 * 可接受（个人 App、单人多设备），服务端也不会因此丢数据，最多是某次合并选了较旧的那份。
 */
fun nowMs(): Long = System.currentTimeMillis()
