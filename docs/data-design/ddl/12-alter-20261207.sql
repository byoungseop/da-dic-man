-- DA-DIC 변경 스크립트 (PostgreSQL), 2026-12-07 (4)
-- 11을 적용한 뒤 기존 dadic에 한 번 실행한다. 새로 만드는 DB는 01에 이미 반영돼 있어 실행하지 않는다.
-- 내용: 외래키(tb_sc_fk), 외래키컬럼(tb_sc_fk_column) 추가. 설계는 05-인덱스설계.md
\set ON_ERROR_STOP on
SET client_encoding = 'UTF8';
BEGIN;

CREATE SEQUENCE sq_sc_fk AS bigint MAXVALUE 999999999999;
CREATE TABLE tb_sc_fk (
    fk_no numeric(12) DEFAULT nextval('sq_sc_fk') NOT NULL,
    tbl_no numeric(12) NOT NULL,
    ref_tbl_no numeric(12) NOT NULL,
    fk_eng_nm varchar(128) NOT NULL,
    del_rule_cd varchar(20) DEFAULT 'NO_ACTION' NOT NULL CHECK (del_rule_cd IN ('NO_ACTION','CASCADE','SET_NULL')),
    fk_desc varchar(4000),
    del_yn varchar(1) NOT NULL CHECK (del_yn IN ('Y','N')),
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12) NOT NULL,
    mod_dttm timestamp(6),
    mod_user_no numeric(12),
    CONSTRAINT pk_sc_fk PRIMARY KEY (fk_no)
);
CREATE TABLE tb_sc_fk_column (
    fk_no numeric(12) NOT NULL,
    fk_column_seqno numeric(3) NOT NULL,
    column_no numeric(12) NOT NULL,
    ref_column_no numeric(12) NOT NULL,
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12) NOT NULL,
    mod_dttm timestamp(6),
    mod_user_no numeric(12),
    CONSTRAINT pk_sc_fk_column PRIMARY KEY (fk_no, fk_column_seqno)
);
ALTER SEQUENCE sq_sc_fk OWNED BY tb_sc_fk.fk_no;
ALTER TABLE tb_sc_fk ADD CONSTRAINT fk_sc_fk_tbl_no FOREIGN KEY (tbl_no) REFERENCES tb_sc_tbl (tbl_no);
ALTER TABLE tb_sc_fk ADD CONSTRAINT fk_sc_fk_ref_tbl_no FOREIGN KEY (ref_tbl_no) REFERENCES tb_sc_tbl (tbl_no);
ALTER TABLE tb_sc_fk ADD CONSTRAINT fk_sc_fk_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_fk ADD CONSTRAINT fk_sc_fk_mod_user_no FOREIGN KEY (mod_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_fk_column ADD CONSTRAINT fk_sc_fk_column_fk_no FOREIGN KEY (fk_no) REFERENCES tb_sc_fk (fk_no);
ALTER TABLE tb_sc_fk_column ADD CONSTRAINT fk_sc_fk_column_column_no FOREIGN KEY (column_no) REFERENCES tb_sc_column (column_no);
ALTER TABLE tb_sc_fk_column ADD CONSTRAINT fk_sc_fk_column_ref_column_no FOREIGN KEY (ref_column_no) REFERENCES tb_sc_column (column_no);
ALTER TABLE tb_sc_fk_column ADD CONSTRAINT fk_sc_fk_column_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_fk_column ADD CONSTRAINT fk_sc_fk_column_mod_user_no FOREIGN KEY (mod_user_no) REFERENCES tb_us_user (user_no);
CREATE UNIQUE INDEX ux_sc_fk_eng ON tb_sc_fk (tbl_no, upper(fk_eng_nm)) WHERE del_yn = 'N';
CREATE INDEX ix_sc_fk_ref_tbl_no ON tb_sc_fk (ref_tbl_no);
CREATE UNIQUE INDEX ux_sc_fk_column_col ON tb_sc_fk_column (fk_no, column_no);
CREATE UNIQUE INDEX ux_sc_fk_column_ref ON tb_sc_fk_column (fk_no, ref_column_no);
CREATE INDEX ix_sc_fk_column_column_no ON tb_sc_fk_column (column_no);
CREATE INDEX ix_sc_fk_column_ref_column_no ON tb_sc_fk_column (ref_column_no);

COMMENT ON TABLE tb_sc_fk IS '외래키';
COMMENT ON COLUMN tb_sc_fk.fk_no IS '외래키번호';
COMMENT ON COLUMN tb_sc_fk.tbl_no IS '테이블번호';
COMMENT ON COLUMN tb_sc_fk.ref_tbl_no IS '참조테이블번호';
COMMENT ON COLUMN tb_sc_fk.fk_eng_nm IS '외래키영문명';
COMMENT ON COLUMN tb_sc_fk.del_rule_cd IS '삭제규칙코드';
COMMENT ON COLUMN tb_sc_fk.fk_desc IS '외래키설명';
COMMENT ON COLUMN tb_sc_fk.del_yn IS '삭제여부';
COMMENT ON COLUMN tb_sc_fk.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_sc_fk.reg_user_no IS '등록자번호';
COMMENT ON COLUMN tb_sc_fk.mod_dttm IS '수정일시';
COMMENT ON COLUMN tb_sc_fk.mod_user_no IS '수정자번호';
COMMENT ON TABLE tb_sc_fk_column IS '외래키컬럼';
COMMENT ON COLUMN tb_sc_fk_column.fk_no IS '외래키번호';
COMMENT ON COLUMN tb_sc_fk_column.fk_column_seqno IS '외래키컬럼순번';
COMMENT ON COLUMN tb_sc_fk_column.column_no IS '컬럼번호';
COMMENT ON COLUMN tb_sc_fk_column.ref_column_no IS '참조컬럼번호';
COMMENT ON COLUMN tb_sc_fk_column.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_sc_fk_column.reg_user_no IS '등록자번호';
COMMENT ON COLUMN tb_sc_fk_column.mod_dttm IS '수정일시';
COMMENT ON COLUMN tb_sc_fk_column.mod_user_no IS '수정자번호';

COMMIT;
