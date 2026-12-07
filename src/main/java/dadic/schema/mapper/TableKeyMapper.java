package dadic.schema.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import dadic.schema.row.KeyColumnRow;
import dadic.schema.row.KeyRow;
import dadic.schema.row.KeyUsageRow;
import dadic.schema.row.TableRow;

@Mapper
public interface TableKeyMapper {

    List<TableRow> findRefTables(@Param("sysNo") Long sysNo);

    List<KeyRow> findIndexes(@Param("tblNo") Long tblNo);

    List<KeyColumnRow> findIndexColumns(@Param("tblNo") Long tblNo);

    List<KeyRow> findForeignKeys(@Param("tblNo") Long tblNo);

    List<KeyColumnRow> findForeignKeyColumns(@Param("tblNo") Long tblNo);

    List<KeyUsageRow> findUsages(@Param("tblNo") Long tblNo);

    List<KeyUsageRow> findReferrers(@Param("tblNo") Long tblNo);

    /** 이 테이블을 참조하는 외래키의 참조 컬럼. 자기 참조를 포함한다 */
    List<KeyUsageRow> findIncomingColumns(@Param("tblNo") Long tblNo);

    int countIndexName(@Param("sysNo") Long sysNo, @Param("name") String name, @Param("excludeNo") Long excludeNo);

    int countForeignKeyName(@Param("tblNo") Long tblNo, @Param("name") String name, @Param("excludeNo") Long excludeNo);

    int insertIndex(@Param("key") KeyRow key, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    int updateIndex(@Param("key") KeyRow key, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    int deleteIndex(@Param("keyNo") Long keyNo, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    int deleteIndexColumns(@Param("keyNo") Long keyNo);

    int insertIndexColumn(@Param("column") KeyColumnRow column, @Param("seqno") int seqno, @Param("userNo") Long userNo,
            @Param("now") LocalDateTime now);

    int insertForeignKey(@Param("key") KeyRow key, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    int updateForeignKey(@Param("key") KeyRow key, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    int deleteForeignKey(@Param("keyNo") Long keyNo, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    int deleteForeignKeyColumns(@Param("keyNo") Long keyNo);

    int insertForeignKeyColumn(@Param("column") KeyColumnRow column, @Param("seqno") int seqno,
            @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    int deleteTableIndexes(@Param("tblNo") Long tblNo, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    int deleteTableForeignKeys(@Param("tblNo") Long tblNo, @Param("userNo") Long userNo,
            @Param("now") LocalDateTime now);
}
