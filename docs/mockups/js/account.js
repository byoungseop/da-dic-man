/* 2026-11-29 01:36 로그인(SC-01)·회원가입(SC-02)·프로필(SC-03)·비밀번호 변경(SC-04) 시안 추가 */
(() => {
  const $ = (selector) => document.querySelector(selector);
  const show = (selector, text) => {
    $(selector).textContent = text;
    $(selector).hidden = !text;
  };
  const validPeriod = (start, end) => start && end && start <= end;
  /* 2026-11-29 12:34 유효 기간 기본값은 오늘 ~ 1개월 뒤 (없는 날짜는 말일) */
  const today = "2026-11-29";
  const addMonth = (iso) => {
    const [year, month, day] = iso.split("-").map(Number);
    const last = new Date(Date.UTC(year, month + 1, 0)).getUTCDate();
    return new Date(Date.UTC(year, month, Math.min(day, last))).toISOString().slice(0, 10);
  };
  const fillPeriod = (start, end) => {
    $(start).value = today;
    $(end).value = addMonth(today);
  };
  /* 2026-11-29 01:44 비밀번호 규칙 */
  const passwordRule = /^[A-Za-z](?=.*\d)(?=.*[^A-Za-z0-9\s]).*$/;
  const ruleMessage = "비밀번호는 영문자로 시작하고 숫자와 특수문자를 1자 이상 포함해야 합니다.";

  const login = () => {
    $("#loginForm").addEventListener("submit", (event) => {
      event.preventDefault();
      const id = $("#loginId").value.trim();
      if (!id || !$("#loginPassword").value) return show("#message", "아이디와 비밀번호를 입력하세요.");
      if (id === "lock") return show("#message", "로그인에 5회 실패하여 잠겼습니다. 관리자에게 문의하세요.");
      /* 2026-11-29 17:20 승인 대기 계정은 없는 아이디와 같은 안내, 소속이 모두 만료되면 프로필만 */
      if (id === "fail" || id === "wait") return show("#message", "아이디 또는 비밀번호가 올바르지 않습니다.");
      if (id === "expired") {
        location.href = "profile.html?expired=1";
        return;
      }
      location.href = id === "reset" ? "profile.html?forced=1" : "portal.html";
    });
  };

  const signup = () => {
    /* 2026-11-29 12:34 아이디 중복 확인(승인 대기 중인 아이디 포함), 바꾸면 다시 확인 */
    const takenIds = ["hong", "kimm", "leed", "parkda", "choid", "parks"];
    let checkedId = "";
    $("#newId").addEventListener("input", () => {
      checkedId = "";
      $("#idResult").textContent = "중복 확인이 필요합니다.";
    });
    $("#checkId").addEventListener("click", () => {
      const id = $("#newId").value.trim();
      if (!id) return show("#message", "아이디를 입력하세요.");
      const taken = takenIds.includes(id.toLowerCase());
      checkedId = taken ? "" : id;
      $("#idResult").textContent = taken ? "이미 사용 중이거나 승인 대기 중인 아이디입니다." : "사용할 수 있는 아이디입니다.";
      show("#message", "");
    });
    fillPeriod("#start", "#end");
    $("#signupForm").addEventListener("submit", (event) => {
      event.preventDefault();
      if (["#newId", "#newName", "#newPassword", "#newPasswordConfirm"].some((s) => !$(s).value.trim())) return show("#message", "계정 정보를 모두 입력하세요.");
      if (checkedId !== $("#newId").value.trim()) return show("#message", "아이디 중복 확인을 하세요.");
      if ($("#newPassword").value !== $("#newPasswordConfirm").value) return show("#message", "비밀번호 확인이 일치하지 않습니다.");
      if (!passwordRule.test($("#newPassword").value)) return show("#message", ruleMessage);
      if (!validPeriod($("#start").value, $("#end").value)) return show("#message", "유효 기간을 확인하세요.");
      show("#message", "");
      if (!confirm("가입을 신청할까요?")) return;
      alert("[시안] 가입 승인을 요청했습니다. 승인 후 로그인할 수 있습니다.");
      location.href = "login.html";
    });
  };

  const profile = () => {
    /* 2026-11-29 17:20 유효한 소속이 없으면 메뉴를 숨기고 기간 연장만 */
    if (new URLSearchParams(location.search).get("expired")) {
      $("#expiredNotice").hidden = false;
      $("nav").hidden = true;
      $("header select:not(#role)").closest("label").hidden = true;
      document.querySelectorAll("main tbody tr").forEach((row) => {
        if (row.cells[4].textContent === "기간 만료") return;
        row.cells[3].textContent = "2026-10-31";
        Object.assign(row.cells[4].firstElementChild, { className: "badge bad", textContent: "기간 만료" });
      });
    }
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
      if (!passwordRule.test($("#nextPassword").value)) return show("#passwordMessage", ruleMessage);
      if (!confirm("비밀번호를 변경할까요?")) return;
      $("#passwordDialog").close();
      if (forced) location.href = "portal.html";
    });

    /* 2026-11-29 12:34 연장 종료일 기본값은 현재 종료일 */
    let currentEnd = "";
    document.querySelectorAll("[data-extend]").forEach((el) => el.addEventListener("click", () => {
      $("#extendCompany").textContent = el.dataset.extend;
      currentEnd = el.closest("tr").cells[3].textContent;
      $("#extendEnd").value = currentEnd;
      show("#extendMessage", "");
      $("#extendDialog").showModal();
    }));
    $("#saveExtend").addEventListener("click", () => {
      if (!$("#extendEnd").value) return show("#extendMessage", "연장할 종료일을 입력하세요.");
      if ($("#extendEnd").value <= currentEnd || $("#extendEnd").value < today) return show("#extendMessage", "현재 종료일보다 뒤이고 오늘 이후인 날짜를 입력하세요.");
      if (!confirm("기간 연장을 신청할까요?")) return;
      $("#extendDialog").close();
    });

    $("#addCompany").addEventListener("click", () => { show("#joinMessage", ""); fillPeriod("#joinStart", "#joinEnd"); $("#joinDialog").showModal(); });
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
