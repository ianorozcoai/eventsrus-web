// Party illustrations + the 16 invitation templates. Everything here is fixed content written by us (never user input),
// so building the SVG from strings is safe.
window.InvArt = (function () {
	function svg(vb, inner, cls) {
		return '<svg viewBox="' + vb + '" class="' + (cls || '') + '" aria-hidden="true" focusable="false">' + inner + '</svg>';
	}

	var ART = {
		balloon: function (c) {
			return svg('0 0 60 100', '<path d="M30 2C12 2 4 18 4 32c0 18 14 32 26 36 12-4 26-18 26-36C56 18 48 2 30 2z" fill="' + c + '"/>' +
				'<path d="M30 68l-4 8h8z" fill="' + c + '"/><path d="M30 76c-6 8 6 14 0 22" stroke="#7a8599" fill="none" stroke-width="1.6"/>' +
				'<ellipse cx="19" cy="22" rx="5" ry="10" fill="#fff" opacity=".4" transform="rotate(20 19 22)"/>');
		},
		hat: function (c) {
			return svg('0 0 70 90', '<path d="M35 8L8 82h54z" fill="' + c + '"/><polygon points="23.3,40 46.7,40 51.1,52 18.9,52" fill="#fff" opacity=".65"/>' +
				'<polygon points="14.5,64 55.5,64 59.8,76 10.2,76" fill="#fff" opacity=".65"/><circle cx="35" cy="8" r="7" fill="#ffd23f"/>' +
				'<rect x="6" y="80" width="58" height="6" rx="3" fill="#ffd23f"/>');
		},
		cake: function (c) {
			return svg('0 0 100 110', '<ellipse cx="50" cy="100" rx="46" ry="7" fill="#000" opacity=".12"/>' +
				'<rect x="8" y="62" width="84" height="36" rx="8" fill="' + c + '"/><path d="M8 72c8 8 14-4 22 4s14-4 22 4 14-4 22 4 12 0 18-2V62H8z" fill="#fff" opacity=".85"/>' +
				'<rect x="22" y="38" width="56" height="26" rx="7" fill="#ffd23f"/><path d="M22 46c7 7 12-3 19 3s12-3 19 3 12-2 18 0V38H22z" fill="#fff" opacity=".85"/>' +
				'<rect x="47" y="20" width="6" height="19" rx="2" fill="#ff6b57"/><path class="flame" d="M50 6c6 6 6 11 0 14-6-3-6-8 0-14z" fill="#ffb703"/>' +
				'<circle cx="20" cy="80" r="3" fill="#ff6b57"/><circle cx="50" cy="86" r="3" fill="#12b886"/><circle cx="80" cy="80" r="3" fill="#0c83ff"/>');
		},
		gift: function (c) {
			return svg('0 0 80 80', '<rect x="8" y="30" width="64" height="44" rx="6" fill="' + c + '"/><rect x="4" y="22" width="72" height="14" rx="5" fill="' + c + '"/>' +
				'<rect x="4" y="22" width="72" height="14" rx="5" fill="#fff" opacity=".25"/><rect x="35" y="22" width="10" height="52" fill="#ffd23f"/>' +
				'<path d="M40 22c-14-16-24-6-16 0zM40 22c14-16 24-6 16 0z" fill="#ffd23f"/>');
		},
		rose: function (c) {
			return svg('0 0 60 90', '<path d="M30 52v36" stroke="#2f8f5b" stroke-width="4" stroke-linecap="round"/><path d="M30 76c-12-2-16-10-16-14 10 0 16 6 16 14z" fill="#3fae72"/>' +
				'<circle cx="30" cy="30" r="24" fill="' + c + '"/><path d="M30 30m-13 0a13 13 0 0 1 26 0 8 8 0 0 1-16 0 4 4 0 0 1 8 0" stroke="#fff" stroke-opacity=".55" stroke-width="3" fill="none" stroke-linecap="round"/>' +
				'<path d="M10 22c4-12 14-18 26-16" stroke="#fff" stroke-opacity=".3" stroke-width="3" fill="none" stroke-linecap="round"/>');
		},
		candle: function () {
			return svg('0 0 30 80', '<rect x="9" y="26" width="12" height="52" rx="3" fill="#fff6dd"/><rect x="9" y="26" width="12" height="52" rx="3" fill="#f2c14e" opacity=".25"/>' +
				'<rect x="14" y="18" width="2" height="9" fill="#555"/><path class="flame" d="M15 0c8 8 8 15 0 19-8-4-8-11 0-19z" fill="#ffb703"/><path class="flame" d="M15 8c3 3 3 6 0 8-3-2-3-5 0-8z" fill="#fff3b0"/>');
		},
		ring: function () {
			return svg('0 0 100 70', '<circle cx="36" cy="38" r="24" fill="none" stroke="#e1b84f" stroke-width="7"/><circle cx="64" cy="38" r="24" fill="none" stroke="#c9a24a" stroke-width="7"/>' +
				'<path d="M50 20l6 8-6 8-6-8z" fill="#dff3ff" stroke="#9fd2f5" stroke-width="2"/>');
		},
		heart: function (c) {
			return svg('0 0 60 54', '<path d="M30 52C8 36 2 24 2 15 2 7 8 2 15 2c6 0 11 3 15 9 4-6 9-9 15-9 7 0 13 5 13 13 0 9-6 21-28 37z" fill="' + c + '"/>');
		},
		star: function (c) {
			return svg('0 0 50 50', '<path d="M25 2l6.2 15.2 16.3 1.2-12.5 10.6 4 15.9L25 36.2 11 44.9l4-15.9L2.5 18.4l16.3-1.2z" fill="' + c + '"/>');
		},
		sparkle: function (c) {
			return svg('0 0 40 40', '<path d="M20 0c1.5 11 8.5 18.5 20 20-11.500 1.500-18.500 9-20 20-1.500-11-8.500-18.500-20-20C11.500 18.500 18.500 11 20 0z" fill="' + c + '"/>');
		},
		cloud: function (c) {
			return svg('0 0 110 60', '<path d="M24 56a20 20 0 0 1-2-40 26 26 0 0 1 50-6 22 22 0 0 1 14 46z" fill="' + c + '"/>');
		},
		drop: function (c) {
			return svg('0 0 40 56', '<path d="M20 2C10 18 2 28 2 38a18 18 0 0 0 36 0C38 28 30 18 20 2z" fill="' + c + '"/><ellipse cx="13" cy="36" rx="3" ry="6" fill="#fff" opacity=".5"/>');
		},
		dove: function (c) {
			return svg('0 0 100 70', '<path d="M6 44c10-2 18-8 26-16 6-6 12-8 20-8 6 0 10 2 14 6l16-8-6 14c-2 12-10 22-26 26-16 4-36 0-44-14z" fill="' + c + '"/>' +
				'<path d="M44 26C40 8 52 0 66 2c-6 6-6 14-6 22z" fill="' + c + '"/><path d="M44 26C40 8 52 0 66 2c-6 6-6 14-6 22z" fill="#000" opacity=".06"/>' +
				'<circle cx="82" cy="20" r="2.200" fill="#333"/><path d="M92 18l8 3-8 3z" fill="#f2a65a"/>');
		},
		petal: function (c) {
			return svg('0 0 30 40', '<path d="M15 2C26 10 30 24 15 38 0 24 4 10 15 2z" fill="' + c + '"/>');
		},
		piece: function (c) {
			return svg('0 0 16 28', '<rect x="2" y="2" width="12" height="24" rx="3" fill="' + c + '"/>');
		}
	};

	// What drifts around inside covers and on the page stage: [art name, colour list]
	var KINDS = {
		balloons: [['balloon', ['#ff6b57', '#ffd23f', '#0c83ff', '#12b886', '#d6458f']], ['piece', ['#ffd23f', '#ff6b57', '#fff']]],
		confetti: [['piece', ['#ff6b57', '#ffd23f', '#12b886', '#0c83ff', '#fff', '#d6458f']], ['star', ['#ffd23f', '#fff']]],
		hearts: [['heart', ['#ff8fb8', '#fff', '#ffb3d1']], ['sparkle', ['#fff', '#ffd23f']]],
		stars: [['star', ['#ffd23f', '#fff']], ['sparkle', ['#fff', '#ffd23f']], ['balloon', ['#12b886', '#0c83ff']]],
		petals: [['petal', ['#e63b6b', '#ff8fb8', '#b3123f']], ['sparkle', ['#f2c14e', '#fff']]],
		sparkle: [['sparkle', ['#f2c14e', '#fff', '#ffe08a']], ['star', ['#f2c14e', '#fff']]],
		clouds: [['cloud', ['#fff']], ['star', ['#ffe08a', '#fff']], ['drop', ['#bfe3ff']]],
		doves: [['dove', ['#fff']], ['cloud', ['#fff']], ['sparkle', ['#fff', '#f2c14e']]],
		blooms: [['petal', ['#ffd6df', '#fff', '#f4a6b8']], ['heart', ['#ffd6df', '#fff']], ['sparkle', ['#c9a24a', '#fff']]]
	};

	function h(tag, cls) { var e = document.createElement(tag); if (cls) e.className = cls; return e; }

	// A layer of slowly floating shapes. Positions are spread evenly so it never looks clumped.
	function decor(kind, count) {
		var set = KINDS[kind] || KINDS.confetti, layer = h('div', 'decor'), n = count || 12;
		for (var i = 0; i < n; i++) {
			var pick = set[i % set.length], cols = pick[1], c = cols[(i * 7 + 3) % cols.length];
			var s = h('span', 'fl fl-' + pick[0]);
			s.style.left = ((i * 100 / n) + (i % 3) * 3) % 96 + '%';
			s.style.setProperty('--y', ((i * 37) % 70 + 6) + '%');
			s.style.setProperty('--d', (6 + (i * 1.7) % 6).toFixed(1) + 's');
			s.style.setProperty('--w', (-(i * 1.3) % 7).toFixed(1) + 's');
			s.style.setProperty('--z', (pick[0] === 'balloon' ? 26 + (i % 3) * 8 : pick[0] === 'cloud' ? 52 : 14 + (i % 4) * 5) + 'px');
			s.innerHTML = ART[pick[0]](c);
			layer.append(s);
		}
		return layer;
	}

	var HERO = {
		BIRTHDAY: function () { return ART.cake('#ff6b57'); },
		DEBUT: function () { return '<div class="hero-pair">' + ART.rose('#c4164f') + ART.candle() + ART.rose('#e63b6b') + '</div>'; },
		WEDDING: function () { return ART.ring(); },
		BAPTISM: function () { return ART.dove('#ffffff'); }
	};
	function hero(type) { var e = h('div', 'hero hero-' + type.toLowerCase()); e.innerHTML = (HERO[type] || HERO.BIRTHDAY)(); return e; }

	// kind = what drifts around; lay = cover layout: band | circle | arch
	var T = [
		{ key: 'bday-sky', for: 'boy', type: 'BIRTHDAY', name: 'Sky Party', lay: 'band', kind: 'balloons', c: { a: '#0c83ff', b: '#6ec1ff', bg: '#eaf4ff', text: '#14162b', accent: '#ffd23f' } },
		{ key: 'bday-sunny', for: 'any', type: 'BIRTHDAY', name: 'Sunny Confetti', lay: 'circle', kind: 'confetti', c: { a: '#ff7a3d', b: '#ffc371', bg: '#fff3e0', text: '#3a1d0b', accent: '#ff3d77' } },
		{ key: 'bday-mint', for: 'any', type: 'BIRTHDAY', name: 'Mint Stars', lay: 'arch', kind: 'stars', c: { a: '#12a37f', b: '#7fe0c3', bg: '#e8fbf4', text: '#0c3a2e', accent: '#ffd23f' } },
		{ key: 'bday-pink', for: 'girl', type: 'BIRTHDAY', name: 'Pink Princess', lay: 'circle', kind: 'hearts', c: { a: '#d6458f', b: '#ff9ccb', bg: '#fff0f7', text: '#4a1233', accent: '#ffd23f' } },
		{ key: 'bday-red', for: 'any', type: 'BIRTHDAY', name: 'Party Red', lay: 'band', kind: 'confetti', c: { a: '#d62828', b: '#ff8a80', bg: '#fff1f0', text: '#3b0d0d', accent: '#ffd23f' } },
		{ key: 'bday-night', for: 'boy', type: 'BIRTHDAY', name: 'Night Rocket', lay: 'band', kind: 'stars', c: { a: '#2b3a8f', b: '#7f95ff', bg: '#eaeeff', text: '#101a4a', accent: '#ffd23f' } },
		{ key: 'bday-lilac', for: 'girl', type: 'BIRTHDAY', name: 'Lilac Dreams', lay: 'arch', kind: 'hearts', c: { a: '#8e5bd6', b: '#d3b8ff', bg: '#f5efff', text: '#2e1a52', accent: '#ffd23f' } },
		{ key: 'debut-plum', for: 'any', type: 'DEBUT', name: 'Plum and Gold', lay: 'arch', kind: 'sparkle', serif: 1, c: { a: '#6a1b9a', b: '#c05bd6', bg: '#f8eefc', text: '#2b0f3d', accent: '#f2c14e' } },
		{ key: 'debut-rose', for: 'girl', type: 'DEBUT', name: 'Rose Garden', lay: 'circle', kind: 'petals', serif: 1, c: { a: '#b3123f', b: '#ff7a9c', bg: '#fff0f2', text: '#4a0d1f', accent: '#f2c14e' } },
		{ key: 'debut-midnight', for: 'any', type: 'DEBUT', name: 'Midnight Gold', lay: 'arch', kind: 'sparkle', serif: 1, c: { a: '#f2c14e', b: '#3a2f8f', bg: '#16132e', text: '#f6e7c1', accent: '#f2c14e', card: 'rgba(255,255,255,.09)' } },
		{ key: 'debut-blush', for: 'girl', type: 'DEBUT', name: 'Blush Pearl', lay: 'band', kind: 'sparkle', serif: 1, c: { a: '#b8587a', b: '#f2b8cb', bg: '#fdf2f5', text: '#46202e', accent: '#d9a441' } },
		{ key: 'debut-crimson', for: 'any', type: 'DEBUT', name: 'Crimson and Gold', lay: 'circle', kind: 'sparkle', serif: 1, c: { a: '#a4161a', b: '#e5626a', bg: '#fff1f1', text: '#3d0a0c', accent: '#f2c14e' } },
		{ key: 'debut-emerald', for: 'boy', type: 'DEBUT', name: 'Emerald Night', lay: 'arch', kind: 'sparkle', serif: 1, c: { a: '#0f6b4b', b: '#5fc4a0', bg: '#eaf7f1', text: '#0b2e22', accent: '#f2c14e' } },
		{ key: 'debut-navy', for: 'boy', type: 'DEBUT', name: 'Royal Navy', lay: 'band', kind: 'sparkle', serif: 1, c: { a: '#1f3a8a', b: '#6f8fe0', bg: '#edf1fc', text: '#0f1d47', accent: '#f2c14e' } },
		{ key: 'wed-sage', type: 'WEDDING', name: 'Sage Garden', lay: 'arch', kind: 'blooms', serif: 1, c: { a: '#2f6b4f', b: '#8fc3a5', bg: '#eef5ef', text: '#1d3328', accent: '#c9a24a' } },
		{ key: 'wed-blush', type: 'WEDDING', name: 'Blush Romance', lay: 'circle', kind: 'petals', serif: 1, c: { a: '#c0657f', b: '#f5c2cf', bg: '#fff4f6', text: '#4b2230', accent: '#c9a24a' } },
		{ key: 'wed-navy', type: 'WEDDING', name: 'Navy and Gold', lay: 'arch', kind: 'sparkle', serif: 1, c: { a: '#d4af5a', b: '#2b3a6b', bg: '#141c3a', text: '#f3e6c4', accent: '#d4af5a', card: 'rgba(255,255,255,.09)' } },
		{ key: 'wed-ivory', type: 'WEDDING', name: 'Ivory Classic', lay: 'band', kind: 'hearts', serif: 1, c: { a: '#8a6a3a', b: '#d8c29a', bg: '#faf6ee', text: '#2b2a28', accent: '#b08d57' } },
		{ key: 'bap-blue', for: 'boy', type: 'BAPTISM', name: 'Little Blessing', lay: 'circle', kind: 'clouds', serif: 1, c: { a: '#4a8fd6', b: '#b9dcff', bg: '#eef6ff', text: '#17314f', accent: '#f4c95d' } },
		{ key: 'bap-pink', for: 'girl', type: 'BAPTISM', name: 'Sweet Angel', lay: 'circle', kind: 'clouds', serif: 1, c: { a: '#d9779b', b: '#ffd0df', bg: '#fff3f7', text: '#4a2233', accent: '#f4c95d' } },
		{ key: 'bap-dove', for: 'any', type: 'BAPTISM', name: 'Gentle Dove', lay: 'arch', kind: 'doves', serif: 1, c: { a: '#5c8a74', b: '#c7e0d2', bg: '#f1f7f3', text: '#22382d', accent: '#c9a24a' } },
		{ key: 'bap-gold', for: 'any', type: 'BAPTISM', name: 'Golden Light', lay: 'band', kind: 'sparkle', serif: 1, c: { a: '#c28f1d', b: '#ffe29a', bg: '#fff9e6', text: '#46350c', accent: '#c28f1d' } }
	];

	// gender 'boy' or 'girl' keeps the looks that suit them plus the neutral ones; empty shows everything.
	function templatesFor(type, gender) { return T.filter(function (t) { return t.type === type && (!gender || !t.for || t.for === 'any' || t.for === gender); }); }
	function find(key, type) {
		for (var i = 0; i < T.length; i++) if (T[i].key === key && T[i].type === type) return T[i];
		return templatesFor(type)[0] || T[0];
	}

	return { art: ART, decor: decor, hero: hero, templates: T, templatesFor: templatesFor, find: find };
})();
