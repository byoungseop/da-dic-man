package dadic.dictionary.row;

import java.time.LocalDateTime;

public class WordRow {

    public static final String STAT_ACTIVE = "ACTIVE";
    public static final String STAT_DISCARDED = "DISCARDED";
    public static final String STAT_WAIT = "WAIT";

    public Long wordNo;
    public String coId;
    public String wordKornm;
    public String engAbbrNm;
    public String engFullNm;
    public String clswdYn;
    public String domainClasfCd;
    public String domainClasfNm;
    public String definCnts;
    public String synonymNms;
    public Integer frstSeqno;
    public String stdStatCd;
    public LocalDateTime regDttm;
    public LocalDateTime modDttm;
    public Integer usageCount;

    public String version() {
        return (modDttm != null ? modDttm : regDttm).toString();
    }
}
