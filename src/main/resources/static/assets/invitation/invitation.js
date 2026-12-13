// Shared helpers for the invitation pages. All user text is added with textContent / text nodes, never as HTML.
window.Inv = (function () {
	var API = '/invitation-api';

	function api(path, opts) {
		return fetch(API + path, opts).then(function (res) {
			return res.text().then(function (txt) {
				var data = null;
				try { data = txt ? JSON.parse(txt) : null; } catch (e) { /* not JSON */ }
				if (!res.ok) {
					var err = new Error((data && (data.message || data.error)) || 'Something went wrong. Please try again.');
					err.status = res.status;
					throw err;
				}
				return data;
			});
		});
	}
	function postJson(path, body, method) {
		return api(path, { method: method || 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) });
	}
	function postForm(path, formData) {
		return api(path, { method: 'POST', body: formData });
	}

	// h('div', {class: 'x', onclick: fn}, 'text', childEl) builds DOM safely.
	function h(tag, attrs) {
		var el = document.createElement(tag);
		Object.keys(attrs || {}).forEach(function (k) {
			var v = attrs[k];
			if (v == null || v === false) return;
			if (k === 'class') el.className = v;
			else if (k.indexOf('on') === 0) el.addEventListener(k.slice(2), v);
			else el.setAttribute(k, v === true ? '' : v);
		});
		Array.prototype.slice.call(arguments, 2).forEach(function add(kid) {
			if (kid == null || kid === false) return;
			if (Array.isArray(kid)) { kid.forEach(add); return; }
			el.append(kid.nodeType ? kid : document.createTextNode(String(kid)));
		});
		return el;
	}

	function safeUrl(u) { return u && /^https?:\/\//i.test(u) ? u : null; }
	function dateText(iso) {
		return new Date(iso).toLocaleDateString('en-PH', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
	}
	function timeText(iso) {
		return new Date(iso).toLocaleTimeString('en-PH', { hour: 'numeric', minute: '2-digit' });
	}
	function lines(text) {
		return (text || '').split('\n').map(function (s) { return s.trim(); }).filter(Boolean);
	}
	function parseDetails(inv) {
		try { return inv.details ? JSON.parse(inv.details) : {}; } catch (e) { return {}; }
	}

	var HEADINGS = { BIRTHDAY: "You're invited to", DEBUT: "You're invited to the debut of", WEDDING: 'Together with their families',
		BAPTISM: 'Please join us for the baptism of' };

	// Draws the invitation. opts.interactive = guests can RSVP / pick gifts; opts.slug needed for that.
	// opts.preview = the owner is looking at it before publishing (local photos allowed, RSVP shown as a sample).
	// opts.mini = only the cover and the date, for the template picker.
	function render(inv, opts) {
		opts = opts || {};
		var d = parseDetails(inv);
		var tpl = window.InvArt.find(d.template, inv.type), c = tpl.c;
		var ok = function (u) { return safeUrl(u) || (opts.preview && u && /^blob:/.test(u) ? u : null); };
		var root = h('div', { class: 'inv t-' + inv.type.toLowerCase() + ' lay-' + tpl.lay + (tpl.serif ? ' serif' : '') + (opts.mini ? ' mini' : '') });
		root.style.setProperty('--a', c.a); root.style.setProperty('--b', c.b); root.style.setProperty('--bg', c.bg);
		root.style.setProperty('--text', c.text); root.style.setProperty('--accent', c.accent);
		root.style.setProperty('--card', c.card || 'rgba(255,255,255,.78)');

		var who = inv.honoreeName ? inv.honoreeName + (inv.type === 'BIRTHDAY' && inv.honoreeAge ? ' turns ' + inv.honoreeAge : '') : null;
		var title = h('div', { class: 't' }, h('small', {}, HEADINGS[inv.type]), h('h1', {}, inv.title), who && who.replace(/[!.]/g, '') !== inv.title.replace(/[!.]/g, '') ? h('div', { class: 'who' }, who) : null);
		var cover = h('div', { class: 'inv-cover' }, window.InvArt.decor(tpl.kind, opts.mini ? 8 : 12));
		var photo = ok(inv.coverPhotoUrl);
		if (tpl.lay === 'band') {
			if (photo) cover.style.backgroundImage = 'url("' + photo.replace(/"/g, '%22') + '")';
			cover.append(title);
		} else {
			var frame = h('div', { class: 'frame' });
			if (photo) frame.style.backgroundImage = 'url("' + photo.replace(/"/g, '%22') + '")';
			else frame.append(window.InvArt.hero(inv.type));
			cover.append(frame, title);
		}
		root.append(cover);

		var body = h('div', { class: 'inv-body' });
		body.append(h('div', { class: 'inv-when' }, dateText(inv.eventAt) + ', ' + timeText(inv.eventAt)));
		var where = [inv.venueName, inv.venueAddress].filter(Boolean).join(', ');
		if (where) body.append(h('div', { class: 'inv-where' }, where));
		if (opts.mini) { root.append(body); return root; }
		if (safeUrl(inv.mapUrl)) body.append(h('a', { class: 'btn btn-line btn-small', href: inv.mapUrl, target: '_blank', rel: 'noopener' }, 'Open map'));

		var cd = ['days', 'hours', 'mins'].map(function (u) { return h('div', {}, h('b', {}, '0'), h('span', {}, u)); });
		body.append(h('div', { class: 'count' }, cd));
		var timer;
		function tick() {
			if (timer && !root.isConnected) { clearInterval(timer); return; }
			var ms = Math.max(0, new Date(inv.eventAt) - new Date());
			cd[0].firstChild.textContent = Math.floor(ms / 864e5);
			cd[1].firstChild.textContent = Math.floor(ms / 36e5) % 24;
			cd[2].firstChild.textContent = Math.floor(ms / 6e4) % 60;
		}
		tick();
		timer = setInterval(tick, 30000);

		if (inv.message) body.append(h('div', { class: 'inv-sec' }, h('p', { class: 'inv-msg' }, inv.message)));
		if (inv.dressCode) body.append(h('div', { class: 'inv-sec' }, h('h2', {}, 'Dress code'), h('p', {}, inv.dressCode)));
		if (inv.theme) body.append(h('div', { class: 'inv-sec' }, h('h2', {}, 'Theme'), h('p', {}, inv.theme)));

		function listSection(title, items) {
			if (items && items.length) body.append(h('div', { class: 'inv-sec' }, h('h2', {}, title),
				h('ul', { class: 'inv-list' }, items.map(function (t) { return h('li', {}, t); }))));
		}
		listSection('18 Roses', d.roses);
		listSection('18 Candles', d.candles);
		listSection('Entourage', d.entourage);
		listSection('Ninongs and ninangs', d.sponsors);
		if (d.parents) body.append(h('div', { class: 'inv-sec' }, h('h2', {}, 'Parents'), h('p', { class: 'inv-msg' }, d.parents)));
		listSection('Godparents', d.godparents);

		var shots = (inv.photoUrls || []).filter(ok);
		if (shots.length) {
			body.append(h('div', { class: 'inv-sec' }, h('h2', {}, 'Photos'),
				h('div', { class: 'gallery' }, shots.map(function (u) { return h('img', { src: u, alt: '', loading: 'lazy' }); }))));
		}

		if (inv.rsvpEnabled && opts.interactive) body.append(rsvpBlock(inv, opts));
		else if (inv.rsvpEnabled && opts.preview) {
			body.append(h('div', { class: 'inv-sec' }, h('h2', {}, 'Will you come?'),
				h('div', { class: 'inv-card' }, h('p', {}, 'Your guests answer here, with their name and how many are coming. You see every answer on your own page.'))));
		}
		if (inv.type === 'WEDDING' && ((inv.gifts && inv.gifts.length) || (inv.giftQrs && inv.giftQrs.length))) {
			body.append(giftBlock(inv, opts));
		}
		root.append(body);
		return root;
	}

	function rsvpBlock(inv, opts) {
		var key = 'rsvp:' + opts.slug;
		var saved = null;
		try { saved = JSON.parse(localStorage.getItem(key)); } catch (e) { /* none */ }
		var box = h('div', { class: 'inv-sec' }, h('h2', {}, 'Will you come?'));
		var card = h('div', { class: 'inv-card' });
		box.append(card);
		function done(text) { card.replaceChildren(h('p', {}, text)); }
		if (saved) {
			done(saved.attending ? 'You said yes. Thank you, ' + saved.name + '!' : 'You said no. Thanks for letting us know.');
			return box;
		}
		var name = h('input', { type: 'text', placeholder: 'Your name', maxlength: 160, 'aria-label': 'Your name' });
		var size = h('input', { type: 'number', min: 1, max: 20, value: 1, 'aria-label': 'How many are coming' });
		var msg = h('input', { type: 'text', placeholder: 'A message for the host (optional)', maxlength: 500, 'aria-label': 'Message' });
		var err = h('div', { class: 'error hide' });
		function send(attending) {
			if (!name.value.trim()) { err.textContent = 'Please enter your name.'; err.classList.remove('hide'); return; }
			err.classList.add('hide');
			postJson('/' + encodeURIComponent(opts.slug) + '/rsvp', {
				guestName: name.value.trim(), attending: attending, partySize: attending ? Number(size.value) || 1 : 1, message: msg.value.trim() || null
			}).then(function (res) {
				localStorage.setItem(key, JSON.stringify({ token: res.rsvpToken, attending: attending, name: name.value.trim() }));
				if (opts.onRsvp) opts.onRsvp();
				else done(attending ? 'Thank you, ' + name.value.trim() + '! See you there.' : 'Thanks for letting us know.');
			}).catch(function (e) { err.textContent = e.message; err.classList.remove('hide'); });
		}
		card.append(name,
			h('label', { class: 'f' }, 'How many will come? ', h('small', {}, '(including you)')), size,
			h('div', { style: 'margin-top:.6rem' }, msg),
			h('div', { class: 'rsvp-row' },
				h('button', { type: 'button', class: 'btn btn-main', onclick: function () { send(true); } }, "Yes, I'll be there"),
				h('button', { type: 'button', class: 'btn btn-line', onclick: function () { send(false); } }, "Can't make it")),
			err);
		return box;
	}

	function giftBlock(inv, opts) {
		var box = h('div', { class: 'inv-sec' });
		var okImg = function (u) { return safeUrl(u) || (opts.preview && u && /^blob:/.test(u) ? u : null); };
		var saved = null;
		if (opts.slug) { try { saved = JSON.parse(localStorage.getItem('rsvp:' + opts.slug)); } catch (e) { /* none */ } }
		var canPick = !!(opts.interactive && saved && saved.attending);
		if (inv.gifts && inv.gifts.length) {
			box.append(h('h2', {}, 'Gift registry'),
				h('p', { style: 'opacity:.8;font-size:.92rem;margin-bottom:.4rem' },
					canPick ? 'Pick a gift to take care of. Others will see it is taken, but not who picked it.'
						: (opts.interactive ? 'Say yes above to pick a gift.' : 'Guests who say yes can pick a gift.')));
			var err = h('div', { class: 'error hide' });
			var card = h('div', { class: 'inv-card' });
			inv.gifts.forEach(function (g) {
				var link = safeUrl(g.linkUrl);
				var btn = null;
				if (g.taken) btn = h('span', { class: 'nt' }, 'Taken');
				else if (canPick) btn = h('button', { type: 'button', class: 'btn btn-main btn-small', onclick: function () {
					postJson('/' + encodeURIComponent(opts.slug) + '/gifts/' + g.id + '/pledge', { rsvpToken: saved.token })
						.then(function () { if (opts.onRsvp) opts.onRsvp(); })
						.catch(function (e) { err.textContent = e.message; err.classList.remove('hide'); if (opts.onRsvp && e.status === 409) opts.onRsvp(); });
				} }, "I'll give this");
				card.append(h('div', { class: 'gift' + (g.taken ? ' taken' : '') },
					h('div', {}, h('div', { class: 'nm' }, g.name), g.note ? h('div', { class: 'nt' }, g.note) : null,
						link ? h('a', { href: link, target: '_blank', rel: 'noopener', class: 'nt' }, 'See item') : null),
					btn));
			});
			box.append(card, err);
		}
		if (inv.giftQrs && inv.giftQrs.length) {
			box.append(h('h2', { style: 'margin-top:1.4rem' }, 'Money gift'),
				h('p', { style: 'opacity:.8;font-size:.92rem;margin-bottom:.6rem' }, 'Scan a QR code with your banking or e-wallet app.'),
				h('div', { class: 'qrs' }, inv.giftQrs.filter(function (q) { return okImg(q.imageUrl); }).map(function (q) {
					return h('figure', {}, h('img', { src: q.imageUrl, alt: q.label + ' QR code' }), h('figcaption', {}, q.label));
				})));
		}
		return box;
	}

	return { api: api, postJson: postJson, postForm: postForm, h: h, render: render, lines: lines, parseDetails: parseDetails,
		dateText: dateText, timeText: timeText, safeUrl: safeUrl };
})();
