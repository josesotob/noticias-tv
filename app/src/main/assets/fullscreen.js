(function () {
  if (window.__ncFs) return;

  // Elegir el video mas grande de la pagina (el principal, no las miniaturas)
  var vids = document.querySelectorAll('video');
  var v = null;
  var best = -1;
  for (var i = 0; i < vids.length; i++) {
    var r = vids[i].getBoundingClientRect();
    var a = r.width * r.height;
    if (a >= best) {
      best = a;
      v = vids[i];
    }
  }

  var box = null;
  if (v && v.closest) {
    box = v.closest('.video-js') || v.closest('[class*="rudo-wrapper"]');
  }
  if (!box) {
    box = document.querySelector('.video-js') ||
          document.querySelector('[class*="rudo-wrapper"]') ||
          document.getElementById('afterPlayer');
  }
  if (!box && v) box = v.parentElement;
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
