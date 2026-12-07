package dadic.common.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import dadic.common.row.ExcelDownloadRow;
import dadic.common.row.ExcelErrorRow;
import dadic.common.row.ExcelUploadRow;

@Mapper
public interface ExcelHistoryMapper {

    void insertUpload(@Param("upload") ExcelUploadRow upload);

    void insertError(@Param("error") ExcelErrorRow error);

    void insertDownload(@Param("download") ExcelDownloadRow download);
}
