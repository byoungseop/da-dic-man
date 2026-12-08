-- DA-DIC 테이블 생성 스크립트 (PostgreSQL)
-- 기준: 02-논리모델_v1.3.md, 1th-request-data-dictionary.md
-- 빈 데이터베이스(dadic)에서 한 번 실행한다. DROP 문은 없다.
\set ON_ERROR_STOP on
SET client_encoding = 'UTF8';
BEGIN;

-- 번호 채번
CREATE SEQUENCE sq_us_sbj_sys AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_us_user AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_us_belon AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_us_belon_chg_hist AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_us_user_proc_hist AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_cm_menu AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_st_word AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_st_domain AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_st_trm AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_st_bis_trm AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_st_std_chg_hist AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_rq_rqt AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_sc_tbl AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_sc_column AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_sc_idx AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_sc_fk AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_sc_temp_tbl AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_sc_temp_column AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_sc_wrk_user_chg_hist AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_sc_temp_tbl_proc_hist AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_sc_tbl_chg_log AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_sc_column_chg_log AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_ad_recm AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_ad_xls_upld AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_ad_file_dnld AS bigint MAXVALUE 999999999999;
CREATE SEQUENCE sq_ad_xls_err AS bigint MAXVALUE 999999999999;

-- ===== us: 사용자·조직 =====
CREATE TABLE tb_us_co (
    co_id varchar(20) NOT NULL,
    co_nm varchar(100) NOT NULL,
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12) NOT NULL,
    mod_dttm timestamp(6),
    mod_user_no numeric(12),
    CONSTRAINT pk_us_co PRIMARY KEY (co_id)
);
CREATE TABLE tb_us_sbj_sys (
    sys_no numeric(12) DEFAULT nextval('sq_us_sbj_sys') NOT NULL,
    co_id varchar(20) NOT NULL,
    sys_nm varchar(100) NOT NULL,
    dbms_cd varchar(20) NOT NULL,
    del_yn varchar(1) DEFAULT 'N' NOT NULL CHECK (del_yn IN ('Y','N')),
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12) NOT NULL,
    mod_dttm timestamp(6),
    mod_user_no numeric(12),
    CONSTRAINT pk_us_sbj_sys PRIMARY KEY (sys_no)
);
CREATE TABLE tb_us_user (
    user_no numeric(12) DEFAULT nextval('sq_us_user') NOT NULL,
    user_id varchar(100) NOT NULL,
    user_nm varchar(50) NOT NULL,
    passwd_hash_val varchar(200) NOT NULL,
    user_stat_cd varchar(20) NOT NULL,
    login_fail_num numeric(2) NOT NULL,
    lck_yn varchar(1) NOT NULL CHECK (lck_yn IN ('Y','N')),
    passwd_chg_need_yn varchar(1) NOT NULL CHECK (passwd_chg_need_yn IN ('Y','N')),
    last_login_dttm timestamp(6),
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12),
    mod_dttm timestamp(6),
    mod_user_no numeric(12),
    CONSTRAINT pk_us_user PRIMARY KEY (user_no)
);
CREATE TABLE tb_us_role (
    role_cd varchar(20) NOT NULL,
    role_nm varchar(50) NOT NULL,
    role_desc varchar(500),
    sort_seqno numeric(5) NOT NULL,
    CONSTRAINT pk_us_role PRIMARY KEY (role_cd)
);
CREATE TABLE tb_us_belon (
    belon_no numeric(12) DEFAULT nextval('sq_us_belon') NOT NULL,
    user_no numeric(12) NOT NULL,
    co_id varchar(20) NOT NULL,
    role_cd varchar(20) NOT NULL,
    begin_dt char(8) NOT NULL,
    end_dt char(8) NOT NULL,
    reles_yn varchar(1) NOT NULL CHECK (reles_yn IN ('Y','N')),
    reles_dttm timestamp(6),
    reles_user_no numeric(12),
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12) NOT NULL,
    mod_dttm timestamp(6),
    mod_user_no numeric(12),
    CONSTRAINT pk_us_belon PRIMARY KEY (belon_no)
);
CREATE TABLE tb_us_belon_chg_hist (
    hist_no numeric(12) DEFAULT nextval('sq_us_belon_chg_hist') NOT NULL,
    belon_no numeric(12) NOT NULL,
    user_no numeric(12) NOT NULL,
    co_id varchar(20) NOT NULL,
    role_cd varchar(20) NOT NULL,
    begin_dt char(8) NOT NULL,
    end_dt char(8) NOT NULL,
    reles_yn varchar(1) NOT NULL CHECK (reles_yn IN ('Y','N')),
    reles_dttm timestamp(6),
    reles_user_no numeric(12),
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12) NOT NULL,
    mod_dttm timestamp(6),
    mod_user_no numeric(12),
    rqt_no numeric(12),
    CONSTRAINT pk_us_belon_chg_hist PRIMARY KEY (hist_no)
);
CREATE TABLE tb_us_co_mail_domain (
    co_id varchar(20) NOT NULL,
    mail_domain_nm varchar(100) NOT NULL,
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12) NOT NULL,
    CONSTRAINT pk_us_co_mail_domain PRIMARY KEY (co_id, mail_domain_nm)
);
CREATE TABLE tb_us_user_proc_hist (
    hist_no numeric(12) DEFAULT nextval('sq_us_user_proc_hist') NOT NULL,
    user_no numeric(12) NOT NULL,
    proc_kind_cd varchar(20) NOT NULL,
    proc_user_no numeric(12),
    proc_dttm timestamp(6) NOT NULL,
    CONSTRAINT pk_us_user_proc_hist PRIMARY KEY (hist_no)
);

-- ===== cm: 공통 기준 =====
CREATE TABLE tb_cm_menu (
    menu_no numeric(12) DEFAULT nextval('sq_cm_menu') NOT NULL,
    higher_menu_no numeric(12),
    menu_nm varchar(100) NOT NULL,
    menu_path varchar(200),
    src_nm varchar(255),
    pgm_cnstn_nm varchar(100) NOT NULL,
    sort_seqno numeric(5) NOT NULL,
    CONSTRAINT pk_cm_menu PRIMARY KEY (menu_no)
);
CREATE TABLE tb_cm_menu_role (
    menu_no numeric(12) NOT NULL,
    role_cd varchar(20) NOT NULL,
    CONSTRAINT pk_cm_menu_role PRIMARY KEY (menu_no, role_cd)
);
CREATE TABLE tb_cm_comm_cd_grp (
    cd_grp_id varchar(50) NOT NULL,
    cd_grp_nm varchar(100) NOT NULL,
    cd_grp_desc varchar(500),
    CONSTRAINT pk_cm_comm_cd_grp PRIMARY KEY (cd_grp_id)
);
CREATE TABLE tb_cm_comm_cd (
    cd_grp_id varchar(50) NOT NULL,
    cd_val varchar(20) NOT NULL,
    cd_nm varchar(100) NOT NULL,
    higher_cd_grp_id varchar(50),
    higher_cd_val varchar(20),
    sort_seqno numeric(5) NOT NULL,
    use_yn varchar(1) NOT NULL CHECK (use_yn IN ('Y','N')),
    CONSTRAINT pk_cm_comm_cd PRIMARY KEY (cd_grp_id, cd_val)
);
CREATE TABLE tb_cm_dbms_type_mapng (
    data_type_cd varchar(20) NOT NULL,
    dbms_cd varchar(20) NOT NULL,
    dbms_type_cnts varchar(50) NOT NULL,
    CONSTRAINT pk_cm_dbms_type_mapng PRIMARY KEY (data_type_cd, dbms_cd)
);

-- ===== st: 표준 =====
CREATE TABLE tb_st_word (
    word_no numeric(12) DEFAULT nextval('sq_st_word') NOT NULL,
    co_id varchar(20) NOT NULL,
    word_kornm varchar(100) NOT NULL,
    eng_abbr_nm varchar(30) NOT NULL,
    eng_full_nm varchar(200),
    clswd_yn varchar(1) NOT NULL CHECK (clswd_yn IN ('Y','N')),
    domain_clasf_cd varchar(20),
    defin_cnts varchar(4000),
    frst_seqno numeric(5) NOT NULL,
    std_stat_cd varchar(20) NOT NULL,
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12) NOT NULL,
    mod_dttm timestamp(6),
    mod_user_no numeric(12),
    CONSTRAINT pk_st_word PRIMARY KEY (word_no)
);
CREATE TABLE tb_st_word_fbword (
    word_no numeric(12) NOT NULL,
    fbword_nm varchar(100) NOT NULL,
    CONSTRAINT pk_st_word_fbword PRIMARY KEY (word_no, fbword_nm)
);
CREATE TABLE tb_st_domain (
    domain_no numeric(12) DEFAULT nextval('sq_st_domain') NOT NULL,
    co_id varchar(20) NOT NULL,
    domain_nm varchar(100) NOT NULL,
    domain_grp_cd varchar(20) NOT NULL,
    domain_clasf_cd varchar(20) NOT NULL,
    data_type_cd varchar(20) NOT NULL,
    domain_lenth numeric(5),
    domain_scale numeric(5),
    store_fmt_cnts varchar(200),
    expr_fmt_cnts varchar(200),
    unit_nm varchar(100),
    alow_val_cnts varchar(200),
    defin_cnts varchar(4000),
    cd_mgnt_type_cd varchar(20),
    std_stat_cd varchar(20) NOT NULL,
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12) NOT NULL,
    mod_dttm timestamp(6),
    mod_user_no numeric(12),
    CONSTRAINT pk_st_domain PRIMARY KEY (domain_no)
);
CREATE TABLE tb_st_cd_valid_val (
    domain_no numeric(12) NOT NULL,
    cd_val varchar(20) NOT NULL,
    cd_nm varchar(100) NOT NULL,
    abbr_cd_nm varchar(50),
    eng_cd_nm varchar(100),
    sort_seqno numeric(5),
    defin_cnts varchar(4000),
    higher_domain_no numeric(12),
    higher_cd_val varchar(20),
    use_yn varchar(1) NOT NULL CHECK (use_yn IN ('Y','N')),
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12) NOT NULL,
    mod_dttm timestamp(6),
    mod_user_no numeric(12),
    CONSTRAINT pk_st_cd_valid_val PRIMARY KEY (domain_no, cd_val)
);
CREATE TABLE tb_st_trm (
    trm_no numeric(12) DEFAULT nextval('sq_st_trm') NOT NULL,
    co_id varchar(20) NOT NULL,
    trm_nm varchar(100) NOT NULL,
    trm_eng_nm varchar(200) NOT NULL,
    domain_no numeric(12) NOT NULL,
    defin_cnts varchar(4000),
    std_stat_cd varchar(20) NOT NULL,
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12) NOT NULL,
    mod_dttm timestamp(6),
    mod_user_no numeric(12),
    CONSTRAINT pk_st_trm PRIMARY KEY (trm_no)
);
CREATE TABLE tb_st_trm_compo_word (
    trm_no numeric(12) NOT NULL,
    compo_seqno numeric(5) NOT NULL,
    word_no numeric(12) NOT NULL,
    CONSTRAINT pk_st_trm_compo_word PRIMARY KEY (trm_no, compo_seqno)
);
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
CREATE TABLE tb_st_std_chg_hist (
    hist_no numeric(12) DEFAULT nextval('sq_st_std_chg_hist') NOT NULL,
    co_id varchar(20) NOT NULL,
    std_sbj_sp_cd varchar(20) NOT NULL,
    sbj_no numeric(12) NOT NULL,
    cd_val varchar(20),
    chg_itm_nm varchar(100) NOT NULL,
    chg_pre_cnts varchar(4000),
    chg_resn_cnts varchar(500),
    chg_user_no numeric(12) NOT NULL,
    chg_dttm timestamp(6) NOT NULL,
    rqt_no numeric(12),
    CONSTRAINT pk_st_std_chg_hist PRIMARY KEY (hist_no)
);

-- ===== rq: 신청·결재 =====
CREATE TABLE tb_rq_rqt (
    rqt_no numeric(12) DEFAULT nextval('sq_rq_rqt') NOT NULL,
    co_id varchar(20) NOT NULL,
    rqt_kind_cd varchar(20) NOT NULL,
    rqt_sp_cd varchar(20) NOT NULL,
    rqt_stat_cd varchar(20) NOT NULL,
    rqt_user_no numeric(12),
    rqt_user_id varchar(100) NOT NULL,
    rqt_user_nm varchar(50) NOT NULL,
    rqt_resn_cnts varchar(500),
    rqt_dttm timestamp(6) NOT NULL,
    proc_user_no numeric(12),
    proc_dttm timestamp(6),
    rfs_resn_cnts varchar(500),
    CONSTRAINT pk_rq_rqt PRIMARY KEY (rqt_no)
);
CREATE TABLE tb_rq_belon_rqt (
    rqt_no numeric(12) NOT NULL,
    belon_no numeric(12),
    role_cd varchar(20) NOT NULL,
    begin_dt char(8) NOT NULL,
    end_dt char(8) NOT NULL,
    give_role_cd varchar(20),
    give_begin_dt char(8),
    give_end_dt char(8),
    CONSTRAINT pk_rq_belon_rqt PRIMARY KEY (rqt_no)
);
CREATE TABLE tb_rq_word_rqt (
    rqt_no numeric(12) NOT NULL,
    word_no numeric(12),
    word_kornm varchar(100) NOT NULL,
    eng_abbr_nm varchar(30) NOT NULL,
    eng_full_nm varchar(200),
    clswd_yn varchar(1) NOT NULL CHECK (clswd_yn IN ('Y','N')),
    domain_clasf_cd varchar(20),
    defin_cnts varchar(4000),
    CONSTRAINT pk_rq_word_rqt PRIMARY KEY (rqt_no)
);
CREATE TABLE tb_rq_word_rqt_fbword (
    rqt_no numeric(12) NOT NULL,
    fbword_nm varchar(100) NOT NULL,
    CONSTRAINT pk_rq_word_rqt_fbword PRIMARY KEY (rqt_no, fbword_nm)
);
CREATE TABLE tb_rq_domain_rqt (
    rqt_no numeric(12) NOT NULL,
    domain_no numeric(12),
    domain_nm varchar(100) NOT NULL,
    domain_grp_cd varchar(20) NOT NULL,
    domain_clasf_cd varchar(20) NOT NULL,
    data_type_cd varchar(20) NOT NULL,
    domain_lenth numeric(5),
    domain_scale numeric(5),
    store_fmt_cnts varchar(200),
    expr_fmt_cnts varchar(200),
    unit_nm varchar(100),
    alow_val_cnts varchar(200),
    defin_cnts varchar(4000),
    cd_mgnt_type_cd varchar(20),
    CONSTRAINT pk_rq_domain_rqt PRIMARY KEY (rqt_no)
);
CREATE TABLE tb_rq_cd_val_rqt (
    rqt_no numeric(12) NOT NULL,
    cd_val varchar(20) NOT NULL,
    cd_nm varchar(100) NOT NULL,
    use_yn varchar(1) NOT NULL CHECK (use_yn IN ('Y','N')),
    CONSTRAINT pk_rq_cd_val_rqt PRIMARY KEY (rqt_no, cd_val)
);
CREATE TABLE tb_rq_trm_rqt (
    rqt_no numeric(12) NOT NULL,
    trm_no numeric(12),
    trm_nm varchar(100) NOT NULL,
    trm_eng_nm varchar(200) NOT NULL,
    domain_no numeric(12),
    defin_cnts varchar(4000),
    CONSTRAINT pk_rq_trm_rqt PRIMARY KEY (rqt_no)
);
CREATE TABLE tb_rq_trm_rqt_compo_word (
    rqt_no numeric(12) NOT NULL,
    compo_seqno numeric(5) NOT NULL,
    word_no numeric(12) NOT NULL,
    CONSTRAINT pk_rq_trm_rqt_compo_word PRIMARY KEY (rqt_no, compo_seqno)
);

-- ===== sc: 스키마(테이블 정의) =====
CREATE TABLE tb_sc_tbl (
    tbl_no numeric(12) DEFAULT nextval('sq_sc_tbl') NOT NULL,
    sys_no numeric(12) NOT NULL,
    tbl_nm varchar(100) NOT NULL,
    tbl_eng_nm varchar(128) NOT NULL,
    tbl_defin_cnts varchar(4000),
    del_yn varchar(1) NOT NULL CHECK (del_yn IN ('Y','N')),
    ver_no numeric(12) NOT NULL,
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12) NOT NULL,
    mod_dttm timestamp(6),
    mod_user_no numeric(12),
    CONSTRAINT pk_sc_tbl PRIMARY KEY (tbl_no)
);
CREATE TABLE tb_sc_column (
    column_no numeric(12) DEFAULT nextval('sq_sc_column') NOT NULL,
    tbl_no numeric(12) NOT NULL,
    column_seqno numeric(5) NOT NULL,
    column_nm varchar(100) NOT NULL,
    column_eng_nm varchar(128) NOT NULL,
    trm_no numeric(12),
    domain_no numeric(12),
    data_type_cd varchar(20),
    data_lenth numeric(5),
    data_scale numeric(5),
    pk_yn varchar(1) NOT NULL CHECK (pk_yn IN ('Y','N')),
    nn_yn varchar(1) NOT NULL CHECK (nn_yn IN ('Y','N')),
    base_val_cnts varchar(500),
    column_desc varchar(4000),
    nstd_cnts varchar(200),
    note_cnts varchar(500),
    del_yn varchar(1) NOT NULL CHECK (del_yn IN ('Y','N')),
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12) NOT NULL,
    mod_dttm timestamp(6),
    mod_user_no numeric(12),
    CONSTRAINT pk_sc_column PRIMARY KEY (column_no)
);
CREATE TABLE tb_sc_idx (
    idx_no numeric(12) DEFAULT nextval('sq_sc_idx') NOT NULL,
    tbl_no numeric(12) NOT NULL,
    idx_eng_nm varchar(128) NOT NULL,
    uniq_yn varchar(1) NOT NULL CHECK (uniq_yn IN ('Y','N')),
    idx_desc varchar(4000),
    opt_memo_cnts varchar(4000),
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
CREATE TABLE tb_sc_temp_tbl (
    temp_tbl_no numeric(12) DEFAULT nextval('sq_sc_temp_tbl') NOT NULL,
    sys_no numeric(12) NOT NULL,
    tbl_no numeric(12),
    org_ver_no numeric(12),
    tbl_nm varchar(100) NOT NULL,
    tbl_eng_nm varchar(128) NOT NULL,
    tbl_defin_cnts varchar(4000),
    wrk_user_no numeric(12) NOT NULL,
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12) NOT NULL,
    mod_dttm timestamp(6) NOT NULL,
    mod_user_no numeric(12),
    CONSTRAINT pk_sc_temp_tbl PRIMARY KEY (temp_tbl_no)
);
CREATE TABLE tb_sc_temp_column (
    temp_column_no numeric(12) DEFAULT nextval('sq_sc_temp_column') NOT NULL,
    temp_tbl_no numeric(12) NOT NULL,
    column_no numeric(12),
    column_seqno numeric(5) NOT NULL,
    column_nm varchar(100) NOT NULL,
    column_eng_nm varchar(128),
    trm_no numeric(12),
    domain_no numeric(12),
    data_type_cd varchar(20),
    data_lenth numeric(5),
    data_scale numeric(5),
    pk_yn varchar(1) NOT NULL CHECK (pk_yn IN ('Y','N')),
    nn_yn varchar(1) NOT NULL CHECK (nn_yn IN ('Y','N')),
    base_val_cnts varchar(500),
    column_desc varchar(4000),
    nstd_cnts varchar(200),
    note_cnts varchar(500),
    del_yn varchar(1) NOT NULL CHECK (del_yn IN ('Y','N')),
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12) NOT NULL,
    mod_dttm timestamp(6),
    mod_user_no numeric(12),
    CONSTRAINT pk_sc_temp_column PRIMARY KEY (temp_column_no)
);
CREATE TABLE tb_sc_wrk_user_chg_hist (
    hist_no numeric(12) DEFAULT nextval('sq_sc_wrk_user_chg_hist') NOT NULL,
    temp_tbl_no numeric(12) NOT NULL,
    tbl_no numeric(12),
    sys_no numeric(12) NOT NULL,
    tbl_nm varchar(100) NOT NULL,
    bfr_user_no numeric(12) NOT NULL,
    new_user_no numeric(12) NOT NULL,
    proc_user_no numeric(12) NOT NULL,
    proc_dttm timestamp(6) NOT NULL,
    chg_resn_cnts varchar(500) NOT NULL,
    CONSTRAINT pk_sc_wrk_user_chg_hist PRIMARY KEY (hist_no)
);
CREATE TABLE tb_sc_temp_tbl_proc_hist (
    hist_no numeric(12) DEFAULT nextval('sq_sc_temp_tbl_proc_hist') NOT NULL,
    temp_tbl_no numeric(12) NOT NULL,
    tbl_no numeric(12),
    sys_no numeric(12) NOT NULL,
    tbl_nm varchar(100) NOT NULL,
    wrk_user_no numeric(12) NOT NULL,
    proc_sp_cd varchar(20) NOT NULL,
    proc_user_no numeric(12) NOT NULL,
    proc_dttm timestamp(6) NOT NULL,
    CONSTRAINT pk_sc_temp_tbl_proc_hist PRIMARY KEY (hist_no)
);
CREATE TABLE tb_sc_tbl_chg_log (
    log_no numeric(12) DEFAULT nextval('sq_sc_tbl_chg_log') NOT NULL,
    tbl_no numeric(12) NOT NULL,
    chg_itm_nm varchar(100) NOT NULL,
    chg_pre_cnts varchar(4000),
    chg_user_no numeric(12) NOT NULL,
    chg_dttm timestamp(6) NOT NULL,
    CONSTRAINT pk_sc_tbl_chg_log PRIMARY KEY (log_no)
);
CREATE TABLE tb_sc_column_chg_log (
    log_no numeric(12) DEFAULT nextval('sq_sc_column_chg_log') NOT NULL,
    column_no numeric(12) NOT NULL,
    chg_itm_nm varchar(100) NOT NULL,
    chg_pre_cnts varchar(4000),
    chg_user_no numeric(12) NOT NULL,
    chg_dttm timestamp(6) NOT NULL,
    CONSTRAINT pk_sc_column_chg_log PRIMARY KEY (log_no)
);

-- ===== ad: 권고 =====
CREATE TABLE tb_ad_recm (
    recm_no numeric(12) DEFAULT nextval('sq_ad_recm') NOT NULL,
    sys_no numeric(12) NOT NULL,
    tbl_no numeric(12),
    column_no numeric(12),
    temp_tbl_no numeric(12),
    temp_column_no numeric(12),
    sbj_tbl_nm varchar(100) NOT NULL,
    sbj_column_nm varchar(100),
    recm_kind_cd varchar(20) NOT NULL,
    recm_cnts varchar(4000) NOT NULL,
    recm_stat_cd varchar(20) NOT NULL,
    fin_sp_cd varchar(20),
    wrt_user_no numeric(12),
    wrt_dttm timestamp(6) NOT NULL,
    proc_user_no numeric(12),
    proc_begin_dttm timestamp(6),
    fin_user_no numeric(12),
    fin_dttm timestamp(6),
    CONSTRAINT pk_ad_recm PRIMARY KEY (recm_no)
);

-- ===== ad: 엑셀 업로드 =====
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
CREATE TABLE tb_ad_file_dnld (
    dnld_no numeric(12) DEFAULT nextval('sq_ad_file_dnld') NOT NULL,
    co_id varchar(20) NOT NULL,
    trgt_sp_cd varchar(20) NOT NULL,
    file_nm varchar(255) NOT NULL,
    tot_cnt numeric(8) NOT NULL,
    prps_cnts varchar(500) NOT NULL,
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12) NOT NULL,
    CONSTRAINT pk_ad_file_dnld PRIMARY KEY (dnld_no)
);
CREATE TABLE tb_ad_xls_err (
    err_no numeric(12) DEFAULT nextval('sq_ad_xls_err') NOT NULL,
    upld_no numeric(12) NOT NULL,
    row_no numeric(6) NOT NULL,
    work_sp_nm varchar(50),
    rslt_cd varchar(20) NOT NULL,
    rsn_sp_cd varchar(20),
    rvw_cnts varchar(4000) NOT NULL,
    row_json jsonb NOT NULL,
    reg_dttm timestamp(6) NOT NULL,
    reg_user_no numeric(12) NOT NULL,
    CONSTRAINT pk_ad_xls_err PRIMARY KEY (err_no)
);

-- ===== 번호 채번 소유 =====
ALTER SEQUENCE sq_us_sbj_sys OWNED BY tb_us_sbj_sys.sys_no;
ALTER SEQUENCE sq_us_user OWNED BY tb_us_user.user_no;
ALTER SEQUENCE sq_us_belon OWNED BY tb_us_belon.belon_no;
ALTER SEQUENCE sq_us_belon_chg_hist OWNED BY tb_us_belon_chg_hist.hist_no;
ALTER SEQUENCE sq_us_user_proc_hist OWNED BY tb_us_user_proc_hist.hist_no;
ALTER SEQUENCE sq_cm_menu OWNED BY tb_cm_menu.menu_no;
ALTER SEQUENCE sq_st_word OWNED BY tb_st_word.word_no;
ALTER SEQUENCE sq_st_domain OWNED BY tb_st_domain.domain_no;
ALTER SEQUENCE sq_st_trm OWNED BY tb_st_trm.trm_no;
ALTER SEQUENCE sq_st_bis_trm OWNED BY tb_st_bis_trm.bis_trm_no;
ALTER SEQUENCE sq_st_std_chg_hist OWNED BY tb_st_std_chg_hist.hist_no;
ALTER SEQUENCE sq_rq_rqt OWNED BY tb_rq_rqt.rqt_no;
ALTER SEQUENCE sq_sc_tbl OWNED BY tb_sc_tbl.tbl_no;
ALTER SEQUENCE sq_sc_column OWNED BY tb_sc_column.column_no;
ALTER SEQUENCE sq_sc_idx OWNED BY tb_sc_idx.idx_no;
ALTER SEQUENCE sq_sc_fk OWNED BY tb_sc_fk.fk_no;
ALTER SEQUENCE sq_sc_temp_tbl OWNED BY tb_sc_temp_tbl.temp_tbl_no;
ALTER SEQUENCE sq_sc_temp_column OWNED BY tb_sc_temp_column.temp_column_no;
ALTER SEQUENCE sq_sc_wrk_user_chg_hist OWNED BY tb_sc_wrk_user_chg_hist.hist_no;
ALTER SEQUENCE sq_sc_temp_tbl_proc_hist OWNED BY tb_sc_temp_tbl_proc_hist.hist_no;
ALTER SEQUENCE sq_sc_tbl_chg_log OWNED BY tb_sc_tbl_chg_log.log_no;
ALTER SEQUENCE sq_sc_column_chg_log OWNED BY tb_sc_column_chg_log.log_no;
ALTER SEQUENCE sq_ad_recm OWNED BY tb_ad_recm.recm_no;

-- ===== 외래키 =====
ALTER TABLE tb_us_co ADD CONSTRAINT fk_us_co_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_us_co ADD CONSTRAINT fk_us_co_mod_user_no FOREIGN KEY (mod_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_us_sbj_sys ADD CONSTRAINT fk_us_sbj_sys_co_id FOREIGN KEY (co_id) REFERENCES tb_us_co (co_id);
ALTER TABLE tb_us_sbj_sys ADD CONSTRAINT fk_us_sbj_sys_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_us_sbj_sys ADD CONSTRAINT fk_us_sbj_sys_mod_user_no FOREIGN KEY (mod_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_us_user ADD CONSTRAINT fk_us_user_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_us_user ADD CONSTRAINT fk_us_user_mod_user_no FOREIGN KEY (mod_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_us_belon ADD CONSTRAINT fk_us_belon_user_no FOREIGN KEY (user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_us_belon ADD CONSTRAINT fk_us_belon_co_id FOREIGN KEY (co_id) REFERENCES tb_us_co (co_id);
ALTER TABLE tb_us_belon ADD CONSTRAINT fk_us_belon_role_cd FOREIGN KEY (role_cd) REFERENCES tb_us_role (role_cd);
ALTER TABLE tb_us_belon ADD CONSTRAINT fk_us_belon_reles_user_no FOREIGN KEY (reles_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_us_belon ADD CONSTRAINT fk_us_belon_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_us_belon ADD CONSTRAINT fk_us_belon_mod_user_no FOREIGN KEY (mod_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_us_belon_chg_hist ADD CONSTRAINT fk_us_belon_chg_hist_belon_no FOREIGN KEY (belon_no) REFERENCES tb_us_belon (belon_no);
ALTER TABLE tb_us_belon_chg_hist ADD CONSTRAINT fk_us_belon_chg_hist_rqt_no FOREIGN KEY (rqt_no) REFERENCES tb_rq_rqt (rqt_no);
ALTER TABLE tb_us_co_mail_domain ADD CONSTRAINT fk_us_co_mail_domain_co_id FOREIGN KEY (co_id) REFERENCES tb_us_co (co_id);
ALTER TABLE tb_us_co_mail_domain ADD CONSTRAINT fk_us_co_mail_domain_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_us_user_proc_hist ADD CONSTRAINT fk_us_user_proc_hist_user_no FOREIGN KEY (user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_us_user_proc_hist ADD CONSTRAINT fk_us_user_proc_hist_proc_user_no FOREIGN KEY (proc_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_cm_menu ADD CONSTRAINT fk_cm_menu_higher_menu_no FOREIGN KEY (higher_menu_no) REFERENCES tb_cm_menu (menu_no);
ALTER TABLE tb_cm_menu_role ADD CONSTRAINT fk_cm_menu_role_menu_no FOREIGN KEY (menu_no) REFERENCES tb_cm_menu (menu_no);
ALTER TABLE tb_cm_menu_role ADD CONSTRAINT fk_cm_menu_role_role_cd FOREIGN KEY (role_cd) REFERENCES tb_us_role (role_cd);
ALTER TABLE tb_cm_comm_cd ADD CONSTRAINT fk_cm_comm_cd_cd_grp_id FOREIGN KEY (cd_grp_id) REFERENCES tb_cm_comm_cd_grp (cd_grp_id);
ALTER TABLE tb_st_word ADD CONSTRAINT fk_st_word_co_id FOREIGN KEY (co_id) REFERENCES tb_us_co (co_id);
ALTER TABLE tb_st_word ADD CONSTRAINT fk_st_word_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_st_word ADD CONSTRAINT fk_st_word_mod_user_no FOREIGN KEY (mod_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_st_word_fbword ADD CONSTRAINT fk_st_word_fbword_word_no FOREIGN KEY (word_no) REFERENCES tb_st_word (word_no);
ALTER TABLE tb_st_domain ADD CONSTRAINT fk_st_domain_co_id FOREIGN KEY (co_id) REFERENCES tb_us_co (co_id);
ALTER TABLE tb_st_domain ADD CONSTRAINT fk_st_domain_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_st_domain ADD CONSTRAINT fk_st_domain_mod_user_no FOREIGN KEY (mod_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_st_cd_valid_val ADD CONSTRAINT fk_st_cd_valid_val_domain_no FOREIGN KEY (domain_no) REFERENCES tb_st_domain (domain_no);
ALTER TABLE tb_st_cd_valid_val ADD CONSTRAINT fk_st_cd_valid_val_higher FOREIGN KEY (higher_domain_no, higher_cd_val) REFERENCES tb_st_cd_valid_val (domain_no, cd_val);
ALTER TABLE tb_st_cd_valid_val ADD CONSTRAINT ck_st_cd_valid_val_higher CHECK ((higher_domain_no IS NULL) = (higher_cd_val IS NULL) AND (higher_domain_no IS NULL OR higher_domain_no <> domain_no));
ALTER TABLE tb_st_cd_valid_val ADD CONSTRAINT fk_st_cd_valid_val_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_st_cd_valid_val ADD CONSTRAINT fk_st_cd_valid_val_mod_user_no FOREIGN KEY (mod_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_st_bis_trm ADD CONSTRAINT fk_st_bis_trm_co_id FOREIGN KEY (co_id) REFERENCES tb_us_co (co_id);
ALTER TABLE tb_st_bis_trm ADD CONSTRAINT fk_st_bis_trm_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_st_bis_trm ADD CONSTRAINT fk_st_bis_trm_mod_user_no FOREIGN KEY (mod_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_st_trm ADD CONSTRAINT fk_st_trm_co_id FOREIGN KEY (co_id) REFERENCES tb_us_co (co_id);
ALTER TABLE tb_st_trm ADD CONSTRAINT fk_st_trm_domain_no FOREIGN KEY (domain_no) REFERENCES tb_st_domain (domain_no);
ALTER TABLE tb_st_trm ADD CONSTRAINT fk_st_trm_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_st_trm ADD CONSTRAINT fk_st_trm_mod_user_no FOREIGN KEY (mod_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_st_trm_compo_word ADD CONSTRAINT fk_st_trm_compo_word_trm_no FOREIGN KEY (trm_no) REFERENCES tb_st_trm (trm_no);
ALTER TABLE tb_st_trm_compo_word ADD CONSTRAINT fk_st_trm_compo_word_word_no FOREIGN KEY (word_no) REFERENCES tb_st_word (word_no);
ALTER TABLE tb_st_std_chg_hist ADD CONSTRAINT fk_st_std_chg_hist_co_id FOREIGN KEY (co_id) REFERENCES tb_us_co (co_id);
ALTER TABLE tb_st_std_chg_hist ADD CONSTRAINT fk_st_std_chg_hist_chg_user_no FOREIGN KEY (chg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_st_std_chg_hist ADD CONSTRAINT fk_st_std_chg_hist_rqt_no FOREIGN KEY (rqt_no) REFERENCES tb_rq_rqt (rqt_no);
ALTER TABLE tb_rq_rqt ADD CONSTRAINT fk_rq_rqt_co_id FOREIGN KEY (co_id) REFERENCES tb_us_co (co_id);
ALTER TABLE tb_rq_rqt ADD CONSTRAINT fk_rq_rqt_rqt_user_no FOREIGN KEY (rqt_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_rq_rqt ADD CONSTRAINT fk_rq_rqt_proc_user_no FOREIGN KEY (proc_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_rq_belon_rqt ADD CONSTRAINT fk_rq_belon_rqt_rqt_no FOREIGN KEY (rqt_no) REFERENCES tb_rq_rqt (rqt_no);
ALTER TABLE tb_rq_belon_rqt ADD CONSTRAINT fk_rq_belon_rqt_belon_no FOREIGN KEY (belon_no) REFERENCES tb_us_belon (belon_no);
ALTER TABLE tb_rq_belon_rqt ADD CONSTRAINT fk_rq_belon_rqt_role_cd FOREIGN KEY (role_cd) REFERENCES tb_us_role (role_cd);
ALTER TABLE tb_rq_belon_rqt ADD CONSTRAINT fk_rq_belon_rqt_give_role_cd FOREIGN KEY (give_role_cd) REFERENCES tb_us_role (role_cd);
ALTER TABLE tb_rq_word_rqt ADD CONSTRAINT fk_rq_word_rqt_rqt_no FOREIGN KEY (rqt_no) REFERENCES tb_rq_rqt (rqt_no);
ALTER TABLE tb_rq_word_rqt ADD CONSTRAINT fk_rq_word_rqt_word_no FOREIGN KEY (word_no) REFERENCES tb_st_word (word_no);
ALTER TABLE tb_rq_word_rqt_fbword ADD CONSTRAINT fk_rq_word_rqt_fbword_rqt_no FOREIGN KEY (rqt_no) REFERENCES tb_rq_word_rqt (rqt_no);
ALTER TABLE tb_rq_domain_rqt ADD CONSTRAINT fk_rq_domain_rqt_rqt_no FOREIGN KEY (rqt_no) REFERENCES tb_rq_rqt (rqt_no);
ALTER TABLE tb_rq_domain_rqt ADD CONSTRAINT fk_rq_domain_rqt_domain_no FOREIGN KEY (domain_no) REFERENCES tb_st_domain (domain_no);
ALTER TABLE tb_rq_cd_val_rqt ADD CONSTRAINT fk_rq_cd_val_rqt_rqt_no FOREIGN KEY (rqt_no) REFERENCES tb_rq_domain_rqt (rqt_no);
ALTER TABLE tb_rq_trm_rqt ADD CONSTRAINT fk_rq_trm_rqt_rqt_no FOREIGN KEY (rqt_no) REFERENCES tb_rq_rqt (rqt_no);
ALTER TABLE tb_rq_trm_rqt ADD CONSTRAINT fk_rq_trm_rqt_trm_no FOREIGN KEY (trm_no) REFERENCES tb_st_trm (trm_no);
ALTER TABLE tb_rq_trm_rqt ADD CONSTRAINT fk_rq_trm_rqt_domain_no FOREIGN KEY (domain_no) REFERENCES tb_st_domain (domain_no);
ALTER TABLE tb_rq_trm_rqt_compo_word ADD CONSTRAINT fk_rq_trm_rqt_compo_word_rqt_no FOREIGN KEY (rqt_no) REFERENCES tb_rq_trm_rqt (rqt_no);
ALTER TABLE tb_rq_trm_rqt_compo_word ADD CONSTRAINT fk_rq_trm_rqt_compo_word_word_no FOREIGN KEY (word_no) REFERENCES tb_st_word (word_no);
ALTER TABLE tb_sc_tbl ADD CONSTRAINT fk_sc_tbl_sys_no FOREIGN KEY (sys_no) REFERENCES tb_us_sbj_sys (sys_no);
ALTER TABLE tb_sc_tbl ADD CONSTRAINT fk_sc_tbl_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_tbl ADD CONSTRAINT fk_sc_tbl_mod_user_no FOREIGN KEY (mod_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_column ADD CONSTRAINT fk_sc_column_tbl_no FOREIGN KEY (tbl_no) REFERENCES tb_sc_tbl (tbl_no);
ALTER TABLE tb_sc_column ADD CONSTRAINT fk_sc_column_trm_no FOREIGN KEY (trm_no) REFERENCES tb_st_trm (trm_no);
ALTER TABLE tb_sc_column ADD CONSTRAINT fk_sc_column_domain_no FOREIGN KEY (domain_no) REFERENCES tb_st_domain (domain_no);
ALTER TABLE tb_sc_column ADD CONSTRAINT fk_sc_column_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_column ADD CONSTRAINT fk_sc_column_mod_user_no FOREIGN KEY (mod_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_idx ADD CONSTRAINT fk_sc_idx_tbl_no FOREIGN KEY (tbl_no) REFERENCES tb_sc_tbl (tbl_no);
ALTER TABLE tb_sc_idx ADD CONSTRAINT fk_sc_idx_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_idx ADD CONSTRAINT fk_sc_idx_mod_user_no FOREIGN KEY (mod_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_idx_column ADD CONSTRAINT fk_sc_idx_column_idx_no FOREIGN KEY (idx_no) REFERENCES tb_sc_idx (idx_no);
ALTER TABLE tb_sc_idx_column ADD CONSTRAINT fk_sc_idx_column_column_no FOREIGN KEY (column_no) REFERENCES tb_sc_column (column_no);
ALTER TABLE tb_sc_idx_column ADD CONSTRAINT fk_sc_idx_column_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_idx_column ADD CONSTRAINT fk_sc_idx_column_mod_user_no FOREIGN KEY (mod_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_fk ADD CONSTRAINT fk_sc_fk_tbl_no FOREIGN KEY (tbl_no) REFERENCES tb_sc_tbl (tbl_no);
ALTER TABLE tb_sc_fk ADD CONSTRAINT fk_sc_fk_ref_tbl_no FOREIGN KEY (ref_tbl_no) REFERENCES tb_sc_tbl (tbl_no);
ALTER TABLE tb_sc_fk ADD CONSTRAINT fk_sc_fk_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_fk ADD CONSTRAINT fk_sc_fk_mod_user_no FOREIGN KEY (mod_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_fk_column ADD CONSTRAINT fk_sc_fk_column_fk_no FOREIGN KEY (fk_no) REFERENCES tb_sc_fk (fk_no);
ALTER TABLE tb_sc_fk_column ADD CONSTRAINT fk_sc_fk_column_column_no FOREIGN KEY (column_no) REFERENCES tb_sc_column (column_no);
ALTER TABLE tb_sc_fk_column ADD CONSTRAINT fk_sc_fk_column_ref_column_no FOREIGN KEY (ref_column_no) REFERENCES tb_sc_column (column_no);
ALTER TABLE tb_sc_fk_column ADD CONSTRAINT fk_sc_fk_column_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_fk_column ADD CONSTRAINT fk_sc_fk_column_mod_user_no FOREIGN KEY (mod_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_temp_tbl ADD CONSTRAINT fk_sc_temp_tbl_sys_no FOREIGN KEY (sys_no) REFERENCES tb_us_sbj_sys (sys_no);
ALTER TABLE tb_sc_temp_tbl ADD CONSTRAINT fk_sc_temp_tbl_tbl_no FOREIGN KEY (tbl_no) REFERENCES tb_sc_tbl (tbl_no);
ALTER TABLE tb_sc_temp_tbl ADD CONSTRAINT fk_sc_temp_tbl_wrk_user_no FOREIGN KEY (wrk_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_temp_tbl ADD CONSTRAINT fk_sc_temp_tbl_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_temp_tbl ADD CONSTRAINT fk_sc_temp_tbl_mod_user_no FOREIGN KEY (mod_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_temp_column ADD CONSTRAINT fk_sc_temp_column_temp_tbl_no FOREIGN KEY (temp_tbl_no) REFERENCES tb_sc_temp_tbl (temp_tbl_no);
ALTER TABLE tb_sc_temp_column ADD CONSTRAINT fk_sc_temp_column_column_no FOREIGN KEY (column_no) REFERENCES tb_sc_column (column_no);
ALTER TABLE tb_sc_temp_column ADD CONSTRAINT fk_sc_temp_column_trm_no FOREIGN KEY (trm_no) REFERENCES tb_st_trm (trm_no);
ALTER TABLE tb_sc_temp_column ADD CONSTRAINT fk_sc_temp_column_domain_no FOREIGN KEY (domain_no) REFERENCES tb_st_domain (domain_no);
ALTER TABLE tb_sc_temp_column ADD CONSTRAINT fk_sc_temp_column_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_temp_column ADD CONSTRAINT fk_sc_temp_column_mod_user_no FOREIGN KEY (mod_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_wrk_user_chg_hist ADD CONSTRAINT fk_sc_wrk_user_chg_hist_tbl_no FOREIGN KEY (tbl_no) REFERENCES tb_sc_tbl (tbl_no);
ALTER TABLE tb_sc_wrk_user_chg_hist ADD CONSTRAINT fk_sc_wrk_user_chg_hist_sys_no FOREIGN KEY (sys_no) REFERENCES tb_us_sbj_sys (sys_no);
ALTER TABLE tb_sc_wrk_user_chg_hist ADD CONSTRAINT fk_sc_wrk_user_chg_hist_bfr_user_no FOREIGN KEY (bfr_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_wrk_user_chg_hist ADD CONSTRAINT fk_sc_wrk_user_chg_hist_new_user_no FOREIGN KEY (new_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_wrk_user_chg_hist ADD CONSTRAINT fk_sc_wrk_user_chg_hist_proc_user_no FOREIGN KEY (proc_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_temp_tbl_proc_hist ADD CONSTRAINT fk_sc_temp_tbl_proc_hist_tbl_no FOREIGN KEY (tbl_no) REFERENCES tb_sc_tbl (tbl_no);
ALTER TABLE tb_sc_temp_tbl_proc_hist ADD CONSTRAINT fk_sc_temp_tbl_proc_hist_sys_no FOREIGN KEY (sys_no) REFERENCES tb_us_sbj_sys (sys_no);
ALTER TABLE tb_sc_temp_tbl_proc_hist ADD CONSTRAINT fk_sc_temp_tbl_proc_hist_wrk_user_no FOREIGN KEY (wrk_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_temp_tbl_proc_hist ADD CONSTRAINT fk_sc_temp_tbl_proc_hist_proc_user_no FOREIGN KEY (proc_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_tbl_chg_log ADD CONSTRAINT fk_sc_tbl_chg_log_tbl_no FOREIGN KEY (tbl_no) REFERENCES tb_sc_tbl (tbl_no);
ALTER TABLE tb_sc_tbl_chg_log ADD CONSTRAINT fk_sc_tbl_chg_log_chg_user_no FOREIGN KEY (chg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_sc_column_chg_log ADD CONSTRAINT fk_sc_column_chg_log_column_no FOREIGN KEY (column_no) REFERENCES tb_sc_column (column_no);
ALTER TABLE tb_sc_column_chg_log ADD CONSTRAINT fk_sc_column_chg_log_chg_user_no FOREIGN KEY (chg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_ad_recm ADD CONSTRAINT fk_ad_recm_sys_no FOREIGN KEY (sys_no) REFERENCES tb_us_sbj_sys (sys_no);
ALTER TABLE tb_ad_recm ADD CONSTRAINT fk_ad_recm_tbl_no FOREIGN KEY (tbl_no) REFERENCES tb_sc_tbl (tbl_no);
ALTER TABLE tb_ad_recm ADD CONSTRAINT fk_ad_recm_column_no FOREIGN KEY (column_no) REFERENCES tb_sc_column (column_no);
ALTER TABLE tb_ad_recm ADD CONSTRAINT fk_ad_recm_temp_tbl_no FOREIGN KEY (temp_tbl_no) REFERENCES tb_sc_temp_tbl (temp_tbl_no);
ALTER TABLE tb_ad_recm ADD CONSTRAINT fk_ad_recm_temp_column_no FOREIGN KEY (temp_column_no) REFERENCES tb_sc_temp_column (temp_column_no);
ALTER TABLE tb_ad_recm ADD CONSTRAINT fk_ad_recm_wrt_user_no FOREIGN KEY (wrt_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_ad_recm ADD CONSTRAINT fk_ad_recm_proc_user_no FOREIGN KEY (proc_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_ad_recm ADD CONSTRAINT fk_ad_recm_fin_user_no FOREIGN KEY (fin_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_cm_comm_cd ADD CONSTRAINT fk_cm_comm_cd_higher FOREIGN KEY (higher_cd_grp_id, higher_cd_val) REFERENCES tb_cm_comm_cd (cd_grp_id, cd_val);
ALTER TABLE tb_cm_comm_cd ADD CONSTRAINT ck_cm_comm_cd_higher CHECK ((higher_cd_grp_id IS NULL) = (higher_cd_val IS NULL));

-- ===== 유일 규칙 =====
CREATE UNIQUE INDEX ux_us_sbj_sys_nm ON tb_us_sbj_sys (co_id, sys_nm) WHERE del_yn = 'N';
CREATE UNIQUE INDEX ux_us_user_user_id ON tb_us_user (lower(user_id));
CREATE UNIQUE INDEX ux_us_belon_active ON tb_us_belon (user_no, co_id) WHERE reles_yn = 'N';
CREATE UNIQUE INDEX ux_cm_menu_const ON tb_cm_menu (pgm_cnstn_nm);
CREATE UNIQUE INDEX ux_st_word_nm ON tb_st_word (co_id, word_kornm) WHERE std_stat_cd <> 'DISCARDED';
CREATE UNIQUE INDEX ux_st_domain_nm ON tb_st_domain (co_id, domain_nm) WHERE std_stat_cd <> 'DISCARDED';
CREATE UNIQUE INDEX ux_st_trm_nm ON tb_st_trm (co_id, trm_nm) WHERE std_stat_cd <> 'DISCARDED';
CREATE UNIQUE INDEX ux_sc_tbl_nm ON tb_sc_tbl (sys_no, tbl_nm) WHERE del_yn = 'N';
CREATE UNIQUE INDEX ux_sc_tbl_eng ON tb_sc_tbl (sys_no, upper(tbl_eng_nm)) WHERE del_yn = 'N';
CREATE UNIQUE INDEX ux_sc_column_nm ON tb_sc_column (tbl_no, column_nm) WHERE del_yn = 'N';
CREATE UNIQUE INDEX ux_sc_column_eng ON tb_sc_column (tbl_no, upper(column_eng_nm)) WHERE del_yn = 'N';
CREATE UNIQUE INDEX ux_sc_idx_eng ON tb_sc_idx (tbl_no, upper(idx_eng_nm)) WHERE del_yn = 'N';
CREATE UNIQUE INDEX ux_sc_idx_column_col ON tb_sc_idx_column (idx_no, column_no);
CREATE INDEX ix_sc_idx_column_column_no ON tb_sc_idx_column (column_no);
CREATE UNIQUE INDEX ux_sc_fk_eng ON tb_sc_fk (tbl_no, upper(fk_eng_nm)) WHERE del_yn = 'N';
CREATE INDEX ix_sc_fk_ref_tbl_no ON tb_sc_fk (ref_tbl_no);
CREATE UNIQUE INDEX ux_sc_fk_column_col ON tb_sc_fk_column (fk_no, column_no);
CREATE UNIQUE INDEX ux_sc_fk_column_ref ON tb_sc_fk_column (fk_no, ref_column_no);
CREATE INDEX ix_sc_fk_column_column_no ON tb_sc_fk_column (column_no);
CREATE INDEX ix_sc_fk_column_ref_column_no ON tb_sc_fk_column (ref_column_no);
CREATE UNIQUE INDEX ux_sc_temp_tbl_org ON tb_sc_temp_tbl (tbl_no);
CREATE UNIQUE INDEX ux_sc_temp_tbl_nm ON tb_sc_temp_tbl (sys_no, tbl_nm);
CREATE UNIQUE INDEX ux_sc_temp_tbl_eng ON tb_sc_temp_tbl (sys_no, upper(tbl_eng_nm));
CREATE UNIQUE INDEX ux_sc_temp_column_org ON tb_sc_temp_column (temp_tbl_no, column_no);
CREATE UNIQUE INDEX ux_sc_temp_column_nm ON tb_sc_temp_column (temp_tbl_no, column_nm) WHERE del_yn = 'N';
CREATE UNIQUE INDEX ux_sc_temp_column_eng ON tb_sc_temp_column (temp_tbl_no, upper(column_eng_nm)) WHERE del_yn = 'N';

-- ===== 점검 제약 =====
ALTER TABLE tb_us_belon ADD CONSTRAINT ck_us_belon_admin_end CHECK (role_cd <> 'ADMIN' OR end_dt = '99991231');
ALTER TABLE tb_rq_belon_rqt ADD CONSTRAINT ck_rq_belon_rqt_no_admin CHECK (role_cd <> 'ADMIN' AND (give_role_cd IS NULL OR give_role_cd <> 'ADMIN'));
ALTER TABLE tb_sc_column ADD CONSTRAINT ck_sc_column_pk_notnull CHECK (pk_yn = 'N' OR nn_yn = 'Y');
ALTER TABLE tb_sc_temp_column ADD CONSTRAINT ck_sc_temp_column_pk_notnull CHECK (pk_yn = 'N' OR nn_yn = 'Y');
ALTER TABLE tb_sc_temp_tbl ADD CONSTRAINT ck_sc_temp_tbl_org_ver CHECK (tbl_no IS NULL OR org_ver_no IS NOT NULL);

-- ===== 조회 인덱스 =====
CREATE INDEX ix_us_belon_co_id ON tb_us_belon (co_id);
CREATE INDEX ix_us_belon_chg_hist_belon_no ON tb_us_belon_chg_hist (belon_no);
CREATE INDEX ix_us_user_proc_hist_user_no ON tb_us_user_proc_hist (user_no);
CREATE INDEX ix_st_word_co_id_eng_abbr_nm ON tb_st_word (co_id, eng_abbr_nm);
CREATE UNIQUE INDEX ux_st_bis_trm_nm ON tb_st_bis_trm (co_id, upper(bis_trm_nm));
CREATE INDEX ix_st_trm_domain_no ON tb_st_trm (domain_no);
CREATE INDEX ix_st_trm_compo_word_word_no ON tb_st_trm_compo_word (word_no);
CREATE INDEX ix_st_std_chg_hist_std_sbj_sp_cd_sbj_no ON tb_st_std_chg_hist (std_sbj_sp_cd, sbj_no);
CREATE INDEX ix_rq_rqt_co_id_rqt_stat_cd ON tb_rq_rqt (co_id, rqt_stat_cd);
CREATE INDEX ix_rq_rqt_rqt_user_no ON tb_rq_rqt (rqt_user_no);
CREATE INDEX ix_sc_column_trm_no ON tb_sc_column (trm_no);
CREATE INDEX ix_sc_column_domain_no ON tb_sc_column (domain_no);
CREATE INDEX ix_sc_temp_column_trm_no ON tb_sc_temp_column (trm_no);
CREATE INDEX ix_sc_temp_column_domain_no ON tb_sc_temp_column (domain_no);
CREATE INDEX ix_sc_temp_column_column_no ON tb_sc_temp_column (column_no);
CREATE INDEX ix_sc_tbl_chg_log_tbl_no ON tb_sc_tbl_chg_log (tbl_no);
CREATE INDEX ix_sc_column_chg_log_column_no ON tb_sc_column_chg_log (column_no);
CREATE INDEX ix_ad_recm_sys_no_recm_stat_cd ON tb_ad_recm (sys_no, recm_stat_cd);
CREATE INDEX ix_ad_recm_tbl_no ON tb_ad_recm (tbl_no);
CREATE INDEX ix_ad_recm_column_no ON tb_ad_recm (column_no);
CREATE INDEX ix_ad_recm_temp_tbl_no ON tb_ad_recm (temp_tbl_no);
CREATE INDEX ix_ad_recm_temp_column_no ON tb_ad_recm (temp_column_no);
CREATE INDEX ix_st_word_fbword_fbword_nm ON tb_st_word_fbword (fbword_nm);
CREATE INDEX ix_st_std_chg_hist_rqt_no ON tb_st_std_chg_hist (rqt_no);
CREATE INDEX ix_rq_word_rqt_word_kornm ON tb_rq_word_rqt (word_kornm);
CREATE INDEX ix_rq_word_rqt_word_no ON tb_rq_word_rqt (word_no);
CREATE INDEX ix_rq_domain_rqt_domain_nm ON tb_rq_domain_rqt (domain_nm);
CREATE INDEX ix_rq_domain_rqt_domain_no ON tb_rq_domain_rqt (domain_no);
CREATE INDEX ix_rq_trm_rqt_trm_nm ON tb_rq_trm_rqt (trm_nm);
CREATE INDEX ix_rq_trm_rqt_trm_no ON tb_rq_trm_rqt (trm_no);

-- ===== 설명(논리명) =====
COMMENT ON COLUMN tb_us_co.co_id IS '회사ID';
COMMENT ON COLUMN tb_us_co.co_nm IS '회사명';
COMMENT ON COLUMN tb_us_co.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_us_co.reg_user_no IS '등록사용자번호';
COMMENT ON COLUMN tb_us_co.mod_dttm IS '수정일시';
COMMENT ON COLUMN tb_us_co.mod_user_no IS '수정사용자번호';
COMMENT ON TABLE tb_us_co IS '회사';
COMMENT ON COLUMN tb_us_sbj_sys.sys_no IS '시스템번호';
COMMENT ON COLUMN tb_us_sbj_sys.co_id IS '회사ID';
COMMENT ON COLUMN tb_us_sbj_sys.sys_nm IS '시스템명';
COMMENT ON COLUMN tb_us_sbj_sys.dbms_cd IS 'DBMS코드';
COMMENT ON COLUMN tb_us_sbj_sys.del_yn IS '삭제여부';
COMMENT ON COLUMN tb_us_sbj_sys.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_us_sbj_sys.reg_user_no IS '등록사용자번호';
COMMENT ON COLUMN tb_us_sbj_sys.mod_dttm IS '수정일시';
COMMENT ON COLUMN tb_us_sbj_sys.mod_user_no IS '수정사용자번호';
COMMENT ON TABLE tb_us_sbj_sys IS '대상시스템';
COMMENT ON COLUMN tb_us_user.user_no IS '사용자번호';
COMMENT ON COLUMN tb_us_user.user_id IS '사용자ID';
COMMENT ON COLUMN tb_us_user.user_nm IS '사용자명';
COMMENT ON COLUMN tb_us_user.passwd_hash_val IS '비밀번호해시값';
COMMENT ON COLUMN tb_us_user.user_stat_cd IS '사용자상태코드';
COMMENT ON COLUMN tb_us_user.login_fail_num IS '로그인실패횟수';
COMMENT ON COLUMN tb_us_user.lck_yn IS '잠금여부';
COMMENT ON COLUMN tb_us_user.passwd_chg_need_yn IS '비밀번호변경필요여부';
COMMENT ON COLUMN tb_us_user.last_login_dttm IS '최종로그인일시';
COMMENT ON COLUMN tb_us_user.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_us_user.reg_user_no IS '등록사용자번호';
COMMENT ON COLUMN tb_us_user.mod_dttm IS '수정일시';
COMMENT ON COLUMN tb_us_user.mod_user_no IS '수정사용자번호';
COMMENT ON TABLE tb_us_user IS '사용자';
COMMENT ON COLUMN tb_us_role.role_cd IS '롤코드';
COMMENT ON COLUMN tb_us_role.role_nm IS '롤명';
COMMENT ON COLUMN tb_us_role.role_desc IS '롤설명';
COMMENT ON COLUMN tb_us_role.sort_seqno IS '정렬순번';
COMMENT ON TABLE tb_us_role IS '롤';
COMMENT ON COLUMN tb_us_belon.belon_no IS '소속번호';
COMMENT ON COLUMN tb_us_belon.user_no IS '사용자번호';
COMMENT ON COLUMN tb_us_belon.co_id IS '회사ID';
COMMENT ON COLUMN tb_us_belon.role_cd IS '롤코드';
COMMENT ON COLUMN tb_us_belon.begin_dt IS '시작일자';
COMMENT ON COLUMN tb_us_belon.end_dt IS '종료일자';
COMMENT ON COLUMN tb_us_belon.reles_yn IS '해제여부';
COMMENT ON COLUMN tb_us_belon.reles_dttm IS '해제일시';
COMMENT ON COLUMN tb_us_belon.reles_user_no IS '해제사용자번호';
COMMENT ON COLUMN tb_us_belon.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_us_belon.reg_user_no IS '등록사용자번호';
COMMENT ON COLUMN tb_us_belon.mod_dttm IS '수정일시';
COMMENT ON COLUMN tb_us_belon.mod_user_no IS '수정사용자번호';
COMMENT ON TABLE tb_us_belon IS '소속';
COMMENT ON COLUMN tb_us_belon_chg_hist.hist_no IS '이력번호';
COMMENT ON COLUMN tb_us_belon_chg_hist.belon_no IS '소속번호';
COMMENT ON COLUMN tb_us_belon_chg_hist.user_no IS '사용자번호';
COMMENT ON COLUMN tb_us_belon_chg_hist.co_id IS '회사ID';
COMMENT ON COLUMN tb_us_belon_chg_hist.role_cd IS '롤코드';
COMMENT ON COLUMN tb_us_belon_chg_hist.begin_dt IS '시작일자';
COMMENT ON COLUMN tb_us_belon_chg_hist.end_dt IS '종료일자';
COMMENT ON COLUMN tb_us_belon_chg_hist.reles_yn IS '해제여부';
COMMENT ON COLUMN tb_us_belon_chg_hist.reles_dttm IS '해제일시';
COMMENT ON COLUMN tb_us_belon_chg_hist.reles_user_no IS '해제사용자번호';
COMMENT ON COLUMN tb_us_belon_chg_hist.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_us_belon_chg_hist.reg_user_no IS '등록사용자번호';
COMMENT ON COLUMN tb_us_belon_chg_hist.mod_dttm IS '수정일시';
COMMENT ON COLUMN tb_us_belon_chg_hist.mod_user_no IS '수정사용자번호';
COMMENT ON COLUMN tb_us_belon_chg_hist.rqt_no IS '신청번호';
COMMENT ON TABLE tb_us_belon_chg_hist IS '소속변경이력';
COMMENT ON COLUMN tb_us_co_mail_domain.co_id IS '회사ID';
COMMENT ON COLUMN tb_us_co_mail_domain.mail_domain_nm IS '메일도메인명';
COMMENT ON COLUMN tb_us_co_mail_domain.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_us_co_mail_domain.reg_user_no IS '등록사용자번호';
COMMENT ON TABLE tb_us_co_mail_domain IS '회사메일도메인';
COMMENT ON COLUMN tb_us_user_proc_hist.hist_no IS '이력번호';
COMMENT ON COLUMN tb_us_user_proc_hist.user_no IS '사용자번호';
COMMENT ON COLUMN tb_us_user_proc_hist.proc_kind_cd IS '처리종류코드';
COMMENT ON COLUMN tb_us_user_proc_hist.proc_user_no IS '처리사용자번호';
COMMENT ON COLUMN tb_us_user_proc_hist.proc_dttm IS '처리일시';
COMMENT ON TABLE tb_us_user_proc_hist IS '사용자처리이력';
COMMENT ON COLUMN tb_cm_menu.menu_no IS '메뉴번호';
COMMENT ON COLUMN tb_cm_menu.higher_menu_no IS '상위메뉴번호';
COMMENT ON COLUMN tb_cm_menu.menu_nm IS '메뉴명';
COMMENT ON COLUMN tb_cm_menu.menu_path IS '메뉴경로';
COMMENT ON COLUMN tb_cm_menu.src_nm IS '소스명';
COMMENT ON COLUMN tb_cm_menu.pgm_cnstn_nm IS '프로그램상수명';
COMMENT ON COLUMN tb_cm_menu.sort_seqno IS '정렬순번';
COMMENT ON TABLE tb_cm_menu IS '메뉴';
COMMENT ON COLUMN tb_cm_menu_role.menu_no IS '메뉴번호';
COMMENT ON COLUMN tb_cm_menu_role.role_cd IS '롤코드';
COMMENT ON TABLE tb_cm_menu_role IS '메뉴롤';
COMMENT ON COLUMN tb_cm_comm_cd_grp.cd_grp_id IS '코드그룹ID';
COMMENT ON COLUMN tb_cm_comm_cd_grp.cd_grp_nm IS '코드그룹명';
COMMENT ON COLUMN tb_cm_comm_cd_grp.cd_grp_desc IS '코드그룹설명';
COMMENT ON TABLE tb_cm_comm_cd_grp IS '공통코드그룹';
COMMENT ON COLUMN tb_cm_comm_cd.cd_grp_id IS '코드그룹ID';
COMMENT ON COLUMN tb_cm_comm_cd.cd_val IS '코드값';
COMMENT ON COLUMN tb_cm_comm_cd.cd_nm IS '코드명';
COMMENT ON COLUMN tb_cm_comm_cd.higher_cd_grp_id IS '상위코드그룹ID';
COMMENT ON COLUMN tb_cm_comm_cd.higher_cd_val IS '상위코드값';
COMMENT ON COLUMN tb_cm_comm_cd.sort_seqno IS '정렬순번';
COMMENT ON COLUMN tb_cm_comm_cd.use_yn IS '사용여부';
COMMENT ON TABLE tb_cm_comm_cd IS '공통코드';
COMMENT ON COLUMN tb_cm_dbms_type_mapng.data_type_cd IS '데이터타입코드';
COMMENT ON COLUMN tb_cm_dbms_type_mapng.dbms_cd IS 'DBMS코드';
COMMENT ON COLUMN tb_cm_dbms_type_mapng.dbms_type_cnts IS 'DBMS타입내용';
COMMENT ON TABLE tb_cm_dbms_type_mapng IS 'DBMS타입매핑';
COMMENT ON COLUMN tb_st_word.word_no IS '단어번호';
COMMENT ON COLUMN tb_st_word.co_id IS '회사ID';
COMMENT ON COLUMN tb_st_word.word_kornm IS '단어한글명';
COMMENT ON COLUMN tb_st_word.eng_abbr_nm IS '영문약어명';
COMMENT ON COLUMN tb_st_word.eng_full_nm IS '영문정식명';
COMMENT ON COLUMN tb_st_word.clswd_yn IS '분류어여부';
COMMENT ON COLUMN tb_st_word.domain_clasf_cd IS '도메인분류코드';
COMMENT ON COLUMN tb_st_word.defin_cnts IS '정의내용';
COMMENT ON COLUMN tb_st_word.frst_seqno IS '우선순번';
COMMENT ON COLUMN tb_st_word.std_stat_cd IS '표준상태코드';
COMMENT ON COLUMN tb_st_word.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_st_word.reg_user_no IS '등록사용자번호';
COMMENT ON COLUMN tb_st_word.mod_dttm IS '수정일시';
COMMENT ON COLUMN tb_st_word.mod_user_no IS '수정사용자번호';
COMMENT ON TABLE tb_st_word IS '단어';
COMMENT ON COLUMN tb_st_word_fbword.word_no IS '단어번호';
COMMENT ON COLUMN tb_st_word_fbword.fbword_nm IS '금칙어명';
COMMENT ON TABLE tb_st_word_fbword IS '단어금칙어';
COMMENT ON COLUMN tb_st_domain.domain_no IS '도메인번호';
COMMENT ON COLUMN tb_st_domain.co_id IS '회사ID';
COMMENT ON COLUMN tb_st_domain.domain_nm IS '도메인명';
COMMENT ON COLUMN tb_st_domain.domain_grp_cd IS '도메인그룹코드';
COMMENT ON COLUMN tb_st_domain.domain_clasf_cd IS '도메인분류코드';
COMMENT ON COLUMN tb_st_domain.data_type_cd IS '데이터타입코드';
COMMENT ON COLUMN tb_st_domain.domain_lenth IS '도메인길이';
COMMENT ON COLUMN tb_st_domain.domain_scale IS '도메인소수자릿수';
COMMENT ON COLUMN tb_st_domain.store_fmt_cnts IS '저장형식내용';
COMMENT ON COLUMN tb_st_domain.expr_fmt_cnts IS '표현형식내용';
COMMENT ON COLUMN tb_st_domain.unit_nm IS '단위명';
COMMENT ON COLUMN tb_st_domain.alow_val_cnts IS '허용값내용';
COMMENT ON COLUMN tb_st_domain.defin_cnts IS '정의내용';
COMMENT ON COLUMN tb_st_domain.cd_mgnt_type_cd IS '코드관리유형코드';
COMMENT ON COLUMN tb_st_domain.std_stat_cd IS '표준상태코드';
COMMENT ON COLUMN tb_st_domain.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_st_domain.reg_user_no IS '등록사용자번호';
COMMENT ON COLUMN tb_st_domain.mod_dttm IS '수정일시';
COMMENT ON COLUMN tb_st_domain.mod_user_no IS '수정사용자번호';
COMMENT ON TABLE tb_st_domain IS '도메인';
COMMENT ON COLUMN tb_st_cd_valid_val.domain_no IS '도메인번호';
COMMENT ON COLUMN tb_st_cd_valid_val.cd_val IS '코드값';
COMMENT ON COLUMN tb_st_cd_valid_val.cd_nm IS '코드명';
COMMENT ON COLUMN tb_st_cd_valid_val.abbr_cd_nm IS '약어코드명';
COMMENT ON COLUMN tb_st_cd_valid_val.eng_cd_nm IS '영문코드명';
COMMENT ON COLUMN tb_st_cd_valid_val.sort_seqno IS '정렬순서';
COMMENT ON COLUMN tb_st_cd_valid_val.defin_cnts IS '정의내용';
COMMENT ON COLUMN tb_st_cd_valid_val.higher_domain_no IS '상위도메인번호';
COMMENT ON COLUMN tb_st_cd_valid_val.higher_cd_val IS '상위코드값';
COMMENT ON COLUMN tb_st_cd_valid_val.use_yn IS '사용여부';
COMMENT ON COLUMN tb_st_cd_valid_val.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_st_cd_valid_val.reg_user_no IS '등록사용자번호';
COMMENT ON COLUMN tb_st_cd_valid_val.mod_dttm IS '수정일시';
COMMENT ON COLUMN tb_st_cd_valid_val.mod_user_no IS '수정사용자번호';
COMMENT ON TABLE tb_st_cd_valid_val IS '코드유효값';
COMMENT ON COLUMN tb_st_trm.trm_no IS '용어번호';
COMMENT ON COLUMN tb_st_trm.co_id IS '회사ID';
COMMENT ON COLUMN tb_st_trm.trm_nm IS '용어명';
COMMENT ON COLUMN tb_st_trm.trm_eng_nm IS '용어영문명';
COMMENT ON COLUMN tb_st_trm.domain_no IS '도메인번호';
COMMENT ON COLUMN tb_st_trm.defin_cnts IS '정의내용';
COMMENT ON COLUMN tb_st_trm.std_stat_cd IS '표준상태코드';
COMMENT ON COLUMN tb_st_trm.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_st_trm.reg_user_no IS '등록사용자번호';
COMMENT ON COLUMN tb_st_trm.mod_dttm IS '수정일시';
COMMENT ON COLUMN tb_st_trm.mod_user_no IS '수정사용자번호';
COMMENT ON TABLE tb_st_trm IS '용어';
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
COMMENT ON COLUMN tb_st_trm_compo_word.trm_no IS '용어번호';
COMMENT ON COLUMN tb_st_trm_compo_word.compo_seqno IS '구성순번';
COMMENT ON COLUMN tb_st_trm_compo_word.word_no IS '단어번호';
COMMENT ON TABLE tb_st_trm_compo_word IS '용어구성단어';
COMMENT ON COLUMN tb_st_std_chg_hist.hist_no IS '이력번호';
COMMENT ON COLUMN tb_st_std_chg_hist.co_id IS '회사ID';
COMMENT ON COLUMN tb_st_std_chg_hist.std_sbj_sp_cd IS '표준대상구분코드';
COMMENT ON COLUMN tb_st_std_chg_hist.sbj_no IS '대상번호';
COMMENT ON COLUMN tb_st_std_chg_hist.cd_val IS '코드값';
COMMENT ON COLUMN tb_st_std_chg_hist.chg_itm_nm IS '변경항목명';
COMMENT ON COLUMN tb_st_std_chg_hist.chg_pre_cnts IS '변경전내용';
COMMENT ON COLUMN tb_st_std_chg_hist.chg_resn_cnts IS '변경사유내용';
COMMENT ON COLUMN tb_st_std_chg_hist.chg_user_no IS '변경사용자번호';
COMMENT ON COLUMN tb_st_std_chg_hist.chg_dttm IS '변경일시';
COMMENT ON COLUMN tb_st_std_chg_hist.rqt_no IS '신청번호';
COMMENT ON TABLE tb_st_std_chg_hist IS '표준변경이력';
COMMENT ON COLUMN tb_rq_rqt.rqt_no IS '신청번호';
COMMENT ON COLUMN tb_rq_rqt.co_id IS '회사ID';
COMMENT ON COLUMN tb_rq_rqt.rqt_kind_cd IS '신청종류코드';
COMMENT ON COLUMN tb_rq_rqt.rqt_sp_cd IS '신청구분코드';
COMMENT ON COLUMN tb_rq_rqt.rqt_stat_cd IS '신청상태코드';
COMMENT ON COLUMN tb_rq_rqt.rqt_user_no IS '신청사용자번호';
COMMENT ON COLUMN tb_rq_rqt.rqt_user_id IS '신청사용자ID';
COMMENT ON COLUMN tb_rq_rqt.rqt_user_nm IS '신청사용자명';
COMMENT ON COLUMN tb_rq_rqt.rqt_resn_cnts IS '신청사유내용';
COMMENT ON COLUMN tb_rq_rqt.rqt_dttm IS '신청일시';
COMMENT ON COLUMN tb_rq_rqt.proc_user_no IS '처리사용자번호';
COMMENT ON COLUMN tb_rq_rqt.proc_dttm IS '처리일시';
COMMENT ON COLUMN tb_rq_rqt.rfs_resn_cnts IS '반려사유내용';
COMMENT ON TABLE tb_rq_rqt IS '신청';
COMMENT ON COLUMN tb_rq_belon_rqt.rqt_no IS '신청번호';
COMMENT ON COLUMN tb_rq_belon_rqt.belon_no IS '소속번호';
COMMENT ON COLUMN tb_rq_belon_rqt.role_cd IS '롤코드';
COMMENT ON COLUMN tb_rq_belon_rqt.begin_dt IS '시작일자';
COMMENT ON COLUMN tb_rq_belon_rqt.end_dt IS '종료일자';
COMMENT ON COLUMN tb_rq_belon_rqt.give_role_cd IS '부여롤코드';
COMMENT ON COLUMN tb_rq_belon_rqt.give_begin_dt IS '부여시작일자';
COMMENT ON COLUMN tb_rq_belon_rqt.give_end_dt IS '부여종료일자';
COMMENT ON TABLE tb_rq_belon_rqt IS '소속신청';
COMMENT ON COLUMN tb_rq_word_rqt.rqt_no IS '신청번호';
COMMENT ON COLUMN tb_rq_word_rqt.word_no IS '단어번호';
COMMENT ON COLUMN tb_rq_word_rqt.word_kornm IS '단어한글명';
COMMENT ON COLUMN tb_rq_word_rqt.eng_abbr_nm IS '영문약어명';
COMMENT ON COLUMN tb_rq_word_rqt.eng_full_nm IS '영문정식명';
COMMENT ON COLUMN tb_rq_word_rqt.clswd_yn IS '분류어여부';
COMMENT ON COLUMN tb_rq_word_rqt.domain_clasf_cd IS '도메인분류코드';
COMMENT ON COLUMN tb_rq_word_rqt.defin_cnts IS '정의내용';
COMMENT ON TABLE tb_rq_word_rqt IS '단어신청';
COMMENT ON COLUMN tb_rq_word_rqt_fbword.rqt_no IS '신청번호';
COMMENT ON COLUMN tb_rq_word_rqt_fbword.fbword_nm IS '금칙어명';
COMMENT ON TABLE tb_rq_word_rqt_fbword IS '단어신청금칙어';
COMMENT ON COLUMN tb_rq_domain_rqt.rqt_no IS '신청번호';
COMMENT ON COLUMN tb_rq_domain_rqt.domain_no IS '도메인번호';
COMMENT ON COLUMN tb_rq_domain_rqt.domain_nm IS '도메인명';
COMMENT ON COLUMN tb_rq_domain_rqt.domain_grp_cd IS '도메인그룹코드';
COMMENT ON COLUMN tb_rq_domain_rqt.domain_clasf_cd IS '도메인분류코드';
COMMENT ON COLUMN tb_rq_domain_rqt.data_type_cd IS '데이터타입코드';
COMMENT ON COLUMN tb_rq_domain_rqt.domain_lenth IS '도메인길이';
COMMENT ON COLUMN tb_rq_domain_rqt.domain_scale IS '도메인소수자릿수';
COMMENT ON COLUMN tb_rq_domain_rqt.store_fmt_cnts IS '저장형식내용';
COMMENT ON COLUMN tb_rq_domain_rqt.expr_fmt_cnts IS '표현형식내용';
COMMENT ON COLUMN tb_rq_domain_rqt.unit_nm IS '단위명';
COMMENT ON COLUMN tb_rq_domain_rqt.alow_val_cnts IS '허용값내용';
COMMENT ON COLUMN tb_rq_domain_rqt.defin_cnts IS '정의내용';
COMMENT ON COLUMN tb_rq_domain_rqt.cd_mgnt_type_cd IS '코드관리유형코드';
COMMENT ON TABLE tb_rq_domain_rqt IS '도메인신청';
COMMENT ON COLUMN tb_rq_cd_val_rqt.rqt_no IS '신청번호';
COMMENT ON COLUMN tb_rq_cd_val_rqt.cd_val IS '코드값';
COMMENT ON COLUMN tb_rq_cd_val_rqt.cd_nm IS '코드명';
COMMENT ON COLUMN tb_rq_cd_val_rqt.use_yn IS '사용여부';
COMMENT ON TABLE tb_rq_cd_val_rqt IS '코드값신청';
COMMENT ON COLUMN tb_rq_trm_rqt.rqt_no IS '신청번호';
COMMENT ON COLUMN tb_rq_trm_rqt.trm_no IS '용어번호';
COMMENT ON COLUMN tb_rq_trm_rqt.trm_nm IS '용어명';
COMMENT ON COLUMN tb_rq_trm_rqt.trm_eng_nm IS '용어영문명';
COMMENT ON COLUMN tb_rq_trm_rqt.domain_no IS '도메인번호';
COMMENT ON COLUMN tb_rq_trm_rqt.defin_cnts IS '정의내용';
COMMENT ON TABLE tb_rq_trm_rqt IS '용어신청';
COMMENT ON COLUMN tb_rq_trm_rqt_compo_word.rqt_no IS '신청번호';
COMMENT ON COLUMN tb_rq_trm_rqt_compo_word.compo_seqno IS '구성순번';
COMMENT ON COLUMN tb_rq_trm_rqt_compo_word.word_no IS '단어번호';
COMMENT ON TABLE tb_rq_trm_rqt_compo_word IS '용어신청구성단어';
COMMENT ON COLUMN tb_sc_tbl.tbl_no IS '테이블번호';
COMMENT ON COLUMN tb_sc_tbl.sys_no IS '시스템번호';
COMMENT ON COLUMN tb_sc_tbl.tbl_nm IS '테이블명';
COMMENT ON COLUMN tb_sc_tbl.tbl_eng_nm IS '테이블영문명';
COMMENT ON COLUMN tb_sc_tbl.tbl_defin_cnts IS '테이블정의내용';
COMMENT ON COLUMN tb_sc_tbl.del_yn IS '삭제여부';
COMMENT ON COLUMN tb_sc_tbl.ver_no IS '버전번호';
COMMENT ON COLUMN tb_sc_tbl.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_sc_tbl.reg_user_no IS '등록사용자번호';
COMMENT ON COLUMN tb_sc_tbl.mod_dttm IS '수정일시';
COMMENT ON COLUMN tb_sc_tbl.mod_user_no IS '수정사용자번호';
COMMENT ON TABLE tb_sc_tbl IS '테이블';
COMMENT ON COLUMN tb_sc_column.column_no IS '컬럼번호';
COMMENT ON COLUMN tb_sc_column.tbl_no IS '테이블번호';
COMMENT ON COLUMN tb_sc_column.column_seqno IS '컬럼순번';
COMMENT ON COLUMN tb_sc_column.column_nm IS '컬럼명';
COMMENT ON COLUMN tb_sc_column.column_eng_nm IS '컬럼영문명';
COMMENT ON COLUMN tb_sc_column.trm_no IS '용어번호';
COMMENT ON COLUMN tb_sc_column.domain_no IS '도메인번호';
COMMENT ON COLUMN tb_sc_column.data_type_cd IS '데이터타입코드';
COMMENT ON COLUMN tb_sc_column.data_lenth IS '데이터길이';
COMMENT ON COLUMN tb_sc_column.data_scale IS '데이터소수자릿수';
COMMENT ON COLUMN tb_sc_column.pk_yn IS 'PK여부';
COMMENT ON COLUMN tb_sc_column.nn_yn IS 'NOTNULL여부';
COMMENT ON COLUMN tb_sc_column.base_val_cnts IS '기본값내용';
COMMENT ON COLUMN tb_sc_column.column_desc IS '컬럼설명';
COMMENT ON COLUMN tb_sc_column.nstd_cnts IS '비표준내용';
COMMENT ON COLUMN tb_sc_column.note_cnts IS '메모내용';
COMMENT ON COLUMN tb_sc_column.del_yn IS '삭제여부';
COMMENT ON COLUMN tb_sc_column.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_sc_column.reg_user_no IS '등록사용자번호';
COMMENT ON COLUMN tb_sc_column.mod_dttm IS '수정일시';
COMMENT ON COLUMN tb_sc_column.mod_user_no IS '수정사용자번호';
COMMENT ON TABLE tb_sc_column IS '컬럼';
COMMENT ON COLUMN tb_sc_temp_tbl.temp_tbl_no IS '임시테이블번호';
COMMENT ON COLUMN tb_sc_temp_tbl.sys_no IS '시스템번호';
COMMENT ON COLUMN tb_sc_temp_tbl.tbl_no IS '테이블번호';
COMMENT ON COLUMN tb_sc_temp_tbl.org_ver_no IS '원본버전번호';
COMMENT ON COLUMN tb_sc_temp_tbl.tbl_nm IS '테이블명';
COMMENT ON COLUMN tb_sc_temp_tbl.tbl_eng_nm IS '테이블영문명';
COMMENT ON COLUMN tb_sc_temp_tbl.tbl_defin_cnts IS '테이블정의내용';
COMMENT ON COLUMN tb_sc_temp_tbl.wrk_user_no IS '작업사용자번호';
COMMENT ON COLUMN tb_sc_temp_tbl.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_sc_temp_tbl.reg_user_no IS '등록사용자번호';
COMMENT ON COLUMN tb_sc_temp_tbl.mod_dttm IS '수정일시';
COMMENT ON COLUMN tb_sc_temp_tbl.mod_user_no IS '수정사용자번호';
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
COMMENT ON TABLE tb_sc_idx IS '인덱스';
COMMENT ON COLUMN tb_sc_idx.idx_no IS '인덱스번호';
COMMENT ON COLUMN tb_sc_idx.tbl_no IS '테이블번호';
COMMENT ON COLUMN tb_sc_idx.idx_eng_nm IS '인덱스영문명';
COMMENT ON COLUMN tb_sc_idx.uniq_yn IS '유일여부';
COMMENT ON COLUMN tb_sc_idx.idx_desc IS '인덱스설명';
COMMENT ON COLUMN tb_sc_idx.opt_memo_cnts IS '옵션메모내용';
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
COMMENT ON TABLE tb_sc_temp_tbl IS '임시테이블';
COMMENT ON COLUMN tb_sc_temp_column.temp_column_no IS '임시컬럼번호';
COMMENT ON COLUMN tb_sc_temp_column.temp_tbl_no IS '임시테이블번호';
COMMENT ON COLUMN tb_sc_temp_column.column_no IS '컬럼번호';
COMMENT ON COLUMN tb_sc_temp_column.column_seqno IS '컬럼순번';
COMMENT ON COLUMN tb_sc_temp_column.column_nm IS '컬럼명';
COMMENT ON COLUMN tb_sc_temp_column.column_eng_nm IS '컬럼영문명';
COMMENT ON COLUMN tb_sc_temp_column.trm_no IS '용어번호';
COMMENT ON COLUMN tb_sc_temp_column.domain_no IS '도메인번호';
COMMENT ON COLUMN tb_sc_temp_column.data_type_cd IS '데이터타입코드';
COMMENT ON COLUMN tb_sc_temp_column.data_lenth IS '데이터길이';
COMMENT ON COLUMN tb_sc_temp_column.data_scale IS '데이터소수자릿수';
COMMENT ON COLUMN tb_sc_temp_column.pk_yn IS 'PK여부';
COMMENT ON COLUMN tb_sc_temp_column.nn_yn IS 'NOTNULL여부';
COMMENT ON COLUMN tb_sc_temp_column.base_val_cnts IS '기본값내용';
COMMENT ON COLUMN tb_sc_temp_column.column_desc IS '컬럼설명';
COMMENT ON COLUMN tb_sc_temp_column.nstd_cnts IS '비표준내용';
COMMENT ON COLUMN tb_sc_temp_column.note_cnts IS '메모내용';
COMMENT ON COLUMN tb_sc_temp_column.del_yn IS '삭제여부';
COMMENT ON COLUMN tb_sc_temp_column.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_sc_temp_column.reg_user_no IS '등록사용자번호';
COMMENT ON COLUMN tb_sc_temp_column.mod_dttm IS '수정일시';
COMMENT ON COLUMN tb_sc_temp_column.mod_user_no IS '수정사용자번호';
COMMENT ON TABLE tb_sc_temp_column IS '임시컬럼';
COMMENT ON COLUMN tb_sc_wrk_user_chg_hist.hist_no IS '이력번호';
COMMENT ON COLUMN tb_sc_wrk_user_chg_hist.temp_tbl_no IS '임시테이블번호';
COMMENT ON COLUMN tb_sc_wrk_user_chg_hist.tbl_no IS '테이블번호';
COMMENT ON COLUMN tb_sc_wrk_user_chg_hist.sys_no IS '시스템번호';
COMMENT ON COLUMN tb_sc_wrk_user_chg_hist.tbl_nm IS '테이블명';
COMMENT ON COLUMN tb_sc_wrk_user_chg_hist.bfr_user_no IS '이전사용자번호';
COMMENT ON COLUMN tb_sc_wrk_user_chg_hist.new_user_no IS '신규사용자번호';
COMMENT ON COLUMN tb_sc_wrk_user_chg_hist.proc_user_no IS '처리사용자번호';
COMMENT ON COLUMN tb_sc_wrk_user_chg_hist.proc_dttm IS '처리일시';
COMMENT ON COLUMN tb_sc_wrk_user_chg_hist.chg_resn_cnts IS '변경사유내용';
COMMENT ON TABLE tb_sc_wrk_user_chg_hist IS '작업사용자변경이력';
COMMENT ON COLUMN tb_sc_temp_tbl_proc_hist.hist_no IS '이력번호';
COMMENT ON COLUMN tb_sc_temp_tbl_proc_hist.temp_tbl_no IS '임시테이블번호';
COMMENT ON COLUMN tb_sc_temp_tbl_proc_hist.tbl_no IS '테이블번호';
COMMENT ON COLUMN tb_sc_temp_tbl_proc_hist.sys_no IS '시스템번호';
COMMENT ON COLUMN tb_sc_temp_tbl_proc_hist.tbl_nm IS '테이블명';
COMMENT ON COLUMN tb_sc_temp_tbl_proc_hist.wrk_user_no IS '작업사용자번호';
COMMENT ON COLUMN tb_sc_temp_tbl_proc_hist.proc_sp_cd IS '처리구분코드';
COMMENT ON COLUMN tb_sc_temp_tbl_proc_hist.proc_user_no IS '처리사용자번호';
COMMENT ON COLUMN tb_sc_temp_tbl_proc_hist.proc_dttm IS '처리일시';
COMMENT ON TABLE tb_sc_temp_tbl_proc_hist IS '임시테이블처리이력';
COMMENT ON COLUMN tb_sc_tbl_chg_log.log_no IS '로그번호';
COMMENT ON COLUMN tb_sc_tbl_chg_log.tbl_no IS '테이블번호';
COMMENT ON COLUMN tb_sc_tbl_chg_log.chg_itm_nm IS '변경항목명';
COMMENT ON COLUMN tb_sc_tbl_chg_log.chg_pre_cnts IS '변경전내용';
COMMENT ON COLUMN tb_sc_tbl_chg_log.chg_user_no IS '변경사용자번호';
COMMENT ON COLUMN tb_sc_tbl_chg_log.chg_dttm IS '변경일시';
COMMENT ON TABLE tb_sc_tbl_chg_log IS '테이블변경로그';
COMMENT ON COLUMN tb_sc_column_chg_log.log_no IS '로그번호';
COMMENT ON COLUMN tb_sc_column_chg_log.column_no IS '컬럼번호';
COMMENT ON COLUMN tb_sc_column_chg_log.chg_itm_nm IS '변경항목명';
COMMENT ON COLUMN tb_sc_column_chg_log.chg_pre_cnts IS '변경전내용';
COMMENT ON COLUMN tb_sc_column_chg_log.chg_user_no IS '변경사용자번호';
COMMENT ON COLUMN tb_sc_column_chg_log.chg_dttm IS '변경일시';
COMMENT ON TABLE tb_sc_column_chg_log IS '컬럼변경로그';
COMMENT ON COLUMN tb_ad_recm.recm_no IS '권고번호';
COMMENT ON COLUMN tb_ad_recm.sys_no IS '시스템번호';
COMMENT ON COLUMN tb_ad_recm.tbl_no IS '테이블번호';
COMMENT ON COLUMN tb_ad_recm.column_no IS '컬럼번호';
COMMENT ON COLUMN tb_ad_recm.temp_tbl_no IS '임시테이블번호';
COMMENT ON COLUMN tb_ad_recm.temp_column_no IS '임시컬럼번호';
COMMENT ON COLUMN tb_ad_recm.sbj_tbl_nm IS '대상테이블명';
COMMENT ON COLUMN tb_ad_recm.sbj_column_nm IS '대상컬럼명';
COMMENT ON COLUMN tb_ad_recm.recm_kind_cd IS '권고종류코드';
COMMENT ON COLUMN tb_ad_recm.recm_cnts IS '권고내용';
COMMENT ON COLUMN tb_ad_recm.recm_stat_cd IS '권고상태코드';
COMMENT ON COLUMN tb_ad_recm.fin_sp_cd IS '완료구분코드';
COMMENT ON COLUMN tb_ad_recm.wrt_user_no IS '작성사용자번호';
COMMENT ON COLUMN tb_ad_recm.wrt_dttm IS '작성일시';
COMMENT ON COLUMN tb_ad_recm.proc_user_no IS '처리사용자번호';
COMMENT ON COLUMN tb_ad_recm.proc_begin_dttm IS '처리시작일시';
COMMENT ON COLUMN tb_ad_recm.fin_user_no IS '완료사용자번호';
COMMENT ON COLUMN tb_ad_recm.fin_dttm IS '완료일시';
COMMENT ON TABLE tb_ad_recm IS '권고';

-- ===== 엑셀 업로드 (2026-12-06) =====
ALTER SEQUENCE sq_ad_xls_upld OWNED BY tb_ad_xls_upld.upld_no;
ALTER SEQUENCE sq_ad_file_dnld OWNED BY tb_ad_file_dnld.dnld_no;
ALTER SEQUENCE sq_ad_xls_err OWNED BY tb_ad_xls_err.err_no;
ALTER TABLE tb_ad_xls_upld ADD CONSTRAINT fk_ad_xls_upld_co_id FOREIGN KEY (co_id) REFERENCES tb_us_co (co_id);
ALTER TABLE tb_ad_xls_upld ADD CONSTRAINT fk_ad_xls_upld_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_ad_file_dnld ADD CONSTRAINT fk_ad_file_dnld_co_id FOREIGN KEY (co_id) REFERENCES tb_us_co (co_id);
ALTER TABLE tb_ad_file_dnld ADD CONSTRAINT fk_ad_file_dnld_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
ALTER TABLE tb_ad_xls_err ADD CONSTRAINT fk_ad_xls_err_upld_no FOREIGN KEY (upld_no) REFERENCES tb_ad_xls_upld (upld_no);
ALTER TABLE tb_ad_xls_err ADD CONSTRAINT fk_ad_xls_err_reg_user_no FOREIGN KEY (reg_user_no) REFERENCES tb_us_user (user_no);
CREATE INDEX ix_ad_xls_upld_co_id_reg_dttm ON tb_ad_xls_upld (co_id, reg_dttm);
CREATE INDEX ix_ad_file_dnld_co_id_reg_dttm ON tb_ad_file_dnld (co_id, reg_dttm);
CREATE INDEX ix_ad_xls_err_upld_no ON tb_ad_xls_err (upld_no);

COMMENT ON TABLE tb_ad_file_dnld IS '파일 다운로드 이력';
COMMENT ON COLUMN tb_ad_file_dnld.dnld_no IS '다운로드번호';
COMMENT ON COLUMN tb_ad_file_dnld.co_id IS '회사ID';
COMMENT ON COLUMN tb_ad_file_dnld.trgt_sp_cd IS '대상구분코드';
COMMENT ON COLUMN tb_ad_file_dnld.file_nm IS '파일명';
COMMENT ON COLUMN tb_ad_file_dnld.tot_cnt IS '전체건수';
COMMENT ON COLUMN tb_ad_file_dnld.prps_cnts IS '목적내용';
COMMENT ON COLUMN tb_ad_file_dnld.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_ad_file_dnld.reg_user_no IS '등록자번호';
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
COMMENT ON COLUMN tb_ad_xls_err.rsn_sp_cd IS '사유구분코드';
COMMENT ON COLUMN tb_ad_xls_err.rvw_cnts IS '검토내용';
COMMENT ON COLUMN tb_ad_xls_err.row_json IS '원본행';
COMMENT ON COLUMN tb_ad_xls_err.reg_dttm IS '등록일시';
COMMENT ON COLUMN tb_ad_xls_err.reg_user_no IS '등록자번호';


COMMIT;
