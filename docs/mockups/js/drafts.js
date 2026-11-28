/* 2026-11-29 01:36 임시저장 관리(SC-47) 시안 추가 */
(() => {
  const $ = (selector) => document.querySelector(selector);
  const today = new Date("2026-11-29");
  let drafts = [
    { name: "반품요청", kind: "신규 임시저장", worker: "홍길동", saved: "2026-11-25" },
    { name: "반품", kind: "신규 임시저장", worker: "김모델", saved: "2026-11-18" },
    { name: "주문", kind: "수정 중", worker: "홍길동", saved: "2026-11-27" },
    { name: "배송", kind: "수정 중", worker: "김모델", saved: "2026-11-26" },
  ];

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
    el.disabled = isNew && days(draft) < 7;
    if (el.disabled) el.title = "마지막 저장 후 1주가 지나야 삭제할 수 있습니다.";
    el.addEventListener("click", () => {
      const question = isNew ? `"${draft.name}" 임시저장본을 삭제할까요?` : `"${draft.name}" 임시 수정본을 버리고 등록 상태로 되돌릴까요?`;
      if (!confirm(question)) return;
      drafts = drafts.filter((d) => d !== draft);
      render();
    });
    return el;
  };

  const render = () => {
    const worker = $("#searchWorker").value.trim();
    const found = drafts.filter((d) => d.worker.includes(worker) && (!$("#onlyOld").checked || days(d) >= 7));
    $("#count").textContent = `${found.length}건`;
    $("#draftRows").replaceChildren();
    found.forEach((d) => {
      const row = $("#draftRows").insertRow();
      ["상생협업포털", d.name, d.kind, d.worker, d.saved, `${days(d)}일`, action(d)].forEach((v) => cell(row, v));
    });
    if (!found.length) cell($("#draftRows").insertRow(), "조회 결과가 없습니다.").colSpan = 7;
  };

  $("#search").addEventListener("click", render);
  render();
})();
