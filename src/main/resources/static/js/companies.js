import { api, el, fillSelect, hide, messageOf, show, wireDialogs } from './lib/ui.js';

const page = document.getElementById('companyPage');
const isAdmin = page.dataset.admin === 'true';
const workCoId = page.dataset.co;

const companyRows = document.getElementById('companyRows');
const systemRows = document.getElementById('systemRows');
const selectedName = document.getElementById('selectedName');
const newCompany = document.getElementById('newCompany');
const newSystem = document.getElementById('newSystem');
const companyDialog = document.getElementById('companyDialog');
const systemDialog = document.getElementById('systemDialog');
const companyMessage = document.getElementById('companyMessage');
const systemMessage = document.getElementById('systemMessage');

let companies = [];
let selected = null;
let editingCompany = null;
let editingSystem = null;
let dbmsCodes = [];

const loadCompanies = async () => {
  const query = isAdmin ? '' : `?coId=${encodeURIComponent(workCoId)}`;
  const result = await api('GET', `/api/companies${query}`);
  companies = result.ok ? result.data : [];
  renderCompanies();
  if (selected) {
    const still = companies.find((c) => c.coId === selected.coId);
    if (still) {
      selected = still;
    }
  } else if (!isAdmin && companies.length > 0) {
    await selectCompany(companies[0]);
  }
};

const renderCompanies = () => {
  companyRows.replaceChildren(
    ...companies.map((company) => {
      const actions = el('td');
      actions.append(el('button', { text: '대상 시스템', onclick: () => selectCompany(company) }));
      if (isAdmin) {
        actions.append(' ', el('button', { text: '수정', onclick: () => openCompany(company) }));
      }
      return el('tr', {}, el('td', { text: company.coId }), el('td', { text: company.coNm }),
        el('td', { text: company.mailDomains.join(', ') || '(없음)' }), actions);
    }),
  );
};

const selectCompany = async (company) => {
  selected = company;
  selectedName.textContent = `${company.coNm} (${company.coId})`;
  newSystem.disabled = false;
  const result = await api('GET', `/api/companies/${encodeURIComponent(company.coId)}/systems`);
  const systems = result.ok ? result.data : [];
  systemRows.replaceChildren(
    ...systems.map((system) =>
      el('tr', {}, el('td', {}, el('a', { href: '#', text: system.sysNm, onclick: (event) => {
        event.preventDefault();
        openSystem(system);
      } })), el('td', { text: system.dbmsCd })),
    ),
  );
};

const openCompany = (company) => {
  editingCompany = company;
  hide(companyMessage);
  document.getElementById('companyTitle').textContent = company ? '회사 수정' : '회사 등록';
  const id = document.getElementById('companyId');
  id.value = company ? company.coId : '';
  id.disabled = Boolean(company);
  document.getElementById('companyName').value = company ? company.coNm : '';
  document.getElementById('companyDomains').value = company ? company.mailDomains.join('\n') : '';
  companyDialog.showModal();
};

const saveCompany = async () => {
  const domains = document.getElementById('companyDomains').value.split(/[\s,;]+/).filter((d) => d.length > 0);
  const form = {
    coId: document.getElementById('companyId').value,
    coNm: document.getElementById('companyName').value,
    mailDomains: domains,
    version: editingCompany ? editingCompany.version : null,
  };
  if (!window.confirm('저장할까요?')) {
    return;
  }
  const result = editingCompany
    ? await api('PUT', `/api/companies/${encodeURIComponent(editingCompany.coId)}`, form)
    : await api('POST', '/api/companies', form);
  if (!result.ok) {
    show(companyMessage, messageOf(result, '저장하지 못했습니다.'));
    return;
  }
  companyDialog.close();
  await loadCompanies();
};

const openSystem = (system) => {
  editingSystem = system;
  hide(systemMessage);
  document.getElementById('systemTitle').textContent = system ? '대상 시스템 수정' : '대상 시스템 등록';
  const name = document.getElementById('systemName');
  name.value = system ? system.sysNm : '';
  name.disabled = Boolean(system);
  const dbms = document.getElementById('systemDbms');
  fillSelect(dbms, dbmsCodes, (c) => c.cdVal, (c) => c.cdNm);
  if (system) {
    dbms.value = system.dbmsCd;
  }
  systemDialog.showModal();
};

const saveSystem = async () => {
  const form = {
    sysNm: document.getElementById('systemName').value,
    dbmsCd: document.getElementById('systemDbms').value,
    version: editingSystem ? editingSystem.version : null,
  };
  if (!window.confirm('저장할까요?')) {
    return;
  }
  const base = `/api/companies/${encodeURIComponent(selected.coId)}/systems`;
  const result = editingSystem
    ? await api('PUT', `${base}/${editingSystem.sysNo}`, form)
    : await api('POST', base, form);
  if (!result.ok) {
    show(systemMessage, messageOf(result, '저장하지 못했습니다.'));
    return;
  }
  systemDialog.close();
  await selectCompany(selected);
};

wireDialogs();
newCompany.hidden = !isAdmin;
newCompany.addEventListener('click', () => openCompany(null));
newSystem.addEventListener('click', () => openSystem(null));
document.getElementById('saveCompany').addEventListener('click', saveCompany);
document.getElementById('saveSystem').addEventListener('click', saveSystem);

const codes = await api('GET', '/api/codes/DBMS_CD');
dbmsCodes = codes.ok ? codes.data : [];
await loadCompanies();
