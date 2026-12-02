package dadic.common.security;

public final class SessionKeys {

    /** 마지막으로 고른 작업 회사 */
    public static final String WORK_CO = "dadic.workCo";

    /** 로그인할 때의 비밀번호 해시. 요청마다 DB 값과 비교해 달라지면 세션을 끝낸다(R-M-17) */
    public static final String PWD_FP = "dadic.pwdHash";

    private SessionKeys() {
    }
}
