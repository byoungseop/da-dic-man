import { el } from './ui.js';

export const columnRow = (item) => {
  const mark = item.deleteYn === 'Y'
    ? el('span', { class: 'badge bad', text: '삭제 예정' })
    : el('span', {
      class: item.standard ? 'badge ok' : item.nonStandard ? 'badge warn' : '',
      text: item.standard ? '표준' : item.nonStandard || '',
    });
  const texts = [item.columnNm, item.columnEngNm, item.domainNm, item.dataType,
    item.pkYn === 'Y' ? 'Y' : '', item.nnYn === 'Y' ? 'Y' : '', item.defaultValue, item.description];
  return el('tr', {}, ...texts.map((text) => el('td', { text: text || '' })), el('td', {}, mark));
};
