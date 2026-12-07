# DA-DIC 변경 이력 (2026-12-07)

시안(`docs/mockups`)과 실개발(`src`)을 변경할 때마다 작업 일자별 파일(`CHANGELOG-{년월일}.md`)의 표 아래에 행을 추가한다. 최신 항목이 맨 아래다.

| 일시 | 작업대상 | 요청내용 | 작업내용 | 파일 |
|---|---|---|---|---|
| 2026-12-07 | [단어, 도메인, 용어, 테이블, 유효값, 오류 행] 엑셀 다운로드 이력 | 다운로드할 때 목적을 입력받고 회사, 대상, 파일명, 건수, 목적을 저장한다. | 다운로드 버튼을 누르면 공통 팝업에서 목적을 입력한다. 다운로드 API를 GET에서 POST로 바꾸고 목적이 없거나 500자를 넘으면 거절한다. 파일을 만든 뒤 `tb_ad_xls_dnld`에 남긴다. 빈 업로드 양식은 대상이 아니다. 실제 DB에는 DDL 09를 실행해야 한다. | `ddl/09-alter-20261207.sql`, `01-create-tables.sql`, `ExcelDownloadService`, `ExcelDownloadRow`, `ExcelHistoryMapper(.xml)`, 다운로드 컨트롤러 4개, `ExcelErrorService`, `lib/ui.js`, `excel-download-popup.js·html`, 화면 JS·HTML, `FlowIT` |
| 2026-12-07 | [다운로드 이력] 테이블 이름 변경 | `tb_ad_xls_dnld`를 `tb_ad_file_dnld`로 바꾼다. | 테이블·시퀀스·제약·인덱스 이름을 바꾸고 테이블 설명을 "파일 다운로드 이력"으로 했다. 컬럼과 동작은 그대로다. 실제 DB에는 DDL 10을 실행해야 한다. | `ddl/10-alter-20261207.sql`, `01-create-tables.sql`, `ExcelHistoryMapper.xml`, `FlowIT`, 데이터 모델 3종 |
| 2026-12-07 | [테이블] 인덱스 관리 1단계: 데이터 설계 | 테이블에 연결되는 인덱스·인덱스 컬럼 테이블을 설계하고 DDL을 만든다. | `tb_sc_idx`, `tb_sc_idx_column`을 설계했다. 화면·프로그램 변경은 없다. 임시저장용 테이블은 결정 전이라 넣지 않았다. | `data-design/05-인덱스설계.md`, `ddl/11-alter-20261207.sql`, `01-create-tables.sql` |
| 2026-12-07 | [테이블] 외래키 데이터 설계 | 외래키·외래키컬럼 테이블을 추가한다. | `tb_sc_fk`, `tb_sc_fk_column`을 설계했다. 화면·프로그램 변경은 없다. | `data-design/05-인덱스설계.md`, `ddl/12-alter-20261207.sql`, `01-create-tables.sql` |
| 2026-12-07 | [테이블] 인덱스 옵션메모·외래키 제약생성여부 | 옵션 메모와 제약생성여부만 추가한다(인덱스 종류 제외). | `tb_sc_idx.opt_memo_cnts`, `tb_sc_fk.cnstr_crt_yn`(기본 Y)을 추가했다. 화면·프로그램 변경은 없다. | `data-design/05-인덱스설계.md`, `ddl/13-alter-20261207.sql`, `01-create-tables.sql` |
