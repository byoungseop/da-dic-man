package dadic.schema.ddl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import dadic.schema.row.ColumnDefRow;
import dadic.schema.row.KeyColumnRow;
import dadic.schema.row.KeyRow;
import dadic.schema.row.TableRow;

class DdlDialectTest {

    private final DdlDialect postgres = new PostgreSqlDialect();
    private final DdlDialect oracle = new OracleDialect();
    private final DdlDialect mysql = new MySqlDialect();
    private final DdlDialect mssql = new MsSqlDialect();

    @ParameterizedTest
    @CsvSource(delimiter = '|', nullValues = "-", textBlock = """
            # 타입    | 길이 | 소수 | PostgreSQL    | Oracle            | MySQL         | MSSQL
            CHAR      | 1    | -    | CHAR(1)       | CHAR(1 CHAR)      | CHAR(1)       | NCHAR(1)
            VARCHAR   | 20   | -    | VARCHAR(20)   | VARCHAR2(20 CHAR) | VARCHAR(20)   | NVARCHAR(20)
            VARCHAR   | 4001 | -    | VARCHAR(4001) | VARCHAR2(4001 CHAR) | VARCHAR(4001) | NVARCHAR(MAX)
            VARCHAR   | -    | -    | VARCHAR       | VARCHAR2          | VARCHAR       | NVARCHAR
            NUMERIC   | 4    | -    | SMALLINT      | NUMBER(4)         | SMALLINT      | SMALLINT
            NUMERIC   | 9    | -    | INTEGER       | NUMBER(9)         | INT           | INT
            NUMERIC   | 18   | 0    | BIGINT        | NUMBER(18)        | BIGINT        | BIGINT
            NUMERIC   | 19   | -    | NUMERIC(19)   | NUMBER(19)        | DECIMAL(19)   | DECIMAL(19)
            NUMERIC   | 10   | 2    | NUMERIC(10,2) | NUMBER(10,2)      | DECIMAL(10,2) | DECIMAL(10,2)
            NUMERIC   | -    | -    | NUMERIC       | NUMBER            | DECIMAL       | DECIMAL
            TEXT      | -    | -    | TEXT          | CLOB              | LONGTEXT      | NVARCHAR(MAX)
            CLOB      | -    | -    | TEXT          | CLOB              | LONGTEXT      | NVARCHAR(MAX)
            BLOB      | -    | -    | BYTEA         | BLOB              | LONGBLOB      | VARBINARY(MAX)
            BOOLEAN   | -    | -    | BOOLEAN       | CHAR(1)           | TINYINT(1)    | BIT
            DATE      | -    | -    | DATE          | DATE              | DATE          | DATE
            TIME      | -    | -    | TIME          | DATE              | TIME          | TIME
            TIMESTAMP | -    | -    | TIMESTAMP(6)  | TIMESTAMP(6)      | DATETIME(6)   | DATETIME2(6)
            """)
    void dataTypes(String code, Integer length, Integer scale, String forPostgres, String forOracle, String forMysql,
            String forMssql) {
        ColumnDefRow column = column("값", "VAL", code);
        column.dataLenth = length;
        column.dataScale = scale;
        assertEquals(forPostgres, postgres.type(column));
        assertEquals(forOracle, oracle.type(column));
        assertEquals(forMysql, mysql.type(column));
        assertEquals(forMssql, mssql.type(column));
    }

    @Test
    void createTableWithKeyDefaultAndComments() {
        ColumnDefRow key = column("번호", "NO", "NUMERIC");
        key.dataLenth = 9;
        key.pkYn = "Y";
        ColumnDefRow state = column("상태", "STATE", "CHAR");
        state.dataLenth = 1;
        state.baseValCnts = "'N'";
        state.nnYn = "Y";

        String sql = postgres.createTable(table("주문", "TB_ORDER"), List.of(key, state));

        assertEquals("""
                -- 주문
                CREATE TABLE TB_ORDER (
                    NO INTEGER NOT NULL,
                    STATE CHAR(1) DEFAULT 'N' NOT NULL,
                    CONSTRAINT PK_ORDER PRIMARY KEY (NO)
                );
                COMMENT ON TABLE TB_ORDER IS '주문';
                COMMENT ON COLUMN TB_ORDER.NO IS '번호';
                COMMENT ON COLUMN TB_ORDER.STATE IS '상태';
                """, sql);
    }

    @Test
    void unsafeDefaultStaysInComment() {
        ColumnDefRow column = column("값", "VAL", "VARCHAR");
        column.baseValCnts = "1; DROP TABLE x";

        String sql = postgres.createTable(table("주문", "TB_ORDER"), List.of(column));

        assertTrue(sql.contains("-- 기본값 확인 필요 VAL: 1; DROP TABLE x"), sql);
        assertFalse(sql.contains("DEFAULT"), sql);
    }

    @Test
    void mysqlRefusesBackslashDefault() {
        ColumnDefRow column = column("값", "VAL", "VARCHAR");
        column.baseValCnts = "'a\\'";

        assertTrue(postgres.createTable(table("주문", "T"), List.of(column)).contains("DEFAULT 'a\\'"));
        assertFalse(mysql.createTable(table("주문", "T"), List.of(column)).contains("DEFAULT"));
    }

    @Test
    void textCannotLeaveCommentOrLiteral() {
        assertEquals("-- 첫 줄\n-- DROP TABLE x", DdlDialect.comment("첫 줄\nDROP TABLE x"));
        ColumnDefRow column = column("값", "VAL", "VARCHAR");
        column.columnDesc = "it's\nGO";

        assertTrue(postgres.createTable(table("주문", "T"), List.of(column)).contains("IS '값 - it''s\nGO';"));
        assertTrue(oracle.createTable(table("주문", "T"), List.of(column)).contains("IS '값 - it''s GO';"));
        assertTrue(mssql.createTable(table("주문", "T"), List.of(column)).contains("N'값 - it''s GO'"));
        column.columnDesc = "a\\";
        assertTrue(mysql.createTable(table("주문", "T"), List.of(column)).contains("COMMENT '값 - a\\\\'"));
    }

    @Test
    void unusualNamesAreQuotedPerDatabase() {
        assertEquals("\"a b\"\"\"", postgres.name("a b\""));
        assertEquals("`a b```", mysql.name("a b`"));
        assertEquals("[a b]]]", mssql.name("a b]"));
        assertEquals("PLAIN_1", oracle.name("PLAIN_1"));
    }

    @Test
    void indexAndForeignKey() {
        KeyRow index = new KeyRow();
        index.keyEngNm = "UX_ORDER";
        index.uniqYn = "Y";
        KeyColumnRow column = new KeyColumnRow();
        column.columnNo = 1L;
        column.sortDrctCd = "DESC";
        assertEquals("CREATE UNIQUE INDEX UX_ORDER ON TB_ORDER (NO DESC);\n",
                postgres.createIndex("TB_ORDER", index, List.of(column), Map.of(1L, "NO")));

        KeyRow foreign = new KeyRow();
        foreign.keyEngNm = "FK_ITEM";
        foreign.delRuleCd = "CASCADE";
        assertEquals("ALTER TABLE TB_ITEM ADD CONSTRAINT FK_ITEM FOREIGN KEY (ORDER_NO) REFERENCES TB_ORDER (NO)"
                + " ON DELETE CASCADE;\n",
                postgres.addForeignKey("TB_ITEM", foreign, List.of("ORDER_NO"), "TB_ORDER", List.of("NO")));
    }

    @Test
    void oracleTurnsOffSubstitutionOnlyForAmpersand() {
        assertEquals("SET DEFINE OFF\n", oracle.preamble("A & B"));
        assertEquals("", oracle.preamble("A"));
        assertEquals("", postgres.preamble("A & B"));
    }

    private static TableRow table(String name, String englishName) {
        TableRow table = new TableRow();
        table.tblNm = name;
        table.tblEngNm = englishName;
        return table;
    }

    private static ColumnDefRow column(String name, String englishName, String type) {
        ColumnDefRow column = new ColumnDefRow();
        column.columnNm = name;
        column.columnEngNm = englishName;
        column.dataTypeCd = type;
        return column;
    }
}
