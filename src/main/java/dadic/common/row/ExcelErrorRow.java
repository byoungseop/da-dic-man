package dadic.common.row;

import java.time.LocalDateTime;

public class ExcelErrorRow {

    public static final String RESULT_TEMP_SAVED = "TEMP_SAVED";
    public static final String RESULT_EXCLUDED = "EXCLUDED";
    public static final String RESULT_SKIPPED = "SKIPPED";

    public Long errNo;
    public Long upldNo;
    public int rowNo;
    public String workSpNm;
    public String rsltCd;
    public String rvwCnts;
    public String rowJson;
    public LocalDateTime regDttm;
    public Long regUserNo;
}
