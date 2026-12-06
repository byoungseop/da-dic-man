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

  // 브라우저가 저장된 계정을 자동으로 채우지 않게 한다. 로그인에 실패해 서버가 돌려준 아이디만 남긴다
  const clearAutofill = () => {
    if (!userId.dataset.initial) {
      userId.value = '';
    }
    password.value = '';
  };
  const focusStart = () => (userId.value ? password : userId).focus();
  clearAutofill();
  focusStart();
  window.setTimeout(clearAutofill, 150);
  window.setTimeout(() => {
    clearAutofill();
    if (document.activeElement === document.body) {
      focusStart();
    }
  }, 600);
  window.addEventListener('pageshow', () => {
    clearAutofill();
    focusStart();
  });
})();
