package com.ansu.analytics;

import java.util.List;

/** CSV 写出：RFC 4180 引号转义 + 公式注入前缀 + UTF-8 BOM 常量。 */
public final class CsvWriter {

    public static final char BOM = '\uFEFF';
    public static final String CRLF = "\r\n";

    private CsvWriter() {
    }

    public static String cell(String value) {
        if (value == null) {
            return "\"\"";
        }
        String v = value;
        if (!v.isEmpty()) {
            char c = v.charAt(0);
            if (c == '=' || c == '+' || c == '-' || c == '@' || c == '\t' || c == '\r') {
                v = "'" + v;
            }
        }
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }

    public static String row(List<String> cells) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(cell(cells.get(i)));
        }
        sb.append(CRLF);
        return sb.toString();
    }
}