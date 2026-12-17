package com.healthdiary.app.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 喝水页的「饮品快捷记录」槽位配置（**配置表，不是记录表**）。
 *
 * 配置数量可扩展，sortOrder 保存用户顺序；清空就是删掉那一行。
 * `slot` 上带唯一索引，配合 `@Insert(onConflict = REPLACE)`，
 * 即使备份里带进来两条同槽数据也不会出现两个卡片。
 */
@Entity(
    tableName = "drink_shortcut",
    indices = [Index(value = ["slot"], unique = true)]
)
data class DrinkShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val slot: Int,                     // 稳定标识，新增时递增；排序不改变它
    val name: String,                  // 水 / 咖啡 / 奶茶
    val volumeMl: Int,                 // 该槽位的默认份量，点一下就是记这么多
    val caffeineMg: Int = 0,           // 该份量含多少咖啡因，0 = 未填写或不含
    val sortOrder: Int = 0,
    val isPreset: Boolean = false,     // 预置槽位（只能改，不能删成空）
    val createdAt: Long = 0L
)

/**
 * 预置的快捷槽位。
 *
 * **迁移、新建库补种、备份兜底三处都从这里取**——分头手抄迟早走样，
 * 而且走样了不报错，只会默默少几个槽位（同 `defaultExpenseCategories()` 的教训）。
 */
const val DefaultDrinkShortcutName = "农夫山泉"

fun defaultDrinkShortcuts(): List<DrinkShortcutEntity> = listOf(
    DrinkShortcutEntity(slot = 1, name = DefaultDrinkShortcutName, volumeMl = 250, isPreset = true)
)

/** 兼容旧备份中默认瓶装水的名称，自建的「水」槽位保留原名。 */
internal fun DrinkShortcutEntity.withCurrentPresetName(): DrinkShortcutEntity =
    if (slot == 1 && isPreset && name == "水") copy(name = DefaultDrinkShortcutName) else this
