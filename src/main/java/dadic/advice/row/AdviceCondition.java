package dadic.advice.row;

/** 권고 조회 조건. 조회 범위는 늘 요청한 사용자의 유효한 소속 안이다 */
public class AdviceCondition {

    public Long userNo;
    public boolean admin;
    public String today;
    public String coId;
    public Long recmNo;
    public Long tblNo;
    public Long tempTblNo;
    public String tableName;
    public String status;
    public boolean openOnly;
    public int limit;
    public long offset;
}
