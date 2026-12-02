package dadic.common;

import java.nio.charset.StandardCharsets;

/** 비밀번호 규칙. R-M-9: 영문자로 시작하고 숫자와 특수문자를 1자 이상 포함, 72바이트 이하 */
public final class PasswordPolicy {

    private static final int MAX_BYTES = 72;

    private PasswordPolicy() {
    }

    /** 규칙을 지키면 null, 어기면 안내 문구 */
    public static String check(String password) {
        if (password == null || password.isEmpty()) {
            return "비밀번호를 입력하세요.";
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            return "비밀번호는 72바이트 이하여야 합니다.";
        }
        char first = password.charAt(0);
        boolean startsWithLetter = (first >= 'a' && first <= 'z') || (first >= 'A' && first <= 'Z');
        boolean hasDigit = false;
        boolean hasSpecial = false;
        for (int i = 0; i < password.length(); i++) {
            char c = password.charAt(i);
            if (Character.isDigit(c)) {
                hasDigit = true;
            } else if (!Character.isLetter(c) && !Character.isWhitespace(c)) {
                hasSpecial = true;
            }
        }
        if (!startsWithLetter || !hasDigit || !hasSpecial) {
            return "비밀번호는 영문자로 시작하고 숫자와 특수문자를 1자 이상 포함해야 합니다.";
        }
        return null;
    }
}
