import { excelDownloadPopup } from './excel-download-popup.js';
import { createPager } from './lib/pager.js';
import { api, el, messageOf } from './lib/ui.js';

const field = (id) => document.getElementById(id);
const page = field('excelErrorPage');
const isApprover = page.dataset.approver === 'true';
const company = `/api/companies/${encodeURIComponent(page.dataset.co)}/excel-errors`;
const tabNames = ['words', 'domains', 'terms', 'tables', 'codes', 'bis-terms'];
const tabButtons = [...document.querySelectorAll('[data-tab]')];

let tab = 'words';
let condition = { from: '', to: '', fileName: '', result: '', reason: '' };
let resultNames = {};
let reasonNames = {};
let request = 0;

const pager = createPager(field('pager'), () => load());

const fetchTab = (name) => {
  const params = new URLSearchParams({ ...condition, ...pager.params(), ...(name === tab ? {} : { page: '1' }) });
  return api('GET', `${company}/${name}?${params}`);
};

const showCount = (name, result) => {
  tabButtons.find((button) => button.dataset.tab === name).querySelector('span').textContent =
    result.ok ? String(result.data.total) : '';
};

const render = (data) => {
  const heads = ['등록일시', '파일명', '행', '작업구분', '등록결과', '사유구분', '검토내용', ...data.columns];
  field('errorHead').replaceChildren(el('tr', {}, ...heads.map((label) => el('th', { text: label }))));
  field('errorRows').replaceChildren(
    ...data.items.map((item) =>
      el('tr', {}, el('td', { text: item.uploadedAt }), el('td', { text: item.fileName }),
        el('td', { text: String(item.rowNo) }), el('td', { text: item.work || '' }),
        el('td', { text: resultNames[item.result] || item.result }),
        el('td', { text: item.reason ? reasonNames[item.reason] || item.reason : '' }), el('td', { text: item.message }),
        ...data.columns.map((column) => el('td', { text: item.values[column] || '' })))),
  );
  if (data.items.length === 0) {
    field('errorRows').replaceChildren(el('tr', {}, el('td', { colspan: String(heads.length), text: '조회 결과가 없습니다.' })));
  }
};

const load = async (names = [tab]) => {
  request += 1;
  const current = request;
  const results = await Promise.all(names.map(fetchTab));
  if (current !== request) {
    return;
  }
  names.forEach((name, i) => showCount(name, results[i]));
  const result = results[names.indexOf(tab)];
  if (!result.ok) {
    field('errorHead').replaceChildren();
    field('errorRows').replaceChildren(el('tr', {}, el('td', { text: messageOf(result, '불러오지 못했습니다.') })));
    return;
  }
  if (!pager.show(result.data)) {
    await load(names);
    return;
  }
  field('total').textContent = `총 ${result.data.total}건`;
  field('total').dataset.count = String(result.data.total);
  render(result.data);
};

const selectTab = (name) => {
  tab = name;
  pager.reset();
  tabButtons.forEach((button) => button.classList.toggle('primary', button.dataset.tab === tab));
};

field('downloadRows').addEventListener('click', () => {
  if (field('total').dataset.count === '0') {
    window.alert('조회 결과가 없어 다운로드할 수 없습니다.');
    return;
  }
  const params = new URLSearchParams(Object.entries(condition).filter(([, value]) => value));
  excelDownloadPopup({
    label: `${tabButtons.find((button) => button.dataset.tab === tab).firstChild.textContent.trim()} 오류 행`,
    count: field('total').dataset.count,
    url: `${company}/${tab}.xlsx?${params}`,
  });
});

field('searchForm').addEventListener('submit', (event) => {
  event.preventDefault();
  condition = {
    from: field('searchFrom').value,
    to: field('searchTo').value,
    fileName: field('searchFile').value,
    result: field('searchResult').value,
    reason: field('searchReason').value,
  };
  pager.reset();
  load(tabNames);
});
tabButtons.forEach((button) => button.addEventListener('click', () => {
  selectTab(button.dataset.tab);
  load();
}));

field('scopeNotice').hidden = isApprover;
const codes = await api('GET', '/api/codes/XLS_RSLT_CD');
if (codes.ok) {
  resultNames = Object.fromEntries(codes.data.map((code) => [code.cdVal, code.cdNm]));
  field('searchResult').append(...codes.data.map((code) => el('option', { value: code.cdVal, text: code.cdNm })));
}
const reasons = await api('GET', '/api/codes/XLS_RSN_CD');
if (reasons.ok) {
  reasonNames = Object.fromEntries(reasons.data.map((code) => [code.cdVal, code.cdNm]));
  field('searchReason').append(...reasons.data.map((code) => el('option', { value: code.cdVal, text: code.cdNm })));
}
selectTab(tab);
await load(tabNames);
