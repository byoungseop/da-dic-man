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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dadic.common.NamePolicy;
import dadic.common.mapper.CodeMapper;
import dadic.common.security.ViewContext;
import dadic.common.web.Xlsx;
import dadic.dictionary.mapper.DomainMapper;
import dadic.dictionary.row.CodeValueRow;
import dadic.dictionary.row.StdDomainRow;
import dadic.request.mapper.RequestMapper;
import dadic.request.row.RequestRow;
import dadic.user.mapper.CompanyMapper;

@Service
public class DomainService {

    public record DomainItem(Long domainNo, String domainNm, String groupNm, String classNm, String format,
            int usageCount) {
    }

    public record DomainPage(List<DomainItem> items, int total, int page, int size) {
    }

    public record DomainOption(Long domainNo, String domainNm, String format, String dataTypeCd, Integer length,
            Integer scale, boolean waiting) {
    }

    public record CodeValue(String cdVal, String cdNm, String useYn) {
    }

    public record DomainDetail(Long domainNo, String domainNm, String groupCd, String classCd, String dataTypeCd,
            Integer length, Integer scale, String format, String storeFormat, String exprFormat, String unit,
            String allowedValue, String definition, String mgmtTypeCd,
            List<CodeValue> codeValues, boolean inUse, String version, boolean pending) {
    }

    public record DomainForm(String domainNm, String groupCd, String classCd, String dataTypeCd, Integer length,
            Integer scale, String storeFormat, String exprFormat, String unit, String allowedValue, String definition,
            String mgmtTypeCd, List<CodeValue> codeValues, String version, String requestReason) {
    }

    private record Difference(String item, Object before, Object after) {
    }

    private static final Set<String> FREE_ITEMS = Set.of("저장형식", "표현형식", "단위", "허용값", "정의");
    public static final Set<String> LENGTH_TYPES = Set.of("CHAR", "VARCHAR", "NUMERIC");
    // 코드값은 변경 주소의 경로에 들어가므로 요청 방화벽이 막는 문자를 받지 않는다
    public static final Pattern CODE_VALUE = Pattern.compile("^(?!\\.{1,2}$)[^/\\\\;%\\p{Cntrl}]{1,20}$");
    private static final String DUPLICATE = "이미 있는 도메인입니다.";
    private static final String MISSING = "없는 도메인입니다.";
    private static final String WAITING = "대기 중인 신청에 같은 도메인이 있습니다.";

    private final DomainMapper domainMapper;
    private final CompanyMapper companyMapper;
    private final CodeMapper codeMapper;
    private final RequestMapper requestMapper;
    private final Clock clock;

    public DomainService(DomainMapper domainMapper, CompanyMapper companyMapper, CodeMapper codeMapper,
            RequestMapper requestMapper, Clock clock) {
        this.requestMapper = requestMapper;
        this.domainMapper = domainMapper;
        this.companyMapper = companyMapper;
        this.codeMapper = codeMapper;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Xlsx.Table export(ViewContext context, String coId, String name, String groupCd, String classCd) {
        requireMember(context, coId);
        String group = groupCd == null || groupCd.isBlank() ? null : groupCd;
        String classification = classCd == null || classCd.isBlank() ? null : classCd;
        return new Xlsx.Table("DOMAINS",
                List.of("도메인명", "그룹", "분류", "정의", "데이터 타입", "저장 형식", "표현 형식", "단위", "허용값"),
                domainMapper.findExport(coId, likeKey(name), group, classification).stream()
                        .map(row -> Arrays.asList(row.domainNm, row.domainGrpNm, row.domainClasfNm, row.definCnts,
                                StdDomainRow.format(row.dataTypeCd, row.domainLenth, row.domainScale),
                                row.storeFmtCnts, row.exprFmtCnts, row.unitNm, row.alowValCnts))
                        .toList());
    }

    @Transactional(readOnly = true)
    public DomainPage list(ViewContext context, String coId, String name, String groupCd, String classCd, int page,
            int size) {
        requireMember(context, coId);
        int pageSize = pageSize(size);
        int pageNo = Math.max(1, page);
        String nameKey = likeKey(name);
        String group = groupCd == null || groupCd.isBlank() ? null : groupCd;
        String classification = classCd == null || classCd.isBlank() ? null : classCd;
        List<DomainItem> items = new ArrayList<>();
        for (StdDomainRow row : domainMapper.findList(coId, nameKey, group, classification, pageSize,
                (long) (pageNo - 1) * pageSize)) {
            items.add(new DomainItem(row.domainNo, row.domainNm, row.domainGrpNm, row.domainClasfNm, format(row),
                    row.usageCount));
        }
        return new DomainPage(items, domainMapper.countList(coId, nameKey, group, classification), pageNo, pageSize);
    }

    @Transactional(readOnly = true)
    public List<DomainOption> usable(ViewContext context, String coId, String keyword, boolean includeWaiting) {
        requireMember(context, coId);
        List<DomainOption> options = new ArrayList<>();
        for (StdDomainRow row : domainMapper.findUsable(coId, likeKey(keyword), includeWaiting)) {
            options.add(new DomainOption(row.domainNo, row.domainNm, format(row), row.dataTypeCd, row.domainLenth,
                    row.domainScale, "WAIT".equals(row.stdStatCd)));
        }
        return options;
    }

    @Transactional(readOnly = true)
    public DomainDetail detail(ViewContext context, String coId, Long domainNo) {
        requireMember(context, coId);
        StdDomainRow row = domainMapper.findById(domainNo);
        if (row == null || !row.coId.equals(coId) || "DISCARDED".equals(row.stdStatCd)) {
            throw notFound(MISSING);
        }
        return view(row);
    }

    @Transactional
    public DomainDetail create(ViewContext context, String coId, DomainForm form) {
        requireWriter(context, coId);
        StdDomainRow domain = validated(coId, newName(form), form);
        List<CodeValueRow> values = codeValues(domain, form.codeValues());

        companyMapper.lockById(coId);
        checkNewName(coId, domain.domainNm);
        insert(domain, values, context.userNo, LocalDateTime.now(clock));
        return view(domainMapper.findById(domain.domainNo));
    }

    @Transactional
    public DomainDetail update(ViewContext context, String coId, Long domainNo, DomainForm form) {
        requireWriter(context, coId);
        companyMapper.lockById(coId);
        StdDomainRow before = lockDomain(coId, domainNo);
        StdDomainRow domain = changedDomain(coId, before, form);
        List<Difference> differences = differences(before, domain);
        if (differences.isEmpty()) {
            throw badRequest("변경한 내용이 없습니다.");
        }
        if (requestMapper.countWaitingChange(RequestRow.KIND_DOMAIN, domainNo) > 0) {
            throw conflict(PENDING_CHANGE);
        }

        LocalDateTime now = LocalDateTime.now(clock);
        for (Difference difference : differences) {
            domainMapper.insertHist(coId, "DOMAIN", domainNo, null, difference.item(),
                    Objects.toString(difference.before(), null), null, context.userNo, now);
        }
        domainMapper.updateDomain(domain, context.userNo, now);
        return view(domainMapper.findById(domainNo));
    }

    /** USER의 등록 신청 */
    @Transactional
    public Long requestCreate(ViewContext context, String coId, DomainForm form) {
        requireRequester(context, coId);
        StdDomainRow domain = validated(coId, newName(form), form);
        List<CodeValueRow> values = codeValues(domain, form.codeValues());
        companyMapper.lockById(coId);
        checkNewName(coId, domain.domainNm);
        domain.stdStatCd = "WAIT";
        insert(domain, values, context.userNo, LocalDateTime.now(clock));
        return saveRequest(context, coId, false, form.requestReason(), domain, values);
    }

    /** 등록 신청 승인: 승인 대기 도메인을 사용 상태로 바꾼다 */
    @Transactional
    public void activate(ViewContext context, String coId, Long domainNo) {
        requireWriter(context, coId);
        StdDomainRow domain = domainMapper.lockById(domainNo);
        if (domain == null || !domain.coId.equals(coId)) {
            throw notFound(MISSING);
        }
        if (!"WAIT".equals(domain.stdStatCd)) {
            throw conflict("승인 대기 중인 도메인이 아닙니다.");
        }
        domainMapper.activate(domainNo, context.userNo, LocalDateTime.now(clock));
    }

    @Transactional
    public Long requestUpdate(ViewContext context, String coId, Long domainNo, DomainForm form) {
        requireRequester(context, coId);
        companyMapper.lockById(coId);
        StdDomainRow before = lockDomain(coId, domainNo);
        StdDomainRow domain = changedDomain(coId, before, form);
        if (differences(before, domain).isEmpty()) {
            throw badRequest("변경한 내용이 없습니다.");
        }
        if (requestMapper.countWaitingChange(RequestRow.KIND_DOMAIN, domainNo) > 0) {
            throw conflict(PENDING_CHANGE);
        }
        return saveRequest(context, coId, true, form.requestReason(), domain, List.of());
    }

    // 호출한 쪽이 잡는 예외로 바깥 트랜잭션이 롤백 전용이 되지 않게 트랜잭션을 달지 않는다
    public void validateCreate(String coId, DomainForm form) {
        StdDomainRow domain = validated(coId, newName(form), form);
        codeValues(domain, form.codeValues());
        checkNewName(coId, domain.domainNm);
    }

    // 바뀐 내용이 없으면 false
    public boolean validateUpdate(String coId, Long domainNo, DomainForm form) {
        StdDomainRow before = domainMapper.findById(domainNo);
        if (before == null || !before.coId.equals(coId) || "DISCARDED".equals(before.stdStatCd)) {
            throw notFound(MISSING);
        }
        StdDomainRow domain = changedDomain(coId, before, new DomainForm(form.domainNm(), form.groupCd(),
                form.classCd(), form.dataTypeCd(), form.length(), form.scale(), form.storeFormat(), form.exprFormat(),
                form.unit(), form.allowedValue(), form.definition(), form.mgmtTypeCd(), null, before.version(), null));
        if (differences(before, domain).isEmpty()) {
            return false;
        }
        if (requestMapper.countWaitingChange(RequestRow.KIND_DOMAIN, domainNo) > 0) {
            throw conflict(PENDING_CHANGE);
        }
        return true;
    }

    private Long saveRequest(ViewContext context, String coId, boolean change, String reason, StdDomainRow domain,
            List<CodeValueRow> values) {
        RequestRow request = requestHeader(context, coId, RequestRow.KIND_DOMAIN, change, reason,
                LocalDateTime.now(clock));
        requestMapper.insertRequest(request);
        requestMapper.insertDomainRqt(request.rqtNo, domain);
        for (CodeValueRow value : values) {
            requestMapper.insertCodeValueRqt(request.rqtNo, value);
        }
        return request.rqtNo;
    }

    private String newName(DomainForm form) {
        return required(NamePolicy.normalize(Objects.toString(form.domainNm(), "")), 100,
                "도메인명은 1자 이상 100자 이하로 입력하세요.");
    }

    private void checkNewName(String coId, String name) {
        StdDomainRow existing = domainMapper.findByName(coId, name);
        if (existing != null) {
            throw conflict("WAIT".equals(existing.stdStatCd) ? WAITING : DUPLICATE);
        }
        if (requestMapper.countWaitingName(RequestRow.KIND_DOMAIN, coId, name) > 0) {
            throw conflict(WAITING);
        }
    }

    private StdDomainRow changedDomain(String coId, StdDomainRow before, DomainForm form) {
        if (!before.version().equals(form.version())) {
            throw conflict(STALE);
        }
        if (form.domainNm() != null && !NamePolicy.normalize(form.domainNm()).equals(before.domainNm)) {
            throw badRequest("도메인명은 변경할 수 없습니다.");
        }
        if (form.codeValues() != null && !form.codeValues().isEmpty()) {
            throw badRequest("유효값은 유효값 추가·변경으로 저장하세요.");
        }
        StdDomainRow domain = validated(coId, before.domainNm, form);
        domain.domainNo = before.domainNo;
        if (!StdDomainRow.GROUP_CODE.equals(domain.domainGrpCd)
                && !domainMapper.findCodeValues(before.domainNo).isEmpty()) {
            throw badRequest("코드 유효값이 있는 도메인은 그룹을 바꿀 수 없습니다.");
        }
        if (domainMapper.countReferences(before.domainNo) > 0
                && differences(before, domain).stream().anyMatch(difference -> !FREE_ITEMS.contains(difference.item()))) {
            throw badRequest("사용 중인 도메인은 저장 형식, 표현 형식, 단위, 허용값, 정의만 변경할 수 있습니다.");
        }
        return domain;
    }

    private static List<Difference> differences(StdDomainRow before, StdDomainRow after) {
        return Stream.of(
                        new Difference("도메인그룹", before.domainGrpCd, after.domainGrpCd),
                        new Difference("도메인분류", before.domainClasfCd, after.domainClasfCd),
                        new Difference("데이터타입", before.dataTypeCd, after.dataTypeCd),
                        new Difference("길이", before.domainLenth, after.domainLenth),
                        new Difference("소수", before.domainScale, after.domainScale),
                        new Difference("저장형식", before.storeFmtCnts, after.storeFmtCnts),
                        new Difference("표현형식", before.exprFmtCnts, after.exprFmtCnts),
                        new Difference("단위", before.unitNm, after.unitNm),
                        new Difference("허용값", before.alowValCnts, after.alowValCnts),
                        new Difference("정의", before.definCnts, after.definCnts),
                        new Difference("관리유형", before.cdMgntTypeCd, after.cdMgntTypeCd))
                .filter(difference -> !Objects.equals(difference.before(), difference.after()))
                .toList();
    }

    @Transactional
    public void discard(ViewContext context, String coId, Long domainNo, String status, String reason) {
        requireWriter(context, coId);
        if (!"DISCARDED".equals(status)) {
            throw badRequest("도메인은 폐기만 할 수 있습니다.");
        }
        String cause = reason(reason);
        companyMapper.lockById(coId);
        StdDomainRow domain = lockDomain(coId, domainNo);
        if (domainMapper.countReferences(domainNo) > 0) {
            throw conflict("사용 중인 도메인은 폐기할 수 없습니다.");
        }
        if (requestMapper.countWaitingChange(RequestRow.KIND_DOMAIN, domainNo) > 0) {
            throw conflict(PENDING_CHANGE);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        domainMapper.insertHist(coId, "DOMAIN", domainNo, null, "상태", domain.stdStatCd, cause, context.userNo, now);
        domainMapper.discard(domainNo, context.userNo, now);
    }

    @Transactional
    public DomainDetail addCodeValue(ViewContext context, String coId, Long domainNo, CodeValue form) {
        requireRequester(context, coId);
        CodeValueRow value = codeValue(form);
        StdDomainRow domain = lockCodeDomain(coId, domainNo);
        if (domainMapper.findCodeValues(domainNo).stream().anyMatch(v -> v.cdVal.equals(value.cdVal))) {
            throw conflict("이미 있는 코드값입니다.");
        }
        domainMapper.insertCodeValue(domainNo, value, context.userNo, LocalDateTime.now(clock));
        return view(domain);
    }

    @Transactional
    public DomainDetail changeCodeValue(ViewContext context, String coId, Long domainNo, String cdVal,
            CodeValue form) {
        requireRequester(context, coId);
        StdDomainRow domain = lockCodeDomain(coId, domainNo);
        CodeValueRow before = domainMapper.findCodeValues(domainNo).stream().filter(v -> v.cdVal.equals(cdVal))
                .findFirst().orElseThrow(() -> notFound("없는 코드값입니다."));
        CodeValueRow value = codeValue(new CodeValue(cdVal, form.cdNm(), form.useYn()));
        LocalDateTime now = LocalDateTime.now(clock);
        boolean nameChanged = !value.cdNm.equals(before.cdNm);
        boolean useChanged = !value.useYn.equals(before.useYn);
        if (!nameChanged && !useChanged) {
            throw badRequest("변경한 내용이 없습니다.");
        }
        if (nameChanged) {
            domainMapper.insertHist(coId, "CODE_VALUE", domainNo, cdVal, "코드명", before.cdNm, null, context.userNo, now);
        }
        if (useChanged) {
            domainMapper.insertHist(coId, "CODE_VALUE", domainNo, cdVal, "사용여부", before.useYn, null, context.userNo,
                    now);
        }
        domainMapper.updateCodeValue(domainNo, value, context.userNo, now);
        return view(domain);
    }

    public StdDomainRow validated(String coId, String name, DomainForm form) {
        StdDomainRow domain = new StdDomainRow();
        domain.coId = coId;
        domain.domainNm = name;
        domain.stdStatCd = "ACTIVE";
        domain.domainGrpCd = code("DOMAIN_GRP_CD", form.groupCd(), "도메인그룹을 선택하세요.");
        domain.domainClasfCd = Objects.toString(form.classCd(), "");
        if (domainMapper.countClassification(domain.domainGrpCd, domain.domainClasfCd) == 0) {
            throw badRequest("도메인그룹에 속한 도메인분류를 선택하세요.");
        }
        domain.dataTypeCd = code("DATA_TYPE_CD", form.dataTypeCd(), "데이터타입을 선택하세요.");
        boolean needsLength = LENGTH_TYPES.contains(domain.dataTypeCd);
        if (needsLength && (form.length() == null || form.length() < 1 || form.length() > 99999)) {
            throw badRequest("길이는 1 이상 99999 이하로 입력하세요.");
        }
        if (!needsLength && form.length() != null) {
            throw badRequest("이 데이터타입은 길이를 받지 않습니다.");
        }
        if (form.scale() != null) {
            if (!"NUMERIC".equals(domain.dataTypeCd)) {
                throw badRequest("이 데이터타입은 소수 자릿수를 받지 않습니다.");
            }
            if (form.scale() < 0 || form.scale() > form.length()) {
                throw badRequest("소수 자릿수는 0 이상, 전체 이하로 입력하세요.");
            }
        }
        domain.domainLenth = form.length();
        domain.domainScale = form.scale();
        domain.storeFmtCnts = optional(form.storeFormat(), 200, "저장 형식은 200자 이하로 입력하세요.");
        domain.exprFmtCnts = optional(form.exprFormat(), 200, "표현 형식은 200자 이하로 입력하세요.");
        domain.unitNm = optional(form.unit(), 100, "단위는 100자 이하로 입력하세요.");
        domain.alowValCnts = optional(form.allowedValue(), 200, "허용값은 200자 이하로 입력하세요.");
        domain.definCnts = optional(form.definition(), 4000, "정의는 4000자 이하로 입력하세요.");
        if (StdDomainRow.GROUP_CODE.equals(domain.domainGrpCd)) {
            String type = form.mgmtTypeCd() == null || form.mgmtTypeCd().isBlank() ? "COMMON" : form.mgmtTypeCd();
            domain.cdMgntTypeCd = code("CD_MGNT_TYPE_CD", type, "관리유형을 선택하세요.");
        }
        return domain;
    }

    public List<CodeValueRow> codeValues(StdDomainRow domain, List<CodeValue> forms) {
        List<CodeValueRow> values = new ArrayList<>();
        if (forms == null || forms.isEmpty()) {
            return values;
        }
        if (!StdDomainRow.GROUP_CODE.equals(domain.domainGrpCd)) {
            throw badRequest("유효값은 코드 그룹 도메인만 가질 수 있습니다.");
        }
        Set<String> seen = new HashSet<>();
        for (CodeValue form : forms) {
            CodeValueRow value = codeValue(form);
            if (!seen.add(value.cdVal)) {
                throw badRequest("코드값 '" + value.cdVal + "'이(가) 중복됩니다.");
            }
            values.add(value);
        }
        return values;
    }

    public void insert(StdDomainRow domain, List<CodeValueRow> values, Long userNo, LocalDateTime now) {
        try {
            domainMapper.insertDomain(domain, userNo, now);
        } catch (DuplicateKeyException e) {
            throw conflict(DUPLICATE);
        }
        for (CodeValueRow value : values) {
            domainMapper.insertCodeValue(domain.domainNo, value, userNo, now);
        }
    }

    private CodeValueRow codeValue(CodeValue form) {
        if (form == null) {
            throw badRequest("코드값을 입력하세요.");
        }
        CodeValueRow value = new CodeValueRow();
        value.cdVal = Objects.toString(form.cdVal(), "").strip();
        if (!CODE_VALUE.matcher(value.cdVal).matches()) {
            throw badRequest("코드값은 1자 이상 20자 이하이며 / \\ ; % 를 쓸 수 없습니다.");
        }
        value.cdNm = required(Objects.toString(form.cdNm(), "").strip(), 100, "코드명은 1자 이상 100자 이하로 입력하세요.");
        value.useYn = form.useYn() == null ? "Y" : form.useYn();
        if (!"Y".equals(value.useYn) && !"N".equals(value.useYn)) {
            throw badRequest("사용여부는 Y 또는 N입니다.");
        }
        return value;
    }

    private String code(String groupId, String value, String message) {
        if (value == null || codeMapper.countUsable(groupId, value) == 0) {
            throw badRequest(message);
        }
        return value;
    }

    private StdDomainRow lockDomain(String coId, Long domainNo) {
        StdDomainRow row = domainMapper.lockById(domainNo);
        if (row == null || !row.coId.equals(coId)) {
            throw notFound(MISSING);
        }
        if ("DISCARDED".equals(row.stdStatCd)) {
            throw conflict("폐기한 도메인입니다.");
        }
        if ("WAIT".equals(row.stdStatCd)) {
            throw conflict("승인 대기 중인 도메인입니다. 승인된 뒤에 다시 시도하세요.");
        }
        return row;
    }

    private StdDomainRow lockCodeDomain(String coId, Long domainNo) {
        StdDomainRow row = lockDomain(coId, domainNo);
        if (!StdDomainRow.GROUP_CODE.equals(row.domainGrpCd)) {
            throw badRequest("코드 그룹 도메인만 유효값을 가질 수 있습니다.");
        }
        return row;
    }

    private DomainDetail view(StdDomainRow row) {
        List<CodeValue> values = new ArrayList<>();
        for (CodeValueRow value : domainMapper.findCodeValues(row.domainNo)) {
            values.add(new CodeValue(value.cdVal, value.cdNm, value.useYn));
        }
        return new DomainDetail(row.domainNo, row.domainNm, row.domainGrpCd, row.domainClasfCd, row.dataTypeCd,
                row.domainLenth, row.domainScale, format(row), row.storeFmtCnts, row.exprFmtCnts, row.unitNm, row.alowValCnts,
                row.definCnts, row.cdMgntTypeCd, values,
                domainMapper.countReferences(row.domainNo) > 0, row.version(),
                requestMapper.countWaitingChange(RequestRow.KIND_DOMAIN, row.domainNo) > 0);
    }

    private static String format(StdDomainRow row) {
        return StdDomainRow.format(row.dataTypeNm, row.domainLenth, row.domainScale);
    }
}
