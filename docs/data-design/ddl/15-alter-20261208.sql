-- 2026-12-08 파일 다운로드 이력의 대상구분에 DDL 추가. 기존 dadic에 한 번 실행한다. 새로 만드는 DB는 02에 이미 반영돼 있다.
\set ON_ERROR_STOP on
SET client_encoding = 'UTF8';
INSERT INTO tb_cm_comm_cd (cd_grp_id, cd_val, cd_nm, higher_cd_grp_id, higher_cd_val, sort_seqno, use_yn) VALUES
    ('XLS_TRGT_SP_CD', 'DDL', 'DDL', NULL, NULL, 6, 'Y')
ON CONFLICT DO NOTHING;
