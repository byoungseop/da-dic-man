package dadic.common;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** 일자는 DB에 yyyyMMdd(char 8)로, 화면과 API에는 yyyy-MM-dd로 주고받는다 */
public final class DatePolicy {

    private static final DateTimeFormatter YMD = DateTimeFormatter.BASIC_ISO_DATE;

    private DatePolicy() {
    }

    public static String today(Clock clock) {
        return LocalDate.now(clock).format(YMD);
    }

    /** yyyy-MM-dd를 yyyyMMdd로. 형식이 틀리면 null */
    public static String fromIso(String iso) {
        if (iso == null) {
            return null;
        }
        try {
            return LocalDate.parse(iso.trim()).format(YMD);
        } catch (DateTimeException e) {
            return null;
        }
    }

    public static String toIso(String ymd) {
        return LocalDate.parse(ymd, YMD).toString();
    }
}
