const {run}=require('./harness');
const FR='#tableDialog iframe';
async function frameOf(h,p,sel,ready){
  for(let i=0;i<40;i++){
    const hd=await p.$(sel); const f=hd&&await hd.contentFrame();
    if(f){ try{ if(await f.$(ready)) { await h.sleep(300); return f; } }catch(e){} }
    await h.sleep(150);
  }
  throw new Error('frame not ready '+ready);
}
run(async (h)=>{
  // 01
  let p=await h.open('table-list.html','APPROVER',{height:880});
  await h.shot(p,'SC-40-01',[['main .card select',1],['#searchName',2],['#searchState',3],['#onlyNonStandard',4],['#search',5],['#check',6],['[data-popup="table-edit.html"]',7],['[data-open=uploadDialog]',8],['#tableRows a',9]]);
  await p.close();

  // 02~05
  p=await h.open('table-list.html','APPROVER',{height:880});
  await p.click('#tableRows a');
  let f=await frameOf(h,p,FR,'#edit');
  await h.shot(p,'SC-40-02',[['.card .form',1],['#check',2],['[data-open=historyDialog]',3],['#writeAdvice',4],['#remove',5],['#cancelEdit',6],['#edit',7]],{frame:FR});
  await f.click('[data-open=historyDialog]'); await h.sleep(300);
  await h.shot(p,'SC-40-05',[['#historyRows',1],['#historyDialog [data-close]',2]],{frame:FR});
  await f.click('#historyDialog [data-close]'); await h.sleep(200);
  for (const [col,txt] of [['주문번호','설명 보완'],['주문일자','기본값 확인']]){
    await f.click('#writeAdvice'); await h.sleep(200);
    await f.select('#adviceColumn',col);
    await f.type('#adviceText',txt);
    await f.click('#addAdvice'); await h.sleep(200);
  }
  await f.evaluate(()=>{const e=document.scrollingElement; e.scrollTop=e.scrollHeight;});
  await h.shot(p,'SC-40-03',[['#writeAdvice',1],['#adviceRows tr:nth-child(2) .badge',2],['#adviceRows tr:nth-child(2) button',3],['#saveAdvices',4]],{frame:FR});
  await f.click('#writeAdvice'); await h.sleep(200);
  await f.select('#adviceColumn','주문번호');
  await f.type('#adviceText','설명 보완');
  await h.shot(p,'SC-40-04',[['#adviceKind',1],['#adviceColumn',2],['#adviceText',3],['#addAdvice',4]],{frame:FR});
  await p.close();

  // 06
  p=await h.open('table-list.html','APPROVER',{height:880});
  await p.click('#tableRows a');
  f=await frameOf(h,p,FR,'#edit');
  await f.click('#edit');
  await h.sleep(500);
  f=await frameOf(h,p,FR,'#addColumn');
  await h.shot(p,'SC-40-06',[['#system',1],['#tableDef',2],['#addColumn',3],['#check',4],['[data-open=requestDialog]',5],['#columns tr:nth-child(1) button',6],['#columns tr:nth-child(1) td:last-child button',7],['#draft',8],['#register',9]],{frame:FR});
  await p.close();

  // 07
  p=await h.open('table-list.html','APPROVER',{height:880});
  await p.click('[data-popup="table-edit.html"]');
  f=await frameOf(h,p,FR,'#addColumn');
  const inputs=await f.$$('#columns tr:nth-child(1) input');
  await inputs[0].type('주문');
  const btns=await f.$$('#columns tr:nth-child(1) button');
  await btns[0].click(); await h.sleep(300);
  await h.shot(p,'SC-40-07',[['#keyword',1],['#searchRows',2],['#searchRows button',3],['#searchDialog footer button',4]],{frame:FR});
  await p.close();

  // 08
  p=await h.open('table-list.html','APPROVER',{height:880});
  await p.click('[data-popup="table-edit.html"]');
  f=await frameOf(h,p,FR,'#addColumn');
  await (await f.$$('#columns tr:nth-child(1) button'))[1].click(); await h.sleep(300);
  await h.shot(p,'SC-40-08',[['#domainKeyword',1],['#domainRows',2],['#domainRows button',3]],{frame:FR});
  await p.close();

  // 09 USER
  p=await h.open('table-list.html','USER',{height:880});
  await p.click('[data-popup="table-edit.html"]');
  f=await frameOf(h,p,FR,'#addColumn');
  await f.click('[data-open=requestDialog]'); await h.sleep(300);
  await f.type('#reqName','반품 사유 코드'); await h.sleep(200);
  await f.select('#domainSelect','결재상태코드'); await h.sleep(200);
  await h.shot(p,'SC-40-09',[['#reqName',1],['#reqEng',2],['#reqDef',3],['#domainSelect',4],['#withDomain',5],['#reqReason',6],['#reqSubmit',7]],{frame:FR});
  await p.close();

  // 10
  p=await h.open('table-list.html','APPROVER',{height:880});
  await p.click('[data-open=uploadDialog]'); await h.sleep(300);
  await p.click('#checkUpload'); await h.sleep(400);
  await h.shot(p,'SC-40-10',[['#uploadSystem',1],['#uploadRows tr:first-child td:nth-child(2)',2],['#uploadRows tr:first-child td:nth-child(5)',3],['#uploadResult th:nth-child(13)',4],['#saveDraftUpload',5],['#saveUpload',6]]);
  await p.close();

  // SC-47
  p=await h.open('drafts.html','APPROVER',{height:880});
  await h.shot(p,'SC-47-01',[['#searchWorker',1],['#onlyOld',2],['#search',3],['#draftRows a',4],['#draftRows button',5],['#draftRows button.danger',6],['#draftRows tr:nth-child(3) button.danger',7]]);
  await p.click('#draftRows button'); await h.sleep(300);
  await h.shot(p,'SC-47-02',[['#oldWorker',1],['#newWorker',2],['#workerReason',3],['#saveWorker',4]]);
  await p.close();
  p=await h.open('drafts.html','APPROVER',{height:880});
  const links=await p.$$('#draftRows a');
  for(const l of links){ if((await l.evaluate(e=>e.textContent))==='배송'){ await l.click(); break; } }
  f=await frameOf(h,p,FR,'#writeAdvice');
  await h.shot(p,'SC-47-03',[['#message',1],['#columnRows',2],['#writeAdvice',3]],{frame:FR});
  await p.close();

  // SC-50
  p=await h.open('advice.html','ADMIN',{height:880});
  await h.shot(p,'SC-50-01',[['#searchTable',1],['#searchState',2],['#search',3],['#write',4],['#adviceRows a',5],['#adviceRows .badge',6]]);
  await p.close();
  p=await h.open('advice.html','APPROVER',{height:880});
  await p.click('#adviceRows a'); await h.sleep(300);
  await h.shot(p,'SC-50-02',[['#info',1],['#start',2],['#done',3]]);
  await p.close();
  p=await h.open('advice.html','APPROVER',{height:880});
  await p.click('#write'); await h.sleep(300);
  await h.shot(p,'SC-50-03',[['#writeDialog select',1,0],['#writeTable',2],['#writeKind',3],['#writeColumn',4],['#writeText',5],['#saveAdvice',6]]);
  await p.close();
});
