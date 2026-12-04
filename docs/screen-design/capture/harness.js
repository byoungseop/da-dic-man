// 화면설계서 v2.0 캡처 도구. 사용: const {run}=require('./harness'); run(async (h)=>{ await h.shot(...) })
const puppeteer = require('puppeteer-core');
const path = require('path');
const BASE = process.env.BASE || 'http://localhost:8080';
const OUT = path.join(__dirname, '..', 'images');
const MARK = `window.mark = (list, doc) => {
  const d = doc || document;
  d.querySelectorAll(".mk").forEach((e) => e.remove());
  list.forEach(([sel, n, i]) => {
    const el = d.querySelectorAll(sel)[i || 0];
    if (!el) { console.warn("mark: not found " + sel); return; }
    const r = el.getBoundingClientRect();
    const b = d.createElement("div");
    b.className = "mk";
    b.textContent = n;
    b.style.cssText = \`position:fixed;left:\${Math.max(2, r.left - 9)}px;top:\${Math.max(2, r.top - 9)}px;width:20px;height:20px;padding:0;border-radius:10px;background:#dc2626;color:#fff;font:bold 12px/20px sans-serif;text-align:center;z-index:2147483647\`;
    (el.closest("dialog") || d.body).append(b);
  });
};`;
async function run(fn) {
  const browser = await puppeteer.launch({ executablePath: process.env.CHROME || 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: 'new', args: ['--no-sandbox'] });
  try {
    const h = {
      // 새 페이지를 열고 롤·회사를 맞춘다. 반환: page
      async open(url, role = 'USER', opts = {}) {
        const page = await browser.newPage();
        await page.setViewport({ width: 1345, height: opts.height || 880 });
        page.on('dialog', (d) => d.accept());
        page.on('console', (m) => { if (/mark: not found/.test(m.text())) console.log('  !', m.text()); });
        await page.evaluateOnNewDocument((r) => { try { sessionStorage.setItem('mockRole', r); } catch (e) {} }, role);
        await page.goto(BASE + '/' + url, { waitUntil: 'networkidle0' });
        await page.evaluate(MARK);
        return page;
      },
      // marks: [[selector, 번호, 인덱스?]...], frame: iframe 선택자(팝업 문서에 표시)
      async shot(page, name, marks, opts = {}) {
        let target = page;
        if (opts.frame) {
          const handle = await page.$(opts.frame);
          const frame = await handle.contentFrame();
          await frame.evaluate(MARK);
          target = frame;
          await frame.evaluate((l) => window.mark(l, document), marks || []);
        } else {
          await page.evaluate((l) => window.mark(l), marks || []);
        }
        await page.mouse.move(1340, 875);
        await new Promise((r) => setTimeout(r, 150));
        const file = path.join(OUT, `${name}_v${process.env.VER || '2.0'}.jpg`);
        await page.screenshot({ path: file, type: 'jpeg', quality: 88 });
        console.log('saved', name);
      },
      sleep: (ms) => new Promise((r) => setTimeout(r, ms)),
      browser,
    };
    await fn(h);
  } finally { await browser.close(); }
}
module.exports = { run };
