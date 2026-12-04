import { createPager } from './lib/pager.js';
import { api, el, fillSelect, hide, messageOf, show, wireDialogs } from './lib/ui.js';
import { columnRow } from './lib/column-row.js';
import { adviceSection } from './lib/advice.js';

const field = (id) => document.getElementById(id);
const company = `/api/companies/${encodeURIComponent(field('draftPage').dataset.co)}`;
const draftRows = field('draftRows');

let condition = { worker: '', old: 'false' };
let changing = null;
let viewing = null;

const emptyRow = (columns, text) => el('tr', {}, el('td', { colspan: String(columns), text }));

const pager = createPager(field('pager'), () => load());

const load = async () => {
  const params = new URLSearchParams({ ...condition, ...pager.params() });
  const result = await api('GET', `${company}/drafts?${params}`);
  if (!result.ok) {
    draftRows.replaceChildren(emptyRow(6, messageOf(result, '불러오지 못했습니다.')));
    return;
  }
  const data = result.data;
  if (!pager.show(data)) {
    await load();
    return;
  }
  field('total').textContent = `총 ${data.total}건`;
  draftRows.replaceChildren(...data.items.map((item) =>
    el('tr', {},
      el('td', { text: item.systemNm }),
      el('td', {}, el('a', { href: '#', text: item.tableNm, onclick: (event) => {
        event.preventDefault();
        openDraft(item);
      } })),
      el('td', { text: item.tableNo ? '수정 중' : '신규 임시저장' }),
      el('td', { text: item.workerNm }),
      el('td', { text: `${item.elapsedDays}일` }),
      el('td', {},
        el('button', { type: 'button', text: '사용자 변경', onclick: () => openWorker(item) }),
        el('button', { type: 'button', class: 'danger', text: item.tableNo ? '수정 취소' : '삭제',
          onclick: () => discard(item) })))));
  if (data.items.length === 0) {
    draftRows.replaceChildren(emptyRow(6, '조회 결과가 없습니다.'));
  }
};

const discard = async (item) => {
  const question = item.tableNo
    ? `"${item.tableNm}" 임시 수정본을 버리고 등록 상태로 되돌릴까요?`
    : `"${item.tableNm}" 임시저장본을 삭제할까요?`;
  if (!window.confirm(question)) {
    return;
  }
  const result = await api('DELETE', `${company}/drafts/${item.draftNo}`);
  if (!result.ok) {
    window.alert(messageOf(result, '처리하지 못했습니다.'));
  }
  await load();
};

const openWorker = async (item) => {
  const result = await api('GET', `${company}/drafts/${item.draftNo}/worker-candidates`);
  if (!result.ok) {
    window.alert(messageOf(result, '불러오지 못했습니다.'));
    await load();
    return;
  }
  changing = item;
  field('workerTable').textContent = item.tableNm;
  field('oldWorker').value = `${result.data.currentNm}(${result.data.currentId})`;
  fillSelect(field('newWorker'), [{ userNo: '' }, ...result.data.candidates], (user) => String(user.userNo),
    (user) => (user.userNo === '' ? '선택' : `${user.userNm}(${user.userId})`));
  field('workerReason').value = '';
  hide(field('workerMessage'));
  field('workerDialog').showModal();
};

const saveWorker = async () => {
  const userNo = field('newWorker').value;
  const reason = field('workerReason').value.trim();
  if (!userNo || !reason) {
    show(field('workerMessage'), '새 사용자와 변경 사유를 입력하세요.');
    return;
  }
  if (!window.confirm('작업 사용자를 변경할까요?')) {
    return;
  }
  const result = await api('PUT', `${company}/drafts/${changing.draftNo}/worker`, { userNo: Number(userNo), reason });
  if (!result.ok) {
    show(field('workerMessage'), messageOf(result, '변경하지 못했습니다.'));
    return;
  }
  field('workerDialog').close();
  await load();
};

const { co } = field('draftPage').dataset;
const advices = adviceSection(field('detailAdvices'), { coId: co, workCoId: co, canWrite: true });

const openDraft = async (item) => {
  const result = await api('GET', `${company}/drafts/${item.draftNo}`);
  if (!result.ok) {
    window.alert(messageOf(result, '불러오지 못했습니다.'));
    await load();
    return;
  }
  viewing = result.data;
  field('detailNotice').textContent = `${viewing.workerNm}님의 임시저장 내용입니다. 읽기 전용입니다.`;
  field('detailSystem').textContent = viewing.systemNm;
  field('detailName').textContent = viewing.tableNm;
  field('detailEngName').textContent = viewing.tableEngNm;
  field('detailState').textContent = viewing.tableNo ? '수정 중' : '임시저장';
  field('detailDefinition').textContent = viewing.definition || '';
  field('detailUpdated').textContent = [viewing.modifierNm, viewing.modifiedAt].filter(Boolean).join(' ');
  field('detailRows').replaceChildren(...viewing.columns.map(columnRow));
  if (viewing.columns.length === 0) {
    field('detailRows').replaceChildren(emptyRow(9, '컬럼이 없습니다.'));
  }
  field('openHistory').hidden = !viewing.tableNo;
  advices.show(viewing);
  field('detailDialog').showModal();
};

const openHistory = async () => {
  const result = await api('GET', `${company}/tables/${viewing.tableNo}/history`);
  if (!result.ok) {
    window.alert(messageOf(result, '불러오지 못했습니다.'));
    return;
  }
  field('historyRows').replaceChildren(
    ...result.data.map((item) =>
      el('tr', {}, ...[item.target, item.item, item.before, item.userNm, item.changedAt]
        .map((text) => el('td', { text: text || '' })))),
  );
  if (result.data.length === 0) {
    field('historyRows').replaceChildren(emptyRow(5, '변경 이력이 없습니다.'));
  }
  field('historyDialog').showModal();
};

wireDialogs();
field('searchForm').addEventListener('submit', (event) => {
  event.preventDefault();
  condition = { worker: field('searchWorker').value, old: String(field('searchOld').checked) };
  pager.reset();
  load();
});
field('saveWorker').addEventListener('click', saveWorker);
field('openHistory').addEventListener('click', openHistory);
field('closeDetail').addEventListener('click', () => {
  if (advices.confirmLeave()) {
    field('detailDialog').close();
  }
});
field('detailDialog').addEventListener('cancel', (event) => {
  if (!advices.confirmLeave()) {
    event.preventDefault();
  }
});
await load();
