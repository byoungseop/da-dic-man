import { createPager } from './lib/pager.js';
import { api, el, messageOf, wireDialogs } from './lib/ui.js';
import { tableEditor } from './table-editor.js';
import { columnRow } from './lib/column-row.js';
import { adviceSection } from './lib/advice.js';

const field = (id) => document.getElementById(id);
const company = `/api/companies/${encodeURIComponent(field('tablePage').dataset.co)}`;
const STATUS = {
  REGISTERED: { name: '등록', badge: 'badge ok' },
  EDITING: { name: '수정 중', badge: 'badge warn' },
  NEW_DRAFT: { name: '임시저장', badge: 'badge' },
};

const tableRows = field('tableRows');
const detailDialog = field('detailDialog');

let systems = [];
let condition = { sysNo: '', name: '', status: '', nonStandard: false };
let detail = null;

const { co, approver } = field('tablePage').dataset;
const advices = adviceSection(field('detailAdvices'), { coId: co, workCoId: co, canWrite: approver === 'true' });

const emptyRow = (columns, text) => el('tr', {}, el('td', { colspan: String(columns), text }));

const statusBadge = (status) => el('span', { class: STATUS[status].badge, text: STATUS[status].name });

const pager = createPager(field('pager'), () => load());

const load = async () => {
  const params = new URLSearchParams({ ...condition, ...pager.params() });
  const result = await api('GET', `${company}/tables?${params}`);
  if (!result.ok) {
    tableRows.replaceChildren(emptyRow(7, messageOf(result, '불러오지 못했습니다.')));
    return;
  }
  const data = result.data;
  if (!pager.show(data)) {
    await load();
    return;
  }
  field('total').textContent = `총 ${data.total}건`;
  tableRows.replaceChildren(
    ...data.items.map((item) =>
      el('tr', {},
        el('td', {}, el('a', { href: '#', text: item.tableNm, onclick: (event) => {
          event.preventDefault();
          openDetail(item);
        } })),
        el('td', { text: item.tableEngNm }),
        el('td', {}, statusBadge(item.status)),
        el('td', { text: String(item.columnCount) }),
        el('td', { text: String(item.nonStandardCount) }),
        el('td', { text: item.workerNm || '' }),
        el('td', { text: item.modifiedAt || '' })),
    ),
  );
  if (data.items.length === 0) {
    tableRows.replaceChildren(emptyRow(7, '조회 결과가 없습니다.'));
  }
  field('tableScroll').scrollTop = 0;
};

const showDetail = (view) => {
  detail = view;
  const notices = [];
  if (view.mine && view.status === 'EDITING') {
    notices.push('내가 임시저장한 수정본을 보고 있습니다. 다른 사용자에게는 등록본이 보입니다.');
  } else if (view.status !== 'REGISTERED' && !view.mine && view.workerNm) {
    notices.push(`${view.workerNm}님이 작업 중입니다.`);
  }
  field('detailNotice').textContent = notices.join(' ');
  field('detailNotice').hidden = notices.length === 0;
  field('detailSystem').textContent = view.systemNm;
  field('detailName').textContent = view.tableNm;
  field('detailEngName').textContent = view.tableEngNm;
  field('detailState').className = STATUS[view.status].badge;
  field('detailState').textContent = STATUS[view.status].name;
  field('detailDefinition').textContent = view.definition || '';
  field('detailUpdated').textContent = [view.modifiedAt, view.modifierNm].filter(Boolean).join(' ');
  field('detailRows').replaceChildren(...view.columns.map(columnRow));
  if (view.columns.length === 0) {
    field('detailRows').replaceChildren(emptyRow(9, '컬럼이 없습니다.'));
  }
  const newDraft = view.status === 'NEW_DRAFT';
  field('deleteTable').hidden = newDraft || !view.editable;
  field('cancelDraft').hidden = !view.cancellable;
  field('cancelDraft').textContent = newDraft ? '삭제' : '수정 취소';
  field('openHistory').hidden = newDraft;
  field('editTable').hidden = !view.editable;
  advices.show(view);
};

const openDetail = async ({ tableNo, draftNo }) => {
  const result = await api('GET', tableNo ? `${company}/tables/${tableNo}` : `${company}/drafts/${draftNo}`);
  if (!result.ok) {
    window.alert(messageOf(result, '불러오지 못했습니다.'));
    detailDialog.close();
    await load();
    return;
  }
  showDetail(result.data);
  if (!detailDialog.open) {
    detailDialog.showModal();
  }
};

const editor = tableEditor(company, () => systems, async (opened) => {
  await load();
  if (opened) {
    await openDetail(opened);
  }
});

const remove = async (url, question, fallback) => {
  if (!window.confirm(question)) {
    return;
  }
  const result = await api('DELETE', url);
  if (!result.ok) {
    window.alert(messageOf(result, fallback));
    await openDetail(detail);
    return;
  }
  detailDialog.close();
  await load();
};

const deleteTable = () => {
  if (!advices.confirmLeave()) {
    return;
  }
  const own = detail.mine ? ' 임시저장한 수정본도 함께 삭제합니다.' : '';
  remove(`${company}/tables/${detail.tableNo}?version=${detail.version}`,
    `테이블을 삭제할까요? 삭제 표시만 하고 이력은 보존합니다.${own}`, '삭제하지 못했습니다.');
};

const cancelDraft = () => {
  if (!advices.confirmLeave()) {
    return;
  }
  const newDraft = detail.status === 'NEW_DRAFT';
  remove(`${company}/drafts/${detail.draftNo}`,
    newDraft ? '임시저장한 테이블을 삭제할까요?' : '임시저장한 수정본을 버리고 수정을 취소할까요?',
    newDraft ? '삭제하지 못했습니다.' : '취소하지 못했습니다.');
};

const openHistory = async () => {
  const result = await api('GET', `${company}/tables/${detail.tableNo}/history`);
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
const systemResult = await api('GET', `${company}/systems`);
systems = systemResult.ok ? systemResult.data : [];
field('searchSystem').replaceChildren(
  el('option', { value: '', text: '전체' }),
  ...systems.map((system) => el('option', { value: String(system.sysNo), text: system.sysNm })),
);

field('searchForm').addEventListener('submit', (event) => {
  event.preventDefault();
  condition = {
    sysNo: field('searchSystem').value,
    name: field('searchName').value,
    status: field('searchStatus').value,
    nonStandard: field('searchNonStandard').checked,
  };
  pager.reset();
  load();
});
field('newTable').addEventListener('click', () => editor.open(null));
field('editTable').addEventListener('click', () => {
  if (!advices.confirmLeave()) {
    return;
  }
  detailDialog.close();
  editor.open(detail);
});
field('deleteTable').addEventListener('click', deleteTable);
field('cancelDraft').addEventListener('click', cancelDraft);
field('openHistory').addEventListener('click', openHistory);
field('closeDetail').addEventListener('click', () => {
  if (advices.confirmLeave()) {
    detailDialog.close();
  }
});
detailDialog.addEventListener('cancel', (event) => {
  if (!advices.confirmLeave()) {
    event.preventDefault();
  }
});
await load();

// 포털 카드의 링크로 들어오면 그 테이블을 바로 연다. 본인의 임시저장은 편집 팝업이다
const opened = new URLSearchParams(window.location.search);
const target = { tableNo: opened.get('table'), draftNo: opened.get('draft') };
if (target.tableNo || target.draftNo) {
  await openDetail(target);
  if (opened.get('edit') && detail && detail.editable) {
    detailDialog.close();
    editor.open(detail);
  }
}
