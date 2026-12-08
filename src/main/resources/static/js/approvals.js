import { createPager } from './lib/pager.js';
import { api, el, hide, isoDate, messageOf, once, show, todayIso, wireDialogs } from './lib/ui.js';
import { kindName, openRequest, REQUEST_STATUS, targetName } from './lib/request-detail.js';

const field = (id) => document.getElementById(id);
const page = field('approvalPage');
const isAdmin = page.dataset.admin === 'true';
const workCoId = page.dataset.co;
const STANDARD = ['WORD', 'DOMAIN', 'TERM'];

const rows = field('rows');
const checkAll = field('checkAll');
const dialog = field('rejectDialog');
const rejectMessage = field('rejectMessage');
const result = field('result');


const boxes = () => [...rows.querySelectorAll('input[type="checkbox"]')];
const selected = () => boxes().filter((box) => box.checked).map((box) => Number(box.value));

const sync = () => {
  const count = selected().length;
  field('selected').textContent = count > 0 ? `${count}건 선택` : '';
  field('bulkApprove').disabled = count === 0;
  field('bulkReject').disabled = count === 0;
  checkAll.checked = count > 0 && count === boxes().length;
  checkAll.disabled = boxes().length === 0;
};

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

const emptyRow = (text) => el('tr', {}, el('td', { colspan: '7', text }));

const toRow = (item) => {
  const check = el('td', {});
  if (item.canApprove && STANDARD.includes(item.kind)) {
    check.append(el('input', { type: 'checkbox', value: String(item.rqtNo), onchange: sync }));
  }
  return el('tr', {}, check, el('td', { text: kindName(item) }),
    el('td', {}, el('a', { href: '#', text: targetName(item), onclick: (event) => {
      event.preventDefault();
      openRequest(item.rqtNo, { admin: isAdmin, onChanged: load });
    } })),
    el('td', { text: `${item.userNm}(${item.userId})` }), el('td', { text: item.requestedAt.slice(0, 10) }),
    el('td', { text: REQUEST_STATUS[item.status] }),
    el('td', { text: item.processedAt ? item.processedAt.slice(0, 10) : '' }));
};

const pager = createPager(field('pager'), () => load());

const load = async () => {
  const params = new URLSearchParams({
    view: 'approval',
    basis: document.querySelector('input[name="basis"]:checked').value,
    from: field('fromDate').value,
    to: field('toDate').value,
    status: field('status').value,
    category: field('category').value,
    ...pager.params(),
  });
  if (!isAdmin) {
    params.set('coId', workCoId);
  }
  const response = await api('GET', `/api/requests?${params}`);
  if (!response.ok) {
    rows.replaceChildren(emptyRow(messageOf(response, '불러오지 못했습니다.')));
    sync();
    return;
  }
  const data = response.data;
  if (!pager.show(data)) {
    await load();
    return;
  }
  field('total').textContent = `총 ${data.total}건`;
  rows.replaceChildren(...data.items.map(toRow));
  if (data.items.length === 0) {
    rows.replaceChildren(emptyRow('신청이 없습니다.'));
  }
  sync();
};

const search = () => {
  pager.reset();
  hide(result);
  load();
};

const decideAll = async (change) => {
  const response = await api('PATCH', '/api/requests', { rqtNos: selected(), ...change });
  if (!response.ok) {
    return messageOf(response, '처리하지 못했습니다.');
  }
  const { success, failures } = response.data;
  const names = new Map(boxes().map((box) => [Number(box.value), box.closest('tr').cells[2].textContent]));
  show(result, [`${success}건을 처리했습니다.`,
    ...failures.map((failure) => `${names.get(failure.rqtNo) || failure.rqtNo}: ${failure.message}`)].join('\n'));
  await load();
  return null;
};

wireDialogs();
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
field('pager').addEventListener('change', () => hide(result));
checkAll.addEventListener('change', () => {
  boxes().forEach((box) => {
    box.checked = checkAll.checked;
  });
  sync();
});
field('bulkApprove').addEventListener('click', async () => {
  if (!window.confirm(`${selected().length}건을 승인할까요?`)) {
    return;
  }
  hide(result);
  const failed = await decideAll({ status: 'APPROVED' });
  if (failed) {
    show(result, failed);
  }
});
field('bulkReject').addEventListener('click', () => {
  field('rejectReason').value = '';
  hide(rejectMessage);
  dialog.showModal();
});
field('confirmReject').addEventListener('click', once(async () => {
  hide(rejectMessage);
  const failed = await decideAll({ status: 'REJECTED', reason: field('rejectReason').value });
  if (failed) {
    show(rejectMessage, failed);
    return;
  }
  dialog.close();
}));
await load();
