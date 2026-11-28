(() => {
  const $ = (selector) => document.querySelector(selector);
  const words = { 주문: "ORD", 번호: "NO", 일자: "DT", 고객: "CUST", 명: "NM", 결재: "APRV", 상태: "STAT", 코드: "CD", 금액: "AMT", 반품: "RTN", 사유: "RSN" };
  const terms = [
    { name: "주문번호", eng: "ORD_NO", domain: "번호_vc20", type: "VARCHAR(20)", state: "사용", usage: [["상생협업포털", "주문", "주문번호"], ["상생협업포털", "배송", "주문번호"]] },
    { name: "주문일자", eng: "ORD_DT", domain: "일자_dt", type: "DATE", state: "사용", usage: [["상생협업포털", "주문", "주문일자"]] },
    { name: "고객명", eng: "CUST_NM", domain: "명_vc128", type: "VARCHAR(128)", state: "사용", usage: [] },
    { name: "결재상태코드", eng: "APRV_STAT_CD", domain: "결재상태코드", type: "VARCHAR(1)", state: "사용", usage: [] },
    { name: "주문금액", eng: "ORD_AMT", domain: "금액_n15", type: "NUMERIC(15)", state: "사용 불가", usage: [] },
  ];
  const domainClasses = {
    "명칭/설명": ["내용", "명", "주소"],
    "코드": ["코드", "토글"],
    "번호/ID": ["ID", "등록번호", "번호", "일련번호", "전화번호", "지역식별번호"],
    "날짜/시간": ["년", "시간", "시분", "월", "일", "일시"],
    "금액/숫자": ["값", "금액", "수", "순서", "순위", "율"],
  };
  /* 2026-11-28 23:10 도메인의 데이터 형식 표시용 */
  const domainFormats = { 명_vc128: "VARCHAR(128)", 일자_dt: "DATE", 금액_n15: "NUMERIC(15)", 결재상태코드: "VARCHAR(1)", 번호_vc20: "VARCHAR(20)" };
  /* 2026-11-29 00:43 분류어 목록과 마지막 단어 점검 */
  const classWords = ["번호", "일자", "명", "코드", "금액"];
  const endsWithGeneral = (parts) => {
    const last = parts[parts.length - 1];
    return Boolean(words[last]) && !classWords.includes(last);
  };
  let uploadData = [];
  let current = null;
  /* 2026-11-28 21:02 목록 페이지 이동 */
  const pageSize = 3;
  let page = 1;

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

  const wordParts = () => $("#wordInput").value.trim().split(/\s+/).filter(Boolean);
  const composition = (parts) => parts.map((p) => `${p}(${words[p] || "미등록 단어"})`).join(" + ") || "-";
  const english = (parts) => parts.map((p) => words[p] || "?").join("_");

  const updateName = () => {
    const parts = wordParts();
    $("#termName").value = parts.join("");
    $("#termWords").textContent = composition(parts);
    $("#termEng").value = english(parts);
    /* 2026-11-29 00:43 입력 중 안내 */
    $("#notClass").hidden = !endsWithGeneral(parts);
    /* 2026-11-29 01:14 미등록 단어 안내 */
    $("#missingWord").hidden = parts.every((p) => words[p]);
  };

  const showCheck = (results) => {
    $("#checkLabel").hidden = !results.length;
    $("#checkResult").hidden = !results.length;
    $("#checkResult").replaceChildren(...results.map(([ok, text]) => {
      const line = document.createElement("div");
      line.append(badge(ok ? "정상" : "확인", ok ? "ok" : "warn"), ` ${text}`);
      return line;
    }));
  };

  const checkTerm = () => {
    const parts = wordParts();
    const domain = $("#domainSelect").value;
    showCheck([
      [parts.every((p) => words[p]), "구성 단어 등록·사용 가능"],
      [english(parts) === current.eng, "영문명이 단어 약어 조합과 일치"],
      [true, "금칙어 없음"],
      /* 2026-11-29 00:43 마지막 단어 점검 */
      [!endsWithGeneral(parts), "마지막 단어가 분류어"],
      [Boolean(domain), domain ? `도메인 ${domain} 사용 가능` : "도메인이 없음"],
    ]);
  };

  const updateClasses = () => {
    $("#domainClass").replaceChildren(...domainClasses[$("#domainGroup").value].map((name) => new Option(name)));
  };

  const updateDomain = () => {
    $("#domainForm").hidden = !$("#withDomain").checked;
    $("#domainSelect").disabled = $("#withDomain").checked;
    $("#codeBox").hidden = $("#domainGroup").value !== "코드";
    /* 2026-11-28 23:10 선택한 도메인의 데이터 형식 표시 */
    $("#domainFormat").value = $("#withDomain").checked ? "" : domainFormats[$("#domainSelect").value] || "";
  };

  const openTerm = (term) => {
    const locked = Boolean(term && term.usage.length);
    $("#termTitle").textContent = term ? "용어 상세·편집" : "용어 등록";
    $("#inUse").hidden = !locked;
    current = term;
    const parts = term ? term.eng.split("_").map((abbr) => Object.keys(words).find((w) => words[w] === abbr)) : [];
    $("#wordInput").value = parts.join(" ");
    $("#wordLabel").hidden = Boolean(term);
    $("#wordInput").hidden = Boolean(term);
    $("#checkTerm").hidden = !term;
    showCheck([]);
    /* 2026-11-28 23:37 상세에서만 표시. 연결 컬럼이 있으면 "사용 불가", 없으면 "폐기" */
    $("#retireTerm").hidden = !term;
    $("#retireTerm").textContent = term && term.usage.length ? "사용 불가" : "폐기";
    $("#retireTerm").disabled = Boolean(term && term.usage.length && term.state !== "사용");
    $("#termDef").value = "";
    /* 2026-11-28 23:46 신청사유 초기화 */
    $("#requestReason").value = "";
    $("#requestReasonMissing").hidden = true;
    $("#withDomain").checked = false;
    /* 2026-11-29 01:02 관리유형 기본값 공통 */
    document.querySelector('[name="codeType"][value="공통"]').checked = true;
    $("#codeRows").replaceChildren();
    updateName();
    if (term) {
      const select = $("#domainSelect");
      if (![...select.options].some((o) => o.value === term.domain)) select.add(new Option(term.domain));
      select.value = term.domain;
    } else {
      $("#domainSelect").value = "";
    }
    updateDomain();
    ["#termDef","#domainSelect", "#withDomain", "#requestReason", "#saveTerm"].forEach((s) => { $(s).disabled = locked; });
    $("#termDialog").showModal();
  };

  const render = () => {
    const name = $("#searchName").value.trim().toUpperCase();
    const domain = $("#searchDomain").value.trim();
    const state = $("#searchState").value;
    /* 2026-11-28 23:42 폐기한 용어는 목록에 표시하지 않음 */
    const found = terms.filter((t) => t.state !== "폐기" && (t.name.includes(name) || t.eng.includes(name)) && t.domain.includes(domain) && (!state || t.state === state));
    $("#count").textContent = `${found.length}건`;
    $("#termRows").replaceChildren();
    /* 2026-11-28 21:02 현재 페이지의 행만 표시 */
    const pages = Math.max(1, Math.ceil(found.length / pageSize));
    page = Math.min(page, pages);
    $("#pageInfo").textContent = `${page} / ${pages}`;
    $("#prevPage").disabled = page === 1;
    $("#nextPage").disabled = page === pages;
    found.slice((page - 1) * pageSize, page * pageSize).forEach((term) => {
      const row = $("#termRows").insertRow();
      const link = document.createElement("a");
      link.href = "#";
      link.textContent = term.name;
      link.addEventListener("click", (event) => { event.preventDefault(); openTerm(term); });
      cell(row, link);
      cell(row, term.eng);
      cell(row, term.domain);
      cell(row, term.type);
      cell(row, badge(term.state, term.state === "사용" ? "ok" : "bad"));
      cell(row, button(`${term.usage.length}건`, () => {
        $("#usageName").textContent = term.name;
        $("#usageRows").replaceChildren();
        term.usage.forEach((u) => {
          const usageRow = $("#usageRows").insertRow();
          u.forEach((v) => cell(usageRow, v));
        });
        if (!term.usage.length) cell($("#usageRows").insertRow(), "사용처가 없습니다.").colSpan = 3;
        $("#usageDialog").showModal();
      }));
    });
  };

  const checkRow = (item) => {
    if (!item.name) return "용어명이 없습니다";
    /* 2026-11-28 23:37 폐기한 용어는 중복 검사에서 제외 */
    if (terms.some((t) => t.name === item.name && t.state !== "폐기")) return "이미 등록된 용어";
    /* 2026-11-29 00:43 마지막 단어 점검 */
    if (!classWords.some((w) => item.name.endsWith(w))) return "마지막 단어가 분류어가 아닙니다";
    if (!item.domain) return "도메인이 없습니다";
    return "";
  };

  const renderUpload = () => {
    const errors = uploadData.filter((item) => item.error).length;
    $("#uploadSummary").textContent = `전체 ${uploadData.length}건, 오류 ${errors}건`;
    $("#saveUpload").disabled = errors > 0 || !uploadData.length;
    $("#uploadRows").replaceChildren();
    uploadData.filter((item) => !$("#errorOnly").checked || item.error).forEach((item) => {
      const row = $("#uploadRows").insertRow();
      cell(row, badge(item.error ? "오류" : "정상", item.error ? "bad" : "ok"));
      ["name", "domain"].forEach((key) => {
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

  /* 2026-11-28 21:02 조회하면 1페이지부터, 이전·다음 이동 */
  $("#search").addEventListener("click", () => { page = 1; render(); });
  $("#prevPage").addEventListener("click", () => { page -= 1; render(); });
  $("#nextPage").addEventListener("click", () => { page += 1; render(); });
  $("#newTerm").addEventListener("click", () => openTerm(null));
  $("#wordInput").addEventListener("input", updateName);
  $("#checkTerm").addEventListener("click", checkTerm);
  $("#withDomain").addEventListener("change", updateDomain);
  $("#domainSelect").addEventListener("change", updateDomain);
  $("#domainGroup").addEventListener("change", () => { updateClasses(); updateDomain(); });
  $("#domainGroup").replaceChildren(...Object.keys(domainClasses).map((name) => new Option(name)));
  updateClasses();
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
    cell(row, document.createElement("input"));
    cell(row, document.createElement("input"));
    /* 2026-11-28 23:42 삭제 확인창 */
    cell(row, button("삭제", () => { if (confirm("이 유효값을 삭제할까요?")) row.remove(); }));
  });
  /* 2026-11-28 23:42 사유를 입력받아 저장하면 상태 변경 */
  $("#retireTerm").addEventListener("click", () => {
    const action = $("#retireTerm").textContent;
    $("#reasonTitle").textContent = `용어 ${action}`;
    $("#reasonText").textContent = action === "폐기" ? `"${current.name}" 용어를 폐기할까요? 되돌릴 수 없습니다.` : `"${current.name}" 용어를 사용 불가로 바꿀까요? 연결된 컬럼에 권고가 남습니다.`;
    $("#reason").value = "";
    $("#reasonMissing").hidden = true;
    $("#reasonDialog").showModal();
  });
  $("#saveReason").addEventListener("click", () => {
    $("#reasonMissing").hidden = Boolean($("#reason").value.trim());
    if (!$("#reason").value.trim()) return;
    current.state = $("#retireTerm").textContent;
    $("#reasonDialog").close();
    $("#termDialog").close();
    render();
  });
  $("#saveTerm").addEventListener("click", () => {
    /* 2026-11-29 00:43 새 용어는 마지막 단어가 분류어여야 저장·신청 */
    if (!current && endsWithGeneral(wordParts())) return;
    /* 2026-11-29 01:14 미등록 단어가 있으면 저장·신청 불가 */
    if (!current && !wordParts().every((p) => words[p])) return;
    /* 2026-11-28 23:46 신청이면 신청사유 필수 */
    const missing = document.body.dataset.role === "USER" && !$("#requestReason").value.trim();
    $("#requestReasonMissing").hidden = !missing;
    if (missing) return;
    /* 2026-11-28 23:45 저장·신청 확인창 */
    if (!confirm(document.body.dataset.role === "USER" ? "신청할까요?" : "저장할까요?")) return;
    alert(document.body.dataset.role === "USER" ? "[시안] 승인 요청을 보냅니다." : "[시안] 바로 저장합니다.");
    $("#termDialog").close();
  });
  $("#checkUpload").addEventListener("click", () => {
    uploadData = [{ name: "반품사유코드", domain: "반품사유코드" }, { name: "주문번호", domain: "번호_vc20" }, { name: "반품일자", domain: "" }, { name: "주문반품", domain: "번호_vc20" }];
    $("#uploadResult").hidden = false;
    check();
  });
  $("#recheck").addEventListener("click", check);
  $("#errorOnly").addEventListener("change", renderUpload);
  $("#saveUpload").addEventListener("click", () => {
    /* 2026-11-28 23:48 신청이면 신청사유 필수 */
    const missing = document.body.dataset.role === "USER" && !$("#uploadReason").value.trim();
    $("#uploadReasonMissing").hidden = !missing;
    if (missing) return;
    /* 2026-11-28 23:45 저장·신청 확인창 */
    if (!confirm(`${uploadData.length}건을 ${document.body.dataset.role === "USER" ? "신청" : "저장"}할까요?`)) return;
    alert(`[시안] ${uploadData.length}건을 ${document.body.dataset.role === "USER" ? "신청" : "저장"}합니다.`);
    $("#uploadDialog").close();
  });

  render();
})();
