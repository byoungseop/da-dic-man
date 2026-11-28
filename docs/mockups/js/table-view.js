/* 2026-11-28 20:57 테이블 목록·상세 시안 추가 (예시 데이터를 함께 써서 한 파일) */
(() => {
  const $ = (selector) => document.querySelector(selector);
  const me = "홍길동";
  const column = (name, eng, domain, type, extra = {}) => ({ name, eng, domain, type, pk: false, notNull: false, def: "", desc: "", issue: "", ...extra });
  const tables = [
    {
      id: "order", name: "주문", eng: "TB_ORD", state: "수정 중", worker: me, updated: "홍길동 2026-11-27", definition: "고객 주문 정보",
      columns: [
        column("주문번호", "ORD_NO", "번호_vc20", "VARCHAR(20)", { pk: true, notNull: true }),
        column("주문일자", "ORD_DT", "일자_dt", "DATE", { notNull: true }),
        column("주문금액", "ORD_AMT", "금액_n15", "NUMERIC(15)"),
        column("주문메모", "ORD_MEMO", "", "VARCHAR(500)", { issue: "용어문제" }),
      ],
      advice: [["컬럼 변경", "2026-11-27", "[주문메모] 표준 용어 적용", "미확인"]],
      history: [["주문일자", "NOT NULL", "N", "홍길동", "2026-11-26 14:10"], ["테이블", "정의", "주문 정보", "김모델", "2026-11-20 09:30"]],
    },
    {
      id: "delivery", name: "배송", eng: "TB_DLV", state: "수정 중", worker: "김모델", updated: "김모델 2026-11-26", definition: "배송 정보",
      columns: [column("주문번호", "ORD_NO", "번호_vc20", "VARCHAR(20)", { pk: true, notNull: true })],
      advice: [["테이블 변경", "2026-11-24", "테이블 정의 보완", "처리 중"]],
      history: [],
    },
    {
      id: "customer", name: "고객", eng: "TB_CUST", state: "등록", worker: "", updated: "이개발 2026-11-18", definition: "고객 기본 정보",
      columns: [column("고객명", "CUST_NM", "명_vc128", "VARCHAR(128)", { notNull: true })],
      advice: [],
      history: [],
    },
    {
      id: "return-request", name: "반품요청", eng: "TB_RTN_REQ", state: "임시저장", worker: me, updated: "홍길동 2026-11-25", definition: "반품 요청",
      columns: [column("주문번호", "ORD_NO", "번호_vc20", "VARCHAR(20)")],
      advice: [],
      history: [],
    },
    {
      id: "return", name: "반품", eng: "TB_RTN", state: "임시저장", worker: "김모델", updated: "김모델 2026-11-26", definition: "반품 정보",
      columns: [column("반품일자", "RTN_DT", "", "DATE", { issue: "용어문제" })],
      advice: [],
      history: [],
    },
  ];

  const badge = (text, kind) => {
    const el = document.createElement("span");
    el.className = `badge ${kind}`;
    el.textContent = text;
    return el;
  };
  const addRow = (body, values) => {
    const row = body.insertRow();
    values.forEach((v) => row.insertCell().append(v));
    return row;
  };
  const emptyRow = (body, text, span) => {
    const td = body.insertRow().insertCell();
    td.colSpan = span;
    td.textContent = text;
  };
  const stateBadge = (state) => badge(state, { 등록: "ok", "수정 중": "warn", 임시저장: "" }[state]);

  // 표시만 갱신하고 컬럼 내용은 바꾸지 않는다(R-T-10)
  /* 2026-11-28 22:52 "교체 필요" 표시 제거 (권고 자동 생성으로 대체) */
  const checkStandard = (table) => table.columns.forEach((c) => {
    if (c.name === "주문메모") c.issue = "타입문제";
  });

  const showList = () => {
    /* 2026-11-28 21:02 목록 페이지 이동 */
    const pageSize = 3;
    let page = 1;
    const render = () => {
      const name = $("#searchName").value.trim().toUpperCase();
      const state = $("#searchState").value;
      const approver = document.body.dataset.role !== "USER";
      const found = tables.filter((t) => (t.state !== "임시저장" || t.worker === me || approver)
        && (t.name.includes(name) || t.eng.includes(name))
        && (!state || t.state === state)
        && (!$("#onlyNonStandard").checked || t.columns.some((c) => c.issue)));
      $("#count").textContent = `${found.length}건`;
      $("#tableRows").replaceChildren();
      /* 2026-11-28 21:02 현재 페이지의 행만 표시 */
      const pages = Math.max(1, Math.ceil(found.length / pageSize));
      page = Math.min(page, pages);
      $("#pageInfo").textContent = `${page} / ${pages}`;
      $("#prevPage").disabled = page === 1;
      $("#nextPage").disabled = page === pages;
      found.slice((page - 1) * pageSize, page * pageSize).forEach((t) => {
        const link = document.createElement("a");
        link.href = `table-detail.html?id=${t.id}`;
        link.textContent = t.name;
        const issues = t.columns.filter((c) => c.issue).length;
        addRow($("#tableRows"), [link, t.eng, stateBadge(t.state), String(t.columns.length),
          issues ? badge(`${issues}`, "warn") : "-", t.worker || "-", t.updated]);
      });
      if (!found.length) emptyRow($("#tableRows"), "조회 결과가 없습니다.", 7);
    };
    /* 2026-11-28 21:02 조회하면 1페이지부터, 이전·다음 이동 */
    $("#search").addEventListener("click", () => { page = 1; render(); });
    $("#prevPage").addEventListener("click", () => { page -= 1; render(); });
    $("#nextPage").addEventListener("click", () => { page += 1; render(); });
    $("#role").addEventListener("change", render);
    $("#check").addEventListener("click", () => {
      tables.forEach(checkStandard);
      render();
      alert("[시안] 비표준 여부와 비표준내용 표시를 갱신했습니다.");
    });
    render();
  };

  const showDetail = () => {
    const id = new URLSearchParams(location.search).get("id");
    const table = tables.find((t) => t.id === id) || tables[0];
    const mine = table.worker === me;
    const locked = Boolean(table.worker) && !mine;

    const renderColumns = () => {
      $("#columnRows").replaceChildren();
      table.columns.forEach((c) => addRow($("#columnRows"), [c.name, c.eng, c.domain || "-", c.type, c.pk ? "Y" : "", c.notNull ? "Y" : "", c.def, c.desc,
        c.issue ? badge(c.issue, "warn") : badge("표준", "ok")]));
    };

    $("#name").textContent = table.name;
    $("#eng").textContent = table.eng;
    $("#definition").textContent = table.definition;
    $("#updated").textContent = table.updated;
    $("#state").replaceWith(stateBadge(table.state));
    if (table.state === "수정 중") {
      $("#message").textContent = mine ? "내가 임시저장한 수정본을 보고 있습니다. 다른 사용자에게는 등록본이 보입니다." : `${table.worker} 님이 수정 중입니다. 등록본을 표시하며 수정·삭제할 수 없습니다.`;
      $("#message").hidden = false;
    }
    $("#edit").disabled = locked;
    $("#remove").disabled = locked;
    $("#cancelEdit").hidden = table.state !== "수정 중";
    /* 2026-11-28 20:59 작업자 본인도 수정 취소 가능 */
    if (mine) $("#cancelEdit").classList.remove("a-only");
    renderColumns();
    table.advice.forEach(([kind, date, text, state]) => {
      const link = document.createElement("a");
      /* 2026-11-29 01:36 권고 화면으로 연결 */
      link.href = "advice.html";
      link.textContent = text;
      addRow($("#adviceRows"), [kind, date, link, badge(state, state === "미확인" ? "bad" : "warn")]);
    });
    if (!table.advice.length) emptyRow($("#adviceRows"), "권고가 없습니다.", 4);
    table.history.forEach((h) => addRow($("#historyRows"), h));
    if (!table.history.length) emptyRow($("#historyRows"), "변경 이력이 없습니다.", 5);

    $("#check").addEventListener("click", () => {
      checkStandard(table);
      renderColumns();
    });
    $("#edit").addEventListener("click", () => { location.href = table.state === "임시저장" ? "table-edit.html" : "table-edit.html?mode=edit"; });
    $("#remove").addEventListener("click", () => {
      if (confirm("테이블을 삭제할까요? 삭제 표시만 하고 이력은 보존합니다.")) alert("[시안] 삭제합니다.");
    });
    $("#cancelEdit").addEventListener("click", () => {
      if (confirm("임시 수정본을 버리고 등록 상태로 되돌릴까요?")) alert("[시안] 수정을 취소합니다.");
    });
  };

  if ($("#tableRows")) showList();
  else showDetail();
})();
