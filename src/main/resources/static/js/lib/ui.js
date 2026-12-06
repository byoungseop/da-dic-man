const csrf = () => ({
  token: document.querySelector('meta[name="_csrf"]'),
  header: document.querySelector('meta[name="_csrf_header"]'),
});

export const api = async (method, url, body) => {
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
  const type = response.headers.get('Content-Type') || '';
  const data = type.includes('application/json') && response.status !== 204 ? await response.json() : null;
  return { ok: response.ok, status: response.status, data };
};

export const upload = async (url, formData) => {
  const { token, header } = csrf();
  const headers = { Accept: 'application/json' };
  if (token && header) {
    headers[header.content] = token.content;
  }
  const response = await fetch(url, { method: 'POST', headers, body: formData });
  const type = response.headers.get('Content-Type') || '';
  const data = type.includes('application/json') ? await response.json() : null;
  return { ok: response.ok, status: response.status, data };
};

export const messageOf = (result, fallback) => (result.data && result.data.message) || fallback;

export const download = async (url) => {
  const failed = '내려받지 못했습니다.';
  let response;
  let blob;
  try {
    response = await fetch(url, { headers: { Accept: 'application/json, */*' } });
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
