import { excelDownloadPopup } from './excel-download-popup.js';
import { menuButton } from './lib/menu-button.js';
import { createPager } from './lib/pager.js';
import { api, downloadForm, el, messageOf, wireDialogs } from './lib/ui.js';
import { openUsage, usageButton } from './lib/usage.js';
import { domainPopup } from './domain-popup.js';
import { excelUploadPopup } from './excel-upload-popup.js';

const field = (id) => document.getElementById(id);
const page = field('domainPage');
const isApprover = page.dataset.approver === 'true';
const company = `/api/companies/${encodeURIComponent(page.dataset.co)}`;
const base = `${company}/domains`;

const domainRows = field('domainRows');

let condition = { name: '', groupCd: '', classCd: '' };
const emptyRow = (columns, text) => el('tr', {}, el('td', { colspan: String(columns), text }));

const pager = createPager(field('pager'), () => load());

const load = async () => {
  const params = new URLSearchParams({ ...condition, ...pager.params() });
  const result = await api('GET', `${base}?${params}`);
  if (!result.ok) {
    domainRows.replaceChildren(emptyRow(5, messageOf(result, '불러오지 못했습니다.')));
    return;
  }
  const data = result.data;
  if (!pager.show(data)) {
    await load();
    return;
  }
  field('total').textContent = `총 ${data.total}건`;
  field('total').dataset.count = String(data.total);
  domainRows.replaceChildren(
    ...data.items.map((item) =>
      el('tr', {}, el('td', {}, el('a', { href: '#', text: item.domainNm, onclick: (event) => {
        event.preventDefault();
        popup.openExisting(item.domainNo);
      } })), el('td', { text: item.groupNm || '' }), el('td', { text: item.classNm || '' }),
      el('td', { text: item.format }),
      el('td', {}, usageButton(item.usageCount, () => openUsage(`${base}/${item.domainNo}/usages`, item.domainNm,
        ['종류', '한글명', '영문명'], (u) => [u.kind === 'TERM' ? '용어' : '컬럼', u.name, u.engName])))),
    ),
  );
  if (data.items.length === 0) {
    domainRows.replaceChildren(emptyRow(5, '조회 결과가 없습니다.'));
  }
  field('domainScroll').scrollTop = 0;
};

wireDialogs();
const popup = await domainPopup({ company, isApprover, onChanged: load });
const { codes, options, classesOf } = popup;
options(field('searchGroup'), codes.groups, '전체');
options(field('searchClass'), codes.classes, '전체');

field('newDomain').addEventListener('click', () => popup.open(null));
const uploadPopup = excelUploadPopup({ base: `${base}/upload`, title: '도메인 엑셀 업로드', nameHead: '도메인명', isApprover, onChanged: load });
menuButton(field('excelMenu'), {
  label: '엑셀 작업',
  items: [
    { name: '엑셀 다운로드', onSelect: () => (field('total').dataset.count === '0' ? window.alert('조회 결과가 없어 다운로드할 수 없습니다.') : excelDownloadPopup({ label: '도메인', count: field('total').dataset.count, url: `${base}.xlsx?${new URLSearchParams(condition)}` })) },
    { name: '양식 다운로드', onSelect: () => downloadForm('domains') },
    { name: '엑셀 업로드', onSelect: () => uploadPopup.open() },
  ],
});
field('searchGroup').addEventListener('change', () => {
  const group = field('searchGroup').value;
  options(field('searchClass'), group ? classesOf(group) : codes.classes, '전체');
});
field('searchForm').addEventListener('submit', (event) => {
  event.preventDefault();
  condition = {
    name: field('searchName').value,
    groupCd: field('searchGroup').value,
    classCd: field('searchClass').value,
  };
  pager.reset();
  load();
});
await load();
await popup.fillResubmit();
