package dadic.user.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import dadic.common.mapper.CodeMapper;
import dadic.common.security.Access;
import dadic.common.security.ViewContext;
import dadic.user.mapper.CompanyMapper;
import dadic.user.mapper.SystemMapper;
import dadic.user.row.CompanyRow;
import dadic.user.row.DomainRow;
import dadic.user.row.SystemRow;

/** 회사, 회사 메일 도메인, 대상 시스템 관리(04-4 시스템 10, 11절) */
@Service
public class CompanyService {

    public record CompanyView(String coId, String coNm, List<String> mailDomains, String version) {
    }

    public record CompanyForm(String coId, String coNm, List<String> mailDomains, String version) {
    }

    public record SystemView(Long sysNo, String coId, String sysNm, String dbmsCd, String version) {
    }

    public record SystemForm(String sysNm, String dbmsCd, String version) {
    }

    private static final Pattern CO_ID = Pattern.compile("^[A-Z0-9_-]{1,20}$");
    private static final Pattern DOMAIN = Pattern.compile("^[a-z0-9-]+(\\.[a-z0-9-]+)+$");
    private static final String DBMS_GROUP = "DBMS_CD";
    private static final String STALE = "다른 사용자가 먼저 수정했습니다. 다시 열어 주세요.";

    private final CompanyMapper companyMapper;
    private final SystemMapper systemMapper;
    private final CodeMapper codeMapper;
    private final Clock clock;

    public CompanyService(CompanyMapper companyMapper, SystemMapper systemMapper, CodeMapper codeMapper, Clock clock) {
        this.companyMapper = companyMapper;
        this.systemMapper = systemMapper;
        this.codeMapper = codeMapper;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<CompanyView> list(ViewContext context, String coId) {
        Access.requireApprover(context);
        List<CompanyRow> rows;
        if (Access.isAdmin(context)) {
            rows = companyMapper.findAll();
        } else {
            if (coId == null || !coId.equals(context.workCoId)) {
                throw Access.forbidden();
            }
            CompanyRow own = companyMapper.findById(coId);
            rows = own == null ? List.of() : List.of(own);
        }
        Map<String, List<String>> domains = new TreeMap<>();
        for (DomainRow d : companyMapper.findAllDomains()) {
            domains.computeIfAbsent(d.coId, key -> new ArrayList<>()).add(d.mailDomainNm);
        }
        List<CompanyView> views = new ArrayList<>();
        for (CompanyRow row : rows) {
            views.add(new CompanyView(row.coId, row.coNm, domains.getOrDefault(row.coId, List.of()), row.version()));
        }
        return views;
    }

    @Transactional
    public CompanyView create(ViewContext context, CompanyForm form) {
        Access.requireAdmin(context);
        String coId = normalizeCoId(form.coId());
        String coNm = normalizeName(form.coNm(), "회사명은 1자 이상 100자 이하로 입력하세요.");
        List<String> domains = normalizeDomains(form.mailDomains());
        if (companyMapper.findById(coId) != null) {
            throw conflict("이미 있는 회사아이디입니다.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        try {
            companyMapper.insertCompany(coId, coNm, context.userNo, now);
        } catch (DuplicateKeyException e) {
            throw conflict("이미 있는 회사아이디입니다.");
        }
        for (String domain : domains) {
            companyMapper.insertDomain(coId, domain, context.userNo, now);
        }
        CompanyRow saved = companyMapper.findById(coId);
        return new CompanyView(coId, coNm, domains, saved.version());
    }

    @Transactional
    public CompanyView update(ViewContext context, String coId, CompanyForm form) {
        Access.requireAdmin(context);
        CompanyRow row = companyMapper.lockById(coId);
        if (row == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "없는 회사입니다.");
        }
        if (!row.version().equals(form.version())) {
            throw conflict(STALE);
        }
        String coNm = normalizeName(form.coNm(), "회사명은 1자 이상 100자 이하로 입력하세요.");
        List<String> domains = normalizeDomains(form.mailDomains());
        LocalDateTime now = LocalDateTime.now(clock);
        companyMapper.updateName(coId, coNm, context.userNo, now);
        companyMapper.deleteDomains(coId);
        for (String domain : domains) {
            companyMapper.insertDomain(coId, domain, context.userNo, now);
        }
        return new CompanyView(coId, coNm, domains, companyMapper.findById(coId).version());
    }

    @Transactional(readOnly = true)
    public List<SystemView> systems(ViewContext context, String coId) {
        boolean member = context != null && context.companies.stream().anyMatch(c -> c.coId.equals(coId));
        if (!Access.isAdmin(context) && !member) {
            throw Access.forbidden();
        }
        List<SystemView> views = new ArrayList<>();
        for (SystemRow row : systemMapper.findByCompany(coId)) {
            views.add(view(row));
        }
        return views;
    }

    @Transactional
    public SystemView createSystem(ViewContext context, String coId, SystemForm form) {
        Access.requireManage(context, coId);
        if (companyMapper.findById(coId) == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "없는 회사입니다.");
        }
        SystemRow row = new SystemRow();
        row.coId = coId;
        row.sysNm = normalizeName(form.sysNm(), "시스템명은 1자 이상 100자 이하로 입력하세요.");
        row.dbmsCd = checkDbms(form.dbmsCd());
        try {
            systemMapper.insertSystem(row, context.userNo, LocalDateTime.now(clock));
        } catch (DuplicateKeyException e) {
            throw conflict("이미 있는 시스템명입니다.");
        }
        return view(systemMapper.lockById(row.sysNo));
    }

    @Transactional
    public SystemView updateSystem(ViewContext context, String coId, Long sysNo, SystemForm form) {
        Access.requireManage(context, coId);
        SystemRow row = lockSystem(coId, sysNo);
        if (!row.version().equals(form.version())) {
            throw conflict(STALE);
        }
        String sysNm = normalizeName(form.sysNm(), "시스템명은 1자 이상 100자 이하로 입력하세요.");
        try {
            systemMapper.updateSystem(sysNo, sysNm, checkDbms(form.dbmsCd()), context.userNo, LocalDateTime.now(clock));
        } catch (DuplicateKeyException e) {
            throw conflict("이미 있는 시스템명입니다.");
        }
        return view(systemMapper.lockById(sysNo));
    }

    @Transactional
    public void deleteSystem(ViewContext context, String coId, Long sysNo) {
        Access.requireManage(context, coId);
        lockSystem(coId, sysNo);
        if (systemMapper.countTables(sysNo) > 0) {
            throw conflict("테이블이 있는 대상 시스템은 삭제할 수 없습니다.");
        }
        systemMapper.deleteSystem(sysNo, context.userNo, LocalDateTime.now(clock));
    }

    private SystemRow lockSystem(String coId, Long sysNo) {
        SystemRow row = systemMapper.lockById(sysNo);
        if (row == null || !row.coId.equals(coId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "없는 대상 시스템입니다.");
        }
        return row;
    }

    private SystemView view(SystemRow row) {
        return new SystemView(row.sysNo, row.coId, row.sysNm, row.dbmsCd, row.version());
    }

    private String checkDbms(String dbmsCd) {
        if (dbmsCd == null || codeMapper.countUsable(DBMS_GROUP, dbmsCd) == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "DBMS를 선택하세요.");
        }
        return dbmsCd;
    }

    private String normalizeCoId(String raw) {
        String coId = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
        if (!CO_ID.matcher(coId).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "회사아이디는 영문 대문자, 숫자, _, -로 20자 이하여야 합니다.");
        }
        return coId;
    }

    private String normalizeName(String raw, String message) {
        String name = raw == null ? "" : raw.trim();
        if (name.isEmpty() || name.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
        return name;
    }

    private List<String> normalizeDomains(List<String> raw) {
        LinkedHashSet<String> domains = new LinkedHashSet<>();
        if (raw != null) {
            for (String item : raw) {
                String domain = item == null ? "" : item.trim().toLowerCase(Locale.ROOT);
                if (domain.isEmpty()) {
                    continue;
                }
                if (domain.length() > 100 || !DOMAIN.matcher(domain).matches()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "메일 도메인은 company.com 형식으로 입력하세요.");
                }
                domains.add(domain);
            }
        }
        if (domains.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "메일 도메인을 1개 이상 입력하세요.");
        }
        return new ArrayList<>(domains);
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
