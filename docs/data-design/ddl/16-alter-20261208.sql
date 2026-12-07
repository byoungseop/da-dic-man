-- DA-DIC 변경 스크립트 (PostgreSQL), 2026-12-08
-- 15를 적용한 뒤 기존 dadic에 한 번 실행한다. 새로 만드는 DB는 01·02에 이미 반영돼 있어 실행하지 않는다.
-- 내용: 업무용어(tb_st_bis_trm) 추가, 사전 > 업무용어 메뉴 추가, 통합검색 메뉴를 메인으로 이동, 대상구분 코드 BIS_TERM 추가
\set ON_ERROR_STOP on
SET client_encoding = 'UTF8';
BEGIN;

CREATE SEQUENCE sq_st_bis_trm AS bigint MAXVALUE 999999999999;
CREATE TABLE tb_st_bis_trm (
    bis_trm_no numeric(12) DEFAULT nextval('sq_st_bis_trm') NOT NULL,
    co_id varchar(20) NOT NULL,
    bis_trm_nm varchar(100) NOT NULL,
    eng_full_nm varchar(200),
    alias_nm varchar(500),
    use_yn varchar(1) NOT NULL CHECK (use_yn IN ('Y','N')),
    defin_cnts varchar(4000),
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12) NOT NULL,
    mod_dttm timestamp(6),
    mod_user_no numeric(12),
    CONSTRAINT pk_st_bis_trm PRIMARY KEY (bis_trm_no)
);
ALTER SEQUENCE sq_st_bis_trm OWNED BY tb_st_bis_trm.bis_trm_no;
ALTER TABLE tb_st_bis_trm ADD CONSTRAINT fk_st_bis_trm_co_id FOREIGN KEY (co_id) REFERENCES tb_us_co (co_id);
ALTER TABLE tb_st_bis_trm ADD CONSTRAINT fk_st_bis_trm_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_st_bis_trm ADD CONSTRAINT fk_st_bis_trm_mod_user_no FOREIGN KEY (mod_user_no) REFERENCES tb_us_user (user_no);
CREATE UNIQUE INDEX ux_st_bis_trm_nm ON tb_st_bis_trm (co_id, upper(bis_trm_nm));
COMMENT ON COLUMN tb_st_bis_trm.bis_trm_no IS '업무용어번호';
COMMENT ON COLUMN tb_st_bis_trm.co_id IS '회사ID';
COMMENT ON COLUMN tb_st_bis_trm.bis_trm_nm IS '업무용어명';
COMMENT ON COLUMN tb_st_bis_trm.eng_full_nm IS '영문정식명';
COMMENT ON COLUMN tb_st_bis_trm.alias_nm IS '별칭';
COMMENT ON COLUMN tb_st_bis_trm.use_yn IS '사용여부';
COMMENT ON COLUMN tb_st_bis_trm.defin_cnts IS '정의내용';
COMMENT ON COLUMN tb_st_bis_trm.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_st_bis_trm.reg_user_no IS '등록사용자번호';
COMMENT ON COLUMN tb_st_bis_trm.mod_dttm IS '수정일시';
COMMENT ON COLUMN tb_st_bis_trm.mod_user_no IS '수정사용자번호';
COMMENT ON TABLE tb_st_bis_trm IS '업무용어';

UPDATE tb_cm_menu SET higher_menu_no = (SELECT menu_no FROM tb_cm_menu WHERE pgm_cnstn_nm = 'MAIN'), sort_seqno = 2
 WHERE pgm_cnstn_nm = 'SEARCH';

INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES ((SELECT menu_no FROM tb_cm_menu WHERE pgm_cnstn_nm = 'DICT'), '업무용어', '/bis-terms', 'BIS_TERM', 6) ON CONFLICT DO NOTHING;

INSERT INTO tb_cm_menu_role (menu_no, role_cd)
SELECT m.menu_no, r.role_cd FROM tb_cm_menu m, (VALUES ('USER'), ('APPROVER'), ('ADMIN')) AS r (role_cd)
 WHERE m.pgm_cnstn_nm = 'BIS_TERM'
ON CONFLICT DO NOTHING;

INSERT INTO tb_cm_comm_cd (cd_grp_id, cd_val, cd_nm, higher_cd_grp_id, higher_cd_val, sort_seqno, use_yn) VALUES
    ('XLS_TRGT_SP_CD', 'BIS_TERM', '업무용어', NULL, NULL, 7, 'Y')
ON CONFLICT DO NOTHING;

COMMIT;
