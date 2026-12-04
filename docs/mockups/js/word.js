/* 2026-11-29 00:03 단어 목록·상세 시안 추가 */
(() => {
  /* 2026-11-29 17:58 엑셀 열 이름에 맞춰 분류어여부로 변경 */
  const $ = (selector) => document.querySelector(selector);
  /* 2026-11-29 17:15 일반여부 삭제, 분류어여부(Y/N)만 관리 */
  const word = (name, abbr, full, extra = {}) => ({ name, abbr, full, def: "", banned: "", priority: 1, state: "사용", classword: ["번호", "일자", "명", "코드", "금액"].includes(name), ...extra });
  const classText = (w) => (w.classword ? "Y" : "N");
  /* 2026-12-05 01:05 분류어의 도메인 분류 */
  const domainClassNames = ["계좌번호", "지역식별번호", "사업자등록번호", "건물본번", "건물번호", "건물부번", "법인등록번호", "신용카드번호", "운전면허번호", "암호화번호", "전자납부번호", "팩스번호", "외국인등록번호", "ID", "아이핀번호", "본번", "번호", "구우편번호", "여권번호", "등록번호", "주민등록번호", "일련번호", "부번", "전화번호", "자동차등록번호", "차대번호", "우편번호", "금액", "비용", "요금", "가격", "면적", "수", "좌표", "경도", "위도", "순위", "순서", "값", "율", "일자", "일", "일시", "시분", "시분초", "월", "시간", "년", "년월", "연월일", "연월일시분", "연월일시분초", "연도", "주소", "상세주소", "명", "내용", "유무", "토글", "여부", "코드"];
  const clsOf = (w) => (w.classword ? w.cls || w.name : "");
  const toggleClass = () => {
    if (!$("#kindClass").checked) $("#wordClass").value = "";
    $("#wordClass").disabled = !$("#kindClass").checked;
  };
  /* 2026-11-29 17:15 승인 대기 중인 단어와 중복 차단(예시) */
  const pendingWords = ["수령"];
  const words = [
    word("주문", "ORD", "Order"),
    word("번호", "NO", "Number"),
    word("일자", "DT", "Date"),
    word("고객", "CUST", "Customer", { banned: "손님" }),
    word("명", "NM", "Name"),
    word("결재", "APRV", "Approval"),
    word("상태", "STAT", "Status"),
    word("코드", "CD", "Code"),
    word("금액", "AMT", "Amount"),
    word("대금", "AMT", "Amount", { priority: 2 }),
    word("반품", "RTN", "Return"),
    word("사유", "RSN", "Reason"),
  ];
  const terms = [
    { name: "주문번호", eng: "ORD_NO", words: ["주문", "번호"], state: "사용" },
    { name: "주문일자", eng: "ORD_DT", words: ["주문", "일자"], state: "사용" },
    { name: "고객명", eng: "CUST_NM", words: ["고객", "명"], state: "사용" },
    { name: "결재상태코드", eng: "APRV_STAT_CD", words: ["결재", "상태", "코드"], state: "사용" },
    { name: "주문금액", eng: "ORD_AMT", words: ["주문", "금액"], state: "사용 불가" },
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
  const stateBadge = (state) => badge(state, state === "사용" ? "ok" : "bad");
  const isUser = () => document.body.dataset.role === "USER";
  const saveLabel = () => (isUser() ? "신청" : "저장");
  // 폐기한 용어는 사용처에서 제외한다(R-S-19)
  const usageOf = (item) => terms.filter((t) => t.state !== "폐기" && t.words.includes(item.name));

  const showUsage = (item) => {
    const usage = usageOf(item);
    $("#usageName").textContent = item.name;
    $("#usageRows").replaceChildren();
    usage.forEach((t) => {
      const row = $("#usageRows").insertRow();
      [t.name, t.eng, stateBadge(t.state)].forEach((v) => cell(row, v));
    });
    if (!usage.length) cell($("#usageRows").insertRow(), "사용처가 없습니다.").colSpan = 3;
    $("#usageDialog").showModal();
  };

  const renderSynonyms = () => {
    const abbr = $("#wordAbbr").value.trim().toUpperCase();
    const found = words.filter((w) => w.state !== "폐기" && abbr && w.abbr === abbr).sort((a, b) => a.priority - b.priority);
    $("#synonymRows").replaceChildren();
    found.forEach((w) => {
      const row = $("#synonymRows").insertRow();
      const input = document.createElement("input");
      input.type = "number";
      input.min = "1";
      input.value = w.priority;
      /* 2026-11-29 00:11 우선순위는 사용 중이어도 APPROVER가 변경 */
      input.disabled = isUser();
      input.dataset.name = w.name;
      cell(row, w.name);
      cell(row, w.full);
      cell(row, input);
    });
    if (!found.length) cell($("#synonymRows").insertRow(), "이음동의어가 없습니다.").colSpan = 3;
  };

  const showMessage = (text) => {
    $("#formMessage").textContent = text;
    $("#formMessage").hidden = !text;
  };

  const openWord = (item) => {
    const usage = item ? usageOf(item) : [];
    const locked = Boolean(usage.length);
    current = item;
    $("#wordTitle").textContent = item ? "단어 상세·편집" : "단어 등록";
    $("#inUse").hidden = !locked;
    $("#wordName").value = item ? item.name : "";
    $("#wordName").readOnly = Boolean(item);
    $("#wordAbbr").value = item ? item.abbr : "";
    $("#wordFull").value = item ? item.full : "";
    $("#wordDef").value = item ? item.def : "";
    $("#wordBanned").value = item ? item.banned : "";
    $("#requestReason").value = "";
    /* 2026-11-29 17:15 분류어여부 기본값 N. 사용 중이어도 APPROVER는 변경 */
    $("#kindClass").checked = item ? item.classword : false;
    $("#kindClass").disabled = locked && isUser();
    $("#wordClass").value = item ? clsOf(item) : "";
    toggleClass();
    /* 2026-11-29 00:56 사용 중이면 한글명·영문약어만 잠금 */
    $("#wordAbbr").disabled = locked;
    /* 2026-11-29 00:12 사용처가 없는 단어만 폐기 */
    $("#retireWord").hidden = !item || locked;
    showMessage("");
    renderSynonyms();
    $("#wordDialog").showModal();
  };

  const render = () => {
    const name = $("#searchName").value.trim().toUpperCase();
    /* 2026-11-29 00:12 단어·도메인 "사용 불가" 제거, 미사용일 때만 폐기 */
    /* 2026-11-29 00:52 영문정식명 조회 조건 */
    const full = $("#searchFull").value.trim().toUpperCase();
    const found = words.filter((w) => w.state !== "폐기" && (w.name.includes(name) || w.abbr.includes(name)) && w.full.toUpperCase().includes(full));
    $("#count").textContent = `${found.length}건`;
    $("#wordRows").replaceChildren();
    const pages = Math.max(1, Math.ceil(found.length / pageSize()));
    page = Math.min(page, pages);
    $("#pageInfo").textContent = `${page} / ${pages}`;
    $("#prevPage").disabled = page === 1;
    $("#nextPage").disabled = page === pages;
    found.slice((page - 1) * pageSize(), page * pageSize()).forEach((item) => {
      const row = $("#wordRows").insertRow();
      const link = document.createElement("a");
      link.href = "#";
      link.textContent = item.name;
      link.addEventListener("click", (event) => { event.preventDefault(); openWord(item); });
      [link, item.abbr, item.full, classText(item), clsOf(item), String(item.priority)].forEach((v) => cell(row, v));
      cell(row, button(`${usageOf(item).length}건`, () => showUsage(item)));
    });
    if (!found.length) cell($("#wordRows").insertRow(), "조회 결과가 없습니다.").colSpan = 7;
  };

  const isDuplicate = (name) => words.some((w) => w.name === name && w.state !== "폐기");

  const checkRow = (item) => {
    if (!item.name) return "한글명이 없습니다";
    if (!item.abbr) return "영문약어가 없습니다";
    /* 2026-11-29 17:15 파일 안의 뒤 행은 중복, 승인 대기 중복, 분류어여부 점검 */
    if (uploadData.slice(0, uploadData.indexOf(item)).some((x) => x.name === item.name)) return "중복";
    if (isDuplicate(item.name)) return "이미 등록된 단어";
    if (pendingWords.includes(item.name)) return "승인 대기 중인 단어";
    if (!["Y", "N", ""].includes(item.cls.toUpperCase())) return "분류어여부는 Y 또는 N";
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
      ["name", "abbr", "full", "cls", "def", "banned"].forEach((key) => {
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

  $("#search").addEventListener("click", () => { page = 1; render(); });
  $("#pageSize").addEventListener("change", () => { page = 1; render(); });
  $("#prevPage").addEventListener("click", () => { page -= 1; render(); });
  $("#nextPage").addEventListener("click", () => { page += 1; render(); });
  $("#newWord").addEventListener("click", () => openWord(null));
  $("#wordAbbr").addEventListener("input", renderSynonyms);
  $("#wordClass").replaceChildren(new Option("선택", ""), ...domainClassNames.map((name) => new Option(name)));
  $("#kindClass").addEventListener("change", toggleClass);

  $("#saveWord").addEventListener("click", () => {
    const name = $("#wordName").value.trim();
    if (!name || !$("#wordAbbr").value.trim()) return showMessage("한글명과 영문약어를 입력하세요.");
    if (!current && isDuplicate(name)) return showMessage("이미 등록된 단어입니다.");
    /* 2026-11-29 17:15 승인 대기 중인 단어와 중복 차단 */
    if (!current && pendingWords.includes(name)) return showMessage("승인 대기 중인 같은 단어가 있습니다.");
    if ($("#kindClass").checked && !$("#wordClass").value) return showMessage("분류어는 도메인 분류를 선택하세요.");
    if (isUser() && !$("#requestReason").value.trim()) return showMessage("신청사유를 입력하세요.");
    showMessage("");
    if (!confirm(`${saveLabel()}할까요?`)) return;
    alert(isUser() ? "[시안] 승인 요청을 보냅니다." : "[시안] 바로 저장합니다.");
    $("#wordDialog").close();
    /* 2026-11-29 00:52 단어구분 저장을 저장 버튼에 통합 */
    if (!isUser() && current) {
      /* 2026-11-29 00:56 우선순위도 저장 버튼에서 반영 */
      $("#synonymRows").querySelectorAll("input").forEach((input) => {
        words.find((w) => w.name === input.dataset.name && w.state !== "폐기").priority = Number(input.value) || 1;
      });
      Object.assign(current, { full: $("#wordFull").value.trim(), def: $("#wordDef").value.trim(), banned: $("#wordBanned").value.trim(), classword: $("#kindClass").checked, cls: $("#wordClass").value });
      render();
    }
  });

  $("#retireWord").addEventListener("click", () => {
    $("#reasonTitle").textContent = "단어 폐기";
    $("#reasonText").textContent = `"${current.name}" 단어를 폐기할까요? 되돌릴 수 없습니다.`;
    $("#reason").value = "";
    $("#reasonMissing").hidden = true;
    $("#reasonDialog").showModal();
  });
  $("#saveReason").addEventListener("click", () => {
    $("#reasonMissing").hidden = Boolean($("#reason").value.trim());
    if (!$("#reason").value.trim()) return;
    current.state = "폐기";
    $("#reasonDialog").close();
    $("#wordDialog").close();
    render();
  });

  $("#checkUpload").addEventListener("click", () => {
    /* 2026-11-29 18:34 정의·금칙어 입력 */
    uploadData = [{ name: "담당자", abbr: "CHRGR", full: "Charger", cls: "", def: "업무를 맡은 사람", banned: "담당직원" }, { name: "주문", abbr: "ORD", full: "Order", cls: "N", def: "", banned: "" }, { name: "배송", abbr: "", full: "Delivery", cls: "N", def: "", banned: "" }, { name: "담당자", abbr: "CHRG", full: "Charger", cls: "N", def: "", banned: "" }];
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
    openWord(null);
    $("#wordName").value = retry.get("retry");
    /* 2026-11-29 18:07 재신청에 신청사유도 채움 */
    $("#requestReason").value = retry.get("reason") || "";
  }
})();
