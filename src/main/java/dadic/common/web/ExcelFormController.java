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

@RestController
@ConditionalOnWebApplication
public class ExcelFormController {

    private static final Map<String, Xlsx.Table> FORMS = Map.of(
            "words", form("WORDS", "한글명", "영문 약어", "영문 정식명", "정의", "분류어 여부", "도메인 분류", "금칙어"),
            "domains", form("DOMAINS", "도메인명", "그룹", "분류", "정의", "데이터 타입", "관리유형", "저장 형식", "표현 형식",
                    "단위", "허용값"),
            "terms", form("TERMS", "용어 한글 단어 집합", "정의", "도메인"),
            "tables", form("SCHEMA", "테이블명", "영문 테이블명", "테이블 정의", "컬럼 논리명", "컬럼 물리명", "도메인",
                    "데이터타입", "PK", "NN", "기본값", "설명"));

    private static Xlsx.Table form(String sheetName, String... columns) {
        List<String> headers = new ArrayList<>(List.of("작업구분"));
        headers.addAll(List.of(columns));
        return new Xlsx.Table(sheetName, List.copyOf(headers), List.of());
    }

    @GetMapping("/api/forms/{target}.xlsx")
    public ResponseEntity<byte[]> download(@PathVariable String target) {
        Xlsx.Table table = FORMS.get(target);
        if (table == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return Xlsx.form(table);
    }
}
