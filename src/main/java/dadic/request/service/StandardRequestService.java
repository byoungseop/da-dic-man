package dadic.request.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.mapper.CodeMapper;
import dadic.common.row.CodeRow;
import dadic.common.security.ViewContext;
import dadic.dictionary.mapper.DomainMapper;
import dadic.dictionary.mapper.TermMapper;
import dadic.dictionary.mapper.WordMapper;
import dadic.dictionary.row.CodeValueRow;
import dadic.dictionary.row.StdDomainRow;
import dadic.dictionary.row.TermRow;
import dadic.dictionary.row.WordRow;
import dadic.dictionary.service.DomainService;
import dadic.dictionary.service.DomainService.CodeValue;
import dadic.dictionary.service.DomainService.DomainDetail;
import dadic.dictionary.service.DomainService.DomainForm;
import dadic.dictionary.service.TermService;
import dadic.dictionary.service.TermService.TermDetail;
import dadic.dictionary.service.TermService.TermForm;
import dadic.dictionary.service.WordService;
import dadic.dictionary.service.WordService.WordDetail;
import dadic.dictionary.service.WordService.WordForm;
import dadic.request.mapper.RequestMapper;
import dadic.request.row.RequestRow;
import dadic.schema.row.HistoryRow;
import dadic.user.mapper.CompanyMapper;

/** 단어·도메인·용어 신청의 승인 반영(04-3 6.1)과 상세에 보이는 내용(5절) */
@Service
public class StandardRequestService {

    public record Line(String section, String item, String before, String after) {
    }

    /** 반려된 신청을 등록 팝업에 다시 채우는 값(R-M-14) */
    public record Resubmit(Long targetNo, Object form, String wordInput) {
    }

    private static final String WORD = "단어";
    private static final String DOMAIN = "도메인";
    private static final String TERM = "용어";

    private final RequestMapper requestMapper;
    private final WordService wordService;
    private final DomainService domainService;
    private final TermService termService;
    private final WordMapper wordMapper;
    private final DomainMapper domainMapper;
    private final TermMapper termMapper;
    private final CompanyMapper companyMapper;
    private final CodeMapper codeMapper;

    public StandardRequestService(RequestMapper requestMapper, WordService wordService, DomainService domainService,
            TermService termService, WordMapper wordMapper, DomainMapper domainMapper, TermMapper termMapper,
            CompanyMapper companyMapper, CodeMapper codeMapper) {
        this.requestMapper = requestMapper;
        this.wordService = wordService;
        this.domainService = domainService;
        this.termService = termService;
        this.wordMapper = wordMapper;
        this.domainMapper = domainMapper;
        this.termMapper = termMapper;
        this.companyMapper = companyMapper;
        this.codeMapper = codeMapper;
    }

    /**
     * 직접 저장과 같은 처리를 승인자 이름으로 실행한다. 호출 전에 신청을 승인으로 바꿔 두어야 대기 신청 확인에서 자신이 빠진다.
     * 다시 확인해 걸리면 409이고 트랜잭션이 되돌아가 대기 상태로 남는다(LR-24).
     */
    public void apply(ViewContext context, RequestRow request) {
        companyMapper.lockById(request.coId);
        long mark = requestMapper.findLastHistNo();
        try {
            switch (request.rqtKindCd) {
                case RequestRow.KIND_WORD -> applyWord(context, request, mark);
                case RequestRow.KIND_DOMAIN -> applyDomain(context, request, mark);
                default -> applyTerm(context, request, mark);
            }
        } catch (ResponseStatusException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, e.getReason());
        }
    }

    private void applyWord(ViewContext context, RequestRow request, long mark) {
        WordRow rqt = requestMapper.findWordRqt(request.rqtNo);
        String forbidden = String.join(",", requestMapper.findWordRqtForbidden(request.rqtNo));
        if (rqt.wordNo == null) {
            WordDetail saved = wordService.create(context, request.coId, wordForm(rqt, forbidden, null, null));
            requestMapper.setWordRqtTarget(request.rqtNo, saved.wordNo());
            return;
        }
        if (!RequestRow.SP_CHANGE.equals(request.rqtSpCd)) {
            wordService.activate(context, request.coId, rqt.wordNo);
            return;
        }
        WordDetail current = wordService.detail(context, request.coId, rqt.wordNo);
        wordService.update(context, request.coId, rqt.wordNo, wordForm(rqt, forbidden, current.version(), null));
        requestMapper.tagHist(request.rqtNo, RequestRow.KIND_WORD, rqt.wordNo, mark);
    }

    private void applyDomain(ViewContext context, RequestRow request, long mark) {
        StdDomainRow rqt = requestMapper.findDomainRqt(request.rqtNo);
        if (rqt.domainNo == null) {
            DomainDetail saved = domainService.create(context, request.coId,
                    domainForm(rqt, requestMapper.findCodeValueRqt(request.rqtNo), null, null));
            requestMapper.setDomainRqtTarget(request.rqtNo, saved.domainNo());
            return;
        }
        if (!RequestRow.SP_CHANGE.equals(request.rqtSpCd)) {
            domainService.activate(context, request.coId, rqt.domainNo);
            return;
        }
        DomainDetail current = domainService.detail(context, request.coId, rqt.domainNo);
        domainService.update(context, request.coId, rqt.domainNo, domainForm(rqt, List.of(), current.version(), null));
        requestMapper.tagHist(request.rqtNo, RequestRow.KIND_DOMAIN, rqt.domainNo, mark);
    }

    private void applyTerm(ViewContext context, RequestRow request, long mark) {
        TermRow rqt = requestMapper.findTermRqt(request.rqtNo);
        List<Long> wordNos = requestMapper.findTermRqtWords(request.rqtNo).stream().map(w -> w.wordNo).toList();
        StdDomainRow domain = requestMapper.findDomainRqt(request.rqtNo);
        if (rqt.trmNo != null && !RequestRow.SP_CHANGE.equals(request.rqtSpCd)) {
            termService.activate(context, request.coId, rqt.trmNo, domain != null);
            return;
        }
        DomainForm newDomain = domain == null ? null
                : domainForm(domain, requestMapper.findCodeValueRqt(request.rqtNo), null, null);
        Long domainNo = domain == null ? rqt.domainNo : null;
        TermDetail saved;
        if (rqt.trmNo == null) {
            saved = termService.create(context, request.coId,
                    new TermForm(wordNos, domainNo, newDomain, rqt.definCnts, null, null));
        } else {
            TermDetail current = termService.detail(context, request.coId, rqt.trmNo);
            saved = termService.update(context, request.coId, rqt.trmNo,
                    new TermForm(wordNos, domainNo, newDomain, rqt.definCnts, current.version(), null));
            requestMapper.tagHist(request.rqtNo, RequestRow.KIND_TERM, rqt.trmNo, mark);
        }
        if (!saved.termEngNm().equals(rqt.trmEngNm)) {
            throw conflict("구성 단어의 영문약어가 신청 때와 다릅니다.");
        }
        requestMapper.setTermRqtTarget(request.rqtNo, saved.trmNo(), saved.domainNo());
        if (domain != null) {
            requestMapper.setDomainRqtTarget(request.rqtNo, saved.domainNo());
        }
    }

    /** 등록 신청이 반려·취소되면 신청 때 만든 승인 대기 단어·도메인을 폐기한다 */
    public void discardCreated(RequestRow request, Long userNo, LocalDateTime now) {
        if (RequestRow.SP_CHANGE.equals(request.rqtSpCd)) {
            return;
        }
        if (RequestRow.KIND_WORD.equals(request.rqtKindCd)) {
            WordRow rqt = requestMapper.findWordRqt(request.rqtNo);
            if (rqt.wordNo != null) {
                wordMapper.discardWaiting(rqt.wordNo, userNo, now);
            }
        } else if (RequestRow.KIND_DOMAIN.equals(request.rqtKindCd)) {
            StdDomainRow rqt = requestMapper.findDomainRqt(request.rqtNo);
            if (rqt.domainNo != null) {
                domainMapper.discardWaiting(rqt.domainNo, userNo, now);
            }
        } else if (RequestRow.KIND_TERM.equals(request.rqtKindCd)) {
            TermRow rqt = requestMapper.findTermRqt(request.rqtNo);
            StdDomainRow domain = requestMapper.findDomainRqt(request.rqtNo);
            if (rqt.trmNo != null) {
                termMapper.discardWaiting(rqt.trmNo, userNo, now);
            }
            if (domain != null && domain.domainNo != null) {
                domainMapper.discardWaiting(domain.domainNo, userNo, now);
            }
        }
    }

    /** 등록은 신청한 값, 변경은 다른 항목의 이전 값과 신청 값. 코드 유효값은 보이지 않는다 */
    public List<Line> lines(RequestRow request) {
        boolean change = RequestRow.SP_CHANGE.equals(request.rqtSpCd);
        boolean approved = RequestRow.STAT_APPROVED.equals(request.rqtStatCd);
        return switch (request.rqtKindCd) {
            case RequestRow.KIND_WORD -> wordLines(request, change, approved);
            case RequestRow.KIND_DOMAIN -> domainLines(request, change, approved);
            default -> termLines(request, change, approved);
        };
    }

    private List<Line> wordLines(RequestRow request, boolean change, boolean approved) {
        WordRow rqt = requestMapper.findWordRqt(request.rqtNo);
        Map<String, String> wanted = values(rqt, requestMapper.findWordRqtForbidden(request.rqtNo));
        if (!change) {
            wanted.put("한글명", rqt.wordKornm);
            return registered(WORD, wanted, "한글명");
        }
        if (approved) {
            return history(request, RequestRow.KIND_WORD, WORD, wanted);
        }
        WordRow current = wordMapper.findById(rqt.wordNo);
        return differences(WORD, values(current, wordMapper.findForbidden(rqt.wordNo)), wanted);
    }

    private List<Line> domainLines(RequestRow request, boolean change, boolean approved) {
        StdDomainRow rqt = requestMapper.findDomainRqt(request.rqtNo);
        Map<String, String> wanted = values(rqt);
        if (!change) {
            wanted.put("도메인명", rqt.domainNm);
            return registered(DOMAIN, wanted, "도메인명");
        }
        if (approved) {
            return history(request, RequestRow.KIND_DOMAIN, DOMAIN, wanted);
        }
        return differences(DOMAIN, values(domainMapper.findById(rqt.domainNo)), wanted);
    }

    private List<Line> termLines(RequestRow request, boolean change, boolean approved) {
        TermRow rqt = requestMapper.findTermRqt(request.rqtNo);
        StdDomainRow domain = requestMapper.findDomainRqt(request.rqtNo);
        Map<String, String> wanted = values(rqt.trmEngNm, requestMapper.findTermRqtWords(request.rqtNo),
                domain == null ? rqt.domainNm : rqt.trmNm + " (새 도메인)", rqt.definCnts);
        List<Line> lines = new ArrayList<>();
        if (RequestRow.STAT_WAIT.equals(request.rqtStatCd)) {
            for (WordRow word : requestMapper.findTermRqtWords(request.rqtNo)) {
                if (WordRow.STAT_DISCARDED.equals(word.stdStatCd)) {
                    lines.add(new Line(TERM, "승인 불가", null, "구성 단어 반려됨: " + word.wordKornm));
                }
            }
            StdDomainRow chosen = domain == null && rqt.domainNo != null ? domainMapper.findById(rqt.domainNo) : null;
            if (chosen != null && "DISCARDED".equals(chosen.stdStatCd)) {
                lines.add(new Line(TERM, "승인 불가", null, "도메인 반려됨: " + chosen.domainNm));
            }
        }
        if (!change) {
            wanted.put("용어명", rqt.trmNm);
            lines.addAll(registered(TERM, wanted, "용어명"));
        } else if (approved) {
            lines.addAll(history(request, RequestRow.KIND_TERM, TERM, wanted));
        } else {
            TermRow current = termMapper.findById(rqt.trmNo);
            lines.addAll(differences(TERM, values(current.trmEngNm, termMapper.findWords(rqt.trmNo), current.domainNm,
                    current.definCnts), wanted));
        }
        if (domain != null) {
            Map<String, String> added = values(domain);
            added.put("도메인명", domain.domainNm);
            lines.addAll(registered(DOMAIN, added, "도메인명"));
        }
        return lines;
    }

    private Map<String, String> values(WordRow word, List<String> forbidden) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("영문약어", word.engAbbrNm);
        values.put("영문정식명", word.engFullNm);
        values.put("분류어여부", word.clswdYn);
        values.put("도메인분류", codeName("도메인분류", word.domainClasfCd));
        values.put("정의", word.definCnts);
        values.put("금칙어", forbidden.isEmpty() ? null : String.join(",", forbidden.stream().sorted().toList()));
        return values;
    }

    private Map<String, String> values(StdDomainRow domain) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("도메인그룹", codeName("도메인그룹", domain.domainGrpCd));
        values.put("도메인분류", codeName("도메인분류", domain.domainClasfCd));
        values.put("데이터타입", codeName("데이터타입", domain.dataTypeCd));
        values.put("길이", Objects.toString(domain.domainLenth, null));
        values.put("소수", Objects.toString(domain.domainScale, null));
        values.put("저장형식", domain.storeFmtCnts);
        values.put("표현형식", domain.exprFmtCnts);
        values.put("단위", domain.unitNm);
        values.put("허용값", domain.alowValCnts);
        values.put("정의", domain.definCnts);
        values.put("관리유형", codeName("관리유형", domain.cdMgntTypeCd));
        return values;
    }

    private static Map<String, String> values(String engNm, List<WordRow> words, String domainNm, String definition) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("영문명", engNm);
        values.put("구성단어", String.join(" + ",
                words.stream().map(w -> w.wordKornm + "(" + w.engAbbrNm + ")").toList()));
        values.put("도메인", domainNm);
        values.put("정의", definition);
        return values;
    }

    private String codeName(String item, String value) {
        String group = switch (item) {
            case "도메인그룹" -> "DOMAIN_GRP_CD";
            case "도메인분류" -> "DOMAIN_CLASF_CD";
            case "데이터타입" -> "DATA_TYPE_CD";
            case "관리유형" -> "CD_MGNT_TYPE_CD";
            default -> null;
        };
        if (group == null || value == null) {
            return value;
        }
        for (CodeRow code : codeMapper.findByGroup(group)) {
            if (code.cdVal.equals(value)) {
                return code.cdNm;
            }
        }
        return value;
    }

    private static List<Line> registered(String section, Map<String, String> wanted, String first) {
        List<Line> lines = new ArrayList<>();
        lines.add(new Line(section, first, null, wanted.get(first)));
        wanted.forEach((item, value) -> {
            if (!item.equals(first) && value != null) {
                lines.add(new Line(section, item, null, value));
            }
        });
        return lines;
    }

    private static List<Line> differences(String section, Map<String, String> current, Map<String, String> wanted) {
        List<Line> lines = new ArrayList<>();
        wanted.forEach((item, value) -> {
            if (!Objects.equals(current.get(item), value)) {
                lines.add(new Line(section, item, current.get(item), value));
            }
        });
        return lines;
    }

    private List<Line> history(RequestRow request, String kind, String section, Map<String, String> wanted) {
        List<Line> lines = new ArrayList<>();
        for (HistoryRow row : requestMapper.findHist(request.rqtNo, kind)) {
            lines.add(new Line(section, row.chgItmNm, codeName(row.chgItmNm, row.chgPreCnts), wanted.get(row.chgItmNm)));
        }
        return lines;
    }

    public Resubmit resubmit(RequestRow request) {
        switch (request.rqtKindCd) {
            case RequestRow.KIND_WORD -> {
                WordRow rqt = requestMapper.findWordRqt(request.rqtNo);
                String forbidden = String.join(", ", requestMapper.findWordRqtForbidden(request.rqtNo));
                Long targetNo = RequestRow.SP_CHANGE.equals(request.rqtSpCd) ? rqt.wordNo : null;
                return new Resubmit(targetNo, wordForm(rqt, forbidden, null, request.rqtResnCnts), null);
            }
            case RequestRow.KIND_DOMAIN -> {
                StdDomainRow rqt = requestMapper.findDomainRqt(request.rqtNo);
                Long targetNo = RequestRow.SP_CHANGE.equals(request.rqtSpCd) ? rqt.domainNo : null;
                return new Resubmit(targetNo, domainForm(rqt, requestMapper.findCodeValueRqt(request.rqtNo), null,
                        request.rqtResnCnts), null);
            }
            default -> {
                TermRow rqt = requestMapper.findTermRqt(request.rqtNo);
                StdDomainRow domain = requestMapper.findDomainRqt(request.rqtNo);
                List<WordRow> words = requestMapper.findTermRqtWords(request.rqtNo);
                DomainForm newDomain = domain == null ? null
                        : domainForm(domain, requestMapper.findCodeValueRqt(request.rqtNo), null, null);
                TermForm form = new TermForm(words.stream().map(w -> w.wordNo).toList(),
                        domain == null ? rqt.domainNo : null, newDomain, rqt.definCnts, null, request.rqtResnCnts);
                Long targetNo = RequestRow.SP_CHANGE.equals(request.rqtSpCd) ? rqt.trmNo : null;
                return new Resubmit(targetNo, form,
                        String.join(" ", words.stream().map(w -> w.wordKornm).toList()));
            }
        }
    }

    private static WordForm wordForm(WordRow rqt, String forbidden, String version, String reason) {
        return new WordForm(rqt.wordKornm, rqt.engAbbrNm, rqt.engFullNm, rqt.clswdYn, rqt.domainClasfCd, rqt.definCnts,
                forbidden, null, version, reason);
    }

    private static DomainForm domainForm(StdDomainRow rqt, List<CodeValueRow> values, String version, String reason) {
        return new DomainForm(rqt.domainNm, rqt.domainGrpCd, rqt.domainClasfCd, rqt.dataTypeCd, rqt.domainLenth,
                rqt.domainScale, rqt.storeFmtCnts, rqt.exprFmtCnts, rqt.unitNm, rqt.alowValCnts, rqt.definCnts,
                rqt.cdMgntTypeCd,
                values.stream().map(v -> new CodeValue(v.cdVal, v.cdNm, v.useYn)).toList(), version, reason);
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
