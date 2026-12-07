-- DA-DIC 변경 스크립트 (PostgreSQL), 2026-12-07 (2)
-- 09를 적용한 기존 dadic에 한 번 실행한다. 새로 만드는 DB는 01에 이미 반영돼 있어 실행하지 않는다.
-- 내용: 다운로드 이력 테이블 이름 변경 tb_ad_xls_dnld -> tb_ad_file_dnld (자료는 유지)
\set ON_ERROR_STOP on
SET client_encoding = 'UTF8';
BEGIN;

ALTER TABLE tb_ad_xls_dnld RENAME TO tb_ad_file_dnld;
ALTER SEQUENCE sq_ad_xls_dnld RENAME TO sq_ad_file_dnld;
ALTER TABLE tb_ad_file_dnld RENAME CONSTRAINT pk_ad_xls_dnld TO pk_ad_file_dnld;
ALTER TABLE tb_ad_file_dnld RENAME CONSTRAINT fk_ad_xls_dnld_co_id TO fk_ad_file_dnld_co_id;
ALTER TABLE tb_ad_file_dnld RENAME CONSTRAINT fk_ad_xls_dnld_reg_user_no TO fk_ad_file_dnld_reg_user_no;
ALTER INDEX ix_ad_xls_dnld_co_id_reg_dttm RENAME TO ix_ad_file_dnld_co_id_reg_dttm;
COMMENT ON TABLE tb_ad_file_dnld IS '파일 다운로드 이력';

COMMIT;
