import { el } from './ui.js';

export const createPager = (host, reload) => {
  let page = 1;
  let last = 1;
  const size = el('select', {}, ...[20, 50, 100, 200, 500].map((count) => el('option', { text: String(count) })));
  const move = (to) => {
    page = to;
    reload();
  };
  const prev = el('button', { type: 'button', text: '이전', onclick: () => move(Math.max(1, page - 1)) });
  const pageNo = el('span');
  const next = el('button', { type: 'button', text: '다음', onclick: () => move(Math.min(last, page + 1)) });
  size.addEventListener('change', () => move(1));
  host.classList.add('row', 'pager');
  host.replaceChildren(el('label', {}, size, '건씩'), prev, pageNo, next);

  return {
    params: () => ({ page: String(page), size: size.value }),
    reset: () => {
      page = 1;
    },
    // false: 보던 쪽이 없어져 마지막 쪽으로 옮겼으니 다시 조회해야 한다
    show: (data) => {
      last = Math.max(1, Math.ceil(data.total / data.size));
      if (page > last) {
        page = last;
        return false;
      }
      pageNo.textContent = `${data.page} / ${last}`;
      prev.disabled = data.page <= 1;
      next.disabled = data.page >= last;
      return true;
    },
  };
};
