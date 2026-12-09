import { comboBox } from './lib/combobox.js';
import { api, el, hide, messageOf, resubmitOf, show } from './lib/ui.js';

const field = (id) => document.getElementById(id);

export const termPopup = async ({ company, isApprover, onChanged }) => {
  const base = `${company}/terms`;
  const codeRows = field('termCodeRows');
  const termDialog = field('termDialog');
  const statusDialog = field('statusDialog');
  const termMessage = field('termMessage');
  const statusMessage = field('statusMessage');

  let editing = null;
  let domains = [];
  let classes = [];
  let nextStatus = null;
  let composedKey = '';
  let composeCount = 0;

  const options = (select, items) => {
    select.replaceChildren(...items.map((item) => el('option', { value: item.cdVal, text: item.cdNm })));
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

  const domainTexts = [['termStoreFormat', 'storeFormat'], ['termExprFormat', 'exprFormat'], ['termDomainUnit', 'unit'],
    ['termAllowedValue', 'allowedValue']];

  const showDomainFormat = () => {
    const domain = domains.find((item) => String(item.domainNo) === domainBox.value);
    field('termDomainFormat').value = domain ? domain.format : '';
  };

  const domainBox = comboBox(field('termDomain'), { placeholder: '도메인 검색', onChange: showDomainFormat });

  const syncType = () => {
    const type = field('termDataType').value;
    const needsLength = ['CHAR', 'VARCHAR', 'NUMERIC'].includes(type);
    if (!needsLength) {
      field('termDomainLength').value = '';
    }
    if (type !== 'NUMERIC') {
      field('termDomainPrecision').value = '';
    }
    field('termDomainLength').disabled = !needsLength;
    field('termDomainPrecision').disabled = type !== 'NUMERIC';
  };

  const syncGroup = () => {
    const group = field('termDomainGroup').value;
    options(field('termDomainClass'), classes.filter((item) => item.higherCdVal === group));
    field('termCodeSection').hidden = group !== 'CODE';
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
    groupCd: field('termDomainGroup').value,
    classCd: field('termDomainClass').value,
    dataTypeCd: field('termDataType').value,
    length: field('termDomainLength').value === '' ? null : Number(field('termDomainLength').value),
    scale: field('termDomainPrecision').value === '' ? null : Number(field('termDomainPrecision').value),
    ...Object.fromEntries(domainTexts.map(([id, key]) => [key, field(id).value])),
    mgmtTypeCd: field('termDomainGroup').value === 'CODE' ? field('termMgmtType').value : null,
    codeValues: field('termDomainGroup').value === 'CODE'
      ? [...codeRows.children].map((row) => row.read()).filter((value) => value.cdVal || value.cdNm)
      : [],
  });

  const open = async (term) => {
    const result = await api('GET', `${company}/domains?usable=true&waiting=true`);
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
      domains.map((domain) => ({
        value: domain.domainNo,
        label: domain.waiting ? `${domain.domainNm} (승인대기)` : domain.domainNm,
        sub: domain.format,
      })),
    );
    domainBox.value = term ? term.domainNo : '';
    const inUse = Boolean(term) && term.inUse;
    const pending = Boolean(term) && term.pending;
    field('termInUse').hidden = !inUse;
    field('termPending').hidden = !pending;
    field('wordInput').disabled = pending || inUse;
    field('termDefinition').disabled = pending;
    field('termReasonRow').hidden = isApprover || pending;
    field('termRequestReason').value = '';
    field('withDomain').checked = false;
    field('withDomain').disabled = pending || inUse;
    field('termDomainGroup').selectedIndex = 0;
    field('termDataType').value = 'VARCHAR';
    field('termDomainLength').value = '';
    field('termDomainPrecision').value = '';
    domainTexts.forEach(([id]) => {
      field(id).value = '';
    });
    field('termMgmtType').value = 'COMMON';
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
      await onChanged();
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
      requestReason: isApprover ? null : field('termRequestReason').value,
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
    await onChanged();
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
    field('termRequestReason').value = form.requestReason || '';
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
    field('termDomainGroup').value = added.groupCd;
    syncGroup();
    field('termDomainClass').value = added.classCd;
    field('termDataType').value = added.dataTypeCd;
    field('termDomainLength').value = added.length === null ? '' : String(added.length);
    field('termDomainPrecision').value = added.scale === null ? '' : String(added.scale);
    domainTexts.forEach(([id, key]) => {
      field(id).value = added[key] || '';
    });
    field('termMgmtType').value = added.mgmtTypeCd || 'COMMON';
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
    await onChanged();
  };

  const openWithWords = async (words) => {
    await open(null);
    field('wordInput').value = words;
    if (words) {
      await compose();
    }
  };

  const codesOf = async (group) => {
    const result = await api('GET', `/api/codes/${group}`);
    return result.ok ? result.data : [];
  };

  classes = await codesOf('DOMAIN_CLASF_CD');
  options(field('termDomainGroup'), await codesOf('DOMAIN_GRP_CD'));
  options(field('termDataType'), await codesOf('DATA_TYPE_CD'));
  options(field('termMgmtType'), await codesOf('CD_MGNT_TYPE_CD'));

  field('withDomainVerb').textContent = isApprover ? '저장' : '신청';
  field('wordInput').addEventListener('change', composeIfChanged);
  field('wordInput').addEventListener('input', (event) => {
    if (!event.isComposing && /\s$/.test(event.target.value)) {
      composeIfChanged();
    }
  });
  field('withDomain').addEventListener('change', syncWithDomain);
  field('termDomainGroup').addEventListener('change', syncGroup);
  field('termDataType').addEventListener('change', syncType);
  field('termAddCode').addEventListener('click', () => codeRows.append(codeRow()));
  field('checkTerm').addEventListener('click', check);
  field('saveTerm').addEventListener('click', save);
  field('discardTerm').addEventListener('click', () => askStatus('DISCARDED'));
  field('disableTerm').addEventListener('click', () => askStatus('UNUSABLE'));
  field('confirmStatus').addEventListener('click', changeStatus);

  return { open, openExisting, openWithWords, fillResubmit };
};
