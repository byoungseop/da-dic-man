/* 2026-11-29 01:36 내 신청(SC-60)·내 승인(SC-61)·신청 상세(SC-62) 시안 추가 */
(() => {
  const $ = (selector) => document.querySelector(selector);
  const mine = Boolean($("#myRows"));
  const request = (company, kind, target, user, date, state, reason, changes, extra = {}) => ({ company, kind, target, user, date, state, reason, changes, handler: "", rejectReason: "", ...extra });
  const requests = mine
    ? [
      request("샘플회사", "용어", "배송희망일자", "홍길동", "2026-11-26", "대기", "배송 화면에 희망일자 컬럼 추가", [["용어", "배송희망일자 (DLV_HOPE_DT), 도메인 일자_dt"]]),
      request("협력회사", "단어", "희망", "홍길동", "2026-11-24", "승인", "신규 용어 구성에 필요", [["단어", "희망 (HOPE), 일반어"]], { handler: "박다에" }),
      request("샘플회사", "용어", "주문메모", "홍길동", "2026-11-20", "반려", "주문 테이블 메모 컬럼", [["용어", "주문메모 (ORD_MEMO), 도메인 명_vc128"]], { handler: "박다에", rejectReason: "'주문비고' 용어를 사용하세요." }),
      request("협력회사2", "회사 추가", "협력회사2 / USER", "홍길동", "2026-11-18", "대기", "", [["롤", "USER"], ["유효 기간", "2026-12-01 ~ 2027-05-31"]]),
    ]
    : [
      request("샘플회사", "용어(도메인 함께)", "반품사유코드", "김모델", "2026-11-27", "대기", "반품 사유를 코드로 관리", [["도메인", "반품사유코드, 코드/코드, VARCHAR(2)"], ["용어", "반품사유코드 (RTN_RSN_CD)"]]),
      request("샘플회사", "가입", "이개발", "이개발", "2026-11-27", "대기", "", [["요청 롤", "USER"]], { role: "USER", start: "2026-12-01", end: "2027-03-31" }),
      request("샘플회사", "가입", "박설계", "박설계", "2026-11-26", "대기", "", [["요청 롤", "APPROVER"]], { role: "APPROVER", start: "2026-12-01", end: "2027-03-31" }),
      request("샘플회사", "기간 연장", "최개발 / USER", "최개발", "2026-11-25", "대기", "", [["롤", "USER"]], { role: "USER", start: "2026-06-01", end: "2027-06-30" }),
    ];
  const pageSize = 3;
  let page = 1;
  let current = null;

  const cell = (row, content) => {
    const td = row.insertCell();
    td.append(content);
    return td;
  };
  const badge = (text) => {
    const el = document.createElement("span");
    el.className = `badge ${{ 대기: "warn", 승인: "ok", 반려: "bad", 취소: "" }[text]}`;
    el.textContent = text;
    return el;
  };
  const isMember = (item) => ["가입", "회사 추가", "기간 연장"].includes(item.kind);
  const role = () => document.body.dataset.role;

  const roleChoices = (item) => {
    if (role() === "ADMIN") return ["USER", "APPROVER"];
    return item.role === "APPROVER" ? [] : ["USER"];
  };

  const open = (item) => {
    current = item;
    $("#detailTitle").textContent = `${item.kind} 신청 상세`;
    $("#info").replaceChildren();
    const info = [["회사", item.company], ["대상", item.target], ["신청자", item.user], ["신청일", item.date], ["상태", item.state], ...item.changes];
    if (item.reason) info.push(["신청사유", item.reason]);
    if (item.rejectReason) info.push(["반려 사유", item.rejectReason]);
    info.forEach(([label, value]) => {
      const key = document.createElement("span");
      key.textContent = label;
      const text = document.createElement("div");
      text.textContent = value;
      $("#info").append(key, text);
    });
    const waiting = item.state === "대기";
    if (mine) {
      $("#cancelRequest").hidden = !waiting;
      $("#retry").hidden = item.state !== "반려";
    } else {
      const member = waiting && isMember(item);
      const choices = roleChoices(item);
      $("#grant").hidden = !member;
      $("#grantRole").replaceChildren(...choices.map((name) => new Option(name)));
      if (choices.includes(item.role)) $("#grantRole").value = item.role;
      $("#grantStart").value = item.start || "";
      $("#grantEnd").value = item.end || "";
      $("#blocked").hidden = !(member && !choices.length);
      $("#approve").hidden = !waiting || (member && !choices.length);
      $("#reject").hidden = !waiting;
    }
    $("#detailDialog").showModal();
  };

  const render = () => {
    const state = $("#searchState").value;
    const found = requests.filter((r) => !state || r.state === state);
    const body = $(mine ? "#myRows" : "#approvalRows");
    $("#count").textContent = `${found.length}건`;
    body.replaceChildren();
    const pages = Math.max(1, Math.ceil(found.length / pageSize));
    page = Math.min(page, pages);
    $("#pageInfo").textContent = `${page} / ${pages}`;
    $("#prevPage").disabled = page === 1;
    $("#nextPage").disabled = page === pages;
    found.slice((page - 1) * pageSize, page * pageSize).forEach((item) => {
      const row = body.insertRow();
      const link = document.createElement("a");
      link.href = "#";
      link.textContent = item.target;
      link.addEventListener("click", (event) => { event.preventDefault(); open(item); });
      const values = mine
        ? [item.company, item.kind, link, item.date, badge(item.state), item.handler || "-"]
        : [item.kind, link, item.user, item.date, badge(item.state)];
      values.forEach((v) => cell(row, v));
    });
    if (!found.length) cell(body.insertRow(), "조회 결과가 없습니다.").colSpan = mine ? 6 : 5;
  };

  const finish = () => {
    $("#detailDialog").close();
    render();
  };

  $("#search").addEventListener("click", () => { page = 1; render(); });
  $("#prevPage").addEventListener("click", () => { page -= 1; render(); });
  $("#nextPage").addEventListener("click", () => { page += 1; render(); });

  if (mine) {
    $("#cancelRequest").addEventListener("click", () => {
      if (!confirm("신청을 취소할까요?")) return;
      current.state = "취소";
      finish();
    });
    $("#retry").addEventListener("click", () => alert("[시안] 반려된 내용을 담아 신청 화면을 다시 엽니다."));
  } else {
    $("#approve").addEventListener("click", () => {
      if (isMember(current) && (!$("#grantStart").value || !$("#grantEnd").value || $("#grantStart").value > $("#grantEnd").value)) {
        alert("유효 기간을 확인하세요.");
        return;
      }
      if (!confirm("승인할까요?")) return;
      current.state = "승인";
      finish();
    });
    $("#reject").addEventListener("click", () => {
      $("#reason").value = "";
      $("#reasonMissing").hidden = true;
      $("#reasonDialog").showModal();
    });
    $("#saveReason").addEventListener("click", () => {
      $("#reasonMissing").hidden = Boolean($("#reason").value.trim());
      if (!$("#reason").value.trim()) return;
      current.state = "반려";
      current.rejectReason = $("#reason").value.trim();
      $("#reasonDialog").close();
      finish();
    });
  }

  render();
})();
