import { createPager } from './lib/pager.js';
import { adviceBadge, ADVICE_KIND, openAdvice } from './lib/advice.js';
import { api, el, fillSelect, hide, messageOf, show, wireDialogs } from './lib/ui.js';

const field = (id) => document.getElementById(id);
const page = field('advicePage');
const workCoId = page.dataset.co;
const company = `/api/companies/${encodeURIComponent(workCoId)}`;
const all = new URLSearchParams(window.location.search).get('scope') === 'all';
const rows = field('adviceRows');
const writeDialog = field('writeDialog');
const writeMessage = field('writeMessage');

let condition = { tableName: '', status: '' };
let tables = [];
let columns = [];
let columnRequest = 0;

const emptyRow = (text) => el('tr', {}, el('td', { colspan: all ? '8' : '7', text }));

const toRow = (item) => el('tr', {},
  ...(all ? [el('td', { text: item.coNm })] : []),
  el('td', { text: item.systemNm }),
  el('td', { text: item.tableNm }),
  el('td', { text: item.columnNm || '' }),
  el('td', { text: ADVICE_KIND[item.kind] || item.kind }),
  el('td', {}, el('a', { href: '#', text: item.content, onclick: (event) => {
    event.preventDefault();
    openAdvice(item, { workCoId, onChanged: load });
  } })),
  el('td', {}, adviceBadge(item)),
  el('td', { text: item.writtenAt }));

const pager = createPager(field('pager'), () => load());

const load = async () => {
  const params = new URLSearchParams({ ...condition, ...pager.params() });
  const result = await api('GET', `${all ? '/api' : company}/advices?${params}`);
  if (!result.ok) {
    rows.replaceChildren(emptyRow(messageOf(result, '불러오지 못했습니다.')));
    return;
  }
  const data = result.data;
  if (!pager.show(data)) {
    await load();
    return;
  }
  field('total').textContent = `총 ${data.total}건`;
  rows.replaceChildren(...data.items.map(toRow));
  if (data.items.length === 0) {
    rows.replaceChildren(emptyRow('권고가 없습니다.'));
  }
};

const showColumns = () => {
  const column = field('writeKind').value === 'COLUMN';
  field('writeColumnLabel').hidden = !column;
  field('writeColumn').hidden = !column;
};

const indexed = (select, items, labelOf) =>
  fillSelect(select, items.map((item, i) => ({ item, i })), ({ i }) => String(i), ({ item }) => labelOf(item));

const loadColumns = async () => {
  columnRequest += 1;
  const request = columnRequest;
  columns = [];
  field('writeColumn').replaceChildren();
  const table = tables[field('writeTable').value];
  if (!table) {
    return;
  }
  const result = await api('GET', table.tableNo ? `${company}/tables/${table.tableNo}` : `${company}/drafts/${table.draftNo}`);
  if (request !== columnRequest) {
    return;
  }
  if (!result.ok) {
    show(writeMessage, messageOf(result, '불러오지 못했습니다.'));
    return;
  }
  columns = result.data.columns.filter((column) => column.deleteYn !== 'Y');
  indexed(field('writeColumn'), columns, (column) => column.columnNm);
};

const loadTables = async () => {
  hide(writeMessage);
  const sysNo = field('writeSystem').value;
  const result = sysNo ? await api('GET', `${company}/tables?${new URLSearchParams({ sysNo, size: '500' })}`) : null;
  tables = result && result.ok ? result.data.items : [];
  if (result && !result.ok) {
    show(writeMessage, messageOf(result, '불러오지 못했습니다.'));
  }
  indexed(field('writeTable'), tables, (table) => table.tableNm);
  await loadColumns();
};

const openWrite = async () => {
  const result = await api('GET', `${company}/systems`);
  if (!result.ok) {
    window.alert(messageOf(result, '불러오지 못했습니다.'));
    return;
  }
  fillSelect(field('writeSystem'), result.data, (system) => String(system.sysNo), (system) => system.sysNm);
  field('writeKind').value = 'COLUMN';
  field('writeText').value = '';
  showColumns();
  writeDialog.showModal();
  await loadTables();
};

const save = async () => {
  const table = tables[field('writeTable').value];
  const kind = field('writeKind').value;
  const column = kind === 'COLUMN' ? columns[field('writeColumn').value] : null;
  const content = field('writeText').value.trim();
  if (!table || (kind === 'COLUMN' && !column)) {
    show(writeMessage, '대상을 선택하세요.');
    return;
  }
  if (!content) {
    show(writeMessage, '권고 내용을 입력하세요.');
    return;
  }
  const key = !column ? (table.tableNo ? { tableNo: table.tableNo } : { draftNo: table.draftNo })
    : (column.columnNo ? { columnNo: column.columnNo } : { draftColumnNo: column.tempColumnNo });
  field('saveAdvice').disabled = true;
  const result = await api('POST', `${company}/advices`, { advices: [{ ...key, kind, content }] });
  field('saveAdvice').disabled = false;
  if (!result.ok) {
    show(writeMessage, messageOf(result, '저장하지 못했습니다.'));
    return;
  }
  writeDialog.close();
  await load();
};

wireDialogs();
field('companyHead').hidden = !all;
field('allNotice').hidden = !all;
field('newAdvice').hidden = all || page.dataset.approver !== 'true';
field('searchForm').addEventListener('submit', (event) => {
  event.preventDefault();
  condition = { tableName: field('searchTable').value, status: field('searchStatus').value };
  pager.reset();
  load();
});
field('newAdvice').addEventListener('click', openWrite);
field('writeSystem').addEventListener('change', loadTables);
field('writeTable').addEventListener('change', loadColumns);
field('writeKind').addEventListener('change', showColumns);
field('saveAdvice').addEventListener('click', save);
await load();
