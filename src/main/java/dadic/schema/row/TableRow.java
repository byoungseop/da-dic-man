package dadic.schema.row;

import java.time.LocalDateTime;

/** 등록 테이블과 임시 테이블이 함께 쓴다 */
public class TableRow {

    public Long tblNo;
    public Long tempTblNo;
    public Long sysNo;
    public String sysNm;
    public String coId;
    public String tblNm;
    public String tblEngNm;
    public String tblDefinCnts;
    public String delYn;
    public Long verNo;
    public Long orgVerNo;
    public Long wrkUserNo;
    public String wrkUserNm;
    public String modUserNm;
    public LocalDateTime regDttm;
    public LocalDateTime modDttm;
    public String status;
    public Integer columnCount;
    public Integer nonStandardCount;
    public Integer indexCount;
    public Integer foreignKeyCount;
}
