import { createPager } from './lib/pager.js';
import { api, el, hide, messageOf, resubmitOf, show, wireDialogs } from './lib/ui.js';
import { openUsage, statusName, usageButton } from './lib/usage.js';

const field = (id) => document.getElementById(id);
const page = field('wordPage');
const isApprover = page.dataset.approver === 'true';
const base = `/api/companies/${encodeURIComponent(page.dataset.co)}/words`;

const wordRows = field('wordRows');
const synonymRows = field('synonymRows');
const wordDialog = field('wordDialog');
const discardDialog = field('discardDialog');
const wordMessage = field('wordMessage');
const discardMessage = field('discardMessage');

let condition = { name: '', fullName: '' };
let editing = null;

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
  wordRows.replaceChildren(
    ...data.items.map((item) =>
      el('tr', {}, el('td', {}, el('a', { href: '#', text: item.wordNm, onclick: (event) => {
        event.preventDefault();
        openExisting(item.wordNo);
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

const toggleDomainClass = () => {
  const checked = field('classWord').checked;
  if (!checked) {
    field('domainClass').value = '';
  }
  field('domainClass').disabled = !checked || Boolean(editing && editing.pending);
};

const loadDomainClasses = async () => {
  const result = await api('GET', '/api/codes/DOMAIN_CLASF_CD');
  const codes = result.ok ? result.data : [];
  field('domainClass').replaceChildren(el('option', { value: '', text: '선택' }),
    ...codes.map((code) => el('option', { value: code.cdVal, text: code.cdNm })));
};

const renderSynonyms = (synonyms) => {
  const editable = isApprover && editing !== null && field('wordAbbr').value.trim().toUpperCase() === editing.engAbbrNm;
  synonymRows.replaceChildren(
    ...synonyms.map((synonym) => {
      const input = el('input', { type: 'number', min: '1', value: String(synonym.prioritySeq) });
      input.disabled = !editable;
      input.dataset.wordNo = String(synonym.wordNo);
      return el('tr', {}, el('td', { text: synonym.wordNm }), el('td', { text: synonym.engFullNm || '' }),
        el('td', {}, input));
    }),
  );
  if (synonyms.length === 0) {
    synonymRows.replaceChildren(emptyRow(3, '이음동의어가 없습니다.'));
  }
};

const loadSynonyms = async () => {
  const abbr = field('wordAbbr').value.trim();
  if (!abbr) {
    renderSynonyms([]);
    return;
  }
  const result = await api('GET', `${base}/synonyms?${new URLSearchParams({ abbr })}`);
  if (result.ok && abbr === field('wordAbbr').value.trim()) {
    renderSynonyms(result.data);
  }
};

const open = (word) => {
  editing = word;
  hide(wordMessage);
  field('wordTitle').textContent = word ? '단어 상세·편집' : '단어 등록';
  field('wordName').value = word ? word.wordNm : '';
  field('wordAbbr').value = word ? word.engAbbrNm : '';
  field('wordFull').value = (word && word.engFullNm) || '';
  field('classWord').checked = Boolean(word) && word.classWordYn === 'Y';
  field('domainClass').value = (word && word.domainClasfCd) || '';
  field('wordDefinition').value = (word && word.definition) || '';
  field('wordForbidden').value = word ? word.forbiddenWords.join(', ') : '';
  const inUse = Boolean(word) && word.inUse;
  const pending = Boolean(word) && word.pending;
  field('inUse').hidden = !inUse;
  field('pending').hidden = !pending;
  field('wordName').disabled = Boolean(word);
  field('wordAbbr').disabled = pending || inUse;
  ['wordFull', 'wordDefinition', 'wordForbidden'].forEach((id) => {
    field(id).disabled = pending;
  });
  field('classWord').disabled = pending || inUse;
  toggleDomainClass();
  field('reasonRow').hidden = isApprover || pending;
  field('requestReason').value = '';
  field('saveWord').hidden = pending && !isApprover;
  field('saveWord').textContent = isApprover ? '저장' : '신청';
  field('discardWord').hidden = !isApprover || !word || inUse || pending;
  renderSynonyms(word ? word.synonyms : []);
  if (!wordDialog.open) {
    wordDialog.showModal();
  }
};

const openExisting = async (wordNo) => {
  const result = await api('GET', `${base}/${wordNo}`);
  if (!result.ok) {
    window.alert(messageOf(result, '불러오지 못했습니다.'));
    await load();
    return;
  }
  open(result.data);
};

const fillResubmit = async () => {
  const again = await resubmitOf();
  if (!again) {
    return;
  }
  if (again.targetNo) {
    await openExisting(again.targetNo);
  } else {
    open(null);
    field('wordName').value = again.form.wordNm;
  }
  if (!wordDialog.open || (editing && editing.pending)) {
    return;
  }
  field('wordAbbr').value = again.form.engAbbrNm;
  field('wordFull').value = again.form.engFullNm || '';
  if (!field('classWord').disabled) {
    field('classWord').checked = again.form.classWordYn === 'Y';
  }
  field('domainClass').value = again.form.domainClasfCd || '';
  toggleDomainClass();
  field('wordDefinition').value = again.form.definition || '';
  field('wordForbidden').value = again.form.forbiddenWords || '';
  field('requestReason').value = again.form.requestReason || '';
  await loadSynonyms();
};

const priorityOrder = () =>
  [...synonymRows.querySelectorAll('input:not(:disabled)')]
    .map((input, index) => ({ wordNo: Number(input.dataset.wordNo), seq: Number(input.value), index }))
    .sort((a, b) => a.seq - b.seq || a.index - b.index)
    .map((row) => row.wordNo);

const save = async () => {
  const form = {
    wordNm: field('wordName').value,
    engAbbrNm: field('wordAbbr').value,
    engFullNm: field('wordFull').value,
    classWordYn: field('classWord').checked ? 'Y' : 'N',
    domainClasfCd: field('domainClass').value || null,
    definition: field('wordDefinition').value,
    forbiddenWords: field('wordForbidden').value,
    priorityOrder: editing && isApprover ? priorityOrder() : null,
    version: editing ? editing.version : null,
    requestReason: isApprover ? null : field('requestReason').value,
  };
  if (!window.confirm(isApprover ? '저장할까요?' : '신청할까요?')) {
    return;
  }
  hide(wordMessage);
  const result = editing
    ? await api('PUT', `${base}/${editing.wordNo}`, form)
    : await api('POST', base, form);
  if (!result.ok) {
    show(wordMessage, messageOf(result, isApprover ? '저장하지 못했습니다.' : '신청하지 못했습니다.'));
    return;
  }
  if (result.status === 202) {
    window.alert('신청했습니다. 처리 결과는 내 신청에서 확인하세요.');
  }
  if (editing) {
    wordDialog.close();
  } else {
    open(null);
    field('wordName').focus();
  }
  await load();
};

const discard = async () => {
  hide(discardMessage);
  const result = await api('PATCH', `${base}/${editing.wordNo}`, {
    status: 'DISCARDED',
    reason: field('discardReason').value,
  });
  if (!result.ok) {
    show(discardMessage, messageOf(result, '폐기하지 못했습니다.'));
    return;
  }
  discardDialog.close();
  wordDialog.close();
  await load();
};

wireDialogs();
field('newWord').addEventListener('click', () => open(null));
field('searchForm').addEventListener('submit', (event) => {
  event.preventDefault();
  condition = { name: field('searchName').value, fullName: field('searchFull').value };
  pager.reset();
  load();
});
field('wordAbbr').addEventListener('change', loadSynonyms);
field('classWord').addEventListener('change', toggleDomainClass);
field('saveWord').addEventListener('click', save);
field('discardWord').addEventListener('click', () => {
  field('discardReason').value = '';
  hide(discardMessage);
  discardDialog.showModal();
});
field('confirmDiscard').addEventListener('click', discard);
await loadDomainClasses();
await load();
await fillResubmit();
