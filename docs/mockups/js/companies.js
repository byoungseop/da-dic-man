/* 2026-11-29 01:36 회사 관리(SC-72, 대상 시스템 통합) 시안 추가 */
(() => {
  const $ = (selector) => document.querySelector(selector);
  const myCompany = "SAMPLE";
  const companies = [
    { id: "HQ", name: "본사", systems: [] },
    { id: "SAMPLE", name: "샘플회사", systems: [{ name: "상생협업포털", dbms: "PostgreSQL" }] },
    { id: "PARTNER", name: "협력회사", systems: [{ name: "협력시스템", dbms: "PostgreSQL" }] },
  ];
  let selected = companies[1];
  let editingCompany = null;
  let editingSystem = null;

  const cell = (row, content) => {
    const td = row.insertCell();
    td.append(content);
    return td;
  };
  const link = (text, onClick) => {
    const el = document.createElement("a");
    el.href = "#";
    el.textContent = text;
    el.addEventListener("click", (event) => { event.preventDefault(); onClick(); });
    return el;
  };
  const isAdmin = () => document.body.dataset.role === "ADMIN";
  const show = (selector, text) => {
    $(selector).textContent = text;
    $(selector).hidden = !text;
  };

  const openCompany = (company) => {
    editingCompany = company;
    $("#companyTitle").textContent = company ? "회사 수정" : "회사 등록";
    $("#companyId").value = company ? company.id : "";
    $("#companyId").readOnly = Boolean(company);
    $("#companyName").value = company ? company.name : "";
    show("#companyMessage", "");
    $("#companyDialog").showModal();
  };

  const openSystem = (system) => {
    editingSystem = system;
    $("#systemTitle").textContent = system ? "대상 시스템 수정" : "대상 시스템 등록";
    $("#systemName").value = system ? system.name : "";
    /* 2026-11-29 18:22 수정할 때 시스템명은 고정, DBMS는 저장된 값 표시 */
    $("#systemName").readOnly = Boolean(system);
    $("#systemDbms").value = system ? system.dbms : "PostgreSQL";
    show("#systemMessage", "");
    $("#systemDialog").showModal();
  };

  const render = () => {
    // APPROVER는 같은 회사만 본다(R-M-4)
    const visible = companies.filter((c) => isAdmin() || c.id === myCompany);
    if (!visible.includes(selected)) selected = visible.find((c) => c.id === myCompany);
    $("#companyRows").replaceChildren();
    visible.forEach((c) => {
      const row = $("#companyRows").insertRow();
      const edit = document.createElement("button");
      edit.textContent = "수정";
      edit.className = "m-only";
      edit.addEventListener("click", () => openCompany(c));
      [c.id, link(c.name, () => { selected = c; render(); }), `${c.systems.length}개`, edit].forEach((v) => cell(row, v));
    });
    $("#selectedName").textContent = selected.name;
    $("#systemRows").replaceChildren();
    selected.systems.forEach((s) => {
      const row = $("#systemRows").insertRow();
      [link(s.name, () => openSystem(s)), s.dbms].forEach((v) => cell(row, v));
    });
    if (!selected.systems.length) cell($("#systemRows").insertRow(), "대상 시스템이 없습니다.").colSpan = 2;
  };

  $("#newCompany").addEventListener("click", () => openCompany(null));
  $("#newSystem").addEventListener("click", () => openSystem(null));
  $("#role").addEventListener("change", render);
  $("#saveCompany").addEventListener("click", () => {
    const id = $("#companyId").value.trim();
    const name = $("#companyName").value.trim();
    if (!id || !name) return show("#companyMessage", "회사아이디와 회사명을 입력하세요.");
    if (!editingCompany && companies.some((c) => c.id === id)) return show("#companyMessage", "이미 있는 회사아이디입니다.");
    if (!confirm("저장할까요?")) return;
    if (editingCompany) editingCompany.name = name;
    else companies.push({ id, name, systems: [] });
    $("#companyDialog").close();
    render();
  });
  $("#saveSystem").addEventListener("click", () => {
    const name = $("#systemName").value.trim();
    if (!name) return show("#systemMessage", "시스템명을 입력하세요.");
    if (selected.systems.some((s) => s !== editingSystem && s.name === name)) return show("#systemMessage", "이미 있는 시스템명입니다.");
    if (!confirm("저장할까요?")) return;
    if (editingSystem) editingSystem.dbms = $("#systemDbms").value;
    else selected.systems.push({ name, dbms: $("#systemDbms").value });
    $("#systemDialog").close();
    render();
  });
  render();
})();
