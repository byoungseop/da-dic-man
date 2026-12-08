package dadic.dictionary.service;

import static dadic.dictionary.service.StandardRules.STALE;
import static dadic.dictionary.service.StandardRules.conflict;
import static dadic.dictionary.service.StandardRules.likeKey;
import static dadic.dictionary.service.StandardRules.pageSize;
import static dadic.dictionary.service.StandardRules.requireMember;
import static dadic.dictionary.service.StandardRules.requireRequester;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.security.ViewContext;
import dadic.common.web.Xlsx;
import dadic.dictionary.mapper.BisTermMapper;
import dadic.dictionary.row.BisTermRow;

/** 업무용어는 신청·승인 없이 작업 회사 소속이면 누구나 바로 저장한다. 삭제는 없고 사용여부로 관리한다 */
@Service
public class BisTermService {

    public record BisTermForm(String name, String engName, String alias, String useYn, String definition,
            String version) {
    }

    public record BisTerm(Long bisTermNo, String name, String engName, String alias, String useYn, String definition,
            String version) {
    }

    public record BisTermPage(List<BisTerm> items, int total, int page, int size) {
    }

    private static final String DUPLICATE = "이미 있는 용어명입니다.";

    private final BisTermMapper mapper;
    private final Clock clock;

    public BisTermService(BisTermMapper mapper, Clock clock) {
        this.mapper = mapper;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public BisTermPage list(ViewContext context, String coId, String keyword, int page, int size) {
        requireMember(context, coId);
        String key = likeKey(keyword);
        int pageSize = pageSize(size);
        int pageNo = Math.max(1, page);
        List<BisTerm> items = mapper.find(coId, key, pageSize, (long) (pageNo - 1) * pageSize).stream()
                .map(BisTermService::view).toList();
        return new BisTermPage(items, mapper.count(coId, key), pageNo, pageSize);
    }

    @Transactional(readOnly = true)
    public Xlsx.Table export(ViewContext context, String coId, String keyword) {
        requireMember(context, coId);
        List<List<String>> rows = mapper.findExport(coId, likeKey(keyword)).stream()
                .map(row -> Arrays.asList(row.bisTrmNm, row.engFullNm, row.aliasNm, row.useYn, row.definCnts))
                .toList();
        return new Xlsx.Table("BIS-TERMS", List.of("용어명", "영문 정식명", "별칭", "사용여부", "정의"), rows);
    }

    @Transactional
    public BisTerm create(ViewContext context, String coId, BisTermForm form) {
        requireRequester(context, coId);
        BisTermRow row = validate(coId, null, form);
        try {
            mapper.insert(row, context.userNo, LocalDateTime.now(clock));
        } catch (DuplicateKeyException e) {
            throw duplicate();
        }
        return view(mapper.lockByNo(coId, row.bisTrmNo));
    }

    @Transactional
    public BisTerm update(ViewContext context, String coId, Long bisTermNo, BisTermForm form) {
        requireRequester(context, coId);
        BisTermRow before = mapper.lockByNo(coId, bisTermNo);
        if (before == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "없는 업무용어입니다.");
        }
        if (!before.version().equals(form.version())) {
            throw conflict(STALE);
        }
        BisTermRow row = validate(coId, bisTermNo, form);
        try {
            mapper.update(row, context.userNo, LocalDateTime.now(clock));
        } catch (DuplicateKeyException e) {
            throw duplicate();
        }
        return view(mapper.lockByNo(coId, bisTermNo));
    }

    /** 화면과 엑셀 업로드가 함께 쓰는 값 검증. 용어명만 필수다 */
    public BisTermRow validate(String coId, Long bisTermNo, BisTermForm form) {
        BisTermRow row = new BisTermRow();
        row.bisTrmNo = bisTermNo;
        row.coId = coId;
        row.bisTrmNm = limited(form.name(), 100, "용어명");
        row.engFullNm = limited(form.engName(), 200, "영문 정식명");
        row.aliasNm = limited(form.alias(), 500, "별칭");
        row.definCnts = limited(form.definition(), 4000, "정의");
        row.useYn = form.useYn() == null || form.useYn().isBlank() ? "Y" : form.useYn().strip();
        if (row.bisTrmNm == null) {
            throw badRequest("용어명은 필수입니다.");
        }
        if (!"Y".equals(row.useYn) && !"N".equals(row.useYn)) {
            throw badRequest("사용여부는 Y 또는 N이어야 합니다.");
        }
        BisTermRow same = mapper.findByName(coId, row.bisTrmNm);
        if (same != null && !same.bisTrmNo.equals(bisTermNo)) {
            throw duplicate();
        }
        return row;
    }

    private static String limited(String value, int max, String label) {
        String text = value == null ? "" : value.strip();
        if (text.length() > max) {
            throw badRequest(label + "은(는) " + max + "자까지 입력할 수 있습니다.");
        }
        return text.isEmpty() ? null : text;
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static ResponseStatusException duplicate() {
        return new ResponseStatusException(HttpStatus.CONFLICT, DUPLICATE);
    }

    private static BisTerm view(BisTermRow row) {
        return new BisTerm(row.bisTrmNo, row.bisTrmNm, row.engFullNm, row.aliasNm, row.useYn, row.definCnts,
                row.version());
    }
}
