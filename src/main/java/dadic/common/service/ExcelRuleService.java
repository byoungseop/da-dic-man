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
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.NamePolicy;
import dadic.common.mapper.CodeMapper;
import dadic.common.web.ExcelFormRules;
import dadic.common.web.XlsxReader;
import dadic.dictionary.mapper.WordMapper;
import dadic.dictionary.row.WordRow;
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

    public static final int MAX_ROWS = 10_000;
    public static final long MAX_BYTES = 10L * 1024 * 1024;

    private static final String WORK = "작업구분";
    private static final String WORK_NEW = "신규";
    private static final String WORK_CHANGE = "수정";

    public record FileResult(String rejectReason, XlsxReader.Content content) {
    }

    public record WordChecked(int rowNo, String work, String status, String message, String name,
            Map<String, String> values, WordForm form, Long wordNo) {
    }

    private final WordMapper wordMapper;
    private final CodeMapper codeMapper;
    private final WordService wordService;

    public ExcelRuleService(WordMapper wordMapper, CodeMapper codeMapper, WordService wordService) {
        this.wordMapper = wordMapper;
        this.codeMapper = codeMapper;
        this.wordService = wordService;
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
        List<String> unknown = headers.stream().filter(header -> !allowed.contains(header)).toList();
        if (!unknown.isEmpty()) {
            return "알 수 없는 열이 있습니다: " + unknown.stream().map(header -> header.isEmpty() ? "(이름 없음)" : header)
                    .collect(Collectors.joining(", "));
        }
        return null;
    }

    @Transactional(readOnly = true)
    public List<WordChecked> checkWords(String coId, List<XlsxReader.Line> lines) {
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
        List<WordChecked> results = new ArrayList<>();
        for (XlsxReader.Line line : lines) {
            WordChecked checked = checkWord(coId, line, classCodes, existing, nameRows, okNames, forbiddenClaims);
            results.add(checked);
        }
        return results;
    }

    private WordChecked checkWord(String coId, XlsxReader.Line line, Map<String, String> classCodes,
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

    private static WordChecked result(XlsxReader.Line line, String status, String message, String name, WordForm form,
            Long wordNo) {
        return new WordChecked(line.rowNo(), line.values().get(WORK), status, message, name,
                new LinkedHashMap<>(line.values()), form, wordNo);
    }
}
