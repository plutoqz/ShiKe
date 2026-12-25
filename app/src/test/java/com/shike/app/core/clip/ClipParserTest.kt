package com.shike.app.core.clip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipParserTest {

    @Test
    fun parsesDouyinShareTokenCleanly() {
        val raw = "7.43 复制打开抖音，看看【某某的作品】秋日傍晚的江风真好 https://v.douyin.com/iR2k9Xy/?utm_source=copy&iid=12345 复制此链接，打开Dou音搜索，直接观看视频！"
        val parsed = ClipParser.parseText(raw)

        assertEquals("DOUYIN", parsed.source)
        assertEquals("https://v.douyin.com/iR2k9Xy/", parsed.cleanUrl)
        assertTrue(parsed.title.contains("秋日傍晚的江风真好"))
        assertFalse(parsed.title.contains("7.43"))
    }

    @Test
    fun parsesXiaohongshuAndStripsTrackingParams() {
        val raw = "为什么越努力越内耗？ http://xhslink.com/a/abcDEF?xsec_token=secret123&xsec_source=pc_feed 复制本条信息，打开【小红书】App查看精彩内容！"
        val parsed = ClipParser.parseText(raw)

        assertEquals("XHS", parsed.source)
        assertEquals("http://xhslink.com/a/abcDEF", parsed.cleanUrl)
        assertEquals("为什么越努力越内耗？", parsed.title)
    }

    @Test
    fun parsesZhihuAndBilibili() {
        val zhihu = ClipParser.parseText("如何建立长期主义的个人知识库？ - 知乎 https://www.zhihu.com/question/123456?utm_medium=social")
        assertEquals("ZHIHU", zhihu.source)
        assertEquals("https://www.zhihu.com/question/123456", zhihu.cleanUrl)
        assertEquals("如何建立长期主义的个人知识库？", zhihu.title)

        val bili = ClipParser.parseText("【一条关于慢生活的纪录片】 https://b23.tv/xyz123?vd_source=abc&spm_id_from=333")
        assertEquals("BILI", bili.source)
        assertEquals("https://b23.tv/xyz123", bili.cleanUrl)
        assertTrue(bili.title.contains("慢生活的纪录片"))
    }
}
