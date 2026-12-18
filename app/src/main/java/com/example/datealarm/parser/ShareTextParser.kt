package com.example.datealarm.parser

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class ParsedReminder(
    val title: String,
    val dateTime: LocalDateTime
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
        var targetDate: LocalDate = now.toLocalDate().plusDays(1)
        var hour = 9
        var minute = 0

        when {
            text.contains("今晚") || text.contains("今天") -> targetDate = now.toLocalDate()
            text.contains("明天") -> targetDate = now.toLocalDate().plusDays(1)
            text.contains("后天") -> targetDate = now.toLocalDate().plusDays(2)
            else -> {
                val nextWeekMatch = Regex("下周([一二三四五六日天])").find(text)
                if (nextWeekMatch != null) {
                    val dow = weekMap[nextWeekMatch.groupValues[1][0]] ?: DayOfWeek.MONDAY
                    val nextMonday = now.toLocalDate().with(TemporalAdjusters.next(DayOfWeek.MONDAY))
                    targetDate = nextMonday.plusDays((dow.value - 1).toLong())
                }
            }
        }

        val timeMatch = Regex("(\\d{1,2})\\s*(?::|：|点)\\s*(半|\\d{1,2})?").find(text)
        if (timeMatch != null) {
            hour = timeMatch.groupValues[1].toInt().coerceIn(0, 23)
            minute = when (val minPart = timeMatch.groupValues[2]) {
                "半" -> 30
                "" -> 0
                else -> minPart.toInt().coerceIn(0, 59)
            }
            val isPm = text.contains("下午") || text.contains("晚上") || text.contains("今晚")
            if (isPm && hour in 1..11) hour += 12
        } else {
            when {
                text.contains("下午") -> hour = 14
                text.contains("晚上") || text.contains("今晚") -> hour = 20
                text.contains("中午") -> hour = 12
            }
        }

        return ParsedReminder(
            title = text.ifEmpty { "日程强提醒" },
            dateTime = LocalDateTime.of(targetDate, LocalTime.of(hour, minute))
        )
    }
}
