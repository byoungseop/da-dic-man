package dadic.dictionary.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import dadic.dictionary.row.ColumnRow;
import dadic.dictionary.row.UsageRow;

@Mapper
public interface UsageMapper {

    List<UsageRow> findWordUsages(@Param("wordNo") Long wordNo);

    List<UsageRow> findDomainUsages(@Param("domainNo") Long domainNo);

    List<ColumnRow> findTermUsages(@Param("trmNo") Long trmNo);
}
