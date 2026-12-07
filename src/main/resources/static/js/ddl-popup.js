import { api, download, hide, messageOf, show, wireDialogs } from './lib/ui.js';

const field = (id) => document.getElementById(id);
const dialog = field('ddlDialog');
const checks = { tables: field('ddlTables'), indexes: field('ddlIndexes'), foreignKeys: field('ddlForeignKeys') };
let target = { company: '', condition: {} };

wireDialogs(dialog);

field('ddlConfirm').addEventListener('click', () => {
  const selected = Object.fromEntries(Object.entries(checks).map(([key, box]) => [key, box.checked]));
  const purpose = field('ddlPurpose').value.trim();
  if (!Object.values(selected).some(Boolean)) {
    show(field('ddlMessage'), '생성 대상을 하나 이상 선택하세요.');
    return;
  }
  if (!purpose) {
    show(field('ddlMessage'), '다운로드 목적을 입력하세요.');
    return;
  }
  dialog.close();
  download(`${target.company}/ddl.sql?${new URLSearchParams({ ...target.condition, ...selected })}`, purpose);
});

const setPart = (box, countId, count, text) => {
  field(countId).textContent = text;
  box.checked = count > 0;
  box.disabled = count === 0;
};

export const ddlPopup = async ({ company, condition }) => {
  const result = await api('GET', `${company}/ddl-summary?${new URLSearchParams(condition)}`);
  if (!result.ok) {
    window.alert(messageOf(result, '불러오지 못했습니다.'));
    return;
  }
  const data = result.data;
  target = { company, condition: { ...condition } };
  field('ddlCompany').textContent = data.companyNm;
  field('ddlSystem').textContent = data.systemNm;
  field('ddlDbms').textContent = data.dbmsNm;
  setPart(checks.tables, 'ddlTableCount', data.tableCount, `테이블 ${data.tableCount}개 · 컬럼 ${data.columnCount}개`);
  setPart(checks.indexes, 'ddlIndexCount', data.indexCount, `${data.indexCount}개`);
  setPart(checks.foreignKeys, 'ddlForeignKeyCount', data.foreignKeyCount, `${data.foreignKeyCount}개`);
  field('ddlPurpose').value = '';
  const empty = data.tableCount === 0;
  field('ddlConfirm').disabled = !data.supported || empty;
  if (!data.supported) {
    show(field('ddlMessage'), `${data.dbmsNm}의 DDL 생성은 아직 지원하지 않습니다.`);
  } else if (empty) {
    show(field('ddlMessage'), '생성할 대상이 없습니다. 등록한 테이블만 생성합니다.');
  } else {
    hide(field('ddlMessage'));
  }
  dialog.showModal();
  field('ddlPurpose').focus();
};
