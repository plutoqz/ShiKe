package com.shike.app.core.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GeoCoordinateTest {

    @Test
    fun convertsChinaMainlandWgs84ToGcj02AndLeavesOverseasUntouched() {
        // Hangzhou West Lake (WGS-84)
        val wgsLat = 30.2590
        val wgsLng = 120.1302
        val (gcjLat, gcjLng) = GeoCoordinateTransform.wgs84ToGcj02(wgsLat, wgsLng)

        assertTrue(GeoCoordinateTransform.isInChinaMainlandBounds(wgsLat, wgsLng))
        // GCJ-02 offset in East China is roughly a few thousandths of a degree (~300-600m)
        assertTrue(abs(gcjLat - wgsLat) in 0.0005..0.006)
        assertTrue(abs(gcjLng - wgsLng) in 0.001..0.008)

        // Tokyo (outside China bounds -> untouched)
        val (tokyoLat, tokyoLng) = GeoCoordinateTransform.wgs84ToGcj02(35.6762, 139.6503)
        assertEquals(35.6762, tokyoLat, 1e-9)
        assertEquals(139.6503, tokyoLng, 1e-9)

        // Taipei (Taiwan excluded from GCJ-02 offset)
        assertFalse(GeoCoordinateTransform.isInChinaMainlandBounds(25.0330, 121.5654))
        val (tpLat, tpLng) = GeoCoordinateTransform.wgs84ToGcj02(25.0330, 121.5654)
        assertEquals(25.0330, tpLat, 1e-9)
        assertEquals(121.5654, tpLng, 1e-9)

        // Display coordinate honors layer flag
        val raw = GeoCoordinateTransform.toDisplayCoordinate(wgsLat, wgsLng, usesGcj02 = false)
        assertEquals(wgsLat, raw.first, 1e-9)
        assertEquals(wgsLng, raw.second, 1e-9)
    }

    @Test
    fun looksUpBroadChinesePrefecturesAndGlobalCitiesAccurately() {
        assertTrue(GeoCoordinateDatabase.supportedCityCount >= 350)

        val hangzhou = GeoCoordinateDatabase.lookup("杭州市")
        assertNotNull(hangzhou)
        assertEquals(30.27, hangzhou!!.first, 0.1)
        assertEquals(120.15, hangzhou.second, 0.1)

        // Prefecture-level cities & autonomous prefectures not in the legacy 90-city list
        assertNotNull(GeoCoordinateDatabase.lookup("湛江市"))
        assertNotNull(GeoCoordinateDatabase.lookup("黔东南苗族侗族自治州"))
        assertNotNull(GeoCoordinateDatabase.lookup("延边朝鲜族自治州"))
        assertNotNull(GeoCoordinateDatabase.lookup("景德镇"))
        assertNotNull(GeoCoordinateDatabase.lookup("伊犁哈萨克自治州"))

        // International cities
        val kyoto = GeoCoordinateDatabase.lookup("京都")
        assertNotNull(kyoto)
        assertEquals(35.01, kyoto!!.first, 0.1)
        assertNotNull(GeoCoordinateDatabase.lookup("伦敦"))
        assertNotNull(GeoCoordinateDatabase.lookup("纽约"))
    }
}
