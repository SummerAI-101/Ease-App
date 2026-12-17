package com.healthdiary.app.ui.diet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.ai.FoodEstimate
import com.healthdiary.app.data.ai.OpenAiClient
import com.healthdiary.app.data.entity.FoodEntity
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.data.entity.asNewRecord
import com.healthdiary.app.data.entity.RecipeEntity
import com.healthdiary.app.data.nutrition.NutritionEntry
import com.healthdiary.app.data.nutrition.NutritionNormalizer
import com.healthdiary.app.data.nutrition.source.SOURCE_BOOHEE
import com.healthdiary.app.util.FoodCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 搜索结果的一条，**统一了「我们自己食物库」和「内置营养库」两个来源**。
 *
 * 两个来源的差别不小（Room 那条是每100g、可能带 isCustom；营养库那条带来源与份量），
 * 但列表和弹窗只关心「名字 + 每100g营养 + 怎么换算成一份」，所以在这里抹平。
 */
data class FoodHit(
    /** LazyColumn 的稳定 key：来源前缀 + 各自的唯一标识（Room 用 id，营养库用名字） */
    val key: String,
    /**
     * Room 那条的主键；内置营养库那条是 null。
     * **编辑自定义食物要按它定位** —— 别再让人去拆 [key] 里的字符串。
     */
    val id: Long? = null,
    val name: String,
    val category: String,
    val kcalPer100g: Float,
    val proteinPer100g: Float,
    val carbPer100g: Float,
    val fatPer100g: Float,
    val isCustom: Boolean = false,
    /** true = 来自内置营养库（assets），界面要标「参考值」并说明来源 */
    val fromLibrary: Boolean = false,
    val source: String = "",
    /** >0 表示这条按「份」计量，值是 1 份的克数（营养库里的品牌单品/套餐） */
    val servingGrams: Float = 0f,
    val servingLabel: String = "",
    val imagePath: String? = null,
    val booheeCode: String? = null
) {
    val byServing: Boolean get() = servingGrams > 0f && servingLabel.isNotBlank()

    /**
     * 交给既有的 [QuantitySheet] 与 [AddFoodViewModel.addRecord] 直接复用。
     * 饮食记录存的是**营养快照**，不需要回指营养库，所以这里丢掉来源字段是正确的。
     */
    fun toFoodEntity(): FoodEntity = FoodEntity(
        name = name,
        category = category,
        kcalPer100g = kcalPer100g,
        proteinPer100g = proteinPer100g,
        carbPer100g = carbPer100g,
        fatPer100g = fatPer100g,
        isCustom = isCustom
    )
}

/**
 * 今天的「热量预算」快照。
 *
 * [targetKcal] ≤ 0 表示还没有目标（没填档案/算不出来），此时 [low] 恒为 false——
 * 没有目标就不引导，按常规列表展示。
 */
data class CalorieBudget(val remainingKcal: Float, val targetKcal: Float) {
    val low: Boolean get() = isLowRemaining(remainingKcal, targetKcal)
}

/**
 * 「让 AI 估一个」的结果。分三种是为了给**不同的提示语**——
 * 「没配 Key」和「这次没估出来」对用户是两件事：前者要去设置里填，后者重试或手填就行。
 */
sealed class AiEstimateResult {
    data class Ok(val value: FoodEstimate.Value) : AiEstimateResult()

    /** 没配 AI Key，连请求都不发 */
    data object NotConfigured : AiEstimateResult()

    /** 请求失败、超时、或者模型没给出可用的 JSON */
    data object Failed : AiEstimateResult()
}

/**
 * 估算返回很短（就一个 JSON 对象），300 够用。**别加大**：给得越多，
 * 爱思考的模型越容易先写一段推理再给答案，用户白等几秒。
 */
private const val ESTIMATE_TOKENS = 300

class AddFoodViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.repository
    private val nutritionDb = container.nutritionDb

    val libraryCount: StateFlow<Int> = flow {
        emit(withContext(Dispatchers.IO) { nutritionDb.all().size })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    /**
     * 今天还剩多少可摄入 / 目标摄入多少。
     *
     * ⚠️ 一律走 `container.energy`（口径见 `util/DailyEnergy.kt`），**不再本地现算**。
     * 以前这里读档案的 `dailyDeficit`、首页读计划里设的那个缺口，用户设过计划缺口时
     * 两个页面能差 200 kcal。现在同一套口径、同一个数据源，并且都是当天的实时值
     * ——记一笔、删一笔都跟着动。
     */
    val budget: StateFlow<CalorieBudget?> =
        container.energy.observe(DateUtils.today())
            .map { e ->
                if (!e.ready) null
                else CalorieBudget(remainingKcal = e.remaining, targetKcal = e.targetIntake)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _query = MutableStateFlow("")
    private val _category = MutableStateFlow(FoodCategory.ALL)

    /** 是否因为取了上限而截断（列表尾部据此提示，不做静默截断） */
    private val _truncated = MutableStateFlow(false)
    val truncated: StateFlow<Boolean> = _truncated.asStateFlow()

    val results: StateFlow<List<FoodHit>> =
        combine(_query.debounce { if (it.isBlank()) 0L else 120L }, _category) { q, c -> q to c }
            .flatMapLatest { (q, c) -> searchFlow(q, c) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * 「当天平均单笔饮食花费」；当天还没有带价格的记录时回落到近 7 天。
     * null = 完全没有可比基准（一笔带价格的记录都没有）。
     *
     * 用途只有一处：确认页那行「金钱 + 热量」的对比提示。
     * 比的是**同样形态的交易**（都给食物标了价的那些），不掺手动记账里
     * 的房租 / 工资那类条目——那些会把「一顿饭贵不贵」的基准整个带偏。
     */
    val averageFoodPrice: StateFlow<Double?> =
        repo.foodRecordDao.observeByRange(
            DateUtils.addDays(DateUtils.today(), -6), DateUtils.today()
        ).map { records ->
            val today = DateUtils.today()
            val priced = records.filter { (it.price ?: 0.0) > 0.0 }
            val todayPrices = priced.filter { it.date == today }.mapNotNull { it.price }
            // 当天一笔都还没有时回落到近 7 天——否则「今天第一笔」永远触发不了这个提示
            todayPrices.ifEmpty { priced.mapNotNull { it.price } }
                .takeIf { it.isNotEmpty() }
                ?.average()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /**
     * 默认列表顶部那行提示；null = 不显示。
     *
     * 只在「用户还没主动搜、也没选分类、额度又不多」时出现——
     * 与 [shouldPreferLowCalorie] 同一组条件，两处必须一致，
     * 所以判据只写在那一个纯函数里。
     */
    val lowCalorieHint: StateFlow<String?> =
        combine(_query.debounce { if (it.isBlank()) 0L else 120L }, _category, budget) { q, c, b ->
            if (b == null || !shouldPreferLowCalorie(q, c, b.remainingKcal, b.targetKcal)) null
            else "今天还剩 ${Format.kcal(b.remainingKcal.coerceAtLeast(0f))} kcal，试试这些"
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val recipes: StateFlow<List<RecipeEntity>> =
        repo.observePersonalRecipes().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 手动/菜谱添加成功后的记录快照（含 id），供确认弹窗里的「收藏星标」使用 */
    private val _addedEvents = MutableSharedFlow<FoodRecordEntity>(extraBufferCapacity = 1)
    val addedEvents: SharedFlow<FoodRecordEntity> = _addedEvents.asSharedFlow()

    /**
     * 默认浏览也展示本地营养库；每次只取一批，更多条目可通过搜索/分类访问。
     */
    private fun searchFlow(
        q: String,
        category: String
    ): Flow<List<FoodHit>> {
        val roomFlow =
            if (q.isBlank()) repo.foodDao.observeAll() else repo.foodDao.observeSearch(q)

        val libraryFlow = flow {
            val trimmed = q.trim()
            val limit = if (trimmed.isEmpty()) BROWSE_LIMIT else SEARCH_LIMIT
            val entries = when {
                category == SavedStickerCategory || category == PersonalFoodsCategory -> emptyList()
                trimmed.isNotEmpty() -> {
                    val remote = if (container.nutritionEngine.booheeEnabled()) {
                        kotlinx.coroutines.delay(300)
                        container.nutritionEngine.searchBoohee(trimmed, limit)
                    } else emptyList()
                    if (remote.isNotEmpty() && category == FoodCategory.ALL) remote else {
                        val local = nutritionDb.search(trimmed, limit)
                        val localCategories = local.associate { NutritionNormalizer.normalize(it.name) to it.category }
                        remote.map { hit ->
                            val localCategory = localCategories[NutritionNormalizer.normalize(hit.name)]
                            if (localCategory == null) hit else hit.copy(category = localCategory)
                        }.filter { it.category == category }.ifEmpty { local }
                    }
                }
                category != FoodCategory.ALL -> nutritionDb.byCategory(category, limit)
                else -> nutritionDb.all(limit)
            }
            // 取满上限 = 多半还有更多被丢掉了，让界面给一句提示
            _truncated.value = entries.size >= limit
            emit(entries.map { it.toHit() })
        }

        return combine(roomFlow, libraryFlow, repo.foodBookDao.observeAll(),
            repo.foodRecordDao.observeReusablePhotos(), budget) { room, library, book, photos, budget ->
            val personalCategory = if (category == PersonalFoodsCategory) FoodCategory.ALL else category
            val personal = withContext(Dispatchers.IO) { reusableFoodHits(book, photos, q, personalCategory) }
            val merged = when (category) {
                SavedStickerCategory -> personal.filter { it.imagePath != null }
                PersonalFoodsCategory -> mergeReusableFoodHits(room.filter { it.isCustom }.map { it.toHit() }, personal)
                else -> mergeReusableFoodHits(mergeHits(room, library, category), personal, includePersonal = false)
                    .sortedBy { it.source != SOURCE_BOOHEE }
            }
            // 额度紧张时把**默认列表**改成低卡优先。
            // 判据全在 `shouldPreferLowCalorie` 里（纯函数、有单测），这里不重复写条件。
            // ⚠️ 用户一旦输入关键词就会走回原顺序——需求明确要求「尊重用户的主动选择」，
            // 搜「炸鸡」却把炸鸡藏起来是在跟用户较劲
            if (budget != null &&
                shouldPreferLowCalorie(q, category, budget.remainingKcal, budget.targetKcal)
            ) {
                merged.sortedBy { it.kcalPer100g }
            } else if (q.isBlank() && category == FoodCategory.ALL) {
                merged.sortedBy { hit ->
                    val name = hit.name.substringBefore('（').substringBefore('(')
                    CommonFoodOrder.indexOf(name).takeIf { it >= 0 } ?: Int.MAX_VALUE
                }
            } else {
                merged
            }
        }.flowOn(Dispatchers.Default)
    }

    /**
     * 先各自按分类筛，**再**合并去重——顺序反了会丢东西：
     * 「番茄炒蛋」在 Room 里挂在「食堂外卖」、在营养库里挂在「蔬菜」，
     * 若先按名字去重（Room 优先）再筛「蔬菜」，这条就被整个滤没了。
     */
    private fun mergeHits(
        room: List<FoodEntity>,
        library: List<FoodHit>,
        category: String
    ): List<FoodHit> {
        val roomHits = room.map { it.toHit() }.filter { matches(it, category) }
        val libHits = library.filter { matches(it, category) }
        if (libHits.isEmpty()) return roomHits
        val boohee = libHits.filter { it.source == SOURCE_BOOHEE }
        if (boohee.isNotEmpty()) {
            return (boohee + roomHits.filter { it.isCustom }).distinctBy { NutritionNormalizer.normalize(it.name) }
        }
        val official = libHits.filter { it.source.startsWith(com.healthdiary.app.data.nutrition.SOURCE_CN_PLATFORM) }
        if (official.isNotEmpty()) {
            val ordered = roomHits.filter { it.isCustom } + official + roomHits.filterNot { it.isCustom } + libHits.filterNot { it in official }
            return ordered.distinctBy { NutritionNormalizer.normalize(it.name) }
        }
        // 同名（归一化后）的以内置库那条为准地丢掉：Room 里有用户自定义的食物，
        // 也有他一直在用的那份，重复两行看起来一模一样的食物只会让人不知道该点哪个
        val taken = roomHits.mapTo(HashSet()) { NutritionNormalizer.normalize(it.name) }
        return roomHits + libHits.filter { NutritionNormalizer.normalize(it.name) !in taken }
    }

    private fun matches(hit: FoodHit, category: String) =
        category == FoodCategory.ALL || hit.category == category

    /**
     * 这个名字当前是不是「我的常吃」。
     *
     * ⚠️ 面板上的开关要**反映真实状态**，不能在面板里自己记一个布尔：
     * 用户可能早就收藏过它，也可能刚在「我的常吃」页面删掉——自己记一份的话，
     * 开关会和事实相反，关掉时不真删、打开时也不真加。
     * 收藏表是一份很小的配置表（`observeRecent` 本来就只查它），整份映射即可。
     */
    fun observeFavorite(name: String): Flow<Boolean> =
        repo.favoriteFoodDao.observeRecent().map { list -> list.any { it.name == name } }

    /**
     * 加入 / 移出「我的常吃」。
     *
     * 收藏时营养按**本次份量**快照（`defaultGrams` = 本次克数），下次一键添加就是这份量。
     * 取消收藏只在**确实存在**时删，避免无谓的写。
     */
    fun setFavorite(record: FoodRecordEntity, favorite: Boolean) {
        if (!repo.canEditRecords()) return
        viewModelScope.launch {
            val existing = repo.favoriteFoodDao.byName(record.foodName)
            when {
                favorite && existing == null -> repo.upsertFavorite(
                    name = record.foodName,
                    defaultGrams = record.grams,
                    calories = record.kcal,
                    protein = record.protein,
                    carbs = record.carb,
                    fat = record.fat,
                    refreshLastUsed = true,
                    // 记下「你是把它收进哪一餐的」——「我的常吃」按餐次筛要用
                    meal = record.mealType
                )
                !favorite && existing != null -> repo.deleteFavorite(existing)
            }
        }
    }

    fun setQuery(q: String) {
        _query.value = q
    }

    fun setCategory(c: String) {
        _category.value = c
    }

    /** 按克数折算营养素并写入记录（保存快照）；price/expenseCategory 可选 */
    fun addRecord(
        mealType: String,
        date: String,
        food: FoodEntity,
        grams: Float,
        price: Double? = null,
        expenseCategory: String? = null,
        imagePath: String? = null,
        booheeCode: String? = null,
        onError: (() -> Unit)? = null,
        onAdded: ((Long) -> Unit)? = null
    ) = writeFood(mealType, date, food, grams, price, expenseCategory, imagePath, booheeCode, onError) { record, id ->
        onAdded?.invoke(id)
        emitAdded(mealType, date, food.name, grams, record.kcal, record.protein, record.carb, record.fat, id)
    }

    fun quickAdd(
        mealType: String,
        date: String,
        food: FoodEntity,
        grams: Float,
        imagePath: String? = null,
        booheeCode: String? = null,
        onError: (() -> Unit)? = null,
        onAdded: (Long) -> Unit
    ) = writeFood(mealType, date, food, grams, null, null, imagePath, booheeCode, onError) { _, id -> onAdded(id) }

    private fun writeFood(
        mealType: String,
        date: String,
        food: FoodEntity,
        grams: Float,
        price: Double?,
        expenseCategory: String?,
        imagePath: String?,
        booheeCode: String?,
        onError: (() -> Unit)?,
        onAdded: suspend (FoodRecordEntity, Long) -> Unit
    ) {
        if (!repo.canEditRecords()) {
            onError?.invoke()
            return
        }
        val ratio = grams / 100f
        viewModelScope.launch {
            val record = FoodRecordEntity(
                date = date, mealType = mealType, foodName = food.name, grams = grams,
                kcal = food.kcalPer100g * ratio, protein = food.proteinPer100g * ratio,
                carb = food.carbPer100g * ratio, fat = food.fatPer100g * ratio,
                price = price, expenseCategory = expenseCategory, imagePath = imagePath, booheeCode = booheeCode
            )
            val id = try {
                repo.recordFood(record)
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (_: Exception) {
                onError?.invoke()
                return@launch
            }
            onAdded(record, id)
        }
    }

    /**
     * 撤销刚加的那一条。
     *
     * **走仓库而不是直接 `foodRecordDao.delete`**：删除要留下同步墓碑，
     * 直接删行的话云端那份下次同步会长回来（和饮食页的删除同一条规矩）。
     */
    fun undoAdd(id: Long) {
        if (!repo.canEditRecords()) return
        viewModelScope.launch {
            repo.foodRecordDao.byId(id)?.let { repo.deleteFood(it) }
        }
    }

    /**
     * 删一条已添加记录，并把**删掉的那一行回传**给调用方。
     *
     * 回传是为了「撤销」：撤销删除只能靠这行快照把它重建回来
     * ——记录一旦删掉，除了这份快照就再没有别的地方知道它当时是多少克、多少钱。
     */
    fun deleteAdded(id: Long, onDeleted: (FoodRecordEntity) -> Unit) {
        if (!repo.canEditRecords()) return
        viewModelScope.launch {
            val r = repo.foodRecordDao.byId(id) ?: return@launch
            repo.deleteFood(r)
            onDeleted(r)
        }
    }

    /**
     * 撤销删除：把快照**当新记录**插回去，回传新 id。
     *
     * ⚠️ 用的是 `asNewRecord()`（换 uid、换时间戳），不是留着原 id 硬插回去：
     * 删除时已经为原 uid 写了一条同步墓碑，同 uid 复活的话，下次同步会被墓碑再删一遍
     * ——表现是「撤销了，过一会儿它自己没了」。
     *
     * 代价是这一步**会丢花费和分类**（它们跟着旧记录一起删了，重新插的是新行）。
     * 要连这些一起恢复，就得把整行字段都记在快照里、而不是记 id。
     */
    fun restoreAdded(record: FoodRecordEntity, onRestored: (Long) -> Unit) {
        if (!repo.canEditRecords()) return
        viewModelScope.launch {
            onRestored(repo.recordFood(record.asNewRecord()))
        }
    }

    /**
     * 改一条**已添加**记录的克数（「已添加」面板里加减份量）。
     *
     * 按原记录的**比例**缩放，而不是拿食物名重新查一次库：
     * 记录里存的是营养快照（见 `FoodRecordEntity` 的注释），照比例缩放才对得上
     * ——重新查库会把用户当时吃的那一份换成一个「恰好同名的别的东西」，
     * 而这两件事在界面上长得一模一样、不会报错。
     *
     * ⚠️ `grams <= 0` 直接返回：那时候比例算不出来（除零），
     * 而且「减到 0」调用方会走删除，不该走到这里。
     */
    fun resizeAdded(id: Long, grams: Float, onResized: () -> Unit) {
        if (!repo.canEditRecords()) return
        if (grams <= 0f) return
        viewModelScope.launch {
            val r = repo.foodRecordDao.byId(id) ?: return@launch
            if (r.grams <= 0f) return@launch
            val k = grams / r.grams
            try {
                repo.updateFood(
                r.copy(
                    grams = grams,
                    kcal = r.kcal * k,
                    protein = r.protein * k,
                    carb = r.carb * k,
                    fat = r.fat * k
                )
                )
                onResized()
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (_: Exception) {
                com.healthdiary.app.ui.components.EaseToast.showError("份量保存失败")
            }
        }
    }

    /** 将菜谱整套营养写入一餐（用量为配料总克数，营养为菜谱自动计算的整体值） */
    fun addRecipeToMeal(mealType: String, date: String, recipe: RecipeEntity) {
        if (!repo.canEditRecords()) return
        viewModelScope.launch {
            val ingredients = repo.recipeIngredientDao.byRecipe(recipe.id)
            val totalGrams = ingredients.sumOf { it.grams.toDouble() }.toFloat()
            val id = repo.recordFood(
                FoodRecordEntity(
                    date = date,
                    mealType = mealType,
                    foodName = recipe.name,
                    grams = totalGrams,
                    kcal = recipe.kcal.toFloat(),
                    protein = recipe.protein,
                    carb = recipe.carb,
                    fat = recipe.fat
                )
            )
            emitAdded(mealType, date, recipe.name, totalGrams, recipe.kcal.toFloat(),
                recipe.protein, recipe.carb, recipe.fat, id)
        }
    }

    /**
     * 保存自定义食物（每 100 克营养值）。**[existingId] 为 null 是新建，非 null 是编辑。**
     *
     * ⚠️ 旧版是 `createCustomFood(...): Boolean`，**那个返回值是假的** ——
     * 里面是 `viewModelScope.launch { insert(...) }`，同步返回的 `true` 只表示
     * 「名字非空」，写库失败它照样返回 true。现在改成 Unit，谁也别拿它当结果。
     *
     * ⚠️ 编辑**只动 `food` 表**。`food_record` 里的历史记录存的是营养**快照**
     * （见 FoodRecordEntity 的类注释），**故意不跟着改** —— 改了会把用户昨天记的账
     * 一并篡改。要改历史是产品决策，不是这里顺手能做的事。
     */
    /**
     * 食物库里搜不到时，让 AI 按每 100 克估一个。
     *
     * ⚠️ **只估、不落库**：结果交给调用方预填进「新建自定义食物」弹窗，用户确认之后才走
     * [saveCustomFood]。AI 估错在这件事上是常态（同一道菜各家做法差一倍很正常），
     * 直接入库等于把错误写进用户的账本，而他未必看得出来。
     *
     * 写成挂起函数而不是往 StateFlow 里塞状态：调用方点一次按钮等一次结果，
     * 没有「多个地方同时看着它」的需求，用状态反而要多写一套复位。
     */
    suspend fun estimateByAi(name: String): AiEstimateResult {
        val query = name.trim()
        if (query.isEmpty()) return AiEstimateResult.Failed

        val cfg = container.aiClientConfigOnce()
        if (!cfg.isConfigured) return AiEstimateResult.NotConfigured

        return runCatching {
            val client = OpenAiClient(cfg.apiKey, cfg.baseUrl, cfg.model)
            client.completeText(FoodEstimate.prompt(query), ESTIMATE_TOKENS)
                .getOrNull()
                ?.let(FoodEstimate::parse)
        }.getOrNull()
            ?.let { AiEstimateResult.Ok(it) }
            ?: AiEstimateResult.Failed
    }

    fun saveCustomFood(
        existingId: Long?,
        name: String,
        category: String,
        kcal: Float,
        protein: Float,
        carb: Float,
        fat: Float
    ) {
        if (!repo.canEditRecords()) return
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val entity = FoodEntity(
                id = existingId ?: 0L,
                name = trimmed,
                category = category,
                kcalPer100g = kcal,
                proteinPer100g = protein,
                carbPer100g = carb,
                fatPer100g = fat,
                isCustom = true
            )
            if (existingId == null) repo.foodDao.insert(entity) else repo.foodDao.update(entity)
        }
    }

    private fun emitAdded(
        mealType: String,
        date: String,
        name: String,
        grams: Float,
        kcal: Float,
        protein: Float,
        carb: Float,
        fat: Float,
        id: Long
    ) {
        _addedEvents.tryEmit(
            FoodRecordEntity(
                id = id,
                date = date,
                mealType = mealType,
                foodName = name,
                grams = grams,
                kcal = kcal,
                protein = protein,
                carb = carb,
                fat = fat
            )
        )
    }

    private companion object {
        /** 搜索时从营养库最多带出多少条（命中通常远少于这个数） */
        const val SEARCH_LIMIT = 50

        /** 只点分类不搜索时的浏览条数。全库 1200+ 条不能一次全给，超出的靠输入关键词筛 */
        const val BROWSE_LIMIT = 80
        val CommonFoodOrder = listOf("米饭", "鸡蛋", "鸡胸肉", "西兰花", "玉米", "香蕉", "豆腐", "牛奶")
    }
}

internal fun FoodEntity.toHit() = FoodHit(
    key = "room:$id",
    id = id,
    name = name,
    category = category,
    kcalPer100g = kcalPer100g,
    proteinPer100g = proteinPer100g,
    carbPer100g = carbPer100g,
    fatPer100g = fatPer100g,
    isCustom = isCustom
)

internal fun NutritionEntry.toHit() = FoodHit(
    key = booheeCode?.let { "boohee:$it" } ?: "lib:$name",
    name = name,
    category = category,
    kcalPer100g = kcalPer100g,
    proteinPer100g = proteinPer100g,
    carbPer100g = carbPer100g,
    fatPer100g = fatPer100g,
    fromLibrary = true,
    source = source,
    servingGrams = servingGrams,
    servingLabel = servingLabel,
    booheeCode = booheeCode
)
