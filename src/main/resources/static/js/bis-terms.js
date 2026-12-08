import { excelDownloadPopup } from './excel-download-popup.js';
import { excelUploadPopup } from './excel-upload-popup.js';
import { menuButton } from './lib/menu-button.js';
import { createPager } from './lib/pager.js';
import { api, downloadForm, el, hide, keyboardRow, messageOf, show, wireDialogs } from './lib/ui.js';

const field = (id) => document.getElementById(id);
const company = `/api/companies/${encodeURIComponent(field('bisTermPage').dataset.co)}`;
const base = `${company}/bis-terms`;
const rows = field('termRows');
const message = field('editMessage');
const EMPTY = { bisTermNo: null, name: '', engName: '', alias: '', useYn: 'Y', definition: '' };

let keyword = '';
let editing = null;

const pager = createPager(field('pager'), () => load());

const formValues = () => ({
  name: field('termName').value.trim(),
  engName: field('termEngName').value.trim(),
  alias: field('termAlias').value.trim(),
  useYn: field('termUse').checked ? 'Y' : 'N',
  definition: field('termDefinition').value.trim(),
});

const dirty = () => editing !== null
  && Object.entries(formValues()).some(([key, value]) => value !== (editing[key] || ''));

const confirmLeave = () => !dirty() || window.confirm('저장하지 않은 내용이 있습니다. 버리고 이동하시겠습니까?');

const markSelected = () => {
  rows.querySelectorAll('tr').forEach((row) => row.classList.toggle('on',
    editing !== null && row.dataset.no === String(editing.bisTermNo)));
};

const edit = (item) => {
  editing = item;
  field('editTitle').textContent = item.bisTermNo === null ? '새 업무용어' : item.name;
  field('termName').value = item.name;
  field('termEngName').value = item.engName || '';
  field('termAlias').value = item.alias || '';
  field('termUse').checked = item.useYn !== 'N';
  field('termDefinition').value = item.definition || '';
  hide(message);
  field('editPane').hidden = false;
  markSelected();
};

const load = async () => {
  const params = new URLSearchParams({ keyword, ...pager.params() });
  const result = await api('GET', `${base}?${params}`);
  if (!result.ok) {
    rows.replaceChildren(el('tr', {}, el('td', { colspan: '4', text: messageOf(result, '불러오지 못했습니다.') })));
    return;
  }
  const data = result.data;
  if (!pager.show(data)) {
    await load();
    return;
  }
  field('total').textContent = `총 ${data.total}건`;
  field('total').dataset.count = String(data.total);
  rows.replaceChildren(...data.items.map((item) => {
    const row = el('tr', { class: 'selectable' }, el('td', { text: item.name }), el('td', { text: item.engName || '' }),
      el('td', { text: item.alias || '' }), el('td', { text: item.useYn }));
    row.dataset.no = String(item.bisTermNo);
    row.addEventListener('click', () => {
      if (confirmLeave()) {
        edit(item);
      }
    });
    return keyboardRow(row);
  }));
  if (data.items.length === 0) {
    rows.replaceChildren(el('tr', {}, el('td', { colspan: '4', text: '조회 결과가 없습니다.' })));
  }
  markSelected();
};

field('saveTerm').addEventListener('click', async () => {
  const form = formValues();
  if (!form.name) {
    show(message, '용어명은 필수입니다.');
    return;
  }
  if (!window.confirm('저장하시겠습니까?')) {
    return;
  }
  const result = editing.bisTermNo === null
    ? await api('POST', base, form)
    : await api('PUT', `${base}/${editing.bisTermNo}`, { ...form, version: editing.version });
  if (!result.ok) {
    if (result.status === 409) {
      await load();
    }
    show(message, messageOf(result, '저장하지 못했습니다.'));
    return;
  }
  edit(result.data);
  await load();
  show(message, '저장했습니다.');
});

field('newTerm').addEventListener('click', () => {
  if (confirmLeave()) {
    edit(EMPTY);
    field('termName').focus();
  }
});

field('closeTerm').addEventListener('click', () => {
  if (confirmLeave()) {
    editing = null;
    field('editPane').hidden = true;
    markSelected();
  }
});

field('searchForm').addEventListener('submit', async (event) => {
  event.preventDefault();
  keyword = field('keyword').value.trim();
  pager.reset();
  await load();
});

wireDialogs();
const uploadPopup = excelUploadPopup({ base: `${base}/upload`, title: '업무용어 엑셀 업로드', nameHead: '용어명', isApprover: false, noReason: true, onChanged: load });
menuButton(field('excelMenu'), {
  label: '엑셀 작업',
  items: [
    { name: '엑셀 다운로드', onSelect: () => (field('total').dataset.count === '0' ? window.alert('조회 결과가 없어 다운로드할 수 없습니다.') : excelDownloadPopup({ label: '업무용어', count: field('total').dataset.count, url: `${base}.xlsx?${new URLSearchParams({ keyword })}` })) },
    { name: '양식 다운로드', onSelect: () => downloadForm('bis-terms') },
    { name: '엑셀 업로드', onSelect: () => uploadPopup.open() },
  ],
});

await load();
