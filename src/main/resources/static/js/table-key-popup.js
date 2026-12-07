import { comboBox } from './lib/combobox.js';
import { api, el, hide, messageOf, show, wireDialogs } from './lib/ui.js';

const field = (id) => document.getElementById(id);

const KINDS = {
  index: { name: '인덱스', path: 'indexes', list: 'indexes', prefix: 'IX' },
  foreign: { name: '외래키', path: 'foreign-keys', list: 'foreignKeys', prefix: 'FK' },
};
const SORTS = [['ASC', 'Asc'], ['DESC', 'Dsc']];

export const tableKeyPopup = ({ company, onChanged }) => {
  const dialog = field('keyDialog');
  const message = field('keyMessage');
  let tableNo = null;
  let view = null;
  let kind = 'index';
  let editing = null;
  let picked = [];
  let sorts = new Map();
  let refs = new Map();
  let refColumns = [];
  let refLoaded = false;
  let refRequest = 0;

  const items = () => view[KINDS[kind].list];
  const columnOf = (columnNo) => view.columns.find((column) => column.columnNo === columnNo);
  const refTableNo = () => Number(refTableBox.value) || null;

  const hintText = () => {
    if (picked.length === 0) {
      return '';
    }
    if (kind === 'index') {
      return `구성: ${picked.map((no) => `${columnOf(no).columnEngNm} ${SORTS.find(([code]) => code === sorts.get(no))[1]}`).join(', ')}`;
    }
    const leads = (columns) => columns.length >= picked.length && columns.slice(0, picked.length).every((no) => picked.includes(no));
    const primary = view.columns.filter((column) => column.pkYn === 'Y').map((column) => column.columnNo);
    const indexed = leads(primary) || view.indexes.some((index) => leads(index.columns.map((column) => column.columnNo)));
    return indexed ? '' : '참고: 선택한 컬럼을 앞에 둔 인덱스가 없습니다.';
  };

  const sortSelect = (columnNo) => {
    const select = el('select', {}, ...SORTS.map(([code, label]) => el('option', { value: code, text: label })));
    select.value = sorts.get(columnNo);
    select.disabled = !view.editable;
    select.addEventListener('change', () => {
      sorts.set(columnNo, select.value);
      field('keySummary').textContent = hintText();
    });
    return select;
  };

  const refCell = (cell, column) => {
    const root = el('span', { id: `keyRef${column.columnNo}` });
    const warning = el('span', { class: 'key-warn' });
    cell.append(root, warning);
    const compare = () => {
      const target = refColumns.find((item) => item.columnNo === refs.get(column.columnNo));
      warning.textContent = target && target.dataType !== column.dataType ? ` 타입 다름(${target.dataType})` : '';
    };
    const choices = refColumns.filter((item) => refTableNo() !== tableNo || item.columnNo !== column.columnNo);
    let placeholder = '참조 컬럼 선택';
    if (!refTableNo()) {
      placeholder = '참조 테이블을 먼저 선택';
    } else if (refLoaded && choices.length === 0) {
      placeholder = '참조할 수 있는 컬럼이 없습니다';
    }
    const box = comboBox(root, {
      placeholder,
      onChange: (value) => {
        refs.set(column.columnNo, Number(value));
        compare();
      },
    });
    box.setItems(choices.map((item) => ({ value: item.columnNo, label: item.columnEngNm, sub: `${item.columnNm} · ${item.dataType}` })));
    box.suggest(column.columnEngNm);
    box.value = refs.get(column.columnNo) || '';
    box.disabled = !view.editable;
    compare();
  };

  const renderColumns = () => {
    field('keyColumns').replaceChildren(...view.columns.map((column) => {
      const order = picked.indexOf(column.columnNo);
      const check = el('input', { type: 'checkbox', 'aria-label': `${column.columnNm} 선택` });
      check.checked = order >= 0;
      check.disabled = !view.editable;
      check.addEventListener('change', () => {
        if (check.checked) {
          picked.push(column.columnNo);
          sorts.set(column.columnNo, 'ASC');
        } else {
          picked = picked.filter((no) => no !== column.columnNo);
          refs.delete(column.columnNo);
        }
        renderColumns();
      });
      const option = el('td', { class: `key-${kind}` });
      const row = el('tr', {},
        el('td', {}, check),
        el('td', { text: order >= 0 ? String(order + 1) : '' }),
        el('td', { text: column.columnNm }),
        el('td', { text: column.columnEngNm }),
        el('td', { text: column.dataType || '' }),
        el('td', { text: column.pkYn === 'Y' ? 'Y' : '' }),
        option);
      return { row, option, column, order };
    }).map(({ row, option, column, order }) => {
      if (order >= 0) {
        if (kind === 'index') {
          option.append(sortSelect(column.columnNo));
        } else {
          refCell(option, column);
        }
      }
      return row;
    }));
    field('keySummary').textContent = hintText();
  };

  const loadRefColumns = async () => {
    const request = ++refRequest;
    const target = refTableNo();
    refColumns = [];
    refLoaded = false;
    renderColumns();
    if (!target) {
      return;
    }
    const result = await api('GET', `${company}/tables/${target}/key-columns`);
    if (request !== refRequest) {
      return;
    }
    if (!result.ok) {
      show(message, messageOf(result, '참조 컬럼을 불러오지 못했습니다.'));
      return;
    }
    refColumns = result.data;
    refLoaded = true;
    renderColumns();
  };

  const refTableBox = comboBox(field('keyRefTable'), {
    placeholder: '참조 테이블 검색',
    onChange: () => {
      refs = new Map();
      loadRefColumns();
    },
  });

  const defaultName = () => {
    const base = `${KINDS[kind].prefix}_${view.tableEngNm.replace(/^TB_/, '')}_`;
    let number = 1;
    while (items().some((item) => item.name === `${base}${String(number).padStart(2, '0')}`)) {
      number += 1;
    }
    return `${base}${String(number).padStart(2, '0')}`;
  };

  const renderList = () => {
    field('keyIndexTab').textContent = `인덱스 ${view.indexes.length}`;
    field('keyForeignTab').textContent = `외래키 ${view.foreignKeys.length}`;
    field('keyIndexTab').classList.toggle('active', kind === 'index');
    field('keyForeignTab').classList.toggle('active', kind === 'foreign');
    field('keyList').replaceChildren(...items().map((item) =>
      el('li', {}, el('button', {
        type: 'button',
        class: editing && editing.keyNo === item.keyNo ? 'on' : '',
        text: kind === 'index' && item.uniqueYn === 'Y' ? `${item.name} (유일)` : item.name,
        onclick: () => edit(item),
      }))));
    if (items().length === 0) {
      field('keyList').replaceChildren(el('li', { class: 'hint', text: `등록된 ${KINDS[kind].name}가 없습니다.` }));
    }
    field('keyAdd').textContent = `+ ${KINDS[kind].name} 추가`;
    field('keyAdd').hidden = !view.editable;
  };

  // item이 null이면 빈 화면, keyNo가 없으면 새 항목이다
  const edit = (item) => {
    editing = item;
    hide(message);
    renderList();
    dialog.querySelectorAll('.key-index').forEach((node) => node.classList.toggle('key-off', kind !== 'index'));
    dialog.querySelectorAll('.key-foreign').forEach((node) => node.classList.toggle('key-off', kind !== 'foreign'));
    field('keyForm').hidden = !item;
    field('keyDelete').hidden = !item || !item.keyNo || !view.editable;
    field('keySave').hidden = !item || !view.editable;
    if (!item) {
      return;
    }
    field('keyNameLabel').textContent = `${KINDS[kind].name}명`;
    field('keyName').value = item.name || '';
    field('keyDesc').value = item.description || '';
    field('keyMemo').value = item.memo || '';
    field('keyUnique').checked = item.uniqueYn === 'Y';
    field('keyDeleteRule').value = item.deleteRule || 'NO_ACTION';
    ['keyName', 'keyDesc', 'keyMemo', 'keyUnique', 'keyDeleteRule'].forEach((id) => {
      field(id).disabled = !view.editable;
    });
    refTableBox.value = item.refTableNo || '';
    refTableBox.disabled = !view.editable;
    const columns = item.columns || [];
    picked = columns.map((column) => column.columnNo);
    sorts = new Map(columns.map((column) => [column.columnNo, column.sort]));
    refs = new Map(columns.map((column) => [column.columnNo, column.refColumnNo]));
    if (kind === 'foreign') {
      loadRefColumns();
    } else {
      refRequest += 1;
      renderColumns();
    }
  };

  const reload = async (select) => {
    const result = await api('GET', `${company}/tables/${tableNo}/keys`);
    if (!result.ok) {
      window.alert(messageOf(result, '불러오지 못했습니다.'));
      dialog.close();
      await onChanged();
      return false;
    }
    view = result.data;
    field('keyTable').textContent = `${view.tableNm} (${view.tableEngNm})`;
    refTableBox.setItems(view.refTables.map((table) => ({ value: table.tableNo, label: table.tableEngNm, sub: table.tableNm })));
    edit(select ? select() : items()[0] || null);
    return true;
  };

  const switchTo = (next) => {
    kind = next;
    edit(items()[0] || null);
  };

  const save = async () => {
    hide(message);
    const name = field('keyName').value.trim().toUpperCase();
    const description = field('keyDesc').value;
    const body = kind === 'index'
      ? {
        name,
        description,
        uniqueYn: field('keyUnique').checked ? 'Y' : 'N',
        memo: field('keyMemo').value,
        columns: picked.map((columnNo) => ({ columnNo, sort: sorts.get(columnNo) })),
      }
      : {
        name,
        description,
        refTableNo: refTableNo(),
        deleteRule: field('keyDeleteRule').value,
        columns: picked.map((columnNo) => ({ columnNo, refColumnNo: refs.get(columnNo) || null })),
      };
    const base = `${company}/tables/${tableNo}/${KINDS[kind].path}`;
    field('keySave').disabled = true;
    const result = editing.keyNo ? await api('PUT', `${base}/${editing.keyNo}`, body) : await api('POST', base, body);
    field('keySave').disabled = false;
    if (!result.ok) {
      show(message, messageOf(result, '저장하지 못했습니다.'));
      return;
    }
    if (await reload(() => items().find((item) => item.name === name) || null)) {
      await onChanged();
    }
  };

  const remove = async () => {
    if (!window.confirm(`${editing.name} ${KINDS[kind].name}를 삭제할까요?`)) {
      return;
    }
    const result = await api('DELETE', `${company}/tables/${tableNo}/${KINDS[kind].path}/${editing.keyNo}`);
    if (!result.ok) {
      show(message, messageOf(result, '삭제하지 못했습니다.'));
      return;
    }
    if (await reload()) {
      await onChanged();
    }
  };

  wireDialogs(dialog);
  field('keyIndexTab').addEventListener('click', () => switchTo('index'));
  field('keyForeignTab').addEventListener('click', () => switchTo('foreign'));
  field('keyAdd').addEventListener('click', () => {
    edit({ name: defaultName() });
    field('keyName').focus();
  });
  field('keySave').addEventListener('click', save);
  field('keyDelete').addEventListener('click', remove);

  return {
    async open(no) {
      tableNo = no;
      kind = 'index';
      editing = null;
      if (await reload() && !dialog.open) {
        dialog.showModal();
      }
    },
  };
};
