package dadic.user;

import java.time.LocalDateTime;

public class CompanyRow {

    public String coId;
    public String coNm;
    public LocalDateTime regDttm;
    public LocalDateTime modDttm;

    public String version() {
        return (modDttm != null ? modDttm : regDttm).toString();
    }
}
