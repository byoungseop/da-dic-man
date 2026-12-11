# da-dic-man

Simple DB Data Dictionary Management (DA-DIC-MAN)

회사별로 표준 단어·도메인·용어·유효값과 테이블·컬럼을 관리하고, 변경을 신청·승인으로 반영하는 데이터 사전 관리 웹 애플리케이션이다.

설계 문서는 `docs`, 소스는 저장소 루트(`src`)에 있다. 진행 상황은 [docs/app-design/00-진행기록.md](docs/app-design/00-진행기록.md)를 본다.

## 기술 스택

- Java 21, Spring Boot 4.1.x, Gradle(래퍼)
- MyBatis, PostgreSQL 18
- Thymeleaf, 순수 JavaScript(ES 모듈, 프레임워크·CDN 없음)
- Spring Security(세션 인증), Apache POI(엑셀)
- 실행 가능한 jar 하나로 배포

## 개발된 기능

| 영역 | 내용 |
|---|---|
| 계정 | 회사 이메일 아이디 가입(캡차, 회사 메일 도메인 제한), 로그인, 롤(USER, APPROVER, ADMIN)별 권한, 회사별 데이터 접근 제어 |
| 사전 | 단어, 도메인(코드값 팝업 포함), 용어, 유효값(코드 도메인별 값과 상위 코드 관리), 업무용어, 통합검색 |
| 테이블 | 테이블·컬럼 관리, 임시저장, 인덱스·외래키 관리, DDL 생성(APPROVER 이상, Oracle·PostgreSQL·MySQL·MariaDB·MS-SQL) |
| 공통 화면 | 작업 회사 선택과 확인 창, 중분류별로 접는 좌측 메뉴 |
| 권고·결재 | 변경 신청과 승인·반려, 권고, 포털 |
| 시스템 | 시스템, 회사, 사용자 관리 |
| 엑셀 | 단어, 도메인, 용어, 스키마(테이블·컬럼), 유효값, 업무용어의 다운로드, 업로드 양식, 업로드(미리 검사 후 정상 행만 저장), 업로드 이력, 엑셀 오류 통합검색 |
| ADMIN 명령 | 첫 ADMIN 생성 등 명령줄 기능 |

엑셀 검증 규칙은 [docs/excelform-design/xls-검증-규칙.md](docs/excelform-design/xls-검증-규칙.md), 양식은 `docs/excelform-design`에 있다.

## 패키지 구성

`dadic` 아래에 업무별 패키지가 있고, 각각 `controller`, `service`, `mapper`, `row`로 나뉜다.

| 패키지 | 내용 |
|---|---|
| `auth`, `user` | 가입, 로그인, 계정, 회사·시스템·사용자 |
| `dictionary` | 단어, 도메인, 용어, 유효값, 업무용어, 통합검색 |
| `schema` | 테이블, 컬럼, 인덱스·외래키, DDL 생성 |
| `request`, `advice`, `portal` | 신청·승인, 권고, 포털 |
| `command` | ADMIN 명령 |
| `common` | 보안, 공통 코드·메뉴, 엑셀 양식·검증·이력 |

## 문서

| 위치 | 내용 |
|---|---|
| `docs/01-requirements.md`, `02-menu-functions.md`, `03-screens.md` | 요구사항, 메뉴·기능, 화면 |
| `docs/data-design` | 개념·논리·물리 모델, DDL |
| `docs/app-design` | 기술 기준, 공통 구조, 화면 URL, 기능별 처리 설계, 진행기록 |
| `docs/screen-design`, `docs/mockups` | 화면설계서, 시안 |
| `docs/excelform-design` | 엑셀 양식과 검증 규칙 |
| `docs/개발가이드.md` | 개발 가이드 |
| `docs/Claude와 함께 만들어간 여정.md` | 개발 과정 기록 |

## 개발 환경 실행

필요한 것: Java 21, PostgreSQL 18에 만든 `dadic` 데이터베이스.

1. DB 준비: `docs/data-design/ddl`의 스크립트를 실행한다.
   - 새 DB: `01-create-tables.sql`, `02-initial-data.sql`
   - 이미 만든 DB: 아직 적용하지 않은 `03`~`17` 변경 스크립트를 번호 순서대로 실행한다(각 파일 첫머리에 내용이 있다).
2. `config/application-local.yml.example`을 `config/application-local.yml`로 복사해 DB 계정을 채운다. 이 파일은 저장소에 올리지 않는다. 비밀번호는 환경 변수 `SPRING_DATASOURCE_PASSWORD`로 줄 수도 있다.
3. 실행: `./gradlew bootRun` (http://localhost:8080)
4. 첫 ADMIN 만들기: 먼저 `./gradlew bootJar`로 jar를 만든 뒤, **저장소 루트에서** 대화형 터미널(PowerShell, 명령 프롬프트 등)에 `java -jar build/libs/dadic-0.1.0.jar admin 아이디(이메일)`을 실행한다. 비밀번호는 실행 중에 입력한다. `bootRun`으로는 실행할 수 없다(Gradle이 입출력을 가로채 대화형 터미널로 인식되지 않는다). 웹 서버가 켜져 있어도 된다(웹 포트를 쓰지 않는다).

운영 서버 배포와 운영 절차는 운영자 배포·운영 매뉴얼을 본다: `docs/운영자-배포-운영-매뉴얼.pdf`(원본 `docs/운영자-배포-운영-매뉴얼.html`).

## 테스트

- 단위 테스트: `./gradlew test`
- 통합 테스트(`FlowIT`)는 데이터를 만들기 때문에 **이름이 `dadic_it`인 일회용 DB에서만** 실행되며, 환경 변수 `DADIC_IT_URL`(끝이 `/dadic_it`), `DADIC_IT_USER`, `DADIC_IT_PASSWORD`가 있을 때만 돈다.
- 전체 테스트(통합 포함): `powershell -ExecutionPolicy Bypass -File scripts\test-it.ps1`. 일회용 DB를 만들어 `01`, `02` DDL을 적용하고 테스트한 뒤 지운다. 설치된 PostgreSQL 서비스와 `dadic`은 쓰지 않는다. `pg_ctl`이 PATH에 없으면 `-PgBin "…\PostgreSQL\18\bin"`, 55433 포트가 사용 중이면 `-Port`를 붙인다.
