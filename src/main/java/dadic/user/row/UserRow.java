package dadic.user.row;

import java.time.LocalDateTime;

public class UserRow {

    public static final String STAT_PENDING = "PENDING";
    public static final String STAT_ACTIVE = "ACTIVE";
    public static final String STAT_REJECTED = "REJECTED";

    public Long userNo;
    public String userId;
    public String userNm;
    public String passwdHashVal;
    public String userStatCd;
    public Integer loginFailNum;
    public String lckYn;
    public String passwdChgNeedYn;
    public LocalDateTime lastLoginDttm;
    public LocalDateTime regDttm;
    public Long regUserNo;

    public boolean isLocked() {
        return "Y".equals(lckYn);
    }
}
