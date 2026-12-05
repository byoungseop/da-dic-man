import { comboBox } from './lib/combobox.js';
import { api, el, hide, messageOf, resubmitOf, show } from './lib/ui.js';

const field = (id) => document.getElementById(id);

export const wordPopup = async ({ company, isApprover, onChanged }) => {
  const base = `${company}/words`;
  const synonymRows = field('synonymRows');
  const wordDialog = field('wordDialog');
  const discardDialog = field('wordDiscardDialog');
  const wordMessage = field('wordMessage');
  const discardMessage = field('wordDiscardMessage');

  const domainClassBox = comboBox(field('wordDomainClass'), { placeholder: '도메인 분류 검색' });
  let editing = null;

  const emptyRow = (columns, text) => el('tr', {}, el('td', { colspan: String(columns), text }));

  const toggleDomainClass = () => {
    const checked = field('classWord').checked;
    if (!checked) {
      domainClassBox.value = '';
    }
    domainClassBox.disabled = !checked || Boolean(editing && editing.pending);
  };

  const loadDomainClasses = async () => {
    const result = await api('GET', '/api/codes/DOMAIN_CLASF_CD');
    const codes = result.ok ? result.data : [];
    domainClassBox.setItems(codes.map((code) => ({ value: code.cdVal, label: code.cdNm })));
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
    domainClassBox.value = (word && word.domainClasfCd) || '';
    field('wordDefinition').value = (word && word.definition) || '';
    field('wordForbidden').value = word ? word.forbiddenWords.join(', ') : '';
    const inUse = Boolean(word) && word.inUse;
    const pending = Boolean(word) && word.pending;
    field('wordInUse').hidden = !inUse;
    field('wordPending').hidden = !pending;
    field('wordName').disabled = Boolean(word);
    field('wordAbbr').disabled = pending || inUse;
    ['wordFull', 'wordDefinition', 'wordForbidden'].forEach((id) => {
      field(id).disabled = pending;
    });
    field('classWord').disabled = pending || inUse;
    toggleDomainClass();
    field('wordReasonRow').hidden = isApprover || pending;
    field('wordRequestReason').value = '';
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
      await onChanged();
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
    domainClassBox.value = again.form.domainClasfCd || '';
    toggleDomainClass();
    field('wordDefinition').value = again.form.definition || '';
    field('wordForbidden').value = again.form.forbiddenWords || '';
    field('wordRequestReason').value = again.form.requestReason || '';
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
      domainClasfCd: domainClassBox.value || null,
      definition: field('wordDefinition').value,
      forbiddenWords: field('wordForbidden').value,
      priorityOrder: editing && isApprover ? priorityOrder() : null,
      version: editing ? editing.version : null,
      requestReason: isApprover ? null : field('wordRequestReason').value,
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
    await onChanged();
  };

  const discard = async () => {
    hide(discardMessage);
    const result = await api('PATCH', `${base}/${editing.wordNo}`, {
      status: 'DISCARDED',
      reason: field('wordDiscardReason').value,
    });
    if (!result.ok) {
      show(discardMessage, messageOf(result, '폐기하지 못했습니다.'));
      return;
    }
    discardDialog.close();
    wordDialog.close();
    await onChanged();
  };

  field('wordAbbr').addEventListener('change', loadSynonyms);
  field('classWord').addEventListener('change', toggleDomainClass);
  field('saveWord').addEventListener('click', save);
  field('discardWord').addEventListener('click', () => {
    field('wordDiscardReason').value = '';
    hide(discardMessage);
    discardDialog.showModal();
  });
  field('wordConfirmDiscard').addEventListener('click', discard);
  await loadDomainClasses();

  return { open, openExisting, fillResubmit };
};
