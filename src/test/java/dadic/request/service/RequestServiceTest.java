package dadic.request.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.security.ViewContext;
import dadic.common.security.ViewContext.CompanyItem;
import dadic.request.mapper.RequestMapper;
import dadic.request.row.RequestRow;
import dadic.request.service.RequestService.Decision;
import dadic.user.mapper.BelonMapper;
import dadic.user.mapper.UserMapper;
import dadic.user.row.BelonRow;
import dadic.user.row.UserRow;

class RequestServiceTest {

    private RequestMapper requestMapper;
    private UserMapper userMapper;
    private BelonMapper belonMapper;
    private RequestService service;

    @BeforeEach
    void setUp() {
        requestMapper = mock(RequestMapper.class);
        userMapper = mock(UserMapper.class);
        belonMapper = mock(BelonMapper.class);
        Clock clock = Clock.fixed(Instant.parse("2026-12-02T00:00:00Z"), ZoneId.of("Asia/Seoul"));
        service = new RequestService(requestMapper, userMapper, belonMapper, mock(StandardRequestService.class), clock);
    }

    private ViewContext viewer(Long userNo, String role, String coId) {
        return new ViewContext(userNo, "who@company.com", "처리자", false, role, coId, "회사",
                List.of(new CompanyItem(coId, "회사")), List.of(), Set.of(), "/approvals");
    }

    private RequestRow request(String kind, String roleCd, Long applicant) {
        RequestRow row = new RequestRow();
        row.rqtNo = 100L;
        row.coId = "ACME";
        row.rqtKindCd = kind;
        row.rqtStatCd = RequestRow.STAT_WAIT;
        row.rqtUserNo = applicant;
        row.rqtUserId = "new@company.com";
        row.rqtUserNm = "신청자";
        row.rqtDttm = LocalDateTime.of(2026, 12, 1, 10, 0);
        row.roleCd = roleCd;
        row.beginDt = "20261202";
        row.endDt = "20261231";
        return row;
    }

    private UserRow user(Long userNo, String status) {
        UserRow user = new UserRow();
        user.userNo = userNo;
        user.userStatCd = status;
        return user;
    }

    private void stubDetail(RequestRow row) {
        when(requestMapper.lockDetail(row.rqtNo)).thenReturn(row);
        when(requestMapper.findDetail(row.rqtNo)).thenReturn(row);
    }

    private HttpStatus statusOf(ResponseStatusException e) {
        return HttpStatus.valueOf(e.getStatusCode().value());
    }

    @Test
    void approverCannotProcessOwnRequest() {
        stubDetail(request("CO_ADD", "USER", 7L));

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> service.decide(
                viewer(7L, "APPROVER", "ACME"), 100L, new Decision("APPROVED", "USER", "2026-12-02", "2026-12-31", null)));

        assertEquals(HttpStatus.FORBIDDEN, statusOf(e));
        verify(requestMapper, never()).markProcessed(anyLong(), anyString(), anyLong(), any(), any());
    }

    @Test
    void approverCannotProcessApproverRoleRequest() {
        stubDetail(request("SIGNUP", "APPROVER", 8L));

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> service.decide(
                viewer(7L, "APPROVER", "ACME"), 100L, new Decision("APPROVED", "APPROVER", "2026-12-02", "2026-12-31", null)));

        assertEquals(HttpStatus.FORBIDDEN, statusOf(e));
    }

    @Test
    void approverCannotProcessOtherCompanyRequest() {
        stubDetail(request("SIGNUP", "USER", 8L));

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> service.decide(
                viewer(7L, "APPROVER", "OTHER"), 100L, new Decision("APPROVED", "USER", "2026-12-02", "2026-12-31", null)));

        assertEquals(HttpStatus.FORBIDDEN, statusOf(e));
    }

    @Test
    void alreadyProcessedRequestIsConflict() {
        RequestRow row = request("SIGNUP", "USER", 8L);
        row.rqtStatCd = RequestRow.STAT_APPROVED;
        stubDetail(row);

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> service.decide(
                viewer(7L, "ADMIN", "ITM"), 100L, new Decision("APPROVED", "USER", "2026-12-02", "2026-12-31", null)));

        assertEquals(HttpStatus.CONFLICT, statusOf(e));
    }

    @Test
    void rejectNeedsReason() {
        stubDetail(request("SIGNUP", "USER", 8L));

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.decide(viewer(7L, "ADMIN", "ITM"), 100L, new Decision("REJECTED", null, null, null, "  ")));

        assertEquals(HttpStatus.BAD_REQUEST, statusOf(e));
        verify(requestMapper, never()).markProcessed(anyLong(), anyString(), anyLong(), any(), any());
    }

    @Test
    void rejectingSignupMarksAccountRejected() {
        stubDetail(request("SIGNUP", "USER", 8L));
        when(userMapper.lockByNo(8L)).thenReturn(user(8L, UserRow.STAT_PENDING));

        service.decide(viewer(7L, "ADMIN", "ITM"), 100L, new Decision("REJECTED", null, null, null, "회사 확인 불가"));

        verify(userMapper).reject(eq(8L), eq(7L), any());
        verify(requestMapper).markProcessed(eq(100L), eq("REJECTED"), eq(7L), any(), eq("회사 확인 불가"));
    }

    @Test
    void rejectingCompanyAddLeavesAccountAlone() {
        stubDetail(request("CO_ADD", "USER", 8L));

        service.decide(viewer(7L, "ADMIN", "ITM"), 100L, new Decision("REJECTED", null, null, null, "사유"));

        verify(userMapper, never()).reject(anyLong(), anyLong(), any());
        verify(requestMapper).markProcessed(eq(100L), eq("REJECTED"), eq(7L), any(), eq("사유"));
    }

    @Test
    void approvingSignupActivatesAccountAndCreatesMembershipWithHistory() {
        stubDetail(request("SIGNUP", "USER", 8L));
        when(userMapper.lockByNo(8L)).thenReturn(user(8L, UserRow.STAT_PENDING));
        Mockito.doAnswer(call -> {
            BelonRow row = call.getArgument(0);
            row.belonNo = 55L;
            return 1;
        }).when(belonMapper).insertBelon(any(), anyLong(), any());

        service.decide(viewer(7L, "APPROVER", "ACME"), 100L, new Decision("APPROVED", "USER", "2026-12-02", "2026-12-20", null));

        verify(userMapper).activate(eq(8L), eq(7L), any());
        verify(belonMapper).insertBelon(any(), eq(7L), any());
        verify(belonMapper).insertHist(eq(55L), eq(100L), any());
        verify(requestMapper).saveGrant(100L, "USER", "20261202", "20261220");
        verify(requestMapper).markProcessed(eq(100L), eq("APPROVED"), eq(7L), any(), any());
    }

    @Test
    void approverCannotGrantApproverRole() {
        stubDetail(request("SIGNUP", "USER", 8L));
        when(userMapper.lockByNo(8L)).thenReturn(user(8L, UserRow.STAT_PENDING));

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> service.decide(
                viewer(7L, "APPROVER", "ACME"), 100L, new Decision("APPROVED", "APPROVER", "2026-12-02", "2026-12-20", null)));

        assertEquals(HttpStatus.BAD_REQUEST, statusOf(e));
        verify(userMapper, never()).activate(anyLong(), anyLong(), any());
    }

    @Test
    void endDateBeforeTodayIsRefused() {
        stubDetail(request("SIGNUP", "USER", 8L));
        when(userMapper.lockByNo(8L)).thenReturn(user(8L, UserRow.STAT_PENDING));

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> service.decide(
                viewer(7L, "ADMIN", "ITM"), 100L, new Decision("APPROVED", "USER", "2026-11-01", "2026-12-01", null)));

        assertEquals(HttpStatus.BAD_REQUEST, statusOf(e));
    }

    @Test
    void signupNotPendingAnymoreIsConflict() {
        stubDetail(request("SIGNUP", "USER", 8L));
        when(userMapper.lockByNo(8L)).thenReturn(user(8L, UserRow.STAT_ACTIVE));

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> service.decide(
                viewer(7L, "ADMIN", "ITM"), 100L, new Decision("APPROVED", "USER", "2026-12-02", "2026-12-20", null)));

        assertEquals(HttpStatus.CONFLICT, statusOf(e));
    }

    @Test
    void companyAddIsConflictWhenAlreadyMember() {
        stubDetail(request("CO_ADD", "USER", 8L));
        when(userMapper.lockByNo(8L)).thenReturn(user(8L, UserRow.STAT_ACTIVE));
        when(belonMapper.findUnreleased(8L, "ACME")).thenReturn(new BelonRow());

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> service.decide(
                viewer(7L, "ADMIN", "ITM"), 100L, new Decision("APPROVED", "USER", "2026-12-02", "2026-12-20", null)));

        assertEquals(HttpStatus.CONFLICT, statusOf(e));
    }

    @Test
    void extensionMustEndLaterThanCurrentEnd() {
        RequestRow row = request("DUR_EXTEND", "USER", 8L);
        row.belonNo = 55L;
        stubDetail(row);
        when(userMapper.lockByNo(8L)).thenReturn(user(8L, UserRow.STAT_ACTIVE));
        BelonRow belon = new BelonRow();
        belon.belonNo = 55L;
        belon.userNo = 8L;
        belon.roleCd = "USER";
        belon.beginDt = "20261101";
        belon.endDt = "20261231";
        belon.relesYn = "N";
        when(belonMapper.lockById(55L)).thenReturn(belon);

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> service.decide(
                viewer(7L, "ADMIN", "ITM"), 100L, new Decision("APPROVED", null, null, "2026-12-31", null)));

        assertEquals(HttpStatus.BAD_REQUEST, statusOf(e));
        verify(belonMapper, never()).updateEnd(anyLong(), anyString(), anyLong(), any());
    }

    @Test
    void extensionKeepsRoleAndOnlyMovesEndDate() {
        RequestRow row = request("DUR_EXTEND", "USER", 8L);
        row.belonNo = 55L;
        stubDetail(row);
        when(userMapper.lockByNo(8L)).thenReturn(user(8L, UserRow.STAT_ACTIVE));
        BelonRow belon = new BelonRow();
        belon.belonNo = 55L;
        belon.userNo = 8L;
        belon.roleCd = "USER";
        belon.beginDt = "20261101";
        belon.endDt = "20261231";
        belon.relesYn = "N";
        when(belonMapper.lockById(55L)).thenReturn(belon);

        service.decide(viewer(7L, "ADMIN", "ITM"), 100L, new Decision("APPROVED", "APPROVER", "2030-01-01", "2027-03-31", null));

        verify(belonMapper).updateEnd(eq(55L), eq("20270331"), eq(7L), any());
        verify(belonMapper).insertHist(eq(55L), eq(100L), any());
        verify(belonMapper, never()).insertBelon(any(), anyLong(), any());
        verify(requestMapper).saveGrant(100L, "USER", "20261101", "20270331");
    }

    @Test
    void extensionOfReleasedMembershipIsConflict() {
        RequestRow row = request("DUR_EXTEND", "USER", 8L);
        row.belonNo = 55L;
        stubDetail(row);
        when(userMapper.lockByNo(8L)).thenReturn(user(8L, UserRow.STAT_ACTIVE));
        BelonRow belon = new BelonRow();
        belon.belonNo = 55L;
        belon.userNo = 8L;
        belon.roleCd = "USER";
        belon.endDt = "20261231";
        belon.relesYn = "Y";
        when(belonMapper.lockById(55L)).thenReturn(belon);

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> service.decide(
                viewer(7L, "ADMIN", "ITM"), 100L, new Decision("APPROVED", null, null, "2027-03-31", null)));

        assertEquals(HttpStatus.CONFLICT, statusOf(e));
    }
}
