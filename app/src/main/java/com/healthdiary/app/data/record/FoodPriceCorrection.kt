package com.healthdiary.app.data.record

import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.util.Format

/** Resolve a price correction against actual saved foods, never against an assistant guess. */
object FoodPriceCorrection {
    private val money = Regex("(\\d+(?:\\.\\d{1,2})?)\\s*(?:元|块(?:钱)?)")
    private val ordinal = Regex("第([一二三四五六七八九十]|[1-9]\\d?)(?:个|份|条|笔)")
    private val correction = Regex("改成|改为|更正|纠正|补上|补充|价格是|金额是|一共是|总共是|其实是|不是")
    private val newFood = Regex("又吃|再吃|还吃|加吃|又喝|再喝|新吃|另外吃|另外喝")
    fun matches(question: String): Boolean = !newFood.containsMatchIn(question) &&
        money.containsMatchIn(question) && (ordinal.containsMatchIn(question) || correction.containsMatchIn(question))

    data class Result(val reply: String, val draft: RecordDraft? = null)

    fun resolve(question: String, foods: List<FoodRecordEntity>): Result {
        val prices = money.findAll(question).mapNotNull { it.groupValues[1].toDoubleOrNull() }.toList()
        if (prices.size != 1 || prices.single() <= 0 || prices.single() > 100_000)
            return Result("你是在更正原来哪一份食物的价格？告诉我食物名称和更正后的金额，我会先列出来供你确认，不会重新添加食物。")
        val rows = foods.sortedWith(compareBy<FoodRecordEntity> { it.createdAt }.thenBy { it.id })
        val names = rows.filter { it.foodName.isNotBlank() && question.contains(it.foodName) }
        val order = ordinal.find(question)?.groupValues?.get(1)?.let { it.toIntOrNull() ?: ("一二三四五六七八九十".indexOf(it) + 1) }
        val target = when {
            names.size == 1 && order == null -> names.single()
            names.isEmpty() && order != null -> rows.getOrNull(order - 1)
            names.size == 1 && order != null && rows.getOrNull(order - 1)?.uid == names.single().uid -> names.single()
            rows.size == 1 && order == null && names.isEmpty() -> rows.single()
            else -> null
        } ?: return Result("我还不能确定你指的是哪一条已保存记录。请说一下食物名称或原记录日期；这次不会新增饮食。")
        if (target.uid.isBlank() || target.id <= 0 || target.price?.isFinite() == false)
            return Result("这条记录暂时无法准确定位，这次不会新增或更改，请重新核对原记录。")
        if (target.price == prices.single()) return Result("查到了，${target.foodName}这条已保存记录的价格已经是¥${Format.money(prices.single())}，不需要重复添加。")
        val draft = RecordDraft(kind=RecordKind.FOOD, id="food-price-${target.uid}", date=target.date, dateResolved=true,
            foodName=target.foodName, grams=target.grams, kcal=target.kcal, protein=target.protein,
            carb=target.carb, fat=target.fat, mealType=target.mealType, nutritionMissing=false,
            price=prices.single(), expenseCategory=target.expenseCategory,
            priceUpdateUid=target.uid, priceBefore=target.price)
        return Result("查到了，你指的是已保存的「${target.foodName}」。下面只更正这条记录的价格为¥${Format.money(draft.price)}，请确认；不会再添加菜品，份量和营养保持原记录。", draft)
    }
}
