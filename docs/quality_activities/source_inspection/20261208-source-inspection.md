# 소스 인스펙션 보고서 (src)

| 항목 | 내용 |
|---|---|
| 점검일 | 2026-12-08 |
| 기준 커밋 | `37dde11` (`feature/step15-bis-term`) |
| 점검 대상 | `src` 아래 main·test의 Java, MyBatis XML, Thymeleaf 템플릿, JS, CSS, 설정 |
| 점검자 | 외부 시니어 개발자 역할의 AI 에이전트 2개(백엔드·SQL / 화면·테스트), 취합·재확인 1개 |
| 기준 | 업계 일반 기준. 프로젝트의 설계 결정과 코딩 규칙은 기준으로 삼지 않음 |
| 방식 | 정적 읽기만 함. 빌드·테스트·앱 실행·DB 접속 없음 |

## 1. 총평

심각 등급 결함은 찾지 못했다. SQL 주입(`${}` 미사용), XSS, CSRF 방어는 일관되게 되어 있다. 약한 곳은 네 가지다.

1. 실패했을 때의 처리: 네트워크 오류, 세션 만료, 업로드 도중 실패, 부분 저장
2. 동시 수정: 업무용어와 코드값에 버전 확인이 없음
3. 규모가 커질 때: 업로드의 메모리·락 점유, 행마다 질의
4. 테스트 구조: 기본 빌드에서 웹·보안·SQL 검증이 돌지 않음

| 중요도 | 백엔드(B) | 화면(F) | 테스트(T) | 합계 |
|---|---|---|---|---|
| 심각 | 0 | 0 | 0 | 0 |
| 높음 | 1 | 1 | 3 | 5 |
| 보통 | 12 | 6 | 3 | 21 |
| 낮음 | 6 | 8 | 1 | 15 |
| 합계 | 19 | 15 | 7 | 41 |

B-04와 F-03은 같은 결함을 서버와 화면에서 각각 본 것이다. B-19, F-11, F-13은 작은 항목을 묶은 것이다.

## 2. 먼저 할 일 (권고 순서)

| 순서 | 항목 | 이유 | 작업량(추정) |
|---|---|---|---|
| 1 | B-01 코드값 쓰기의 작업 회사 검사 | 권한 구멍이며 고칠 곳이 좁음 | 작음 |
| 2 | F-01 공통 `api()` 오류·세션 만료 처리 | 입력 내용을 잃을 수 있고 공통 함수 중심으로 고칠 수 있음 | 작음~보통 |
| 3 | B-04·F-03 업무용어 버전 확인과 이력 | 말없이 덮어써지는 데이터 손실 | 보통 |
| 4 | T-02·T-01 통합 테스트를 기본 경로에서 반복 실행 가능하게 | 이후 수정의 안전망 | 큼 |
| 5 | B-02·B-03 업로드의 락·메모리와 실패 행 안내 | 데이터와 사용자가 늘면 드러남 | 큼 |

개선안 중 공통화·추상화(B-11, F-12, F-13)와 도구·라이브러리 추가(B-02, T-02, T-03)는 외부 기준의 제안이다. 프로젝트 규칙과 부딪힐 수 있으므로 채택 여부를 먼저 정해야 한다.

## 3. 재확인 범위

취합 단계에서 소스를 다시 열어 확인한 항목: B-01, B-02, B-04, B-10, B-12, B-16, B-17(해당 코드 존재), B-18, F-01, F-02, F-03, F-07, F-10, T-01·T-02(실행 조건), T-05(단언 예).
이 밖의 항목은 에이전트의 확인 결과를 그대로 실었으며 줄 번호를 하나씩 대조하지 않았다. 항목의 "코드로 확인됨"은 코드를 따라가 확인했다는 뜻이고 실행해 재현했다는 뜻이 아니다.

재확인에서 바로잡은 내용:
- B-01: 최초 검토의 "역할 검사 누락, 계층 검증 우회, 추가 이력 누락"은 코드와 달라 삭제하고 높음에서 보통으로 내렸다.
- F-02: 확인창이 있는 화면이 많아 보통에서 낮음으로 내렸다.
- B-02: 파일 경로를 바로잡았다.

경로 표기: `dadic/...`는 `src/main/java/` 기준, `mapper/`·`templates/`·`static/`은 `src/main/resources/` 기준이다.

## 4. 백엔드·SQL

### B-02 엑셀 업로드가 트랜잭션 안에서 파일 전체를 DOM으로 파싱하고, 회사 단위 비관적 락을 쥔 채 행마다 N+1로 검증함
- **중요도**: 높음
- **분류**: 가용성 / 성능 / 트랜잭션 경계
- **근거**
  - `dadic/common/web/XlsxReader.java:29-68`
    - `new XSSFWorkbook(in)`으로 DOM 전체를 메모리에 올림.
    - 행 수 상한(1만 행, `ExcelRuleService.java:60`)은 파일 전체를 메모리에 올린 뒤에야 적용됨.
  - `application.yml`의 multipart 한도는 10MB/11MB임. xlsx는 zip이라 10MB면 압축을 풀었을 때 수백 MB의 XML이 될 수 있음.
  - `*UploadService.check/save`(Word/Domain/Term/CodeValue/Table/BisTerm)는 `@Transactional`임.
    - 읽기(`ExcelRuleService.readFile:110-134`)부터 검증, 저장까지 DB 커넥션 하나를 계속 쥠.
    - 사전 업로드는 `companyMapper.lockById(coId)`(FOR UPDATE)를 처음에 잡음.
  - 행 단위 N+1 질의
    - `ExcelRuleService.checkTerm:336-355`: 행마다 `findByNames`, `findForbiddenOwners`, `findByName`, `findWords`를 호출함.
    - `checkBisTerm:528`과 `checkCode:447`: 행마다 `findByName`을 호출함.
    - `ExcelSchemaRuleService:383`: 행마다 `domainMapper.findByName`을 호출함.
  - 저장 루프는 행마다 `xxxService.create/update`를 부르고, 그 안에서 같은 검증 질의를 한 번 더 실행함.
- **문제**
  - 메모리, 커넥션, 락을 쥐는 시간이 모두 파일 크기에 비례함.
  - 그 동안 같은 회사의 다른 사전 쓰기(단어·도메인·용어 저장과 승인)는 모두 회사 락에서 기다림.
- **영향**
  - 1만 행 파일 하나의 저장에 질의가 수만 건 나가 수십 초가 걸리는 동안, 같은 회사의 다른 사용자의 저장과 승인이 모두 멈춤.
  - 크게 압축된 xlsx 몇 개를 동시에 올리면 힙이 부족해짐(OOM). 커넥션 풀(기본 10)이 고갈되면 로그인을 포함한 모든 요청이 대기함.
- **개선안**
  - 파싱을 트랜잭션 밖으로 빼고, 스트리밍으로 읽음(`XSSFReader` + SAX, 또는 `excel-streaming-reader`). 읽다가 행 수 상한을 넘으면 즉시 중단함.
  - 검증에 필요한 이름들은 처음에 한 번에 조회(`where upper(nm) = any(?)`)해서 Map으로 캐시함.
  - 저장 단계에서는 검증된 결과를 그대로 넣는 전용 insert/update를 써서 재검증을 없앰.
  - 락은 저장 구간에서만 잡음.
- **확신도**
  - 구조(DOM, 트랜잭션, 락, 행마다 질의): 코드로 확인됨
  - 처리 시간과 OOM 규모: 추정

### B-01 코드값 쓰기 경로가 두 개이며, 한쪽은 작업 회사 검사가 없음
- **중요도**: 보통
- **분류**: 권한 / 중복
- **근거**
  - `dadic/dictionary/service/DomainService.java:323-358` `addCodeValue`, `changeCodeValue`: 권한 검사가 `requireMember`(소속 확인)뿐임.
  - `DomainApiController.java:89-100`의 `POST/PATCH /api/companies/{coId}/domains/{domainNo}/code-values`로 노출되며 `static/js/domain-popup.js:184-185`가 호출함.
  - 같은 데이터를 쓰는 `CodeValueService.add/update`(`:122-160`)는 `requireRequester`(소속이면서 작업 회사)를 요구함.
- **문제**: 같은 데이터의 두 진입점이 검사 수준과 검증 코드가 다름. 두 경로 모두 역할(승인자 여부)은 확인하지 않음.
- **영향**: 소속만 있고 작업 회사로 선택하지 않은 회사의 코드값을 API 직접 호출로 추가·변경할 수 있음. 한쪽에 규칙을 추가해도 다른 쪽에는 적용되지 않음.
- **개선안**: 쓰기 경로를 `CodeValueService` 하나로 합치거나 최소한 `requireRequester`로 맞춤. 도메인 본문 변경은 승인자가 아니면 신청을 거치는데 코드값은 바로 반영되므로, 이것이 의도인지 함께 확인함.
- **확신도**: 코드로 확인됨 (작성자가 다시 확인함)

### B-03 업로드 저장 중 한 행이라도 예외가 나면 전체가 롤백되고, 이력과 행 번호가 남지 않음
- **중요도**: 보통
- **분류**: 예외 처리 / 사용성
- **근거**
  - `BisTermUploadService.java:36-67`과 다른 4개 업로드 서비스의 save 루프가 같은 구조임. `@Transactional` 안에서 행마다 create/update를 부르고, 예외는 메서드 밖으로 전파됨.
  - 업로드 이력(`ExcelHistoryService`) 기록도 같은 트랜잭션 안에 있어 함께 롤백됨.
  - check 단계와 save 단계 사이에 다른 사용자가 같은 이름으로 저장하면 save에서 `DuplicateKeyException`이나 409가 남.
- **영향**: 2,000행 중 1,999번째 행이 경합으로 실패하면 사용자는 "처리 중 오류" 같은 일반 메시지만 봄. 어느 행이 문제인지 알 수 없고, 오류 이력 화면에도 아무것도 남지 않음.
- **개선안**
  - 행 단위 예외를 잡아 행 번호를 붙여 다시 던짐(`throw new UploadRowException(rowNo, e)`).
  - 실패 이력은 `REQUIRES_NEW`로 따로 기록함.
- **확신도**: 코드로 확인됨

### B-04 업무용어(BisTerm)와 코드값 수정에 낙관적 잠금이 없고, 업무용어는 변경 이력도 없음
- **중요도**: 보통
- **분류**: 동시성 / 감사
- **근거**
  - `BisTermService.java:80-92`의 update는 버전 비교 없이 덮어씀.
  - 단어·도메인·용어·회사·시스템은 `version()`(modDttm 기반)을, 테이블은 `verNo`를 비교함.
  - 다른 표준 엔터티는 `tb_st_std_chg_hist`에 이력을 쓰지만 BisTermService에는 이력 기록이 없음.
  - CodeValueService와 DomainService의 코드값 수정에도 버전 비교가 없음.
- **영향**
  - 두 사람이 같은 업무용어 화면을 열고 차례로 저장하면 먼저 저장한 내용이 경고 없이 사라짐(lost update).
  - 누가 언제 무엇을 바꿨는지 추적할 수 없음.
- **개선안**: 다른 엔터티와 같은 방식을 적용함.
  ```sql
  update tb_st_bis_trm set ... where bis_trm_no = #{no} and mod_dttm = #{version}
  ```
  갱신된 행이 0건이면 409를 반환함. 이력 기록도 추가함.
- **확신도**: 코드로 확인됨

### B-05 업무용어 업로드가 같은 검증을 두 번 실행하고 행마다 이름 조회를 반복함
- **중요도**: 보통
- **분류**: 성능 / 중복
- **근거**
  - `ExcelRuleService.checkBisTerm:528`이 행마다 `findByName`을 호출함.
  - `BisTermUploadService.save`가 `bisTermService.create/update`를 호출하고, 그 안의 `validate:95-115`가 다시 `findByName`을 호출함.
- **영향**: 행 하나당 질의가 2~3건임. B-02의 락 보유 시간이 그만큼 늘어남.
- **개선안**: B-02와 같음. 검증과 저장을 분리하고, 이름은 한 번에 미리 조회함.
- **확신도**: 코드로 확인됨

### B-06 인증된 모든 요청이 사용자·소속·메뉴를 DB에서 다시 읽음(캐시 없음)
- **중요도**: 보통
- **분류**: 성능
- **근거**
  - `AuthContextFilter`가 요청마다 `AuthContextService.java:46-107`을 호출함.
  - 이때 사용자, 소속 목록, 메뉴를 각각 질의함(최소 3건).
  - 정적 리소스가 아닌 모든 요청(API, 페이지)에 적용됨.
- **영향**: 화면 하나가 API를 5~10개 호출하면 실제 업무 질의 외에 인증 질의가 15~30건 더 나감. 사용자가 늘면 DB 부하의 상당 부분이 인증 재조회가 됨.
- **개선안**
  - 세션에 컨텍스트를 두고, 권한·소속이 바뀌면 사용자별 버전 값을 올려 무효화함.
  - 또는 짧은 TTL(예: 30초)의 캐시를 둠.
  - 즉시 반영이 필요한 계정 잠금과 비밀번호 변경만 가벼운 질의 1건으로 확인함.
- **확신도**
  - 요청마다 다시 읽는다는 점: 코드로 확인됨
  - 부하 비중: 추정

### B-07 테이블 목록·내보내기·DDL 대상 질의가 모든 회사의 테이블을 합친 뒤에 회사로 거름
- **중요도**: 보통
- **분류**: SQL 성능
- **근거**
  - `mapper/schema/TableMapper.xml:6-46` `listFrom`의 구조:
    - 등록 테이블과 임시 테이블 전체를 `union`으로 합침.
    - 행마다 `cross join lateral`로 집계를 붙임.
    - 그 뒤에 바깥에서 `co_id`로 필터함.
  - `findList`는 행마다 서브쿼리를 더 붙임.
  - `findExport`와 `findDdlTables`도 같은 기반을 씀.
- **영향**: 회사와 테이블이 늘수록 한 회사 사용자의 목록 조회 비용이 전체 데이터 양에 비례함. union과 lateral 너머로는 플래너가 조건을 밀어 넣지 못하는 경우가 많음.
- **개선안**
  - `co_id`(시스템 조인) 조건을 union의 각 분기 안으로 넣음.
  - 집계는 `group by`로 미리 만든 뒤 조인함.
- **확신도**
  - SQL 구조: 코드로 확인됨
  - 실제 실행계획: 추정 (DB에 접속하지 않음)

### B-08 DDL 생성·컬럼 점검에서 테이블·컬럼마다 질의하고, 입력 크기 상한이 없음
- **중요도**: 보통
- **분류**: SQL 성능 / 입력 검증
- **근거**
  - `DdlService.java:84-88`(summary)과 `:111-142`(generate)가 테이블마다 컬럼·인덱스·FK·코멘트를 3~5건씩 질의함.
  - `TableQueryService.check:228-235`
    - `CheckForm.columns`에 크기 제한이 없음.
    - 컬럼마다 질의함.
  - TableForm의 컬럼 목록도 상한 검증이 없음.
- **영향**
  - 시스템 하나의 테이블 500개로 DDL을 만들면 질의가 2,000건 이상 나감.
  - 컬럼을 수만 개 넣은 요청 하나로 커넥션을 오래 점유할 수 있음.
- **개선안**
  - 테이블 번호 목록으로 `where tbl_no = any(?)` 일괄 조회 후 메모리에서 묶음.
  - 요청 본문의 리스트에 `@Size(max=...)` 또는 서비스 진입부의 상한 검사를 둠.
- **확신도**: 코드로 확인됨

### B-09 자주 거는 조건에 인덱스가 없고, 앞쪽 와일드카드 검색이 여러 곳에 있음
- **중요도**: 보통
- **분류**: SQL / 인덱스
- **근거**: DDL `01-create-tables.sql:755-811` 기준
  - `tb_st_std_chg_hist`에는 `(std_sbj_sp_cd, sbj_no)` 인덱스만 있음. 그런데 `RequestMapper.xml`의 `findHist`는 `rqt_no`로 거름.
  - 금지어 조회의 `fbword_nm`에 인덱스가 없음.
  - `RequestMapper.xml`의 `countWaitingName`과 `countWaitingChange`가 요청 테이블을 이름·대상 컬럼으로 조인하는데, 이 컬럼들에 인덱스가 없음.
  - 다음 검색이 `ilike '%' || kw || '%'` 형태임. trigram 인덱스가 없음.
    - `SearchMapper`
    - `BisTermMapper`(3개 컬럼)
    - `AdviceMapper.xml:31`
    - `ExcelErrorMapper.xml:18`
- **영향**
  - 이력이 쌓일수록 요청 상세의 이력 조회가 전체 스캔이 됨.
  - 승인 대기 건수 계산이 요청 화면을 열 때마다 비싸짐.
- **개선안**
  - `create index on tb_st_std_chg_hist(rqt_no)`를 추가함.
  - 금지어와 요청 대상 컬럼에도 인덱스를 추가함.
  - 통합검색에는 `pg_trgm` GIN 인덱스를 검토함.
- **확신도**
  - 인덱스가 없다는 점: DDL로 확인됨
  - 운영 DB에 별도 인덱스가 있는지: 확인 못함

### B-10 일괄 승인(decideAll)이 건마다 따로 커밋하면서, 일부 예외만 잡음
- **중요도**: 보통
- **분류**: 예외 처리 / 트랜잭션
- **근거**
  - `RequestApiController.java:57-75`: 항목마다 별도 트랜잭션을 씀.
  - 잡는 예외는 `ResponseStatusException`과 `DataAccessException`뿐임.
- **영향**
  - NPE나 IllegalState 같은 다른 런타임 예외가 나면 루프가 거기서 끊김.
  - 앞의 건은 이미 커밋된 상태인데, 사용자는 500 응답만 받음. 어디까지 처리됐는지 응답에 없음.
- **개선안**: `RuntimeException`을 건 단위로 잡아 실패 목록에 넣음. 로그를 남기고 처리 결과(성공/실패 건)를 돌려줌.
- **확신도**: 코드로 확인됨

### B-11 엑셀 검증 클래스가 지나치게 크고 의존 방향이 거꾸로이며, 업로드 서비스 5~6개가 거의 같은 코드를 반복함
- **중요도**: 보통
- **분류**: 구조 / 중복
- **근거**
  - `dadic/common/service/ExcelRuleService.java`(720줄)
    - `common` 패키지에 있음.
    - 그런데 dictionary 패키지의 서비스 5개에 의존함.
    - 단어·도메인·용어·코드·업무용어 규칙이 모두 이 한 클래스에 있음.
  - `ExcelSchemaRuleService.java`(536줄)도 같은 형태임.
  - Word/Domain/Term/CodeValue/Table/BisTerm UploadService의 check/save/반려 처리 흐름이 거의 같은 코드로 복제되어 있음.
- **영향**
  - 업무용어처럼 메뉴를 추가할 때마다 공통 클래스를 고쳐야 함. 한 메뉴의 규칙을 바꾸면 다른 메뉴가 회귀할 위험이 생김.
  - 흐름에 결함이 있으면(B-03 등) 6곳을 모두 고쳐야 함.
- **개선안**
  - 메뉴별 규칙은 각 도메인 패키지로 옮김(`dictionary.excel.TermExcelRule`).
  - 공통 흐름(읽기 → 검증 → 저장 → 이력)은 하나의 템플릿에 두고, 메뉴별로 다른 부분만 전략 객체로 주입함.
- **확신도**: 코드로 확인됨

### B-12 업로드 오류 사유를 한국어 메시지 문자열 일부로 분류함
- **중요도**: 보통
- **분류**: 견고성
- **근거**: `ExcelHistoryService.reasonOf:80-100`이 메시지에 "중복", "없는" 같은 문구가 들어 있는지로 사유 코드를 정함.
- **영향**: 서비스의 오류 문구를 한 글자만 바꿔도 오류 이력의 사유 분류와 필터(`ExcelErrorService`의 `REASON_NAMES`)가 조용히 틀어짐.
- **개선안**: 검증 결과에 사유 코드(enum)를 함께 담아 넘김. 예: `new RowError(Reason.DUPLICATE, message)`.
- **확신도**: 코드로 확인됨

### B-13 다운로드가 파일 전체를 메모리 byte[]로 만들고, 다운로드 이력은 파일을 다 만든 뒤에 비트랜잭션으로 기록함
- **중요도**: 보통
- **분류**: 메모리 / 감사
- **근거**
  - `Xlsx.java:78-115`: SXSSF로 쓰지만 결과를 `ByteArrayOutputStream`에 모음.
  - `ExcelDownloadService.java:44-66`: 파일을 만든 뒤에 이력을 insert함. `@Transactional`이 아님.
- **영향**
  - 1만 행 이상의 내보내기를 여러 명이 동시에 하면 파일 크기 × 동시 요청 수만큼 힙을 씀.
  - 이력 insert가 실패해도 파일은 이미 만들어진 상태이고, 성공 순서가 보장되지 않음.
- **개선안**
  - `StreamingResponseBody`로 응답 스트림에 바로 씀.
  - 감사 이력은 응답을 보내기 전에 먼저 기록함.
- **확신도**
  - 구조: 코드로 확인됨
  - 메모리 규모: 추정

### B-14 로그인 세션 처리의 작은 약점들
- **중요도**: 낮음
- **분류**: 보안
- **근거와 내용**
  - `LoginController.java:75-86`
    - `changeSessionId`는 함(고정 공격 방어 양호).
    - Spring Security의 `SessionAuthenticationStrategy`를 거치지 않는 자체 로그인이라 CSRF 토큰을 새로 만들지 않음.
    - 비밀번호 해시(`PWD_FP`)를 세션에 보관함.
  - `LoginService`
    - 5회 실패하면 잠기고 자동 해제가 없음. 공격자가 캡차만 풀면 아는 계정을 계속 잠글 수 있음(DoS).
    - IP 기록에 `getRemoteAddr`를 써서, 프록시 뒤에서는 모든 사용자가 같은 IP로 남음.
  - `CaptchaService`: 시도 제한이 세션 단위뿐임. 새 세션을 만들면 초기화됨.
- **영향**: 각각 단독으로는 영향이 작음. 계정 잠금 남용은 관리자 개입 없이는 복구할 수 없음.
- **개선안**
  - 로그인 성공 시 `CsrfTokenRepository`로 토큰을 다시 발급함.
  - 세션에는 해시 대신 비밀번호 변경 시각이나 버전만 둠.
  - 일정 시간이 지나면 자동으로 잠금을 해제함.
  - `ForwardedHeaderFilter`와 신뢰 프록시를 설정함.
  - 캡차 시도 제한은 IP나 계정 기준으로 둠.
- **확신도**: 코드로 확인됨

### B-15 중복 로그인 차단 레지스트리가 메모리 Map이라 단일 노드에서만 맞음
- **중요도**: 낮음
- **분류**: 확장성
- **근거**: `SingleLoginRegistry`는 `ConcurrentHashMap`임.
- **영향**
  - 인스턴스를 2대 이상으로 늘리면 중복 로그인 차단이 동작하지 않음.
  - 재시작하면 상태가 사라짐.
- **개선안**: 세션 저장소(Spring Session JDBC/Redis)의 인덱스를 쓰거나 DB 테이블로 옮김.
- **확신도**: 코드로 확인됨 (다중 노드 배포 계획이 있는지는 모름)

### B-16 어느 한 회사의 ADMIN이 전역 ADMIN이 되고, ADMIN은 자기 요청을 스스로 승인할 수 있음
- **중요도**: 낮음
- **분류**: 권한 설계
- **근거**
  - `AuthContextService.java:46-107`: 소속 회사 중 한 곳이라도 ADMIN이면 컨텍스트 전체가 admin이 됨.
  - `RequestService.canProcess`: admin이면 무조건 true를 돌려주므로 자기가 낸 요청도 승인할 수 있음.
- **영향**: 의도된 정책이 아니라면 회사 간 권한이 섞이고, 승인 분리(4-eyes)가 깨짐.
- **개선안**: 의도를 확인할 것. 의도가 아니라면 다음처럼 바꿈.
  - admin 여부를 회사 단위로 판단함.
  - 자기 요청은 승인하지 못하게 막음.
- **확신도**
  - 동작: 코드로 확인됨
  - 정책 위반인지: 추정

### B-17 표준 반영 이력에 요청 번호를 붙일 때 전역 max(hist_no)를 기준으로 씀
- **중요도**: 낮음
- **분류**: 동시성
- **근거**
  - `StandardRequestService.apply:81-93`은 `findLastHistNo`(max)로 기준점을 잡음.
  - 반영한 뒤 `hist_no > 기준점`인 이력에 요청 번호를 붙임(`tagHist`).
- **영향**
  - 대상 조건으로 한 번 더 거르기 때문에 실제로 다른 요청의 이력에 잘못 붙을 가능성은 낮음.
  - 다만 다른 트랜잭션과 시퀀스 순서가 엇갈리면 경계가 흐려지는 취약한 방식임.
- **개선안**: 이력을 insert할 때 `rqt_no`를 직접 넘김.
- **확신도**: 코드로 확인됨 (실제 경합 사례는 추정)

### B-18 반려된 사용자가 다시 가입하면 기존 행을 물리 삭제하고 새로 만듦
- **중요도**: 낮음
- **분류**: 감사
- **근거**: `SignupService.java:110-117`
- **영향**: 반려 이력과 과거 사용자 번호에 연결된 기록이 사라지거나 참조가 끊길 수 있음.
- **개선안**: 상태만 되돌리는 update로 처리하거나, 이력 테이블로 옮김.
- **확신도**: 코드로 확인됨

### B-19 잔 항목 모음
- **중요도**: 낮음
- `TableUploadService.check`: 검사만 하는데 `requireWriter`를 요구하고, 시스템 행에 FOR UPDATE를 잡음. 검사 중에도 같은 시스템의 저장이 막힘.
- `CodeValueUploadService`는 회사 락 없이 도메인 락에만 의존함. 다른 사전 업로드와 락 정책이 다름.
- `CodeValueService.checkHigher:215-236`
  - 부모를 따라 올라가며 단계마다 질의함.
  - 도메인마다 따로 락을 잡으므로, 도메인을 넘나드는 순환이 동시에 만들어질 가능성이 이론상 있음.
- `TermService`
  - `activeWords`가 단어마다 `findById`를 호출함(N+1).
  - 검증 메서드가 도메인이 null이 아니라고 가정함.
- `WordMapper/TermMapper/DomainMapper`의 목록 질의가 사용 건수를 행마다 상관 서브쿼리로 계산함.
- `CompanyService.list:75`: ADMIN이 아닌 사용자에게도 도메인 전체를 읽어옴.
- `AdviceService.create`가 폼 하나에 `target()`을 두 번 호출해 질의가 중복됨. `changeStatus`는 작업 회사만 확인하고 역할은 확인하지 않음(의도 확인 필요).
- 낙관적 버전을 `modDttm.toString()`에서 만들어서, 정밀도나 시간대 설정이 바뀌면 비교가 틀어질 수 있음. 정수 버전 컬럼이 더 안전함.
- `ExcelHistoryService.limit()`가 char 단위로 잘라서 이모지 같은 서로게이트 쌍이 깨질 수 있음.
- `spring-boot-starter-validation` 의존성은 있지만 `@Valid` 기반 검증은 쓰지 않음. 폼과 행 클래스가 public 필드로 되어 있음.
- `ApiExceptionHandler`는 `@RestController`에만 적용됨. 페이지 컨트롤러의 예외는 기본 오류 페이지로 감(스택트레이스 노출은 `never`로 막혀 있음).

## 5. 화면 (Thymeleaf, JS, CSS)

### F-01 [높음] 공통 `api()`가 네트워크 오류와 세션 만료를 처리하지 않음
- 분류: fetch 오류 처리 / UX·데이터 손실
- 근거:
  - `static/js/lib/ui.js:78-95` `apiCall`에 try/catch가 없다. `fetch`가 reject되면(네트워크 단절, 서버 재기동, 업로드 크기 초과로 연결이 끊김) 예외가 그대로 호출자에게 간다. `busyRun`의 finally는 오버레이만 닫는다.
  - 호출자 대부분도 try/catch가 없다. 버튼을 먼저 비활성화하는 곳은 예외가 나면 영구히 비활성으로 남는다: `table-key-popup.js:256-258`(keySave), `advice.js:126-128`(saveAdvice), `excel-upload-popup.js:149-153`(uploadSave), `lib/advice.js:192-194`(일괄 저장).
  - 401/403 처리: `download()`만 401을 받으면 로그인으로 보낸다(`ui.js:136-140`). `api()`는 `{ok:false, data:null}`만 돌려주므로 화면에는 "저장하지 못했습니다." 같은 일반 문구만 뜬다. 서버 쪽 근거: `SecurityConfig.java:42-46`은 /api 미인증에 본문 없는 401을 준다. `application.yml:24`은 `include-message: never`다. 세션이 끝난 뒤 POST를 보내면 CSRF 토큰이 세션에 없어 403이 날 것으로 본다(추정). 예외는 `profile.js:118`뿐이다.
- 영향(시나리오):
  1. 테이블 편집기에서 컬럼 40개를 입력하는 동안 세션 60분이 지났다. [등록]을 누르면 "등록하지 못했습니다."만 뜨고, 사용자는 원인을 모른 채 새로고침해서 입력을 모두 잃는다.
  2. 11MB 엑셀을 올리면 Tomcat이 연결을 끊을 수 있다(추정). 이때 [업로드] 버튼이 비활성인 채로 남고 아무 메시지도 없다. 콘솔에는 "Unhandled promise rejection"만 찍힌다.
- 개선안: `apiCall`에서 예외를 잡아 `{ok:false, status:0, data:{message:'서버에 연결하지 못했습니다.'}}`로 정규화한다. 401과 CSRF 403은 공통으로 "로그인이 만료됐습니다" 처리로 묶는다. 이때 바로 이동하지 말고 입력이 남은 화면이면 확인을 받는다. 버튼 비활성화는 `try { … } finally { button.disabled = false; }`로 감싼다. 업로드 전에 `file.size`로 10MB를 미리 확인한다.
  ```js
  const apiCall = async (method, url, body) => {
    let response;
    try { response = await fetch(url, {...}); }
    catch { return { ok: false, status: 0, data: { message: '서버에 연결하지 못했습니다.' } }; }
    if (response.status === 401) { return { ok: false, status: 401, data: { message: '로그인이 만료됐습니다. 다시 로그인하세요.' } }; }
    ...
  };
  ```
- 확신도: 클라이언트 동작은 코드로 확인됨. 세션 만료 시 POST가 403이 되는 점과 업로드 연결 끊김은 추정.

### F-02 [낮음] 저장 버튼 대부분에 중복 요청 방지가 없음
- 분류: 중복 요청
- 근거: in-flight 가드(버튼 비활성화나 진행 중 플래그)가 있는 곳은 keySave, saveAdvice, uploadSave, 권고 일괄 저장뿐이다. 다음 저장 처리기에는 없다: `bis-terms.js:81-100`, `term-popup.js:205-246`, `word-popup.js:137-171`, `domain-popup.js:136-201`, `table-editor.js:318-334`(saveDraft, 확인창도 없음), `table-editor.js:341-354`, `code-values.js:174-199`(확인창 없음), `companies.js:97-117`, `user.js:139-164`, `approvals.js:145-153`, `lib/request-detail.js:83-98`. 바쁨 오버레이는 400ms 뒤에야 뜨므로(`ui.js:6,50`) 그 사이에는 클릭과 Enter 반복이 그대로 들어간다.
- 영향: 
  - 테이블 편집기 [임시저장]을 빠르게 두 번 누르면 `current.draftNo`가 아직 null이라 POST `/drafts`가 두 번 간다. 같은 테이블의 임시저장본이 둘 생기거나 두 번째가 충돌 오류로 보일 수 있다(서버 제약에 따라 다름, 추정).
  - 유효값 [저장]을 두 번 누르면 새 행 POST가 두 번 가서 두 번째가 409(중복 코드)를 받는다. 실제로는 저장됐는데 화면에는 "1건 실패"가 뜬다.
  - 업무용어 신규 저장도 같은 방식으로 두 번째 요청이 409가 되어, 성공했는데도 "같은 이름" 오류 메시지가 보인다(서버가 중복을 막으므로 데이터는 안전하다).
- 개선안: 공통 헬퍼 하나로 처리한다. 예: `const once = (button, work) => async () => { if (button.disabled) return; button.disabled = true; try { await work(); } finally { button.disabled = false; } };`
- 확신도: 코드로 확인됨(임시저장본 중복 여부만 추정).
- 작성자 재확인: `bis-terms.js:81-90`처럼 `window.confirm`을 거치는 저장은 확인창이 연타를 대부분 막는다. 실제 위험은 확인창이 없는 임시저장·유효값 저장에 집중되므로 중요도를 보통에서 낮음으로 내렸다. 위 업무용어 신규 저장 시나리오는 가능성이 낮다.

### F-03 [보통] 업무용어(bis-term) 수정에 낙관적 잠금이 없어 덮어쓰기 손실이 생김 (B-04와 같은 결함, 화면 측)
- 분류: 동시성 / 데이터 무결성(최신 기능)
- 근거: `bis-terms.js:90-93` PUT 본문에 version이 없다. 서버 `BisTermService.java` `BisTermForm(name, engName, alias, useYn, definition)`에도 version 필드가 없다. 단어·도메인·용어·테이블은 모두 `version`을 보내고 409로 막는다(`word-popup.js:147`, `domain-popup.js:174`, `term-popup.js:224`).
- 영향: A가 업무용어 편집 창을 열어 둔 사이 B가 엑셀 업로드로 같은 용어의 정의를 바꾼다. A가 [저장]을 누르면 B의 변경이 아무 경고 없이 사라진다. 업로드 후 `onChanged: load`는 목록만 다시 읽고, 열려 있는 편집 창의 값은 갱신하지 않는다(`bis-terms.js:125`).
- 개선안: 다른 표준 엔터티처럼 `version`(또는 `mod_dttm`)을 응답에 넣고, PUT에서 비교해 409를 돌려준다. 화면은 409를 받으면 "다른 사용자가 바꿨습니다. 다시 불러올까요?"로 안내한다.
- 확신도: 코드로 확인됨.

### F-04 [보통] 여러 요청으로 나눠 저장하다 일부만 성공하면 재시도가 불안정함
- 분류: 비동기 / 부분 커밋
- 근거:
  - `code-values.js:181-194`: 행마다 순차 요청을 보낸다. 실패가 하나라도 있으면 `return`해서 성공한 행의 `origin`을 갱신하지 않고 다시 읽지도 않는다. 성공한 신규 행은 계속 `isNew`/`changed()` 상태로 남는다.
  - `domain-popup.js:173-199`: PUT(도메인)을 먼저 보내고, 유효값 PATCH와 POST를 각각 보낸다. 서로 다른 트랜잭션이다.
- 영향: 유효값 5행 중 1행이 실패한 뒤 사용자가 고쳐서 다시 [저장]하면 이미 저장된 신규 4행이 다시 POST되어 모두 409가 된다. 결과는 "1건 저장, 4건 실패"처럼 사실과 반대로 표시된다. 도메인 쪽은 신청(202)은 접수됐는데 유효값 일부만 반영된 중간 상태가 남을 수 있다.
- 개선안: 실패가 있어도 성공한 행은 `origin`을 갱신하거나 서버 값으로 다시 그린다. 더 근본적으로는 일괄 저장 API 하나로 묶어 서버 트랜잭션 하나로 처리한다.
- 확신도: 코드로 확인됨.

### F-05 [보통] 목록 조회에 응답 순서 가드가 없어 늦게 온 응답이 최신 화면을 덮음
- 분류: 비동기 경합
- 근거: `pager.js:7-10` `move()`는 매번 `reload()`를 호출한다. 다음 목록 `load()`에는 요청 순번 가드가 없다: `bis-terms.js:50`, `terms.js:25`, `words.js:23`, `domains.js:22`, `tables.js:43`, `user.js:24`, `draft.js:18`, `advice.js:36`, `approvals.js:60`, `my-request.js:34`, `code-values.js:29,130`. 반면 `search.js:184-191`, `excel-error.js:46-52`, `pick-search.js:25-32`, `term-popup.js:30-36`에는 가드가 있어 같은 문제를 이미 알고 해결한 패턴이 섞여 있다.
- 영향: [다음]을 400ms 안에 두 번 누르면 page=3 요청이 먼저 도착하고 page=2 응답이 나중에 와서 2쪽이 보인다. 그런데 pager 내부 `page`는 3이라 다음 클릭에서 4쪽으로 건너뛴다. 조회 조건을 바꿔 [조회]를 누른 직후에 이전 조건의 느린 응답이 덮는 경우도 같다. 내 승인 화면에서는 이렇게 어긋난 목록 위에서 체크박스를 골라 일괄 승인할 수 있다.
- 개선안: `createPager`나 공통 `load` 래퍼에 요청 순번을 넣는다(`search.js`의 `gridRequest` 패턴을 공통화). `AbortController`로 이전 요청을 취소하는 방법도 있다.
- 확신도: 코드로 확인됨(실제로 일어나려면 400ms 안에 클릭해야 함).

### F-06 [보통] 입력할 때마다 검색 요청을 보내고(디바운스 없음), 바쁨 모달이 입력 포커스를 가져감
- 분류: 성능 / UX / 접근성
- 근거: `pick-search.js:24-34`는 `input` 이벤트마다 API를 호출한다(용어 검색 `term-search.js:16`, 도메인 검색 `table-editor.js:390`). 모든 `api()`는 400ms 뒤 `busyDialog.showModal()`을 띄운다(`ui.js:33-44`).
- 영향: 응답이 400ms를 넘으면 글자를 칠 때마다 모달이 떠서 포커스가 검색창에서 빠진다. 그 사이 입력한 키는 버려진다. 모달이 닫힌 뒤 포커스가 원래 입력창으로 돌아오는지는 브라우저마다 다르다(추정). "주문번호"를 치는 동안 요청이 4~8번 간다.
- 개선안: 250~300ms 디바운스를 넣는다. 타이핑 검색과 콤보박스용 조회는 `busy` 오버레이를 쓰지 않는 옵션(`api(method, url, body, { quiet: true })`)으로 보낸다.
- 확신도: 요청 폭주는 코드로 확인됨. 포커스 상실과 키 유실은 추정(응답 지연에 따라 다름).

### F-07 [보통] 콤보박스를 만들 때마다 전역 리스너가 쌓이고 해제되지 않음(FK 팝업)
- 분류: 이벤트 리스너 누수
- 근거: `lib/combobox.js:147-152`는 인스턴스마다 `window.resize`와 `document.scroll`(capture) 리스너를 등록하고 해제 API가 없다. `table-key-popup.js:54-81` `refCell`은 `renderColumns()`(체크박스 변경, 참조 테이블 변경, 항목 전환마다 호출)가 돌 때마다 선택된 컬럼 수만큼 `comboBox`를 새로 만든다.
- 영향: FK를 여러 개 편집하면서 컬럼 체크를 수십 번 바꾸면 수백 개의 리스너와 분리된 DOM(클로저가 잡고 있음)이 페이지 수명 내내 남는다. 이후 스크롤 이벤트마다 모든 핸들러가 실행된다. 이 앱은 한 페이지를 오래 띄워 두는 업무 화면이라 누적된다.
- 개선안: `comboBox`가 `destroy()`를 돌려주게 하고 다시 그리기 전에 호출한다. 또는 `AbortController`의 `signal`로 등록한 뒤 일괄 해제한다. 전역 스크롤 리스너는 목록이 열려 있을 때만 붙인다.
- 확신도: 코드로 확인됨.

### F-08 [보통] 접근성: 폼 라벨이 연결되지 않고, 업무용어 편집은 키보드로 열 수 없음
- 분류: 접근성(WCAG 1.3.1, 2.1.1, 4.1.2)
- 근거:
  - 팝업과 편집 폼 대부분이 `<span>라벨</span><input>` 구조다(`dictionary/bis-term.html:36-40`, `popup/term.html:10-35`, `popup/domain.html:10-21`, `user/user.html:69-79` 등). `<label for>`나 `aria-labelledby`가 없어 스크린리더가 입력란 이름을 읽지 못한다.
  - 클릭으로만 동작하는 행: `bis-terms.js:65-72`, `code-values.js:44-50`, `search.js:142-157`의 `tr.selectable`에는 tabindex, role, 키 처리기가 없다. **업무용어는 행 클릭이 편집 창을 여는 유일한 경로라 키보드 사용자는 기존 용어를 수정할 수 없다.** 같은 코드베이스의 `companies.js:48-52`에는 tabindex와 Enter 처리가 있어 일관성도 없다.
  - 탭 상태는 `class="primary"`로만 표시된다(`search.js:210`, `excel-error.js:72`). `aria-pressed`/`aria-selected`가 없다. 로그인 캡차 [새로 고침]은 `tabindex="-1"`이다(`auth/login.html:46`).
- 개선안: `<label for="termName">`로 바꾼다(그리드 배치는 유지 가능). 행 선택은 첫 셀에 `<button>`이나 `<a href="#">`를 두거나 `tabindex="0"`과 Enter/Space 처리를 공통 헬퍼로 넣는다. 탭에는 `aria-pressed`를 둔다. 캡차 새로고침의 tabindex는 제거한다.
- 확신도: 코드로 확인됨.

### F-09 [낮음] 주요 색의 대비가 부족함
- 분류: 접근성 / CSS
- 근거: `common.css:3,44,77,125`. 흰 글자와 `#00a99d`(primary 버튼, 메뉴 그룹 제목)의 대비는 약 2.9:1, 팝업 제목 띠 `#00988d`는 약 3.6:1로 계산된다. 12~13px 텍스트에 필요한 AA 기준 4.5:1에 못 미친다.
- 개선안: 텍스트가 올라가는 배경은 `#00796f` 수준(약 5:1)으로 진하게 하거나 글자를 굵고 크게 한다.
- 확신도: 계산으로 확인(실제 렌더 측정은 안 함).

### F-10 [낮음] `tables.js`에서 `isApprover`에 문자열 `'false'`가 들어감
- 분류: 버그(잠재)
- 근거: `tables.js:17,109` `approver`는 dataset 문자열(`'true'`/`'false'`)이고 그대로 `isApprover: approver`로 넘어간다. `'false'`는 truthy다. 지금은 `isSchema`가 true라서 `excel-upload-popup.js:10,140`의 결과가 우연히 같다.
- 영향: 업로드 팝업의 분기가 바뀌면 USER가 승인자 흐름(사유 생략, "저장" 문구)을 타게 된다.
- 개선안: `isApprover: approver === 'true'`.
- 확신도: 코드로 확인됨.

### F-11 [낮음] 실패 경로의 자잘한 결함 묶음
- 분류: 오류 처리
- 근거와 영향:
  - `shell.js:20-25`: 작업 회사 변경이 실패하면 아무 안내도 없고 select는 새 회사로 바뀐 채 남는다. 화면의 회사와 세션의 회사가 달라 보인다.
  - `profile.js:45-51`: 프로필 조회가 실패하면 빈 화면이 된다. 이후 [회사 추가 신청]을 누르면 `profile.companies`에서 TypeError가 난다(`profile.js:77`).
  - `domain-popup.js:92`: 코드 조회가 실패하면 `codes.groups`가 빈 배열이라 `codes.groups[0].cdVal`에서 TypeError가 나고, 도메인 등록 창이 열리지 않는다.
  - `bis-terms.js:129`: 첫 조회가 끝나거나 실패하기 전에 엑셀 다운로드를 누르면 `count`가 `undefined`라서 "업무용어 undefined 건"이 표시된다.
  - `signup.js:49-50`: 회사 목록 조회가 실패해도 안내 없이 빈 select만 보인다.
  - `ui.js:148-150`: `createObjectURL` 직후 바로 `revokeObjectURL`을 호출한다. 일부 브라우저에서 다운로드가 취소될 수 있다. `setTimeout`으로 미루는 것이 관례다.
- 확신도: 코드로 확인됨(브라우저별 다운로드 취소는 추정).

### F-12 [낮음] 모듈이 import될 때 고정 DOM ID에 결합되고, 팩토리가 싱글턴 DOM을 공유함
- 분류: 구조 / 리스너 중복 위험
- 근거: `excel-download-popup.js:3-17`과 `ddl-popup.js:3-23`은 import 시점에 `getElementById`와 `addEventListener`를 실행한다. 해당 dialog가 없는 페이지에서 import하면 바로 TypeError가 난다. `excel-upload-popup.js:105-173`은 호출될 때마다 같은 전역 ID 요소에 리스너를 추가한다. 지금은 페이지마다 한 번만 호출해서 문제가 없다.
- 영향: 한 페이지에서 업로드 팝업을 두 대상(예: 도메인+유효값)으로 쓰는 순간 점검과 업로드가 두 번씩 실행된다.
- 개선안: 팩토리가 루트 요소를 인자로 받고 그 안에서 찾게 한다. 초기화는 명시적인 `init()` 호출로 옮긴다.
- 확신도: 코드로 확인됨(현재는 발생하지 않음).

### F-13 [낮음] 중복 코드와 마크업 복제
- 분류: 유지보수
- 근거:
  - `const field = (id) => document.getElementById(id)`가 거의 모든 파일에 있다. `emptyRow`는 10곳 이상에 있다.
  - `codesOf`/`options`가 `term-popup.js:21,337`과 `domain-popup.js:19,261`에 중복이다.
  - 변경 이력 렌더링이 `table-popup.js:112-127`과 `draft.js:127-142`에서 같다.
  - 테이블 상세와 이력 dialog 마크업이 `schema/draft.html:39-74`와 `schema/popup/table.html:5-47`에 복제되어 있다.
  - `setPeriod`가 `approvals.js:30`과 `my-request.js:10`에 중복이다.
  - "엑셀 작업" 메뉴의 긴 삼항식 한 줄이 5개 페이지에 복붙되어 있다.
  - 목록, pager, 총건수, 빈 행 패턴이 11개 페이지에 반복된다.
- 영향: F-05, F-02 같은 공통 결함을 고칠 때 손댈 곳이 10여 군데다. 일부만 고쳐지는 일이 이미 생겼다(경합 가드가 일부 화면에만 있음).
- 개선안: `lib/list-page.js` 같은 공통 목록 모듈(조회, 경합 가드, pager, 빈 행, 총건수)과 `lib/dom.js`(field, emptyRow)로 모은다. 상세와 이력 dialog는 Thymeleaf fragment 하나로 공유한다.
- 확신도: 코드로 확인됨.

### F-14 [낮음] CSS 구조: 쓰지 않는 규칙과 경계가 모호한 파일 분리
- 분류: CSS 구조
- 근거:
  - `common.css:136-145`의 iframe, `dialog.embed`, `body.popup`, `body.embed` 규칙과 `:152-154`의 `body[data-role]` 기반 `.u-only/.a-only/.m-only` 규칙은 쓰이지 않는 것으로 보인다. `shell.html`은 body에 data-role을 두지 않고, 템플릿에도 해당 클래스가 없다.
  - `.auth`, `.field-line`, `.field-grid`도 사용처가 보이지 않는다.
  - `common.css`와 `app.css`의 분리 기준("구현에서 추가한 스타일")이 기능별이 아니다. `#companyRows`, `#excelUploadDialog` 같은 ID 셀렉터와 `!important`가 섞여 있다.
  - 날짜와 요청자를 적은 이력성 주석이 CSS에 누적되어 있다(이력은 VCS의 역할이다).
- 개선안: 사용하지 않는 규칙을 정리하고, 토큰·레이아웃·컴포넌트 단위로 파일을 나누고, ID 셀렉터를 클래스로 바꾼다.
- 확신도: 템플릿과 JS 전수 grep 기준으로 미사용이라 판단했다(동적 클래스 조합까지 완전히 보장하지는 못함).

### F-15 [낮음] 로그인 화면이 비밀번호 관리자의 자동 채우기를 강제로 지움
- 분류: 보안 UX
- 근거: `login.js:19-38`은 150ms와 600ms 뒤, 그리고 pageshow 때 아이디와 비밀번호를 지운다. `login.html:35,41`은 `autocomplete="off"`와 `new-password`를 쓴다.
- 영향: 사용자가 비밀번호 관리자를 쓰기 어려워지고, 짧고 외우기 쉬운 비밀번호를 쓰게 된다. NIST SP 800-63B는 붙여넣기와 관리자 사용을 허용하라고 권고한다. 공용 PC 대응이 목적이었다면 효과도 제한적이다.
- 개선안: `autocomplete="username"` / `current-password`로 바꾸고 강제로 지우는 코드는 제거한다. 공용 PC 문제는 세션 정책으로 다룬다.
- 확신도: 코드로 확인됨(의도는 주석으로 확인).

## 6. 테스트

### T-01 [높음] FlowIT는 순서에 의존하고 다시 돌리면 실패하는 거대한 시나리오다
- 분류: 격리 / 재현성
- 근거:
  - `FlowIT.java:53-56` 하나의 클래스(1,962줄)에서 `@Order(1~18)`로 상태를 이어 간다. 예: `bisTermFlow`(Order 18, `:1430`)는 `wordFlow`(Order 4, `:566-581`)가 DB에 넣은 `reader@company.com`에 의존하지만, 이에 대한 Assumption이 없다.
  - 비멱등성: `wholeFlow`는 `adminCommandService.judge(ADMIN_ID) == CREATE`와 `tb_us_belon_chg_hist` 건수 == 1을 단언한다(`:187-190`). 같은 DB에서 두 번째로 실행하면 반드시 실패한다. 테스트 안에 스키마나 데이터 초기화가 없다(`src/test/resources` 없음).
  - 실패하면 정리가 남는다: `:1521-1525`에서 고정 키 9002로 넣은 행은 `:1552-1553`에서 지우는데, 그 사이 단언이 실패하면 지워지지 않는다. 9001 시스템의 `dbms_cd`를 바꾼 것(`:1392-1423`)도 마찬가지다.
  - 직접 SQL로 상태를 조작하는 곳이 27곳이다.
- 영향: 앞 메서드 하나가 실패하면 뒤의 10여 개가 엉뚱한 메시지("login should succeed for reader…")로 연쇄 실패해 원인을 찾기 어렵다. 로컬과 CI에서 다시 돌리려면 사람이 DB를 수동으로 다시 만들어야 한다. 병렬 실행은 불가능하다.
- 개선안: 기능별 클래스로 나눈다. 각 클래스가 `@Sql`(스키마+시드) 또는 Testcontainers PostgreSQL로 깨끗한 DB에서 시작하게 한다. 공통 사용자는 `@BeforeAll` 픽스처로 만든다. 직접 SQL로 바꾼 상태는 `try/finally`로 되돌리거나, 트랜잭션 롤백 테스트로 바꾼다.
- 확신도: 코드로 확인됨.

### T-02 [높음] 기본 `gradle test`에서는 컨트롤러·보안·CSRF·MyBatis 매퍼 검증이 하나도 돌지 않음
- 분류: 커버리지 공백 / 실DB 의존
- 근거: 웹 계층과 매퍼를 건드리는 유일한 테스트가 FlowIT인데, `@EnabledIfEnvironmentVariable(DADIC_IT_URL … /dadic_it)`(`:54`)로 막혀 있다. 나머지 10개 클래스는 Mockito 서비스 단위 테스트다. `@WebMvcTest`, `@MybatisTest`, Testcontainers가 없다(`build.gradle` 의존성에도 없음).
- 영향: 환경 변수가 없는 CI나 다른 개발자 PC에서는 `SecurityConfig`의 permitAll 목록, CSRF, 401/403 진입점, `ApiExceptionHandler`의 JSON 형식, 매퍼 XML 오타, SQL 문법이 깨져도 빌드가 초록색이다. 예를 들어 `/api/bis-terms`가 실수로 permitAll에 들어가도 잡히지 않는다.
- 개선안: Testcontainers(PostgreSQL)를 기본 테스트 경로에 넣어 FlowIT를 항상 돌게 한다. 또는 최소한 DB 없이 돌 수 있는 `@WebMvcTest` + `spring-security-test`로 보안 매트릭스(익명 401, CSRF 없는 POST 403, 타사 403, 정상 200)를 엔드포인트별로 검증한다.
- 확신도: 코드로 확인됨.

### T-03 [높음] 프런트엔드 JS 테스트가 전혀 없음
- 분류: 커버리지 공백
- 근거: `static/js` 34개 파일(약 5,000줄)에 테스트도 실행 도구(package.json, Vitest/Jest, Playwright)도 없다. FlowIT의 화면 검증은 HTML 문자열 `contains` 수준이다(`:239-247`, `:1433-1436`).
- 영향: F-01, F-05, F-10 같은 결함은 서버 테스트로는 원리상 잡을 수 없다. `combobox`(키보드 탐색, ARIA), `pager`(쪽 보정), dirty 확인, 재신청 채우기(`fillResubmit`), 엑셀 업로드 상태 전이 같은 복잡한 클라이언트 로직이 회귀 보호 없이 바뀐다.
- 개선안: 라이브러리를 늘리지 않는 방향이라면 Node 내장 `node:test` + jsdom으로 `lib/*.js`(ui, pager, combobox, pick-search)를 단위 테스트한다. 핵심 흐름 3~5개(로그인, 용어 등록, 업무용어 편집, 엑셀 업로드)는 Playwright로 E2E 테스트를 만든다.
- 확신도: 코드로 확인됨.

### T-04 [보통] 최신 기능인 업무용어의 테스트 공백
- 분류: 커버리지
- 근거: `BisTermService`와 `BisTermUploadService`의 단위 테스트가 없다(grep 결과 0건). FlowIT `bisTermFlow`(`:1428-1480`)는 정상 흐름, 409, 400, 404, 업로드 집계만 본다. 다음이 빠져 있다.
  - 인가 음성 케이스: 다른 회사(`/api/companies/ACME/bis-terms`) 403, 작업 회사가 아닌 소속 회사 403(`requireRequester`의 핵심 분기), 익명 401, CSRF 없는 POST 403
  - 길이 경계(100/200/500/4000자)와 `useYn`이 Y/N이 아닌 값을 API로 보냈을 때
  - `/excel-errors/bis-terms.xlsx` 오류 행 다운로드(화면 `excel-upload-popup.js:19`가 만드는 URL)
  - 동시 수정(F-03)
- 영향: 업무용어는 USER도 신청 없이 바로 쓸 수 있어 권한 분기가 회귀하면 영향이 크다. 그런데 이를 막는 테스트가 없다.
- 개선안: `BisTermServiceTest`(Mockito, 고정 Clock)로 `validate`와 `requireRequester` 분기를 검증하고, 인가 매트릭스는 T-02의 MVC 테스트에 추가한다.
- 확신도: 코드로 확인됨.

### T-05 [보통] 단언이 JSON 문자열 부분 일치에 의존해 거짓 통과 위험이 있음
- 분류: 단언 품질
- 근거:
  - `assertTrue(body(...).contains("\"total\":1"))`(`:1450`, `:1538`, `:1542` 등)는 total이 10, 11, 100이어도 통과한다.
  - `assertFalse(body(...).contains("false"))`(`:689`)는 검증 대상과 무관한 필드의 "false"에도 반응한다.
  - version은 정규식과 `indexOf`로 추출한다(`:510`, `:1515`, `:1959`).
  - 요청 JSON을 이스케이프 없이 문자열로 이어 붙인다(`:1308-1318`, `:323-326`).
- 영향: 회귀가 있어도 테스트가 통과할 수 있다. 응답 필드 순서나 공백이 바뀌면 이유 없이 깨진다.
- 개선안: `MockMvcResultMatchers.jsonPath("$.total").value(1)`과 `ObjectMapper`로 요청과 응답을 다룬다. 업로드 집계도 `jsonPath("$.registered")`로 검증한다.
- 확신도: 코드로 확인됨.

### T-06 [보통] 서비스 단위 테스트가 일부 도메인에만 있음
- 분류: 커버리지 / 테스트 피라미드
- 근거: 단위 테스트는 Captcha, Login, Signup, AdminCommand, Policy, Domain, Term, Word, Request, Profile 서비스에만 있다. `TableService`, `TableKeyService`, `DdlService`와 4개 Dialect, `AdviceService`, `SearchService`, 각종 `*UploadService`/`ExcelRuleService`, `CodeValueService`, `UserService`, `CompanyService`, `BisTermService`는 FlowIT 시나리오로만 검증된다.
- 영향: DDL 방언(Oracle, MySQL, MSSQL)의 타입 매핑이나 엑셀 규칙의 경계값을 바꿔도 DB 없이 빠르게 돌릴 회귀 테스트가 없다. T-02 때문에 기본 빌드에서는 사실상 검증이 0이다.
- 개선안: Dialect는 순수 함수에 가까우므로 파라미터화 테스트(`@ParameterizedTest`)로 타입별 DDL 문자열을 고정한다. 업로드 규칙은 행 단위 검증 함수를 단위 테스트한다.
- 확신도: 코드로 확인됨(서비스의 순수성 정도는 일부만 확인함).

### T-07 [낮음] 벽시계와 고정 미래 날짜에 의존해 시간이 지나면 깨짐
- 분류: 취약성(시간)
- 근거: FlowIT는 `LocalDate.now()`와 하드코딩한 `"2030-12-31"`, `"2031-12-31"` 종료일을 함께 쓴다(`:386-387`, `:438-445`, `:1184`). 서버는 오늘보다 앞선 종료일을 거부한다(`RequestServiceTest.endDateBeforeTodayIsRefused`로 확인).
- 영향: 2031년 이후 실행하면 승인과 연장 단계가 400으로 실패한다. 단위 테스트는 고정 `Clock`을 써서 문제가 없다(좋은 점).
- 개선안: `LocalDate.now().plusYears(5)`처럼 상대 날짜를 쓰거나, 테스트 컨텍스트에 고정 `Clock` 빈을 주입한다.
- 확신도: 코드로 확인됨.

## 7. 잘 된 점

### 백엔드
- MyBatis 매퍼 전체에서 `${}`를 쓰지 않음(grep으로 확인). LIKE 검색은 `likeKey`로 이스케이프하고 `escape '\'`를 명시함.
- 락 순서가 일관되고 주석으로 명시되어 있음.
  - 사전: 회사 → 단어/도메인(공유) → 용어
  - 스키마: 시스템 → 테이블 → 임시 → 도메인/용어
- 주요 엔터티는 낙관적 버전으로 동시 수정을 막음.
- DDL 생성기의 방어가 견고함.
  - 식별자는 `PLAIN_NAME`으로 검사한 뒤 인용함.
  - DEFAULT 값은 화이트리스트(`SAFE_DEFAULT`)로 거름.
  - DBMS별로 리터럴과 코멘트를 이스케이프함.
- 로그인
  - 계정이 없을 때도 더미 해시로 응답 시간을 맞춤.
  - 캡차, 실패 잠금, 세션 ID 교체가 있음.
  - 감사 로그에 넣는 값을 정제함.
- 오류 응답에 스택트레이스를 내보내지 않음. CSP 헤더를 설정함.
- 권한 검사가 대상 회사를 요청 파라미터가 아니라 DB 행에서 다시 읽음(`lockTarget`). ADMIN 수 보장도 락으로 처리함.
- 승인 처리가 직접 저장 때와 같은 규칙을 다시 적용함.
- DB의 부분 유니크 인덱스가 서비스의 중복 검사와 일치함. 예: `ux_st_bis_trm_nm (co_id, upper(bis_trm_nm))`. 마지막 방어선이 DB에 있음.
- 엑셀 출력 셀을 문자열로 써서 수식 주입 위험을 줄임.
- 오류 이력 내보내기에 상한(1만 건)을 두고, 결과·사유 코드를 화이트리스트로 검사함(`ExcelErrorService`).

### 화면·테스트
1. **XSS 방어가 일관됨.** 동적 DOM은 모두 `el()` 헬퍼로 `textContent`/`setAttribute`를 거쳐 만든다(`ui.js:159-174`). 코드 전체를 grep했을 때 `innerHTML`, `insertAdjacentHTML`, `th:utext`, `th:inline`, 인라인 `on*=` 속성이 0건이다. `href`에 사용자 데이터를 넣는 곳도 없다.
2. **CSP와 CSRF 구성이 견고함.** `script-src`가 `'self'`(default-src)라서 인라인 스크립트가 원천 차단되고 `frame-ancestors 'none'`도 있다(`SecurityConfig.java:59-61`). CSRF는 기본으로 켜져 있고, 메타 태그의 토큰을 모든 변경 요청 헤더에 싣는다(`ui.js:1-4,84-86`). 로그아웃은 POST 폼이다. 세션 쿠키는 HttpOnly에 SameSite=Lax다.
3. **엑셀 내보내기가 문자열 셀만 씀.** POI `setCellValue(String)`(`Xlsx.java:95,172`)라서 수식 주입(CSV/Formula injection)이 생기지 않는다.
4. **전역 오염이 없음.** 페이지 스크립트는 ES 모듈이고, 비모듈 스크립트(`shell.js`, `login.js`)는 IIFE로 감쌌다.
5. **경합 처리 패턴을 이미 갖추고 있음.** `search.js`, `excel-error.js`, `pick-search.js`, `term-popup.js` compose, `table-key-popup.js` 참조 컬럼 조회, `companies.js`에는 요청 순번 가드가 있다. F-05는 이 패턴을 공통화하면 해결된다.
6. **네이티브 `<dialog>`와 ARIA 콤보박스** 구현(`combobox.js`의 role, aria-expanded, aria-activedescendant, IME 조합 중 키 무시)이 잘 되어 있다. 저장하지 않은 내용이 있을 때 확인하는 처리(dirty-check)와 ESC/X 닫기 연동(`shell.js:57-62`)도 세심하다.
7. **단위 테스트 품질이 좋음.** 고정 `Clock`과 `MutableClock`으로 시간을 제어하고, Mockito `verify(never())`로 "부작용이 없어야 함"을 단언한다. 실패 메시지 정책(계정 존재 여부를 숨기는 일반 문구)까지 검증한다.
8. **통합 테스트의 안전장치.** FlowIT는 DB 이름이 `/dadic_it`로 끝날 때만 실행되고 접속 정보는 환경 변수로 받는다. 운영 DB를 실수로 건드리지 않게 막는다.

## 8. 검토 범위

### 백엔드
- `src/main/java/dadic` 아래 전부:
  - config, security, auth/login/signup/captcha, profile/user/company, admin command
  - common(excel, service, menu, code)
  - dictionary(word/domain/term/codevalue/bisterm 서비스, 업로드 서비스, API 컨트롤러)
  - request(서비스, API 컨트롤러)
  - schema(Table/TableQuery/TableKey/Ddl 서비스, DdlDialect와 하위 클래스)
  - advice(AdviceService, ExcelErrorService), search
- `src/main/resources/mapper` 아래 Table, Request, BisTerm, Search, Advice, ExcelError, Word/Term 매퍼. 나머지 매퍼는 grep으로 확인함.
- `application.yml`, `application-admin-command.yml`, `build.gradle`
- DDL `01-create-tables.sql:755-811`(인덱스 부분)

### 화면·테스트
- 템플릿 전부: `templates/layout/shell.html`, `auth/*`, `error/*`, `portal/portal.html`, `request/*`, `advice/*`, `dictionary/*.html`, `dictionary/popup/*`, `schema/*.html`, `schema/popup/*`, `user/*`(26개)
- JS 전부: `static/js/*.js` 25개, `static/js/lib/*.js` 9개
- CSS 전부: `common.css`, `app.css`, `login.css`
- 테스트: 단위 테스트 10개 클래스 중 `PolicyTest`, `TermServiceTest`, `CaptchaServiceTest`, `LoginServiceTest`는 전체를 읽었다. `DomainServiceTest`, `WordServiceTest`, `RequestServiceTest`는 테스트 목록과 단언 위주로 훑었다. `FlowIT.java`는 1~650, 1000~1060, 1300~1320, 1420~1560, 1849~1870, 1915~1962행을 읽었고 나머지는 grep(메서드, Order, Assumption, 직접 SQL, 단언 패턴)으로 확인했다.
- 사실 확인용 백엔드: `SecurityConfig.java`, `Access.java`, `ApiExceptionHandler.java`, `BisTermApiController/PageController/UploadController.java`, `BisTermService.java`(검증, 인가 부분), `StandardRules.java`(require* 부분), `TermService.java`(인가 grep), `Xlsx.java`(셀 쓰기 grep), bis-term 매퍼 XML의 insert 구문, `application.yml`(비밀값 줄 제외), `build.gradle`
- 보조: 페이지별 조합 템플릿의 중복 ID 검사(스크립트, 중복 없음), `build/test-results`의 기존 결과 요약

## 9. 확인하지 못한 부분

- 빌드, 테스트, 앱, 브라우저, DB를 실행하지 않았다. 성능 수치와 실행계획, 브라우저 동작은 추정이다.
- `static/img`의 이미지 파일은 검토하지 않았다.
- 의존성 라이브러리의 알려진 취약점 점검과 정적 분석 도구 실행은 하지 않았다.
- 설계 문서를 읽지 않았으므로, 의도된 정책을 결함으로 적었을 수 있다(B-01 일부, B-16, B-19 일부).

### 백엔드
- 일부만 보거나 grep으로만 확인한 것
  - `CodeValueMapper.xml`, `DomainMapper.xml`, `TableKeyMapper.xml` 전체
  - `TableKeyApiController` 본문
  - 대부분의 Row 클래스
- 읽지 못한 것
  - `AdviceApiController`, `AdvicePageController`, `ExcelErrorApiController`, `ExcelErrorPageController`
  - `PortalController`
  - 도메인·용어·코드값·검색 Page 컨트롤러
  - Domain/Term/CodeValue 업로드 컨트롤러
  - 위 컨트롤러들의 권한 검사가 서비스에 있다는 전제로 판단했음.
- 확인하지 못한 것
  - 실제 실행계획, 운영 DB에 추가 인덱스가 있는지, 실제 부하 수치
  - 배포 형태(단일/다중 노드, 프록시 유무)
  - B-16과 B-19의 일부는 의도된 정책인지 알 수 없음.
- 백엔드 검토자의 범위 밖(화면·테스트 검토에서 다룸): 테스트 코드, JS/HTML(`domain-popup.js`의 호출 줄만 확인)

### 화면·테스트
- `docs/`: 지시에 따라 읽지 않았다.
- `config/application-local.yml`, `application-admin-command.yml`: 접속 정보가 있을 수 있어 열지 않았다.
- FlowIT의 650~1000, 1060~1300, 1560~1849행 본문(grep으로만 확인). `SignupServiceTest`, `ProfileServiceTest`, `AdminCommandServiceTest`의 세부 단언
- `static/img`(SVG, GIF) 내용, MyBatis 매퍼 XML 전반(bis-term insert 한 곳만 봄), bis-term 외 백엔드 서비스의 상세 로직
- 실행해야 확정되는 사항: 세션 만료 시 POST의 실제 응답 코드(403 추정), 바쁨 모달이 닫힌 뒤의 포커스 복원, 크기 초과 업로드 때의 연결 끊김, 실제 색 대비 렌더값. 앱, 테스트, 브라우저 중 어느 것도 실행하지 않았다.
