import { api, el, hide, messageOf, show, wireDialogs } from './lib/ui.js';

const field = (id) => document.getElementById(id);
const dialog = field('bulkDialog');
let target = { company: '', sysNo: '' };
let items = [];

wireDialogs(dialog);

const picked = () => [...field('bulkRows').querySelectorAll('input:checked')];

const syncApply = () => {
  field('bulkApply').disabled = picked().length === 0;
};

const render = () => {
  const kind = field('bulkKind').value;
  const shown = items.filter((item) => !kind || item.kind === kind);
  field('bulkRows').replaceChildren(
    ...shown.map((item) => {
      const box = el('input', { type: 'checkbox', 'aria-label': `${item.tableNm} ${item.columnNm}`, onchange: syncApply });
      box.disabled = !item.trmNo;
      box.dataset.link = JSON.stringify({ tableNo: item.tableNo, columnNo: item.columnNo, trmNo: item.trmNo });
      return el('tr', {},
        el('td', {}, box),
        el('td', { text: item.tableNm }),
        el('td', { text: item.columnNm }),
        el('td', {}, el('span', { class: 'badge warn', text: item.kind })),
        el('td', { text: item.current }),
        el('td', { text: item.trmNo ? `${item.trmNm} 연결가능` : '연결 불가' }));
    }),
  );
  if (shown.length === 0) {
    field('bulkRows').replaceChildren(el('tr', {}, el('td', { colspan: '6', text: '점검 결과가 없습니다.' })));
  }
  field('bulkAll').checked = false;
  syncApply();
};

const reset = () => {
  items = [];
  field('bulkResult').hidden = true;
  field('bulkProgress').textContent = '';
  field('bulkStart').textContent = '점검 시작';
  field('bulkApply').disabled = true;
  hide(field('bulkMessage'));
};

const check = async () => {
  hide(field('bulkMessage'));
  target.sysNo = field('bulkSystem').value;
  if (!target.sysNo) {
    show(field('bulkMessage'), '대상 시스템을 선택하세요.');
    field('bulkSystem').focus();
    return;
  }
  field('bulkStart').disabled = true;
  field('bulkProgress').textContent = '점검 중입니다.';
  const result = await api('GET', `${target.company}/table-bulk-check?sysNo=${encodeURIComponent(target.sysNo)}`);
  field('bulkStart').disabled = false;
  if (!result.ok) {
    field('bulkProgress').textContent = '';
    show(field('bulkMessage'), messageOf(result, '점검하지 못했습니다.'));
    return;
  }
  const data = result.data;
  items = data.items;
  const kinds = Object.entries(data.counts);
  field('bulkProgress').textContent = '점검을 마쳤습니다.';
  field('bulkStart').textContent = '다시 점검';
  field('bulkSummary').textContent = [`점검 ${data.tableCount}개 테이블`, ...kinds.map(([kind, count]) => `${kind} ${count}건`),
    `수정 중 제외 테이블 ${data.editingCount}개`].join(' / ');
  field('bulkKind').replaceChildren(el('option', { value: '', text: '전체' }),
    ...kinds.map(([kind]) => el('option', { value: kind, text: kind })));
  if (data.truncated) {
    show(field('bulkMessage'), `결과가 많아 처음 ${items.length}건만 표시합니다. 적용 후 다시 점검하세요.`);
  }
  field('bulkResult').hidden = false;
  render();
};

field('bulkStart').addEventListener('click', check);
field('bulkSystem').addEventListener('change', reset);
field('bulkKind').addEventListener('change', render);
field('bulkAll').addEventListener('change', () => {
  field('bulkRows').querySelectorAll('input:not(:disabled)').forEach((box) => { box.checked = field('bulkAll').checked; });
  syncApply();
});

field('bulkApply').addEventListener('click', async () => {
  const links = picked().map((box) => JSON.parse(box.dataset.link));
  field('bulkApply').disabled = true;
  const result = await api('POST', `${target.company}/table-bulk-check/links`, { sysNo: Number(target.sysNo), links });
  if (!result.ok) {
    show(field('bulkMessage'), messageOf(result, '적용하지 못했습니다.'));
    syncApply();
    return;
  }
  const { applied, skipped } = result.data;
  await check();
  show(field('bulkMessage'), skipped > 0
    ? `${applied}건에 용어를 연결했습니다. ${skipped}건은 수정 중이거나 바뀌어 건너뛰었습니다.`
    : `${applied}건에 용어를 연결했습니다.`);
});

export const bulkCheckPopup = ({ company, systems, sysNo, onChanged }) => {
  target = { company, sysNo: '' };
  field('bulkSystem').replaceChildren(el('option', { value: '', text: '선택' }),
    ...systems.map((system) => el('option', { value: String(system.sysNo), text: system.sysNm })));
  field('bulkSystem').value = sysNo || '';
  reset();
  dialog.onclose = onChanged;
  dialog.showModal();
};
