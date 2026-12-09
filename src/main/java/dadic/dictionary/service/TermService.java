package dadic.dictionary.service;

import static dadic.dictionary.service.StandardRules.PENDING_CHANGE;
import static dadic.dictionary.service.StandardRules.STALE;
import static dadic.dictionary.service.StandardRules.badRequest;
import static dadic.dictionary.service.StandardRules.conflict;
import static dadic.dictionary.service.StandardRules.likeKey;
import static dadic.dictionary.service.StandardRules.notFound;
import static dadic.dictionary.service.StandardRules.optional;
import static dadic.dictionary.service.StandardRules.pageSize;
import static dadic.dictionary.service.StandardRules.reason;
import static dadic.dictionary.service.StandardRules.requestHeader;
import static dadic.dictionary.service.StandardRules.requireMember;
import static dadic.dictionary.service.StandardRules.requireRequester;
import static dadic.dictionary.service.StandardRules.requireWriter;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dadic.common.NamePolicy;
import dadic.common.security.ViewContext;
import dadic.common.web.Xlsx;
import dadic.dictionary.mapper.DomainMapper;
import dadic.dictionary.mapper.TermMapper;
import dadic.dictionary.mapper.WordMapper;
import dadic.dictionary.row.CodeValueRow;
import dadic.dictionary.row.ForbiddenRow;
import dadic.dictionary.row.StdDomainRow;
import dadic.dictionary.row.TermRow;
import dadic.dictionary.row.WordRow;
import dadic.dictionary.service.DomainService.DomainForm;
import dadic.request.mapper.RequestMapper;
import dadic.request.row.RequestRow;
import dadic.user.mapper.CompanyMapper;

@Service
public class TermService {

    public record TermItem(Long trmNo, String termNm, String termEngNm, String domainNm, String format, String status,
            int usageCount) {
    }

    public record TermPage(List<TermItem> items, int total, int page, int size) {
    }

    public record TermDetail(Long trmNo, String termNm, String termEngNm, List<Long> wordNos, String wordInput,
            String combination, Long domainNo, String domainNm, String format, String definition, String status,
            boolean inUse, String version, boolean pending) {
    }

    public record Piece(String input, Long wordNo, String engAbbrNm, String classWordYn, String representative) {
    }

    public record Composition(String termNm, String termEngNm, String combination, List<Piece> pieces) {
    }

    public record Check(String label, boolean ok) {
    }

    public record TermForm(List<Long> wordNos, Long domainNo, DomainForm newDomain, String definition,
            String version, String requestReason) {
    }

    public record StatusResult(int adviceCount) {
    }

    private static final int MAX_WORDS = 50;
    private static final String DUPLICATE = "이미 있는 용어입니다.";
    public record TermOption(Long trmNo, String termNm, String termEngNm, Long domainNo, String domainNm, String format,
            String dataTypeCd, Integer length, Integer scale) {
    }

    private static final String MISSING = "없는 용어입니다.";
    private static final String WAITING = "대기 중인 신청에 같은 용어가 있습니다.";
    private static final String DOMAIN_NAME_TAKEN = "같은 이름의 도메인이 있습니다. 기존 도메인을 선택하세요.";

    private record Change(TermRow before, TermRow term, List<WordRow> oldWords, List<Long> wordNos, boolean wordsChanged,
            boolean domainChanged, boolean definitionChanged) {
    }

    private final TermMapper termMapper;
    private final WordMapper wordMapper;
    private final DomainMapper domainMapper;
    private final DomainService domainService;
    private final CompanyMapper companyMapper;
    private final RequestMapper requestMapper;
    private final Clock clock;

    public TermService(TermMapper termMapper, WordMapper wordMapper, DomainMapper domainMapper,
            DomainService domainService, CompanyMapper companyMapper, RequestMapper requestMapper, Clock clock) {
        this.requestMapper = requestMapper;
        this.termMapper = termMapper;
        this.wordMapper = wordMapper;
        this.domainMapper = domainMapper;
        this.domainService = domainService;
        this.companyMapper = companyMapper;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Xlsx.Table export(ViewContext context, String coId, String name, String domainName, String status) {
        requireMember(context, coId);
        String statusKey = status == null || status.isBlank() ? null : status;
        Map<Long, String> words = termMapper.findCompanyTermWords(coId).stream().collect(Collectors
                .groupingBy(row -> row.trmNo, Collectors.mapping(row -> row.wordKornm, Collectors.joining(" "))));
        return new Xlsx.Table("TERMS", List.of("용어 한글 단어 집합", "용어명", "영문명", "정의", "도메인"),
                termMapper.findExport(coId, likeKey(name), likeKey(domainName), statusKey).stream()
                        .map(row -> Arrays.asList(words.get(row.trmNo), row.trmNm, row.trmEngNm, row.definCnts,
                                row.domainNm))
                        .toList());
    }

    @Transactional(readOnly = true)
    public TermPage list(ViewContext context, String coId, String name, String domainName, String status, int page,
            int size) {
        requireMember(context, coId);
        int pageSize = pageSize(size);
        int pageNo = Math.max(1, page);
        String nameKey = likeKey(name);
        String domainKey = likeKey(domainName);
        String statusKey = status == null || status.isBlank() ? null : status;
        List<TermItem> items = new ArrayList<>();
        for (TermRow row : termMapper.findList(coId, nameKey, domainKey, statusKey, pageSize,
                (long) (pageNo - 1) * pageSize)) {
            items.add(new TermItem(row.trmNo, row.trmNm, row.trmEngNm, row.domainNm, format(row), row.stdStatCd,
                    row.usageCount));
        }
        return new TermPage(items, termMapper.countList(coId, nameKey, domainKey, statusKey), pageNo, pageSize);
    }

    @Transactional(readOnly = true)
    public List<TermOption> usable(ViewContext context, String coId, String keyword) {
        requireMember(context, coId);
        return termMapper.findUsable(coId, likeKey(keyword)).stream()
                .map(row -> new TermOption(row.trmNo, row.trmNm, row.trmEngNm, row.domainNo, row.domainNm,
                        StdDomainRow.format(row.dataTypeNm, row.domainLenth, row.domainScale), row.dataTypeCd, row.domainLenth,
                        row.domainScale))
                .toList();
    }

    @Transactional(readOnly = true)
    public TermDetail detail(ViewContext context, String coId, Long trmNo) {
        requireMember(context, coId);
        return view(findTerm(coId, trmNo));
    }

    @Transactional(readOnly = true)
    public Composition compose(ViewContext context, String coId, String input) {
        requireMember(context, coId);
        String raw = Objects.toString(input, "").strip();
        if (raw.length() > 500) {
            throw badRequest("단어 입력은 500자 이하로 입력하세요.");
        }
        List<String> names = new ArrayList<>();
        for (String part : raw.split("\\s+")) {
            if (!part.isEmpty()) {
                names.add(NamePolicy.normalize(part));
            }
        }
        if (names.size() > MAX_WORDS) {
            throw badRequest("단어는 " + MAX_WORDS + "개까지 입력할 수 있습니다.");
        }
        List<WordRow> found = names.isEmpty() ? List.of() : wordMapper.findByNames(coId, names);
        List<Piece> pieces = new ArrayList<>();
        List<String> abbrs = new ArrayList<>();
        List<String> parts = new ArrayList<>();
        for (String name : names) {
            WordRow word = found.stream().filter(w -> w.wordKornm.equals(name)).findFirst().orElse(null);
            if (word == null) {
                List<ForbiddenRow> owners = wordMapper.findForbiddenOwners(coId, List.of(name));
                pieces.add(new Piece(name, null, null, null, owners.isEmpty() ? null : owners.get(0).wordKornm));
                abbrs.add("?");
                parts.add(name + "(?)");
            } else {
                pieces.add(new Piece(name, word.wordNo, word.engAbbrNm, word.clswdYn, null));
                abbrs.add(word.engAbbrNm);
                parts.add(name + "(" + word.engAbbrNm + ")");
            }
        }
        return new Composition(String.join("", names), String.join("_", abbrs), String.join(" + ", parts), pieces);
    }

    @Transactional(readOnly = true)
    public List<Check> validation(ViewContext context, String coId, Long trmNo) {
        requireMember(context, coId);
        TermRow term = findTerm(coId, trmNo);
        List<WordRow> words = termMapper.findWords(trmNo);
        List<String> names = words.stream().map(w -> w.wordKornm).toList();
        StdDomainRow domain = domainMapper.findById(term.domainNo);
        return List.of(
                new Check("구성 단어 등록·사용 가능",
                        !words.isEmpty() && words.stream().allMatch(w -> WordRow.STAT_ACTIVE.equals(w.stdStatCd))),
                new Check("영문명이 단어 약어 조합과 일치", term.trmEngNm.equals(englishName(words))),
                new Check("금칙어 없음", names.isEmpty() || wordMapper.findForbiddenOwners(coId, names).isEmpty()),
                new Check("마지막 단어가 분류어", !words.isEmpty() && "Y".equals(words.get(words.size() - 1).clswdYn)),
                new Check("도메인 " + term.domainNm + " 사용 가능", "ACTIVE".equals(domain.stdStatCd)));
    }

    @Transactional
    public TermDetail create(ViewContext context, String coId, TermForm form) {
        requireWriter(context, coId);
        requireOneDomain(form);
        List<Long> wordNos = requireWords(form.wordNos());
        companyMapper.lockById(coId);
        TermRow term = newTerm(coId, wordNos, form, false);
        LocalDateTime now = LocalDateTime.now(clock);
        term.domainNo = form.newDomain() == null
                ? lockUsableDomain(coId, form.domainNo(), false).domainNo
                : createDomain(coId, term.trmNm, form.newDomain(), context.userNo, now);
        try {
            termMapper.insertTerm(term, context.userNo, now);
        } catch (DuplicateKeyException e) {
            throw conflict(DUPLICATE);
        }
        insertWords(term.trmNo, wordNos);
        return view(termMapper.findById(term.trmNo));
    }

    @Transactional
    public TermDetail update(ViewContext context, String coId, Long trmNo, TermForm form) {
        requireWriter(context, coId);
        requireOneDomain(form);
        Change change = compare(coId, trmNo, form);
        if (requestMapper.countWaitingChange(RequestRow.KIND_TERM, trmNo) > 0) {
            throw conflict(PENDING_CHANGE);
        }
        TermRow before = change.before();
        TermRow term = change.term();

        LocalDateTime now = LocalDateTime.now(clock);
        if (change.domainChanged()) {
            term.domainNo = form.newDomain() == null
                    ? form.domainNo()
                    : createDomain(coId, before.trmNm, form.newDomain(), context.userNo, now);
            history(before, "도메인", before.domainNm, null, context.userNo, now);
        }
        if (change.wordsChanged()) {
            history(before, "구성단어", combination(change.oldWords()), null, context.userNo, now);
            if (!term.trmEngNm.equals(before.trmEngNm)) {
                history(before, "영문명", before.trmEngNm, null, context.userNo, now);
            }
            termMapper.deleteCompoWords(trmNo);
            insertWords(trmNo, change.wordNos());
        }
        if (change.definitionChanged()) {
            history(before, "정의", before.definCnts, null, context.userNo, now);
        }
        termMapper.updateTerm(term, context.userNo, now);
        return view(termMapper.findById(trmNo));
    }

    /** USER의 등록 신청. "도메인 함께"는 용어 신청 한 건에 담는다 */
    @Transactional
    public Long requestCreate(ViewContext context, String coId, TermForm form) {
        requireRequester(context, coId);
        requireOneDomain(form);
        List<Long> wordNos = requireWords(form.wordNos());
        companyMapper.lockById(coId);
        TermRow term = newTerm(coId, wordNos, form, true);
        LocalDateTime now = LocalDateTime.now(clock);
        StdDomainRow newDomain = null;
        List<CodeValueRow> values = List.of();
        if (form.newDomain() == null) {
            term.domainNo = lockUsableDomain(coId, form.domainNo(), true).domainNo;
        } else {
            requireFreeDomainName(coId, term.trmNm);
            newDomain = domainService.validated(coId, term.trmNm, form.newDomain());
            values = domainService.codeValues(newDomain, form.newDomain().codeValues());
            newDomain.stdStatCd = "WAIT";
            domainService.insert(newDomain, values, context.userNo, now);
            term.domainNo = newDomain.domainNo;
        }
        term.stdStatCd = TermRow.STAT_WAIT;
        try {
            termMapper.insertTerm(term, context.userNo, now);
        } catch (DuplicateKeyException e) {
            throw conflict(DUPLICATE);
        }
        insertWords(term.trmNo, wordNos);
        return writeRequest(context, coId, false, form.requestReason(), term, wordNos, newDomain, values);
    }

    /** 등록 신청 승인: 구성 단어와 도메인을 다시 확인하고 승인 대기 용어(와 함께 만든 도메인)를 사용 상태로 바꾼다 */
    @Transactional
    public void activate(ViewContext context, String coId, Long trmNo, boolean withDomain) {
        requireWriter(context, coId);
        TermRow term = termMapper.findById(trmNo);
        if (term == null || !term.coId.equals(coId)) {
            throw notFound(MISSING);
        }
        // 잠금 순서는 단어, 도메인, 용어다(LR-02)
        List<WordRow> words = lockWords(coId, termMapper.findWords(trmNo).stream().map(w -> w.wordNo).toList(), false);
        if (withDomain) {
            domainService.activate(context, coId, term.domainNo);
        }
        lockUsableDomain(coId, term.domainNo, false);
        TermRow locked = termMapper.lockById(trmNo);
        if (!TermRow.STAT_WAIT.equals(locked.stdStatCd)) {
            throw conflict("승인 대기 중인 용어가 아닙니다.");
        }
        if (!checkedEnglishName(words).equals(locked.trmEngNm)) {
            throw conflict("구성 단어의 영문약어가 신청 때와 다릅니다.");
        }
        termMapper.activate(trmNo, context.userNo, LocalDateTime.now(clock));
    }

    @Transactional
    public Long requestUpdate(ViewContext context, String coId, Long trmNo, TermForm form) {
        requireRequester(context, coId);
        requireOneDomain(form);
        Change change = compare(coId, trmNo, form);
        if (requestMapper.countWaitingChange(RequestRow.KIND_TERM, trmNo) > 0) {
            throw conflict(PENDING_CHANGE);
        }
        TermRow term = change.term();
        term.trmNm = change.before().trmNm;
        return saveRequest(context, coId, true, term, change.wordNos(), form);
    }

    // 호출한 쪽이 잡는 예외로 바깥 트랜잭션이 롤백 전용이 되지 않게 트랜잭션을 달지 않는다. 잠금 없이 읽기만 한다
    public void validateCreate(String coId, TermForm form) {
        List<WordRow> words = activeWords(coId, requireWords(form.wordNos()));
        optional(form.definition(), 4000, "정의는 4000자 이하로 입력하세요.");
        String name = termName(words);
        checkedEnglishName(words);
        checkTermName(coId, name);
        requireActiveDomain(coId, form.domainNo());
    }

    // 바뀐 내용이 없으면 false. 단어 집합은 바꿀 수 없다
    public boolean validateUpdate(String coId, Long trmNo, TermForm form) {
        TermRow before = findTerm(coId, trmNo);
        List<Long> oldWordNos = termMapper.findWords(trmNo).stream().map(w -> w.wordNo).toList();
        if (!requireWords(form.wordNos()).equals(oldWordNos)) {
            throw badRequest("단어 집합은 수정에서 바꿀 수 없습니다.");
        }
        String definition = optional(form.definition(), 4000, "정의는 4000자 이하로 입력하세요.");
        boolean domainChanged = !form.domainNo().equals(before.domainNo);
        boolean definitionChanged = !Objects.equals(definition, before.definCnts);
        if (!domainChanged && !definitionChanged) {
            return false;
        }
        if (domainChanged) {
            requireActiveDomain(coId, form.domainNo());
            if (termMapper.countColumnReferences(trmNo) > 0) {
                throw badRequest("사용 중인 용어는 정의만 변경할 수 있습니다.");
            }
        }
        if (requestMapper.countWaitingChange(RequestRow.KIND_TERM, trmNo) > 0) {
            throw conflict(PENDING_CHANGE);
        }
        return true;
    }

    private List<WordRow> activeWords(String coId, List<Long> wordNos) {
        List<WordRow> words = new ArrayList<>();
        for (Long wordNo : wordNos) {
            WordRow word = wordMapper.findById(wordNo);
            if (word == null || !word.coId.equals(coId) || WordRow.STAT_DISCARDED.equals(word.stdStatCd)) {
                throw badRequest("사용할 수 없는 단어가 있습니다.");
            }
            words.add(word);
        }
        if (!"Y".equals(words.get(words.size() - 1).clswdYn)) {
            throw badRequest("마지막 단어는 분류어여야 합니다.");
        }
        return words;
    }

    private void requireActiveDomain(String coId, Long domainNo) {
        StdDomainRow domain = domainNo == null ? null : domainMapper.findById(domainNo);
        if (domain == null || !domain.coId.equals(coId) || "DISCARDED".equals(domain.stdStatCd)) {
            throw badRequest("사용할 수 없는 도메인입니다.");
        }
    }

    private Long saveRequest(ViewContext context, String coId, boolean change, TermRow term, List<Long> wordNos,
            TermForm form) {
        StdDomainRow newDomain = null;
        List<CodeValueRow> values = List.of();
        if (form.newDomain() == null) {
            term.domainNo = lockUsableDomain(coId, form.domainNo(), true).domainNo;
        } else {
            requireFreeDomainName(coId, term.trmNm);
            newDomain = domainService.validated(coId, term.trmNm, form.newDomain());
            values = domainService.codeValues(newDomain, form.newDomain().codeValues());
            term.domainNo = null;
        }
        return writeRequest(context, coId, change, form.requestReason(), term, wordNos, newDomain, values);
    }

    private Long writeRequest(ViewContext context, String coId, boolean change, String reason, TermRow term,
            List<Long> wordNos, StdDomainRow newDomain, List<CodeValueRow> values) {
        RequestRow request = requestHeader(context, coId, RequestRow.KIND_TERM, change, reason,
                LocalDateTime.now(clock));
        requestMapper.insertRequest(request);
        requestMapper.insertTermRqt(request.rqtNo, term);
        int seq = 1;
        for (Long wordNo : wordNos) {
            requestMapper.insertTermRqtWord(request.rqtNo, seq++, wordNo);
        }
        if (newDomain != null) {
            requestMapper.insertDomainRqt(request.rqtNo, newDomain);
            for (CodeValueRow value : values) {
                requestMapper.insertCodeValueRqt(request.rqtNo, value);
            }
        }
        return request.rqtNo;
    }

    private TermRow newTerm(String coId, List<Long> wordNos, TermForm form, boolean allowWaitingWord) {
        TermRow term = new TermRow();
        term.coId = coId;
        term.definCnts = optional(form.definition(), 4000, "정의는 4000자 이하로 입력하세요.");
        term.stdStatCd = TermRow.STAT_ACTIVE;
        List<WordRow> words = lockWords(coId, wordNos, allowWaitingWord);
        term.trmNm = termName(words);
        term.trmEngNm = checkedEnglishName(words);
        checkTermName(coId, term.trmNm);
        return term;
    }

    private void checkTermName(String coId, String name) {
        TermRow existing = termMapper.findByNameAny(coId, name);
        if (existing != null) {
            throw conflict(TermRow.STAT_WAIT.equals(existing.stdStatCd) ? WAITING : DUPLICATE);
        }
        if (requestMapper.countWaitingName(RequestRow.KIND_TERM, coId, name) > 0) {
            throw conflict(WAITING);
        }
    }

    private Change compare(String coId, Long trmNo, TermForm form) {
        List<Long> wordNos = requireWords(form.wordNos());
        companyMapper.lockById(coId);
        TermRow current = findTerm(coId, trmNo);
        List<WordRow> oldWords = termMapper.findWords(trmNo);
        boolean wordsChanged = !wordNos.equals(oldWords.stream().map(w -> w.wordNo).toList());
        boolean domainChanged = form.newDomain() != null || !form.domainNo().equals(current.domainNo);

        // 잠금 순서는 단어, 도메인, 용어다(LR-02)
        List<WordRow> words = wordsChanged ? lockWords(coId, wordNos, false) : oldWords;
        if (domainChanged && form.newDomain() == null) {
            lockUsableDomain(coId, form.domainNo(), false);
        }
        TermRow before = termMapper.lockById(trmNo);
        if (TermRow.STAT_DISCARDED.equals(before.stdStatCd)) {
            throw conflict("폐기한 용어입니다.");
        }
        if (TermRow.STAT_WAIT.equals(before.stdStatCd)) {
            throw conflict("승인 대기 중인 용어입니다. 승인된 뒤에 다시 시도하세요.");
        }
        if (!before.version().equals(form.version())) {
            throw conflict(STALE);
        }
        if ((wordsChanged || domainChanged) && termMapper.countColumnReferences(trmNo) > 0) {
            throw badRequest("사용 중인 용어는 정의만 변경할 수 있습니다.");
        }
        TermRow term = new TermRow();
        term.trmNo = trmNo;
        term.coId = coId;
        term.definCnts = optional(form.definition(), 4000, "정의는 4000자 이하로 입력하세요.");
        term.trmEngNm = before.trmEngNm;
        term.domainNo = before.domainNo;
        if (wordsChanged) {
            if (!termName(words).equals(before.trmNm)) {
                throw badRequest("용어명은 변경할 수 없습니다.");
            }
            term.trmEngNm = checkedEnglishName(words);
        }
        boolean definitionChanged = !Objects.equals(term.definCnts, before.definCnts);
        if (!wordsChanged && !domainChanged && !definitionChanged) {
            throw badRequest("변경한 내용이 없습니다.");
        }
        return new Change(before, term, oldWords, wordNos, wordsChanged, domainChanged, definitionChanged);
    }

    @Transactional
    public StatusResult changeStatus(ViewContext context, String coId, Long trmNo, String status, String reason) {
        requireWriter(context, coId);
        boolean discard = TermRow.STAT_DISCARDED.equals(status);
        if (!discard && !TermRow.STAT_UNUSABLE.equals(status)) {
            throw badRequest("폐기나 사용 불가만 할 수 있습니다.");
        }
        String cause = reason(reason);
        companyMapper.lockById(coId);
        TermRow term = termMapper.lockById(trmNo);
        if (term == null || !term.coId.equals(coId)) {
            throw notFound(MISSING);
        }
        if (TermRow.STAT_DISCARDED.equals(term.stdStatCd)) {
            throw conflict("폐기한 용어입니다.");
        }
        if (TermRow.STAT_WAIT.equals(term.stdStatCd)) {
            throw conflict("승인 대기 중인 용어입니다. 승인된 뒤에 다시 시도하세요.");
        }
        if (requestMapper.countWaitingChange(RequestRow.KIND_TERM, trmNo) > 0) {
            throw conflict(PENDING_CHANGE);
        }
        int references = termMapper.countColumnReferences(trmNo);
        if (discard && references > 0) {
            throw conflict("사용 중인 용어는 폐기할 수 없습니다.");
        }
        if (!discard && !TermRow.STAT_ACTIVE.equals(term.stdStatCd)) {
            throw conflict("이미 사용 불가 상태입니다.");
        }
        if (!discard && references == 0) {
            throw badRequest("연결된 컬럼이 없는 용어는 폐기하세요.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        history(term, "상태", term.stdStatCd, cause, context.userNo, now);
        termMapper.updateStatus(trmNo, status, context.userNo, now);
        if (discard) {
            return new StatusResult(0);
        }
        String content = term.trmNm + " 용어가 사용 불가 상태입니다. 다른 용어로 변경하세요. 사유: " + cause;
        return new StatusResult(termMapper.insertColumnAdvices(trmNo, content, now));
    }

    private void requireOneDomain(TermForm form) {
        if ((form.domainNo() == null) == (form.newDomain() == null)) {
            throw badRequest("도메인을 선택하거나 도메인 함께 저장 중 하나만 입력하세요.");
        }
    }

    private List<Long> requireWords(List<Long> wordNos) {
        if (wordNos == null || wordNos.isEmpty() || wordNos.size() > MAX_WORDS
                || wordNos.stream().anyMatch(Objects::isNull)) {
            throw badRequest("단어를 입력하세요.");
        }
        return wordNos;
    }

    private List<WordRow> lockWords(String coId, List<Long> wordNos, boolean allowWaitingWord) {
        Map<Long, WordRow> locked = new TreeMap<>();
        for (Long wordNo : wordNos) {
            locked.put(wordNo, null);
        }
        for (Map.Entry<Long, WordRow> entry : locked.entrySet()) {
            WordRow word = wordMapper.lockShare(entry.getKey());
            if (word == null || !word.coId.equals(coId)) {
                throw badRequest("사용할 수 없는 단어가 있습니다.");
            }
            boolean waiting = WordRow.STAT_WAIT.equals(word.stdStatCd);
            if (waiting && !allowWaitingWord) {
                throw badRequest("구성 단어 '" + word.wordKornm + "'이(가) 승인 대기 중입니다. 단어를 먼저 승인하세요.");
            }
            if (!waiting && !WordRow.STAT_ACTIVE.equals(word.stdStatCd)) {
                throw badRequest("구성 단어 '" + word.wordKornm + "'이(가) 반려되어 승인할 수 없습니다.");
            }
            entry.setValue(word);
        }
        List<WordRow> words = wordNos.stream().map(locked::get).toList();
        if (!"Y".equals(words.get(words.size() - 1).clswdYn)) {
            throw badRequest("마지막 단어는 분류어여야 합니다.");
        }
        return words;
    }

    private StdDomainRow lockUsableDomain(String coId, Long domainNo, boolean allowWaitingDomain) {
        StdDomainRow domain = domainMapper.lockShare(domainNo);
        if (domain == null || !domain.coId.equals(coId)) {
            throw badRequest("사용할 수 없는 도메인입니다.");
        }
        boolean waiting = "WAIT".equals(domain.stdStatCd);
        if (waiting && !allowWaitingDomain) {
            throw badRequest("도메인 '" + domain.domainNm + "'이(가) 승인 대기 중입니다. 도메인을 먼저 승인하세요.");
        }
        if (!waiting && !"ACTIVE".equals(domain.stdStatCd)) {
            throw badRequest("도메인 '" + domain.domainNm + "'이(가) 반려되어 승인할 수 없습니다.");
        }
        return domain;
    }

    private Long createDomain(String coId, String name, DomainForm form, Long userNo, LocalDateTime now) {
        requireFreeDomainName(coId, name);
        StdDomainRow domain = domainService.validated(coId, name, form);
        List<CodeValueRow> values = domainService.codeValues(domain, form.codeValues());
        domainService.insert(domain, values, userNo, now);
        return domain.domainNo;
    }

    private void requireFreeDomainName(String coId, String name) {
        if (domainMapper.findByName(coId, name) != null
                || requestMapper.countWaitingName(RequestRow.KIND_DOMAIN, coId, name) > 0) {
            throw conflict(DOMAIN_NAME_TAKEN);
        }
    }

    private void insertWords(Long trmNo, List<Long> wordNos) {
        int seq = 1;
        for (Long wordNo : wordNos) {
            termMapper.insertCompoWord(trmNo, seq++, wordNo);
        }
    }

    private TermRow findTerm(String coId, Long trmNo) {
        TermRow term = termMapper.findById(trmNo);
        if (term == null || !term.coId.equals(coId) || TermRow.STAT_DISCARDED.equals(term.stdStatCd)) {
            throw notFound(MISSING);
        }
        return term;
    }

    private void history(TermRow term, String itemNm, String before, String reason, Long userNo, LocalDateTime now) {
        termMapper.insertHist(term.coId, term.trmNo, itemNm, before, reason, userNo, now);
    }

    private TermDetail view(TermRow row) {
        List<WordRow> words = termMapper.findWords(row.trmNo);
        return new TermDetail(row.trmNo, row.trmNm, row.trmEngNm, words.stream().map(w -> w.wordNo).toList(),
                String.join(" ", words.stream().map(w -> w.wordKornm).toList()), combination(words), row.domainNo,
                row.domainNm, format(row), row.definCnts, row.stdStatCd,
                termMapper.countColumnReferences(row.trmNo) > 0, row.version(),
                requestMapper.countWaitingChange(RequestRow.KIND_TERM, row.trmNo) > 0);
    }

    private static String termName(List<WordRow> words) {
        String name = String.join("", words.stream().map(w -> w.wordKornm).toList());
        if (name.length() > 100) {
            throw badRequest("용어명은 100자 이내여야 합니다.");
        }
        return name;
    }

    private static String checkedEnglishName(List<WordRow> words) {
        String name = englishName(words);
        if (name.length() > 128) {
            throw badRequest("용어 영문명은 128자 이내여야 합니다.");
        }
        return name;
    }

    private static String englishName(List<WordRow> words) {
        return String.join("_", words.stream().map(w -> w.engAbbrNm).toList());
    }

    private static String combination(List<WordRow> words) {
        return String.join(" + ", words.stream().map(w -> w.wordKornm + "(" + w.engAbbrNm + ")").toList());
    }

    private static String format(TermRow row) {
        return StdDomainRow.format(row.dataTypeNm, row.domainLenth, row.domainScale);
    }
}
