(() => {
  const roleSelect = document.querySelector("#role");

  const applyRole = (role) => {
    document.body.dataset.role = role;
    roleSelect.value = role;
    document.querySelectorAll("[data-save-label]").forEach((el) => {
      el.textContent = role === "USER" ? "신청" : "저장";
    });
    sessionStorage.setItem("mockRole", role);
  };

  roleSelect.addEventListener("change", () => applyRole(roleSelect.value));
  applyRole(sessionStorage.getItem("mockRole") || "USER");

  document.addEventListener("click", (event) => {
    const opener = event.target.closest("[data-open]");
    if (opener) document.getElementById(opener.dataset.open).showModal();
    if (event.target.closest("[data-close]")) event.target.closest("dialog").close();
    const notice = event.target.closest("[data-notice]");
    if (notice) alert(`[시안] ${notice.dataset.notice}`);
  });
})();
