package com.inu.jeongbobada.global.common;

// 검색어의 %, _가 LIKE 와일드카드로 해석되면 '%' 한 글자로 전체가 검색된다. 쿼리의 escape '\\'와 짝을 이룬다
public final class LikePattern {

    private LikePattern() {
    }

    public static String escape(String keyword) {
        return keyword
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_");
    }
}
