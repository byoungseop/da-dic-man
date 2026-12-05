package dadic.dictionary.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dadic.common.security.ViewContext;
import dadic.dictionary.mapper.UsageMapper;
import dadic.dictionary.row.StdDomainRow;

@Service
public class UsageService {

    public record TermUse(Long trmNo, String termNm, String termEngNm, String status) {
    }

    public record DomainUse(String kind, Long trmNo, String name, String engName, String status) {
    }

    public record ColumnUse(Long tableNo, String systemNm, String tableNm, String tableEngNm, String columnNm, String columnEngNm,
            String domainNm, String dataType) {
    }

    private final UsageMapper usageMapper;
    private final WordService wordService;
    private final DomainService domainService;
    private final TermService termService;

    public UsageService(UsageMapper usageMapper, WordService wordService, DomainService domainService,
            TermService termService) {
        this.usageMapper = usageMapper;
        this.wordService = wordService;
        this.domainService = domainService;
        this.termService = termService;
    }

    // 상세 조회로 소속과 폐기 여부를 먼저 확인한다
    @Transactional(readOnly = true)
    public List<TermUse> word(ViewContext context, String coId, Long wordNo) {
        wordService.detail(context, coId, wordNo);
        return usageMapper.findWordUsages(wordNo).stream()
                .map(row -> new TermUse(row.trmNo, row.korNm, row.engNm, row.stdStatCd))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DomainUse> domain(ViewContext context, String coId, Long domainNo) {
        domainService.detail(context, coId, domainNo);
        return usageMapper.findDomainUsages(domainNo).stream()
                .map(row -> new DomainUse(row.kind, row.trmNo, row.korNm, row.engNm, row.stdStatCd))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ColumnUse> term(ViewContext context, String coId, Long trmNo) {
        termService.detail(context, coId, trmNo);
        return usageMapper.findTermUsages(trmNo).stream()
                .map(row -> new ColumnUse(row.tblNo, row.sysNm, row.tblNm, row.tblEngNm, row.columnNm, row.columnEngNm, row.domainNm,
                        StdDomainRow.format(row.columnTypeNm, row.dataLenth, row.dataScale)))
                .toList();
    }
}
