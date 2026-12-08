import { excelDownloadPopup } from './excel-download-popup.js';
import { excelUploadPopup } from './excel-upload-popup.js';
import { menuButton } from './lib/menu-button.js';
import { createPager } from './lib/pager.js';
import { api, downloadForm, el, hide, keyboardRow, messageOf, once, show, wireDialogs } from './lib/ui.js';

const field = (id) => document.getElementById(id);
const page = field('codeValuePage');
const isApprover = page.dataset.approver === 'true';
const company = `/api/companies/${encodeURIComponent(page.dataset.co)}`;
const base = `${company}/code-domains`;

const domainRows = field('domainRows');
const valueRows = field('valueRows');
const message = field('valueMessage');

let keyword = '';
let selected = null;
let rows = [];
let domainOptions = [];
const upperCache = new Map();

const domainPager = createPager(field('domainPager'), () => loadDomains());
const valuePager = createPager(field('valuePager'), () => loadValues());

const emptyRow = (columns, text) => el('tr', {}, el('td', { colspan: String(columns), text }));
const dirty = () => rows.some((row) => row.changed());

const loadDomains = async () => {
  const params = new URLSearchParams({ keyword, ...domainPager.params() });
  const result = await api('GET', `${base}?${params}`);
  if (!result.ok) {
    domainRows.replaceChildren(emptyRow(4, messageOf(result, '불러오지 못했습니다.')));
    return;
  }
  const data = result.data;
  if (!domainPager.show(data)) {
    await loadDomains();
    return;
  }
  field('total').textContent = `총 ${data.total}건`;
  field('total').dataset.count = String(data.total);
  domainRows.replaceChildren(...data.items.map((item) => {
    const tr = el('tr', { class: 'selectable' },
      el('td', { text: item.domainNm }), el('td', { class: 'extra', text: item.mgmtType || '' }),
      el('td', { class: 'extra', text: item.format }), el('td', { class: 'extra', text: item.registered ? '등록' : '미등록' }));
    if (selected === item.domainNo) {
      tr.classList.add('on');
    }
    tr.addEventListener('click', () => choose(item.domainNo));
    return keyboardRow(tr);
  }));
  if (data.items.length === 0) {
    domainRows.replaceChildren(emptyRow(4, '조회 결과가 없습니다.'));
  }
};

const upperValues = async (domainNo) => {
  if (!upperCache.has(domainNo)) {
    const result = await api('GET', `${base}/${domainNo}/values/all`);
    upperCache.set(domainNo, result.ok ? result.data : []);
  }
  return upperCache.get(domainNo);
};

const fillUpperCodes = async (select, domainNo, current) => {
  const values = domainNo ? await upperValues(Number(domainNo)) : [];
  select.replaceChildren(el('option', { value: '', text: '' }),
    ...values.map((value) => el('option', { value: value.cdVal, text: `${value.cdVal} ${value.cdNm}` })));
  select.value = current || '';
};

const valueRow = (item) => {
  const isNew = item === null;
  const origin = item || { cdVal: '', cdNm: '', abbrNm: '', engNm: '', sortSeqno: null, useYn: 'Y', definition: '', higherDomainNo: null, higherCdVal: '' };
  const radio = `use-${valueRows.children.length}-${Math.random().toString(36).slice(2)}`;
  const code = el('input', { maxlength: '20', value: origin.cdVal });
  code.readOnly = !isNew;
  const name = el('input', { maxlength: '100', value: origin.cdNm });
  const abbr = el('input', { maxlength: '50', value: origin.abbrNm || '' });
  const eng = el('input', { maxlength: '100', value: origin.engNm || '' });
  const sort = el('input', { type: 'number', min: '0', max: '99999', step: '1', value: origin.sortSeqno === null ? '' : String(origin.sortSeqno) });
  const yes = el('input', { type: 'radio', name: radio, value: 'Y' });
  const no = el('input', { type: 'radio', name: radio, value: 'N' });
  (origin.useYn === 'N' ? no : yes).checked = true;
  const definition = el('input', { maxlength: '4000', value: origin.definition || '' });
  const upperDomain = el('select', {}, el('option', { value: '', text: '' }),
    ...domainOptions.filter((option) => option.domainNo !== selected)
      .map((option) => el('option', { value: String(option.domainNo), text: option.domainNm })));
  upperDomain.value = origin.higherDomainNo === null ? '' : String(origin.higherDomainNo);
  const upperCode = el('select');
  fillUpperCodes(upperCode, upperDomain.value, origin.higherCdVal);
  upperDomain.addEventListener('change', () => fillUpperCodes(upperCode, upperDomain.value, ''));

  const form = () => ({
    cdVal: code.value.trim(),
    cdNm: name.value.trim(),
    abbrNm: abbr.value.trim(),
    engNm: eng.value.trim(),
    sortSeqno: sort.value === '' ? null : Number(sort.value),
    useYn: no.checked ? 'N' : 'Y',
    definition: definition.value.trim(),
    higherDomainNo: upperDomain.value === '' ? null : Number(upperDomain.value),
    higherCdVal: upperCode.value,
  });
  const changed = () => {
    const now = form();
    if (isNew) {
      return Object.values(now).some((value) => value !== '' && value !== null && value !== 'Y');
    }
    return now.cdNm !== origin.cdNm || now.abbrNm !== (origin.abbrNm || '') || now.engNm !== (origin.engNm || '')
      || now.sortSeqno !== origin.sortSeqno || now.useYn !== origin.useYn || now.definition !== (origin.definition || '')
      || now.higherDomainNo !== origin.higherDomainNo || (now.higherCdVal || '') !== (origin.higherCdVal || '');
  };
  const note = el('span', { class: 'msg' });
  const tr = el('tr', {}, el('td', {}, code), el('td', {}, name), el('td', {}, abbr), el('td', {}, eng),
    el('td', {}, sort), el('td', {}, el('label', {}, yes, '예'), el('label', {}, no, '아니오')),
    el('td', {}, definition), el('td', {}, upperDomain), el('td', {}, upperCode, note));
  return { tr, isNew, form, changed, note };
};

const renderValues = (items) => {
  rows = items.map((item) => valueRow(item));
  valueRows.replaceChildren(...rows.map((row) => row.tr));
  if (rows.length === 0) {
    valueRows.replaceChildren(emptyRow(9, '등록된 유효값이 없습니다. [행 추가]로 입력하세요.'));
  }
};

const loadValues = async () => {
  const params = new URLSearchParams(valuePager.params());
  const result = await api('GET', `${base}/${selected}/values?${params}`);
  if (!result.ok) {
    show(message, messageOf(result, '불러오지 못했습니다.'));
    return;
  }
  const data = result.data;
  if (!valuePager.show(data)) {
    await loadValues();
    return;
  }
  hide(message);
  field('valueTitle').textContent = data.domain.domainNm;
  field('valueInfo').textContent = `${data.domain.mgmtType || ''} · ${data.domain.format} · 총 ${data.total}건`;
  renderValues(data.items);
};

const confirmLeave = () => !dirty() || window.confirm('저장하지 않은 내용이 있습니다. 버리고 이동하시겠습니까?');

const choose = async (domainNo) => {
  if (domainNo !== selected && !confirmLeave()) {
    return;
  }
  selected = domainNo;
  field('domainPane').classList.add('compact');
  field('valuePane').hidden = false;
  valuePager.reset();
  await loadDomains();
  await loadValues();
};

field('addValue').addEventListener('click', () => {
  if (selected === null) {
    return;
  }
  if (rows.length === 0) {
    valueRows.replaceChildren();
  }
  const row = valueRow(null);
  rows.unshift(row);
  valueRows.prepend(row.tr);
});

field('saveValues').addEventListener('click', once(async () => {
  const targets = rows.filter((row) => row.changed());
  if (targets.length === 0) {
    show(message, '바꾼 내용이 없습니다.');
    return;
  }
  let failed = 0;
  for (const row of targets) {
    const form = row.form();
    const result = row.isNew
      ? await api('POST', `${base}/${selected}/values`, form)
      : await api('PUT', `${base}/${selected}/values/${encodeURIComponent(form.cdVal)}`, form);
    if (result.ok) {
      const saved = valueRow(result.data);
      row.tr.replaceWith(saved.tr);
      rows[rows.indexOf(row)] = saved;
    } else {
      row.note.textContent = messageOf(result, '저장하지 못했습니다.');
      failed++;
    }
  }
  if (failed > 0) {
    show(message, `${targets.length - failed}건 저장, ${failed}건 실패했습니다. 실패한 행을 확인하세요.`);
    return;
  }
  upperCache.clear();
  await loadDomains();
  await loadValues();
  show(message, `${targets.length}건 저장했습니다.`);
}));

field('closeValues').addEventListener('click', async () => {
  if (!confirmLeave()) {
    return;
  }
  selected = null;
  rows = [];
  field('domainPane').classList.remove('compact');
  field('valuePane').hidden = true;
  await loadDomains();
});

field('searchForm').addEventListener('submit', async (event) => {
  event.preventDefault();
  keyword = field('keyword').value.trim();
  domainPager.reset();
  await loadDomains();
});

wireDialogs();
const uploadPopup = excelUploadPopup({ base: `${company}/code-values/upload`, title: '유효값 엑셀 업로드', nameHead: '코드 도메인 / 코드값', isApprover, noReason: true, onChanged: async () => {
  upperCache.clear();
  await loadDomains();
  if (selected !== null) {
    await loadValues();
  }
} });
menuButton(field('excelMenu'), {
  label: '엑셀 작업',
  items: [
    { name: '엑셀 다운로드', onSelect: () => (field('total').dataset.count === '0' ? window.alert('조회 결과가 없어 다운로드할 수 없습니다.') : excelDownloadPopup({ label: '유효값', count: field('total').dataset.count, url: `${company}/code-values.xlsx?${new URLSearchParams({ keyword })}` })) },
    { name: '양식 다운로드', onSelect: () => downloadForm('codes') },
    { name: '엑셀 업로드', onSelect: () => uploadPopup.open() },
  ],
});

const options = await api('GET', `${base}/options`);
domainOptions = options.ok ? options.data : [];
await loadDomains();
