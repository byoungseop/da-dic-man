package dadic.schema.row;

/** 컬럼을 쓰는 인덱스(INDEX), 외래키(FK), 그 컬럼을 참조하는 외래키(REF) */
public class KeyUsageRow {

    public Long columnNo;
    public String kind;
    public String keyEngNm;
    public String tblEngNm;
    public String delRuleCd;
}
