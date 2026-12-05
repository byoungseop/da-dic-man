package dadic.dictionary.service;

import static dadic.dictionary.service.StandardRules.likeKey;
import static dadic.dictionary.service.StandardRules.pageSize;
import static dadic.dictionary.service.StandardRules.requireMember;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dadic.common.security.ViewContext;
import dadic.dictionary.mapper.SearchMapper;
import dadic.dictionary.row.StdDomainRow;

@Service
public class SearchService {

    public record SearchPage<T>(List<T> items, int total, int page, int size) {
    }

    public record WordHit(Long wordNo, String wordNm, String engAbbrNm, String engFullNm, String classWordYn,
            String domainClasfNm, Integer prioritySeq, String synonymNms, String definition) {
    }

    public record DomainHit(Long domainNo, String domainNm, String groupNm, String classNm, String format,
            String definition) {
    }

    public record TermHit(Long trmNo, String termNm, String termEngNm, String status, String definition) {
    }

    public record ColumnHit(Long tableNo, String systemNm, String tableNm, String tableEngNm, String columnNm, String columnEngNm,
            int seqNo, String pkYn, String domainNm, String domainType, String dataType, String notNullYn,
            String defaultValue) {
    }

    private final SearchMapper searchMapper;

    public SearchService(SearchMapper searchMapper) {
        this.searchMapper = searchMapper;
    }

    @Transactional(readOnly = true)
    public SearchPage<WordHit> words(ViewContext context, String coId, String keyword, int page, int size) {
        requireMember(context, coId);
        String key = likeKey(keyword);
        int pageSize = pageSize(size);
        int pageNo = Math.max(1, page);
        List<WordHit> items = searchMapper.findWords(coId, key, pageSize, offset(pageNo, pageSize)).stream()
                .map(row -> new WordHit(row.wordNo, row.wordKornm, row.engAbbrNm, row.engFullNm, row.clswdYn,
                        row.domainClasfNm, row.frstSeqno, row.synonymNms, row.definCnts))
                .toList();
        return new SearchPage<>(items, searchMapper.countWords(coId, key), pageNo, pageSize);
    }

    @Transactional(readOnly = true)
    public SearchPage<DomainHit> domains(ViewContext context, String coId, String keyword, int page, int size) {
        requireMember(context, coId);
        String key = likeKey(keyword);
        int pageSize = pageSize(size);
        int pageNo = Math.max(1, page);
        List<DomainHit> items = searchMapper.findDomains(coId, key, pageSize, offset(pageNo, pageSize)).stream()
                .map(row -> new DomainHit(row.domainNo, row.domainNm, row.domainGrpNm, row.domainClasfNm,
                        StdDomainRow.format(row.dataTypeNm, row.domainLenth, row.domainScale), row.definCnts))
                .toList();
        return new SearchPage<>(items, searchMapper.countDomains(coId, key), pageNo, pageSize);
    }

    @Transactional(readOnly = true)
    public SearchPage<TermHit> terms(ViewContext context, String coId, String keyword, int page, int size) {
        requireMember(context, coId);
        String key = likeKey(keyword);
        int pageSize = pageSize(size);
        int pageNo = Math.max(1, page);
        List<TermHit> items = searchMapper.findTerms(coId, key, pageSize, offset(pageNo, pageSize)).stream()
                .map(row -> new TermHit(row.trmNo, row.trmNm, row.trmEngNm, row.stdStatCd, row.definCnts))
                .toList();
        return new SearchPage<>(items, searchMapper.countTerms(coId, key), pageNo, pageSize);
    }

    @Transactional(readOnly = true)
    public SearchPage<ColumnHit> columns(ViewContext context, String coId, String keyword, int page, int size) {
        requireMember(context, coId);
        String key = likeKey(keyword);
        int pageSize = pageSize(size);
        int pageNo = Math.max(1, page);
        List<ColumnHit> items = searchMapper.findColumns(coId, key, pageSize, offset(pageNo, pageSize)).stream()
                .map(row -> new ColumnHit(row.tblNo, row.sysNm, row.tblNm, row.tblEngNm, row.columnNm, row.columnEngNm, row.columnSeqno,
                        row.pkYn, row.domainNm,
                        row.domainNm == null ? null : StdDomainRow.format(row.dataTypeNm, row.domainLenth, row.domainScale),
                        StdDomainRow.format(row.columnTypeNm, row.dataLenth, row.dataScale), row.nnYn,
                        row.baseValCnts))
                .toList();
        return new SearchPage<>(items, searchMapper.countColumns(coId, key), pageNo, pageSize);
    }

    private static long offset(int pageNo, int pageSize) {
        return (long) (pageNo - 1) * pageSize;
    }
}
