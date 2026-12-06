-- DA-DIC 변경 스크립트 (PostgreSQL), 2026-12-06
-- 기존 dadic에 한 번 실행한다. 새로 만드는 DB는 01·02에 이미 반영돼 있어 실행하지 않는다.
-- 내용: 엑셀 업로드 이력(tb_ad_xls_upld)과 오류 내역(tb_ad_xls_err) 추가, 공통코드 XLS_TRGT_SP_CD·XLS_RSLT_CD 추가
\set ON_ERROR_STOP on
SET client_encoding = 'UTF8';
BEGIN;

CREATE SEQUENCE sq_ad_xls_upld AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_ad_xls_err AS bigint MAXVALUE 999999999999;

CREATE TABLE tb_ad_xls_upld (
    upld_no numeric(12) DEFAULT nextval('sq_ad_xls_upld') NOT NULL,
    co_id varchar(20) NOT NULL,
    trgt_sp_cd varchar(20) NOT NULL,
    file_nm varchar(255) NOT NULL,
    err_tmpsv_yn varchar(1) NOT NULL CHECK (err_tmpsv_yn IN ('Y','N')),
    tot_cnt numeric(6) DEFAULT 0 NOT NULL,
    reg_cnt numeric(6) DEFAULT 0 NOT NULL,
    chg_cnt numeric(6) DEFAULT 0 NOT NULL,
    skip_cnt numeric(6) DEFAULT 0 NOT NULL,
    tmpsv_cnt numeric(6) DEFAULT 0 NOT NULL,
    excl_cnt numeric(6) DEFAULT 0 NOT NULL,
    file_rej_cnts varchar(4000),
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12) NOT NULL,
    CONSTRAINT pk_ad_xls_upld PRIMARY KEY (upld_no)
);
CREATE TABLE tb_ad_xls_err (
    err_no numeric(12) DEFAULT nextval('sq_ad_xls_err') NOT NULL,
    upld_no numeric(12) NOT NULL,
    row_no numeric(6) NOT NULL,
    work_sp_nm varchar(50),
    rslt_cd varchar(20) NOT NULL,
    rvw_cnts varchar(4000) NOT NULL,
    row_json jsonb NOT NULL,
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12) NOT NULL,
    CONSTRAINT pk_ad_xls_err PRIMARY KEY (err_no)
);

ALTER SEQUENCE sq_ad_xls_upld OWNED BY tb_ad_xls_upld.upld_no;
ALTER SEQUENCE sq_ad_xls_err OWNED BY tb_ad_xls_err.err_no;
ALTER TABLE tb_ad_xls_upld ADD CONSTRAINT fk_ad_xls_upld_co_id FOREIGN KEY (co_id) REFERENCES tb_us_co (co_id);
ALTER TABLE tb_ad_xls_upld ADD CONSTRAINT fk_ad_xls_upld_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_ad_xls_err ADD CONSTRAINT fk_ad_xls_err_upld_no FOREIGN KEY (upld_no) REFERENCES tb_ad_xls_upld (upld_no);
ALTER TABLE tb_ad_xls_err ADD CONSTRAINT fk_ad_xls_err_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
CREATE INDEX ix_ad_xls_upld_co_id_reg_dttm ON tb_ad_xls_upld (co_id, reg_dttm);
CREATE INDEX ix_ad_xls_err_upld_no ON tb_ad_xls_err (upld_no);

COMMENT ON TABLE tb_ad_xls_upld IS '엑셀 업로드 이력';
COMMENT ON TABLE tb_ad_xls_err IS '엑셀 오류 내역';
COMMENT ON COLUMN tb_ad_xls_upld.upld_no IS '업로드번호';
COMMENT ON COLUMN tb_ad_xls_upld.co_id IS '회사ID';
COMMENT ON COLUMN tb_ad_xls_upld.trgt_sp_cd IS '대상구분코드';
COMMENT ON COLUMN tb_ad_xls_upld.file_nm IS '파일명';
COMMENT ON COLUMN tb_ad_xls_upld.err_tmpsv_yn IS '오류항목임시저장여부';
COMMENT ON COLUMN tb_ad_xls_upld.tot_cnt IS '전체건수';
COMMENT ON COLUMN tb_ad_xls_upld.reg_cnt IS '등록건수';
COMMENT ON COLUMN tb_ad_xls_upld.chg_cnt IS '수정건수';
COMMENT ON COLUMN tb_ad_xls_upld.skip_cnt IS '건너뜀건수';
COMMENT ON COLUMN tb_ad_xls_upld.tmpsv_cnt IS '임시저장건수';
COMMENT ON COLUMN tb_ad_xls_upld.excl_cnt IS '제외건수';
COMMENT ON COLUMN tb_ad_xls_upld.file_rej_cnts IS '파일거부사유';
COMMENT ON COLUMN tb_ad_xls_upld.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_ad_xls_upld.reg_user_no IS '등록자번호';
COMMENT ON COLUMN tb_ad_xls_err.err_no IS '오류번호';
COMMENT ON COLUMN tb_ad_xls_err.upld_no IS '업로드번호';
COMMENT ON COLUMN tb_ad_xls_err.row_no IS '엑셀행번호';
COMMENT ON COLUMN tb_ad_xls_err.work_sp_nm IS '작업구분명';
COMMENT ON COLUMN tb_ad_xls_err.rslt_cd IS '등록결과코드';
COMMENT ON COLUMN tb_ad_xls_err.rvw_cnts IS '검토내용';
COMMENT ON COLUMN tb_ad_xls_err.row_json IS '원본행';
COMMENT ON COLUMN tb_ad_xls_err.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_ad_xls_err.reg_user_no IS '등록자번호';

INSERT INTO tb_cm_comm_cd_grp (cd_grp_id, cd_grp_nm) VALUES
    ('XLS_TRGT_SP_CD', '엑셀대상구분코드'),
    ('XLS_RSLT_CD', '엑셀등록결과코드')
ON CONFLICT DO NOTHING;
INSERT INTO tb_cm_comm_cd (cd_grp_id, cd_val, cd_nm, higher_cd_grp_id, higher_cd_val, sort_seqno, use_yn) VALUES
    ('XLS_TRGT_SP_CD', 'WORD', '단어', NULL, NULL, 1, 'Y'),
    ('XLS_TRGT_SP_CD', 'DOMAIN', '도메인', NULL, NULL, 2, 'Y'),
    ('XLS_TRGT_SP_CD', 'TERM', '용어', NULL, NULL, 3, 'Y'),
    ('XLS_TRGT_SP_CD', 'TABLE', '테이블', NULL, NULL, 4, 'Y'),
    ('XLS_RSLT_CD', 'TEMP_SAVED', '임시저장', NULL, NULL, 1, 'Y'),
    ('XLS_RSLT_CD', 'EXCLUDED', '제외', NULL, NULL, 2, 'Y'),
    ('XLS_RSLT_CD', 'SKIPPED', '건너뜀', NULL, NULL, 3, 'Y')
ON CONFLICT DO NOTHING;

COMMIT;
