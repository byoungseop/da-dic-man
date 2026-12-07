import { download, hide, show, wireDialogs } from './lib/ui.js';

const field = (id) => document.getElementById(id);
const dialog = field('excelDownloadDialog');
let target = '';

wireDialogs(dialog);

field('downloadConfirm').addEventListener('click', () => {
  const purpose = field('downloadPurpose').value.trim();
  if (!purpose) {
    show(field('downloadMessage'), '다운로드 목적을 입력하세요.');
    return;
  }
  dialog.close();
  download(target, purpose);
});

export const excelDownloadPopup = ({ label, count, url }) => {
  target = url;
  field('downloadQuestion').textContent = `${label} ${count} 건 다운로드 하는 목적`;
  field('downloadPurpose').value = '';
  hide(field('downloadMessage'));
  dialog.showModal();
  field('downloadPurpose').focus();
};
