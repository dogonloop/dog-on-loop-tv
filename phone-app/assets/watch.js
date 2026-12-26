// Runs in every page and frame before the page's own code. It only reports addresses of videos to the app.
(function () {
  if (window.__dogwatch || !window.dog) return; try { Object.defineProperty(window, '__dogwatch', {value: 1}); } catch (e) { return; }
  var seen = {}, n = 0, dog = window.dog;
  function say(u, k) { try { if (!u || n > 400) return; u = String(u); if (/^(blob|data|about):/i.test(u)) return; u = new URL(u, document.baseURI).href; if (seen[k + u]) return; seen[k + u] = 1; n++; dog.postMessage(JSON.stringify({u: u, k: k})); } catch (e) { } }
  function look(u, t) { if (/^\uFEFF?\s*#EXTM3U/.test(t)) say(u, 'hls'); else if (/<MPD[\s>]/.test(t)) say(u, 'dash'); }
  function text(b) { var s = ''; for (var i = 0; i < b.length && i < 500; i++) s += String.fromCharCode(b[i]); return s; }
  var f = window.fetch; if (f) window.fetch = function () {
    var p = f.apply(this, arguments);
    p.then(function (r) { try { var c = (r.headers.get('content-type') || '').toLowerCase(); if (/mpegurl/.test(c)) say(r.url, 'hls'); else if (/dash\+xml/.test(c)) say(r.url, 'dash'); else if (r.ok && r.body && !/image|font|html|css|javascript|json|video\/|audio\//.test(c)) { var d = r.clone().body.getReader(); d.read().then(function (x) { if (x.value) look(r.url, text(x.value)); d.cancel(); }, function () { }); } } catch (e) { } }, function () { });
    return p;
  };
  var X = window.XMLHttpRequest && XMLHttpRequest.prototype; if (X) { var o = X.open; X.open = function () { try { this.addEventListener('load', function () { try { var t = this.responseType, u = this.responseURL; if (t === '' || t === 'text') look(u, this.responseText.slice(0, 500)); else if (t === 'arraybuffer' && this.response) look(u, text(new Uint8Array(this.response, 0, Math.min(500, this.response.byteLength)))); } catch (e) { } }); } catch (e) { } return o.apply(this, arguments); }; }
  var last = 0, told = 0; function el(e) { var v = e.target; if (!v || !/^(VIDEO|AUDIO)$/.test(v.tagName)) return; if (v.currentSrc && v.tagName === 'VIDEO') say(v.currentSrc, 'el'); if (v.tagName === 'VIDEO' && !told && (e.type === 'play' || e.type === 'timeupdate') && !v.paused && (v.duration > 45 || v.duration === Infinity)) { told = 1; dog.postMessage('{"k":"runs"}'); } if (e.type === 'timeupdate' && v.tagName === 'VIDEO' && Date.now() - last > 2500 && v.duration > 60) { last = Date.now(); dog.postMessage(JSON.stringify({k: 'at', at: Math.floor(v.currentTime * 1000), len: isFinite(v.duration) ? Math.floor(v.duration * 1000) : 0})); } }
  ['loadstart', 'loadedmetadata', 'play', 'timeupdate'].forEach(function (k) { document.addEventListener(k, el, true); });
  // ---- no pop-ups, and no invisible layers that open adverts
  function site(h) { var a = String(h).split('.'), n = a.length; return n < 3 ? h : a.slice(a[n - 1].length === 2 && a[n - 2].length <= 3 ? -3 : -2).join('.'); }
  var good = /(^|\.)(accounts\.google\.com|facebook\.com|appleid\.apple\.com|discord\.com|twitter\.com|x\.com|github\.com)$/, here = site(location.hostname), nothing = function () { };
  function gone() { dog.postMessage('{"k":"pop"}'); var w = {closed: false, close: nothing, focus: nothing, blur: nothing, postMessage: nothing, moveTo: nothing, resizeTo: nothing, addEventListener: nothing, opener: null, name: '', location: {href: '', assign: nothing, replace: nothing}, document: {write: nothing, writeln: nothing, open: nothing, close: nothing, body: null, createElement: function (t) { return document.createElement(t); }}}; w.window = w; return w; }
  var open0 = window.open; function open1(u) { try { var a = u ? new URL(u, document.baseURI) : null; if (a && /^https?:$/.test(a.protocol) && (site(a.hostname) === here || good.test(a.hostname))) return open0.apply(window, arguments); } catch (e) { } return gone(); }
  try { Object.defineProperty(window, 'open', {value: open1, writable: false, configurable: false}); } catch (e) { window.open = open1; }
  window.addEventListener('click', function (e) {
    try {
      var t = e.target, a = t && t.closest ? t.closest('a') : null, r = t.getBoundingClientRect(), big = r.width * r.height > innerWidth * innerHeight * .45, c = getComputedStyle(t), clear = !t.innerText && !t.querySelector('img,video,iframe,canvas,svg') && !/^(VIDEO|IFRAME|CANVAS|BODY|HTML)$/.test(t.tagName) && (+c.opacity < .1 || c.backgroundImage === 'none' && /rgba\(\d+, \d+, \d+, 0(\.0\d*)?\)|transparent/.test(c.backgroundColor));
      if (a && a.href && /^https?:/.test(a.href) && site(a.hostname) !== here && big && clear || !a && big && clear && /fixed|absolute/.test(c.position) && +c.zIndex > 9999) { e.preventDefault(); e.stopImmediatePropagation(); (a || t).remove(); dog.postMessage('{"k":"pop"}'); }
    } catch (x) { }
  }, true);
  // presses the player like a finger would, for a phone that is locked
  function press() { var b = null, a = 0; document.querySelectorAll(window === top ? 'video,[class*=player],[id*=player]' : 'video,body').forEach(function (e) { var r = e.getBoundingClientRect(), s = r.width * r.height * (e.tagName === 'VIDEO' ? 3 : 1); if (r.width > innerWidth * .4 && r.height > 80 && s > a) { a = s; b = e; } }); if (!b) return; var r = b.getBoundingClientRect(), t = document.elementFromPoint(Math.min(innerWidth - 2, Math.max(1, r.left + r.width / 2)), Math.min(innerHeight - 2, Math.max(1, r.top + r.height / 2))) || b; if (t.tagName !== 'IFRAME' && !(t.closest && t.closest('a[href^=http]'))) t.click(); var v = document.querySelector('video'); if (v && v.paused) { v.muted = true; var p = v.play(); if (p && p.catch) p.catch(function () { }); } }
  dog.onmessage = function (e) { if (e.data === 'press') { press(); return; } if (e.data === 'scan') { seen = {}; document.querySelectorAll('video').forEach(function (v) { if (v.currentSrc) say(v.currentSrc, 'el'); }); try { performance.getEntriesByType('resource').forEach(function (r) { if (/\.(m3u8|mpd|mp4|webm|m4v)([?#&/;]|$)|format=m3u8|\.ism\/manifest/i.test(r.name)) say(r.name, 'seen'); }); } catch (x) { } return; } if (e.data === 'pause') document.querySelectorAll('video,audio').forEach(function (v) { v.pause(); }); };
  dog.postMessage('{"k":"hi"}');
})();
