package dadic.dictionary.row;

import java.time.LocalDateTime;

public class StdDomainRow {

    public static final String GROUP_CODE = "CODE";

    public Long domainNo;
    public String coId;
    public String domainNm;
    public String domainGrpCd;
    public String domainGrpNm;
    public String domainClasfCd;
    public String domainClasfNm;
    public String dataTypeCd;
    public String dataTypeNm;
    public Integer domainLenth;
    public Integer domainScale;
    public String storeFmtCnts;
    public String exprFmtCnts;
    public String unitNm;
    public String alowValCnts;
    public String definCnts;
    public String cdMgntTypeCd;
    public String stdStatCd;
    public LocalDateTime regDttm;
    public LocalDateTime modDttm;
    public Integer usageCount;
    public String cdMgntTypeNm;
    public Integer valueCount;

    public String version() {
        return (modDttm != null ? modDttm : regDttm).toString();
    }

    public static String format(String typeNm, Integer length, Integer precision) {
        if (length == null) {
            return typeNm;
        }
        return typeNm + "(" + length + (precision == null ? "" : "," + precision) + ")";
    }
}
