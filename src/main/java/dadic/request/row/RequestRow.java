package dadic.request.row;

import java.time.LocalDateTime;

public class RequestRow {

    public static final String KIND_WORD = "WORD";
    public static final String KIND_DOMAIN = "DOMAIN";
    public static final String KIND_TERM = "TERM";
    public static final String KIND_SIGNUP = "SIGNUP";
    public static final String KIND_CO_ADD = "CO_ADD";
    public static final String KIND_EXTEND = "DUR_EXTEND";
    public static final String SP_REGISTER = "REGISTER";
    public static final String SP_CHANGE = "CHANGE";
    public static final String STAT_WAIT = "WAIT";
    public static final String STAT_APPROVED = "APPROVED";
    public static final String STAT_REJECTED = "REJECTED";
    public static final String STAT_CANCELED = "CANCELED";

    public Long rqtNo;
    public String rqtResnCnts;
    public String targetNm;
    public boolean bundle;
    public String coId;
    public String coNm;
    public String rqtKindCd;
    public String rqtSpCd;
    public String rqtStatCd;
    public Long rqtUserNo;
    public String rqtUserId;
    public String rqtUserNm;
    public LocalDateTime rqtDttm;
    public Long procUserNo;
    public String procUserNm;
    public LocalDateTime procDttm;
    public String rfsResnCnts;

    public Long belonNo;
    public String roleCd;
    public String beginDt;
    public String endDt;
    public String giveRoleCd;
    public String giveBeginDt;
    public String giveEndDt;
}
