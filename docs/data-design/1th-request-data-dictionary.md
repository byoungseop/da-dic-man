# 1차 데이터 사전 신청 목록 (DA-DIC 설계용)

- 작성일: 2026-11-29
- 상태: 초안 (검토 전)
- 대상: [02-논리모델_v2.0.md](02-논리모델_v2.0.md)의 속성과 엔터티
- 비교 기준: docs\reference의 기존 엑셀 표준(단어 1,725, 도메인 338, 용어 295)

| 구분 | 신규 신청 | 기존 사용 |
|---|---|---|
| 단어 | 20 | 75 |
| 도메인 | 18 | 20 |
| 용어 | 121 | 5 |

## 1. 신규 단어
| 한글명 | 영문약어 | 영문정식명 | 분류어여부 | 정의 | 금칙어 |
|---|---|---|---|---|---|
| 롤 | ROLE | Role | N | 권한의 기준 |  |
| 역할 | ROLE | Role | N | 권한의 기준 |  |
| 용어 | TRM | Term | N | 단어를 조합한 표준 용어 |  |
| 도메인 | DOMAIN | Domain | N | 데이터 형식 표준 |  |
| 금칙어 | FBWORD | Forbidden Word | N | 표준 대신 쓰면 안 되는 말 |  |
| 분류어 | CLSWD | Classifier Word | N | 용어의 마지막에 오는 단어 |  |
| 약어 | ABBR | Abbreviation | N | 줄인 말 |  |
| 정식 | FULL | Full | N | 줄이지 않은 형태 |  |
| 정밀도 | PRECS | Precision | Y | 소수 자릿수 |  |
| 데이터 | DATA | Data | N | 저장하는 값 |  |
| 타입 | TYPE | Type | N | 값의 형식 |  |
| 해시 | HASH | Hash | N | 단방향 변환 |  |
| 잠금 | LCK | Lock | N | 사용 차단 |  |
| 상수 | CNSTN | Constant | N | 프로그램에서 쓰는 고정값 |  |
| 소스 | SRC | Source | N | 프로그램 원본 |  |
| 비표준 | NSTD | Non Standard | N | 표준을 따르지 않음 |  |
| PK | PK | Primary Key | N | 기본키 |  |
| NOTNULL | NN | Not Null | N | 빈 값 불가 |  |
| DBMS | DBMS | Database Management System | N | 데이터베이스 관리 시스템 |  |
| 메일 | MAIL | Mail | N | 전자 우편 |  |

- 영문약어를 기존 단어와 함께 쓰는 것(이음동의어): 데이터(DATA)와 자료, 타입(TYPE)과 유형, 롤(ROLE)과 역할. 기존 단어가 있으면 기존 단어가 우선순위 1이다. 롤과 역할은 둘 다 신규이며 역할이 1, 롤이 2다. 모델의 속성명은 "롤"을 그대로 쓴다.

## 2. 신규 도메인

코드 속성마다 용어와 같은 이름의 코드 도메인을 둔다(기존 표준의 방식). 관리유형은 "공통"이다.

| 도메인명 | 그룹 | 분류 | 타입 | 길이 | 정밀도 | 정의 |
|---|---|---|---|---|---|---|
| DBMS코드 | 코드 | 코드 | VARCHAR | 20 |  |  |
| 사용자상태코드 | 코드 | 코드 | VARCHAR | 20 |  |  |
| 롤코드 | 코드 | 코드 | VARCHAR | 20 |  |  |
| 데이터타입코드 | 코드 | 코드 | VARCHAR | 20 |  |  |
| 표준상태코드 | 코드 | 코드 | VARCHAR | 20 |  |  |
| 도메인그룹코드 | 코드 | 코드 | VARCHAR | 20 |  |  |
| 도메인분류코드 | 코드 | 코드 | VARCHAR | 20 |  |  |
| 코드관리유형코드 | 코드 | 코드 | VARCHAR | 20 |  |  |
| 표준대상구분코드 | 코드 | 코드 | VARCHAR | 20 |  |  |
| 신청종류코드 | 코드 | 코드 | VARCHAR | 20 |  |  |
| 신청구분코드 | 코드 | 코드 | VARCHAR | 20 |  |  |
| 신청상태코드 | 코드 | 코드 | VARCHAR | 20 |  |  |
| 권고종류코드 | 코드 | 코드 | VARCHAR | 20 |  |  |
| 권고상태코드 | 코드 | 코드 | VARCHAR | 20 |  |  |
| 완료구분코드 | 코드 | 코드 | VARCHAR | 20 |  |  |
| 처리종류코드 | 코드 | 코드 | VARCHAR | 20 |  | 계정 보안 처리 종류. 비밀번호 초기화, 잠금 해제, 관리자 복구 |
| 처리구분코드 | 코드 | 코드 | VARCHAR | 20 |  | 임시저장 처리 구분. 수정 취소, 신규 삭제, 테이블 삭제 연동 취소 |
| ID_VC100 | 번호/ID | ID | VARCHAR | 100 |  | 회사 이메일 아이디. 2026-12-02 추가 |

## 3. 신규 용어

부여 롤 코드는 롤코드 도메인을 쓴다. 정의 열은 대표 사용처의 설명이며 비어 있는 것은 등록 전에 채운다.

| 단어분리 | 영문명 | 도메인 | 정의 |
|---|---|---|---|
| 회사 ID | CO_ID | ID_VC20 | 입력하는 회사아이디. 수정 불가 |
| 회사 명 | CO_NM | 명_VC100 |  |
| 메일 도메인 명 | MAIL_DOMAIN_NM | 명_VC100 | 회사의 가입 허용 메일 도메인 |
| 등록 사용자 번호 | REG_USER_NO | 번호_N12 |  |
| 수정 사용자 번호 | MOD_USER_NO | 번호_N12 |  |
| 시스템 번호 | SYS_NO | 번호_N12 | 내부 식별 번호 |
| 시스템 명 | SYS_NM | 명_VC100 | 등록 후 수정 불가 |
| DBMS 코드 | DBMS_CD | DBMS코드 | 공통코드 |
| 사용자 번호 | USER_NO | 번호_N12 | 내부 식별 번호 |
| 사용자 ID | USER_ID | ID_VC100 | 로그인 아이디(회사 이메일) |
| 사용자 명 | USER_NM | 명_VC50 |  |
| 비밀번호 해시 값 | PASSWD_HASH_VAL | 내용_VC200 | 평문을 저장하지 않는다 |
| 사용자 상태 코드 | USER_STAT_CD | 사용자상태코드 | 승인 대기, 사용, 승인 거절 |
| 로그인 실패 횟수 | LOGIN_FAIL_NUM | 수_N2 |  |
| 잠금 여부 | LCK_YN | 여부_VC1 | 5회 실패 |
| 비밀번호 변경 필요 여부 | PASSWD_CHG_NEED_YN | 여부_VC1 |  |
| 최종 로그인 일시 | LAST_LOGIN_DTTM | 일시_TIMESTAMP |  |
| 롤 코드 | ROLE_CD | 롤코드 | USER, APPROVER, ADMIN |
| 롤 명 | ROLE_NM | 명_VC50 |  |
| 롤 설명 | ROLE_DESC | 내용_VC500 |  |
| 정렬 순번 | SORT_SEQNO | 순서_N5 |  |
| 소속 번호 | BELON_NO | 번호_N12 | 내부 식별 번호 |
| 시작 일자 | BEGIN_DT | 년월일_C8 |  |
| 종료 일자 | END_DT | 년월일_C8 | ADMIN은 99991231 |
| 해제 여부 | RELES_YN | 여부_VC1 |  |
| 해제 일시 | RELES_DTTM | 일시_TIMESTAMP |  |
| 해제 사용자 번호 | RELES_USER_NO | 번호_N12 |  |
| 이력 번호 | HIST_NO | 번호_N12 | 내부 식별 번호 |
| 변경 항목 명 | CHG_ITM_NM | 명_VC100 |  |
| 변경 전 내용 | CHG_PRE_CNTS | 내용_VC4000 |  |
| 변경 사용자 번호 | CHG_USER_NO | 번호_N12 |  |
| 변경 일시 | CHG_DTTM | 일시_TIMESTAMP |  |
| 메뉴 번호 | MENU_NO | 번호_N12 | 내부 식별 번호 |
| 상위 메뉴 번호 | HIGHER_MENU_NO | 번호_N12 |  |
| 메뉴 명 | MENU_NM | 명_VC100 |  |
| 메뉴 경로 | MENU_PATH | 내용_VC200 | 대메뉴는 없음 |
| 소스 명 | SRC_NM | 명_VC255 |  |
| 프로그램 상수 명 | PGM_CNSTN_NM | 명_VC100 | 프로그램이 메뉴를 식별하는 상수 |
| 코드 그룹 ID | CD_GRP_ID | ID_VC50 |  |
| 코드 그룹 명 | CD_GRP_NM | 명_VC100 |  |
| 코드 그룹 설명 | CD_GRP_DESC | 내용_VC500 |  |
| 코드 값 | CD_VAL | 내용_VC20 |  |
| 코드 명 | CD_NM | 명_VC100 |  |
| 상위 코드 그룹 ID | HIGHER_CD_GRP_ID | ID_VC50 |  |
| 상위 코드 값 | HIGHER_CD_VAL | 내용_VC20 |  |
| 데이터 타입 코드 | DATA_TYPE_CD | 데이터타입코드 |  |
| DBMS 타입 내용 | DBMS_TYPE_CNTS | 내용_VC50 |  |
| 단어 번호 | WORD_NO | 번호_N12 | 내부 식별 번호 |
| 단어 한글명 | WORD_KORNM | 명_VC100 |  |
| 영문 약어 명 | ENG_ABBR_NM | 명_VC30 |  |
| 영문 정식 명 | ENG_FULL_NM | 명_VC200 |  |
| 분류어 여부 | CLSWD_YN | 여부_VC1 | 기본 N |
| 정의 내용 | DEFIN_CNTS | 내용_VC4000 |  |
| 우선 순번 | FRST_SEQNO | 순서_N5 | 같은 영문약어 안의 우선순위 |
| 표준 상태 코드 | STD_STAT_CD | 표준상태코드 | 사용, 사용 불가(용어만), 폐기 |
| 금칙어 명 | FBWORD_NM | 명_VC100 |  |
| 도메인 번호 | DOMAIN_NO | 번호_N12 | 내부 식별 번호 |
| 도메인 명 | DOMAIN_NM | 명_VC100 |  |
| 도메인 그룹 코드 | DOMAIN_GRP_CD | 도메인그룹코드 | 공통코드 |
| 도메인 분류 코드 | DOMAIN_CLASF_CD | 도메인분류코드 | 공통코드(상위는 그룹) |
| 도메인 길이 | DOMAIN_LENTH | 수_N5 | VARCHAR·CHAR·NUMERIC은 필수 |
| 정밀도 | PRECS | 수_N5 | 길이 이하 |
| 코드 관리 유형 코드 | CD_MGNT_TYPE_CD | 코드관리유형코드 | 그룹이 코드일 때 공통·개별 |
| 용어 번호 | TRM_NO | 번호_N12 | 내부 식별 번호 |
| 용어 명 | TRM_NM | 명_VC100 |  |
| 용어 영문 명 | TRM_ENG_NM | 명_VC200 |  |
| 구성 순번 | COMPO_SEQNO | 순서_N5 |  |
| 표준 대상 구분 코드 | STD_SBJ_SP_CD | 표준대상구분코드 | 단어, 도메인, 용어, 코드 유효값 |
| 대상 번호 | SBJ_NO | 번호_N12 | 대상 구분에 따른 번호(FK 없음) |
| 변경 사유 내용 | CHG_RESN_CNTS | 내용_VC500 | 사용 불가·폐기 사유 |
| 신청 번호 | RQT_NO | 번호_N12 | 내부 식별 번호 |
| 신청 종류 코드 | RQT_KIND_CD | 신청종류코드 | 단어, 도메인, 용어, 가입, 회사 추가, 기간 연장. "도메인 함께"는 용어 |
| 신청 구분 코드 | RQT_SP_CD | 신청구분코드 | 등록, 변경 |
| 신청 상태 코드 | RQT_STAT_CD | 신청상태코드 | 대기, 승인, 반려, 취소 |
| 신청 사용자 번호 | RQT_USER_NO | 번호_N12 | 삭제한 계정이면 없음 |
| 신청 사용자 ID | RQT_USER_ID | ID_VC100 | 신청 당시 값 |
| 신청 사용자 명 | RQT_USER_NM | 명_VC50 | 신청 당시 값 |
| 신청 사유 내용 | RQT_RESN_CNTS | 내용_VC500 | USER의 표준 신청은 필수 |
| 신청 일시 | RQT_DTTM | 일시_TIMESTAMP |  |
| 처리 사용자 번호 | PROC_USER_NO | 번호_N12 |  |
| 부여 롤 코드 | GIVE_ROLE_CD | 롤코드 | 승인 결과 |
| 부여 시작 일자 | GIVE_BEGIN_DT | 년월일_C8 | 승인자가 수정한 기간 |
| 부여 종료 일자 | GIVE_END_DT | 년월일_C8 |  |
| 테이블 번호 | TBL_NO | 번호_N12 | 내부 식별 번호 |
| 테이블 명 | TBL_NM | 명_VC100 | 논리명 |
| 테이블 영문 명 | TBL_ENG_NM | 명_VC128 | 물리명 |
| 테이블 정의 내용 | TBL_DEFIN_CNTS | 내용_VC4000 |  |
| 삭제 여부 | DEL_YN | 여부_VC1 |  |
| 컬럼 번호 | COLUMN_NO | 번호_N12 | 내부 식별 번호 |
| 컬럼 순번 | COLUMN_SEQNO | 순서_N5 |  |
| 컬럼 명 | COLUMN_NM | 명_VC100 | 논리명 |
| 컬럼 영문 명 | COLUMN_ENG_NM | 명_VC128 | 물리명 |
| 데이터 타입 내용 | DATA_TYPE_CNTS | 내용_VC50 | 컬럼에 정의한 타입. 예: VARCHAR(20) |
| PK 여부 | PK_YN | 여부_VC1 |  |
| NOTNULL 여부 | NN_YN | 여부_VC1 | PK면 Y |
| 기본 값 내용 | BASE_VAL_CNTS | 내용_VC500 |  |
| 컬럼 설명 | COLUMN_DESC | 내용_VC4000 |  |
| 비표준 내용 | NSTD_CNTS | 내용_VC200 | 값이 있으면 비표준 |
| 메모 내용 | NOTE_CNTS | 내용_VC500 | 비표준 메모 |
| 임시 테이블 번호 | TEMP_TBL_NO | 번호_N12 | 내부 식별 번호 |
| 작업 사용자 번호 | WRK_USER_NO | 번호_N12 | 이 사용자만 수정 |
| 임시 컬럼 번호 | TEMP_COLUMN_NO | 번호_N12 | 내부 식별 번호 |
| 이전 사용자 번호 | BFR_USER_NO | 번호_N12 |  |
| 신규 사용자 번호 | NEW_USER_NO | 번호_N12 |  |
| 로그 번호 | LOG_NO | 번호_N12 | 내부 식별 번호 |
| 권고 번호 | RECM_NO | 번호_N12 | 내부 식별 번호 |
| 대상 테이블 명 | SBJ_TBL_NM | 명_VC100 | 대상이 없어져도 표시 |
| 대상 컬럼 명 | SBJ_COLUMN_NM | 명_VC100 |  |
| 권고 종류 코드 | RECM_KIND_CD | 권고종류코드 | 테이블 변경, 컬럼 변경 |
| 권고 내용 | RECM_CNTS | 내용_VC4000 |  |
| 권고 상태 코드 | RECM_STAT_CD | 권고상태코드 | 미확인, 처리 중, 완료 |
| 완료 구분 코드 | FIN_SP_CD | 완료구분코드 | 처리, 대상 삭제 |
| 작성 사용자 번호 | WRT_USER_NO | 번호_N12 | 자동 권고는 없음 |
| 작성 일시 | WRT_DTTM | 일시_TIMESTAMP |  |
| 처리 시작 일시 | PROC_BEGIN_DTTM | 일시_TIMESTAMP |  |
| 완료 일시 | FIN_DTTM | 일시_TIMESTAMP |  |
| 버전 번호 | VER_NO | 번호_N12 | 테이블의 개정 순서 |
| 원본 버전 번호 | ORG_VER_NO | 번호_N12 | 임시 테이블이 기준으로 한 버전 번호 |
| 처리 종류 코드 | PROC_KIND_CD | 처리종류코드 |  |
| 처리 구분 코드 | PROC_SP_CD | 처리구분코드 |  |
| 완료 사용자 번호 | FIN_USER_NO | 번호_N12 | 권고를 완료한 사용자 |

## 4. 기존 표준 사용

### 4.1 용어
| 용어 | 영문명 | 도메인 |
|---|---|---|
| 등록일시 | REG_DTTM | 일시_TIMESTAMP |
| 수정일시 | MOD_DTTM | 일시_TIMESTAMP |
| 사용여부 | USE_YN | 여부_VC1 |
| 처리일시 | PROC_DTTM | 일시_TIMESTAMP |
| 반려사유내용 | RFS_RESN_CNTS | 내용_VC500 |

### 4.2 도메인
| 도메인명 | 타입 | 길이 | 정밀도 |
|---|---|---|---|
| ID_VC20 | VARCHAR | 20 |  |
| ID_VC50 | VARCHAR | 50 |  |
| ID_VC100 | VARCHAR | 100 |  |
| 내용_VC20 | VARCHAR | 20 |  |
| 내용_VC200 | VARCHAR | 200 |  |
| 내용_VC4000 | VARCHAR | 4000 |  |
| 내용_VC50 | VARCHAR | 50 |  |
| 내용_VC500 | VARCHAR | 500 |  |
| 년월일_C8 | CHAR | 8 |  |
| 명_VC100 | VARCHAR | 100 |  |
| 명_VC128 | VARCHAR | 128 |  |
| 명_VC200 | VARCHAR | 200 |  |
| 명_VC255 | VARCHAR | 255 |  |
| 명_VC30 | VARCHAR | 30 |  |
| 명_VC50 | VARCHAR | 50 |  |
| 번호_N12 | NUMERIC | 12 |  |
| 수_N2 | NUMERIC | 2 |  |
| 수_N5 | NUMERIC | 5 |  |
| 순서_N5 | NUMERIC | 5 |  |
| 여부_VC1 | VARCHAR | 1 |  |
| 일시_TIMESTAMP | DATE&TIME(6) |  |  |

### 4.3 단어
| 한글명 | 영문약어 | 분류어여부 |
|---|---|---|
| ID | ID | Y |
| 값 | VAL | Y |
| 경로 | PATH | Y |
| 공통 | COMM | N |
| 관리 | MGNT | N |
| 구분 | SP | N |
| 구성 | COMPO | N |
| 권고 | RECM | N |
| 그룹 | GRP | N |
| 기본 | BASE | N |
| 길이 | LENTH | Y |
| 내용 | CNTS | Y |
| 단어 | WORD | N |
| 대상 | SBJ | N |
| 등록 | REG | N |
| 로그 | LOG | Y |
| 로그인 | LOGIN | N |
| 매핑 | MAPNG | N |
| 메뉴 | MENU | N |
| 메모 | NOTE | Y |
| 명 | NM | Y |
| 반려 | RFS | N |
| 번호 | NO | Y |
| 변경 | CHG | N |
| 부여 | GIVE | N |
| 분류 | CLASF | N |
| 비밀번호 | PASSWD | Y |
| 사용 | USE | N |
| 사용자 | USER | N |
| 사유 | RESN | N |
| 삭제 | DEL | N |
| 상위 | HIGHER | N |
| 상태 | STAT | N |
| 설명 | DESC | Y |
| 소속 | BELON | N |
| 수정 | MOD | N |
| 순번 | SEQNO | Y |
| 시스템 | SYS | N |
| 시작 | BEGIN | N |
| 신규 | NEW | N |
| 신청 | RQT | N |
| 실패 | FAIL | N |
| 여부 | YN | Y |
| 영문 | ENG | N |
| 완료 | FIN | N |
| 우선 | FRST | N |
| 유형 | TYPE | N |
| 유효 | VALID | N |
| 이력 | HIST | Y |
| 이전 | BFR | N |
| 일시 | DTTM | Y |
| 일자 | DT | Y |
| 임시 | TEMP | N |
| 작성 | WRT | N |
| 작업 | WRK | N |
| 전 | PRE | N |
| 정렬 | SORT | N |
| 정의 | DEFIN | N |
| 종료 | END | N |
| 종류 | KIND | N |
| 처리 | PROC | N |
| 최종 | LAST | N |
| 컬럼 | COLUMN | N |
| 코드 | CD | Y |
| 테이블 | TBL | N |
| 표준 | STD | N |
| 프로그램 | PGM | N |
| 필요 | NEED | N |
| 한글명 | KORNM | Y |
| 항목 | ITM | N |
| 해제 | RELES | N |
| 회사 | CO | N |
| 횟수 | NUM | Y |
| 원본 | ORG | N |
| 버전 | VER | N |

## 5. 엔터티명(테이블명 후보)

물리 모델에서 테이블 영문명의 기준으로 쓴다. 접두어는 물리 모델에서 정한다.

| 엔터티 | 단어분리 | 영문명 |
|---|---|---|
| 회사 | 회사 | CO |
| 대상시스템 | 대상 시스템 | SBJ_SYS |
| 사용자 | 사용자 | USER |
| 롤 | 롤 | ROLE |
| 소속 | 소속 | BELON |
| 소속변경이력 | 소속 변경 이력 | BELON_CHG_HIST |
| 회사메일도메인 | 회사 메일 도메인 | CO_MAIL_DOMAIN |
| 메뉴 | 메뉴 | MENU |
| 메뉴롤 | 메뉴 롤 | MENU_ROLE |
| 공통코드그룹 | 공통 코드 그룹 | COMM_CD_GRP |
| 공통코드 | 공통 코드 | COMM_CD |
| DBMS타입매핑 | DBMS 타입 매핑 | DBMS_TYPE_MAPNG |
| 단어 | 단어 | WORD |
| 단어금칙어 | 단어 금칙어 | WORD_FBWORD |
| 도메인 | 도메인 | DOMAIN |
| 코드유효값 | 코드 유효 값 | CD_VALID_VAL |
| 용어 | 용어 | TRM |
| 용어구성단어 | 용어 구성 단어 | TRM_COMPO_WORD |
| 표준변경이력 | 표준 변경 이력 | STD_CHG_HIST |
| 신청 | 신청 | RQT |
| 소속신청 | 소속 신청 | BELON_RQT |
| 단어신청 | 단어 신청 | WORD_RQT |
| 단어신청금칙어 | 단어 신청 금칙어 | WORD_RQT_FBWORD |
| 도메인신청 | 도메인 신청 | DOMAIN_RQT |
| 코드값신청 | 코드 값 신청 | CD_VAL_RQT |
| 용어신청 | 용어 신청 | TRM_RQT |
| 용어신청구성단어 | 용어 신청 구성 단어 | TRM_RQT_COMPO_WORD |
| 테이블 | 테이블 | TBL |
| 컬럼 | 컬럼 | COLUMN |
| 임시테이블 | 임시 테이블 | TEMP_TBL |
| 임시컬럼 | 임시 컬럼 | TEMP_COLUMN |
| 작업사용자변경이력 | 작업 사용자 변경 이력 | WRK_USER_CHG_HIST |
| 테이블변경로그 | 테이블 변경 로그 | TBL_CHG_LOG |
| 컬럼변경로그 | 컬럼 변경 로그 | COLUMN_CHG_LOG |
| 권고 | 권고 | RECM |
| 사용자처리이력 | 사용자 처리 이력 | USER_PROC_HIST |
| 임시테이블처리이력 | 임시 테이블 처리 이력 | TEMP_TBL_PROC_HIST |
