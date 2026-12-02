package dadic.common;

import java.util.Locale;
import java.util.regex.Pattern;

/** 사용자 아이디(회사 이메일) 규칙. R-M-32 */
public final class IdPolicy {

    private static final int MAX_LENGTH = 100;
    private static final Pattern EMAIL = Pattern.compile("^[a-z0-9._%+-]+@[a-z0-9-]+(\\.[a-z0-9-]+)+$");

    private IdPolicy() {
    }

    public static String normalize(String raw) {
        return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
    }

    /** 정규화한 값이 이메일 형식이고 100자 이하이면 true */
    public static boolean isValid(String normalized) {
        return normalized != null && normalized.length() <= MAX_LENGTH && EMAIL.matcher(normalized).matches();
    }
}
