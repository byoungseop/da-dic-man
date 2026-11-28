/* 2026-11-29 01:36 로그인(SC-01)·회원가입(SC-02)·프로필(SC-03)·비밀번호 변경(SC-04) 시안 추가 */
(() => {
  const $ = (selector) => document.querySelector(selector);
  const show = (selector, text) => {
    $(selector).textContent = text;
    $(selector).hidden = !text;
  };
  const validPeriod = (start, end) => start && end && start <= end;

  const login = () => {
    $("#loginForm").addEventListener("submit", (event) => {
      event.preventDefault();
      const id = $("#loginId").value.trim();
      if (!id || !$("#loginPassword").value) return show("#message", "아이디와 비밀번호를 입력하세요.");
      if (id === "lock") return show("#message", "로그인에 5회 실패하여 잠겼습니다. 관리자에게 문의하세요.");
      if (id === "fail") return show("#message", "아이디 또는 비밀번호가 올바르지 않습니다.");
      location.href = id === "reset" ? "profile.html?forced=1" : "portal.html";
    });
  };

  const signup = () => {
    $("#signupForm").addEventListener("submit", (event) => {
      event.preventDefault();
      if (["#newId", "#newName", "#newPassword", "#newPasswordConfirm"].some((s) => !$(s).value.trim())) return show("#message", "계정 정보를 모두 입력하세요.");
      if ($("#newPassword").value !== $("#newPasswordConfirm").value) return show("#message", "비밀번호 확인이 일치하지 않습니다.");
      if (!validPeriod($("#start").value, $("#end").value)) return show("#message", "유효 기간을 확인하세요.");
      show("#message", "");
      if (!confirm("가입을 신청할까요?")) return;
      alert("[시안] 가입 승인을 요청했습니다. 승인 후 로그인할 수 있습니다.");
      location.href = "login.html";
    });
  };

  const profile = () => {
    const forced = Boolean(new URLSearchParams(location.search).get("forced"));
    const openPassword = () => {
      ["#currentPassword", "#nextPassword", "#nextPasswordConfirm"].forEach((s) => { $(s).value = ""; });
      show("#passwordMessage", "");
      $("#passwordDialog").showModal();
    };
    $("#changePassword").addEventListener("click", openPassword);
    $("#passwordDialog").addEventListener("cancel", (event) => { if (forced) event.preventDefault(); });
    $("#savePassword").addEventListener("click", () => {
      if (["#currentPassword", "#nextPassword", "#nextPasswordConfirm"].some((s) => !$(s).value)) return show("#passwordMessage", "모두 입력하세요.");
      if ($("#nextPassword").value !== $("#nextPasswordConfirm").value) return show("#passwordMessage", "새 비밀번호 확인이 일치하지 않습니다.");
      if (!confirm("비밀번호를 변경할까요?")) return;
      $("#passwordDialog").close();
      if (forced) location.href = "portal.html";
    });

    document.querySelectorAll("[data-extend]").forEach((el) => el.addEventListener("click", () => {
      $("#extendCompany").textContent = el.dataset.extend;
      $("#extendEnd").value = "";
      show("#extendMessage", "");
      $("#extendDialog").showModal();
    }));
    $("#saveExtend").addEventListener("click", () => {
      if (!$("#extendEnd").value) return show("#extendMessage", "연장할 종료일을 입력하세요.");
      if (!confirm("기간 연장을 신청할까요?")) return;
      $("#extendDialog").close();
    });

    $("#addCompany").addEventListener("click", () => { show("#joinMessage", ""); $("#joinDialog").showModal(); });
    $("#saveJoin").addEventListener("click", () => {
      if (!validPeriod($("#joinStart").value, $("#joinEnd").value)) return show("#joinMessage", "유효 기간을 확인하세요.");
      if (!confirm("회사 추가를 신청할까요?")) return;
      $("#joinDialog").close();
    });

    if (forced) {
      $("#passwordClose").hidden = true;
      $("#forcedNotice").hidden = false;
      openPassword();
    }
  };

  if ($("#loginForm")) login();
  else if ($("#signupForm")) signup();
  else profile();
})();
