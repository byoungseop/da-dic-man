package dadic.dictionary.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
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
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.mapper.CodeMapper;
import dadic.common.security.ViewContext;
import dadic.common.security.ViewContext.CompanyItem;
import dadic.dictionary.mapper.DomainMapper;
import dadic.dictionary.row.CodeValueRow;
import dadic.dictionary.row.StdDomainRow;
import dadic.dictionary.service.DomainService.CodeValue;
import dadic.dictionary.service.DomainService.DomainForm;
import dadic.user.mapper.CompanyMapper;

class DomainServiceTest {

    private DomainMapper domainMapper;
    private DomainService service;

    @BeforeEach
    void setUp() {
        domainMapper = mock(DomainMapper.class);
        CodeMapper codeMapper = mock(CodeMapper.class);
        when(codeMapper.countUsable(anyString(), anyString())).thenReturn(1);
        when(domainMapper.countClassification(anyString(), anyString())).thenReturn(1);
        Clock clock = Clock.fixed(Instant.parse("2026-12-03T00:00:00Z"), ZoneId.of("Asia/Seoul"));
        service = new DomainService(domainMapper, mock(CompanyMapper.class), codeMapper, mock(dadic.request.mapper.RequestMapper.class), clock);
    }

    private ViewContext context(String role) {
        return new ViewContext(1L, "a@acme.com", "사용자", false, role, "ACME", "에이시엠이",
                List.of(new CompanyItem("ACME", "에이시엠이")), List.of(), Set.of(), "/domains");
    }

    private DomainForm form(String group, String type, Integer length, Integer precision) {
        return new DomainForm("번호", group, "NO", type, length, precision, null, null, null, null, null, null, null, null, null);
    }

    private StdDomainRow row(String group) {
        StdDomainRow row = new StdDomainRow();
        row.domainNo = 7L;
        row.coId = "ACME";
        row.domainNm = "번호";
        row.domainGrpCd = group;
        row.stdStatCd = "ACTIVE";
        row.regDttm = LocalDateTime.of(2026, 12, 1, 9, 0);
        return row;
    }

    private HttpStatus statusOf(Runnable action) {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, action::run);
        return HttpStatus.valueOf(e.getStatusCode().value());
    }

    @Test
    void userCannotCreate() {
        assertEquals(HttpStatus.FORBIDDEN,
                statusOf(() -> service.create(context("USER"), "ACME", form("NO_ID", "VARCHAR", 20, null))));
    }

    @Test
    void lengthAndPrecisionFollowDataType() {
        for (DomainForm form : List.of(form("NO_ID", "VARCHAR", null, null), form("NO_ID", "VARCHAR", 10, 2),
                form("NO_ID", "TEXT", 10, null), form("NO_ID", "NUMERIC", 5, 6))) {
            assertEquals(HttpStatus.BAD_REQUEST, statusOf(() -> service.validated("ACME", "번호", form)));
        }
        assertEquals(2, service.validated("ACME", "번호", form("NO_ID", "NUMERIC", 5, 2)).domainScale);
    }

    @Test
    void managementTypeIsOnlyForCodeGroup() {
        assertEquals("COMMON", service.validated("ACME", "번호", form("CODE", "CHAR", 1, null)).cdMgntTypeCd);
        assertEquals(null, service.validated("ACME", "번호", form("NO_ID", "CHAR", 1, null)).cdMgntTypeCd);
    }

    @Test
    void codeValuesRejectDuplicatesAndPathCharacters() {
        StdDomainRow code = row("CODE");
        assertEquals(HttpStatus.BAD_REQUEST, statusOf(() -> service.codeValues(code,
                List.of(new CodeValue("1", "대기", null), new CodeValue("1", "승인", null)))));
        for (String bad : List.of("a/b", "..", "50%", "a;b", " ")) {
            assertEquals(HttpStatus.BAD_REQUEST,
                    statusOf(() -> service.codeValues(code, List.of(new CodeValue(bad, "이름", null)))), bad);
        }
        assertEquals(HttpStatus.BAD_REQUEST,
                statusOf(() -> service.codeValues(row("NO_ID"), List.of(new CodeValue("1", "대기", null)))));
    }

    @Test
    void domainInUseAcceptsADefinitionChange() {
        StdDomainRow row = row("NO_ID");
        row.domainClasfCd = "NO";
        row.dataTypeCd = "CHAR";
        row.domainLenth = 1;
        when(domainMapper.lockById(7L)).thenReturn(row);
        when(domainMapper.findById(7L)).thenReturn(row);
        when(domainMapper.countReferences(7L)).thenReturn(1);
        DomainForm change = new DomainForm(null, row.domainGrpCd, row.domainClasfCd, row.dataTypeCd, row.domainLenth,
                row.domainScale, "YYYYMMDD", " ", "원", null, "새 설명", row.cdMgntTypeCd, null, row.version(), null);

        service.update(context("APPROVER"), "ACME", 7L, change);

        verify(domainMapper).updateDomain(org.mockito.ArgumentMatchers.argThat(d -> "YYYYMMDD".equals(d.storeFmtCnts)
                && d.exprFmtCnts == null && "원".equals(d.unitNm)), any(), any());
    }

    @Test
    void domainInUseCannotBeChangedOrDiscarded() {
        StdDomainRow row = row("NO_ID");
        when(domainMapper.lockById(7L)).thenReturn(row);
        when(domainMapper.countReferences(7L)).thenReturn(1);
        DomainForm change = new DomainForm(null, "NO_ID", "NO", "CHAR", 1, null, null, null, null, null, null, null, null, row.version(), null);

        assertEquals(HttpStatus.BAD_REQUEST, statusOf(() -> service.update(context("APPROVER"), "ACME", 7L, change)));
        assertEquals(HttpStatus.CONFLICT,
                statusOf(() -> service.discard(context("APPROVER"), "ACME", 7L, "DISCARDED", "정리")));
        verify(domainMapper, never()).updateDomain(any(), any(), any());
        verify(domainMapper, never()).discard(any(), any(), any());
    }

    @Test
    void codeGroupWithValuesCannotChangeGroup() {
        StdDomainRow row = row("CODE");
        when(domainMapper.lockById(7L)).thenReturn(row);
        when(domainMapper.findCodeValues(7L)).thenReturn(List.of(new CodeValueRow()));
        DomainForm change = new DomainForm(null, "NO_ID", "NO", "CHAR", 1, null, null, null, null, null, null, null, null, row.version(), null);

        assertEquals(HttpStatus.BAD_REQUEST, statusOf(() -> service.update(context("APPROVER"), "ACME", 7L, change)));
    }
}
