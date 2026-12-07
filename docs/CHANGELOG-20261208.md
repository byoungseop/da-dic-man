# DA-DIC 변경 이력 (2026-12-08)

시안(`docs/mockups`)과 실개발(`src`)을 변경할 때마다 작업 일자별 파일(`CHANGELOG-{년월일}.md`)의 표 아래에 행을 추가한다. 최신 항목이 맨 아래다.

| 일시 | 작업대상 | 요청내용 | 작업내용 | 파일 |
|---|---|---|---|---|
| 2026-12-08 | [테이블] FK/인덱스 관리 화면·기능 | 목록 열과 상세 버튼에서 같은 팝업으로 인덱스·외래키를 관리한다. | 순서는 체크한 순서, 임시저장 없이 바로 저장, 수정 중인 테이블은 불가. 참조 컬럼은 전체 컬럼에서 고르되 타입·길이가 같아야 저장한다. 쓰이는 컬럼의 삭제, 외래키 컬럼의 타입 변경, 참조당하는 테이블 삭제를 막고 엑셀 업로드에도 적용한다. 실제 DB에는 DDL 11~14를 실행해야 한다. | `TableKeyApiController`, `TableKeyService`, `TableKeyMapper(.xml)`, `Key*Row`, `TableService`, `TableQueryService`, `TableMapper.xml`, `ExcelSchemaRuleService`, `ExcelFormRules`, `table-key-popup.js`, `popup/table-key.html`, `table-popup.js`, `tables.js`, `combobox.js`, `app.css`, `FlowIT`, 요구사항·메뉴·URL·데이터 설계 문서 |
| 2026-12-08 | [테이블] FK 참조 규칙 강화, 제약생성여부 제거 | 참조 컬럼은 PK·유일만 보이고 제약생성여부를 없앤다. | 참조 컬럼 목록을 PK·유일 인덱스 컬럼으로 좁혔고 키 전체를 짝지어야 저장한다. 자기 컬럼 참조를 거절한다. 참조당하는 PK·유일 인덱스를 없애는 변경을 화면과 엑셀 업로드에서 막는다. `cnstr_crt_yn`을 없앴다(DDL 14). | `TableKeyService`, `TableKeyMapper(.xml)`, `KeyRow`, `TableService`, `ExcelSchemaRuleService`, `table-key-popup.js`, `popup/table-key.html`, `ddl/14-alter-20261208.sql`, `01-create-tables.sql`, `FlowIT`, 요구사항·데이터 설계 문서 |
| 2026-12-08 | [테이블] 비표준 조회 조건 라벨 | 라벨을 "비표준 포함한 테이블만"으로 바꾼다. | 체크하면 비표준 컬럼이 있는 테이블만 조회한다는 뜻이 드러나게 라벨만 바꿨다. 조회 동작은 같다. | `templates/schema/table.html` |
| 2026-12-08 | [테이블] 대상 시스템 필수 조회 | 대상 시스템을 골라야 조회한다. | 라벨에 빨간 `*`, 항목 "전체"를 "선택"으로 바꿨다. 선택하지 않고 조회하면 알림창 후 선택 상자에 포커스한다. 화면에 들어올 때 자동 조회하지 않는다. 목록 위에 시스템명을 함께 표시하고, 엑셀 다운로드는 조회한 시스템 하나만 받는다. 서버 API는 그대로다. | `templates/schema/table.html`, `static/js/tables.js`, `static/css/app.css` |
| 2026-12-08 | [테이블] DDL 생성 1단계(PostgreSQL) | 목록의 "DDL 생성" 버튼에서 대상을 골라 SQL 파일을 받는다. | 팝업에 회사·시스템·DBMS·생성 건수를 보이고 테이블·컬럼, 인덱스, FK 중 하나 이상과 목적을 받는다. 다운로드 이력에 대상구분 DDL로 남긴다(기존 DB는 DDL 15). 안전한 모양이 아닌 기본값은 주석으로 남긴다. PostgreSQL 외 DBMS는 안내만 한다. | `DdlApiController`, `DdlService`, `schema/ddl/*`, `ExcelDownloadService`, `ExcelHistoryService`, `TableMapper(.xml)`, `popup/ddl.html`, `ddl-popup.js`, `schema/table.html`, `tables.js`, `FlowIT`, `ddl/02`·`15`, 요구사항·메뉴·URL·테이블 설계 문서 |
| 2026-12-08 | [테이블] DDL 파일 주석·목적 길이 | 생성 대상 정보를 주석으로 남기고 긴 목적은 잘라 저장한다. | 파일 첫머리에 선택한 생성 대상의 건수를 주석으로 넣었다. DDL 다운로드 목적이 500자를 넘으면 490자로 잘라 이력에 저장한다. | `DdlService`, `DdlApiController`, `FlowIT`, URL·테이블 설계 문서 |
| 2026-12-08 | [공통] 다운로드 목적 길이 처리 | 엑셀 다운로드에도 긴 목적을 잘라 저장한다. | 목적이 500자를 넘으면 490자로 잘라 저장하는 처리를 공통 이력 서비스로 옮겨 엑셀 다운로드에도 적용했다. 빈 목적은 계속 거절한다. | `ExcelDownloadService`, `DdlApiController`, `FlowIT`, URL·테이블 설계 문서 |
| 2026-12-08 | [테이블] DDL 생성 2~4단계(Oracle, MySQL·MariaDB, MS-SQL) | 나머지 DBMS의 DDL도 생성한다. | DBMS별 타입·주석·이름 표기를 작성기로 나눠 더했다. PostgreSQL 출력은 그대로다. Oracle·MySQL·MariaDB·MS-SQL의 SQL은 실행 환경이 없어 실행해 보지 않았다. | `schema/ddl/*`, `DdlService`, `FlowIT`, 요구사항·메뉴·테이블 설계 문서 |
