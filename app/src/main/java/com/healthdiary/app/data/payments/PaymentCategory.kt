package com.healthdiary.app.data.payments

private val paymentCategories = mapOf(
    "饮品" to "农夫山泉|送水到府|瓶装水|桶装水|饮用水|矿泉水|纯净水|奶茶|咖啡|果汁|可乐|饮料|瑞幸|星巴克|喜茶|霸王茶姬|蜜雪冰城|茶百道|古茗|沪上阿姨|奈雪|一点点|库迪|茶饮",
    "正餐" to "餐厅|餐饮|食堂|盒饭|便当|盖饭|炒饭|面馆|汉堡|披萨|炸鸡|麻辣烫|火锅|烧烤|肯德基|麦当劳|必胜客|沙县|拉面|米线|米粉|饺子|包子|快餐|小吃|外卖|美食",
    "零食" to "零食|薯片|饼干|巧克力|糖果|瓜子|坚果|牛肉干|赵一鸣|零食很忙|好想来|良品铺子|三只松鼠|来伊份|好利来|面包|蛋糕|甜品|烘焙",
    "买菜" to "菜市场|生鲜|蔬菜|水果|买菜|豆腐|鸡蛋|猪肉|盒马|叮咚|朴朴|百果园",
    "日用" to "日用品|纸巾|抽纸|卷纸|牙刷|牙膏|洗衣液|洗洁精|垃圾袋|海绵擦|百货|超市|便利店|全家|罗森|7-11|美宜佳",
    "交通" to "地铁|公交|网约车|打车|出租车|滴滴出行|滴滴|高德打车|停车费|高速通行|高铁票|火车票|12306|加油|充电桩|单车",
    "出游" to "机票|景区门票|旅行社|景点|门票|游乐",
    "住宿" to "酒店|旅馆|民宿|宾馆|客栈",
    "住房" to "房租|租金|物业费|房贷",
    "水电" to "自来水费|水费缴纳|电费|燃气费|水电煤",
    "通信" to "手机话费|话费充值|宽带费|流量充值|充值缴费",
    "学习" to "教材|课本|考试报名|课程费|培训费|文具|书店|教育",
    "药物" to "药房|药店|药品|布洛芬|感冒药",
    "医疗" to "医院|诊所|挂号费|医疗费|体检|医疗健康",
    "运动" to "健身房|健身器材|哑铃|瑜伽垫|运动器材|运动户外",
    "服饰" to "服饰|女装|男装|羽绒服|运动鞋|球鞋|T恤|牛仔裤|优衣库",
    "美妆" to "化妆品|护肤|口红|面膜|粉底|眼影|美容|美发",
    "娱乐" to "电影票|演唱会|游乐场|KTV|影院|文化休闲",
    "游戏" to "游戏充值|游戏点券|游戏道具|Steam|任天堂|PlayStation",
    "宠物" to "宠物|猫粮|狗粮|猫砂",
    "AI工具" to "ChatGPT|Claude Pro|Gemini Advanced|AI订阅",
    "会员订阅" to "会员续费|会员订阅|会员月卡|会员年卡|视频会员",
    "购物" to "充电器|数据线|手机壳|散热器|置物架|体脂秤|数码电器"
).mapValues { (_, terms) -> Regex(terms, RegexOption.IGNORE_CASE) }

private val incomeCategories = mapOf(
    "工资" to "工资|薪资|薪水|代发工资|薪酬|月薪|发薪",
    "奖金" to "奖金|年终奖|绩效|提成|津贴",
    "兼职" to "兼职|稿费|外快|劳务|副业|佣金",
    "补贴" to "补贴|补助|奖学金|助学金|餐补|交通补|房补",
    "红包" to "红包|压岁钱|礼金|祝福",
    "报销" to "报销|差旅报销|费用报销",
    "理财" to "理财|余额宝|零钱通|利息|收益|股息|基金|分红"
).mapValues { (_, terms) -> Regex(terms, RegexOption.IGNORE_CASE) }

internal fun suggestedPaymentCategory(page: PaymentPage, isIncome: Boolean = page.isIncome): String? {
    val map = if (isIncome) incomeCategories else paymentCategories
    for (text in listOfNotNull(page.description, page.merchant, page.categoryHint)) {
        val matches = map.filterValues { it.containsMatchIn(text) }.keys
        if (matches.isNotEmpty()) return matches.singleOrNull()
    }
    return null
}
