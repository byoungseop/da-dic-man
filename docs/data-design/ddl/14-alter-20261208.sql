-- 2026-12-08 외래키의 제약생성여부 제거. 13-alter-20261207.sql을 실행한 뒤에 실행한다.
ALTER TABLE tb_sc_fk DROP COLUMN cnstr_crt_yn;
