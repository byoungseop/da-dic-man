/* 2026-11-29 01:36 통합검색(SC-20) 시안 추가 */
/* 2026-11-29 12:34 단어·도메인·용어·테이블 탭, 사용처를 옆 그리드로 표시 */
(() => {
  /* 2026-11-29 17:58 엑셀 열 이름에 맞춰 분류어여부로 변경 */
  const $ = (selector) => document.querySelector(selector);
  /* 2026-11-29 17:15 일반여부 삭제 */
  /* 2026-12-05 01:05 단어에 도메인 분류, 도메인그룹 개편 반영 */
  const words = [["주문", "ORD", "Order", "N", "", "상품을 구매하겠다는 요청"], ["번호", "NO", "Number", "Y", "번호", "순서나 식별을 위한 수"], ["일자", "DT", "Date", "Y", "일자", "연월일"], ["고객", "CUST", "Customer", "N", "", "상품을 구매하는 사람"], ["명", "NM", "Name", "Y", "명", "이름"], ["금액", "AMT", "Amount", "Y", "금액", "돈의 액수"]];
  const domains = [["번호_vc20", "번호", "번호", "VARCHAR(20)", "업무 식별 번호"], ["일자_dt", "날짜/시간", "일자", "DATE", "연월일"], ["명_vc128", "명칭", "명", "VARCHAR(128)", "명칭"], ["금액_n15", "금액", "금액", "NUMERIC(15)", "원 단위 금액"]];
  // 수정 임시저장본은 새로 추가했거나 용어가 바뀐 컬럼만 "(수정)"으로 보여 준다
  const terms = [
    { name: "주문번호", eng: "ORD_NO", domain: "번호_vc20", state: "사용", def: "주문을 식별하는 번호", words: ["주문", "번호"], usage: [["상생협업포털", "주문", "주문번호"], ["상생협업포털", "배송", "주문번호"], ["상생협업포털", "반품요청(신규)", "주문번호"]] },
    { name: "주문일자", eng: "ORD_DT", domain: "일자_dt", state: "사용", def: "주문한 날짜", words: ["주문", "일자"], usage: [["상생협업포털", "주문", "주문일자"], ["상생협업포털", "배송(수정)", "주문일자"]] },
    { name: "고객명", eng: "CUST_NM", domain: "명_vc128", state: "사용", def: "고객의 이름", words: ["고객", "명"], usage: [["상생협업포털", "고객", "고객명"]] },
    { name: "주문금액", eng: "ORD_AMT", domain: "금액_n15", state: "사용 불가", def: "주문한 금액 합계", words: ["주문", "금액"], usage: [["상생협업포털", "주문", "주문금액"]] },
  ];
  // 테이블 탭은 등록본만 (시스템, 테이블명, 물리명, 컬럼명, 물리명, No, PK, 도메인, 정의타입, NOT NULL, 기본값)
  const columns = [
    ["상생협업포털", "주문", "TB_ORD", "주문번호", "ORD_NO", "1", "Y", "번호_vc20", "VARCHAR(20)", "Y", ""],
    ["상생협업포털", "주문", "TB_ORD", "주문일자", "ORD_DT", "2", "", "일자_dt", "DATE", "Y", ""],
    ["상생협업포털", "주문", "TB_ORD", "주문금액", "ORD_AMT", "3", "", "금액_n15", "NUMERIC(15)", "", ""],
    ["상생협업포털", "주문", "TB_ORD", "주문메모", "ORD_MEMO", "4", "", "", "VARCHAR(500)", "", ""],
    ["상생협업포털", "배송", "TB_DLV", "주문번호", "ORD_NO", "1", "Y", "번호_vc20", "VARCHAR(20)", "Y", ""],
    ["상생협업포털", "고객", "TB_CUST", "고객명", "CUST_NM", "1", "", "명_vc128", "VARCHAR(128)", "Y", ""],
  ];
  const panes = [...document.querySelectorAll("#split > section")];
  /* 2026-11-29 17:35 페이지당 건수 선택 */
  const pageSize = () => Number($("#pageSize").value);
  let tab = "word";
  let page = 1;

  const termHeads = [["용어명", true], ["영문명"], ["상태"]];
  /* 2026-11-29 12:57 테이블 사용처에 테이블·컬럼 영문명, 도메인, 타입 추가 */
  const usageHeads = ["시스템", "테이블", "테이블 영문명", "컬럼", "컬럼 영문명", "도메인", "타입"].map((label) => [label, true]);
  const tableNames = { 주문: "TB_ORD", 배송: "TB_DLV", 고객: "TB_CUST", 반품요청: "TB_RTN_REQ" };

  const hidePanes = (from) => {
    /* 2026-11-29 12:59 숨기는 그리드의 줄임 상태도 해제 */
    panes.slice(from).forEach((pane) => { pane.hidden = true; pane.classList.remove("compact"); });
    const last = panes[from - 1];
    if (!last) return;
    last.classList.remove("compact");
    last.querySelectorAll("tr.on").forEach((row) => row.classList.remove("on"));
  };

  const fill = (level, title, heads, rows, empty) => {
    const pane = panes[level];
    const headRow = document.createElement("tr");
    heads.forEach(([label, keep]) => headRow.append(Object.assign(document.createElement("th"), { textContent: label, className: keep ? "" : "extra" })));
    pane.querySelector("h2").textContent = title;
    pane.querySelector("thead").replaceChildren(headRow);
    const body = pane.querySelector("tbody");
    body.replaceChildren();
    rows.forEach(({ values, next }) => {
      const row = body.insertRow();
      values.forEach((value, i) => {
        const td = row.insertCell();
        td.className = heads[i][1] ? "" : "extra";
        if (next && i === 0) td.append(Object.assign(document.createElement("a"), { href: "#", textContent: value }));
        else td.textContent = value;
      });
      if (!next) return;
      row.className = "selectable";
      row.addEventListener("click", (event) => {
        event.preventDefault();
        hidePanes(level + 1);
        pane.classList.add("compact");
        body.querySelectorAll("tr.on").forEach((other) => other.classList.remove("on"));
        row.classList.add("on");
        next();
        panes[level + 1].hidden = false;
      });
    });
    if (!rows.length) Object.assign(body.insertRow().insertCell(), { textContent: empty, colSpan: heads.length });
  };

  const tableUsage = (level, term) => fill(level, `${term.name} 테이블 사용처`, usageHeads, term.usage.map(([system, table, column]) => ({
    values: [system, table, tableNames[table.replace(/\(.*\)$/, "")], column, term.eng, term.domain, domains.find((d) => d[0] === term.domain)[3]],
  })), "사용처가 없습니다.");
  const termUsage = (name, found) => fill(1, `${name} 용어 사용처`, termHeads, found.map((t) => ({ values: [t.name, t.eng, t.state], next: () => tableUsage(2, t) })), "사용처가 없습니다.");

  const render = () => {
    const keyword = $("#keyword").value.trim().toUpperCase();
    const has = (...values) => values.some((v) => v.toUpperCase().includes(keyword));
    const found = {
      word: words.filter(([name, abbr, full]) => has(name, abbr, full)),
      domain: domains.filter(([name]) => has(name)),
      term: terms.filter((t) => has(t.name, t.eng)),
      table: columns.filter((c) => has(c[1], c[2], c[3], c[4])),
    };
    document.querySelectorAll("[data-tab]").forEach((el) => {
      el.classList.toggle("primary", el.dataset.tab === tab);
      el.querySelector("span").textContent = found[el.dataset.tab].length;
    });
    hidePanes(1);
    const empty = "검색 결과가 없습니다.";
    const pages = Math.max(1, Math.ceil(found[tab].length / pageSize()));
    page = Math.min(page, pages);
    const shown = found[tab].slice((page - 1) * pageSize(), page * pageSize());
    $("#pageInfo").textContent = `${page} / ${pages}`;
    $("#prevPage").disabled = page === 1;
    $("#nextPage").disabled = page === pages;

    if (tab === "word") {
      fill(0, "단어", [["한글명", true], ["영문약어", true], ["영문정식명"], ["분류어여부"], ["도메인 분류"], ["정의"]], shown.map((values) => ({
        values,
        next: () => termUsage(values[0], terms.filter((t) => t.words.includes(values[0]))),
      })), empty);
    } else if (tab === "domain") {
      fill(0, "도메인", [["도메인명", true], ["그룹"], ["분류"], ["데이터 형식", true], ["정의"]], shown.map((values) => ({
        values,
        next: () => termUsage(values[0], terms.filter((t) => t.domain === values[0])),
      })), empty);
    } else if (tab === "term") {
      fill(0, "용어", [["용어명", true], ["영문명"], ["상태"], ["정의"]], shown.map((t) => ({
        values: [t.name, t.eng, t.state, t.def],
        next: () => tableUsage(1, t),
      })), empty);
    } else {
      const heads = ["시스템", "테이블명", "테이블물리명", "컬럼명", "컬럼물리명", "No", "PK", "도메인", "도메인타입", "정의타입", "NOT NULL", "기본값"].map((label) => [label, true]);
      fill(0, "테이블", heads, shown.map((c) => ({
        values: [...c.slice(0, 8), domains.find((d) => d[0] === c[7])?.[3] || "", ...c.slice(8)],
      })), empty);
    }
  };

  $("#searchForm").addEventListener("submit", (event) => { event.preventDefault(); page = 1; render(); });
  document.querySelectorAll("[data-tab]").forEach((el) => el.addEventListener("click", () => { tab = el.dataset.tab; page = 1; render(); }));
  document.querySelectorAll("[data-close-pane]").forEach((el) => el.addEventListener("click", () => hidePanes(panes.indexOf(el.closest("section")))));
  $("#pageSize").addEventListener("change", () => { page = 1; render(); });
  $("#prevPage").addEventListener("click", () => { page -= 1; render(); });
  $("#nextPage").addEventListener("click", () => { page += 1; render(); });
  render();
})();
