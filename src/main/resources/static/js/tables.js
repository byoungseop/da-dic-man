import { bulkCheckPopup } from './bulk-check-popup.js';
import { ddlPopup } from './ddl-popup.js';
import { excelDownloadPopup } from './excel-download-popup.js';
import { menuButton } from './lib/menu-button.js';
import { createPager } from './lib/pager.js';
import { excelUploadPopup } from './excel-upload-popup.js';
import { api, downloadForm, el, messageOf, wireDialogs } from './lib/ui.js';
import { STATUS, tablePopup } from './table-popup.js';

const field = (id) => document.getElementById(id);
const company = `/api/companies/${encodeURIComponent(field('tablePage').dataset.co)}`;

const tableRows = field('tableRows');

let systems = [];
let condition = { sysNo: '', name: '', status: '', nonStandard: false };

const { co, approver } = field('tablePage').dataset;

const emptyRow = (columns, text) => el('tr', {}, el('td', { colspan: String(columns), text }));

const statusBadge = (status) => el('span', { class: STATUS[status].badge, text: STATUS[status].name });

const keyCell = (item) => {
  if (item.status === 'NEW_DRAFT') {
    return el('td');
  }
  if (item.status === 'EDITING') {
    return el('td', { class: 'hint', text: '수정 중' });
  }
  return el('td', {}, el('a', { href: '#', text: `FK ${item.foreignKeyCount} · 인덱스 ${item.indexCount}`, onclick: (event) => {
    event.preventDefault();
    popup.openKeys(item.tableNo);
  } }));
};

const pager = createPager(field('pager'), () => load());

const requireSystem = () => {
  window.alert('대상 시스템을 선택하세요.');
  field('searchSystem').focus();
};

const load = async () => {
  if (!condition.sysNo) {
    return;
  }
  const params = new URLSearchParams({ ...condition, ...pager.params() });
  const result = await api('GET', `${company}/tables?${params}`);
  if (!result.ok) {
    tableRows.replaceChildren(emptyRow(8, messageOf(result, '불러오지 못했습니다.')));
    return;
  }
  const data = result.data;
  if (!pager.show(data)) {
    await load();
    return;
  }
  const system = systems.find((item) => String(item.sysNo) === condition.sysNo);
  field('total').textContent = `${system ? system.sysNm : ''} · 총 ${data.total}건`;
  field('total').dataset.count = String(data.total);
  tableRows.replaceChildren(
    ...data.items.map((item) =>
      el('tr', {},
        el('td', {}, el('a', { href: '#', text: item.tableNm, onclick: (event) => {
          event.preventDefault();
          popup.openDetail(item);
        } })),
        el('td', { text: item.tableEngNm }),
        el('td', {}, statusBadge(item.status)),
        el('td', { text: String(item.columnCount) }),
        el('td', { text: String(item.nonStandardCount) }),
        el('td', { text: item.workerNm || '' }),
        el('td', { text: item.modifiedAt || '' }),
        keyCell(item)),
    ),
  );
  if (data.items.length === 0) {
    tableRows.replaceChildren(emptyRow(8, '조회 결과가 없습니다.'));
  }
  field('tableScroll').scrollTop = 0;
};

const popup = tablePopup({ company, co, approver, getSystems: () => systems, onChanged: load });

wireDialogs();
const systemResult = await api('GET', `${company}/systems`);
systems = systemResult.ok ? systemResult.data : [];
field('searchSystem').replaceChildren(
  el('option', { value: '', text: '선택' }),
  ...systems.map((system) => el('option', { value: String(system.sysNo), text: system.sysNm })),
);

field('searchForm').addEventListener('submit', (event) => {
  event.preventDefault();
  if (!field('searchSystem').value) {
    requireSystem();
    return;
  }
  condition = {
    sysNo: field('searchSystem').value,
    name: field('searchName').value,
    status: field('searchStatus').value,
    nonStandard: field('searchNonStandard').checked,
  };
  pager.reset();
  load();
});
field('newTable').addEventListener('click', () => popup.create());
const uploadPopup = excelUploadPopup({ base: `${company}/tables/upload`, title: '테이블 엑셀 업로드', nameHead: '테이블 / 컬럼', isApprover: approver === 'true', onChanged: load, getSystems: () => systems });
menuButton(field('excelMenu'), {
  label: '엑셀 작업',
  items: [
    { name: '엑셀 다운로드', onSelect: () => {
      if (!condition.sysNo) {
        requireSystem();
      } else if (field('total').dataset.count === '0') {
        window.alert('조회 결과가 없어 다운로드할 수 없습니다.');
      } else {
        excelDownloadPopup({ label: '테이블', count: field('total').dataset.count, url: `${company}/tables.xlsx?${new URLSearchParams(condition)}` });
      }
    } },
    { name: '양식 다운로드', onSelect: () => downloadForm('tables') },
    { name: '엑셀 업로드', onSelect: () => uploadPopup.open() },
  ],
});

field('bulkCheckButton')?.addEventListener('click', () => {
  bulkCheckPopup({ company, systems, sysNo: condition.sysNo, onChanged: load });
});

field('ddlButton')?.addEventListener('click', () => {
  if (!condition.sysNo) {
    requireSystem();
    return;
  }
  ddlPopup({ company, condition });
});

// 포털 카드의 링크로 들어오면 그 테이블을 바로 연다. 본인의 임시저장은 편집 팝업이다
const opened = new URLSearchParams(window.location.search);
const target = { tableNo: opened.get('table'), draftNo: opened.get('draft') };
if (target.tableNo || target.draftNo) {
  await popup.openFromLink(target, opened.get('edit'));
}
