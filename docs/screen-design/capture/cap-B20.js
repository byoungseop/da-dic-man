const {run}=require('./harness');
const blur=(p)=>p.evaluate(()=>document.activeElement&&document.activeElement.blur());
run(async (h)=>{
  let p=await h.open('search.html','USER');
  await p.type('#keyword','주문');
  await p.click('#searchForm button'); await h.sleep(200); await blur(p);
  await h.shot(p,'SC-20-01',[['#keyword',1],['#searchForm button',2],['[data-tab=word]',3],['#split section',4]]);
  await p.close();

  p=await h.open('search.html','USER');
  await p.click('#searchForm button'); await h.sleep(200); await blur(p);
  await h.shot(p,'SC-20-02',[['[data-tab=word]',1],['#split th',2,0],['#split th',3,3],['#split th',4,5],['#split tbody tr a',5],['#pageSize',6]]);
  await p.click('[data-tab=domain]'); await h.sleep(200);
  await h.shot(p,'SC-20-03',[['[data-tab=domain]',1],['#split th',2,0],['#split th',3,2],['#split th',4,4],['#split tbody tr a',5],['#pageSize',6]]);
  await p.click('[data-tab=term]'); await h.sleep(200);
  await h.shot(p,'SC-20-04',[['[data-tab=term]',1],['#split th',2,0],['#split th',3,2],['#split th',4,3],['#split tbody tr a',5],['#pageSize',6]]);
  await p.click('[data-tab=table]'); await h.sleep(200);
  await h.shot(p,'SC-20-05',[['[data-tab=table]',1],['#split th',2,0],['#split th',3,8],['#prevPage',4],['#pageSize',5]]);
  await p.close();

  p=await h.open('search.html','USER');
  await p.click('[data-tab=word]');
  await p.click('#split tbody tr a'); await h.sleep(200);
  await h.shot(p,'SC-20-06',[['#split tbody tr a',1],['#split h2',2,1],['[data-close-pane]',3,0]]);
  await p.click('#split section:nth-child(2) tbody tr a'); await h.sleep(200);
  await h.shot(p,'SC-20-07',[['#split h2',4,2],['[data-close-pane]',5,1]]);
  await p.close();

  p=await h.open('search.html','USER');
  await p.click('[data-tab=term]');
  await p.click('#split tbody tr a'); await h.sleep(200);
  await h.shot(p,'SC-20-08',[['#split tbody tr a',1],['#split h2',2,1],['#split section:nth-child(2) th',3,0],['[data-close-pane]',4,0]]);
});
