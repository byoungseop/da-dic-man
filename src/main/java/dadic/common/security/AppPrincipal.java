package dadic.common.security;

import java.io.Serializable;

/** 세션에 담는 로그인 사용자. 권한과 상태는 요청마다 DB에서 다시 읽는다 */
public record AppPrincipal(Long userNo, String userId, String userName) implements Serializable {
}
