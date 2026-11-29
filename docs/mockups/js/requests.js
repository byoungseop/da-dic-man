/* 2026-11-29 01:36 내 신청(SC-60)·내 승인(SC-61)·신청 상세(SC-62) 시안 추가 */
(() => {
  /* 2026-11-29 17:58 엑셀 열 이름에 맞춰 분류어여부로 변경 */
  const $ = (selector) => document.querySelector(selector);
  const mine = Boolean($("#myRows"));
  const request = (company, kind, target, user, date, state, reason, changes, extra = {}) => ({ company, kind, target, user, date, state, reason, changes, handler: "", rejectReason: "", ...extra });
  const requests = mine
    ? [
      request("샘플회사", "용어", "배송희망일자", "홍길동", "2026-11-26", "대기", "배송 화면에 희망일자 컬럼 추가", [["용어", "배송희망일자 (DLV_HOPE_DT), 도메인 일자_dt"]]),
      request("협력회사", "단어", "희망", "홍길동", "2026-11-24", "승인", "신규 용어 구성에 필요", [["단어", "희망 (HOPE), 분류어여부 N"]], { handler: "박다에", handled: "2026-11-25" }),
      request("샘플회사", "용어", "주문메모", "홍길동", "2026-11-20", "반려", "주문 테이블 메모 컬럼", [["용어", "주문메모 (ORD_MEMO), 도메인 명_vc128"]], { handler: "박다에", handled: "2026-11-21", rejectReason: "'주문비고' 용어를 사용하세요.", words: "주문 메모", domain: "명_vc128" }),
      request("협력회사2", "회사 추가", "협력회사2 / USER", "홍길동", "2026-11-18", "대기", "", [["롤", "USER"], ["유효 기간", "2026-12-01 ~ 2027-05-31"]]),
    ]
    : [
      request("샘플회사", "용어(도메인 함께)", "반품사유코드", "김모델", "2026-11-27", "대기", "반품 사유를 코드로 관리", [["도메인", "반품사유코드, 코드/코드, VARCHAR(2)"], ["용어", "반품사유코드 (RTN_RSN_CD)"]]),
      request("샘플회사", "가입", "이개발", "이개발", "2026-11-27", "대기", "", [["요청 롤", "USER"]], { role: "USER", start: "2026-12-01", end: "2027-03-31" }),
      request("샘플회사", "가입", "박설계", "박설계", "2026-11-26", "대기", "", [["요청 롤", "APPROVER"]], { role: "APPROVER", start: "2026-12-01", end: "2027-03-31" }),
      request("샘플회사", "기간 연장", "최개발 / USER", "최개발", "2026-11-25", "대기", "", [["롤", "USER"]], { role: "USER", start: "2026-06-01", end: "2027-06-30" }),
      /* 2026-11-29 17:25 일괄 승인 실패 확인용 예시 */
      request("샘플회사", "단어", "수령", "최개발", "2026-11-28", "대기", "수령 확인 컬럼 추가", [["단어", "수령 (RCPT), 분류어여부 N"]], { fail: "같은 이름의 단어가 이미 등록되었습니다." }),
      /* 2026-11-29 12:34 정렬·처리일 확인용 처리 완료 예시 */
      request("샘플회사", "용어", "배송메모", "김모델", "2026-11-24", "승인", "배송 테이블 메모 컬럼", [["용어", "배송메모 (DLV_MEMO)"]], { handled: "2026-11-26" }),
      request("샘플회사", "단어", "담당", "최개발", "2026-11-10", "반려", "신규 용어 구성에 필요", [["단어", "담당 (CHRG), 분류어여부 N"]], { handled: "2026-11-12", rejectReason: "'담당자' 단어를 사용하세요." }),
    ];
  /* 2026-11-29 17:35 페이지당 건수 선택 */
  const pageSize = () => Number($("#pageSize").value);
  let page = 1;
  let current = null;
  /* 2026-11-29 17:25 일괄 처리를 위한 선택(현재 페이지) */
  let selected = new Set();
  let bulk = false;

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
  /* 2026-11-29 12:34 동명이인 확인용 이름(아이디) 표시, 종류 분류, 정렬 순서, 기간 */
  const userIds = { 김모델: "kimm", 이개발: "leed", 박설계: "parks", 최개발: "choid" };
  const withId = (name) => `${name}(${userIds[name]})`;
  const targetText = (item) => (!mine && isMember(item) ? item.target.replace(item.user, withId(item.user)) : item.target);
  const category = (item) => (isMember(item) ? "사용자" : "표준");
  const order = (item) => (mine ? { 반려: 0, 대기: 1, 승인: 2, 취소: 3 }[item.state] : Number(item.state !== "대기"));
  const alwaysShown = (item) => item.state === "대기" || (mine && item.state === "반려");
  const today = "2026-11-29";
  const daysBefore = (period) => {
    const date = new Date(today);
    if (period === "week") date.setUTCDate(date.getUTCDate() - 7);
    else date.setUTCMonth(date.getUTCMonth() - Number(period));
    return date.toISOString().slice(0, 10);
  };
  const inPeriod = (item) => {
    if (alwaysShown(item)) return true;
    const base = mine ? "date" : document.querySelector("[name=periodBase]:checked").value;
    const value = item[base] || "";
    return (!$("#from").value || value >= $("#from").value) && (!$("#to").value || value <= $("#to").value);
  };

  const roleChoices = (item) => {
    if (role() === "ADMIN") return ["USER", "APPROVER"];
    return item.role === "APPROVER" ? [] : ["USER"];
  };

  const open = (item) => {
    current = item;
    $("#detailTitle").textContent = `${item.kind} 신청 상세`;
    $("#info").replaceChildren();
    const info = [["회사", item.company], ["대상", targetText(item)], ["신청자", mine ? item.user : withId(item.user)], ["신청일", item.date], ["상태", item.state], ...item.changes];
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
      /* 2026-11-29 19:07 부여할 수 있는 롤이 없으면 부여 롤 칸 숨김 */
      $("#grantRole").hidden = !choices.length;
      $("#grantRole").previousElementSibling.hidden = !choices.length;
      $("#grantRole").replaceChildren(...choices.map((name) => new Option(name)));
      if (choices.includes(item.role)) $("#grantRole").value = item.role;
      $("#grantStart").value = item.start || "";
      $("#grantEnd").value = item.end || "";
      $("#blocked").hidden = !(member && !choices.length);
      $("#approve").hidden = !waiting || (member && !choices.length);
      /* 2026-11-29 17:25 승인할 수 없는 요청은 반려도 숨김 */
      $("#reject").hidden = !waiting || (member && !choices.length);
    }
    $("#detailDialog").showModal();
  };

  const render = () => {
    const state = $("#searchState").value;
    const kind = $("#searchKind").value;
    const found = requests.filter((r) => (!state || r.state === state) && (!kind || category(r) === kind) && inPeriod(r))
      .sort((a, b) => order(a) - order(b) || a.date.localeCompare(b.date));
    const body = $(mine ? "#myRows" : "#approvalRows");
    $("#count").textContent = `${found.length}건`;
    body.replaceChildren();
    selected = new Set();
    if (!mine) $("#checkAll").checked = false;
    const pages = Math.max(1, Math.ceil(found.length / pageSize()));
    page = Math.min(page, pages);
    $("#pageInfo").textContent = `${page} / ${pages}`;
    $("#prevPage").disabled = page === 1;
    $("#nextPage").disabled = page === pages;
    found.slice((page - 1) * pageSize(), page * pageSize()).forEach((item) => {
      const row = body.insertRow();
      const link = document.createElement("a");
      link.href = "#";
      link.textContent = targetText(item);
      link.addEventListener("click", (event) => { event.preventDefault(); open(item); });
      const values = mine
        ? [item.company, item.kind, link, item.date, badge(item.state), item.handler || "-"]
        : [item.kind, link, withId(item.user), item.date, badge(item.state), item.handled || "-"];
      if (!mine) {
        /* 2026-11-29 17:25 대기 건만 선택 */
        const check = document.createElement("input");
        check.type = "checkbox";
        check.className = "pick";
        /* 2026-11-29 19:32 사용자 신청은 일괄 처리하지 않음(상세에서 처리) */
        check.disabled = item.state !== "대기" || isMember(item);
        check.addEventListener("change", () => { if (check.checked) selected.add(item); else selected.delete(item); });
        values.unshift(check);
      }
      values.forEach((v) => cell(row, v));
    });
    if (!found.length) cell(body.insertRow(), "조회 결과가 없습니다.").colSpan = mine ? 6 : 7;
  };

  const finish = () => {
    $("#detailDialog").close();
    render();
  };

  $("#search").addEventListener("click", () => {
    if ($("#from").value && $("#to").value && $("#from").value > $("#to").value) return alert("기간을 확인하세요.");
    page = 1;
    render();
  });
  /* 기간 버튼은 일자만 채우고 조회는 "조회" 버튼으로 */
  document.querySelectorAll("[data-period]").forEach((el) => el.addEventListener("click", () => {
    $("#from").value = daysBefore(el.dataset.period);
    $("#to").value = today;
  }));
  $("#from").value = daysBefore("week");
  $("#to").value = today;
  $("#pageSize").addEventListener("change", () => { page = 1; render(); });
  $("#prevPage").addEventListener("click", () => { page -= 1; render(); });
  $("#nextPage").addEventListener("click", () => { page += 1; render(); });

  if (mine) {
    $("#cancelRequest").addEventListener("click", () => {
      if (!confirm("신청을 취소할까요?")) return;
      current.state = "취소";
      current.handled = today;
      finish();
    });
    /* 2026-11-29 17:25 재신청은 기존 신청 화면을 사용 */
    $("#retry").addEventListener("click", () => {
      if (isMember(current)) {
        top.location.href = "profile.html";
        return;
      }
      const target = { 단어: "word.html", 도메인: "domain.html" }[current.kind] || "term.html";
      const params = new URLSearchParams({ retry: current.words || current.target, domain: current.domain || "", reason: current.reason });
      top.location.href = `${target}?${params}`;
    });
  } else {
    $("#approve").addEventListener("click", () => {
      if (isMember(current) && (!$("#grantStart").value || !$("#grantEnd").value || $("#grantStart").value > $("#grantEnd").value)) {
        alert("유효 기간을 확인하세요.");
        return;
      }
      if (!confirm("승인할까요?")) return;
      /* 2026-11-29 18:07 일괄 승인과 같은 사유로 실패 */
      if (current.fail) {
        alert(`[시안] 승인 실패: ${current.fail}`);
        return;
      }
      current.state = "승인";
      current.handled = today;
      finish();
    });
    const openReason = (title) => {
      $("#reasonTitle").textContent = title;
      $("#reason").value = "";
      $("#reasonMissing").hidden = true;
      $("#reasonDialog").showModal();
    };
    $("#reject").addEventListener("click", () => { bulk = false; openReason("반려"); });
    /* 2026-11-29 19:32 선택한 표준 신청의 일괄 승인·반려 */
    const handleAll = (state, rejectReason) => {
      const targets = [...selected];
      const failed = [];
      targets.forEach((item) => {
        const problem = state === "승인" && item.fail;
        if (problem) {
          failed.push(`- ${targetText(item)}: ${problem}`);
          return;
        }
        Object.assign(item, { state, handled: today, rejectReason });
      });
      render();
      alert([`[시안] ${state} ${targets.length - failed.length}건, 실패 ${failed.length}건`, ...failed].join("\n"));
    };
    $("#bulkApprove").addEventListener("click", () => {
      if (!selected.size) return alert("선택한 건이 없습니다.");
      if (!confirm(`선택한 ${selected.size}건을 승인할까요?`)) return;
      handleAll("승인", "");
    });
    $("#bulkReject").addEventListener("click", () => {
      if (!selected.size) return alert("선택한 건이 없습니다.");
      bulk = true;
      openReason(`선택한 ${selected.size}건 반려`);
    });
    $("#checkAll").addEventListener("change", () => {
      document.querySelectorAll(".pick:not(:disabled)").forEach((el) => {
        el.checked = $("#checkAll").checked;
        el.dispatchEvent(new Event("change"));
      });
    });
    $("#role").addEventListener("change", render);
    $("#saveReason").addEventListener("click", () => {
      $("#reasonMissing").hidden = Boolean($("#reason").value.trim());
      if (!$("#reason").value.trim()) return;
      if (bulk) {
        $("#reasonDialog").close();
        handleAll("반려", $("#reason").value.trim());
        return;
      }
      current.state = "반려";
      current.handled = today;
      current.rejectReason = $("#reason").value.trim();
      $("#reasonDialog").close();
      finish();
    });
  }

  render();
  /* 2026-11-29 09:11 포털에서 지정한 신청의 상세 열기 */
  const wanted = requests.find((r) => r.target === new URLSearchParams(location.search).get("detail"));
  if (wanted) open(wanted);
})();
