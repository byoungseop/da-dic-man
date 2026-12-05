import { el } from './ui.js';

export const menuButton = (root, { label, items }) => {
  const toggle = el('button', { type: 'button', 'aria-haspopup': 'true', 'aria-expanded': 'false', text: `${label} ▾` });
  const list = el('ul');
  list.hidden = true;

  const setOpen = (open) => {
    list.hidden = !open;
    toggle.setAttribute('aria-expanded', String(open));
  };

  list.append(...items.map(({ name, onSelect }) =>
    el('li', {}, el('button', { type: 'button', text: name, onclick: () => {
      setOpen(false);
      onSelect();
    } }))));
  root.classList.add('menu-button');
  root.replaceChildren(toggle, list);

  toggle.addEventListener('click', () => setOpen(list.hidden));
  root.addEventListener('keydown', (event) => {
    if (event.key === 'Escape' && !list.hidden) {
      event.preventDefault();
      setOpen(false);
      toggle.focus();
    }
  });
  root.addEventListener('focusout', (event) => {
    if (event.relatedTarget && !root.contains(event.relatedTarget)) {
      setOpen(false);
    }
  });
  document.addEventListener('click', (event) => {
    if (!root.contains(event.target)) {
      setOpen(false);
    }
  });
};
