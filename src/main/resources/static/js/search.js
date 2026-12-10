import { createPager } from './lib/pager.js';
import { api, el, keyboardRow, messageOf, wireDialogs } from './lib/ui.js';
import { statusName } from './lib/usage.js';
import { wordPopup } from './word-popup.js';
import { domainPopup } from './domain-popup.js';
import { termPopup } from './term-popup.js';
import { tablePopup } from './table-popup.js';

const field = (id) => document.getElementById(id);
const page = field('searchPage');
const { co, approver } = page.dataset;
const company = `/api/companies/${encodeURIComponent(co)}`;
const panes = [...document.querySelectorAll('#split > section')];
const tabButtons = [...document.querySelectorAll('[data-tab]')];

const columns = (...labels) => labels.map((label) => [label, true]);
const termHeads = [['용어명', true], ['영문명', true], ['상태', false]];
const usageHeads = columns('시스템', '테이블', '테이블 영문명', '컬럼', '컬럼 영문명', '도메인', '타입');

let keyword = '';
let tab = 'words';
let gridRequest = 0;
let usageRequest = 0;
let popups = null;
let systems = [];

const usagesOf = async (url) => {
  const result = await api('GET', url);
  if (!result.ok) {
    window.alert(messageOf(result, '불러오지 못했습니다.'));
    return null;
  }
  return result.data;
};

const tableUsage = async (trmNo, name) => {
  const items = await usagesOf(`${company}/terms/${trmNo}/usages`);
  return items && {
    title: `${name} 테이블 사용처`,
    heads: usageHeads,
    rows: items.map((u) => ({
      cells: [u.systemNm, u.tableNm, u.tableEngNm, u.columnNm, u.columnEngNm, u.domainNm, u.dataType],
      link: u.tableNo ? { at: 1, open: () => popups.table.openDetail({ tableNo: u.tableNo }) } : null,
    })),
  };
};

const termUsage = async (url, name) => {
  const items = await usagesOf(url);
  return items && {
    title: `${name} 용어 사용처`,
    heads: termHeads,
    rows: items.filter((u) => !u.kind || u.kind === 'TERM').map((u) => {
      const termNm = u.termNm || u.name;
      return {
        cells: [termNm, u.termEngNm || u.engName, statusName(u.status)],
        link: { at: 0, open: () => popups.term.openExisting(u.trmNo) },
        next: () => tableUsage(u.trmNo, termNm),
      };
    }),
  };
};

const tabs = {
  words: {
    title: '단어',
    heads: [['한글명', true], ['영문약어', true], ['영문정식명', false], ['분류어여부', false], ['도메인 분류', false], ['우선순위', false],
      ['이음동의어', false], ['정의', false]],
    row: (w) => ({
      cells: [w.wordNm, w.engAbbrNm, w.engFullNm, w.classWordYn, w.domainClasfNm, String(w.prioritySeq), w.synonymNms,
        w.definition],
      link: { at: 0, open: () => popups.word.openExisting(w.wordNo) },
      next: () => termUsage(`${company}/words/${w.wordNo}/usages`, w.wordNm),
    }),
  },
  domains: {
    title: '도메인',
    heads: [['도메인명', true], ['그룹', false], ['분류', false], ['데이터 형식', true], ['정의', false]],
    row: (d) => ({
      cells: [d.domainNm, d.groupNm, d.classNm, d.format, d.definition],
      link: { at: 0, open: () => popups.domain.openExisting(d.domainNo) },
      next: () => termUsage(`${company}/domains/${d.domainNo}/usages`, d.domainNm),
    }),
  },
  terms: {
    title: '용어',
    heads: [['용어명', true], ['영문명', true], ['상태', false], ['정의', false]],
    row: (t) => ({
      cells: [t.termNm, t.termEngNm, statusName(t.status), t.definition],
      link: { at: 0, open: () => popups.term.openExisting(t.trmNo) },
      next: () => tableUsage(t.trmNo, t.termNm),
    }),
  },
  tables: {
    title: '테이블',
    heads: columns('시스템', '테이블명', '테이블물리명', '컬럼명', '컬럼물리명', 'No', 'PK', '도메인', '도메인타입', '정의타입',
      'NOT NULL', '기본값'),
    row: (c) => ({
      cells: [c.systemNm, c.tableNm, c.tableEngNm, c.columnNm, c.columnEngNm, String(c.seqNo), c.pkYn === 'Y' ? 'Y' : '',
        c.domainNm, c.domainType, c.dataType, c.notNullYn === 'Y' ? 'Y' : '', c.defaultValue],
      link: { at: 1, open: () => popups.table.openDetail({ tableNo: c.tableNo }) },
    }),
  },
};

tabs['bis-terms'] = {
  title: '업무용어',
  heads: [['용어명', true], ['영문 정식명', true], ['별칭', false], ['사용여부', false], ['정의', false]],
  row: (b) => ({ cells: [b.name, b.engName, b.alias, b.useYn, b.definition] }),
};

const hidePanes = (from) => {
  usageRequest += 1;
  panes.slice(from).forEach((pane) => {
    pane.hidden = true;
    pane.classList.remove('compact');
  });
  const last = panes[from - 1];
  last.classList.remove('compact');
  last.querySelectorAll('tr.on').forEach((row) => row.classList.remove('on'));
};

const fill = (level, { title, heads, rows, empty = '사용처가 없습니다.' }) => {
  const pane = panes[level];
  const cellClass = (index) => (heads[index][1] ? '' : 'extra');
  pane.querySelector('h2').textContent = title;
  pane.querySelector('thead').replaceChildren(
    el('tr', {}, ...heads.map(([label], i) => el('th', { class: cellClass(i), text: label }))),
  );
  const body = pane.querySelector('tbody');
  body.replaceChildren(
    ...rows.map(({ cells, next, link }) => {
      const row = el('tr', {}, ...cells.map((value, i) =>
        link && i === link.at
          ? el('td', { class: cellClass(i) }, el('a', { href: '#', text: value, onclick: (event) => {
            event.preventDefault();
            // 이름은 상세 팝업만 열고, 행 선택(사용처)은 하지 않는다
            event.stopPropagation();
            link.open();
          } }))
          : el('td', { class: cellClass(i), text: value || '' })));
      if (next) {
        row.className = 'selectable';
        keyboardRow(row);
        row.addEventListener('click', async (event) => {
          event.preventDefault();
          hidePanes(level + 1);
          const request = usageRequest;
          const view = await next();
          if (!view || request !== usageRequest) {
            return;
          }
          pane.classList.add('compact');
          row.classList.add('on');
          fill(level + 1, view);
          panes[level + 1].hidden = false;
        });
      }
      return row;
    }),
  );
  if (rows.length === 0) {
    body.replaceChildren(el('tr', {}, el('td', { colspan: String(heads.length), text: empty })));
  }
  (pane.querySelector('.list') || pane).scrollTop = 0;
};

const pager = createPager(field('pager'), () => load());

const fetchTab = (name) => {
  const params = new URLSearchParams({
    keyword,
    ...pager.params(),
    ...(name === tab ? {} : { page: '1' }),
  });
  return api('GET', `${company}/search/${name}?${params}`);
};

const showCount = (name, result) => {
  tabButtons.find((button) => button.dataset.tab === name).querySelector('span').textContent =
    result.ok ? String(result.data.total) : '';
};

const load = async (names = [tab]) => {
  gridRequest += 1;
  const request = gridRequest;
  const shown = tab;
  hidePanes(1);
  const results = await Promise.all(names.map(fetchTab));
  if (request !== gridRequest) {
    return;
  }
  names.forEach((name, i) => showCount(name, results[i]));
  const result = results[names.indexOf(shown)];
  const { title, heads, row } = tabs[shown];
  panes[0].querySelector('table').classList.toggle('wrap', shown === 'terms');
  if (!result.ok) {
    fill(0, { title, heads, rows: [], empty: messageOf(result, '불러오지 못했습니다.') });
    return;
  }
  const data = result.data;
  if (!pager.show(data)) {
    await load(names);
    return;
  }
  fill(0, { title, heads, rows: data.items.map(row), empty: '검색 결과가 없습니다.' });
};

const selectTab = (name) => {
  tab = name;
  pager.reset();
  tabButtons.forEach((button) => button.classList.toggle('primary', button.dataset.tab === tab));
};

field('searchForm').addEventListener('submit', (event) => {
  event.preventDefault();
  keyword = field('keyword').value;
  pager.reset();
  load(Object.keys(tabs));
});
tabButtons.forEach((button) => button.addEventListener('click', () => {
  selectTab(button.dataset.tab);
  load();
}));
document.querySelectorAll('[data-close-pane]').forEach((button) => {
  button.addEventListener('click', () => hidePanes(panes.indexOf(button.closest('section'))));
});

wireDialogs();
const isApprover = approver === 'true';
const refresh = () => load(Object.keys(tabs));
const [word, domain, term, systemResult] = await Promise.all([
  wordPopup({ company, isApprover, onChanged: refresh }),
  domainPopup({ company, isApprover, onChanged: refresh }),
  termPopup({ company, isApprover, onChanged: refresh }),
  api('GET', `${company}/systems`),
]);
systems = systemResult.ok ? systemResult.data : [];
popups = { word, domain, term, table: tablePopup({ company, co, approver, getSystems: () => systems, onChanged: refresh }) };

selectTab(tab);
await refresh();
