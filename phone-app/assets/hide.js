// Hides the empty boxes adverts leave behind. Only names that really occur on the page become rules, so pages stay fast.
(function () {
  if (window.top !== window || window.__doghide) return; try { Object.defineProperty(window, '__doghide', {value: 1}); } catch (e) { return; }
  var all = new Set(NAMES), fixed = FIXED, done = new Set(), sheet = null, line = [], wait = 0;
  function rule(s) { line.push(s + '{display:none!important}'); if (!wait) wait = setTimeout(put, 60); }
  function put() { wait = 0; var h = document.head || document.documentElement; if (!h) { wait = setTimeout(put, 60); return; } if (!sheet || !sheet.isConnected) { sheet = document.createElement('style'); h.appendChild(sheet); } sheet.appendChild(document.createTextNode(line.join('\n'))); line = []; }
  function name(n) { if (!done.has(n)) { done.add(n); if (all.has(n)) rule(n.replace(/([^\w#.-])/g, '\\$1')); } }
  function look(e) { if (e.id && typeof e.id === 'string') name('#' + e.id); var c = e.classList; if (c) for (var i = 0; i < c.length; i++) name('.' + c[i]); }
  function deep(e) { if (e.nodeType !== 1) return; look(e); var l = e.querySelectorAll('[id],[class]'); for (var i = 0; i < l.length && i < 4000; i++) look(l[i]); }
  new MutationObserver(function (m) { for (var i = 0; i < m.length; i++) { if (m[i].type === 'attributes') look(m[i].target); else for (var k = 0; k < m[i].addedNodes.length; k++) deep(m[i].addedNodes[k]); } }).observe(document, {childList: true, subtree: true, attributes: true, attributeFilter: ['class', 'id']});
  fixed.forEach(function (s) { try { document.createDocumentFragment().querySelector(s); rule(s); } catch (e) { } });
})();
