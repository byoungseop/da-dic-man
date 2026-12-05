import { findUsable, pickRows, searchOnInput } from './lib/pick-search.js';

const field = (id) => document.getElementById(id);

export const termSearch = (company, onRequest) => {
  const dialog = field('termSearchDialog');
  let chosen = null;

  const showTerms = (items) => {
    pickRows(field('termResults'), items, 5, (term) => [term.termNm, term.termEngNm, term.domainNm, term.format], (term) => {
      chosen(term);
      dialog.close();
    });
  };

  searchOnInput(company, 'terms', field('termKeyword'), showTerms);
  field('requestFromSearch').addEventListener('click', () => onRequest(field('termKeyword').value.trim()));

  return {
    async find(keyword, choose) {
      chosen = choose;
      const items = await findUsable(company, 'terms', keyword);
      if (!items) {
        return;
      }
      if (keyword && items.length === 1) {
        choose(items[0]);
        return;
      }
      field('termKeyword').value = keyword;
      showTerms(items);
      dialog.showModal();
    },
  };
};
