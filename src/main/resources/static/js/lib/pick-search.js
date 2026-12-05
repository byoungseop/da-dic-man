import { api, el, messageOf } from './ui.js';

export const pickRows = (body, items, size, cells, choose) => {
  body.replaceChildren(
    ...items.map((item) =>
      el('tr', {}, ...cells(item).map((text) => el('td', { text })),
        el('td', {}, el('button', { type: 'button', text: '선택', onclick: () => choose(item) })))),
  );
  if (items.length === 0) {
    body.replaceChildren(el('tr', {}, el('td', { colspan: String(size), text: '검색 결과가 없습니다.' })));
  }
};

export const findUsable = async (company, kind, keyword) => {
  const params = new URLSearchParams({ usable: 'true', keyword });
  const result = await api('GET', `${company}/${kind}?${params}`);
  if (!result.ok) {
    window.alert(messageOf(result, '검색하지 못했습니다.'));
    return null;
  }
  return result.data;
};

export const searchOnInput = (company, kind, input, render) => {
  let count = 0;
  input.addEventListener('input', async () => {
    count += 1;
    const request = count;
    const items = await findUsable(company, kind, input.value.trim());
    // 늦게 온 이전 검색 결과가 최신 결과를 덮지 않게 한다
    if (items && request === count) {
      render(items);
    }
  });
};
