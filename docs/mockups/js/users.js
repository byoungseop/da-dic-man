/* 2026-11-29 01:36 사용자 목록·상세(SC-70·71) 시안 추가 */
(() => {
  const $ = (selector) => document.querySelector(selector);
  const myCompany = "샘플회사";
  const member = (company, role, start, end) => ({ company, role, start, end });
  const users = [
    { id: "kimm", name: "김모델", locked: false, members: [member("샘플회사", "USER", "2026-06-01", "2027-03-31"), member("협력회사", "USER", "2026-09-01", "2027-02-28")] },
    { id: "leed", name: "이개발", locked: true, members: [member("샘플회사", "USER", "2026-07-01", "2026-12-31")] },
    { id: "parkda", name: "박다에", locked: false, members: [member("샘플회사", "APPROVER", "2026-01-01", "2027-12-31")] },
    { id: "choid", name: "최개발", locked: false, members: [member("협력회사", "USER", "2026-06-01", "2027-06-30")] },
  ];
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

  const renderMembers = () => {
    $("#memberRows").replaceChildren();
    visibleMembers(current).forEach((m) => {
      const row = $("#memberRows").insertRow();
      const end = document.createElement("input");
      end.type = "date";
      end.value = m.end;
      [m.company, m.role, m.start, end].forEach((v) => cell(row, v));
      cell(row, button("기간 연장", () => {
        if (!end.value || end.value <= m.end) return alert("현재 종료일 이후의 날짜를 입력하세요.");
        if (!confirm(`${m.company} 종료일을 ${end.value} 로 연장할까요?`)) return;
        m.end = end.value;
        renderMembers();
        render();
      }));
      cell(row, button("연결 해제", () => {
        if (!confirm(`${current.name} 님의 ${m.company} 연결을 해제할까요? 계정과 이력은 보존합니다.`)) return;
        current.members = current.members.filter((x) => x !== m);
        renderMembers();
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

  const render = () => {
    const name = $("#searchName").value.trim();
    const found = users.filter((u) => (u.name.includes(name) || u.id.includes(name)) && (isAdmin() || visibleMembers(u).length));
    $("#count").textContent = `${found.length}건`;
    $("#userRows").replaceChildren();
    found.forEach((u) => {
      const row = $("#userRows").insertRow();
      const link = document.createElement("a");
      link.href = "#";
      link.textContent = u.name;
      link.addEventListener("click", (event) => { event.preventDefault(); open(u); });
      const members = visibleMembers(u);
      [link, u.id, members.map((m) => `${m.company}(${m.role})`).join(", ") || "-", members.map((m) => m.end).join(", ") || "-", state(u)].forEach((v) => cell(row, v));
    });
    if (!found.length) cell($("#userRows").insertRow(), "조회 결과가 없습니다.").colSpan = 5;
  };

  $("#search").addEventListener("click", render);
  $("#role").addEventListener("change", render);
  $("#reset").addEventListener("click", () => {
    if (confirm(`${current.name} 님의 비밀번호를 초기화할까요?`)) alert("[시안] 초기화합니다. 첫 로그인 때 변경을 강제합니다.");
  });
  $("#unlock").addEventListener("click", () => {
    if (!confirm(`${current.name} 님의 잠금을 해제할까요?`)) return;
    current.locked = false;
    $("#unlock").disabled = true;
    render();
  });
  render();
})();
