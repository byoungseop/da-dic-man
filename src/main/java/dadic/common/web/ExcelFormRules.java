package dadic.common.web;

import java.util.List;
import java.util.Map;

public final class ExcelFormRules {

    public enum Level {
        ALWAYS("주황", "FFCC80", "항상 필수 (모든 작업구분). 수정에서는 대상을 찾는 값이라 바꿀 수 없습니다."),
        STRONG("초록", "A5D6A7", "등록·추가할 때 필수 (신규테이블, 컬럼추가). 컬럼수정에서는 선택입니다."),
        LIGHT("연한 초록", "C8E6C9", "등록할 때만 필수 (신규, 신규테이블). 수정에서는 선택입니다."),
        CONDITIONAL("노랑", "FFF59D", "조건에 따라 필수 (단어의 도메인 분류는 분류어 여부가 Y이면 필수)."),
        NONE("무색", null, "선택"),
        REFERENCE("회색", "E0E0E0", "참고용 열 (업로드에서는 읽지 않습니다).");

        final String label;
        final String rgb;
        final String meaning;

        Level(String label, String rgb, String meaning) {
            this.label = label;
            this.rgb = rgb;
            this.meaning = meaning;
        }
    }

    private static final Map<String, Map<String, Level>> LEVELS = Map.of(
            "WORDS", Map.of(
                    "작업구분", Level.ALWAYS, "한글명", Level.ALWAYS, "영문 약어", Level.LIGHT,
                    "도메인 분류", Level.CONDITIONAL, "이음동의어", Level.REFERENCE),
            "DOMAINS", Map.of(
                    "작업구분", Level.ALWAYS, "도메인명", Level.ALWAYS, "그룹", Level.LIGHT, "분류", Level.LIGHT,
                    "데이터 타입", Level.LIGHT),
            "TERMS", Map.of(
                    "작업구분", Level.ALWAYS, "용어 한글 단어 집합", Level.ALWAYS, "도메인", Level.LIGHT,
                    "용어명", Level.REFERENCE, "영문명", Level.REFERENCE),
            "SCHEMA", Map.of(
                    "작업구분", Level.ALWAYS, "테이블명", Level.ALWAYS, "컬럼 논리명", Level.ALWAYS,
                    "컬럼 물리명", Level.STRONG, "영문 테이블명", Level.LIGHT, "대상시스템명", Level.REFERENCE));

    private static final List<String> COMMON_NOTES = List.of(
            "범례 시트는 업로드에서 읽지 않습니다. 첫 번째 시트만 읽습니다.",
            "제목 아래의 샘플 행은 모두 지우고 입력하세요.",
            "작업구분이 비어 있는 행은 처리하지 않습니다.",
            "수정에서 빈 셀은 기존 값을 유지합니다. 값을 지우는 일은 화면에서 합니다.");

    private static final List<String> STANDARD_NOTES = List.of(
            "신규: 이미 있으면 그 행을 건너뜁니다. 수정: 대상이 없으면 오류입니다.",
            "오류가 있는 행은 저장하지 않고 정상 행만 저장합니다.");

    private static final List<String> SCHEMA_NOTES = List.of(
            "신규테이블: 이미 있으면 테이블 전체를 건너뜁니다.",
            "컬럼추가: 테이블이 없으면 오류이고, 같은 컬럼이 있으면 그 행을 건너뜁니다.",
            "컬럼수정: 테이블이나 컬럼이 없으면 오류입니다.",
            "오류가 있는 테이블은 저장하지 않고 정상 테이블만 등록합니다. 업로드할 때 '오류 항목 임시저장'을 체크하면 임시저장할 수 있는 오류의 테이블은 임시저장합니다.");

    private static final Map<String, List<String>> SHEET_NOTES = Map.of(
            "DOMAINS", List.of("신규: 이름의 ',' '.' '_' '-'만 다른 도메인이 이미 있으면 건너뛰지 않고 오류입니다."),
            "TERMS", List.of(
                    "용어명이 같으면 같은 용어입니다. 신규: 단어 구성이 다르면 오류입니다. 수정: 용어 한글 단어 집합은 바꿀 수 없습니다."));

    private ExcelFormRules() {
    }

    static Level levelOf(String sheetName, String header) {
        return LEVELS.getOrDefault(sheetName, Map.of()).getOrDefault(header, Level.NONE);
    }

    static List<String> notes(String sheetName) {
        List<String> notes = new java.util.ArrayList<>(COMMON_NOTES);
        notes.addAll("SCHEMA".equals(sheetName) ? SCHEMA_NOTES : STANDARD_NOTES);
        notes.addAll(SHEET_NOTES.getOrDefault(sheetName, List.of()));
        return notes;
    }
}
