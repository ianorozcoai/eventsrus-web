// The animated 5-step invitation creator. Nothing is sent to the server until the buyer presses "Publish" on the last step.
(function () {
	'use strict';
	var h = Inv.h, A = InvArt;
	var $ = function (id) { return document.getElementById(id); };
	var editToken = new URLSearchParams(location.search).get('edit');
	var KEY = 'inv:draft:v1';
	var PRICE = { BIRTHDAY: 99, DEBUT: 499, WEDDING: 499, BAPTISM: 99 };
	var STEPS = ['Details', 'Look', 'Extras', 'Preview', 'Publish'];
	var reduce = window.matchMedia && matchMedia('(prefers-reduced-motion: reduce)').matches;

	var TYPES = {
		BIRTHDAY: { label: 'Birthday', who: "Celebrant's name", whoPh: 'Mika', kind: 'balloons', art: function () { return A.art.cake('#ff6b57'); } },
		DEBUT: { label: 'Debut', who: "Debutante's name", whoPh: 'Bianca', kind: 'petals', art: function () { return '<div class="hero-pair">' + A.art.rose('#c4164f') + A.art.candle() + '</div>'; } },
		WEDDING: { label: 'Wedding', who: "The couple's names", whoPh: 'Ana & Ben', kind: 'blooms', art: function () { return A.art.ring(); } },
		BAPTISM: { label: 'Baptism', who: "The baby's name", whoPh: 'Liam', kind: 'clouds', art: function () { return A.art.dove('#8fb8e8'); } }
	};
	var SAY = [
		{ BIRTHDAY: "Let's plan a party! Who is the star?", DEBUT: 'A debut to remember! Tell me about the big night.', WEDDING: 'Congratulations! Tell me about your big day.', BAPTISM: 'What a blessing! Tell me about the little one.' },
		'Pick a look. Every one already has your details on it.',
		'Make it yours. Everything on this page is optional.',
		'Here it is! Scroll the phone to see what your guests will see.',
		'Last step! Pay with GCash and your link goes live right away.',
		'You did it! Send the link to your guests.'
	];

	function blank() {
		return { type: 'BIRTHDAY', gender: '', title: '', honoree: '', age: '', eventAt: '', venue: '', address: '', map: '', message: '', dress: '', theme: '',
			roses: '', candles: '', entourage: '', sponsors: '', parents: '', godparents: '', template: '', rsvpOn: true, deadline: '', expected: '',
			ownerFirst: '', ownerLast: '', ownerPhone: '', ownerEmail: '', gifts: [] };
	}
	var S = blank();
	var F = { cover: null, gallery: [], qrs: [] }; // chosen files cannot be saved in the browser, so they live in memory only
	var order = null; // set once the invitation exists on the server: { token, slug, done }
	var step = 0, doneScreen = false;
	var qs = new URLSearchParams(location.search), draftId = qs.get('draft'), signedIn = false;
	if (qs.get('fresh')) { try { localStorage.removeItem(KEY); } catch (e) { /* ignore */ } }

	// Anonymous progress ping for the admin funnel report: a random id the browser keeps plus the title, never a phone or email.
	var visitorId = (function () {
		try {
			var v = localStorage.getItem('inv_vid');
			if (!v) { var a = new Uint8Array(12); crypto.getRandomValues(a); v = Array.prototype.map.call(a, function (b) { return ('0' + b.toString(16)).slice(-2); }).join(''); localStorage.setItem('inv_vid', v); }
			return v;
		} catch (e) { return null; }
	})();
	function track(extra) {
		if (!visitorId || editToken) return;
		var body = Object.assign({ visitorId: visitorId, step: step, type: S.type, title: (S.title || '').trim() || ((S.honoree || '').trim() ? titleOf() : '') }, extra || {});
		try { fetch('/invitation-api/track', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body), keepalive: true }).catch(function () { /* tracking must never bother the buyer */ }); } catch (e) { /* ignore */ }
	}
	var trackTimer;
	document.addEventListener('input', function () { clearTimeout(trackTimer); trackTimer = setTimeout(track, 3000); });
	addEventListener('pagehide', function () { if (!doneScreen) track(); });

	if (!editToken) {
		try { var d = JSON.parse(localStorage.getItem(KEY)); if (d && d.S) { S = Object.assign(blank(), d.S); step = Math.min(d.step || 0, 2); } } catch (e) { /* start fresh */ }
	}
	// Test shortcut: /invitation/new?demo=birthday|baptism|debut|wedding fills every text box so a tester only has to click and add photos.
	var demo = (qs.get('demo') || '').toUpperCase(), DEMOS = {
		BIRTHDAY: { honoree: 'Mika', age: '7', eventAt: '2027-01-23T15:00', venue: 'Sunshine Garden', address: '12 Maple Street, Quezon City',
			map: 'https://maps.google.com/?q=Sunshine+Garden+Quezon+City', message: 'Join us for cake, games and lots of fun!', dress: 'Pastel colors', theme: 'Unicorn party', deadline: '2027-01-16', expected: '40' },
		BAPTISM: { honoree: 'Elijah', eventAt: '2027-02-06T10:00', venue: 'St. Joseph Parish', address: '45 Rosal Avenue, Quezon City',
			map: 'https://maps.google.com/?q=St+Joseph+Parish+Quezon+City', message: 'Celebrate with us as our little one is welcomed into the faith.', dress: 'White or light colors',
			parents: 'Mr. and Mrs. Santos', godparents: 'Ninong Ben Reyes\nNinang Carla Reyes', deadline: '2027-01-30', expected: '60' },
		DEBUT: { honoree: 'Sofia', age: '18', eventAt: '2027-03-13T18:00', venue: 'Grand Ballroom', address: '1 Rizal Avenue, Manila', message: 'An evening of dancing and memories.', dress: 'Formal',
			roses: 'Papa\nLolo\nTito Ben', candles: 'Mama\nTita Gina\nLola', deadline: '2027-03-01', expected: '120' },
		WEDDING: { honoree: 'Ana and Paolo', eventAt: '2027-04-17T16:00', venue: 'Garden Chapel', address: '8 Orchid Lane, Tagaytay', message: 'We are getting married!', dress: 'Semi-formal',
			entourage: 'Maid of honor - Sam Cruz\nBest man - Leo Tan', sponsors: 'Ninong Ben Reyes\nNinang Carla Reyes', deadline: '2027-04-01', expected: '150' }
	};
	function demoState(type) {
		var st = Object.assign(blank(), { type: type, gender: { BIRTHDAY: 'girl', DEBUT: 'girl', BAPTISM: 'boy' }[type] || '', map: 'https://maps.google.com/?q=' + encodeURIComponent(DEMOS[type].venue), ownerFirst: 'Test', ownerLast: 'Parent', ownerPhone: '09171234567', ownerEmail: 'test@example.com' }, DEMOS[type]);
		var keep = S; S = st; st.title = autoTitle(); S = keep; // the same title the wizard would suggest
		return st;
	}
	// ?demo=1 (or any value) turns it on; picking an event type then fills that type's own sample details.
	// On localhost the demo is on by default (use ?demo=0 to turn it off); on the real site it only runs with ?demo=...
	var demoOn = qs.has('demo') ? qs.get('demo') !== '0' : (location.hostname === 'localhost' && !draftId);
	if (!editToken && demoOn) {
		demo = DEMOS[demo] ? demo : 'BIRTHDAY'; S = demoState(demo); step = 0;
		try { localStorage.removeItem(KEY); } catch (e) { /* ignore */ }
	} else demo = '';
	function save() {
		if (editToken) return;
		try { localStorage.setItem(KEY, JSON.stringify({ S: S, step: step })); } catch (e) { /* private mode */ }
		if (signedIn) pushDraft();
	}
	// When signed in, every step is also saved on the account, one request at a time so only one draft is ever created.
	var q = Promise.resolve();
	function pushDraft(token) {
		q = q.then(function () {
			var body = { type: S.type, title: (S.title || S.honoree || '').slice(0, 160), step: Math.min(step, 4), state: JSON.stringify(S) };
			if (token) body.invitationToken = token;
			return fetch('/invitation-drafts' + (draftId ? '/' + draftId : ''), { method: draftId ? 'PUT' : 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) })
				.then(function (r) { return r.ok ? r.json() : null; }).then(function (d) { if (d && d.id) draftId = d.id; }).catch(function () { /* saved locally anyway */ });
		});
		return q;
	}
	// Step 2 -> 3 needs an account: the answers so far are kept in the browser, then handed to the dashboard after sign-in.
	function gate() {
		track({ gate: true });
		try { localStorage.setItem(KEY, JSON.stringify({ S: S, step: 2 })); } catch (e) { /* private mode */ }
		var o = h('div', { class: 'overlay', id: 'gate', role: 'dialog', 'aria-modal': 'true', 'aria-labelledby': 'gate-h' }, h('div', { class: 'box' },
			h('h3', { id: 'gate-h' }, 'Save your invitation'),
			h('p', {}, 'Nice start! Sign in with Google so your work is saved and you can finish it any time, on any phone or computer.'),
			h('p', {}, h('a', { class: 'btn btn-main', href: '/invitation/login' }, 'Continue with Google')),
			h('p', {}, h('button', { type: 'button', class: 'btn btn-line btn-small', onclick: function () { o.remove(); } }, 'Not yet'))));
		document.body.append(o);
	}

	var urls = new WeakMap();
	function urlOf(file) { if (!urls.has(file)) urls.set(file, URL.createObjectURL(file)); return urls.get(file); }

	// ---------- data ----------
	function autoTitle() {
		var n = (S.honoree || '').trim() || TYPES[S.type].whoPh;
		return n + (/'s$/i.test(n) ? '' : "'s") + ' ' + S.type.toLowerCase();
	}
	function titleOf() { return (S.title || '').trim() || autoTitle(); }
	function chosenTemplate() { return A.find(S.template, S.type); }
	function detailsObj(templateKey) {
		var d = { template: templateKey || chosenTemplate().key };
		if (S.type !== 'WEDDING' && S.gender) d.gender = S.gender;
		if (S.type === 'DEBUT') { d.roses = Inv.lines(S.roses); d.candles = Inv.lines(S.candles); }
		if (S.type === 'WEDDING') { d.entourage = Inv.lines(S.entourage); d.sponsors = Inv.lines(S.sponsors); }
		if (S.type === 'BAPTISM') { d.parents = (S.parents || '').trim(); d.godparents = Inv.lines(S.godparents); }
		return d;
	}
	function previewInv(templateKey) {
		return {
			type: S.type, title: titleOf(), honoreeName: (S.honoree || '').trim() || null,
			honoreeAge: S.type === 'BIRTHDAY' && S.age ? Number(S.age) : null, theme: S.type === 'BIRTHDAY' ? (S.theme || null) : null,
			eventAt: S.eventAt ? new Date(S.eventAt).toISOString() : new Date(Date.now() + 30 * 864e5).toISOString(),
			venueName: S.venue, venueAddress: S.address, mapUrl: S.map, message: S.message, dressCode: S.dress, rsvpEnabled: S.rsvpOn,
			coverPhotoUrl: F.cover ? urlOf(F.cover) : null, photoUrls: F.gallery.map(urlOf), details: JSON.stringify(detailsObj(templateKey)),
			gifts: S.gifts.map(function (g, i) { return { id: i, name: g.name, note: g.note, linkUrl: g.link, taken: false }; }),
			giftQrs: F.qrs.map(function (q) { return { label: q.label, imageUrl: urlOf(q.file) }; })
		};
	}
	function formBody() {
		return {
			type: S.type, title: titleOf(), honoreeName: (S.honoree || '').trim() || null,
			honoreeAge: S.type === 'BIRTHDAY' && S.age ? Number(S.age) : null, theme: S.type === 'BIRTHDAY' ? ((S.theme || '').trim() || null) : null,
			eventAt: new Date(S.eventAt).toISOString(), venueName: S.venue.trim() || null, venueAddress: S.address.trim() || null,
			mapUrl: (S.map || '').trim() || null, message: (S.message || '').trim() || null, dressCode: (S.dress || '').trim() || null, musicKey: null,
			expectedGuests: S.expected ? Number(S.expected) : null, rsvpEnabled: !!S.rsvpOn, rsvpDeadline: S.deadline || null,
			ownerName: (S.ownerFirst.trim() + ' ' + S.ownerLast.trim()).trim(), ownerPhone: S.ownerPhone.trim(), ownerEmail: (S.ownerEmail || '').trim() || null,
			details: JSON.stringify(detailsObj())
		};
	}

	// ---------- small builders ----------
	function field(i, label, input, note) {
		return h('div', { class: 'fx field', style: '--i:' + i }, h('label', { class: 'f', for: input.id }, label), input, note ? h('div', { class: 'field-note' }, note) : null);
	}
	function bind(el, key, after) {
		el.value = S[key] == null ? '' : S[key];
		el.addEventListener('input', function () { S[key] = el.value; save(); if (after) after(); });
		return el;
	}
	function text(id, key, ph, max, after) { return bind(h('input', { type: 'text', id: id, maxlength: max || 200, placeholder: ph || '' }), key, after); }
	function area(id, key, ph, rows) { var t = bind(h('textarea', { id: id, maxlength: 2000, placeholder: ph || '', rows: rows || 3 }), key); return t; }
	function toLocalMin() { var d = new Date(); d.setMinutes(d.getMinutes() - d.getTimezoneOffset()); return d.toISOString().slice(0, 16); }

	function burst(x, y) {
		if (reduce) return;
		var cols = ['#ff6b57', '#ffd23f', '#12b886', '#0c83ff', '#d6458f', '#ffffff'];
		for (var i = 0; i < 24; i++) {
			var s = h('i', { class: 'cf' });
			s.style.left = x + 'px'; s.style.top = y + 'px'; s.style.background = cols[i % cols.length];
			s.style.setProperty('--dx', ((Math.random() - .5) * 300).toFixed(0) + 'px');
			s.style.setProperty('--dy', (-70 - Math.random() * 220).toFixed(0) + 'px');
			s.style.setProperty('--r', (Math.random() * 720).toFixed(0) + 'deg');
			document.body.append(s);
			setTimeout(function (el) { el.remove(); }.bind(null, s), 1000);
		}
	}
	function burstAt(el) { var r = el.getBoundingClientRect(); burst(r.left + r.width / 2, r.top + r.height / 2); }

	// ---------- the stage (the animated side) ----------
	var stage = $('stage'), app = $('app');
	function say() {
		var m = doneScreen ? SAY[5] : SAY[step];
		return typeof m === 'string' ? m : m[S.type];
	}
	function drawStage() {
		app.dataset.type = S.type;
		var hero = h('div', { class: 'stage-hero' }, A.hero(S.type));
		stage.replaceChildren(A.decor(TYPES[S.type].kind, 14), hero, h('div', { class: 'bubble', id: 'bubble', 'aria-live': 'polite' }, say()));
	}
	function drawBubble() {
		var b = $('bubble'); if (!b) return;
		var nb = h('div', { class: 'bubble swap', id: 'bubble', 'aria-live': 'polite' }, say());
		b.replaceWith(nb);
	}

	// ---------- steps ----------
	var box = $('box');
	function head(title, lead) { return [h('h2', { id: 'step-h', tabindex: '-1' }, title), h('p', { class: 'lead' }, lead)]; }

	function stepDetails() {
		var t = TYPES[S.type], i = 0;
		var grid = h('div', { class: 'type-grid', role: 'radiogroup', 'aria-label': 'Event type' });
		Object.keys(TYPES).forEach(function (k) {
			var btn = h('button', { type: 'button', class: 'fx type-card', role: 'radio', 'aria-checked': String(S.type === k), style: '--i:' + (i++), disabled: !!editToken || null,
				onclick: function (ev) { if (S.type === k) return; if (demo) S = demoState(k); else { S.type = k; S.template = ''; } save(); burstAt(ev.currentTarget); drawStage(); render(true); } },
				h('span', { class: 'ic' }, (function () { var s = h('span'); s.innerHTML = TYPES[k].art(); return s; })()),
				h('b', {}, TYPES[k].label), h('small', {}, '₱' + PRICE[k]));
			grid.append(btn);
		});
		var title = text('title', 'title', autoTitle(), 160);
		var honoree = text('honoree', 'honoree', t.whoPh, 160, function () { title.placeholder = autoTitle(); });
		var age = bind(h('input', { type: 'number', id: 'age', min: 0, max: 120, placeholder: '7' }), 'age', function () { title.placeholder = autoTitle(); });
		var when = bind(h('input', { type: 'datetime-local', id: 'eventAt', min: toLocalMin() }), 'eventAt');

		var cover = h('input', { type: 'file', id: 'cover', accept: 'image/png,image/jpeg,image/webp' });
		var pic = h('span', { class: 'pic' }, '📷');
		var dropTxt = h('span', {}, h('b', {}, F.cover ? 'Looking good! Tap to change it' : 'Add a cover photo'), h('small', {}, 'Optional. It shows on the invitation and on every look in the next step.'));
		function showCover() { if (F.cover) { pic.textContent = ''; pic.style.backgroundImage = 'url("' + urlOf(F.cover) + '")'; } }
		showCover();
		cover.addEventListener('change', function () {
			var f = cover.files[0]; if (!f) return;
			var bad = checkImage(f); if (bad) { flash(bad); cover.value = ''; return; }
			F.cover = f; showCover(); dropTxt.firstChild.textContent = 'Looking good! Tap to change it'; burstAt(pic);
		});

		return [
			head('Tell us about the event', 'Choose what you are celebrating and we will ask for the right details.'),
			grid,
			h('div', { class: 'fx', style: '--i:4' }, h('p', { class: 'field-note' }, editToken ? 'The event type cannot change after you create the invitation.' : '')),
			field(5, t.who, honoree),
			S.type === 'WEDDING' ? null : h('div', { class: 'fx field', style: '--i:5' }, h('label', { class: 'f' }, S.type === 'BAPTISM' ? 'The baby is a' : 'The celebrant is a'),
				h('div', { class: 'seg', role: 'radiogroup', 'aria-label': 'Boy or girl' }, [['boy', 'Boy'], ['girl', 'Girl']].map(function (g) {
					return h('button', { type: 'button', class: 'segbtn', role: 'radio', 'aria-checked': String(S.gender === g[0]), onclick: function (ev) {
						S.gender = g[0]; S.template = ''; save();
						ev.currentTarget.parentNode.querySelectorAll('.segbtn').forEach(function (b) { b.setAttribute('aria-checked', String(b === ev.currentTarget)); });
					} }, g[1]);
				})), h('small', { class: 'hint2' }, 'We use this to suggest looks and colors that fit.')),
			S.type === 'BIRTHDAY' ? field(6, 'Age turning', age) : null,
			field(7, 'Invitation title', title, 'Leave it empty and we write one for you.'),
			field(8, 'Date and time', when),
			field(9, 'Venue name', text('venue', 'venue', 'Sunshine Garden Hall', 200)),
			field(10, 'Address', text('address', 'address', 'Street, city', 300)),
			h('div', { class: 'fx', style: '--i:11' }, h('label', { class: 'drop' }, pic, dropTxt, cover),
				F.cover ? h('button', { type: 'button', class: 'linkbtn', onclick: function () { F.cover = null; render(false); } }, 'Remove photo') : null),
			h('div', { class: 'err2 hide', id: 'err', role: 'alert' })
		];
	}

	function checkImage(f) {
		if (!/^image\/(png|jpeg|webp)$/.test(f.type)) return 'Please choose a JPG, PNG or WebP photo.';
		if (f.size > 8 * 1024 * 1024) return 'That photo is bigger than 8 MB. Please choose a smaller one.';
		return null;
	}
	function flashList(items) {
		var e = $('err'); if (!e) return;
		e.classList.remove('good'); e.replaceChildren(h('b', {}, 'Please fix this before you publish:'), h('ul', {}, items.map(function (t) { return h('li', {}, t); })));
		e.classList.remove('hide'); e.classList.remove('shake'); void e.offsetWidth; if (!reduce) e.classList.add('shake');
		e.scrollIntoView({ block: 'center', behavior: reduce ? 'auto' : 'smooth' });
	}
	function flash(msg, good) {
		var e = $('err'); if (!e) return;
		e.classList.toggle('good', !!good);
		e.textContent = msg; e.classList.remove('hide'); e.classList.remove('shake'); void e.offsetWidth; if (!good) e.classList.add('shake');
		e.scrollIntoView({ block: 'center', behavior: reduce ? 'auto' : 'smooth' });
	}

	function stepLook() {
		var gSay = S.gender === 'boy' ? 'a boy' : S.gender === 'girl' ? 'a girl' : '';
		var list = A.templatesFor(S.type, S.gender);
		if (!list.some(function (t) { return t.key === S.template; })) S.template = list[0].key;
		var grid = h('div', { class: 'tpl-grid', role: 'radiogroup', 'aria-label': 'Invitation look' });
		list.forEach(function (t, i) {
			var view = h('div', { class: 'tpl-view' }, Inv.render(previewInv(t.key), { mini: true, preview: true }));
			var btn = h('button', { type: 'button', class: 'fx tpl', role: 'radio', 'aria-checked': String(S.template === t.key), style: '--i:' + i,
				onclick: function (ev) {
					S.template = t.key; save();
					grid.querySelectorAll('.tpl').forEach(function (b) { b.setAttribute('aria-checked', String(b === ev.currentTarget)); });
					burstAt(ev.currentTarget);
				} }, view, h('div', { class: 'tpl-name' }, t.name, h('span', {}, 'Chosen')));
			grid.append(btn);
		});
		// ResizeObserver fires once the tiles are in the page and on every resize, so the preview always matches its tile width.
		grid.querySelectorAll('.tpl-view').forEach(function (v) {
			new ResizeObserver(function () { if (!v.clientWidth) return; var k = v.clientWidth / 390; v.firstChild.style.transform = 'scale(' + k + ')'; v.style.height = Math.ceil(v.firstChild.offsetHeight * k) + 'px'; }).observe(v);
		});
		return [head('Pick a look', gSay && S.type !== 'WEDDING' ? 'Looks and colors that suit ' + gSay + '. Go back to change this.' : 'This is how your invitation starts. You can change it any time before you publish.'), grid];
	}

	function thumbRow(list, onRemove, label) {
		var row = h('div', { class: 'thumbs' });
		list.forEach(function (f, i) {
			row.append(h('div', { class: 'thumb' }, h('img', { src: urlOf(f.file || f), alt: '' }),
				h('button', { type: 'button', 'aria-label': 'Remove', onclick: function () { onRemove(i); } }, '×'),
				label ? h('span', {}, f.label) : null));
		});
		return row;
	}

	function stepExtras() {
		var i = 0, out = [head('Add the finishing touches', 'Everything here is optional. Skip what you do not need.')];
		function sec(title, hint, kids) { out.push(h('div', { class: 'fx sec', style: '--i:' + (i++) }, h('h3', {}, title), hint ? h('p', { class: 'hint2' }, hint) : null, kids)); }

		if (editToken) {
			sec('Photos, gift registry and QR codes', null, h('p', { class: 'hint2' }, 'You manage these on your own page. Save your changes, then use the sections there.'));
		} else {
			// photos
			var gal = h('div'), gin = h('input', { type: 'file', id: 'gal', accept: 'image/png,image/jpeg,image/webp', multiple: true });
			function drawGal() {
				gal.replaceChildren(thumbRow(F.gallery, function (n) { F.gallery.splice(n, 1); drawGal(); }), h('p', { class: 'field-note' }, F.gallery.length + ' of 6 photos'));
			}
			gin.addEventListener('change', function () {
				Array.prototype.forEach.call(gin.files, function (f) {
					if (F.gallery.length >= 6) return;
					var bad = checkImage(f); if (bad) { flash(bad); return; }
					F.gallery.push(f);
				});
				gin.value = ''; drawGal(); burstAt(gal);
			});
			drawGal();
			sec('Photos', 'Add up to 6 photos for the gallery.', [h('label', { class: 'drop' }, h('span', { class: 'pic' }, '🖼️'), h('span', {}, h('b', {}, 'Add photos'), h('small', {}, 'JPG, PNG or WebP, up to 8 MB each')), gin), gal]);
		}

		sec('A note for your guests', null, [
			area('message', 'message', 'Join us for cake, games and lots of fun!'),
			field(0, 'Dress code', text('dress', 'dress', 'Smart casual', 160)),
			S.type === 'BIRTHDAY' ? field(0, 'Party theme', text('theme', 'theme', 'Unicorns', 60)) : null,
			field(0, 'Google Maps link', bind(h('input', { type: 'url', id: 'map', maxlength: 500, placeholder: 'https://maps.google.com/...' }), 'map'), 'Optional. Starts with https://')
		]);

		if (S.type === 'DEBUT') sec('18 Roses and 18 Candles', 'One name per line.', [
			field(0, '18 Roses', area('roses', 'roses', 'Papa\nLolo\n...', 4)), field(0, '18 Candles', area('candles', 'candles', 'Mama\nTita Gina\n...', 4))]);
		if (S.type === 'WEDDING') sec('Your entourage', 'One per line, for example: Maid of honor - Sam Cruz', [
			field(0, 'Entourage', area('entourage', 'entourage', '', 4)), field(0, 'Ninongs and ninangs', area('sponsors', 'sponsors', '', 4))]);
		if (S.type === 'BAPTISM') sec('Family', null, [
			field(0, "Parents' names", area('parents', 'parents', 'Mr. and Mrs. Dela Cruz', 2)), field(0, 'Godparents', area('godparents', 'godparents', 'One per line', 3), 'Ninongs and ninangs, one per line.')]);

		var rsvp = h('input', { type: 'checkbox', id: 'rsvpOn' });
		rsvp.checked = !!S.rsvpOn;
		var rsvpMore = h('div', { class: S.rsvpOn ? '' : 'hide' },
			field(0, 'Reply by', bind(h('input', { type: 'date', id: 'deadline' }), 'deadline')),
			field(0, 'How many guests do you expect?', bind(h('input', { type: 'number', id: 'expected', min: 1, max: 5000 }), 'expected')));
		rsvp.addEventListener('change', function () { S.rsvpOn = rsvp.checked; save(); rsvpMore.classList.toggle('hide', !rsvp.checked); });
		sec('Guest replies (RSVP)', 'Guests answer on the invitation and you see every reply on your page.',
			[h('label', { class: 'switch' }, rsvp, h('i'), 'Let guests reply on the invitation'), rsvpMore]);

		if (S.type === 'WEDDING' && !editToken) {
			var gl = h('ul', { class: 'giftlist' });
			function drawGifts() {
				gl.replaceChildren.apply(gl, S.gifts.map(function (g, n) {
					return h('li', {}, h('span', {}, h('b', {}, g.name), g.note ? ' – ' + g.note : ''),
						h('button', { type: 'button', class: 'linkbtn', onclick: function () { S.gifts.splice(n, 1); save(); drawGifts(); } }, 'Remove'));
				}));
			}
			var gn = h('input', { type: 'text', id: 'gn', maxlength: 160, placeholder: 'Air fryer', value: demo ? 'Air fryer' : '', 'aria-label': 'Gift name' });
			var gt = h('input', { type: 'text', id: 'gt', maxlength: 300, placeholder: 'Any brand (optional)', value: demo ? 'Any brand is fine' : '', 'aria-label': 'Gift note' });
			var gerr = h('div', { class: 'field-note' });
			drawGifts();
			sec('Gift registry', 'Guests who say yes can pick one gift. Picked gifts turn gray for everyone else, and only you see who picked what.', [
				h('div', { class: 'addrow' }, gn, gt, h('button', { type: 'button', class: 'btn btn-line btn-small', onclick: function () {
					if (!gn.value.trim()) { gerr.textContent = 'Type the gift name first.'; return; }
					if (S.gifts.length >= 30) { gerr.textContent = 'That is the limit of 30 gifts.'; return; }
					S.gifts.push({ name: gn.value.trim(), note: gt.value.trim(), link: '' }); save(); gn.value = ''; gt.value = ''; gerr.textContent = ''; drawGifts(); burstAt(gl);
				} }, 'Add gift')), gerr, gl]);

			var ql = h('div'), qlabel = h('select', { id: 'qlabel', 'aria-label': 'Wallet' }, ['GCash', 'Maya', 'Bank', 'Other'].map(function (o) { return h('option', { value: o }, o); }));
			var qfile = h('input', { type: 'file', id: 'qfile', accept: 'image/png,image/jpeg,image/webp', 'aria-label': 'QR code image' });
			var qerr = h('div', { class: 'field-note' });
			function drawQrs() { ql.replaceChildren(thumbRow(F.qrs, function (n) { F.qrs.splice(n, 1); drawQrs(); }, true)); }
			drawQrs();
			sec('Money gift QR codes', 'Upload a GCash, Maya or bank QR code. You can add up to 5.', [
				h('div', { class: 'addrow' }, qlabel, qfile, h('button', { type: 'button', class: 'btn btn-line btn-small', onclick: function () {
					var f = qfile.files[0];
					if (!f) { qerr.textContent = 'Choose the QR image first.'; return; }
					var bad = checkImage(f); if (bad) { qerr.textContent = bad; return; }
					if (F.qrs.length >= 5) { qerr.textContent = 'That is the limit of 5 QR codes.'; return; }
					F.qrs.push({ label: qlabel.value, file: f }); qfile.value = ''; qerr.textContent = ''; drawQrs(); burstAt(ql);
				} }, 'Add QR')), qerr, ql]);
		}
		out.push(h('div', { class: 'err2 hide', id: 'err', role: 'alert' }));
		return out;
	}

	function stepPreview() {
		var inv = Inv.render(previewInv(), { preview: true });
		return [head('Here is your invitation', 'This is exactly what your guests will see. Happy with it? Continue to publish.'),
			h('div', { class: 'phone' }, h('div', { class: 'phone-scroll' }, inv)),
			h('div', { class: 'preview-actions' },
				h('span', {}, 'Look: ', h('b', {}, chosenTemplate().name), ' '), h('button', { type: 'button', class: 'linkbtn', onclick: function () { go(1); } }, 'Change look'),
				h('button', { type: 'button', class: 'linkbtn', onclick: function () { go(0); } }, 'Edit details'),
				h('button', { type: 'button', class: 'linkbtn', onclick: function () { go(2); } }, 'Edit extras'))];
	}

	function stepPublish() {
		var price = PRICE[S.type];
		var kids = [head(editToken ? 'Save your changes' : 'Publish it', editToken ? 'Your link stays the same. Guests see the new version right away.' : 'Add your contact details, pay with GCash, and your link goes live.')];
		var i = 0;
		kids.push(h('div', { class: 'fx', style: '--i:' + (i++) }, h('div', { class: 'price-chip' }, h('b', {}, '₱' + price), h('span', {}, TYPES[S.type].label + ' invitation – one payment, no subscription'))));
		var shot = h('input', { type: 'file', id: 'shot', accept: 'image/png,image/jpeg,image/webp' });
		kids.push(h('div', { class: 'fx sec', style: '--i:' + (i++) }, h('h3', {}, 'Where can we reach you?'), h('p', { class: 'hint2' }, 'Only we see this. We use it if there is a problem with your payment.'),
			field(0, 'First name', bind(h('input', { type: 'text', id: 'ownerFirst', maxlength: 80, autocomplete: 'given-name' }), 'ownerFirst')),
			field(0, 'Last name', bind(h('input', { type: 'text', id: 'ownerLast', maxlength: 80, autocomplete: 'family-name' }), 'ownerLast')),
			field(0, 'Mobile number', bind(h('input', { type: 'tel', id: 'ownerPhone', maxlength: 40, autocomplete: 'tel', placeholder: '09XX XXX XXXX' }), 'ownerPhone')),
			field(0, 'Email (optional)', bind(h('input', { type: 'email', id: 'ownerEmail', maxlength: 200, autocomplete: 'email' }), 'ownerEmail'))));
		if (!editToken) {
			kids.push(h('div', { class: 'fx sec', style: '--i:' + (i++) }, h('h3', {}, 'Pay with GCash'),
				h('div', { class: 'pay-box' }, h('img', { src: '/assets/images/gcash.jpg', alt: 'GCash QR code to pay EventsRUs' }),
					h('div', {}, h('ol', {}, h('li', {}, 'Open GCash and scan the QR code.'), h('li', {}, 'Send ₱' + price + '.'), h('li', {}, 'Take a screenshot of your GCash receipt and add it below.')),
						field(0, 'Payment screenshot (required)', shot)))));
		}
		kids.push(h('div', { class: 'err2 hide', id: 'err', role: 'alert' }));
		kids.push(h('div', { class: 'fx', style: '--i:' + (i++) + ';margin-top:1.2rem' },
			h('button', { type: 'button', class: 'btn btn-main', id: 'pub', onclick: function () { publish(shot); } }, editToken ? 'Save changes' : 'Publish my invitation')));
		return kids;
	}

	function stepDone(slug, token) {
		var guest = location.origin + '/invitation/' + slug, mine = location.origin + '/invitation/manage/' + token;
		function linkbox(val) {
			var inp = h('input', { type: 'text', readonly: true, value: val, 'aria-label': 'Link' });
			return h('div', { class: 'linkbox' }, inp, h('button', { type: 'button', class: 'btn btn-line btn-small', onclick: function (ev) {
				inp.select(); (navigator.clipboard ? navigator.clipboard.writeText(val) : Promise.reject()).catch(function () { document.execCommand('copy'); });
				ev.currentTarget.textContent = 'Copied!';
			} }, 'Copy'));
		}
		var big = h('div', { class: 'big' }, A.hero(S.type));
		return [h('div', { class: 'done-box' }, big,
			h('h2', { id: 'step-h', tabindex: '-1' }, 'Your invitation is live!'),
			h('p', { class: 'lead' }, 'We will check your payment, usually within a day. Your link works right now.'),
			h('div', { class: 'fx sec', style: '--i:1;text-align:left' }, h('h3', {}, 'Send this link to your guests'), h('p', { class: 'hint2' }, 'Share it on Messenger, Viber or text.'), linkbox(guest)),
			h('div', { class: 'done-actions' },
				h('a', { class: 'btn btn-main', href: '/invitation/' + encodeURIComponent(slug), target: '_blank', rel: 'noopener' }, 'Open the invitation'),
				navigator.share ? h('button', { type: 'button', class: 'btn btn-line', onclick: function () { navigator.share({ title: titleOf(), url: guest }).catch(function () { /* cancelled */ }); } }, 'Share') : null),
			h('div', { class: 'fx sec', style: '--i:3;text-align:left' }, h('h3', {}, 'Save your private page'),
				h('p', { class: 'hint2' }, 'This is the only way to edit your invitation and see who replied. Keep it safe and do not share it.'), linkbox(mine),
				h('p', { style: 'margin-top:.8rem' }, h('a', { class: 'btn btn-line btn-small', href: '/invitation/manage/' + encodeURIComponent(token) }, 'Go to my page'))))];
	}

	var BUILDERS = [stepDetails, stepLook, stepExtras, stepPreview, stepPublish];

	// ---------- rendering + navigation ----------
	function drawDots() {
		var ol = $('dots');
		ol.replaceChildren.apply(ol, STEPS.map(function (s, n) {
			var cls = doneScreen || n < step ? 'done' : n === step ? 'on' : '';
			var li = h('li', { class: cls, 'aria-current': n === step && !doneScreen ? 'step' : null }, s);
			if (n < step && !doneScreen) { li.addEventListener('click', function () { go(n); }); }
			return li;
		}));
	}
	var NEXT = ['Choose a look', 'Add finishing touches', 'See my invitation', 'Continue to publish'];
	function drawNav() {
		var nav = $('nav');
		if (doneScreen || step === 4) {
			nav.replaceChildren(step === 4 && !doneScreen ? h('button', { type: 'button', class: 'btn btn-line', onclick: function () { go(step - 1); } }, 'Back') : null);
			return;
		}
		nav.replaceChildren(
			step > 0 ? h('button', { type: 'button', class: 'btn btn-line', onclick: function () { go(step - 1); } }, 'Back') : h('span'),
			h('button', { type: 'button', class: 'btn btn-main', onclick: function () { go(step + 1); } }, NEXT[step]));
	}
	function render(keepBubble, back) {
		var kids = doneScreen ? stepDone(order.slug, order.token) : BUILDERS[step]();
		var card = h('section', { class: 'card in' + (back ? ' back' : ''), id: 'card' }, kids);
		box.replaceChildren(card);
		drawDots(); drawNav();
		if (!keepBubble) drawBubble();
		var hd = $('step-h'); if (hd && !keepBubble) hd.focus({ preventScroll: true });
		if (!keepBubble) window.scrollTo({ top: 0, behavior: 'auto' });
		if (!doneScreen) track();
	}

	function validate(from) {
		if (from === 0) {
			if (!(S.honoree || '').trim()) return TYPES[S.type].who + ' is needed.';
			if (S.type !== 'WEDDING' && !S.gender) return 'Choose boy or girl so we can suggest looks and colors that fit.';
			if (!S.eventAt) return 'Pick the date and time.';
			if (!(S.venue || '').trim()) return 'Add the venue name.';
		}
		return null;
	}
	function go(n) {
		if (n > step) { var bad = validate(step); if (bad) { flash(bad); return; } }
		if (n < 0 || n > 4) return;
		if (n >= 2 && step < 2 && !editToken && !signedIn) { gate(); return; }
		var back = n < step;
		var card = $('card');
		function swap() { step = n; save(); render(false, back); }
		if (card && !reduce) { card.classList.remove('in'); card.classList.add('out'); setTimeout(swap, 200); } else swap();
	}

	// ---------- publishing ----------
	function overlay(msg) {
		var o = $('overlay');
		if (!o) { o = h('div', { class: 'overlay', id: 'overlay', role: 'status' }, h('div', { class: 'box' }, h('div', { class: 'spin' }), h('b', { id: 'ov-msg' }))); document.body.append(o); }
		$('ov-msg').textContent = msg;
	}
	function closeOverlay() { var o = $('overlay'); if (o) o.remove(); }
	function postFile(token, path, fd) { return Inv.postForm('/manage/' + encodeURIComponent(token) + path, fd); }

	function publish(shot) {
		var probs = [], phone = (S.ownerPhone || '').replace(/[^0-9+]/g, ''), mail = (S.ownerEmail || '').trim();
		if (!S.ownerFirst.trim()) probs.push('Type your first name.');
		if (!S.ownerLast.trim()) probs.push('Type your last name.');
		if (!phone) probs.push('Type your mobile number, for example 0917 123 4567.');
		else if (!/^(09|[+]639)[0-9]{9}$/.test(phone)) probs.push('Your mobile number does not look right. Use a Philippine number such as 0917 123 4567.');
		if (mail && !/^[^ @]+@[^ @]+[.][^ @]+$/.test(mail)) probs.push('Your email address does not look right. Fix it or leave it empty.');
		if (!editToken) {
			if (!shot.files.length) probs.push('Upload the screenshot of your GCash payment. It is how we confirm you paid.');
			else { var bad = checkImage(shot.files[0]); if (bad) probs.push(bad); }
		}
		if (probs.length) { flashList(probs); return; }
		$('pub').disabled = true;
		var run = editToken ? saveEdit() : create(shot.files[0]);
		run.catch(function (e) { closeOverlay(); $('pub').disabled = false; flash(e.message || 'Something went wrong. Please try again.'); });
	}
	function saveEdit() {
		overlay('Saving your changes...');
		return Inv.postJson('/manage/' + encodeURIComponent(editToken), formBody(), 'PUT').then(function () { location.href = '/invitation/manage/' + editToken; });
	}
	// Asks Google for an invisible "is this a person" score; resolves to '' when it cannot (the server decides what to do then).
	function robotToken() {
		var m = document.querySelector('meta[name="recaptcha-site-key"]'), key = m && m.content;
		if (!key || typeof grecaptcha === 'undefined') return Promise.resolve('');
		return new Promise(function (resolve) {
			var t = setTimeout(function () { resolve(''); }, 6000);
			try { grecaptcha.ready(function () { grecaptcha.execute(key, { action: 'invitation_create' }).then(function (tok) { clearTimeout(t); resolve(tok); }, function () { clearTimeout(t); resolve(''); }); }); } catch (e) { clearTimeout(t); resolve(''); }
		});
	}
	function create(screenshot) {
		overlay('Creating your invitation...');
		var p = order && order.type === S.type ? Inv.postJson('/manage/' + encodeURIComponent(order.token), formBody(), 'PUT')
			: robotToken().then(function (tok) { var b = formBody(); b.recaptchaToken = tok || null; return Inv.postJson('', b); });
		return p.then(function (res) {
			if (!order || order.type !== S.type) order = { token: res.editToken, slug: res.invitation.slug, type: S.type, done: { cover: false, gallery: 0, gifts: 0, qrs: 0 } };
			var t = order.token, dn = order.done, chain = Promise.resolve();
			if (F.cover && !dn.cover) chain = chain.then(function () {
				overlay('Uploading your cover photo...'); var fd = new FormData(); fd.append('file', F.cover); fd.append('cover', 'true');
				return postFile(t, '/photos', fd).then(function () { dn.cover = true; });
			});
			F.gallery.forEach(function (f, n) {
				chain = chain.then(function () {
					if (n < dn.gallery) return;
					overlay('Uploading photo ' + (n + 1) + ' of ' + F.gallery.length + '...'); var fd = new FormData(); fd.append('file', f); fd.append('cover', 'false');
					return postFile(t, '/photos', fd).then(function () { dn.gallery = n + 1; });
				});
			});
			S.gifts.forEach(function (g, n) {
				chain = chain.then(function () {
					if (n < dn.gifts) return; overlay('Adding your gift registry...');
					return Inv.postJson('/manage/' + encodeURIComponent(t) + '/gifts', { name: g.name, note: g.note || null, linkUrl: g.link || null }).then(function () { dn.gifts = n + 1; });
				});
			});
			F.qrs.forEach(function (q, n) {
				chain = chain.then(function () {
					if (n < dn.qrs) return; overlay('Uploading QR codes...'); var fd = new FormData(); fd.append('label', q.label); fd.append('image', q.file);
					return postFile(t, '/qrs', fd).then(function () { dn.qrs = n + 1; });
				});
			});
			return chain.then(function () {
				overlay('Sending your payment...'); var fd = new FormData(); fd.append('screenshot', screenshot);
				return postFile(t, '/payment', fd);
			});
		}).then(function () {
			closeOverlay();
			if (signedIn) pushDraft(order.token);
			track({ slug: order.slug, signedIn: signedIn });
			try { localStorage.removeItem(KEY); } catch (e) { /* ignore */ }
			doneScreen = true; render(false); drawBubble();
			setTimeout(function () { for (var k = 0; k < 5; k++) setTimeout(function () { burst(innerWidth * (.2 + Math.random() * .6), innerHeight * .35); }, k * 220); }, 250);
		});
	}

	// ---------- start ----------
	function start() {
		drawStage();
		render(true);
		var hd = $('step-h'); if (hd) hd.removeAttribute('tabindex');
	}
	if (editToken) {
		$('page-note').textContent = 'You are editing an existing invitation. Your link stays the same.';
		Inv.api('/manage/' + encodeURIComponent(editToken)).then(function (o) {
			var inv = o.invitation, d = Inv.parseDetails(inv);
			function local(iso) { var x = new Date(iso); x.setMinutes(x.getMinutes() - x.getTimezoneOffset()); return x.toISOString().slice(0, 16); }
			S = Object.assign(blank(), { type: inv.type, title: inv.title || '', honoree: inv.honoreeName || '', age: inv.honoreeAge || '', eventAt: local(inv.eventAt),
				venue: inv.venueName || '', address: inv.venueAddress || '', map: inv.mapUrl || '', message: inv.message || '', dress: inv.dressCode || '', theme: inv.theme || '',
				roses: (d.roses || []).join('\n'), candles: (d.candles || []).join('\n'), entourage: (d.entourage || []).join('\n'), sponsors: (d.sponsors || []).join('\n'),
				parents: d.parents || '', godparents: (d.godparents || []).join('\n'), template: d.template || '', gender: d.gender || '', rsvpOn: inv.rsvpEnabled, deadline: inv.rsvpDeadline || '',
				expected: o.expectedGuests || '', ownerFirst: (o.ownerName || '').split(' ').slice(0, -1).join(' ') || (o.ownerName || ''), ownerLast: (o.ownerName || '').split(' ').length > 1 ? (o.ownerName || '').split(' ').pop() : '', ownerPhone: o.ownerPhone || '', ownerEmail: o.ownerEmail || '' });
			start();
		}).catch(function (e) { box.replaceChildren(h('section', { class: 'card' }, h('h2', {}, 'We could not open that invitation'), h('p', { class: 'lead' }, e.message))); });
	} else {
		fetch('/invitation-drafts/me').then(function (r) { return r.json(); }).catch(function () { return {}; }).then(function (m) {
			signedIn = !!m.signedIn;
			if (signedIn) track({ signedIn: true });
			if (!(draftId && signedIn)) { draftId = null; return; }
			return fetch('/invitation-drafts/' + encodeURIComponent(draftId)).then(function (r) { return r.ok ? r.json() : Promise.reject(); }).then(function (d) {
				S = Object.assign(blank(), JSON.parse(d.state)); step = Math.min(d.step || 0, 3); draftId = d.id;
				setTimeout(function () { flash('Welcome back! Your answers are saved. Add your photos again if you had any.', true); }, 600);
			}).catch(function () { draftId = null; });
		}).then(start);
	}
})();
