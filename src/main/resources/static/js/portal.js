import { api, el, messageOf } from './lib/ui.js';
import { kindName, openRequest, REQUEST_STATUS, targetName } from './lib/request-detail.js';

const field = (id) => document.getElementById(id);
const page = field('portalPage');
const isAdmin = page.dataset.admin === 'true';
const isApprover = page.dataset.approver === 'true';
const workCoId = page.dataset.co;
const KIND = { TABLE: '테이블 변경', COLUMN: '컬럼 변경' };

const cell = (text) => el('td', { text: text || '' });

const link = (text, onClick) => el('td', {}, el('a', { href: '#', text, onclick: (event) => {
  event.preventDefault();
  onClick();
} }));

const fill = async (body, columns, url, itemsOf, toRow) => {
  const result = await api('GET', url);
  if (!result.ok) {
    body.replaceChildren(el('tr', {}, el('td', { colspan: String(columns), text: messageOf(result, '불러오지 못했습니다.') })));
    return null;
  }
  const items = itemsOf(result.data);
  body.replaceChildren(...items.map(toRow));
  if (items.length === 0) {
    body.replaceChildren(el('tr', {}, el('td', { colspan: String(columns), text: '내용이 없습니다.' })));
  }
  return result.data;
};

const openTable = (query) => window.location.assign(`/tables?${new URLSearchParams(query)}`);

const loadRequests = async () => {
  const reload = () => loadRequests();
  const open = (item) => openRequest(item.rqtNo, { admin: isAdmin, onChanged: reload });
  await fill(field('myRows'), 5, '/api/requests?view=mine&card=true&size=5', (data) => data.items, (item) =>
    el('tr', {}, cell(item.coNm), cell(kindName(item)), link(targetName(item), () => open(item)),
      cell(item.requestedAt.slice(0, 10)), cell(REQUEST_STATUS[item.status])));
  if (!isApprover) {
    return;
  }
  field('approvalCard').hidden = false;
  const data = await fill(field('approvalRows'), 4, '/api/requests?view=approval&card=true&size=5', (result) => result.items,
    (item) => el('tr', {}, cell(kindName(item)), link(targetName(item), () => open(item)),
      cell(`${item.userNm}(${item.userId})`), cell(item.requestedAt.slice(0, 10))));
  field('approvalCount').textContent = data ? `${data.total}건` : '';
};

const adviceStatus = (item) => (item.status === 'IN_PROGRESS' ? `${item.processorNm} 처리 중` : '미확인');

const openAdviceTable = (item) => {
  if (item.coId !== workCoId) {
    window.alert(`작업 회사를 ${item.coNm}(으)로 변경한 뒤 확인하세요.`);
  } else if (item.tableNo) {
    openTable({ table: item.tableNo });
  } else if (item.draftNo) {
    openTable({ draft: item.draftNo });
  } else {
    window.alert('대상이 삭제되었습니다.');
  }
};

const openAdvice = (item) => {
  const dialog = el('dialog', {});
  const lines = [
    ['회사', item.coNm], ['대상 시스템', item.systemNm], ['테이블', item.tableNm], ['컬럼', item.columnNm],
    ['종류', KIND[item.kind] || item.kind], ['내용', item.content], ['상태', adviceStatus(item)],
    ['작성', `${item.writerNm || '자동'} ${item.writtenAt}`],
  ];
  dialog.append(
    el('div', {}, el('h2', { text: 'DA권고' }), el('div', { class: 'form' }, ...lines.flatMap(([label, value]) =>
      [el('span', { text: label }), el('span', { class: 'multiline', text: value || '' })]))),
    el('footer', {}, el('button', { type: 'button', text: '닫기', onclick: () => dialog.close() })));
  dialog.addEventListener('close', () => dialog.remove());
  document.body.append(dialog);
  dialog.showModal();
};

const loadAdvices = () => fill(field('adviceRows'), 6, '/api/advices', (data) => data, (item) =>
  el('tr', {}, cell(item.coNm), cell(item.systemNm), link(item.tableNm, () => openAdviceTable(item)), cell(item.writtenAt),
    link(item.columnNm ? `[${item.columnNm}] ${item.content}` : item.content, () => openAdvice(item)),
    cell(adviceStatus(item))));

const loadEditing = () => {
  field('workerHead').hidden = !isApprover;
  const columns = isApprover ? 5 : 4;
  return fill(field('editingRows'), columns, `/api/companies/${encodeURIComponent(workCoId)}/tables?editing=true`,
    (data) => data, (item) => {
      const key = item.tableNo ? { table: item.tableNo } : { draft: item.draftNo };
      const query = item.mine ? { ...key, edit: '1' } : key;
      return el('tr', {}, cell(item.systemNm), link(item.tableNm, () => openTable(query)),
        cell(item.status === 'EDITING' ? '수정 중' : '임시저장'), ...(isApprover ? [cell(item.workerNm)] : []),
        cell(item.savedAt));
    });
};

await Promise.all([loadRequests(), loadAdvices(), loadEditing()]);
