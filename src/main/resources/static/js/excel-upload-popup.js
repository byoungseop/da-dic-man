import { excelDownloadPopup } from './excel-download-popup.js';
import { el, hide, messageOf, show, upload, wireDialogs } from './lib/ui.js';

const field = (id) => document.getElementById(id);

const STATUS_NAMES = { NEW: '등록', CHANGE: '수정', SKIP: '건너뜀', ERROR: '오류', NONE: '제외', TEMP: '임시저장' };

export const excelUploadPopup = ({ base, title, nameHead, isApprover, onChanged, getSystems = null, noReason = false }) => {
  const isSchema = getSystems !== null;
  const askReason = !isApprover && !isSchema && !noReason;
  const dialog = field('excelUploadDialog');
  const message = field('uploadMessage');
  const summary = field('uploadSummary');
  const saveButton = field('uploadSave');
  let checked = null;
  let uploadNo = null;
  let errorCount = 0;
  const segment = base.split('/').slice(-2)[0];
  const errorUrl = `${base.replace(/\/[^/]+\/upload$/, '')}/excel-errors/${segment === 'code-values' ? 'codes' : segment}.xlsx`;
  const errorButton = field('uploadErrorFile');

  wireDialogs(dialog);

  let allRows = [];
  let filter = '';

  const FILTERS = [
    ['', '전체', (data) => data.total],
    ['NEW', '등록', (data) => data.registered],
    ['CHANGE', '수정', (data) => data.changed],
    ['SKIP', '건너뜀', (data) => data.skipped],
    ['ERROR', '오류', (data) => data.errors],
    ['TEMP', '임시저장', (data) => data.tempSaved],
    ['NONE', '작업구분 없음', (data) => data.noWork],
  ];

  const showSummary = (prefix, data) => {
    const chips = FILTERS.filter(([status, , count]) => status === '' || count(data) > 0).map(([status, label, count]) =>
      el('button', {
        type: 'button',
        class: status === filter ? 'chip active' : 'chip',
        onclick: () => {
          filter = status === filter ? '' : status;
          showSummary(prefix, data);
          showRows(allRows);
        },
      }, `${label} ${count(data)}건`));
    summary.replaceChildren(...(prefix ? [el('span', { text: prefix })] : []), ...chips);
    summary.hidden = false;
  };

  const countsOf = (data) => {
    const parts = [`등록 ${data.registered}건`, `수정 ${data.changed}건`, `건너뜀 ${data.skipped}건`, `오류 ${data.errors}건`];
    if (data.tempSaved > 0) {
      parts.push(`임시저장 ${data.tempSaved}건`);
    }
    if (data.noWork > 0) {
      parts.push(`작업구분 없음 ${data.noWork}건`);
    }
    return parts.join(', ');
  };

  const reset = () => {
    checked = null;
    uploadNo = null;
    errorButton.hidden = true;
    saveButton.disabled = true;
    hide(summary);
    hide(message);
    hide(field('uploadGrid'));
    field('uploadRows').replaceChildren();
    allRows = [];
    filter = '';
  };

  const showRows = (rows) => {
    allRows = rows;
    field('uploadRows').replaceChildren(
      ...rows.filter((row) => !filter || row.status === filter).map((row) =>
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
    if (file.size > 10 * 1024 * 1024) {
      show(message, '파일은 10MB 이하만 올릴 수 있습니다.');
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
  field('uploadSystem').addEventListener('change', reset);
  field('uploadTempSave').addEventListener('change', reset);

  const schemaParams = () => (isSchema
    ? { sysNo: field('uploadSystem').value, errorTempSave: field('uploadTempSave').checked ? 'true' : 'false' }
    : {});

  field('uploadCheck').addEventListener('click', async () => {
    reset();
    const data = await send(`${base}/check`, schemaParams());
    if (!data) {
      return;
    }
    if (data.rejected) {
      show(message, `파일을 처리할 수 없습니다. ${data.rejected}`);
      return;
    }
    checked = data;
    filter = '';
    showSummary('', data);
    showRows(data.rows);
    saveButton.disabled = data.registered + data.changed + data.tempSaved === 0;
    if (saveButton.disabled) {
      show(message, '저장할 행이 없습니다.');
    }
  });

  saveButton.addEventListener('click', async () => {
    hide(message);
    const reason = field('uploadReason').value.trim();
    if (askReason && !reason) {
      show(message, '신청사유를 입력하세요.');
      return;
    }
    const verb = isApprover || isSchema || noReason ? '저장' : '신청';
    const notice = !isSchema
      ? `오류가 있는 행은 ${verb}되지 않고 정상 행만 ${verb}됩니다.`
      : field('uploadTempSave').checked
        ? '정상 테이블은 바로 등록하고, 오류가 있는 테이블은 임시저장합니다. 임시저장한 테이블은 화면에서 보완한 뒤 등록하세요.'
        : '오류가 있는 테이블은 저장되지 않고 정상 테이블만 등록됩니다.';
    if (!window.confirm(`${countsOf(checked)}\n${notice} 업로드하시겠습니까?`)) {
      return;
    }
    saveButton.disabled = true;
    const data = await send(base, isSchema ? schemaParams() : askReason ? { reason } : {});
    if (!data) {
      saveButton.disabled = false;
      return;
    }
    if (data.rejected) {
      show(message, `파일을 처리할 수 없습니다. ${data.rejected}`);
      return;
    }
    checked = null;
    filter = '';
    showSummary(`${verb} 완료.`, data);
    showRows(data.rows);
    uploadNo = data.uploadNo;
    errorCount = data.skipped + data.errors + data.tempSaved;
    errorButton.hidden = uploadNo === null || data.skipped + data.errors + data.tempSaved === 0;
    await onChanged();
  });

  errorButton.addEventListener('click', () => excelDownloadPopup({
    label: `${title.replace(' 엑셀 업로드', '')} 오류 행`,
    count: errorCount,
    url: `${errorUrl}?uploadNo=${uploadNo}`,
  }));

  return {
    open: () => {
      field('uploadTitle').textContent = title;
      field('uploadNameHead').textContent = nameHead;
      field('uploadFile').value = '';
      field('uploadReason').value = '';
      field('uploadReasonRow').hidden = !askReason;
      field('uploadSystemRow').hidden = !isSchema;
      if (isSchema) {
        field('uploadSystem').replaceChildren(
          ...getSystems().map((system) => el('option', { value: String(system.sysNo), text: system.sysNm })),
        );
        field('uploadTempSave').checked = false;
      }
      reset();
      dialog.showModal();
    },
  };
};
