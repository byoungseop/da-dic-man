# DA-DIC 화면·URL 목록과 권한

- 작성일: 2026-12-01
- 상태: 확정(2026-12-01)
- 기준: [02-공통구조.md](02-공통구조.md), [화면 설계서](../03-screens.md), [요구사항](../01-requirements.md), 메뉴 초기 데이터([02-initial-data.sql](../data-design/ddl/02-initial-data.sql))

## 1. 규칙

- 화면은 `GET /{경로}`(Thymeleaf), 데이터와 처리는 `/api/...`(JSON)의 **REST 방식**이다.
- 주소는 자원(명사, 복수형)이고 행위는 방식으로 나타낸다.

| 방식 | 뜻 | 성공 응답 |
|---|---|---|
| GET | 조회. 데이터를 바꾸지 않는다 | 200 |
| POST | 새로 만든다. 저장하지 않는 점검도 보낼 내용이 많아 POST다 | 201(만듦), 200(점검), 202(신청 접수) |
| PUT | 대상 전체를 바꾼다 | 200, 202(신청 접수) |
| PATCH | 상태 등 일부를 바꾼다 | 200 |
| DELETE | 없앤다(삭제 플래그를 쓰는 대상 포함) | 204 |

- **회사 데이터는 주소에 회사를 넣는다**(`/api/companies/{회사ID}/...`). 화면은 자기 작업 회사를 담아 두고 그 값으로 주소를 만든다. 상단에서 회사를 바꾸면 `PUT /api/session/company` 후 화면을 다시 연다.
- `/api/companies/{회사ID}/` 아래의 모든 요청은 공통 확인이 **유효한 소속**을 본다. 번호로 읽는 대상이 그 회사의 것이 아니면 404다. 예외는 시스템 관리인 회사·대상 시스템 관리 요청(3.7)으로, ADMIN은 소속 없이도 다룬다(R-M-18).
- **PATCH는 표에 적은 항목과 상태 전환만 받는다.** 요청의 다른 필드는 반영하지 않으며, 전환마다 권한을 따로 확인한다.
- POST, PUT, PATCH, DELETE는 모두 CSRF 토큰이 필요하다.
- DELETE에는 본문을 두지 않는다. 필요한 값(버전번호)은 주소의 조건으로 보낸다.
- USER의 "신청"과 APPROVER의 "저장"은 **같은 요청**이다. 서버가 롤로 나누고(R-U-12) 신청이면 202, 저장이면 200 또는 201로 응답한다. 화면이 보낸 값으로 나누지 않는다.
- 로그인과 로그아웃은 Spring Security 방식(`POST /login`, `/logout`)을 쓴다.

**권한 표기**

| 표기 | 뜻 |
|---|---|
| N | 로그인 전 |
| L | 로그인한 사용자 본인 |
| U / A / M | 작업 회사에서 USER 이상 / APPROVER 이상 / ADMIN |

**범위 표기**(02 공통 구조 5.1): 회사 = 회사 데이터, 관리 = 시스템 관리, 본인 = 본인 정보

## 2. 화면

| 화면 ID | 화면 | URL | 템플릿 | 메뉴 상수 | 권한 |
|---|---|---|---|---|---|
| SC-01 | 로그인 | `/login` | auth/login |  | N |
| SC-02 | 회원가입 | `/signup` | auth/signup |  | N |
| SC-03 | 프로필 | `/profile` | auth/profile | PROFILE | L |
| SC-10 | 메인 포털 | `/portal` | portal/portal | PORTAL | U |
| SC-20 | 통합검색 | `/search` | dictionary/search | SEARCH | U |
| SC-21 | 단어 목록 | `/words` | dictionary/word | WORD | U |
| SC-23 | 도메인 목록 | `/domains` | dictionary/domain | DOMAIN | U |
| SC-25 | 용어 목록 | `/terms` | dictionary/term | TERM | U |
| SC-27 | 유효값 | `/code-values` | dictionary/code-value | CODE_VALUE | U |
| SC-31 | 업무용어 | `/bis-terms` | dictionary/bis-term | BIS_TERM | U |
| SC-40 | 테이블 목록 | `/tables` | schema/table | TABLE_MGNT | U |
| SC-47 | 임시저장 관리 | `/drafts` | schema/draft | DRAFT_MGNT | A |
| SC-50 | 권고 목록 | `/advices` | advice/advice | ADVICE_MGNT | U |
| SC-52 | 엑셀 오류 통합검색 | `/excel-errors` | advice/excel-error | EXCEL_ERROR | U |
| SC-60 | 내 신청 | `/my-requests` | request/my-request | MY_REQUEST | U |
| SC-61 | 내 승인 | `/approvals` | request/approval | MY_APPROVAL | A |
| SC-70 | 사용자 관리 | `/users` | user/user | USER_MGNT | A |
| SC-72 | 회사 관리 | `/companies` | user/company | COMPANY_MGNT | A |

- 팝업(SC-04, 22, 24, 26, 29, 30, 41~46, 48, 51, 62, 71, 75)은 URL을 두지 않고 부르는 화면의 템플릿 조각으로 둔다. 여러 화면이 쓰는 팝업은 한 조각을 함께 쓴다.
- 메뉴 경로는 초기 데이터에 넣은 값과 같다. SC-52는 나중에 더해 기존 DB에는 `06-alter-20261206.sql`을, SC-27(유효값)은 `07-alter-20261206.sql`을, SC-31(업무용어)은 `16-alter-20261208.sql`을 실행한다.
- 화면 스크립트는 `static/js/{템플릿 이름}.js`다.
- 화면 제목 옆의 도움말 버튼은 화면마다 `GET /manuals/{메뉴}`를 새 탭으로 연다(3.1, 02 공통 구조 8.1). 대응하는 화면은 위 표의 SC-10~SC-72와 SC-03의 16개다(SC-01, 02 제외).

## 3. 요청

### 3.1 인증·가입·내 정보

| 방식 | 주소 | 하는 일 | 권한 | 조건 |
|---|---|---|---|---|
| POST | `/login`, `/logout` | 로그인(캡차 포함), 로그아웃 | N / L | 02 공통 구조 3절, R-M-37 |
| GET | `/api/signup/companies` | 가입할 회사 목록 | N | 회사ID와 회사명만 |
| GET | `/api/captcha` | 캡차 이미지(로그인, 가입) | N | 이미지만 응답하고 정답은 세션에 둠. 호출마다 새 문자, 새로 고침 분당 10회(R-M-37) |
| POST | `/api/signup` | 가입 요청 | N | USER·APPROVER만. 이메일 형식, 회사 메일 도메인, 캡차. 거부는 "가입이 불가합니다" 한 문구(R-M-36). 승인 거절 아이디는 이전 계정 삭제 후 저장(R-U-28) |
| GET | `/api/profile` | 소속, 대기 신청(SC-03) | L | 본인 |
| POST | `/api/profile/company-requests` | 회사 추가 신청 | L | 본인, LR-21 |
| POST | `/api/profile/extension-requests` | 기간 연장 신청 | L | 본인 소속, LR-21 |
| PUT | `/api/profile/password` | 비밀번호 변경(SC-04) | L | 현재 비밀번호 확인 |
| PUT | `/api/session/company` | 작업 회사 선택 | L | 유효한 소속 |
| POST | `/api/session/extensions` | 세션 연장(R-M-17) | L |  |
| GET | `/api/codes/{코드그룹ID}` | 콤보 값(DBMS, 도메인 그룹·분류, 데이터타입 등) | L | 사용 중인 코드만. 상위 코드값 포함 |
| GET | `/manuals/{메뉴}` | 화면별 설명서 PDF(도움말 버튼) | L | 메뉴: `portal`, `search`, `words`, `domains`, `terms`, `code-values`, `bis-terms`, `tables`, `drafts`, `advices`, `excel-errors`, `my-requests`, `approvals`, `users`, `companies`, `profile`. 작업 회사의 APPROVER 이상이면 운영자용, 아니면 사용자용 PDF. 모르는 메뉴, 사용자에게 없는 운영자 전용 메뉴(`drafts`, `approvals`, `users`, `companies`)는 404 |

### 3.2 포털·통합검색

| 방식 | 주소 | 하는 일 | 권한 | 조건 |
|---|---|---|---|---|
| GET | `/api/requests?view=mine` | 내 신청 카드 | L | 본인, 전체 회사 |
| GET | `/api/requests?view=approval&coId=` | 내 승인 카드 | A | 4절 승인 범위 |
| GET | `/api/companies/{회사ID}/tables?editing=true` | 변경 중 테이블 카드 | U | USER는 본인 것 |
| GET | `/api/advices` | DA권고 카드 | U | 유효 소속 전체 회사, LR-34 |
| GET | `/api/companies/{회사ID}/search/words`, `/domains`, `/terms`, `/tables`, `/bis-terms` | 통합검색 탭(SC-20) | U | 테이블은 등록본만 |

- 카드는 목록과 같은 주소를 건수 5로 호출한다.

### 3.3 사전

`{종류}`는 `words`, `domains`, `terms`이고 `{단수}`는 `word`, `domain`, `term`이다.

| 방식 | 주소 | 하는 일 | 권한 | 조건 |
|---|---|---|---|---|
| GET | `/api/companies/{회사ID}/{종류}`, `/api/companies/{회사ID}/{종류}/{번호}` | 목록, 상세 | U |  |
| POST | `/api/companies/{회사ID}/{종류}` | 등록(신청 또는 저장) | U | USER는 신청사유 필수 |
| PUT | `/api/companies/{회사ID}/{종류}/{번호}` | 변경(신청 또는 저장) | U | 사용 중 제한, LR-26, R-M-19 |
| PATCH | `/api/companies/{회사ID}/{종류}/{번호}` | 상태 변경: 폐기(전체), 사용 불가(용어만) | A | 상태와 사유만. 폐기는 사용처 없을 때, 사용 불가는 자동 권고(R-T-6) |
| GET | `/api/companies/{회사ID}/{종류}/{번호}/usages` | 사용처(SC-29, 통합검색) | U | LR-18, R-S-25 |
| GET | `/api/companies/{회사ID}/words/synonyms?abbr=` | 영문약어가 같은 단어(SC-22 이음동의어) | U | 폐기 제외, 우선순위 순 |
| POST | `/api/companies/{회사ID}/domains/{번호}/code-values` | 코드 유효값 추가 | U | 작업 회사 소속이면 누구나(R-S-10) |
| PATCH | `/api/companies/{회사ID}/domains/{번호}/code-values/{코드값}` | 코드명, 사용여부 변경 | U | 작업 회사 소속, 두 항목만 |
| GET | `/api/companies/{회사ID}/code-domains`, `/code-domains/options`, `/code-domains/{번호}/values`, `/code-domains/{번호}/values/all` | 유효값 화면(SC-27): 코드 도메인 목록(keyword로 도메인명·코드값·코드명·약어·영문 통합 조회), 상위 도메인 선택 목록, 유효값 목록(쪽 나눔), 상위 코드 선택용 전체 목록 | U | 소속이면 누구나 |
| POST | `/api/companies/{회사ID}/code-domains/{번호}/values` | 유효값 추가(코드값 포함) | U | 작업 회사 소속, 바로 반영(R-S-10) |
| PUT | `/api/companies/{회사ID}/code-domains/{번호}/values/{코드값}` | 유효값 변경(코드값 제외 전 항목) | U | 코드명·사용여부·상위 변경은 표준변경이력에 남김 |
| POST | `/api/companies/{회사ID}/code-values.xlsx` | 유효값 엑셀 다운로드 | U | keyword. 본문 purpose(목적, 필수. 500자를 넘으면 490자로 잘라 저장), 다운로드 이력 저장 |
| POST | `/api/companies/{회사ID}/code-values/upload`, `/upload/check` | 유효값 엑셀 업로드 | U | 신청사유 없음, 바로 저장 |
| GET | `/api/companies/{회사ID}/bis-terms` | 업무용어 목록(keyword로 용어명·영문 정식명·별칭) | U | 소속이면 누구나 |
| POST·PUT | `/api/companies/{회사ID}/bis-terms[/{번호}]` | 업무용어 등록·수정 | U | 작업 회사 소속, 바로 저장, 삭제 없음. 수정은 version이 다르면 409(R-M-19) |
| POST | `/api/companies/{회사ID}/bis-terms.xlsx` | 업무용어 엑셀 다운로드 | U | keyword. 본문 purpose, 다운로드 이력 저장 |
| POST | `/api/companies/{회사ID}/bis-terms/upload`, `/upload/check` | 업무용어 엑셀 업로드 | U | 신청사유 없음, 바로 저장 |
| GET | `/api/companies/{회사ID}/domains?usable=true&keyword=` | 도메인 검색(SC-48) | U | 사용 상태 |
| GET | `/api/companies/{회사ID}/terms?usable=true&keyword=` | 용어 검색(SC-43) | U | 사용 불가 제외 |
| POST | `/api/companies/{회사ID}/terms/compositions` | 단어분리로 용어명·영문명 구성 | U | 저장하지 않음 |
| GET | `/api/companies/{회사ID}/terms/{번호}/validation` | 용어 표준 점검 | U | 저장하지 않음 |
| POST | `/api/companies/{회사ID}/{종류}.xlsx` | 목록 다운로드 | U | 본문 purpose(목적, 필수. 500자를 넘으면 490자로 잘라 저장), 다운로드 이력 저장 |
| GET | `/api/companies/{회사ID}/{단수}-uploads/template` | 업로드 양식 | U |  |
| POST | `/api/companies/{회사ID}/{단수}-uploads/validations` | 파일 또는 수정한 행 점검(SC-30) | U | 저장하지 않음, R-M-20 |
| POST | `/api/companies/{회사ID}/{단수}-uploads` | 저장 또는 신청 | U | 다시 점검 |
| POST | `/api/companies/{회사ID}/{단수}-uploads/error-files` | 오류 행 엑셀 | U | 저장하지 않음 |

- 테이블 편집의 표준 신청(SC-44)은 `POST /api/companies/{회사ID}/terms`를 쓴다.
- 재신청(R-M-14)은 `GET /api/requests/{번호}`의 내용을 같은 등록 팝업에 채우고 같은 요청으로 보낸다.

### 3.4 테이블·임시저장

| 방식 | 주소 | 하는 일 | 권한 | 조건 |
|---|---|---|---|---|
| GET | `/api/companies/{회사ID}/systems` | 대상 시스템 목록(선택, 회사 관리) | U | ADMIN은 소속 없이도 조회 |
| GET | `/api/companies/{회사ID}/tables`, `/api/companies/{회사ID}/tables/{번호}` | 목록, 상세(SC-40, 41) | U | 임시저장은 작업 사용자·A만(R-17) |
| GET | `/api/companies/{회사ID}/tables/{번호}/history` | 변경 이력(SC-46) | U |  |
| POST | `/api/companies/{회사ID}/tables` | 신규 등록(임시저장에서 등록 포함) | U | 임시저장이 있으면 작업 사용자만 |
| PUT | `/api/companies/{회사ID}/tables/{번호}` | 수정 등록(병합) | U | 작업 사용자, 버전번호(LR-13) |
| DELETE | `/api/companies/{회사ID}/tables/{번호}?version=` | 삭제 | U | 다른 사용자 수정 중이면 거부(LR-17) |
| GET | `/api/companies/{회사ID}/tables/{번호}/keys`, `/key-columns` | FK/인덱스 팝업, 참조 컬럼 목록 | U | 수정 중인 테이블의 팝업은 409 |
| POST, PUT, DELETE | `/api/companies/{회사ID}/tables/{번호}/indexes[/{번호}]` | 인덱스 저장·삭제 | U | 작업 회사, 등록한 테이블만. 같은 테이블의 다른 인덱스나 PK와 컬럼 구성(컬럼·순서·정렬)이 같으면 409(4-2 14절) |
| POST, PUT, DELETE | `/api/companies/{회사ID}/tables/{번호}/foreign-keys[/{번호}]` | 외래키 저장·삭제 | U | 작업 회사, 등록한 테이블만 |
| POST | `/api/companies/{회사ID}/column-validations` | 편집 화면 표준 점검(채움 값 반환) | U | 저장하지 않음. 한 번에 컬럼 1,000개까지. 테이블 저장·임시저장도 테이블당 1,000개까지(삭제 표시한 컬럼 제외) |
| GET | `/api/companies/{회사ID}/table-bulk-check` | 표준 일괄 점검 결과 | A | sysNo 필수, 저장하지 않음. 등록 테이블만 점검하고 수정 중인 테이블은 건수만 돌려줌. 결과는 1,000건까지 |
| POST | `/api/companies/{회사ID}/table-bulk-check/links` | 표준 일괄 점검의 용어 연결 적용 | A | 본문 sysNo, links(테이블·컬럼·용어 번호) 1,000건까지. 건너뛴 건수를 돌려줌 |
| POST | `/api/companies/{회사ID}/standard-marks` | 목록·상세 표준 점검(표시 갱신) | U | LR-33 |
| GET | `/api/companies/{회사ID}/drafts` | 임시저장 관리 목록(SC-47) | A |  |
| GET | `/api/companies/{회사ID}/drafts/{임시번호}` | 임시저장 내용 | U | 작업 사용자·A |
| POST | `/api/companies/{회사ID}/drafts` | 처음 임시저장 | U | LR-07 |
| PUT | `/api/companies/{회사ID}/drafts/{임시번호}` | 다시 임시저장 | U | 작업 사용자만(LR-07, 08) |
| DELETE | `/api/companies/{회사ID}/drafts/{임시번호}` | 수정 취소(수정본), 삭제(신규) | U | 작업 사용자·A. 구분은 서버가 하고 이력을 남김(LR-31) |
| GET | `/api/companies/{회사ID}/drafts/{임시번호}/worker-candidates` | 새 작업 사용자 후보 | A | RC-15 |
| PUT | `/api/companies/{회사ID}/drafts/{임시번호}/worker` | 작업 사용자 변경 | A | 사유 필수(R-T-18) |
| POST | `/api/companies/{회사ID}/tables.xlsx` | 목록 다운로드 | U | 본문 purpose(목적, 필수. 500자를 넘으면 490자로 잘라 저장), 다운로드 이력 저장 |
| GET | `/api/companies/{회사ID}/ddl-summary` | DDL 생성 팝업의 정보·건수 | A | 목록 조회 조건, sysNo 필수 |
| POST | `/api/companies/{회사ID}/ddl.sql` | DDL 파일 다운로드 | A | 조회 조건 + tables·indexes·foreignKeys(하나 이상), 본문 purpose(500자를 넘으면 490자로 잘라 저장), 이력 저장 |
| GET | `/api/companies/{회사ID}/table-uploads/template` | 업로드 양식 | U |  |
| POST | `/api/companies/{회사ID}/table-uploads/validations` | 점검(SC-45) | U | 저장하지 않음 |
| POST | `/api/companies/{회사ID}/table-uploads` | 등록 또는 임시저장 | U | 신규 테이블만(R-T-17) |
| POST | `/api/companies/{회사ID}/table-uploads/error-files` | 오류 행 엑셀 | U | 저장하지 않음 |

### 3.5 권고

| 방식 | 주소 | 하는 일 | 권한 | 조건 |
|---|---|---|---|---|
| GET | `/api/companies/{회사ID}/advices` | 작업 회사 목록 | U | LR-34 |
| GET | `/api/advices` | 전체 회사 목록(포털 "더보기") | U | 유효 소속, LR-34 |
| GET | `/api/companies/{회사ID}/advices/{번호}` | 상세(SC-51) | U | LR-34 |
| GET | `/api/companies/{회사ID}/excel-errors/{대상}` | 엑셀 오류 검색(SC-52). 대상 words·domains·terms·tables·codes. 조건 from, to, fileName, result, reason | U | 본인 업로드만, APPROVER 이상은 작업 회사 전체 |
| POST | `/api/companies/{회사ID}/excel-errors/{대상}.xlsx` | 오류 행 엑셀 다운로드 | U | 검색 조건과 uploadNo, 본문 purpose(필수), 다운로드 이력 저장 |
| POST | `/api/companies/{회사ID}/advices` | 작성(여러 건 일괄) | A | 대상이 그 회사의 것(RC-11~14) |
| PATCH | `/api/companies/{회사ID}/advices/{번호}` | 처리 시작, 완료 | U | 상태만. LR-34 |

- 다른 회사의 권고·테이블 상세는 그 회사ID 주소로 읽는다. 화면은 변경 버튼을 숨기고, 변경 요청은 항상 작업 회사 주소로 만든다. 작업 회사가 다르면 그 주소에 대상이 없어 거부된다(R-T-20).

### 3.6 결재

신청은 하나의 자원(`/api/requests`)이고 보는 관점을 조건으로 나눈다.

| 방식 | 주소 | 하는 일 | 권한 | 조건 |
|---|---|---|---|---|
| GET | `/api/requests?view=mine` | 내 신청 목록(SC-60) | L | 본인, 전체 회사 |
| GET | `/api/requests?view=approval&coId=` | 내 승인 목록(SC-61) | A | 4절 승인 범위. `coId` 소속 확인 |
| GET | `/api/requests/{번호}` | 상세(SC-62) | L | 신청자 또는 승인할 수 있는 사용자 |
| PATCH | `/api/requests/{번호}` | 취소 | L | 본인의 대기 건 |
| PATCH | `/api/requests/{번호}` | 승인, 반려 | A | 대기 건만(LR-24). 가입류는 롤·기간 지정, 표준 신청은 작업 회사(`coId`) 일치 |
| PATCH | `/api/requests` | 일괄 승인, 반려 | A | 번호 목록. 표준 신청만, 건별 트랜잭션(R-M-12), 건별 결과 반환 |

- 상태 값에 따라 확인하는 권한이 다르다. 취소는 신청자만, 승인·반려는 4절의 승인자만 한다.

### 3.7 시스템

| 방식 | 주소 | 하는 일 | 권한 | 조건 |
|---|---|---|---|---|
| GET | `/api/users`, `/api/users/{번호}` | 목록, 상세(SC-70, 71) | A | A는 작업 회사(`?coId=`)의 USER만, 본인 제외 |
| POST | `/api/users` | 사용자 추가(SC-75) | M | 이메일 형식 확인, 도메인 비교 없음(R-M-36) |
| PATCH | `/api/users/{번호}/memberships/{소속번호}` | 기간 연장 | A | 종료일만 |
| DELETE | `/api/users/{번호}/memberships/{소속번호}` | 회사 연결 해제 | A | 해제 표시. ADMIN 해제는 M(LR-04), 본인 불가 |
| POST | `/api/users/{번호}/password-resets` | 비밀번호 초기화 | M | 임시 비밀번호는 응답에 한 번, 그 사용자 세션 종료 |
| PATCH | `/api/users/{번호}` | 잠금 해제 | M | 잠금 해제만 |
| GET | `/api/companies` | 회사 목록(SC-72) | A | A는 작업 회사(`?coId=`)만 |
| POST | `/api/companies` | 회사 등록 | M | 메일 도메인 목록 1개 이상(R-M-35) |
| PUT | `/api/companies/{회사ID}` | 회사 수정 | M | 회사ID는 수정 불가, R-M-19. 메일 도메인 목록 전체를 바꿈(R-M-35) |
| POST | `/api/companies/{회사ID}/systems` | 등록 | A | A는 작업 회사만 |
| PUT | `/api/companies/{회사ID}/systems/{시스템번호}` | 수정 | A | 시스템명 중복 불가 |
| DELETE | `/api/companies/{회사ID}/systems/{시스템번호}` | 삭제(삭제여부 Y) | A | 테이블·임시저장본이 있으면 불가 |

## 4. 승인 범위

| 신청 | APPROVER | ADMIN |
|---|---|---|
| 단어·도메인·용어 | 작업 회사 | 작업 회사(유효 소속) |
| 가입·회사 추가·기간 연장, USER 롤 | 작업 회사 | 모든 회사 |
| 위 신청 중 APPROVER 롤 | 처리 불가(R-U-26) | 모든 회사 |

- APPROVER는 본인이 낸 신청을 승인·반려할 수 없다(R-M-26).
- ADMIN의 내 승인 목록은 작업 회사의 표준 신청과 모든 회사의 가입류 신청을 함께 보여 주고 회사를 표시한다(R-M-21).

## 5. 확정한 동작

| 내용 | 요구사항 |
|---|---|
| ADMIN의 내 승인은 모든 회사의 가입류 신청을 함께 보이고 회사 열을 둔다 | R-M-21 |
| 목록 다운로드는 조회 조건에 맞는 전체, 업로드 양식과 같은 열 | R-M-22 |
| 비밀번호 변경 때 현재 비밀번호 확인 | R-M-23 |
| 로그인 전 요청은 최소 값만 응답 | R-M-24 |
