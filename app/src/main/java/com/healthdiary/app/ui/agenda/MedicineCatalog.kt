package com.healthdiary.app.ui.agenda

internal data class MedicineInformation(
    val name: String,
    val description: String,
    val source: String,
    val referencePack: MedicineReferencePack? = null,
    val clinicalReference: MedicineClinicalReference? = null,
    val commonName: String = "",
    val aliases: List<String> = emptyList(),
    val recordingOnly: Boolean = false
) {
    val displayName: String get() = if (commonName.isEmpty()) name else "$name（$commonName）"
    fun matches(query: String): Boolean = (listOf(name, commonName, displayName, referencePack?.label.orEmpty()) + aliases)
        .any { it.contains(query, ignoreCase = true) }
}

internal data class MedicineReferencePack(val label: String, val strength: String, val note: String)
internal data class MedicineClinicalReference(val label: String, val url: String)

private const val SKIN_HOSPITAL = "中国医学科学院皮肤病医院"
private const val SKIN_PREPARATIONS = "https://ybj.jiangsu.gov.cn/module/download/downfile.jsp?classid=0&filename=be961d5c0c4b4bf0a3cf44e3fde9d9ef.pdf"
private const val ORAL = "口服，按本品说明书或处方记录用量与频次。"
private const val TOPICAL = "皮肤外用，按随药标签或处方记录部位与频次。"
private const val INFUSION = "医院输液记录，实际用量和时间按输液单填写。"
private const val INFUSION_PACKAGES = "https://ybj.fj.gov.cn/ztzl/yxcg/ggtz/202405/P020240521627614665700.pdf"
private val coldReference = MedicineClinicalReference("北京协和医院 · 感冒及复方药成分",
    "https://ims.pumch.cn/detail/29944.html")
private val fluidReference = MedicineClinicalReference("协和医学杂志 · 常见晶体液",
    "https://xhyxzz.pumch.cn/cn/article/id/0618185a-44d4-40e8-ad8a-8dc3630d3c4b")
private val topicalReference = MedicineClinicalReference("北京协和医院 · 皮肤外用药",
    "https://www.pumch.cn/detail/42065.html")
private val feverReference = MedicineClinicalReference("北京协和医院 · 居家用药",
    "https://www.pumch.cn/detail/29647.html")
private val diabetesReference = MedicineClinicalReference("北京协和医院 · 降糖药用药注意",
    "https://www.pumch.cn/department_ims/doctor/detail/12471.html")

internal val medicinePresets = linkedMapOf(
    "感冒咳嗽" to listOf(
        MedicineInformation("板蓝根颗粒", "以板蓝根为主要成分的口服颗粒剂。",
            "https://www.999.com.cn/ProductIntro3/2023-12-15/496280.html",
            MedicineReferencePack("华润三九", "颗粒剂，10 g/袋，20 袋/包", "冲服，按实际药盒说明填写。"),
            commonName = "板蓝根", aliases = listOf("板蓝根冲剂")),
        MedicineInformation("感冒灵颗粒", "含对乙酰氨基酚、咖啡因及马来酸氯苯那敏等成分的复方感冒药。",
            "https://ybj.hanzhong.gov.cn/hzsylbzj/qsdt/202610/f22ede36fcd34481b84e16dde44c0e9a.shtml",
            MedicineReferencePack("华润三九", "颗粒剂，10 g/袋，9 袋/盒", "冲服。核对其他感冒药和退热药，避免重复使用对乙酰氨基酚。"),
            coldReference, commonName = "999感冒灵"),
        MedicineInformation("感冒清热颗粒", "口服中成药，具体适用情况见药品说明书。",
            "https://ybj.hubei.gov.cn/zfxxgk/zc/qtzdgkwj/gkwj/202605/P020260501274612314945.pdf",
            MedicineReferencePack("北京同仁堂", "颗粒剂，6 g/袋（无蔗糖），10 袋/盒", "冲服，按实际药盒说明填写。"),
            MedicineClinicalReference("北京协和医院 · 感冒用药", "https://www.pumch.cn/detail/24114.html"),
            commonName = "同仁堂感冒清热颗粒"),
        MedicineInformation("右美沙芬聚苯乙烯磺酸盐缓释混悬液", "止咳制剂，相关用药注意见协和医院的诊疗资料。",
            "https://dailymed.nlm.nih.gov/dailymed/drugInfo.cfm?setid=234e6a2c-a280-4a39-8777-9316e9d681fb",
            MedicineReferencePack("Delsym 12 Hour", "每 5 mL 相当于氢溴酸右美沙芬 30 mg", "口服，使用前摇匀。用量和频次按手中药盒填写。"),
            coldReference, commonName = "右美沙芬"),
        MedicineInformation("愈创甘油醚缓释片", "祛痰成分，可帮助稀释痰液，使痰更容易咳出。",
            "https://dailymed.nlm.nih.gov/dailymed/drugInfo.cfm?setid=dd379cdd-90ab-42e0-ad89-f50d3220f611",
            MedicineReferencePack("Mucinex", "缓释片，600 mg/片", "口服，整片吞服。"), coldReference, commonName = "愈创甘油醚"),
        MedicineInformation("氢溴酸右美沙芬愈创甘油醚缓释片", "含止咳和祛痰成分的复方药。具体成分和含量以手里的药盒为准。",
            "https://dailymed.nlm.nih.gov/dailymed/fda/fdaDrugXsl.cfm?setid=70987d06-d206-445f-bd0d-5e1345b8465c",
            MedicineReferencePack("Mucinex DM", "缓释片，每片含氢溴酸右美沙芬 30 mg、愈创甘油醚 600 mg", "口服，整片吞服。"),
            coldReference, commonName = "Mucinex DM", aliases = listOf("右美沙芬／愈创甘油醚"))
    ),
    "发热止痛" to listOf(
        MedicineInformation("对乙酰氨基酚片", "用于缓解疼痛和发热，也是部分复方感冒药的成分。",
            "https://www.tylenol.com/products/headache-pain-relief/tylenol-extra-strength-caplets",
            MedicineReferencePack("Tylenol Extra Strength", "片剂，500 mg/片", "口服。避免和其他含对乙酰氨基酚的药重复使用。"),
            feverReference, commonName = "扑热息痛", aliases = listOf("对乙酰氨基酚")),
        MedicineInformation("布洛芬缓释胶囊", "非甾体抗炎药，可缓解疼痛、炎症和发热。",
            "https://www.jining.gov.cn/art/2024/5/21/art_93211_2803357.html",
            MedicineReferencePack("芬必得", "缓释胶囊，0.3 g/粒，20 粒/盒", "口服缓释胶囊，用量和频次按手中药盒填写。"),
            feverReference, commonName = "芬必得", aliases = listOf("布洛芬"))
    ),
    "高血压" to listOf(
        MedicineInformation("苯磺酸氨氯地平片", "钙通道阻滞剂，用于治疗高血压，也可用于心绞痛。",
            "https://www.nhsa.gov.cn/attach/Ypsn2025/YPSW202500316/YPSW202500316.pdf",
            MedicineReferencePack("络活喜", "苯磺酸氨氯地平片，5 mg/片，7 片/盒", ORAL),
            commonName = "络活喜", aliases = listOf("氨氯地平")),
        MedicineInformation("氯沙坦钾片", "血管紧张素受体阻滞剂，常用于治疗高血压。",
            "https://www.changshu.gov.cn/zgcs/c108192/201509/e657d8bf6df743dc8d7459b0da440fbd.shtml",
            MedicineReferencePack("科素亚", "氯沙坦钾片，50 mg/片，7 片/盒", ORAL),
            commonName = "科素亚", aliases = listOf("氯沙坦"))
    ),
    "糖尿病" to listOf(
        MedicineInformation("盐酸二甲双胍片", "用于管理 2 型糖尿病的血糖，常见剂型包括普通片和缓释片。",
            "https://www.ahjinzhai.gov.cn/content/article/38214394",
            MedicineReferencePack("格华止", "盐酸二甲双胍片，0.5 g/片，20 片/盒", "普通片，随餐口服。用量和频次按处方填写。"),
            diabetesReference, commonName = "格华止", aliases = listOf("二甲双胍")),
        MedicineInformation("格列齐特缓释片", "用于治疗 2 型糖尿病的降糖药。",
            "https://ylbz.tj.gov.cn/YBJSY/gabsycs/tzgggh/202412/W020241217555076485828.pdf",
            MedicineReferencePack("达美康", "格列齐特缓释片，60 mg/片，30 片/盒", ORAL),
            diabetesReference, commonName = "达美康", aliases = listOf("格列齐特")),
        MedicineInformation("甘精胰岛素注射液（笔芯）", "长效基础胰岛素。参考包装为来得时笔芯。",
            "https://ylbz.tj.gov.cn/xwzx/tzgg/202204/W020220429560640886554.pdf",
            MedicineReferencePack("来得时", "笔芯，3 mL：300 单位，1 支/盒", "皮下注射。每次实际注射单位和时间按处方填写。"),
            MedicineClinicalReference("北京协和医院 · 胰岛素用药注意", "https://www.pumch.cn/detail/11913.html"),
            commonName = "来得时")
    ),
    "外用药膏" to listOf(
        MedicineInformation("尿囊素软膏", "含尿囊素的皮肤外用制剂，常见用途是保护皮肤、缓解干燥皲裂。复方制剂请按包装核对成分。",
            "https://dailymed.nlm.nih.gov/dailymed/lookup.cfm?setid=dc02033f-8116-1710-e053-2995a90aff69&version=6",
            MedicineReferencePack("The Honest Company（美国版）", "软膏剂，0.5%（141 g/支）", "皮肤外用，避开眼睛。"),
            commonName = "尿囊素膏"),
        MedicineInformation("尿囊素乳膏", "含尿囊素的外用乳膏。该规格来自中国医学科学院皮肤病医院的院内制剂。",
            SKIN_PREPARATIONS, MedicineReferencePack(SKIN_HOSPITAL, "乳膏剂，0.3%（40 g/支）", TOPICAL)),
        MedicineInformation("维A酸维生素E乳膏", "含维A酸和维生素 E 的外用复方乳膏。参考制剂批准文号为苏药制字 H04001054。",
            SKIN_PREPARATIONS, MedicineReferencePack(SKIN_HOSPITAL, "乳膏剂，0.05%（40 g/支）", TOPICAL)),
        MedicineInformation("氢化可的松乳膏", "外用糖皮质激素，可用于缓解部分皮肤炎症和瘙痒。",
            "https://dailymed.nlm.nih.gov/dailymed/fda/fdaDrugXsl.cfm?setid=1a841bf0-9d7b-4566-b442-aa9bcc827846",
            MedicineReferencePack("Cortizone-10 Soothing Aloe", "乳膏剂，1%（28 g/支）", TOPICAL), topicalReference,
            commonName = "氢化可的松霜"),
        MedicineInformation("氢化可的松软膏", "外用糖皮质激素软膏，可用于缓解部分皮肤炎症和瘙痒。",
            "https://www.dailymed.nlm.nih.gov/dailymed/getFile.cfm?setid=118e55e7-241f-44c4-959e-09bf6221bd77&type=pdf",
            MedicineReferencePack("Cortizone-10 Water Resistant", "软膏剂，1%（28 g/支）", TOPICAL),
            commonName = "Cortizone-10 Water Resistant")
    ),
    "过敏" to listOf(
        MedicineInformation("盐酸西替利嗪片", "抗组胺药，用于缓解一些过敏症状，例如过敏性鼻炎。",
            "https://ylbzj.zhoukou.gov.cn/sitesources/ybj/page_pc/ztzl/kqzzylfwsfhhcjgzxzlzq/gsgg/articlee037f3aea3be4f96952a2806aa0edc08.html",
            MedicineReferencePack("仙特明", "盐酸西替利嗪片，10 mg/片，10 片/盒", ORAL),
            MedicineClinicalReference("北京协和医院 · 花粉过敏", "https://www.pumch.cn/xhxy/new_health_science/detail/28335.html"),
            commonName = "仙特明", aliases = listOf("西替利嗪"))
    ),
    "输液记录" to listOf(
        MedicineInformation("氯化钠注射液", "0.9% 氯化钠溶液，通常称为生理盐水。",
            INFUSION_PACKAGES, MedicineReferencePack("贵州科伦", "0.9%，250 mL：2.25 g/袋", INFUSION),
            fluidReference, commonName = "生理盐水", recordingOnly = true),
        MedicineInformation("葡萄糖注射液", "含葡萄糖的静脉输液制剂，有多种浓度。",
            "https://www.qingdao.gov.cn/ywdt/zwzl/ggqsydwgk/wsjk_208049/yy/qdsjjzx/zzbs/jg/202604/t20260420_10568977.shtml",
            MedicineReferencePack("青岛市急救中心公示规格", "5%，250 mL：12.5 g/瓶", INFUSION),
            commonName = "葡萄糖液", recordingOnly = true),
        MedicineInformation("葡萄糖氯化钠注射液", "同时含葡萄糖和氯化钠的输液制剂。",
            INFUSION_PACKAGES, MedicineReferencePack("贵州科伦", "250 mL：葡萄糖 12.5 g、氯化钠 2.25 g/袋", INFUSION),
            commonName = "葡萄糖盐水", aliases = listOf("糖盐水"), recordingOnly = true),
        MedicineInformation("乳酸钠林格注射液", "一种含乳酸盐的平衡晶体液，俗称乳酸林格液。",
            "https://www.yantai.gov.cn/art/2025/3/11/art_68171_3242079.html",
            MedicineReferencePack("石家庄四药", "500 mL/瓶", INFUSION),
            fluidReference, commonName = "乳酸林格液", recordingOnly = true)
    )
)

private val legacyInformation = listOf(
    MedicineInformation("胰岛素", "用于管理糖尿病血糖。记录时请填写具体药名、剂型和规格。",
        "https://www.pumch.cn/detail/11913.html"),
    MedicineInformation("维A酸乳膏", "含维A酸的外用药，常用于痤疮。各产品浓度可能不同。",
        "https://dailymed.nlm.nih.gov/dailymed/getFile.cfm?setid=2b0c8ee4-83a5-48f1-809a-9716131f7290"),
    MedicineInformation("维生素E乳膏", "含维生素 E 的外用乳膏，常用于滋润和保护干燥皮肤。",
        "https://ahmu-derm.ahmu.edu.cn/2024/0918/c9823a162540/page.htm")
)
private val informationByName = (medicinePresets.values.flatten() + legacyInformation).flatMap { information ->
    (listOf(information.name, information.commonName, information.displayName) + information.aliases)
        .filter(String::isNotBlank).map { it.lowercase() to information }
}.toMap()

internal fun medicineInformation(name: String): MedicineInformation? {
    val normalized = name.trim().replace('Ａ', 'A').replace('ａ', 'a')
        .replace('Ｅ', 'E').replace('ｅ', 'e').lowercase()
    return informationByName[if (normalized == "维a酸") "维a酸乳膏" else normalized]
}
