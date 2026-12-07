-- DA-DIC 변경 스크립트 (PostgreSQL), 2026-12-07 (3)
-- 기존 dadic에 한 번 실행한다. 새로 만드는 DB는 01에 이미 반영돼 있어 실행하지 않는다.
-- 내용: 인덱스(tb_sc_idx), 인덱스컬럼(tb_sc_idx_column) 추가. 설계는 05-인덱스설계.md
\set ON_ERROR_STOP on
SET client_encoding = 'UTF8';
BEGIN;

CREATE SEQUENCE sq_sc_idx AS bigint MAXVALUE 999999999999;
CREATE TABLE tb_sc_idx (
    idx_no numeric(12) DEFAULT nextval('sq_sc_idx') NOT NULL,
    tbl_no numeric(12) NOT NULL,
    idx_eng_nm varchar(128) NOT NULL,
    uniq_yn varchar(1) NOT NULL CHECK (uniq_yn IN ('Y','N')),
    idx_desc varchar(4000),
    del_yn varchar(1) NOT NULL CHECK (del_yn IN ('Y','N')),
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12) NOT NULL,
    mod_dttm timestamp(6),
    mod_user_no numeric(12),
    CONSTRAINT pk_sc_idx PRIMARY KEY (idx_no)
);
CREATE TABLE tb_sc_idx_column (
    idx_no numeric(12) NOT NULL,
    idx_column_seqno numeric(3) NOT NULL,
    column_no numeric(12) NOT NULL,
    sort_drct_cd varchar(4) DEFAULT 'ASC' NOT NULL CHECK (sort_drct_cd IN ('ASC','DESC')),
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12) NOT NULL,
    mod_dttm timestamp(6),
    mod_user_no numeric(12),
    CONSTRAINT pk_sc_idx_column PRIMARY KEY (idx_no, idx_column_seqno)
);
ALTER SEQUENCE sq_sc_idx OWNED BY tb_sc_idx.idx_no;
ALTER TABLE tb_sc_idx ADD CONSTRAINT fk_sc_idx_tbl_no FOREIGN KEY (tbl_no) REFERENCES tb_sc_tbl (tbl_no);
ALTER TABLE tb_sc_idx ADD CONSTRAINT fk_sc_idx_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_idx ADD CONSTRAINT fk_sc_idx_mod_user_no FOREIGN KEY (mod_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_idx_column ADD CONSTRAINT fk_sc_idx_column_idx_no FOREIGN KEY (idx_no) REFERENCES tb_sc_idx (idx_no);
ALTER TABLE tb_sc_idx_column ADD CONSTRAINT fk_sc_idx_column_column_no FOREIGN KEY (column_no) REFERENCES tb_sc_column (column_no);
ALTER TABLE tb_sc_idx_column ADD CONSTRAINT fk_sc_idx_column_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_idx_column ADD CONSTRAINT fk_sc_idx_column_mod_user_no FOREIGN KEY (mod_user_no) REFERENCES tb_us_user (user_no);
CREATE UNIQUE INDEX ux_sc_idx_eng ON tb_sc_idx (tbl_no, upper(idx_eng_nm)) WHERE del_yn = 'N';
CREATE UNIQUE INDEX ux_sc_idx_column_col ON tb_sc_idx_column (idx_no, column_no);
CREATE INDEX ix_sc_idx_column_column_no ON tb_sc_idx_column (column_no);

COMMENT ON TABLE tb_sc_idx IS '인덱스';
COMMENT ON COLUMN tb_sc_idx.idx_no IS '인덱스번호';
COMMENT ON COLUMN tb_sc_idx.tbl_no IS '테이블번호';
COMMENT ON COLUMN tb_sc_idx.idx_eng_nm IS '인덱스영문명';
COMMENT ON COLUMN tb_sc_idx.uniq_yn IS '유일여부';
COMMENT ON COLUMN tb_sc_idx.idx_desc IS '인덱스설명';
COMMENT ON COLUMN tb_sc_idx.del_yn IS '삭제여부';
COMMENT ON COLUMN tb_sc_idx.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_sc_idx.reg_user_no IS '등록자번호';
COMMENT ON COLUMN tb_sc_idx.mod_dttm IS '수정일시';
COMMENT ON COLUMN tb_sc_idx.mod_user_no IS '수정자번호';
COMMENT ON TABLE tb_sc_idx_column IS '인덱스컬럼';
COMMENT ON COLUMN tb_sc_idx_column.idx_no IS '인덱스번호';
COMMENT ON COLUMN tb_sc_idx_column.idx_column_seqno IS '인덱스컬럼순번';
COMMENT ON COLUMN tb_sc_idx_column.column_no IS '컬럼번호';
COMMENT ON COLUMN tb_sc_idx_column.sort_drct_cd IS '정렬방향코드';
COMMENT ON COLUMN tb_sc_idx_column.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_sc_idx_column.reg_user_no IS '등록자번호';
COMMENT ON COLUMN tb_sc_idx_column.mod_dttm IS '수정일시';
COMMENT ON COLUMN tb_sc_idx_column.mod_user_no IS '수정자번호';

COMMIT;
