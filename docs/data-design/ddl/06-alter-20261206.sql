-- DA-DIC 변경 스크립트 (PostgreSQL), 2026-12-06 (2)
-- 기존 dadic에 한 번 실행한다. 새로 만드는 DB는 02-initial-data.sql에 이미 반영돼 있어 실행하지 않는다.
-- 내용: 권고 대메뉴 아래에 "엑셀 오류 통합검색" 메뉴와 메뉴 롤 추가
\set ON_ERROR_STOP on
SET client_encoding = 'UTF8';
BEGIN;

INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES ((SELECT menu_no FROM tb_cm_menu WHERE pgm_cnstn_nm = 'ADVICE'), '엑셀 오류 통합검색', '/excel-errors', 'EXCEL_ERROR', 2) ON CONFLICT DO NOTHING;

INSERT INTO tb_cm_menu_role (menu_no, role_cd)
SELECT m.menu_no, r.role_cd FROM tb_cm_menu m, (VALUES ('USER'), ('APPROVER'), ('ADMIN')) AS r (role_cd)
 WHERE m.pgm_cnstn_nm = 'EXCEL_ERROR'
ON CONFLICT DO NOTHING;

COMMIT;
