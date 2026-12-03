-- DA-DIC 변경 스크립트 (PostgreSQL), 2026-12-03
-- 기존 dadic에 한 번 실행한다. 새로 만드는 DB는 01-create-tables.sql에 이미 반영돼 있어 실행하지 않는다.
-- 내용: 대상 시스템 삭제여부 추가, 시스템명 유일 규칙은 삭제하지 않은 것만
\set ON_ERROR_STOP on
SET client_encoding = 'UTF8';
BEGIN;

ALTER TABLE tb_us_sbj_sys ADD COLUMN del_yn varchar(1) DEFAULT 'N' NOT NULL CHECK (del_yn IN ('Y','N'));
COMMENT ON COLUMN tb_us_sbj_sys.del_yn IS '삭제여부';

DROP INDEX ux_us_sbj_sys_nm;
CREATE UNIQUE INDEX ux_us_sbj_sys_nm ON tb_us_sbj_sys (co_id, sys_nm) WHERE del_yn = 'N';

COMMIT;
