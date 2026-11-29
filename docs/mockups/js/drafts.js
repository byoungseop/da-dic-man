/* 2026-11-29 01:36 임시저장 관리(SC-47) 시안 추가 */
(() => {
  const $ = (selector) => document.querySelector(selector);
  const today = new Date("2026-11-29");
  let drafts = [
    { id: "return-request", name: "반품요청", kind: "신규 임시저장", worker: "홍길동", saved: "2026-11-25" },
    { id: "return", name: "반품", kind: "신규 임시저장", worker: "김모델", saved: "2026-11-18" },
    { id: "order", name: "주문", kind: "수정 중", worker: "홍길동", saved: "2026-11-27" },
    { id: "delivery", name: "배송", kind: "수정 중", worker: "김모델", saved: "2026-11-26" },
  ];

  /* 2026-11-29 12:34 같은 회사의 유효한 USER·APPROVER 예시 */
  const members = [["홍길동", "hong", "USER"], ["김모델", "kimm", "USER"], ["이개발", "leed", "USER"], ["박다에", "parkda", "APPROVER"]];
  const withId = (name) => `${name}(${members.find((m) => m[0] === name)[1]})`;
  let current = null;

  const cell = (row, content) => {
    const td = row.insertCell();
    td.append(content);
    return td;
  };
  const days = (draft) => Math.floor((today - new Date(draft.saved)) / 86400000);

  const action = (draft) => {
    const el = document.createElement("button");
    const isNew = draft.kind === "신규 임시저장";
    el.textContent = isNew ? "삭제" : "수정 취소";
    el.className = "danger";
    /* 2026-11-29 01:44 신규 임시저장은 경과 기간과 관계없이 삭제 */
    el.addEventListener("click", () => {
      const question = isNew ? `"${draft.name}" 임시저장본을 삭제할까요?` : `"${draft.name}" 임시 수정본을 버리고 등록 상태로 되돌릴까요?`;
      if (!confirm(question)) return;
      drafts = drafts.filter((d) => d !== draft);
      render();
    });
    return el;
  };

  const openWorker = (draft) => {
    current = draft;
    $("#workerTable").textContent = draft.name;
    $("#oldWorker").value = withId(draft.worker);
    $("#newWorker").replaceChildren(new Option("선택", ""), ...members.filter((m) => m[0] !== draft.worker).map(([name, id, role]) => new Option(`${name}(${id}) ${role}`, name)));
    $("#workerReason").value = "";
    $("#workerMissing").hidden = true;
    $("#workerDialog").showModal();
  };

  const actions = (draft) => {
    const box = document.createElement("div");
    box.className = "row";
    const change = document.createElement("button");
    change.textContent = "사용자 변경";
    change.addEventListener("click", () => openWorker(draft));
    box.append(change, action(draft));
    return box;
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
    const worker = $("#searchWorker").value.trim();
    const found = drafts.filter((d) => d.worker.includes(worker) && (!$("#onlyOld").checked || days(d) >= 7));
    $("#count").textContent = `${found.length}건`;
    $("#draftRows").replaceChildren();
    paged(found).forEach((d) => {
      const row = $("#draftRows").insertRow();
      const link = document.createElement("a");
      link.href = `table-detail.html?id=${d.id}&view=draft`;
      link.textContent = d.name;
      link.dataset.popup = "";
      ["상생협업포털", link, d.kind, d.worker, `${days(d)}일`, actions(d)].forEach((v) => cell(row, v));
    });
    if (!found.length) cell($("#draftRows").insertRow(), "조회 결과가 없습니다.").colSpan = 6;
  };

  $("#search").addEventListener("click", () => { page = 1; render(); });
  $("#pageSize").addEventListener("change", () => { page = 1; render(); });
  $("#prevPage").addEventListener("click", () => { page -= 1; render(); });
  $("#nextPage").addEventListener("click", () => { page += 1; render(); });
  $("#saveWorker").addEventListener("click", () => {
    const worker = $("#newWorker").value;
    const missing = !worker || !$("#workerReason").value.trim();
    $("#workerMissing").hidden = !missing;
    if (missing) return;
    if (!confirm(`"${current.name}" 임시저장의 작업 사용자를 ${withId(worker)}(으)로 변경할까요?`)) return;
    current.worker = worker;
    $("#workerDialog").close();
    render();
  });
  render();
})();
