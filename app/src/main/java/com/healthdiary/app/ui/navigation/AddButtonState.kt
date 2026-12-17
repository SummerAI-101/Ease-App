package com.healthdiary.app.ui.navigation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 底部导航中间那个「+」是不是**展开状态**（图标已经转成 ×）。
 *
 * ## 为什么状态放在导航层
 *
 * 同一个加号要驱动三个页面里三套完全不同的面板（首页「记一笔」/ 饮食「添加食物」/
 * 运动「添加运动」），而那些面板各有各的开关变量（`quickAddOpen` / `addSheetMeal` /
 * `showAddDialog`）。让它们各自 remember 一份「加号转没转」是必然对不齐的——
 * 之前就是这个毛病：只有首页分支碰了加号的状态，饮食和运动点上去图标纹丝不动。
 *
 * 所以这里只有**一份**状态，和 [QuickAddContext] / `DietNavigation` / `ExerciseNavigation`
 * 同一类「导航层的共享状态」，同样用 `object + MutableStateFlow` 而不是 ViewModel：
 * 它不属于任何一页的数据。
 *
 * ## 约定：谁开面板谁置位，谁关面板谁复位
 *
 * - **点加号** → [toggle]：立刻翻转。**不等面板打开**——图标要跟着手指动，
 *   而不是等弹层滑上来才转（需求二.3）
 * - **面板自己关闭**（点面板外 / 下滑 / 点右上角 × / 系统返回 / 保存成功）→
 *   那条路径负责 [set] `false`。这几条关闭路径在 `AppBottomSheet` 上汇成同一个
 *   `onDismiss`，所以每个页面只要接住它就够了
 * - **切换底部 Tab** → 由 `HealthDiaryRoot` 统一复位，免得把上一页的面板状态带到下一页
 *
 * ⚠️ **别在页面里再存一份布尔量**「加号开着吗」——那份副本一定会和这里分叉。
 * 页面只做「跟随」：读 [open]，为真就开面板、为假就关。
 */
object AddButtonState {

    private val _open = MutableStateFlow(false)

    /** true = 加号已展开（图标是 ×），此时再点一下应该**关闭**当前面板而不是再开一个 */
    val open: StateFlow<Boolean> = _open.asStateFlow()

    fun set(open: Boolean) {
        _open.value = open
    }

    /**
     * 点一下加号：已展开就收起、未展开就展开。返回翻转**之后**的状态。
     *
     * 返回值给调用方分派用：true 才去开面板，false 说明这是一次「关闭」请求。
     */
    fun toggle(): Boolean {
        val next = !_open.value
        _open.value = next
        return next
    }
}
