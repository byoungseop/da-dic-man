import { comboBox } from './lib/combobox.js';
import { api, el, hide, messageOf, resubmitOf, show, wireDialogs } from './lib/ui.js';
import { openUsage, usageButton } from './lib/usage.js';

const field = (id) => document.getElementById(id);
const page = field('termPage');
const isApprover = page.dataset.approver === 'true';
const company = `/api/companies/${encodeURIComponent(page.dataset.co)}`;
const base = `${company}/terms`;

const termRows = field('termRows');
const codeRows = field('codeRows');
const termDialog = field('termDialog');
const statusDialog = field('statusDialog');
const termMessage = field('termMessage');
const statusMessage = field('statusMessage');

let condition = { name: '', domainName: '', status: '' };
let currentPage = 1;
let lastPage = 1;
let editing = null;
let domains = [];
let classes = [];
let nextStatus = null;
let composedKey = '';
let composeCount = 0;

const emptyRow = (columns, text) => el('tr', {}, el('td', { colspan: String(columns), text }));

const options = (select, items) => {
  select.replaceChildren(...items.map((item) => el('option', { value: item.cdVal, text: item.cdNm })));
};

const statusBadge = (status) =>
  el('span', { class: status === 'ACTIVE' ? 'badge ok' : 'badge bad', text: status === 'ACTIVE' ? '사용' : '사용 불가' });

const load = async () => {
  const params = new URLSearchParams({ ...condition, page: String(currentPage), size: field('pageSize').value });
  const result = await api('GET', `${base}?${params}`);
  if (!result.ok) {
    termRows.replaceChildren(emptyRow(6, messageOf(result, '불러오지 못했습니다.')));
    return;
  }
  const data = result.data;
  lastPage = Math.max(1, Math.ceil(data.total / data.size));
  if (currentPage > lastPage) {
    currentPage = lastPage;
    await load();
    return;
  }
  field('total').textContent = `총 ${data.total}건`;
  field('pageNo').textContent = `${data.page} / ${lastPage}`;
  field('prev').disabled = data.page <= 1;
  field('next').disabled = data.page >= lastPage;
  termRows.replaceChildren(
    ...data.items.map((item) =>
      el('tr', {}, el('td', {}, el('a', { href: '#', text: item.termNm, onclick: (event) => {
        event.preventDefault();
        openExisting(item.trmNo);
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

const wordKey = (input) => input.trim().split(/\s+/).join(' ').toUpperCase();

const compose = async () => {
  const input = field('wordInput').value;
  composedKey = wordKey(input);
  composeCount += 1;
  const request = composeCount;
  const result = await api('POST', `${base}/compositions`, { input });
  // 늦게 온 이전 조회 결과가 최신 결과를 덮지 않게 한다
  if (request !== composeCount) {
    return null;
  }
  if (!result.ok) {
    composedKey = null;
    show(termMessage, messageOf(result, '단어를 확인하지 못했습니다.'));
    return null;
  }
  const data = result.data;
  field('termName').value = data.termNm;
  field('termEngName').value = data.termEngNm;
  field('combination').textContent = data.combination;
  const missing = data.pieces.filter((piece) => piece.wordNo === null);
  if (missing.length > 0) {
    show(termMessage, missing
      .map((piece) => (piece.representative
        ? `'${piece.input}'은(는) 금칙어입니다. 대표 단어 '${piece.representative}'을(를) 사용하세요.`
        : `'${piece.input}'은(는) 등록되지 않은 단어입니다.`))
      .join(' '));
  } else {
    hide(termMessage);
  }
  return data;
};

const composeIfChanged = () => {
  if (wordKey(field('wordInput').value) !== composedKey) {
    compose();
  }
};

const showDomainFormat = () => {
  const domain = domains.find((item) => String(item.domainNo) === domainBox.value);
  field('termDomainFormat').value = domain ? domain.format : '';
};

const domainBox = comboBox(field('termDomain'), { placeholder: '도메인 검색', onChange: showDomainFormat });

const syncType = () => {
  const type = field('dataType').value;
  const needsLength = ['CHAR', 'VARCHAR', 'NUMERIC'].includes(type);
  if (!needsLength) {
    field('domainLength').value = '';
  }
  if (type !== 'NUMERIC') {
    field('domainPrecision').value = '';
  }
  field('domainLength').disabled = !needsLength;
  field('domainPrecision').disabled = type !== 'NUMERIC';
};

const syncGroup = () => {
  const group = field('domainGroup').value;
  options(field('domainClass'), classes.filter((item) => item.higherCdVal === group));
  field('codeSection').hidden = group !== 'CODE';
};

const syncWithDomain = () => {
  const withDomain = field('withDomain').checked;
  field('newDomainSection').hidden = !withDomain;
  domainBox.disabled = withDomain || field('withDomain').disabled;
  if (withDomain) {
    domainBox.value = '';
    field('termDomainFormat').value = '';
  } else {
    showDomainFormat();
  }
};

const codeRow = () => {
  const code = el('input', { maxlength: '20' });
  const name = el('input', { maxlength: '100' });
  const row = el('tr', {}, el('td', {}, code), el('td', {}, name));
  row.append(el('td', {}, el('button', { type: 'button', text: '삭제', onclick: () => row.remove() })));
  row.read = () => ({ cdVal: code.value.trim(), cdNm: name.value.trim(), useYn: 'Y' });
  return row;
};

const newDomainValues = () => ({
  groupCd: field('domainGroup').value,
  classCd: field('domainClass').value,
  dataTypeCd: field('dataType').value,
  length: field('domainLength').value === '' ? null : Number(field('domainLength').value),
  precision: field('domainPrecision').value === '' ? null : Number(field('domainPrecision').value),
  mgmtTypeCd: field('domainGroup').value === 'CODE' ? field('mgmtType').value : null,
  codeValues: field('domainGroup').value === 'CODE'
    ? [...codeRows.children].map((row) => row.read()).filter((value) => value.cdVal || value.cdNm)
    : [],
});

const open = async (term) => {
  const result = await api('GET', `${company}/domains?usable=true`);
  domains = result.ok ? result.data : [];
  editing = term;
  composedKey = wordKey(term ? term.wordInput : '');
  composeCount += 1;
  hide(termMessage);
  field('termTitle').textContent = term ? '용어 상세·편집' : '용어 등록';
  field('wordInput').value = term ? term.wordInput : '';
  field('termName').value = term ? term.termNm : '';
  field('combination').textContent = term ? term.combination : '';
  field('termEngName').value = term ? term.termEngNm : '';
  field('termDefinition').value = (term && term.definition) || '';
  domainBox.setItems(
    domains.map((domain) => ({ value: domain.domainNo, label: domain.domainNm, sub: domain.format })),
  );
  domainBox.value = term ? term.domainNo : '';
  const inUse = Boolean(term) && term.inUse;
  const pending = Boolean(term) && term.pending;
  field('inUse').hidden = !inUse;
  field('pending').hidden = !pending;
  field('wordInput').disabled = pending || inUse;
  field('termDefinition').disabled = pending;
  field('reasonRow').hidden = isApprover || pending;
  field('requestReason').value = '';
  field('withDomain').checked = false;
  field('withDomain').disabled = pending || inUse;
  field('domainGroup').selectedIndex = 0;
  field('dataType').value = 'VARCHAR';
  field('domainLength').value = '';
  field('domainPrecision').value = '';
  field('mgmtType').value = 'COMMON';
  codeRows.replaceChildren();
  syncGroup();
  syncType();
  syncWithDomain();
  field('checkTerm').hidden = !term;
  field('checkLabel').hidden = true;
  field('checkRows').hidden = true;
  field('saveTerm').hidden = pending;
  field('saveTerm').textContent = isApprover ? '저장' : '신청';
  field('disableTerm').hidden = !isApprover || !inUse || term.status !== 'ACTIVE' || pending;
  field('discardTerm').hidden = !isApprover || !term || inUse || pending;
  if (!termDialog.open) {
    termDialog.showModal();
  }
};

const openExisting = async (trmNo) => {
  const result = await api('GET', `${base}/${trmNo}`);
  if (!result.ok) {
    window.alert(messageOf(result, '불러오지 못했습니다.'));
    await load();
    return;
  }
  await open(result.data);
};

const check = async () => {
  const result = await api('GET', `${base}/${editing.trmNo}/validation`);
  if (!result.ok) {
    show(termMessage, messageOf(result, '점검하지 못했습니다.'));
    return;
  }
  field('checkRows').replaceChildren(
    ...result.data.map((item) =>
      el('div', {}, el('span', { class: item.ok ? 'badge ok' : 'badge bad', text: item.ok ? '정상' : '확인' }),
        ` ${item.label}`),
    ),
  );
  field('checkLabel').hidden = false;
  field('checkRows').hidden = false;
};

const save = async () => {
  hide(termMessage);
  let wordNos = editing && field('wordInput').value === editing.wordInput ? editing.wordNos : null;
  if (!wordNos) {
    const input = field('wordInput').value;
    const composition = await compose();
    if (!composition || input !== field('wordInput').value
      || composition.pieces.some((piece) => piece.wordNo === null)) {
      return;
    }
    wordNos = composition.pieces.map((piece) => piece.wordNo);
  }
  const withDomain = field('withDomain').checked;
  const form = {
    wordNos,
    domainNo: withDomain || domainBox.value === '' ? null : Number(domainBox.value),
    newDomain: withDomain ? newDomainValues() : null,
    definition: field('termDefinition').value,
    version: editing ? editing.version : null,
    requestReason: isApprover ? null : field('requestReason').value,
  };
  if (!window.confirm(isApprover ? '저장할까요?' : '신청할까요?')) {
    return;
  }
  const result = editing
    ? await api('PUT', `${base}/${editing.trmNo}`, form)
    : await api('POST', base, form);
  if (!result.ok) {
    show(termMessage, messageOf(result, isApprover ? '저장하지 못했습니다.' : '신청하지 못했습니다.'));
    return;
  }
  if (result.status === 202) {
    window.alert('신청했습니다. 처리 결과는 내 신청에서 확인하세요.');
  }
  if (editing) {
    termDialog.close();
  } else {
    await open(null);
    field('wordInput').focus();
  }
  await load();
};

const fillResubmit = async () => {
  const again = await resubmitOf();
  if (!again) {
    return;
  }
  const form = again.form;
  if (again.targetNo) {
    await openExisting(again.targetNo);
  } else {
    await open(null);
  }
  if (!termDialog.open || (editing && editing.pending)) {
    return;
  }
  field('termDefinition').value = form.definition || '';
  field('requestReason').value = form.requestReason || '';
  if (!field('wordInput').disabled) {
    field('wordInput').value = again.wordInput;
    await compose();
  }
  const added = form.newDomain;
  if (!added) {
    domainBox.value = form.domainNo === null ? '' : form.domainNo;
    showDomainFormat();
    return;
  }
  if (field('withDomain').disabled) {
    return;
  }
  field('withDomain').checked = true;
  field('domainGroup').value = added.groupCd;
  syncGroup();
  field('domainClass').value = added.classCd;
  field('dataType').value = added.dataTypeCd;
  field('domainLength').value = added.length === null ? '' : String(added.length);
  field('domainPrecision').value = added.precision === null ? '' : String(added.precision);
  field('mgmtType').value = added.mgmtTypeCd || 'COMMON';
  codeRows.replaceChildren(...added.codeValues.map((value) => {
    const row = codeRow();
    const [code, name] = row.querySelectorAll('input');
    code.value = value.cdVal;
    name.value = value.cdNm;
    return row;
  }));
  syncType();
  syncWithDomain();
};

const askStatus = (status) => {
  nextStatus = status;
  const discard = status === 'DISCARDED';
  field('statusTitle').textContent = discard ? '용어 폐기' : '용어 사용 불가';
  field('statusNotice').textContent = discard
    ? '폐기하면 되돌릴 수 없습니다.'
    : '되돌릴 수 없으며, 이 용어를 쓰는 컬럼마다 권고가 남습니다.';
  field('statusReason').value = '';
  hide(statusMessage);
  statusDialog.showModal();
};

const changeStatus = async () => {
  hide(statusMessage);
  const result = await api('PATCH', `${base}/${editing.trmNo}`, {
    status: nextStatus,
    reason: field('statusReason').value,
  });
  if (!result.ok) {
    show(statusMessage, messageOf(result, '처리하지 못했습니다.'));
    return;
  }
  statusDialog.close();
  termDialog.close();
  if (nextStatus === 'UNUSABLE') {
    window.alert(`사용 불가로 바꾸고 권고 ${result.data.adviceCount}건을 만들었습니다.`);
  }
  await load();
};

const codesOf = async (group) => {
  const result = await api('GET', `/api/codes/${group}`);
  return result.ok ? result.data : [];
};

wireDialogs();
classes = await codesOf('DOMAIN_CLASF_CD');
options(field('domainGroup'), await codesOf('DOMAIN_GRP_CD'));
options(field('dataType'), await codesOf('DATA_TYPE_CD'));
options(field('mgmtType'), await codesOf('CD_MGNT_TYPE_CD'));

field('withDomainVerb').textContent = isApprover ? '저장' : '신청';
field('newTerm').addEventListener('click', () => open(null));
field('searchForm').addEventListener('submit', (event) => {
  event.preventDefault();
  condition = {
    name: field('searchName').value,
    domainName: field('searchDomain').value,
    status: field('searchStatus').value,
  };
  currentPage = 1;
  load();
});
field('pageSize').addEventListener('change', () => {
  currentPage = 1;
  load();
});
field('prev').addEventListener('click', () => {
  currentPage = Math.max(1, currentPage - 1);
  load();
});
field('next').addEventListener('click', () => {
  currentPage = Math.min(lastPage, currentPage + 1);
  load();
});
field('wordInput').addEventListener('change', composeIfChanged);
field('wordInput').addEventListener('input', (event) => {
  if (!event.isComposing && /\s$/.test(event.target.value)) {
    composeIfChanged();
  }
});
field('withDomain').addEventListener('change', syncWithDomain);
field('domainGroup').addEventListener('change', syncGroup);
field('dataType').addEventListener('change', syncType);
field('addCode').addEventListener('click', () => codeRows.append(codeRow()));
field('checkTerm').addEventListener('click', check);
field('saveTerm').addEventListener('click', save);
field('discardTerm').addEventListener('click', () => askStatus('DISCARDED'));
field('disableTerm').addEventListener('click', () => askStatus('UNUSABLE'));
field('confirmStatus').addEventListener('click', changeStatus);
await load();
await fillResubmit();
const requested = new URLSearchParams(window.location.search).get('word');
if (requested !== null) {
  await open(null);
  field('wordInput').value = requested;
  if (requested) {
    await compose();
  }
}
