'use strict';
/* AutoService · interface web. Página única sem dependências: tudo o que aparece aqui vem da API em /api,
   que chama os mesmos serviços (com as mesmas regras e permissões) usados pelo menu do terminal. */

const app = document.getElementById('app');
const avisos = document.getElementById('avisos');
const FALHOU = Symbol('falhou');
const estado = {
  token: lerSessao(), usuario: null, hoje: null, dias: 0, kpis: {},
  tela: null, telaAnterior: null, render: 0, osAberta: null, verTodas: false,
  filtroContato: 'hoje', filtroTipo: 'todos', filtroPeca: 'todas', periodo: null, clientes: [],
};

function lerSessao() { try { return sessionStorage.getItem('as.token'); } catch (e) { return null; } }
function gravarSessao(t) { try { t ? sessionStorage.setItem('as.token', t) : sessionStorage.removeItem('as.token'); } catch (e) { /* sem armazenamento */ } }

/* ------------------------------------------------------------------ utilidades */

const $ = (s, el = document) => el.querySelector(s);
const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const norm = s => String(s ?? '').toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '');
const fmtBRL = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });
const brl = v => v == null ? '—' : fmtBRL.format(Number(v));
const brlCurto = v => Number(v) >= 1000 ? 'R$ ' + (Number(v) / 1000).toLocaleString('pt-BR', { maximumFractionDigits: 1 }) + ' mil' : brl(v);
const rotuloColuna = v => Number(v) >= 1000 ? (Number(v) / 1000).toLocaleString('pt-BR', { maximumFractionDigits: 1 }) + ' mil' : Math.round(Number(v)).toLocaleString('pt-BR');
const num = v => v == null ? '—' : Number(v).toLocaleString('pt-BR');
const dt = s => { if (!s) return '—'; const [a, m, d] = String(s).slice(0, 10).split('-'); return `${d}/${m}/${a}`; };
const dth = s => s ? `${dt(s)} ${String(s).slice(11, 16)}` : '—';
const MESES = ['jan', 'fev', 'mar', 'abr', 'mai', 'jun', 'jul', 'ago', 'set', 'out', 'nov', 'dez'];
const mesNome = s => `${MESES[+String(s).slice(5, 7) - 1]}/${String(s).slice(2, 4)}`;
const diasEntre = (a, b) => Math.round((Date.parse(String(b).slice(0, 10)) - Date.parse(String(a).slice(0, 10))) / 864e5);
function relativo(d) {
  if (!d || !estado.hoje) return '—';
  const n = diasEntre(estado.hoje, d);
  if (n === 0) return 'hoje';
  if (n === 1) return 'amanhã';
  if (n === -1) return 'ontem';
  return n > 0 ? `em ${n} dias` : `há ${-n} dias`;
}
const iniciais = nome => { const p = String(nome).trim().split(/\s+/); return (p[0][0] + (p.length > 1 ? p[p.length - 1][0] : '')).toUpperCase(); };
const pode = p => !!estado.usuario && estado.usuario.permissoes.includes(p);

const ICONES = {
  menos: '<path d="M5 12h14"/>',
  roteiro: '<path d="M9 6h11M9 12h11M9 18h11"/><path d="M4.5 6h.01M4.5 12h.01M4.5 18h.01"/>',
  diagrama: '<rect x="3" y="3" width="7" height="6" rx="1"/><rect x="14" y="15" width="7" height="6" rx="1"/><rect x="14" y="3" width="7" height="6" rx="1"/><path d="M10 6h4M17.5 9v6"/>',
  painel: '<rect x="3" y="3" width="7" height="9" rx="1.5"/><rect x="14" y="3" width="7" height="5" rx="1.5"/><rect x="14" y="12" width="7" height="9" rx="1.5"/><rect x="3" y="16" width="7" height="5" rx="1.5"/>',
  ordens: '<path d="M14.7 6.3a4 4 0 0 0-5.4 5.4L3 18l3 3 6.3-6.3a4 4 0 0 0 5.4-5.4l-2.5 2.5-2.4-.6-.6-2.4z"/>',
  clientes: '<circle cx="9" cy="8" r="3.5"/><path d="M2.5 20a6.5 6.5 0 0 1 13 0"/><path d="M16 4.5a3.5 3.5 0 0 1 0 7"/><path d="M18 14.5a6.5 6.5 0 0 1 3.5 5.5"/>',
  estoque: '<path d="M21 8l-9-5-9 5 9 5 9-5z"/><path d="M3 8v8l9 5 9-5V8"/><path d="M12 13v8"/>',
  servicos: '<path d="M20.6 13.4l-7.2 7.2a2 2 0 0 1-2.8 0L3 13V3h10l7.6 7.6a2 2 0 0 1 0 2.8z"/><circle cx="7.5" cy="7.5" r="1.5"/>',
  relacionamento: '<path d="M21 12a8 8 0 0 1-11.6 7.1L4 20.5l1.4-5A8 8 0 1 1 21 12z"/><path d="M8.5 12h.01M12 12h.01M15.5 12h.01"/>',
  relatorios: '<path d="M4 20V10M10 20V4M16 20v-7M22 20H2"/>',
  usuarios: '<path d="M12 3l8 3v6c0 4.5-3.4 8.3-8 9-4.6-.7-8-4.5-8-9V6l8-3z"/><circle cx="12" cy="10" r="2.5"/><path d="M8 16.5a4.5 4.5 0 0 1 8 0"/>',
  calendario: '<rect x="3" y="5" width="18" height="16" rx="2"/><path d="M3 10h18M8 3v4M16 3v4"/>',
  sol: '<circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/>',
  lua: '<path d="M21 13A9 9 0 1 1 11 3a7 7 0 0 0 10 10z"/>',
  sair: '<path d="M15 4h3a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-3"/><path d="M10 17l5-5-5-5M15 12H3"/>',
  mais: '<path d="M12 5v14M5 12h14"/>',
  x: '<path d="M18 6L6 18M6 6l12 12"/>',
  busca: '<circle cx="11" cy="11" r="7"/><path d="M20 20l-3.5-3.5"/>',
  carro: '<path d="M3 16v-3l2.2-5.2A2 2 0 0 1 7 6.5h10a2 2 0 0 1 1.8 1.3L21 13v3"/><path d="M3 13h18"/><circle cx="7.5" cy="16.5" r="2"/><circle cx="16.5" cy="16.5" r="2"/>',
  moto: '<circle cx="5.5" cy="16.5" r="3.5"/><circle cx="18.5" cy="16.5" r="3.5"/><path d="M5.5 16.5L9 9h5l4.5 7.5M14 9l-1-3h3"/>',
  caminhao: '<path d="M2 6h11v10H2zM13 10h4l4 4v2h-8"/><circle cx="6" cy="17.5" r="2"/><circle cx="17" cy="17.5" r="2"/>',
  oleo: '<path d="M12 3s6 6.5 6 11a6 6 0 0 1-12 0c0-4.5 6-11 6-11z"/>',
  alerta: '<path d="M10.3 3.9L2.4 18a2 2 0 0 0 1.7 3h15.8a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0z"/><path d="M12 9v4M12 17h.01"/>',
  check: '<path d="M20 6L9 17l-5-5"/>',
  info: '<circle cx="12" cy="12" r="9"/><path d="M12 11v5M12 8h.01"/>',
  dinheiro: '<rect x="2" y="6" width="20" height="12" rx="2"/><circle cx="12" cy="12" r="2.5"/><path d="M6 12h.01M18 12h.01"/>',
  telefone: '<path d="M22 16.9v3a2 2 0 0 1-2.2 2 19.8 19.8 0 0 1-8.6-3.1 19.5 19.5 0 0 1-6-6A19.8 19.8 0 0 1 2.1 4.2 2 2 0 0 1 4.1 2h3a2 2 0 0 1 2 1.7c.1.9.4 1.8.7 2.7a2 2 0 0 1-.5 2.1L8 9.8a16 16 0 0 0 6 6l1.3-1.3a2 2 0 0 1 2.1-.4c.9.3 1.8.6 2.7.7a2 2 0 0 1 1.7 2z"/>',
  copiar: '<rect x="9" y="9" width="12" height="12" rx="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/>',
  lixo: '<path d="M3 6h18M8 6V4h8v2M6 6l1 14h10l1-14"/>',
  editar: '<path d="M12 20h9"/><path d="M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z"/>',
  play: '<path d="M7 4l13 8-13 8z"/>',
  chave: '<circle cx="8" cy="15" r="4"/><path d="M10.8 12.2L20 3M16 7l3 3M18 5l2 2"/>',
  brilho: '<path d="M12 3l1.9 5.1L19 10l-5.1 1.9L12 17l-1.9-5.1L5 10l5.1-1.9z"/><path d="M19 15l.8 2.2L22 18l-2.2.8L19 21l-.8-2.2L16 18l2.2-.8z"/>',
  relogio: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
  menu: '<path d="M4 6h16M4 12h16M4 18h16"/>',
  seta: '<path d="M5 12h14M13 6l6 6-6 6"/>',
  desconto: '<path d="M19 5L5 19"/><circle cx="6.5" cy="6.5" r="2.5"/><circle cx="17.5" cy="17.5" r="2.5"/>',
  usuario: '<circle cx="12" cy="8" r="4"/><path d="M4 21a8 8 0 0 1 16 0"/>',
  garantia: '<path d="M12 3l8 3v6c0 4.5-3.4 8.3-8 9-4.6-.7-8-4.5-8-9V6l8-3z"/><path d="M9 12l2 2 4-4"/>',
  cadeado: '<rect x="4" y="11" width="16" height="10" rx="2"/><path d="M8 11V7a4 4 0 0 1 8 0v4"/>',
  teste: '<path d="M9 3h6M10 3v6L4.5 18.5A2 2 0 0 0 6.2 21.5h11.6a2 2 0 0 0 1.7-3L14 9V3"/><path d="M7 15h10"/>',
  estrela: '<path d="M12 3l2.8 5.7 6.2.9-4.5 4.4 1 6.2L12 17.3 6.5 20.2l1-6.2L3 9.6l6.2-.9z"/>',
  transferir: '<path d="M4 8h14l-4-4M20 16H6l4 4"/>',
};
const ic = (n, cls = '') => `<svg class="ico ${cls}" viewBox="0 0 24 24" aria-hidden="true">${ICONES[n] || ''}</svg>`;
const LOGO = '<svg viewBox="0 0 28 28" aria-hidden="true"><rect width="28" height="28" rx="6" fill="#e8890c"/><path d="M7.5 20 14 8l6.5 12" stroke="#16191f" stroke-width="2.6" fill="none" stroke-linecap="round" stroke-linejoin="round"/><path d="M10.4 15.2h7.2" stroke="#16191f" stroke-width="2.6" stroke-linecap="round"/></svg>';

const STATUS_NOME = { ABERTA: 'Aberta', ORCADA: 'Orçada', APROVADA: 'Aprovada', AGUARDANDO_PECA: 'Aguardando peça', EM_EXECUCAO: 'Em execução', CONCLUIDA: 'Concluída', ENTREGUE: 'Entregue', CANCELADA: 'Cancelada' };
const stat = (s, nome) => `<span class="status" style="--sc:var(--s-${s})">${esc(nome || STATUS_NOME[s])}</span>`;
const tipoIc = t => ({ Carro: 'carro', Moto: 'moto', 'Caminhão': 'caminhao' }[t] || 'carro');
const vazio = (icone, texto) => `<div class="vazio">${ic(icone)}<p>${texto}</p></div>`;
const etqNivel = o => `<span class="etq ${{ VENCIDA: 'perigo', PROXIMA: 'atencao', EM_DIA: 'ok' }[o.nivel] || ''}">${esc(o.nivelNome)}</span>`;
const tipoEtq = c => `<span class="tipo-etq tipo-${c.tipo}">${esc(c.tipoNome)}</span>`;

/* ------------------------------------------------------------------ comunicação com a API */

async function api(metodo, caminho, corpo) {
  const op = { method: metodo, headers: {} };
  if (estado.token) op.headers.Authorization = 'Bearer ' + estado.token;
  if (corpo !== undefined) { op.headers['Content-Type'] = 'application/json'; op.body = JSON.stringify(corpo); }
  let resp;
  try { resp = await fetch(caminho, op); } catch (e) {
    throw { mensagem: 'Não foi possível falar com o servidor. Verifique se o AutoService ainda está rodando no terminal.', tipo: 'Conexão' };
  }
  const texto = await resp.text();
  let dados = null;
  try { dados = texto ? JSON.parse(texto) : null; } catch (e) { dados = { erro: texto }; }
  if (!resp.ok) {
    const erro = { mensagem: (dados && dados.erro) || `Erro ${resp.status}`, tipo: (dados && dados.tipo) || '', status: resp.status };
    if (resp.status === 401 && estado.token && caminho !== '/api/login') { sairLocal(); telaLogin(erro.mensagem); }
    throw erro;
  }
  return dados;
}

function aviso(tipo, html, detalhe) {
  const el = document.createElement('div');
  el.className = 'aviso ' + tipo;
  el.setAttribute('role', tipo === 'erro' ? 'alert' : 'status');
  el.innerHTML = `${ic({ erro: 'alerta', ok: 'check', atencao: 'alerta', info: 'info' }[tipo])}<div class="txt">${html}${detalhe ? `<br><span class="tipo">${esc(detalhe)}</span>` : ''}</div><button aria-label="Fechar aviso">${ic('x')}</button>`;
  el.querySelector('button').onclick = () => el.remove();
  avisos.prepend(el);
  [...avisos.children].slice(3).forEach(x => x.remove());
  setTimeout(() => el.remove(), tipo === 'erro' ? 9000 : 6500);
}

function falha(e) {
  if (e && e.mensagem !== undefined) aviso('erro', esc(e.mensagem), e.tipo);
  else { console.error(e); aviso('erro', 'Erro inesperado na interface: ' + esc(e && e.message || e)); }
}

/** Executa uma chamada; mostra o aviso de sucesso ou a exceção de regra de negócio devolvida pelo servidor. */
async function fazer(fn, ok) {
  try {
    const r = await fn();
    if (ok) aviso('ok', typeof ok === 'function' ? ok(r) : ok);
    return r;
  } catch (e) { falha(e); return FALHOU; }
}

/* ------------------------------------------------------------------ diálogos */

function plano(campos) { return campos.flatMap(c => c.linha ? plano(c.linha) : [c]); }

function campoHTML(c) {
  if (c.linha) return `<div class="linha${c.linha.length}">${c.linha.map(campoHTML).join('')}</div>`;
  const id = 'f-' + c.n, req = c.req ? 'required' : '', val = c.v ?? '';
  let ctl;
  switch (c.t) {
    case 'textarea':
      ctl = `<textarea class="campo" id="${id}" name="${c.n}" ${req} placeholder="${esc(c.ph || '')}">${esc(val)}</textarea>`; break;
    case 'select':
      ctl = `<select class="campo" id="${id}" name="${c.n}" ${req}>${c.op.map(([v, r, des]) => `<option value="${esc(v)}" ${String(v) === String(val) ? 'selected' : ''} ${des ? 'disabled' : ''}>${esc(r)}</option>`).join('')}</select>`; break;
    case 'check':
      return `<label class="check" data-campo="${c.n}"><input type="checkbox" name="${c.n}" ${c.v ? 'checked' : ''}> ${esc(c.r)}</label>`;
    case 'checks':
      return `<fieldset data-campo="${c.n}" style="border:0;padding:0;margin:0"><legend class="rotulo">${esc(c.r)}</legend><div style="display:flex;flex-wrap:wrap;gap:8px 18px">${c.op.map(([v, r]) => `<label class="check"><input type="checkbox" name="${c.n}" value="${esc(v)}" ${(c.v || []).includes(v) ? 'checked' : ''}> ${esc(r)}</label>`).join('')}</div></fieldset>`;
    default:
      ctl = `<input class="campo" id="${id}" name="${c.n}" type="${c.t || 'text'}" value="${esc(val)}" ${req} ${c.min != null ? `min="${c.min}"` : ''} ${c.max != null ? `max="${c.max}"` : ''} step="${c.step || (c.t === 'number' ? 1 : '')}" placeholder="${esc(c.ph || '')}" autocomplete="off">`;
  }
  return `<div data-campo="${c.n}"><label class="rotulo" for="${id}">${esc(c.r)}</label>${ctl}${c.ajuda ? `<div class="ajuda">${c.ajuda}</div>` : ''}</div>`;
}

function valoresBrutos(form, campos) {
  const o = {};
  for (const c of plano(campos)) {
    const els = form.querySelectorAll(`[name="${c.n}"]`);
    if (!els.length) continue;
    if (c.t === 'check') o[c.n] = els[0].checked;
    else if (c.t === 'checks') o[c.n] = [...els].filter(e => e.checked).map(e => e.value);
    else { const x = els[0].value.trim(); o[c.n] = c.t === 'number' ? (x === '' ? undefined : Number(x)) : x; }
  }
  return o;
}

function condicionais(form, campos) {
  const v = valoresBrutos(form, campos);
  for (const c of plano(campos)) {
    if (!c.se) continue;
    const w = form.querySelector(`[data-campo="${c.n}"]`);
    const visivel = !!c.se(v);
    w.classList.toggle('oculto', !visivel);
    w.querySelectorAll('input,select,textarea').forEach(e => { e.disabled = !visivel; });
  }
}

/** Abre um formulário em diálogo; resolve com os valores digitados ou null se cancelado. */
function dialogo({ titulo, texto = '', campos = [], confirmar = 'Confirmar', perigo = false, largo = false, html = '' }) {
  return new Promise(resolve => {
    const anterior = document.activeElement;
    const veu = document.createElement('div');
    veu.className = 'dialogo-veu';
    veu.innerHTML = `<form class="dialogo ${largo ? 'largo' : ''}" role="dialog" aria-modal="true" aria-labelledby="dlg-titulo" novalidate>
      <header><h2 id="dlg-titulo">${esc(titulo)}</h2>${texto ? `<p>${texto}</p>` : ''}</header>
      <div class="corpo grupo">${html}${campos.map(campoHTML).join('')}</div>
      <footer><button type="button" class="btn" data-cancelar>Cancelar</button><button class="btn ${perigo ? 'perigo' : 'prim'}" type="submit">${esc(confirmar)}</button></footer></form>`;
    const form = veu.querySelector('form');
    const tecla = e => { if (e.key === 'Escape') { e.stopPropagation(); fechar(null); } };
    const fechar = v => {
      veu.remove(); document.removeEventListener('keydown', tecla, true);
      if (anterior && anterior.focus) anterior.focus();
      resolve(v);
    };
    document.addEventListener('keydown', tecla, true);
    veu.addEventListener('mousedown', e => { if (e.target === veu) fechar(null); });
    form.querySelector('[data-cancelar]').onclick = () => fechar(null);
    form.addEventListener('input', () => condicionais(form, campos));
    form.addEventListener('change', () => condicionais(form, campos));
    form.onsubmit = e => {
      e.preventDefault();
      if (!form.reportValidity()) return;
      const v = valoresBrutos(form, campos);
      for (const c of plano(campos)) if (c.se && form.querySelector(`[data-campo="${c.n}"]`).classList.contains('oculto')) delete v[c.n];
      fechar(v);
    };
    document.body.append(veu);
    condicionais(form, campos);
    const primeiro = form.querySelector('.corpo input:not([type=checkbox]):not(:disabled),.corpo select,.corpo textarea') || form.querySelector('[type=submit]');
    primeiro.focus();
  });
}

const confirmarAcao = (titulo, texto, confirmar = 'Confirmar', perigo = false) => dialogo({ titulo, texto, confirmar, perigo });

/* ------------------------------------------------------------------ entrada e estrutura */

async function iniciar() {
  try { const t = localStorage.getItem('as.tema'); if (t) document.documentElement.dataset.theme = t; } catch (e) { /* sem armazenamento */ }
  document.addEventListener('click', aoClicar);
  document.addEventListener('change', aoMudar);
  document.addEventListener('input', aoDigitar);
  document.addEventListener('keydown', e => { if (e.key === 'Escape' && estado.osAberta) fecharGaveta(); });
  window.addEventListener('hashchange', () => { if (estado.usuario) renderTela(); });
  Tutorial.iniciar();
  if (estado.token) {
    try {
      const s = await api('GET', '/api/sessao');
      estado.usuario = s.usuario; estado.hoje = s.hoje; estado.dias = s.diasSimulados;
      montarApp(); renderTela(); contadores();
      return;
    } catch (e) { sairLocal(); }
  }
  telaLogin();
}

function sairLocal() { avisos.innerHTML = ''; estado.token = null; estado.usuario = null; estado.osAberta = null; gravarSessao(null); }

async function telaLogin(msg) {
  let st = null;
  try { st = await api('GET', '/api/status'); } catch (e) { msg = msg || e.mensagem; }
  const demo = (st && st.demonstracao) || [];
  const etapasFluxo = ['ABERTA', 'ORCADA', 'APROVADA', 'EM_EXECUCAO', 'CONCLUIDA', 'ENTREGUE'];
  app.innerHTML = `<div class="login">
    <section class="form">
      <div class="marca">${LOGO}<div><b>AutoService</b><small>Gestão de oficina mecânica</small></div></div>
      <form id="f-login" novalidate>
        <div><h2>Acessar o sistema</h2><p class="muted" style="margin-top:4px">Informe seu login e senha.</p></div>
        ${msg ? `<div class="erro" role="alert">${esc(msg)}</div>` : ''}
        <div><label class="rotulo" for="l-login">Login</label><input class="campo" id="l-login" autocomplete="username" required></div>
        <div><label class="rotulo" for="l-senha">Senha</label><input class="campo" id="l-senha" type="password" autocomplete="current-password" required></div>
        <button class="btn prim" style="height:38px">Entrar</button>
      </form>
      <div class="rodape-login"><span>v2.0</span>${st ? `<span>Data do sistema: ${dt(st.hoje)}${st.diasSimulados ? ` (simulada, +${st.diasSimulados} d)` : ''}</span>` : ''}<a href="/diagrama.html" target="_blank" rel="noopener">Diagrama de classes</a><a href="#" data-a="tutorial">Roteiro da demonstração</a></div>
    </section>
    <section class="lado">
      ${demo.length ? `<h3>Acessos de demonstração</h3>
      <div class="cartao demo">${demo.map(d => `<button type="button" data-a="login-demo" data-l="${esc(d.login)}" data-s="${esc(d.senha)}"><span class="avatar">${iniciais(d.nome)}</span><span><b>${esc(d.nome)} · ${esc(d.perfil)}</b><small>${esc(d.resumo)}</small></span><span class="cred">${esc(d.login)} / ${esc(d.senha)}</span></button>`).join('')}</div>` : ''}
      <h3 style="margin-top:10px">Ciclo da ordem de serviço</h3>
      <div class="fluxo">${etapasFluxo.map((e, i) => `${i ? '<i>→</i>' : ''}<span style="--sc:var(--s-${e})">${STATUS_NOME[e]}</span>`).join('')}</div>
    </section></div>`;
  $('#f-login').onsubmit = e => { e.preventDefault(); entrar($('#l-login').value.trim(), $('#l-senha').value); };
  $('#l-login').focus();
}

async function entrar(login, senha) {
  if (!login || !senha) { telaLogin('Informe login e senha.'); return; }
  try {
    const r = await api('POST', '/api/login', { login, senha });
    estado.token = r.token; gravarSessao(r.token); estado.usuario = r.usuario;
    const s = await api('GET', '/api/sessao');
    estado.hoje = s.hoje; estado.dias = s.diasSimulados; estado.telaAnterior = null;
    history.replaceState(null, '', '#/painel');
    montarApp(); renderTela(); contadores();
    aviso('ok', `Olá, <b>${esc(r.usuario.nome.split(' ')[0])}</b>. Você entrou como ${esc(r.usuario.perfil)}.`);
  } catch (e) { telaLogin(e.mensagem); }
}

const TELAS = {
  painel: { t: 'Painel', s: 'O que precisa de atenção hoje', ic: 'painel', f: telaPainel },
  ordens: { t: 'Ordens de serviço', s: 'Quadro por etapa do atendimento', ic: 'ordens', f: telaOrdens, cont: 'osAndamento' },
  clientes: { t: 'Clientes e veículos', s: 'Cadastro, histórico e situação do óleo', ic: 'clientes', f: telaClientes, se: () => pode('GERENCIAR_CLIENTES') || pode('ABRIR_OS') },
  estoque: { t: 'Estoque e compras', s: 'Níveis de peças e pedidos de reposição', ic: 'estoque', f: telaEstoque, cont: 'estoqueCritico', alerta: true },
  servicos: { t: 'Catálogo de serviços', s: 'Preço por tipo de veículo e prazo de retorno', ic: 'servicos', f: telaServicos },
  relacionamento: { t: 'Relacionamento', s: 'Pós-venda, retornos e trocas de óleo', ic: 'relacionamento', f: telaRelacionamento, cont: 'contatosHoje', alerta: true, se: () => pode('RELACIONAMENTO_CLIENTE') || pode('VER_RELATORIOS') },
  relatorios: { t: 'Relatórios', s: 'Faturamento, combinações de serviços e pendências', ic: 'relatorios', f: telaRelatorios, se: () => pode('VER_RELATORIOS') },
  usuarios: { t: 'Usuários', s: 'Perfis e permissões de acesso', ic: 'usuarios', f: telaUsuarios, se: () => pode('GERENCIAR_USUARIOS') },
};

function montarApp() {
  const u = estado.usuario;
  const item = id => { const t = TELAS[id]; if (t.se && !t.se()) return ''; return `<a href="#/${id}" data-nav="${id}">${ic(t.ic)}<span>${t.t}</span>${t.cont ? `<span class="cont oculto" data-cont="${t.cont}" ${t.alerta ? 'data-alerta' : ''}></span>` : ''}</a>`; };
  app.innerHTML = `<div class="app">
    <aside class="lateral" id="lateral">
      <div class="marca">${LOGO}<div><b>AutoService</b><small>Oficina mecânica</small></div></div>
      <nav class="nav" aria-label="Principal">${['painel', 'ordens', 'clientes', 'estoque', 'servicos'].map(item).join('')}
        <div class="nav-sec">Gestão</div>${['relacionamento', 'relatorios', 'usuarios'].map(item).join('')}
        <div class="nav-sec">Documentação</div><a href="/diagrama.html" target="_blank" rel="noopener">${ic('diagrama')}<span>Diagrama de classes</span></a></nav>
      <div class="usuario-box"><span class="avatar">${esc(u.iniciais)}</span><div><b>${esc(u.nome)}</b><small>${esc(u.perfil)} · ${esc(u.login)}</small></div>
        <button class="btn sutil pq icone" data-a="sair" title="Sair" aria-label="Sair">${ic('sair')}</button></div>
    </aside>
    <div class="principal">
      <header class="topo">
        <button class="btn icone menu-btn" data-a="menu" aria-label="Abrir menu">${ic('menu')}</button>
        <div><h1 id="titulo"></h1><div class="sub" id="subtitulo"></div></div>
        <div class="acoes"><button class="btn" data-a="tutorial" title="Roteiro passo a passo da demonstração">${ic('roteiro')}<span>Roteiro</span></button><div class="rel" id="data-box"></div>
          <button class="btn icone" data-a="tema" id="btn-tema" aria-label="Alternar tema claro ou escuro"></button></div>
      </header>
      <main class="conteudo" id="conteudo"></main>
    </div></div>
    <div class="veu" id="veu" data-a="fechar-os"></div>
    <aside class="gaveta" id="gaveta" role="dialog" aria-modal="true" aria-label="Ordem de serviço" aria-hidden="true"></aside>`;
  renderData(); renderTemaBtn();
}

function renderTemaBtn() {
  const b = $('#btn-tema'); if (!b) return;
  b.innerHTML = ic(temaAtual() === 'dark' ? 'sol' : 'lua');
  b.title = temaAtual() === 'dark' ? 'Usar tema claro' : 'Usar tema escuro';
}
const temaAtual = () => document.documentElement.dataset.theme || (matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light');

function renderData() {
  const el = $('#data-box'); if (!el || !estado.hoje) return;
  const sim = estado.dias !== 0;
  el.innerHTML = `<button class="data-chip ${sim ? 'simulada' : ''}" ${pode('SIMULAR_DATA') ? 'data-a="data" aria-haspopup="dialog"' : 'disabled'} title="${pode('SIMULAR_DATA') ? 'Simular a passagem do tempo' : 'Data do sistema'}">${ic('calendario')}<span class="txt">${sim ? 'Simulado · ' : ''}${dt(estado.hoje)}${sim ? ` (+${estado.dias} d)` : ''}</span></button>`;
}

async function contadores() {
  try { aplicarPainel(await api('GET', '/api/painel')); } catch (e) { /* contadores são opcionais */ }
}

function aplicarPainel(d) {
  estado.kpis = d.kpis; estado.hoje = d.hoje; estado.dias = d.diasSimulados;
  renderData();
  document.querySelectorAll('[data-cont]').forEach(el => {
    const n = Number(d.kpis[el.dataset.cont] || 0);
    el.textContent = n;
    el.classList.toggle('oculto', n === 0);
    el.classList.toggle('alerta', n > 0 && el.hasAttribute('data-alerta'));
  });
}

async function renderTela() {
  if (!estado.usuario) return;
  const [, nome = 'painel', p1] = (location.hash || '#/painel').split('/');
  let tela = TELAS[nome] ? nome : 'painel';
  if (TELAS[tela].se && !TELAS[tela].se()) tela = 'painel';
  const def = TELAS[tela];
  const meu = ++estado.render;
  estado.tela = tela;
  document.querySelectorAll('[data-nav]').forEach(a => { if (a.dataset.nav === tela) a.setAttribute('aria-current', 'page'); else a.removeAttribute('aria-current'); });
  $('#titulo').textContent = def.t;
  $('#subtitulo').textContent = def.s;
  $('#lateral').classList.remove('aberta');
  const alvo = $('#conteudo');
  const busca = alvo.querySelector('[data-filtrar]');
  const termo = busca && estado.telaAnterior === tela ? busca.value : '';
  if (estado.telaAnterior !== tela) alvo.innerHTML = '<div class="carregando">Carregando…</div>';
  try {
    const html = await def.f(p1);
    if (meu !== estado.render) return;
    alvo.innerHTML = html;
    const nova = alvo.querySelector('[data-filtrar]');
    if (nova && termo) { nova.value = termo; filtrar(nova); }
  } catch (e) {
    if (meu !== estado.render) return;
    if (!e || e.mensagem === undefined) console.error(e);
    alvo.innerHTML = `<div class="cartao vazio">${ic('alerta')}<p>${esc(e && (e.mensagem || e.message))}</p>${e && e.tipo ? `<p class="mono faint">${esc(e.tipo)}</p>` : ''}<p style="margin-top:12px"><button class="btn" data-a="recarregar">Tentar de novo</button></p></div>`;
  }
  estado.telaAnterior = tela;
}

const recarregar = () => renderTela();
function posAcao() { recarregar(); contadores(); }

/* ------------------------------------------------------------------ eventos */

function aoClicar(ev) {
  const pop = $('.pop-data');
  if (pop && !ev.target.closest('#data-box')) pop.remove();
  const menu = $('.menu-teste .pop:not(.oculto)');
  if (menu && !ev.target.closest('.menu-teste')) menu.classList.add('oculto');
  const el = ev.target.closest('[data-a]');
  if (!el) return;
  const fn = ACOES[el.dataset.a];
  if (!fn) return;
  if (el.tagName === 'BUTTON' || el.getAttribute('href') === '#') ev.preventDefault();
  Promise.resolve(fn(el, ev)).catch(falha);
}

function aoMudar(ev) {
  const el = ev.target.closest('[data-m]');
  if (el && ACOES[el.dataset.m]) Promise.resolve(ACOES[el.dataset.m](el, ev)).catch(falha);
}

function aoDigitar(ev) { if (ev.target.matches('[data-filtrar]')) filtrar(ev.target); }

function filtrar(input) {
  const q = norm(input.value).trim();
  document.querySelectorAll(input.dataset.filtrar).forEach(el => el.classList.toggle('oculto', !!q && !norm(el.dataset.busca).includes(q)));
}

const ACOES = {
  ir: el => { location.hash = el.dataset.h; },
  recarregar: () => recarregar(),
  menu: () => $('#lateral').classList.toggle('aberta'),
  'login-demo': el => entrar(el.dataset.l, el.dataset.s),
  sair: async () => { try { await api('POST', '/api/logout'); } catch (e) { /* já saiu */ } sairLocal(); fecharGaveta(); telaLogin(); },
  tema: () => {
    const novo = temaAtual() === 'dark' ? 'light' : 'dark';
    document.documentElement.dataset.theme = novo;
    try { localStorage.setItem('as.tema', novo); } catch (e) { /* sem armazenamento */ }
    renderTemaBtn();
  },
  data: () => {
    if ($('.pop-data')) { $('.pop-data').remove(); return; }
    $('#data-box').insertAdjacentHTML('beforeend', `<div class="pop-data" role="dialog" aria-label="Simular passagem do tempo">
      <b>Simular passagem do tempo</b>
      <p class="ajuda" style="margin:0">Avança o relógio do sistema para mostrar trocas de óleo vencendo, contatos chegando e boletos atrasando.</p>
      <div class="bts">${[1, 7, 30].map(d => `<button class="btn pq" data-a="simular" data-d="${d}">+${d} dia${d > 1 ? 's' : ''}</button>`).join('')}</div>
      <button class="btn pq" data-a="data-real">${ic('relogio')}Voltar para a data real</button>
      <button class="btn pq perigo" data-a="restaurar">${ic('lixo')}Restaurar dados de demonstração</button></div>`);
  },
  simular: async el => {
    const r = await fazer(() => api('POST', '/api/sistema/simular', { dias: +el.dataset.d }), s => `Relógio avançado: hoje é <b>${dt(s.hoje)}</b> (+${s.diasSimulados} dias). Regras automáticas reaplicadas.`);
    if (r !== FALHOU) { estado.hoje = r.hoje; estado.dias = r.diasSimulados; renderData(); posAcao(); }
  },
  'data-real': async () => {
    const r = await fazer(() => api('POST', '/api/sistema/data-real'), 'Relógio de volta à data real.');
    if (r !== FALHOU) { estado.hoje = r.hoje; estado.dias = r.diasSimulados; renderData(); posAcao(); }
  },
  restaurar: async () => {
    $('.pop-data')?.remove();
    if (!await confirmarAcao('Restaurar dados de demonstração?', 'Apaga tudo o que foi feito e recria clientes, OS, estoque e contatos de exemplo. Útil para recomeçar a apresentação.', 'Restaurar', true)) return;
    const r = await fazer(() => api('POST', '/api/sistema/restaurar'), 'Base de demonstração restaurada.');
    if (r !== FALHOU) { estado.hoje = r.hoje; estado.dias = r.diasSimulados; fecharGaveta(); renderData(); posAcao(); }
  },
  tutorial: () => Tutorial.alternar(),
  os: el => abrirOS(+el.dataset.id),
  'fechar-os': () => fecharGaveta(),
  'nova-os': el => novaOS({ veiculoId: el.dataset.v ? +el.dataset.v : undefined }),
  'oleo-os': el => novaOS({ veiculoId: +el.dataset.v, km: +el.dataset.km || undefined, problema: 'Troca de óleo e filtro (aviso automático do sistema).', servico: 'OLE01' }),
  'ver-todas': el => { estado.verTodas = el.checked; recarregar(); },
};

/* ------------------------------------------------------------------ painel */

function kpi(icone, rot, valor, det, extra = '') {
  return `<div class="cartao kpi"><div class="rot">${ic(icone)}${rot}</div><div class="valor">${valor}</div>${extra}<div class="det">${det}</div></div>`;
}

function colunasMeses(meses) {
  const max = Math.max(...meses.map(m => Number(m.total)), 1);
  return `<div class="colunas" role="img" aria-label="Faturamento dos últimos ${meses.length} meses">${meses.map((m, i) => `<div class="col" title="${mesNome(m.mes)}: ${brl(m.total)} em ${m.quantidade} OS"><em>${rotuloColuna(m.total)}</em><div class="area"><span class="b ${i === meses.length - 1 ? 'atual' : ''}" style="height:${Math.max(2, Number(m.total) / max * 100)}%"></span></div><small>${mesNome(m.mes)}${i === meses.length - 1 ? ' (parcial)' : ''}</small></div>`).join('')}</div>`;
}

function distribuicao(porStatus) {
  const total = porStatus.reduce((s, x) => s + Number(x.quantidade), 0);
  if (!total) return vazio('ordens', 'Nenhuma OS em andamento.');
  return `<div class="barra-fina" style="height:12px;gap:2px;background:transparent">${porStatus.filter(x => x.quantidade > 0).map(x => `<span title="${esc(x.nome)}: ${x.quantidade}" style="width:${x.quantidade / total * 100}%;background:var(--s-${x.status});border-radius:4px"></span>`).join('')}</div>
    <div class="lista" style="margin-top:10px">${porStatus.map(x => `<div class="item" style="padding:7px 0">${stat(x.status, x.nome)}<span style="flex:1"></span><b class="num">${x.quantidade}</b></div>`).join('')}</div>`;
}

function itemContato(c) {
  return `<div class="item"><span class="avatar">${esc(c.cliente.iniciais)}</span><div class="txt"><b>${esc(c.cliente.nome)}</b> ${tipoEtq(c)}<small>${esc(c.titulo)} · ${esc(c.veiculo.modelo)} · previsto ${relativo(c.dataPrevista)}</small></div>
    <div class="acao"><a class="btn pq icone" href="${esc(c.whatsapp)}" target="_blank" rel="noopener" title="Abrir conversa no WhatsApp" aria-label="WhatsApp de ${esc(c.cliente.nome)}">${ic('telefone')}</a></div></div>`;
}

function itemCombo(c) {
  return `<div class="item"><div class="txt"><b>${esc(c.origem.descricao)}</b> <span class="faint">+</span> <b>${esc(c.sugerido.descricao)}</b>
    <small>em ${c.juntos} de ${c.totalOrigem} atendimentos com ${esc(c.origem.descricao.toLowerCase())}</small>
    <div class="barra-fina" style="margin-top:6px"><span style="width:${c.percentual}%;background:var(--cobalto)"></span></div></div><b class="num" style="font-size:16px">${c.percentual}%</b></div>`;
}

function tabelaOS(lista, vazioTxt = 'Nenhuma OS.') {
  if (!lista.length) return vazio('ordens', vazioTxt);
  return `<div class="tabela-wrap"><table><thead><tr><th>OS</th><th>Veículo</th><th>Cliente</th><th>Etapa</th><th class="num">Total</th></tr></thead><tbody>${lista.map(o => `<tr class="clicavel" data-a="os" data-id="${o.id}"><td class="mono nw"><b>${o.numero}</b><span class="sub">${dt(o.abertura)}</span></td><td>${esc(o.veiculo.modelo)} <span class="placa">${esc(o.veiculo.placa)}</span></td><td>${esc(o.cliente.nome)}</td><td>${stat(o.status, o.statusNome)}${o.garantia ? ' <span class="etq cob">Garantia</span>' : ''}</td><td class="num">${brl(o.total)}</td></tr>`).join('')}</tbody></table></div>`;
}

async function telaPainel() {
  const d = await api('GET', '/api/painel');
  aplicarPainel(d);
  const k = d.kpis, fin = k.faturamento30 !== undefined, mec = Array.isArray(d.minhas);
  const contatos = pode('RELACIONAMENTO_CLIENTE') || pode('VER_RELATORIOS');
  const ALERTA_IC = { os: 'ordens', oleo: 'oleo', pagamento: 'dinheiro', estoque: 'estoque', orcamento: 'relogio', contato: 'relacionamento' };
  const kpis = [
    kpi('ordens', 'OS em andamento', k.osAndamento, `${k.aguardandoPeca} aguardando peça`),
    mec ? kpi('usuario', 'Minhas OS', d.minhas.length, `${d.minhas.filter(o => o.status === 'EM_EXECUCAO').length} em execução agora`)
      : contatos ? kpi('relacionamento', 'Contatos para hoje', k.contatosHoje, `Taxa de retorno dos clientes: <b>${k.taxaRetorno}%</b>`) : '',
    kpi('estoque', 'Peças no ponto de reposição', k.estoqueCritico, `${k.pedidosAndamento} pedido(s) de reposição em andamento`),
    fin ? kpi('dinheiro', 'Faturamento · 30 dias', brl(k.faturamento30), `Ticket médio ${brl(k.ticketMedio)}`)
      : kpi('oleo', 'Trocas de óleo vencidas', k.oleoVencido, `${k.oleoProximo} próximas do vencimento`),
  ].join('');
  const alertas = d.alertas.length ? `<div class="alertas">${d.alertas.map(a => `<button class="alerta-item ${a.nivel}" data-a="ir" data-h="#/${a.destino}"><span class="ic">${ic(ALERTA_IC[a.tipo] || 'alerta')}</span><span><b>${esc(a.titulo)}</b><small>${esc(a.texto)}</small></span></button>`).join('')}</div>` : vazio('check', 'Nenhum alerta. Tudo em dia na oficina.');
  return `<div class="kpis">${kpis}</div>
  <div class="grade g-12">
    <section class="cartao c-7"><header><h2>Precisa de atenção</h2><span class="dir faint">${d.alertas.length} alerta(s)</span></header><div class="corpo">${alertas}</div></section>
    <section class="cartao c-5"><header><h2>OS por etapa</h2><span class="dir"><a class="btn pq" href="#/ordens">Abrir quadro ${ic('seta')}</a></span></header><div class="corpo">${distribuicao(d.porStatus)}</div></section>
    ${mec ? `<section class="cartao c-12"><header><h2>Minhas ordens de serviço</h2></header><div class="corpo">${tabelaOS(d.minhas, 'Nenhuma OS atribuída a você.')}</div></section>` : ''}
    ${contatos ? `<section class="cartao c-7"><header><h2>Contatos com clientes para hoje</h2><span class="dir"><a class="btn pq" href="#/relacionamento">Ver todos ${ic('seta')}</a></span></header><div class="corpo">${d.contatos.length ? `<div class="lista">${d.contatos.map(itemContato).join('')}</div>` : vazio('check', 'Nenhum contato pendente para hoje.')}</div></section>` : ''}
    <section class="cartao ${contatos ? 'c-5' : 'c-12'}"><header><h2>Serviços feitos juntos</h2><span class="dir faint">histórico de clientes</span></header><div class="corpo">${d.combos.length ? `<div class="lista">${d.combos.map(itemCombo).join('')}</div>` : vazio('brilho', 'Ainda não há histórico suficiente.')}</div></section>
    ${fin ? `<section class="cartao c-5"><header><h2>Faturamento por mês (R$)</h2></header><div class="corpo">${colunasMeses(d.meses)}</div></section>` : ''}
    <section class="cartao ${fin ? 'c-7' : 'c-12'}"><header><h2>OS recentes</h2></header><div class="corpo" style="padding-top:8px">${tabelaOS(d.ativas, 'Nenhuma OS em andamento.')}</div></section>
  </div>`;
}

/* ------------------------------------------------------------------ quadro de OS */

function cartaoOS(o) {
  const etqs = [
    o.garantia ? '<span class="etq cob">Garantia</span>' : '',
    o.orcamentoVencido ? '<span class="etq perigo">Orçamento vencido</span>' : '',
    o.aguardandoCompensacao ? '<span class="etq atencao">Aguardando compensação</span>' : '',
  ].join('');
  const busca = `${o.numero} ${o.veiculo.placa} ${o.veiculo.modelo} ${o.cliente.nome} ${o.mecanico ? o.mecanico.nome : ''}`;
  return `<button class="os-card" style="--sc:var(--s-${o.status})" data-a="os" data-id="${o.id}" data-busca="${esc(busca)}">
    <div class="l1"><b>${o.numero}</b>${ic(tipoIc(o.veiculo.tipo))}<span>${o.diasAberta === 0 ? 'hoje' : `há ${o.diasAberta} d`}</span></div>
    <div class="modelo">${esc(o.veiculo.modelo)} <span class="placa">${esc(o.veiculo.placa)}</span></div>
    <div class="cli">${esc(o.cliente.nome)}</div>
    ${etqs ? `<div class="etqs">${etqs}</div>` : ''}
    <div class="rodape">${o.mecanico ? `<span class="avatar" title="${esc(o.mecanico.nome)}">${esc(o.mecanico.iniciais)}</span><span class="muted" style="font-size:12.5px">${esc(o.mecanico.nome.split(' ')[0])}</span>` : '<span class="faint" style="font-size:12.5px">Sem mecânico</span>'}<span class="total">${brl(o.total)}</span></div>
  </button>`;
}

async function telaOrdens() {
  const lista = await api('GET', '/api/ordens' + (estado.verTodas ? '?todas=1' : ''));
  const cols = ['ABERTA', 'ORCADA', 'APROVADA', 'AGUARDANDO_PECA', 'EM_EXECUCAO', 'CONCLUIDA'].concat(estado.verTodas ? ['ENTREGUE', 'CANCELADA'] : []);
  return `<div class="ferramentas">
      <label class="busca">${ic('busca')}<input class="campo" type="search" data-filtrar=".os-card" placeholder="Buscar por OS, placa, modelo, cliente ou mecânico" aria-label="Buscar ordens"></label>
      <label class="check"><input type="checkbox" data-m="ver-todas" ${estado.verTodas ? 'checked' : ''}> Mostrar entregues e canceladas</label>
      <span style="flex:1"></span>${pode('ABRIR_OS') ? `<button class="btn prim" data-a="nova-os">${ic('mais')}Nova OS</button>` : ''}
    </div>
    <div class="quadro" style="grid-template-columns:repeat(${cols.length},minmax(224px,1fr))">${cols.map(s => {
    const os = lista.filter(o => o.status === s);
    return `<section class="coluna" style="--sc:var(--s-${s})" aria-label="${STATUS_NOME[s]}"><header><i></i>${STATUS_NOME[s]}<span>${os.length}</span></header>${os.map(cartaoOS).join('') || '<div class="faint" style="padding:14px 6px;font-size:13px;text-align:center">Nenhuma OS</div>'}</section>`;
  }).join('')}</div>`;
}

async function novaOS(pre = {}) {
  const veics = await api('GET', '/api/veiculos');
  const v = await dialogo({
    titulo: 'Nova ordem de serviço', texto: 'A OS começa como <b>Aberta</b>. Em seguida você monta o orçamento com serviços e peças.',
    campos: [
      { n: 'veiculoId', r: 'Veículo', t: 'select', req: true, v: pre.veiculoId, op: [['', 'Selecione o veículo…']].concat(veics.map(x => [x.id, `${x.placa} · ${x.modelo} · ${x.cliente.nome}${x.osAtiva ? ` (já está na ${x.osAtiva.numero})` : ''}`, !!x.osAtiva])) },
      { n: 'km', r: 'Quilometragem na entrada', t: 'number', v: pre.km, min: 0, ajuda: 'Em branco, usa a quilometragem cadastrada do veículo.' },
      { n: 'problema', r: 'Relato do cliente', t: 'textarea', req: true, v: pre.problema, ph: 'Ex.: barulho ao frear, luz do óleo acesa…' },
    ], confirmar: 'Abrir OS',
  });
  if (!v) return;
  const veic = veics.find(x => x.id === +v.veiculoId);
  const os = await fazer(() => api('POST', '/api/ordens', { veiculoId: +v.veiculoId, km: v.km ?? veic.km, problema: v.problema }), o => `<b>${o.numero}</b> aberta para ${esc(o.veiculo.modelo)}.`);
  if (os === FALHOU) return;
  let det = os;
  if (pre.servico) {
    const s = (await api('GET', '/api/servicos')).find(x => x.codigo === pre.servico);
    if (s) { const r = await fazer(() => api('POST', `/api/ordens/${os.id}/servicos`, { servicoId: s.id })); if (r !== FALHOU) det = r; }
  }
  await mostrarOS(det);
  posAcao();
}

/* ------------------------------------------------------------------ gaveta da OS */

function abrirGaveta() {
  const g = $('#gaveta');
  g.classList.add('aberta'); g.setAttribute('aria-hidden', 'false');
  $('#veu').classList.add('aberto');
}

function fecharGaveta() {
  estado.osAberta = null;
  const g = $('#gaveta'); if (!g) return;
  g.classList.remove('aberta'); g.setAttribute('aria-hidden', 'true');
  $('#veu').classList.remove('aberto');
}

async function abrirOS(id) {
  try { await mostrarOS(await api('GET', '/api/ordens/' + id)); } catch (e) { falha(e); }
}

async function mostrarOS(os) {
  const ed = os.acoes.includes('EDITAR_ORCAMENTO');
  const [servicos, pecas, opcoes] = await Promise.all([
    ed ? api('GET', '/api/servicos') : null,
    ed ? api('GET', '/api/pecas') : null,
    os.acoes.includes('PAGAR') ? api('GET', `/api/ordens/${os.id}/pagamento`) : null,
  ]);
  const g = $('#gaveta');
  const rolagem = g.querySelector('.rolagem');
  const topo = estado.osAberta === os.id && rolagem ? rolagem.scrollTop : 0;
  estado.osAberta = os.id;
  estado.osAtual = os;
  g.innerHTML = htmlOS(os, { servicos, pecas, opcoes });
  g.querySelector('.rolagem').scrollTop = topo;
  abrirGaveta();
}

function etapas(os) {
  const ordem = ['ABERTA', 'ORCADA', 'APROVADA', 'EM_EXECUCAO', 'CONCLUIDA', 'ENTREGUE'];
  const nomes = ['Aberta', 'Orçada', 'Aprovada', os.status === 'AGUARDANDO_PECA' ? 'Aguardando peça' : 'Execução', 'Concluída', 'Entregue'];
  const atual = os.status === 'AGUARDANDO_PECA' ? 3 : ordem.indexOf(os.status);
  return `<div class="etapas" aria-label="Etapas da OS">${ordem.map((s, i) => {
    const cls = os.status === 'CANCELADA' ? '' : i < atual || os.status === 'ENTREGUE' ? 'feita' : i === atual ? 'atual' : '';
    return `<div class="etapa ${cls}"><i>${cls === 'feita' ? '✓' : i + 1}</i>${nomes[i]}</div>`;
  }).join('')}</div>`;
}

const REC_IC = { ALERTA: 'alerta', RETORNO: 'relogio', FEITO_JUNTO: 'brilho', POPULAR: 'estrela' };
const REC_NOME = { ALERTA: 'Alerta do veículo', RETORNO: 'Retorno previsto', FEITO_JUNTO: 'Costuma ser feito junto', POPULAR: 'Mais pedido para este tipo' };

function secaoRecs(os) {
  const add = os.acoes.includes('EDITAR_ORCAMENTO'), revisar = os.acoes.includes('REVISAR');
  return `<section class="sec"><h3>${ic('brilho')}Recomendações para este atendimento<span class="dir">pelo histórico da oficina</span></h3><div class="corpo"><div class="recs">${os.recomendacoes.map(r => `
    <div class="rec ${r.tipo}"><span class="ic">${ic(REC_IC[r.tipo])}</span>
      <div class="txt"><b>${esc(r.descricao)}</b> <span class="faint mono" style="font-size:12px">${esc(r.codigo)} · ${REC_NOME[r.tipo]}</span><small>${esc(r.motivo)}</small></div>
      <span class="num" style="font-weight:600">${brl(r.preco)}</span>
      ${add || revisar ? `<button class="btn pq" data-a="${add ? 'os-rec' : 'os-rec-revisar'}" data-id="${r.servicoId}" data-desc="${esc(r.descricao)}">${ic('mais')}Adicionar</button>` : ''}</div>`).join('')}</div>
    ${!add && revisar ? '<p class="ajuda">O orçamento já foi emitido: ao adicionar, ele volta para revisão e precisa ser emitido de novo.</p>' : ''}</div></section>`;
}

function secaoOrcamento(os, x) {
  const ed = os.acoes.includes('EDITAR_ORCAMENTO');
  const linhas = os.itens.map(i => `<tr><td style="width:40px"><span class="tipo ${i.tipo === 'Peça' ? 'peca' : ''}" title="${esc(i.tipo)}">${ic(i.tipo === 'Peça' ? 'estoque' : 'ordens')}</span></td>
    <td>${esc(i.descricao)}<span class="sub"><span class="mono">${esc(i.codigo)}</span>${!i.disponivel ? ' · <b style="color:var(--perigo)">estoque insuficiente</b>' : ''}${i.coberto ? ' · coberto pela garantia' : ''}</span></td>
    <td class="num">${i.quantidade}</td><td class="num">${brl(i.unitario)}</td><td class="num"><b>${brl(i.subtotal)}</b></td>
    ${ed ? `<td style="width:44px"><button class="btn sutil pq icone" data-a="os-remover-item" data-i="${i.indice}" aria-label="Remover ${esc(i.descricao)}" title="Remover item">${ic('lixo')}</button></td>` : ''}</tr>`).join('');
  const tabela = os.itens.length ? `<div class="tabela-wrap"><table class="itens"><thead><tr><th></th><th>Item</th><th class="num">Qtd.</th><th class="num">Unitário</th><th class="num">Subtotal</th>${ed ? '<th></th>' : ''}</tr></thead><tbody>${linhas}</tbody></table></div>` : vazio('ordens', 'Nenhum item ainda. Adicione serviços do catálogo e peças do estoque.');
  const fator = Number(os.veiculo.fator);
  const add = ed ? `<div class="adicionar"><select class="campo" id="add-servico" aria-label="Serviço do catálogo"><option value="">Adicionar serviço do catálogo…</option>${x.servicos.map(s => `<option value="${s.id}">${esc(s.codigo)} · ${esc(s.descricao)} · ${brl(Number(s.precoBase) * fator)}</option>`).join('')}</select><button class="btn" data-a="os-add-servico">${ic('mais')}Serviço</button></div>
    <div class="adicionar peca"><select class="campo" id="add-peca" aria-label="Peça do estoque"><option value="">Adicionar peça do estoque…</option>${x.pecas.map(p => `<option value="${p.id}">${esc(p.codigo)} · ${esc(p.descricao)} · ${brl(p.preco)} · ${p.estoque} em estoque</option>`).join('')}</select><input class="campo" id="add-qtd" type="number" min="1" value="1" aria-label="Quantidade"><button class="btn" data-a="os-add-peca">${ic('mais')}Peça</button></div>
    <p class="ajuda">Mão de obra calculada para ${esc(os.veiculo.tipo.toLowerCase())}${fator !== 1 ? ` (fator ${num(fator)}×)` : ''}. Peças só são baixadas do estoque quando a execução começa.</p>` : '';
  const totais = `<div class="totais"><span class="muted">Subtotal ${brl(os.subtotal)}</span>${Number(os.percentualDesconto) > 0 ? `<span class="muted">Desconto de ${num(os.percentualDesconto)}%${os.descontoPor ? ` autorizado por ${esc(os.descontoPor)}` : ''}: −${brl(os.desconto)}</span>` : ''}<span class="tot">${brl(os.total)}</span>${ed ? `<button class="btn pq sutil" data-a="os-desconto">${ic('desconto')}Aplicar desconto</button>` : ''}</div>`;
  const emissao = os.emitido ? `<p class="ajuda">Emitido em ${dt(os.dataEmissao)} · válido até ${dt(os.validade)}${os.dataAprovacao ? ` · aprovado em ${dt(os.dataAprovacao)}` : ''}</p>` : '';
  return `<section class="sec"><h3>${ic('dinheiro')}Orçamento<span class="dir">${os.especialidades.map(esc).join(' · ')}</span></h3><div class="corpo">${tabela}${add}${totais}${emissao}</div></section>`;
}

function secaoPagamento(os, x) {
  const p = os.pagamento;
  let corpo;
  if (p) {
    corpo = `<div class="caixa-info ${p.confirmado ? 'ok' : 'atencao'}"><div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap"><b>${esc(p.forma)}</b><span class="etq ${p.confirmado ? 'ok' : 'atencao'}">${p.confirmado ? 'Confirmado' : 'Aguardando compensação'}</span>${p.emAtraso ? '<span class="etq perigo">Em atraso</span>' : ''}<b class="num" style="margin-left:auto">${brl(p.valorFinal)}</b></div>
      <span class="muted">${esc(p.detalhe)}${p.bandeira ? ` · ${esc(p.bandeira)}` : ''}</span>${p.linhaDigitavel ? `<span class="mono" style="font-size:12.5px;word-break:break-all">${esc(p.linhaDigitavel)}</span>` : ''}${p.confirmadoEm ? `<small class="muted">Confirmado em ${dth(p.confirmadoEm)}</small>` : ''}</div>`;
  } else if (x.opcoes) {
    corpo = `<div class="opcoes-pag" id="opcoes-pag">${x.opcoes.map((o, i) => `<label class="opcao-pag"><input type="radio" name="forma-pag" value="${o.codigo}" ${i === 0 ? 'checked' : ''}><span class="txt"><b>${esc(o.forma)}</b><small>${esc(o.detalhe)}${o.confirmaNaHora ? '' : ' · confirmado após a compensação'}</small></span><b>${brl(o.valorFinal)}</b></label>`).join('')}</div>
      <div class="linha2" style="margin-top:12px;align-items:end"><div><label class="rotulo" for="bandeira">Bandeira (se cartão)</label><select class="campo" id="bandeira">${['Visa', 'Mastercard', 'Elo', 'Hipercard', 'American Express'].map(b => `<option>${b}</option>`).join('')}</select></div>
      <div style="display:flex;justify-content:flex-end"><button class="btn prim" data-a="os-pagar">${ic('dinheiro')}Registrar pagamento</button></div></div>`;
  } else if (Number(os.total) === 0) {
    corpo = '<p class="muted">Sem cobrança: atendimento coberto pela garantia.</p>';
  } else {
    corpo = '<p class="muted">O pagamento é registrado pela recepção depois que o serviço é concluído.</p>';
  }
  return `<section class="sec"><h3>${ic('dinheiro')}Pagamento</h3><div class="corpo">${corpo}</div></section>`;
}

function secaoHistorico(os) {
  return `<section class="sec"><h3>${ic('relogio')}Histórico<span class="dir">${os.historico.length} registro(s)</span></h3><div class="corpo"><div class="linha-tempo">${[...os.historico].reverse().map(e => `
    <div class="evento ${e.mudanca ? 'mudanca' : ''}"><i></i><div><b>${e.mudanca ? `${esc(e.de || 'Início')} → ${esc(e.para)}` : esc(e.descricao)}</b>${e.mudanca && e.descricao ? `<small>${esc(e.descricao)}</small>` : ''}<small>${dth(e.data)} · ${esc(e.usuario || 'sistema')}</small></div></div>`).join('')}</div></div></section>`;
}

const ACOES_OS = {
  EMITIR: ['Emitir orçamento', 'check', 'prim'], APROVAR: ['Cliente aprovou', 'check', 'prim'], RECUSAR: ['Cliente recusou', 'x', ''],
  REVISAR: ['Revisar orçamento', 'editar', ''], ATRIBUIR: ['Atribuir mecânico', 'usuario', ''],
  INICIAR: ['Iniciar execução', 'play', 'prim'], RETOMAR: ['Retomar execução', 'play', 'prim'], CONCLUIR: ['Concluir serviço', 'check', 'prim'],
  COMPENSAR: ['Confirmar compensação', 'dinheiro', 'prim'], ENTREGAR: ['Entregar veículo', 'chave', 'prim'],
  GARANTIA: ['Acionar garantia', 'garantia', ''], CANCELAR: ['Cancelar OS', 'lixo', 'perigo'],
};
const TESTES = {
  EMITIR: 'Emitir o orçamento', APROVAR: 'Aprovar o orçamento', INICIAR: 'Iniciar a execução',
  CONCLUIR: 'Concluir o serviço', ENTREGAR: 'Entregar o veículo', CANCELAR: 'Cancelar a OS',
};

function barraAcoes(os) {
  const ordem = ['CANCELAR', 'GARANTIA', 'RECUSAR', 'REVISAR', 'ATRIBUIR', 'EMITIR', 'APROVAR', 'INICIAR', 'RETOMAR', 'CONCLUIR', 'COMPENSAR', 'ENTREGAR'];
  const botoes = ordem.filter(a => os.acoes.includes(a)).map(a => { const [r, i, c] = ACOES_OS[a]; return `<button class="btn ${c}" data-a="os-acao" data-acao="${a}">${ic(i)}${r}</button>`; }).join('');
  const testes = Object.keys(TESTES).filter(a => !os.acoes.includes(a));
  const max = Number(estado.usuario.descontoMaximo);
  const menu = `<div class="menu-teste"><button class="btn sutil" data-a="os-teste-menu" aria-haspopup="true" title="Pedir ao sistema uma ação que a regra não permite agora">${ic('teste')}Testar regra</button>
    <div class="pop oculto"><small>O servidor valida e recusa com a exceção da regra:</small>${testes.map(a => `<button data-a="os-teste" data-acao="${a}">${TESTES[a]} agora</button>`).join('')}
    <button data-a="os-teste" data-acao="DESCONTO">Desconto de ${num(max + 5)}% (limite do seu perfil: ${num(max)}%)</button></div></div>`;
  return `<div class="barra-acoes">${menu}<span class="esp"></span>${botoes || '<span class="muted" style="font-size:13.5px">Nenhuma ação para o seu perfil nesta etapa.</span>'}</div>`;
}

function htmlOS(os, x) {
  const v = os.veiculo;
  const cab = `<div class="cab" style="--sc:var(--s-${os.status})">
    <div class="t"><h2>${os.numero}</h2>${stat(os.status, os.statusNome)}${os.garantia ? '<span class="etq cob">Garantia</span>' : ''}${os.orcamentoVencido ? '<span class="etq perigo">Orçamento vencido</span>' : ''}
      <button class="btn sutil icone fechar" data-a="fechar-os" aria-label="Fechar">${ic('x')}</button></div>
    <div class="info"><span>${ic(tipoIc(v.tipo))}<b>${esc(v.modelo)}</b><span class="placa">${esc(v.placa)}</span></span>
      <span>${ic('usuario')}${TELAS.clientes.se() ? `<a href="#/clientes/${os.cliente.id}" data-a="fechar-os">${esc(os.cliente.nome)}</a>` : esc(os.cliente.nome)}</span>
      <span>${ic('relogio')}Aberta ${relativo(os.abertura)} · ${num(os.kmEntrada)} km</span>
      <span>${ic('ordens')}${os.mecanico ? `<b>${esc(os.mecanico.nome)}</b>` : '<span class="faint">Sem mecânico</span>'}</span></div>
    ${etapas(os)}</div>`;
  const secoes = [];
  if (os.status === 'CANCELADA') secoes.push(`<div class="faixa-cancelada">${ic('x')} Cancelada${os.motivoCancelamento ? `: ${esc(os.motivoCancelamento)}` : ''}</div>`);
  secoes.push(`<div class="caixa-info"><span class="rotulo" style="margin:0">Relato do cliente</span>${esc(os.problema)}</div>`);
  if (os.origemGarantia) secoes.push(`<div class="caixa-info atencao">Retorno em garantia da <button class="link" data-a="os" data-id="${os.origemGarantia.id}">${os.origemGarantia.numero}</button>: os itens cobertos saem sem custo.</div>`);
  if (['ABERTA', 'ORCADA'].includes(os.status) && os.recomendacoes.length) secoes.push(secaoRecs(os));
  secoes.push(secaoOrcamento(os, x));
  if (os.pagamento || os.acoes.includes('PAGAR') || os.status === 'CONCLUIDA' || os.status === 'ENTREGUE') secoes.push(secaoPagamento(os, x));
  if (os.garantiaInfo) {
    const g = os.garantiaInfo;
    secoes.push(`<div class="caixa-info ${g.vigente ? 'ok' : ''}"><b>${ic('garantia')} Garantia ${g.vigente ? 'vigente' : 'encerrada'}</b><span class="muted">Até ${dt(g.ate)} ou ${num(g.kmLimite)} km, o que vier primeiro · ${g.acionamentos} acionamento(s)</span></div>`);
  }
  secoes.push(secaoHistorico(os));
  return `${cab}<div class="rolagem">${secoes.join('')}</div>${barraAcoes(os)}`;
}

const idOS = () => estado.osAberta;
const rotaOS = sufixo => `/api/ordens/${idOS()}/${sufixo}`;

async function aplicarOS(r) {
  if (r === FALHOU || r == null) return;
  await mostrarOS(r.os || r);
  posAcao();
}

Object.assign(ACOES, {
  'os-teste-menu': el => el.nextElementSibling.classList.toggle('oculto'),
  'os-teste': async el => {
    el.closest('.pop').classList.add('oculto');
    const a = el.dataset.acao;
    const corpo = { CONCLUIR: { laudo: 'Teste de regra' }, CANCELAR: { motivo: 'Teste de regra' }, DESCONTO: { percentual: Number(estado.usuario.descontoMaximo) + 5 } }[a];
    const caminho = a === 'DESCONTO' ? 'desconto' : a.toLowerCase();
    const r = await fazer(() => api('POST', rotaOS(caminho), corpo), 'O sistema aceitou a ação.');
    await aplicarOS(r);
  },
  'os-acao': el => acaoOS(el.dataset.acao),
  'os-add-servico': async () => {
    const id = $('#add-servico').value;
    if (!id) { aviso('info', 'Escolha um serviço na lista.'); return; }
    await aplicarOS(await fazer(() => api('POST', rotaOS('servicos'), { servicoId: +id }), 'Serviço adicionado ao orçamento.'));
  },
  'os-add-peca': async () => {
    const id = $('#add-peca').value;
    if (!id) { aviso('info', 'Escolha uma peça na lista.'); return; }
    await aplicarOS(await fazer(() => api('POST', rotaOS('pecas'), { pecaId: +id, quantidade: +$('#add-qtd').value || 1 }), 'Peça adicionada ao orçamento.'));
  },
  'os-remover-item': async el => aplicarOS(await fazer(() => api('DELETE', rotaOS('itens/' + el.dataset.i)), 'Item removido.')),
  'os-rec': async el => aplicarOS(await fazer(() => api('POST', rotaOS('servicos'), { servicoId: +el.dataset.id }), `<b>${esc(el.dataset.desc)}</b> adicionado pela recomendação.`)),
  'os-rec-revisar': async el => {
    const v = await dialogo({ titulo: 'Voltar o orçamento para revisão', texto: `Para incluir <b>${esc(el.dataset.desc)}</b>, o orçamento emitido volta para <b>Aberta</b> e deve ser emitido de novo.`, campos: [{ n: 'motivo', r: 'Motivo da revisão', t: 'textarea', req: true, v: `Cliente aceitou a recomendação: ${el.dataset.desc}.` }], confirmar: 'Revisar e adicionar' });
    if (!v) return;
    if (await fazer(() => api('POST', rotaOS('revisar'), v)) === FALHOU) return;
    await aplicarOS(await fazer(() => api('POST', rotaOS('servicos'), { servicoId: +el.dataset.id }), `Orçamento revisado e <b>${esc(el.dataset.desc)}</b> adicionado. Emita o orçamento novamente.`));
  },
  'os-desconto': async () => {
    const max = Number(estado.usuario.descontoMaximo);
    const v = await dialogo({ titulo: 'Aplicar desconto', texto: `Seu perfil (${esc(estado.usuario.perfil)}) autoriza até <b>${num(max)}%</b>. Acima disso o sistema recusa.`, campos: [{ n: 'percentual', r: 'Percentual de desconto', t: 'number', req: true, min: 0, max: 100, step: '0.5', v: estado.osAtual.percentualDesconto || '' }], confirmar: 'Aplicar' });
    if (!v) return;
    await aplicarOS(await fazer(() => api('POST', rotaOS('desconto'), v), `Desconto de ${num(v.percentual)}% aplicado.`));
  },
  'os-pagar': async () => {
    const cod = (document.querySelector('[name=forma-pag]:checked') || {}).value;
    if (!cod) return;
    const corpo = cod.startsWith('CARTAO_') ? { forma: 'CARTAO', parcelas: +cod.slice(7), bandeira: $('#bandeira').value } : { forma: cod };
    await aplicarOS(await fazer(() => api('POST', rotaOS('pagamento'), corpo), r => r.os.pagamento && r.os.pagamento.confirmado ? `Pagamento em ${esc(r.forma)} confirmado.` : `${esc(r.forma)} emitido: aguardando compensação.`));
  },
});

async function acaoOS(cod) {
  const os = estado.osAtual;
  const motivo = (titulo, rotulo, confirmar, perigo = false, v = '') => dialogo({ titulo, campos: [{ n: 'motivo', r: rotulo, t: 'textarea', req: true, v }], confirmar, perigo });
  let r, v;
  switch (cod) {
    case 'EMITIR': r = await fazer(() => api('POST', rotaOS('emitir')), o => `Orçamento emitido. Válido até <b>${dt(o.validade)}</b>.`); break;
    case 'APROVAR': r = await fazer(() => api('POST', rotaOS('aprovar')), 'Aprovação do cliente registrada.'); break;
    case 'RECUSAR':
      if (!(v = await motivo('Cliente recusou o orçamento', 'Motivo da recusa', 'Registrar recusa', true))) return;
      r = await fazer(() => api('POST', rotaOS('recusar'), v), 'Recusa registrada.'); break;
    case 'REVISAR':
      if (!(v = await motivo('Revisar orçamento', 'Motivo da revisão', 'Voltar para revisão'))) return;
      r = await fazer(() => api('POST', rotaOS('revisar'), v), 'Orçamento voltou para edição.'); break;
    case 'CANCELAR':
      if (!(v = await motivo(`Cancelar ${os.numero}?`, 'Motivo do cancelamento', 'Cancelar OS', true))) return;
      r = await fazer(() => api('POST', rotaOS('cancelar'), v), 'OS cancelada.'); break;
    case 'ATRIBUIR': {
      const mecs = await api('GET', '/api/mecanicos');
      v = await dialogo({
        titulo: 'Atribuir mecânico', texto: `Especialidades exigidas: <b>${os.especialidades.map(esc).join(', ') || 'nenhuma'}</b>${os.veiculo.exigePesados ? ' · veículo pesado' : ''}. O sistema confere habilitação e capacidade.`,
        campos: [{ n: 'mecanicoId', r: 'Mecânico', t: 'select', req: true, v: os.mecanico ? os.mecanico.id : '', op: [['', 'Selecione…']].concat(mecs.map(m => [m.id, `${m.nome} · ${m.especialidadesTexto} · ${m.osEmExecucao}/${m.capacidade} em execução${m.habilitadoPesados ? ' · pesados' : ''}`])) }], confirmar: 'Atribuir',
      });
      if (!v) return;
      r = await fazer(() => api('POST', rotaOS('mecanico'), { mecanicoId: +v.mecanicoId }), o => `${esc(o.mecanico.nome)} atribuído(a) à ${o.numero}.`); break;
    }
    case 'INICIAR': case 'RETOMAR':
      r = await fazer(() => api('POST', rotaOS('iniciar')));
      if (r !== FALHOU) {
        if (r.iniciou) aviso('ok', cod === 'RETOMAR' ? 'Peças disponíveis: execução retomada.' : 'Execução iniciada. Peças baixadas do estoque.');
        else aviso('atencao', 'Falta peça no estoque: a OS foi para <b>Aguardando peça</b>.');
        if (r.pedidos.length) aviso('info', `Pedido automático de reposição gerado: ${r.pedidos.map(p => `<b>${p.numero}</b> · ${esc(p.peca.descricao)} (${p.quantidade} un)`).join(', ')}. Veja em Estoque › Pedidos.`);
      }
      break;
    case 'CONCLUIR':
      v = await dialogo({ titulo: 'Concluir serviço', texto: 'O laudo fica no histórico da OS e a garantia começa a contar a partir de agora.', campos: [{ n: 'laudo', r: 'Laudo técnico', t: 'textarea', req: true, ph: 'O que foi feito, peças trocadas, recomendações…' }], confirmar: 'Concluir' });
      if (!v) return;
      r = await fazer(() => api('POST', rotaOS('concluir'), v), 'Serviço concluído. Aguardando pagamento e entrega.'); break;
    case 'COMPENSAR': r = await fazer(() => api('POST', rotaOS('compensar')), 'Compensação confirmada.'); break;
    case 'ENTREGAR':
      r = await fazer(() => api('POST', rotaOS('entregar')));
      if (r !== FALHOU) aviso('ok', `Veículo entregue. ${r.contatos.length ? `${r.contatos.length} contato(s) agendado(s): ${r.contatos.map(c => `<b>${esc(c.titulo)}</b> em ${dt(c.dataPrevista)}`).join('; ')}.` : ''}`);
      break;
    case 'GARANTIA':
      v = await dialogo({ titulo: 'Acionar garantia', texto: 'Abre uma nova OS vinculada a esta. Itens cobertos saem sem custo.', campos: [{ n: 'km', r: 'Quilometragem atual', t: 'number', req: true, min: 0, v: os.veiculo.kmEstimado || os.veiculo.km }, { n: 'problema', r: 'Problema relatado', t: 'textarea', req: true }], confirmar: 'Abrir OS de garantia' });
      if (!v) return;
      r = await fazer(() => api('POST', rotaOS('garantia'), v), o => `Garantia acionada: <b>${o.numero}</b> aberta.`); break;
    default: return;
  }
  await aplicarOS(r);
}

/* ------------------------------------------------------------------ clientes e veículos */

function medidorOleo(o) {
  if (o.nivel === 'SEM_REGISTRO') return `<div class="caixa-info" style="font-size:13px"><b>${ic('oleo')} Óleo sem registro</b><span class="muted">${esc(o.motivo)}</span></div>`;
  const cls = p => p >= 100 ? 'perigo' : p >= 80 ? 'atencao' : '';
  const lin = (r, p) => `<div class="lin"><span>${r}</span><div class="trilho"><span class="${cls(p)}" style="width:${Math.min(100, p)}%"></span></div><b class="num">${p}%</b></div>`;
  return `<div class="medidor"><div style="display:flex;gap:8px;align-items:center;font-size:13px;font-weight:600">${ic('oleo')}Troca de óleo ${etqNivel(o)}</div>${lin('km', o.percentualKm)}${lin('tempo', o.percentualTempo)}<small class="muted" style="font-size:12px">${esc(o.motivo)}</small></div>`;
}

function cartaoVeiculo(v) {
  const r = v.revisao;
  const acoes = [
    pode('ABRIR_OS') && !v.osAtiva ? `<button class="btn pq prim" data-a="nova-os" data-v="${v.id}">${ic('mais')}Abrir OS</button>` : '',
    v.osAtiva ? `<button class="btn pq" data-a="os" data-id="${v.osAtiva.id}">${ic('ordens')}${v.osAtiva.numero} · ${esc(v.osAtiva.statusNome)}</button>` : '',
    pode('GERENCIAR_CLIENTES') ? `<button class="btn pq" data-a="vei-oleo" data-id="${v.id}" data-km="${v.kmEstimado}">${ic('oleo')}Informar troca</button>` : '',
    pode('GERENCIAR_CLIENTES') ? `<button class="btn pq sutil icone" data-a="vei-transferir" data-id="${v.id}" title="Transferir para outro cliente" aria-label="Transferir">${ic('transferir')}</button>` : '',
    pode('GERENCIAR_CLIENTES') ? `<button class="btn pq sutil icone" data-a="vei-remover" data-id="${v.id}" data-p="${esc(v.placa)}" title="Remover veículo" aria-label="Remover">${ic('lixo')}</button>` : '',
  ].join('');
  return `<article class="veic">
    <div class="cab"><span class="ic">${ic(tipoIc(v.tipo))}</span><div><b>${esc(v.modelo)} <span class="placa">${esc(v.placa)}</span></b><small>${esc(v.tipo)} · ${v.ano} · fator de mão de obra ${Number(v.fator).toLocaleString('pt-BR', { minimumFractionDigits: 2 })}</small></div></div>
    <div style="display:flex;gap:16px;flex-wrap:wrap;font-size:13px"><span><span class="muted">Última visita</span> <b>${num(v.km)} km</b></span><span><span class="muted">Estimado hoje</span> <b>${num(v.kmEstimado)} km</b></span></div>
    <div style="font-size:13px;display:flex;gap:8px;align-items:center;flex-wrap:wrap"><span class="muted">Revisão:</span> ${num(r.kmDesde)} de ${num(r.intervalo)} km ${r.vencida ? '<span class="etq perigo">Vencida</span>' : '<span class="etq ok">Em dia</span>'}</div>
    ${medidorOleo(v.oleo)}
    ${acoes ? `<div class="acoes">${acoes}</div>` : ''}
  </article>`;
}

async function telaClientes(idSel) {
  const lista = await api('GET', '/api/clientes');
  estado.clientes = lista;
  const id = idSel ? +idSel : (lista[0] && lista[0].id);
  const c = id ? await api('GET', '/api/clientes/' + id) : null;
  const g = pode('GERENCIAR_CLIENTES');
  const esquerda = `<section class="cartao"><header><h2>Clientes</h2><span class="faint">${lista.length}</span>${g ? `<span class="dir"><button class="btn pq prim" data-a="cli-novo">${ic('mais')}Novo</button></span>` : ''}</header>
    <div class="corpo" style="padding-bottom:6px"><label class="busca" style="max-width:none">${ic('busca')}<input class="campo" type="search" data-filtrar=".cli-btn" placeholder="Nome, CPF ou placa" aria-label="Buscar clientes"></label></div>
    <div class="lista-clientes">${lista.map(x => `<button class="cli-btn" data-a="ir" data-h="#/clientes/${x.id}" ${c && x.id === c.id ? 'aria-current="true"' : ''} data-busca="${esc(`${x.nome} ${x.cpf} ${x.veiculos.map(v => v.placa + ' ' + v.modelo).join(' ')}`)}">
      <span class="avatar">${esc(x.iniciais)}</span><span class="txt"><b>${esc(x.nome)}</b><small>${x.veiculos.map(v => esc(v.modelo)).join(', ') || 'Sem veículos'}</small></span>${x.inadimplente ? '<span class="etq perigo">Em atraso</span>' : ''}</button>`).join('')}</div></section>`;
  if (!c) return `<div class="mestre">${esquerda}<section class="cartao">${vazio('clientes', 'Nenhum cliente cadastrado.')}</section></div>`;
  const ABERTOS = ['PENDENTE', 'CONTATADO'];
  const direita = `<div class="grupo" style="gap:20px">
    <section class="cartao"><div class="corpo" style="padding-top:18px"><div class="cli-cab"><span class="avatar g">${esc(c.iniciais)}</span><div class="txt"><h2>${esc(c.nome)} ${c.inadimplente ? '<span class="etq perigo">Boleto em atraso</span>' : ''}</h2>
      <div class="dados"><span>CPF ${esc(c.cpf)}</span><span>${ic('telefone')} ${esc(c.telefone)}</span>${c.email ? `<span>${esc(c.email)}</span>` : ''}</div></div>
      ${g ? `<div style="display:flex;gap:8px"><button class="btn pq" data-a="cli-editar" data-id="${c.id}">${ic('editar')}Editar</button><button class="btn pq prim" data-a="vei-novo" data-id="${c.id}">${ic('mais')}Veículo</button><button class="btn pq sutil icone" data-a="cli-remover" data-id="${c.id}" data-n="${esc(c.nome)}" aria-label="Remover cliente" title="Remover cliente">${ic('lixo')}</button></div>` : ''}</div></div></section>
    <section class="cartao"><header><h2>Veículos</h2><span class="faint">${c.veiculos.length}</span></header><div class="corpo">${c.veiculos.length ? `<div class="veiculos">${c.veiculos.map(cartaoVeiculo).join('')}</div>` : vazio('carro', 'Nenhum veículo cadastrado.')}</div></section>
    <section class="cartao"><header><h2>Histórico de atendimentos</h2><span class="faint">${c.ordens.length}</span></header><div class="corpo" style="padding-top:8px">${tabelaOS(c.ordens, 'Este cliente ainda não teve atendimentos.')}</div></section>
    <section class="cartao"><header><h2>Contatos programados</h2></header><div class="corpo">${c.contatos.length ? `<div class="lista">${c.contatos.map(l => `<div class="item"><div class="txt"><b>${esc(l.titulo)}</b> ${tipoEtq(l)}<small>${esc(l.veiculo.modelo)} · previsto para ${dt(l.dataPrevista)}${l.osOrigem ? ` · origem ${l.osOrigem.numero}` : ''}${l.osRetorno ? ` · voltou na ${l.osRetorno.numero}` : ''}</small></div><span class="etq ${ABERTOS.includes(l.status) ? (l.vencido ? 'atencao' : 'cob') : l.status === 'RETORNOU' ? 'ok' : ''}">${esc(l.statusNome)}</span></div>`).join('')}</div>` : vazio('relacionamento', 'Nenhum contato programado.')}</div></section>
  </div>`;
  return `<div class="mestre">${esquerda}${direita}</div>`;
}

Object.assign(ACOES, {
  'cli-novo': async () => {
    const v = await dialogo({ titulo: 'Novo cliente', campos: [{ n: 'nome', r: 'Nome completo', req: true }, { linha: [{ n: 'cpf', r: 'CPF', req: true, ph: '000.000.000-00', ajuda: 'O sistema valida os dígitos verificadores.' }, { n: 'telefone', r: 'Telefone (WhatsApp)', req: true, ph: '(84) 99999-9999' }] }, { n: 'email', r: 'E-mail', t: 'email' }], confirmar: 'Cadastrar' });
    if (!v) return;
    const r = await fazer(() => api('POST', '/api/clientes', v), c => `${esc(c.nome)} cadastrado(a).`);
    if (r !== FALHOU) location.hash = '#/clientes/' + r.id;
  },
  'cli-editar': async el => {
    const c = await api('GET', '/api/clientes/' + el.dataset.id);
    const v = await dialogo({ titulo: 'Editar cliente', texto: 'O CPF não pode ser alterado.', campos: [{ n: 'nome', r: 'Nome', req: true, v: c.nome }, { n: 'telefone', r: 'Telefone', req: true, v: c.telefone }, { n: 'email', r: 'E-mail', t: 'email', v: c.email }], confirmar: 'Salvar' });
    if (!v) return;
    if (await fazer(() => api('PUT', '/api/clientes/' + c.id, v), 'Dados atualizados.') !== FALHOU) recarregar();
  },
  'cli-remover': async el => {
    if (!await confirmarAcao(`Remover ${el.dataset.n}?`, 'Só é possível remover clientes sem veículos e sem OS registradas.', 'Remover', true)) return;
    if (await fazer(() => api('DELETE', '/api/clientes/' + el.dataset.id), 'Cliente removido.') !== FALHOU) location.hash = '#/clientes';
  },
  'vei-novo': async el => {
    const hoje = estado.hoje;
    const v = await dialogo({
      titulo: 'Novo veículo', largo: true, texto: 'O tipo define o fator de mão de obra e os intervalos de revisão e de troca de óleo.',
      campos: [
        { linha: [{ n: 'tipo', r: 'Tipo', t: 'select', req: true, v: 'CARRO', op: [['CARRO', 'Carro'], ['MOTO', 'Moto'], ['CAMINHAO', 'Caminhão']] }, { n: 'placa', r: 'Placa', req: true, ph: 'ABC1D23' }, { n: 'ano', r: 'Ano', t: 'number', req: true, min: 1950, max: 2030, v: 2020 }] },
        { linha: [{ n: 'marca', r: 'Marca', req: true }, { n: 'modelo', r: 'Modelo', req: true }] },
        { linha: [{ n: 'km', r: 'Quilometragem atual', t: 'number', req: true, min: 0 }, { n: 'kmRevisao', r: 'Km da última revisão', t: 'number', min: 0, ajuda: 'Em branco: igual ao atual.' }] },
        { linha: [{ n: 'kmOleo', r: 'Km da última troca de óleo', t: 'number', min: 0, ajuda: 'Opcional. Sem isso, o aviso de óleo fica "sem registro".' }, { n: 'dataOleo', r: 'Data da última troca', t: 'date', max: hoje }] },
      ], confirmar: 'Cadastrar veículo',
    });
    if (!v) return;
    const corpo = { ...v, clienteId: +el.dataset.id };
    Object.keys(corpo).forEach(k => { if (corpo[k] === undefined || corpo[k] === '') delete corpo[k]; });
    if (!(corpo.kmOleo !== undefined && corpo.dataOleo)) { delete corpo.kmOleo; delete corpo.dataOleo; }
    if (await fazer(() => api('POST', '/api/veiculos', corpo), x => `${esc(x.modelo)} (${esc(x.placa)}) cadastrado.`) !== FALHOU) recarregar();
  },
  'vei-oleo': async el => {
    const v = await dialogo({ titulo: 'Informar última troca de óleo', texto: 'Use quando a troca foi feita fora da oficina. Trocas feitas aqui (serviço de óleo) são registradas sozinhas ao concluir a OS.', campos: [{ linha: [{ n: 'km', r: 'Quilometragem na troca', t: 'number', req: true, min: 0, v: el.dataset.km }, { n: 'data', r: 'Data da troca', t: 'date', req: true, v: estado.hoje, max: estado.hoje }] }], confirmar: 'Registrar' });
    if (!v) return;
    if (await fazer(() => api('POST', `/api/veiculos/${el.dataset.id}/oleo`, v), x => `Troca registrada. Óleo do ${esc(x.modelo)}: ${esc(x.oleo.nivelNome.toLowerCase())}.`) !== FALHOU) posAcao();
  },
  'vei-transferir': async el => {
    const v = await dialogo({ titulo: 'Transferir veículo', texto: 'O histórico de OS continua com o veículo.', campos: [{ n: 'clienteId', r: 'Novo proprietário', t: 'select', req: true, op: [['', 'Selecione…']].concat(estado.clientes.map(c => [c.id, `${c.nome} · ${c.cpf}`])) }], confirmar: 'Transferir' });
    if (!v) return;
    const r = await fazer(() => api('POST', `/api/veiculos/${el.dataset.id}/transferir`, { clienteId: +v.clienteId }), x => `${esc(x.modelo)} agora é de ${esc(x.cliente.nome)}.`);
    if (r !== FALHOU) location.hash = '#/clientes/' + r.cliente.id;
  },
  'vei-remover': async el => {
    if (!await confirmarAcao(`Remover o veículo ${el.dataset.p}?`, 'Veículos com OS registradas não podem ser removidos.', 'Remover', true)) return;
    if (await fazer(() => api('DELETE', '/api/veiculos/' + el.dataset.id), 'Veículo removido.') !== FALHOU) recarregar();
  },
});

/* ------------------------------------------------------------------ estoque e pedidos de reposição */

function nivel(p) {
  const escala = Math.max(p.estoque, p.minimo * 2, 1);
  const cls = p.estoque === 0 ? 'zero' : p.situacao === 'REPOR' ? 'repor' : '';
  return `<div class="nivel ${cls}" title="${p.estoque} em estoque · mínimo ${p.minimo}"><div class="trilho"><span style="width:${Math.max(p.estoque ? 3 : 0, p.estoque / escala * 100)}%"></span><i style="left:${p.minimo / escala * 100}%"></i></div><small>${p.estoque} un · mínimo ${p.minimo}</small></div>`;
}
const SIT = { SEM_ESTOQUE: ['perigo', 'Sem estoque'], REPOR: ['atencao', 'Repor'], OK: ['ok', 'OK'] };

function cartaoPedido(p) {
  const g = pode('GERENCIAR_ESTOQUE');
  let acoes = '';
  if (g && p.status === 'ABERTA') acoes = `<button class="btn pq prim" data-a="ped-encomendar" data-id="${p.id}">${ic('caminhao')}Encomendar</button><button class="btn pq" data-a="ped-qtd" data-id="${p.id}" data-q="${p.quantidade}">Ajustar qtd.</button><button class="btn pq sutil perigo" data-a="ped-cancelar" data-id="${p.id}">Cancelar</button>`;
  if (g && p.status === 'ENCOMENDADA') acoes = `<button class="btn pq prim" data-a="ped-receber" data-id="${p.id}">${ic('estoque')}Registrar chegada</button><button class="btn pq sutil perigo" data-a="ped-cancelar" data-id="${p.id}">Cancelar</button>`;
  const datas = p.status === 'ENCOMENDADA' ? `Encomendado ${dt(p.encomendadaEm)}${p.encomendadaPor ? ` por ${esc(p.encomendadaPor)}` : ''} · previsão ${dt(p.previsao)}`
    : p.status === 'RECEBIDA' ? `Recebido ${dt(p.recebidaEm)}${p.recebidaPor ? ` por ${esc(p.recebidaPor)}` : ''}`
      : p.status === 'CANCELADA' ? `Cancelado: ${esc(p.motivoCancelamento || '')}` : `Criado ${relativo(p.criadaEm)} · estoque atual ${p.peca.estoque} (mín. ${p.peca.minimo})`;
  return `<article class="pedido"><div class="l1"><b>${p.numero}</b>${p.automatica ? '<span class="etq cob">Automático</span>' : '<span class="etq">Manual</span>'}${p.atrasada ? '<span class="etq perigo">Atrasado</span>' : ''}${['RECEBIDA', 'CANCELADA'].includes(p.status) ? `<span class="etq ${p.status === 'RECEBIDA' ? 'ok' : ''}">${esc(p.statusNome)}</span>` : ''}</div>
    <div class="nome">${esc(p.peca.descricao)} <span class="faint mono" style="font-size:12px">${esc(p.peca.codigo)}</span></div>
    <small><b>${p.quantidade} un</b> × ${brl(p.peca.preco)} = <b>${brl(p.custo)}</b> · ${esc(p.peca.fornecedor || 'fornecedor não informado')}</small>
    <small>${esc(p.motivo)}</small><small>${datas}</small>${acoes ? `<div class="acoes">${acoes}</div>` : ''}</article>`;
}

async function telaEstoque(aba) {
  const [pecas, pedidos] = await Promise.all([api('GET', '/api/pecas'), api('GET', '/api/compras')]);
  aba = aba === 'pedidos' ? 'pedidos' : 'pecas';
  const g = pode('GERENCIAR_ESTOQUE');
  const ativos = pedidos.filter(p => p.status === 'ABERTA' || p.status === 'ENCOMENDADA');
  const abas = `<div class="abas" role="tablist"><button role="tab" aria-selected="${aba === 'pecas'}" data-a="ir" data-h="#/estoque">${ic('estoque')}Peças <span class="cont">${pecas.length}</span></button><button role="tab" aria-selected="${aba === 'pedidos'}" data-a="ir" data-h="#/estoque/pedidos">${ic('caminhao')}Pedidos de reposição <span class="cont">${ativos.length}</span></button></div>`;
  const regra = `<div class="regra">${ic('info')}<span><b>Regra de reposição:</b> quando uma peça chega ao estoque mínimo, ou quando uma OS precisa de mais do que há em estoque, o sistema cria sozinho um pedido de compra (sem duplicar). Ao registrar a chegada, o estoque sobe e as OS que aguardavam a peça podem ser retomadas.</span></div>`;
  if (aba === 'pecas') {
    const f = estado.filtroPeca;
    const lista = pecas.filter(p => f === 'todas' || (f === 'repor' ? p.situacao !== 'OK' : p.situacao === 'OK'));
    const repor = pecas.filter(p => p.situacao !== 'OK').length;
    return `${abas}${regra}<div class="ferramentas"><label class="busca">${ic('busca')}<input class="campo" type="search" data-filtrar=".linha-peca" placeholder="Código, descrição, categoria ou fornecedor" aria-label="Buscar peças"></label>
      <div class="segmentos" role="group" aria-label="Filtrar por situação">${[['todas', `Todas (${pecas.length})`], ['repor', `Repor (${repor})`], ['ok', `OK (${pecas.length - repor})`]].map(([v, r]) => `<button data-a="filtro-peca" data-v="${v}" aria-pressed="${f === v}">${r}</button>`).join('')}</div>
      <span style="flex:1"></span>${g ? `<button class="btn" data-a="ped-novo">${ic('caminhao')}Pedido manual</button><button class="btn prim" data-a="peca-nova">${ic('mais')}Nova peça</button>` : ''}</div>
      <section class="cartao"><div class="tabela-wrap"><table><thead><tr><th>Código</th><th>Peça</th><th class="num">Preço</th><th>Nível</th><th>Situação</th><th>Pedido</th>${g ? '<th></th>' : ''}</tr></thead><tbody>${lista.map(p => `
        <tr class="linha-peca" data-busca="${esc(`${p.codigo} ${p.descricao} ${p.categoria || ''} ${p.fornecedor || ''}`)}"><td class="mono nw">${esc(p.codigo)}</td><td><b>${esc(p.descricao)}</b><span class="sub">${esc(p.categoria || 'Sem categoria')} · ${esc(p.fornecedor || 'Sem fornecedor')}</span></td><td class="num">${brl(p.preco)}</td><td>${nivel(p)}</td>
        <td><span class="etq ${SIT[p.situacao][0]}">${SIT[p.situacao][1]}</span></td>
        <td>${p.pedido ? `<button class="etq cob" style="cursor:pointer" data-a="ir" data-h="#/estoque/pedidos">${p.pedido.numero} · ${esc(p.pedido.statusNome)}</button>` : '<span class="faint">—</span>'}</td>
        ${g ? `<td class="nw"><button class="btn pq" data-a="peca-repor" data-id="${p.id}" data-d="${esc(p.descricao)}" data-s="${p.sugestao}">${ic('mais')}Entrada</button> <button class="btn pq sutil icone" data-a="peca-editar" data-id="${p.id}" title="Editar" aria-label="Editar ${esc(p.descricao)}">${ic('editar')}</button><button class="btn pq sutil icone" data-a="peca-inventario" data-id="${p.id}" data-e="${p.estoque}" data-d="${esc(p.descricao)}" title="Ajustar inventário" aria-label="Inventário">${ic('check')}</button><button class="btn pq sutil icone" data-a="peca-remover" data-id="${p.id}" data-d="${esc(p.descricao)}" title="Remover" aria-label="Remover">${ic('lixo')}</button></td>` : ''}</tr>`).join('')}</tbody></table></div>${lista.length ? '' : vazio('check', 'Nenhuma peça nesta situação.')}</section>`;
  }
  const finais = pedidos.filter(p => !ativos.includes(p)).sort((a, b) => String(b.recebidaEm || b.criadaEm).localeCompare(String(a.recebidaEm || a.criadaEm))).slice(0, 8);
  const col = (titulo, lista, dica) => `<section class="pipe-col"><header>${titulo}<span>${lista.length}</span></header>${lista.map(cartaoPedido).join('') || `<div class="faint" style="padding:16px 6px;text-align:center;font-size:13px">${dica}</div>`}</section>`;
  return `${abas}${regra}<div class="ferramentas"><span class="muted">Custo previsto dos pedidos em andamento: <b>${brl(ativos.reduce((s, p) => s + Number(p.custo), 0))}</b></span><span style="flex:1"></span>${g ? `<button class="btn prim" data-a="ped-novo">${ic('mais')}Pedido manual</button>` : ''}</div>
    <div class="pipeline">${col('Para encomendar', pedidos.filter(p => p.status === 'ABERTA'), 'Nenhum pedido aguardando.')}${col('A caminho', pedidos.filter(p => p.status === 'ENCOMENDADA'), 'Nada a caminho.')}${col('Recebidos e cancelados', finais, 'Nenhum pedido finalizado.')}</div>`;
}

Object.assign(ACOES, {
  'filtro-peca': el => { estado.filtroPeca = el.dataset.v; recarregar(); },
  'peca-nova': async () => {
    const v = await dialogo({ titulo: 'Nova peça', campos: [{ linha: [{ n: 'codigo', r: 'Código', req: true, ph: 'FIL-AR' }, { n: 'preco', r: 'Preço unitário (R$)', t: 'number', step: '0.01', min: 0, req: true }] }, { n: 'descricao', r: 'Descrição', req: true }, { linha: [{ n: 'categoria', r: 'Categoria', ph: 'Filtros' }, { n: 'fornecedor', r: 'Fornecedor' }] }, { linha: [{ n: 'quantidade', r: 'Quantidade inicial', t: 'number', min: 0, req: true, v: 0 }, { n: 'minimo', r: 'Estoque mínimo', t: 'number', min: 0, req: true, v: 5, ajuda: 'Ao chegar nesse nível, gera pedido automático.' }] }], confirmar: 'Cadastrar' });
    if (!v) return;
    if (await fazer(() => api('POST', '/api/pecas', v), p => `${esc(p.descricao)} cadastrada.${p.pedido ? ` Pedido automático <b>${p.pedido.numero}</b> criado.` : ''}`) !== FALHOU) posAcao();
  },
  'peca-editar': async el => {
    const p = (await api('GET', '/api/pecas')).find(x => x.id === +el.dataset.id);
    const v = await dialogo({ titulo: `Editar ${p.codigo}`, campos: [{ n: 'descricao', r: 'Descrição', req: true, v: p.descricao }, { linha: [{ n: 'preco', r: 'Preço unitário (R$)', t: 'number', step: '0.01', min: 0, req: true, v: p.preco }, { n: 'minimo', r: 'Estoque mínimo', t: 'number', min: 0, req: true, v: p.minimo }] }, { linha: [{ n: 'categoria', r: 'Categoria', v: p.categoria }, { n: 'fornecedor', r: 'Fornecedor', v: p.fornecedor }] }], confirmar: 'Salvar' });
    if (!v) return;
    if (await fazer(() => api('PUT', '/api/pecas/' + p.id, v), x => `Peça atualizada.${x.pedido && !p.pedido ? ` Novo mínimo gerou o pedido <b>${x.pedido.numero}</b>.` : ''}`) !== FALHOU) posAcao();
  },
  'peca-repor': async el => {
    const v = await dialogo({ titulo: 'Entrada de estoque', texto: `${esc(el.dataset.d)}. Use para compras fora dos pedidos; pedidos encomendados entram por "Registrar chegada".`, campos: [{ n: 'quantidade', r: 'Quantidade recebida', t: 'number', min: 1, req: true, v: el.dataset.s || 1 }], confirmar: 'Dar entrada' });
    if (!v) return;
    if (await fazer(() => api('POST', `/api/pecas/${el.dataset.id}/repor`, v), r => `Estoque atualizado.${r.liberadas.length ? ` OS que podem ser retomadas: <b>${r.liberadas.join(', ')}</b>.` : ''}`) !== FALHOU) posAcao();
  },
  'peca-inventario': async el => {
    const v = await dialogo({ titulo: 'Ajustar inventário', texto: `${esc(el.dataset.d)}: informe a contagem física. O sistema registra a diferença e reavalia a reposição.`, campos: [{ n: 'quantidade', r: 'Quantidade contada', t: 'number', min: 0, req: true, v: el.dataset.e }], confirmar: 'Ajustar' });
    if (!v) return;
    if (await fazer(() => api('POST', `/api/pecas/${el.dataset.id}/inventario`, v), p => `Inventário ajustado para ${p.estoque} un.${p.pedido ? ` Pedido ${p.pedido.numero}: ${esc(p.pedido.statusNome.toLowerCase())}.` : ''}`) !== FALHOU) posAcao();
  },
  'peca-remover': async el => {
    if (!await confirmarAcao(`Remover ${el.dataset.d}?`, 'Peças usadas em orçamentos não podem ser removidas.', 'Remover', true)) return;
    if (await fazer(() => api('DELETE', '/api/pecas/' + el.dataset.id), 'Peça removida.') !== FALHOU) posAcao();
  },
  'ped-novo': async () => {
    const pecas = (await api('GET', '/api/pecas')).filter(p => !p.pedido);
    const v = await dialogo({ titulo: 'Pedido de reposição manual', texto: 'Peças que já têm pedido em andamento não aparecem (o sistema não duplica pedidos).', campos: [{ n: 'pecaId', r: 'Peça', t: 'select', req: true, op: [['', 'Selecione…']].concat(pecas.map(p => [p.id, `${p.codigo} · ${p.descricao} · ${p.estoque} em estoque (mín. ${p.minimo})`])) }, { n: 'quantidade', r: 'Quantidade', t: 'number', min: 1, req: true, v: 10 }], confirmar: 'Criar pedido' });
    if (!v) return;
    if (await fazer(() => api('POST', '/api/compras', { pecaId: +v.pecaId, quantidade: v.quantidade }), p => `Pedido <b>${p.numero}</b> criado.`) !== FALHOU) { if (estado.tela === 'estoque') location.hash = '#/estoque/pedidos'; posAcao(); }
  },
  'ped-encomendar': async el => { if (await fazer(() => api('POST', `/api/compras/${el.dataset.id}/encomendar`), p => `<b>${p.numero}</b> encomendado. Previsão de chegada: ${dt(p.previsao)}.`) !== FALHOU) posAcao(); },
  'ped-qtd': async el => {
    const v = await dialogo({ titulo: 'Ajustar quantidade', campos: [{ n: 'quantidade', r: 'Quantidade', t: 'number', min: 1, req: true, v: el.dataset.q }], confirmar: 'Salvar' });
    if (!v) return;
    if (await fazer(() => api('PUT', '/api/compras/' + el.dataset.id, v), 'Quantidade ajustada.') !== FALHOU) posAcao();
  },
  'ped-receber': async el => {
    const r = await fazer(() => api('POST', `/api/compras/${el.dataset.id}/receber`), x => `<b>${x.pedido.numero}</b> recebido: estoque de ${esc(x.pedido.peca.descricao)} agora é ${x.pedido.peca.estoque}.${x.liberadas.length ? ` OS que podem ser retomadas: <b>${x.liberadas.join(', ')}</b>.` : ''}`);
    if (r !== FALHOU) posAcao();
  },
  'ped-cancelar': async el => {
    const v = await dialogo({ titulo: 'Cancelar pedido', campos: [{ n: 'motivo', r: 'Motivo', t: 'textarea', req: true }], confirmar: 'Cancelar pedido', perigo: true });
    if (!v) return;
    if (await fazer(() => api('POST', `/api/compras/${el.dataset.id}/cancelar`, v), 'Pedido cancelado.') !== FALHOU) posAcao();
  },
});

/* ------------------------------------------------------------------ catálogo de serviços */

const ESPECIALIDADES = [['GERAL', 'Geral'], ['MOTOR', 'Motor'], ['ELETRICA', 'Elétrica'], ['SUSPENSAO_FREIOS', 'Suspensão e freios'], ['FUNILARIA_PINTURA', 'Funilaria e pintura']];

async function telaServicos() {
  const lista = await api('GET', '/api/servicos');
  const g = pode('GERENCIAR_CATALOGO');
  return `<div class="regra">${ic('info')}<span><b>Preço por tipo:</b> o tipo do veículo define o fator de mão de obra sobre o preço base (carro 1,00 · moto 0,80 · caminhão 1,50). <b>Retorno:</b> ao entregar o veículo, o sistema agenda um contato para quando o serviço deve ser refeito.</span></div>
    <div class="ferramentas"><label class="busca">${ic('busca')}<input class="campo" type="search" data-filtrar=".servico-card" placeholder="Código ou descrição" aria-label="Buscar serviços"></label><span style="flex:1"></span>${g ? `<button class="btn prim" data-a="srv-novo">${ic('mais')}Novo serviço</button>` : ''}</div>
    <div class="servicos-grade">${lista.map(s => `<article class="cartao servico-card" data-busca="${esc(s.codigo + ' ' + s.descricao + ' ' + s.especialidadeNome)}">
      <header><span class="mono faint">${esc(s.codigo)}</span><h2>${esc(s.descricao)}</h2><span class="dir">${g ? `<button class="btn pq sutil icone" data-a="srv-editar" data-id="${s.id}" aria-label="Editar ${esc(s.descricao)}" title="Editar">${ic('editar')}</button><button class="btn pq sutil icone" data-a="srv-remover" data-id="${s.id}" data-d="${esc(s.descricao)}" aria-label="Remover" title="Remover">${ic('lixo')}</button>` : ''}</span></header>
      <div class="corpo grupo" style="gap:10px"><div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center"><span class="etq">${esc(s.especialidadeNome)}</span>${s.revisao ? '<span class="etq cob">Conta como revisão</span>' : ''}${s.trocaOleo ? '<span class="etq atencao">Registra troca de óleo</span>' : ''}<span class="faint" style="margin-left:auto;font-size:13px">base <b style="color:var(--ink)">${brl(s.precoBase)}</b></span></div>
        <div class="matriz">${s.precos.map(p => `<div title="fator ${num(p.fator)}×">${esc(p.tipo)}<b>${brl(p.preco)}</b></div>`).join('')}</div>
        <div style="font-size:13.5px;display:flex;gap:8px;align-items:center">${ic('relogio')}${s.diasRetorno ? `Retorno em <b>${s.diasRetorno} dias</b><span class="muted">· ${esc(s.motivoRetorno)}</span>` : '<span class="muted">Sem retorno programado (só pós-venda)</span>'}</div></div></article>`).join('')}</div>`;
}

Object.assign(ACOES, {
  'srv-novo': async () => {
    const v = await dialogo({
      titulo: 'Novo serviço', largo: true, campos: [
        { linha: [{ n: 'codigo', r: 'Código', req: true, ph: 'ARC01' }, { n: 'precoBase', r: 'Preço base (R$)', t: 'number', step: '0.01', min: 0, req: true }, { n: 'especialidade', r: 'Especialidade', t: 'select', req: true, op: ESPECIALIDADES }] },
        { n: 'descricao', r: 'Descrição', req: true },
        { n: 'revisao', r: 'Conta como revisão periódica', t: 'check' }, { n: 'trocaOleo', r: 'Inclui troca de óleo (zera o aviso de óleo ao concluir)', t: 'check' },
        { linha: [{ n: 'diasRetorno', r: 'Retorno em (dias)', t: 'number', min: 0, max: 1095, v: 0, ajuda: '0 = sem retorno programado.' }, { n: 'motivoRetorno', r: 'Motivo do retorno', ph: 'Ex.: recarga do ar-condicionado' }] },
      ], confirmar: 'Cadastrar',
    });
    if (!v) return;
    if (await fazer(() => api('POST', '/api/servicos', v), s => `${esc(s.descricao)} adicionado ao catálogo.`) !== FALHOU) recarregar();
  },
  'srv-editar': async el => {
    const s = (await api('GET', '/api/servicos')).find(x => x.id === +el.dataset.id);
    const v = await dialogo({ titulo: `Editar ${s.codigo}`, campos: [{ n: 'descricao', r: 'Descrição', req: true, v: s.descricao }, { n: 'precoBase', r: 'Preço base (R$)', t: 'number', step: '0.01', min: 0, req: true, v: s.precoBase }, { linha: [{ n: 'diasRetorno', r: 'Retorno em (dias)', t: 'number', min: 0, max: 1095, v: s.diasRetorno }, { n: 'motivoRetorno', r: 'Motivo do retorno', v: s.motivoRetorno }] }], confirmar: 'Salvar' });
    if (!v) return;
    if (await fazer(() => api('PUT', '/api/servicos/' + s.id, v), 'Serviço atualizado.') !== FALHOU) recarregar();
  },
  'srv-remover': async el => {
    if (!await confirmarAcao(`Remover ${el.dataset.d}?`, 'Serviços usados em orçamentos não podem ser removidos.', 'Remover', true)) return;
    if (await fazer(() => api('DELETE', '/api/servicos/' + el.dataset.id), 'Serviço removido.') !== FALHOU) recarregar();
  },
});

/* ------------------------------------------------------------------ relacionamento */

const FILTROS_CONTATO = {
  hoje: ['Para hoje', c => c.vencido],
  proximos: ['Próximos', c => c.status === 'PENDENTE' && !c.vencido],
  aguardando: ['Aguardando retorno', c => c.status === 'CONTATADO' && c.tipo !== 'POS_VENDA'],
  encerrados: ['Encerrados', c => c.status === 'RETORNOU' || c.status === 'DESCARTADO' || (c.status === 'CONTATADO' && c.tipo === 'POS_VENDA')],
  todos: ['Todos', () => true],
};

function cartaoContato(c) {
  const aberto = c.status === 'PENDENTE' || c.status === 'CONTATADO';
  const registra = pode('RELACIONAMENTO_CLIENTE');
  return `<article class="contato" data-busca="${esc(`${c.cliente.nome} ${c.veiculo.modelo} ${c.veiculo.placa} ${c.titulo}`)}">
    <div class="l1"><span class="avatar">${esc(c.cliente.iniciais)}</span><div class="txt"><b>${esc(c.cliente.nome)}</b><small>${esc(c.cliente.telefone)} · ${esc(c.veiculo.modelo)} <span class="placa">${esc(c.veiculo.placa)}</span></small></div>${tipoEtq(c)}</div>
    <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap"><b>${esc(c.titulo)}</b><span class="faint" style="font-size:13px">previsto ${dt(c.dataPrevista)} (${relativo(c.dataPrevista)})</span>${c.vencido && c.diasAtraso > 0 ? `<span class="etq atencao">${c.diasAtraso} d de atraso</span>` : ''}${!aberto || c.status === 'CONTATADO' ? `<span class="etq ${c.status === 'RETORNOU' ? 'ok' : c.status === 'CONTATADO' ? 'cob' : ''}">${esc(c.statusNome)}</span>` : ''}</div>
    ${aberto ? `<div class="msg">${esc(c.mensagem)}</div>` : ''}
    ${c.observacao ? `<div class="obs">${ic('editar')} ${esc(c.observacao)}${c.dataContato ? ` · ${dt(c.dataContato)}` : ''}${c.contatadoPor ? ` · ${esc(c.contatadoPor)}` : ''}</div>` : ''}
    ${c.osRetorno ? `<div class="obs">${ic('check')} Cliente voltou na <button class="link" data-a="os" data-id="${c.osRetorno.id}">${c.osRetorno.numero}</button>: contato encerrado automaticamente.</div>` : ''}
    ${aberto ? `<div class="acoes"><a class="btn pq prim" href="${esc(c.whatsapp)}" target="_blank" rel="noopener">${ic('telefone')}WhatsApp</a><button class="btn pq" data-a="ctt-copiar" data-id="${c.id}">${ic('copiar')}Copiar mensagem</button>${registra ? `${c.status === 'PENDENTE' ? `<button class="btn pq" data-a="ctt-contato" data-id="${c.id}">${ic('check')}Registrar contato</button>` : ''}<button class="btn pq sutil" data-a="ctt-descartar" data-id="${c.id}">Descartar</button>` : ''}</div>` : ''}
  </article>`;
}

async function telaRelacionamento() {
  const d = await api('GET', '/api/relacionamento');
  estado.contatos = d.contatos;
  const r = d.resumo, f = estado.filtroContato, t = estado.filtroTipo;
  const base = d.contatos.filter(c => t === 'todos' || c.tipo === t);
  const lista = base.filter(FILTROS_CONTATO[f][1]).sort((a, b) => String(a.dataPrevista).localeCompare(String(b.dataPrevista)) * (f === 'encerrados' || f === 'todos' ? -1 : 1));
  const oleo = d.oleo;
  return `<div class="kpis">${kpi('relacionamento', 'Contatos para hoje', r.paraHoje, 'pós-venda, retornos e óleo vencidos')}${kpi('calendario', 'Próximos contatos', r.proximos, 'já agendados pelo sistema')}${kpi('relogio', 'Aguardando retorno', r.aguardandoRetorno, 'cliente avisado, ainda não voltou')}${kpi('check', 'Taxa de retorno', r.taxaRetorno + '%', 'clientes que voltaram após o contato')}</div>
    <div class="regra">${ic('info')}<span><b>Como funciona:</b> ao entregar um veículo, o sistema agenda um contato de pós-venda em 7 dias e um retorno conforme o prazo de cada serviço (alinhamento em 180 dias, freios em 1 ano…). A troca de óleo é avisada por km rodado ou por tempo. Quando o cliente volta e faz o serviço, o contato é encerrado sozinho.</span></div>
    <div class="ferramentas"><div class="filtros" role="group" aria-label="Situação">${Object.entries(FILTROS_CONTATO).map(([k, [rot, fn]]) => `<button class="chip-filtro" data-a="ctt-filtro" data-v="${k}" aria-pressed="${f === k}">${rot} <span class="n">${base.filter(fn).length}</span></button>`).join('')}</div>
      <span style="flex:1"></span><div class="segmentos" role="group" aria-label="Tipo">${[['todos', 'Todos'], ['POS_VENDA', 'Pós-venda'], ['RETORNO_SERVICO', 'Retorno'], ['TROCA_OLEO', 'Óleo']].map(([v, rot]) => `<button data-a="ctt-tipo" data-v="${v}" aria-pressed="${t === v}">${rot}</button>`).join('')}</div></div>
    ${lista.length ? `<div class="contatos">${lista.map(cartaoContato).join('')}</div>` : `<section class="cartao">${vazio('check', 'Nenhum contato nesta lista.')}</section>`}
    <section class="cartao"><header><h2>Troca de óleo de toda a frota</h2><span class="faint">${oleo.filter(o => o.nivel !== 'EM_DIA').length} de ${oleo.length} veículos pedem atenção</span></header><div class="corpo" style="padding-top:8px">${oleo.length ? `<div class="tabela-wrap"><table><thead><tr><th>Veículo</th><th>Cliente</th><th>Situação</th><th>Uso desde a última troca</th><th>Última troca</th>${pode('ABRIR_OS') ? '<th></th>' : ''}</tr></thead><tbody>${oleo.map(o => `
      <tr><td><b>${esc(o.veiculo.modelo)}</b> <span class="placa">${esc(o.veiculo.placa)}</span><span class="sub">${esc(o.veiculo.tipo)} · intervalo ${num(o.intervaloKm)} km ou ${o.intervaloMeses} meses</span></td><td>${esc(o.cliente.nome)}<span class="sub">${esc(o.cliente.telefone)}</span></td><td>${etqNivel(o)}</td>
      <td style="min-width:220px">${o.nivel === 'SEM_REGISTRO' ? `<span class="muted" style="font-size:13px">${esc(o.motivo)}</span>` : `<div class="medidor"><div class="lin"><span>km</span><div class="trilho"><span class="${o.percentualKm >= 100 ? 'perigo' : o.percentualKm >= 80 ? 'atencao' : ''}" style="width:${Math.min(100, o.percentualKm)}%"></span></div><b class="num">${o.percentualKm}%</b></div><div class="lin"><span>tempo</span><div class="trilho"><span class="${o.percentualTempo >= 100 ? 'perigo' : o.percentualTempo >= 80 ? 'atencao' : ''}" style="width:${Math.min(100, o.percentualTempo)}%"></span></div><b class="num">${o.percentualTempo}%</b></div><small class="muted" style="font-size:12px">${esc(o.motivo)}</small></div>`}</td>
      <td class="nw">${o.dataUltima ? `${dt(o.dataUltima)}<span class="sub">${num(o.kmUltima)} km · hoje ≈ ${num(o.kmEstimado)} km</span>` : '<span class="faint">—</span>'}</td>
      ${pode('ABRIR_OS') ? `<td>${o.nivel === 'EM_DIA' ? '' : `<button class="btn pq" data-a="oleo-os" data-v="${o.veiculo.id}" data-km="${o.kmEstimado}">${ic('mais')}OS de troca</button>`}</td>` : ''}</tr>`).join('')}</tbody></table></div>` : vazio('oleo', 'Nenhum veículo com troca de óleo próxima ou vencida.')}</div></section>`;
}

async function copiar(texto) {
  try { await navigator.clipboard.writeText(texto); return true; } catch (e) {
    const t = document.createElement('textarea'); t.value = texto; t.style.position = 'fixed'; t.style.opacity = '0'; document.body.append(t); t.select();
    let ok = false; try { ok = document.execCommand('copy'); } catch (e2) { ok = false; } t.remove(); return ok;
  }
}

Object.assign(ACOES, {
  'ctt-filtro': el => { estado.filtroContato = el.dataset.v; recarregar(); },
  'ctt-tipo': el => { estado.filtroTipo = el.dataset.v; recarregar(); },
  'ctt-copiar': async el => {
    const c = estado.contatos.find(x => x.id === +el.dataset.id);
    if (await copiar(c.mensagem)) aviso('ok', 'Mensagem copiada. Cole no WhatsApp, SMS ou e-mail.');
    else aviso('atencao', 'Não foi possível copiar automaticamente; selecione o texto do balão.');
  },
  'ctt-contato': async el => {
    const c = estado.contatos.find(x => x.id === +el.dataset.id);
    const v = await dialogo({ titulo: `Contato com ${c.cliente.nome}`, texto: c.tipo === 'POS_VENDA' ? 'Pós-venda: o contato é encerrado ao registrar.' : 'O contato fica como <b>Contatado</b> até o cliente voltar e fazer o serviço (aí é encerrado sozinho).', campos: [{ n: 'anotacao', r: 'Anotação do contato', t: 'textarea', req: true, v: 'Cliente avisado pelo WhatsApp.' }], confirmar: 'Registrar' });
    if (!v) return;
    if (await fazer(() => api('POST', `/api/lembretes/${c.id}/contato`, v), 'Contato registrado.') !== FALHOU) posAcao();
  },
  'ctt-descartar': async el => {
    const v = await dialogo({ titulo: 'Descartar contato', campos: [{ n: 'motivo', r: 'Motivo', t: 'textarea', req: true, v: 'Cliente pediu para não ser contatado.' }], confirmar: 'Descartar', perigo: true });
    if (!v) return;
    if (await fazer(() => api('POST', `/api/lembretes/${el.dataset.id}/descartar`, v), 'Contato descartado.') !== FALHOU) posAcao();
  },
});

/* ------------------------------------------------------------------ relatórios */

function barras(linhas, fmt = brl) {
  if (!linhas.length) return vazio('relatorios', 'Sem dados no período.');
  const max = Math.max(...linhas.map(l => Number(l.valor)), 1);
  return `<div class="barras">${linhas.map(l => `<div class="barra" title="${esc(l.rotulo)}: ${fmt(l.valor)} em ${l.quantidade} OS"><span>${esc(l.rotulo)}</span><div class="trilho"><span style="width:${Number(l.valor) / max * 100}%"></span></div><b>${fmt(l.valor)}</b></div>`).join('')}</div>`;
}

async function telaRelatorios() {
  const p = estado.periodo;
  const d = await api('GET', '/api/relatorios' + (p ? `?inicio=${p.inicio}&fim=${p.fim}` : ''));
  const f = d.faturamento;
  const partes = [];
  if (f) {
    partes.push(`<section class="cartao c-12"><header><h2>Faturamento</h2><span class="dir"><label class="sr" for="rel-ini">Início</label><input class="campo" id="rel-ini" type="date" value="${f.inicio}" style="height:34px;width:auto"><span class="faint">até</span><input class="campo" id="rel-fim" type="date" value="${f.fim}" style="height:34px;width:auto" aria-label="Fim"><button class="btn pq" data-a="rel-periodo">Atualizar</button></span></header>
      <div class="corpo"><div class="kpis" style="grid-template-columns:repeat(3,minmax(0,1fr))">${kpi('dinheiro', 'Total recebido', brl(f.total), `${dt(f.inicio)} a ${dt(f.fim)}`)}${kpi('ordens', 'Atendimentos pagos', f.quantidade, 'OS com pagamento confirmado')}${kpi('relatorios', 'Ticket médio', brl(f.ticketMedio), 'por atendimento')}</div></div></section>
      <section class="cartao c-4"><header><h2>Por forma de pagamento</h2></header><div class="corpo">${barras(f.porForma)}</div></section>
      <section class="cartao c-4"><header><h2>Por mecânico</h2></header><div class="corpo">${barras(f.porMecanico)}</div></section>
      <section class="cartao c-4"><header><h2>Últimos 6 meses (R$)</h2></header><div class="corpo">${colunasMeses(d.meses)}</div></section>`);
  }
  partes.push(`<section class="cartao c-7"><header><h2>Serviços feitos juntos</h2><span class="dir faint">${d.atendimentosAnalisados} atendimentos analisados · só vira recomendação com 2+ ocorrências e 30%+ de confiança</span></header><div class="corpo" style="padding-top:8px">${d.combos.length ? `<div class="tabela-wrap"><table><thead><tr><th>Quem faz</th><th>também faz</th><th class="num">Juntos</th><th>Confiança</th></tr></thead><tbody>${d.combos.map(c => `<tr class="${c.percentual < 30 ? 'linha-fraca' : ''}"><td><b>${esc(c.origem.descricao)}</b><span class="sub mono">${esc(c.origem.codigo)}</span></td><td><b>${esc(c.sugerido.descricao)}</b><span class="sub mono">${esc(c.sugerido.codigo)}</span></td><td class="num">${c.juntos} de ${c.totalOrigem}</td><td><div class="nivel"><div class="trilho"><span style="width:${c.percentual}%;background:var(--cobalto)"></span></div><small>${c.percentual}% · no sentido inverso ${c.percentualInverso}%</small></div></td></tr>`).join('')}</tbody></table></div>` : vazio('brilho', 'Histórico ainda insuficiente.')}</div></section>
    <section class="cartao c-5"><header><h2>OS por etapa</h2></header><div class="corpo">${distribuicao(d.porStatus)}</div></section>
    <section class="cartao c-6"><header><h2>Boletos em atraso</h2><span class="faint">${d.inadimplentes.length}</span></header><div class="corpo">${d.inadimplentes.length ? `<div class="lista">${d.inadimplentes.map(c => `<div class="item"><span class="avatar">${esc(c.iniciais)}</span><div class="txt"><b>${esc(c.nome)}</b><small>${esc(c.telefone)} · ${c.ordens.join(', ')}</small></div><a class="btn pq" href="#/clientes/${c.id}">Abrir</a></div>`).join('')}</div>` : vazio('check', 'Nenhum boleto em atraso.')}</div></section>
    <section class="cartao c-6"><header><h2>Revisão vencida</h2><span class="faint">${d.revisaoVencida.length}</span></header><div class="corpo">${d.revisaoVencida.length ? `<div class="lista">${d.revisaoVencida.map(v => `<div class="item"><span class="avatar">${ic(tipoIc(v.tipo))}</span><div class="txt"><b>${esc(v.modelo)}</b> <span class="placa">${esc(v.placa)}</span><small>${esc(v.cliente.nome)} · ${num(v.revisao.kmDesde)} km desde a última revisão (limite ${num(v.revisao.intervalo)})</small></div></div>`).join('')}</div>` : vazio('check', 'Nenhum veículo com revisão vencida.')}</div></section>
    <section class="cartao c-12"><header><h2>Peças para repor</h2><span class="dir"><a class="btn pq" href="#/estoque/pedidos">Pedidos ${ic('seta')}</a></span></header><div class="corpo">${d.pecasRepor.length ? `<div class="tabela-wrap"><table><thead><tr><th>Peça</th><th>Nível</th><th>Pedido</th><th class="num">Sugestão de compra</th></tr></thead><tbody>${d.pecasRepor.map(p => `<tr><td><b>${esc(p.descricao)}</b><span class="sub mono">${esc(p.codigo)}</span></td><td>${nivel(p)}</td><td>${p.pedido ? `<span class="etq cob">${p.pedido.numero} · ${esc(p.pedido.statusNome)}</span>` : '<span class="etq atencao">Sem pedido</span>'}</td><td class="num">${p.sugestao} un</td></tr>`).join('')}</tbody></table></div>` : vazio('check', 'Estoque em dia.')}</div></section>`);
  return `<div class="grade g-12">${partes.join('')}</div>`;
}

ACOES['rel-periodo'] = () => {
  const inicio = $('#rel-ini').value, fim = $('#rel-fim').value;
  if (!inicio || !fim) { aviso('info', 'Informe as duas datas.'); return; }
  estado.periodo = { inicio, fim }; recarregar();
};

/* ------------------------------------------------------------------ usuários */

async function telaUsuarios() {
  const us = await api('GET', '/api/usuarios');
  const sit = u => !u.ativo ? '<span class="etq">Desativado</span>' : '<span class="etq ok">Ativo</span>';
  const det = u => u.especialidadesTexto ? `${esc(u.especialidadesTexto)} · até ${u.capacidade} OS ao mesmo tempo${u.habilitadoPesados ? ' · habilitado(a) para pesados' : ''}` : '—';
  return `<div class="ferramentas"><span class="muted">O perfil define as permissões e o desconto máximo. Usuário com histórico é desativado, não apagado.</span><span style="flex:1"></span><button class="btn prim" data-a="usr-novo">${ic('mais')}Novo usuário</button></div>
    <section class="cartao"><div class="tabela-wrap"><table><thead><tr><th>Usuário</th><th>Perfil</th><th>Situação</th><th>Detalhes</th><th class="num">Desconto máx.</th><th></th></tr></thead><tbody>${us.map(u => `
      <tr><td><div style="display:flex;gap:10px;align-items:center"><span class="avatar">${esc(u.iniciais)}</span><span class="nw"><b>${esc(u.nome)}</b><span class="sub mono">${esc(u.login)}</span></span></div></td><td>${esc(u.perfil)}</td><td>${sit(u)}</td><td style="font-size:13.5px">${det(u)}</td><td class="num">${num(u.descontoMaximo)}%</td>
      <td class="nw">${u.login === estado.usuario.login ? '<span class="faint" style="font-size:13px">você</span>' : `${u.ativo ? `<button class="btn pq sutil" data-a="usr" data-op="desativar" data-id="${u.id}">Desativar</button>` : `<button class="btn pq" data-a="usr" data-op="reativar" data-id="${u.id}">Reativar</button>`}<button class="btn pq sutil icone" data-a="usr-senha" data-id="${u.id}" data-n="${esc(u.nome)}" title="Redefinir senha" aria-label="Redefinir senha">${ic('cadeado')}</button><button class="btn pq sutil icone" data-a="usr-remover" data-id="${u.id}" data-n="${esc(u.nome)}" title="Remover" aria-label="Remover">${ic('lixo')}</button>`}</td></tr>`).join('')}</tbody></table></div></section>`;
}

Object.assign(ACOES, {
  usr: async el => { if (await fazer(() => api('POST', `/api/usuarios/${el.dataset.id}/${el.dataset.op}`), u => `${esc(u.nome)}: ${esc(u.situacao.toLowerCase())}.`) !== FALHOU) recarregar(); },
  'usr-senha': async el => {
    const v = await dialogo({ titulo: `Nova senha para ${el.dataset.n}`, campos: [{ n: 'senha', r: 'Nova senha', t: 'password', req: true, ajuda: 'Mínimo de 6 caracteres.' }], confirmar: 'Redefinir' });
    if (!v) return;
    if (await fazer(() => api('POST', `/api/usuarios/${el.dataset.id}/senha`, v), 'Senha redefinida.') !== FALHOU) recarregar();
  },
  'usr-remover': async el => {
    if (!await confirmarAcao(`Remover ${el.dataset.n}?`, 'Usuários com histórico em OS não podem ser removidos; desative-os.', 'Remover', true)) return;
    if (await fazer(() => api('DELETE', '/api/usuarios/' + el.dataset.id), 'Usuário removido.') !== FALHOU) recarregar();
  },
  'usr-novo': async () => {
    const v = await dialogo({
      titulo: 'Novo usuário', largo: true, campos: [
        { linha: [{ n: 'perfil', r: 'Perfil', t: 'select', req: true, v: 'MECANICO', op: [['GERENTE', 'Gerente'], ['ATENDENTE', 'Atendente'], ['MECANICO', 'Mecânico']] }, { n: 'nome', r: 'Nome completo', req: true }] },
        { linha: [{ n: 'login', r: 'Login', req: true }, { n: 'senha', r: 'Senha inicial', t: 'password', req: true, ajuda: 'Mínimo de 6 caracteres.' }] },
        { n: 'especialidades', r: 'Especialidades', t: 'checks', op: ESPECIALIDADES, v: ['GERAL'], se: x => x.perfil === 'MECANICO' },
        { linha: [{ n: 'capacidade', r: 'OS simultâneas', t: 'number', min: 1, max: 5, v: 2, se: x => x.perfil === 'MECANICO' }] },
        { n: 'pesados', r: 'Habilitado(a) para veículos pesados', t: 'check', se: x => x.perfil === 'MECANICO' },
      ], confirmar: 'Cadastrar',
    });
    if (!v) return;
    if (await fazer(() => api('POST', '/api/usuarios', v), u => `${esc(u.nome)} cadastrado(a) como ${esc(u.perfil)}.`) !== FALHOU) recarregar();
  },
});

/* ------------------------------------------------------------------ roteiro da demonstração */

const Tutorial = (() => {
  const SENHAS = { gerente: 'gerente123', atendente: 'atendente123', joao: 'mecanico123', rita: 'mecanico123' };
  const QUEM = { gerente: 'Gerente · Marina', atendente: 'Atendente · Lucas', joao: 'Mecânico · João', rita: 'Mecânica · Rita' };
  const PASSOS = [
    { t: 'Apresentação', quem: null, apresenta: 'Artur',
      faca: ['Mostre a tela de acesso e os quatro usuários de demonstração.', 'Explique o tema: gestão de uma oficina, da entrada do veículo ao retorno do cliente.'],
      diga: 'O sistema é Java 17 puro, em camadas: <b>modelo</b> (regras), <b>serviço</b> (casos de uso e permissões), <b>repositório/persistência</b> (arquivo) e a <b>web</b>, que só traduz HTTP em chamadas de serviço.' },
    { t: 'Painel do gerente', quem: 'gerente', rota: '#/painel', alvo: '.kpis', apresenta: 'Artur',
      faca: ['Clique em <b>Preparar tela</b> (entra como gerente).', 'Mostre os indicadores e a lista "Precisa de atenção".'],
      diga: 'Os alertas vêm das regras do domínio: troca de óleo vencida, peças no mínimo, contatos do dia.' },
    { t: 'Perfis e permissões', quem: 'gerente', rota: '#/usuarios', alvo: '.cartao table', apresenta: 'Artur',
      faca: ['Mostre a coluna Perfil e o desconto máximo de cada um.'],
      diga: 'Cada usuário tem um <b>Perfil</b> (enum) com suas permissões e desconto. Só o <b>Mecânico</b> é subclasse, porque tem dados e regras próprias: especialidades, habilitação para pesados e limite de OS.' },
    { t: 'Nível de estoque', quem: 'gerente', rota: '#/estoque', alvoTexto: 'Parafuso de roda', apresenta: 'Eduardo',
      faca: ['Localize o <b>Parafuso de roda</b>: 12 unidades, mínimo 10.'],
      diga: 'Quando uma OS consumir peças e o estoque chegar ao mínimo, o sistema cria o pedido de compra sozinho.' },
    { t: 'Recomendações pelo histórico', quem: 'atendente', os: 'QXA-3F12', alvo: '.recs', apresenta: 'Eduardo',
      faca: ['Clique em <b>Preparar tela</b> (entra como atendente e abre a OS do HB20).', 'Em Recomendações, clique em <b>Adicionar</b> na Higienização.'],
      diga: 'A sugestão vem de outros atendimentos: serviços que aparecem juntos com suporte de 2+ casos e confiança de 30%+.' },
    { t: 'Regra de transição', quem: 'atendente', os: 'QXA-3F12', alvo: '.menu-teste>button', apresenta: 'Danilo',
      faca: ['Abra <b>Testar regra</b> › <b>Aprovar o orçamento agora</b>.', 'Mostre o aviso com o nome da exceção.'],
      diga: 'A OS é uma máquina de estados. Aberta não pode ir direto para Aprovada: o enum <b>StatusOS</b> recusa e lança <b>TransicaoInvalidaException</b>.' },
    { t: 'Orçamento e mecânico', quem: 'atendente', os: 'QXA-3F12', alvo: '.barra-acoes', apresenta: 'Danilo',
      faca: ['<b>Emitir orçamento</b> › <b>Cliente aprovou</b>.', '<b>Atribuir mecânico</b>: escolha o João.'],
      diga: 'Ao atribuir, o mecânico confere especialidade, habilitação para pesados e capacidade de OS simultâneas.' },
    { t: 'Execução e reposição automática', quem: 'joao', os: 'QXA-3F12', alvo: '[data-acao=INICIAR]', apresenta: 'Eduardo',
      faca: ['Entre como João (botão abaixo) e clique em <b>Iniciar execução</b>.', 'Leia o aviso: o parafuso caiu abaixo do mínimo e o pedido foi criado.'],
      diga: 'As peças só saem do estoque quando a execução começa. O mecânico só opera as OS atribuídas a ele.' },
    { t: 'Conclusão', quem: 'joao', os: 'QXA-3F12', alvo: '[data-acao=CONCLUIR]', apresenta: 'Danilo',
      faca: ['<b>Concluir serviço</b> com um laudo curto.'],
      diga: 'A conclusão registra revisão ou troca de óleo no veículo quando o serviço é desse tipo.' },
    { t: 'Pagamento e entrega', quem: 'atendente', os: 'QXA-3F12', alvo: '#opcoes-pag', apresenta: 'Davi',
      faca: ['Escolha <b>Pix</b> e registre o pagamento.', '<b>Entregar veículo</b>: veja os contatos agendados.'],
      diga: 'Pix, Cartão e Boleto são subclasses de <b>Pagamento</b>: cada um calcula o valor final e a confirmação do seu jeito. A entrega gera a garantia e os contatos de pós-venda e retorno.' },
    { t: 'Tipo do veículo', quem: 'atendente', rota: '#/clientes', alvoTexto: 'Carlos Almeida', apresenta: 'Davi',
      faca: ['Abra <b>Carlos Almeida</b> e mostre o Argo: tipo, fator de mão de obra e medidor de óleo.'],
      diga: 'Carro, moto e caminhão só diferem em parâmetros, então viraram o enum <b>TipoVeiculo</b> (fator, intervalos de revisão e óleo, garantia), em vez de subclasses vazias.' },
    { t: 'Relacionamento com o cliente', quem: 'atendente', rota: '#/relacionamento', alvo: '.contatos', apresenta: 'Mailson',
      faca: ['Mostre um card de <b>Troca de óleo</b> e a mensagem pronta.', 'Clique em <b>Registrar contato</b>.'],
      diga: 'O aviso de óleo vence por km estimado ou por tempo, o que vier primeiro. Os retornos são agendados conforme o serviço feito.' },
    { t: 'Pedido de reposição', quem: 'gerente', rota: '#/estoque/pedidos', alvoTexto: 'Parafuso', apresenta: 'Eduardo',
      faca: ['No pedido do parafuso: <b>Encomendar</b> › <b>Registrar chegada</b>.'],
      diga: 'O pedido tem estados próprios (Aberta, Encomendada, Recebida) e nunca é duplicado para a mesma peça.' },
    { t: 'Passagem do tempo', quem: 'gerente', rota: '#/painel', alvo: '[data-a=data]', apresenta: 'Mailson',
      faca: ['Clique na data › <b>+30 dias</b>. Mostre Painel e Relacionamento.', 'Depois, <b>Voltar para a data real</b>.'],
      diga: 'O relógio do sistema é simulável para mostrar regras que dependem do tempo: validade de orçamento, garantia, óleo e boletos.' },
    { t: 'Encerramento', quem: null, apresenta: 'Artur', diagrama: true,
      faca: ['Abra o <b>Diagrama de classes</b> e clique nos blocos para explicar.', 'No terminal, rode <code>./verificar.sh</code>: 92 verificações aprovadas.'],
      diga: 'Os dados ficam salvos em arquivo (serialização com gravação atômica) e são carregados ao iniciar.' },
  ];
  let st = { ativo: false, passo: 0, min: false };
  let caixa, alvoAtual, espera;
  const salvar = () => { try { localStorage.setItem('as.tutorial', JSON.stringify(st)); } catch (e) { /* sem armazenamento */ } };

  function iniciar() {
    try { Object.assign(st, JSON.parse(localStorage.getItem('as.tutorial')) || {}); } catch (e) { /* padrão */ }
    caixa = document.createElement('div');
    caixa.id = 'tutorial';
    document.body.appendChild(caixa);
    caixa.addEventListener('click', clique);
    caixa.addEventListener('change', e => { if (e.target.matches('[data-tut=ir]')) ir(+e.target.value); });
    new MutationObserver(() => { clearTimeout(espera); espera = setTimeout(realcar, 150); }).observe(document.getElementById('app'), { childList: true, subtree: true });
    render();
  }

  function render() {
    if (!st.ativo) { caixa.innerHTML = ''; limpar(); return; }
    const p = PASSOS[st.passo], n = PASSOS.length;
    if (st.min) { caixa.innerHTML = `<button class="tutorial-min" data-tut="max">${ic('roteiro')}Roteiro <small>${st.passo + 1}/${n} · ${esc(p.t)}</small></button>`; return; }
    const quem = p.quem ? `<span class="etq cob">${ic('usuario')}${QUEM[p.quem]}</span>` : '<span class="etq">Tela de acesso</span>';
    caixa.innerHTML = `<aside class="tutorial" aria-label="Roteiro da demonstração">
      <header><b>Roteiro da demonstração</b><small>${st.passo + 1} de ${n}</small>
        <button class="btn sutil pq icone" data-tut="min" title="Minimizar" aria-label="Minimizar">${ic('menos')}</button>
        <button class="btn sutil pq icone" data-tut="fechar" title="Fechar roteiro" aria-label="Fechar roteiro">${ic('x')}</button></header>
      <div class="progresso"><span style="width:${(st.passo + 1) / n * 100}%"></span></div>
      <div class="passo">
        <div class="quem">${quem}<span class="etq">Apresenta: ${esc(p.apresenta)}</span></div>
        <h4>${esc(p.t)}</h4>
        <ol class="faca">${p.faca.map(f => `<li>${f}</li>`).join('')}</ol>
        <p class="diga"><b>Explique:</b> ${p.diga}</p>
        <div class="atalhos"><button class="btn pq prim" data-tut="preparar">${ic('play')}Preparar tela</button>${p.diagrama ? `<a class="btn pq" href="/diagrama.html" target="_blank" rel="noopener">${ic('diagrama')}Abrir diagrama</a>` : ''}</div>
      </div>
      <footer><button class="btn pq" data-tut="ant" ${st.passo === 0 ? 'disabled' : ''}>Anterior</button><span class="esp"></span>
        <select class="campo" data-tut="ir" aria-label="Ir para o passo">${PASSOS.map((x, i) => `<option value="${i}" ${i === st.passo ? 'selected' : ''}>${i + 1}. ${esc(x.t)}</option>`).join('')}</select>
        <button class="btn pq prim" data-tut="prox" ${st.passo === n - 1 ? 'disabled' : ''}>Próximo</button></footer>
    </aside>`;
    realcar();
  }

  function clique(e) {
    const b = e.target.closest('[data-tut]');
    if (!b || b.tagName === 'SELECT') return;
    const a = b.dataset.tut;
    if (a === 'fechar') { st.ativo = false; salvar(); render(); }
    else if (a === 'min' || a === 'max') { st.min = a === 'min'; salvar(); render(); }
    else if (a === 'ant') ir(st.passo - 1);
    else if (a === 'prox') ir(st.passo + 1);
    else if (a === 'preparar') preparar(PASSOS[st.passo]).catch(falha);
  }

  function ir(i) { st.passo = Math.max(0, Math.min(PASSOS.length - 1, i)); salvar(); render(); }

  async function preparar(p) {
    const logado = estado.usuario && estado.usuario.login;
    if (logado && logado !== p.quem) {
      try { await api('POST', '/api/logout'); } catch (e) { /* já saiu */ }
      sairLocal(); fecharGaveta();
      if (!p.quem) { telaLogin(); return; }
    }
    if (p.quem && logado !== p.quem) await entrar(p.quem, SENHAS[p.quem]);
    if (!p.quem) return;
    if (p.os) {
      const o = (await api('GET', '/api/ordens?todas=1')).find(x => x.veiculo.placa === p.os);
      if (location.hash !== '#/ordens') location.hash = '#/ordens';
      if (o) await abrirOS(o.id);
    } else {
      fecharGaveta();
      if (p.rota && location.hash !== p.rota) location.hash = p.rota;
    }
    realcar();
  }

  function limpar() { document.querySelectorAll('.tutorial-alvo').forEach(el => el.classList.remove('tutorial-alvo')); alvoAtual = null; }

  function achar(p) {
    if (p.alvo) return [...document.querySelectorAll(p.alvo)].find(el => el.offsetParent !== null);
    if (p.alvoTexto) {
      const t = norm(p.alvoTexto);
      return [...document.querySelectorAll('#app tr, #app .cli-btn, #app .pedido, #app .contato, #app .os-card')]
        .find(el => el.offsetParent !== null && norm(el.textContent).includes(t));
    }
    return null;
  }

  function realcar() {
    if (!st.ativo || !caixa) return;
    const el = achar(PASSOS[st.passo]);
    if (el === alvoAtual && el && el.classList.contains('tutorial-alvo')) return;
    limpar();
    if (!el) return;
    alvoAtual = el;
    el.classList.add('tutorial-alvo');
    const r = el.getBoundingClientRect();
    if (r.top < 70 || r.bottom > innerHeight) el.scrollIntoView({ block: 'center', behavior: 'smooth' });
  }

  return { iniciar, alternar: () => { st.ativo = !st.ativo; st.min = false; salvar(); render(); } };
})();

iniciar();
