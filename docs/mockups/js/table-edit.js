(() => {
  const $ = (selector) => document.querySelector(selector);
  const terms = {
    주문번호: { eng: "ORD_NO", domain: "번호_vc20", type: "VARCHAR(20)" },
    주문일자: { eng: "ORD_DT", domain: "일자_dt", type: "DATE" },
    고객명: { eng: "CUST_NM", domain: "명_vc128", type: "VARCHAR(128)" },
    결재상태코드: { eng: "APRV_STAT_CD", domain: "결재상태코드", type: "VARCHAR(1)" },
    /* 2026-11-29 01:23 사용 불가 용어 예시 */
    주문금액: { eng: "ORD_AMT", domain: "금액_n15", type: "NUMERIC(15)", unusable: true },
  };
  const taken = {
    배송: "이미 등록된 테이블명입니다.",
    반품: "다른 사용자가 임시저장한 테이블명입니다. 작성자: 김모델, 마지막 저장: 2026-11-26",
  };
  /* 2026-11-29 17:15 같은 시스템의 영문 테이블명 중복 차단(대소문자 무시, 임시저장 포함) */
  const takenEng = ["TB_ORD", "TB_DLV", "TB_CUST", "TB_RTN_REQ", "TB_RTN"];
  let columns = [];
  let searchTarget = null;
  let domainTarget = null;

  const show = (text) => {
    $("#message").textContent = text;
    $("#message").hidden = !text;
  };

  const input = (column, key, disabled, type = "text") => {
    const el = document.createElement("input");
    el.type = type;
    el.disabled = disabled;
    if (type === "checkbox") el.checked = column[key];
    else el.value = column[key];
    el.addEventListener("input", () => {
      column[key] = type === "checkbox" ? el.checked : el.value;
      /* 2026-11-29 17:15 PK 컬럼은 NOT NULL 자동 적용 */
      if (key === "pk") {
        if (el.checked) column.notNull = true;
        render();
      }
      /* 2026-11-29 01:23 영문명을 직접 입력하면 도메인과 타입을 비움 */
      if (key === "eng") {
        Object.assign(column, { domain: "", type: "" });
        const cells = el.closest("tr").cells;
        cells[3].firstChild.value = "";
        cells[5].firstChild.value = "";
      }
      if (key === "name" && column.locked) {
        Object.assign(column, { locked: false, eng: "", domain: "", type: "", issue: "" });
        render();
        $("#columns").rows[columns.indexOf(column)].cells[0].firstChild.focus();
      }
    });
    return el;
  };

  const button = (text, onClick) => {
    const el = document.createElement("button");
    el.textContent = text;
    el.addEventListener("click", onClick);
    return el;
  };

  const render = () => {
    $("#columns").replaceChildren();
    columns.forEach((column) => {
      const row = $("#columns").insertRow();
      const add = (content) => row.insertCell().append(content);
      add(input(column, "name", false));
      /* 2026-11-29 01:28 논리명 검색 결과가 1건이면 팝업 없이 바로 적용 */
      add(button("🔍", () => {
        searchTarget = column;
        $("#keyword").value = column.name;
        renderSearch();
        const found = findTerms(column.name.trim());
        if (column.name.trim() && found.length === 1) return selectTerm(...found[0]);
        $("#searchDialog").showModal();
      }));
      add(input(column, "eng", column.locked));
      add(input(column, "domain", true));
      /* 2026-11-29 01:23 비표준 컬럼의 도메인 검색 */
      const findDomain = button("🔍", () => { domainTarget = column; $("#domainKeyword").value = ""; renderDomains(); $("#domainSearchDialog").showModal(); });
      findDomain.disabled = column.locked;
      findDomain.title = "도메인 검색";
      add(findDomain);
      add(input(column, "type", column.locked));
      add(input(column, "pk", false, "checkbox"));
      add(input(column, "notNull", column.pk, "checkbox"));
      add(input(column, "def", false));
      add(input(column, "desc", false));
      const mark = document.createElement("span");
      if (column.locked) mark.className = "badge ok";
      else if (column.issue) mark.className = "badge warn";
      mark.textContent = column.locked ? "표준" : column.issue;
      add(mark);
      /* 2026-11-28 23:42 삭제 확인창 */
      add(button("삭제", () => {
        if (!confirm("이 컬럼을 삭제할까요?")) return;
        columns = columns.filter((x) => x !== column);
        render();
      }));
    });
  };

  const newColumn = (values = {}) => ({ name: "", eng: "", domain: "", type: "", pk: false, notNull: false, def: "", desc: "", issue: "", locked: false, ...values });

  const apply = (column, term) => Object.assign(column, term, { locked: true, issue: "" });

  const checkStandard = (askOverwrite) => {
    columns.filter((c) => c.name.trim()).forEach((column) => {
      const term = terms[column.name.trim()];
      if (!term) {
        column.issue = "용어문제";
        column.locked = false;
        return;
      }
      /* 2026-11-29 18:22 새로 연결하는 사용 불가 용어는 채우지 않고 표시 */
      if (term.unusable && column.registeredName !== column.name.trim()) {
        column.issue = "사용 불가 용어";
        column.locked = false;
        return;
      }
      const issues = [];
      if (column.eng && column.eng !== term.eng) issues.push("물리명문제");
      if (column.type && column.type !== term.type) issues.push("타입문제");
      if (!issues.length || (askOverwrite && confirm(`"${column.name}": 입력값이 표준과 다릅니다.\n영문명 ${term.eng}, 타입 ${term.type} 으로 덮어쓸까요?`))) apply(column, term);
      else Object.assign(column, { issue: issues.join(","), locked: false, domain: term.domain, eng: column.eng || term.eng, type: column.type || term.type });
    });
    render();
  };

  /* 2026-11-29 01:28 검색 대상과 선택 동작을 함께 사용 */
  const findTerms = (keyword) => Object.entries(terms).filter(([name, term]) => !term.unusable && name.includes(keyword));

  const selectTerm = (name, term) => {
    apply(searchTarget, term);
    searchTarget.name = name;
    $("#searchDialog").close();
    render();
  };

  const renderSearch = () => {
    const keyword = $("#keyword").value.trim();
    $("#searchRows").replaceChildren();
    /* 2026-11-29 01:25 사용 불가 용어는 검색에서 제외 */
    findTerms(keyword).forEach(([name, term]) => {
      const row = $("#searchRows").insertRow();
      [name, term.eng, term.domain, term.type].forEach((v) => row.insertCell().append(v));
      row.insertCell().append(button("선택", () => selectTerm(name, term)));
    });
    if (!$("#searchRows").rows.length) {
      const td = $("#searchRows").insertRow().insertCell();
      td.colSpan = 5;
      td.textContent = "검색 결과가 없습니다.";
    }
  };

  /* 2026-11-29 01:23 도메인을 선택하면 도메인과 타입을 바꿈 */
  const renderDomains = () => {
    const keyword = $("#domainKeyword").value.trim();
    $("#domainRows").replaceChildren();
    Object.entries(domainFormats).filter(([name]) => name.includes(keyword)).forEach(([name, format]) => {
      const row = $("#domainRows").insertRow();
      [name, format].forEach((v) => row.insertCell().append(v));
      row.insertCell().append(button("선택", () => {
        Object.assign(domainTarget, { domain: name, type: format });
        $("#domainSearchDialog").close();
        render();
      }));
    });
    if (!$("#domainRows").rows.length) {
      const td = $("#domainRows").insertRow().insertCell();
      td.colSpan = 3;
      td.textContent = "검색 결과가 없습니다.";
    }
  };

  /* 2026-11-29 09:04 저장하지 않은 변경 확인 (빈 컬럼 행은 변경으로 보지 않음) */
  let saved = "";
  const snapshot = () => JSON.stringify([
    ["#system", "#tableName", "#tableEng", "#tableDef"].map((s) => $(s).value),
    columns.map((c) => [c.name, c.eng, c.domain, c.type, c.pk, c.notNull, c.def, c.desc]).filter((v) => v.some(Boolean)),
  ]);
  const changed = () => snapshot() !== saved
    || ($("#requestDialog").open && ["#reqName", "#reqDef", "#reqReason"].some((s) => $(s).value.trim()));

  const nameProblem = () => {
    if ($("#tableName").disabled) return "";
    return taken[$("#tableName").value.trim()] || "";
  };

  const engProblem = () => {
    if ($("#tableEng").disabled) return "";
    return takenEng.includes($("#tableEng").value.trim().toUpperCase()) ? "같은 대상 시스템에 이미 있는 영문 테이블명입니다." : "";
  };

  const save = (action) => {
    /* 2026-12-09 대상 시스템을 고르지 않으면 저장하지 않음 */
    if (!$("#system").value) return show("대상 시스템을 선택하세요.");
    if (!$("#tableName").value.trim() || !$("#tableEng").value.trim()) return show("테이블명과 영문 테이블명을 입력하세요.");
    if (nameProblem()) return show(nameProblem());
    /* 2026-11-29 17:15 영문 테이블명 중복 차단, PK는 저장 때도 NOT NULL */
    if (engProblem()) return show(engProblem());
    columns.filter((c) => c.pk).forEach((c) => { c.notNull = true; });
    const named = columns.filter((c) => c.name.trim());
    if (!named.length) return show("컬럼을 하나 이상 입력하세요.");
    const duplicated = ["name", "eng"].some((key) => {
      const values = named.map((c) => c[key].trim()).filter(Boolean);
      return new Set(values).size !== values.length;
    });
    if (duplicated) return show("컬럼의 논리명 또는 영문명이 중복됩니다.");
    /* 2026-11-29 01:23 새로 연결한 용어가 사용 불가면 등록하지 않음 */
    const blocked = named.filter((c) => c.registeredName !== c.name.trim() && terms[c.name.trim()]?.unusable).map((c) => `"${c.name.trim()}"`);
    if (action === "등록" && blocked.length) return show(`${blocked.join(", ")} 용어가 사용 불가 상태여서 등록할 수 없습니다. 다른 용어로 바꾸세요.`);
    /* 2026-11-28 23:45 등록 확인창 (임시저장은 제외) */
    if (action === "등록" && !confirm("테이블을 등록할까요?")) return;
    checkStandard(false);
    show("");
    const count = columns.filter((c) => c.name.trim() && !c.locked).length;
    alert(`[시안] ${action}합니다. 비표준 컬럼 ${count}개`);
    saved = snapshot();
  };

  const load = () => {
    const editing = $("#mode").value === "edit";
    $("#state").textContent = editing ? "등록 (수정)" : "신규";
    $("#tableName").value = editing ? "주문" : "";
    $("#tableEng").value = editing ? "TB_ORD" : "";
    $("#tableDef").value = editing ? "고객 주문 정보" : "";
    $("#tableName").disabled = editing;
    $("#tableEng").disabled = editing;
    /* 2026-12-09 신규는 조회한 시스템이 기본값(없으면 "선택"), 등록 테이블 수정은 편집 불가 */
    $("#system").value = editing ? "상생협업포털" : new URLSearchParams(location.search).get("system") || "";
    $("#system").disabled = editing;
    $("#remove").hidden = !editing;
    columns = editing
      ? [
        apply(newColumn({ name: "주문번호", pk: true, notNull: true }), terms.주문번호),
        apply(newColumn({ name: "주문일자", notNull: true }), terms.주문일자),
        newColumn({ name: "주문메모", eng: "ORD_MEMO", type: "VARCHAR(500)", issue: "용어문제" }),
      ]
      : [newColumn(), newColumn()];
    /* 2026-11-29 01:23 등록본에 있던 컬럼 표시 */
    if (editing) columns.forEach((c) => { c.registeredName = c.name; });
    show("");
    render();
    saved = snapshot();
  };

  document.addEventListener("popup-close", (event) => { if (changed()) event.preventDefault(); });
  /* 2026-11-29 09:04 엑셀 업로드로 이동할 때도 확인 */
  $("#toUpload").addEventListener("click", (event) => {
    if (changed() && !confirm("저장하지 않은 변경사항이 있습니다. 저장하지 않고 이동할까요?")) event.preventDefault();
  });
  $("#mode").addEventListener("change", load);
  $("#tableName").addEventListener("input", () => show(nameProblem()));
  $("#tableEng").addEventListener("input", () => show(engProblem()));
  $("#addColumn").addEventListener("click", () => { columns.push(newColumn()); render(); });
  $("#check").addEventListener("click", () => checkStandard(true));
  $("#keyword").addEventListener("input", renderSearch);
  $("#domainKeyword").addEventListener("input", renderDomains);
  $("#draft").addEventListener("click", () => save("임시저장"));
  $("#register").addEventListener("click", () => save("등록"));
  $("#remove").addEventListener("click", () => {
    if (confirm("테이블을 삭제할까요? 삭제 표시만 하고 이력은 보존합니다.")) alert("[시안] 삭제합니다.");
  });

  /* 2026-11-28 23:10 표준 신청 팝업: 영문명 조합, 도메인 형식, 도메인 함께 신청 */
  const words = { 주문: "ORD", 번호: "NO", 일자: "DT", 고객: "CUST", 명: "NM", 결재: "APRV", 상태: "STAT", 코드: "CD", 금액: "AMT", 반품: "RTN", 사유: "RSN" };
  const domainFormats = { 명_vc128: "VARCHAR(128)", 일자_dt: "DATE", 금액_n15: "NUMERIC(15)", 결재상태코드: "VARCHAR(1)", 번호_vc20: "VARCHAR(20)" };
  /* 2026-12-05 01:05 도메인그룹·분류 코드 개편 반영 */
  const domainClasses = {
    "번호": ["계좌번호", "지역식별번호", "사업자등록번호", "건물본번", "건물번호", "건물부번", "법인등록번호", "신용카드번호", "운전면허번호", "암호화번호", "전자납부번호", "팩스번호", "외국인등록번호", "ID", "아이핀번호", "본번", "번호", "구우편번호", "여권번호", "등록번호", "주민등록번호", "일련번호", "부번", "전화번호", "자동차등록번호", "차대번호", "우편번호"],
    "금액": ["금액", "비용", "요금", "가격"],
    "수량": ["면적", "수", "좌표", "경도", "위도", "순위", "순서", "값"],
    "율": ["율"],
    "날짜/시간": ["일자", "일", "일시", "시분", "시분초", "월", "시간", "년", "년월", "연월일", "연월일시분", "연월일시분초", "연도"],
    "명칭": ["주소", "상세주소", "명"],
    "내용": ["내용"],
    "여부": ["유무", "토글", "여부"],
    "코드": ["코드"],
  };

  const updateRequestName = () => {
    const parts = $("#reqName").value.trim().split(/\s+/).filter(Boolean);
    const missing = parts.some((p) => !words[p]);
    $("#reqEng").value = parts.map((p) => words[p] || "?").join("_");
    $("#reqMissing").hidden = !missing;
    /* 2026-11-29 00:43 마지막 단어는 분류어 */
    const notClass = !missing && parts.length > 0 && !["번호", "일자", "명", "코드", "금액"].includes(parts[parts.length - 1]);
    $("#reqNotClass").hidden = !notClass;
    $("#reqError").hidden = true;
    $("#reqSubmit").disabled = missing || notClass || !parts.length;
  };

  const updateDomain = () => {
    const withDomain = $("#withDomain").checked;
    $("#domainForm").hidden = !withDomain;
    $("#domainSelect").disabled = withDomain;
    $("#codeBox").hidden = $("#domainGroup").value !== "코드";
    $("#domainFormat").value = withDomain ? "" : domainFormats[$("#domainSelect").value] || "";
  };

  const updateClasses = () => {
    $("#domainClass").replaceChildren(...domainClasses[$("#domainGroup").value].map((name) => new Option(name)));
  };

  /* 2026-11-29 17:15 승인 대기 중복, 도메인 필수, 길이·정밀도, 코드값 중복 점검 */
  const requestProblem = () => {
    const name = $("#reqName").value.trim().replace(/\s+/g, "");
    if (terms[name]) return "이미 등록된 용어입니다.";
    if (["배송희망일자", "반품사유코드"].includes(name)) return "승인 대기 중인 같은 용어가 있습니다.";
    if (!$("#withDomain").checked) return $("#domainSelect").value ? "" : "도메인을 선택하거나 도메인 함께 신청을 선택하세요.";
    const type = $("#dataType").value;
    const length = $("#length").value.trim();
    const precision = $("#precision").value.trim();
    if (!["DATE", "TIMESTAMP"].includes(type) && !/^[1-9]\d*$/.test(length)) return "도메인의 길이를 입력하세요.";
    if (precision && (!/^\d+$/.test(precision) || Number(precision) > Number(length))) return "정밀도는 길이 이하의 숫자여야 합니다.";
    const codes = $("#domainGroup").value === "코드" ? [...$("#codeRows").rows].map((r) => r.cells[0].firstChild.value.trim()).filter(Boolean) : [];
    return new Set(codes).size === codes.length ? "" : "코드값이 중복됩니다.";
  };

  /* 2026-11-28 23:45 표준 신청·저장 확인창 */
  $("#reqSubmit").addEventListener("click", () => {
    const label = document.body.dataset.role === "USER" ? "신청" : "저장";
    const problem = requestProblem();
    $("#reqError").textContent = problem;
    $("#reqError").hidden = !problem;
    if (problem) return;
    /* 2026-11-28 23:46 신청이면 신청사유 필수 */
    const missing = label === "신청" && !$("#reqReason").value.trim();
    $("#reqReasonMissing").hidden = !missing;
    if (missing) return;
    if (!confirm(`표준을 ${label}할까요?`)) return;
    $("#requestDialog").close();
    alert("[시안] 용어를 처리합니다. 도메인을 함께 선택하면 묶어 처리합니다.");
  });
  $("#reqName").addEventListener("input", updateRequestName);
  $("#withDomain").addEventListener("change", updateDomain);
  $("#domainSelect").addEventListener("change", updateDomain);
  $("#domainGroup").addEventListener("change", () => { updateClasses(); updateDomain(); });
  $("#domainGroup").replaceChildren(...Object.keys(domainClasses).map((name) => new Option(name)));
  updateClasses();
  updateDomain();
  /* 2026-11-29 00:54 데이터타입에 필요 없는 길이·정밀도는 비활성화하고 값 삭제 */
  const updateType = () => {
    const type = $("#dataType").value;
    const unused = { "#length": ["DATE", "TIMESTAMP"].includes(type), "#precision": ["DATE", "TIMESTAMP", "VARCHAR", "CHAR"].includes(type) };
    Object.entries(unused).forEach(([selector, off]) => {
      if (off) $(selector).value = "";
      $(selector).disabled = off;
    });
  };
  $("#dataType").addEventListener("change", updateType);
  updateType();

  $("#addCode").addEventListener("click", () => {
    const row = $("#codeRows").insertRow();
    row.insertCell().append(document.createElement("input"));
    row.insertCell().append(document.createElement("input"));
    /* 2026-11-28 23:42 삭제 확인창 */
    row.insertCell().append(button("삭제", () => { if (confirm("이 유효값을 삭제할까요?")) row.remove(); }));
  });

  /* 2026-11-28 20:57 상세의 "수정" 버튼으로 오면 수정 상황으로 열기 */
  if (new URLSearchParams(location.search).get("mode") === "edit") $("#mode").value = "edit";
  load();
})();
