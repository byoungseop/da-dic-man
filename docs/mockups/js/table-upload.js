/* 2026-11-29 01:36 테이블 엑셀 업로드(SC-45) 시안 추가 */
(() => {
  const $ = (selector) => document.querySelector(selector);
  const terms = {
    주문번호: { eng: "ORD_NO", type: "VARCHAR(20)" },
    주문일자: { eng: "ORD_DT", type: "DATE" },
    고객명: { eng: "CUST_NM", type: "VARCHAR(128)" },
    주문금액: { eng: "ORD_AMT", type: "NUMERIC(15)", unusable: true },
  };
  const existing = ["주문", "배송", "고객", "반품", "반품요청"];
  const keys = ["table", "tableEng", "name", "eng", "type"];
  let rows = [];

  const cell = (row, content) => {
    const td = row.insertCell();
    td.append(content);
    return td;
  };

  const checkRow = (item) => {
    if (!item.table || !item.tableEng || !item.name) return ["오류", "테이블명, 영문 테이블명, 컬럼 논리명은 필수"];
    if (existing.includes(item.table)) return ["오류", "이미 있는 테이블명"];
    if (rows.filter((r) => r.table === item.table && r.name === item.name).length > 1) return ["오류", "컬럼 논리명 중복"];
    const term = terms[item.name];
    if (!term) return ["비표준", "용어문제"];
    item.eng = item.eng || term.eng;
    item.type = item.type || term.type;
    const issues = [];
    if (item.eng !== term.eng) issues.push("물리명문제");
    if (item.type !== term.type) issues.push("타입문제");
    if (term.unusable) issues.push("사용 불가 용어");
    return issues.length ? ["비표준", issues.join(",")] : ["정상", ""];
  };

  const setButtons = (disabled) => {
    $("#saveDraftUpload").disabled = disabled;
    $("#saveUpload").disabled = disabled;
  };

  const render = () => {
    const count = (state) => rows.filter((r) => r.state === state).length;
    $("#uploadSummary").textContent = `전체 ${rows.length}건, 오류 ${count("오류")}건, 비표준 ${count("비표준")}건`;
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
        input.size = 10;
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
    const row = (table, tableEng, name, eng = "", type = "") => ({ table, tableEng, name, eng, type });
    rows = [
      row("정산", "TB_STL", "주문번호"),
      row("정산", "TB_STL", "정산메모", "STL_MEMO", "VARCHAR(500)"),
      row("정산", "TB_STL", "주문금액"),
      row("주문", "TB_ORD", "주문일자"),
    ];
    $("#uploadResult").hidden = false;
    $("#uploadMessage").hidden = true;
    check();
  });
  $("#recheck").addEventListener("click", check);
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
