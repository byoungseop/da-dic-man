import { api, el, fillSelect, hide, messageOf, once, oneMonthLaterIso, show, todayIso, wireDialogs } from './lib/ui.js';

const page = document.getElementById('profilePage');
const KIND = { SIGNUP: '가입', CO_ADD: '회사 추가', DUR_EXTEND: '기간 연장' };

const belongRows = document.getElementById('belongRows');
const pendingRows = document.getElementById('pendingRows');
const passwordDialog = document.getElementById('passwordDialog');
const companyDialog = document.getElementById('companyDialog');
const extendDialog = document.getElementById('extendDialog');
const passwordMessage = document.getElementById('passwordMessage');
const companyMessage = document.getElementById('companyMessage');
const extendMessage = document.getElementById('extendMessage');
const extEnd = document.getElementById('extEnd');

let profile = null;
let extending = null;

const empty = (columns, text) => el('tr', {}, el('td', { colspan: String(columns), text }));

const render = () => {
  document.getElementById('userNm').textContent = profile.userNm;
  document.getElementById('userId').textContent = profile.userId;
  belongRows.replaceChildren(
    ...(profile.belongings.length === 0
      ? [empty(6, '소속이 없습니다.')]
      : profile.belongings.map((b) => {
        const action = el('td');
        if (b.canExtend) {
          action.append(el('button', { text: '기간 연장 신청', onclick: () => openExtend(b) }));
        }
        return el('tr', {}, el('td', { text: `${b.coNm} (${b.coId})` }), el('td', { text: b.roleCd }),
          el('td', { text: b.beginDt }), el('td', { text: b.endDt }), el('td', { text: b.state }), action);
      })),
  );
  pendingRows.replaceChildren(
    ...(profile.pending.length === 0
      ? [empty(5, '대기 중인 신청이 없습니다.')]
      : profile.pending.map((r) =>
        el('tr', {}, el('td', { text: KIND[r.kind] || r.kind }), el('td', { text: `${r.coNm} (${r.coId})` }),
          el('td', { text: r.roleCd }), el('td', { text: `${r.beginDt} ~ ${r.endDt}` }), el('td', { text: r.requestedAt })))),
  );
};

const load = async () => {
  const result = await api('GET', '/api/profile');
  if (!result.ok) {
    window.alert(messageOf(result, '내 정보를 불러오지 못했습니다.'));
    return;
  }
  profile = result.data;
  render();
};

const openExtend = (belonging) => {
  extending = belonging;
  hide(extendMessage);
  document.getElementById('extCo').textContent = `${belonging.coNm} (${belonging.coId})`;
  document.getElementById('extCurrent').textContent = belonging.endDt;
  extEnd.value = '';
  extendDialog.showModal();
};

const saveExtend = async () => {
  if (!window.confirm('기간 연장을 신청할까요?')) {
    return;
  }
  const result = await api('POST', '/api/profile/extension-requests', { belonNo: extending.belonNo, endDt: extEnd.value });
  if (!result.ok) {
    show(extendMessage, messageOf(result, '신청하지 못했습니다.'));
    return;
  }
  extendDialog.close();
  await load();
};

const openCompany = () => {
  if (!profile) {
    return;
  }
  hide(companyMessage);
  fillSelect(document.getElementById('reqCo'), profile.companies, (c) => c.coId, (c) => `${c.coNm} (${c.coId})`);
  document.getElementById('reqBegin').value = todayIso();
  document.getElementById('reqEnd').value = oneMonthLaterIso();
  companyDialog.showModal();
};

const saveCompany = async () => {
  if (!window.confirm('회사 추가를 신청할까요?')) {
    return;
  }
  const result = await api('POST', '/api/profile/company-requests', {
    coId: document.getElementById('reqCo').value,
    roleCd: document.getElementById('reqRole').value,
    beginDt: document.getElementById('reqBegin').value,
    endDt: document.getElementById('reqEnd').value,
  });
  if (!result.ok) {
    show(companyMessage, messageOf(result, '신청하지 못했습니다.'));
    return;
  }
  companyDialog.close();
  await load();
};

const openPassword = () => {
  hide(passwordMessage);
  ['currentPassword', 'newPassword', 'newPasswordConfirm'].forEach((id) => {
    document.getElementById(id).value = '';
  });
  passwordDialog.showModal();
};

const savePassword = async () => {
  const result = await api('PUT', '/api/profile/password', {
    currentPassword: document.getElementById('currentPassword').value,
    newPassword: document.getElementById('newPassword').value,
    newPasswordConfirm: document.getElementById('newPasswordConfirm').value,
  });
  ['currentPassword', 'newPassword', 'newPasswordConfirm'].forEach((id) => {
    document.getElementById(id).value = '';
  });
  if (result.status === 403) {
    window.alert(messageOf(result, '로그인이 필요합니다.'));
    window.location.href = '/login';
    return;
  }
  if (!result.ok) {
    show(passwordMessage, messageOf(result, '변경하지 못했습니다.'));
    return;
  }
  window.alert(messageOf(result, '변경했습니다.'));
  window.location.href = '/portal';
};

wireDialogs();
document.getElementById('openPassword').addEventListener('click', openPassword);
document.getElementById('openCompany').addEventListener('click', openCompany);
document.getElementById('savePassword').addEventListener('click', once(savePassword));
document.getElementById('saveCompany').addEventListener('click', saveCompany);
document.getElementById('saveExtend').addEventListener('click', saveExtend);
await load();
if (page.dataset.pwNeed === 'true') {
  openPassword();
}
