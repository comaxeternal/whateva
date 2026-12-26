// Resizing the pane re-wraps the text, which would leave you at a different part of the lesson.
// This remembers what was at the top of the screen and scrolls back to it after a width change.
// It only reads the page and scrolls; it never changes the content.
(function () {
  if (window !== window.top) return;
  var width = window.innerWidth;
  var anchor = null;
  var settleUntil = 0;

  function remember() {
    if (window.innerWidth !== width || performance.now() < settleUntil) return;
    anchor = null;
    if (window.scrollY <= 0) return;
    var steps = [0.02, 0.06, 0.12, 0.2, 0.3];
    for (var i = 0; i < steps.length; i++) {
      var y = window.innerHeight * steps[i];
      var el = document.elementFromPoint(width / 2, y);
      while (el && getComputedStyle(el).display === 'inline') el = el.parentElement;
      if (!el || el === document.body || el === document.documentElement) continue;
      var pinned = false;
      for (var p = el; p; p = p.parentElement) {
        var pos = getComputedStyle(p).position;
        if (pos === 'fixed' || pos === 'sticky') { pinned = true; break; }
      }
      if (pinned) continue;
      var box = el.getBoundingClientRect();
      if (box.height <= 0) continue;
      anchor = { el: el, part: (y - box.top) / box.height, y: y };
      return;
    }
  }

  function restore() {
    if (!anchor || !anchor.el.isConnected) return;
    var box = anchor.el.getBoundingClientRect();
    var delta = box.top + anchor.part * box.height - anchor.y;
    if (Math.abs(delta) > 1) window.scrollBy({ top: delta, behavior: 'instant' });
  }

  var timer = 0;
  window.addEventListener('scroll', function () {
    clearTimeout(timer);
    timer = setTimeout(remember, 100);
  }, { passive: true });

  window.addEventListener('resize', function () {
    if (window.innerWidth === width) return;
    width = window.innerWidth;
    settleUntil = performance.now() + 500;
    restore();
    requestAnimationFrame(restore);
    setTimeout(restore, 250);
    setTimeout(remember, 600);
  });
})();
