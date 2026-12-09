package dadic.dictionary.service;

import static dadic.dictionary.service.StandardRules.badRequest;
import static dadic.dictionary.service.StandardRules.conflict;
import static dadic.dictionary.service.StandardRules.likeKey;
import static dadic.dictionary.service.StandardRules.notFound;
import static dadic.dictionary.service.StandardRules.pageSize;
import static dadic.dictionary.service.StandardRules.required;
import static dadic.dictionary.service.StandardRules.requireMember;
import static dadic.dictionary.service.StandardRules.requireRequester;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dadic.common.security.ViewContext;
import dadic.common.web.Xlsx;
import dadic.dictionary.mapper.CodeValueMapper;
import dadic.dictionary.mapper.DomainMapper;
import dadic.dictionary.row.CodeValueRow;
import dadic.dictionary.row.StdDomainRow;

/** 사전 > 유효값: 코드 그룹 도메인의 유효값 조회와 관리(R-S-10: 승인 없이 바로 반영) */
@Service
public class CodeValueService {

    public record DomainItem(Long domainNo, String domainNm, String mgmtType, String format, boolean registered) {
    }

    public record DomainPage(List<DomainItem> items, int total, int page, int size) {
    }

    public record DomainOption(Long domainNo, String domainNm) {
    }

    public record DomainInfo(Long domainNo, String domainNm, String mgmtType, String format, String definition) {
    }

    public record ValueItem(String cdVal, String cdNm, String abbrNm, String engNm, Integer sortSeqno, String useYn,
            String definition, Long higherDomainNo, String higherDomainNm, String higherCdVal, String higherCdNm) {
    }

    public record ValuePage(DomainInfo domain, List<ValueItem> items, int total, int page, int size) {
    }

    public record ValueForm(String cdVal, String cdNm, String abbrNm, String engNm, Integer sortSeqno, String useYn,
            String definition, Long higherDomainNo, String higherCdVal) {
    }

    private static final String MISSING = "없는 도메인입니다.";
    private static final String HIGHER = "상위";

    private final CodeValueMapper codeValueMapper;
    private final DomainMapper domainMapper;
    private final Clock clock;

    public CodeValueService(CodeValueMapper codeValueMapper, DomainMapper domainMapper, Clock clock) {
        this.codeValueMapper = codeValueMapper;
        this.domainMapper = domainMapper;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public DomainPage domains(ViewContext context, String coId, String keyword, int page, int size) {
        requireMember(context, coId);
        int pageSize = pageSize(size);
        int pageNo = Math.max(1, page);
        String key = likeKey(keyword);
        List<DomainItem> items = codeValueMapper.findDomains(coId, key, pageSize, (long) (pageNo - 1) * pageSize)
                .stream()
                .map(row -> new DomainItem(row.domainNo, row.domainNm, row.cdMgntTypeNm, format(row),
                        row.valueCount > 0))
                .toList();
        return new DomainPage(items, codeValueMapper.countDomains(coId, key), pageNo, pageSize);
    }

    @Transactional(readOnly = true)
    public List<DomainOption> domainOptions(ViewContext context, String coId) {
        requireMember(context, coId);
        return codeValueMapper.findDomainOptions(coId).stream()
                .map(row -> new DomainOption(row.domainNo, row.domainNm)).toList();
    }

    @Transactional(readOnly = true)
    public ValuePage values(ViewContext context, String coId, Long domainNo, String keyword, int page, int size) {
        requireMember(context, coId);
        StdDomainRow domain = codeDomain(coId, domainNo);
        int pageSize = pageSize(size);
        int pageNo = Math.max(1, page);
        String key = likeKey(keyword);
        List<ValueItem> items = codeValueMapper.findValues(domainNo, key, pageSize, (long) (pageNo - 1) * pageSize)
                .stream().map(CodeValueService::item).toList();
        return new ValuePage(info(domain), items, codeValueMapper.countValues(domainNo, key), pageNo, pageSize);
    }

    /** 상위 코드를 고르는 목록. 한 도메인의 모든 유효값이다 */
    @Transactional(readOnly = true)
    public List<ValueItem> allValues(ViewContext context, String coId, Long domainNo) {
        requireMember(context, coId);
        codeDomain(coId, domainNo);
        return codeValueMapper.findAllValues(domainNo).stream().map(CodeValueService::item).toList();
    }

    @Transactional(readOnly = true)
    public Xlsx.Table export(ViewContext context, String coId, String keyword) {
        requireMember(context, coId);
        return new Xlsx.Table("CODES",
                List.of("코드 도메인명", "코드값", "코드명", "약어 코드명", "영문 코드명", "정렬 순서", "사용여부", "정의", "상위 도메인명", "상위 코드값",
                        "상위 코드명"),
                codeValueMapper.findExport(coId, likeKey(keyword)).stream()
                        .map(row -> java.util.Arrays.asList(row.domainNm, row.cdVal, row.cdNm, row.abbrCdNm,
                                row.engCdNm, row.sortSeqno == null ? null : String.valueOf(row.sortSeqno), row.useYn,
                                row.definCnts, row.higherDomainNm, row.higherCdVal, row.higherCdNm))
                        .toList());
    }

    @Transactional
    public ValueItem add(ViewContext context, String coId, Long domainNo, ValueForm form) {
        requireRequester(context, coId);
        lockCodeDomain(coId, domainNo);
        CodeValueRow value = build(coId, domainNo, form, null, Map.of());
        if (codeValueMapper.findValue(domainNo, value.cdVal) != null) {
            throw conflict("이미 있는 코드값입니다.");
        }
        codeValueMapper.insertValue(domainNo, value, context.userNo, LocalDateTime.now(clock));
        return item(codeValueMapper.findValue(domainNo, value.cdVal));
    }

    @Transactional
    public ValueItem update(ViewContext context, String coId, Long domainNo, String cdVal, ValueForm form) {
        requireRequester(context, coId);
        lockCodeDomain(coId, domainNo);
        CodeValueRow before = codeValueMapper.findValue(domainNo, cdVal);
        if (before == null) {
            throw notFound("없는 코드값입니다.");
        }
        CodeValueRow value = build(coId, domainNo, withCode(form, cdVal), before, Map.of());
        if (!differs(before, value)) {
            throw badRequest("변경한 내용이 없습니다.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (!value.cdNm.equals(before.cdNm)) {
            history(coId, domainNo, cdVal, "코드명", before.cdNm, context.userNo, now);
        }
        if (!value.useYn.equals(before.useYn)) {
            history(coId, domainNo, cdVal, "사용여부", before.useYn, context.userNo, now);
        }
        if (!Objects.equals(value.higherDomainNo, before.higherDomainNo)
                || !Objects.equals(value.higherCdVal, before.higherCdVal)) {
            history(coId, domainNo, cdVal, HIGHER, higherText(before), context.userNo, now);
        }
        codeValueMapper.updateValue(domainNo, value, context.userNo, now);
        return item(codeValueMapper.findValue(domainNo, cdVal));
    }

    // 호출한 쪽이 잡는 예외로 바깥 트랜잭션이 롤백 전용이 되지 않게 트랜잭션을 달지 않는다. 잠금 없이 읽기만 한다.
    // pending은 같은 파일에서 앞 행이 정한 상위(키 "도메인번호/코드값" → "상위도메인번호/상위코드값")다
    public void validateCreate(String coId, Long domainNo, ValueForm form, Map<String, String> pending) {
        codeDomain(coId, domainNo);
        CodeValueRow value = build(coId, domainNo, form, null, pending);
        if (codeValueMapper.findValue(domainNo, value.cdVal) != null) {
            throw conflict("이미 있는 코드값입니다.");
        }
    }

    // 바뀐 내용이 없으면 false
    public boolean validateUpdate(String coId, Long domainNo, ValueForm form, Map<String, String> pending) {
        codeDomain(coId, domainNo);
        CodeValueRow before = codeValueMapper.findValue(domainNo, form.cdVal());
        if (before == null) {
            throw notFound("없는 코드값입니다.");
        }
        return differs(before, build(coId, domainNo, form, before, pending));
    }

    private CodeValueRow build(String coId, Long domainNo, ValueForm form, CodeValueRow before,
            Map<String, String> pending) {
        if (form == null) {
            throw badRequest("코드값을 입력하세요.");
        }
        CodeValueRow value = new CodeValueRow();
        value.cdVal = Objects.toString(form.cdVal(), "").strip();
        if (!DomainService.CODE_VALUE.matcher(value.cdVal).matches()) {
            throw badRequest("코드값은 1자 이상 20자 이하이며 / \\ ; % 를 쓸 수 없습니다.");
        }
        value.cdNm = required(Objects.toString(form.cdNm(), "").strip(), 100, "코드명은 1자 이상 100자 이하로 입력하세요.");
        value.abbrCdNm = optional(form.abbrNm(), 50, "약어 코드명은 50자 이하로 입력하세요.");
        value.engCdNm = optional(form.engNm(), 100, "영문 코드명은 100자 이하로 입력하세요.");
        value.definCnts = optional(form.definition(), 4000, "정의는 4000자 이하로 입력하세요.");
        value.sortSeqno = form.sortSeqno();
        if (value.sortSeqno != null && (value.sortSeqno < 0 || value.sortSeqno > 99999)) {
            throw badRequest("정렬 순서는 0 이상 99999 이하로 입력하세요.");
        }
        value.useYn = form.useYn() == null || form.useYn().isBlank() ? "Y" : form.useYn().strip();
        if (!"Y".equals(value.useYn) && !"N".equals(value.useYn)) {
            throw badRequest("사용여부는 Y 또는 N입니다.");
        }
        String higherVal = optional(form.higherCdVal(), 20, "상위 코드값은 20자 이하로 입력하세요.");
        if ((form.higherDomainNo() == null) != (higherVal == null)) {
            throw badRequest("상위 도메인과 상위 코드값은 함께 입력하세요.");
        }
        if (form.higherDomainNo() != null) {
            checkHigher(coId, domainNo, value.cdVal, form.higherDomainNo(), higherVal, pending);
            value.higherDomainNo = form.higherDomainNo();
            value.higherCdVal = higherVal;
        }
        return value;
    }

    private void checkHigher(String coId, Long domainNo, String cdVal, Long higherNo, String higherVal,
            Map<String, String> pending) {
        if (higherNo.equals(domainNo)) {
            throw badRequest("상위 도메인은 다른 도메인만 고를 수 있습니다.");
        }
        StdDomainRow higher = domainMapper.findById(higherNo);
        if (higher == null || !higher.coId.equals(coId) || !StdDomainRow.GROUP_CODE.equals(higher.domainGrpCd)
                || !"ACTIVE".equals(higher.stdStatCd)) {
            throw badRequest("상위 도메인은 사용할 수 있는 코드 그룹 도메인이어야 합니다.");
        }
        if (codeValueMapper.findValue(higherNo, higherVal) == null) {
            throw badRequest("상위 도메인에 없는 코드값입니다: " + higherVal);
        }
        String self = domainNo + "/" + cdVal;
        String next = higherNo + "/" + higherVal;
        for (int depth = 0; depth < 100 && next != null; depth++) {
            if (next.equals(self)) {
                throw badRequest("상위 코드가 서로를 가리킵니다.");
            }
            next = parentOf(next, pending);
        }
    }

    private String parentOf(String key, Map<String, String> pending) {
        if (pending.containsKey(key)) {
            return pending.get(key);
        }
        int slash = key.indexOf('/');
        CodeValueRow row = codeValueMapper.findValue(Long.valueOf(key.substring(0, slash)), key.substring(slash + 1));
        return row == null || row.higherDomainNo == null ? null : row.higherDomainNo + "/" + row.higherCdVal;
    }

    private static boolean differs(CodeValueRow before, CodeValueRow after) {
        return !Objects.equals(before.cdNm, after.cdNm) || !Objects.equals(before.useYn, after.useYn)
                || !Objects.equals(before.abbrCdNm, after.abbrCdNm) || !Objects.equals(before.engCdNm, after.engCdNm)
                || !Objects.equals(before.sortSeqno, after.sortSeqno)
                || !Objects.equals(before.definCnts, after.definCnts)
                || !Objects.equals(before.higherDomainNo, after.higherDomainNo)
                || !Objects.equals(before.higherCdVal, after.higherCdVal);
    }

    private String higherText(CodeValueRow before) {
        if (before.higherDomainNo == null) {
            return null;
        }
        return before.higherDomainNm + " / " + before.higherCdVal;
    }

    private void history(String coId, Long domainNo, String cdVal, String item, String before, Long userNo,
            LocalDateTime now) {
        domainMapper.insertHist(coId, "CODE_VALUE", domainNo, cdVal, item, before, null, userNo, now);
    }

    private static ValueForm withCode(ValueForm form, String cdVal) {
        return form == null ? null : new ValueForm(cdVal, form.cdNm(), form.abbrNm(), form.engNm(), form.sortSeqno(),
                form.useYn(), form.definition(), form.higherDomainNo(), form.higherCdVal());
    }

    private static String optional(String raw, int max, String message) {
        String value = raw == null ? "" : raw.strip();
        if (value.length() > max) {
            throw badRequest(message);
        }
        return value.isEmpty() ? null : value;
    }

    private StdDomainRow codeDomain(String coId, Long domainNo) {
        StdDomainRow row = domainNo == null ? null : codeValueMapper.findDomain(domainNo);
        if (row == null || !row.coId.equals(coId) || "DISCARDED".equals(row.stdStatCd)) {
            throw notFound(MISSING);
        }
        if (!StdDomainRow.GROUP_CODE.equals(row.domainGrpCd)) {
            throw badRequest("코드 그룹 도메인만 유효값을 가질 수 있습니다.");
        }
        return row;
    }

    private StdDomainRow lockCodeDomain(String coId, Long domainNo) {
        StdDomainRow row = domainNo == null ? null : domainMapper.lockById(domainNo);
        if (row == null || !row.coId.equals(coId)) {
            throw notFound(MISSING);
        }
        if ("DISCARDED".equals(row.stdStatCd)) {
            throw conflict("폐기한 도메인입니다.");
        }
        if ("WAIT".equals(row.stdStatCd)) {
            throw conflict("승인 대기 중인 도메인입니다. 승인된 뒤에 다시 시도하세요.");
        }
        if (!StdDomainRow.GROUP_CODE.equals(row.domainGrpCd)) {
            throw badRequest("코드 그룹 도메인만 유효값을 가질 수 있습니다.");
        }
        return row;
    }

    private static DomainInfo info(StdDomainRow row) {
        return new DomainInfo(row.domainNo, row.domainNm, row.cdMgntTypeNm, format(row), row.definCnts);
    }

    private static String format(StdDomainRow row) {
        return StdDomainRow.format(row.dataTypeNm, row.domainLenth, row.domainScale);
    }

    private static ValueItem item(CodeValueRow row) {
        return new ValueItem(row.cdVal, row.cdNm, row.abbrCdNm, row.engCdNm, row.sortSeqno, row.useYn, row.definCnts,
                row.higherDomainNo, row.higherDomainNm, row.higherCdVal, row.higherCdNm);
    }
}
