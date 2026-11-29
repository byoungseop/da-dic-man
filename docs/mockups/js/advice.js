/* 2026-11-29 01:36 권고 목록(SC-50)·상세·작성(SC-51) 시안 추가 */
(() => {
  const $ = (selector) => document.querySelector(selector);
  const me = "홍길동";
  const tables = { 주문: ["주문번호", "주문일자", "주문금액", "주문메모"], 배송: ["주문번호"], 고객: ["고객명"] };
  const advice = (table, column, kind, text, state, worker, date, writer) => ({ company: "샘플회사", system: "상생협업포털", table, column, kind, text, state, worker, date, writer });
  const items = [
    advice("주문", "주문메모", "컬럼 변경", "표준 용어 적용", "미확인", "", "2026-11-27", "박다에"),
    advice("주문", "주문금액", "컬럼 변경", "'주문금액' 용어가 사용 불가 상태입니다. 다른 용어로 바꾸세요.", "미확인", "", "2026-11-26", "자동"),
    advice("배송", "", "테이블 변경", "테이블 정의 보완", "처리 중", "김모델", "2026-11-24", "박다에"),
    advice("고객", "고객명", "컬럼 변경", "설명 보완", "완료", "이개발", "2026-11-18", "박다에"),
  ];
  /* 2026-11-29 12:34 다른 회사 예시, "더보기"(all=1)는 전체 회사 */
  const others = [{ ...advice("정산", "정산금액", "컬럼 변경", "타입 확인", "미확인", "", "2026-11-22", "박다에"), company: "협력회사", system: "협력시스템" }];
  const params = new URLSearchParams(location.search);
  const all = Boolean(params.get("all"));
  const companySelect = $("header select:not(#role)");
  /* 2026-11-29 17:35 페이지당 건수 선택 */
  const pageSize = () => Number($("#pageSize").value);
  let page = 1;
  let current = null;

  const cell = (row, content) => {
    const td = row.insertCell();
    td.append(content);
    return td;
  };
  const stateText = (item) => (item.state === "처리 중" ? `${item.worker} 처리 중` : item.state);
  const badge = (item) => {
    const el = document.createElement("span");
    el.className = `badge ${{ 미확인: "bad", "처리 중": "warn", 완료: "ok" }[item.state]}`;
    el.textContent = stateText(item);
    return el;
  };

  const open = (item) => {
    current = item;
    $("#info").replaceChildren();
    [["대상 시스템", item.system], ["테이블", item.table], ["컬럼", item.column || "-"], ["종류", item.kind], ["내용", item.text], ["상태", stateText(item)], ["처리자", item.worker || "-"], ["작성", `${item.writer} ${item.date}`]]
      .forEach(([label, value]) => {
        const key = document.createElement("span");
        key.textContent = label;
        const text = document.createElement("div");
        text.textContent = value;
        $("#info").append(key, text);
      });
    const otherCompany = item.company !== companySelect.value;
    $("#start").hidden = otherCompany || item.state !== "미확인";
    $("#done").hidden = otherCompany || item.state === "완료";
    $("#companyNotice").hidden = !otherCompany;
    $("#companyNotice").textContent = `작업 회사를 ${item.company}(으)로 변경한 뒤 처리하세요.`;
    $("#detailDialog").showModal();
  };

  const render = () => {
    const state = $("#searchState").value;
    const table = $("#searchTable").value.trim();
    const found = [...items, ...others].filter((a) => (all || a.company === companySelect.value) && (!state || a.state === state) && a.table.includes(table));
    $("#count").textContent = `${found.length}건`;
    $("#adviceRows").replaceChildren();
    const pages = Math.max(1, Math.ceil(found.length / pageSize()));
    page = Math.min(page, pages);
    $("#pageInfo").textContent = `${page} / ${pages}`;
    $("#prevPage").disabled = page === 1;
    $("#nextPage").disabled = page === pages;
    found.slice((page - 1) * pageSize(), page * pageSize()).forEach((item) => {
      const row = $("#adviceRows").insertRow();
      const link = document.createElement("a");
      link.href = "#";
      link.textContent = item.text;
      link.addEventListener("click", (event) => { event.preventDefault(); open(item); });
      [...(all ? [item.company] : []), item.system, item.table, item.column || "-", item.kind, link, badge(item), item.date].forEach((v) => cell(row, v));
    });
    if (!found.length) cell($("#adviceRows").insertRow(), "조회 결과가 없습니다.").colSpan = all ? 8 : 7;
  };

  const changeState = (state, question) => {
    if (!confirm(question)) return;
    current.state = state;
    current.worker = me;
    $("#detailDialog").close();
    render();
  };

  const fillColumns = () => {
    const columns = tables[$("#writeTable").value];
    const withColumn = $("#writeKind").value === "컬럼 변경";
    $("#writeColumn").replaceChildren(...(withColumn ? columns.map((name) => new Option(name)) : []));
    $("#writeColumn").disabled = !withColumn;
  };

  const openWrite = () => {
    $("#writeText").value = "";
    $("#writeMissing").hidden = true;
    fillColumns();
    $("#writeDialog").showModal();
  };

  $("#search").addEventListener("click", () => { page = 1; render(); });
  companySelect.addEventListener("change", () => { page = 1; render(); });
  document.querySelector(".all-company").hidden = !all;
  $("#pageSize").addEventListener("change", () => { page = 1; render(); });
  $("#prevPage").addEventListener("click", () => { page -= 1; render(); });
  $("#nextPage").addEventListener("click", () => { page += 1; render(); });
  $("#start").addEventListener("click", () => changeState("처리 중", "처리를 시작할까요?"));
  $("#done").addEventListener("click", () => changeState("완료", "완료 처리할까요?"));
  $("#write").addEventListener("click", openWrite);
  $("#writeTable").replaceChildren(...Object.keys(tables).map((name) => new Option(name)));
  $("#writeTable").addEventListener("change", fillColumns);
  $("#writeKind").addEventListener("change", fillColumns);
  $("#saveAdvice").addEventListener("click", () => {
    const text = $("#writeText").value.trim();
    $("#writeMissing").hidden = Boolean(text);
    if (!text) return;
    if (!confirm("권고를 저장할까요?")) return;
    items.unshift(advice($("#writeTable").value, $("#writeColumn").value, $("#writeKind").value, text, "미확인", "", "2026-11-29", me));
    $("#writeDialog").close();
    page = 1;
    render();
  });

  render();
  /* 2026-11-29 09:11 포털에서 지정한 테이블의 권고 상세 열기 (다른 회사 예시 포함) */
  const wanted = [...items, ...others].find((a) => a.table === params.get("detail") && (!params.get("column") || a.column === params.get("column")));
  if (wanted) open(wanted);
})();
