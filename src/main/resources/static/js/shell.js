(() => {
  const select = document.getElementById('workCompany');
  if (!select) {
    return;
  }
  const csrfToken = document.querySelector('meta[name="_csrf"]').content;
  const csrfHeader = document.querySelector('meta[name="_csrf_header"]').content;
  const STORAGE_KEY = 'dadic.workCo';
  const APPLIED_KEY = 'dadic.workCoApplied';

  const changeCompany = async (coId) => {
    const response = await fetch('/api/session/company', {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json', [csrfHeader]: csrfToken },
      body: JSON.stringify({ coId }),
    });
    return response.ok;
  };

  select.addEventListener('change', async () => {
    if (await changeCompany(select.value)) {
      localStorage.setItem(STORAGE_KEY, select.value);
      location.reload();
    }
  });

  // 로그인 직후에는 이 브라우저에서 마지막에 쓴 회사를 한 번 적용한다(R-M-33)
  const saved = localStorage.getItem(STORAGE_KEY);
  const known = [...select.options].some((option) => option.value === saved);
  if (saved && known && saved !== select.value && !sessionStorage.getItem(APPLIED_KEY)) {
    sessionStorage.setItem(APPLIED_KEY, '1');
    changeCompany(saved).then((ok) => {
      if (ok) {
        location.reload();
      }
    });
  } else {
    localStorage.setItem(STORAGE_KEY, select.value);
  }
})();
