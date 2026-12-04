package dadic.dictionary.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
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
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.security.ViewContext;
import dadic.common.security.ViewContext.CompanyItem;
import dadic.dictionary.mapper.WordMapper;
import dadic.dictionary.row.ForbiddenRow;
import dadic.dictionary.row.WordRow;
import dadic.dictionary.service.WordService.WordForm;
import dadic.user.mapper.CompanyMapper;

class WordServiceTest {

    private WordMapper wordMapper;
    private WordService service;

    @BeforeEach
    void setUp() {
        wordMapper = mock(WordMapper.class);
        Clock clock = Clock.fixed(Instant.parse("2026-12-03T00:00:00Z"), ZoneId.of("Asia/Seoul"));
        service = new WordService(wordMapper, mock(CompanyMapper.class), mock(dadic.request.mapper.RequestMapper.class), clock);
    }

    private ViewContext context(String role) {
        return new ViewContext(1L, "a@acme.com", "사용자", false, role, "ACME", "에이시엠이",
                List.of(new CompanyItem("ACME", "에이시엠이")), List.of(), Set.of(), "/words");
    }

    private WordForm form(String name, String abbr, String forbidden, String version) {
        return new WordForm(name, abbr, null, null, null, null, forbidden, null, version, null);
    }

    private WordRow row(long no, String name, String abbr, int seqno) {
        WordRow row = new WordRow();
        row.wordNo = no;
        row.coId = "ACME";
        row.wordKornm = name;
        row.engAbbrNm = abbr;
        row.clswdYn = "N";
        row.frstSeqno = seqno;
        row.stdStatCd = WordRow.STAT_ACTIVE;
        row.regDttm = LocalDateTime.of(2026, 12, 1, 9, 0);
        return row;
    }

    private HttpStatus statusOf(Runnable action) {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, action::run);
        return HttpStatus.valueOf(e.getStatusCode().value());
    }

    @Test
    void userCannotWrite() {
        assertEquals(HttpStatus.FORBIDDEN,
                statusOf(() -> service.create(context("USER"), "ACME", form("고객", "CUST", "", null))));
        verify(wordMapper, never()).insertWord(any(), anyLong(), any());
    }

    @Test
    void otherCompanyIsRefused() {
        assertEquals(HttpStatus.FORBIDDEN, statusOf(() -> service.list(context("ADMIN"), "OTHER", null, null, 1, 20)));
    }

    @Test
    void newWordIsNormalizedAndPlacedLastAmongSameAbbreviation() {
        when(wordMapper.findByAbbr("ACME", "AMT")).thenReturn(List.of(row(1, "금액", "AMT", 1)));
        WordRow saved = row(2, "대금", "AMT", 2);
        when(wordMapper.findById(any())).thenReturn(saved);

        service.create(context("APPROVER"), "ACME", form(" 대금 ", " amt ", "a, b ,a,", null));

        verify(wordMapper).insertWord(org.mockito.ArgumentMatchers.argThat(w -> w.wordKornm.equals("대금")
                && w.engAbbrNm.equals("AMT") && w.frstSeqno == 2 && w.clswdYn.equals("N")), eq(1L), any());
        verify(wordMapper).insertForbidden(any(), eq("A"));
        verify(wordMapper).insertForbidden(any(), eq("B"));
    }

    @Test
    void forbiddenWordProblemsAreAllReported() {
        ForbiddenRow held = new ForbiddenRow();
        held.fbwordNm = "손님";
        held.wordNo = 5L;
        held.wordKornm = "고객";
        when(wordMapper.findByNames("ACME", List.of("거래처", "손님"))).thenReturn(List.of());
        when(wordMapper.findByNames("ACME", List.of("거래처"))).thenReturn(List.of());
        when(wordMapper.findForbiddenOwners("ACME", List.of("거래처", "손님"))).thenReturn(List.of(held));

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.create(context("APPROVER"), "ACME", form("거래처", "VD", "거래처,손님", null)));

        assertTrue(e.getReason().contains("자기 단어명"));
        assertTrue(e.getReason().contains("'고객'의 금칙어"));
        verify(wordMapper, never()).insertWord(any(), anyLong(), any());
    }

    @Test
    void staleVersionIsRejected() {
        when(wordMapper.lockById(1L)).thenReturn(row(1, "고객", "CUST", 1));
        assertEquals(HttpStatus.CONFLICT,
                statusOf(() -> service.update(context("APPROVER"), "ACME", 1L, form(null, "CST", "", "old"))));
    }

    @Test
    void wordInUseKeepsItsAbbreviation() {
        WordRow before = row(1, "고객", "CUST", 1);
        when(wordMapper.lockById(1L)).thenReturn(before);
        when(wordMapper.countUsage(1L)).thenReturn(1);
        assertEquals(HttpStatus.BAD_REQUEST, statusOf(
                () -> service.update(context("APPROVER"), "ACME", 1L, form(null, "CST", "", before.version()))));
        verify(wordMapper, never()).updateWord(any(), anyLong(), any());
    }

    @Test
    void wordInUseKeepsItsClassWordFlag() {
        WordRow before = row(1, "고객", "CUST", 1);
        when(wordMapper.lockById(1L)).thenReturn(before);
        when(wordMapper.countUsage(1L)).thenReturn(1);
        when(wordMapper.countDomainClass("NO")).thenReturn(1);
        WordForm change = new WordForm(null, "CUST", "", "Y", "NO", null, "", null, before.version(), null);
        assertEquals(HttpStatus.BAD_REQUEST, statusOf(() -> service.update(context("APPROVER"), "ACME", 1L, change)));
        verify(wordMapper, never()).updateWord(any(), anyLong(), any());
    }

    @Test
    void classWordNeedsADomainClass() {
        WordForm missing = new WordForm("번호", "NO", null, "Y", null, null, null, null, null, null);
        assertEquals(HttpStatus.BAD_REQUEST, statusOf(() -> service.create(context("APPROVER"), "ACME", missing)));
        verify(wordMapper, never()).insertWord(any(), anyLong(), any());
    }

    @Test
    void unchangedWordIsNotSaved() {
        WordRow before = row(1, "고객", "CUST", 1);
        when(wordMapper.lockById(1L)).thenReturn(before);
        assertEquals(HttpStatus.BAD_REQUEST, statusOf(
                () -> service.update(context("APPROVER"), "ACME", 1L, form(null, "CUST", "", before.version()))));
        verify(wordMapper, never()).updateWord(any(), anyLong(), any());
    }

    @Test
    void wordInUseCannotBeDiscarded() {
        when(wordMapper.lockById(1L)).thenReturn(row(1, "고객", "CUST", 1));
        when(wordMapper.countUsage(1L)).thenReturn(2);
        assertEquals(HttpStatus.CONFLICT,
                statusOf(() -> service.discard(context("APPROVER"), "ACME", 1L, "DISCARDED", "사유")));
        verify(wordMapper, never()).discard(anyLong(), anyLong(), any());
    }

    @Test
    void discardKeepsHistoryAndRenumbersTheRest() {
        when(wordMapper.lockById(1L)).thenReturn(row(1, "금액", "AMT", 1));
        when(wordMapper.findByAbbr("ACME", "AMT")).thenReturn(List.of(row(2, "대금", "AMT", 2)));

        service.discard(context("APPROVER"), "ACME", 1L, "DISCARDED", "사유");

        verify(wordMapper).insertHist(eq("ACME"), eq(1L), eq("상태"), eq("ACTIVE"), eq("사유"), eq(1L), any());
        verify(wordMapper).updateSeqno(eq(2L), eq(1), eq(1L), any());
        verify(wordMapper, never()).updateSeqno(eq(1L), anyInt(), anyLong(), any());
    }
}
