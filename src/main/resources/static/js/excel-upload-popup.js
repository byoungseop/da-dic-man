import { el, hide, messageOf, show, upload, wireDialogs } from './lib/ui.js';

const field = (id) => document.getElementById(id);

const STATUS_NAMES = { NEW: '등록', CHANGE: '수정', SKIP: '건너뜀', ERROR: '오류', NONE: '제외' };

export const excelUploadPopup = ({ base, title, nameHead, isApprover, onChanged }) => {
  const dialog = field('excelUploadDialog');
  const message = field('uploadMessage');
  const summary = field('uploadSummary');
  const saveButton = field('uploadSave');
  let checked = null;

  wireDialogs(dialog);

  const countsOf = (data) => {
    const parts = [`등록 ${data.registered}건`, `수정 ${data.changed}건`, `건너뜀 ${data.skipped}건`, `오류 ${data.errors}건`];
    if (data.noWork > 0) {
      parts.push(`작업구분 없음 ${data.noWork}건`);
    }
    return parts.join(', ');
  };

  const reset = () => {
    checked = null;
    saveButton.disabled = true;
    hide(summary);
    hide(message);
    hide(field('uploadGrid'));
    field('uploadRows').replaceChildren();
  };

  const showRows = (rows) => {
    field('uploadRows').replaceChildren(
      ...rows.map((row) =>
        el('tr', {}, el('td', { text: String(row.rowNo) }), el('td', { text: row.work }), el('td', { text: row.name }),
          el('td', { text: STATUS_NAMES[row.status] || row.status }), el('td', { text: row.message }))),
    );
    field('uploadGrid').hidden = false;
  };

  const send = async (url, extra) => {
    const file = field('uploadFile').files[0];
    if (!file) {
      show(message, '파일을 선택하세요.');
      return null;
    }
    const form = new FormData();
    form.append('file', file);
    for (const [key, value] of Object.entries(extra)) {
      form.append(key, value);
    }
    const result = await upload(url, form);
    if (!result.ok) {
      show(message, messageOf(result, '처리하지 못했습니다.'));
      return null;
    }
    return result.data;
  };

  field('uploadFile').addEventListener('change', reset);

  field('uploadCheck').addEventListener('click', async () => {
    reset();
    const data = await send(`${base}/check`, {});
    if (!data) {
      return;
    }
    if (data.rejected) {
      show(message, `파일을 처리할 수 없습니다. ${data.rejected}`);
      return;
    }
    checked = data;
    show(summary, `${data.total}행: ${countsOf(data)}`);
    showRows(data.rows);
    saveButton.disabled = data.registered + data.changed === 0;
    if (saveButton.disabled) {
      show(message, '저장할 행이 없습니다.');
    }
  });

  saveButton.addEventListener('click', async () => {
    hide(message);
    const reason = field('uploadReason').value.trim();
    if (!isApprover && !reason) {
      show(message, '신청사유를 입력하세요.');
      return;
    }
    const verb = isApprover ? '저장' : '신청';
    if (!window.confirm(`${countsOf(checked)}\n오류가 있는 행은 ${verb}되지 않고 정상 행만 ${verb}됩니다. 업로드하시겠습니까?`)) {
      return;
    }
    saveButton.disabled = true;
    const data = await send(base, isApprover ? {} : { reason });
    if (!data) {
      saveButton.disabled = false;
      return;
    }
    if (data.rejected) {
      show(message, `파일을 처리할 수 없습니다. ${data.rejected}`);
      return;
    }
    checked = null;
    show(summary, `${verb} 완료. ${countsOf(data)}`);
    showRows(data.rows);
    await onChanged();
  });

  return {
    open: () => {
      field('uploadTitle').textContent = title;
      field('uploadNameHead').textContent = nameHead;
      field('uploadFile').value = '';
      field('uploadReason').value = '';
      field('uploadReasonRow').hidden = isApprover;
      reset();
      dialog.showModal();
    },
  };
};
