package dadic.common.service;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.NamePolicy;
import dadic.common.mapper.CodeMapper;
import dadic.common.web.ExcelFormRules;
import dadic.common.web.XlsxReader;
import dadic.common.row.CodeRow;
import dadic.dictionary.mapper.BisTermMapper;
import dadic.dictionary.mapper.CodeValueMapper;
import dadic.dictionary.mapper.DomainMapper;
import dadic.dictionary.mapper.TermMapper;
import dadic.dictionary.mapper.WordMapper;
import dadic.dictionary.row.BisTermRow;
import dadic.dictionary.row.CodeValueRow;
import dadic.dictionary.row.ForbiddenRow;
import dadic.dictionary.row.StdDomainRow;
import dadic.dictionary.row.TermRow;
import dadic.dictionary.row.WordRow;
import dadic.dictionary.service.BisTermService;
import dadic.dictionary.service.BisTermService.BisTermForm;
import dadic.dictionary.service.CodeValueService;
import dadic.dictionary.service.CodeValueService.ValueForm;
import dadic.dictionary.service.DomainService;
import dadic.dictionary.service.DomainService.DomainForm;
import dadic.dictionary.service.TermService;
import dadic.dictionary.service.TermService.TermForm;
import dadic.dictionary.service.WordService;
import dadic.dictionary.service.WordService.WordForm;

/** 엑셀 업로드 규칙(docs/excelform-design/xls-검증-규칙.md)을 메뉴별 메서드로 점검한다. 저장은 하지 않는다 */
@Service
public class ExcelRuleService {

    public static final String NEW = "NEW";
    public static final String CHANGE = "CHANGE";
    public static final String SKIP = "SKIP";
    public static final String ERROR = "ERROR";
    public static final String NONE = "NONE";
    public static final String TEMP = "TEMP";

    public static final int MAX_ROWS = 10_000;
    public static final long MAX_BYTES = 10L * 1024 * 1024;

    private static final String WORK = "작업구분";
    private static final String WORK_NEW = "신규";
    private static final String WORK_CHANGE = "수정";

    public record FileResult(String rejectReason, XlsxReader.Content content) {
    }

    public record Checked<F>(int rowNo, String work, String status, String message, String name,
            Map<String, String> values, F form, Long targetNo) {
    }

    public record DataType(String code, Integer length, Integer scale) {
    }

    private static final Pattern DATA_TYPE = Pattern
            .compile("^([A-Z][A-Z0-9_]*)\\s*(?:\\(\\s*(\\d{1,5})\\s*(?:,\\s*(\\d{1,5})\\s*)?\\))?$");

    private final WordMapper wordMapper;
    private final CodeMapper codeMapper;
    private final WordService wordService;
    private final DomainMapper domainMapper;
    private final DomainService domainService;
    private final TermMapper termMapper;
    private final TermService termService;
    private final CodeValueMapper codeValueMapper;
    private final CodeValueService codeValueService;
    private final BisTermMapper bisTermMapper;
    private final BisTermService bisTermService;

    public ExcelRuleService(WordMapper wordMapper, CodeMapper codeMapper, WordService wordService,
            DomainMapper domainMapper, DomainService domainService, TermMapper termMapper, TermService termService,
            CodeValueMapper codeValueMapper, CodeValueService codeValueService, BisTermMapper bisTermMapper,
            BisTermService bisTermService) {
        this.bisTermMapper = bisTermMapper;
        this.bisTermService = bisTermService;
        this.codeValueMapper = codeValueMapper;
        this.codeValueService = codeValueService;
        this.termMapper = termMapper;
        this.termService = termService;
        this.wordMapper = wordMapper;
        this.codeMapper = codeMapper;
        this.wordService = wordService;
        this.domainMapper = domainMapper;
        this.domainService = domainService;
    }

    /** 파일 단위 규칙(형식, 크기, 행 수, 열 이름)을 확인해 읽는다. 어기면 사유만 돌려준다 */
    public FileResult readFile(String sheetName, String fileName, long size, InputStream in) {
        if (fileName == null || !fileName.toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            return reject("엑셀(.xlsx) 파일만 올릴 수 있습니다.");
        }
        if (size <= 0 || size > MAX_BYTES) {
            return reject("파일 크기는 10MB 이하여야 합니다.");
        }
        XlsxReader.Content content;
        try {
            content = XlsxReader.read(in, MAX_ROWS);
        } catch (IOException | RuntimeException e) {
            return reject("엑셀 파일을 읽을 수 없습니다.");
        }
        String headerProblem = headerProblem(sheetName, content.headers());
        if (headerProblem != null) {
            return reject(headerProblem);
        }
        if (content.tooMany()) {
            return reject("데이터는 제목을 뺀 10,000행 이하여야 합니다.");
        }
        if (content.lines().isEmpty()) {
            return reject("데이터가 한 행도 없습니다.");
        }
        return new FileResult(null, content);
    }

    private static FileResult reject(String reason) {
        return new FileResult(reason, null);
    }

    private static String headerProblem(String sheetName, List<String> headers) {
        List<String> required = new ArrayList<>(List.of(WORK));
        required.addAll(ExcelFormRules.columns(sheetName));
        Set<String> allowed = new HashSet<>(required);
        allowed.addAll(ExcelFormRules.referenceColumns(sheetName));
        Set<String> seen = new HashSet<>();
        List<String> duplicated = headers.stream().filter(header -> !seen.add(header)).distinct().toList();
        if (!duplicated.isEmpty()) {
            return "겹치는 열 이름이 있습니다: " + String.join(", ", duplicated);
        }
        List<String> missing = required.stream().filter(column -> !headers.contains(column)).toList();
        if (!missing.isEmpty()) {
            return "필요한 열이 없습니다: " + String.join(", ", missing);
        }
        List<String> unknown = headers.stream().filter(header -> !allowed.contains(header) && !ExcelFormRules.RESULT_COLUMN.equals(header)).toList();
        if (!unknown.isEmpty()) {
            return "알 수 없는 열이 있습니다: " + unknown.stream().map(header -> header.isEmpty() ? "(이름 없음)" : header)
                    .collect(Collectors.joining(", "));
        }
        return null;
    }

    @Transactional(readOnly = true)
    public List<Checked<WordForm>> checkWords(String coId, List<XlsxReader.Line> lines) {
        Map<String, String> classCodes = codeMapper.findByGroup("DOMAIN_CLASF_CD").stream()
                .collect(Collectors.toMap(code -> code.cdNm, code -> code.cdVal, (first, second) -> first));
        List<String> names = lines.stream().map(line -> NamePolicy.normalize(line.values().get("한글명"))).distinct()
                .filter(name -> !name.isEmpty()).toList();
        Map<String, WordRow> existing = new HashMap<>();
        if (!names.isEmpty()) {
            for (WordRow row : wordMapper.findByNames(coId, names)) {
                existing.put(row.wordKornm, row);
            }
        }
        Map<String, Integer> nameRows = new HashMap<>();
        Map<String, String> okNames = new HashMap<>();
        Map<String, String> forbiddenClaims = new HashMap<>();
        List<Checked<WordForm>> results = new ArrayList<>();
        for (XlsxReader.Line line : lines) {
            Checked<WordForm> checked = checkWord(coId, line, classCodes, existing, nameRows, okNames, forbiddenClaims);
            results.add(checked);
        }
        return results;
    }

    private Checked<WordForm> checkWord(String coId, XlsxReader.Line line, Map<String, String> classCodes,
            Map<String, WordRow> existing, Map<String, Integer> nameRows, Map<String, String> okNames,
            Map<String, String> forbiddenClaims) {
        Map<String, String> values = line.values();
        String work = values.get(WORK);
        String name = NamePolicy.normalize(values.get("한글명"));
        if (work.isEmpty()) {
            return result(line, NONE, "작업구분이 없어 처리하지 않습니다.", name, null, null);
        }
        if (line.formula()) {
            return result(line, ERROR, "수식이 들어 있는 셀은 사용할 수 없습니다.", name, null, null);
        }
        boolean isNew = WORK_NEW.equals(work);
        if (!isNew && !WORK_CHANGE.equals(work)) {
            return result(line, ERROR, "작업구분은 신규 또는 수정이어야 합니다.", name, null, null);
        }
        if (name.isEmpty()) {
            return result(line, ERROR, "한글명은 필수입니다.", name, null, null);
        }
        Integer firstRow = nameRows.putIfAbsent(name, line.rowNo());
        if (firstRow != null) {
            return result(line, ERROR, firstRow + "행에 같은 한글명이 있습니다.", name, null, null);
        }
        WordRow before = existing.get(name);
        if (isNew && before != null) {
            return result(line, SKIP, "이미 있는 단어입니다.", name, null, null);
        }
        if (!isNew && before == null) {
            return result(line, ERROR, "수정할 단어가 없습니다.", name, null, null);
        }

        String classYn = values.get("분류어 여부").isEmpty() ? (isNew ? "N" : before.clswdYn)
                : values.get("분류어 여부").toUpperCase(Locale.ROOT);
        if (!"Y".equals(classYn) && !"N".equals(classYn)) {
            return result(line, ERROR, "분류어 여부는 Y 또는 N이어야 합니다.", name, null, null);
        }
        String classCd = isNew ? null : before.domainClasfCd;
        String className = values.get("도메인 분류");
        if ("Y".equals(classYn) && !className.isEmpty()) {
            classCd = classCodes.get(className);
            if (classCd == null) {
                return result(line, ERROR, "없는 도메인 분류입니다: " + className, name, null, null);
            }
        }
        String abbr = NamePolicy.normalize(values.get("영문 약어"));
        if (!isNew && !abbr.isEmpty() && !abbr.equals(before.engAbbrNm)) {
            return result(line, ERROR, "영문 약어는 업로드로 바꿀 수 없습니다. 화면에서 변경하세요.", name, null, null);
        }
        String forbidden = values.get("금칙어");
        if (!isNew && forbidden.isEmpty()) {
            forbidden = String.join(",", wordMapper.findForbidden(before.wordNo));
        }
        WordForm form = new WordForm(name, isNew ? abbr : before.engAbbrNm,
                pick(values.get("영문 정식명"), isNew, before == null ? null : before.engFullNm), classYn, classCd,
                pick(values.get("정의"), isNew, before == null ? null : before.definCnts), forbidden, null, null, null);

        boolean changed = true;
        try {
            if (isNew) {
                wordService.validateCreate(coId, form);
            } else {
                changed = wordService.validateUpdate(coId, before.wordNo, form);
            }
        } catch (ResponseStatusException e) {
            return result(line, ERROR, e.getReason(), name, null, null);
        }
        String conflict = fileConflict(name, forbiddenList(form.forbiddenWords()), okNames, forbiddenClaims);
        if (conflict != null) {
            return result(line, ERROR, conflict, name, null, null);
        }
        if (!changed) {
            return result(line, SKIP, "바뀐 값이 없습니다.", name, null, null);
        }
        okNames.put(name, name);
        for (String item : forbiddenList(form.forbiddenWords())) {
            forbiddenClaims.put(item, name);
        }
        return result(line, isNew ? NEW : CHANGE, "", name, form, isNew ? null : before.wordNo);
    }

    @Transactional(readOnly = true)
    public List<Checked<DomainForm>> checkDomains(String coId, List<XlsxReader.Line> lines) {
        Map<String, String> groups = namesToCodes("DOMAIN_GRP_CD");
        Map<String, String> managements = namesToCodes("CD_MGNT_TYPE_CD");
        List<CodeRow> classes = codeMapper.findByGroup("DOMAIN_CLASF_CD");
        Set<String> types = codeMapper.findByGroup("DATA_TYPE_CD").stream().map(code -> code.cdVal)
                .collect(Collectors.toSet());
        Map<String, StdDomainRow> existing = new HashMap<>();
        Map<String, String> similar = new HashMap<>();
        for (StdDomainRow row : domainMapper.findExport(coId, null, null, null)) {
            existing.put(row.domainNm, row);
            similar.putIfAbsent(similarKey(row.domainNm), row.domainNm);
        }
        Map<String, Integer> nameRows = new HashMap<>();
        Map<String, String> fileSimilar = new HashMap<>();
        List<Checked<DomainForm>> results = new ArrayList<>();
        for (XlsxReader.Line line : lines) {
            results.add(checkDomain(coId, line, groups, managements, classes, types, existing, similar, nameRows,
                    fileSimilar));
        }
        return results;
    }

    @Transactional(readOnly = true)
    public List<Checked<TermForm>> checkTerms(String coId, List<XlsxReader.Line> lines) {
        Map<String, StdDomainRow> domains = new HashMap<>();
        Map<String, String> similar = new HashMap<>();
        for (StdDomainRow row : domainMapper.findExport(coId, null, null, null)) {
            domains.put(row.domainNm, row);
            similar.putIfAbsent(similarKey(row.domainNm), row.domainNm);
        }
        Map<String, Integer> nameRows = new HashMap<>();
        List<Checked<TermForm>> results = new ArrayList<>();
        for (XlsxReader.Line line : lines) {
            results.add(checkTerm(coId, line, domains, similar, nameRows));
        }
        return results;
    }

    private Checked<TermForm> checkTerm(String coId, XlsxReader.Line line, Map<String, StdDomainRow> domains,
            Map<String, String> similar, Map<String, Integer> nameRows) {
        Map<String, String> values = line.values();
        String work = values.get(WORK);
        String input = values.get("용어 한글 단어 집합");
        if (work.isEmpty()) {
            return result(line, NONE, "작업구분이 없어 처리하지 않습니다.", input, null, null);
        }
        if (line.formula()) {
            return result(line, ERROR, "수식이 들어 있는 셀은 사용할 수 없습니다.", input, null, null);
        }
        boolean isNew = WORK_NEW.equals(work);
        if (!isNew && !WORK_CHANGE.equals(work)) {
            return result(line, ERROR, "작업구분은 신규 또는 수정이어야 합니다.", input, null, null);
        }
        if (input.isEmpty()) {
            return result(line, ERROR, "용어 한글 단어 집합은 필수입니다.", input, null, null);
        }
        if (input.length() > 500) {
            return result(line, ERROR, "단어 입력은 500자 이하로 입력하세요.", input, null, null);
        }
        List<String> names = new ArrayList<>();
        for (String part : input.split("\\s+")) {
            if (!part.isEmpty()) {
                names.add(NamePolicy.normalize(part));
            }
        }
        if (names.size() > 50) {
            return result(line, ERROR, "단어는 50개까지 입력할 수 있습니다.", input, null, null);
        }
        String name = String.join("", names);
        Map<String, WordRow> found = new HashMap<>();
        for (WordRow row : wordMapper.findByNames(coId, names)) {
            found.put(row.wordKornm, row);
        }
        List<Long> wordNos = new ArrayList<>();
        for (String word : names) {
            WordRow row = found.get(word);
            if (row == null) {
                List<ForbiddenRow> owners = wordMapper.findForbiddenOwners(coId, List.of(word));
                String hint = owners.isEmpty() ? "등록되지 않은 단어입니다: " + word
                        : "금칙어입니다: " + word + " (대표 단어: " + owners.get(0).wordKornm + ")";
                return result(line, ERROR, hint, name, null, null);
            }
            wordNos.add(row.wordNo);
        }
        Integer firstRow = nameRows.putIfAbsent(name, line.rowNo());
        if (firstRow != null) {
            return result(line, ERROR, firstRow + "행에 같은 용어명이 있습니다.", name, null, null);
        }
        TermRow before = termMapper.findByName(coId, name);
        List<WordRow> oldWords = before == null ? List.of() : termMapper.findWords(before.trmNo);
        boolean sameWords = before != null && wordNos.equals(oldWords.stream().map(word -> word.wordNo).toList());
        if (isNew && before != null) {
            return sameWords ? result(line, SKIP, "이미 있는 용어입니다.", name, null, null)
                    : result(line, ERROR, "이미 있는 용어(" + joinWords(oldWords) + ")와 이름이 같고 구성이 다릅니다.", name, null, null);
        }
        if (!isNew && before == null) {
            return result(line, ERROR, "수정할 용어가 없습니다.", name, null, null);
        }
        if (!isNew && !sameWords) {
            return result(line, ERROR, "단어 집합은 수정에서 바꿀 수 없습니다. 기존 구성: " + joinWords(oldWords), name, null,
                    null);
        }

        Long domainNo = isNew ? null : before.domainNo;
        String domainName = values.get("도메인");
        if (!domainName.isEmpty()) {
            StdDomainRow domain = domains.get(domainName);
            if (domain == null || !"ACTIVE".equals(domain.stdStatCd)) {
                String like = similar.get(similarKey(domainName));
                return result(line, ERROR, "사용할 수 있는 도메인이 없습니다: " + domainName
                        + (like == null || like.equals(domainName) ? "" : " (비슷한 이름: " + like + ")"), name, null, null);
            }
            domainNo = domain.domainNo;
        }
        if (domainNo == null) {
            return result(line, ERROR, "도메인은 필수입니다.", name, null, null);
        }
        TermForm form = new TermForm(wordNos, domainNo, null,
                pick(values.get("정의"), isNew, isNew ? null : before.definCnts), null, null);
        boolean changed = true;
        try {
            if (isNew) {
                termService.validateCreate(coId, form);
            } else {
                changed = termService.validateUpdate(coId, before.trmNo, form);
            }
        } catch (ResponseStatusException e) {
            return result(line, ERROR, e.getReason(), name, null, null);
        }
        if (!changed) {
            return result(line, SKIP, "바뀐 값이 없습니다.", name, null, null);
        }
        return result(line, isNew ? NEW : CHANGE, "", name, form, isNew ? null : before.trmNo);
    }

    @Transactional(readOnly = true)
    public List<Checked<ValueForm>> checkCodes(String coId, List<XlsxReader.Line> lines) {
        Map<String, StdDomainRow> domains = new HashMap<>();
        for (StdDomainRow row : domainMapper.findExport(coId, null, null, null)) {
            if (StdDomainRow.GROUP_CODE.equals(row.domainGrpCd) && "ACTIVE".equals(row.stdStatCd)) {
                domains.put(row.domainNm, row);
            }
        }
        Map<String, Integer> keyRows = new HashMap<>();
        Map<String, String> pending = new HashMap<>();
        List<Checked<ValueForm>> results = new ArrayList<>();
        for (XlsxReader.Line line : lines) {
            results.add(checkCode(coId, line, domains, keyRows, pending));
        }
        return results;
    }

    private Checked<ValueForm> checkCode(String coId, XlsxReader.Line line, Map<String, StdDomainRow> domains,
            Map<String, Integer> keyRows, Map<String, String> pending) {
        Map<String, String> values = line.values();
        String work = values.get(WORK);
        String domainName = NamePolicy.normalize(values.get("코드 도메인명"));
        String cdVal = values.get("코드값");
        String name = domainName + " / " + cdVal;
        if (work.isEmpty()) {
            return result(line, NONE, "작업구분이 없어 처리하지 않습니다.", name, null, null);
        }
        if (line.formula()) {
            return result(line, ERROR, "수식이 들어 있는 셀은 사용할 수 없습니다.", name, null, null);
        }
        boolean isNew = WORK_NEW.equals(work);
        if (!isNew && !WORK_CHANGE.equals(work)) {
            return result(line, ERROR, "작업구분은 신규 또는 수정이어야 합니다.", name, null, null);
        }
        if (domainName.isEmpty() || cdVal.isEmpty()) {
            return result(line, ERROR, "코드 도메인명과 코드값은 필수입니다.", name, null, null);
        }
        StdDomainRow domain = domains.get(domainName);
        if (domain == null) {
            return result(line, ERROR, "등록돼 있고 사용 가능한 코드 그룹 도메인이 아닙니다: " + domainName, name, null, null);
        }
        String key = domain.domainNo + "/" + cdVal;
        Integer firstRow = keyRows.putIfAbsent(key, line.rowNo());
        if (firstRow != null) {
            return result(line, ERROR, firstRow + "행에 같은 코드값이 있습니다.", name, null, null);
        }
        CodeValueRow before = codeValueMapper.findValue(domain.domainNo, cdVal);
        if (isNew && before != null) {
            return result(line, SKIP, "이미 있는 코드값입니다.", name, null, null);
        }
        if (!isNew && before == null) {
            return result(line, ERROR, "수정할 코드값이 없습니다.", name, null, null);
        }
        Integer sort = isNew ? null : before.sortSeqno;
        if (!values.get("정렬 순서").isEmpty()) {
            try {
                sort = Integer.valueOf(values.get("정렬 순서"));
            } catch (NumberFormatException e) {
                return result(line, ERROR, "정렬 순서는 0 이상 99999 이하의 정수여야 합니다.", name, null, null);
            }
        }
        Long higherNo = isNew ? null : before.higherDomainNo;
        String higherVal = isNew ? null : before.higherCdVal;
        String higherName = NamePolicy.normalize(values.get("상위 도메인명"));
        if (!higherName.isEmpty()) {
            StdDomainRow higher = domains.get(higherName);
            if (higher == null) {
                return result(line, ERROR, "상위 도메인을 찾을 수 없습니다: " + higherName, name, null, null);
            }
            higherNo = higher.domainNo;
            higherVal = values.get("상위 코드값");
        } else if (!values.get("상위 코드값").isEmpty()) {
            return result(line, ERROR, "상위 코드값만 있고 상위 도메인명이 없습니다.", name, null, null);
        }
        ValueForm form = new ValueForm(cdVal, pick(values.get("코드명"), isNew, isNew ? null : before.cdNm),
                pick(values.get("약어 코드명"), isNew, isNew ? null : before.abbrCdNm),
                pick(values.get("영문 코드명"), isNew, isNew ? null : before.engCdNm), sort,
                pick(values.get("사용여부").toUpperCase(Locale.ROOT), isNew, isNew ? null : before.useYn),
                pick(values.get("정의"), isNew, isNew ? null : before.definCnts), higherNo, higherVal);
        boolean changed = true;
        try {
            if (isNew) {
                codeValueService.validateCreate(coId, domain.domainNo, form, pending);
            } else {
                changed = codeValueService.validateUpdate(coId, domain.domainNo, form, pending);
            }
        } catch (ResponseStatusException e) {
            return result(line, ERROR, e.getReason(), name, null, null);
        }
        if (!changed) {
            return result(line, SKIP, "바뀐 값이 없습니다.", name, null, null);
        }
        pending.put(key, form.higherDomainNo() == null ? null : form.higherDomainNo() + "/" + form.higherCdVal());
        return result(line, isNew ? NEW : CHANGE, "", name, form, domain.domainNo);
    }

    @Transactional(readOnly = true)
    public List<Checked<BisTermForm>> checkBisTerms(String coId, List<XlsxReader.Line> lines) {
        Map<String, Integer> nameRows = new HashMap<>();
        List<Checked<BisTermForm>> results = new ArrayList<>();
        for (XlsxReader.Line line : lines) {
            results.add(checkBisTerm(coId, line, nameRows));
        }
        return results;
    }

    private Checked<BisTermForm> checkBisTerm(String coId, XlsxReader.Line line, Map<String, Integer> nameRows) {
        Map<String, String> values = line.values();
        String work = values.get(WORK);
        String name = values.get("용어명");
        if (work.isEmpty()) {
            return result(line, NONE, "작업구분이 없어 처리하지 않습니다.", name, null, null);
        }
        if (line.formula()) {
            return result(line, ERROR, "수식이 들어 있는 셀은 사용할 수 없습니다.", name, null, null);
        }
        boolean isNew = WORK_NEW.equals(work);
        if (!isNew && !WORK_CHANGE.equals(work)) {
            return result(line, ERROR, "작업구분은 신규 또는 수정이어야 합니다.", name, null, null);
        }
        if (name.isEmpty()) {
            return result(line, ERROR, "용어명은 필수입니다.", name, null, null);
        }
        Integer firstRow = nameRows.putIfAbsent(name.toUpperCase(Locale.ROOT), line.rowNo());
        if (firstRow != null) {
            return result(line, ERROR, firstRow + "행에 같은 용어명이 있습니다.", name, null, null);
        }
        BisTermRow before = bisTermMapper.findByName(coId, name);
        if (isNew && before != null) {
            return result(line, SKIP, "이미 있는 업무용어입니다.", name, null, null);
        }
        if (!isNew && before == null) {
            return result(line, ERROR, "수정할 업무용어가 없습니다.", name, null, null);
        }
        BisTermForm form = new BisTermForm(isNew ? name : before.bisTrmNm,
                pick(values.get("영문 정식명"), isNew, isNew ? null : before.engFullNm),
                pick(values.get("별칭"), isNew, isNew ? null : before.aliasNm),
                pick(values.get("사용여부").toUpperCase(Locale.ROOT), isNew, isNew ? null : before.useYn),
                pick(values.get("정의"), isNew, isNew ? null : before.definCnts), isNew ? null : before.version());
        BisTermRow after;
        try {
            after = bisTermService.validate(coId, isNew ? null : before.bisTrmNo, form);
        } catch (ResponseStatusException e) {
            return result(line, ERROR, e.getReason(), name, null, null);
        }
        if (!isNew && Objects.equals(after.engFullNm, before.engFullNm) && Objects.equals(after.aliasNm, before.aliasNm)
                && after.useYn.equals(before.useYn) && Objects.equals(after.definCnts, before.definCnts)) {
            return result(line, SKIP, "바뀐 값이 없습니다.", name, null, null);
        }
        return result(line, isNew ? NEW : CHANGE, "", name, form, isNew ? null : before.bisTrmNo);
    }

    private static String joinWords(List<WordRow> words) {
        return String.join(" + ", words.stream().map(word -> word.wordKornm).toList());
    }

    private Map<String, String> namesToCodes(String groupId) {
        return codeMapper.findByGroup(groupId).stream()
                .collect(Collectors.toMap(code -> code.cdNm, code -> code.cdVal, (first, second) -> first));
    }

    // 이름의 ',' '.' '_' '-'만 다른 도메인은 같은 도메인으로 본다
    private static String similarKey(String name) {
        return name.replaceAll("[,._-]", "");
    }

    private Checked<DomainForm> checkDomain(String coId, XlsxReader.Line line, Map<String, String> groups,
            Map<String, String> managements, List<CodeRow> classes, Set<String> types,
            Map<String, StdDomainRow> existing, Map<String, String> similar, Map<String, Integer> nameRows,
            Map<String, String> fileSimilar) {
        Map<String, String> values = line.values();
        String work = values.get(WORK);
        String name = NamePolicy.normalize(values.get("도메인명"));
        if (work.isEmpty()) {
            return result(line, NONE, "작업구분이 없어 처리하지 않습니다.", name, null, null);
        }
        if (line.formula()) {
            return result(line, ERROR, "수식이 들어 있는 셀은 사용할 수 없습니다.", name, null, null);
        }
        boolean isNew = WORK_NEW.equals(work);
        if (!isNew && !WORK_CHANGE.equals(work)) {
            return result(line, ERROR, "작업구분은 신규 또는 수정이어야 합니다.", name, null, null);
        }
        if (name.isEmpty()) {
            return result(line, ERROR, "도메인명은 필수입니다.", name, null, null);
        }
        Integer firstRow = nameRows.putIfAbsent(name, line.rowNo());
        if (firstRow != null) {
            return result(line, ERROR, firstRow + "행에 같은 도메인명이 있습니다.", name, null, null);
        }
        String key = similarKey(name);
        String fileOther = fileSimilar.putIfAbsent(key, name);
        if (fileOther != null) {
            return result(line, ERROR, "앞 행의 '" + fileOther + "'와 , . _ - 만 다른 이름입니다.", name, null, null);
        }
        StdDomainRow before = existing.get(name);
        String likeName = similar.get(key);
        if (isNew && before != null) {
            return result(line, SKIP, "이미 있는 도메인입니다.", name, null, null);
        }
        if (isNew && likeName != null) {
            return result(line, ERROR, "비슷한 도메인이 이미 있습니다: " + likeName + " (, . _ - 만 다름)", name, null, null);
        }
        if (!isNew && before == null) {
            return result(line, ERROR, "수정할 도메인이 없습니다." + (likeName == null ? "" : " 비슷한 이름: " + likeName), name,
                    null, null);
        }

        String groupName = values.get("그룹");
        String groupCd = isNew ? null : before.domainGrpCd;
        if (!groupName.isEmpty()) {
            groupCd = groups.get(groupName);
            if (groupCd == null) {
                return result(line, ERROR, "없는 그룹입니다: " + groupName, name, null, null);
            }
        }
        String className = values.get("분류");
        String classCd = isNew ? null : before.domainClasfCd;
        if (!className.isEmpty() && groupCd != null) {
            String group = groupCd;
            classCd = classes.stream().filter(code -> code.cdNm.equals(className) && group.equals(code.higherCdVal))
                    .map(code -> code.cdVal).findFirst().orElse(null);
            if (classCd == null) {
                return result(line, ERROR, "그룹에 없는 분류입니다: " + className, name, null, null);
            }
        }
        String typeCd = isNew ? null : before.dataTypeCd;
        Integer length = isNew ? null : before.domainLenth;
        Integer scale = isNew ? null : before.domainScale;
        if (!values.get("데이터 타입").isEmpty()) {
            try {
                DataType type = parseDataType(values.get("데이터 타입"), types);
                typeCd = type.code();
                length = type.length();
                scale = type.scale();
            } catch (IllegalArgumentException e) {
                return result(line, ERROR, e.getMessage(), name, null, null);
            }
        }
        String managementCd = isNew ? null : before.cdMgntTypeCd;
        if (!values.get("관리유형").isEmpty()) {
            managementCd = managements.get(values.get("관리유형"));
            if (managementCd == null) {
                return result(line, ERROR, "없는 관리유형입니다: " + values.get("관리유형"), name, null, null);
            }
        }
        DomainForm form = new DomainForm(name, groupCd, classCd, typeCd, length, scale,
                pick(values.get("저장 형식"), isNew, isNew ? null : before.storeFmtCnts),
                pick(values.get("표현 형식"), isNew, isNew ? null : before.exprFmtCnts),
                pick(values.get("단위"), isNew, isNew ? null : before.unitNm),
                pick(values.get("허용값"), isNew, isNew ? null : before.alowValCnts),
                pick(values.get("정의"), isNew, isNew ? null : before.definCnts), managementCd, null, null, null);
        boolean changed = true;
        try {
            if (isNew) {
                domainService.validateCreate(coId, form);
            } else {
                changed = domainService.validateUpdate(coId, before.domainNo, form);
            }
        } catch (ResponseStatusException e) {
            return result(line, ERROR, e.getReason(), name, null, null);
        }
        if (!changed) {
            return result(line, SKIP, "바뀐 값이 없습니다.", name, null, null);
        }
        return result(line, isNew ? NEW : CHANGE, "", name, form, isNew ? null : before.domainNo);
    }

    private static String pick(String cell, boolean isNew, String stored) {
        return isNew || !cell.isEmpty() ? cell : stored;
    }

    private static List<String> forbiddenList(String raw) {
        Set<String> items = new java.util.LinkedHashSet<>();
        for (String part : (raw == null ? "" : raw).split(",")) {
            String item = NamePolicy.normalize(part);
            if (!item.isEmpty()) {
                items.add(item);
            }
        }
        return new ArrayList<>(items);
    }

    // 앞 행(정상으로 저장될 행)과 겹치는 이름·금칙어는 뒤 행의 오류다
    private static String fileConflict(String name, List<String> forbidden, Map<String, String> okNames,
            Map<String, String> forbiddenClaims) {
        if (forbiddenClaims.containsKey(name)) {
            return "'" + name + "'은(는) 앞 행의 단어 '" + forbiddenClaims.get(name) + "'의 금칙어입니다.";
        }
        for (String item : forbidden) {
            if (okNames.containsKey(item) && !item.equals(name)) {
                return "금칙어 '" + item + "'은(는) 앞 행에서 등록하는 단어입니다.";
            }
            String owner = forbiddenClaims.get(item);
            if (owner != null && !owner.equals(name)) {
                return "금칙어 '" + item + "'은(는) 앞 행의 단어 '" + owner + "'의 금칙어입니다.";
            }
        }
        return null;
    }

    private static <F> Checked<F> result(XlsxReader.Line line, String status, String message, String name, F form,
            Long targetNo) {
        return new Checked<>(line.rowNo(), line.values().get(WORK), status, message, name,
                new LinkedHashMap<>(line.values()), form, targetNo);
    }

    /** "타입", "타입(길이)", "타입(길이,소수)" 형식을 읽는다. 길이·소수의 허용 여부는 저장 규칙이 확인한다 */
    public static DataType parseDataType(String text, Set<String> typeCodes) {
        Matcher matcher = DATA_TYPE.matcher(text.strip().toUpperCase(Locale.ROOT));
        if (!matcher.matches()) {
            throw new IllegalArgumentException("데이터 타입 형식이 올바르지 않습니다. 예: VARCHAR(50), NUMERIC(9,2)");
        }
        if (!typeCodes.contains(matcher.group(1))) {
            throw new IllegalArgumentException("없는 데이터 타입입니다: " + matcher.group(1));
        }
        return new DataType(matcher.group(1), matcher.group(2) == null ? null : Integer.valueOf(matcher.group(2)),
                matcher.group(3) == null ? null : Integer.valueOf(matcher.group(3)));
    }
}
