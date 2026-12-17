/*
 * Lumo prototypes — mock catalogue.
 *
 * Everything here is invented and generated from a fixed seed, so every reload shows the
 * same catalogue. No real channel, bouquet, logo or stream URL (AGENTS.md §1): channel
 * names are made-up words, logos are monograms, posters are drawn by art.js.
 */
(function () {
  'use strict';

  function rng(seed) {
    let a = seed >>> 0;
    return function () {
      a |= 0; a = (a + 0x6d2b79f5) | 0;
      let t = Math.imul(a ^ (a >>> 15), 1 | a);
      t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
      return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
    };
  }
  const R = rng(20261216);
  const pick = (list) => list[Math.floor(R() * list.length)];
  const int = (min, max) => min + Math.floor(R() * (max - min + 1));
  const shuffle = (list) => list.map((v) => [R(), v]).sort((x, y) => x[0] - y[0]).map((p) => p[1]);

  // ---- Words used to build invented titles -------------------------------------------
  const NOUNS = ['Marée', 'Cendre', 'Lisière', 'Boussole', 'Falaise', 'Comète', 'Orage', 'Rivage',
    'Verrière', 'Brume', 'Fougère', 'Lanterne', 'Étoile', 'Moisson', 'Ardoise', 'Archipel',
    'Clairière', 'Sentinelle', 'Faille', 'Dune', 'Mascarade', 'Persienne', 'Vigie', 'Aiguille'];
  const NOUNS_M = ['Phare', 'Silence', 'Verger', 'Rempart', 'Labyrinthe', 'Sillage', 'Givre',
    'Carrousel', 'Belvédère', 'Mirage', 'Funambule', 'Signal', 'Rivage', 'Écho', 'Horizon',
    'Passage', 'Brasier', 'Royaume', 'Cratère', 'Quai'];
  const ADJ_F = ['dernière', 'sombre', 'lointaine', 'blanche', 'secrète', 'oubliée', 'immobile',
    'invisible', 'rouge', 'profonde'];
  const ADJ_M = ['dernier', 'grand', 'long', 'petit', 'froid', 'septième', 'dernier', 'vieux',
    'nouvel', 'étrange'];
  const PLACES = ['Valrouge', 'Port-Lune', 'Saint-Orme', 'Brévannes', 'Kerlys', 'Montcalme',
    'Hautefage', 'Isola Bruna', 'Lacombe', 'Novaterre', 'Belcastel', 'Ostrava Nord'];
  const FIRST = ['Élise', 'Malo', 'Inès', 'Basile', 'Nora', 'Gaspard', 'Lina', 'Ruben', 'Maëlle',
    'Octave', 'Selma', 'Jonas', 'Ambre', 'Victor', 'Iris', 'Sacha'];

  function filmTitle() {
    const f = [
      () => `La ${pick(ADJ_F)} ${pick(NOUNS)}`,
      () => `Le ${pick(NOUNS_M)} de ${pick(PLACES)}`,
      () => `${pick(NOUNS)} sur ${pick(PLACES)}`,
      () => `Les ${pick(NOUNS_M)}s`,
      () => `${pick(FIRST)} et le ${pick(NOUNS_M)}`,
      () => `Après la ${pick(NOUNS)}`,
      () => `Le ${pick(ADJ_M)} ${pick(NOUNS_M)}`,
      () => `${pick(NOUNS_M)} ${int(2, 3) === 2 ? 'II' : 'III'}`,
    ];
    return pick(f)();
  }
  function seriesTitle() {
    const f = [
      () => `${pick(PLACES)}`,
      () => `Les ${pick(NOUNS)}s`,
      () => `${pick(NOUNS_M)}`,
      () => `Brigade ${pick(PLACES)}`,
      () => `${pick(FIRST)} & ${pick(FIRST)}`,
      () => `Les Enfants du ${pick(NOUNS_M)}`,
    ];
    return pick(f)();
  }

  const GENRES = ['Drame', 'Comédie', 'Thriller', 'Science-fiction', 'Aventure', 'Animation',
    'Documentaire', 'Policier', 'Romance', 'Fantastique', 'Famille', 'Historique'];
  const SYNOPSIS = [
    'Une nuit de tempête, {p} découvre que le phare abandonné de {l} émet toujours un signal.',
    'Dix ans après avoir quitté {l}, {p} revient pour vendre la maison familiale et tombe sur un secret.',
    'À {l}, une équipe de cartographes disparaît. {p} part sur leurs traces, sans carte ni retour prévu.',
    '{p} hérite d\'un cinéma de quartier qui ne projette qu\'un seul film, chaque soir, à minuit.',
    'Dans une ville où il ne pleut plus, {p} vend des orages en bouteille. Jusqu\'au jour où l\'un s\'échappe.',
    'Deux inconnus coincés dans la dernière gare de {l} refont, le temps d\'une nuit, le trajet de leur vie.',
    '{p}, horlogère à {l}, répare une montre qui avance d\'un jour exactement. Puis d\'une semaine.',
    'Un chef cuisinier sans odorat, une critique sans pitié et un restaurant qui ferme dans trente jours.',
  ];
  const synopsis = () => pick(SYNOPSIS).replace('{p}', pick(FIRST)).replace('{l}', pick(PLACES));

  // ---- Films ---------------------------------------------------------------------------
  const films = [];
  const seen = new Set();
  for (let i = 0; films.length < 240; i++) {
    const title = filmTitle();
    if (seen.has(title)) continue;
    seen.add(title);
    films.push({
      id: 'f' + films.length,
      kind: 'film',
      title,
      year: int(1984, 2026),
      duration: int(78, 165), // minutes
      genres: shuffle(GENRES).slice(0, int(1, 2)),
      rating: (int(52, 92) / 10).toFixed(1),
      hue: int(0, 359),
      shape: int(0, 3),
      synopsis: synopsis(),
      audio: ['Français', 'Anglais'].slice(0, int(1, 2)),
      subtitles: R() > 0.4 ? ['Français', 'Anglais'] : [],
      addedDaysAgo: int(0, 400),
    });
  }

  // ---- Series --------------------------------------------------------------------------
  const series = [];
  const seenS = new Set();
  while (series.length < 60) {
    const title = seriesTitle();
    if (seenS.has(title)) continue;
    seenS.add(title);
    const seasons = [];
    const nSeasons = int(1, 5);
    for (let s = 1; s <= nSeasons; s++) {
      const eps = [];
      const nEps = int(6, 10);
      for (let e = 1; e <= nEps; e++) {
        eps.push({
          id: `${'s' + series.length}-${s}-${e}`,
          season: s,
          number: e,
          title: pick([`Le ${pick(NOUNS_M)}`, `La ${pick(NOUNS)}`, `${pick(FIRST)}`, `Retour à ${pick(PLACES)}`, `Chapitre ${e}`]),
          duration: int(38, 58),
          synopsis: synopsis(),
        });
      }
      seasons.push({ number: s, episodes: eps });
    }
    series.push({
      id: 's' + series.length,
      kind: 'series',
      title,
      year: int(2008, 2026),
      genres: shuffle(GENRES).slice(0, int(1, 2)),
      rating: (int(60, 94) / 10).toFixed(1),
      hue: int(0, 359),
      shape: int(0, 3),
      synopsis: synopsis(),
      seasons,
      addedDaysAgo: int(0, 300),
    });
  }

  // ---- Live channels and guide --------------------------------------------------------
  const CHANNEL_WORDS = ['Zéphyr', 'Basalte', 'Orque', 'Lagune', 'Cobalt', 'Mistral', 'Ardoise',
    'Héliotrope', 'Pavot', 'Quartz', 'Nébule', 'Saphir', 'Grenat', 'Alizé', 'Sirocco', 'Opale',
    'Corail', 'Écume', 'Tilleul', 'Ombelle', 'Lynx', 'Héron', 'Kestrel', 'Martinet', 'Ocelot',
    'Pétrel', 'Fennec', 'Ibis', 'Lotus', 'Cèdre'];
  const GROUPS = [
    { id: 'gen', name: 'Généralistes', suffix: ['', ' 1', ' 2', ' TV'] },
    { id: 'info', name: 'Info', suffix: [' Info', ' Actu', ' 24'] },
    { id: 'sport', name: 'Sport', suffix: [' Sport', ' Sport 2', ' Arena'] },
    { id: 'cine', name: 'Cinéma', suffix: [' Ciné', ' Ciné+', ' Classics'] },
    { id: 'kids', name: 'Jeunesse', suffix: [' Kids', ' Junior'] },
    { id: 'doc', name: 'Découverte', suffix: [' Docs', ' Planète', ' Histoire'] },
    { id: 'music', name: 'Musique', suffix: [' Musique', ' Live'] },
    { id: 'series', name: 'Séries', suffix: [' Séries', ' Fiction'] },
  ];
  const SHOWS = {
    gen: ['Le Journal', 'Jeu : Le Grand Défi', 'Magazine de la semaine', 'Téléfilm', 'Météo', 'Divertissement du soir', 'Les Inventeurs'],
    info: ['Le 18-20', 'Édition spéciale', 'Le Débat', 'Économie en direct', 'Le Point du jour', 'Grand entretien'],
    sport: ['Ligue des Îles : direct', 'Le Mag du sport', 'Tennis : quarts de finale', 'Rugby : avant-match', 'Cyclisme : étape 12', 'Résumés'],
    cine: ['Film du soir', 'Ciné-club', 'Avant-première', 'Coulisses d\'un tournage'],
    kids: ['Les Aventures de Pixel', 'Dessins animés', 'Mini-explorateurs', 'Le Club des curieux'],
    doc: ['Les Routes du sel', 'Océans inconnus', 'Une histoire du feu', 'Villes vues du ciel', 'Le Monde des fourmis'],
    music: ['Live session', 'Top 50', 'Clips non-stop', 'Concert intégral'],
    series: ['Épisode inédit', 'Marathon de saison', 'Série policière', 'Série dramatique'],
  };

  const channels = [];
  let number = 1;
  const usedNames = new Set();
  GROUPS.forEach((g) => {
    const count = g.id === 'gen' ? 26 : int(14, 24);
    for (let i = 0; i < count; i++) {
      let name;
      do { name = pick(CHANNEL_WORDS) + pick(g.suffix); } while (usedNames.has(name));
      usedNames.add(name);
      channels.push({
        id: 'c' + channels.length,
        kind: 'channel',
        number: number++,
        name,
        group: g.id,
        groupName: g.name,
        hue: int(0, 359),
        hd: R() > 0.3,
        hasGuide: R() > 0.12,
      });
    }
  });

  // Programmes for every channel: from 2 days ago to 5 days ahead, 30 to 120 min each.
  const now = new Date();
  const dayStart = new Date(now.getFullYear(), now.getMonth(), now.getDate());
  function guideFor(channel) {
    if (channel._guide) return channel._guide;
    const r = rng(channel.number * 7919);
    const list = [];
    let t = dayStart.getTime() - 2 * 86400000;
    const end = dayStart.getTime() + 6 * 86400000;
    const shows = SHOWS[channel.group];
    while (t < end) {
      const dur = [30, 45, 60, 60, 90, 120][Math.floor(r() * 6)] * 60000;
      list.push({
        start: t,
        end: t + dur,
        title: shows[Math.floor(r() * shows.length)],
        desc: 'Programme fictif du banc Lumo. ' + SYNOPSIS[Math.floor(r() * SYNOPSIS.length)]
          .replace('{p}', FIRST[Math.floor(r() * FIRST.length)]).replace('{l}', PLACES[Math.floor(r() * PLACES.length)]),
      });
      t += dur;
    }
    channel._guide = channel.hasGuide ? list : [];
    return channel._guide;
  }
  function nowOn(channel, at) {
    const t = (at || Date.now());
    return guideFor(channel).find((p) => p.start <= t && p.end > t) || null;
  }
  function nextOn(channel, at) {
    const t = (at || Date.now());
    return guideFor(channel).find((p) => p.start > t) || null;
  }

  // ---- The signed-in account -----------------------------------------------------------
  const account = {
    email: 'camille.demo@exemple.test',
    name: 'Camille',
    devices: [
      { id: 'd1', name: 'Téléviseur du salon', platform: 'Android TV', current: true, lastSeen: 'maintenant' },
      { id: 'd2', name: 'Téléphone de Camille', platform: 'Android', lastSeen: 'il y a 3 h' },
      { id: 'd3', name: 'Navigateur — ordinateur', platform: 'Web', lastSeen: 'hier' },
    ],
  };
  const sources = [
    { id: 'src1', name: 'Mon abonnement', type: 'Xtream Codes', status: 'ready', lastSync: 'il y a 2 h',
      counts: { channels: channels.length, films: films.length, series: series.length } },
    { id: 'src2', name: 'Playlist de secours', type: 'M3U', status: 'ready', lastSync: 'hier',
      counts: { channels: 42, films: 0, series: 0 } },
  ];

  // Watching state: what the account has started, saved and favourited.
  const continueWatching = [
    { item: films[3], positionMin: 52 },
    { item: series[1], episode: series[1].seasons[0].episodes[3], positionMin: 17 },
    { item: films[11], positionMin: 8 },
    { item: series[4], episode: series[4].seasons[Math.min(1, series[4].seasons.length - 1)].episodes[0], positionMin: 31 },
    { item: films[27], positionMin: 96 },
    { item: series[9], episode: series[9].seasons[0].episodes[6], positionMin: 4 },
    { item: films[40], positionMin: 61 },
  ];
  const myList = [films[5], series[2], films[18], films[33], series[7], films[61], series[12], films[74], films[90], series[20]];
  const favoriteChannels = [channels[0], channels[30], channels[2], channels[55], channels[4], channels[71], channels[1], channels[88], channels[103]];
  const recentChannels = [channels[30], channels[0], channels[55], channels[12], channels[140]];

  window.LUMO = {
    films, series, channels, groups: GROUPS, account, sources,
    continueWatching, myList, favoriteChannels, recentChannels,
    guideFor, nowOn, nextOn, genres: GENRES,
    // No video URL: the picture is drawn locally by shared/media.js.
  };
})();
