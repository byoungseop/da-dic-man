(() => {
  const roleSelect = document.querySelector("#role");

  /* 2026-11-29 09:00 팝업으로 연 화면은 헤더·메뉴를 숨기고 링크는 전체 창에서 이동 */
  if (new URLSearchParams(location.search).get("popup")) {
    document.body.classList.add("popup");
    const base = document.createElement("base");
    base.target = "_top";
    document.head.append(base);
  }

  /* 2026-11-29 12:34 작업 회사 선택을 화면·팝업 사이에 유지 */
  const companySelect = document.querySelector("header select:not(#role)");
  companySelect.value = sessionStorage.getItem("mockCompany") || companySelect.value;
  companySelect.addEventListener("change", () => sessionStorage.setItem("mockCompany", companySelect.value));

  const applyRole = (role) => {
    document.body.dataset.role = role;
    roleSelect.value = role;
    document.querySelectorAll("[data-save-label]").forEach((el) => {
      el.textContent = role === "USER" ? "신청" : "저장";
    });
    sessionStorage.setItem("mockRole", role);
  };

  /* 2026-11-29 09:04 테이블 팝업 열기·닫기 (테이블 목록·포털 공용), 변경이 있으면 닫기 전 확인 */
  const tableDialog = document.querySelector("#tableDialog");
  if (tableDialog) {
    const frame = tableDialog.querySelector("iframe");
    const open = (path) => {
      const url = new URL(path, location.href);
      url.searchParams.set("popup", "1");
      frame.contentWindow.location.replace(url.href);
      tableDialog.showModal();
    };
    // 편집 화면이 popup-close 이벤트를 취소하면 저장하지 않은 변경이 있다는 뜻
    const close = () => {
      const unchanged = frame.contentDocument?.dispatchEvent(new CustomEvent("popup-close", { cancelable: true })) ?? true;
      if (unchanged || confirm("저장하지 않은 변경사항이 있습니다. 저장하지 않고 닫을까요?")) tableDialog.close();
    };
    document.addEventListener("click", (event) => {
      const opener = event.target.closest("[data-popup]");
      if (!opener) return;
      event.preventDefault();
      open(opener.dataset.popup || opener.getAttribute("href"));
    });
    tableDialog.querySelector("[data-popup-close]").addEventListener("click", close);
    tableDialog.addEventListener("keydown", (event) => {
      if (event.key !== "Escape") return;
      event.preventDefault();
      close();
    });
    tableDialog.addEventListener("cancel", (event) => { event.preventDefault(); close(); });
    tableDialog.addEventListener("close", () => frame.contentWindow.location.replace("about:blank"));
  }

  /* 2026-11-29 09:11 다른 화면의 상세 팝업만 띄우기 (포털의 신청·권고 상세) */
  if (new URLSearchParams(location.search).get("embed")) {
    document.body.classList.add("embed");
    const notify = () => {
      if (!document.querySelector("dialog[open]")) parent.postMessage("detail-closed", "*");
    };
    document.addEventListener("close", notify, true);
    addEventListener("load", notify);
  }
  const detailPopup = document.querySelector("#detailPopup");
  if (detailPopup) {
    const frame = detailPopup.querySelector("iframe");
    document.addEventListener("click", (event) => {
      const link = event.target.closest("[data-detail]");
      if (!link) return;
      event.preventDefault();
      const url = new URL(link.getAttribute("href"), location.href);
      url.searchParams.set("embed", "1");
      frame.contentWindow.location.replace(url.href);
      detailPopup.showModal();
    });
    // Esc가 안쪽 팝업에 전달되도록 포커스를 옮김
    frame.addEventListener("load", () => frame.contentWindow.focus());
    addEventListener("message", (event) => {
      if (event.source === frame.contentWindow && event.data === "detail-closed") detailPopup.close();
    });
    detailPopup.addEventListener("close", () => frame.contentWindow.location.replace("about:blank"));
  }

  roleSelect.addEventListener("change", () => applyRole(roleSelect.value));
  applyRole(sessionStorage.getItem("mockRole") || "USER");

  /* 2026-11-29 09:09 입력 팝업은 열 때의 값과 달라졌으면 닫기 전 확인 */
  const baselines = new WeakMap();
  const snapshot = (dialog) => JSON.stringify([...dialog.querySelectorAll("input, textarea, select")]
    .filter((el) => {
      if (el.id === "errorOnly") return false;
      // 값을 입력하지 않은 추가 행은 변경으로 보지 않음
      const texts = el.closest("tr")?.querySelectorAll('input:not([type="checkbox"]), textarea');
      return !texts?.length || [...texts].some((text) => text.value);
    })
    .map((el) => (["checkbox", "radio"].includes(el.type) ? el.checked : el.value)));
  const markSaved = (dialog) => baselines.set(dialog, snapshot(dialog));
  const unchanged = (dialog) => !baselines.has(dialog) || baselines.get(dialog) === snapshot(dialog);
  const mayClose = (dialog) => unchanged(dialog) || confirm("저장하지 않은 변경사항이 있습니다. 저장하지 않고 닫을까요?");
  document.querySelectorAll("dialog:not([data-no-confirm])").forEach((dialog) => {
    new MutationObserver(() => { if (dialog.open) markSaved(dialog); }).observe(dialog, { attributeFilter: ["open"] });
    dialog.addEventListener("saved", () => markSaved(dialog));
  });
  document.addEventListener("keydown", (event) => {
    if (event.key !== "Escape") return;
    const dialog = event.target.closest("dialog") || [...document.querySelectorAll("dialog[open]")].pop();
    // 닫기 버튼이 없는 팝업(강제 비밀번호 변경, 테이블 팝업)은 각자의 처리에 맡김
    if (!dialog?.querySelector("[data-close]:not([hidden])") || unchanged(dialog)) return;
    event.preventDefault();
    if (mayClose(dialog)) dialog.close();
  });

  document.addEventListener("click", (event) => {
    const opener = event.target.closest("[data-open]");
    if (opener) document.getElementById(opener.dataset.open).showModal();
    const closer = event.target.closest("[data-close]")?.closest("dialog");
    if (closer && mayClose(closer)) closer.close();
    const notice = event.target.closest("[data-notice]");
    if (notice) alert(`[시안] ${notice.dataset.notice}`);
  });
})();
