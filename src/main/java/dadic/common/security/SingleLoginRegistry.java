package dadic.common.security;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.stereotype.Component;

/** 같은 계정은 나중 로그인만 유지한다(R-M-17). 애플리케이션 1대 운영을 전제로 서버 메모리에 둔다 */
@Component
public class SingleLoginRegistry {

    private final ConcurrentMap<Long, String> current = new ConcurrentHashMap<>();

    public void register(Long userNo, String sessionId) {
        current.put(userNo, sessionId);
    }

    public boolean isCurrent(Long userNo, String sessionId) {
        return sessionId != null && sessionId.equals(current.get(userNo));
    }
}
