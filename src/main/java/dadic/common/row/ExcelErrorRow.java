package dadic.common.row;

import java.time.LocalDateTime;

public class ExcelErrorRow {

    public static final String RESULT_TEMP_SAVED = "TEMP_SAVED";
    public static final String RESULT_EXCLUDED = "EXCLUDED";
    public static final String RESULT_SKIPPED = "SKIPPED";

    public static final String REASON_TABLE_OTHER = "TABLE_OTHER";
    public static final String REASON_NO_CHANGE = "NO_CHANGE";
    public static final String REASON_WORK = "WORK";
    public static final String REASON_REQUIRED = "REQUIRED";
    public static final String REASON_DUPLICATE = "DUPLICATE";
    public static final String REASON_REFERENCE = "REFERENCE";
    public static final String REASON_STANDARD = "STANDARD";

    public Long errNo;
    public Long upldNo;
    public int rowNo;
    public String workSpNm;
    public String rsltCd;
    public String rsnSpCd;
    public String rvwCnts;
    public String rowJson;
    public LocalDateTime regDttm;
    public Long regUserNo;
}
