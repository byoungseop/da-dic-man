(() => {
  const image = document.getElementById('captchaImage');
  const reload = document.getElementById('captchaReload');
  const notice = document.getElementById('captchaNotice');
  const userId = document.getElementById('userId');
  const password = document.getElementById('password');

  const refresh = () => {
    notice.hidden = true;
    image.src = '/api/captcha?t=' + Date.now();
  };

  image.addEventListener('error', () => {
    notice.hidden = false;
  });
  reload.addEventListener('click', refresh);
  document.getElementById('loginForm').addEventListener('submit', () => {
    sessionStorage.setItem('dadic.coNotice', '1');
  });

  const focusStart = () => (userId.value ? password : userId).focus();
  focusStart();
  // 뒤로 가기로 되살아난 화면에는 입력했던 비밀번호를 남기지 않는다
  window.addEventListener('pageshow', (event) => {
    if (event.persisted) {
      password.value = '';
      focusStart();
    }
  });
})();
