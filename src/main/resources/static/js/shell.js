import { companyPopup } from './company-popup.js';

(() => {
  const STORAGE_KEY = 'dadic.menuOpen';
  const opened = JSON.parse(localStorage.getItem(STORAGE_KEY) || '{}');
  document.querySelectorAll('nav .menu-group').forEach((group) => {
    const button = group.querySelector('h4 button');
    const current = group.querySelector('a.on') !== null;
    const name = group.dataset.menu;
    if (name in opened) {
      group.classList.toggle('closed', !opened[name]);
    }
    const mark = () => button.setAttribute('aria-expanded', String(current || !group.classList.contains('closed')));
    mark();
    button.addEventListener('click', () => {
      if (current) {
        return;
      }
      opened[name] = !group.classList.toggle('closed');
      localStorage.setItem(STORAGE_KEY, JSON.stringify(opened));
      mark();
    });
  });
})();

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

  const applied = select.value;
  const nameOf = (coId) => [...select.options].find((option) => option.value === coId).text;
  select.addEventListener('change', async () => {
    const confirmed = await companyPopup({
      title: '작업 회사 변경',
      message: `작업 회사를 '${nameOf(applied)}'에서 '${nameOf(select.value)}'(으)로 변경할까요?`,
      okLabel: '변경',
      cancellable: true,
    });
    if (!confirmed) {
      select.value = applied;
      return;
    }
    if (await changeCompany(select.value).catch(() => false)) {
      localStorage.setItem(STORAGE_KEY, select.value);
      location.reload();
      return;
    }
    select.value = applied;
    window.alert('작업 회사를 변경하지 못했습니다. 새로고침한 뒤 다시 시도하세요.');
  });

  // 로그인 화면이 남긴 표시가 있으면 포털에서 한 번만 현재 작업 회사를 알린다
  const notifyCompany = () => {
    if (document.getElementById('portalPage') && sessionStorage.getItem('dadic.coNotice')) {
      sessionStorage.removeItem('dadic.coNotice');
      companyPopup({ title: '작업 회사 확인', message: `현재 작업 회사는 '${nameOf(select.value)}'입니다.` });
    }
  };

  // 로그인 직후에는 이 브라우저에서 마지막에 쓴 회사를 한 번 적용한다(R-M-33)
  const saved = localStorage.getItem(STORAGE_KEY);
  const known = [...select.options].some((option) => option.value === saved);
  if (saved && known && saved !== select.value && !sessionStorage.getItem(APPLIED_KEY)) {
    sessionStorage.setItem(APPLIED_KEY, '1');
    changeCompany(saved).then((ok) => {
      if (ok) {
        location.reload();
        return;
      }
      notifyCompany();
    });
  } else {
    localStorage.setItem(STORAGE_KEY, select.value);
    notifyCompany();
  }
})();

(() => {
  const addClose = (dialog) => {
    if (dialog.classList.contains('busy-dialog') || dialog.querySelector(':scope > .dialog-x')) {
      return;
    }
    const button = document.createElement('button');
    button.type = 'button';
    button.className = 'dialog-x';
    button.setAttribute('aria-label', '닫기');
    const icon = document.createElement('img');
    icon.src = '/img/icon-close.svg';
    icon.alt = '';
    icon.width = 20;
    icon.height = 20;
    button.append(icon);
    // ESC와 같이 cancel을 먼저 알려, 저장하지 않은 내용을 확인하는 팝업이 막을 수 있게 한다
    button.addEventListener('click', () => {
      if (dialog.dispatchEvent(new Event('cancel', { cancelable: true }))) {
        dialog.close();
      }
    });
    dialog.append(button);
    // 큰 팝업은 본문에 스크롤 막대가 생기면 제목 줄이 그만큼 줄어, 생기고 없어질 때마다 아이콘만 옮긴다
    const body = dialog.querySelector(':scope > div');
    new ResizeObserver(() => {
      if (dialog.open) {
        button.style.right = `${7 + body.offsetWidth - body.clientWidth}px`;
      }
    }).observe(body);
  };

  new MutationObserver((changes) => {
    changes.filter((change) => change.target instanceof HTMLDialogElement && change.target.open)
      .forEach((change) => addClose(change.target));
  }).observe(document.body, { subtree: true, attributes: true, attributeFilter: ['open'] });
})();

(() => {
  const title = document.querySelector('main > h1');
  if (!title) {
    return;
  }
  // 화면 경로별 설명서 주소. 설명서가 생기면 여기에 추가한다
  const MANUALS = {
    '/portal': '/manuals/portal',
    '/search': '/manuals/search',
    '/words': '/manuals/words',
    '/domains': '/manuals/domains',
    '/terms': '/manuals/terms',
    '/code-values': '/manuals/code-values',
    '/bis-terms': '/manuals/bis-terms',
    '/tables': '/manuals/tables',
    '/drafts': '/manuals/drafts',
    '/advices': '/manuals/advices',
    '/excel-errors': '/manuals/excel-errors',
    '/my-requests': '/manuals/my-requests',
    '/approvals': '/manuals/approvals',
    '/users': '/manuals/users',
    '/companies': '/manuals/companies',
    '/profile': '/manuals/profile',
  };
  const button = document.createElement('button');
  button.type = 'button';
  button.className = 'help-button';
  button.title = '도움말';
  button.setAttribute('aria-label', '도움말');
  const icon = document.createElement('img');
  icon.src = '/img/icon-help.svg';
  icon.alt = '';
  icon.width = 20;
  icon.height = 20;
  button.append(icon);
  button.addEventListener('click', () => {
    const manual = MANUALS[location.pathname];
    if (manual) {
      window.open(manual, '_blank', 'noopener');
      return;
    }
    window.alert('설명서 준비 중입니다.');
  });
  title.append(button);
})();
