import { api, el, hide, messageOf, show } from './ui.js';

export const ADVICE_KIND = { TABLE: '테이블 변경', COLUMN: '컬럼 변경' };

export const adviceStatus = (item) => {
  if (item.status === 'IN_PROGRESS') {
    return `${item.processorNm} 처리 중`;
  }
  if (item.status === 'DONE') {
    return item.finishKind === 'TARGET_DELETED' ? '완료(대상 삭제)' : '완료';
  }
  return '미확인';
};

export const adviceBadge = (item) => el('span', {
  class: { UNCHECKED: 'badge bad', IN_PROGRESS: 'badge warn', DONE: 'badge ok' }[item.status],
  text: adviceStatus(item),
});

const line = (label, value) => [el('span', { text: label }), el('span', { class: 'multiline', text: value || '' })];

const popup = (body, ...buttons) => {
  const dialog = el('dialog', {});
  dialog.append(body, el('footer', {},
    el('button', { type: 'button', text: '닫기', onclick: () => dialog.close() }), ...buttons));
  dialog.addEventListener('close', () => dialog.remove());
  document.body.append(dialog);
  dialog.showModal();
  return dialog;
};

/** 권고 상세(SC-51). 처리는 작업 회사의 권고만 한다(R-T-20) */
export const openAdvice = async ({ coId, adviceNo }, { workCoId, onChanged = () => {} }) => {
  const url = `/api/companies/${encodeURIComponent(coId)}/advices/${adviceNo}`;
  const result = await api('GET', url);
  if (!result.ok) {
    window.alert(messageOf(result, '불러오지 못했습니다.'));
    await onChanged();
    return;
  }
  const item = result.data;
  const message = el('div', { class: 'msg' });
  message.hidden = true;
  const lines = [
    ...line('회사', item.coNm),
    ...line('대상 시스템', item.systemNm),
    ...line('테이블', item.tableNm),
    ...line('컬럼', item.columnNm),
    ...line('종류', ADVICE_KIND[item.kind] || item.kind),
    ...line('내용', item.content),
    ...line('상태', adviceStatus(item)),
    ...line('작성', `${item.writerNm || '자동'} ${item.writtenAt}`),
  ];
  if (item.processStartedAt) {
    lines.push(...line('처리 시작', `${item.processorNm || ''} ${item.processStartedAt}`));
  }
  if (item.finishedAt) {
    lines.push(...line('완료', `${item.finisherNm || ''} ${item.finishedAt}`));
  }
  const body = el('div', {}, el('h2', { text: 'DA권고' }), el('div', { class: 'form' }, ...lines), message);
  const other = coId !== workCoId;
  if (other && item.status !== 'DONE') {
    body.append(el('div', { class: 'notice', text: `처리하려면 작업 회사를 ${item.coNm}(으)로 변경하세요.` }));
  }

  let dialog = null;
  const change = async (status) => {
    const response = await api('PATCH', url, { status });
    if (!response.ok) {
      show(message, messageOf(response, '처리하지 못했습니다.'));
      await onChanged();
      return;
    }
    dialog.close();
    await onChanged();
  };
  const buttons = [];
  if (!other && item.status === 'UNCHECKED') {
    buttons.push(el('button', { type: 'button', text: '처리 시작', onclick: () => change('IN_PROGRESS') }));
  }
  if (!other && item.status !== 'DONE') {
    buttons.push(el('button', { type: 'button', class: 'primary', text: '완료', onclick: () => {
      if (window.confirm('완료 처리할까요? 완료는 되돌릴 수 없습니다.')) {
        change('DONE');
      }
    } }));
  }
  dialog = popup(body, ...buttons);
};

const writePopup = (view, add) => {
  const columns = view.columns.filter((column) => column.deleteYn !== 'Y');
  const kind = el('select', {}, ...Object.entries(ADVICE_KIND).reverse()
    .map(([value, text]) => el('option', { value, text })));
  const column = el('select', {}, ...columns.map((item, i) => el('option', { value: String(i), text: item.columnNm })));
  const content = el('textarea', { rows: '3', maxlength: '4000' });
  const message = el('div', { class: 'msg' });
  message.hidden = true;
  const columnLabel = el('span', { text: '컬럼' });
  kind.addEventListener('change', () => {
    columnLabel.hidden = kind.value !== 'COLUMN';
    column.hidden = kind.value !== 'COLUMN';
  });
  let dialog = null;
  const submit = () => {
    const text = content.value.trim();
    const target = kind.value === 'COLUMN' ? columns[column.value] : null;
    if (!text || (kind.value === 'COLUMN' && !target)) {
      show(message, !text ? '권고 내용을 입력하세요.' : '컬럼을 선택하세요.');
      return;
    }
    hide(message);
    const key = !target ? (view.tableNo ? { tableNo: view.tableNo } : { draftNo: view.draftNo })
      : (target.columnNo ? { columnNo: target.columnNo } : { draftColumnNo: target.tempColumnNo });
    add({ form: { ...key, kind: kind.value, content: text }, columnNm: target ? target.columnNm : null });
    dialog.close();
  };
  dialog = popup(
    el('div', {}, el('h2', { text: '권고 작성' }),
      el('div', { class: 'form' }, el('span', { text: '종류' }), kind, columnLabel, column,
        el('span', { text: '내용 *' }), content),
      message),
    el('button', { type: 'button', class: 'primary', text: '추가', onclick: submit }));
};

/** 테이블 상세의 DA권고 목록. 작성한 권고는 "저장 전"으로 쌓고 함께 저장한다(R-T-21) */
export const adviceSection = (host, { coId, workCoId, canWrite }) => {
  const company = `/api/companies/${encodeURIComponent(coId)}`;
  const rows = el('tbody', {});
  const message = el('div', { class: 'msg' });
  let view = null;
  let saved = [];
  let pending = [];

  const write = el('button', { type: 'button', class: 'right', text: '권고 작성' });
  const save = el('button', { type: 'button', class: 'primary', text: '일괄 저장' });
  write.hidden = !canWrite;
  host.replaceChildren(
    el('div', { class: 'row' }, el('h2', { text: 'DA권고' }), write, save),
    message,
    el('div', { class: 'scroll' }, el('table', { class: 'wrap' },
      el('thead', {}, el('tr', {}, ...['종류', '등록일', '내용', '상태'].map((text) => el('th', { text })))), rows)));

  const subject = (columnNm, content) => (columnNm ? `[${columnNm}] ${content}` : content);

  const render = () => {
    rows.replaceChildren(
      ...saved.map((item) => el('tr', {},
        el('td', { text: ADVICE_KIND[item.kind] || item.kind }),
        el('td', { text: item.writtenAt }),
        el('td', {}, el('a', { href: '#', text: subject(item.columnNm, item.content), onclick: (event) => {
          event.preventDefault();
          openAdvice(item, { workCoId, onChanged: load });
        } })),
        el('td', {}, adviceBadge(item)))),
      ...pending.map((entry) => el('tr', {},
        el('td', { text: ADVICE_KIND[entry.form.kind] }),
        el('td', { text: '-' }),
        el('td', { class: 'multiline', text: subject(entry.columnNm, entry.form.content) }),
        el('td', {}, el('span', { class: 'badge', text: '저장 전' }), ' ',
          el('button', { type: 'button', text: '삭제', onclick: () => {
            pending = pending.filter((other) => other !== entry);
            render();
          } })))));
    if (saved.length === 0 && pending.length === 0) {
      rows.replaceChildren(el('tr', {}, el('td', { colspan: '4', text: '권고가 없습니다.' })));
    }
    save.hidden = pending.length === 0;
  };

  const load = async () => {
    const shown = view;
    const query = new URLSearchParams({ size: '500',
      ...(shown.tableNo ? { tableNo: shown.tableNo } : { draftNo: shown.draftNo }) });
    const result = await api('GET', `${company}/advices?${query}`);
    if (shown !== view) {
      return;
    }
    saved = result.ok ? result.data.items : [];
    if (!result.ok) {
      show(message, messageOf(result, '권고를 불러오지 못했습니다.'));
    }
    render();
  };

  write.addEventListener('click', () => writePopup(view, (entry) => {
    pending.push(entry);
    render();
  }));
  save.addEventListener('click', async () => {
    hide(message);
    save.disabled = true;
    const result = await api('POST', `${company}/advices`, { advices: pending.map((entry) => entry.form) });
    save.disabled = false;
    if (!result.ok) {
      show(message, messageOf(result, '저장하지 못했습니다.'));
      return;
    }
    pending = [];
    await load();
  });

  return {
    show: (next) => {
      view = next;
      saved = [];
      pending = [];
      hide(message);
      render();
      load();
    },
    confirmLeave: () => pending.length === 0 || window.confirm('저장하지 않은 권고가 있습니다. 버리고 계속할까요?'),
  };
};
