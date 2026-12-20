package com.example.datealarm.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ShareTextParserTest {
    // 基准时间：2026-12-20（周日）22:10
    private val baseNow = LocalDateTime.of(2026, 12, 20, 22, 10)

    private fun assertParsed(
        input: String,
        expected: LocalDateTime,
        preferFuture: Boolean = true
    ) {
        val result = ShareTextParser.parse(input, now = baseNow, preferFuture = preferFuture)
        assertTrue("应该识别出时间: $input", result.hasDetectedTime)
        assertEquals("时间不匹配: $input", expected, result.dateTime)
    }

    private fun assertNotDetected(input: String) {
        val result = ShareTextParser.parse(input, now = baseNow, preferFuture = true)
        assertFalse("不应误识别为时间: $input -> ${result.detectedSummary}", result.hasDetectedTime)
    }

    @Test
    fun `negative cases - descriptive durations and colloquial phrases must NOT trigger`() {
        val falseCases = listOf(
            "高速确实快，不到四十分钟",
            "花了半小时才到公司",
            "已经过去两个小时了",
            "开会大概40分钟",
            "走了十多分钟",
            "车程只要15分钟",
            "会议1：请大家准备好材料",
            "版本2.0：优化了首页流畅度",
            "取件码 99:88",
            "屏幕比例 16:9",
            "订单号 12:3456",
            "有两点需要注意",
            "第一点：先核对接口文档",
            "这个方案一点也不靠谱",
            "价格 12.5元 挺划算",
            "全程 12.5公里",
            "重点关注用户体验",
            "快点出门吧",
            "早点休息"
        )
        falseCases.forEach { assertNotDetected(it) }
    }

    @Test
    fun `positive cases - Chinese numerals and relative triggers`() {
        assertParsed("明天下午三点半开会", LocalDateTime.of(2026, 12, 21, 15, 30))
        assertParsed("今晚十一点吃夜宵", LocalDateTime.of(2026, 12, 20, 23, 0))
        assertParsed("下周二十点一刻产品评审", LocalDateTime.of(2026, 12, 22, 10, 15))
        assertParsed("后天下午两点十五汇报", LocalDateTime.of(2026, 12, 22, 14, 15))
        assertParsed("明天一点半出发", LocalDateTime.of(2026, 12, 21, 1, 30))
        assertParsed("明天下午一点出发", LocalDateTime.of(2026, 12, 21, 13, 0))
        assertParsed("四十分钟后提醒我关火", LocalDateTime.of(2026, 12, 20, 22, 50))
        assertParsed("过十分钟叫我", LocalDateTime.of(2026, 12, 20, 22, 20))
        assertParsed("半小时后喝水", LocalDateTime.of(2026, 12, 20, 22, 40))
        assertParsed("两小时后检查服务状态", LocalDateTime.of(2026, 12, 21, 0, 10))
        assertParsed("一个半小时后关灯", LocalDateTime.of(2026, 12, 20, 23, 40))
        assertParsed("明天上午10点一起吃饭", LocalDateTime.of(2026, 12, 21, 10, 0))
        assertParsed("周二十一点开会", LocalDateTime.of(2026, 12, 22, 11, 0))
        assertParsed("明天二十点开直播", LocalDateTime.of(2026, 12, 21, 20, 0))
        assertParsed("明天10点零5分出发", LocalDateTime.of(2026, 12, 21, 10, 5))
    }

    @Test
    fun `positive cases - digital dates, next year, and weekdays`() {
        assertParsed("2026-12-25 14:30 提交年终总结", LocalDateTime.of(2026, 12, 25, 14, 30))
        assertParsed("12/25 15:00 部门聚餐", LocalDateTime.of(2026, 12, 25, 15, 0))
        assertParsed("12.25 下午3点发邮件", LocalDateTime.of(2026, 12, 25, 15, 0))
        assertParsed("明年5月1日上午9点抢票", LocalDateTime.of(2027, 5, 1, 9, 0))
        // 周日 22:10 说「周日 23:00」未过期，不应被硬编码推迟到下周
        assertParsed("周日 23:00 交作业", LocalDateTime.of(2026, 12, 20, 23, 0))
        // 周日 22:10 说「周日 10:00」已过期，自动顺延到下周日
        assertParsed("周日 10:00 复盘", LocalDateTime.of(2026, 12, 27, 10, 0))
    }

    @Test
    fun `mixed traps - skip noise and bind local period accurately`() {
        // 上午10点不能被后文的「下午」污染成 22:00
        assertParsed("明天上午10点开会，下午出差", LocalDateTime.of(2026, 12, 21, 10, 0))
        // 忽略「会议1：」找到真正的「下午3点」
        assertParsed("会议1：明天下午3点评审", LocalDateTime.of(2026, 12, 21, 15, 0))
        // 忽略「有两点需要注意」找到真正的「上午10点」
        assertParsed("有两点需要注意，明天上午10点开会", LocalDateTime.of(2026, 12, 21, 10, 0))
        // 忽略「版本2.0：」找到真正的「9:30」
        assertParsed("版本2.0：后天早上9:30发布", LocalDateTime.of(2026, 12, 22, 9, 30))
        // 忽略「不到四十分钟」找到真正的「明天下午3点半」
        assertParsed("高速确实快不到四十分钟，明天下午3点半再出发", LocalDateTime.of(2026, 12, 21, 15, 30))
    }

    @Test
    fun `record-only past dates and WeChat transcript cleaning`() {
        val past = ShareTextParser.parse("昨天排查线上支付回调问题", now = baseNow, preferFuture = false)
        assertTrue(past.hasDetectedTime)
        assertEquals(2026, past.dateTime.year)
        assertEquals(12, past.dateTime.monthValue)
        assertEquals(19, past.dateTime.dayOfMonth)

        assertParsed("昨晚8点吃火锅", LocalDateTime.of(2026, 12, 19, 20, 0), preferFuture = false)

        val transcript = """
            · 张三
            2026-12-20 16:30:12
            [图片]
            明天下午3点记得参加设计评审 [呲牙]
        """.trimIndent()
        val parsed = ShareTextParser.parse(transcript, now = baseNow)
        assertTrue(parsed.hasDetectedTime)
        assertEquals(LocalDateTime.of(2026, 12, 21, 15, 0), parsed.dateTime)
        assertTrue(parsed.title.contains("😁"))
        assertFalse(parsed.title.contains("16:30:12"))
    }
}
