import { el } from './ui.js';

export const comboBox = (root, { placeholder = '선택', onChange = () => {} } = {}) => {
  const input = el('input', {
    id: `${root.id}Input`,
    type: 'text',
    role: 'combobox',
    autocomplete: 'off',
    placeholder,
    'aria-expanded': 'false',
    'aria-controls': `${root.id}List`,
    'aria-autocomplete': 'list',
  });
  const toggle = el('button', { type: 'button', tabindex: '-1', 'aria-label': '목록 열기', text: '▼' });
  const list = el('ul', { id: `${root.id}List`, role: 'listbox' });
  list.hidden = true;
  root.classList.add('combobox');
  root.replaceChildren(input, toggle, list);

  let items = [];
  let shown = [];
  let value = '';
  let active = -1;
  let suggested = '';

  const selected = () => items.find((item) => item.value === value);

  const showSelected = () => {
    input.value = selected() ? selected().label : '';
  };

  const close = () => {
    list.hidden = true;
    input.setAttribute('aria-expanded', 'false');
    input.removeAttribute('aria-activedescendant');
    window.removeEventListener('resize', cancel);
    document.removeEventListener('scroll', follow, true);
  };

  const cancel = () => {
    close();
    showSelected();
  };

  // 팝업 안에서 잘리지 않도록 화면 좌표로 띄운다
  const place = () => {
    const box = input.getBoundingClientRect();
    const below = window.innerHeight - box.bottom;
    const upward = below < Math.min(list.scrollHeight, 200) && box.top > below;
    list.style.left = `${box.left}px`;
    list.style.minWidth = `${toggle.getBoundingClientRect().right - box.left}px`;
    list.style.maxHeight = `${Math.min(240, (upward ? box.top : below) - 4)}px`;
    list.style.top = upward ? 'auto' : `${box.bottom}px`;
    list.style.bottom = upward ? `${window.innerHeight - box.top}px` : 'auto';
  };

  const follow = (event) => {
    if (event.target !== list) {
      place();
    }
  };

  const highlight = (index) => {
    active = index;
    [...list.children].forEach((node, i) => node.classList.toggle('active', i === active));
    if (shown[active]) {
      input.setAttribute('aria-activedescendant', list.children[active].id);
      list.children[active].scrollIntoView({ block: 'nearest' });
    } else {
      input.removeAttribute('aria-activedescendant');
    }
  };

  const pick = (item) => {
    const changed = item.value !== value;
    value = item.value;
    cancel();
    if (changed) {
      onChange(value);
    }
  };

  const open = (keyword) => {
    const key = keyword.trim().toLowerCase();
    shown = items.filter((item) => !key || `${item.label}\n${item.sub || ''}`.toLowerCase().includes(key));
    list.replaceChildren(
      ...shown.map((item, index) =>
        el('li', {
          id: `${root.id}Option${index}`,
          role: 'option',
          'aria-selected': String(item.value === value),
          onclick: () => pick(item),
        }, el('span', { text: item.label }), el('span', { class: 'hint', text: item.sub || '' })),
      ),
    );
    if (shown.length === 0) {
      list.replaceChildren(el('li', { class: 'none', text: '맞는 항목이 없습니다.' }));
    }
    list.hidden = false;
    input.setAttribute('aria-expanded', 'true');
    // 다시 그려 버려지는 콤보박스가 남지 않게 전역 리스너는 열려 있는 동안만 둔다
    window.addEventListener('resize', cancel);
    document.addEventListener('scroll', follow, true);
    place();
    const current = shown.findIndex((item) => item.value === value);
    highlight(key || current < 0 ? 0 : current);
  };

  const openAll = () => {
    if (!input.disabled && list.hidden) {
      // 고른 값이 없으면 제안어로 먼저 거르고, 맞는 항목이 없으면 전체를 보여 준다
      const key = suggested.trim().toLowerCase();
      const hit = !value && key && items.some((item) => `${item.label}\n${item.sub || ''}`.toLowerCase().includes(key));
      if (hit) {
        input.value = suggested;
      }
      open(hit ? suggested : '');
      input.select();
    }
  };

  input.addEventListener('click', openAll);
  toggle.addEventListener('mousedown', (event) => event.preventDefault());
  toggle.addEventListener('click', () => {
    if (list.hidden) {
      input.focus();
      openAll();
    } else {
      cancel();
    }
  });
  input.addEventListener('input', () => open(input.value));
  input.addEventListener('blur', cancel);
  input.addEventListener('keydown', (event) => {
    if (event.isComposing) {
      return;
    }
    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault();
      if (list.hidden) {
        openAll();
        return;
      }
      const step = event.key === 'ArrowDown' ? 1 : -1;
      highlight(Math.max(0, Math.min(shown.length - 1, active + step)));
    } else if (event.key === 'Enter') {
      event.preventDefault();
      if (!list.hidden && shown[active]) {
        pick(shown[active]);
      }
    } else if (event.key === 'Escape' && !list.hidden) {
      // 목록만 닫고 바깥 팝업은 닫히지 않게 한다
      event.preventDefault();
      event.stopPropagation();
      cancel();
    }
  });
  list.addEventListener('mousedown', (event) => event.preventDefault());

  return {
    suggest(keyword) {
      suggested = keyword || '';
    },
    setItems(next) {
      items = next.map((item) => ({ ...item, value: String(item.value) }));
      close();
      showSelected();
    },
    get value() {
      return value;
    },
    set value(next) {
      value = String(next);
      close();
      showSelected();
    },
    set disabled(flag) {
      input.disabled = flag;
      toggle.disabled = flag;
      if (flag) {
        cancel();
      }
    },
  };
};
