package dadic.command;

import java.io.Console;
import java.util.Arrays;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import dadic.command.service.AdminCommandService;
import dadic.command.service.AdminCommandService.ApplyResult;
import dadic.command.service.AdminCommandService.Kind;
import dadic.common.IdPolicy;
import dadic.common.PasswordPolicy;

/**
 * 설치 서버에서 `java -jar dadic.jar admin 아이디`로 실행한다. 웹 서버를 띄우지 않는다.
 * 비밀번호는 대화형 터미널에서만 숨겨서 입력받는다(인자, 파일, 환경 변수로 받지 않음).
 * 종료 코드: 0 성공, 1 실행하지 않음, 2 오류
 */
@Component
@Profile("admin-command")
public class AdminCommand implements CommandLineRunner, ExitCodeGenerator {

    private static final Logger LOG = LoggerFactory.getLogger("dadic.command");
    private static final int MAX_TRIES = 3;

    private final AdminCommandService service;
    private int exitCode = 2;

    public AdminCommand(AdminCommandService service) {
        this.service = service;
    }

    @Override
    public void run(String... args) {
        try {
            exitCode = execute(args);
        } catch (Exception e) {
            System.out.println("오류가 발생했습니다. 설정과 로그를 확인하세요.");
            LOG.error("admin command failed: {}", e.getClass().getName());
            exitCode = 2;
        }
    }

    @Override
    public int getExitCode() {
        return exitCode;
    }

    private int execute(String[] args) {
        Console console = System.console();
        if (console == null) {
            System.out.println("대화형 터미널에서 실행하세요.");
            return 2;
        }
        if (args.length != 2) {
            System.out.println("사용법: java -jar dadic.jar admin 아이디");
            return 2;
        }
        String id = IdPolicy.normalize(args[1]);
        if (!IdPolicy.isValid(id)) {
            System.out.println("아이디 형식이 올바르지 않습니다.");
            return 2;
        }
        if (service.roleCount() != 3) {
            System.out.println("초기 데이터를 먼저 실행하세요.");
            return 2;
        }

        Kind kind = service.judge(id);
        switch (kind) {
            case DENY_ID_EXISTS -> {
                System.out.println("이미 있는 아이디입니다.");
                return 1;
            }
            case DENY_USABLE_ADMIN -> {
                System.out.println("사용할 수 있는 ADMIN이 있어 실행하지 않습니다. 해당 ADMIN이 사용자 관리에서 처리하세요.");
                return 1;
            }
            case DENY_NOT_ADMIN -> {
                System.out.println("ADMIN 계정이 아닙니다.");
                return 1;
            }
            case CREATE -> System.out.println("ADMIN이 한 번도 만들어진 적이 없습니다. " + id + " 를 최초 ADMIN으로 만들고 본사 소속을 함께 만듭니다.");
            case RESET -> System.out.println("사용할 수 있는 ADMIN이 없습니다. " + id + " 의 비밀번호를 초기화하고 잠금을 해제합니다.");
        }

        String answer = console.readLine("계속하시겠습니까? (y/N): ");
        if (answer == null || !"y".equalsIgnoreCase(answer.trim())) {
            System.out.println("취소했습니다. 아무것도 바꾸지 않았습니다.");
            return 1;
        }

        String userName = null;
        if (kind == Kind.CREATE) {
            userName = readUserName(console);
            if (userName == null) {
                System.out.println("입력이 올바르지 않아 끝냅니다. 아무것도 바꾸지 않았습니다.");
                return 1;
            }
        }
        String password = readNewPassword(console);
        if (password == null) {
            System.out.println("입력이 올바르지 않아 끝냅니다. 아무것도 바꾸지 않았습니다.");
            return 1;
        }

        ApplyResult result = service.apply(kind, id, userName, password);
        if (result == ApplyResult.STATE_CHANGED) {
            LOG.info("action={} id={} result=STATE_CHANGED", kind, id);
            System.out.println("그 사이 상태가 바뀌어 아무것도 바꾸지 않았습니다. 다시 실행하세요.");
            return 1;
        }
        LOG.info("action={} id={} result=DONE", kind, id);
        System.out.println(kind == Kind.CREATE ? "ADMIN " + id + " 를 만들었습니다."
                : id + " 의 비밀번호를 초기화하고 잠금을 해제했습니다.");
        return 0;
    }

    private String readUserName(Console console) {
        for (int i = 0; i < MAX_TRIES; i++) {
            String name = console.readLine("사용자 이름(50자 이하): ");
            if (name != null && !name.isBlank() && name.trim().length() <= 50) {
                return name.trim();
            }
            System.out.println("이름은 1자 이상 50자 이하로 입력하세요.");
        }
        return null;
    }

    private String readNewPassword(Console console) {
        for (int i = 0; i < MAX_TRIES; i++) {
            char[] first = console.readPassword("새 비밀번호: ");
            char[] second = console.readPassword("비밀번호 확인: ");
            try {
                if (first == null || second == null || !Arrays.equals(first, second)) {
                    System.out.println("두 비밀번호가 같지 않습니다.");
                    continue;
                }
                String candidate = new String(first);
                String problem = PasswordPolicy.check(candidate);
                if (problem != null) {
                    System.out.println(problem);
                    continue;
                }
                return candidate;
            } finally {
                if (first != null) {
                    Arrays.fill(first, ' ');
                }
                if (second != null) {
                    Arrays.fill(second, ' ');
                }
            }
        }
        return null;
    }
}
