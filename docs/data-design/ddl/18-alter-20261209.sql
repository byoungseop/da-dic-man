-- DA-DIC 변경 스크립트 (PostgreSQL), 2026-12-09
-- 17을 적용한 뒤 기존 dadic에 한 번 실행한다. 새로 만드는 DB는 02에 코드가 반영돼 있어 코드 추가는 필요 없고, 백필 대상도 없다.
-- 내용: 표준상태코드에 WAIT(승인대기) 추가, 승인 대기 중인 단어 등록 신청을 단어 테이블의 WAIT 행으로 옮긴다
--       (신청이 만든 단어 행의 번호를 tb_rq_word_rqt.word_no에 채운다)
-- 같은 이름의 단어가 이미 사용 중이거나 신청자가 없는 신청은 옮기지 않는다. 그 신청은 승인하면 기존 방식으로 처리된다.
\set ON_ERROR_STOP on
SET client_encoding = 'UTF8';
BEGIN;

INSERT INTO tb_cm_comm_cd (cd_grp_id, cd_val, cd_nm, higher_cd_grp_id, higher_cd_val, sort_seqno, use_yn) VALUES
    ('STD_STAT_CD', 'WAIT', '승인대기', NULL, NULL, 4, 'Y')
ON CONFLICT DO NOTHING;

DO $$
DECLARE
    pending record;
    new_no numeric;
BEGIN
    FOR pending IN
        SELECT r.rqt_no, r.co_id, r.rqt_user_no, r.rqt_dttm,
               w.word_kornm, w.eng_abbr_nm, w.eng_full_nm, w.clswd_yn, w.domain_clasf_cd, w.defin_cnts
          FROM tb_rq_rqt r
          JOIN tb_rq_word_rqt w ON w.rqt_no = r.rqt_no
         WHERE r.rqt_kind_cd = 'WORD'
           AND r.rqt_sp_cd <> 'CHANGE'
           AND r.rqt_stat_cd = 'WAIT'
           AND w.word_no IS NULL
           AND r.rqt_user_no IS NOT NULL
           AND NOT EXISTS (SELECT 1 FROM tb_st_word s
                            WHERE s.co_id = r.co_id AND s.word_kornm = w.word_kornm AND s.std_stat_cd <> 'DISCARDED')
         ORDER BY r.rqt_no
    LOOP
        INSERT INTO tb_st_word (co_id, word_kornm, eng_abbr_nm, eng_full_nm, clswd_yn, domain_clasf_cd, defin_cnts,
                                frst_seqno, std_stat_cd, reg_dttm, reg_user_no)
        VALUES (pending.co_id, pending.word_kornm, pending.eng_abbr_nm, pending.eng_full_nm, pending.clswd_yn,
                pending.domain_clasf_cd, pending.defin_cnts, 0, 'WAIT', pending.rqt_dttm, pending.rqt_user_no)
        RETURNING word_no INTO new_no;
        UPDATE tb_rq_word_rqt SET word_no = new_no WHERE rqt_no = pending.rqt_no;
        INSERT INTO tb_st_word_fbword (word_no, fbword_nm)
        SELECT new_no, f.fbword_nm FROM tb_rq_word_rqt_fbword f WHERE f.rqt_no = pending.rqt_no;
    END LOOP;
END $$;

COMMIT;
