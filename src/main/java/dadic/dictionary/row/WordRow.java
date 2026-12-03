package dadic.dictionary.row;

import java.time.LocalDateTime;

public class WordRow {

    public static final String STAT_ACTIVE = "ACTIVE";
    public static final String STAT_DISCARDED = "DISCARDED";

    public Long wordNo;
    public String coId;
    public String wordKornm;
    public String engAbbrNm;
    public String engFullNm;
    public String clswdYn;
    public String definCnts;
    public Integer frstSeqno;
    public String stdStatCd;
    public LocalDateTime regDttm;
    public LocalDateTime modDttm;
    public Integer usageCount;

    public String version() {
        return (modDttm != null ? modDttm : regDttm).toString();
    }
}
