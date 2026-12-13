(function () {
  if (window.__ncFs) return;
  var v = document.querySelector('video');
  if (!v) return;
  var box = null;
  if (v.closest) {
    box = v.closest('.video-js') || v.closest('[class*="rudo-wrapper"]');
  }
  if (!box) box = v.parentElement;
  if (!box) return;
  window.__ncFs = true;

  var st = document.createElement('style');
  st.textContent =
    'html,body{overflow:hidden!important;background:#000!important}' +
    'body *{visibility:hidden!important}' +
    '.nc-keep,.nc-keep *{visibility:visible!important}' +
    '.nc-clear{transform:none!important;filter:none!important;overflow:visible!important;contain:none!important}' +
    '.nc-keep{position:fixed!important;left:0!important;top:0!important;width:100vw!important;height:100vh!important;' +
    'max-width:none!important;max-height:none!important;margin:0!important;padding:0!important;' +
    'z-index:2147483647!important;background:#000!important;transform:none!important}' +
    '.nc-keep video{width:100%!important;height:100%!important;object-fit:contain!important}';
  document.head.appendChild(st);

  box.classList.add('nc-keep');
  var p = box.parentElement;
  while (p && p !== document.documentElement) {
    p.classList.add('nc-clear');
    p = p.parentElement;
  }
})();
