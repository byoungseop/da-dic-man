package dadic.dictionary.row;

import java.time.LocalDateTime;

public class BisTermRow {

    public Long bisTrmNo;
    public String coId;
    public String bisTrmNm;
    public String engFullNm;
    public String aliasNm;
    public String useYn;
    public String definCnts;
    public LocalDateTime regDttm;
    public LocalDateTime modDttm;

    public String version() {
        return (modDttm != null ? modDttm : regDttm).toString();
    }
}
