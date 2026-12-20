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

    // 微信内置文本表情 [xxx] -> 标准 Unicode Emoji 映射表
    private val weChatEmojiMap = mapOf(
        "[微笑]" to "🙂",
        "[撇嘴]" to "😒",
        "[色]" to "😍",
        "[发呆]" to "😳",
        "[得意]" to "😎",
        "[流泪]" to "😢",
        "[害羞]" to "😊",
        "[闭嘴]" to "🤐",
        "[睡]" to "😴",
        "[大哭]" to "😭",
        "[尴尬]" to "😅",
        "[发怒]" to "😡",
        "[调皮]" to "😜",
        "[呲牙]" to "😁",
        "[惊讶]" to "😮",
        "[难过]" to "☹️",
        "[囧]" to "😖",
        "[抓狂]" to "😫",
        "[吐]" to "🤮",
        "[偷笑]" to "🤭",
        "[愉快]" to "😄",
        "[白眼]" to "🙄",
        "[翻白眼]" to "🙄",
        "[傲慢]" to "😤",
        "[困]" to "😪",
        "[惊恐]" to "😱",
        "[流汗]" to "😓",
        "[憨笑]" to "😃",
        "[悠闲]" to "😌",
        "[奋斗]" to "💪",
        "[咒骂]" to "🤬",
        "[疑问]" to "❓",
        "[嘘]" to "🤫",
        "[晕]" to "😵",
        "[衰]" to "😩",
        "[骷髅]" to "💀",
        "[敲打]" to "🔨",
        "[再见]" to "👋",
        "[擦汗]" to "😥",
        "[抠鼻]" to "🤔",
        "[鼓掌]" to "👏",
        "[坏笑]" to "😏",
        "[右哼哼]" to "😤",
        "[左哼哼]" to "😤",
        "[鄙视]" to "😒",
        "[委屈]" to "🥺",
        "[快哭了]" to "😢",
        "[阴险]" to "😈",
        "[亲亲]" to "😘",
        "[可怜]" to "🥺",
        "[笑脸]" to "😄",
        "[生病]" to "🤒",
        "[脸红]" to "😳",
        "[破涕为笑]" to "😂",
        "[恐惧]" to "😨",
        "[失望]" to "😞",
        "[无语]" to "😑",
        "[嘿哈]" to "😆",
        "[捂脸]" to "🤦",
        "[奸笑]" to "😏",
        "[机智]" to "🤓",
        "[皱眉]" to "😟",
        "[耶]" to "✌️",
        "[吃瓜]" to "🍉",
        "[加油]" to "💪",
        "[汗]" to "😅",
        "[天啊]" to "😱",
        "[Emm]" to "🤔",
        "[社会社会]" to "😎",
        "[旺柴]" to "🐶",
        "[好的]" to "👌",
        "[打脸]" to "🤦",
        "[哇]" to "🤩",
        "[叹气]" to "😮‍💨",
        "[让我看看]" to "👀",
        "[666]" to "👍",
        "[苦涩]" to "🥲",
        "[裂开]" to "💔",
        "[菜刀]" to "🔪",
        "[西瓜]" to "🍉",
        "[啤酒]" to "🍺",
        "[咖啡]" to "☕",
        "[猪头]" to "🐷",
        "[玫瑰]" to "🌹",
        "[凋谢]" to "🥀",
        "[嘴唇]" to "💋",
        "[爱心]" to "❤️",
        "[心碎]" to "💔",
        "[蛋糕]" to "🎂",
        "[炸弹]" to "💣",
        "[便便]" to "💩",
        "[月亮]" to "🌙",
        "[太阳]" to "☀️",
        "[拥抱]" to "🤗",
        "[强]" to "👍",
        "[弱]" to "👎",
        "[握手]" to "🤝",
        "[胜利]" to "✌️",
        "[抱拳]" to "🙏",
        "[勾引]" to "🤙",
        "[拳头]" to "✊",
        "[OK]" to "👌",
        "[合十]" to "🙏",
        "[庆祝]" to "🎉",
        "[礼物]" to "🎁",
        "[红包]" to "🧧",
        "[发]" to "🀄",
        "[福]" to "🧧",
        "[烟花]" to "🎆",
        "[爆竹]" to "🧨"
    )

    private val emojiRegex = Regex("\\[[^\\]]{1,8}\\]")

    fun convertWeChatEmojis(rawText: String): String {
        return emojiRegex.replace(rawText) { match ->
            weChatEmojiMap[match.value] ?: match.value
        }
    }

    fun parse(rawText: String, now: LocalDateTime = LocalDateTime.now()): ParsedReminder {
        val text = convertWeChatEmojis(rawText.trim())
        val today = now.toLocalDate()
        var targetDate: LocalDate = today.plusDays(1)
        var hour = 9
        var minute = 0
        var dateDetected = false
        var timeDetected = false

        // 1. 优先识别相对倒计时（如「半小时后」「30分钟后」「2小时后」）
        val relMinMatch = Regex("(\\d{1,3})\\s*分钟后").find(text)
        val relHourMatch = Regex("(\\d{1,2})\\s*(?:个)?小时后").find(text)
        if (text.contains("半小时后") || text.contains("半个小时后")) {
            val dt = roundToNearest5Min(now.plusMinutes(30))
            return ParsedReminder(
                title = text.ifEmpty { "日程强提醒" },
                dateTime = dt,
                hasDetectedTime = true,
                detectedSummary = formatSummary(dt, today)
            )
        } else if (relMinMatch != null) {
            val mins = relMinMatch.groupValues[1].toLongOrNull()?.coerceIn(1, 720) ?: 10L
            val dt = roundToNearest5Min(now.plusMinutes(mins))
            return ParsedReminder(
                title = text.ifEmpty { "日程强提醒" },
                dateTime = dt,
                hasDetectedTime = true,
                detectedSummary = formatSummary(dt, today)
            )
        } else if (relHourMatch != null) {
            val hrs = relHourMatch.groupValues[1].toLongOrNull()?.coerceIn(1, 72) ?: 1L
            val dt = roundToNearest5Min(now.plusHours(hrs))
            return ParsedReminder(
                title = text.ifEmpty { "日程强提醒" },
                dateTime = dt,
                hasDetectedTime = true,
                detectedSummary = formatSummary(dt, today)
            )
        }

        // 2. 识别日期（明确月日 / 相对天 / 星期）
        val explicitCnDate = Regex("(?:(\\d{4})年)?(\\d{1,2})月(\\d{1,2})[日号]").find(text)
        val relDaysMatch = Regex("(\\d{1,2})\\s*天后").find(text)
        val nextWeekMatch = Regex("下(?:周|星期)([一二三四五六日天])").find(text)
        val thisWeekMatch = Regex("(?:本周|这周|周|星期)([一二三四五六日天])").find(text)

        when {
            explicitCnDate != null -> {
                val y = explicitCnDate.groupValues[1].toIntOrNull()
                val m = explicitCnDate.groupValues[2].toInt().coerceIn(1, 12)
                val d = explicitCnDate.groupValues[3].toInt().coerceIn(1, 31)
                val candidate = runCatching {
                    val yr = y ?: today.year
                    var ld = LocalDate.of(yr, m, d.coerceAtMost(LocalDate.of(yr, m, 1).lengthOfMonth()))
                    if (y == null && ld.isBefore(today)) ld = ld.plusYears(1)
                    ld
                }.getOrNull()
                if (candidate != null) {
                    targetDate = candidate
                    dateDetected = true
                }
            }
            text.contains("大后天") -> { targetDate = today.plusDays(3); dateDetected = true }
            text.contains("后天") -> { targetDate = today.plusDays(2); dateDetected = true }
            text.contains("明天") || text.contains("明早") || text.contains("明晚") -> { targetDate = today.plusDays(1); dateDetected = true }
            text.contains("今晚") || text.contains("今天") || text.contains("今早") -> { targetDate = today; dateDetected = true }
            relDaysMatch != null -> {
                val days = relDaysMatch.groupValues[1].toLongOrNull()?.coerceIn(1, 89) ?: 1L
                targetDate = today.plusDays(days)
                dateDetected = true
            }
            nextWeekMatch != null -> {
                val dow = weekMap[nextWeekMatch.groupValues[1][0]] ?: DayOfWeek.MONDAY
                val nextMonday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
                targetDate = nextMonday.plusDays((dow.value - 1).toLong())
                dateDetected = true
            }
            thisWeekMatch != null -> {
                val dow = weekMap[thisWeekMatch.groupValues[1][0]] ?: DayOfWeek.MONDAY
                var candidate = today.with(TemporalAdjusters.nextOrSame(dow))
                if (candidate == today && now.hour >= 22) candidate = candidate.plusWeeks(1)
                targetDate = candidate
                dateDetected = true
            }
        }

        // 3. 识别具体时间点（HH:mm / H点半 / H点M分 / 下午 / 晚上）
        val timeMatch = Regex("(\\d{1,2})\\s*(?::|：|点)\\s*(半|\\d{1,2})?").find(text)
        if (timeMatch != null) {
            hour = timeMatch.groupValues[1].toInt().coerceIn(0, 23)
            minute = when (val minPart = timeMatch.groupValues[2]) {
                "半" -> 30
                "" -> 0
                else -> minPart.toInt().coerceIn(0, 59)
            }
            val isPm = text.contains("下午") || text.contains("晚上") || text.contains("今晚") || text.contains("明晚") || text.contains("傍晚")
            if (isPm && hour in 1..11) hour += 12
            timeDetected = true
            // 仅说了具体时间点没说日期：若今天该时间还没过则定今天，已过则定明天
            if (!dateDetected) {
                val todayCandidate = LocalDateTime.of(today, LocalTime.of(hour, minute))
                targetDate = if (todayCandidate.isAfter(now)) today else today.plusDays(1)
            }
        } else {
            when {
                text.contains("下午") -> { hour = 14; timeDetected = true }
                text.contains("晚上") || text.contains("今晚") || text.contains("明晚") -> { hour = 20; timeDetected = true }
                text.contains("中午") -> { hour = 12; timeDetected = true }
                text.contains("早上") || text.contains("上午") || text.contains("明早") || text.contains("今早") -> { hour = 9; timeDetected = true }
            }
            if (timeDetected && !dateDetected) {
                val todayCandidate = LocalDateTime.of(today, LocalTime.of(hour, minute))
                targetDate = if (todayCandidate.isAfter(now)) today else today.plusDays(1)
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

    private fun roundToNearest5Min(dt: LocalDateTime): LocalDateTime {
        val rem = dt.minute % 5
        val adj = if (rem == 0) dt else dt.plusMinutes((5 - rem).toLong())
        return adj.withSecond(0).withNano(0)
    }

    private fun formatSummary(dt: LocalDateTime, today: LocalDate): String {
        val prefix = when (dt.toLocalDate()) {
            today -> "今天"
            today.plusDays(1) -> "明天"
            today.plusDays(2) -> "后天"
            else -> dt.format(DateTimeFormatter.ofPattern("M月d日"))
        }
        return "$prefix ${dt.format(DateTimeFormatter.ofPattern("HH:mm"))}"
    }
}
