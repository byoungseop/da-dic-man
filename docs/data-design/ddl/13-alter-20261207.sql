-- DA-DIC 변경 스크립트 (PostgreSQL), 2026-12-07 (5)
-- 11, 12를 적용한 뒤 기존 dadic에 한 번 실행한다. 새로 만드는 DB는 01에 이미 반영돼 있어 실행하지 않는다.
-- 내용: 인덱스 옵션메모(opt_memo_cnts), 외래키 제약생성여부(cnstr_crt_yn) 추가
\set ON_ERROR_STOP on
SET client_encoding = 'UTF8';
BEGIN;

ALTER TABLE tb_sc_idx ADD COLUMN opt_memo_cnts varchar(4000);
ALTER TABLE tb_sc_fk ADD COLUMN cnstr_crt_yn varchar(1) DEFAULT 'Y' NOT NULL CHECK (cnstr_crt_yn IN ('Y','N'));
COMMENT ON COLUMN tb_sc_idx.opt_memo_cnts IS '옵션메모내용';
COMMENT ON COLUMN tb_sc_fk.cnstr_crt_yn IS '제약생성여부';

COMMIT;
