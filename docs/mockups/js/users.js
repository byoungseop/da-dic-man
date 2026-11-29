/* 2026-11-29 01:36 사용자 목록·상세(SC-70·71) 시안 추가 */
(() => {
  const $ = (selector) => document.querySelector(selector);
  const myCompany = "샘플회사";
  const member = (company, role, start, end) => ({ company, role, start, end });
  /* 2026-11-29 17:20 로그인한 본인(hong)은 목록에서 제외, ADMIN 예시 추가 */
  const me = "hong";
  const users = [
    { id: "hong", name: "홍길동", locked: false, members: [member("샘플회사", "USER", "2026-06-01", "2026-12-31")] },
    { id: "kimop", name: "김운영", locked: false, members: [member("본사", "ADMIN", "2026-01-01", "9999-12-31")] },
    { id: "kimm", name: "김모델", locked: false, members: [member("샘플회사", "USER", "2026-06-01", "2027-03-31"), member("협력회사", "USER", "2026-09-01", "2027-02-28")] },
    { id: "leed", name: "이개발", locked: true, members: [member("샘플회사", "USER", "2026-07-01", "2026-12-31")] },
    { id: "parkda", name: "박다에", locked: false, members: [member("샘플회사", "APPROVER", "2026-01-01", "2027-12-31")] },
    { id: "choid", name: "최개발", locked: false, members: [member("협력회사", "USER", "2026-06-01", "2027-06-30")] },
  ];
  /* 2026-11-29 09:28 마지막 로그인 일시 예시 (빈 값은 로그인한 적 없음) */
  const lastLogins = { kimm: "2026-11-18 17:40", leed: "2026-10-20 09:05", parkda: "2026-11-29 08:30", choid: "", hong: "2026-11-29 08:00", kimop: "2026-11-28 18:10" };
  const today = "2026-11-29";
  let current = null;

  const cell = (row, content) => {
    const td = row.insertCell();
    td.append(content);
    return td;
  };
  const button = (text, onClick) => {
    const el = document.createElement("button");
    el.textContent = text;
    el.addEventListener("click", onClick);
    return el;
  };
  const isAdmin = () => document.body.dataset.role === "ADMIN";
  // APPROVER는 같은 회사의 USER 소속만 다룬다(R-U-19)
  const visibleMembers = (user) => user.members.filter((m) => isAdmin() || (m.company === myCompany && m.role === "USER"));
  const state = (user) => {
    const el = document.createElement("span");
    el.className = `badge ${user.locked ? "bad" : "ok"}`;
    el.textContent = user.locked ? "잠금" : "정상";
    return el;
  };

  /* 2026-11-29 01:44 비밀번호 규칙에 맞는 임시 비밀번호(시안용) */
  const temporaryPassword = () => {
    const pick = (chars) => chars[crypto.getRandomValues(new Uint32Array(1))[0] % chars.length];
    const letters = "abcdefghjkmnpqrstuvwxyz";
    return [pick(letters.toUpperCase()), ...Array.from({ length: 7 }, () => pick(letters)), pick("23456789"), pick("23456789"), pick("!@#$%")].join("");
  };

  const renderMembers = () => {
    $("#memberRows").replaceChildren();
    visibleMembers(current).forEach((m) => {
      const row = $("#memberRows").insertRow();
      const end = document.createElement("input");
      end.type = "date";
      end.value = m.end;
      [m.company, m.role, m.start, end].forEach((v) => cell(row, v));
      /* 2026-11-29 17:20 ADMIN 소속은 기간을 바꾸지 않음 */
      end.disabled = m.role === "ADMIN";
      cell(row, m.role === "ADMIN" ? "" : button("기간 연장", () => {
        if (!end.value || end.value <= m.end) return alert("현재 종료일 이후의 날짜를 입력하세요.");
        if (!confirm(`${m.company} 종료일을 ${end.value} 로 연장할까요?`)) return;
        m.end = end.value;
        renderMembers();
        /* 2026-11-29 09:09 바로 저장한 값은 변경으로 보지 않음 */
        $("#userDialog").dispatchEvent(new Event("saved"));
        render();
      }));
      cell(row, button("연결 해제", () => {
        if (!confirm(`${current.name} 님의 ${m.company} 연결을 해제할까요? 계정과 이력은 보존합니다.`)) return;
        current.members = current.members.filter((x) => x !== m);
        renderMembers();
        $("#userDialog").dispatchEvent(new Event("saved"));
        render();
      }));
    });
    if (!$("#memberRows").rows.length) cell($("#memberRows").insertRow(), "소속이 없습니다.").colSpan = 6;
  };

  const open = (user) => {
    current = user;
    $("#userName").textContent = `${user.name} (${user.id})`;
    $("#unlock").disabled = !user.locked;
    renderMembers();
    $("#userDialog").showModal();
  };

  /* 2026-11-29 09:28 볼 수 있는 소속만 선택지로 표시 */
  const fillFilters = () => {
    const members = users.flatMap(visibleMembers);
    const options = (values) => [new Option("전체", ""), ...values.map((value) => new Option(value))];
    $("#searchCompany").replaceChildren(...options([...new Set(members.map((m) => m.company))]));
    $("#searchRole").replaceChildren(...options(isAdmin() ? ["USER", "APPROVER", "ADMIN"] : ["USER"]));
  };
  const daysBefore = (period) => {
    const date = new Date(today);
    if (period === "week") date.setUTCDate(date.getUTCDate() - 7);
    else date.setUTCMonth(date.getUTCMonth() - Number(period));
    return date.toISOString().slice(0, 10);
  };

  /* 2026-11-29 17:35 페이지당 건수 선택 */
  let page = 1;
  const pageSize = () => Number($("#pageSize").value);
  const paged = (found) => {
    const pages = Math.max(1, Math.ceil(found.length / pageSize()));
    page = Math.min(page, pages);
    $("#pageInfo").textContent = `${page} / ${pages}`;
    $("#prevPage").disabled = page === 1;
    $("#nextPage").disabled = page === pages;
    return found.slice((page - 1) * pageSize(), page * pageSize());
  };

  const render = () => {
    const name = $("#searchName").value.trim();
    const company = $("#searchCompany").value;
    const role = $("#searchRole").value;
    const since = $("#onlyIdle").checked ? $("#searchSince").value : "";
    // 회사와 롤은 같은 소속에서 함께 맞아야 함
    const matchesMember = (u) => (!company && !role) || visibleMembers(u).some((m) => (!company || m.company === company) && (!role || m.role === role));
    const found = users.filter((u) => u.id !== me && (u.name.includes(name) || u.id.includes(name)) && (isAdmin() || visibleMembers(u).length)
      && matchesMember(u) && (!since || (lastLogins[u.id] || "") < since));
    $("#count").textContent = `${found.length}건`;
    $("#userRows").replaceChildren();
    paged(found).forEach((u) => {
      const row = $("#userRows").insertRow();
      const link = document.createElement("a");
      link.href = "#";
      link.textContent = u.name;
      link.addEventListener("click", (event) => { event.preventDefault(); open(u); });
      const members = visibleMembers(u);
      [link, u.id, members.map((m) => `${m.company}(${m.role})`).join(", ") || "-", members.map((m) => m.end).join(", ") || "-", lastLogins[u.id] || "-", state(u)].forEach((v) => cell(row, v));
    });
    if (!found.length) cell($("#userRows").insertRow(), "조회 결과가 없습니다.").colSpan = 6;
  };

  /* 2026-11-29 17:20 ADMIN의 사용자 추가 (승인 없이 생성) */
  const passwordRule = /^[A-Za-z](?=.*\d)(?=.*[^A-Za-z0-9\s]).*$/;
  const pendingIds = ["parks"];
  const addMessage = (text) => {
    $("#addMessage").textContent = text;
    $("#addMessage").hidden = !text;
  };
  const addMonth = (iso) => {
    const [year, month, day] = iso.split("-").map(Number);
    const last = new Date(Date.UTC(year, month + 1, 0)).getUTCDate();
    return new Date(Date.UTC(year, month, Math.min(day, last))).toISOString().slice(0, 10);
  };
  $("#newUser").addEventListener("click", () => {
    ["#addName", "#addId", "#addPassword", "#addPassword2"].forEach((s) => { $(s).value = ""; });
    $("#addAdmin").checked = false;
    $("#addMember").hidden = false;
    $("#addCompany").selectedIndex = 0;
    $("#addRole").selectedIndex = 0;
    $("#addStart").value = today;
    $("#addEnd").value = addMonth(today);
    addMessage("");
    $("#addDialog").showModal();
  });
  $("#addAdmin").addEventListener("change", () => { $("#addMember").hidden = $("#addAdmin").checked; });
  $("#saveUser").addEventListener("click", () => {
    if (!isAdmin()) return;
    const name = $("#addName").value.trim();
    const id = $("#addId").value.trim();
    const admin = $("#addAdmin").checked;
    if (!name || !id || !$("#addPassword").value) return addMessage("이름, 아이디, 초기 비밀번호를 입력하세요.");
    if ([...users.map((u) => u.id), ...pendingIds].includes(id.toLowerCase())) return addMessage("이미 사용 중이거나 승인 대기 중인 아이디입니다.");
    if (!passwordRule.test($("#addPassword").value)) return addMessage("비밀번호는 영문자로 시작하고 숫자와 특수문자를 1자 이상 포함해야 합니다.");
    /* 2026-11-29 18:22 초기 비밀번호 확인 */
    if ($("#addPassword").value !== $("#addPassword2").value) return addMessage("초기 비밀번호 확인이 일치하지 않습니다.");
    if (!admin && (!$("#addStart").value || !$("#addEnd").value || $("#addStart").value > $("#addEnd").value)) return addMessage("유효 기간을 확인하세요.");
    if (!confirm(`${name}(${id}) ${admin ? "ADMIN" : $("#addRole").value} 사용자를 추가할까요?`)) return;
    const membership = admin ? member("본사", "ADMIN", today, "9999-12-31") : member($("#addCompany").value, $("#addRole").value, $("#addStart").value, $("#addEnd").value);
    users.push({ id, name, locked: false, members: [membership] });
    $("#addPassword").value = "";
    $("#addPassword2").value = "";
    $("#addDialog").close();
    fillFilters();
    render();
  });

  $("#tempDialog").addEventListener("close", () => { $("#tempPassword").value = ""; });
  /* 2026-11-29 12:50 체크해야 미접속 조건을 사용, 기준일이 없으면 조회하지 않음 */
  $("#search").addEventListener("click", () => {
    if ($("#onlyIdle").checked && !$("#searchSince").value) return alert("미접속 기준일을 입력하세요.");
    page = 1;
    render();
  });
  $("#pageSize").addEventListener("change", () => { page = 1; render(); });
  $("#prevPage").addEventListener("click", () => { page -= 1; render(); });
  $("#nextPage").addEventListener("click", () => { page += 1; render(); });
  $("#onlyIdle").addEventListener("change", () => {
    document.querySelectorAll("#searchSince, [data-period]").forEach((el) => { el.disabled = !$("#onlyIdle").checked; });
  });
  $("#role").addEventListener("change", () => { fillFilters(); render(); });
  /* 2026-11-29 09:28 기간 버튼은 기준일만 채우고 조회는 "조회" 버튼으로 */
  document.querySelectorAll("[data-period]").forEach((el) => el.addEventListener("click", () => { $("#searchSince").value = daysBefore(el.dataset.period); }));
  $("#reset").addEventListener("click", () => {
    if (!confirm(`${current.name} 님의 비밀번호를 초기화할까요?`)) return;
    /* 2026-11-29 01:44 결과 팝업에 임시 비밀번호 표시, 닫으면 지움 */
    $("#tempUser").textContent = `${current.name} (${current.id})`;
    $("#tempPassword").value = temporaryPassword();
    $("#tempDialog").showModal();
  });
  $("#unlock").addEventListener("click", () => {
    if (!confirm(`${current.name} 님의 잠금을 해제할까요?`)) return;
    current.locked = false;
    $("#unlock").disabled = true;
    render();
  });
  fillFilters();
  render();
})();
