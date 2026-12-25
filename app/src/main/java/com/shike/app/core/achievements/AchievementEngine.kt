package com.shike.app.core.achievements

import com.shike.app.core.calendar.SolarTermCalendar
import com.shike.app.core.database.journal.AchievementEntity
import com.shike.app.core.database.journal.AchievementMemoryEntity
import com.shike.app.core.database.journal.ClipStatus
import com.shike.app.core.database.journal.EntryType
import com.shike.app.core.database.journal.LifeStageEntity
import com.shike.app.core.database.journal.MomentWithDetails
import com.shike.app.core.database.journal.MoodType
import com.shike.app.core.database.journal.PlaceVisitEntity
import com.shike.app.core.database.journal.TagEntity
import com.shike.app.core.database.journal.TrackSessionEntity
import com.shike.app.core.database.journal.UnlockedSystemAchievementEntity
import com.shike.app.core.database.journal.UserProfileEntity
import com.shike.app.core.location.DeviceLocationProvider
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class AchievementCategory(val label: String) {
    TIERED("进阶"),
    LIFE("经历"),
    GROWTH("成长"),
    MILESTONE("成绩"),
    HISTORY("历史"),
    PHILOSOPHY("哲学"),
    HIDDEN("隐藏"),
}

enum class AchievementRarity(val label: String) {
    COMMON("素印"),
    RARE("琥珀"),
    EPIC("鎏金"),
    HIDDEN("秘藏"),
}

enum class AchievementTriggerMode(val label: String) {
    AUTO("自动感应"),
    TIERED("阶梯积累"),
    ATTESTABLE("人生印证"),
}

data class AchievementTier(
    val level: Int,
    val title: String,
    val gradeLabel: String, // 素印 | 青铜 | 琥珀 | 鎏金 | 传世
    val target: Int,
)

data class AchievementDefinition(
    val code: String,
    val title: String,
    val description: String,
    val poeticQuote: String = "",
    val category: AchievementCategory,
    val triggerMode: AchievementTriggerMode = AchievementTriggerMode.AUTO,
    val hiddenHint: String = "",
    val isHidden: Boolean = false,
    val rarity: AchievementRarity = AchievementRarity.COMMON,
    val target: Int = 1,
    val unit: String = "",
    val iconKey: String = "STAR",
    val tiers: List<AchievementTier> = emptyList(),
    val resonanceKeywords: List<String> = emptyList(),
) {
    val isTiered: Boolean get() = tiers.isNotEmpty()
    val maxTier: Int get() = if (tiers.isEmpty()) 1 else tiers.size
}

data class EvaluatedAchievement(
    val def: AchievementDefinition,
    val current: Int,
    val currentTier: Int,          // 0 if locked, 1..maxTier if unlocked
    val nextTier: AchievementTier?, // null if maxed out or non-tiered unlocked
    val unlocked: Boolean,
    val unlockedAt: Long?,
    val attestationNote: String = "",
    val achievedDate: String? = null,
    val isManualAttested: Boolean = false,
    val memoryCount: Int = 0,
) {
    val displayTitle: String
        get() = if (def.isTiered && currentTier > 0) {
            def.tiers.getOrNull(currentTier - 1)?.title ?: def.title
        } else {
            def.title
        }

    val currentGradeLabel: String
        get() = if (def.isTiered) {
            if (currentTier > 0) def.tiers.getOrNull(currentTier - 1)?.gradeLabel ?: def.rarity.label
            else "未启"
        } else {
            def.rarity.label
        }

    val effectiveTarget: Int
        get() = when {
            def.isTiered -> nextTier?.target ?: def.tiers.last().target
            else -> def.target
        }

    val progressFraction: Float
        get() = when {
            def.isTiered && nextTier == null && unlocked -> 1f
            effectiveTarget <= 0 -> if (unlocked) 1f else 0f
            else -> (current.toFloat() / effectiveTarget.toFloat()).coerceIn(0f, 1f)
        }
}

data class AchievementContext(
    val moments: List<MomentWithDetails>,
    val tags: List<TagEntity>,
    val visits: List<PlaceVisitEntity>,
    val tracks: List<TrackSessionEntity>,
    val profile: UserProfileEntity?,
    val lifeStages: List<LifeStageEntity> = emptyList(),
    val customAchievements: List<AchievementEntity> = emptyList(),
    val memories: List<AchievementMemoryEntity> = emptyList(),
    val hasVaultSecret: Boolean = false,
    val today: LocalDate = LocalDate.now(),
    val zoneId: ZoneId = ZoneId.systemDefault(),
)

data class AchievementUnlockEvent(
    val definition: AchievementDefinition,
    val achievedTier: Int,
    val tierTitle: String,
    val isUpgrade: Boolean,
)

object AchievementCatalog {

    val all: List<AchievementDefinition> = listOf(
        // ====================================================================
        // 1. 阶梯进阶系列（9 枚可升级徽章，共 39 阶）
        // ====================================================================
        AchievementDefinition(
            code = "TIER_MOMENTS",
            title = "光阴成书",
            description = "累计写下碎片与剪藏，文字终成河流",
            poeticQuote = "每一笔当下，都是写给未来的回信。",
            category = AchievementCategory.TIERED,
            triggerMode = AchievementTriggerMode.TIERED,
            rarity = AchievementRarity.RARE,
            unit = "条",
            iconKey = "BOOK",
            tiers = listOf(
                AchievementTier(1, "初落墨", "素印", 1),
                AchievementTier(2, "十页光阴", "青铜", 10),
                AchievementTier(3, "半百札记", "琥珀", 50),
                AchievementTier(4, "卷帙初成", "鎏金", 200),
                AchievementTier(5, "个人史诗", "传世", 1000),
            ),
        ),
        AchievementDefinition(
            code = "TIER_DAYS",
            title = "岁月有痕",
            description = "在不同的日子里留下切片（无断签焦虑，只计总天数）",
            poeticQuote = "不必每天都精彩，只要一直真实地活着。",
            category = AchievementCategory.TIERED,
            triggerMode = AchievementTriggerMode.TIERED,
            rarity = AchievementRarity.RARE,
            unit = "天",
            iconKey = "CALENDAR",
            tiers = listOf(
                AchievementTier(1, "七日见己", "素印", 7),
                AchievementTier(2, "满月微光", "青铜", 30),
                AchievementTier(3, "百日沉淀", "琥珀", 100),
                AchievementTier(4, "四季轮回", "鎏金", 365),
                AchievementTier(5, "千日长伴", "传世", 1000),
            ),
        ),
        AchievementDefinition(
            code = "TIER_WORDS",
            title = "字里乾坤",
            description = "累计记录的正文字数（含追记与感悟）",
            poeticQuote = "语言所及之处，混沌便有了形状。",
            category = AchievementCategory.TIERED,
            triggerMode = AchievementTriggerMode.TIERED,
            rarity = AchievementRarity.RARE,
            unit = "字",
            iconKey = "PEN",
            tiers = listOf(
                AchievementTier(1, "尺素短笺", "素印", 1_000),
                AchievementTier(2, "万言手记", "青铜", 10_000),
                AchievementTier(3, "半部心史", "琥珀", 50_000),
                AchievementTier(4, "著作等身", "鎏金", 100_000),
            ),
        ),
        AchievementDefinition(
            code = "TIER_PHOTOS",
            title = "人间拾影",
            description = "累计定格在拾刻里的照片瞬间",
            poeticQuote = "光影会褪色，但按下快门时的心境不会。",
            category = AchievementCategory.TIERED,
            triggerMode = AchievementTriggerMode.TIERED,
            rarity = AchievementRarity.COMMON,
            unit = "张",
            iconKey = "CAMERA",
            tiers = listOf(
                AchievementTier(1, "拾光成册", "素印", 10),
                AchievementTier(2, "胶片诗人", "青铜", 50),
                AchievementTier(3, "光影档案", "琥珀", 200),
                AchievementTier(4, "视觉编年", "鎏金", 1000),
            ),
        ),
        AchievementDefinition(
            code = "TIER_CITIES",
            title = "山河入怀",
            description = "合并过往人生足迹与本机定位，累计点亮城市",
            poeticQuote = "世界是一本书，你正用脚步一页页翻阅。",
            category = AchievementCategory.TIERED,
            triggerMode = AchievementTriggerMode.TIERED,
            rarity = AchievementRarity.EPIC,
            unit = "城",
            iconKey = "GLOBE",
            tiers = listOf(
                AchievementTier(1, "初出远门", "素印", 3),
                AchievementTier(2, "行万里路", "青铜", 10),
                AchievementTier(3, "九州行者", "琥珀", 25),
                AchievementTier(4, "山河故人", "鎏金", 50),
                AchievementTier(5, "世界公民", "传世", 100),
            ),
        ),
        AchievementDefinition(
            code = "TIER_WALK_DISTANCE",
            title = "丈量大地",
            description = "累计漫步轨迹总里程（以双脚感受城市肌理）",
            poeticQuote = "所有真正伟大的念头，都是在散步时诞生的。",
            category = AchievementCategory.TIERED,
            triggerMode = AchievementTriggerMode.TIERED,
            rarity = AchievementRarity.RARE,
            unit = "米",
            iconKey = "WALK",
            tiers = listOf(
                AchievementTier(1, "迈步丈量", "素印", 1_000),
                AchievementTier(2, "城市漫游", "青铜", 10_000),
                AchievementTier(3, "隐形马拉松", "琥珀", 42_195),
                AchievementTier(4, "百里行脚", "鎏金", 100_000),
                AchievementTier(5, "长风远行", "传世", 500_000),
            ),
        ),
        AchievementDefinition(
            code = "TIER_SOLAR_TERMS",
            title = "节气集邮",
            description = "在二十四节气当天落笔，集齐东方时间刻度",
            poeticQuote = "立春至大寒，天地有信，你亦有痕。",
            category = AchievementCategory.TIERED,
            triggerMode = AchievementTriggerMode.TIERED,
            rarity = AchievementRarity.EPIC,
            unit = "节气",
            iconKey = "LEAF",
            tiers = listOf(
                AchievementTier(1, "四时初候", "素印", 4),
                AchievementTier(2, "半岁流光", "青铜", 12),
                AchievementTier(3, "二十四番花信", "鎏金", 24),
            ),
        ),
        AchievementDefinition(
            code = "TIER_LIFE_DAYS",
            title = "来到人间",
            description = "依据档案出生日期计算你在这个世界走过的天数",
            poeticQuote = "一万天听起来很长，其实不过二十七年又四个月。",
            category = AchievementCategory.TIERED,
            triggerMode = AchievementTriggerMode.TIERED,
            rarity = AchievementRarity.EPIC,
            unit = "天",
            iconKey = "HOURGLASS",
            tiers = listOf(
                AchievementTier(1, "五千日晨昏", "素印", 5_000),
                AchievementTier(2, "八千日少年", "青铜", 8_000),
                AchievementTier(3, "万日人间", "琥珀", 10_000),
                AchievementTier(4, "一万二千日", "鎏金", 12_000),
                AchievementTier(5, "两万日春秋", "传世", 20_000),
            ),
        ),
        AchievementDefinition(
            code = "TIER_TAG_FOCUS",
            title = "思维织网",
            description = "在同一 #标签 下长期深耕，让零散念头长成体系",
            poeticQuote = "持续凝视同一件事物，它会向你揭示秘密。",
            category = AchievementCategory.TIERED,
            triggerMode = AchievementTriggerMode.TIERED,
            rarity = AchievementRarity.COMMON,
            unit = "条",
            iconKey = "TAG",
            tiers = listOf(
                AchievementTier(1, "初成脉络", "素印", 5),
                AchievementTier(2, "主题深耕", "青铜", 15),
                AchievementTier(3, "自成一派", "琥珀", 50),
                AchievementTier(4, "思想灯塔", "鎏金", 120),
            ),
        ),
        AchievementDefinition(
            code = "TIER_CLIPS_DIGESTED",
            title = "博物藏家",
            description = "在灵感剪藏中保存并沉淀外部世界的触动",
            poeticQuote = "收藏不是终点，消化为自己的血肉才是。",
            category = AchievementCategory.TIERED,
            triggerMode = AchievementTriggerMode.TIERED,
            rarity = AchievementRarity.COMMON,
            unit = "条",
            iconKey = "BOOKMARK",
            tiers = listOf(
                AchievementTier(1, "灵感初拾", "素印", 5),
                AchievementTier(2, "剪影成册", "青铜", 20),
                AchievementTier(3, "博采众长", "琥珀", 80),
                AchievementTier(4, "私人图书馆", "鎏金", 200),
            ),
        ),

        // ====================================================================
        // 2. 现实生活经历（12 枚：自动时空 + 语境轻感应 + 人生图鉴印证）
        // ====================================================================
        AchievementDefinition(
            code = "FIRST_LOCATION",
            title = "足下生根",
            description = "通过本机定位记下第 1 处真实坐标足迹",
            poeticQuote = "此刻我在这里，经纬为证。",
            category = AchievementCategory.LIFE,
            triggerMode = AchievementTriggerMode.AUTO,
            rarity = AchievementRarity.COMMON,
            target = 1,
            iconKey = "PIN",
        ),
        AchievementDefinition(
            code = "CLIP_THREE_PLATFORMS",
            title = "跨界漫游",
            description = "从 3 个及以上不同平台收进灵感剪藏",
            poeticQuote = "灵感从不拘泥于某一个角落。",
            category = AchievementCategory.LIFE,
            triggerMode = AchievementTriggerMode.AUTO,
            rarity = AchievementRarity.RARE,
            target = 3,
            iconKey = "COMPASS",
        ),
        AchievementDefinition(
            code = "LIFE_FOUR_SEASONS",
            title = "四季同框",
            description = "在春、夏、秋、冬四个季节里都定格过照片",
            poeticQuote = "春风、夏雨、秋叶、冬雪，你都没有缺席。",
            category = AchievementCategory.LIFE,
            triggerMode = AchievementTriggerMode.AUTO,
            rarity = AchievementRarity.RARE,
            target = 4,
            unit = "季",
            iconKey = "FLOWER",
        ),
        AchievementDefinition(
            code = "LIFE_DAWN_PHOTO",
            title = "拂晓见日",
            description = "在清晨 04:30 – 06:59 拍下并记录一帧画面",
            poeticQuote = "见过天色破晓的人，心里总会多一束光。",
            category = AchievementCategory.LIFE,
            triggerMode = AchievementTriggerMode.AUTO,
            rarity = AchievementRarity.RARE,
            target = 1,
            iconKey = "SUN",
        ),
        AchievementDefinition(
            code = "LIFE_AWAY_FROM_HOME",
            title = "离乡行客",
            description = "常居城市与家乡不同，并在异乡写下自己的日常",
            poeticQuote = "故乡安置童年，远方安置长大后的自己。",
            category = AchievementCategory.LIFE,
            triggerMode = AchievementTriggerMode.AUTO,
            rarity = AchievementRarity.COMMON,
            target = 1,
            iconKey = "TRAIN",
        ),
        AchievementDefinition(
            code = "LIFE_HOMECOMING",
            title = "倦鸟归巢",
            description = "定位回到档案中设定的家乡城市并留下记录",
            poeticQuote = "走过再多山海，回到熟悉的口音里依然松弛。",
            category = AchievementCategory.LIFE,
            triggerMode = AchievementTriggerMode.AUTO,
            rarity = AchievementRarity.RARE,
            target = 1,
            iconKey = "HOME",
        ),
        AchievementDefinition(
            code = "LIFE_REVISIT_CITY",
            title = "久别重逢",
            description = "时隔 90 天以上再次定位到同一座非当前常居城市",
            poeticQuote = "城市还是那座城市，只是重访的你已经不同。",
            category = AchievementCategory.LIFE,
            triggerMode = AchievementTriggerMode.AUTO,
            rarity = AchievementRarity.EPIC,
            target = 1,
            iconKey = "COMPASS",
        ),
        AchievementDefinition(
            code = "LIFE_FAR_JOURNEY",
            title = "千里来信",
            description = "两个真实足迹坐标相距超过 500 公里",
            poeticQuote = "跨越山川湖海，去见一个更开阔的世界。",
            category = AchievementCategory.LIFE,
            triggerMode = AchievementTriggerMode.AUTO,
            rarity = AchievementRarity.RARE,
            target = 500,
            unit = "km",
            iconKey = "FLIGHT",
        ),
        AchievementDefinition(
            code = "LIFE_SOLO_TRAVEL",
            title = "独自启程",
            description = "完成一次真正属于自己的独自旅行或独自远行",
            poeticQuote = "一个人看过的风景，会成为骨子里的底气。",
            category = AchievementCategory.LIFE,
            triggerMode = AchievementTriggerMode.ATTESTABLE,
            rarity = AchievementRarity.RARE,
            iconKey = "FLIGHT",
            resonanceKeywords = listOf("独自旅行", "一个人去", "独旅", "独自出发", "一个人旅游", "独自看海"),
        ),
        AchievementDefinition(
            code = "LIFE_OWN_NEST",
            title = "一盏归灯",
            description = "第一次独自搬家、租房或亲手布置出一方属于自己的小窝",
            poeticQuote = "哪怕屋子不大，亮起灯的那一刻就有了归属。",
            category = AchievementCategory.LIFE,
            triggerMode = AchievementTriggerMode.ATTESTABLE,
            rarity = AchievementRarity.COMMON,
            iconKey = "HOME",
            resonanceKeywords = listOf("搬家", "独居", "新家", "布置房间", "租房", "自己的小窝"),
        ),
        AchievementDefinition(
            code = "LIFE_COOK_FEAST",
            title = "人间烟火",
            description = "认真为自己或珍视的人亲手做过一顿丰盛的饭菜",
            poeticQuote = "好好吃饭，是对生活最温柔的致敬。",
            category = AchievementCategory.LIFE,
            triggerMode = AchievementTriggerMode.ATTESTABLE,
            rarity = AchievementRarity.COMMON,
            iconKey = "RESTAURANT",
            resonanceKeywords = listOf("下厨", "做饭", "亲手做", "煲汤", "一桌菜", "夜宵"),
        ),
        AchievementDefinition(
            code = "LIFE_NATURE_AWE",
            title = "山海之约",
            description = "亲眼见证过震撼心魄的大海、雪山、沙漠、日出或星空",
            poeticQuote = "站在浩瀚自然面前，所有琐碎烦恼都会变小。",
            category = AchievementCategory.LIFE,
            triggerMode = AchievementTriggerMode.ATTESTABLE,
            rarity = AchievementRarity.RARE,
            iconKey = "MOUNTAIN",
            resonanceKeywords = listOf("大海", "看海", "雪山", "银河", "星空", "日出", "云海", "极光", "山顶"),
        ),
        AchievementDefinition(
            code = "LIFE_SOLO_CINEMA",
            title = "独行观影",
            description = "独自看一场电影、画展、话剧或现场演出，安然享受独处",
            poeticQuote = "一个人也能把一整场光影看得很圆满。",
            category = AchievementCategory.LIFE,
            triggerMode = AchievementTriggerMode.ATTESTABLE,
            rarity = AchievementRarity.COMMON,
            iconKey = "TICKET",
            resonanceKeywords = listOf("一个人看电影", "独自看电影", "演唱会", "音乐会", "看展", "话剧"),
        ),
        AchievementDefinition(
            code = "LIFE_NURTURE",
            title = "照料生灵",
            description = "用心养活过一株植物，或陪伴照料过一只小生命",
            poeticQuote = "当你开始对另一个生命负责，心也变得更柔软。",
            category = AchievementCategory.LIFE,
            triggerMode = AchievementTriggerMode.ATTESTABLE,
            rarity = AchievementRarity.COMMON,
            iconKey = "LEAF",
            resonanceKeywords = listOf("养猫", "养狗", "宠物", "开花", "绿植", "浇水", "发芽"),
        ),

        // ====================================================================
        // 3. 人生成长与蜕变（10 枚）
        // ====================================================================
        AchievementDefinition(
            code = "GROWTH_SHAKE_PAST",
            title = "与旧我握手",
            description = "给一条超过 30 天前的旧记录写下「回响 / 追记」",
            poeticQuote = "时间会替你回答当时无解的问题。",
            category = AchievementCategory.GROWTH,
            triggerMode = AchievementTriggerMode.AUTO,
            rarity = AchievementRarity.RARE,
            target = 1,
            iconKey = "HISTORY",
        ),
        AchievementDefinition(
            code = "GROWTH_YEAR_ECHO",
            title = "隔年回音",
            description = "给一条超过 180 天前的记录写下追记，跨越半年审视变迁",
            poeticQuote = "回头看，轻舟已过万重山。",
            category = AchievementCategory.GROWTH,
            triggerMode = AchievementTriggerMode.AUTO,
            rarity = AchievementRarity.EPIC,
            target = 1,
            iconKey = "SPARK",
        ),
        AchievementDefinition(
            code = "GROWTH_MOOD_PALETTE",
            title = "情绪调色盘",
            description = "在记录中坦诚标记过 5 种不同的心境，接纳喜怒哀乐",
            poeticQuote = "完整的人不是永远快乐，而是允许每种情绪流经自己。",
            category = AchievementCategory.GROWTH,
            triggerMode = AchievementTriggerMode.AUTO,
            rarity = AchievementRarity.RARE,
            target = 5,
            unit = "种",
            iconKey = "PALETTE",
        ),
        AchievementDefinition(
            code = "GROWTH_AFTER_STORM",
            title = "暗夜微光",
            description = "在记录过倦怠或惆怅之后，再次记下平静、微喜或释然",
            poeticQuote = "没有哪个低谷是永恒的，你又一次走了出来。",
            category = AchievementCategory.GROWTH,
            triggerMode = AchievementTriggerMode.AUTO,
            rarity = AchievementRarity.RARE,
            target = 1,
            iconKey = "SUN",
        ),
        AchievementDefinition(
            code = "GROWTH_BIRTHDAY_SERIES",
            title = "又长一岁",
            description = "在个人档案设定的生日当天写下一条记录（可跨年升级）",
            poeticQuote = "愿你每年今日，都比去年更舒展、更自由。",
            category = AchievementCategory.GROWTH,
            triggerMode = AchievementTriggerMode.TIERED,
            rarity = AchievementRarity.RARE,
            unit = "岁",
            iconKey = "CAKE",
            tiers = listOf(
                AchievementTier(1, "生辰初记", "素印", 1),
                AchievementTier(2, "三度生辰", "琥珀", 3),
                AchievementTier(3, "五载芳华", "鎏金", 5),
                AchievementTier(4, "十年如约", "传世", 10),
            ),
        ),
        AchievementDefinition(
            code = "GROWTH_FINANCIAL_INDEP",
            title = "羽翼初丰",
            description = "实现真正的经济独立，能凭自己的双手稳稳接住生活",
            poeticQuote = "独立不是孤立，而是拥有选择说“不”的底气。",
            category = AchievementCategory.GROWTH,
            triggerMode = AchievementTriggerMode.ATTESTABLE,
            rarity = AchievementRarity.EPIC,
            iconKey = "KEY",
            resonanceKeywords = listOf("经济独立", "第一笔工资", "发工资", "养活自己", "自给自足"),
        ),
        AchievementDefinition(
            code = "GROWTH_SAY_NO",
            title = "边界守护者",
            description = "坚定而体面地拒绝过一次内心不想迎合的请求",
            poeticQuote = "真正的成熟，是从不再讨好所有人开始的。",
            category = AchievementCategory.GROWTH,
            triggerMode = AchievementTriggerMode.ATTESTABLE,
            rarity = AchievementRarity.RARE,
            iconKey = "SHIELD",
            resonanceKeywords = listOf("拒绝", "设立边界", "不再讨好", "说不", "委屈自己"),
        ),
        AchievementDefinition(
            code = "GROWTH_WEATHER_STORM",
            title = "独自渡河",
            description = "独自扛过一场棘手的危机、生病或人生低谷并站稳脚跟",
            poeticQuote = "凡杀不死你的，终会沉淀为你沉默的力量。",
            category = AchievementCategory.GROWTH,
            triggerMode = AchievementTriggerMode.ATTESTABLE,
            rarity = AchievementRarity.EPIC,
            iconKey = "ANCHOR",
            resonanceKeywords = listOf("扛过来", "熬过去", "低谷", "一个人去医院", "最难的时候", "挺过来"),
        ),
        AchievementDefinition(
            code = "GROWTH_BREAK_SHELL",
            title = "破壳时刻",
            description = "鼓起勇气完成一件曾经害怕、拖延或以为自己做不到的事",
            poeticQuote = "恐惧在行动开始的那一秒，便失去了大半威力。",
            category = AchievementCategory.GROWTH,
            triggerMode = AchievementTriggerMode.ATTESTABLE,
            rarity = AchievementRarity.RARE,
            iconKey = "SPARK",
            resonanceKeywords = listOf("走出舒适圈", "第一次尝试", "克服恐惧", "终于敢", "突破自己"),
        ),
        AchievementDefinition(
            code = "GROWTH_GENTLE_FAREWELL",
            title = "温柔告别",
            description = "认真告别一段耗损的关系、一份不合身的执念或一个旧阶段",
            poeticQuote = "懂得放手，才能腾出双手迎接新的风。",
            category = AchievementCategory.GROWTH,
            triggerMode = AchievementTriggerMode.ATTESTABLE,
            rarity = AchievementRarity.RARE,
            iconKey = "FEATHER",
            resonanceKeywords = listOf("告别", "释怀", "放下", "断舍离", "离职", "翻篇"),
        ),

        // ====================================================================
        // 4. 取得成绩与人生里程碑（8 枚 · 人生图鉴印证）
        // ====================================================================
        AchievementDefinition(
            code = "MILE_GRADUATION",
            title = "学海折桂",
            description = "完成一个重要学业阶段、获得学位或通过关键考试与认证",
            poeticQuote = "那些伏案灯火下的夜晚，终究没有辜负你。",
            category = AchievementCategory.MILESTONE,
            triggerMode = AchievementTriggerMode.ATTESTABLE,
            rarity = AchievementRarity.EPIC,
            iconKey = "SCHOOL",
            resonanceKeywords = listOf("毕业", "上岸", "考过", "拿到证", "录取", "学位", "答辩通过"),
        ),
        AchievementDefinition(
            code = "MILE_FIRST_GOLD",
            title = "第一桶金",
            description = "靠自己的能力赚到第一笔有意义的收入，或收到理想 Offer",
            poeticQuote = "这不仅是一笔报酬，更是世界对你价值的第一次回响。",
            category = AchievementCategory.MILESTONE,
            triggerMode = AchievementTriggerMode.ATTESTABLE,
            rarity = AchievementRarity.RARE,
            iconKey = "TROPHY",
            resonanceKeywords = listOf("offer", "第一份工作", "第一桶金", "入职", "升职", "加薪", "稿费"),
        ),
        AchievementDefinition(
            code = "MILE_ZERO_TO_ONE",
            title = "从零到一",
            description = "亲手创造出一个完整属于自己的作品、项目、文章或产品",
            poeticQuote = "从消费者变成创造者，世界便多了一分你的印记。",
            category = AchievementCategory.MILESTONE,
            triggerMode = AchievementTriggerMode.ATTESTABLE,
            rarity = AchievementRarity.EPIC,
            iconKey = "BUILD",
            resonanceKeywords = listOf("上线", "发布了", "作品", "写完了", "做出来了", "开源", "项目完成"),
        ),
        AchievementDefinition(
            code = "MILE_BODY_LIMIT",
            title = "突破肉身",
            description = "完成一次体能里程碑（5km/10km/半马/登顶）或长期运动习惯",
            poeticQuote = "身体是最诚实的伙伴，每一步汗水都算数。",
            category = AchievementCategory.MILESTONE,
            triggerMode = AchievementTriggerMode.ATTESTABLE,
            rarity = AchievementRarity.RARE,
            iconKey = "FITNESS",
            resonanceKeywords = listOf("马拉松", "半马", "跑完", "5公里", "10公里", "登顶", "减脂成功", "健身"),
        ),
        AchievementDefinition(
            code = "MILE_NEW_SKILL",
            title = "习得一艺",
            description = "从零学会一项受益终身的技能（驾照、游泳、乐器、外语、编程等）",
            poeticQuote = "多掌握一门技艺，生命就多开一扇窗。",
            category = AchievementCategory.MILESTONE,
            triggerMode = AchievementTriggerMode.ATTESTABLE,
            rarity = AchievementRarity.RARE,
            iconKey = "STAR",
            resonanceKeywords = listOf("驾照", "学会了", "游泳", "吉他", "钢琴", "雅思", "托福", "日语"),
        ),
        AchievementDefinition(
            code = "MILE_SPOTLIGHT",
            title = "聚光灯下",
            description = "在众人面前完成一次公开演讲、演出、分享或收获荣誉奖项",
            poeticQuote = "声音微颤也没关系，你稳稳站上了属于自己的舞台。",
            category = AchievementCategory.MILESTONE,
            triggerMode = AchievementTriggerMode.ATTESTABLE,
            rarity = AchievementRarity.RARE,
            iconKey = "TROPHY",
            resonanceKeywords = listOf("演讲", "获奖", "一等奖", "汇报", "上台", "演出", "拿奖"),
        ),
        AchievementDefinition(
            code = "MILE_READ_CLASSIC",
            title = "掩卷长思",
            description = "完整读完一本厚重的大部头、专业经典或一整套书",
            poeticQuote = "合上书页时，你与几百年前的灵魂完成了击掌。",
            category = AchievementCategory.MILESTONE,
            triggerMode = AchievementTriggerMode.ATTESTABLE,
            rarity = AchievementRarity.COMMON,
            iconKey = "BOOK",
            resonanceKeywords = listOf("读完了", "看完了这本书", "掩卷", "全套", "书评", "读完"),
        ),
        AchievementDefinition(
            code = "MILE_BIG_ASSET",
            title = "人生大件",
            description = "靠自己的努力拥有人生第一件意义非凡的大件（电脑/相机/车/房等）",
            poeticQuote = "器物虽静，却承载着你一步步向前的分量。",
            category = AchievementCategory.MILESTONE,
            triggerMode = AchievementTriggerMode.ATTESTABLE,
            rarity = AchievementRarity.EPIC,
            iconKey = "KEY",
            resonanceKeywords = listOf("提车", "买车", "买房", "交房", "第一台相机", "人生第一辆"),
        ),

        // ====================================================================
        // 5. 见证历史与时代切片（7 枚）
        // ====================================================================
        AchievementDefinition(
            code = "HIST_NEW_YEAR_EVE",
            title = "守岁跨年",
            description = "在 12 月 31 日 23:00 – 1 月 1 日 01:00 写下跨年切片",
            poeticQuote = "旧年与新岁交界的钟声里，你留住了自己。",
            category = AchievementCategory.HISTORY,
            triggerMode = AchievementTriggerMode.AUTO,
            rarity = AchievementRarity.RARE,
            target = 1,
            iconKey = "SPARK",
        ),
        AchievementDefinition(
            code = "HIST_LEAP_DAY",
            title = "闰日奇遇",
            description = "在四年一遇的 2 月 29 日写下一条记录",
            poeticQuote = "这是时间慷慨赠予人间的一天加时赛。",
            category = AchievementCategory.HISTORY,
            triggerMode = AchievementTriggerMode.AUTO,
            rarity = AchievementRarity.EPIC,
            target = 1,
            iconKey = "CALENDAR",
        ),
        AchievementDefinition(
            code = "HIST_YEAR_SPAN",
            title = "岁月跨度",
            description = "记录跨越不同的年份，见证个人与时代的绵延",
            poeticQuote = "一年很短，十年很长，翻开旧页却仿佛就在昨日。",
            category = AchievementCategory.HISTORY,
            triggerMode = AchievementTriggerMode.TIERED,
            rarity = AchievementRarity.EPIC,
            unit = "年",
            iconKey = "HOURGLASS",
            tiers = listOf(
                AchievementTier(1, "跨年之约", "素印", 2),
                AchievementTier(2, "三载春秋", "青铜", 3),
                AchievementTier(3, "五年光景", "琥珀", 5),
                AchievementTier(4, "十年一剑", "传世", 10),
            ),
        ),
        AchievementDefinition(
            code = "HIST_MIRROR_DATE",
            title = "镜像重逢",
            description = "在不同年份的同一月日（往年今日）再次写下此刻",
            poeticQuote = "去年今日此门中，光阴折叠成一面镜子。",
            category = AchievementCategory.HISTORY,
            triggerMode = AchievementTriggerMode.AUTO,
            rarity = AchievementRarity.EPIC,
            target = 1,
            iconKey = "HISTORY",
        ),
        AchievementDefinition(
            code = "HIST_ERA_WITNESS",
            title = "时代坐标",
            description = "用 #见证历史 / #时代 或印证记下亲历的公共事件与科技浪潮",
            poeticQuote = "史书只写宏大叙事，这里留存那天你正在做什么。",
            category = AchievementCategory.HISTORY,
            triggerMode = AchievementTriggerMode.ATTESTABLE,
            rarity = AchievementRarity.EPIC,
            iconKey = "GLOBE",
            resonanceKeywords = listOf("见证历史", "历史性", "AI时代", "人工智能", "大模型", "奥运", "世界杯", "时代", "载入史册"),
        ),
        AchievementDefinition(
            code = "HIST_CELESTIAL",
            title = "天象目击者",
            description = "亲眼见证并记下一次日食、月食、流星雨、彗星或极光",
            poeticQuote = "抬头仰望苍穹的瞬间，人类与宇宙同频。",
            category = AchievementCategory.HISTORY,
            triggerMode = AchievementTriggerMode.ATTESTABLE,
            rarity = AchievementRarity.RARE,
            iconKey = "MOON",
            resonanceKeywords = listOf("日食", "月食", "血月", "流星雨", "彗星", "超级月亮", "极光", "日晕"),
        ),
        AchievementDefinition(
            code = "HIST_OLD_AND_NEW",
            title = "时代褶皱",
            description = "记下一次亲历的城市变迁、老物退场或新技术颠覆日常的瞬间",
            poeticQuote = "旧世界缓缓谢幕时，总该有人替它留下一行注脚。",
            category = AchievementCategory.HISTORY,
            triggerMode = AchievementTriggerMode.ATTESTABLE,
            rarity = AchievementRarity.RARE,
            iconKey = "HOURGLASS",
            resonanceKeywords = listOf("拆迁", "老街", "停运", "关闭了", "第一次用", "变迁", "时代眼泪", "绝版"),
        ),

        // ====================================================================
        // 6. 哲学与自我认知（10 枚 · 苏格拉底时刻）
        // ====================================================================
        AchievementDefinition(
            code = "PHIL_EXAMINED_LIFE",
            title = "未经审视的人生",
            description = "完善个人档案、写下座右铭并记录至少 1 段过往人生阶段",
            poeticQuote = "未经审视的人生不值得过。—— 苏格拉底",
            category = AchievementCategory.PHILOSOPHY,
            triggerMode = AchievementTriggerMode.AUTO,
            rarity = AchievementRarity.RARE,
            target = 3,
            iconKey = "SPARK",
        ),
        AchievementDefinition(
            code = "PHIL_EXISTENCE_ESSENCE",
            title = "存在先于本质",
            description = "亲手铸造 3 枚属于自己的「自定义人生成就」，不被预设定义",
            poeticQuote = "人首先是存在，然后由自己定义成为什么。—— 萨特",
            category = AchievementCategory.PHILOSOPHY,
            triggerMode = AchievementTriggerMode.AUTO,
            rarity = AchievementRarity.EPIC,
            target = 3,
            unit = "枚",
            iconKey = "FEATHER",
        ),
        AchievementDefinition(
            code = "PHIL_THESEUS_SHIP",
            title = "忒修斯之船",
            description = "随着时间推移更新过个人座右铭，或对旧记录写下新的回响",
            poeticQuote = "木板一块块更替，你已非昨日之你，却依然是你。",
            category = AchievementCategory.PHILOSOPHY,
            triggerMode = AchievementTriggerMode.AUTO,
            rarity = AchievementRarity.EPIC,
            target = 1,
            iconKey = "ANCHOR",
        ),
        AchievementDefinition(
            code = "PHIL_WORLD_IN_SAND",
            title = "一沙一世界",
            description = "在同一天内写下 5 条及以上生活切片，于细微处见宇宙",
            poeticQuote = "一沙一世界，一花一天堂。—— 威廉·布莱克",
            category = AchievementCategory.PHILOSOPHY,
            triggerMode = AchievementTriggerMode.AUTO,
            rarity = AchievementRarity.RARE,
            target = 5,
            unit = "条",
            iconKey = "FLOWER",
        ),
        AchievementDefinition(
            code = "PHIL_SILENCE_WEIGHT",
            title = "沉默的重量",
            description = "留下一条不配一字、仅有照片的纯粹瞬间",
            poeticQuote = "凡不可说者，应当保持沉默。—— 维特根斯坦",
            category = AchievementCategory.PHILOSOPHY,
            triggerMode = AchievementTriggerMode.AUTO,
            rarity = AchievementRarity.COMMON,
            target = 1,
            iconKey = "CAMERA",
        ),
        AchievementDefinition(
            code = "PHIL_SOLITUDE_RICH",
            title = "孤独的丰盈",
            description = "在夜晚（22:00 – 05:00）独自写下超过 300 字深度独白",
            poeticQuote = "只有当一个人独处的时候，他才可以完全成为自己。—— 叔本华",
            category = AchievementCategory.PHILOSOPHY,
            triggerMode = AchievementTriggerMode.AUTO,
            rarity = AchievementRarity.EPIC,
            target = 300,
            unit = "字",
            iconKey = "MOON",
        ),
        AchievementDefinition(
            code = "PHIL_SISYPHUS",
            title = "西西弗斯的快乐",
            description = "在平凡的工作日里累计留下 30 条日常记录，热爱寻常本身",
            poeticQuote = "必须想象西西弗斯是幸福的。—— 加缪",
            category = AchievementCategory.PHILOSOPHY,
            triggerMode = AchievementTriggerMode.AUTO,
            rarity = AchievementRarity.RARE,
            target = 30,
            unit = "条",
            iconKey = "MOUNTAIN",
        ),
        AchievementDefinition(
            code = "PHIL_FINITUDE",
            title = "有限的觉醒",
            description = "在个人空间中展开并凝视过自己的「岁月格子（人生周历）」",
            poeticQuote = "向死而生，方知此刻的光阴何等珍贵。—— 海德格尔",
            category = AchievementCategory.PHILOSOPHY,
            triggerMode = AchievementTriggerMode.AUTO,
            rarity = AchievementRarity.RARE,
            target = 1,
            iconKey = "HOURGLASS",
        ),
        AchievementDefinition(
            code = "PHIL_COGITO",
            title = "怀疑的起点",
            description = "使用 #思考 / #哲学 / #觉察 或向自己发问写下思辨片段",
            poeticQuote = "我思，故我在。—— 笛卡尔",
            category = AchievementCategory.PHILOSOPHY,
            triggerMode = AchievementTriggerMode.TIERED,
            rarity = AchievementRarity.RARE,
            unit = "篇",
            iconKey = "LIGHTBULB",
            tiers = listOf(
                AchievementTier(1, "初起疑思", "素印", 1),
                AchievementTier(2, "十问本心", "青铜", 10),
                AchievementTier(3, "思想漫步者", "琥珀", 30),
                AchievementTier(4, "明镜止水", "鎏金", 80),
            ),
        ),
        AchievementDefinition(
            code = "PHIL_KNOW_THYSELF",
            title = "认识你自己",
            description = "在记录、足迹、剪藏、密匣、人生印证、记忆锚点六大维度皆有涉足",
            poeticQuote = "认识你自己。—— 德尔斐神谕",
            category = AchievementCategory.PHILOSOPHY,
            triggerMode = AchievementTriggerMode.AUTO,
            rarity = AchievementRarity.EPIC,
            target = 6,
            unit = "维",
            iconKey = "EYE",
        ),

        // ====================================================================
        // 7. 隐藏彩蛋（12 枚 · Steam 式惊喜）
        // ====================================================================
        AchievementDefinition(
            code = "HIDDEN_NIGHT_OWL",
            title = "守夜人",
            description = "在凌晨 01:00 – 04:59 写下一条此刻想法",
            poeticQuote = "万物沉睡之时，思想最为清醒。",
            hiddenHint = "在大多数人沉睡的深夜时分…",
            category = AchievementCategory.HIDDEN,
            triggerMode = AchievementTriggerMode.AUTO,
            isHidden = true,
            rarity = AchievementRarity.HIDDEN,
            target = 1,
            iconKey = "MOON",
        ),
        AchievementDefinition(
            code = "HIDDEN_MIDNIGHT_ZERO",
            title = "零点钟声",
            description = "恰好在午夜 00:00 这一分钟落笔留痕",
            poeticQuote = "昨日与今日相撞的那一刹那，被你接住了。",
            hiddenHint = "当指针刚好重合在一天最初的刻度…",
            category = AchievementCategory.HIDDEN,
            triggerMode = AchievementTriggerMode.AUTO,
            isHidden = true,
            rarity = AchievementRarity.HIDDEN,
            target = 1,
            iconKey = "HOURGLASS",
        ),
        AchievementDefinition(
            code = "HIDDEN_EARLY_BIRD",
            title = "朝露拾荒者",
            description = "在清晨 05:00 – 06:59 写下一条记录",
            poeticQuote = "趁世界尚未喧嚣，先听听自己的声音。",
            hiddenHint = "趁天色微明、世界尚安静时…",
            category = AchievementCategory.HIDDEN,
            triggerMode = AchievementTriggerMode.AUTO,
            isHidden = true,
            rarity = AchievementRarity.HIDDEN,
            target = 1,
            iconKey = "SUN",
        ),
        AchievementDefinition(
            code = "HIDDEN_DEEP_THOUGHT",
            title = "长夜独白",
            description = "单条想法正文超过 200 字，向自己敞开心扉",
            poeticQuote = "有些心事，值得铺开一整页素纸慢慢写。",
            hiddenHint = "偶尔，一两句话装不下此刻的思绪…",
            category = AchievementCategory.HIDDEN,
            triggerMode = AchievementTriggerMode.AUTO,
            isHidden = true,
            rarity = AchievementRarity.HIDDEN,
            target = 200,
            iconKey = "FEATHER",
        ),
        AchievementDefinition(
            code = "HIDDEN_LONG_ESSAY",
            title = "长风破浪",
            description = "单条记录写满 800 字，宛如一篇写给自己的小品文",
            poeticQuote = "当思绪奔涌，不必克制它的长度。",
            hiddenHint = "思如泉涌，写下一篇真正的小长文…",
            category = AchievementCategory.HIDDEN,
            triggerMode = AchievementTriggerMode.AUTO,
            isHidden = true,
            rarity = AchievementRarity.HIDDEN,
            target = 800,
            iconKey = "BOOK",
        ),
        AchievementDefinition(
            code = "HIDDEN_PHOTO_TRIO",
            title = "定格瞬间",
            description = "在单条记录中一次附带 3 张及以上照片",
            poeticQuote = "连环画般的切片，留住那一刻的呼吸。",
            hiddenHint = "一个画面不够留住当时的光影…",
            category = AchievementCategory.HIDDEN,
            triggerMode = AchievementTriggerMode.AUTO,
            isHidden = true,
            rarity = AchievementRarity.HIDDEN,
            target = 3,
            iconKey = "CAMERA",
        ),
        AchievementDefinition(
            code = "HIDDEN_VAULT_KEEPER",
            title = "秘密守护者",
            description = "启用本地加密密匣并存下第 1 条机密",
            poeticQuote = "这把钥匙，只属于你自己。",
            hiddenHint = "有些事，只留给最私密的角落…",
            category = AchievementCategory.HIDDEN,
            triggerMode = AchievementTriggerMode.AUTO,
            isHidden = true,
            rarity = AchievementRarity.HIDDEN,
            target = 1,
            iconKey = "LOCK",
        ),
        AchievementDefinition(
            code = "HIDDEN_LIFE_BASELINE",
            title = "时光旅人",
            description = "完善个人档案（生日、家乡与至少 3 座已走过的城市）",
            poeticQuote = "知来处，方知去处。",
            hiddenHint = "先在个人档案里回望来时的路…",
            category = AchievementCategory.HIDDEN,
            triggerMode = AchievementTriggerMode.AUTO,
            isHidden = true,
            rarity = AchievementRarity.HIDDEN,
            target = 3,
            iconKey = "SPARK",
        ),
        AchievementDefinition(
            code = "HIDDEN_WALK_1KM",
            title = "独行漫步",
            description = "单次完成超过 1 公里（1000m）的漫步轨迹记录",
            poeticQuote = "一步一步，把焦虑走成微风。",
            hiddenHint = "迈开脚步，走一段只属于自己的路…",
            category = AchievementCategory.HIDDEN,
            triggerMode = AchievementTriggerMode.AUTO,
            isHidden = true,
            rarity = AchievementRarity.HIDDEN,
            target = 1000,
            iconKey = "WALK",
        ),
        AchievementDefinition(
            code = "HIDDEN_RETURN_ANYTIME",
            title = "随时归来",
            description = "间隔超过 14 天未记录后，再次回到这里落笔",
            poeticQuote = "日记本从不惩罚缺席，你回来的每一天都是好时节。",
            hiddenHint = "哪怕暂别许久，这页纸依然等你…",
            category = AchievementCategory.HIDDEN,
            triggerMode = AchievementTriggerMode.AUTO,
            isHidden = true,
            rarity = AchievementRarity.HIDDEN,
            target = 1,
            iconKey = "HOME",
        ),
        AchievementDefinition(
            code = "HIDDEN_FULL_WEEK",
            title = "周而复始",
            description = "在周一至周日的七个星期日历里，各自都留下过记录",
            poeticQuote = "每一天的质地都不同，你一一领略过。",
            hiddenHint = "从周一到周日，凑齐完整的一圈光阴…",
            category = AchievementCategory.HIDDEN,
            triggerMode = AchievementTriggerMode.AUTO,
            isHidden = true,
            rarity = AchievementRarity.HIDDEN,
            target = 7,
            iconKey = "CALENDAR",
        ),
        AchievementDefinition(
            code = "HIDDEN_DATA_SOVEREIGN",
            title = "数据主权",
            description = "完成首次本地可读档案（.zip）备份导出",
            poeticQuote = "真正属于你的记忆，永远掌握在你自己的手里。",
            hiddenHint = "替自己的光阴留一份永不丢失的副本…",
            category = AchievementCategory.HIDDEN,
            triggerMode = AchievementTriggerMode.AUTO,
            isHidden = true,
            rarity = AchievementRarity.HIDDEN,
            target = 1,
            iconKey = "SHIELD",
        ),
    )

    fun findByCode(code: String): AchievementDefinition? = all.firstOrNull { it.code == code }

    fun evaluate(
        ctx: AchievementContext,
        previouslyUnlocked: Map<String, UnlockedSystemAchievementEntity>,
    ): List<EvaluatedAchievement> {
        val totalMoments = ctx.moments.size
        val parsedDatesByMoment = ctx.moments.mapNotNull { detail ->
            runCatching { LocalDate.parse(detail.moment.dateKey) }.getOrNull()?.let { detail to it }
        }
        val distinctDates = parsedDatesByMoment.map { it.second }.distinct().sorted()
        val distinctDays = distinctDates.size

        val totalWords = ctx.moments.sumOf { d ->
            d.moment.content.length + d.reflections.sumOf { it.content.length }
        }
        val totalPhotos = ctx.moments.sumOf { it.media.size }
        val maxPhotosInOne = ctx.moments.maxOfOrNull { it.media.size } ?: 0
        val maxContentLen = ctx.moments.maxOfOrNull { it.moment.content.length } ?: 0
        val clips = ctx.moments.filter { it.moment.entryType == EntryType.CLIP }
        val digestedOrTotalClips = clips.count { it.moment.clipStatus == ClipStatus.DIGESTED }.coerceAtLeast(clips.size)
        val clipPlatforms = clips.mapNotNull { it.moment.clipSource }.distinct().size
        val maxTagFocus = ctx.tags.maxOfOrNull { it.usageCount } ?: 0

        val gpsMomentCount = ctx.moments.count { it.moment.latitude != null && it.moment.longitude != null }
        val totalLocationCaptures = gpsMomentCount + ctx.visits.size + ctx.tracks.size
        val allLitCities = collectAllLitCities(ctx.profile, ctx.visits, ctx.tracks)
        val totalWalkMeters = ctx.tracks.sumOf { it.distanceMeters }.toInt()
        val maxWalkDistance = ctx.tracks.maxOfOrNull { it.distanceMeters.toInt() } ?: 0

        // Solar terms collected across all recorded dates
        val solarTermsHit = distinctDates.mapNotNull { SolarTermCalendar.exactSolarTermOn(it)?.name }.distinct().size

        // Life days from birthDate
        val livedDays = ctx.profile?.birthDate?.takeIf { it.length >= 10 }?.let { birthStr ->
            runCatching { ChronoUnit.DAYS.between(LocalDate.parse(birthStr), ctx.today).toInt().coerceAtLeast(0) }.getOrNull()
        } ?: 0

        // Seasons with photos
        val photoSeasons = parsedDatesByMoment
            .filter { (detail, _) -> detail.media.isNotEmpty() }
            .map { (_, date) -> SolarTermCalendar.seasonOf(date) }
            .distinct()
            .size

        // Dawn photo (04:30 - 06:59 with media)
        val hasDawnPhoto = ctx.moments.any { d ->
            if (d.media.isEmpty()) return@any false
            val zdt = Instant.ofEpochMilli(d.moment.createdAt).atZone(ctx.zoneId)
            val mins = zdt.hour * 60 + zdt.minute
            mins in (4 * 60 + 30)..(6 * 60 + 59)
        }

        // Away from home & homecoming
        val normHometown = DeviceLocationProvider.normalizeCityName(ctx.profile?.hometown.orEmpty())
        val normCurrent = DeviceLocationProvider.normalizeCityName(ctx.profile?.currentCity.orEmpty())
        val hasAwayFromHome = normHometown.isNotBlank() && normCurrent.isNotBlank() &&
            normHometown != normCurrent && totalMoments > 0
        val hasHomecoming = normHometown.isNotBlank() && (
            ctx.visits.any { DeviceLocationProvider.normalizeCityName(it.city) == normHometown } ||
                ctx.tracks.any { DeviceLocationProvider.normalizeCityName(it.city) == normHometown } ||
                ctx.moments.any { it.moment.placeName.orEmpty().contains(normHometown) }
            )

        // Revisit a non-current city > 90 days apart
        val hasRevisitCity = ctx.visits
            .mapNotNull { v ->
                val city = DeviceLocationProvider.normalizeCityName(v.city)
                val date = runCatching { LocalDate.parse(v.dateKey) }.getOrNull()
                if (city.isNotBlank() && city != normCurrent && date != null) city to date else null
            }
            .groupBy({ it.first }, { it.second })
            .any { (_, dates) ->
                dates.size >= 2 && ChronoUnit.DAYS.between(dates.min(), dates.max()) >= 90
            }

        // Max distance between any two GPS points (km)
        val gpsPoints = buildList {
            ctx.moments.forEach { d ->
                val lat = d.moment.latitude
                val lng = d.moment.longitude
                if (lat != null && lng != null) add(lat to lng)
            }
            ctx.visits.forEach { add(it.latitude to it.longitude) }
        }
        val maxJourneyKm = computeMaxPairwiseDistanceKm(gpsPoints)

        // Reflections (追记) checks
        var hasReflection30d = false
        var hasReflection180d = false
        var hasAnyReflection = false
        for (detail in ctx.moments) {
            if (detail.reflections.isNotEmpty()) {
                hasAnyReflection = true
                val baseDate = runCatching { LocalDate.parse(detail.moment.dateKey) }.getOrNull()
                for (ref in detail.reflections) {
                    val refDate = runCatching { LocalDate.parse(ref.dateKey) }.getOrNull()
                    if (baseDate != null && refDate != null) {
                        val gap = ChronoUnit.DAYS.between(baseDate, refDate)
                        if (gap >= 30) hasReflection30d = true
                        if (gap >= 180) hasReflection180d = true
                    }
                }
            }
        }

        // Mood palette & after storm
        val distinctMoods = ctx.moments.mapNotNull { it.moment.mood?.takeIf { m -> m.isNotBlank() } }.distinct().size
        val chronologicalMoments = ctx.moments.sortedBy { it.moment.createdAt }
        var seenLowMood = false
        var hasAfterStorm = false
        for (detail in chronologicalMoments) {
            when (detail.moment.mood) {
                MoodType.WEARY, MoodType.MELANCHOLY -> {
                    seenLowMood = true
                    if (detail.reflections.isNotEmpty()) hasAfterStorm = true
                }
                MoodType.CALM, MoodType.JOY, MoodType.RELIEVED, MoodType.STEADY -> {
                    if (seenLowMood) hasAfterStorm = true
                }
            }
        }

        // Birthday years count
        val birthdayYearsCount = countBirthdayYears(ctx.profile, parsedDatesByMoment)

        // History auto checks
        val hasNewYearEve = ctx.moments.any { d ->
            val zdt = Instant.ofEpochMilli(d.moment.createdAt).atZone(ctx.zoneId)
            (zdt.monthValue == 12 && zdt.dayOfMonth == 31 && zdt.hour == 23) ||
                (zdt.monthValue == 1 && zdt.dayOfMonth == 1 && zdt.hour == 0)
        }
        val hasLeapDay = distinctDates.any { it.monthValue == 2 && it.dayOfMonth == 29 }
        val distinctYearsCount = distinctDates.map { it.year }.distinct().size
        val hasMirrorDate = distinctDates
            .groupBy { "%02d-%02d".format(it.monthValue, it.dayOfMonth) }
            .any { (_, dates) -> dates.map { it.year }.distinct().size >= 2 }

        // Philosophy auto checks
        val examinedScore = buildList {
            if (!ctx.profile?.birthDate.isNullOrBlank()) add(1)
            if (!ctx.profile?.motto.isNullOrBlank()) add(1)
            if (ctx.lifeStages.isNotEmpty()) add(1)
        }.size
        val customCount = ctx.customAchievements.size
        val hasTheseus = (ctx.profile?.mottoChangeCount ?: 0) >= 1 || hasAnyReflection
        val maxMomentsInOneDay = ctx.moments.groupBy { it.moment.dateKey }.maxOfOrNull { it.value.size } ?: 0
        val hasSilentPhoto = ctx.moments.any { it.moment.entryType == EntryType.THOUGHT && it.moment.content.isBlank() && it.media.isNotEmpty() }
        val maxNightDeepLen = ctx.moments
            .filter { d ->
                val hour = Instant.ofEpochMilli(d.moment.createdAt).atZone(ctx.zoneId).hour
                hour >= 22 || hour < 5
            }
            .maxOfOrNull { it.moment.content.length } ?: 0
        val weekdayMoments = parsedDatesByMoment.count { (_, date) -> date.dayOfWeek.value in 1..5 }
        val hasViewedLifeGrid = ctx.profile?.hasViewedLifeGrid == true
        val cogitoCount = ctx.moments.count { d ->
            val hasPhilTag = d.tags.any { t -> t.name in setOf("思考", "哲学", "觉察", "自我", "思辨", "反思") }
            val hasQuestion = (d.moment.content.contains("？") || d.moment.content.contains("?")) && d.moment.content.length >= 25
            hasPhilTag || hasQuestion
        }

        // Hidden auto checks
        val hasNightOwl = ctx.moments.any { d ->
            val hour = Instant.ofEpochMilli(d.moment.createdAt).atZone(ctx.zoneId).hour
            hour in 1..4
        }
        val hasMidnightZero = ctx.moments.any { d ->
            val zdt = Instant.ofEpochMilli(d.moment.createdAt).atZone(ctx.zoneId)
            zdt.hour == 0 && zdt.minute == 0
        }
        val hasEarlyBird = ctx.moments.any { d ->
            val hour = Instant.ofEpochMilli(d.moment.createdAt).atZone(ctx.zoneId).hour
            hour in 5..6
        }
        val profileBaselineScore = computeProfileBaselineScore(ctx.profile)
        val hasReturnAfterGap = distinctDates.zipWithNext().any { (a, b) -> ChronoUnit.DAYS.between(a, b) >= 14 }
        val distinctWeekdays = distinctDates.map { it.dayOfWeek.value }.distinct().size
        val hasExportedBackup = ctx.profile?.hasExportedBackup == true

        // Six-dimension score for "认识你自己"
        val hasManualAttested = previouslyUnlocked.values.any { it.isManualAttested } || customCount > 0
        val knowThyselfDims = listOf(
            totalMoments > 0,
            totalLocationCaptures > 0 || allLitCities.isNotEmpty(),
            clips.isNotEmpty(),
            ctx.hasVaultSecret,
            hasManualAttested,
            ctx.memories.isNotEmpty() || hasAnyReflection,
        ).count { it }

        // Memory count per system achievement
        val memoryCountByKey = ctx.memories.groupBy { it.achievementKey }.mapValues { it.value.size }

        // Also check #见证历史 tag auto-assist for HIST_ERA_WITNESS
        val hasEraTag = ctx.moments.any { d -> d.tags.any { it.name in setOf("见证历史", "时代", "历史") } }

        return all.map { def ->
            val prev = previouslyUnlocked[def.code]
            val memCount = memoryCountByKey["SYS:${def.code}"] ?: 0

            val rawCurrent = when (def.code) {
                // Tiered
                "TIER_MOMENTS" -> totalMoments
                "TIER_DAYS" -> distinctDays
                "TIER_WORDS" -> totalWords
                "TIER_PHOTOS" -> totalPhotos
                "TIER_CITIES" -> allLitCities.size
                "TIER_WALK_DISTANCE" -> totalWalkMeters
                "TIER_SOLAR_TERMS" -> solarTermsHit
                "TIER_LIFE_DAYS" -> livedDays
                "TIER_TAG_FOCUS" -> maxTagFocus
                "TIER_CLIPS_DIGESTED" -> digestedOrTotalClips
                // Life
                "FIRST_LOCATION" -> totalLocationCaptures
                "CLIP_THREE_PLATFORMS" -> clipPlatforms
                "LIFE_FOUR_SEASONS" -> photoSeasons
                "LIFE_DAWN_PHOTO" -> if (hasDawnPhoto) 1 else 0
                "LIFE_AWAY_FROM_HOME" -> if (hasAwayFromHome) 1 else 0
                "LIFE_HOMECOMING" -> if (hasHomecoming) 1 else 0
                "LIFE_REVISIT_CITY" -> if (hasRevisitCity) 1 else 0
                "LIFE_FAR_JOURNEY" -> maxJourneyKm
                // Growth
                "GROWTH_SHAKE_PAST" -> if (hasReflection30d) 1 else 0
                "GROWTH_YEAR_ECHO" -> if (hasReflection180d) 1 else 0
                "GROWTH_MOOD_PALETTE" -> distinctMoods
                "GROWTH_AFTER_STORM" -> if (hasAfterStorm) 1 else 0
                "GROWTH_BIRTHDAY_SERIES" -> birthdayYearsCount
                // History
                "HIST_NEW_YEAR_EVE" -> if (hasNewYearEve) 1 else 0
                "HIST_LEAP_DAY" -> if (hasLeapDay) 1 else 0
                "HIST_YEAR_SPAN" -> distinctYearsCount
                "HIST_MIRROR_DATE" -> if (hasMirrorDate) 1 else 0
                "HIST_ERA_WITNESS" -> if (hasEraTag || prev != null) 1 else 0
                // Philosophy
                "PHIL_EXAMINED_LIFE" -> examinedScore
                "PHIL_EXISTENCE_ESSENCE" -> customCount
                "PHIL_THESEUS_SHIP" -> if (hasTheseus) 1 else 0
                "PHIL_WORLD_IN_SAND" -> maxMomentsInOneDay
                "PHIL_SILENCE_WEIGHT" -> if (hasSilentPhoto) 1 else 0
                "PHIL_SOLITUDE_RICH" -> maxNightDeepLen
                "PHIL_SISYPHUS" -> weekdayMoments
                "PHIL_FINITUDE" -> if (hasViewedLifeGrid) 1 else 0
                "PHIL_COGITO" -> cogitoCount
                "PHIL_KNOW_THYSELF" -> knowThyselfDims
                // Hidden
                "HIDDEN_NIGHT_OWL" -> if (hasNightOwl) 1 else 0
                "HIDDEN_MIDNIGHT_ZERO" -> if (hasMidnightZero) 1 else 0
                "HIDDEN_EARLY_BIRD" -> if (hasEarlyBird) 1 else 0
                "HIDDEN_DEEP_THOUGHT" -> maxContentLen
                "HIDDEN_LONG_ESSAY" -> maxContentLen
                "HIDDEN_PHOTO_TRIO" -> maxPhotosInOne
                "HIDDEN_VAULT_KEEPER" -> if (ctx.hasVaultSecret) 1 else 0
                "HIDDEN_LIFE_BASELINE" -> profileBaselineScore
                "HIDDEN_WALK_1KM" -> maxWalkDistance
                "HIDDEN_RETURN_ANYTIME" -> if (hasReturnAfterGap) 1 else 0
                "HIDDEN_FULL_WEEK" -> distinctWeekdays
                "HIDDEN_DATA_SOVEREIGN" -> if (hasExportedBackup) 1 else 0
                // Attestable life atlas achievements
                else -> if (prev != null) 1 else 0
            }

            if (def.isTiered) {
                val computedTier = def.tiers.count { rawCurrent >= it.target }
                val effectiveTier = maxOf(computedTier, prev?.tier ?: 0).coerceAtMost(def.maxTier)
                val unlocked = effectiveTier > 0
                val nextTier = def.tiers.firstOrNull { it.level == effectiveTier + 1 }
                EvaluatedAchievement(
                    def = def,
                    current = rawCurrent,
                    currentTier = effectiveTier,
                    nextTier = nextTier,
                    unlocked = unlocked,
                    unlockedAt = prev?.unlockedAt,
                    attestationNote = prev?.attestationNote.orEmpty(),
                    achievedDate = prev?.achievedDate,
                    isManualAttested = prev?.isManualAttested == true,
                    memoryCount = memCount,
                )
            } else {
                val unlocked = prev != null || (def.triggerMode != AchievementTriggerMode.ATTESTABLE && rawCurrent >= def.target) ||
                    (def.code == "HIST_ERA_WITNESS" && hasEraTag)
                EvaluatedAchievement(
                    def = def,
                    current = if (unlocked) def.target else rawCurrent.coerceAtMost(def.target),
                    currentTier = if (unlocked) 1 else 0,
                    nextTier = null,
                    unlocked = unlocked,
                    unlockedAt = prev?.unlockedAt,
                    attestationNote = prev?.attestationNote.orEmpty(),
                    achievedDate = prev?.achievedDate,
                    isManualAttested = prev?.isManualAttested == true,
                    memoryCount = memCount,
                )
            }
        }
    }

    /**
     * Gentle Context Resonance Detector ("语境轻感应"):
     * Scans a freshly written moment's content & tags against locked attestable achievements,
     * returning up to 2 warm candidates for the user to confirm & seal (never falsely auto-unlocking).
     */
    fun detectResonances(
        content: String,
        tagNames: List<String>,
        evaluated: List<EvaluatedAchievement>,
    ): List<AchievementDefinition> {
        val haystack = (content + " " + tagNames.joinToString(" ")).lowercase()
        if (haystack.isBlank()) return emptyList()
        return evaluated
            .asSequence()
            .filter { !it.unlocked && it.def.triggerMode == AchievementTriggerMode.ATTESTABLE && it.def.resonanceKeywords.isNotEmpty() }
            .filter { item -> item.def.resonanceKeywords.any { kw -> haystack.contains(kw.lowercase()) } }
            .map { it.def }
            .take(2)
            .toList()
    }

    fun collectAllLitCities(
        profile: UserProfileEntity?,
        visits: List<PlaceVisitEntity>,
        tracks: List<TrackSessionEntity>,
    ): List<String> {
        val fromProfile = buildList {
            if (profile != null) {
                if (profile.hometown.isNotBlank()) add(profile.hometown)
                if (profile.currentCity.isNotBlank()) add(profile.currentCity)
                profile.visitedCitiesCsv.split(",", "，", "、", "\n")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .forEach { add(it) }
            }
        }
        val fromGps = visits.map { it.city } + tracks.map { it.city }
        return (fromProfile + fromGps)
            .map { DeviceLocationProvider.normalizeCityName(it) }
            .filter { it.isNotBlank() }
            .distinct()
    }

    private fun computeProfileBaselineScore(profile: UserProfileEntity?): Int {
        if (profile == null) return 0
        var score = 0
        if (!profile.birthDate.isNullOrBlank()) score++
        if (profile.hometown.isNotBlank()) score++
        val cities = profile.visitedCitiesCsv.split(",", "，", "、", "\n")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        if (cities.size >= 3) score++
        return score
    }

    private fun countBirthdayYears(
        profile: UserProfileEntity?,
        parsedDatesByMoment: List<Pair<MomentWithDetails, LocalDate>>,
    ): Int {
        val birthStr = profile?.birthDate?.takeIf { it.length >= 10 } ?: return 0
        val birthDate = runCatching { LocalDate.parse(birthStr) }.getOrNull() ?: return 0
        return parsedDatesByMoment
            .filter { (_, d) -> d.monthValue == birthDate.monthValue && d.dayOfMonth == birthDate.dayOfMonth }
            .map { (_, d) -> d.year }
            .distinct()
            .size
    }

    private fun computeMaxPairwiseDistanceKm(points: List<Pair<Double, Double>>): Int {
        if (points.size < 2) return 0
        // Cap pairwise comparison for performance by keeping distinct ~0.1 deg buckets
        val deduped = points.distinctBy { (lat, lng) -> (lat * 10).toInt() to (lng * 10).toInt() }.take(80)
        var maxKm = 0.0
        for (i in deduped.indices) {
            for (j in i + 1 until deduped.size) {
                val d = haversineKm(deduped[i].first, deduped[i].second, deduped[j].first, deduped[j].second)
                if (d > maxKm) maxKm = d
            }
        }
        return maxKm.toInt()
    }

    private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2.0)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }
}
