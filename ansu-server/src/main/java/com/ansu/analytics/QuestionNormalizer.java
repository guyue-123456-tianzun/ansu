package com.ansu.analytics;

/** 重复提问归一化：全角转半角、转小写，只保留字母与数字（空白、中英文标点与符号全部剔除）。 */
public final class QuestionNormalizer {

    private QuestionNormalizer() {
    }

    public static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '\u3000') {
                c = ' ';
            } else if (c >= '\uFF01' && c <= '\uFF5E') {
                c = (char) (c - 0xFEE0);
            }
            char lower = Character.toLowerCase(c);
            if (Character.isLetterOrDigit(lower)) {
                sb.append(lower);
            }
        }
        return sb.toString();
    }
}