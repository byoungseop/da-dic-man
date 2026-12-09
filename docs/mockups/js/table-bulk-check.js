/* 2026-12-09 표준 일괄 점검 팝업 시안 (예시 데이터) */
(() => {
  const $ = (selector) => document.querySelector(selector);
  const issues = [
    { table: "주문", column: "주문메모", kind: "용어문제", current: "용어 없음", result: "주문메모 연결가능", link: true },
    { table: "고객", column: "고객등급", kind: "용어문제", current: "용어 없음", result: "고객등급 연결가능", link: true },
    { table: "배송", column: "배송메모", kind: "용어문제", current: "용어 없음", result: "연결 불가", link: false },
    { table: "고객", column: "탈퇴사유", kind: "사용 불가 용어", current: "탈퇴사유", result: "연결 불가", link: false },
    { table: "정산", column: "정산금액", kind: "도메인·타입 불일치", current: "NUMERIC(10)", result: "연결 불가", link: false },
  ];
  const skipped = 3;
  const total = 24;

  const cell = (row, value) => {
    const td = row.insertCell();
    td.append(value);
    return td;
  };
  const badge = (text, kind) => {
    const el = document.createElement("span");
    el.className = `badge ${kind}`;
    el.textContent = text;
    return el;
  };

  const syncApply = () => {
    const picked = document.querySelectorAll("#rows input:checked").length;
    $("#apply").disabled = picked === 0;
  };

  const render = () => {
    const kind = $("#kind").value;
    $("#rows").replaceChildren();
    issues.filter((i) => !kind || i.kind === kind).forEach((i) => {
      const row = $("#rows").insertRow();
      const box = document.createElement("input");
      box.type = "checkbox";
      box.disabled = !i.link;
      box.addEventListener("change", syncApply);
      cell(row, box);
      [i.table, i.column, badge(i.kind, "warn"), i.current, i.result, i.link ? badge("용어 연결", "ok") : "-"]
        .forEach((v) => cell(row, v));
    });
    $("#all").checked = false;
    syncApply();
  };

  const system = new URLSearchParams(location.search).get("system");
  $("#system").value = system || "";
  $("#system").addEventListener("change", () => {
    $("#result").hidden = true;
    $("#progress").textContent = "";
    $("#message").hidden = true;
  });

  $("#start").addEventListener("click", () => {
    if (!$("#system").value) {
      alert("대상 시스템을 선택하세요.");
      return;
    }
    $("#start").disabled = true;
    $("#result").hidden = true;
    $("#message").hidden = true;
    let done = 0;
    const timer = setInterval(() => {
      done += 6;
      $("#progress").textContent = `점검 중... ${Math.min(done, total)} / ${total}개 테이블`;
      if (done < total) return;
      clearInterval(timer);
      $("#progress").textContent = "점검을 마쳤습니다.";
      $("#summary").textContent = `점검 ${total - skipped}개 테이블 / 용어문제 3건 / 사용 불가 용어 1건 / 도메인·타입 불일치 1건 / 수정 중 제외 테이블 ${skipped}개`;
      render();
      $("#result").hidden = false;
      $("#start").disabled = false;
      $("#start").textContent = "다시 점검";
    }, 300);
  });

  $("#kind").addEventListener("change", render);
  $("#all").addEventListener("change", () => {
    document.querySelectorAll("#rows input:not(:disabled)").forEach((box) => { box.checked = $("#all").checked; });
    syncApply();
  });
  $("#apply").addEventListener("click", () => {
    const picked = document.querySelectorAll("#rows input:checked").length;
    $("#message").textContent = `[시안] ${picked}건에 용어를 연결했습니다.`;
    $("#message").hidden = false;
    $("#apply").disabled = true;
  });
})();
