/* 2026-11-29 01:36 권고 목록(SC-50)·상세·작성(SC-51) 시안 추가 */
(() => {
  const $ = (selector) => document.querySelector(selector);
  const me = "홍길동";
  const tables = { 주문: ["주문번호", "주문일자", "주문금액", "주문메모"], 배송: ["주문번호"], 고객: ["고객명"] };
  const advice = (table, column, kind, text, state, worker, date, writer) => ({ system: "상생협업포털", table, column, kind, text, state, worker, date, writer });
  const items = [
    advice("주문", "주문메모", "컬럼 변경", "표준 용어 적용", "미확인", "", "2026-11-27", "박다에"),
    advice("주문", "주문금액", "컬럼 변경", "'주문금액' 용어가 사용 불가 상태입니다. 다른 용어로 바꾸세요.", "미확인", "", "2026-11-26", "자동"),
    advice("배송", "", "테이블 변경", "테이블 정의 보완", "처리 중", "김모델", "2026-11-24", "박다에"),
    advice("고객", "고객명", "컬럼 변경", "설명 보완", "완료", "이개발", "2026-11-18", "박다에"),
  ];
  const pageSize = 3;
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
    $("#start").hidden = item.state !== "미확인";
    $("#done").hidden = item.state === "완료";
    $("#detailDialog").showModal();
  };

  const render = () => {
    const state = $("#searchState").value;
    const table = $("#searchTable").value.trim();
    const found = items.filter((a) => (!state || a.state === state) && a.table.includes(table));
    $("#count").textContent = `${found.length}건`;
    $("#adviceRows").replaceChildren();
    const pages = Math.max(1, Math.ceil(found.length / pageSize));
    page = Math.min(page, pages);
    $("#pageInfo").textContent = `${page} / ${pages}`;
    $("#prevPage").disabled = page === 1;
    $("#nextPage").disabled = page === pages;
    found.slice((page - 1) * pageSize, page * pageSize).forEach((item) => {
      const row = $("#adviceRows").insertRow();
      const link = document.createElement("a");
      link.href = "#";
      link.textContent = item.text;
      link.addEventListener("click", (event) => { event.preventDefault(); open(item); });
      [item.system, item.table, item.column || "-", item.kind, link, badge(item), item.date].forEach((v) => cell(row, v));
    });
    if (!found.length) cell($("#adviceRows").insertRow(), "조회 결과가 없습니다.").colSpan = 7;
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
  if (new URLSearchParams(location.search).get("write") && document.body.dataset.role !== "USER") openWrite();
})();
