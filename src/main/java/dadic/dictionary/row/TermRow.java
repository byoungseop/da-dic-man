package dadic.dictionary.row;

import java.time.LocalDateTime;

public class TermRow {

    public static final String STAT_ACTIVE = "ACTIVE";
    public static final String STAT_UNUSABLE = "UNUSABLE";
    public static final String STAT_DISCARDED = "DISCARDED";
    public static final String STAT_WAIT = "WAIT";

    public Long trmNo;
    public String coId;
    public String trmNm;
    public String trmEngNm;
    public Long domainNo;
    public String definCnts;
    public String stdStatCd;
    public LocalDateTime regDttm;
    public LocalDateTime modDttm;
    public String domainNm;
    public String dataTypeCd;
    public String dataTypeNm;
    public Integer domainLenth;
    public Integer domainScale;
    public Integer usageCount;

    public String version() {
        return (modDttm != null ? modDttm : regDttm).toString();
    }
}
