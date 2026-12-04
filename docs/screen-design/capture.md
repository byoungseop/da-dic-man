# 화면설계서 캡처 조건

설계서 이미지를 다시 찍을 때 같은 모양이 나오도록 조건을 남긴다. 캡처를 추가하거나 바꾸면 이 문서도 고친다.

## v2.0 (GS ITM 업무 시스템 디자인 적용)
v2.0은 디자인 적용(`docs/mockups/common.css`)에 맞춰 캡처 72장 전체를 다시 찍었다. 화면 상태와 번호 표시는 아래 v1.x 조건과 같고, 파일명은 `images/{화면ID}-{순번}_v2.0.jpg`이다. 이전 버전 이미지는 `images/`에 그대로 두었다.

- 시안 서버: 프로젝트 루트에서 `npx http-server docs/mockups -p 8080 -c-1` (`.claude/launch.json`의 `mockups`와 같다)
- 캡처 스크립트: `docs/screen-design/capture/`. 화면 묶음별 스크립트(`cap-*.js`)와 공통 도구(`harness.js`)로, puppeteer-core와 Chrome으로 상태를 만들고 번호를 표시해 찍는다.
  - 준비: `cd docs/screen-design/capture` 후 `npm install`. Chrome 위치가 다르면 환경 변수 `CHROME`에 지정한다.
  - 실행: 시안 서버를 켠 뒤 `node cap-A.js`처럼 묶음별로 실행한다. `images/`에 `_v2.0.jpg`를 쓰므로 다시 찍으면 덮어쓴다.
  - 묶음: `cap-A`·`cap-A2`(SC-00·01·10), `cap-B20`·`cap-B21`·`cap-B23`·`cap-B25`(SC-20·21·23·25), `cap-C`(SC-40·47·50), `cap-D`(SC-60·61·70·72)
- v1.x 대비 달라진 점
  - SC-61-01, SC-61-05: 사용자 신청은 선택할 수 없어 대기 중인 표준 신청 2건을 선택한 상태로 찍었다.
  - SC-40-06의 7번(삭제)은 첫 행에 붙였다.
  - SC-23-04, SC-23-01: 시안의 사용처가 용어와 컬럼을 함께 보여 주는 현재 상태로 찍었다.
  - 팝업을 열면 생기는 입력 칸 포커스는 찍기 전에 해제했다.
- 아래 "공통" 이하의 서버 주소·파일명 규칙 중 파일명은 v2.0에도 같게 쓰고, 서버와 캡처 방식은 위 내용으로 바꾼다.

## 공통 (v1.x 기준)
- 시안 서버(v1.x): 프로젝트 루트에서 `python -m http.server 8765 --bind 127.0.0.1 --directory docs/mockups`
- 캡처 크기: 1345 × 880 (Chrome), jpg
- 작업 회사 샘플회사. 롤은 항목에 적는다(적지 않은 SC-20은 USER).
- 찍기 전에 마우스를 오른쪽 아래 구석에 둔다. 비밀번호 칸은 값이 있으면 캡처에서 가려지므로 비운다.
- 팝업(iframe) 안은 `mark(목록, iframe.contentDocument)`로 표시한다.
- 화면을 새로 연 상태에서 "상태"의 순서대로 조작한 뒤 번호를 표시한다.
- 파일명: `images/{화면ID}-{순번}_v{버전}.jpg`. 기존 파일은 덮어쓰지 않는다.

## 번호 표시
브라우저 콘솔에서 실행한다. 인자는 `[CSS 선택자, 번호, 몇 번째(0부터, 생략 가능)]` 목록이다. 저장소의 파일은 바꾸지 않는다.

```js
window.mark = (list, doc) => {
  const d = doc || document;
  d.querySelectorAll(".mk").forEach((e) => e.remove());
  list.forEach(([sel, n, i]) => {
    const el = d.querySelectorAll(sel)[i || 0];
    const r = el.getBoundingClientRect();
    const b = d.createElement("div");
    b.className = "mk";
    b.textContent = n;
    b.style.cssText = `position:fixed;left:${Math.max(2, r.left - 9)}px;top:${Math.max(2, r.top - 9)}px;width:20px;height:20px;padding:0;border-radius:10px;background:#dc2626;color:#fff;font:bold 12px/20px sans-serif;text-align:center;z-index:999`;
    (el.closest("dialog") || d.body).append(b);
  });
};
```

## SC-20 통합검색 (search.html)
| 이미지 | 상태 | 번호 표시 |
|---|---|---|
| SC-20-01 | 검색어 "주문" 검색 | `['#keyword',1]`, `['#searchForm button',2]`, `['[data-tab=word]',3]`, `['#split section',4]` |
| SC-20-02 | 검색어 없이 검색(단어 탭) | `['[data-tab=word]',1]`, `['#split th',2,0]`, `['#split th',3,3]`, `['#split th',4,5]`, `['#split tbody tr a',5]` |
| SC-20-03 | 도메인 탭 | `['[data-tab=domain]',1]`, `['#split th',2,0]`, `['#split th',3,2]`, `['#split th',4,4]`, `['#split tbody tr a',5]` |
| SC-20-04 | 용어 탭 | `['[data-tab=term]',1]`, `['#split th',2,0]`, `['#split th',3,2]`, `['#split th',4,3]`, `['#split tbody tr a',5]` |
| SC-20-05 | 테이블 탭 | `['[data-tab=table]',1]`, `['#split th',2,0]`, `['#split th',3,8]`, `['#pager button',4]` |
| SC-20-06 | 단어 탭 → 첫 행 선택 | `['#split tbody tr a',1]`, `['#split h2',2,1]`, `['[data-close-pane]',3,0]` |
| SC-20-07 | SC-20-06에서 용어 사용처의 첫 행 선택 | `['#split h2',4,2]`, `['[data-close-pane]',5,1]` |
| SC-20-08 | 용어 탭 → 첫 행 선택 | `['#split tbody tr a',1]`, `['#split h2',2,1]`, `['#split section:nth-child(2) th',3,0]`, `['[data-close-pane]',4,0]` |

## SC-00 공통 (word.html)
롤 APPROVER.

| 이미지 | 상태 | 번호 표시 |
|---|---|---|
| SC-00-01 | 화면을 연 상태 | `['header select:not(#role)',1]`, `['header a:not(.brand)',2]`, `['nav h4',3]`, `['nav a.a-only',4]`, `['h1',5]` |
| SC-00-02 | 화면을 연 상태 | `['#searchName',1]`, `['#search',2]`, `['#count',3]`, `['#newWord',4]`, `['[data-open=uploadDialog]',5]`, `['[data-notice]',6]`, `['#pageSize',7]`, `['#prevPage',8]` |
| SC-00-03 | 업로드 팝업 → 점검 | `['#uploadDialog input[type=file]',1]`, `['#uploadDialog [data-notice]',2]`, `['#downloadErrors',3]`, `['#uploadSummary',4]`, `['#errorOnly',5]`, `['#recheck',6]`, `['#uploadRows tr input',7]`, `['#uploadRows button',8]`, `['#saveUpload',9]` |
| SC-00-04 | 단어 "대금" → 폐기 | `['#reasonText',1]`, `['#reason',2]`, `['#reasonDialog [data-close]',3]`, `['#saveReason',4]` |

## SC-01 가입·내 정보
롤 USER.

| 이미지 | 상태 | 번호 표시 |
|---|---|---|
| SC-01-01 | login.html, 아이디 fail로 로그인 후 비밀번호 칸 비움 | `['#loginId',1]`, `['#loginPassword',2]`, `['#message',3]`, `['#loginForm a',4]`, `['#loginForm button',5]` |
| SC-01-02 | signup.html | `['#newId',1]`, `['#checkId',2]`, `['#newName',3]`, `['#newPassword',4]`, `['#newPasswordConfirm',5]`, `['#signupForm select',6,0]`, `['#signupForm select',7,1]`, `['#start',8]`, `['#signupForm button.primary',9]`, `['#signupForm a',10]` |
| SC-01-03 | profile.html | `['.card .form',1]`, `['#changePassword',2]`, `['a.right button',3]`, `['#addCompany',4]`, `['main th',5]`, `['[data-extend]',6]` |
| SC-01-04 | profile.html?forced=1 | `['#currentPassword',1]`, `['#nextPassword',2]`, `['#nextPasswordConfirm',3]`, `['#savePassword',4]` |
| SC-01-05 | profile.html → 회사 추가 신청 | `['#joinDialog select',1,0]`, `['#joinDialog select',2,1]`, `['#joinStart',3]`, `['#saveJoin',4]` |
| SC-01-06 | profile.html → 과거회사 기간 연장 → 신청 | `['#extendCompany',1]`, `['#extendEnd',2]`, `['#extendMessage',3]`, `['#saveExtend',4]` |
| SC-01-07 | profile.html?expired=1 | `['#expiredNotice',1]`, `['main td .badge',2]`, `['[data-extend]',3]` |

## SC-10 메인 포털 (portal.html)
SC-10-01만 APPROVER, 나머지는 USER.

| 이미지 | 상태 | 번호 표시 |
|---|---|---|
| SC-10-01 | 화면을 연 상태 | `['.grid2 section h2',1,0]`, `['.grid2 section h2',2,1]`, `['.grid2 section h2',3,2]`, `['.grid2 section h2',4,3]`, `['.more',5]` |
| SC-10-02 | 화면을 연 상태 | `['.grid2 section:not(.a-only) h2',1,0]`, `[…,2,1]`, `[…,3,2]` |
| SC-10-03 | 내 신청 "주문메모" | 팝업 문서: `['#info',1]`, `['#cancelRequest, #retry',2,1]`, `['[data-close]',3]` |
| SC-10-04 | DA권고 "[주문메모] 표준 용어 적용" | 팝업 문서: `['#info',1]`, `['#start',2]`, `['#done',3]` |
| SC-10-05 | DA권고 "[정산금액] 타입 확인" | 팝업 문서: `['#info',1]`, `['#companyNotice',2]`, `['#detailDialog [data-close]',3]` |
| SC-10-06 | DA권고 테이블명 "주문" | 팝업 문서: `['.card .form',1]`, `['#columnRows',2]`, `['#adviceRows',3]`, `['#edit',4]` |

## SC-20 통합검색 v1.1
SC-20-01~05만 다시 찍었다(06~08은 v1.0 사용). 위 v1.0 조건에서 다음이 다르다: 02는 `['#split th',3,3]`, `['#split th',4,4]`, 02~04는 `['#pageSize',6]` 추가, 05는 `['#prevPage',4]`, `['#pageSize',5]`.

## SC-21 단어
롤 APPROVER(02만 USER).

| 이미지 | 상태 | 번호 표시 대상 |
|---|---|---|
| 01 | 목록 | #searchName, #searchFull, #search, #newWord, 업로드 버튼, 첫 한글명, 첫 사용처 |
| 02 | 단어 등록 → 적립금 / AMT 입력 | 한글명, 약어, 정식명, 분류어, 정의, 금칙어, 이음동의어, 신청사유, 신청 |
| 03 | "주문" 상세 | 안내, 약어, 분류어, 우선순위, 저장 |
| 04 | "주문" 사용처 | 단어, 목록, 닫기 |
| 05 | 업로드 → 점검 | 열 제목 한글명, 분류어여부, 정의, 금칙어, 사유 |

## SC-23 도메인
롤 APPROVER(02만 USER).

| 이미지 | 상태 | 번호 표시 대상 |
|---|---|---|
| 01 | 목록 | 조회 조건, 등록, 첫 도메인명, 첫 사용처 |
| 02 | 등록 → 수량_n10, 금액/숫자, 수, NUMERIC(10) | 입력 항목 순서대로 |
| 03 | "결재상태코드" 상세 → 행 추가 | 안내, 관리유형, 코드, 사용여부, 행 추가, 저장 |
| 04 | 첫 행 사용처 | 도메인, 목록, 닫기 |
| 05 | 업로드 → 점검 | 열 제목 도메인명, 그룹, 데이터타입, 정의, 사유 |

## SC-25 용어
롤 APPROVER(02만 USER).

| 이미지 | 상태 | 번호 표시 대상 |
|---|---|---|
| 01 | 목록 | 조회 조건, 등록, 첫 용어명, 첫 사용처 |
| 02 | 등록 → "반품 일자", 일자_dt | 입력 항목 순서대로 |
| 03 | 등록 → "반품 사유 코드", 도메인 함께, 코드, 길이 2, 유효값 01 불량, 팝업 아래로 스크롤 | 체크, 그룹, 타입, 관리유형, 유효값, 행 추가, 저장 |
| 04 | "주문번호" 상세 → 표준 점검 | 안내, 점검, 결과, 정의, 도메인, 사용 불가, 저장 |
| 05 | 첫 행 사용처 | 용어, 목록, 닫기 |
| 06 | 업로드 → 점검 | 열 제목 단어분리, 용어명, 도메인, 정의, 사유 |

## SC-40 테이블 관리
롤 APPROVER(09만 USER). 02~08은 목록에서 연 팝업(iframe) 문서에 표시.

| 이미지 | 상태 | 번호 표시 대상 |
|---|---|---|
| 01 | 목록 | 조회 조건, 버튼, 첫 테이블명 |
| 02 | "주문" 상세 | 정보, 표준 점검, 변경 이력, 권고 작성, 삭제, 수정 취소, 수정 |
| 03 | 상세 → 권고 2건 추가, 아래로 스크롤 | 권고 작성, 저장 전, 삭제, 일괄 저장 |
| 04 | 03 상태에서 권고 작성 | 종류, 컬럼, 내용, 추가 |
| 05 | 상세 → 변경 이력 | 목록, 닫기 |
| 06 | 상세 → 수정 | 대상 시스템, 정의, 버튼, 첫 검색·삭제, 임시저장, 등록 |
| 07 | 테이블 등록 → 첫 행 "주문" 검색 | 검색어, 결과, 선택, 표준 신청 |
| 08 | 테이블 등록 → 첫 행 도메인 검색 | 검색어, 결과, 선택 |
| 09 | 테이블 등록 → 표준 신청, "반품 사유 코드", 결재상태코드 | 입력 항목 순서대로 |
| 10 | 업로드 → 점검 | 대상 시스템, 열 제목, 임시저장, 등록 |

## SC-47 임시저장 관리
롤 APPROVER.

| 이미지 | 상태 | 번호 표시 대상 |
|---|---|---|
| 01 | 목록 | 조회 조건, 첫 테이블, 사용자 변경, 삭제, 수정 취소 |
| 02 | 첫 행 사용자 변경 | 기존, 새 사용자, 사유, 저장 |
| 03 | "배송" 내용 팝업 | 안내, 컬럼, 권고 작성 |

## SC-50 권고 관리
01은 ADMIN, 나머지 APPROVER.

| 이미지 | 상태 | 번호 표시 대상 |
|---|---|---|
| 01 | 목록 | 조회 조건, 권고 작성, 첫 내용, 첫 상태 |
| 02 | 첫 권고 상세 | 내용, 처리 시작, 완료 |
| 03 | 권고 작성 | 입력 항목 순서대로 |

## SC-60 내 신청
롤 USER.

| 이미지 | 상태 | 번호 표시 대상 |
|---|---|---|
| 01 | 목록 | 기간, 버튼, 상태, 종류, 조회, 대상, 건수 |
| 02 | "주문메모" 상세 | 내용, 재신청, 닫기 |
| 03 | "배송희망일자" 상세 | 내용, 신청 취소, 닫기 |

## SC-61 내 승인
03은 ADMIN, 나머지 APPROVER.

| 이미지 | 상태 | 번호 표시 대상 |
|---|---|---|
| 01 | 반품사유코드·수령 선택 | 기간 기준, 기간, 상태, 종류, 조회, 전체 선택, 승인, 반려, 대상 |
| 02 | 반품사유코드 상세 | 내용, 반려, 승인 |
| 03 | 이개발 가입 상세 | 내용, 부여 롤, 기간, 반려, 승인 |
| 04 | 박설계 가입 상세 | 내용, 안내, 닫기 |
| 05 | 전체 선택 → 반려 | 제목, 사유, 저장 |

## SC-70 사용자 관리
롤 ADMIN.

| 이미지 | 상태 | 번호 표시 대상 |
|---|---|---|
| 01 | 목록 | 조회 조건, 추가, 첫 이름, 건수 |
| 02 | 이개발 상세 | 종료일, 기간 연장, 연결 해제, 초기화, 잠금 해제 |
| 03 | 초기화 결과(임시 비밀번호 칸 값을 "(임시 비밀번호)"로 바꿔 캡처) | 사용자, 비밀번호, 안내, 닫기 |
| 04 | 사용자 추가 | 입력 항목 순서대로 |

## SC-72 회사 관리
롤 ADMIN.

| 이미지 | 상태 | 번호 표시 대상 |
|---|---|---|
| 01 | 화면 | 회사 등록, 회사명, 수정, 선택한 회사, 시스템 등록, 시스템명 |
| 02 | 회사 등록 | 아이디, 이름, 저장 |
| 03 | 첫 대상 시스템 수정 | 시스템명, DBMS, 저장 |

## SC-10 v1.1
SC-10-01, 02만 v1.0과 같은 조건으로 다시 찍었다. 03~06은 v1.0을 쓴다.

## SC-47 v1.1, SC-61 v1.1
SC-47-03, SC-61-04만 v1.0과 같은 조건으로 다시 찍었다(캡처 크기 1345×893). 나머지는 v1.0을 쓴다.

## SC-20·21·23·25 v2.1
파일명 버전은 환경 변수 `VER=2.1`로 지정한다. 변경된 장면만 `ONLY`로 골라 다시 찍었고 나머지는 v2.0을 쓴다.

| 문서 | 다시 찍은 이미지 | 번호 표시 대상 변경 |
|---|---|---|
| SC-20 | 01, 02, 03, 06, 07 | 02: 정의 열 위치 이동(도메인 분류 열 추가) |
| SC-21 | 01, 02, 03 | 02: 도메인 분류 추가(10개), 03: 도메인 분류 추가(6개) |
| SC-23 | 01, 02, 03, 05 | 02: 저장 형식·표현 형식·단위·허용값 추가(14개), 그룹 "수량" |
| SC-25 | 03 | 저장 형식 추가(8개) |
