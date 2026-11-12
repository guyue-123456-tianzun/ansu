package com.ansu.common;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public final class TimeUtil {

    public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");

    private TimeUtil() {
    }

    public static String iso(LocalDateTime ts) {
        return ts == null ? null : ts.atZone(ZONE).format(ISO);
    }

    public static String shortTime(LocalDateTime ts) {
        return ts == null ? "" : ts.format(DateTimeFormatter.ofPattern("HH:mm:ss"));
    }

    /** JdbcTemplate 取 DATETIME 列可能给 LocalDateTime 也可能给 Timestamp，统一转换。 */
    public static LocalDateTime toLocal(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDateTime localDateTime) {
            return localDateTime;
        }
        if (value instanceof java.sql.Timestamp timestamp) {
            return timestamp.toLocalDateTime();
        }
        if (value instanceof java.util.Date date) {
            return LocalDateTime.ofInstant(date.toInstant(), ZONE);
        }
        return null;
    }
}
