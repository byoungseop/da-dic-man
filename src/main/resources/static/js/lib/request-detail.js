import { api, el, fillSelect, hide, messageOf, show } from './ui.js';

export const REQUEST_STATUS = { WAIT: '대기', APPROVED: '승인', REJECTED: '반려', CANCELED: '취소' };
const KIND = {
  WORD: '단어', DOMAIN: '도메인', TERM: '용어', SIGNUP: '가입', CO_ADD: '회사 추가', DUR_EXTEND: '기간 연장',
};
const STANDARD = ['WORD', 'DOMAIN', 'TERM'];

export const kindName = (item) => (item.bundle ? '용어(묶음)' : KIND[item.kind] || item.kind);

export const targetName = (item) => (STANDARD.includes(item.kind) ? item.targetNm : `${item.coNm} ${item.roleCd}`);

const RESUBMIT_PAGE = { WORD: '/words', DOMAIN: '/domains', TERM: '/terms' };

const changeTable = (changes) => {
  const changed = changes.some((line) => line.before !== null);
  const columns = changed ? ['항목', '현재 값', '신청 값'] : ['항목', '신청 값'];
  const body = el('tbody', {});
  let section = null;
  changes.forEach((line) => {
    if (line.section !== section) {
      section = line.section;
      body.append(el('tr', {}, el('th', { colspan: String(columns.length), text: section })));
    }
    body.append(el('tr', {}, el('td', { text: line.item }),
      ...(changed ? [el('td', { class: 'multiline', text: line.before || '' })] : []),
      el('td', { class: 'multiline', text: line.after || '' })));
  });
  return el('div', { class: 'vscroll-popup' },
    el('table', { class: 'wrap' }, el('thead', {}, el('tr', {}, ...columns.map((text) => el('th', { text })))), body));
};

const row = (label, value) => [el('span', { text: label }), el('span', { class: 'multiline', text: value || '' })];

export const openRequest = async (rqtNo, { admin = false, own = false, onChanged = () => {} } = {}) => {
  const result = await api('GET', `/api/requests/${rqtNo}`);
  if (!result.ok) {
    window.alert(messageOf(result, '불러오지 못했습니다.'));
    await onChanged();
    return;
  }
  const item = result.data;
  const standard = STANDARD.includes(item.kind);
  const extend = item.kind === 'DUR_EXTEND';
  const approved = item.status === 'APPROVED';
  const message = el('div', { class: 'msg' });
  message.hidden = true;
  const lines = [
    ...row('회사', item.coNm),
    ...row('종류', kindName(item)),
    ...(standard ? row('대상', item.targetNm) : []),
    ...row('신청자', `${item.userNm}(${item.userId})`),
    ...row('신청일', item.requestedAt),
    ...row('상태', REQUEST_STATUS[item.status]),
  ];
  if (!standard) {
    lines.push(...row('요청 롤', item.roleCd), ...row('요청 기간', `${item.beginDt} ~ ${item.endDt}`));
    if (approved) {
      lines.push(...row('부여 롤', item.giveRoleCd), ...row('부여 기간', `${item.giveBeginDt} ~ ${item.giveEndDt}`));
    }
  }
  if (item.requestReason) {
    lines.push(...row('신청사유', item.requestReason));
  }
  if (item.processedAt) {
    lines.push(...row('처리', `${item.processorNm || ''} ${item.processedAt}`));
  }
  if (item.reason) {
    lines.push(...row('반려 사유', item.reason));
  }

  const dialog = el('dialog', {});
  const role = el('select', {});
  const begin = el('input', { type: 'date' });
  const end = el('input', { type: 'date' });
  const reason = el('textarea', { rows: '3', maxlength: '500', placeholder: '반려할 때만 입력' });
  const body = el('div', {}, el('h2', { text: '신청 상세' }), el('div', { class: 'form' }, ...lines));
  if (item.lines && item.lines.length > 0) {
    body.append(changeTable(item.lines));
  }
  const footer = el('footer', {});

  const send = async (change, question) => {
    if (!window.confirm(question)) {
      return;
    }
    hide(message);
    const sent = await api('PATCH', `/api/requests/${item.rqtNo}`, change);
    if (!sent.ok) {
      show(message, messageOf(sent, '처리하지 못했습니다.'));
      if (sent.status === 409) {
        await onChanged();
      }
      return;
    }
    dialog.close();
    await onChanged();
  };

  if (item.canApprove && standard) {
    body.append(el('div', { class: 'form' }, el('span', { text: '반려 사유' }), reason));
    footer.append(
      el('button', {
        type: 'button', class: 'to-left', text: '반려',
        onclick: () => send({ status: 'REJECTED', reason: reason.value }, '반려할까요?'),
      }),
      el('button', { type: 'button', class: 'primary', text: '승인', onclick: () => send({ status: 'APPROVED' }, '승인할까요?') }));
  } else if (item.canApprove) {
    fillSelect(role, admin ? ['USER', 'APPROVER'] : ['USER'], (value) => value, (value) => value);
    role.value = item.roleCd;
    role.disabled = extend;
    begin.value = item.beginDt;
    begin.disabled = extend;
    end.value = item.endDt;
    body.append(el('div', { class: 'form' },
      el('span', { text: '부여 롤' }), role,
      el('span', { text: '시작일' }), begin,
      el('span', { text: '종료일' }), end,
      el('span', { text: '반려 사유' }), reason));
    const decide = (status, question) => send(
      { status, roleCd: role.value, beginDt: begin.value, endDt: end.value, reason: reason.value }, question);
    footer.append(
      el('button', { type: 'button', class: 'to-left', text: '반려', onclick: () => decide('REJECTED', '반려할까요?') }),
      el('button', { type: 'button', class: 'primary', text: '승인', onclick: () => decide('APPROVED', '승인할까요?') }));
  }
  const again = standard
    ? item.resubmit && `${RESUBMIT_PAGE[item.kind]}?resubmit=${item.rqtNo}`
    : own && item.status === 'REJECTED' && '/profile';
  if (again) {
    footer.append(el('button', {
      type: 'button', class: 'primary', text: '재신청', onclick: () => window.location.assign(again),
    }));
  }
  if (item.canCancel) {
    footer.append(el('button', {
      type: 'button', class: 'danger to-left', text: '신청 취소',
      onclick: () => send({ status: 'CANCELED' }, '신청을 취소할까요?'),
    }));
  }
  footer.prepend(el('button', { type: 'button', text: '닫기', onclick: () => dialog.close() }));
  footer.prepend(...footer.querySelectorAll('.to-left'));
  body.append(message);
  dialog.append(body, footer);
  dialog.addEventListener('close', () => dialog.remove());
  document.body.append(dialog);
  dialog.showModal();
};
