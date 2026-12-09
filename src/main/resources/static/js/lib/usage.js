import { api, el, messageOf } from './ui.js';

export const statusName = (status) => {
  if (status === 'ACTIVE') {
    return '사용';
  }
  return status === 'WAIT' ? '승인대기' : '사용 불가';
};

export const usageButton = (count, onclick) => el('button', { type: 'button', text: `${count}건`, onclick });

export const openUsage = async (url, name, heads, cells) => {
  const result = await api('GET', url);
  if (!result.ok) {
    window.alert(messageOf(result, '불러오지 못했습니다.'));
    return;
  }
  const rows = result.data.map((item) =>
    el('tr', {}, ...cells(item).map((text) => el('td', { text: text || '' }))),
  );
  if (rows.length === 0) {
    rows.push(el('tr', {}, el('td', { colspan: String(heads.length), text: '사용처가 없습니다.' })));
  }
  const dialog = el('dialog', {});
  dialog.append(
    el('div', {},
      el('h2', { text: '사용처 ' }, el('span', { class: 'hint', text: name })),
      el('div', { class: 'scroll vscroll-popup' },
        el('table', {},
          el('thead', {}, el('tr', {}, ...heads.map((text) => el('th', { text })))),
          el('tbody', {}, ...rows)))),
    el('footer', {}, el('button', { type: 'button', text: '닫기', onclick: () => dialog.close() })),
  );
  dialog.addEventListener('close', () => dialog.remove());
  document.body.append(dialog);
  dialog.showModal();
};
