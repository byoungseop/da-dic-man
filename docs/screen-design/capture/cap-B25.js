const {run}=require('./harness');
const blur=(p)=>p.evaluate(()=>document.activeElement&&document.activeElement.blur());
run(async (h)=>{
  let p=await h.open('term.html','APPROVER');
  await h.shot(p,'SC-25-01',[['#searchName',1],['#searchDomain',2],['#searchState',3],['#search',4],['#newTerm',5],['#termRows a',6],['#termRows button',7]]);
  await p.close();

  p=await h.open('term.html','USER');
  await p.click('#newTerm');
  await p.type('#wordInput','반품 일자');
  await p.select('#domainSelect','일자_dt');
  await h.sleep(200); await blur(p);
  await h.shot(p,'SC-25-02',[['#wordInput',1],['#termName',2],['#termWords',3],['#termEng',4],['#termDef',5],['#domainSelect',6],['#domainFormat',7],['#withDomain',8],['#requestReason',9],['#saveTerm',10]]);
  await p.close();

  p=await h.open('term.html','APPROVER');
  await p.click('#newTerm');
  await p.type('#wordInput','반품 사유 코드');
  await p.click('#withDomain');
  await h.sleep(200);
  await p.select('#domainGroup','코드');
  await h.sleep(100);
  await p.select('#dataType','VARCHAR');
  await p.type('#length','2');
  await h.sleep(200);
  await p.click('#addCode');
  await h.sleep(200);
  const ins=await p.$$('#codeRows input');
  console.log('code inputs',ins.length);
  await ins[0].type('01'); await ins[1].type('불량');
  await p.evaluate(()=>{const d=document.querySelector('#termDialog'); d.scrollTop=d.scrollHeight; const dv=d.querySelector('div'); if(dv) dv.scrollTop=dv.scrollHeight;});
  await h.sleep(200); await blur(p);
  await h.shot(p,'SC-25-03',[['#withDomain',1],['#domainGroup',2],['#dataType',3],['#storeFormat',4],['#domainForm input[name=codeType]',5],['#codeRows input',6],['#addCode',7],['#saveTerm',8]]);
  await p.close();

  p=await h.open('term.html','APPROVER');
  const links=await p.$$('#termRows a');
  for(const l of links){ const t=await l.evaluate(e=>e.textContent); if(t==='주문번호'){await l.click();break;} }
  await h.sleep(200);
  await p.click('#checkTerm'); await h.sleep(200); await blur(p);
  await h.shot(p,'SC-25-04',[['#inUse',1],['#checkTerm',2],['#checkResult',3],['#termDef',4],['#domainSelect',5],['#retireTerm',6],['#saveTerm',7]]);
  await p.close();

  p=await h.open('term.html','APPROVER');
  await p.click('#termRows button'); await h.sleep(200);
  await h.shot(p,'SC-25-05',[['#usageDialog h2',1],['#usageDialog table',2],['#usageDialog [data-close]',3]]);
  await p.close();

  p=await h.open('term.html','APPROVER');
  await p.click('[data-open=uploadDialog]'); await p.click('#checkUpload'); await h.sleep(200); await blur(p);
  await h.shot(p,'SC-25-06',[['#uploadDialog th',1,1],['#uploadDialog th',2,2],['#uploadDialog th',3,4],['#uploadDialog th',4,5],['#uploadDialog th',5,6]]);
});
