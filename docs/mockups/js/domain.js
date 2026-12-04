/* 2026-11-29 00:03 도메인 목록·상세 시안 추가 */
(() => {
  const $ = (selector) => document.querySelector(selector);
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
  const domain = (name, group, cls, type, extra = {}) => ({ name, group, cls, type, length: "", precision: "", store: "", expr: "", unit: "", allowed: "", def: "", codeType: "공통", codes: [], state: "사용", ...extra });
  const domains = [
    domain("번호_vc20", "번호", "번호", "VARCHAR", { length: "20" }),
    domain("일자_dt", "날짜/시간", "일자", "DATE"),
    domain("명_vc128", "명칭", "명", "VARCHAR", { length: "128" }),
    domain("금액_n15", "금액", "금액", "NUMERIC", { length: "15" }),
    domain("결재상태코드", "코드", "코드", "VARCHAR", { length: "1", codes: [{ code: "1", name: "대기", use: true }, { code: "2", name: "승인", use: true }, { code: "3", name: "반려", use: true }] }),
    domain("율_n5_2", "율", "율", "NUMERIC", { length: "5", precision: "2" }),
  ];
  const terms = [
    { name: "주문번호", eng: "ORD_NO", domain: "번호_vc20", state: "사용" },
    { name: "주문일자", eng: "ORD_DT", domain: "일자_dt", state: "사용" },
    { name: "고객명", eng: "CUST_NM", domain: "명_vc128", state: "사용" },
    { name: "결재상태코드", eng: "APRV_STAT_CD", domain: "결재상태코드", state: "사용" },
    { name: "주문금액", eng: "ORD_AMT", domain: "금액_n15", state: "사용 불가" },
  ];
  /* 2026-11-29 20:09 도메인을 쓰는 컬럼도 사용처에 포함 (예시: 한글명, 영문명, 도메인) */
  const columns = [
    { name: "주문번호", eng: "ORD_NO", domain: "번호_vc20" },
    { name: "주문일자", eng: "ORD_DT", domain: "일자_dt" },
    { name: "고객명", eng: "CUST_NM", domain: "명_vc128" },
    { name: "주문금액", eng: "ORD_AMT", domain: "금액_n15" },
    { name: "임시처리금액", eng: "TMP_PROC_AMT", domain: "금액_n15" },
  ];
  /* 2026-11-29 17:35 페이지당 건수 선택 */
  const pageSize = () => Number($("#pageSize").value);
  let page = 1;
  let current = null;
  let uploadData = [];

  const cell = (row, content) => {
    const td = row.insertCell();
    td.append(content);
    return td;
  };
  const button = (text, onClick) => {
    const el = document.createElement("button");
    el.textContent = text;
    el.addEventListener("click", onClick);
    return el;
  };
  const badge = (text, kind) => {
    const el = document.createElement("span");
    el.className = `badge ${kind}`;
    el.textContent = text;
    return el;
  };
  const isUser = () => document.body.dataset.role === "USER";
  const saveLabel = () => (isUser() ? "신청" : "저장");
  const format = (type, length, precision) => (length ? `${type}(${length}${precision ? `,${precision}` : ""})` : type);
  // 폐기한 용어는 사용처에서 제외한다(R-S-19)
  const usageOf = (item) => [
    ...terms.filter((t) => t.state !== "폐기" && t.domain === item.name).map((t) => ({ kind: "용어", name: t.name, eng: t.eng })),
    ...columns.filter((c) => c.domain === item.name).map((c) => ({ kind: "컬럼", name: c.name, eng: c.eng })),
  ];

  /* 2026-11-29 17:15 승인 대기 중복 예시, 길이 필수·정밀도 ≤ 길이, 코드값 중복 점검 */
  const pendingDomains = ["반품사유코드"];
  const sizeProblem = (type, length, precision) => {
    if (!["DATE", "TIMESTAMP"].includes(type) && !/^[1-9]\d*$/.test(length)) return "길이를 입력하세요";
    if (precision && (!/^\d+$/.test(precision) || Number(precision) > Number(length))) return "정밀도는 길이 이하의 숫자여야 합니다";
    return "";
  };
  const duplicatedCode = () => {
    const codes = $("#domainGroup").value === "코드" ? [...$("#codeRows").rows].map((r) => r.cells[0].firstChild.value.trim()).filter(Boolean) : [];
    return new Set(codes).size !== codes.length;
  };

  const fillClasses = (select, group, withAll) => {
    const names = domainClasses[group] || [];
    select.replaceChildren(...(withAll ? [new Option("전체", "")] : []), ...names.map((name) => new Option(name)));
  };

  const showUsage = (item) => {
    const usage = usageOf(item);
    $("#usageName").textContent = item.name;
    $("#usageRows").replaceChildren();
    usage.forEach((u) => {
      const row = $("#usageRows").insertRow();
      [u.kind, u.name, u.eng].forEach((v) => cell(row, v));
    });
    if (!usage.length) cell($("#usageRows").insertRow(), "사용처가 없습니다.").colSpan = 3;
    $("#usageDialog").showModal();
  };

  const showMessage = (text) => {
    $("#formMessage").textContent = text;
    $("#formMessage").hidden = !text;
  };

  const updateForm = () => {
    /* 2026-11-29 00:52 데이터타입에 필요 없는 길이·정밀도는 비활성화하고 값 삭제 */
    const type = $("#dataType").value;
    const locked = Boolean(current && usageOf(current).length);
    const unused = { "#length": ["DATE", "TIMESTAMP"].includes(type), "#precision": ["DATE", "TIMESTAMP", "VARCHAR", "CHAR"].includes(type) };
    Object.entries(unused).forEach(([selector, off]) => {
      if (off) $(selector).value = "";
      $(selector).disabled = off || locked;
    });
    $("#codeBox").hidden = $("#domainGroup").value !== "코드";
    $("#domainFormat").value = format($("#dataType").value, $("#length").value.trim(), $("#precision").value.trim());
  };

  // 등록된 코드값은 수정·삭제하지 않는다(R-S-10)
  const addCodeRow = (value) => {
    const row = $("#codeRows").insertRow();
    const code = document.createElement("input");
    const name = document.createElement("input");
    const use = document.createElement("input");
    use.type = "checkbox";
    code.value = value ? value.code : "";
    code.readOnly = Boolean(value);
    name.value = value ? value.name : "";
    use.checked = value ? value.use : true;
    [code, name, use].forEach((el) => cell(row, el));
    cell(row, value ? "" : button("삭제", () => { if (confirm("이 유효값을 삭제할까요?")) row.remove(); }));
  };

  const openDomain = (item) => {
    const usage = item ? usageOf(item) : [];
    const locked = Boolean(usage.length);
    current = item;
    $("#domainTitle").textContent = item ? "도메인 상세·편집" : "도메인 등록";
    $("#inUse").hidden = !locked;
    $("#domainName").value = item ? item.name : "";
    $("#domainName").readOnly = Boolean(item);
    $("#domainGroup").value = item ? item.group : Object.keys(domainClasses)[0];
    fillClasses($("#domainClass"), $("#domainGroup").value, false);
    if (item) $("#domainClass").value = item.cls;
    $("#dataType").value = item ? item.type : "VARCHAR";
    /* 2026-12-05 01:05 저장 형식·표현 형식·단위·허용값 */
    [["#length", "length"], ["#precision", "precision"], ["#storeFormat", "store"], ["#exprFormat", "expr"], ["#domainUnit", "unit"], ["#allowedValue", "allowed"], ["#domainDef", "def"]]
      .forEach(([selector, key]) => { $(selector).value = item ? item[key] : ""; });
    $("#requestReason").value = "";
    /* 2026-11-29 01:02 관리유형 radio, 기본값 공통 */
    document.querySelectorAll('[name="codeType"]').forEach((radio) => {
      radio.checked = radio.value === (item ? item.codeType : "공통");
      radio.disabled = locked;
    });
    /* 2026-12-05 01:05 사용 중에도 형식·단위·허용값·정의는 변경 */
    ["#domainGroup", "#domainClass", "#dataType", "#length", "#precision"]
      .forEach((s) => { $(s).disabled = locked; });
    $("#codeRows").replaceChildren();
    (item ? item.codes : []).forEach(addCodeRow);
    $("#codeHint").textContent = item ? "추가와 코드명·사용여부 변경은 신청 없이 바로 반영합니다. 코드값은 수정·삭제하지 않습니다." : "없어도 진행할 수 있습니다.";
    /* 2026-11-29 01:14 사용 중인 코드 도메인은 유효값만 바로 저장 */
    const codeOnly = locked && item.group === "코드";
    $("#saveDomain").disabled = false;
    $("#saveDomain").textContent = codeOnly ? "저장" : saveLabel();
    /* 2026-11-29 00:12 사용처가 없는 도메인만 폐기 */
    $("#retireDomain").hidden = !item || locked;
    showMessage("");
    updateForm();
    $("#domainDialog").showModal();
  };

  const render = () => {
    const name = $("#searchName").value.trim();
    const group = $("#searchGroup").value;
    const cls = $("#searchClass").value;
    /* 2026-11-29 00:12 단어·도메인 "사용 불가" 제거, 미사용일 때만 폐기 */
    const found = domains.filter((d) => d.state !== "폐기" && d.name.includes(name) && (!group || d.group === group) && (!cls || d.cls === cls));
    $("#count").textContent = `${found.length}건`;
    $("#domainRows").replaceChildren();
    const pages = Math.max(1, Math.ceil(found.length / pageSize()));
    page = Math.min(page, pages);
    $("#pageInfo").textContent = `${page} / ${pages}`;
    $("#prevPage").disabled = page === 1;
    $("#nextPage").disabled = page === pages;
    found.slice((page - 1) * pageSize(), page * pageSize()).forEach((item) => {
      const row = $("#domainRows").insertRow();
      const link = document.createElement("a");
      link.href = "#";
      link.textContent = item.name;
      link.addEventListener("click", (event) => { event.preventDefault(); openDomain(item); });
      [link, item.group, item.cls, format(item.type, item.length, item.precision)].forEach((v) => cell(row, v));
      cell(row, button(`${usageOf(item).length}건`, () => showUsage(item)));
    });
    if (!found.length) cell($("#domainRows").insertRow(), "조회 결과가 없습니다.").colSpan = 5;
  };

  const isDuplicate = (name) => domains.some((d) => d.name === name && d.state !== "폐기");

  const checkRow = (item) => {
    if (!item.name) return "도메인명이 없습니다";
    /* 2026-11-29 17:15 파일 안의 뒤 행은 중복, 승인 대기 중복 */
    if (uploadData.slice(0, uploadData.indexOf(item)).some((x) => x.name === item.name)) return "중복";
    if (isDuplicate(item.name)) return "이미 등록된 도메인";
    if (pendingDomains.includes(item.name)) return "승인 대기 중인 도메인";
    if (!domainClasses[item.group]) return "목록에 없는 도메인그룹";
    if (!domainClasses[item.group].includes(item.cls)) return "그룹에 없는 도메인분류";
    if (!item.type) return "데이터타입이 없습니다";
    return sizeProblem(item.type, item.length, item.precision);
  };

  const renderUpload = () => {
    const errors = uploadData.filter((item) => item.error).length;
    $("#uploadSummary").textContent = `전체 ${uploadData.length}건, 오류 ${errors}건`;
    $("#downloadErrors").disabled = !errors;
    $("#saveUpload").disabled = errors > 0 || !uploadData.length;
    $("#uploadRows").replaceChildren();
    uploadData.filter((item) => !$("#errorOnly").checked || item.error).forEach((item) => {
      const row = $("#uploadRows").insertRow();
      cell(row, badge(item.error ? "오류" : "정상", item.error ? "bad" : "ok"));
      ["name", "group", "cls", "type", "length", "precision", "def"].forEach((key) => {
        const input = document.createElement("input");
        input.value = item[key];
        input.addEventListener("input", () => { item[key] = input.value.trim(); $("#saveUpload").disabled = true; });
        cell(row, input);
      });
      cell(row, item.error);
      cell(row, button("제외", () => { uploadData = uploadData.filter((x) => x !== item); renderUpload(); }));
    });
  };

  const check = () => {
    uploadData.forEach((item) => { item.error = checkRow(item); });
    renderUpload();
  };

  $("#searchGroup").replaceChildren(new Option("전체", ""), ...Object.keys(domainClasses).map((name) => new Option(name)));
  fillClasses($("#searchClass"), "", true);
  $("#searchGroup").addEventListener("change", () => fillClasses($("#searchClass"), $("#searchGroup").value, true));
  $("#domainGroup").replaceChildren(...Object.keys(domainClasses).map((name) => new Option(name)));
  $("#domainGroup").addEventListener("change", () => { fillClasses($("#domainClass"), $("#domainGroup").value, false); updateForm(); });
  ["#dataType", "#length", "#precision"].forEach((s) => { $(s).addEventListener("input", updateForm); });

  $("#search").addEventListener("click", () => { page = 1; render(); });
  $("#pageSize").addEventListener("change", () => { page = 1; render(); });
  $("#prevPage").addEventListener("click", () => { page -= 1; render(); });
  $("#nextPage").addEventListener("click", () => { page += 1; render(); });
  $("#newDomain").addEventListener("click", () => openDomain(null));
  $("#addCode").addEventListener("click", () => addCodeRow(null));

  $("#saveDomain").addEventListener("click", () => {
    /* 2026-11-29 17:15 코드값 중복 방지 */
    if (duplicatedCode()) return showMessage("코드값이 중복됩니다.");
    /* 2026-11-29 01:14 유효값은 승인 없이 바로 반영 */
    if (current && usageOf(current).length && current.group === "코드") {
      if (!confirm("저장할까요? 유효값은 승인 없이 바로 반영합니다.")) return;
      alert("[시안] 유효값을 바로 반영하고 변경 이력을 남깁니다.");
      $("#domainDialog").close();
      return;
    }
    const name = $("#domainName").value.trim();
    if (!name) return showMessage("도메인명을 입력하세요.");
    if (!current && isDuplicate(name)) return showMessage("이미 등록된 도메인입니다.");
    /* 2026-11-29 17:15 승인 대기 중복, 길이 필수·정밀도 점검 */
    if (!current && pendingDomains.includes(name)) return showMessage("승인 대기 중인 같은 도메인이 있습니다.");
    const problem = sizeProblem($("#dataType").value, $("#length").value.trim(), $("#precision").value.trim());
    if (problem) return showMessage(`${problem}.`);
    if (isUser() && !$("#requestReason").value.trim()) return showMessage("신청사유를 입력하세요.");
    showMessage("");
    const codeNotice = isUser() && current && current.group === "코드" ? " 유효값 변경은 승인 없이 바로 반영합니다." : "";
    if (!confirm(`${saveLabel()}할까요?${codeNotice}`)) return;
    alert(isUser() ? "[시안] 승인 요청을 보냅니다." : "[시안] 바로 저장합니다.");
    $("#domainDialog").close();
  });

  $("#retireDomain").addEventListener("click", () => {
    $("#reasonTitle").textContent = "도메인 폐기";
    $("#reasonText").textContent = `"${current.name}" 도메인을 폐기할까요? 되돌릴 수 없습니다.`;
    $("#reason").value = "";
    $("#reasonMissing").hidden = true;
    $("#reasonDialog").showModal();
  });
  $("#saveReason").addEventListener("click", () => {
    $("#reasonMissing").hidden = Boolean($("#reason").value.trim());
    if (!$("#reason").value.trim()) return;
    current.state = "폐기";
    $("#reasonDialog").close();
    $("#domainDialog").close();
    render();
  });

  $("#checkUpload").addEventListener("click", () => {
    /* 2026-11-29 18:34 정의 입력 */
    uploadData = [
      { name: "수량_n10", group: "수량", cls: "수", type: "NUMERIC", length: "10", precision: "", def: "수량을 나타내는 값" },
      { name: "일자_dt", group: "날짜/시간", cls: "일자", type: "DATE", length: "", precision: "", def: "" },
      { name: "비고_vc400", group: "내용", cls: "비고", type: "VARCHAR", length: "400", precision: "", def: "" },
      { name: "주소_vc200", group: "명칭", cls: "주소", type: "VARCHAR", length: "", precision: "", def: "" },
      { name: "수량_n10", group: "수량", cls: "수", type: "NUMERIC", length: "10", precision: "", def: "" },
    ];
    $("#uploadResult").hidden = false;
    check();
  });
  $("#recheck").addEventListener("click", check);
  /* 2026-11-29 18:34 점검 결과의 오류 행만 엑셀로 내려받기 */
  $("#downloadErrors").addEventListener("click", () => alert(`[시안] 오류 ${uploadData.filter((item) => item.error).length}건의 목록을 엑셀로 내려받습니다.`));
  $("#errorOnly").addEventListener("change", renderUpload);
  $("#saveUpload").addEventListener("click", () => {
    const missing = isUser() && !$("#uploadReason").value.trim();
    $("#uploadReasonMissing").hidden = !missing;
    if (missing) return;
    if (!confirm(`${uploadData.length}건을 ${saveLabel()}할까요?`)) return;
    alert(`[시안] ${uploadData.length}건을 ${saveLabel()}합니다.`);
    $("#uploadDialog").close();
  });

  render();
  /* 2026-11-29 17:15 반려된 신청의 재신청은 등록 팝업을 사용 */
  const retry = new URLSearchParams(location.search);
  if (retry.get("retry")) {
    openDomain(null);
    $("#domainName").value = retry.get("retry");
    /* 2026-11-29 18:07 재신청에 신청사유도 채움 */
    $("#requestReason").value = retry.get("reason") || "";
  }
})();
