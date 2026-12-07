# DBMS타입매핑 초기 데이터

- 작성일: 2026-11-29
- 상태: M-01~M-03 확정. 실제 DB에서 실행해 확인하지 않았고, 제품 문서와 대조하지 않았다.
- 기준: 기존 엑셀 "참고-도메인 타입 매핑" 시트(Oracle, PostgreSQL, MySQL, Db2). MariaDB와 MS-SQL은 새로 채웠다.
- 대상 엔터티: [02-논리모델_v2.0.md](02-논리모델_v2.0.md)의 DBMS타입매핑(데이터타입코드, DBMS코드, DBMS타입내용)

## 1. 코드 값
| 구분 | 값 |
|---|---|
| DBMS코드 | ORACLE, POSTGRESQL, MYSQL, MARIADB, MSSQL |
| 데이터타입코드 | CHAR, VARCHAR, TEXT, NUMERIC, DATE, TIME, TIMESTAMP, BINARY, BOOLEAN |

- 시안의 도메인 등록은 CHAR, VARCHAR, NUMERIC, DATE, TIMESTAMP만 고를 수 있다. 기존 엑셀 도메인에는 TIME, TEXT, BINARY, BOOLEAN이 1건씩 있어 매핑에 포함했다.
- 코드값 TIMESTAMP의 코드명(화면 표기)은 `DATE&TIME(6)`이다. `(6)`은 타입 이름의 일부이며 길이·정밀도를 받지 않는다. 도메인의 데이터 형식과 컬럼 타입 내용도 `DATE&TIME(6)`이다. 나머지 타입은 코드명이 코드값과 같다.
- 이관(2026-11-30 현재 엑셀 기준): 도메인 시트와 테이블 정의 시트의 `DATE&TIME(6)`은 코드값 TIMESTAMP로 옮긴다. `내용_BLOB`·`내용_CLOB` 도메인의 타입은 BINARY·TEXT다.

## 2. 매핑 (DBMS타입내용)
`{길이}`, `{정밀도}`는 도메인 값으로 바꾼다. NUMERIC에 정밀도가 없으면 `,{정밀도}`를 뺀다.

| 데이터타입코드 | ORACLE | POSTGRESQL | MYSQL | MARIADB | MSSQL |
|---|---|---|---|---|---|
| CHAR | CHAR({길이} CHAR) | CHAR({길이}) | CHAR({길이}) | CHAR({길이}) | NCHAR({길이}) |
| VARCHAR | VARCHAR2({길이} CHAR) | VARCHAR({길이}) | VARCHAR({길이}) | VARCHAR({길이}) | NVARCHAR({길이}) |
| TEXT | CLOB | TEXT | LONGTEXT | LONGTEXT | NVARCHAR(MAX) |
| NUMERIC | NUMBER({길이},{정밀도}) | NUMERIC({길이},{정밀도}) | DECIMAL({길이},{정밀도}) | DECIMAL({길이},{정밀도}) | DECIMAL({길이},{정밀도}) |
| DATE | DATE | DATE | DATE | DATE | DATE |
| TIME | DATE | TIME | TIME | TIME | TIME |
| TIMESTAMP | TIMESTAMP(6) | TIMESTAMP(6) | DATETIME(6) | DATETIME(6) | DATETIME2(6) |
| BINARY | BLOB | BYTEA | LONGBLOB | LONGBLOB | VARBINARY(MAX) |
| BOOLEAN | CHAR(1) | BOOLEAN | TINYINT(1) | TINYINT(1) | BIT |

## 3. 엑셀 시트와 다르게 한 것
| 항목 | 엑셀 | 이 문서 | 이유 |
|---|---|---|---|
| Oracle CHAR·VARCHAR | VARCHAR2(n) | VARCHAR2(n CHAR) | 기본 설정에서 n은 바이트라 한글이 n자까지 들어가지 않는다 |
| MS-SQL CHAR·VARCHAR | (없음) | NCHAR, NVARCHAR | VARCHAR의 n은 바이트이고 한글이 데이터베이스 정렬 설정에 좌우된다 |
| MySQL BINARY(대용량) | BLOB | LONGBLOB | BLOB은 64KB까지다 |

## 4. 주의
| 대상 | 내용 |
|---|---|
| Oracle | VARCHAR2는 확장 설정이 없으면 4000바이트까지라 4000 CHAR로 선언해도 한글은 다 들어가지 않는다. 빈 문자열은 NULL이다. DATE는 시각을 포함한다 |
| MySQL·MariaDB | 한 행의 최대 크기(약 65,535바이트) 때문에 긴 VARCHAR가 여러 개면 생성에 실패할 수 있다. 그런 컬럼은 TEXT로 둔다 |
| MS-SQL | NVARCHAR(n)은 4000까지이고 넘으면 NVARCHAR(MAX)다. `TIMESTAMP`는 날짜·시각 타입이 아니므로 쓰지 않는다 |
| 공통 | 숫자 자릿수의 최대값은 Oracle·MS-SQL이 38이다(엑셀 도메인 최대 25) |

## 5. 확인 결과
| 번호 | 질문 | 결정 |
|---|---|---|
| M-01 | 도메인의 길이는 글자 수인가, 바이트 수인가? | 글자 수 |
| M-02 | 도메인 데이터타입에 TIME, TEXT, BINARY, BOOLEAN을 두는가? | 둔다 |
| M-03 | 컬럼의 타입 표시와 "타입문제" 판정 | 도메인 타입과 비교한다. DBMS 타입과는 비교하지 않는다 |

- 매핑은 컬럼의 타입 표시와 판정에 쓰지 않는다.

## 6. 생성 스크립트
테이블과 컬럼의 영문명이 정해지는 물리 모델에서 INSERT 문(45건)으로 만든다.

## 7. 숫자 타입 선택 규칙 (2026-12-07 추가, 안)
도메인의 길이(p, 전체 자릿수)와 소수 자릿수(s)로 NUMERIC의 DBMS 타입을 고른다. 아직 DB 데이터와 프로그램에는 반영하지 않았고, 실제 DB에서 확인하지 않았다.

| 조건 | ORACLE | POSTGRESQL | MYSQL | MARIADB | MSSQL |
|---|---|---|---|---|---|
| s 없음·0, p 1~4 | NUMBER(p) | SMALLINT | SMALLINT | SMALLINT | SMALLINT |
| s 없음·0, p 5~9 | NUMBER(p) | INTEGER | INT | INT | INT |
| s 없음·0, p 10~18 | NUMBER(p) | BIGINT | BIGINT | BIGINT | BIGINT |
| s 없음·0, p 19 이상 | NUMBER(p) | NUMERIC(p) | DECIMAL(p) | DECIMAL(p) | DECIMAL(p) |
| s 1 이상 | NUMBER(p,s) | NUMERIC(p,s) | DECIMAL(p,s) | DECIMAL(p,s) | DECIMAL(p,s) |

- 경계는 p자리의 모든 값이 들어가는 범위다. SMALLINT는 32,767까지라 5자리를 다 담지 못하고, INTEGER는 약 21억이라 10자리를, BIGINT는 약 922경이라 19자리를 다 담지 못한다.
- Oracle의 SMALLINT·INTEGER는 NUMBER(38)의 별칭이라 자릿수 제한이 사라지므로 NUMBER(p)를 쓴다.
- 최대 전체 자릿수는 Oracle·MSSQL 38, MySQL·MariaDB 65다. 소수 자릿수는 MySQL 30까지다. 넘는 도메인은 생성할 수 없다.

### 7.1 근사값(real, double precision)
REAL·DOUBLE은 반올림 오차가 있어 **NUMERIC의 길이만 보고 자동으로 고르지 않는다**. 금액, 비율, 수량처럼 정확해야 하는 값은 7절의 표를 쓴다. 측정값·과학 계산처럼 오차를 허용하는 도메인만 근사값으로 지정한다.

| 근사값 지정 | ORACLE | POSTGRESQL | MYSQL | MARIADB | MSSQL |
|---|---|---|---|---|---|
| 유효 숫자 6자리 이하 | BINARY_FLOAT | REAL | FLOAT | FLOAT | REAL |
| 유효 숫자 7~15자리 | BINARY_DOUBLE | DOUBLE PRECISION | DOUBLE | DOUBLE | FLOAT(53) |

- MySQL·MariaDB의 `REAL`은 기본 설정에서 DOUBLE이므로 4바이트 실수는 `FLOAT`로 쓴다.
- 지금의 데이터타입코드에는 근사값을 지정할 방법이 없다. 쓰려면 데이터타입코드(예: REAL, DOUBLE)를 더해야 한다.

## 8. 전체 매핑 맵 (현재 데이터타입코드 기준, 안)
| 데이터타입코드 | ORACLE | POSTGRESQL | MYSQL | MARIADB | MSSQL |
|---|---|---|---|---|---|
| CHAR | CHAR(p CHAR) | CHAR(p) | CHAR(p) | CHAR(p) | NCHAR(p) |
| VARCHAR | VARCHAR2(p CHAR) | VARCHAR(p) | VARCHAR(p) | VARCHAR(p) | NVARCHAR(p) |
| TEXT | CLOB | TEXT | LONGTEXT | LONGTEXT | NVARCHAR(MAX) |
| NUMERIC | 7절 | 7절 | 7절 | 7절 | 7절 |
| DATE | DATE | DATE | DATE | DATE | DATE |
| TIME | DATE | TIME | TIME | TIME | TIME |
| TIMESTAMP | TIMESTAMP(6) | TIMESTAMP(6) | DATETIME(6) | DATETIME(6) | DATETIME2(6) |
| BLOB | BLOB | BYTEA | LONGBLOB | LONGBLOB | VARBINARY(MAX) |
| CLOB | CLOB | TEXT | LONGTEXT | LONGTEXT | NVARCHAR(MAX) |
| BOOLEAN | CHAR(1) | BOOLEAN | TINYINT(1) | TINYINT(1) | BIT |

- CHAR는 MySQL·MariaDB에서 255자, MSSQL NCHAR·NVARCHAR는 4000자까지다. NVARCHAR가 4000을 넘으면 NVARCHAR(MAX)를 쓴다.

## 9. 현재 DB 데이터와 다른 점
- `02-initial-data.sql`의 데이터타입코드에는 `BLOB`, `CLOB`이 있는데 `tb_cm_dbms_type_mapng`에는 두 코드의 매핑이 없고, 코드에 없는 `BINARY`의 매핑이 있다.
- `tb_cm_dbms_type_mapng`의 키는 (데이터타입코드, DBMS코드)라 한 쌍에 타입 하나만 둘 수 있다. 7절처럼 길이·소수에 따라 고르려면 적용 범위(길이 최소·최대, 소수 유무) 컬럼을 더해 키를 바꾸거나, 규칙을 프로그램에 두어야 한다.
- 지금 프로그램은 이 매핑 테이블을 읽지 않는다.
