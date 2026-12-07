import { excelDownloadPopup } from './excel-download-popup.js';
import { menuButton } from './lib/menu-button.js';
import { createPager } from './lib/pager.js';
import { api, downloadForm, el, messageOf, wireDialogs } from './lib/ui.js';
import { openUsage, statusName, usageButton } from './lib/usage.js';
import { wordPopup } from './word-popup.js';
import { excelUploadPopup } from './excel-upload-popup.js';

const field = (id) => document.getElementById(id);
const page = field('wordPage');
const isApprover = page.dataset.approver === 'true';
const company = `/api/companies/${encodeURIComponent(page.dataset.co)}`;
const base = `${company}/words`;

const wordRows = field('wordRows');

let condition = { name: '', fullName: '' };

const emptyRow = (columns, text) => el('tr', {}, el('td', { colspan: String(columns), text }));

const pager = createPager(field('pager'), () => load());

const load = async () => {
  const params = new URLSearchParams({ ...condition, ...pager.params() });
  const result = await api('GET', `${base}?${params}`);
  if (!result.ok) {
    wordRows.replaceChildren(emptyRow(7, messageOf(result, '불러오지 못했습니다.')));
    return;
  }
  const data = result.data;
  if (!pager.show(data)) {
    await load();
    return;
  }
  field('total').textContent = `총 ${data.total}건`;
  field('total').dataset.count = String(data.total);
  wordRows.replaceChildren(
    ...data.items.map((item) =>
      el('tr', {}, el('td', {}, el('a', { href: '#', text: item.wordNm, onclick: (event) => {
        event.preventDefault();
        popup.openExisting(item.wordNo);
      } })), el('td', { text: item.engAbbrNm }), el('td', { text: item.engFullNm || '' }),
      el('td', { text: item.classWordYn }), el('td', { text: item.domainClasfNm || '' }),
      el('td', { text: item.synonymNms || '' }),
      el('td', { text: String(item.prioritySeq) }),
      el('td', {}, usageButton(item.usageCount, () => openUsage(`${base}/${item.wordNo}/usages`, item.wordNm,
        ['용어명', '영문명', '상태'], (u) => [u.termNm, u.termEngNm, statusName(u.status)])))),
    ),
  );
  if (data.items.length === 0) {
    wordRows.replaceChildren(emptyRow(8, '조회 결과가 없습니다.'));
  }
  field('wordScroll').scrollTop = 0;
};

wireDialogs();
field('searchForm').addEventListener('submit', (event) => {
  event.preventDefault();
  condition = { name: field('searchName').value, fullName: field('searchFull').value };
  pager.reset();
  load();
});
const popup = await wordPopup({ company, isApprover, onChanged: load });
const uploadPopup = excelUploadPopup({ base: `${base}/upload`, title: '단어 엑셀 업로드', nameHead: '한글명', isApprover, onChanged: load });
field('newWord').addEventListener('click', () => popup.open(null));
menuButton(field('excelMenu'), {
  label: '엑셀 작업',
  items: [
    { name: '엑셀 다운로드', onSelect: () => (field('total').dataset.count === '0' ? window.alert('조회 결과가 없어 다운로드할 수 없습니다.') : excelDownloadPopup({ label: '단어', count: field('total').dataset.count, url: `${base}.xlsx?${new URLSearchParams(condition)}` })) },
    { name: '양식 다운로드', onSelect: () => downloadForm('words') },
    { name: '엑셀 업로드', onSelect: () => uploadPopup.open() },
  ],
});
await load();
await popup.fillResubmit();
