import { api, el, hide, messageOf, resubmitOf, show, wireDialogs } from './lib/ui.js';
import { openUsage, usageButton } from './lib/usage.js';

const field = (id) => document.getElementById(id);
const page = field('domainPage');
const isApprover = page.dataset.approver === 'true';
const base = `/api/companies/${encodeURIComponent(page.dataset.co)}/domains`;

const domainRows = field('domainRows');
const codeRows = field('codeRows');
const domainDialog = field('domainDialog');
const discardDialog = field('discardDialog');
const domainMessage = field('domainMessage');
const discardMessage = field('discardMessage');
const editableIds = ['domainGroup', 'domainClass', 'dataType', 'domainDefinition', 'mgmtType'];

let condition = { name: '', groupCd: '', classCd: '' };
let currentPage = 1;
let lastPage = 1;
let editing = null;
let codes = { groups: [], classes: [], types: [], mgmts: [] };

const emptyRow = (columns, text) => el('tr', {}, el('td', { colspan: String(columns), text }));

const options = (select, items, blank) => {
  const list = items.map((item) => el('option', { value: item.cdVal, text: item.cdNm }));
  if (blank !== undefined) {
    list.unshift(el('option', { value: '', text: blank }));
  }
  select.replaceChildren(...list);
};

const classesOf = (group) => codes.classes.filter((item) => item.higherCdVal === group);

const fieldsEditable = () => !(editing && (editing.inUse || editing.pending));

const syncType = () => {
  const type = field('dataType').value;
  const needsLength = ['CHAR', 'VARCHAR', 'NUMERIC'].includes(type);
  const needsPrecision = type === 'NUMERIC';
  if (!needsLength) {
    field('domainLength').value = '';
  }
  if (!needsPrecision) {
    field('domainPrecision').value = '';
  }
  field('domainLength').disabled = !fieldsEditable() || !needsLength;
  field('domainPrecision').disabled = !fieldsEditable() || !needsPrecision;
  const typeName = (codes.types.find((item) => item.cdVal === type) || {}).cdNm || '';
  const length = field('domainLength').value;
  const precision = field('domainPrecision').value;
  field('domainFormat').value = length ? `${typeName}(${length}${precision ? `,${precision}` : ''})` : typeName;
};

const syncGroup = () => {
  field('codeSection').hidden = field('domainGroup').value !== 'CODE';
};

const codeRow = (value) => {
  const code = el('input', { maxlength: '20' });
  const name = el('input', { maxlength: '100' });
  const use = el('input', { type: 'checkbox' });
  code.value = value ? value.cdVal : '';
  name.value = value ? value.cdNm : '';
  use.checked = !value || value.useYn === 'Y';
  code.disabled = Boolean(value);
  const row = el('tr', {}, el('td', {}, code), el('td', {}, name), el('td', {}, use));
  const remove = el('button', { type: 'button', text: '삭제', onclick: () => row.remove() });
  row.append(el('td', {}, ...(value ? [] : [remove])));
  row.original = value;
  row.read = () => ({ cdVal: code.value.trim(), cdNm: name.value.trim(), useYn: use.checked ? 'Y' : 'N' });
  return row;
};

const formValues = () => ({
  domainNm: field('domainName').value,
  groupCd: field('domainGroup').value,
  classCd: field('domainClass').value,
  dataTypeCd: field('dataType').value,
  length: field('domainLength').value === '' ? null : Number(field('domainLength').value),
  precision: field('domainPrecision').value === '' ? null : Number(field('domainPrecision').value),
  definition: field('domainDefinition').value,
  mgmtTypeCd: field('domainGroup').value === 'CODE' ? field('mgmtType').value : null,
});

const fieldsChanged = (form) =>
  form.groupCd !== editing.groupCd || form.classCd !== editing.classCd || form.dataTypeCd !== editing.dataTypeCd
  || form.length !== editing.length || form.precision !== editing.precision
  || form.definition.trim() !== (editing.definition || '') || form.mgmtTypeCd !== editing.mgmtTypeCd;

const open = (domain) => {
  editing = domain;
  hide(domainMessage);
  field('domainTitle').textContent = domain ? '도메인 상세·편집' : '도메인 등록';
  field('domainName').value = domain ? domain.domainNm : '';
  field('domainGroup').value = domain ? domain.groupCd : codes.groups[0].cdVal;
  options(field('domainClass'), classesOf(field('domainGroup').value));
  if (domain) {
    field('domainClass').value = domain.classCd;
  }
  field('dataType').value = domain ? domain.dataTypeCd : 'VARCHAR';
  field('domainLength').value = domain && domain.length !== null ? String(domain.length) : '';
  field('domainPrecision').value = domain && domain.precision !== null ? String(domain.precision) : '';
  field('domainDefinition').value = (domain && domain.definition) || '';
  field('mgmtType').value = (domain && domain.mgmtTypeCd) || 'COMMON';
  field('inUse').hidden = !(domain && domain.inUse);
  field('pending').hidden = !(domain && domain.pending);
  field('reasonRow').hidden = isApprover || !fieldsEditable();
  field('requestReason').value = '';
  field('domainName').disabled = Boolean(domain);
  editableIds.forEach((id) => {
    field(id).disabled = !fieldsEditable();
  });
  codeRows.replaceChildren(...(domain ? domain.codeValues.map(codeRow) : []));
  field('saveDomain').hidden = !isApprover && !fieldsEditable() && domain.groupCd !== 'CODE';
  field('saveDomain').textContent = !isApprover && fieldsEditable() ? '신청' : '저장';
  field('discardDomain').hidden = !isApprover || !domain || domain.inUse || domain.pending;
  syncType();
  syncGroup();
  if (!domainDialog.open) {
    domainDialog.showModal();
  }
};

const load = async () => {
  const params = new URLSearchParams({ ...condition, page: String(currentPage), size: field('pageSize').value });
  const result = await api('GET', `${base}?${params}`);
  if (!result.ok) {
    domainRows.replaceChildren(emptyRow(5, messageOf(result, '불러오지 못했습니다.')));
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
  domainRows.replaceChildren(
    ...data.items.map((item) =>
      el('tr', {}, el('td', {}, el('a', { href: '#', text: item.domainNm, onclick: (event) => {
        event.preventDefault();
        openExisting(item.domainNo);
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

const openExisting = async (domainNo) => {
  const result = await api('GET', `${base}/${domainNo}`);
  if (!result.ok) {
    window.alert(messageOf(result, '불러오지 못했습니다.'));
    await load();
    return;
  }
  open(result.data);
};

const save = async () => {
  const form = formValues();
  const rows = form.groupCd === 'CODE' ? [...codeRows.children] : [];
  const added = rows.filter((row) => !row.original).map((row) => row.read()).filter((v) => v.cdVal || v.cdNm);
  const changed = rows
    .filter((row) => row.original)
    .map((row) => ({ before: row.original, after: row.read() }))
    .filter(({ before, after }) => before.cdNm !== after.cdNm || before.useYn !== after.useYn)
    .map(({ after }) => after);
  const updateFields = Boolean(editing) && fieldsEditable() && fieldsChanged(form);
  hide(domainMessage);
  if (editing && !updateFields && added.length === 0 && changed.length === 0) {
    show(domainMessage, '변경한 내용이 없습니다.');
    return;
  }
  const requesting = !isApprover && (!editing || updateFields);
  const requestReason = requesting ? field('requestReason').value : null;
  const failed = requesting ? '신청하지 못했습니다.' : '저장하지 못했습니다.';
  if (!window.confirm(requesting ? '신청할까요?' : '저장할까요?')) {
    return;
  }
  if (!editing) {
    const created = await api('POST', base, { ...form, codeValues: added, requestReason });
    if (!created.ok) {
      show(domainMessage, messageOf(created, failed));
      return;
    }
    if (created.status === 202) {
      window.alert('신청했습니다. 처리 결과는 내 신청에서 확인하세요.');
    }
    open(null);
    field('domainName').focus();
    await load();
    return;
  }
  const domainNo = editing.domainNo;
  const url = `${base}/${domainNo}`;
  if (updateFields) {
    const updated = await api('PUT', url, { ...form, version: editing.version, requestReason });
    if (!updated.ok) {
      show(domainMessage, messageOf(updated, failed));
      return;
    }
    if (updated.status === 202) {
      window.alert('신청했습니다. 처리 결과는 내 신청에서 확인하세요.');
    }
  }
  const requests = [
    ...changed.map((value) => ['PATCH', `${url}/code-values/${encodeURIComponent(value.cdVal)}`, value]),
    ...added.map((value) => ['POST', `${url}/code-values`, value]),
  ];
  const failures = [];
  for (const [method, target, value] of requests) {
    const result = await api(method, target, value);
    if (!result.ok) {
      failures.push(`${value.cdVal}: ${messageOf(result, '저장하지 못했습니다.')}`);
    }
  }
  await load();
  if (failures.length > 0) {
    await openExisting(domainNo);
    show(domainMessage, failures.join(' / '));
    return;
  }
  domainDialog.close();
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
    open(null);
    field('domainName').value = form.domainNm;
  }
  if (!domainDialog.open || !fieldsEditable()) {
    return;
  }
  field('domainGroup').value = form.groupCd;
  options(field('domainClass'), classesOf(form.groupCd));
  field('domainClass').value = form.classCd;
  field('dataType').value = form.dataTypeCd;
  field('domainLength').value = form.length === null ? '' : String(form.length);
  field('domainPrecision').value = form.precision === null ? '' : String(form.precision);
  field('domainDefinition').value = form.definition || '';
  field('mgmtType').value = form.mgmtTypeCd || 'COMMON';
  field('requestReason').value = form.requestReason || '';
  if (!again.targetNo) {
    codeRows.replaceChildren(...form.codeValues.map((value) => {
      const row = codeRow(null);
      const [code, name, use] = row.querySelectorAll('input');
      code.value = value.cdVal;
      name.value = value.cdNm;
      use.checked = value.useYn === 'Y';
      return row;
    }));
  }
  syncType();
  syncGroup();
};

const discard = async () => {
  hide(discardMessage);
  const result = await api('PATCH', `${base}/${editing.domainNo}`, {
    status: 'DISCARDED',
    reason: field('discardReason').value,
  });
  if (!result.ok) {
    show(discardMessage, messageOf(result, '폐기하지 못했습니다.'));
    return;
  }
  discardDialog.close();
  domainDialog.close();
  await load();
};

const codesOf = async (group) => {
  const result = await api('GET', `/api/codes/${group}`);
  return result.ok ? result.data : [];
};

wireDialogs();
codes = {
  groups: await codesOf('DOMAIN_GRP_CD'),
  classes: await codesOf('DOMAIN_CLASF_CD'),
  types: await codesOf('DATA_TYPE_CD'),
  mgmts: await codesOf('CD_MGNT_TYPE_CD'),
};
options(field('searchGroup'), codes.groups, '전체');
options(field('searchClass'), codes.classes, '전체');
options(field('domainGroup'), codes.groups);
options(field('dataType'), codes.types);
options(field('mgmtType'), codes.mgmts);

field('newDomain').addEventListener('click', () => open(null));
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
field('domainGroup').addEventListener('change', () => {
  options(field('domainClass'), classesOf(field('domainGroup').value));
  syncGroup();
});
field('dataType').addEventListener('change', syncType);
field('domainLength').addEventListener('input', syncType);
field('domainPrecision').addEventListener('input', syncType);
field('addCode').addEventListener('click', () => codeRows.append(codeRow(null)));
field('saveDomain').addEventListener('click', save);
field('discardDomain').addEventListener('click', () => {
  field('discardReason').value = '';
  hide(discardMessage);
  discardDialog.showModal();
});
field('confirmDiscard').addEventListener('click', discard);
await load();
await fillResubmit();
