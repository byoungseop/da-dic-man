(() => {
  const image = document.getElementById('captchaImage');
  const reload = document.getElementById('captchaReload');
  const notice = document.getElementById('captchaNotice');

  const refresh = () => {
    notice.hidden = true;
    image.src = '/api/captcha?t=' + Date.now();
  };

  image.addEventListener('error', () => {
    notice.hidden = false;
  });
  reload.addEventListener('click', refresh);
})();
