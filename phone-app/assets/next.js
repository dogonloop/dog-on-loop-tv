// Finds the link or button for the next episode. With go it presses it, without it only says whether there is one.
(function (go, ep) {
  function site(h) { var a = String(h).split('.'), n = a.length; return n < 3 ? h : a.slice(a[n - 1].length === 2 && a[n - 2].length <= 3 ? -3 : -2).join('.'); }
  var best = null, top = 0, here = location.href.replace(/#.*$/, ''), l = document.querySelectorAll('a[href],button,[role=button],[onclick],[data-number],[data-num],[data-episode],li[data-id],div[data-id]'), next = ep + 1, name = new RegExp('^(episode|ep|e)?\\W*0*' + next + '(\\D|$)', 'i');
  for (var i = 0; i < l.length && i < 6000; i++) {
    var e = l[i], h = e.tagName === 'A' ? e.href : '', t = ((e.innerText || '') + ' ' + (e.title || '') + ' ' + (e.getAttribute('aria-label') || '')).replace(/\s+/g, ' ').trim().slice(0, 140), c = String(e.className && e.className.baseVal === undefined ? e.className : '') + ' ' + e.id, s = 0;
    if (h && /^https?:/.test(h)) { try { if (site(new URL(h).hostname) !== site(location.hostname)) continue; } catch (x) { continue; } if (h.replace(/#.*$/, '') === here && !e.onclick && !e.dataset.id) continue; }
    if (e.rel === 'next') s += 5;
    if (/\bnext\s*(ep|eps|episode)\b/i.test(t) || /\bnext[-_]?ep/i.test(c)) s += 12; else if (/^\W*next\W*$/i.test(t)) s += 8; else if (/\bnext\b/i.test(t) && t.length < 20 || /\b(btn|button|nav)[-_]?next\b/i.test(c)) s += 4;
    if (ep > 0) {
      var m = h && decodeURIComponent(h.replace(/%(?![0-9a-f]{2})/gi, '%25')).match(/(?:episode|epi|ep|e)[-_/=. ]*0*(\d{1,4})(?!\d)/gi); if (m && +m[m.length - 1].replace(/^\D+0*(?=\d)/, '') === next) s += 9; else if (m && +m[m.length - 1].replace(/^\D+0*(?=\d)/, '') <= ep) s -= 9;
      if (+(e.dataset.number || e.dataset.num || e.dataset.episode || -1) === next) s += 9; if (t.length < 90 && name.test(t)) s += 7;
    }
    if (/\b(page|season|month|week|slide|trailer|comments?|reply|post|story)\b/i.test(t + ' ' + c) && !/\bep/i.test(t)) s -= 7; if (e.disabled || /\bdisabled\b/.test(c) || e.getAttribute('aria-disabled') === 'true') s -= 30; var r = e.getBoundingClientRect(); if (r.width < 3 || r.height < 3) s -= 2;
    if (s > top) { top = s; best = e; }
  }
  if (!best || top < 7) return 'no'; if (!go) return 'yes';
  if (best.tagName === 'A' && best.target && best.target !== '_self' && /^https?:/.test(best.href)) location.href = best.href; else best.click(); return 'yes';
})
