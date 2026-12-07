package dadic.common.web;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.mapper.CodeMapper;

@RestController
@ConditionalOnWebApplication
public class ExcelFormController {

    private static final List<String> STANDARD_WORKS = List.of("신규", "수정");
    private static final List<String> TABLE_WORKS = List.of("신규테이블", "컬럼추가", "컬럼수정");
    private static final List<String> FLAGS = List.of("Y", "N", "true", "false", "1", "0");
    private static final List<String> CLASS_CODE_GROUP = List.of("DOMAIN_CLASF_CD");

    private final CodeMapper codeMapper;

    public ExcelFormController(CodeMapper codeMapper) {
        this.codeMapper = codeMapper;
    }

    @GetMapping("/api/forms/{target}.xlsx")
    public ResponseEntity<byte[]> download(@PathVariable String target) {
        Xlsx.Table table = switch (target) {
            case "words" -> form("WORDS", ExcelFormRules.columns("WORDS"),
                    Map.of("작업구분", STANDARD_WORKS, "분류어 여부", List.of("Y", "N"), "도메인 분류", CLASS_CODE_GROUP,
                            "금칙어", List.of("\",\" 로 구분")));
            case "domains" -> form("DOMAINS", ExcelFormRules.columns("DOMAINS"),
                    Map.of("작업구분", STANDARD_WORKS, "그룹", codeNames("DOMAIN_GRP_CD"), "분류", CLASS_CODE_GROUP,
                            "데이터 타입", dataTypes(), "관리유형", codeNames("CD_MGNT_TYPE_CD")));
            case "terms" -> form("TERMS", ExcelFormRules.columns("TERMS"),
                    Map.of("작업구분", STANDARD_WORKS, "용어 한글 단어 집합", List.of("단어 별 띄어쓰기 필수")));
            case "tables" -> form("SCHEMA", ExcelFormRules.columns("SCHEMA"),
                    Map.of("작업구분", TABLE_WORKS, "데이터타입", dataTypes(), "PK", FLAGS, "NN", FLAGS));
            case "codes" -> form("CODES", ExcelFormRules.columns("CODES"),
                    Map.of("작업구분", STANDARD_WORKS, "사용여부", List.of("Y", "N")));
            case "bis-terms" -> form("BIS-TERMS", ExcelFormRules.columns("BIS-TERMS"),
                    Map.of("작업구분", STANDARD_WORKS, "사용여부", List.of("Y", "N")));
            default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        };
        return Xlsx.form(table);
    }

    private static Xlsx.Table form(String sheetName, List<String> columns, Map<String, List<String>> samples) {
        List<String> headers = new ArrayList<>(List.of("작업구분"));
        headers.addAll(columns);
        int count = samples.values().stream().mapToInt(List::size).max().orElse(0);
        List<List<String>> rows = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            List<String> row = new ArrayList<>();
            for (String header : headers) {
                List<String> values = samples.getOrDefault(header, List.of());
                row.add(index < values.size() ? values.get(index) : "");
            }
            rows.add(row);
        }
        return new Xlsx.Table(sheetName, headers, rows);
    }

    private List<String> codeNames(String groupId) {
        return codeMapper.findByGroup(groupId).stream().map(code -> code.cdNm).toList();
    }

    // 업로드는 코드값을 받으며, 길이를 받는 타입은 입력 형식이 보이게 예를 붙인다
    private List<String> dataTypes() {
        return codeMapper.findByGroup("DATA_TYPE_CD").stream().map(code -> switch (code.cdVal) {
            case "CHAR" -> "CHAR(1)";
            case "VARCHAR" -> "VARCHAR(50)";
            case "NUMERIC" -> "NUMERIC(9,2)";
            default -> code.cdVal;
        }).toList();
    }
}
