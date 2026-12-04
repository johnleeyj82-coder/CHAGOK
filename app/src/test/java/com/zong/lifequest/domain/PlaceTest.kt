package com.zong.lifequest.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaceTest {
    @Test fun seoulJibun() = assertEquals("서울 강남구 역삼동", placeName("대한민국 서울특별시 강남구 역삼동 123-4"))
    @Test fun roadAddressStopsAtRoad() = assertEquals("서울 강남구", placeName("대한민국 서울특별시 강남구 테헤란로 152"))
    @Test fun provinceKeepsThree() = assertEquals("경기 성남시 분당구", placeName("대한민국 경기도 성남시 분당구 정자동 1"))
    @Test fun fallbackToFields() = assertEquals("부산 해운대구 우동", placeName(null, "부산광역시", null, "해운대구", "우동"))
    @Test fun numberedDong() = assertEquals("서울 강남구 역삼1동", placeName("대한민국 서울특별시 강남구 역삼1동 123"))
    @Test fun nothing() = assertEquals("", placeName("", null, null, null, null))
}
