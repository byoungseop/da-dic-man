package dadic.user.row;

import java.time.LocalDateTime;

public class SystemRow {

    public Long sysNo;
    public String coId;
    public String sysNm;
    public String dbmsCd;
    public LocalDateTime regDttm;
    public LocalDateTime modDttm;

    public String version() {
        return (modDttm != null ? modDttm : regDttm).toString();
    }
}
