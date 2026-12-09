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

  /* 2026-11-29 12:34 수정 임시저장 내용 예시(추가 컬럼)와 다른 회사 테이블 예시 */
  const draftColumns = { delivery: [column("주문일자", "ORD_DT", "일자_dt", "DATE")] };
  const otherTable = { id: "settlement", company: "협력회사", system: "협력시스템", name: "정산", eng: "TB_STL", state: "등록", worker: "", updated: "박다에 2026-11-22", definition: "정산 정보",
    columns: [column("정산금액", "STL_AMT", "금액_n15", "NUMERIC(15)")], advice: [["컬럼 변경", "2026-11-22", "[정산금액] 타입 확인", "미확인"]], history: [] };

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
    /* 2026-11-29 17:35 페이지당 건수 선택 */
    const pageSize = () => Number($("#pageSize").value);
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
      const pages = Math.max(1, Math.ceil(found.length / pageSize()));
      page = Math.min(page, pages);
      $("#pageInfo").textContent = `${page} / ${pages}`;
      $("#prevPage").disabled = page === 1;
      $("#nextPage").disabled = page === pages;
      found.slice((page - 1) * pageSize(), page * pageSize()).forEach((t) => {
        const link = document.createElement("a");
        link.href = `table-detail.html?id=${t.id}`;
        link.textContent = t.name;
        /* 2026-11-29 09:00 상세를 팝업으로 열기 */
        link.dataset.popup = "";
        const issues = t.columns.filter((c) => c.issue).length;
        addRow($("#tableRows"), [link, t.eng, stateBadge(t.state), String(t.columns.length),
          issues ? badge(`${issues}`, "warn") : "-", t.worker || "-", t.updated]);
      });
      if (!found.length) emptyRow($("#tableRows"), "조회 결과가 없습니다.", 7);
    };
    /* 2026-11-28 21:02 조회하면 1페이지부터, 이전·다음 이동 */
    /* 2026-12-09 조회한 시스템을 기억해 일괄 점검·등록·업로드 팝업의 대상 시스템으로 쓴다 */
    let searchedSystem = "";
    $("#search").addEventListener("click", () => {
      if (!$("#listSystem").value) {
        alert("대상 시스템을 선택하세요.");
        return;
      }
      searchedSystem = $("#listSystem").value;
      page = 1;
      render();
    });
    document.addEventListener("click", (event) => {
      const opener = event.target.closest(".needs-system");
      if (!opener) return;
      if (!searchedSystem) {
        event.preventDefault();
        event.stopPropagation();
        alert("대상 시스템을 선택하세요.");
        return;
      }
      if (opener.dataset.popup) {
        const base = opener.dataset.popup.split("?")[0];
        opener.dataset.popup = `${base}?system=${encodeURIComponent(searchedSystem)}`;
      } else {
        $("#uploadSystem").replaceChildren(new Option(searchedSystem));
      }
    }, true);
    $("#pageSize").addEventListener("change", () => { page = 1; render(); });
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
    const table = [...tables, otherTable].find((t) => t.id === id) || tables[0];
    const params = new URLSearchParams(location.search);
    const draftView = params.get("view") === "draft";
    const columns = draftView ? [...table.columns, ...(draftColumns[table.id] || [])] : table.columns;
    const mine = table.worker === me;
    const locked = Boolean(table.worker) && !mine;

    const renderColumns = () => {
      $("#columnRows").replaceChildren();
      columns.forEach((c) => addRow($("#columnRows"), [c.name, c.eng, c.domain || "-", c.type, c.pk ? "Y" : "", c.notNull ? "Y" : "", c.def, c.desc,
        c.issue ? badge(c.issue, "warn") : badge("표준", "ok")]));
    };

    if (table.system) $("#system").textContent = table.system;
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
    /* 2026-11-29 17:25 저장 전 권고 */
    let pending = [];
    /* 임시저장 내용 보기는 읽기 전용. 다른 회사 테이블은 작업 회사를 바꿔야 변경 */
    const company = params.get("company");
    const companySelect = $("header select:not(#role)");
    const applyLimits = () => {
      const otherCompany = Boolean(company) && company !== companySelect.value;
      ["#edit", "#remove"].forEach((s) => { $(s).hidden = draftView || otherCompany; });
      $("#cancelEdit").hidden = draftView || otherCompany || table.state !== "수정 중";
      $("#check").hidden = draftView;
      /* 2026-11-29 19:07 표준 점검을 숨기면 변경 이력을 오른쪽에 */
      $("[data-open=historyDialog]").classList.toggle("right", draftView);
      /* 2026-11-29 18:10 임시저장 내용 보기에서도 권고 작성 허용 */
      $("#writeAdvice").hidden = otherCompany;
      $("#saveAdvices").hidden = otherCompany || !pending.length;
      if (draftView) $("#message").textContent = `${table.worker} 님의 임시저장 내용입니다. 읽기 전용이며 권고만 작성할 수 있습니다.`;
      else if (otherCompany) $("#message").textContent = `작업 회사를 ${company}(으)로 변경한 뒤 처리하세요.`;
      if (draftView || otherCompany) $("#message").hidden = false;
      else if (table.state !== "수정 중") $("#message").hidden = true;
    };
    companySelect.addEventListener("change", applyLimits);
    applyLimits();
    renderColumns();
    /* 2026-11-29 17:25 저장 전 행을 함께 표시 */
    const renderAdvice = () => {
      $("#adviceRows").replaceChildren();
      table.advice.forEach(([kind, date, text, state]) => {
        const link = document.createElement("a");
        /* 2026-11-29 01:36 권고 화면으로 연결 */
        link.href = "advice.html";
        link.textContent = text;
        addRow($("#adviceRows"), [kind, date, link, badge(state, state === "미확인" ? "bad" : "warn")]);
      });
      pending.forEach((item) => {
        const box = document.createElement("span");
        const remove = document.createElement("button");
        remove.textContent = "삭제";
        remove.addEventListener("click", () => { pending = pending.filter((x) => x !== item); renderAdvice(); });
        box.append(badge("저장 전", ""), " ", remove);
        addRow($("#adviceRows"), [item.kind, "-", item.text, box]);
      });
      if (!table.advice.length && !pending.length) emptyRow($("#adviceRows"), "권고가 없습니다.", 4);
      applyLimits();
    };
    const fillAdviceColumns = () => {
      const withColumn = $("#adviceKind").value === "컬럼 변경";
      $("#adviceColumn").replaceChildren(...(withColumn ? columns.map((c) => new Option(c.name)) : []));
      $("#adviceColumn").disabled = !withColumn;
    };
    $("#writeAdvice").addEventListener("click", () => {
      $("#adviceKind").selectedIndex = 0;
      $("#adviceText").value = "";
      $("#adviceMissing").hidden = true;
      fillAdviceColumns();
      $("#adviceDialog").showModal();
    });
    $("#adviceKind").addEventListener("change", fillAdviceColumns);
    $("#addAdvice").addEventListener("click", () => {
      const text = $("#adviceText").value.trim();
      $("#adviceMissing").hidden = Boolean(text);
      if (!text) return;
      const column = $("#adviceColumn").value;
      pending.push({ kind: $("#adviceKind").value, text: column ? `[${column}] ${text}` : text });
      $("#adviceDialog").close();
      renderAdvice();
    });
    $("#saveAdvices").addEventListener("click", () => {
      if (!confirm(`권고 ${pending.length}건을 저장할까요?`)) return;
      table.advice.push(...pending.map((item) => [item.kind, "2026-11-29", item.text, "미확인"]));
      pending = [];
      renderAdvice();
    });
    // 저장 전 권고가 있으면 팝업 닫기·화면 이동 전에 확인
    document.addEventListener("popup-close", (event) => {
      if (pending.length || ($("#adviceDialog").open && $("#adviceText").value.trim())) event.preventDefault();
    });
    document.addEventListener("click", (event) => {
      if (!pending.length || !event.target.closest("a[href], #edit")) return;
      if (confirm("저장하지 않은 권고가 있습니다. 저장하지 않고 이동할까요?")) return;
      event.preventDefault();
      event.stopImmediatePropagation();
    }, true);
    renderAdvice();
    table.history.forEach((h) => addRow($("#historyRows"), h));
    if (!table.history.length) emptyRow($("#historyRows"), "변경 이력이 없습니다.", 5);

    $("#check").addEventListener("click", () => {
      checkStandard(table);
      renderColumns();
    });
    /* 2026-11-29 09:00 팝업에서 열었으면 수정 화면도 팝업 형태 유지 */
    $("#edit").addEventListener("click", () => {
      const params = new URLSearchParams(location.search);
      params.delete("id");
      if (table.state !== "임시저장") params.set("mode", "edit");
      location.href = `table-edit.html?${params}`;
    });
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
