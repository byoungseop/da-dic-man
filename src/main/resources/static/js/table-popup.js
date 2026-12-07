import { api, el, messageOf } from './lib/ui.js';
import { tableEditor } from './table-editor.js';
import { columnRow } from './lib/column-row.js';
import { adviceSection } from './lib/advice.js';
import { tableKeyPopup } from './table-key-popup.js';

const field = (id) => document.getElementById(id);

export const STATUS = {
  REGISTERED: { name: '등록', badge: 'badge ok' },
  EDITING: { name: '수정 중', badge: 'badge warn' },
  NEW_DRAFT: { name: '임시저장', badge: 'badge' },
};

export const tablePopup = ({ company, co, approver, getSystems, onChanged }) => {
  const detailDialog = field('detailDialog');
  let detail = null;

  const advices = adviceSection(field('detailAdvices'), { coId: co, workCoId: co, canWrite: approver === 'true' });

  const emptyRow = (columns, text) => el('tr', {}, el('td', { colspan: String(columns), text }));

  const showDetail = (view) => {
    detail = view;
    const notices = [];
    if (view.mine && view.status === 'EDITING') {
      notices.push('내가 임시저장한 수정본을 보고 있습니다. 다른 사용자에게는 등록본이 보입니다.');
    } else if (view.status !== 'REGISTERED' && !view.mine && view.workerNm) {
      notices.push(`${view.workerNm}님이 작업 중입니다.`);
    }
    field('detailNotice').textContent = notices.join(' ');
    field('detailNotice').hidden = notices.length === 0;
    field('detailSystem').textContent = view.systemNm;
    field('detailName').textContent = view.tableNm;
    field('detailEngName').textContent = view.tableEngNm;
    field('detailState').className = STATUS[view.status].badge;
    field('detailState').textContent = STATUS[view.status].name;
    field('detailDefinition').textContent = view.definition || '';
    field('detailUpdated').textContent = [view.modifiedAt, view.modifierNm].filter(Boolean).join(' ');
    field('detailRows').replaceChildren(...view.columns.map(columnRow));
    if (view.columns.length === 0) {
      field('detailRows').replaceChildren(emptyRow(9, '컬럼이 없습니다.'));
    }
    const newDraft = view.status === 'NEW_DRAFT';
    field('deleteTable').hidden = newDraft || !view.editable;
    field('cancelDraft').hidden = !view.cancellable;
    field('cancelDraft').textContent = newDraft ? '삭제' : '수정 취소';
    field('openHistory').hidden = newDraft;
    field('openKeys').hidden = newDraft;
    field('openKeys').disabled = view.status === 'EDITING';
    field('openKeys').title = view.status === 'EDITING' ? '수정 중인 테이블은 등록한 뒤 작업할 수 있습니다.' : '';
    field('editTable').hidden = !view.editable;
    advices.show(view);
  };

  const openDetail = async ({ tableNo, draftNo }) => {
    const result = await api('GET', tableNo ? `${company}/tables/${tableNo}` : `${company}/drafts/${draftNo}`);
    if (!result.ok) {
      window.alert(messageOf(result, '불러오지 못했습니다.'));
      detailDialog.close();
      await onChanged();
      return;
    }
    showDetail(result.data);
    if (!detailDialog.open) {
      detailDialog.showModal();
    }
  };

  const editor = tableEditor(company, getSystems, async (opened) => {
    await onChanged();
    if (opened) {
      await openDetail(opened);
    }
  }, approver);

  const keys = tableKeyPopup({ company, onChanged });

  const remove = async (url, question, fallback) => {
    if (!window.confirm(question)) {
      return;
    }
    const result = await api('DELETE', url);
    if (!result.ok) {
      window.alert(messageOf(result, fallback));
      await openDetail(detail);
      return;
    }
    detailDialog.close();
    await onChanged();
  };

  const deleteTable = () => {
    if (!advices.confirmLeave()) {
      return;
    }
    const own = detail.mine ? ' 임시저장한 수정본도 함께 삭제합니다.' : '';
    remove(`${company}/tables/${detail.tableNo}?version=${detail.version}`,
      `테이블을 삭제할까요? 삭제 표시만 하고 이력은 보존합니다.${own}`, '삭제하지 못했습니다.');
  };

  const cancelDraft = () => {
    if (!advices.confirmLeave()) {
      return;
    }
    const newDraft = detail.status === 'NEW_DRAFT';
    remove(`${company}/drafts/${detail.draftNo}`,
      newDraft ? '임시저장한 테이블을 삭제할까요?' : '임시저장한 수정본을 버리고 수정을 취소할까요?',
      newDraft ? '삭제하지 못했습니다.' : '취소하지 못했습니다.');
  };

  const openHistory = async () => {
    const result = await api('GET', `${company}/tables/${detail.tableNo}/history`);
    if (!result.ok) {
      window.alert(messageOf(result, '불러오지 못했습니다.'));
      return;
    }
    field('historyRows').replaceChildren(
      ...result.data.map((item) =>
        el('tr', {}, ...[item.target, item.item, item.before, item.userNm, item.changedAt]
          .map((text) => el('td', { text: text || '' })))),
    );
    if (result.data.length === 0) {
      field('historyRows').replaceChildren(emptyRow(5, '변경 이력이 없습니다.'));
    }
    field('historyDialog').showModal();
  };

  field('editTable').addEventListener('click', () => {
    if (!advices.confirmLeave()) {
      return;
    }
    detailDialog.close();
    editor.open(detail);
  });
  field('deleteTable').addEventListener('click', deleteTable);
  field('cancelDraft').addEventListener('click', cancelDraft);
  field('openHistory').addEventListener('click', openHistory);
  field('openKeys').addEventListener('click', () => keys.open(detail.tableNo));
  field('closeDetail').addEventListener('click', () => {
    if (advices.confirmLeave()) {
      detailDialog.close();
    }
  });
  detailDialog.addEventListener('cancel', (event) => {
    if (!advices.confirmLeave()) {
      event.preventDefault();
    }
  });

  const openFromLink = async (target, edit) => {
    await openDetail(target);
    if (edit && detail && detail.editable) {
      detailDialog.close();
      editor.open(detail);
    }
  };

  return { openDetail, openFromLink, openKeys: keys.open, create: () => editor.open(null) };
};
