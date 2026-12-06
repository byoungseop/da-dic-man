-- DA-DIC 변경 스크립트 (PostgreSQL), 2026-12-06 (3)
-- 기존 dadic에 한 번 실행한다. 새로 만드는 DB는 01·02에 이미 반영돼 있어 실행하지 않는다.
-- 내용: 코드 유효값(tb_st_cd_valid_val)에 약어코드명, 영문코드명, 정렬순서, 정의내용, 상위 코드 컬럼 추가,
--       사전 > 유효값 메뉴와 메뉴 롤 추가, 엑셀 대상구분 코드 CODE 추가
\set ON_ERROR_STOP on
SET client_encoding = 'UTF8';
BEGIN;

ALTER TABLE tb_st_cd_valid_val ADD COLUMN abbr_cd_nm varchar(50);
ALTER TABLE tb_st_cd_valid_val ADD COLUMN eng_cd_nm varchar(100);
ALTER TABLE tb_st_cd_valid_val ADD COLUMN sort_seqno numeric(5);
ALTER TABLE tb_st_cd_valid_val ADD COLUMN defin_cnts varchar(4000);
ALTER TABLE tb_st_cd_valid_val ADD COLUMN higher_domain_no numeric(12);
ALTER TABLE tb_st_cd_valid_val ADD COLUMN higher_cd_val varchar(20);

ALTER TABLE tb_st_cd_valid_val ADD CONSTRAINT fk_st_cd_valid_val_higher FOREIGN KEY (higher_domain_no, higher_cd_val) REFERENCES tb_st_cd_valid_val (domain_no, cd_val);
ALTER TABLE tb_st_cd_valid_val ADD CONSTRAINT ck_st_cd_valid_val_higher CHECK ((higher_domain_no IS NULL) = (higher_cd_val IS NULL) AND (higher_domain_no IS NULL OR higher_domain_no <> domain_no));

COMMENT ON COLUMN tb_st_cd_valid_val.abbr_cd_nm IS '약어코드명';
COMMENT ON COLUMN tb_st_cd_valid_val.eng_cd_nm IS '영문코드명';
COMMENT ON COLUMN tb_st_cd_valid_val.sort_seqno IS '정렬순서';
COMMENT ON COLUMN tb_st_cd_valid_val.defin_cnts IS '정의내용';
COMMENT ON COLUMN tb_st_cd_valid_val.higher_domain_no IS '상위도메인번호';
COMMENT ON COLUMN tb_st_cd_valid_val.higher_cd_val IS '상위코드값';

INSERT INTO tb_cm_menu (higher_menu_no, menu_nm, menu_path, pgm_cnstn_nm, sort_seqno) VALUES ((SELECT menu_no FROM tb_cm_menu WHERE pgm_cnstn_nm = 'DICT'), '유효값', '/code-values', 'CODE_VALUE', 5) ON CONFLICT DO NOTHING;

INSERT INTO tb_cm_menu_role (menu_no, role_cd)
SELECT m.menu_no, r.role_cd FROM tb_cm_menu m, (VALUES ('USER'), ('APPROVER'), ('ADMIN')) AS r (role_cd)
 WHERE m.pgm_cnstn_nm = 'CODE_VALUE'
ON CONFLICT DO NOTHING;

INSERT INTO tb_cm_comm_cd (cd_grp_id, cd_val, cd_nm, higher_cd_grp_id, higher_cd_val, sort_seqno, use_yn) VALUES
    ('XLS_TRGT_SP_CD', 'CODE', '유효값', NULL, NULL, 5, 'Y')
ON CONFLICT DO NOTHING;

COMMIT;
