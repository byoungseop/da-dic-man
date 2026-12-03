package dadic.command.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.Mockito;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import dadic.command.service.AdminCommandService.ApplyResult;
import dadic.command.service.AdminCommandService.Kind;
import dadic.user.mapper.BelonMapper;
import dadic.user.mapper.CompanyMapper;
import dadic.user.mapper.RoleMapper;
import dadic.user.mapper.UserMapper;
import dadic.user.row.BelonRow;
import dadic.user.row.UserRow;

class AdminCommandServiceTest {

    private static final String ID = "admin@company.com";

    private UserMapper userMapper;
    private BelonMapper belonMapper;
    private CompanyMapper companyMapper;
    private RoleMapper roleMapper;
    private AdminCommandService service;

    @BeforeEach
    void setUp() {
        userMapper = mock(UserMapper.class);
        belonMapper = mock(BelonMapper.class);
        companyMapper = mock(CompanyMapper.class);
        roleMapper = mock(RoleMapper.class);
        Clock clock = Clock.fixed(Instant.parse("2026-12-02T00:00:00Z"), ZoneId.of("Asia/Seoul"));
        service = new AdminCommandService(userMapper, belonMapper, companyMapper, roleMapper,
                new BCryptPasswordEncoder(4), clock);
    }

    @Test
    void firstTimeCreatesWhenNoAdminBelongingEverExisted() {
        when(userMapper.countAdminBelon()).thenReturn(0);
        when(userMapper.findById(ID)).thenReturn(null);

        assertEquals(Kind.CREATE, service.judge(ID));
    }

    @Test
    void firstTimeRefusesAnExistingId() {
        when(userMapper.countAdminBelon()).thenReturn(0);
        when(userMapper.findById(ID)).thenReturn(new UserRow());

        assertEquals(Kind.DENY_ID_EXISTS, service.judge(ID));
    }

    @Test
    void refusesWhileUsableAdminExists() {
        when(userMapper.countAdminBelon()).thenReturn(2);
        when(userMapper.countUsableAdmin()).thenReturn(1);

        assertEquals(Kind.DENY_USABLE_ADMIN, service.judge(ID));
    }

    @Test
    void refusesNonAdminAccountWhenNoUsableAdmin() {
        when(userMapper.countAdminBelon()).thenReturn(1);
        when(userMapper.countUsableAdmin()).thenReturn(0);
        when(userMapper.findAdminAccount(ID)).thenReturn(null);

        assertEquals(Kind.DENY_NOT_ADMIN, service.judge(ID));
    }

    @Test
    void resetsAdminAccountWhenNoUsableAdmin() {
        when(userMapper.countAdminBelon()).thenReturn(1);
        when(userMapper.countUsableAdmin()).thenReturn(0);
        when(userMapper.findAdminAccount(ID)).thenReturn(new UserRow());

        assertEquals(Kind.RESET, service.judge(ID));
    }

    @Test
    void createSavesUserCompanyBelongingAndHistoryInOrder() {
        when(userMapper.countAdminBelon()).thenReturn(0);
        when(userMapper.findById(ID)).thenReturn(null);
        when(companyMapper.findById("ITM")).thenReturn(null);
        Mockito.doAnswer(call -> {
            UserRow row = call.getArgument(0);
            row.userNo = 11L;
            return 1;
        }).when(userMapper).insertUser(any());
        Mockito.doAnswer(call -> {
            BelonRow row = ((BelonRow) call.getArgument(0));
            row.belonNo = 21L;
            return 1;
        }).when(belonMapper).insertBelon(any(), anyLong(), any());

        ApplyResult result = service.apply(Kind.CREATE, ID, "관리자", "Passw0rd!x");

        assertEquals(ApplyResult.DONE, result);
        InOrder order = inOrder(roleMapper, userMapper, companyMapper, belonMapper);
        order.verify(roleMapper).lockAdminRole();
        order.verify(userMapper).insertUser(any());
        order.verify(companyMapper).insertCompany(eq("ITM"), eq("본사"), eq(11L), any());
        order.verify(belonMapper).insertBelon(any(), eq(11L), any());
        order.verify(belonMapper).insertHist(eq(21L), any(), any());
    }

    @Test
    void stateChangeAfterInputChangesNothing() {
        when(userMapper.countAdminBelon()).thenReturn(1);
        when(userMapper.countUsableAdmin()).thenReturn(1);

        ApplyResult result = service.apply(Kind.RESET, ID, null, "Passw0rd!x");

        assertEquals(ApplyResult.STATE_CHANGED, result);
        verify(userMapper, never()).resetPassword(anyLong(), any(), any());
    }

    @Test
    void resetWritesNewHashAndRecoveryHistory() {
        UserRow admin = new UserRow();
        admin.userNo = 5L;
        when(userMapper.countAdminBelon()).thenReturn(1);
        when(userMapper.countUsableAdmin()).thenReturn(0);
        when(userMapper.findAdminAccount(ID)).thenReturn(admin);

        ApplyResult result = service.apply(Kind.RESET, ID, null, "Passw0rd!x");

        assertEquals(ApplyResult.DONE, result);
        verify(userMapper).resetPassword(eq(5L), any(), any());
        verify(userMapper).insertProcHist(eq(5L), eq("ADMIN_RECOVERY"), any(), any());
    }
}
