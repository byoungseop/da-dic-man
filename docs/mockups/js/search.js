/* 2026-11-29 01:36 통합검색(SC-20) 시안 추가 */
(() => {
  const $ = (selector) => document.querySelector(selector);
  const words = [["주문", "ORD", "Order"], ["번호", "NO", "Number"], ["일자", "DT", "Date"], ["고객", "CUST", "Customer"], ["명", "NM", "Name"], ["금액", "AMT", "Amount"]];
  const domains = [["번호_vc20", "번호/ID", "VARCHAR(20)"], ["일자_dt", "날짜/시간", "DATE"], ["명_vc128", "명칭/설명", "VARCHAR(128)"], ["금액_n15", "금액/숫자", "NUMERIC(15)"]];
  const terms = [
    { name: "주문번호", eng: "ORD_NO", domain: "번호_vc20", state: "사용", words: ["주문", "번호"], usage: [["상생협업포털", "주문", "주문번호"], ["상생협업포털", "배송", "주문번호"]] },
    { name: "주문일자", eng: "ORD_DT", domain: "일자_dt", state: "사용", words: ["주문", "일자"], usage: [["상생협업포털", "주문", "주문일자"]] },
    { name: "고객명", eng: "CUST_NM", domain: "명_vc128", state: "사용", words: ["고객", "명"], usage: [] },
    { name: "주문금액", eng: "ORD_AMT", domain: "금액_n15", state: "사용 불가", words: ["주문", "금액"], usage: [] },
  ];

  const cell = (row, content) => {
    const td = row.insertCell();
    td.append(content);
    return td;
  };

  const showUsage = (name, heads, rows) => {
    $("#usageName").textContent = name;
    $("#usageHead").replaceChildren(...heads.map((h) => Object.assign(document.createElement("th"), { textContent: h })));
    $("#usageRows").replaceChildren();
    rows.forEach((values) => {
      const row = $("#usageRows").insertRow();
      values.forEach((v) => cell(row, v));
    });
    if (!rows.length) cell($("#usageRows").insertRow(), "사용처가 없습니다.").colSpan = 3;
    $("#usageDialog").showModal();
  };

  // 단어·도메인은 용어를, 용어는 컬럼을 사용처로 보여 준다(R-S-19)
  const termUsage = (found) => found.map((t) => [t.name, t.eng, t.state]);

  const fill = (selector, items, columns) => {
    const body = $(selector);
    body.replaceChildren();
    items.forEach((item) => {
      const { values, usage } = columns(item);
      const row = body.insertRow();
      values.forEach((v) => cell(row, v));
      const button = document.createElement("button");
      button.textContent = "사용처";
      button.addEventListener("click", usage);
      cell(row, button);
    });
    if (!items.length) cell(body.insertRow(), "검색 결과가 없습니다.").colSpan = 4;
    $(`${selector}Count`).textContent = `${items.length}건`;
  };

  const search = () => {
    const keyword = $("#keyword").value.trim().toUpperCase();
    const has = (...values) => values.some((v) => v.toUpperCase().includes(keyword));
    fill("#word", words.filter(([name, abbr, full]) => has(name, abbr, full)), ([name, abbr, full]) => ({
      values: [name, abbr, full],
      usage: () => showUsage(name, ["용어명", "영문명", "상태"], termUsage(terms.filter((t) => t.words.includes(name)))),
    }));
    fill("#domain", domains.filter(([name]) => has(name)), ([name, group, format]) => ({
      values: [name, group, format],
      usage: () => showUsage(name, ["용어명", "영문명", "상태"], termUsage(terms.filter((t) => t.domain === name))),
    }));
    fill("#term", terms.filter((t) => has(t.name, t.eng)), (t) => ({
      values: [t.name, t.eng, t.state],
      usage: () => showUsage(t.name, ["시스템", "테이블", "컬럼"], t.usage),
    }));
  };

  $("#searchForm").addEventListener("submit", (event) => { event.preventDefault(); search(); });
  search();
})();
