import { api, el, fillSelect, hide, isoDate, messageOf, show, todayIso, wireDialogs } from './lib/ui.js';

const page = document.getElementById('approvalPage');
const isAdmin = page.dataset.admin === 'true';
const workCoId = page.dataset.co;

const KIND = { SIGNUP: '가입', CO_ADD: '회사 추가', DUR_EXTEND: '기간 연장' };
const STATUS = { WAIT: '대기', APPROVED: '승인', REJECTED: '반려' };
const ROLE = { USER: 'USER', APPROVER: 'APPROVER' };

const rows = document.getElementById('rows');
const fromDate = document.getElementById('fromDate');
const toDate = document.getElementById('toDate');
const basis = document.getElementById('basis');
const status = document.getElementById('status');
const total = document.getElementById('total');
const pageNo = document.getElementById('pageNo');
const prev = document.getElementById('prev');
const next = document.getElementById('next');
const dialog = document.getElementById('decideDialog');
const message = document.getElementById('decideMessage');
const dRole = document.getElementById('dRole');
const dBegin = document.getElementById('dBegin');
const dEnd = document.getElementById('dEnd');
const dReason = document.getElementById('dReason');

let current = null;
let currentPage = 1;
let lastPage = 1;

const weekAgoIso = () => {
  const date = new Date();
  date.setDate(date.getDate() - 6);
  return isoDate(date);
};

const load = async () => {
  const params = new URLSearchParams({
    view: 'approval',
    basis: basis.value,
    from: fromDate.value,
    to: toDate.value,
    status: status.value,
    page: String(currentPage),
  });
  if (!isAdmin) {
    params.set('coId', workCoId);
  }
  const result = await api('GET', `/api/requests?${params}`);
  if (!result.ok) {
    rows.replaceChildren(el('tr', {}, el('td', { colspan: '8', text: messageOf(result, '불러오지 못했습니다.') })));
    return;
  }
  const data = result.data;
  lastPage = Math.max(1, Math.ceil(data.total / data.size));
  total.textContent = `총 ${data.total}건`;
  pageNo.textContent = `${data.page} / ${lastPage}`;
  prev.disabled = data.page <= 1;
  next.disabled = data.page >= lastPage;
  rows.replaceChildren(
    ...data.items.map((item) => {
      const action = el('td');
      if (item.canApprove) {
        action.append(el('button', { class: 'primary', text: '처리', onclick: () => open(item) }));
      }
      const period = item.status === 'APPROVED' ? `${item.giveBeginDt} ~ ${item.giveEndDt}` : `${item.beginDt} ~ ${item.endDt}`;
      const role = item.status === 'APPROVED' ? item.giveRoleCd : item.roleCd;
      return el('tr', {}, el('td', { text: KIND[item.kind] || item.kind }), el('td', { text: item.coNm }),
        el('td', { text: `${item.userNm}(${item.userId})` }), el('td', { text: role }),
        el('td', { text: period }), el('td', { text: item.requestedAt }),
        el('td', { text: item.status === 'REJECTED' && item.reason ? `반려: ${item.reason}` : STATUS[item.status] }),
        action);
    }),
  );
  if (data.items.length === 0) {
    rows.replaceChildren(el('tr', {}, el('td', { colspan: '8', text: '신청이 없습니다.' })));
  }
};

const open = (item) => {
  current = item;
  hide(message);
  dReason.value = '';
  document.getElementById('decideTitle').textContent = `${KIND[item.kind]} 신청 처리`;
  document.getElementById('dKind').textContent = KIND[item.kind];
  document.getElementById('dCompany').textContent = `${item.coNm} (${item.coId})`;
  document.getElementById('dUser').textContent = `${item.userNm}(${item.userId})`;
  const roles = isAdmin ? [ROLE.USER, ROLE.APPROVER] : [ROLE.USER];
  fillSelect(dRole, roles, (r) => r, (r) => r);
  dRole.value = item.roleCd;
  dRole.disabled = item.kind === 'DUR_EXTEND';
  dBegin.value = item.beginDt;
  dBegin.disabled = item.kind === 'DUR_EXTEND';
  dEnd.value = item.endDt;
  dialog.showModal();
};

const decide = async (statusValue) => {
  const text = statusValue === 'APPROVED' ? '승인할까요?' : '반려할까요?';
  if (!window.confirm(text)) {
    return;
  }
  const result = await api('PATCH', `/api/requests/${current.rqtNo}`, {
    status: statusValue,
    roleCd: dRole.value,
    beginDt: dBegin.value,
    endDt: dEnd.value,
    reason: dReason.value,
  });
  if (!result.ok) {
    show(message, messageOf(result, '처리하지 못했습니다.'));
    if (result.status === 409) {
      await load();
    }
    return;
  }
  dialog.close();
  await load();
};

wireDialogs();
fromDate.value = weekAgoIso();
toDate.value = todayIso();
document.getElementById('search').addEventListener('click', () => {
  currentPage = 1;
  load();
});
prev.addEventListener('click', () => {
  currentPage = Math.max(1, currentPage - 1);
  load();
});
next.addEventListener('click', () => {
  currentPage = Math.min(lastPage, currentPage + 1);
  load();
});
document.getElementById('approveBtn').addEventListener('click', () => decide('APPROVED'));
document.getElementById('rejectBtn').addEventListener('click', () => decide('REJECTED'));
await load();
