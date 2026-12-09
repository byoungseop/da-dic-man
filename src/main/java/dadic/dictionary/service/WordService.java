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
import static dadic.dictionary.service.StandardRules.required;
import static dadic.dictionary.service.StandardRules.requestHeader;
import static dadic.dictionary.service.StandardRules.requireMember;
import static dadic.dictionary.service.StandardRules.requireRequester;
import static dadic.dictionary.service.StandardRules.requireWriter;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dadic.common.NamePolicy;
import dadic.common.security.Access;
import dadic.common.security.ViewContext;
import dadic.common.web.Xlsx;
import dadic.dictionary.mapper.WordMapper;
import dadic.dictionary.row.ForbiddenRow;
import dadic.dictionary.row.WordRow;
import dadic.request.mapper.RequestMapper;
import dadic.request.row.RequestRow;
import dadic.user.mapper.CompanyMapper;

@Service
public class WordService {

    public record WordItem(Long wordNo, String wordNm, String engAbbrNm, String engFullNm, String classWordYn,
            String domainClasfNm, String synonymNms, int prioritySeq, int usageCount) {
    }

    public record WordPage(List<WordItem> items, int total, int page, int size) {
    }

    public record Synonym(Long wordNo, String wordNm, String engFullNm, int prioritySeq) {
    }

    public record WordDetail(Long wordNo, String wordNm, String engAbbrNm, String engFullNm, String classWordYn,
            String domainClasfCd, String definition, List<String> forbiddenWords, boolean inUse, String version, List<Synonym> synonyms,
            boolean pending) {
    }

    public record WordForm(String wordNm, String engAbbrNm, String engFullNm, String classWordYn, String domainClasfCd,
            String definition, String forbiddenWords, List<Long> priorityOrder, String version, String requestReason) {
    }

    private record Change(WordRow word, List<String> forbidden, List<String> oldForbidden, boolean abbrChanged,
            boolean forbiddenChanged, boolean fieldChanged) {
    }

    private static final String DUPLICATE = "이미 있는 단어입니다.";
    private static final String MISSING = "없는 단어입니다.";
    private static final String WAITING = "대기 중인 신청에 같은 단어가 있습니다.";

    private final WordMapper wordMapper;
    private final CompanyMapper companyMapper;
    private final RequestMapper requestMapper;
    private final Clock clock;

    public WordService(WordMapper wordMapper, CompanyMapper companyMapper, RequestMapper requestMapper, Clock clock) {
        this.wordMapper = wordMapper;
        this.companyMapper = companyMapper;
        this.requestMapper = requestMapper;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public WordPage list(ViewContext context, String coId, String name, String fullName, int page, int size) {
        requireMember(context, coId);
        int pageSize = pageSize(size);
        int pageNo = Math.max(1, page);
        String nameKey = likeKey(name);
        String fullKey = likeKey(fullName);
        List<WordItem> items = new ArrayList<>();
        for (WordRow row : wordMapper.findList(coId, nameKey, fullKey, pageSize, (long) (pageNo - 1) * pageSize)) {
            items.add(new WordItem(row.wordNo, row.wordKornm, row.engAbbrNm, row.engFullNm, row.clswdYn,
                    row.domainClasfNm, row.synonymNms, row.frstSeqno, row.usageCount));
        }
        return new WordPage(items, wordMapper.countList(coId, nameKey, fullKey), pageNo, pageSize);
    }

    @Transactional(readOnly = true)
    public Xlsx.Table export(ViewContext context, String coId, String name, String fullName) {
        requireMember(context, coId);
        List<WordRow> rows = wordMapper.findExport(coId, likeKey(name), likeKey(fullName));
        Map<Long, List<String>> forbidden = wordMapper.findCompanyForbidden(coId).stream().collect(Collectors
                .groupingBy(row -> row.wordNo, Collectors.mapping(row -> row.fbwordNm, Collectors.toList())));
        return new Xlsx.Table("WORDS",
                List.of("한글명", "영문 약어", "영문 정식명", "정의", "분류어 여부", "도메인 분류", "이음동의어", "금칙어"),
                priorityKept(rows).stream()
                        .map(row -> Arrays.asList(row.wordKornm, row.engAbbrNm, row.engFullNm, row.definCnts,
                                row.clswdYn, row.domainClasfNm, row.synonymNms,
                                String.join(",", forbidden.getOrDefault(row.wordNo, List.of()))))
                        .toList());
    }

    // 업로드는 위 행이 우선하므로, 이름순을 지키되 같은 약어끼리는 우선순위 순서로 자리를 바꾼다
    private static List<WordRow> priorityKept(List<WordRow> rows) {
        Map<String, Deque<WordRow>> byAbbr = rows.stream()
                .sorted(Comparator.comparing((WordRow row) -> row.frstSeqno).thenComparing(row -> row.wordNo))
                .collect(Collectors.groupingBy(row -> row.engAbbrNm, Collectors.toCollection(ArrayDeque::new)));
        return rows.stream().map(row -> byAbbr.get(row.engAbbrNm).removeFirst()).toList();
    }

    @Transactional(readOnly = true)
    public WordDetail detail(ViewContext context, String coId, Long wordNo) {
        requireMember(context, coId);
        WordRow row = wordMapper.findById(wordNo);
        if (row == null || !row.coId.equals(coId) || WordRow.STAT_DISCARDED.equals(row.stdStatCd)) {
            throw notFound(MISSING);
        }
        return view(row);
    }

    @Transactional(readOnly = true)
    public List<Synonym> synonyms(ViewContext context, String coId, String engAbbrNm) {
        requireMember(context, coId);
        return synonymsOf(coId, NamePolicy.normalize(engAbbrNm));
    }

    @Transactional
    public WordDetail create(ViewContext context, String coId, WordForm form) {
        requireWriter(context, coId);
        WordRow word = newWord(coId, form);
        List<String> forbidden = forbiddenWords(form.forbiddenWords());

        companyMapper.lockById(coId);
        checkNewName(coId, word.wordKornm, forbidden);

        List<WordRow> group = wordMapper.findByAbbr(coId, word.engAbbrNm);
        word.frstSeqno = group.size() + 1;
        LocalDateTime now = LocalDateTime.now(clock);
        try {
            wordMapper.insertWord(word, context.userNo, now);
        } catch (DuplicateKeyException e) {
            throw conflict(DUPLICATE);
        }
        for (String item : forbidden) {
            wordMapper.insertForbidden(word.wordNo, item);
        }
        renumber(coId, group, context.userNo, now);
        return view(wordMapper.findById(word.wordNo));
    }

    @Transactional
    public WordDetail update(ViewContext context, String coId, Long wordNo, WordForm form) {
        requireWriter(context, coId);
        companyMapper.lockById(coId);
        WordRow before = lockWord(coId, wordNo);
        Change change = compare(coId, before, form);
        WordRow word = change.word();
        List<String> forbidden = change.forbidden();
        List<String> oldForbidden = change.oldForbidden();
        boolean abbrChanged = change.abbrChanged();
        boolean forbiddenChanged = change.forbiddenChanged();
        boolean fieldChanged = change.fieldChanged();
        if ((fieldChanged || forbiddenChanged) && requestMapper.countWaitingChange(RequestRow.KIND_WORD, wordNo) > 0) {
            throw conflict(PENDING_CHANGE);
        }

        LocalDateTime now = LocalDateTime.now(clock);
        boolean orderChanged = false;
        if (!abbrChanged && form.priorityOrder() != null && !form.priorityOrder().isEmpty()) {
            orderChanged = renumber(coId, ordered(wordMapper.findByAbbr(coId, before.engAbbrNm), form.priorityOrder()),
                    context.userNo, now);
        }
        if (!fieldChanged && !forbiddenChanged && !orderChanged) {
            throw badRequest("변경한 내용이 없습니다.");
        }

        if (abbrChanged) {
            history(before, "영문약어", before.engAbbrNm, null, context.userNo, now);
        }
        if (!Objects.equals(word.engFullNm, before.engFullNm)) {
            history(before, "영문정식명", before.engFullNm, null, context.userNo, now);
        }
        if (!word.clswdYn.equals(before.clswdYn)) {
            history(before, "분류어여부", before.clswdYn, null, context.userNo, now);
        }
        if (!Objects.equals(word.domainClasfCd, before.domainClasfCd)) {
            history(before, "도메인분류", before.domainClasfCd, null, context.userNo, now);
        }
        if (!Objects.equals(word.definCnts, before.definCnts)) {
            history(before, "정의", before.definCnts, null, context.userNo, now);
        }
        if (forbiddenChanged) {
            history(before, "금칙어", String.join(",", oldForbidden), null, context.userNo, now);
            wordMapper.deleteForbidden(wordNo);
            for (String item : forbidden) {
                wordMapper.insertForbidden(wordNo, item);
            }
        }

        List<WordRow> newGroup = abbrChanged ? wordMapper.findByAbbr(coId, word.engAbbrNm) : List.of();
        wordMapper.updateWord(word, context.userNo, now);
        if (abbrChanged) {
            renumber(coId, wordMapper.findByAbbr(coId, before.engAbbrNm), context.userNo, now);
            List<WordRow> appended = new ArrayList<>(newGroup);
            appended.add(before);
            renumber(coId, appended, context.userNo, now);
        }
        return view(wordMapper.findById(wordNo));
    }

    @Transactional
    public void discard(ViewContext context, String coId, Long wordNo, String status, String reason) {
        requireWriter(context, coId);
        if (!WordRow.STAT_DISCARDED.equals(status)) {
            throw badRequest("단어는 폐기만 할 수 있습니다.");
        }
        String cause = reason(reason);
        companyMapper.lockById(coId);
        WordRow word = lockWord(coId, wordNo);
        if (wordMapper.countUsage(wordNo) > 0) {
            throw conflict("사용 중인 단어는 폐기할 수 없습니다.");
        }
        if (requestMapper.countWaitingChange(RequestRow.KIND_WORD, wordNo) > 0) {
            throw conflict(PENDING_CHANGE);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        history(word, "상태", word.stdStatCd, cause, context.userNo, now);
        wordMapper.discard(wordNo, context.userNo, now);
        renumber(coId, wordMapper.findByAbbr(coId, word.engAbbrNm), context.userNo, now);
    }

    /** USER의 등록 신청. 직접 등록과 같은 확인을 거쳐 신청 테이블에만 저장한다 */
    @Transactional
    public Long requestCreate(ViewContext context, String coId, WordForm form) {
        requireRequester(context, coId);
        requireNoPriority(form);
        WordRow word = newWord(coId, form);
        List<String> forbidden = forbiddenWords(form.forbiddenWords());
        companyMapper.lockById(coId);
        checkNewName(coId, word.wordKornm, forbidden);
        word.stdStatCd = WordRow.STAT_WAIT;
        word.frstSeqno = 0;
        try {
            wordMapper.insertWord(word, context.userNo, LocalDateTime.now(clock));
        } catch (DuplicateKeyException e) {
            throw conflict(DUPLICATE);
        }
        for (String item : forbidden) {
            wordMapper.insertForbidden(word.wordNo, item);
        }
        return saveRequest(context, coId, false, form.requestReason(), word, forbidden);
    }

    /** 등록 신청 승인: 승인 대기 단어를 사용 상태로 바꾸고 이음동의어 끝 순번을 준다 */
    @Transactional
    public void activate(ViewContext context, String coId, Long wordNo) {
        requireWriter(context, coId);
        WordRow word = wordMapper.lockById(wordNo);
        if (word == null || !word.coId.equals(coId)) {
            throw notFound(MISSING);
        }
        if (!WordRow.STAT_WAIT.equals(word.stdStatCd)) {
            throw conflict("승인 대기 중인 단어가 아닙니다.");
        }
        List<WordRow> group = wordMapper.findByAbbr(coId, word.engAbbrNm);
        LocalDateTime now = LocalDateTime.now(clock);
        wordMapper.activate(wordNo, group.size() + 1, context.userNo, now);
        renumber(coId, group, context.userNo, now);
    }

    @Transactional
    public Long requestUpdate(ViewContext context, String coId, Long wordNo, WordForm form) {
        requireRequester(context, coId);
        requireNoPriority(form);
        companyMapper.lockById(coId);
        WordRow before = lockWord(coId, wordNo);
        Change change = compare(coId, before, form);
        if (!change.fieldChanged() && !change.forbiddenChanged()) {
            throw badRequest("변경한 내용이 없습니다.");
        }
        if (requestMapper.countWaitingChange(RequestRow.KIND_WORD, wordNo) > 0) {
            throw conflict(PENDING_CHANGE);
        }
        return saveRequest(context, coId, true, form.requestReason(), change.word(), change.forbidden());
    }

    // 호출한 쪽이 잡는 예외로 바깥 트랜잭션이 롤백 전용이 되지 않게 트랜잭션을 달지 않는다
    public void validateCreate(String coId, WordForm form) {
        WordRow word = newWord(coId, form);
        checkNewName(coId, word.wordKornm, forbiddenWords(form.forbiddenWords()));
    }

    // 바뀐 내용이 없으면 false
    public boolean validateUpdate(String coId, Long wordNo, WordForm form) {
        WordRow before = wordMapper.findById(wordNo);
        if (before == null || !before.coId.equals(coId) || WordRow.STAT_DISCARDED.equals(before.stdStatCd)) {
            throw notFound(MISSING);
        }
        Change change = compare(coId, before, new WordForm(form.wordNm(), form.engAbbrNm(), form.engFullNm(),
                form.classWordYn(), form.domainClasfCd(), form.definition(), form.forbiddenWords(), null,
                before.version(), null));
        if (!change.fieldChanged() && !change.forbiddenChanged()) {
            return false;
        }
        if (requestMapper.countWaitingChange(RequestRow.KIND_WORD, wordNo) > 0) {
            throw conflict(PENDING_CHANGE);
        }
        return true;
    }

    private Long saveRequest(ViewContext context, String coId, boolean change, String reason, WordRow word,
            List<String> forbidden) {
        RequestRow request = requestHeader(context, coId, RequestRow.KIND_WORD, change, reason, LocalDateTime.now(clock));
        requestMapper.insertRequest(request);
        requestMapper.insertWordRqt(request.rqtNo, word);
        for (String item : forbidden) {
            requestMapper.insertWordRqtForbidden(request.rqtNo, item);
        }
        return request.rqtNo;
    }

    private void requireNoPriority(WordForm form) {
        if (form.priorityOrder() != null && !form.priorityOrder().isEmpty()) {
            throw Access.forbidden();
        }
    }

    private WordRow newWord(String coId, WordForm form) {
        WordRow word = new WordRow();
        word.coId = coId;
        word.wordKornm = required(NamePolicy.normalize(form.wordNm()), 100, "한글명은 1자 이상 100자 이하로 입력하세요.");
        fill(word, form);
        word.stdStatCd = WordRow.STAT_ACTIVE;
        return word;
    }

    private void checkNewName(String coId, String wordNm, List<String> forbidden) {
        List<WordRow> existing = wordMapper.findByNames(coId, List.of(wordNm));
        if (!existing.isEmpty()) {
            throw conflict(WordRow.STAT_WAIT.equals(existing.get(0).stdStatCd) ? WAITING : DUPLICATE);
        }
        if (requestMapper.countWaitingName(RequestRow.KIND_WORD, coId, wordNm) > 0) {
            throw conflict(WAITING);
        }
        checkForbidden(coId, null, wordNm, forbidden);
    }

    private Change compare(String coId, WordRow before, WordForm form) {
        if (!before.version().equals(form.version())) {
            throw conflict(STALE);
        }
        if (form.wordNm() != null && !NamePolicy.normalize(form.wordNm()).equals(before.wordKornm)) {
            throw badRequest("한글명은 변경할 수 없습니다.");
        }
        WordRow word = new WordRow();
        word.wordNo = before.wordNo;
        word.coId = coId;
        word.wordKornm = before.wordKornm;
        fill(word, form);
        List<String> forbidden = forbiddenWords(form.forbiddenWords());
        List<String> oldForbidden = wordMapper.findForbidden(before.wordNo);

        boolean abbrChanged = !word.engAbbrNm.equals(before.engAbbrNm);
        if (abbrChanged && wordMapper.countUsage(before.wordNo) > 0) {
            throw badRequest("사용 중인 단어는 영문약어를 변경할 수 없습니다.");
        }
        boolean forbiddenChanged = !new HashSet<>(forbidden).equals(new HashSet<>(oldForbidden));
        if (forbiddenChanged) {
            checkForbidden(coId, before.wordNo, word.wordKornm, forbidden);
        }
        boolean classChanged = !word.clswdYn.equals(before.clswdYn);
        if (classChanged && wordMapper.countUsage(before.wordNo) > 0) {
            throw badRequest("사용 중인 단어는 분류어여부를 변경할 수 없습니다.");
        }
        boolean fieldChanged = abbrChanged || classChanged || !Objects.equals(word.engFullNm, before.engFullNm)
                || !Objects.equals(word.domainClasfCd, before.domainClasfCd)
                || !Objects.equals(word.definCnts, before.definCnts);
        return new Change(word, forbidden, oldForbidden, abbrChanged, forbiddenChanged, fieldChanged);
    }

    private WordRow lockWord(String coId, Long wordNo) {
        WordRow row = wordMapper.lockById(wordNo);
        if (row == null || !row.coId.equals(coId)) {
            throw notFound(MISSING);
        }
        if (WordRow.STAT_DISCARDED.equals(row.stdStatCd)) {
            throw conflict("폐기한 단어입니다.");
        }
        if (WordRow.STAT_WAIT.equals(row.stdStatCd)) {
            throw conflict("승인 대기 중인 단어입니다. 승인된 뒤에 다시 시도하세요.");
        }
        return row;
    }

    private void fill(WordRow word, WordForm form) {
        word.engAbbrNm = required(NamePolicy.normalize(form.engAbbrNm()), 30, "영문약어는 1자 이상 30자 이하로 입력하세요.");
        word.engFullNm = optional(form.engFullNm(), 200, "영문정식명은 200자 이하로 입력하세요.");
        word.definCnts = optional(form.definition(), 4000, "정의는 4000자 이하로 입력하세요.");
        String classWord = form.classWordYn() == null ? "N" : form.classWordYn();
        if (!"Y".equals(classWord) && !"N".equals(classWord)) {
            throw badRequest("분류어여부는 Y 또는 N입니다.");
        }
        word.clswdYn = classWord;
        if ("Y".equals(classWord)) {
            if (form.domainClasfCd() == null || wordMapper.countDomainClass(form.domainClasfCd()) == 0) {
                throw badRequest("분류어는 도메인 분류를 선택하세요.");
            }
            word.domainClasfCd = form.domainClasfCd();
        }
    }

    private List<String> forbiddenWords(String raw) {
        LinkedHashSet<String> words = new LinkedHashSet<>();
        if (raw != null) {
            for (String part : raw.split(",")) {
                String word = NamePolicy.normalize(part);
                if (word.length() > 100) {
                    throw badRequest("금칙어는 하나에 100자 이하로 입력하세요.");
                }
                if (!word.isEmpty()) {
                    words.add(word);
                }
            }
        }
        if (String.join(",", words).length() > 4000) {
            throw badRequest("금칙어는 모두 합해 4000자 이하로 입력하세요.");
        }
        return new ArrayList<>(words);
    }

    private void checkForbidden(String coId, Long selfNo, String wordNm, List<String> forbidden) {
        List<String> problems = new ArrayList<>();
        if (forbidden.contains(wordNm)) {
            problems.add("금칙어 '" + wordNm + "'은(는) 자기 단어명입니다.");
        }
        if (!forbidden.isEmpty()) {
            for (WordRow row : wordMapper.findByNames(coId, forbidden)) {
                if (!row.wordKornm.equals(wordNm)) {
                    problems.add("금칙어 '" + row.wordKornm + "'은(는) 등록된 단어입니다.");
                }
            }
            for (ForbiddenRow row : wordMapper.findForbiddenOwners(coId, forbidden)) {
                if (!row.wordNo.equals(selfNo)) {
                    problems.add("금칙어 '" + row.fbwordNm + "'은(는) 단어 '" + row.wordKornm + "'의 금칙어입니다.");
                }
            }
        }
        if (selfNo == null) {
            for (ForbiddenRow row : wordMapper.findForbiddenOwners(coId, List.of(wordNm))) {
                problems.add("'" + wordNm + "'은(는) 금칙어입니다. 대표 단어 '" + row.wordKornm + "'을(를) 사용하세요.");
            }
        }
        if (!problems.isEmpty()) {
            throw badRequest(String.join(" ", problems));
        }
    }

    private List<WordRow> ordered(List<WordRow> group, List<Long> order) {
        List<WordRow> sorted = new ArrayList<>();
        for (Long wordNo : order) {
            for (WordRow row : group) {
                if (row.wordNo.equals(wordNo) && !sorted.contains(row)) {
                    sorted.add(row);
                }
            }
        }
        if (sorted.size() != group.size() || order.size() != group.size()) {
            throw conflict("이음동의어 목록이 바뀌었습니다. 다시 열어 주세요.");
        }
        return sorted;
    }

    private boolean renumber(String coId, List<WordRow> group, Long userNo, LocalDateTime now) {
        boolean changed = false;
        int seq = 1;
        for (WordRow row : group) {
            if (row.frstSeqno != seq) {
                wordMapper.insertHist(coId, row.wordNo, "우선순번", String.valueOf(row.frstSeqno), null, userNo, now);
                wordMapper.updateSeqno(row.wordNo, seq, userNo, now);
                changed = true;
            }
            seq++;
        }
        return changed;
    }

    private void history(WordRow word, String itemNm, String before, String reason, Long userNo, LocalDateTime now) {
        wordMapper.insertHist(word.coId, word.wordNo, itemNm, before, reason, userNo, now);
    }

    private WordDetail view(WordRow row) {
        return new WordDetail(row.wordNo, row.wordKornm, row.engAbbrNm, row.engFullNm, row.clswdYn,
                row.domainClasfCd, row.definCnts,
                wordMapper.findForbidden(row.wordNo), wordMapper.countUsage(row.wordNo) > 0, row.version(),
                synonymsOf(row.coId, row.engAbbrNm),
                requestMapper.countWaitingChange(RequestRow.KIND_WORD, row.wordNo) > 0);
    }

    private List<Synonym> synonymsOf(String coId, String engAbbrNm) {
        List<Synonym> synonyms = new ArrayList<>();
        for (WordRow row : wordMapper.findByAbbr(coId, engAbbrNm)) {
            synonyms.add(new Synonym(row.wordNo, row.wordKornm, row.engFullNm, row.frstSeqno));
        }
        return synonyms;
    }
}
