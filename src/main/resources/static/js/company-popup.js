const field = (id) => document.getElementById(id);

field('companyDialogOk')?.addEventListener('click', () => field('companyDialog').close('ok'));
field('companyDialogCancel')?.addEventListener('click', () => field('companyDialog').close());

export const companyPopup = ({ title, message, okLabel = '확인', cancellable = false }) => new Promise((resolve) => {
  const dialog = field('companyDialog');
  field('companyDialogTitle').textContent = title;
  field('companyDialogMessage').textContent = message;
  field('companyDialogOk').textContent = okLabel;
  field('companyDialogCancel').hidden = !cancellable;
  // ESC나 닫기 아이콘은 returnValue를 바꾸지 않으므로, 열기 전에 비워 취소로 본다
  dialog.returnValue = '';
  dialog.addEventListener('close', () => resolve(dialog.returnValue === 'ok'), { once: true });
  dialog.showModal();
});
