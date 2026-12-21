package com.ansu.analytics;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** 导出脱敏：原文中的手机号/证件号/长数字/房号，以及提问人按出现顺序编号。 */
public final class PiiMasker {

    private static final Pattern ID_CARD = Pattern.compile("(?<![0-9A-Za-z])\\d{17}[0-9Xx](?![0-9A-Za-z])");
    private static final Pattern PHONE = Pattern.compile("(?<!\\d)1[3-9]\\d{9}(?!\\d)");
    private static final Pattern LONG_DIGITS = Pattern.compile("(?<!\\d)\\d{11,}(?!\\d)");
    private static final Pattern ROOM_WITH_BUILDING = Pattern.compile("(\\d{1,2}号楼)?\\s*\\d{1,2}[-－]\\d{3}\\s*(宿舍|室|寝)?");
    private static final Pattern ROOM_WITH_UNIT = Pattern.compile("\\d{3,4}\\s*(宿舍|室|寝室)");

    private PiiMasker() {
    }

    public static String maskText(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        String out = ID_CARD.matcher(text).replaceAll("***");
        out = PHONE.matcher(out).replaceAll("***");
        out = LONG_DIGITS.matcher(out).replaceAll("***");
        out = ROOM_WITH_BUILDING.matcher(out).replaceAll("***");
        out = ROOM_WITH_UNIT.matcher(out).replaceAll("***");
        return out;
    }

    /** 同一导出文件内稳定地把提问人映射为 学生01、学生02… */
    public static final class AskerAnonymizer {
        private final Map<String, String> seen = new HashMap<>();

        public String mask(String name) {
            String key = name == null || name.isBlank() ? "学生" : name;
            return seen.computeIfAbsent(key, k -> String.format("学生%02d", seen.size() + 1));
        }
    }
}