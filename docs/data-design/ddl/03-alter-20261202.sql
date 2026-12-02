-- DA-DIC 변경 스크립트 (PostgreSQL), 2026-12-02
-- 기존 dadic에 한 번 실행한다. 새로 만드는 DB는 01-create-tables.sql에 이미 반영돼 있어 실행하지 않는다.
-- 내용: 사용자ID·신청사용자ID 길이 100, 회사메일도메인 테이블 추가
\set ON_ERROR_STOP on
SET client_encoding = 'UTF8';
BEGIN;

ALTER TABLE tb_us_user ALTER COLUMN user_id TYPE varchar(100);
ALTER TABLE tb_rq_rqt ALTER COLUMN rqt_user_id TYPE varchar(100);

CREATE TABLE tb_us_co_mail_domain (
    co_id varchar(20) NOT NULL,
    mail_domain_nm varchar(100) NOT NULL,
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12) NOT NULL,
    CONSTRAINT pk_us_co_mail_domain PRIMARY KEY (co_id, mail_domain_nm)
);
ALTER TABLE tb_us_co_mail_domain ADD CONSTRAINT fk_us_co_mail_domain_co_id FOREIGN KEY (co_id) REFERENCES tb_us_co (co_id);
ALTER TABLE tb_us_co_mail_domain ADD CONSTRAINT fk_us_co_mail_domain_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
COMMENT ON COLUMN tb_us_co_mail_domain.co_id IS '회사ID';
COMMENT ON COLUMN tb_us_co_mail_domain.mail_domain_nm IS '메일도메인명';
COMMENT ON COLUMN tb_us_co_mail_domain.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_us_co_mail_domain.reg_user_no IS '등록사용자번호';
COMMENT ON TABLE tb_us_co_mail_domain IS '회사메일도메인';

COMMIT;
