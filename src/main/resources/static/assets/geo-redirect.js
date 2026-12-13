/* The marketplace (suppliers and planners) is for the Philippines only. Visitors from other countries are sent to /invitation.
   Country comes from Cloudflare's free trace (the visitor's IP); if that fails it falls back to the device timezone.
   The answer is kept in cookie "geo" for a day. ?stay=1 keeps a visitor here. Crawlers and link previews are never redirected.
   shortcut: a visitor can bypass this (VPN, ?stay=1, blocked script); a hard block needs the Cloudflare proxy country header on the server. */
(function () {
  var d = document, de = d.documentElement;
  function set(v) { d.cookie = 'geo=' + v + '; path=/; max-age=86400; SameSite=Lax'; }
  if (/[?&]stay=1/.test(location.search)) set('ph');
  if (/bot|crawl|spider|slurp|preview|facebookexternalhit|whatsapp|viber|lighthouse/i.test(navigator.userAgent)) return;
  var m = d.cookie.match(/(?:^|; )geo=(\w+)/), seen = m && m[1];
  function go() { location.replace('/invitation'); }
  if (seen === 'ph') return;
  if (seen === 'world') return go();
  var hide = d.createElement('style');
  hide.textContent = 'html.geo-wait body{visibility:hidden}';
  d.head.appendChild(hide);
  de.classList.add('geo-wait');
  var done = false;
  function tzIsManila() {
    try { return Intl.DateTimeFormat().resolvedOptions().timeZone === 'Asia/Manila'; } catch (e) { return false; }
  }
  function finish(ph) {
    if (done) return;
    done = true;
    set(ph ? 'ph' : 'world');
    if (ph) de.classList.remove('geo-wait'); else go();
  }
  var timer = setTimeout(function () { finish(tzIsManila()); }, 2500);
  fetch('https://www.cloudflare.com/cdn-cgi/trace', { cache: 'no-store' })
    .then(function (r) { return r.text(); })
    .then(function (t) {
      clearTimeout(timer);
      var c = t.match(/^loc=(\w+)/m);
      finish(c ? c[1] === 'PH' : tzIsManila());
    })
    .catch(function () { clearTimeout(timer); finish(tzIsManila()); });
})();
