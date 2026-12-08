-- DA-DIC 변경 스크립트 (PostgreSQL), 2026-12-08
-- 16을 적용한 뒤 기존 dadic에 한 번 실행한다. 새로 만드는 DB는 01에 이미 반영돼 있어 실행하지 않는다.
-- 내용: 조회 인덱스 8개 추가(금칙어, 변경 이력의 신청번호, 단어·도메인·용어 신청의 이름과 대상 번호)
\set ON_ERROR_STOP on
SET client_encoding = 'UTF8';
BEGIN;

CREATE INDEX ix_st_word_fbword_fbword_nm ON tb_st_word_fbword (fbword_nm);
CREATE INDEX ix_st_std_chg_hist_rqt_no ON tb_st_std_chg_hist (rqt_no);
CREATE INDEX ix_rq_word_rqt_word_kornm ON tb_rq_word_rqt (word_kornm);
CREATE INDEX ix_rq_word_rqt_word_no ON tb_rq_word_rqt (word_no);
CREATE INDEX ix_rq_domain_rqt_domain_nm ON tb_rq_domain_rqt (domain_nm);
CREATE INDEX ix_rq_domain_rqt_domain_no ON tb_rq_domain_rqt (domain_no);
CREATE INDEX ix_rq_trm_rqt_trm_nm ON tb_rq_trm_rqt (trm_nm);
CREATE INDEX ix_rq_trm_rqt_trm_no ON tb_rq_trm_rqt (trm_no);

COMMIT;
