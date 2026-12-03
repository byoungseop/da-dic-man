import { api, el, fillSelect, hide, messageOf, show } from './lib/ui.js';

const field = (id) => document.getElementById(id);

export const tableEditor = (company, getSystems, onClose) => {
  const dialog = field('editorDialog');
  const termDialog = field('termSearchDialog');
  const domainDialog = field('domainSearchDialog');
  const rows = field('editorRows');
  const message = field('editorMessage');

  let current = { tableNo: null, draftNo: null, version: null };
  let columns = [];
  let snapshotted = '';
  let target = null;
  let searchCount = 0;

  const upper = (value) => value.trim().toUpperCase();

  const column = (values = {}) => ({
    columnNo: null, tempColumnNo: null, name: '', eng: '', trmNo: null, linkedName: '', domainNo: null, domainNm: '',
    type: '', pk: false, nn: false, def: '', desc: '', mark: '', locked: false, deleted: false, ...values,
  });

  const fromView = (item) => column({
    columnNo: item.columnNo,
    tempColumnNo: item.tempColumnNo,
    name: item.columnNm,
    eng: item.columnEngNm || '',
    trmNo: item.trmNo,
    linkedName: item.trmNo ? item.columnNm : '',
    domainNo: item.domainNo,
    domainNm: item.domainNm || '',
    type: item.dataType || '',
    pk: item.pkYn === 'Y',
    nn: item.nnYn === 'Y',
    def: item.defaultValue || '',
    desc: item.description || '',
    mark: item.nonStandard || '',
    locked: item.standard,
    deleted: item.deleteYn === 'Y',
  });

  const unlink = (item) => {
    if (item.locked) {
      Object.assign(item, { eng: '', domainNo: null, domainNm: '', type: '' });
    }
    Object.assign(item, { trmNo: null, linkedName: '', locked: false, mark: '' });
  };

  const apply = (item, term) => {
    Object.assign(item, {
      name: term.termNm,
      linkedName: term.termNm,
      trmNo: term.trmNo,
      eng: term.engNm,
      domainNo: term.domainNo,
      domainNm: term.domainNm,
      type: term.format,
      locked: true,
      mark: '',
    });
  };

  const textInput = (item, key, maxlength, onInput) => {
    const input = el('input', { maxlength: String(maxlength) });
    input.addEventListener('input', () => {
      item[key] = input.value;
      if (onInput) {
        onInput();
      }
    });
    return input;
  };

  const results = (body, items, size, cells, choose) => {
    body.replaceChildren(
      ...items.map((item) =>
        el('tr', {}, ...cells(item).map((text) => el('td', { text })),
          el('td', {}, el('button', { type: 'button', text: '선택', onclick: () => choose(item) })))),
    );
    if (items.length === 0) {
      body.replaceChildren(el('tr', {}, el('td', { colspan: String(size), text: '검색 결과가 없습니다.' })));
    }
  };

  const usable = async (kind, keyword) => {
    const params = new URLSearchParams({ usable: 'true', keyword });
    const result = await api('GET', `${company}/${kind}?${params}`);
    if (!result.ok) {
      window.alert(messageOf(result, '검색하지 못했습니다.'));
      return null;
    }
    return result.data;
  };

  const termOf = (item) => ({
    trmNo: item.trmNo, termNm: item.termNm, engNm: item.termEngNm, domainNo: item.domainNo, domainNm: item.domainNm,
    format: item.format,
  });

  const showTerms = (items) => {
    results(field('termResults'), items, 5, (term) => [term.termNm, term.termEngNm, term.domainNm, term.format], (term) => {
      apply(target.item, termOf(term));
      target.paint();
      termDialog.close();
    });
  };

  const showDomains = (items) => {
    results(field('domainResults'), items, 3, (domain) => [domain.domainNm, domain.format], (domain) => {
      Object.assign(target.item, { domainNo: domain.domainNo, domainNm: domain.domainNm, type: domain.format, mark: '' });
      target.paint();
      domainDialog.close();
    });
  };

  const search = async (kind, input, render) => {
    searchCount += 1;
    const request = searchCount;
    const items = await usable(kind, input.value.trim());
    // 늦게 온 이전 검색 결과가 최신 결과를 덮지 않게 한다
    if (items && request === searchCount) {
      render(items);
    }
  };

  const findTerm = async (item, paint) => {
    target = { item, paint };
    const keyword = item.name.trim();
    const items = await usable('terms', keyword);
    if (!items) {
      return;
    }
    if (keyword && items.length === 1) {
      apply(item, termOf(items[0]));
      paint();
      return;
    }
    field('termKeyword').value = keyword;
    showTerms(items);
    termDialog.showModal();
  };

  const findDomain = async (item, paint) => {
    target = { item, paint };
    field('domainKeyword').value = '';
    const items = await usable('domains', '');
    if (items) {
      showDomains(items);
      domainDialog.showModal();
    }
  };

  const columnRow = (item) => {
    let paint = () => {};
    const name = textInput(item, 'name', 100, () => {
      if (item.trmNo && upper(item.name) !== item.linkedName) {
        unlink(item);
        paint();
      }
    });
    const eng = textInput(item, 'eng', 128, () => {
      Object.assign(item, { domainNo: null, domainNm: '', type: '', mark: '' });
      paint();
    });
    const domain = el('input', { readonly: '' });
    const type = textInput(item, 'type', 50);
    const def = textInput(item, 'def', 500);
    const desc = textInput(item, 'desc', 4000);
    const pk = el('input', { type: 'checkbox', 'aria-label': 'PK' });
    const nn = el('input', { type: 'checkbox', 'aria-label': 'NOT NULL' });
    const termButton = el('button', { type: 'button', title: '용어 검색', text: '🔍', onclick: () => findTerm(item, paint) });
    const domainButton = el('button', { type: 'button', title: '도메인 검색', text: '🔍', onclick: () => findDomain(item, paint) });
    const mark = el('span', {});
    const row = el('tr', {});
    pk.addEventListener('change', () => {
      item.pk = pk.checked;
      item.nn = item.nn || pk.checked;
      paint();
    });
    nn.addEventListener('change', () => {
      item.nn = nn.checked;
    });
    const remove = el('button', {
      type: 'button',
      text: '삭제',
      onclick: () => {
        if (!window.confirm('이 컬럼을 삭제할까요?')) {
          return;
        }
        if (item.columnNo) {
          item.deleted = true;
        } else {
          columns = columns.filter((other) => other !== item);
        }
        row.remove();
      },
    });
    paint = () => {
      if (name.value !== item.name) {
        name.value = item.name;
      }
      if (eng.value !== item.eng) {
        eng.value = item.eng;
      }
      domain.value = item.domainNm;
      type.value = item.type;
      def.value = item.def;
      desc.value = item.desc;
      eng.disabled = item.locked;
      type.disabled = item.locked;
      domainButton.disabled = item.locked;
      pk.checked = item.pk;
      nn.checked = item.nn;
      nn.disabled = item.pk;
      mark.className = item.locked ? 'badge ok' : item.mark ? 'badge warn' : '';
      mark.textContent = item.locked ? '표준' : item.mark;
      mark.title = mark.textContent;
    };
    row.append(...[name, termButton, eng, domain, domainButton, type, pk, nn, def, desc, mark, remove]
      .map((node) => el('td', {}, node)));
    paint();
    return row;
  };

  const render = () => {
    rows.replaceChildren(...columns.filter((item) => !item.deleted).map(columnRow));
  };

  const named = () => columns.filter((item) => !item.deleted && item.name.trim());

  const form = () => ({
    tableNo: current.tableNo,
    sysNo: field('editorSystem').value === '' ? null : Number(field('editorSystem').value),
    tableNm: field('editorName').value,
    tableEngNm: field('editorEngName').value,
    definition: field('editorDefinition').value,
    version: current.version,
    draftNo: current.draftNo,
    columns: columns.map((item) => ({
      columnNo: item.columnNo,
      tempColumnNo: item.tempColumnNo,
      columnNm: item.name,
      columnEngNm: item.eng,
      trmNo: item.trmNo,
      domainNo: item.domainNo,
      dataType: item.type,
      pkYn: item.pk ? 'Y' : 'N',
      nnYn: item.nn ? 'Y' : 'N',
      defaultValue: item.def,
      description: item.desc,
      deleteYn: item.deleted ? 'Y' : 'N',
    })),
  });

  const snapshot = () => {
    const value = form();
    return JSON.stringify([value.sysNo, value.tableNm, value.tableEngNm, value.definition,
      value.columns.filter((item) => item.columnNo || item.columnNm || item.columnEngNm || item.dataType)]);
  };

  const fill = (view) => {
    current = {
      tableNo: view ? view.tableNo : null,
      draftNo: view && view.mine ? view.draftNo : null,
      version: view ? view.version : null,
    };
    const registered = Boolean(current.tableNo);
    field('editorTitle').textContent = view ? '테이블 수정' : '테이블 등록';
    fillSelect(field('editorSystem'), getSystems(), (system) => system.sysNo, (system) => system.sysNm);
    if (view) {
      field('editorSystem').value = String(view.sysNo);
    }
    field('editorName').value = view ? view.tableNm : '';
    field('editorEngName').value = view ? view.tableEngNm : '';
    field('editorDefinition').value = (view && view.definition) || '';
    field('editorSystem').disabled = registered;
    field('editorName').disabled = registered;
    field('editorEngName').disabled = registered;
    columns = view ? view.columns.map(fromView) : [column(), column()];
    render();
    snapshotted = snapshot();
  };

  const check = async () => {
    hide(message);
    const checked = named();
    if (checked.length === 0) {
      show(message, '논리명을 입력하세요.');
      return;
    }
    const result = await api('POST', `${company}/column-validations`, {
      columns: checked.map((item) => ({
        columnNo: item.columnNo, columnNm: item.name, columnEngNm: item.eng, domainNo: item.domainNo, dataType: item.type,
      })),
    });
    if (!result.ok) {
      show(message, messageOf(result, '점검하지 못했습니다.'));
      return;
    }
    result.data.forEach((found, index) => {
      const item = checked[index];
      if (!found.trmNo) {
        Object.assign(item, { trmNo: null, linkedName: '', locked: false, mark: found.nonStandard });
        return;
      }
      const term = {
        trmNo: found.trmNo, termNm: upper(item.name), engNm: found.engNm, domainNo: found.domainNo,
        domainNm: found.domainNm, format: found.dataType,
      };
      if (!found.differs || window.confirm(
        `"${item.name}": 입력값이 표준과 다릅니다.\n영문명 ${found.engNm}, 타입 ${found.dataType} 으로 덮어쓸까요?`)) {
        apply(item, term);
        return;
      }
      Object.assign(item, {
        name: term.termNm,
        linkedName: term.termNm,
        trmNo: term.trmNo,
        eng: item.eng || term.engNm,
        domainNo: item.domainNo || term.domainNo,
        domainNm: item.domainNo ? item.domainNm : term.domainNm,
        type: item.type || term.format,
        locked: false,
        mark: found.nonStandard || '',
      });
    });
    render();
  };

  const saveDraft = async () => {
    hide(message);
    const result = current.draftNo
      ? await api('PUT', `${company}/drafts/${current.draftNo}`, form())
      : await api('POST', `${company}/drafts`, form());
    if (!result.ok) {
      show(message, messageOf(result, '저장하지 못했습니다.'));
      return;
    }
    const view = await api('GET', `${company}/drafts/${result.data.draftNo}`);
    if (!view.ok) {
      show(message, messageOf(view, '저장한 내용을 다시 불러오지 못했습니다. 닫고 다시 열어 주세요.'));
      return;
    }
    fill(view.data);
    show(message, '임시저장했습니다.');
  };

  const close = (view) => {
    dialog.close();
    onClose(view);
  };

  const register = async () => {
    hide(message);
    if (!window.confirm('테이블을 등록할까요?')) {
      return;
    }
    const result = current.tableNo
      ? await api('PUT', `${company}/tables/${current.tableNo}`, form())
      : await api('POST', `${company}/tables`, form());
    if (!result.ok) {
      show(message, messageOf(result, '등록하지 못했습니다.'));
      return;
    }
    close({ tableNo: result.data.tableNo, draftNo: null });
  };

  const tryClose = () => {
    if (snapshot() === snapshotted || window.confirm('저장하지 않은 변경사항이 있습니다. 닫을까요?')) {
      close(current.tableNo || current.draftNo ? { tableNo: current.tableNo, draftNo: current.draftNo } : null);
    }
  };

  // 입력하던 컬럼을 잃지 않게 용어 등록은 새 탭에서 한다
  const requestStandard = (word) => {
    window.open(`/terms?${new URLSearchParams({ word })}`, '_blank', 'noopener');
  };

  if (field('tablePage').dataset.approver === 'true') {
    document.querySelectorAll('[data-request]').forEach((button) => {
      button.textContent = button.textContent.replace('신청', '저장');
    });
  }
  field('requestStandard').addEventListener('click', () => requestStandard(''));
  field('requestFromSearch').addEventListener('click', () => requestStandard(field('termKeyword').value.trim()));
  field('addColumn').addEventListener('click', () => {
    const item = column();
    columns.push(item);
    const row = columnRow(item);
    rows.append(row);
    row.querySelector('input').focus();
  });
  field('checkColumns').addEventListener('click', check);
  field('saveDraft').addEventListener('click', saveDraft);
  field('register').addEventListener('click', register);
  field('closeEditor').addEventListener('click', tryClose);
  dialog.addEventListener('cancel', (event) => {
    event.preventDefault();
    tryClose();
  });
  field('termKeyword').addEventListener('input', () => search('terms', field('termKeyword'), showTerms));
  field('domainKeyword').addEventListener('input', () => search('domains', field('domainKeyword'), showDomains));

  return {
    open(view) {
      hide(message);
      fill(view);
      dialog.showModal();
    },
  };
};
