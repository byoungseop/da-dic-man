const {run}=require('./harness');
// 텍스트를 가진 링크 클릭
const link=(p,rows,text)=>p.evaluate((r,t)=>{const a=[...document.querySelectorAll(r+' a')].find(x=>x.textContent.includes(t));if(!a)throw new Error('no link '+t);a.click();},rows,text);
run(async(h)=>{
  const s0=h.shot; h.shot=async(p,...a)=>{await p.evaluate(()=>{if(document.activeElement&&document.activeElement.blur)document.activeElement.blur();window.getSelection().removeAllRanges();});return s0(p,...a);};
  // SC-60
  let p=await h.open('my-requests.html','USER');
  await h.shot(p,'SC-60-01',[['#from',1],['[data-period]',2],['#searchState',3],['#searchKind',4],['#search',5],['#myRows a',6],['#pageSize',7]]);
  await link(p,'#myRows','주문메모'); await h.sleep(300);
  await h.shot(p,'SC-60-02',[['#info',1],['#retry',2],['#detailDialog [data-close]',3]]);
  await p.close();
  p=await h.open('my-requests.html','USER');
  await link(p,'#myRows','배송희망일자'); await h.sleep(300);
  await h.shot(p,'SC-60-03',[['#info',1],['#cancelRequest',2],['#detailDialog [data-close]',3]]);
  await p.close();
  // SC-61
  p=await h.open('approvals.html','APPROVER');
  await p.evaluate(()=>{[...document.querySelectorAll('#approvalRows tr')].forEach(tr=>{if(/반품사유코드|수령/.test(tr.textContent)){const c=tr.querySelector('input[type=checkbox]');if(c&&!c.disabled)c.click();}});});
  await h.shot(p,'SC-61-01',[['[name=periodBase]',1],['#from',2],['#searchState',3],['#searchKind',4],['#search',5],['#checkAll',6],['#bulkApprove',7],['#bulkReject',8],['#approvalRows a',9]]);
  await p.close();
  p=await h.open('approvals.html','APPROVER');
  await link(p,'#approvalRows','반품사유코드'); await h.sleep(300);
  await h.shot(p,'SC-61-02',[['#info',1],['#reject',2],['#approve',3]]);
  await p.close();
  p=await h.open('approvals.html','ADMIN');
  await link(p,'#approvalRows','이개발'); await h.sleep(300);
  await h.shot(p,'SC-61-03',[['#info',1],['#grantRole',2],['#grantStart',3],['#reject',4],['#approve',5]]);
  await p.close();
  p=await h.open('approvals.html','APPROVER');
  await link(p,'#approvalRows','박설계'); await h.sleep(300);
  await h.shot(p,'SC-61-04',[['#info',1],['#blocked',2],['#detailDialog [data-close]',3]]);
  await p.close();
  p=await h.open('approvals.html','APPROVER');
  await p.click('#checkAll'); await p.click('#bulkReject'); await h.sleep(300);
  await h.shot(p,'SC-61-05',[['#reasonTitle',1],['#reason',2],['#saveReason',3]]);
  await p.close();
  // SC-70
  p=await h.open('users.html','ADMIN');
  await h.shot(p,'SC-70-01',[['#searchName',1],['#searchCompany',2],['#searchRole',3],['#onlyIdle',4],['#searchSince',5],['#search',6],['#newUser',7],['#userRows a',8],['#pageSize',9]]);
  await link(p,'#userRows','이개발'); await h.sleep(300);
  await h.shot(p,'SC-70-02',[['#memberRows input[type=date]',1],['#memberRows button',2,0],['#memberRows button',3,1],['#reset',4],['#unlock',5]]);
  await p.click('#reset'); await h.sleep(300);
  await p.evaluate(()=>{document.querySelector('#tempPassword').value='(임시 비밀번호)';});
  await h.shot(p,'SC-70-03',[['#tempUser',1],['#tempPassword',2],['#tempDialog .msg',3],['#tempDialog [data-close]',4]]);
  await p.close();
  p=await h.open('users.html','ADMIN');
  await p.click('#newUser'); await h.sleep(300);
  await h.shot(p,'SC-70-04',[['#addName',1],['#addId',2],['#addPassword',3],['#addPassword2',4],['#addAdmin',5],['#addCompany',6],['#addRole',7],['#addStart',8],['#saveUser',9]]);
  await p.close();
  // SC-72
  p=await h.open('companies.html','ADMIN');
  await h.shot(p,'SC-72-01',[['#newCompany',1],['#companyRows a',2,1],['#companyRows button',3,1],['#selectedName',4],['#newSystem',5],['#systemRows a',6]]);
  await p.click('#newCompany'); await h.sleep(300);
  await h.shot(p,'SC-72-02',[['#companyId',1],['#companyName',2],['#saveCompany',3]]);
  await p.close();
  p=await h.open('companies.html','ADMIN');
  await p.click('#systemRows a'); await h.sleep(300);
  await h.shot(p,'SC-72-03',[['#systemName',1],['#systemDbms',2],['#saveSystem',3]]);
  await p.close();
});
