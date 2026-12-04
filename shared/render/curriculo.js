/*
 * Motor do currículo, comum a Android, iOS e ao teste de ATS (tools/render-gate).
 * Os apps nativos carregam index.html numa WebView e chamam:
 *
 *   Curriculo.chamar('renderizar', payload)    → {"paginas":1,"papel":"A4","margemMm":16,...}  (desenha na página)
 *   Curriculo.chamar('texto', payload)         → {"texto":"..."}                              (exportar/colar)
 *   Curriculo.chamar('verificar', payload)     → {"pontuacao":87,"itens":[{id,nivel,texto}]}  (verificador ATS)
 *   Curriculo.chamar('compararVaga', payload)  → {"percentual":60,"faltando":[],"presentes":[]}
 *
 * payload = { resume, profiles | profile, presets | preset, labels, ui, previa, vaga, nomePais, hoje }
 *   labels: textos do idioma do currículo (chaves "resume.*" sem o prefixo), já com o inglês como reserva
 *   ui:     textos do idioma do app (chaves "ui.*" sem o prefixo), usados nas mensagens do verificador
 * Tudo devolve JSON em texto (mesmo formato no evaluateJavascript do Android e do WKWebView).
 */
(function () {
  'use strict';

  var VERSAO = '1.0';
  var PAPEL = { A4: [210, 297], Letter: [215.9, 279.4] };
  var MARGEM = { classic: 16, modern: 16, compact: 12, tabular: 16, executive: 18 };
  var RTL = ['ar', 'fa', 'he', 'ur'];
  var MM_PX = 96 / 25.4;

  // ---------- utilidades ----------

  function esc(s) {
    return String(s == null ? '' : s).replace(/[&<>"']/g, function (c) {
      return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c];
    });
  }
  function vazio(v) {
    if (v == null) return true;
    if (typeof v === 'string') return v.trim() === '';
    if (Array.isArray(v)) return v.length === 0;
    return false;
  }
  function lista(v) { return Array.isArray(v) ? v : []; }
  function idiomaBase(tag) { return String(tag || 'en').split('-')[0].toLowerCase(); }
  function ehRtl(tag) { return RTL.indexOf(idiomaBase(tag)) >= 0; }

  function formatar(modelo, params) {
    return String(modelo).replace(/\{(\w+)\}/g, function (_, k) { return params && params[k] != null ? params[k] : '{' + k + '}'; });
  }

  /** Perfil de país com os valores padrão aplicados (os apps fazem a mesma mesclagem para o editor). */
  function mesclarPerfil(dados, id) {
    var base = dados['default'] || {};
    var p = lista(dados.profiles).filter(function (x) { return x.id === id; })[0] || lista(dados.profiles)[0] || {};
    var r = {};
    Object.keys(base).forEach(function (k) { r[k] = base[k]; });
    Object.keys(p).forEach(function (k) { r[k] = p[k]; });
    r.fields = {};
    Object.keys(base.fields || {}).forEach(function (k) { r.fields[k] = base.fields[k]; });
    Object.keys(p.fields || {}).forEach(function (k) { r.fields[k] = p.fields[k]; });
    return r;
  }

  function contexto(p) {
    var r = p.resume || {};
    var meta = r.meta || {};
    var perfil = p.profile && p.profile.fields ? p.profile : mesclarPerfil(p.profiles || {}, meta.country);
    var preset = p.preset || lista(p.presets && p.presets.presets).filter(function (x) { return x.id === meta.area; })[0] || {};
    var lang = meta.resumeLanguage || (perfil.languages || ['en'])[0];
    var labels = p.labels || {};
    var ui = p.ui || {};
    var modelo = MARGEM[meta.template] ? meta.template : (perfil.template || 'classic');
    var papel = meta.paper && PAPEL[meta.paper] ? meta.paper : (perfil.paper || 'A4');
    return {
      r: r, meta: meta, perfil: perfil, preset: preset, lang: lang, modelo: modelo, papel: papel,
      hoje: p.hoje || new Date().toISOString().slice(0, 10),
      nomePais: p.nomePais || '',
      t: function (k, params) { return formatar(labels[k] != null ? labels[k] : k, params); },
      u: function (k, params) { return formatar(ui[k] != null ? ui[k] : (labels[k] != null ? labels[k] : k), params); },
      estado: function (campo) { return (perfil.fields || {})[campo] || 'hidden'; },
    };
  }

  function imprime(c, campo, valor) { return c.estado(campo) !== 'hidden' && !vazio(valor); }

  // ---------- datas ----------

  function partes(s) {
    var m = /^(\d{4})(?:-(\d{1,2}))?(?:-(\d{1,2}))?/.exec(String(s || ''));
    return m ? { a: +m[1], m: m[2] ? +m[2] : 0, d: m[3] ? +m[3] : 0 } : null;
  }
  function dataMes(c, s) {
    var x = partes(s);
    if (!x) return String(s || '');
    if (!x.m) return String(x.a);
    if (c.perfil.dateStyle === 'numeric') return (x.m < 10 ? '0' : '') + x.m + '/' + x.a;
    try {
      return new Intl.DateTimeFormat(c.lang, { month: 'short', year: 'numeric', timeZone: 'UTC' }).format(new Date(Date.UTC(x.a, x.m - 1, 15)));
    } catch (e) { return (x.m < 10 ? '0' : '') + x.m + '/' + x.a; }
  }
  function dataCompleta(c, s) {
    var x = partes(s);
    if (!x || !x.d) return dataMes(c, s);
    try {
      return new Intl.DateTimeFormat(c.lang, { day: '2-digit', month: '2-digit', year: 'numeric', timeZone: 'UTC' }).format(new Date(Date.UTC(x.a, x.m - 1, x.d)));
    } catch (e) { return s; }
  }
  function periodo(c, ini, fim, atual) {
    var a = ini ? dataMes(c, ini) : '';
    var b = atual ? c.t('present') : (fim ? dataMes(c, fim) : '');
    if (a && b) return a + ' – ' + b;
    return a || b;
  }
  function meses(s) { var x = partes(s); return x ? x.a * 12 + (x.m || 1) - 1 : null; }

  // ---------- nomes de idioma ----------

  function nomeIdioma(c, valor) {
    var v = String(valor || '').trim();
    if (!/^[a-z]{2,3}(-[A-Za-z0-9]+)?$/.test(v)) return v;
    try {
      var n = new Intl.DisplayNames([c.lang], { type: 'language' }).of(v);
      return n ? n.charAt(0).toLocaleUpperCase(c.lang) + n.slice(1) : v;
    } catch (e) { return v; }
  }
  function nivelIdioma(c, nivel) {
    if (vazio(nivel)) return '';
    var k = 'fluency.' + nivel;
    var t = c.t(k);
    return t === k ? nivel : t;
  }

  // ---------- ordem das seções ----------

  function ordem(c) {
    return ordemSecoes(c.perfil.sectionOrder, c.preset.skillsFirst, c.meta.level);
  }

  /** Ordem do perfil; TI põe competências antes da experiência e estudante põe formação antes. Exportada para o gate. */
  function ordemSecoes(base, skillsFirst, nivel) {
    var o = lista(base).slice();
    function antesDe(sec, alvo) {
      var i = o.indexOf(sec), j = o.indexOf(alvo);
      if (i < 0 || j < 0 || i < j) return;
      o.splice(i, 1);
      o.splice(j, 0, sec);
    }
    if (skillsFirst) antesDe('skills', 'work');
    if (nivel === 'student') antesDe('education', 'work');
    return o;
  }

  // ---------- conteúdo (modelo neutro: HTML e texto saem daqui) ----------

  function contatos(c) {
    var b = c.r.basics || {};
    var loc = b.location || {};
    var local = [loc.city, loc.region].filter(function (x) { return !vazio(x); }).join(', ');
    if (!vazio(loc.countryCode) && c.perfil.id === 'INTL') {
      try { local = [local, new Intl.DisplayNames([c.lang], { type: 'region' }).of(loc.countryCode)].filter(Boolean).join(', '); } catch (e) {}
    }
    var links = lista(b.profiles).map(function (x) { return String(x.url || '').replace(/^https?:\/\/(www\.)?/, '').replace(/\/$/, ''); });
    if (!vazio(b.url)) links.push(String(b.url).replace(/^https?:\/\/(www\.)?/, '').replace(/\/$/, ''));
    return [local, b.phone, b.email].concat(links).filter(function (x) { return !vazio(x); });
  }

  function simNao(c, v) { return v === true ? c.t('yes') : v === false ? c.t('no') : ''; }

  /** Seções como dados: {id, titulo, itens:[{datas, principal, sub, texto, marcadores}], rotuladas:[[rótulo, valor]], linha} */
  function secoes(c) {
    var r = c.r, out = [];
    ordem(c).forEach(function (id) {
      var s = { id: id, titulo: c.t('section.' + id), itens: [], rotuladas: [], paragrafos: [] };
      if (id === 'target') {
        var tg = r.target || {};
        if (!vazio(tg.position)) s.rotuladas.push([c.t('field.position'), tg.position]);
        if (imprime(c, 'salary', tg.salary)) s.rotuladas.push([c.t('field.salary'), tg.salary]);
        if (c.estado('availability') !== 'hidden') {
          if (tg.relocate != null) s.rotuladas.push([c.t('field.relocate'), simNao(c, tg.relocate)]);
          if (tg.travel != null) s.rotuladas.push([c.t('field.travel'), simNao(c, tg.travel)]);
          if (tg.remote != null) s.rotuladas.push([c.t('field.remote'), simNao(c, tg.remote)]);
          if (!vazio(tg.availableFrom)) s.rotuladas.push([c.t('field.availableFrom'), tg.availableFrom]);
        }
      } else if (id === 'summary') {
        var sm = (r.basics || {}).summary;
        if (!vazio(sm)) s.paragrafos = String(sm).split(/\n+/).filter(function (x) { return !vazio(x); });
      } else if (id === 'work' || id === 'volunteer') {
        lista(id === 'work' ? r.work : r.volunteer).forEach(function (w) {
          var empresa = id === 'work' ? w.name : w.organization;
          var cargo = w.position;
          if (vazio(empresa) && vazio(cargo)) return;
          s.itens.push({
            datas: periodo(c, w.startDate, w.endDate, w.current),
            principal: cargo || empresa,
            sub: [cargo ? empresa : '', w.location].filter(function (x) { return !vazio(x); }).join(' · '),
            texto: w.summary, marcadores: lista(w.highlights).filter(function (x) { return !vazio(x); }),
          });
        });
      } else if (id === 'education') {
        lista(r.education).forEach(function (e) {
          if (vazio(e.institution) && vazio(e.area) && vazio(e.studyType)) return;
          var titulo = [e.studyType, e.area].filter(function (x) { return !vazio(x); }).join(', ');
          s.itens.push({
            datas: periodo(c, e.startDate, e.endDate, e.current),
            principal: titulo || e.institution,
            sub: [titulo ? e.institution : '', e.score].filter(function (x) { return !vazio(x); }).join(' · '),
            marcadores: [],
          });
        });
      } else if (id === 'projects') {
        lista(r.projects).forEach(function (pj) {
          if (vazio(pj.name)) return;
          s.itens.push({
            datas: periodo(c, pj.startDate, pj.endDate, false),
            principal: pj.name,
            sub: [String(pj.url || '').replace(/^https?:\/\/(www\.)?/, ''), lista(pj.keywords).join(', ')].filter(function (x) { return !vazio(x); }).join(' · '),
            texto: pj.description, marcadores: lista(pj.highlights).filter(function (x) { return !vazio(x); }),
          });
        });
      } else if (id === 'skills') {
        lista(r.skills).forEach(function (g) {
          var ks = lista(g.keywords).filter(function (x) { return !vazio(x); });
          if (!ks.length) return;
          s.rotuladas.push([g.name || '', ks.join(', ')]);
        });
      } else if (id === 'certificates') {
        lista(r.certificates).forEach(function (ct) {
          if (vazio(ct.name)) return;
          s.itens.push({ datas: ct.date ? dataMes(c, ct.date) : '', principal: ct.name, sub: ct.issuer || '', marcadores: [] });
        });
      } else if (id === 'languages') {
        lista(r.languages).forEach(function (l) {
          if (vazio(l.language)) return;
          s.rotuladas.push([nomeIdioma(c, l.language), nivelIdioma(c, l.fluency)]);
        });
      } else if (id === 'personal') {
        var pe = r.personal || {};
        if (imprime(c, 'birthDate', pe.birthDate)) s.rotuladas.push([c.t('field.birthDate'), dataCompleta(c, pe.birthDate)]);
        if (imprime(c, 'nationality', pe.nationality)) s.rotuladas.push([c.t('field.nationality'), pe.nationality]);
        if (imprime(c, 'maritalStatus', pe.maritalStatus)) s.rotuladas.push([c.t('field.maritalStatus'), c.t('marital.' + pe.maritalStatus)]);
        if (imprime(c, 'gender', pe.gender)) s.rotuladas.push([c.t('field.gender'), c.t('gender.' + pe.gender)]);
        if (imprime(c, 'militaryStatus', pe.militaryStatus)) s.rotuladas.push([c.t('field.militaryStatus'), c.t('military.' + pe.militaryStatus)]);
        if (imprime(c, 'taxId', pe.taxId)) s.rotuladas.push([c.t('field.taxId'), pe.taxId]);
        if (imprime(c, 'drivingLicense', pe.drivingLicense)) s.rotuladas.push([c.t('field.drivingLicense'), pe.drivingLicense]);
        if (imprime(c, 'workAuthorization', pe.workAuthorization)) s.rotuladas.push([c.t('field.workAuthorization'), pe.workAuthorization]);
      }
      if (s.itens.length || s.rotuladas.length || s.paragrafos.length) out.push(s);
    });
    return out;
  }

  function assinatura(c) {
    if (!c.perfil.signatureLine) return null;
    var cidade = ((c.r.basics || {}).location || {}).city || '';
    return { local: [cidade, dataCompleta(c, c.hoje)].filter(function (x) { return !vazio(x); }).join(', '), nome: (c.r.basics || {}).name || '' };
  }

  // ---------- HTML ----------

  function htmlItem(it) {
    var h = '<div class="item"><div class="datas-col">' + esc(it.datas) + '</div><div class="conteudo">';
    h += '<div class="linha1"><span class="principal">' + esc(it.principal) + '</span>' + (it.datas ? '<span class="datas">' + esc(it.datas) + '</span>' : '') + '</div>';
    if (!vazio(it.sub)) h += '<div class="sub">' + esc(it.sub) + '</div>';
    if (!vazio(it.texto)) h += '<p>' + esc(it.texto) + '</p>';
    if (it.marcadores && it.marcadores.length) h += '<ul class="marcadores">' + it.marcadores.map(function (m) { return '<li>' + esc(m) + '</li>'; }).join('') + '</ul>';
    return h + '</div></div>';
  }

  function html(c) {
    var b = c.r.basics || {};
    var h = '';
    if (c.perfil.showDocumentTitle) h += '<div class="titulo-doc">' + esc(c.t('documentTitle')) + '</div>';
    var foto = c.estado('photo') !== 'hidden' && c.meta.showPhoto && !vazio(b.photo) && /^data:image\//.test(b.photo);
    h += '<header class="cabecalho"><div class="ident"><h1 class="nome">' + esc(b.name || '') + '</h1>';
    if (!vazio(b.headline)) h += '<div class="chamada">' + esc(b.headline) + '</div>';
    var ct = contatos(c);
    if (ct.length) h += '<div class="contato">' + ct.map(esc).join(' &nbsp;|&nbsp; ') + '</div>';
    h += '</div>' + (foto ? '<img class="foto" alt="" src="' + esc(b.photo) + '">' : '') + '</header>';
    secoes(c).forEach(function (s) {
      h += '<section class="secao s-' + s.id + '"><h2>' + esc(s.titulo) + '</h2>';
      s.paragrafos.forEach(function (p) { h += '<p class="resumo">' + esc(p) + '</p>'; });
      s.itens.forEach(function (it) { h += htmlItem(it); });
      if (s.id === 'languages') {
        h += '<div class="rotulada">' + s.rotuladas.map(function (x) { return '<b>' + esc(x[0]) + '</b>' + (x[1] ? ' — ' + esc(x[1]) : ''); }).join(' &nbsp;·&nbsp; ') + '</div>';
      } else {
        s.rotuladas.forEach(function (x) {
          h += '<div class="rotulada">' + (x[0] ? '<b>' + esc(x[0]) + ':</b> ' : '') + '<span>' + esc(x[1]) + '</span></div>';
        });
      }
      h += '</section>';
    });
    if (c.perfil.privacyClause) h += '<p class="clausula">' + esc(c.t('privacyClause')) + '</p>';
    var as = assinatura(c);
    if (as) h += '<div class="assinatura"><div>' + esc(as.local) + '</div><div class="traco">' + esc(as.nome) + '</div></div>';
    return h;
  }

  var ajustarPrevia = null;
  if (typeof window.addEventListener === 'function') window.addEventListener('resize', function () { if (ajustarPrevia) ajustarPrevia(); });

  function renderizar(p) {
    var c = contexto(p);
    var dims = PAPEL[c.papel];
    var margem = MARGEM[c.modelo];
    var doc = document.documentElement;
    doc.lang = c.lang;
    doc.dir = ehRtl(c.lang) ? 'rtl' : 'ltr';
    doc.style.setProperty('--margem', margem + 'mm');
    doc.style.setProperty('--largura', (dims[0] - 2 * margem) + 'mm');
    doc.style.setProperty('--altura', dims[1] + 'mm');
    if (!vazio(c.meta.accent) && /^#[0-9a-fA-F]{6}$/.test(c.meta.accent)) doc.style.setProperty('--acento', c.meta.accent);
    var estilo = document.getElementById('pagina') || document.head.appendChild(Object.assign(document.createElement('style'), { id: 'pagina' }));
    estilo.textContent = '@page { size: ' + (c.papel === 'Letter' ? 'letter' : 'A4') + '; margin: ' + margem + 'mm; }';
    document.body.classList.toggle('previa', !!p.previa);
    doc.classList.toggle('previa', !!p.previa);
    var folha = document.getElementById('folha');
    folha.className = 'folha t-' + c.modelo;
    folha.style.transform = '';
    folha.innerHTML = html(c);

    // Páginas: altura do conteúdo ÷ área útil da página (a quebra real pode empurrar um item inteiro: estimativa).
    var util = (dims[1] - 2 * margem) * MM_PX;
    var conteudo = folha.scrollHeight - (p.previa ? 2 * margem * MM_PX : 0);
    var paginas = Math.max(1, Math.ceil((conteudo - 2) / util));
    var quebras = document.getElementById('quebras');
    quebras.innerHTML = '';
    ajustarPrevia = p.previa ? function () {
      // Recalculado também no resize: a WebView pode renderizar antes de saber a largura real.
      // clientWidth: largura da viewport de layout. innerWidth no Chrome Android cresce com o conteúdo mais largo.
      var largura = document.documentElement.clientWidth || window.innerWidth;
      if (!largura) return;
      var escala = Math.min(1, (largura - 16) / folha.offsetWidth);
      // Em RTL a folha (mais larga que a tela) fica presa à direita: a redução parte do canto superior direito.
      var rtl = doc.dir === 'rtl';
      folha.style.transformOrigin = rtl ? 'top right' : 'top left';
      folha.style.transform = 'translate(' + (rtl ? -8 : 8) + 'px, 8px) scale(' + escala + ')';
      document.body.style.height = (folha.offsetHeight * escala + 24) + 'px';
      quebras.innerHTML = '';
      for (var i = 1; i < paginas; i++) {
        var q = document.createElement('div');
        q.className = 'quebra';
        q.style.top = (8 + (margem * MM_PX + util * i) * escala) + 'px';
        q.innerHTML = '<span>' + esc(c.u('preview.pageBreak', { n: i + 1 })) + '</span>';
        quebras.appendChild(q);
      }
    } : null;
    if (ajustarPrevia) ajustarPrevia(); else document.body.style.height = '';
    return { paginas: paginas, papel: c.papel, margemMm: margem, larguraMm: dims[0], alturaMm: dims[1], modelo: c.modelo, rtl: doc.dir === 'rtl' };
  }

  // ---------- texto puro ----------

  function texto(p) {
    var c = contexto(p);
    var b = c.r.basics || {};
    var linhas = [];
    if (c.perfil.showDocumentTitle) linhas.push(c.t('documentTitle').toLocaleUpperCase(c.lang), '');
    linhas.push(b.name || '');
    if (!vazio(b.headline)) linhas.push(b.headline);
    var ct = contatos(c);
    if (ct.length) linhas.push(ct.join(' | '));
    secoes(c).forEach(function (s) {
      linhas.push('', s.titulo.toLocaleUpperCase(c.lang));
      s.paragrafos.forEach(function (x) { linhas.push(x); });
      s.itens.forEach(function (it, i) {
        if (i > 0) linhas.push('');
        linhas.push(it.principal + (it.datas ? ' (' + it.datas + ')' : ''));
        if (!vazio(it.sub)) linhas.push(it.sub);
        if (!vazio(it.texto)) linhas.push(it.texto);
        (it.marcadores || []).forEach(function (m) { linhas.push('• ' + m); });
      });
      s.rotuladas.forEach(function (x) { linhas.push((x[0] ? x[0] + ': ' : '') + x[1]); });
    });
    if (c.perfil.privacyClause) linhas.push('', c.t('privacyClause'));
    var as = assinatura(c);
    if (as) linhas.push('', as.local, as.nome);
    return { texto: linhas.join('\n').replace(/\n{3,}/g, '\n\n').trim() + '\n' };
  }

  // ---------- verificador ATS ----------

  var PRIMEIRA_PESSOA = {
    en: /\b(I|my|me)\b/, pt: /\b(eu|meu|minha)\b/i, es: /\b(yo|mi|mis)\b/i, fr: /\b(je|j'|mon|ma)\b/i,
    de: /\b(ich|mein|meine)\b/i, it: /\b(io|mio|mia)\b/i, nl: /\b(ik|mijn)\b/i, ru: /(^|\s)(я|мой|моя)(\s|$)/i,
  };

  function verificar(p) {
    var c = contexto(p);
    var r = c.r, b = r.basics || {}, pe = r.personal || {}, tg = r.target || {};
    var itens = [];
    function add(id, nivel, params, secao) { itens.push({ id: id, nivel: nivel, secao: secao || null, texto: c.u('ats.' + id, params || {}) }); }
    var pais = c.nomePais;

    if (vazio(b.name)) add('missing_name', 'erro', null, 'basics');
    if (vazio(b.email)) add('missing_email', 'erro', null, 'basics');
    else if (!/^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(b.email)) add('invalid_email', 'erro', null, 'basics');
    if (vazio(b.phone)) add('missing_phone', 'aviso', null, 'basics');
    if (vazio((b.location || {}).city)) add('missing_location', 'dica', null, 'basics');
    if (c.estado('linkedin') === 'recommended' && !lista(b.profiles).some(function (x) { return /linkedin/i.test((x.network || '') + (x.url || '')); }))
      add('missing_linkedin', 'dica', null, 'basics');

    if (vazio(b.summary)) add('missing_summary', c.perfil.id === 'RU' ? 'dica' : 'aviso', null, 'summary');
    else if (String(b.summary).length > 700) add('summary_long', 'dica', null, 'summary');

    var trabalhos = lista(r.work).filter(function (w) { return !vazio(w.name) || !vazio(w.position); });
    if (!trabalhos.length && c.meta.level !== 'student') add('no_work', 'aviso', null, 'work');
    var marcadores = [];
    trabalhos.forEach(function (w) {
      var nome = w.position || w.name;
      if (vazio(w.startDate) || (!w.current && vazio(w.endDate))) add('work_dates', 'aviso', { item: nome }, 'work');
      else if (!w.current && meses(w.endDate) < meses(w.startDate)) add('work_order', 'erro', { item: nome }, 'work');
      var hs = lista(w.highlights).filter(function (x) { return !vazio(x); });
      if (!hs.length && vazio(w.summary)) add('work_no_highlights', 'aviso', { item: nome }, 'work');
      marcadores = marcadores.concat(hs);
    });
    if (marcadores.length >= 3 && marcadores.filter(function (m) { return /\d/.test(m); }).length / marcadores.length < 0.3)
      add('highlight_no_number', 'dica', null, 'work');
    if (marcadores.some(function (m) { return m.length > 240; })) add('highlight_long', 'dica', null, 'work');
    var rx = PRIMEIRA_PESSOA[idiomaBase(c.lang)];
    if (rx && [b.summary || ''].concat(marcadores).some(function (m) { return rx.test(m); })) add('first_person', 'dica', null, 'work');

    if (c.perfil.gapsWarning) {
      var per = trabalhos.concat(lista(r.education)).map(function (w) {
        return { a: meses(w.startDate), b: w.current ? meses(c.hoje) : meses(w.endDate) };
      }).filter(function (x) { return x.a != null && x.b != null; }).sort(function (x, y) { return x.a - y.a; });
      var fim = null;
      per.forEach(function (x) {
        if (fim != null && x.a - fim > 6) add('gap', 'aviso', { from: dataMes(c, Math.floor(fim / 12) + '-' + (fim % 12 + 1)), to: dataMes(c, Math.floor(x.a / 12) + '-' + (x.a % 12 + 1)) }, 'work');
        fim = fim == null ? x.b : Math.max(fim, x.b);
      });
    }

    if (!lista(r.education).some(function (e) { return !vazio(e.institution) || !vazio(e.area); })) add('no_education', 'aviso', null, 'education');
    var ks = 0;
    lista(r.skills).forEach(function (g) { ks += lista(g.keywords).filter(function (x) { return !vazio(x); }).length; });
    if (ks < 5) add('few_skills', 'aviso', { n: ks }, 'skills');
    else if (ks > 35) add('many_skills', 'dica', { n: ks }, 'skills');

    if (c.preset.id === 'it' && !lista(r.projects).length && !lista(b.profiles).some(function (x) { return /github|gitlab/i.test((x.network || '') + (x.url || '')); }))
      add('no_projects', 'dica', null, 'projects');

    // Campos do perfil de país
    var nomes = [];
    var campos = { birthDate: pe.birthDate, nationality: pe.nationality, maritalStatus: pe.maritalStatus, gender: pe.gender, militaryStatus: pe.militaryStatus, taxId: pe.taxId, drivingLicense: pe.drivingLicense, workAuthorization: pe.workAuthorization, salary: tg.salary };
    Object.keys(campos).forEach(function (k) {
      var st = c.estado(k);
      var lbl = c.u('field.' + k);
      if (st === 'hidden' && !vazio(campos[k])) nomes.push(lbl);
      if (st === 'discouraged' && !vazio(campos[k])) add('discouraged_filled', 'dica', { field: lbl, country: pais }, 'personal');
      if (st === 'recommended' && vazio(campos[k])) add('recommended_missing', 'dica', { field: lbl, country: pais }, k === 'salary' ? 'target' : 'personal');
    });
    if (nomes.length) add('field_removed', 'dica', { fields: nomes.join(', '), country: pais }, 'personal');
    if (!vazio(b.photo) && c.meta.showPhoto && c.estado('photo') === 'hidden') add('photo_removed', 'dica', { country: pais }, 'basics');
    if (c.estado('photo') === 'recommended' && (vazio(b.photo) || !c.meta.showPhoto)) add('recommended_missing', 'dica', { field: c.u('field.photo'), country: pais }, 'basics');

    var paginas = typeof document !== 'undefined' && document.getElementById('folha') ? renderizar(p).paginas : (p.paginas || 1);
    var max = c.perfil.maxPages || 2;
    if ((c.perfil.id === 'US' || c.perfil.id === 'CA') && (c.meta.level === 'student' || c.meta.level === 'junior')) max = 1;
    if (c.meta.area !== 'academic' && paginas > max) add('too_many_pages', 'aviso', { n: paginas, max: max }, null);

    var peso = { erro: 15, aviso: 6, dica: 2 };
    var pontos = 100;
    itens.forEach(function (i) { pontos -= peso[i.nivel]; });
    var ordemNivel = { erro: 0, aviso: 1, dica: 2 };
    itens.sort(function (a, b2) { return ordemNivel[a.nivel] - ordemNivel[b2.nivel]; });
    return { pontuacao: Math.max(0, Math.min(100, pontos)), paginas: paginas, itens: itens };
  }

  // ---------- comparar com a vaga ----------

  var VAZIAS = (
    'a an and are as at be by for from has have in is it of on or that the this to was were will with you your we our ' +
    'o a os as de da do das dos e em no na nos nas um uma para por com que se ou ao à seu sua são ser como mais ' +
    'el la los las del y en un una para por con que se o al su sus es ser como más ' +
    'le la les des du de et en un une pour par avec que se au aux sur est être ' +
    'der die das den dem des und in im zu mit für von auf ist sind ein eine einer als oder wir sie ' +
    'il lo la gli le di del della e in un una per con che si al è ' +
    'и в во не на с со по к для от из что как это мы вы или а также ' +
    'requirements responsibilities experience years year work team job role skills knowledge ability strong good ' +
    'requisitos responsabilidades experiência anos vaga empresa conhecimento conhecimentos desejável diferencial ' +
    'experiencia años empresa conocimiento conocimientos ' +
    'erfahrung jahre kenntnisse aufgaben profil ' +
    'опыт работы лет знание знания требования обязанности'
  ).split(/\s+/);

  function normalizar(s) { return String(s || '').toLocaleLowerCase(); }

  /** O termo cercado por algo que não é letra nem número ("java" não casa em "javascript"; "c++" e "node.js" funcionam). */
  function palavraInteira(termo, flags) {
    var t = termo.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
    return new RegExp('(^|[^\\p{L}\\p{N}])' + t + '(?![\\p{L}\\p{N}])', 'u' + (flags || ''));
  }

  function compararVaga(p) {
    var c = contexto(p);
    var vaga = normalizar(p.vaga);
    var cv = normalizar(texto(p).texto);
    if (vazio(vaga)) return { percentual: 0, faltando: [], presentes: [] };
    var cont = {};
    // Termos conhecidos dos presets ("Spring Boot", "Power BI", "CI/CD", "Go"), como palavra inteira: "go" não casa em
    // "google". Os já contados saem da vaga, para "power" e "bi" não virarem termos soltos.
    var conhecidos = [];
    lista(p.presets && p.presets.presets).forEach(function (ps) {
      lista(ps.skillGroups).forEach(function (g) {
        lista(g.suggestions).forEach(function (s) { var n = normalizar(s); if (n.length > 1 && conhecidos.indexOf(n) < 0) conhecidos.push(n); });
      });
    });
    conhecidos.sort(function (a, b) { return b.length - a.length; }).forEach(function (n) {
      var re = palavraInteira(n, 'g');
      var achados = vaga.match(re);
      if (!achados) return;
      cont[n] = (cont[n] || 0) + 2 + achados.length;
      vaga = vaga.replace(re, '$1 ');
    });
    (vaga.match(/[\p{L}\p{N}][\p{L}\p{N}+#.\-]*[\p{L}\p{N}+#]|[\p{L}]/gu) || []).forEach(function (w) {
      if (w.length < 3 && !/[+#]/.test(w)) return;
      if (/^\d+$/.test(w) || VAZIAS.indexOf(w) >= 0) return;
      cont[w] = (cont[w] || 0) + 1;
    });
    var termos = Object.keys(cont).sort(function (a, b) { return cont[b] - cont[a] || b.length - a.length; }).slice(0, 30);
    var presentes = [], faltando = [];
    termos.forEach(function (t) { (palavraInteira(t).test(cv) ? presentes : faltando).push(t); });
    return { percentual: termos.length ? Math.round(100 * presentes.length / termos.length) : 0, faltando: faltando, presentes: presentes };
  }

  var API = { renderizar: renderizar, texto: texto, verificar: verificar, compararVaga: compararVaga };

  window.Curriculo = {
    versao: VERSAO,
    modelos: Object.keys(MARGEM),
    mesclarPerfil: mesclarPerfil,
    ordemSecoes: ordemSecoes,
    chamar: function (nome, payload) {
      try {
        if (!API[nome]) throw new Error('função desconhecida: ' + nome);
        return JSON.stringify(API[nome](typeof payload === 'string' ? JSON.parse(payload) : payload));
      } catch (e) {
        return JSON.stringify({ erro: String(e && e.message || e) });
      }
    },
  };
})();
