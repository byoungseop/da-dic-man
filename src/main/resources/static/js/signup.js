import { api, fillSelect, hide, messageOf, oneMonthLaterIso, show, todayIso } from './lib/ui.js';

const form = document.getElementById('signupForm');
const message = document.getElementById('signupMessage');
const image = document.getElementById('captchaImage');
const captcha = document.getElementById('captcha');
const field = (id) => document.getElementById(id);

const refreshCaptcha = () => {
  image.src = `/api/captcha?t=${Date.now()}`;
  captcha.value = '';
};

captcha.addEventListener('input', () => {
  captcha.value = captcha.value.replace(/[^A-Za-z0-9]/g, '').toUpperCase();
});
field('captchaReload').addEventListener('click', refreshCaptcha);

form.addEventListener('submit', async (event) => {
  event.preventDefault();
  hide(message);
  const result = await api('POST', '/api/signup', {
    userId: field('userId').value,
    userNm: field('userNm').value,
    password: field('password').value,
    passwordConfirm: field('passwordConfirm').value,
    coId: field('coId').value,
    roleCd: field('roleCd').value,
    beginDt: field('beginDt').value,
    endDt: field('endDt').value,
    captcha: captcha.value,
  });
  field('password').value = '';
  field('passwordConfirm').value = '';
  if (!result.ok) {
    show(message, messageOf(result, '가입을 요청하지 못했습니다.'));
    refreshCaptcha();
    return;
  }
  form.replaceChildren();
  const done = document.createElement('p');
  done.className = 'login-sub';
  done.textContent = messageOf(result, '가입을 요청했습니다.');
  const back = document.createElement('a');
  back.href = '/login';
  back.textContent = '로그인 화면으로';
  form.append(done, back);
});

field('beginDt').value = todayIso();
field('endDt').value = oneMonthLaterIso();
const companies = await api('GET', '/api/signup/companies');
fillSelect(field('coId'), companies.ok ? companies.data : [], (c) => c.coId, (c) => c.coNm);
