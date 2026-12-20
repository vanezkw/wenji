package com.example.datealarm.parser

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

data class ParsedReminder(
    val title: String,
    val dateTime: LocalDateTime,
    val hasDetectedTime: Boolean = false,
    val detectedSummary: String? = null
) {
    fun toEpochMillis(): Long = dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
}

object ShareTextParser {
    private val weekMap = mapOf(
        '一' to DayOfWeek.MONDAY,
        '二' to DayOfWeek.TUESDAY,
        '三' to DayOfWeek.WEDNESDAY,
        '四' to DayOfWeek.THURSDAY,
        '五' to DayOfWeek.FRIDAY,
        '六' to DayOfWeek.SATURDAY,
        '日' to DayOfWeek.SUNDAY,
        '天' to DayOfWeek.SUNDAY
    )

    private val cnDigitMap = mapOf(
        '零' to 0, '〇' to 0,
        '一' to 1, '二' to 2, '两' to 2,
        '三' to 3, '四' to 4, '五' to 5,
        '六' to 6, '七' to 7, '八' to 8, '九' to 9
    )

    // 微信内置文本表情 [xxx] -> 标准 Unicode Emoji 映射表
    private val weChatEmojiMap = mapOf(
        "[微笑]" to "🙂", "[撇嘴]" to "😒", "[色]" to "😍", "[发呆]" to "😳",
        "[得意]" to "😎", "[流泪]" to "😢", "[害羞]" to "😊", "[闭嘴]" to "🤐",
        "[睡]" to "😴", "[大哭]" to "😭", "[尴尬]" to "😅", "[发怒]" to "😡",
        "[调皮]" to "😜", "[呲牙]" to "😁", "[惊讶]" to "😮", "[难过]" to "☹️",
        "[囧]" to "😖", "[抓狂]" to "😫", "[吐]" to "🤮", "[偷笑]" to "🤭",
        "[愉快]" to "😄", "[白眼]" to "🙄", "[翻白眼]" to "🙄", "[傲慢]" to "😤",
        "[困]" to "😪", "[惊恐]" to "😱", "[流汗]" to "😓", "[憨笑]" to "😃",
        "[悠闲]" to "😌", "[奋斗]" to "💪", "[咒骂]" to "🤬", "[疑问]" to "❓",
        "[嘘]" to "🤫", "[晕]" to "😵", "[衰]" to "😩", "[骷髅]" to "💀",
        "[敲打]" to "🔨", "[再见]" to "👋", "[擦汗]" to "😥", "[抠鼻]" to "🤔",
        "[鼓掌]" to "👏", "[坏笑]" to "😏", "[右哼哼]" to "😤", "[左哼哼]" to "😤",
        "[鄙视]" to "😒", "[委屈]" to "🥺", "[快哭了]" to "😢", "[阴险]" to "😈",
        "[亲亲]" to "😘", "[可怜]" to "🥺", "[笑脸]" to "😄", "[生病]" to "🤒",
        "[脸红]" to "😳", "[破涕为笑]" to "😂", "[恐惧]" to "😨", "[失望]" to "😞",
        "[无语]" to "😑", "[嘿哈]" to "😆", "[捂脸]" to "🤦", "[奸笑]" to "😏",
        "[机智]" to "🤓", "[皱眉]" to "😟", "[耶]" to "✌️", "[吃瓜]" to "🍉",
        "[加油]" to "💪", "[汗]" to "😅", "[天啊]" to "😱", "[Emm]" to "🤔",
        "[社会社会]" to "😎", "[旺柴]" to "🐶", "[好的]" to "👌", "[打脸]" to "🤦",
        "[哇]" to "🤩", "[叹气]" to "😮‍💨", "[让我看看]" to "👀", "[666]" to "👍",
        "[苦涩]" to "🥲", "[裂开]" to "💔", "[菜刀]" to "🔪", "[西瓜]" to "🍉",
        "[啤酒]" to "🍺", "[咖啡]" to "☕", "[猪头]" to "🐷", "[玫瑰]" to "🌹",
        "[凋谢]" to "🥀", "[嘴唇]" to "💋", "[爱心]" to "❤️", "[心碎]" to "💔",
        "[蛋糕]" to "🎂", "[炸弹]" to "💣", "[便便]" to "💩", "[月亮]" to "🌙",
        "[太阳]" to "☀️", "[拥抱]" to "🤗", "[强]" to "👍", "[弱]" to "👎",
        "[握手]" to "🤝", "[胜利]" to "✌️", "[抱拳]" to "🙏", "[勾引]" to "🤙",
        "[拳头]" to "✊", "[OK]" to "👌", "[合十]" to "🙏", "[庆祝]" to "🎉",
        "[礼物]" to "🎁", "[红包]" to "🧧", "[发]" to "🀄", "[福]" to "🧧",
        "[烟花]" to "🎆", "[爆竹]" to "🧨"
    )

    private val emojiRegex = Regex("\\[[^\\]]{1,8}\\]")

    // 描述耗时而非未来触发的前置词黑名单（如「不到四十分钟」「花了半小时」「已经过去两小时」）
    private val durationDescriptorPrefixRegex = Regex(
        "(不到|不足|不超过|超过|至少|最多|大概|大约|约莫|约|花了|用了|耗时|历时|仅需|只要|只需|才|已经|已经过|过去|过了|持续|走了|开了|堵了|等了|睡了|跑了|坐了|飞了|聊了|看了|玩了|还有不到)\\s*$"
    )

    // 「点」字前的非时间修饰词（序号/数量/构词，如「第1点」「有两点」「重点」「早点」）
    private val nonTimeDianPrefixChars = setOf(
        '第', '有', '这', '那', '哪', '几', '每', '各', '某', '共', '总',
        '差', '重', '优', '缺', '特', '节', '考', '热', '痛', '亮', '要',
        '难', '疑', '焦', '起', '终', '站', '网', '地', '快', '早', '晚',
        '多', '少', '高', '低', '好', '坏', '大', '小', '个', '满', '零'
    )

    // 「点」字后的非时间口语/名词后缀（如「2点需要注意」「3点建议」「一点也不」）
    private val nonTimeDianFollowingRegex = Regex(
        "^(也|都|不|儿|事|东西|意思|问题|建议|意见|注意|需要|要求|想法|看法|原因|说明|总结|内容|事项|吧|吗|呢|呀|啊|的|了|点)"
    )

    private val dividerRegex = Regex("^[—\\-=*_]{3,}.*$")
    private val senderLineRegex = Regex("^[·•・●▪.]\\s*\\S.*$")
    private val timestampLineRegex = Regex(
        "^(\\d{4}[-/.年]\\d{1,2}[-/.月]\\d{1,2}日?(\\s+\\d{1,2}:\\d{2}(:\\d{2})?)?|\\d{1,2}[-/.月]\\d{1,2}日?\\s+\\d{1,2}:\\d{2}(:\\d{2})?)$"
    )
    private val mediaPlaceholderRegex = Regex(
        "^[\\[【](图片|视频|视频通话|语音|语音通话|动画表情|表情包|文件|位置|名片|个人名片|链接|小程序|音乐|转账|聊天记录|合并转发的聊天记录|视频号|直播|通话|不支持的消息类型|引用消息)[^\\]】]*[\\]】].*$"
    )

    fun convertWeChatEmojis(rawText: String): String {
        return emojiRegex.replace(rawText) { match ->
            weChatEmojiMap[match.value] ?: match.value
        }
    }

    /**
     * 清理微信合并转发 / 多行复制聊天记录中的元数据（分隔线、昵称行、独立消息时间戳行、媒体占位符）。
     * 若过滤后为空（例如整段文本本身就是一行日期），则回退保留原文本，防止误清空。
     */
    fun cleanWeChatChatTranscript(raw: String): String {
        val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.size <= 1) return raw.trim()
        val cleaned = lines.filter { line ->
            !dividerRegex.matches(line) &&
                !senderLineRegex.matches(line) &&
                !timestampLineRegex.matches(line) &&
                !mediaPlaceholderRegex.matches(line)
        }.joinToString("\n")
        return cleaned.ifBlank { raw.trim() }
    }

    fun parseChineseOrArabicInt(token: String): Int? {
        val s = token.trim()
        if (s.isEmpty()) return null
        s.toIntOrNull()?.let { return it }

        // 纯中文数字（0..99）：如「三」「两」「十」「十二」「二十五」「四十」「零五」
        if (s.length == 1) {
            return if (s[0] == '十') 10 else cnDigitMap[s[0]]
        }
        if (s.startsWith('零') || s.startsWith('〇')) {
            return if (s.length == 2) s[1].digitToIntOrNull() ?: cnDigitMap[s[1]] else null
        }
        val tenIdx = s.indexOf('十')
        if (tenIdx >= 0) {
            val tens = if (tenIdx == 0) 1 else (cnDigitMap[s[0]] ?: return null)
            val ones = if (tenIdx == s.lastIndex) 0 else (cnDigitMap[s[tenIdx + 1]] ?: return null)
            return tens * 10 + ones
        }
        // 两位直读（如「一五」→15）
        if (s.length == 2) {
            val d1 = cnDigitMap[s[0]] ?: return null
            val d2 = cnDigitMap[s[1]] ?: return null
            return d1 * 10 + d2
        }
        return null
    }

    fun parse(
        rawText: String,
        now: LocalDateTime = LocalDateTime.now(),
        preferFuture: Boolean = true
    ): ParsedReminder {
        val cleanedRaw = cleanWeChatChatTranscript(rawText)
        val text = convertWeChatEmojis(cleanedRaw.trim())
        val today = now.toLocalDate()
        var targetDate: LocalDate = today.plusDays(1)
        var hour = 9
        var minute = 0
        var dateDetected = false
        var timeDetected = false
        var weekdayTarget: DayOfWeek? = null

        // =========================================================================
        // 1. 相对倒计时（必须带「后 / 以后 / 之后」或前缀「过」，且不能带耗时描述词如「不到」「花了」）
        // =========================================================================
        detectRelativeOffset(text, now)?.let { dt ->
            return ParsedReminder(
                title = text.ifEmpty { "日程强提醒" },
                dateTime = dt,
                hasDetectedTime = true,
                detectedSummary = formatSummary(dt, today)
            )
        }

        // =========================================================================
        // 2. 先解析具体时间点（局部时段绑定 + 严格防误判）
        // =========================================================================
        val parsedTime = extractTimeOfDay(text)
        if (parsedTime != null) {
            hour = parsedTime.hour
            minute = parsedTime.minute
            timeDetected = true
        }

        // =========================================================================
        // 3. 解析日期（中文月日 / 数字日期 / 相对天 / 星期 / 历史天）
        // =========================================================================
        val cnFullDate = Regex("(?:(\\d{4})年)?(\\d{1,2})月(\\d{1,2})[日号]").find(text)
        val nextYearCnDate = Regex("明年(\\d{1,2})月(\\d{1,2})[日号]").find(text)
        val isoDate = Regex("(?<!\\d)(\\d{4})[-/.](\\d{1,2})[-/.](\\d{1,2})(?!\\d)").find(text)
        val slashDate = Regex("(?<![\\d.vV第满共约])(\\d{1,2})[/\\-](\\d{1,2})(?![\\d/%元块折斤个人次份项条页\\-])").find(text)
        val dotDate = if (timeDetected) {
            Regex("(?<![\\d.vV版本第])(\\d{1,2})\\.(\\d{1,2})(?![\\d.元块万亿公里米斤%倍折岁度a-zA-Z])").find(text)
        } else null
        val relDaysFuture = Regex("(\\d{1,2}|[一二两三四五六七八九十]{1,2})\\s*天(?:以|之)?后").find(text)
        val relDaysPast = Regex("(\\d{1,2}|[一二两三四五六七八九十]{1,2})\\s*天前").find(text)
        val nextWeekMatch = Regex("下(?:周|星期|礼拜)([一二三四五六日天])").find(text)
        val thisWeekMatch = Regex("(?:本周|这周|周|星期|礼拜)([一二三四五六日天])").find(text)

        when {
            nextYearCnDate != null -> {
                val m = nextYearCnDate.groupValues[1].toIntOrNull()
                val d = nextYearCnDate.groupValues[2].toIntOrNull()
                safeLocalDate(today.year + 1, m, d)?.let { targetDate = it; dateDetected = true }
            }
            cnFullDate != null -> {
                val y = cnFullDate.groupValues[1].toIntOrNull()
                val m = cnFullDate.groupValues[2].toIntOrNull()
                val d = cnFullDate.groupValues[3].toIntOrNull()
                val candidate = safeLocalDate(y ?: today.year, m, d)?.let { ld ->
                    if (y == null && preferFuture && ld.isBefore(today)) ld.plusYears(1) else ld
                }
                if (candidate != null) { targetDate = candidate; dateDetected = true }
            }
            isoDate != null -> {
                val y = isoDate.groupValues[1].toIntOrNull()
                val m = isoDate.groupValues[2].toIntOrNull()
                val d = isoDate.groupValues[3].toIntOrNull()
                if (y != null && y in 2020..2099) {
                    safeLocalDate(y, m, d)?.let { targetDate = it; dateDetected = true }
                }
            }
            slashDate != null -> {
                val m = slashDate.groupValues[1].toIntOrNull()
                val d = slashDate.groupValues[2].toIntOrNull()
                val candidate = safeLocalDate(today.year, m, d)?.let { ld ->
                    if (preferFuture && ld.isBefore(today)) ld.plusYears(1) else ld
                }
                if (candidate != null) { targetDate = candidate; dateDetected = true }
            }
            dotDate != null -> {
                val m = dotDate.groupValues[1].toIntOrNull()
                val d = dotDate.groupValues[2].toIntOrNull()
                val candidate = safeLocalDate(today.year, m, d)?.let { ld ->
                    if (preferFuture && ld.isBefore(today)) ld.plusYears(1) else ld
                }
                if (candidate != null) { targetDate = candidate; dateDetected = true }
            }
            text.contains("大后天") -> { targetDate = today.plusDays(3); dateDetected = true }
            text.contains("后天") -> { targetDate = today.plusDays(2); dateDetected = true }
            text.contains("明天") || text.contains("明早") || text.contains("明晚") -> { targetDate = today.plusDays(1); dateDetected = true }
            text.contains("今晚") || text.contains("今天") || text.contains("今早") -> { targetDate = today; dateDetected = true }
            text.contains("大前天") -> { targetDate = today.minusDays(3); dateDetected = true }
            text.contains("前天") -> { targetDate = today.minusDays(2); dateDetected = true }
            text.contains("昨天") || text.contains("昨晚") || text.contains("昨早") -> { targetDate = today.minusDays(1); dateDetected = true }
            relDaysFuture != null && !hasDescriptorPrefix(text, relDaysFuture.range.first) -> {
                val days = parseChineseOrArabicInt(relDaysFuture.groupValues[1])?.coerceIn(1, 364)
                if (days != null) { targetDate = today.plusDays(days.toLong()); dateDetected = true }
            }
            relDaysPast != null && !hasDescriptorPrefix(text, relDaysPast.range.first) -> {
                val days = parseChineseOrArabicInt(relDaysPast.groupValues[1])?.coerceIn(1, 364)
                if (days != null) { targetDate = today.minusDays(days.toLong()); dateDetected = true }
            }
            nextWeekMatch != null -> {
                val dow = weekMap[nextWeekMatch.groupValues[1][0]] ?: DayOfWeek.MONDAY
                val nextMonday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
                targetDate = nextMonday.plusDays((dow.value - 1).toLong())
                dateDetected = true
            }
            thisWeekMatch != null -> {
                val dow = weekMap[thisWeekMatch.groupValues[1][0]] ?: DayOfWeek.MONDAY
                weekdayTarget = dow
                targetDate = today.with(TemporalAdjusters.nextOrSame(dow))
                dateDetected = true
            }
        }

        // 4. 若未匹配到精确时刻，尝试裸时段词（如「明天下午开会」「今晚提醒我」）
        if (!timeDetected) {
            when {
                text.contains("下午") || text.contains("傍晚") -> { hour = 14; timeDetected = true }
                text.contains("晚上") || text.contains("今晚") || text.contains("明晚") || text.contains("昨晚") -> { hour = 20; timeDetected = true }
                text.contains("中午") -> { hour = 12; timeDetected = true }
                text.contains("早上") || text.contains("上午") || text.contains("明早") || text.contains("今早") || text.contains("昨早") -> { hour = 9; timeDetected = true }
            }
        }

        // 5. 若仅说了时间没说日期：今天该时间未过则定今天，已过则顺延明天
        if (timeDetected && !dateDetected) {
            val todayCandidate = LocalDateTime.of(today, LocalTime.of(hour, minute))
            targetDate = if (!preferFuture || todayCandidate.isAfter(now)) today else today.plusDays(1)
        }

        // 6. 若说了「周X」且正好是今天，但解析出的具体时刻已过，则自动顺延至下周同日（不再硬编码 >= 22 点）
        if (weekdayTarget != null && preferFuture && targetDate == today) {
            val todayCandidate = LocalDateTime.of(today, LocalTime.of(hour, minute))
            if (!todayCandidate.isAfter(now)) {
                targetDate = targetDate.plusWeeks(1)
            }
        }

        val hasDetected = dateDetected || timeDetected
        val resultDt = LocalDateTime.of(targetDate, LocalTime.of(hour, minute))
        return ParsedReminder(
            title = text.ifEmpty { "日程强提醒" },
            dateTime = resultDt,
            hasDetectedTime = hasDetected,
            detectedSummary = if (hasDetected) formatSummary(resultDt, today) else null
        )
    }

    private fun hasDescriptorPrefix(text: String, matchStart: Int): Boolean {
        val before = text.substring(0, matchStart)
        return durationDescriptorPrefixRegex.containsMatchIn(before)
    }

    private fun detectRelativeOffset(text: String, now: LocalDateTime): LocalDateTime? {
        // 优先匹配 N个半小时后 / 过N个半小时（避免被「半小时后」抢先截断「一个半小时后」）
        Regex("(?:(\\d{1,2}|[一二两三四五六七八九十]{1,2})\\s*个半小时(?:以|之)?后|(?<![经已])过\\s*(\\d{1,2}|[一二两三四五六七八九十]{1,2})\\s*个半小时(?!前))")
            .findAll(text)
            .forEach { m ->
                if (!hasDescriptorPrefix(text, m.range.first)) {
                    val token = m.groupValues[1].ifEmpty { m.groupValues[2] }
                    val hrs = parseChineseOrArabicInt(token)
                    if (hrs != null && hrs in 1..72) {
                        return roundUpTo5Min(now.plusMinutes(hrs * 60L + 30L))
                    }
                }
            }
        // 半小时后 / 过半小时
        Regex("(?:(?<![经已])过\\s*半(?:个)?小时(?!前)|(?<![个\\d一二两三四五六七八九十])半(?:个)?小时(?:以|之)?后)").find(text)?.let { m ->
            if (!hasDescriptorPrefix(text, m.range.first)) {
                return roundUpTo5Min(now.plusMinutes(30))
            }
        }
        // N分钟后 / 过N分钟
        Regex("(?:(\\d{1,3}|[一二两三四五六七八九十]{1,3})\\s*分钟(?:以|之)?后|(?<![经已])过\\s*(\\d{1,3}|[一二两三四五六七八九十]{1,3})\\s*分钟(?!前))")
            .findAll(text)
            .forEach { m ->
                if (!hasDescriptorPrefix(text, m.range.first)) {
                    val token = m.groupValues[1].ifEmpty { m.groupValues[2] }
                    val mins = parseChineseOrArabicInt(token)
                    if (mins != null && mins in 1..720) {
                        return roundUpTo5Min(now.plusMinutes(mins.toLong()))
                    }
                }
            }
        // N小时后 / 过N小时
        Regex("(?:(\\d{1,2}|[一二两三四五六七八九十]{1,2})\\s*(?:个)?小时(?:以|之)?后|(?<![经已])过\\s*(\\d{1,2}|[一二两三四五六七八九十]{1,2})\\s*(?:个)?小时(?!前))")
            .findAll(text)
            .forEach { m ->
                if (!hasDescriptorPrefix(text, m.range.first)) {
                    val token = m.groupValues[1].ifEmpty { m.groupValues[2] }
                    val hrs = parseChineseOrArabicInt(token)
                    if (hrs != null && hrs in 1..72) {
                        return roundUpTo5Min(now.plusHours(hrs.toLong()))
                    }
                }
            }
        return null
    }

    private fun extractTimeOfDay(text: String): LocalTime? {
        // 规则 A：严格冒号时间 HH:mm / HH：mm（必须紧跟两位合法分钟 00..59，彻底杜绝「会议1：」「版本2.0：」「99:88」「16:9」）
        val colonRegex = Regex(
            "(凌晨|早上|早晨|清晨|上午|中午|下午|傍晚|晚上|今晚|明晚|昨晚|明早|今早|昨早)?\\s*(?<![\\d.])(\\d{1,2})[:：]([0-5]\\d)(?::[0-5]\\d)?(?!\\d)"
        )
        for (m in colonRegex.findAll(text)) {
            val period = m.groupValues[1]
            val rawHour = m.groupValues[2].toIntOrNull() ?: continue
            val rawMin = m.groupValues[3].toIntOrNull() ?: continue
            if (rawHour !in 0..23 || rawMin !in 0..59) continue
            val adjustedHour = applyLocalPeriod(rawHour, period)
            return LocalTime.of(adjustedHour, rawMin)
        }

        // 规则 B：中文/数字「点」时间（含「三点半」「十点一刻」「两点十五」「下午1点」，过滤口语、序号、星期字与「10点一起」类误吞）
        val dianRegex = Regex(
            "(凌晨|早上|早晨|清晨|上午|中午|下午|傍晚|晚上|今晚|明晚|昨晚|明早|今早|昨早)?\\s*(\\d{1,2}|(?<!周)(?<!星期)(?<!礼拜)(?:二十[一二三]?|十[一二三四五六七八九]|两|十|[一二三四五六七八九]))\\s*点(?:(半|一刻|三刻|整|钟)|((?:零[0-9](?!\\d)|[0-5]\\d(?!\\d)|零[一二三四五六七八九]|十[一二三四五六七八九]?|[二三四五]十[一二三四五六七八九]?)分?|(?:[1-9]|[一二三四五六七八九])分))?"
        )
        for (m in dianRegex.findAll(text)) {
            val period = m.groupValues[1]
            val hourToken = m.groupValues[2]
            val specialMin = m.groupValues[3]
            val numMinToken = m.groupValues[4]

            // 1. 过滤前缀（序号/数量/构词：第1点、有两点、版本2.0点等）
            if (period.isEmpty() && m.range.first > 0) {
                val prevChar = text[m.range.first - 1]
                if (prevChar.isDigit() || prevChar == '.' || prevChar in nonTimeDianPrefixChars) {
                    continue
                }
            }

            // 2. 过滤「一点」的口语误匹配（无时段且无分钟/整/钟后缀，如「一点也不」「一点事」）
            val hasExplicitMinOrSuffix = specialMin.isNotEmpty() || numMinToken.isNotEmpty()
            if ((hourToken == "一" || hourToken == "1") && period.isEmpty() && !hasExplicitMinOrSuffix) {
                continue
            }

            // 3. 无时段且无分钟后缀时，过滤后接非时间名词/助词（如「2点需要注意」「3点建议」）
            if (period.isEmpty() && !hasExplicitMinOrSuffix && m.range.last + 1 < text.length) {
                val after = text.substring(m.range.last + 1).trimStart()
                if (nonTimeDianFollowingRegex.containsMatchIn(after)) {
                    continue
                }
            }

            val rawHour = parseChineseOrArabicInt(hourToken) ?: continue
            if (rawHour !in 0..23) continue
            val rawMin = when {
                specialMin == "半" -> 30
                specialMin == "一刻" -> 15
                specialMin == "三刻" -> 45
                specialMin == "整" || specialMin == "钟" -> 0
                numMinToken.isNotEmpty() -> {
                    val parsedMin = parseChineseOrArabicInt(numMinToken.removeSuffix("分")) ?: continue
                    if (parsedMin !in 0..59) continue
                    parsedMin
                }
                else -> 0
            }

            val adjustedHour = applyLocalPeriod(rawHour, period)
            return LocalTime.of(adjustedHour, rawMin)
        }

        return null
    }

    private fun applyLocalPeriod(hour: Int, period: String): Int {
        return when (period) {
            "下午", "傍晚", "晚上", "今晚", "明晚", "昨晚" -> if (hour in 1..11) hour + 12 else hour
            "中午" -> if (hour in 1..5) hour + 12 else hour
            "凌晨" -> if (hour == 12) 0 else hour
            else -> hour
        }
    }

    private fun safeLocalDate(year: Int, month: Int?, day: Int?): LocalDate? {
        if (month == null || day == null) return null
        if (month !in 1..12) return null
        val maxDay = runCatching { LocalDate.of(year, month, 1).lengthOfMonth() }.getOrNull() ?: return null
        if (day !in 1..maxDay) return null
        return LocalDate.of(year, month, day)
    }

    fun roundUpTo5Min(dt: LocalDateTime): LocalDateTime {
        val rem = dt.minute % 5
        val adj = if (rem == 0) dt else dt.plusMinutes((5 - rem).toLong())
        return adj.withSecond(0).withNano(0)
    }

    fun formatSummary(dt: LocalDateTime, today: LocalDate = LocalDate.now()): String {
        val prefix = when (dt.toLocalDate()) {
            today -> "今天"
            today.plusDays(1) -> "明天"
            today.plusDays(2) -> "后天"
            today.minusDays(1) -> "昨天"
            today.minusDays(2) -> "前天"
            else -> dt.format(DateTimeFormatter.ofPattern("M月d日"))
        }
        return "$prefix ${dt.format(DateTimeFormatter.ofPattern("HH:mm"))}"
    }
}
