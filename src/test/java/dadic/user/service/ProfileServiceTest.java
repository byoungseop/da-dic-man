package dadic.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.security.ViewContext;
import dadic.request.mapper.RequestMapper;
import dadic.request.row.RequestRow;
import dadic.user.mapper.BelonMapper;
import dadic.user.mapper.CompanyMapper;
import dadic.user.mapper.UserMapper;
import dadic.user.row.BelonRow;
import dadic.user.row.CompanyRow;
import dadic.user.row.UserRow;
import dadic.user.service.ProfileService.CompanyRequestForm;
import dadic.user.service.ProfileService.ExtensionRequestForm;
import dadic.user.service.ProfileService.Outcome;
import dadic.user.service.ProfileService.PasswordForm;
import dadic.user.service.ProfileService.PasswordResult;

class ProfileServiceTest {

    private static final String CURRENT = "Passw0rd!x";

    private UserMapper userMapper;
    private BelonMapper belonMapper;
    private CompanyMapper companyMapper;
    private RequestMapper requestMapper;
    private BCryptPasswordEncoder encoder;
    private ProfileService service;
    private ViewContext context;
    private UserRow user;

    @BeforeEach
    void setUp() {
        userMapper = mock(UserMapper.class);
        belonMapper = mock(BelonMapper.class);
        companyMapper = mock(CompanyMapper.class);
        requestMapper = mock(RequestMapper.class);
        encoder = new BCryptPasswordEncoder(4);
        Clock clock = Clock.fixed(Instant.parse("2026-12-02T00:00:00Z"), ZoneId.of("Asia/Seoul"));
        service = new ProfileService(userMapper, belonMapper, companyMapper, requestMapper, encoder, clock);
        context = new ViewContext(5L, "me@company.com", "나", false, "USER", "ACME", "회사", List.of(), List.of(), Set.of(),
                "/profile");
        user = new UserRow();
        user.userNo = 5L;
        user.userId = "me@company.com";
        user.userNm = "나";
        user.userStatCd = UserRow.STAT_ACTIVE;
        user.passwdHashVal = encoder.encode(CURRENT);
        when(userMapper.lockByNo(5L)).thenReturn(user);
    }

    private HttpStatus statusOf(ResponseStatusException e) {
        return HttpStatus.valueOf(e.getStatusCode().value());
    }

    @Test
    void wrongCurrentPasswordCountsAsFailure() {
        when(userMapper.findByNo(5L)).thenReturn(user);

        PasswordResult result = service.changePassword(context, new PasswordForm("nope", "Newpass1!", "Newpass1!"));

        assertEquals(Outcome.WRONG_CURRENT, result.outcome());
        verify(userMapper).increaseFail(5L, 5);
        verify(userMapper, never()).changePassword(anyLong(), anyString(), any());
    }

    @Test
    void fifthFailureReportsLocked() {
        UserRow locked = new UserRow();
        locked.lckYn = "Y";
        when(userMapper.findByNo(5L)).thenReturn(locked);

        PasswordResult result = service.changePassword(context, new PasswordForm("nope", "Newpass1!", "Newpass1!"));

        assertEquals(Outcome.LOCKED, result.outcome());
    }

    @Test
    void newPasswordMustDifferFromCurrent() {
        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.changePassword(context, new PasswordForm(CURRENT, CURRENT, CURRENT)));

        assertEquals(HttpStatus.BAD_REQUEST, statusOf(e));
        verify(userMapper, never()).changePassword(anyLong(), anyString(), any());
    }

    @Test
    void newPasswordMustFollowRulesAndMatchConfirmation() {
        assertThrows(ResponseStatusException.class,
                () -> service.changePassword(context, new PasswordForm(CURRENT, "weak", "weak")));
        assertThrows(ResponseStatusException.class,
                () -> service.changePassword(context, new PasswordForm(CURRENT, "Newpass1!", "Newpass1?")));
        verify(userMapper, never()).changePassword(anyLong(), anyString(), any());
    }

    @Test
    void changeStoresOnlyTheHash() {
        PasswordResult result = service.changePassword(context, new PasswordForm(CURRENT, "Newpass1!", "Newpass1!"));

        assertEquals(Outcome.CHANGED, result.outcome());
        assertNotNull(result.newHash());
        verify(userMapper).changePassword(eq(5L), Mockito.argThat(h -> !h.contains("Newpass1!")), any());
    }

    @Test
    void companyRequestIsRefusedWhileAnotherIsWaiting() {
        when(companyMapper.findById("OTHER")).thenReturn(new CompanyRow());
        when(requestMapper.countWaitingBelonRequests(5L, "OTHER")).thenReturn(1);

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> service.requestCompany(context,
                new CompanyRequestForm("OTHER", "USER", "2026-12-02", "2026-12-31")));

        assertEquals(HttpStatus.CONFLICT, statusOf(e));
        verify(requestMapper, never()).insertRequest(any());
    }

    @Test
    void companyRequestIsRefusedWhenAlreadyMember() {
        when(companyMapper.findById("OTHER")).thenReturn(new CompanyRow());
        when(belonMapper.findUnreleased(5L, "OTHER")).thenReturn(new BelonRow());

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> service.requestCompany(context,
                new CompanyRequestForm("OTHER", "USER", "2026-12-02", "2026-12-31")));

        assertEquals(HttpStatus.CONFLICT, statusOf(e));
    }

    @Test
    void companyRequestCannotAskForAdmin() {
        when(companyMapper.findById("OTHER")).thenReturn(new CompanyRow());

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> service.requestCompany(context,
                new CompanyRequestForm("OTHER", "ADMIN", "2026-12-02", "2026-12-31")));

        assertEquals(HttpStatus.BAD_REQUEST, statusOf(e));
    }

    @Test
    void companyRequestSavesRequestAndMembershipRequest() {
        when(companyMapper.findById("OTHER")).thenReturn(new CompanyRow());
        Mockito.doAnswer(call -> {
            RequestRow row = call.getArgument(0);
            row.rqtNo = 31L;
            return 1;
        }).when(requestMapper).insertRequest(any());

        service.requestCompany(context, new CompanyRequestForm("OTHER", "USER", "2026-12-02", "2026-12-31"));

        verify(requestMapper).insertRequest(Mockito.argThat(r -> "CO_ADD".equals(r.rqtKindCd) && "OTHER".equals(r.coId)
                && "WAIT".equals(r.rqtStatCd) && r.rqtUserNo == 5L));
        verify(requestMapper).insertBelonRequest(31L, null, "USER", "20261202", "20261231");
    }

    private BelonRow belon(String role, String end) {
        BelonRow belon = new BelonRow();
        belon.belonNo = 12L;
        belon.userNo = 5L;
        belon.coId = "ACME";
        belon.roleCd = role;
        belon.beginDt = "20261101";
        belon.endDt = end;
        belon.relesYn = "N";
        return belon;
    }

    @Test
    void extensionMustBeLaterThanCurrentEndDate() {
        when(belonMapper.lockById(12L)).thenReturn(belon("USER", "20261231"));

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.requestExtension(context, new ExtensionRequestForm(12L, "2026-12-31")));

        assertEquals(HttpStatus.BAD_REQUEST, statusOf(e));
    }

    @Test
    void extensionOfAnotherUsersMembershipIsRefused() {
        BelonRow other = belon("USER", "20261231");
        other.userNo = 99L;
        when(belonMapper.lockById(12L)).thenReturn(other);

        assertThrows(ResponseStatusException.class,
                () -> service.requestExtension(context, new ExtensionRequestForm(12L, "2027-06-30")));
    }

    @Test
    void adminMembershipCannotBeExtendedByRequest() {
        when(belonMapper.lockById(12L)).thenReturn(belon("ADMIN", "99991231"));

        assertThrows(ResponseStatusException.class,
                () -> service.requestExtension(context, new ExtensionRequestForm(12L, "2027-06-30")));
    }

    @Test
    void extensionKeepsCurrentRoleAndBeginDate() {
        when(belonMapper.lockById(12L)).thenReturn(belon("APPROVER", "20261231"));
        Mockito.doAnswer(call -> {
            RequestRow row = call.getArgument(0);
            row.rqtNo = 41L;
            return 1;
        }).when(requestMapper).insertRequest(any());

        service.requestExtension(context, new ExtensionRequestForm(12L, "2027-06-30"));

        verify(requestMapper).insertRequest(Mockito.argThat(r -> "DUR_EXTEND".equals(r.rqtKindCd) && "ACME".equals(r.coId)));
        verify(requestMapper).insertBelonRequest(41L, 12L, "APPROVER", "20261101", "20270630");
    }
}
