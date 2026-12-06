-- DA-DIC 변경 스크립트 (PostgreSQL), 2026-12-06 (4)
-- 기존 dadic에 한 번 실행한다. 새로 만드는 DB는 01·02에 이미 반영돼 있어 실행하지 않는다.
-- 내용: 엑셀 오류 내역(tb_ad_xls_err)에 사유구분코드(rsn_sp_cd) 추가, 공통코드 XLS_RSN_CD 추가
\set ON_ERROR_STOP on
SET client_encoding = 'UTF8';
BEGIN;

ALTER TABLE tb_ad_xls_err ADD COLUMN rsn_sp_cd varchar(20);
COMMENT ON COLUMN tb_ad_xls_err.rsn_sp_cd IS '사유구분코드';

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
