-- DA-DIC 변경 스크립트 (PostgreSQL), 2026-12-09
-- 18을 적용한 뒤 기존 dadic에 한 번 실행한다. 새로 만드는 DB는 백필 대상이 없어 실행하지 않아도 된다.
-- 내용: 승인 대기 중인 도메인 등록 신청을 도메인 테이블의 WAIT 행으로 옮긴다
--       (신청이 만든 도메인 행의 번호를 tb_rq_domain_rqt.domain_no에 채우고, 신청한 코드값을 유효값 테이블에 넣는다)
-- 용어 신청에 함께 담긴 새 도메인(용어 신청 승인 때 만들어짐)은 옮기지 않는다.
-- 같은 이름의 도메인이 이미 사용 중이거나 신청자가 없는 신청은 옮기지 않는다. 그 신청은 승인하면 기존 방식으로 처리된다.
\set ON_ERROR_STOP on
SET client_encoding = 'UTF8';
BEGIN;

DO $$
DECLARE
    pending record;
    new_no numeric;
BEGIN
    FOR pending IN
        SELECT r.rqt_no, r.co_id, r.rqt_user_no, r.rqt_dttm,
               d.domain_nm, d.domain_grp_cd, d.domain_clasf_cd, d.data_type_cd, d.domain_lenth, d.domain_scale,
               d.store_fmt_cnts, d.expr_fmt_cnts, d.unit_nm, d.alow_val_cnts, d.defin_cnts, d.cd_mgnt_type_cd
          FROM tb_rq_rqt r
          JOIN tb_rq_domain_rqt d ON d.rqt_no = r.rqt_no
         WHERE r.rqt_kind_cd = 'DOMAIN'
           AND r.rqt_sp_cd <> 'CHANGE'
           AND r.rqt_stat_cd = 'WAIT'
           AND d.domain_no IS NULL
           AND r.rqt_user_no IS NOT NULL
           AND NOT EXISTS (SELECT 1 FROM tb_st_domain s
                            WHERE s.co_id = r.co_id AND s.domain_nm = d.domain_nm AND s.std_stat_cd <> 'DISCARDED')
         ORDER BY r.rqt_no
    LOOP
        INSERT INTO tb_st_domain (co_id, domain_nm, domain_grp_cd, domain_clasf_cd, data_type_cd, domain_lenth,
                                  domain_scale, store_fmt_cnts, expr_fmt_cnts, unit_nm, alow_val_cnts, defin_cnts,
                                  cd_mgnt_type_cd, std_stat_cd, reg_dttm, reg_user_no)
        VALUES (pending.co_id, pending.domain_nm, pending.domain_grp_cd, pending.domain_clasf_cd, pending.data_type_cd,
                pending.domain_lenth, pending.domain_scale, pending.store_fmt_cnts, pending.expr_fmt_cnts,
                pending.unit_nm, pending.alow_val_cnts, pending.defin_cnts, pending.cd_mgnt_type_cd, 'WAIT',
                pending.rqt_dttm, pending.rqt_user_no)
        RETURNING domain_no INTO new_no;
        UPDATE tb_rq_domain_rqt SET domain_no = new_no WHERE rqt_no = pending.rqt_no;
        INSERT INTO tb_st_cd_valid_val (domain_no, cd_val, cd_nm, use_yn, reg_dttm, reg_user_no)
        SELECT new_no, v.cd_val, v.cd_nm, v.use_yn, pending.rqt_dttm, pending.rqt_user_no
          FROM tb_rq_cd_val_rqt v WHERE v.rqt_no = pending.rqt_no;
    END LOOP;
END $$;

COMMIT;
