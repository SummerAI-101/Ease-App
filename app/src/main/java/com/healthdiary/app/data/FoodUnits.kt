package com.healthdiary.app.data

import android.content.Context
import androidx.annotation.StringRes
import com.healthdiary.app.R
import com.healthdiary.app.data.nutrition.NutritionNormalizer
import com.healthdiary.app.util.Format
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

/**
 * 食物的「计量单位」——火腿肠论根、米饭论碗、牛奶论盒。
 *
 * ## 这套东西解决什么
 *
 * 数据库里一切都是克。但用户脑子里想的是「一根火腿肠」「一碗米饭」，
 * 让他为一个鸡蛋去猜「50 克」是把换算的活推给了用户。有了单位，
 * 录入时输入的是「1」，克数由 [FoodUnitSpec.gramsPerServing] 换算出来。
 *
 * ## ⚠️ 落库的仍然只有克数
 *
 * [com.healthdiary.app.data.entity.FoodRecordEntity.grams] 是唯一的事实，
 * 单位**不写进任何表**：它只是「这一串克数该怎么读给用户听」的一条显示规则。
 * 所以这件事不需要新增字段、不需要迁移，也不会让历史记录变得依赖某个版本的换算表。
 *
 * ## 单位名为什么要进字符串资源
 *
 * 中文的「根/碗/片」在英文里分别是 piece/bowl/slice，而且**空格规则不同**
 * （`1根 ≈ 40g` vs `1 piece ≈ 40 g`）。所以连句子一起放进资源，
 * 不在代码里拼字符串。
 *
 * [zhLabel] 是中文标签，它同时是**匹配键**——营养库里已有的 `servingLabel`
 * 写的就是这几个字（见 [unitOfLabel]）。改这里的字等于改匹配规则。
 */
enum class FoodUnit(
    val zhLabel: String,
    @StringRes val labelRes: Int,
    /**
     * 步进器的步长。
     *
     * **能切开的一半才给 0.5**：一盒牛奶喝半盒、一碗饭吃半碗都成立，
     * 但「半个鸡蛋」是能切、可一个鸡蛋记成 0.5 个通常没意义，
     * 所以个/根/片这类整体食物步长是 1。切不开的给 0.5 只会让用户多点两下。
     */
    val step: Float = 1f
) {
    PIECE("个", R.string.unit_piece),
    STICK("根", R.string.unit_stick),
    SLICE("片", R.string.unit_slice),
    BOWL("碗", R.string.unit_bowl, 0.5f),
    BOX("盒", R.string.unit_box, 0.5f),
    CUP("杯", R.string.unit_cup, 0.5f),
    BOTTLE("瓶", R.string.unit_bottle),
    CAN("罐", R.string.unit_can),
    BAG("袋", R.string.unit_bag),
    SERVING("份", R.string.unit_serving),
    SPOON("勺", R.string.unit_spoon),
    CHUNK("块", R.string.unit_chunk),
    PAIR("对", R.string.unit_pair),
    BUCKET("桶", R.string.unit_bucket),
    BASKET("笼", R.string.unit_basket),
    WEDGE("角", R.string.unit_wedge),
    HALF("半只", R.string.unit_half),
    JAR("盅", R.string.unit_jar),
    PACK("包", R.string.unit_pack),
    SKEWER("串", R.string.unit_skewer),
    /** 毫升。牛奶这类**按体积**卖的东西用它，而不是「盒」 */
    MILLILITER("毫升", R.string.unit_ml, 50f);

    companion object {

        /**
         * 营养库里已有的 `servingLabel` 里，**同一个单位写成了另一个字**的情形。
         *
         * 目前只有「只」：它和「个」是同一种计量（一只鸡腿 / 一个鸡腿）。
         * 不合并的话，那两条的品牌单品在英文界面里会原样漏出中文。
         */
        private val ALIASES: Map<String, FoodUnit> = mapOf("只" to PIECE)

        /** 认不出就返回 null，由调用方决定退回克数。**不要兜底成「份」**——那是编出来的 */
        fun ofLabel(label: String): FoodUnit? {
            val t = label.trim()
            return entries.firstOrNull { it.zhLabel == t } ?: ALIASES[t]
        }

        /** 给「改单位」弹窗用的常用几项，按常见程度排 */
        val PICKABLE: List<FoodUnit> = listOf(
            PIECE, STICK, SLICE, BOWL, BOX, CUP, BOTTLE, SERVING, SPOON, BAG, CAN, PACK
        )
    }
}

/**
 * 一个食物的单位：什么单位 + 一份多少克。
 *
 * ## 为什么 [defaultGrams] 单独存在（而不是恒等于 [gramsPerServing]）
 *
 * [gramsPerServing] 的含义是「**1 个该单位 = 多少克**」。对计数单位（个/碗/杯）
 * 它天然就是"一份"，所以打开录入弹窗按它预填没毛病。
 *
 * 但 [FoodUnit.MILLILITER] 这类**计量单位**不是：1 毫升 = 1 克，[gramsPerServing] 必须是 1，
 * 否则 250g 的牛奶会算成 `250/250 = 1` → 显示成**「1毫升」**（真机上复现过）。
 * 而预填又该是"一杯" 250。两者从此分开。
 */
data class FoodUnitSpec(
    val unit: FoodUnit,
    val gramsPerServing: Float,
    /** 打开「添加食物」弹窗时先填多少克。默认与一份相同 */
    val defaultGrams: Float = gramsPerServing
) {
    val valid: Boolean get() = gramsPerServing > 0f
}

/**
 * 内置的默认单位表。**只有用户点得出的常见食物才配**——
 * 给「西红柿炒鸡蛋」标一个「份 = 250g」是编数据，那种东西本来就该按克记。
 *
 * ⚠️ key 是 [NutritionNormalizer.normalize] 之后的食物名。库里叫「米饭（蒸）」、
 * 营养库叫「米饭」，归一化之后是两个不同的键（括号是去掉的，所以是 `米饭蒸` / `米饭`），
 * 两个都要写。同一食物在几处有不同写法时**逐个列出**，不做模糊匹配——
 * 模糊匹配会把「全麦面包」和「面包」之外的东西也吸进来。
 */
object FoodUnits {

    val DEFAULTS: Map<String, FoodUnitSpec> = mapOf(
        // 火腿肠：品牌差异很大，大根款能到 60~70g。这里按常见的小根 40g 记，
        // 用户可以在录入界面直接改成自己常吃的那种（改完存成个人默认值）
        "火腿肠" to FoodUnitSpec(FoodUnit.STICK, 40f),

        "鸡蛋" to FoodUnitSpec(FoodUnit.PIECE, 50f),
        "馒头" to FoodUnitSpec(FoodUnit.PIECE, 100f),

        // 米饭是熟的：一碗约 150g
        "米饭蒸" to FoodUnitSpec(FoodUnit.BOWL, 150f),
        "米饭" to FoodUnitSpec(FoodUnit.BOWL, 150f),

        "苹果" to FoodUnitSpec(FoodUnit.PIECE, 200f),
        // 可食部分约 100g（带皮整根约 150g 上下，这里按能吃的部分算）
        "香蕉" to FoodUnitSpec(FoodUnit.STICK, 100f),

        "面包" to FoodUnitSpec(FoodUnit.SLICE, 35f),
        "白面包" to FoodUnitSpec(FoodUnit.SLICE, 35f),
        "全麦面包" to FoodUnitSpec(FoodUnit.SLICE, 35f),

        // 牛奶按需求用「毫升」，不用「盒」——同样一盒 250ml 的牛奶，说「250毫升」更明确。
        // ⚠️ 一份 = **1 克**（1ml≈1g），克数因此直接就是毫升数：250g → 「250毫升」。
        // 预填单独给 250（一杯），否则打开弹窗只剩 1g。
        "牛奶全脂" to FoodUnitSpec(FoodUnit.MILLILITER, 1f, 250f),
        "牛奶脱脂" to FoodUnitSpec(FoodUnit.MILLILITER, 1f, 250f),
        "牛奶" to FoodUnitSpec(FoodUnit.MILLILITER, 1f, 250f),

        // ——— 以下份量是**常见值的估算**，不是权威数据 ———
        // 需求点名要这几样有单位。它们不像「鸡蛋 50g」那样有共识，所以标在单独一段里，
        // 用户可以在录入界面逐个改成自己常吃的那种（改完存成个人默认值，优先级更高）。
        "牛肉面" to FoodUnitSpec(FoodUnit.BOWL, 450f),
        "奶茶" to FoodUnitSpec(FoodUnit.CUP, 500f),
        "水饺" to FoodUnitSpec(FoodUnit.PIECE, 20f),
        "烤肉串" to FoodUnitSpec(FoodUnit.SKEWER, 30f),
        "羊肉串" to FoodUnitSpec(FoodUnit.SKEWER, 30f),
        "番茄炒蛋" to FoodUnitSpec(FoodUnit.SERVING, 200f),
        "西红柿炒鸡蛋" to FoodUnitSpec(FoodUnit.SERVING, 200f)
    )

    /**
     * 按名字取默认单位。没有就返回 null —— 调用方保持原来的克数输入。
     *
     * [overrides] 是用户的个人默认值，优先级高于内置表。
     */
    fun resolve(overrides: Map<String, FoodUnitSpec>, name: String): FoodUnitSpec? {
        val key = NutritionNormalizer.normalize(name)
        if (key.isEmpty()) return null
        return overrides[key] ?: DEFAULTS[key]
    }

    /**
     * 三层来源合一的最终裁决：**个人默认值 → 内置表 → 营养库自带的份量**。
     *
     * 录入弹窗、拍照识别页、以及「打开弹窗时给多少克」三处都必须走这一个函数。
     * 各写一份的话，最容易出的错是**优先级不一致**——
     * 比如录入按内置表给 40g、识别页按库给 219g，同一个食物两个数，还不报错。
     *
     * @param servingLabel / [servingGrams] 来自营养库条目（品牌单品/套餐），
     *        没有单位表覆盖时才轮到它
     */
    fun specFor(
        overrides: Map<String, FoodUnitSpec>,
        name: String,
        servingLabel: String?,
        servingGrams: Float
    ): FoodUnitSpec? =
        resolve(overrides, name)
            ?: servingLabel?.let { FoodUnit.ofLabel(it) }
                ?.takeIf { servingGrams > 0f }
                ?.let { FoodUnitSpec(it, servingGrams) }

    /**
     * 打开「添加食物」弹窗时先填多少克。
     *
     * 有单位就是 **1 份**（点开牛奶看到「1 盒」），没有就是 100g（沿用老规矩）。
     * 老版本对品牌套餐给的是 `servingGrams`，那正是「1 份」，所以这条规则与它一致。
     */
    fun defaultGramsFor(
        overrides: Map<String, FoodUnitSpec>,
        name: String,
        servingLabel: String?,
        servingGrams: Float
    ): Float = specFor(overrides, name, servingLabel, servingGrams)?.defaultGrams ?: 100f
}

/**
 * 用户的「个人默认单位」。
 *
 * ## 为什么不进数据库
 *
 * 这是一条**显示偏好**，不是账目的一部分：它不改任何一条已记录的营养值，
 * 也不参与同步。为此加一张表（或给 `food` 加两列）要付一次迁移的代价，
 * 换来的是「下次打开这个食物时单位还是你改过的那个」——用 SharedPreferences
 * 存一张 名字→单位 的小表就够了。
 *
 * ## 为什么要 [init]
 *
 * SharedPreferences 是同步读的，但**读取放在首次访问**会让第一次渲染拿不到值
 * （录入弹窗会有一帧显示默认单位，然后跳成用户的）。所以在 AppContainer 建起来时
 * 一次性灌进内存，之后全走 [_overrides] 这个 StateFlow。
 */
object FoodUnitStore {

    private const val PREF = "food_units"

    private val _overrides = MutableStateFlow<Map<String, FoodUnitSpec>>(emptyMap())

    /** 收集它才能在被改之后重组。见 [resolve] */
    val overrides: StateFlow<Map<String, FoodUnitSpec>> = _overrides.asStateFlow()

    fun init(context: Context) {
        val all = context.applicationContext
            .getSharedPreferences(PREF, Context.MODE_PRIVATE).all
        _overrides.value = all.mapNotNull { (k, v) ->
            (v as? String)?.let { parse(it)?.let { spec -> k to spec } }
        }.toMap()
    }

    /** 不订阅 Flow 的调用方用它（一次性取值，不参与重组） */
    fun specFor(name: String): FoodUnitSpec? = FoodUnits.resolve(_overrides.value, name)

    fun save(context: Context, name: String, spec: FoodUnitSpec) {
        val key = NutritionNormalizer.normalize(name)
        if (key.isEmpty() || !spec.valid) return
        _overrides.value = _overrides.value + (key to spec)
        context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(key, "${spec.unit.name}:${spec.gramsPerServing}").apply()
    }

    private fun parse(raw: String): FoodUnitSpec? {
        val name = raw.substringBefore(':')
        val grams = raw.substringAfter(':', "").toFloatOrNull() ?: return null
        val unit = FoodUnit.entries.firstOrNull { it.name == name } ?: return null
        return FoodUnitSpec(unit, grams).takeIf { it.valid }
    }
}

// ---------------------------------------------------------------------------
// 文案。三个都在这里，是为了让「份数怎么写」只有一处定义
// ---------------------------------------------------------------------------

/** 「1根 ≈ 40g」——录入弹窗里那句换算说明 */
fun oneServingText(context: Context, spec: FoodUnitSpec): String = context.getString(
    R.string.unit_one_serving,
    context.getString(spec.unit.labelRes),
    Format.grams(spec.gramsPerServing)
)

/** 「≈ 250 g」——份数模式下那行换算。与 [servingsApproxText] 互为反方向 */
fun gramsApproxText(context: Context, grams: Float): String =
    context.getString(R.string.qty_grams_approx, Format.grams(grams))

/** 「≈ 2根」——克数模式下反向换算，允许小数（2.5 也照写） */
fun servingsApproxText(context: Context, spec: FoodUnitSpec, grams: Float): String = context.getString(
    R.string.unit_servings_approx,
    countText(grams / spec.gramsPerServing),
    context.getString(spec.unit.labelRes)
)

/**
 * 记录列表里的份量：「1根（约 40g）」。
 *
 * ⚠️ **只有整数份才这么写**，除不尽就返回 null、退回显示克数（需求明确要求）。
 * 「0.8碗」这种读起来比克数还费解，而且用户没法核对。
 * 顺带也挡住了 0 份（克数被改成 0 的时候）。
 */
fun recordUnitLabel(
    context: Context,
    overrides: Map<String, FoodUnitSpec>,
    name: String,
    grams: Float
): String? {
    val spec = FoodUnits.resolve(overrides, name) ?: return null
    if (grams <= 0f) return null
    val servings = grams / spec.gramsPerServing
    val whole = servings.toInt()
    if (whole < 1 || abs(servings - whole) > 0.001f) return null
    return context.getString(
        R.string.unit_record_label,
        whole.toString(),
        context.getString(spec.unit.labelRes),
        Format.grams(grams)
    )
}

/** 1 位小数、去掉没意义的尾零：2.0 → 「2」、0.5 → 「0.5」 */
private fun countText(v: Float): String =
    Format.num(v, 1).trimEnd('0').trimEnd('.')
