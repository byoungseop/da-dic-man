# DA-DIC 변경 이력 (2026-12-09)

시안(`docs/mockups`)과 실개발(`src`)을 변경할 때마다 작업 일자별 파일(`CHANGELOG-{년월일}.md`)의 표 아래에 행을 추가한다. 최신 항목이 맨 아래다.

| 일시 | 작업대상 | 요청내용 | 작업내용 | 파일 |
|---|---|---|---|---|
| 2026-12-09 | [표준] 용어 등록 신청을 승인대기(WAIT) 용어 행 방식으로 변경 | 단어·도메인에 이어 용어도 신청 때 WAIT 행을 만든다. | 등록 신청 때 용어(와 함께 신청한 도메인)를 WAIT로 만들고 승인 때 도메인, 용어 순으로 사용 상태로 바꾼다. 반려·취소는 폐기로 처리한다. 목록·검색·스키마 연결은 사용 상태만 보며 이름 중복 검사만 WAIT를 포함한다. 수정 신청은 그대로다. | `TermService`, `StandardRequestService`, `TermMapper(.xml)`, `TermRow`, `SearchMapper.xml`, `TableService`, `usage.js`, `FlowIT`, `ddl/19` 삭제, 물리모델 문서 |
| 2026-12-09 | [테이블] 표준 일괄 점검 팝업 시안 | 테이블 관리 오른쪽에 "표준 일괄 점검" 버튼을 두고 선택한 시스템 전체를 점검한다. 수정 중·임시저장 테이블은 제외하고 목록을 보여준다. | 목록에 버튼을 더하고 팝업 시안(점검 시작·진행, 구분별 결과 목록, 제외한 테이블 목록, 연결 가능한 항목만 선택해 적용)을 추가했다. 점검만으로는 저장하지 않는다. 시안만 작성했고 실개발은 하지 않았다. | `mockups/table-list.html`, `mockups/table-bulk-check.html`, `mockups/js/table-bulk-check.js` |
| 2026-12-09 | [테이블] 일괄 점검 팝업 간소화, 대상 시스템 고정 | 결과 메시지를 줄이고 수정 중 테이블 목록을 없앤다. 대상 시스템은 테이블 관리에서 조회한 시스템으로 고정하고, 조회하지 않았으면 "대상 시스템을 선택하세요."를 보인다. 테이블 등록·엑셀 업로드도 같게 한다. | 요약 끝을 "수정 중 제외 테이블 N개"로 바꾸고 제외 목록을 삭제했다. 목록의 대상 시스템에 "선택"을 두고 선택 없이 조회해도 안내한다. 일괄 점검·테이블 등록·엑셀 업로드는 조회한 시스템이 없으면 안내만 하고 열지 않으며, 열리면 대상 시스템은 편집 불가 값이다. | `mockups/table-list.html`, `mockups/table-bulk-check.html`, `mockups/js/table-view.js`, `mockups/js/table-bulk-check.js`, `mockups/js/table-edit.js`, `mockups/img/table-bulk-check-result.png` |
| 2026-12-09 | [테이블] 일괄 점검 결과 문구 축약 | 점검 결과를 "{용어} 연결가능", "연결 불가"로 줄인다. | 점검 결과 열의 문장을 연결할 수 있으면 "용어명 연결가능", 아니면 "연결 불가"로 바꿨다. | `mockups/js/table-bulk-check.js`, `mockups/img/table-bulk-check-result.png` |
