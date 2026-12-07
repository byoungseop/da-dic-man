-- DA-DIC 변경 스크립트 (PostgreSQL), 2026-12-07
-- 기존 dadic에 한 번 실행한다. 새로 만드는 DB는 01에 이미 반영돼 있어 실행하지 않는다.
-- 내용: 엑셀 다운로드 이력(tb_ad_xls_dnld) 추가
\set ON_ERROR_STOP on
SET client_encoding = 'UTF8';
BEGIN;

CREATE SEQUENCE sq_ad_xls_dnld AS bigint MAXVALUE 999999999999;
CREATE TABLE tb_ad_xls_dnld (
    dnld_no numeric(12) DEFAULT nextval('sq_ad_xls_dnld') NOT NULL,
    co_id varchar(20) NOT NULL,
    trgt_sp_cd varchar(20) NOT NULL,
    file_nm varchar(255) NOT NULL,
    tot_cnt numeric(8) NOT NULL,
    prps_cnts varchar(500) NOT NULL,
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12) NOT NULL,
    CONSTRAINT pk_ad_xls_dnld PRIMARY KEY (dnld_no)
);
ALTER SEQUENCE sq_ad_xls_dnld OWNED BY tb_ad_xls_dnld.dnld_no;
ALTER TABLE tb_ad_xls_dnld ADD CONSTRAINT fk_ad_xls_dnld_co_id FOREIGN KEY (co_id) REFERENCES tb_us_co (co_id);
ALTER TABLE tb_ad_xls_dnld ADD CONSTRAINT fk_ad_xls_dnld_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
CREATE INDEX ix_ad_xls_dnld_co_id_reg_dttm ON tb_ad_xls_dnld (co_id, reg_dttm);

COMMENT ON TABLE tb_ad_xls_dnld IS '엑셀 다운로드 이력';
COMMENT ON COLUMN tb_ad_xls_dnld.dnld_no IS '다운로드번호';
COMMENT ON COLUMN tb_ad_xls_dnld.co_id IS '회사ID';
COMMENT ON COLUMN tb_ad_xls_dnld.trgt_sp_cd IS '대상구분코드';
COMMENT ON COLUMN tb_ad_xls_dnld.file_nm IS '파일명';
COMMENT ON COLUMN tb_ad_xls_dnld.tot_cnt IS '전체건수';
COMMENT ON COLUMN tb_ad_xls_dnld.prps_cnts IS '목적내용';
COMMENT ON COLUMN tb_ad_xls_dnld.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_ad_xls_dnld.reg_user_no IS '등록자번호';

COMMIT;
