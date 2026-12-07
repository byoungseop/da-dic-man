import { excelDownloadPopup } from './excel-download-popup.js';
import { menuButton } from './lib/menu-button.js';
import { createPager } from './lib/pager.js';
import { api, downloadForm, el, messageOf, wireDialogs } from './lib/ui.js';
import { openUsage, usageButton } from './lib/usage.js';
import { excelUploadPopup } from './excel-upload-popup.js';
import { termPopup } from './term-popup.js';

const field = (id) => document.getElementById(id);
const page = field('termPage');
const isApprover = page.dataset.approver === 'true';
const company = `/api/companies/${encodeURIComponent(page.dataset.co)}`;
const base = `${company}/terms`;

const termRows = field('termRows');
let condition = { name: '', domainName: '', status: '' };

const emptyRow = (columns, text) => el('tr', {}, el('td', { colspan: String(columns), text }));

const statusBadge = (status) =>
  el('span', { class: status === 'ACTIVE' ? 'badge ok' : 'badge bad', text: status === 'ACTIVE' ? '사용' : '사용 불가' });

const pager = createPager(field('pager'), () => load());

const load = async () => {
  const params = new URLSearchParams({ ...condition, ...pager.params() });
  const result = await api('GET', `${base}?${params}`);
  if (!result.ok) {
    termRows.replaceChildren(emptyRow(6, messageOf(result, '불러오지 못했습니다.')));
    return;
  }
  const data = result.data;
  if (!pager.show(data)) {
    await load();
    return;
  }
  field('total').textContent = `총 ${data.total}건`;
  field('total').dataset.count = String(data.total);
  termRows.replaceChildren(
    ...data.items.map((item) =>
      el('tr', {}, el('td', {}, el('a', { href: '#', text: item.termNm, onclick: (event) => {
        event.preventDefault();
        popup.openExisting(item.trmNo);
      } })), el('td', { text: item.termEngNm }), el('td', { text: item.domainNm }),
      el('td', { text: item.format }), el('td', {}, statusBadge(item.status)),
      el('td', {}, usageButton(item.usageCount, () => openUsage(`${base}/${item.trmNo}/usages`, item.termNm,
        ['시스템', '테이블', '컬럼'], (u) => [u.systemNm, u.tableNm, u.columnNm])))),
    ),
  );
  if (data.items.length === 0) {
    termRows.replaceChildren(emptyRow(6, '조회 결과가 없습니다.'));
  }
  field('termScroll').scrollTop = 0;
};

wireDialogs();
const popup = await termPopup({ company, isApprover, onChanged: load });
const uploadPopup = excelUploadPopup({ base: `${base}/upload`, title: '용어 엑셀 업로드', nameHead: '용어명', isApprover, onChanged: load });

field('newTerm').addEventListener('click', () => popup.open(null));
menuButton(field('excelMenu'), {
  label: '엑셀 작업',
  items: [
    { name: '엑셀 다운로드', onSelect: () => (field('total').dataset.count === '0' ? window.alert('조회 결과가 없어 다운로드할 수 없습니다.') : excelDownloadPopup({ label: '용어', count: field('total').dataset.count, url: `${base}.xlsx?${new URLSearchParams(condition)}` })) },
    { name: '양식 다운로드', onSelect: () => downloadForm('terms') },
    { name: '엑셀 업로드', onSelect: () => uploadPopup.open() },
  ],
});
field('searchForm').addEventListener('submit', (event) => {
  event.preventDefault();
  condition = {
    name: field('searchName').value,
    domainName: field('searchDomain').value,
    status: field('searchStatus').value,
  };
  pager.reset();
  load();
});
await load();
await popup.fillResubmit();
const requested = new URLSearchParams(window.location.search).get('word');
if (requested !== null) {
  await popup.openWithWords(requested);
}
