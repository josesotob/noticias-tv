(function () {
  var clicked = false;
  function un(d) {
    try {
      var m = d.querySelectorAll('video,audio');
      for (var i = 0; i < m.length; i++) {
        try {
          m[i].muted = false;
          if (m[i].volume === 0) m[i].volume = 1;
        } catch (e) {}
      }
      if (!clicked) {
        var all = d.querySelectorAll('button,div,span,a');
        for (var k = 0; k < all.length; k++) {
          var el = all[k];
          var t = (el.innerText || '') + ' ' + (el.getAttribute('aria-label') || '') + ' ' + (el.getAttribute('title') || '');
          if (t.length < 60 && /activar\s+(el\s+)?(sonido|audio)|unmute|toca para activar/i.test(t)) {
            el.click();
            clicked = true;
            break;
          }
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
