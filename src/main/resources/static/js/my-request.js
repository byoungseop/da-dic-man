import { createPager } from './lib/pager.js';
import { api, el, isoDate, messageOf, todayIso } from './lib/ui.js';
import { kindName, openRequest, REQUEST_STATUS, targetName } from './lib/request-detail.js';

const field = (id) => document.getElementById(id);
const isAdmin = field('myRequestPage').dataset.admin === 'true';
const rows = field('rows');


const setPeriod = (period) => {
  const from = new Date();
  if (period === 'week') {
    from.setDate(from.getDate() - 6);
  } else {
    from.setMonth(from.getMonth() - Number(period));
  }
  field('fromDate').value = isoDate(from);
  field('toDate').value = todayIso();
};

const emptyRow = (text) => el('tr', {}, el('td', { colspan: '6', text }));

const toRow = (item) =>
  el('tr', {}, el('td', { text: item.coNm }), el('td', { text: kindName(item) }),
    el('td', {}, el('a', { href: '#', text: targetName(item), onclick: (event) => {
      event.preventDefault();
      openRequest(item.rqtNo, { admin: isAdmin, own: true, onChanged: load });
    } })),
    el('td', { text: item.requestedAt.slice(0, 10) }), el('td', { text: REQUEST_STATUS[item.status] }),
    el('td', { text: item.processorNm || '' }));

const pager = createPager(field('pager'), () => load());

const load = async () => {
  const params = new URLSearchParams({
    view: 'mine',
    from: field('fromDate').value,
    to: field('toDate').value,
    status: field('status').value,
    category: field('category').value,
    ...pager.params(),
  });
  const result = await api('GET', `/api/requests?${params}`);
  if (!result.ok) {
    rows.replaceChildren(emptyRow(messageOf(result, '불러오지 못했습니다.')));
    return;
  }
  const data = result.data;
  if (!pager.show(data)) {
    await load();
    return;
  }
  field('total').textContent = `총 ${data.total}건`;
  rows.replaceChildren(...data.items.map(toRow));
  if (data.items.length === 0) {
    rows.replaceChildren(emptyRow('신청이 없습니다.'));
  }
};

const search = () => {
  pager.reset();
  load();
};

setPeriod('week');
document.querySelectorAll('[data-period]').forEach((button) => {
  button.addEventListener('click', () => {
    setPeriod(button.dataset.period);
    search();
  });
});
field('searchForm').addEventListener('submit', (event) => {
  event.preventDefault();
  search();
});
await load();
