(function () {
  var unmuted = false;
  var skipped = false;
  var reUnmute = /activar\s+(el\s+)?(sonido|audio)|unmute|toca para activar/i;
  var reSkip = /(omitir|saltar)\s+(el\s+)?(anuncio|publicidad|aviso)|skip\s+ad/i;

  function textOf(el) {
    return (el.innerText || '') + ' ' + (el.getAttribute('aria-label') || '') + ' ' + (el.getAttribute('title') || '');
  }

  // true si algun hijo directo tambien coincide: asi se elige siempre el elemento mas interno
  function childMatches(el, re) {
    var c = el.children;
    for (var i = 0; i < c.length; i++) {
      var t = textOf(c[i]);
      if (t.length < 60 && re.test(t)) return true;
    }
    return false;
  }

  function visible(el) {
    return !!(el.offsetWidth || el.offsetHeight || (el.getClientRects && el.getClientRects().length));
  }

  function un(d) {
    try {
      var m = d.querySelectorAll('video,audio');
      var anyPaused = false;
      for (var i = 0; i < m.length; i++) {
        try {
          m[i].muted = false;
          if (m[i].volume === 0) m[i].volume = 1;
          if (m[i].paused) {
            anyPaused = true;
            var pr = m[i].play();
            if (pr && pr.catch) pr.catch(function () {});
          }
        } catch (e) {}
      }
      // Si el reproductor sigue esperando "Play", apretar su boton grande
      if (anyPaused) {
        var bp = d.querySelectorAll('.vjs-big-play-button,[class*="big-play"]');
        for (var b = 0; b < bp.length; b++) {
          if (visible(bp[b])) {
            bp[b].click();
            break;
          }
        }
      }
      var all = d.querySelectorAll('button,div,span,a,i,svg');
      for (var k = 0; k < all.length; k++) {
        if (unmuted && skipped) break;
        var el = all[k];
        var t = textOf(el);
        if (t.length >= 60) continue;
        if (!unmuted && reUnmute.test(t) && !childMatches(el, reUnmute)) {
          el.click();
          unmuted = true;
        } else if (!skipped && reSkip.test(t) && !childMatches(el, reSkip)) {
          el.click();
          skipped = true;
        }
      }
      var f = d.querySelectorAll('iframe');
      for (var j = 0; j < f.length; j++) {
        try {
          if (f[j].contentDocument) un(f[j].contentDocument);
        } catch (e) {}
      }
    } catch (e) {}
  }
  un(document);
})();
