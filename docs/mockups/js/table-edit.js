(() => {
  const $ = (selector) => document.querySelector(selector);
  const terms = {
    주문번호: { eng: "ORD_NO", domain: "번호_vc20", type: "VARCHAR(20)" },
    주문일자: { eng: "ORD_DT", domain: "일자_dt", type: "DATE" },
    고객명: { eng: "CUST_NM", domain: "명_vc128", type: "VARCHAR(128)" },
    결재상태코드: { eng: "APRV_STAT_CD", domain: "결재상태코드", type: "VARCHAR(1)" },
    주문금액: { eng: "ORD_AMT", domain: "금액_n15", type: "NUMERIC(15)" },
  };
  const taken = {
    배송: "이미 등록된 테이블명입니다.",
    반품: "다른 사용자가 임시저장한 테이블명입니다. 작성자: 김모델, 마지막 저장: 2026-11-26",
  };
  let columns = [];
  let searchTarget = null;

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
      add(button("🔍", () => { searchTarget = column; $("#keyword").value = column.name; renderSearch(); $("#searchDialog").showModal(); }));
      add(input(column, "eng", column.locked));
      add(input(column, "domain", true));
      add(input(column, "type", column.locked));
      add(input(column, "pk", false, "checkbox"));
      add(input(column, "notNull", false, "checkbox"));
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
      const issues = [];
      if (column.eng && column.eng !== term.eng) issues.push("물리명문제");
      if (column.type && column.type !== term.type) issues.push("타입문제");
      if (!issues.length || (askOverwrite && confirm(`"${column.name}": 입력값이 표준과 다릅니다.\n영문명 ${term.eng}, 타입 ${term.type} 으로 덮어쓸까요?`))) apply(column, term);
      else Object.assign(column, { issue: issues.join(","), locked: false, domain: term.domain, eng: column.eng || term.eng, type: column.type || term.type });
    });
    render();
  };

  const renderSearch = () => {
    const keyword = $("#keyword").value.trim();
    $("#searchRows").replaceChildren();
    Object.entries(terms).filter(([name]) => name.includes(keyword)).forEach(([name, term]) => {
      const row = $("#searchRows").insertRow();
      [name, term.eng, term.domain, term.type].forEach((v) => row.insertCell().append(v));
      row.insertCell().append(button("선택", () => {
        apply(searchTarget, term);
        searchTarget.name = name;
        $("#searchDialog").close();
        render();
      }));
    });
    if (!$("#searchRows").rows.length) {
      const td = $("#searchRows").insertRow().insertCell();
      td.colSpan = 5;
      td.textContent = "검색 결과가 없습니다.";
    }
  };

  const nameProblem = () => {
    if ($("#tableName").disabled) return "";
    return taken[$("#tableName").value.trim()] || "";
  };

  const save = (action) => {
    if (!$("#tableName").value.trim() || !$("#tableEng").value.trim()) return show("테이블명과 영문 테이블명을 입력하세요.");
    if (nameProblem()) return show(nameProblem());
    const named = columns.filter((c) => c.name.trim());
    if (!named.length) return show("컬럼을 하나 이상 입력하세요.");
    const duplicated = ["name", "eng"].some((key) => {
      const values = named.map((c) => c[key].trim()).filter(Boolean);
      return new Set(values).size !== values.length;
    });
    if (duplicated) return show("컬럼의 논리명 또는 영문명이 중복됩니다.");
    /* 2026-11-28 23:45 등록 확인창 (임시저장은 제외) */
    if (action === "등록" && !confirm("테이블을 등록할까요?")) return;
    checkStandard(false);
    show("");
    const count = columns.filter((c) => c.name.trim() && !c.locked).length;
    alert(`[시안] ${action}합니다. 비표준 컬럼 ${count}개`);
  };

  const load = () => {
    const editing = $("#mode").value === "edit";
    $("#state").textContent = editing ? "등록 (수정)" : "신규";
    $("#tableName").value = editing ? "주문" : "";
    $("#tableEng").value = editing ? "TB_ORD" : "";
    $("#tableDef").value = editing ? "고객 주문 정보" : "";
    $("#tableName").disabled = editing;
    $("#tableEng").disabled = editing;
    $("#system").disabled = editing;
    $("#remove").hidden = !editing;
    columns = editing
      ? [
        apply(newColumn({ name: "주문번호", pk: true, notNull: true }), terms.주문번호),
        apply(newColumn({ name: "주문일자", notNull: true }), terms.주문일자),
        newColumn({ name: "주문메모", eng: "ORD_MEMO", type: "VARCHAR(500)", issue: "용어문제" }),
      ]
      : [newColumn(), newColumn()];
    show("");
    render();
  };

  $("#mode").addEventListener("change", load);
  $("#tableName").addEventListener("input", () => show(nameProblem()));
  $("#addColumn").addEventListener("click", () => { columns.push(newColumn()); render(); });
  $("#check").addEventListener("click", () => checkStandard(true));
  $("#keyword").addEventListener("input", renderSearch);
  $("#draft").addEventListener("click", () => save("임시저장"));
  $("#register").addEventListener("click", () => save("등록"));
  $("#remove").addEventListener("click", () => {
    if (confirm("테이블을 삭제할까요? 삭제 표시만 하고 이력은 보존합니다.")) alert("[시안] 삭제합니다.");
  });

  /* 2026-11-28 23:10 표준 신청 팝업: 영문명 조합, 도메인 형식, 도메인 함께 신청 */
  const words = { 주문: "ORD", 번호: "NO", 일자: "DT", 고객: "CUST", 명: "NM", 결재: "APRV", 상태: "STAT", 코드: "CD", 금액: "AMT", 반품: "RTN", 사유: "RSN" };
  const domainFormats = { 명_vc128: "VARCHAR(128)", 일자_dt: "DATE", 금액_n15: "NUMERIC(15)", 결재상태코드: "VARCHAR(1)" };
  const domainClasses = {
    "명칭/설명": ["내용", "명", "주소"],
    "코드": ["코드", "토글"],
    "번호/ID": ["ID", "등록번호", "번호", "일련번호", "전화번호", "지역식별번호"],
    "날짜/시간": ["년", "시간", "시분", "월", "일", "일시"],
    "금액/숫자": ["값", "금액", "수", "순서", "순위", "율"],
  };

  const updateRequestName = () => {
    const parts = $("#reqName").value.trim().split(/\s+/).filter(Boolean);
    const missing = parts.some((p) => !words[p]);
    $("#reqEng").value = parts.map((p) => words[p] || "?").join("_");
    $("#reqMissing").hidden = !missing;
    $("#reqSubmit").disabled = missing || !parts.length;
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

  /* 2026-11-28 23:45 표준 신청·저장 확인창 */
  $("#reqSubmit").addEventListener("click", () => {
    const label = document.body.dataset.role === "USER" ? "신청" : "저장";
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
