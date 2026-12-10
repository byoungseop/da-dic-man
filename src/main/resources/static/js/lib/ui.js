const csrf = () => ({
  token: document.querySelector('meta[name="_csrf"]'),
  header: document.querySelector('meta[name="_csrf_header"]'),
});

const BUSY_DELAY = 400;
let busyCount = 0;
let busyDialog = null;
let busyTimer = null;
let busyClock = null;
let busyText = '';

const busyImage = new Image();
busyImage.src = '/img/busy.gif';

const ensureBusyDialog = () => {
  if (busyDialog) {
    return busyDialog;
  }
  busyDialog = document.createElement('dialog');
  busyDialog.className = 'busy-dialog';
  busyDialog.setAttribute('role', 'alert');
  const image = document.createElement('img');
  image.src = busyImage.src;
  image.alt = '';
  const elapsed = document.createElement('small');
  busyDialog.append(image, elapsed);
  busyDialog.addEventListener('cancel', (event) => event.preventDefault());
  document.body.append(busyDialog);
  return busyDialog;
};

const showBusy = () => {
  const dialog = ensureBusyDialog();
  const began = Date.now();
  const elapsed = dialog.querySelector('small');
  const tick = () => {
    elapsed.textContent = `${Math.floor((Date.now() - began) / 1000)}s 작업 중...`;
  };
  dialog.setAttribute('aria-label', busyText);
  tick();
  busyClock = window.setInterval(tick, 1000);
  dialog.showModal();
};

const busyStart = (text) => {
  busyCount += 1;
  if (busyCount === 1) {
    busyText = text;
    busyTimer = window.setTimeout(showBusy, BUSY_DELAY);
  }
};

const busyEnd = () => {
  busyCount -= 1;
  if (busyCount > 0) {
    return;
  }
  window.clearTimeout(busyTimer);
  window.clearInterval(busyClock);
  if (busyDialog && busyDialog.open) {
    busyDialog.close();
  }
};

const busyRun = async (text, work) => {
  busyStart(text);
  try {
    return await work();
  } finally {
    busyEnd();
  }
};

const OFFLINE = { ok: false, status: 0, data: { message: '서버와 연결하지 못했습니다. 처리됐는지 확인한 뒤 다시 시도하세요.' } };
const EXPIRED = { ok: false, status: 401, data: { message: '로그인이 만료됐습니다. 입력한 내용을 복사해 둔 뒤 다시 로그인하세요.' } };

export const api = (method, url, body) =>
  busyRun(method === 'GET' ? '불러오는 중입니다.' : '저장 중입니다.',
    () => apiCall(method, url, body).catch(() => OFFLINE));

// 입력하며 보내는 검색은 작업 중 창이 입력 포커스를 가져가지 않게 창 없이 보낸다
export const quietGet = (url) => apiCall('GET', url).catch(() => OFFLINE);

const apiCall = async (method, url, body) => {
  const headers = { Accept: 'application/json' };
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
  }
  const { token, header } = csrf();
  if (token && header && method !== 'GET') {
    headers[header.content] = token.content;
  }
  const response = await fetch(url, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  if (response.status === 401) {
    return EXPIRED;
  }
  const type = response.headers.get('Content-Type') || '';
  const data = type.includes('application/json') && response.status !== 204 ? await response.json() : null;
  return { ok: response.ok, status: response.status, data };
};

export const upload = (url, formData) =>
  busyRun(url.endsWith('/check') ? '점검 중입니다.' : '저장 중입니다. 창을 닫지 마세요.',
    () => uploadCall(url, formData).catch(() => OFFLINE));

const uploadCall = async (url, formData) => {
  const { token, header } = csrf();
  const headers = { Accept: 'application/json' };
  if (token && header) {
    headers[header.content] = token.content;
  }
  const response = await fetch(url, { method: 'POST', headers, body: formData });
  if (response.status === 401) {
    return EXPIRED;
  }
  const type = response.headers.get('Content-Type') || '';
  const data = type.includes('application/json') ? await response.json() : null;
  return { ok: response.ok, status: response.status, data };
};

export const messageOf = (result, fallback) => (result.data && result.data.message) || fallback;

export const download = (url, purpose) => busyRun('파일을 만드는 중입니다.', () => downloadCall(url, purpose));

const downloadCall = async (url, purpose) => {
  const failed = '내려받지 못했습니다.';
  let response;
  let blob;
  try {
    const headers = { Accept: 'application/json, */*' };
    const { token, header } = csrf();
    if (purpose !== undefined && token && header) {
      headers[header.content] = token.content;
    }
    response = await fetch(url, purpose === undefined
      ? { headers }
      : { method: 'POST', headers, body: new URLSearchParams({ purpose }) });
    if (response.ok) {
      blob = await response.blob();
    }
  } catch {
    window.alert(failed);
    return;
  }
  if (response.status === 401) {
    window.alert('로그인이 만료됐습니다. 다시 로그인해 주세요.');
    window.location.assign('/login');
    return;
  }
  if (!blob) {
    const type = response.headers.get('Content-Type') || '';
    const data = type.includes('application/json') ? await response.json() : null;
    window.alert(messageOf({ data }, failed));
    return;
  }
  const name = /filename="([^"]+)"/.exec(response.headers.get('Content-Disposition') || '');
  const link = el('a', { href: URL.createObjectURL(blob), download: name ? name[1] : '' });
  link.click();
  URL.revokeObjectURL(link.href);
};

export const downloadForm = (target) => {
  if (window.confirm('다운 받은 후 헤드 외에 샘플을 모두 지우셔야 합니다. 다운 받으시겠습니까?')) {
    download(`/api/forms/${target}.xlsx`);
  }
};

export const el = (tag, props = {}, ...children) => {
  const node = document.createElement(tag);
  for (const [key, value] of Object.entries(props)) {
    if (key === 'class') {
      node.className = value;
    } else if (key === 'text') {
      node.textContent = value;
    } else if (key.startsWith('on')) {
      node.addEventListener(key.slice(2), value);
    } else {
      node.setAttribute(key, value);
    }
  }
  node.append(...children);
  return node;
};

// 확인창이 없는 저장은 처리 중에 다시 눌러도 요청을 또 보내지 않는다. 버튼을 비활성화하면 포커스를 잃는다
export const once = (work) => {
  let running = false;
  return async () => {
    if (running) {
      return;
    }
    running = true;
    try {
      await work();
    } finally {
      running = false;
    }
  };
};

export const keyboardRow = (row) => {
  row.tabIndex = 0;
  row.addEventListener('keydown', (event) => {
    if (event.key === 'Enter' && event.target === row) {
      row.click();
    }
  });
  return row;
};

export const show = (node, message) => {
  node.textContent = message;
  node.hidden = false;
};

export const hide = (node) => {
  node.hidden = true;
};

export const wireDialogs = (root = document) => {
  root.querySelectorAll('[data-close]').forEach((button) => {
    button.addEventListener('click', () => button.closest('dialog').close());
  });
};

export const isoDate = (date) =>
  `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;

export const todayIso = () => isoDate(new Date());

export const oneMonthLaterIso = () => {
  const date = new Date();
  const day = date.getDate();
  date.setDate(1);
  date.setMonth(date.getMonth() + 1);
  const lastDay = new Date(date.getFullYear(), date.getMonth() + 1, 0).getDate();
  date.setDate(Math.min(day, lastDay));
  return isoDate(date);
};

export const resubmitOf = async () => {
  const rqtNo = new URLSearchParams(window.location.search).get('resubmit');
  if (!rqtNo) {
    return null;
  }
  const result = await api('GET', `/api/requests/${encodeURIComponent(rqtNo)}`);
  if (!result.ok || !result.data.resubmit) {
    window.alert(messageOf(result, '재신청할 수 없는 신청입니다.'));
    return null;
  }
  return result.data.resubmit;
};

export const fillSelect = (select, items, valueOf, labelOf) => {
  select.replaceChildren(...items.map((item) => el('option', { value: valueOf(item), text: labelOf(item) })));
};

export const fieldLabel = (text, required) => el('span', {}, el('span', { class: 'lbl' }, el('i', { text })),
  ...(required ? [el('span', { class: 'req', text: '*' })] : []));
