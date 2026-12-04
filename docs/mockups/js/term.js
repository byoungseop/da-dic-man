/* 2026-11-29 12:34 사용처의 임시저장 행에 (수정)·(신규) 표시 예시 */
(() => {
  const $ = (selector) => document.querySelector(selector);
  const words = { 주문: "ORD", 번호: "NO", 일자: "DT", 고객: "CUST", 명: "NM", 결재: "APRV", 상태: "STAT", 코드: "CD", 금액: "AMT", 반품: "RTN", 사유: "RSN" };
  const terms = [
    { name: "주문번호", eng: "ORD_NO", domain: "번호_vc20", type: "VARCHAR(20)", state: "사용", usage: [["상생협업포털", "주문", "주문번호"], ["상생협업포털", "배송", "주문번호"], ["상생협업포털", "반품요청(신규)", "주문번호"]] },
    { name: "주문일자", eng: "ORD_DT", domain: "일자_dt", type: "DATE", state: "사용", usage: [["상생협업포털", "주문", "주문일자"], ["상생협업포털", "배송(수정)", "주문일자"]] },
    { name: "고객명", eng: "CUST_NM", domain: "명_vc128", type: "VARCHAR(128)", state: "사용", usage: [] },
    { name: "결재상태코드", eng: "APRV_STAT_CD", domain: "결재상태코드", type: "VARCHAR(1)", state: "사용", usage: [] },
    { name: "주문금액", eng: "ORD_AMT", domain: "금액_n15", type: "NUMERIC(15)", state: "사용 불가", usage: [] },
  ];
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
  /* 2026-11-28 23:10 도메인의 데이터 형식 표시용 */
  const domainFormats = { 명_vc128: "VARCHAR(128)", 일자_dt: "DATE", 금액_n15: "NUMERIC(15)", 결재상태코드: "VARCHAR(1)", 번호_vc20: "VARCHAR(20)" };
  /* 2026-11-29 00:43 분류어 목록과 마지막 단어 점검 */
  const classWords = ["번호", "일자", "명", "코드", "금액"];
  /* 2026-11-29 17:15 일반여부 삭제에 따른 이름 정리, 승인 대기 중복 예시, 길이·코드 점검 */
  const pendingTerms = ["배송희망일자", "반품사유코드"];
  const domainProblem = () => {
    const type = $("#dataType").value;
    const length = $("#length").value.trim();
    const precision = $("#precision").value.trim();
    if (!["DATE", "TIMESTAMP"].includes(type) && !/^[1-9]\d*$/.test(length)) return "도메인의 길이를 입력하세요.";
    if (precision && (!/^\d+$/.test(precision) || Number(precision) > Number(length))) return "정밀도는 길이 이하의 숫자여야 합니다.";
    const codes = $("#domainGroup").value === "코드" ? [...$("#codeRows").rows].map((r) => r.cells[0].firstChild.value.trim()).filter(Boolean) : [];
    return new Set(codes).size === codes.length ? "" : "코드값이 중복됩니다.";
  };
  const showTermMessage = (text) => {
    $("#termMessage").textContent = text;
    $("#termMessage").hidden = !text;
  };
  const notClassEnd = (parts) => {
    const last = parts[parts.length - 1];
    return Boolean(words[last]) && !classWords.includes(last);
  };
  let uploadData = [];
  let current = null;
  /* 2026-11-28 21:02 목록 페이지 이동 */
  /* 2026-11-29 17:35 페이지당 건수 선택 */
  const pageSize = () => Number($("#pageSize").value);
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
    $("#notClass").hidden = !notClassEnd(parts);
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
      [!notClassEnd(parts), "마지막 단어가 분류어"],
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
    /* 2026-11-29 17:15 사용 중인 용어도 정의는 수정 가능 */
    ["#domainSelect", "#withDomain"].forEach((s) => { $(s).disabled = locked; });
    ["#termDef", "#requestReason", "#saveTerm"].forEach((s) => { $(s).disabled = false; });
    showTermMessage("");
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
    const pages = Math.max(1, Math.ceil(found.length / pageSize()));
    page = Math.min(page, pages);
    $("#pageInfo").textContent = `${page} / ${pages}`;
    $("#prevPage").disabled = page === 1;
    $("#nextPage").disabled = page === pages;
    found.slice((page - 1) * pageSize(), page * pageSize()).forEach((term) => {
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

  /* 2026-11-29 18:39 단어분리로 용어명·영문명을 만들고 구성 단어를 점검 */
  const checkRow = (item) => {
    const parts = item.split.split(/\s+/).filter(Boolean);
    item.name = parts.join("");
    item.eng = parts.length ? english(parts) : "";
    if (!parts.length) return "단어분리가 없습니다";
    const missing = parts.filter((p) => !words[p]);
    if (missing.length) return `등록되지 않은 단어: ${missing.join(", ")}`;
    /* 2026-11-29 17:15 파일 안의 뒤 행은 중복, 승인 대기 중복 */
    if (uploadData.slice(0, uploadData.indexOf(item)).some((x) => x.name === item.name)) return "중복";
    if (pendingTerms.includes(item.name)) return "승인 대기 중인 용어";
    /* 2026-11-28 23:37 폐기한 용어는 중복 검사에서 제외 */
    if (terms.some((t) => t.name === item.name && t.state !== "폐기")) return "이미 등록된 용어";
    /* 2026-11-29 00:43 마지막 단어 점검 */
    if (notClassEnd(parts)) return "마지막 단어가 분류어가 아닙니다";
    if (!item.domain) return "도메인이 없습니다";
    return "";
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
      ["split", "name", "eng", "domain", "def"].forEach((key) => {
        if (key === "name" || key === "eng") {
          cell(row, item[key]);
          return;
        }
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
  $("#pageSize").addEventListener("change", () => { page = 1; render(); });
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
    if (!current && notClassEnd(wordParts())) return;
    /* 2026-11-29 01:14 미등록 단어가 있으면 저장·신청 불가 */
    if (!current && !wordParts().every((p) => words[p])) return;
    /* 2026-11-29 17:15 용어명·도메인 필수, 중복과 도메인 길이·코드 점검. 사용 중이면 정의만 변경 */
    const name = $("#termName").value.trim();
    if (!current && !name) return showTermMessage("단어를 입력하세요.");
    if (!current && terms.some((t) => t.name === name && t.state !== "폐기")) return showTermMessage("이미 등록된 용어입니다.");
    if (!current && pendingTerms.includes(name)) return showTermMessage("승인 대기 중인 같은 용어가 있습니다.");
    if (!(current && current.usage.length)) {
      if (!$("#withDomain").checked && !$("#domainSelect").value) return showTermMessage("도메인을 선택하거나 도메인 함께 신청을 선택하세요.");
      if ($("#withDomain").checked && domainProblem()) return showTermMessage(domainProblem());
    }
    showTermMessage("");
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
    /* 2026-11-29 18:34 정의 입력 */
    /* 2026-11-29 18:39 단어분리 입력 */
    uploadData = [{ split: "반품 사유 코드", domain: "반품사유코드", def: "반품 사유를 나타내는 코드" }, { split: "주문 번호", domain: "번호_vc20", def: "" }, { split: "반품 일자", domain: "", def: "" }, { split: "주문 반품", domain: "번호_vc20", def: "" }, { split: "반품 일자", domain: "일자_dt", def: "" }, { split: "반품 메모", domain: "명_vc128", def: "" }];
    $("#uploadResult").hidden = false;
    check();
  });
  $("#recheck").addEventListener("click", check);
  /* 2026-11-29 18:34 점검 결과의 오류 행만 엑셀로 내려받기 */
  $("#downloadErrors").addEventListener("click", () => alert(`[시안] 오류 ${uploadData.filter((item) => item.error).length}건의 목록을 엑셀로 내려받습니다.`));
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
  /* 2026-11-29 17:15 반려된 신청의 재신청은 등록 팝업을 사용 */
  const retry = new URLSearchParams(location.search);
  if (retry.get("retry")) {
    openTerm(null);
    $("#wordInput").value = retry.get("retry");
    $("#domainSelect").value = retry.get("domain") || "";
    $("#requestReason").value = retry.get("reason") || "";
    updateName();
    updateDomain();
  }
})();
