/* 2026-11-29 01:36 테이블 엑셀 업로드(SC-45) 시안 추가 */
(() => {
  const $ = (selector) => document.querySelector(selector);
  const terms = {
    주문번호: { eng: "ORD_NO", domain: "번호_vc20", type: "VARCHAR(20)" },
    주문일자: { eng: "ORD_DT", domain: "일자_dt", type: "DATE" },
    고객명: { eng: "CUST_NM", domain: "명_vc128", type: "VARCHAR(128)" },
    주문금액: { eng: "ORD_AMT", domain: "금액_n15", type: "NUMERIC(15)", unusable: true },
  };
  const existing = ["주문", "배송", "고객", "반품", "반품요청"];
  /* 2026-11-29 17:30 영문 테이블명 중복 점검용 */
  const existingEng = ["TB_ORD", "TB_DLV", "TB_CUST", "TB_RTN", "TB_RTN_REQ"];
  /* 2026-11-29 18:22 기존 "테이블 정의" 시트의 열 */
  const keys = ["table", "tableEng", "tableDef", "pk", "name", "eng", "domain", "type", "notNull", "def", "desc"];
  const flag = { "": "N", 0: "N", 1: "Y", N: "N", Y: "Y" };
  let rows = [];

  const cell = (row, content) => {
    const td = row.insertCell();
    td.append(content);
    return td;
  };

  const checkRow = (item) => {
    /* 2026-11-29 18:22 PK·NOT NULL 값 정리, PK는 NOT NULL, 기본값 "-"는 없음 */
    const pk = flag[item.pk.toUpperCase()];
    const notNull = flag[item.notNull.toUpperCase()];
    if (!pk || !notNull) return ["오류", "PK·NOT NULL은 Y/N 또는 1/0"];
    item.pk = pk;
    item.notNull = pk === "Y" ? "Y" : notNull;
    if (item.def === "-") item.def = "";
    if (!item.table || !item.tableEng || !item.name) return ["오류", "테이블명, 영문 테이블명, 컬럼 논리명은 필수"];
    if (existing.includes(item.table)) return ["오류", "이미 있는 테이블명"];
    const term = terms[item.name];
    const fill = term && !term.unusable;
    item.eng = item.eng || (fill ? term.eng : "");
    item.type = item.type || (fill ? term.type : "");
    /* 2026-11-29 17:30 영문 테이블명 중복 차단, 파일 안의 뒤 행은 "중복" */
    /* 2026-11-29 18:07 같은 테이블의 영문명이 다르면 첫 행의 값으로 저장 */
    const engOf = (r) => rows.find((x) => x.table === r.table).tableEng.toUpperCase();
    const eng = engOf(item);
    if (existingEng.includes(eng)) return ["오류", "이미 있는 영문 테이블명"];
    const earlier = rows.slice(0, rows.indexOf(item));
    if (earlier.some((r) => r.table !== item.table && engOf(r) === eng)) return ["오류", "중복(영문 테이블명)"];
    if (earlier.some((r) => r.table === item.table && (r.name === item.name || (item.eng && r.eng.toUpperCase() === item.eng.toUpperCase())))) return ["오류", "중복"];
    if (!term) return ["비표준", "용어문제"];
    /* 2026-11-29 18:22 사용 불가 용어는 채우지 않고 표시 */
    if (term.unusable) return ["비표준", "사용 불가 용어"];
    item.domain = term.domain;
    const issues = [];
    if (item.eng !== term.eng) issues.push("물리명문제");
    if (item.type !== term.type) issues.push("타입문제");
    return issues.length ? ["비표준", issues.join(",")] : ["정상", ""];
  };

  const setButtons = (disabled) => {
    $("#saveDraftUpload").disabled = disabled;
    $("#saveUpload").disabled = disabled;
  };

  const render = () => {
    const count = (state) => rows.filter((r) => r.state === state).length;
    $("#uploadSummary").textContent = `전체 ${rows.length}건, 오류 ${count("오류")}건, 비표준 ${count("비표준")}건`;
    $("#downloadErrors").disabled = !count("오류");
    setButtons(count("오류") > 0 || !rows.length);
    $("#uploadRows").replaceChildren();
    rows.filter((r) => !$("#errorOnly").checked || r.state === "오류").forEach((item) => {
      const row = $("#uploadRows").insertRow();
      const mark = document.createElement("span");
      mark.className = `badge ${{ 정상: "ok", 비표준: "warn", 오류: "bad" }[item.state]}`;
      mark.textContent = item.state;
      cell(row, mark);
      keys.forEach((key) => {
        const input = document.createElement("input");
        input.value = item[key];
        input.size = ["pk", "notNull"].includes(key) ? 2 : 10;
        input.addEventListener("input", () => { item[key] = input.value.trim(); setButtons(true); });
        cell(row, input);
      });
      cell(row, item.reason);
      const remove = document.createElement("button");
      remove.textContent = "제외";
      remove.addEventListener("click", () => { rows = rows.filter((r) => r !== item); check(); });
      cell(row, remove);
    });
  };

  const check = () => {
    rows.forEach((item) => { [item.state, item.reason] = checkRow(item); });
    render();
  };

  const done = (action) => {
    $("#uploadMessage").hidden = true;
    alert(`[시안] 테이블 ${new Set(rows.map((r) => r.table)).size}개를 ${action}합니다.`);
    $("#uploadDialog").close();
  };

  $("#checkUpload").addEventListener("click", () => {
    /* 2026-12-09 대상 시스템을 고르지 않으면 점검하지 않음 */
    if (!$("#uploadSystem").value) {
      alert("대상 시스템을 선택하세요.");
      return;
    }
    // "Column Notes"는 설명 뒤에 덧붙인다
    const row = (table, tableEng, name, eng = "", type = "", extra = {}) => {
      const item = { table, tableEng, tableDef: "", pk: "", name, eng, domain: "", type, notNull: "0", def: "-", desc: "", notes: "", ...extra };
      if (item.notes && item.notes !== item.desc) item.desc = item.desc ? `${item.desc} (${item.notes})` : item.notes;
      return item;
    };
    rows = [
      row("정산", "TB_STL", "주문번호", "", "", { pk: "Y", desc: "주문번호", notes: "상위키 (주문)" }),
      row("정산", "TB_STL", "정산메모", "STL_MEMO", "VARCHAR(500)", { desc: "메모" }),
      row("정산", "TB_STL", "주문금액"),
      row("주문", "TB_ORD", "주문일자"),
      row("정산", "TB_STL", "정산비고", "STL_MEMO", "VARCHAR(100)"),
      row("주문내역", "tb_ord", "주문번호"),
    ];
    $("#uploadResult").hidden = false;
    $("#uploadMessage").hidden = true;
    check();
  });
  $("#recheck").addEventListener("click", check);
  /* 2026-11-29 18:34 점검 결과의 오류 행만 엑셀로 내려받기 */
  $("#downloadErrors").addEventListener("click", () => alert(`[시안] 오류 ${rows.filter((r) => r.state === "오류").length}건의 목록을 엑셀로 내려받습니다.`));
  $("#errorOnly").addEventListener("change", render);
  $("#saveDraftUpload").addEventListener("click", () => done("임시저장"));
  $("#saveUpload").addEventListener("click", () => {
    const blocked = rows.filter((r) => terms[r.name]?.unusable).map((r) => `"${r.name}"`);
    $("#uploadMessage").hidden = !blocked.length;
    $("#uploadMessage").textContent = `${[...new Set(blocked)].join(", ")} 용어가 사용 불가 상태여서 등록할 수 없습니다. 다른 용어로 바꾸세요.`;
    if (blocked.length) return;
    if (!confirm("테이블을 등록할까요?")) return;
    done("등록");
  });

  if (new URLSearchParams(location.search).get("upload")) $("#uploadDialog").showModal();
})();
