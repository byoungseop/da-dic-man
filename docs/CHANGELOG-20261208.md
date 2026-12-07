# DA-DIC 변경 이력 (2026-12-08)

시안(`docs/mockups`)과 실개발(`src`)을 변경할 때마다 작업 일자별 파일(`CHANGELOG-{년월일}.md`)의 표 아래에 행을 추가한다. 최신 항목이 맨 아래다.

| 일시 | 작업대상 | 요청내용 | 작업내용 | 파일 |
|---|---|---|---|---|
| 2026-12-08 | [테이블] FK/인덱스 관리 화면·기능 | 목록 열과 상세 버튼에서 같은 팝업으로 인덱스·외래키를 관리한다. | 순서는 체크한 순서, 임시저장 없이 바로 저장, 수정 중인 테이블은 불가. 참조 컬럼은 전체 컬럼에서 고르되 타입·길이가 같아야 저장한다. 쓰이는 컬럼의 삭제, 외래키 컬럼의 타입 변경, 참조당하는 테이블 삭제를 막고 엑셀 업로드에도 적용한다. 실제 DB에는 DDL 11~14를 실행해야 한다. | `TableKeyApiController`, `TableKeyService`, `TableKeyMapper(.xml)`, `Key*Row`, `TableService`, `TableQueryService`, `TableMapper.xml`, `ExcelSchemaRuleService`, `ExcelFormRules`, `table-key-popup.js`, `popup/table-key.html`, `table-popup.js`, `tables.js`, `combobox.js`, `app.css`, `FlowIT`, 요구사항·메뉴·URL·데이터 설계 문서 |
| 2026-12-08 | [테이블] FK 참조 규칙 강화, 제약생성여부 제거 | 참조 컬럼은 PK·유일만 보이고 제약생성여부를 없앤다. | 참조 컬럼 목록을 PK·유일 인덱스 컬럼으로 좁혔고 키 전체를 짝지어야 저장한다. 자기 컬럼 참조를 거절한다. 참조당하는 PK·유일 인덱스를 없애는 변경을 화면과 엑셀 업로드에서 막는다. `cnstr_crt_yn`을 없앴다(DDL 14). | `TableKeyService`, `TableKeyMapper(.xml)`, `KeyRow`, `TableService`, `ExcelSchemaRuleService`, `table-key-popup.js`, `popup/table-key.html`, `ddl/14-alter-20261208.sql`, `01-create-tables.sql`, `FlowIT`, 요구사항·데이터 설계 문서 |
