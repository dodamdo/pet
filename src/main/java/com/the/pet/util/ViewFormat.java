package com.the.pet.util;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Locale;

/**
 * 화면 표시용 포맷 도우미. 템플릿에서 ${@fmt.phone(...)} 처럼 사용합니다.
 */
@Component("fmt")
public class ViewFormat {

    @Value("${oracle.object-storage.namespace:ax6zqcd108vv}")
    private String namespace;

    @Value("${oracle.object-storage.bucket-name:dodam}")
    private String bucket;

    /** 전화번호 표시: DB에는 010 을 뺀 숫자(예: 12345678)로 저장되어 있음 */
    public static String formatPhone(Object raw) {
        if (raw == null) return "";
        String d = raw.toString().replaceAll("\\D", "");
        if (d.isEmpty()) return "";
        if (d.length() == 7 || d.length() == 8) {
            d = "0".repeat(8 - d.length()) + d;
            return "010-" + d.substring(0, 4) + "-" + d.substring(4);
        }
        if (d.length() == 10 && d.startsWith("10")) d = "0" + d;
        if (d.length() == 11) return d.substring(0, 3) + "-" + d.substring(3, 7) + "-" + d.substring(7);
        return raw.toString();
    }

    public String phone(Object raw) {
        return formatPhone(raw);
    }

    public String tel(Object raw) {
        return "tel:" + formatPhone(raw).replaceAll("\\D", "");
    }

    public String won(Number n) {
        return NumberFormat.getInstance(Locale.KOREA).format(n == null ? 0 : n) + "원";
    }

    public String num(Number n) {
        return NumberFormat.getInstance(Locale.KOREA).format(n == null ? 0 : n);
    }

    /** 2026-12-05 → 12.5 (토) */
    public String day(LocalDate d) {
        if (d == null) return "";
        return d.getMonthValue() + "." + d.getDayOfMonth() + " (" + d.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.KOREAN) + ")";
    }

    /** 2026-12-05 → 2026.12.5 (토) */
    public String fullDay(LocalDate d) {
        if (d == null) return "";
        return d.getYear() + "." + day(d);
    }

    /** 오브젝트 스토리지 사진 주소 */
    public String photo(String name) {
        if (name == null || name.isBlank() || "default-pet.jpg".equals(name)) return "/images/default-pet.jpg";
        if (name.startsWith("http")) return name;
        return "https://objectstorage.ap-chuncheon-1.oraclecloud.com/n/" + namespace + "/b/" + bucket + "/o/" + name;
    }

    /** null, ".", "없음" 등 의미 없는 값 정리 */
    public String text(String s) {
        if (s == null) return "";
        String t = s.trim();
        if (t.equals(".") || t.equals("없음") || t.equals("-") || t.equalsIgnoreCase("null")) return "";
        return t;
    }

    public boolean has(String s) {
        return !text(s).isEmpty();
    }
}
