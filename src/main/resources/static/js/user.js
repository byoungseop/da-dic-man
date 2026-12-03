import {
  api, el, fillSelect, hide, isoDate, messageOf, oneMonthLaterIso, show, todayIso, wireDialogs,
} from './lib/ui.js';

const field = (id) => document.getElementById(id);
const page = field('userPage');
const isAdmin = page.dataset.admin === 'true';

const userRows = field('userRows');
const userDialog = field('userDialog');
const periodButtons = document.querySelectorAll('[data-period]');

let companies = [];
let condition = {};
let currentPage = 1;
let lastPage = 1;
let current = null;

const emptyRow = (columns, text) => el('tr', {}, el('td', { colspan: String(columns), text }));

const lockBadge = (locked) => el('span', { class: locked ? 'badge bad' : 'badge ok', text: locked ? '잠금' : '정상' });

const load = async () => {
  const params = new URLSearchParams({ ...condition, page: String(currentPage), size: field('pageSize').value });
  const result = await api('GET', `/api/users?${params}`);
  if (!result.ok) {
    userRows.replaceChildren(emptyRow(6, messageOf(result, '불러오지 못했습니다.')));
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
  userRows.replaceChildren(...data.items.map((item) =>
    el('tr', {},
      el('td', {}, el('a', { href: '#', text: item.userNm, onclick: (event) => {
        event.preventDefault();
        openUser(item.userNo);
      } })),
      el('td', { text: item.userId }),
      el('td', { text: item.memberships.map((m) => `${m.coNm}(${m.roleCd})`).join(', ') || '-' }),
      el('td', { text: item.memberships.map((m) => m.endDt).join(', ') || '-' }),
      el('td', { text: item.lastLoginAt || '-' }),
      el('td', {}, lockBadge(item.locked)))));
  if (data.items.length === 0) {
    userRows.replaceChildren(emptyRow(6, '조회 결과가 없습니다.'));
  }
};

const change = async (method, url, body, question) => {
  if (!window.confirm(question)) {
    return;
  }
  hide(field('userMessage'));
  const result = await api(method, url, body);
  const failure = result.ok ? null : messageOf(result, '처리하지 못했습니다.');
  await openUser(current.userNo);
  if (failure && userDialog.open) {
    show(field('userMessage'), failure);
  }
  await load();
};

const memberRow = (member) => {
  const base = `/api/users/${current.userNo}/memberships/${member.belonNo}`;
  const end = el('input', { type: 'date' });
  end.value = member.endDt;
  end.disabled = !member.canExtend;
  const extend = member.canExtend
    ? el('button', { type: 'button', text: '기간 연장', onclick: () =>
      change('PATCH', base, { endDt: end.value }, `${member.coNm} 종료일을 ${end.value}(으)로 연장할까요?`) })
    : '';
  const release = member.canRelease
    ? el('button', { type: 'button', text: '연결 해제', onclick: () => change('DELETE', base, undefined,
      `${current.userNm} 님의 ${member.coNm} 연결을 해제할까요? 계정과 이력은 보존합니다.`) })
    : '';
  return el('tr', {}, el('td', { text: member.coNm }), el('td', { text: member.roleCd }),
    el('td', { text: member.beginDt }), el('td', {}, end), el('td', {}, extend), el('td', {}, release));
};

const openUser = async (userNo) => {
  const result = await api('GET', `/api/users/${userNo}`);
  if (!result.ok) {
    // APPROVER가 마지막 USER 소속을 해제하면 더는 볼 수 없는 사용자가 된다
    if (!userDialog.open) {
      window.alert(messageOf(result, '불러오지 못했습니다.'));
    }
    userDialog.close();
    return;
  }
  current = result.data;
  hide(field('userMessage'));
  field('userName').textContent = `${current.userNm} (${current.userId})`;
  field('memberRows').replaceChildren(...current.memberships.map(memberRow));
  if (current.memberships.length === 0) {
    field('memberRows').replaceChildren(emptyRow(6, '소속이 없습니다.'));
  }
  field('reset').hidden = !current.canReset;
  field('unlock').hidden = !current.canUnlock;
  if (!userDialog.open) {
    userDialog.showModal();
  }
};

const resetPassword = async () => {
  if (!window.confirm(`${current.userNm} 님의 비밀번호를 초기화할까요?`)) {
    return;
  }
  hide(field('userMessage'));
  const result = await api('POST', `/api/users/${current.userNo}/password-resets`);
  if (!result.ok) {
    show(field('userMessage'), messageOf(result, '초기화하지 못했습니다.'));
    return;
  }
  field('tempUser').textContent = `${result.data.userNm} (${result.data.userId})`;
  field('tempPassword').value = result.data.password;
  field('tempDialog').showModal();
  await openUser(current.userNo);
  await load();
};

const openAdd = () => {
  for (const id of ['addName', 'addId', 'addPassword', 'addPassword2']) {
    field(id).value = '';
  }
  field('addAdmin').checked = false;
  field('addMember').hidden = false;
  field('addCompany').selectedIndex = 0;
  field('addRole').selectedIndex = 0;
  field('addBegin').value = todayIso();
  field('addEnd').value = oneMonthLaterIso();
  hide(field('addMessage'));
  field('addDialog').showModal();
};

const saveUser = async () => {
  const admin = field('addAdmin').checked;
  const name = field('addName').value.trim();
  const id = field('addId').value.trim();
  if (!window.confirm(`${name}(${id}) ${admin ? 'ADMIN' : field('addRole').value} 사용자를 추가할까요?`)) {
    return;
  }
  hide(field('addMessage'));
  const result = await api('POST', '/api/users', {
    userNm: name,
    userId: id,
    password: field('addPassword').value,
    passwordConfirm: field('addPassword2').value,
    admin,
    coId: field('addCompany').value,
    roleCd: field('addRole').value,
    beginDt: field('addBegin').value,
    endDt: field('addEnd').value,
  });
  if (!result.ok) {
    show(field('addMessage'), messageOf(result, '추가하지 못했습니다.'));
    return;
  }
  field('addDialog').close();
  await load();
};

const readCondition = () => ({
  name: field('searchName').value,
  coId: field('searchCompany').value,
  role: field('searchRole').value,
  idle: String(field('onlyIdle').checked),
  since: field('searchSince').value,
});

wireDialogs();
const companyResult = await api('GET', isAdmin ? '/api/companies' : `/api/companies?coId=${encodeURIComponent(page.dataset.co)}`);
companies = companyResult.ok ? companyResult.data : [];
field('searchCompany').replaceChildren(
  el('option', { value: '', text: '전체' }),
  ...companies.map((company) => el('option', { value: company.coId, text: company.coNm })),
);
fillSelect(field('addCompany'), companies, (company) => company.coId, (company) => company.coNm);
field('searchRole').replaceChildren(
  el('option', { value: '', text: '전체' }),
  ...(isAdmin ? ['USER', 'APPROVER', 'ADMIN'] : ['USER']).map((role) => el('option', { value: role, text: role })),
);
field('newUser').hidden = !isAdmin;

field('searchForm').addEventListener('submit', (event) => {
  event.preventDefault();
  if (field('onlyIdle').checked && !field('searchSince').value) {
    window.alert('미접속 기준일을 입력하세요.');
    return;
  }
  condition = readCondition();
  currentPage = 1;
  load();
});
field('onlyIdle').addEventListener('change', () => {
  const off = !field('onlyIdle').checked;
  field('searchSince').disabled = off;
  periodButtons.forEach((button) => {
    button.disabled = off;
  });
});
periodButtons.forEach((button) => button.addEventListener('click', () => {
  const date = new Date();
  if (button.dataset.period === 'week') {
    date.setDate(date.getDate() - 7);
  } else {
    date.setMonth(date.getMonth() - Number(button.dataset.period));
  }
  field('searchSince').value = isoDate(date);
}));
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
field('newUser').addEventListener('click', openAdd);
field('addAdmin').addEventListener('change', () => {
  field('addMember').hidden = field('addAdmin').checked;
});
field('saveUser').addEventListener('click', saveUser);
field('addDialog').addEventListener('close', () => {
  field('addPassword').value = '';
  field('addPassword2').value = '';
});
field('tempDialog').addEventListener('close', () => {
  field('tempPassword').value = '';
});
field('reset').addEventListener('click', resetPassword);
field('unlock').addEventListener('click', () =>
  change('PATCH', `/api/users/${current.userNo}`, { locked: false }, `${current.userNm} 님의 잠금을 해제할까요?`));
await load();
