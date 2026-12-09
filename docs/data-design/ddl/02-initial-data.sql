-- DA-DIC 초기 데이터 (PostgreSQL)
-- 기준: 03-물리모델_v1.0.md. 01-create-tables.sql 실행 후 실행한다.
-- ADMIN, 본사(ITM)는 포함하지 않는다. 여러 번 실행해도 같은 행을 다시 넣지 않는다.
\set ON_ERROR_STOP on
SET client_encoding = 'UTF8';
BEGIN;

-- 롤
INSERT INTO tb_us_role (role_cd, role_nm, role_desc, sort_seqno) VALUES
    ('USER', 'USER', '모델러·개발자, DBA', 1),
    ('APPROVER', 'APPROVER', 'DA. USER의 상위 롤', 2),
    ('ADMIN', 'ADMIN', '운영자', 3)
ON CONFLICT DO NOTHING;

-- 공통코드 그룹
INSERT INTO tb_cm_comm_cd_grp (cd_grp_id, cd_grp_nm) VALUES
    ('DBMS_CD', 'DBMS코드'),
    ('USER_STAT_CD', '사용자상태코드'),
    ('DATA_TYPE_CD', '데이터타입코드'),
    ('STD_STAT_CD', '표준상태코드'),
    ('DOMAIN_GRP_CD', '도메인그룹코드'),
    ('DOMAIN_CLASF_CD', '도메인분류코드'),
    ('CD_MGNT_TYPE_CD', '코드관리유형코드'),
    ('STD_SBJ_SP_CD', '표준대상구분코드'),
    ('RQT_KIND_CD', '신청종류코드'),
    ('RQT_SP_CD', '신청구분코드'),
    ('RQT_STAT_CD', '신청상태코드'),
    ('RECM_KIND_CD', '권고종류코드'),
    ('RECM_STAT_CD', '권고상태코드'),
    ('FIN_SP_CD', '완료구분코드'),
    ('PROC_KIND_CD', '처리종류코드'),
    ('PROC_SP_CD', '처리구분코드')
ON CONFLICT DO NOTHING;

-- 공통코드
INSERT INTO tb_cm_comm_cd (cd_grp_id, cd_val, cd_nm, higher_cd_grp_id, higher_cd_val, sort_seqno, use_yn) VALUES
    ('DBMS_CD', 'ORACLE', 'Oracle', NULL, NULL, 1, 'Y'),
    ('DBMS_CD', 'POSTGRESQL', 'PostgreSQL', NULL, NULL, 2, 'Y'),
    ('DBMS_CD', 'MYSQL', 'MySQL', NULL, NULL, 3, 'Y'),
    ('DBMS_CD', 'MARIADB', 'MariaDB', NULL, NULL, 4, 'Y'),
    ('DBMS_CD', 'MSSQL', 'MS-SQL', NULL, NULL, 5, 'Y')
ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_comm_cd (cd_grp_id, cd_val, cd_nm, higher_cd_grp_id, higher_cd_val, sort_seqno, use_yn) VALUES
    ('USER_STAT_CD', 'PENDING', '승인 대기', NULL, NULL, 1, 'Y'),
    ('USER_STAT_CD', 'ACTIVE', '사용', NULL, NULL, 2, 'Y'),
    ('USER_STAT_CD', 'REJECTED', '승인 거절', NULL, NULL, 3, 'Y')
ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_comm_cd (cd_grp_id, cd_val, cd_nm, higher_cd_grp_id, higher_cd_val, sort_seqno, use_yn) VALUES
    ('DATA_TYPE_CD', 'CHAR', 'CHAR', NULL, NULL, 1, 'Y'),
    ('DATA_TYPE_CD', 'VARCHAR', 'VARCHAR', NULL, NULL, 2, 'Y'),
    ('DATA_TYPE_CD', 'TEXT', 'TEXT', NULL, NULL, 3, 'Y'),
    ('DATA_TYPE_CD', 'NUMERIC', 'NUMERIC', NULL, NULL, 4, 'Y'),
    ('DATA_TYPE_CD', 'DATE', 'DATE', NULL, NULL, 5, 'Y'),
    ('DATA_TYPE_CD', 'TIME', 'TIME', NULL, NULL, 6, 'Y'),
    ('DATA_TYPE_CD', 'TIMESTAMP', 'TIMESTAMP', NULL, NULL, 7, 'Y'),
    ('DATA_TYPE_CD', 'BLOB', 'BLOB', NULL, NULL, 8, 'Y'),
    ('DATA_TYPE_CD', 'CLOB', 'CLOB', NULL, NULL, 9, 'Y'),
    ('DATA_TYPE_CD', 'BOOLEAN', 'BOOLEAN', NULL, NULL, 10, 'Y')
ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_comm_cd (cd_grp_id, cd_val, cd_nm, higher_cd_grp_id, higher_cd_val, sort_seqno, use_yn) VALUES
    ('STD_STAT_CD', 'ACTIVE', '사용', NULL, NULL, 1, 'Y'),
    ('STD_STAT_CD', 'UNUSABLE', '사용 불가', NULL, NULL, 2, 'Y'),
    ('STD_STAT_CD', 'DISCARDED', '폐기', NULL, NULL, 3, 'Y'),
    ('STD_STAT_CD', 'WAIT', '승인대기', NULL, NULL, 4, 'Y')
ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_comm_cd (cd_grp_id, cd_val, cd_nm, higher_cd_grp_id, higher_cd_val, sort_seqno, use_yn) VALUES
    ('DOMAIN_GRP_CD', 'NO', '번호', null,null,1,'Y'),
    ('DOMAIN_GRP_CD', 'AMT', '금액', null,null,2,'Y'),
    ('DOMAIN_GRP_CD', 'QTY', '수량', null,null,3,'Y'),
    ('DOMAIN_GRP_CD', 'RATE', '율', null,null,4,'Y'),
    ('DOMAIN_GRP_CD', 'DATE_TIME', '날짜/시간', null,null,5,'Y'),
    ('DOMAIN_GRP_CD', 'NAME', '명칭', null,null,6,'Y'),
    ('DOMAIN_GRP_CD', 'CNTS', '내용', null,null,7,'Y'),
    ('DOMAIN_GRP_CD', 'YN', '여부', null,null,8,'Y'),
    ('DOMAIN_GRP_CD', 'CODE', '코드', null,null,9,'Y')
ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_comm_cd (cd_grp_id, cd_val, cd_nm, higher_cd_grp_id, higher_cd_val, sort_seqno, use_yn) VALUES
    ('DOMAIN_CLASF_CD', 'ACCT_NO','계좌번호', 'DOMAIN_GRP_CD', 'NO',1, 'Y'),
    ('DOMAIN_CLASF_CD', 'AREA_ID_NO','지역식별번호', 'DOMAIN_GRP_CD', 'NO',2, 'Y'),
    ('DOMAIN_CLASF_CD', 'BIZ_REG_NO','사업자등록번호', 'DOMAIN_GRP_CD', 'NO',3, 'Y'),
    ('DOMAIN_CLASF_CD', 'BLDG_MAIN_NO','건물본번', 'DOMAIN_GRP_CD', 'NO',4, 'Y'),
    ('DOMAIN_CLASF_CD', 'BLDG_NO','건물번호', 'DOMAIN_GRP_CD', 'NO',5, 'Y'),
    ('DOMAIN_CLASF_CD', 'BLDG_SUB_NO','건물부번', 'DOMAIN_GRP_CD', 'NO',6, 'Y'),
    ('DOMAIN_CLASF_CD', 'CORP_REG_NO','법인등록번호', 'DOMAIN_GRP_CD', 'NO',7, 'Y'),
    ('DOMAIN_CLASF_CD', 'CRD_NO','신용카드번호', 'DOMAIN_GRP_CD', 'NO',8, 'Y'),
    ('DOMAIN_CLASF_CD', 'DRVR_LIC_NO','운전면허번호', 'DOMAIN_GRP_CD', 'NO',9, 'Y'),
    ('DOMAIN_CLASF_CD', 'ENC_NO','암호화번호', 'DOMAIN_GRP_CD', 'NO',10, 'Y'),
    ('DOMAIN_CLASF_CD', 'EPAY_NO','전자납부번호', 'DOMAIN_GRP_CD', 'NO',11, 'Y'),
    ('DOMAIN_CLASF_CD', 'FAX_NO','팩스번호', 'DOMAIN_GRP_CD', 'NO',12, 'Y'),
    ('DOMAIN_CLASF_CD', 'FRGNR_REG_NO','외국인등록번호', 'DOMAIN_GRP_CD', 'NO',13, 'Y'),
    ('DOMAIN_CLASF_CD', 'ID','ID', 'DOMAIN_GRP_CD', 'NO',14, 'Y'),
    ('DOMAIN_CLASF_CD', 'IPIN_NO','아이핀번호', 'DOMAIN_GRP_CD', 'NO',15, 'Y'),
    ('DOMAIN_CLASF_CD', 'MAIN_NO','본번', 'DOMAIN_GRP_CD', 'NO',16, 'Y'),
    ('DOMAIN_CLASF_CD', 'NO','번호', 'DOMAIN_GRP_CD', 'NO',17, 'Y'),
    ('DOMAIN_CLASF_CD', 'OLD_ZIP_NO','구우편번호', 'DOMAIN_GRP_CD', 'NO',18, 'Y'),
    ('DOMAIN_CLASF_CD', 'PSPT_NO','여권번호', 'DOMAIN_GRP_CD', 'NO',19, 'Y'),
    ('DOMAIN_CLASF_CD', 'REG_NO','등록번호', 'DOMAIN_GRP_CD', 'NO',20, 'Y'),
    ('DOMAIN_CLASF_CD', 'RRNO','주민등록번호', 'DOMAIN_GRP_CD', 'NO',21, 'Y'),
    ('DOMAIN_CLASF_CD', 'SRNO','일련번호', 'DOMAIN_GRP_CD', 'NO',22, 'Y'),
    ('DOMAIN_CLASF_CD', 'SUB_NO','부번', 'DOMAIN_GRP_CD', 'NO',23, 'Y'),
    ('DOMAIN_CLASF_CD', 'TEL_NO','전화번호', 'DOMAIN_GRP_CD', 'NO',24, 'Y'),
    ('DOMAIN_CLASF_CD', 'VHCL_REG_NO','자동차등록번호', 'DOMAIN_GRP_CD', 'NO',25, 'Y'),
    ('DOMAIN_CLASF_CD', 'VIN_NO','차대번호', 'DOMAIN_GRP_CD', 'NO',26, 'Y'),
    ('DOMAIN_CLASF_CD', 'ZIP_NO','우편번호', 'DOMAIN_GRP_CD', 'NO',27, 'Y'),
    ('DOMAIN_CLASF_CD', 'AMT','금액', 'DOMAIN_GRP_CD', 'AMT',28, 'Y'),
    ('DOMAIN_CLASF_CD', 'COST','비용', 'DOMAIN_GRP_CD', 'AMT',29, 'Y'),
    ('DOMAIN_CLASF_CD', 'FEE','요금', 'DOMAIN_GRP_CD', 'AMT',30, 'Y'),
    ('DOMAIN_CLASF_CD', 'PRICE','가격', 'DOMAIN_GRP_CD', 'AMT',31, 'Y'),
    ('DOMAIN_CLASF_CD', 'AREA','면적', 'DOMAIN_GRP_CD', 'QTY',32, 'Y'),
    ('DOMAIN_CLASF_CD', 'CNT','수', 'DOMAIN_GRP_CD', 'QTY',33, 'Y'),
    ('DOMAIN_CLASF_CD', 'CRDNT','좌표', 'DOMAIN_GRP_CD', 'QTY',34, 'Y'),
    ('DOMAIN_CLASF_CD', 'LGTD','경도', 'DOMAIN_GRP_CD', 'QTY',35, 'Y'),
    ('DOMAIN_CLASF_CD', 'LTTD','위도', 'DOMAIN_GRP_CD', 'QTY',36, 'Y'),
    ('DOMAIN_CLASF_CD', 'RANK','순위', 'DOMAIN_GRP_CD', 'QTY',37, 'Y'),
    ('DOMAIN_CLASF_CD', 'SEQ','순서', 'DOMAIN_GRP_CD', 'QTY',38, 'Y'),
    ('DOMAIN_CLASF_CD', 'VAL','값', 'DOMAIN_GRP_CD', 'QTY',39, 'Y'),
    ('DOMAIN_CLASF_CD', 'RATE','율', 'DOMAIN_GRP_CD', 'RATE',40, 'Y'),
    ('DOMAIN_CLASF_CD', 'DATE','일자', 'DOMAIN_GRP_CD', 'DATE_TIME',41, 'Y'),
    ('DOMAIN_CLASF_CD', 'DAY','일', 'DOMAIN_GRP_CD', 'DATE_TIME',42, 'Y'),
    ('DOMAIN_CLASF_CD', 'DTTM','일시', 'DOMAIN_GRP_CD', 'DATE_TIME',43, 'Y'),
    ('DOMAIN_CLASF_CD', 'HHMI','시분', 'DOMAIN_GRP_CD', 'DATE_TIME',44, 'Y'),
    ('DOMAIN_CLASF_CD', 'HHMISS','시분초', 'DOMAIN_GRP_CD', 'DATE_TIME',45, 'Y'),
    ('DOMAIN_CLASF_CD', 'MONTH','월', 'DOMAIN_GRP_CD', 'DATE_TIME',46, 'Y'),
    ('DOMAIN_CLASF_CD', 'TIME','시간', 'DOMAIN_GRP_CD', 'DATE_TIME',47, 'Y'),
    ('DOMAIN_CLASF_CD', 'YEAR','년', 'DOMAIN_GRP_CD', 'DATE_TIME',48, 'Y'),
    ('DOMAIN_CLASF_CD', 'YM','년월', 'DOMAIN_GRP_CD', 'DATE_TIME',49, 'Y'),
    ('DOMAIN_CLASF_CD', 'YMD','연월일', 'DOMAIN_GRP_CD', 'DATE_TIME',50, 'Y'),
    ('DOMAIN_CLASF_CD', 'YMDHMI','연월일시분', 'DOMAIN_GRP_CD', 'DATE_TIME',51, 'Y'),
    ('DOMAIN_CLASF_CD', 'YMDHMIS','연월일시분초', 'DOMAIN_GRP_CD', 'DATE_TIME',52, 'Y'),
    ('DOMAIN_CLASF_CD', 'YR','연도', 'DOMAIN_GRP_CD', 'DATE_TIME',53, 'Y'),
    ('DOMAIN_CLASF_CD', 'ADDR','주소', 'DOMAIN_GRP_CD', 'NAME',54, 'Y'),
    ('DOMAIN_CLASF_CD', 'DADDR','상세주소', 'DOMAIN_GRP_CD', 'NAME',55, 'Y'),
    ('DOMAIN_CLASF_CD', 'NM','명', 'DOMAIN_GRP_CD', 'NAME',56, 'Y'),
    ('DOMAIN_CLASF_CD', 'CNTS','내용', 'DOMAIN_GRP_CD', 'CNTS',57, 'Y'),
    ('DOMAIN_CLASF_CD', 'EXST_YN','유무', 'DOMAIN_GRP_CD', 'YN',58, 'Y'),
    ('DOMAIN_CLASF_CD', 'TOGGLE','토글', 'DOMAIN_GRP_CD', 'YN',59, 'Y'),
    ('DOMAIN_CLASF_CD', 'YN','여부', 'DOMAIN_GRP_CD', 'YN',60, 'Y'),
    ('DOMAIN_CLASF_CD', 'CODE','코드', 'DOMAIN_GRP_CD', 'CODE',61, 'Y')
ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_comm_cd (cd_grp_id, cd_val, cd_nm, higher_cd_grp_id, higher_cd_val, sort_seqno, use_yn) VALUES
    ('CD_MGNT_TYPE_CD', 'COMMON', '공통', NULL, NULL, 1, 'Y'),
    ('CD_MGNT_TYPE_CD', 'SEPARATE', '개별', NULL, NULL, 2, 'Y')
ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_comm_cd (cd_grp_id, cd_val, cd_nm, higher_cd_grp_id, higher_cd_val, sort_seqno, use_yn) VALUES
    ('STD_SBJ_SP_CD', 'WORD', '단어', NULL, NULL, 1, 'Y'),
    ('STD_SBJ_SP_CD', 'DOMAIN', '도메인', NULL, NULL, 2, 'Y'),
    ('STD_SBJ_SP_CD', 'TERM', '용어', NULL, NULL, 3, 'Y'),
    ('STD_SBJ_SP_CD', 'CODE_VALUE', '코드 유효값', NULL, NULL, 4, 'Y')
ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_comm_cd (cd_grp_id, cd_val, cd_nm, higher_cd_grp_id, higher_cd_val, sort_seqno, use_yn) VALUES
    ('RQT_KIND_CD', 'WORD', '단어', NULL, NULL, 1, 'Y'),
    ('RQT_KIND_CD', 'DOMAIN', '도메인', NULL, NULL, 2, 'Y'),
    ('RQT_KIND_CD', 'TERM', '용어', NULL, NULL, 3, 'Y'),
    ('RQT_KIND_CD', 'SIGNUP', '가입', NULL, NULL, 4, 'Y'),
    ('RQT_KIND_CD', 'CO_ADD', '회사 추가', NULL, NULL, 5, 'Y'),
    ('RQT_KIND_CD', 'DUR_EXTEND', '기간 연장', NULL, NULL, 6, 'Y')
ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_comm_cd (cd_grp_id, cd_val, cd_nm, higher_cd_grp_id, higher_cd_val, sort_seqno, use_yn) VALUES
    ('RQT_SP_CD', 'REGISTER', '등록', NULL, NULL, 1, 'Y'),
    ('RQT_SP_CD', 'CHANGE', '변경', NULL, NULL, 2, 'Y')
ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_comm_cd (cd_grp_id, cd_val, cd_nm, higher_cd_grp_id, higher_cd_val, sort_seqno, use_yn) VALUES
    ('RQT_STAT_CD', 'WAIT', '대기', NULL, NULL, 1, 'Y'),
    ('RQT_STAT_CD', 'APPROVED', '승인', NULL, NULL, 2, 'Y'),
    ('RQT_STAT_CD', 'REJECTED', '반려', NULL, NULL, 3, 'Y'),
    ('RQT_STAT_CD', 'CANCELED', '취소', NULL, NULL, 4, 'Y')
ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_comm_cd (cd_grp_id, cd_val, cd_nm, higher_cd_grp_id, higher_cd_val, sort_seqno, use_yn) VALUES
    ('RECM_KIND_CD', 'TABLE', '테이블 변경', NULL, NULL, 1, 'Y'),
    ('RECM_KIND_CD', 'COLUMN', '컬럼 변경', NULL, NULL, 2, 'Y')
ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_comm_cd (cd_grp_id, cd_val, cd_nm, higher_cd_grp_id, higher_cd_val, sort_seqno, use_yn) VALUES
    ('RECM_STAT_CD', 'UNCHECKED', '미확인', NULL, NULL, 1, 'Y'),
    ('RECM_STAT_CD', 'IN_PROGRESS', '처리 중', NULL, NULL, 2, 'Y'),
    ('RECM_STAT_CD', 'DONE', '완료', NULL, NULL, 3, 'Y')
ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_comm_cd (cd_grp_id, cd_val, cd_nm, higher_cd_grp_id, higher_cd_val, sort_seqno, use_yn) VALUES
    ('FIN_SP_CD', 'PROCESSED', '처리', NULL, NULL, 1, 'Y'),
    ('FIN_SP_CD', 'TARGET_DELETED', '대상 삭제', NULL, NULL, 2, 'Y')
ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_comm_cd (cd_grp_id, cd_val, cd_nm, higher_cd_grp_id, higher_cd_val, sort_seqno, use_yn) VALUES
    ('PROC_KIND_CD', 'PWD_RESET', '비밀번호 초기화', NULL, NULL, 1, 'Y'),
    ('PROC_KIND_CD', 'UNLOCK', '잠금 해제', NULL, NULL, 2, 'Y'),
    ('PROC_KIND_CD', 'ADMIN_RECOVERY', '관리자 복구', NULL, NULL, 3, 'Y')
ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_comm_cd (cd_grp_id, cd_val, cd_nm, higher_cd_grp_id, higher_cd_val, sort_seqno, use_yn) VALUES
    ('PROC_SP_CD', 'EDIT_CANCEL', '수정 취소', NULL, NULL, 1, 'Y'),
    ('PROC_SP_CD', 'NEW_DELETE', '신규 삭제', NULL, NULL, 2, 'Y'),
    ('PROC_SP_CD', 'TBL_DELETE', '테이블 삭제 연동 취소', NULL, NULL, 3, 'Y')
ON CONFLICT DO NOTHING;

-- 메뉴 (경로는 애플리케이션 설계 전의 안, 소스명은 비움)
INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES (NULL, '메인', NULL, 'MAIN', 1) ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES ((SELECT menu_no FROM tb_cm_menu WHERE pgm_cnstn_nm = 'MAIN'), '포털', '/portal', 'PORTAL', 1) ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES (NULL, '사전', NULL, 'DICT', 2) ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES ((SELECT menu_no FROM tb_cm_menu WHERE pgm_cnstn_nm = 'MAIN'), '통합검색', '/search', 'SEARCH', 2) ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES ((SELECT menu_no FROM tb_cm_menu WHERE pgm_cnstn_nm = 'DICT'), '단어', '/words', 'WORD', 2) ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES ((SELECT menu_no FROM tb_cm_menu WHERE pgm_cnstn_nm = 'DICT'), '도메인', '/domains', 'DOMAIN', 3) ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES ((SELECT menu_no FROM tb_cm_menu WHERE pgm_cnstn_nm = 'DICT'), '용어', '/terms', 'TERM', 4) ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES ((SELECT menu_no FROM tb_cm_menu WHERE pgm_cnstn_nm = 'DICT'), '유효값', '/code-values', 'CODE_VALUE', 5) ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES ((SELECT menu_no FROM tb_cm_menu WHERE pgm_cnstn_nm = 'DICT'), '업무용어', '/bis-terms', 'BIS_TERM', 6) ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES (NULL, '테이블', NULL, 'TABLE', 3) ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES ((SELECT menu_no FROM tb_cm_menu WHERE pgm_cnstn_nm = 'TABLE'), '테이블 관리', '/tables', 'TABLE_MGNT', 1) ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES ((SELECT menu_no FROM tb_cm_menu WHERE pgm_cnstn_nm = 'TABLE'), '임시저장 관리', '/drafts', 'DRAFT_MGNT', 2) ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES (NULL, '권고', NULL, 'ADVICE', 4) ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES ((SELECT menu_no FROM tb_cm_menu WHERE pgm_cnstn_nm = 'ADVICE'), '권고 관리', '/advices', 'ADVICE_MGNT', 1) ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES ((SELECT menu_no FROM tb_cm_menu WHERE pgm_cnstn_nm = 'ADVICE'), '엑셀 오류 검색', '/excel-errors', 'EXCEL_ERROR', 2) ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES (NULL, '결재', NULL, 'APPROVAL', 5) ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES ((SELECT menu_no FROM tb_cm_menu WHERE pgm_cnstn_nm = 'APPROVAL'), '내 신청', '/my-requests', 'MY_REQUEST', 1) ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES ((SELECT menu_no FROM tb_cm_menu WHERE pgm_cnstn_nm = 'APPROVAL'), '내 승인', '/approvals', 'MY_APPROVAL', 2) ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES (NULL, '시스템', NULL, 'SYSTEM', 6) ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES ((SELECT menu_no FROM tb_cm_menu WHERE pgm_cnstn_nm = 'SYSTEM'), '사용자 관리', '/users', 'USER_MGNT', 1) ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES ((SELECT menu_no FROM tb_cm_menu WHERE pgm_cnstn_nm = 'SYSTEM'), '회사 관리', '/companies', 'COMPANY_MGNT', 2) ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES (NULL, '내 정보', NULL, 'MY_INFO', 7) ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES ((SELECT menu_no FROM tb_cm_menu WHERE pgm_cnstn_nm = 'MY_INFO'), '프로필', '/profile', 'PROFILE', 1) ON CONFLICT DO NOTHING;

-- 메뉴 롤 (상속 없이 허용 롤을 모두 행으로)
INSERT INTO tb_cm_menu_role (menu_no, role_cd)
SELECT m.menu_no, v.role_cd FROM (VALUES
    ('MAIN', 'USER'),
    ('MAIN', 'APPROVER'),
    ('MAIN', 'ADMIN'),
    ('PORTAL', 'USER'),
    ('PORTAL', 'APPROVER'),
    ('PORTAL', 'ADMIN'),
    ('DICT', 'USER'),
    ('DICT', 'APPROVER'),
    ('DICT', 'ADMIN'),
    ('SEARCH', 'USER'),
    ('SEARCH', 'APPROVER'),
    ('SEARCH', 'ADMIN'),
    ('WORD', 'USER'),
    ('WORD', 'APPROVER'),
    ('WORD', 'ADMIN'),
    ('DOMAIN', 'USER'),
    ('DOMAIN', 'APPROVER'),
    ('DOMAIN', 'ADMIN'),
    ('TERM', 'USER'),
    ('TERM', 'APPROVER'),
    ('TERM', 'ADMIN'),
    ('BIS_TERM', 'USER'),
    ('BIS_TERM', 'APPROVER'),
    ('BIS_TERM', 'ADMIN'),
    ('CODE_VALUE', 'USER'),
    ('CODE_VALUE', 'APPROVER'),
    ('CODE_VALUE', 'ADMIN'),
    ('TABLE', 'USER'),
    ('TABLE', 'APPROVER'),
    ('TABLE', 'ADMIN'),
    ('TABLE_MGNT', 'USER'),
    ('TABLE_MGNT', 'APPROVER'),
    ('TABLE_MGNT', 'ADMIN'),
    ('DRAFT_MGNT', 'APPROVER'),
    ('DRAFT_MGNT', 'ADMIN'),
    ('ADVICE', 'USER'),
    ('ADVICE', 'APPROVER'),
    ('ADVICE', 'ADMIN'),
    ('ADVICE_MGNT', 'USER'),
    ('ADVICE_MGNT', 'APPROVER'),
    ('ADVICE_MGNT', 'ADMIN'),
    ('EXCEL_ERROR', 'USER'),
    ('EXCEL_ERROR', 'APPROVER'),
    ('EXCEL_ERROR', 'ADMIN'),
    ('APPROVAL', 'USER'),
    ('APPROVAL', 'APPROVER'),
    ('APPROVAL', 'ADMIN'),
    ('MY_REQUEST', 'USER'),
    ('MY_REQUEST', 'APPROVER'),
    ('MY_REQUEST', 'ADMIN'),
    ('MY_APPROVAL', 'APPROVER'),
    ('MY_APPROVAL', 'ADMIN'),
    ('SYSTEM', 'APPROVER'),
    ('SYSTEM', 'ADMIN'),
    ('USER_MGNT', 'APPROVER'),
    ('USER_MGNT', 'ADMIN'),
    ('COMPANY_MGNT', 'APPROVER'),
    ('COMPANY_MGNT', 'ADMIN'),
    ('MY_INFO', 'USER'),
    ('MY_INFO', 'APPROVER'),
    ('MY_INFO', 'ADMIN'),
    ('PROFILE', 'USER'),
    ('PROFILE', 'APPROVER'),
    ('PROFILE', 'ADMIN')
) AS v (const, role_cd) JOIN tb_cm_menu m ON m.pgm_cnstn_nm = v.const
ON CONFLICT DO NOTHING;

-- DBMS 타입 매핑
INSERT INTO tb_cm_dbms_type_mapng (data_type_cd, dbms_cd, dbms_type_cnts) VALUES
    ('CHAR', 'ORACLE', 'CHAR({길이} CHAR)'),
    ('CHAR', 'POSTGRESQL', 'CHAR({길이})'),
    ('CHAR', 'MYSQL', 'CHAR({길이})'),
    ('CHAR', 'MARIADB', 'CHAR({길이})'),
    ('CHAR', 'MSSQL', 'NCHAR({길이})'),
    ('VARCHAR', 'ORACLE', 'VARCHAR2({길이} CHAR)'),
    ('VARCHAR', 'POSTGRESQL', 'VARCHAR({길이})'),
    ('VARCHAR', 'MYSQL', 'VARCHAR({길이})'),
    ('VARCHAR', 'MARIADB', 'VARCHAR({길이})'),
    ('VARCHAR', 'MSSQL', 'NVARCHAR({길이})'),
    ('TEXT', 'ORACLE', 'CLOB'),
    ('TEXT', 'POSTGRESQL', 'TEXT'),
    ('TEXT', 'MYSQL', 'LONGTEXT'),
    ('TEXT', 'MARIADB', 'LONGTEXT'),
    ('TEXT', 'MSSQL', 'NVARCHAR(MAX)'),
    ('NUMERIC', 'ORACLE', 'NUMBER({길이},{소수})'),
    ('NUMERIC', 'POSTGRESQL', 'NUMERIC({길이},{소수})'),
    ('NUMERIC', 'MYSQL', 'DECIMAL({길이},{소수})'),
    ('NUMERIC', 'MARIADB', 'DECIMAL({길이},{소수})'),
    ('NUMERIC', 'MSSQL', 'DECIMAL({길이},{소수})'),
    ('DATE', 'ORACLE', 'DATE'),
    ('DATE', 'POSTGRESQL', 'DATE'),
    ('DATE', 'MYSQL', 'DATE'),
    ('DATE', 'MARIADB', 'DATE'),
    ('DATE', 'MSSQL', 'DATE'),
    ('TIME', 'ORACLE', 'DATE'),
    ('TIME', 'POSTGRESQL', 'TIME'),
    ('TIME', 'MYSQL', 'TIME'),
    ('TIME', 'MARIADB', 'TIME'),
    ('TIME', 'MSSQL', 'TIME'),
    ('TIMESTAMP', 'ORACLE', 'TIMESTAMP(6)'),
    ('TIMESTAMP', 'POSTGRESQL', 'TIMESTAMP(6)'),
    ('TIMESTAMP', 'MYSQL', 'DATETIME(6)'),
    ('TIMESTAMP', 'MARIADB', 'DATETIME(6)'),
    ('TIMESTAMP', 'MSSQL', 'DATETIME2(6)'),
    ('BINARY', 'ORACLE', 'BLOB'),
    ('BINARY', 'POSTGRESQL', 'BYTEA'),
    ('BINARY', 'MYSQL', 'LONGBLOB'),
    ('BINARY', 'MARIADB', 'LONGBLOB'),
    ('BINARY', 'MSSQL', 'VARBINARY(MAX)'),
    ('BOOLEAN', 'ORACLE', 'CHAR(1)'),
    ('BOOLEAN', 'POSTGRESQL', 'BOOLEAN'),
    ('BOOLEAN', 'MYSQL', 'TINYINT(1)'),
    ('BOOLEAN', 'MARIADB', 'TINYINT(1)'),
    ('BOOLEAN', 'MSSQL', 'BIT')
ON CONFLICT DO NOTHING;

-- 엑셀 업로드 (2026-12-06)
INSERT INTO tb_cm_comm_cd_grp (cd_grp_id, cd_grp_nm) VALUES
    ('XLS_TRGT_SP_CD', '엑셀대상구분코드'),
    ('XLS_RSLT_CD', '엑셀등록결과코드')
ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_comm_cd (cd_grp_id, cd_val, cd_nm, higher_cd_grp_id, higher_cd_val, sort_seqno, use_yn) VALUES
    ('XLS_TRGT_SP_CD', 'WORD', '단어', NULL, NULL, 1, 'Y'),
    ('XLS_TRGT_SP_CD', 'DOMAIN', '도메인', NULL, NULL, 2, 'Y'),
    ('XLS_TRGT_SP_CD', 'TERM', '용어', NULL, NULL, 3, 'Y'),
    ('XLS_TRGT_SP_CD', 'TABLE', '테이블', NULL, NULL, 4, 'Y'),
    ('XLS_TRGT_SP_CD', 'CODE', '유효값', NULL, NULL, 5, 'Y'),
    ('XLS_TRGT_SP_CD', 'DDL', 'DDL', NULL, NULL, 6, 'Y'),
    ('XLS_TRGT_SP_CD', 'BIS_TERM', '업무용어', NULL, NULL, 7, 'Y'),
    ('XLS_RSLT_CD', 'TEMP_SAVED', '임시저장', NULL, NULL, 1, 'Y'),
    ('XLS_RSLT_CD', 'EXCLUDED', '제외', NULL, NULL, 2, 'Y'),
    ('XLS_RSLT_CD', 'SKIPPED', '건너뜀', NULL, NULL, 3, 'Y')
ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_comm_cd_grp (cd_grp_id, cd_grp_nm) VALUES
    ('XLS_RSN_CD', '엑셀사유구분코드')
ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_comm_cd (cd_grp_id, cd_val, cd_nm, higher_cd_grp_id, higher_cd_val, sort_seqno, use_yn) VALUES
    ('XLS_RSN_CD', 'WORK', '작업구분 오류', NULL, NULL, 1, 'Y'),
    ('XLS_RSN_CD', 'REQUIRED', '필수값·형식', NULL, NULL, 2, 'Y'),
    ('XLS_RSN_CD', 'DUPLICATE', '중복·이미 있음', NULL, NULL, 3, 'Y'),
    ('XLS_RSN_CD', 'REFERENCE', '참조 없음', NULL, NULL, 4, 'Y'),
    ('XLS_RSN_CD', 'STANDARD', '표준 위반', NULL, NULL, 5, 'Y'),
    ('XLS_RSN_CD', 'TABLE_OTHER', '다른 행 오류로 제외', NULL, NULL, 6, 'Y'),
    ('XLS_RSN_CD', 'NO_CHANGE', '변경 없음', NULL, NULL, 7, 'Y')
ON CONFLICT DO NOTHING;


COMMIT;
