package dadic.schema.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import dadic.schema.row.ColumnDefRow;
import dadic.schema.row.HistoryRow;
import dadic.schema.row.TableExportRow;
import dadic.schema.row.TableRow;
import dadic.user.row.UserRow;

@Mapper
public interface TableMapper {

    int countList(@Param("coId") String coId, @Param("userNo") Long userNo, @Param("privileged") boolean privileged,
            @Param("sysNo") Long sysNo, @Param("name") String name, @Param("status") String status,
            @Param("nonStandard") boolean nonStandard);

    List<TableRow> findList(@Param("coId") String coId, @Param("userNo") Long userNo,
            @Param("privileged") boolean privileged, @Param("sysNo") Long sysNo, @Param("name") String name,
            @Param("status") String status, @Param("nonStandard") boolean nonStandard, @Param("limit") int limit,
            @Param("offset") long offset);

    List<TableExportRow> findExport(@Param("coId") String coId, @Param("userNo") Long userNo,
            @Param("privileged") boolean privileged, @Param("sysNo") Long sysNo, @Param("name") String name,
            @Param("status") String status, @Param("nonStandard") boolean nonStandard);

    List<TableRow> findDdlTables(@Param("coId") String coId, @Param("userNo") Long userNo,
            @Param("privileged") boolean privileged, @Param("sysNo") Long sysNo, @Param("name") String name,
            @Param("status") String status, @Param("nonStandard") boolean nonStandard);

    List<TableRow> findSystemTables(@Param("sysNo") Long sysNo);

    List<TableRow> findEditing(@Param("coId") String coId, @Param("userNo") Long userNo,
            @Param("privileged") boolean privileged, @Param("limit") int limit);

    int countDrafts(@Param("coId") String coId, @Param("worker") String worker,
            @Param("savedBefore") LocalDateTime savedBefore);

    List<TableRow> findDrafts(@Param("coId") String coId, @Param("worker") String worker,
            @Param("savedBefore") LocalDateTime savedBefore, @Param("limit") int limit, @Param("offset") long offset);

    /** 그 회사에 유효한 USER·APPROVER 소속이 있는 사용 중인 사용자. 현재 작업 사용자는 뺀다 */
    List<UserRow> findWorkerCandidates(@Param("coId") String coId, @Param("workerNo") Long workerNo,
            @Param("today") String today);

    int updateWorker(@Param("tempTblNo") Long tempTblNo, @Param("workerNo") Long workerNo);

    int insertWorkerHist(@Param("temp") TableRow temp, @Param("newUserNo") Long newUserNo,
            @Param("reason") String reason, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    TableRow findTable(@Param("tblNo") Long tblNo);

    TableRow findByName(@Param("sysNo") Long sysNo, @Param("tblNm") String tblNm);

    TableRow lockTable(@Param("tblNo") Long tblNo);

    TableRow findTemp(@Param("tempTblNo") Long tempTblNo);

    TableRow findTempByTable(@Param("tblNo") Long tblNo);

    TableRow lockTemp(@Param("tempTblNo") Long tempTblNo);

    Long findColumnTerm(@Param("coId") String coId, @Param("columnNo") Long columnNo);

    List<ColumnDefRow> findColumns(@Param("tblNo") Long tblNo);

    List<ColumnDefRow> findTempColumns(@Param("tempTblNo") Long tempTblNo);

    int countTableName(@Param("sysNo") Long sysNo, @Param("tblNm") String tblNm, @Param("excludeTblNo") Long excludeTblNo);

    int countTableEngName(@Param("sysNo") Long sysNo, @Param("tblEngNm") String tblEngNm,
            @Param("excludeTblNo") Long excludeTblNo);

    TableRow findTempConflict(@Param("sysNo") Long sysNo, @Param("tblNm") String tblNm, @Param("tblEngNm") String tblEngNm,
            @Param("excludeTempTblNo") Long excludeTempTblNo, @Param("excludeTblNo") Long excludeTblNo);

    int insertTemp(@Param("table") TableRow table, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    int updateTemp(@Param("table") TableRow table, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    int deleteTemp(@Param("tempTblNo") Long tempTblNo);

    int insertTempColumn(@Param("tempTblNo") Long tempTblNo, @Param("column") ColumnDefRow column,
            @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    int updateTempColumn(@Param("column") ColumnDefRow column, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    int parkTempColumns(@Param("tempTblNo") Long tempTblNo);

    int deleteTempColumn(@Param("tempColumnNo") Long tempColumnNo);

    int deleteTempColumns(@Param("tempTblNo") Long tempTblNo);

    int insertTable(@Param("table") TableRow table, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    int updateTable(@Param("tblNo") Long tblNo, @Param("definition") String definition, @Param("userNo") Long userNo,
            @Param("now") LocalDateTime now);

    int deleteTable(@Param("tblNo") Long tblNo, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    int insertColumn(@Param("tblNo") Long tblNo, @Param("column") ColumnDefRow column, @Param("userNo") Long userNo,
            @Param("now") LocalDateTime now);

    int updateColumn(@Param("column") ColumnDefRow column, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    int parkColumn(@Param("columnNo") Long columnNo);

    int deleteColumn(@Param("columnNo") Long columnNo, @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    int insertTableLog(@Param("tblNo") Long tblNo, @Param("item") String item, @Param("before") String before,
            @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    int insertColumnLog(@Param("columnNo") Long columnNo, @Param("item") String item, @Param("before") String before,
            @Param("userNo") Long userNo, @Param("now") LocalDateTime now);

    List<HistoryRow> findHistory(@Param("tblNo") Long tblNo);

    int closeTempColumnAdvices(@Param("tempColumnNo") Long tempColumnNo, @Param("userNo") Long userNo,
            @Param("now") LocalDateTime now);

    int closeTempAdvices(@Param("tempTblNo") Long tempTblNo, @Param("userNo") Long userNo,
            @Param("now") LocalDateTime now);

    int closeColumnAdvices(@Param("columnNo") Long columnNo, @Param("userNo") Long userNo,
            @Param("now") LocalDateTime now);

    int closeTableAdvices(@Param("tblNo") Long tblNo, @Param("userNo") Long userNo,
            @Param("now") LocalDateTime now);

    int moveTempColumnAdvices(@Param("tempColumnNo") Long tempColumnNo, @Param("tblNo") Long tblNo,
            @Param("columnNo") Long columnNo);

    int moveTempAdvices(@Param("tempTblNo") Long tempTblNo, @Param("tblNo") Long tblNo);

    int insertProcHist(@Param("temp") TableRow temp, @Param("procSpCd") String procSpCd, @Param("userNo") Long userNo,
            @Param("now") LocalDateTime now);

    int fillProcHistTable(@Param("tempTblNo") Long tempTblNo, @Param("tblNo") Long tblNo);

    int fillWorkerHistTable(@Param("tempTblNo") Long tempTblNo, @Param("tblNo") Long tblNo);
}
