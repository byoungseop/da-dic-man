(() => {
  const image = document.getElementById('captchaImage');
  const reload = document.getElementById('captchaReload');
  const notice = document.getElementById('captchaNotice');
  const userId = document.getElementById('userId');
  const password = document.getElementById('password');
  const captcha = document.getElementById('captcha');

  const refresh = () => {
    notice.hidden = true;
    image.src = '/api/captcha?t=' + Date.now();
  };

  image.addEventListener('error', () => {
    notice.hidden = false;
  });
  reload.addEventListener('click', refresh);

  // 캡차는 영문 대문자와 숫자만 입력된다
  captcha.addEventListener('input', () => {
    captcha.value = captcha.value.replace(/[^A-Za-z0-9]/g, '').toUpperCase();
  });

  // 브라우저가 저장된 계정을 자동으로 채우지 않게 한다. 로그인에 실패해 서버가 돌려준 아이디만 남긴다
  const clearAutofill = () => {
    if (!userId.dataset.initial) {
      userId.value = '';
    }
    password.value = '';
  };
  clearAutofill();
  window.setTimeout(clearAutofill, 150);
  window.setTimeout(clearAutofill, 600);
  window.addEventListener('pageshow', clearAutofill);
})();
