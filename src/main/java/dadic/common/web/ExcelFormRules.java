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

    private static final Map<String, List<String>> COLUMNS = Map.of(
            "BIS-TERMS", List.of("용어명", "영문 정식명", "별칭", "사용여부", "정의"),
            "WORDS", List.of("한글명", "영문 약어", "영문 정식명", "정의", "분류어 여부", "도메인 분류", "금칙어"),
            "DOMAINS", List.of("도메인명", "그룹", "분류", "정의", "데이터 타입", "관리유형", "저장 형식", "표현 형식", "단위", "허용값"),
            "TERMS", List.of("용어 한글 단어 집합", "정의", "도메인"),
            "SCHEMA", List.of("테이블명", "영문 테이블명", "테이블 정의", "컬럼 논리명", "컬럼 물리명", "도메인", "데이터타입", "PK", "NN",
                    "기본값", "설명"),
            "CODES", List.of("코드 도메인명", "코드값", "코드명", "약어 코드명", "영문 코드명", "정렬 순서", "사용여부", "정의", "상위 도메인명",
                    "상위 코드값"));

    private static final Map<String, Map<String, Level>> LEVELS = Map.of(
            "BIS-TERMS", Map.of("작업구분", Level.ALWAYS, "용어명", Level.ALWAYS),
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
                    "컬럼 물리명", Level.STRONG, "영문 테이블명", Level.LIGHT, "대상시스템명", Level.REFERENCE),
            "CODES", Map.of(
                    "작업구분", Level.ALWAYS, "코드 도메인명", Level.ALWAYS, "코드값", Level.ALWAYS, "코드명", Level.LIGHT,
                    "상위 코드명", Level.REFERENCE));

    public record Section(String title, List<List<String>> rows) {
    }

    private static final String TYPE_FORMAT = "타입, 타입(길이), 타입(길이,소수) 형식이며 대문자로 읽고 공백은 허용합니다. 타입은 CHAR, VARCHAR, TEXT, NUMERIC, DATE, TIME, TIMESTAMP, BLOB, CLOB, BOOLEAN 중 하나입니다. 길이는 CHAR·VARCHAR·NUMERIC만, 소수는 NUMERIC만 쓸 수 있고 길이 이하여야 합니다. VARCHAR2, NUMBER, INT 같은 다른 DBMS의 이름은 오류입니다.";

    private static final List<List<String>> COMMON_WORK = lines(
            "첫 번째 열이며 행마다 처리 방식을 정합니다. 올리는 파일에서는 열 위치가 달라도 됩니다.",
            "단어·도메인·용어는 신규/수정, 테이블은 신규테이블/컬럼추가/컬럼수정입니다.",
            "비어 있는 행은 처리하지 않고, 그 밖의 값은 오류입니다.",
            "수정에서 빈 셀은 기존 값을 유지합니다. 값을 지우는 일은 화면에서 합니다.",
            "열 설명의 '비우면 …'은 신규·신규테이블·컬럼추가에만 적용합니다.");

    private static final List<List<String>> COMMON_INPUT = lines(
            ".xlsx 파일, 10MB 이하, 제목을 뺀 10,000행 이하입니다. 범례 시트는 읽지 않고 첫 번째 시트만 읽습니다.",
            "제목은 1행이며 열 이름으로 찾습니다. 순서는 상관없지만 모르는 열이 있으면 파일을 거부합니다.",
            "제목 아래의 샘플 행은 모두 지우고 입력하세요.",
            "모든 값은 문자로 읽고 앞뒤 공백을 지웁니다. 수식은 오류이고, 모든 열이 빈 행은 건너뜁니다.",
            "한글명, 영문 약어, 금칙어, 도메인명, 용어 단어, 테이블명, 컬럼명, 데이터 타입은 대문자로 바꿔 저장·비교합니다. 정의·설명 등은 입력한 대로 저장합니다.",
            "Y/N 값은 소문자도 받습니다.",
            "저장 중에 오류가 나면 파일 전체를 저장하지 않고 문제가 된 행 번호를 알려 줍니다(테이블은 그 테이블의 첫 행).");

    private static final List<String> STANDARD_WORK = List.of(
            "신규: 같은 자료가 이미 있으면 그 행을 건너뜁니다. 수정: 대상이 없으면 오류입니다.",
            "오류가 있는 행은 저장하지 않고 정상 행만 저장합니다.");

    private static final Map<String, String> SHEET_TITLES = Map.of(
            "WORDS", "단어", "DOMAINS", "도메인", "TERMS", "용어", "SCHEMA", "테이블", "CODES", "유효값",
            "BIS-TERMS", "업무용어");

    private static final Map<String, List<List<String>>> FIELDS = Map.of(
            "BIS-TERMS", fields(
                    "용어명", "100자 이하. 입력한 대로 저장하며 대소문자만 다른 이름은 같은 용어입니다. 용어를 찾는 값이라 업로드로는 바꿀 수 없습니다.",
                    "영문 정식명", "200자 이하.",
                    "별칭", "500자 이하. 여러 개는 쉼표로 구분합니다.",
                    "사용여부", "Y 또는 N. 비우면 Y입니다.",
                    "정의", "4000자 이하."),
            "WORDS", fields(
                    "한글명", "100자 이하. 승인 대기 중인 이름과 파일 안 중복은 오류입니다. 다른 단어의 금칙어이면 오류입니다.",
                    "영문 약어", "30자 이하. 중복을 허용합니다(이음동의어). 수정에서 적었는데 저장된 값과 다르면 오류입니다.",
                    "영문 정식명", "200자 이하.",
                    "정의", "4000자 이하.",
                    "분류어 여부", "Y 또는 N. 비우면 N입니다.",
                    "도메인 분류", "분류어 여부가 Y이면 필수. 분류 이름(DOMAIN_CLASF_CD)을 적습니다. N이면 무시합니다.",
                    "금칙어", "','로 구분. 하나에 100자, 합해 4000자 이하. 자기 한글명, 등록된 단어, 다른 단어의 금칙어는 오류입니다."),
            "DOMAINS", fields(
                    "도메인명", "100자 이하. 입력한 이름이 표준명입니다. 승인 대기 중인 이름과 파일 안 중복은 오류입니다.",
                    "그룹", "그룹 이름(DOMAIN_GRP_CD).",
                    "분류", "그 그룹에 속한 분류 이름(DOMAIN_CLASF_CD).",
                    "정의", "4000자 이하.",
                    "데이터 타입", TYPE_FORMAT + " 도메인은 CHAR·VARCHAR·NUMERIC에 길이가 필수입니다.",
                    "관리유형", "공통 또는 개별. 코드 그룹 도메인에서 쓰며 비우면 공통입니다.",
                    "저장 형식", "200자 이하.",
                    "표현 형식", "200자 이하.",
                    "단위", "100자 이하.",
                    "허용값", "200자 이하."),
            "TERMS", fields(
                    "용어 한글 단어 집합", "단어를 공백으로 구분(단어 별 띄어쓰기 필수). 500자, 50단어 이하. 수정에서는 바꿀 수 없습니다.",
                    "정의", "4000자 이하.",
                    "도메인", "등록돼 있고 사용 가능한 도메인명. 정확히 같아야 연결됩니다."),
            "SCHEMA", fields(
                    "테이블명", "100자 이하.",
                    "영문 테이블명", "128자 이하. 행마다 다르면 첫 행의 값입니다. 같은 시스템의 다른 테이블이 쓰는 이름이면 오류입니다.",
                    "테이블 정의", "4000자 이하. 첫 행의 값입니다.",
                    "컬럼 논리명", "100자 이하. 컬럼을 찾는 값이라 컬럼수정에서 바꿀 수 없습니다. 한 테이블 안에서 겹치면 오류입니다.",
                    "컬럼 물리명", "128자 이하. 한 테이블 안에서 겹치면 오류입니다. 임시저장은 비울 수 있습니다.",
                    "도메인", "도메인명. 적었는데 없거나 폐기·승인 대기 중인 도메인이면 오류입니다.",
                    "데이터타입", TYPE_FORMAT + " 길이는 생략할 수 있습니다.",
                    "PK", "Y/N, true/false, 1/0. 비우면 N입니다.",
                    "NN", "Y/N, true/false, 1/0. 비우면 N이고 PK이면 Y입니다.",
                    "기본값", "500자 이하. '-'는 없음입니다.",
                    "설명", "4000자 이하."),
            "CODES", fields(
                    "코드 도메인명", "등록돼 있고 사용 가능한 코드 그룹 도메인(그룹이 '코드')의 이름. 정확히 같아야 연결됩니다.",
                    "코드값", "1~20자. / \\ ; % 와 제어 문자는 쓸 수 없고 . 와 .. 도 안 됩니다. 입력한 대로 저장합니다(01은 01로 저장). 수정에서는 대상을 찾는 값이라 바꿀 수 없습니다.",
                    "", "!주의: 엑셀에서 숫자 형식 셀에 입력한 01은 화면에 보이는 대로 1로 읽힙니다. 코드값 열은 문자 형식으로 두세요(양식은 문자 형식입니다).",
                    "코드명", "100자 이하.",
                    "약어 코드명", "50자 이하.",
                    "영문 코드명", "100자 이하.",
                    "정렬 순서", "0~99999 정수. 비우면 정렬 순서가 있는 코드 뒤에 코드값 순입니다.",
                    "사용여부", "Y 또는 N. 비우면 Y입니다.",
                    "정의", "4000자 이하.",
                    "상위 도메인명", "등록돼 있고 사용 가능한 다른 코드 그룹 도메인. 상위 코드값과 함께 적어야 하며, 찾지 못하면 오류입니다.",
                    "상위 코드값", "상위 도메인에 있는 코드값. 상위 코드가 서로를 가리키면 오류입니다. 상위 코드명은 참고 열이라 읽지 않습니다."));

    private static final Map<String, List<String>> GENERAL = Map.of(
            "BIS-TERMS", List.of(
                    "용어명이 같으면 같은 업무용어입니다. 신규: 이미 있으면 그 행을 건너뜁니다.",
                    "신청·승인 없이 바로 저장합니다. 작업 회사 소속이면 누구나 올릴 수 있습니다.",
                    "용어명만 필수입니다. 수정에서 빈 칸은 기존 값을 유지합니다."),
            "WORDS", List.of(
                    "한글명이 같으면 같은 단어입니다.",
                    "수정: 사용 중인 단어는 영문 약어와 분류어 여부를 바꿀 수 없습니다.",
                    "수정: 금칙어를 적으면 기존 금칙어를 통째로 바꿉니다(추가가 아닙니다)."),
            "DOMAINS", List.of(
                    "도메인명이 같으면 같은 도메인입니다.",
                    "신규: 이름의 ',' '.' '_' '-'만 다른 도메인이 이미 있으면 건너뛰지 않고 오류입니다.",
                    "도메인명의 타입 표기와 데이터 타입 열이 달라도 점검하지 않습니다."),
            "TERMS", List.of(
                    "용어명이 같으면 같은 용어입니다. 신규: 단어 구성이 다르면 오류입니다.",
                    "모든 단어가 등록돼 있고 사용 가능해야 하며, 마지막 단어는 분류어여야 합니다.",
                    "용어명은 단어를 붙여 100자 이하, 영문명은 약어를 '_'로 이어 128자 이하입니다.",
                    "도메인은 새로 만들지 않습니다. 먼저 도메인으로 올리세요."),
            "SCHEMA", List.of(
                    "신규테이블: 이미 있으면 테이블 전체를 건너뜁니다.",
                    "컬럼추가: 테이블이 없으면 오류이고, 같은 컬럼이 있으면 그 행을 건너뜁니다. 맨 뒤에 붙입니다.",
                    "컬럼수정: 테이블이나 컬럼이 없으면 오류입니다. 파일에 없는 컬럼은 그대로 둡니다.",
                    "컬럼 1개가 1행이며 테이블명이 같은 행이 한 테이블입니다. 한 테이블에 신규테이블과 다른 작업구분을 섞으면 오류입니다.",
                    "한 테이블의 컬럼은 이미 있는 것을 합해 1,000개까지입니다. 넘는 행은 오류입니다.",
                    "컬럼추가·컬럼수정에서는 영문 테이블명, 테이블 정의를 반영하지 않습니다.",
                    "컬럼수정: 외래키가 쓰거나 참조하는 컬럼의 데이터타입(길이)은 바꿀 수 없고, SET NULL 외래키의 컬럼은 NN으로 바꿀 수 없습니다. 참조당하는 PK가 없어지는 PK 변경도 할 수 없습니다.",
                    "컬럼 논리명이 용어명과 같으면 용어와 연결하고, 빈 물리명·도메인·데이터타입은 용어 값으로 채웁니다. 다르게 적은 값은 그대로 두고 비표준으로 표시합니다(오류 아님).",
                    "한 테이블에 오류 행이 하나라도 있으면 그 테이블 전체를 오류로 봅니다. 오류가 있는 테이블은 저장하지 않고 정상 테이블만 등록합니다.",
                    "업로드할 때 '오류 항목 임시저장'을 체크하면 임시저장할 수 있는 오류(물리명 비어 있음, 사용 불가 용어)의 테이블은 임시저장합니다."),
            "CODES", List.of(
                    "코드 도메인명과 코드값이 같으면 같은 유효값입니다. 신규: 이미 있으면 그 행을 건너뜁니다.",
                    "신청·승인 없이 바로 저장합니다. 작업 회사 소속이면 누구나 올릴 수 있습니다.",
                    "수정에서 빈 칸은 기존 값을 유지합니다. 상위 코드는 업로드로 지우지 못하고 화면에서 지웁니다.",
                    "상위 도메인은 다른 도메인만 쓸 수 있습니다. 파일 안에서 (코드 도메인명, 코드값)이 겹치면 뒤 행이 오류입니다."));

    private static List<List<String>> lines(String... texts) {
        return java.util.Arrays.stream(texts).map(text -> List.of("", text)).toList();
    }

    private static List<List<String>> fields(String... pairs) {
        List<List<String>> rows = new java.util.ArrayList<>();
        for (int i = 0; i < pairs.length; i += 2) {
            rows.add(List.of(pairs[i], pairs[i + 1]));
        }
        return rows;
    }

    private ExcelFormRules() {
    }

    public static List<String> columns(String sheetName) {
        return COLUMNS.get(sheetName);
    }

    public static List<String> referenceColumns(String sheetName) {
        return LEVELS.getOrDefault(sheetName, Map.of()).entrySet().stream()
                .filter(entry -> entry.getValue() == Level.REFERENCE).map(Map.Entry::getKey).toList();
    }

    public static final String RESULT_COLUMN = "검증결과";

    static Level levelOf(String sheetName, String header) {
        if (RESULT_COLUMN.equals(header)) {
            return Level.REFERENCE;
        }
        return LEVELS.getOrDefault(sheetName, Map.of()).getOrDefault(header, Level.NONE);
    }

    static List<Section> sections(String sheetName) {
        String title = SHEET_TITLES.getOrDefault(sheetName, sheetName);
        List<String> general = new java.util.ArrayList<>();
        if (!"SCHEMA".equals(sheetName)) {
            general.addAll(STANDARD_WORK);
        }
        general.addAll(GENERAL.getOrDefault(sheetName, List.of()));
        return List.of(
                new Section("공통 규칙: 작업구분", COMMON_WORK),
                new Section("공통 규칙: 입력 형식", COMMON_INPUT),
                new Section(title + ": 필드 규칙", FIELDS.getOrDefault(sheetName, List.of())),
                new Section(title + ": 일반 규칙", lines(general.toArray(String[]::new))));
    }
}
