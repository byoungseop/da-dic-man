# DA-DIC 변경 이력 (2026-12-07)

시안(`docs/mockups`)과 실개발(`src`)을 변경할 때마다 작업 일자별 파일(`CHANGELOG-{년월일}.md`)의 표 아래에 행을 추가한다. 최신 항목이 맨 아래다.

| 일시 | 작업대상 | 요청내용 | 작업내용 | 파일 |
|---|---|---|---|---|
| 2026-12-07 | [단어, 도메인, 용어, 테이블, 유효값, 오류 행] 엑셀 다운로드 이력 | 다운로드할 때 목적을 입력받고 회사, 대상, 파일명, 건수, 목적을 저장한다. | 다운로드 버튼을 누르면 공통 팝업에서 목적을 입력한다. 다운로드 API를 GET에서 POST로 바꾸고 목적이 없거나 500자를 넘으면 거절한다. 파일을 만든 뒤 `tb_ad_xls_dnld`에 남긴다. 빈 업로드 양식은 대상이 아니다. 실제 DB에는 DDL 09를 실행해야 한다. | `ddl/09-alter-20261207.sql`, `01-create-tables.sql`, `ExcelDownloadService`, `ExcelDownloadRow`, `ExcelHistoryMapper(.xml)`, 다운로드 컨트롤러 4개, `ExcelErrorService`, `lib/ui.js`, `excel-download-popup.js·html`, 화면 JS·HTML, `FlowIT` |
