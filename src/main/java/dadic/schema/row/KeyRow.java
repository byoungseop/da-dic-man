package dadic.schema.row;

/** 인덱스와 외래키가 함께 쓴다 */
public class KeyRow {

    public Long keyNo;
    public Long tblNo;
    public String keyEngNm;
    public String uniqYn;
    public String optMemoCnts;
    public Long refTblNo;
    public String delRuleCd;
    public String keyDesc;
}
