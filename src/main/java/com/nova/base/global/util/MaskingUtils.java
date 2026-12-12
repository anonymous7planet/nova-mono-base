package com.nova.base.global.util;

/**
 * 개인정보 마스킹 유틸. 로그나 화면에 개인정보를 그대로 노출하지 않을 때 사용.
 */
public final class MaskingUtils {

    private static final char MASK = '*';

    private MaskingUtils() {
    }

    /** hong@nova.com → ho**@nova.com */
    public static String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return email;
        }
        int at = email.indexOf('@');
        String local = email.substring(0, at);
        int visible = Math.min(2, local.length());
        return local.substring(0, visible) + repeat(local.length() - visible) + email.substring(at);
    }

    /** 홍길동 → 홍*동, 홍길 → 홍*, 남궁길동 → 남**동 */
    public static String maskName(String name) {
        if (name == null || name.length() < 2) {
            return name;
        }
        if (name.length() == 2) {
            return name.charAt(0) + String.valueOf(MASK);
        }
        return name.charAt(0) + repeat(name.length() - 2) + name.charAt(name.length() - 1);
    }

    /** 010-1234-5678 → 010-****-5678, 01012345678 → 010****5678 */
    public static String maskPhone(String phone) {
        if (phone == null) {
            return null;
        }
        String digits = phone.replaceAll("\\D", "");
        if (digits.length() < 10) {
            return phone;
        }
        String head = digits.substring(0, 3);
        String middle = repeat(digits.length() - 7);
        String tail = digits.substring(digits.length() - 4);
        return phone.contains("-") ? head + "-" + middle + "-" + tail : head + middle + tail;
    }

    private static String repeat(int count) {
        return String.valueOf(MASK).repeat(Math.max(0, count));
    }
}
