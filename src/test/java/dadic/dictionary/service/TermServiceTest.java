package dadic.dictionary.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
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
import dadic.dictionary.mapper.DomainMapper;
import dadic.dictionary.mapper.TermMapper;
import dadic.dictionary.mapper.WordMapper;
import dadic.dictionary.row.TermRow;
import dadic.dictionary.row.WordRow;
import dadic.dictionary.service.TermService.TermForm;
import dadic.user.mapper.CompanyMapper;

class TermServiceTest {

    private TermMapper termMapper;
    private WordMapper wordMapper;
    private TermService service;

    @BeforeEach
    void setUp() {
        termMapper = mock(TermMapper.class);
        wordMapper = mock(WordMapper.class);
        Clock clock = Clock.fixed(Instant.parse("2026-12-03T00:00:00Z"), ZoneId.of("Asia/Seoul"));
        service = new TermService(termMapper, wordMapper, mock(DomainMapper.class), mock(DomainService.class),
                mock(CompanyMapper.class), mock(dadic.request.mapper.RequestMapper.class), clock);
    }

    private ViewContext context(String role) {
        return new ViewContext(1L, "a@acme.com", "사용자", false, role, "ACME", "에이시엠이",
                List.of(new CompanyItem("ACME", "에이시엠이")), List.of(), Set.of(), "/terms");
    }

    private WordRow word(long no, String name, String classWord) {
        WordRow row = new WordRow();
        row.wordNo = no;
        row.coId = "ACME";
        row.wordKornm = name;
        row.engAbbrNm = "W" + no;
        row.clswdYn = classWord;
        row.stdStatCd = WordRow.STAT_ACTIVE;
        return row;
    }

    private TermRow term() {
        TermRow row = new TermRow();
        row.trmNo = 5L;
        row.coId = "ACME";
        row.trmNm = "주문번호";
        row.trmEngNm = "W1_W2";
        row.domainNo = 7L;
        row.stdStatCd = TermRow.STAT_ACTIVE;
        row.regDttm = LocalDateTime.of(2026, 12, 1, 9, 0);
        return row;
    }

    private HttpStatus statusOf(Runnable action) {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, action::run);
        return HttpStatus.valueOf(e.getStatusCode().value());
    }

    @Test
    void userCannotCreate() {
        assertEquals(HttpStatus.FORBIDDEN, statusOf(
                () -> service.create(context("USER"), "ACME", new TermForm(List.of(1L), 7L, null, null, null, null))));
    }

    @Test
    void domainIsRequired() {
        assertEquals(HttpStatus.BAD_REQUEST, statusOf(() -> service.create(context("APPROVER"), "ACME",
                new TermForm(List.of(1L), null, null, null, null, null))));
    }

    @Test
    void lastWordMustBeClassWord() {
        when(wordMapper.lockShare(1L)).thenReturn(word(1L, "번호", "Y"));
        when(wordMapper.lockShare(2L)).thenReturn(word(2L, "주문", "N"));

        assertEquals(HttpStatus.BAD_REQUEST, statusOf(() -> service.create(context("APPROVER"), "ACME",
                new TermForm(List.of(1L, 2L), 7L, null, null, null, null))));
        verify(termMapper, never()).insertTerm(any(), any(), any());
    }

    @Test
    void termInUseAcceptsDefinitionOnly() {
        TermRow term = term();
        when(termMapper.findById(5L)).thenReturn(term);
        when(termMapper.lockById(5L)).thenReturn(term);
        when(termMapper.findWords(5L)).thenReturn(List.of(word(1L, "주문", "N"), word(2L, "번호", "Y")));
        when(termMapper.countColumnReferences(5L)).thenReturn(1);
        when(wordMapper.lockShare(2L)).thenReturn(word(2L, "번호", "Y"));

        assertEquals(HttpStatus.BAD_REQUEST, statusOf(() -> service.update(context("APPROVER"), "ACME", 5L,
                new TermForm(List.of(2L), 7L, null, "정의", term.version(), null))));
        service.update(context("APPROVER"), "ACME", 5L, new TermForm(List.of(1L, 2L), 7L, null, "정의", term.version(), null));
        verify(termMapper).updateTerm(any(), any(), any());
        verify(termMapper, never()).deleteCompoWords(any());
    }

    @Test
    void unusableNeedsReferencesAndDiscardForbidsThem() {
        when(termMapper.lockById(5L)).thenReturn(term());
        assertEquals(HttpStatus.BAD_REQUEST,
                statusOf(() -> service.changeStatus(context("APPROVER"), "ACME", 5L, "UNUSABLE", "정리")));

        when(termMapper.countColumnReferences(5L)).thenReturn(1);
        assertEquals(HttpStatus.CONFLICT,
                statusOf(() -> service.changeStatus(context("APPROVER"), "ACME", 5L, "DISCARDED", "정리")));
        verify(termMapper, never()).updateStatus(any(), any(), any(), any());
    }
}
