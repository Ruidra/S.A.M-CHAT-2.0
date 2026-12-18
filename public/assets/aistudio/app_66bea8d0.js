/* S.A.M-CHAT - single-file local messenger (fixed, working) */
const $ = (id) => document.getElementById(id);
const NS = 'http://www.w3.org/2000/svg';

const ico = (name, cls = '') => {
  const s = document.createElementNS(NS, 'svg');
  s.setAttribute('class', `i ${cls}`.trim());
  s.setAttribute('aria-hidden', 'true');
  const u = document.createElementNS(NS, 'use');
  u.setAttribute('href', `#i-${name}`);
  s.appendChild(u);
  return s;
};

const h = (tag, props = {}, ...kids) => {
  const el = document.createElement(tag);
  for (const [k, v] of Object.entries(props || {})) {
    if (v == null || v === false) continue;
    if (k === 'class') el.className = v;
    else if (k === 'text') el.textContent = v;
    else if (k === 'html') el.innerHTML = v;
    else if (k.startsWith('on') && typeof v === 'function') el.addEventListener(k.slice(2).toLowerCase(), v);
    else if (k === 'dataset') Object.assign(el.dataset, v);
    else el.setAttribute(k, v === true ? '' : v);
  }
  for (const kid of kids.flat(Infinity)) {
    if (kid == null || kid === false) continue;
    el.append(kid.nodeType ? kid : document.createTextNode(String(kid)));
  }
  return el;
};

const uid = () => 'id_' + Date.now().toString(36) + '_' + Math.random().toString(36).slice(2, 8);
const now = () => Date.now();
const esc = (s) => String(s ?? '');
const clean = (s) => String(s ?? '').replace(/\s+/g, ' ').trim();
const cleanMsg = (s) => String(s ?? '').replace(/\r\n/g, '\n').trim();

function fmtTime(ts) {
  const d = new Date(ts);
  return d.toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' });
}
function dayKey(ts) {
  const d = new Date(ts);
  return `${d.getFullYear()}-${d.getMonth()}-${d.getDate()}`;
}
function fmtDay(ts) {
  const d = new Date(ts);
  const t = new Date();
  const same = (a, b) => a.getFullYear() === b.getFullYear() && a.getMonth() === b.getMonth() && a.getDate() === b.getDate();
  const y = new Date(t); y.setDate(t.getDate() - 1);
  if (same(d, t)) return 'TODAY';
  if (same(d, y)) return 'YESTERDAY';
  return d.toLocaleDateString([], { day: 'numeric', month: 'long', year: 'numeric' }).toUpperCase();
}
function fmtListTime(ts) {
  if (!ts) return '';
  const d = new Date(ts);
  const t = new Date();
  const sameDay = d.getFullYear() === t.getFullYear() && d.getMonth() === t.getMonth() && d.getDate() === t.getDate();
  if (sameDay) return fmtTime(ts);
  const y = new Date(t); y.setDate(t.getDate() - 1);
  if (d.getFullYear() === y.getFullYear() && d.getMonth() === y.getMonth() && d.getDate() === y.getDate()) return 'Yesterday';
  return d.toLocaleDateString([], { month: 'short', day: 'numeric' });
}
function avatarColor(name) {
  const colors = ['#1f8f6a', '#2f6fb3', '#c96a2b', '#7a5cc7', '#b24b63', '#4f7a2f', '#0f8a8a', '#8a5a2b'];
  let n = 0;
  for (const ch of String(name || 'U')) n += ch.charCodeAt(0);
  return colors[n % colors.length];
}
function initials(name) {
  const parts = clean(name).split(' ').filter(Boolean);
  if (!parts.length) return '?';
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return (parts[0][0] + parts[1][0]).toUpperCase();
}
function makeAvatar(name, sizeClass = '') {
  const a = h('div', { class: `avatar ${sizeClass}`.trim(), style: `background:${avatarColor(name)}` });
  a.textContent = initials(name);
  return a;
}
function toast(msg) {
  const t = $('toast');
  t.textContent = msg;
  t.classList.remove('hidden');
  clearTimeout(toast._timer);
  toast._timer = setTimeout(() => t.classList.add('hidden'), 2200);
}
function debounce(fn, ms = 250) {
  let t; return (...args) => { clearTimeout(t); t = setTimeout(() => fn(...args), ms); };
}

/* ---------- logo / manifest ---------- */
const LOGO_SVG = `<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 512 512'><defs><linearGradient id='g' x1='0' y1='0' x2='1' y2='1'><stop offset='0' stop-color='#25d366'/><stop offset='1' stop-color='#008069'/></linearGradient></defs><rect width='512' height='512' rx='112' fill='url(#g)'/><path d='M256 112c-79.5 0-144 57.9-144 129.3 0 40.6 21 76.8 53.8 100.5L152 400l60.7-30.6c14 3.2 28.7 4.9 43.3 4.9 79.5 0 144-57.9 144-129.3S335.5 112 256 112z' fill='#fff'/><circle cx='200' cy='243' r='20' fill='#008069'/><circle cx='256' cy='243' r='20' fill='#008069'/><circle cx='312' cy='243' r='20' fill='#008069'/></svg>`;
const LOGO = 'data:image/svg+xml,' + encodeURIComponent(LOGO_SVG);
function applyLogo() {
  document.querySelectorAll('.logoImg, #splashLogo').forEach((img) => { img.src = LOGO; });
  const fav = $('favicon'); const touch = $('touchIcon');
  if (fav) fav.href = LOGO;
  if (touch) touch.href = LOGO;
}
function setupManifest() {
  if (!location.protocol.startsWith('http')) return;
  try {
    const img = new Image();
    img.onload = () => {
      const c = document.createElement('canvas');
      c.width = c.height = 512;
      c.getContext('2d').drawImage(img, 0, 0, 512, 512);
      c.toBlob((b) => {
        if (!b) return;
        const iconUrl = URL.createObjectURL(b);
        const m = {
          name: 'S.A.M-CHAT',
          short_name: 'S.A.M-CHAT',
          description: 'Simple local messaging app',
          start_url: location.href.split('#')[0],
          scope: location.origin + '/',
          display: 'standalone',
          background_color: '#111b21',
          theme_color: '#008069',
          icons: [{ src: iconUrl, sizes: '512x512', type: 'image/png', purpose: 'any' }]
        };
        const ml = $('manifestLink');
        if (ml) ml.href = URL.createObjectURL(new Blob([JSON.stringify(m)], { type: 'application/manifest+json' }));
      }, 'image/png');
    };
    img.src = LOGO;
  } catch (_) {}
}

/* ---------- theme ---------- */
let themePref = 'auto';
try { themePref = localStorage.getItem('sam_theme') || 'auto'; } catch (_) {}
const darkMQ = window.matchMedia ? window.matchMedia('(prefers-color-scheme: dark)') : null;
function applyTheme() {
  const t = themePref === 'auto' ? ((darkMQ && darkMQ.matches) ? 'dark' : 'light') : themePref;
  document.documentElement.dataset.theme = t;
  const meta = $('themeMeta');
  if (meta) meta.content = t === 'dark' ? '#111b21' : '#008069';
  const btn = $('themeBtn');
  if (btn) {
    btn.replaceChildren(ico('theme'));
    const label = themePref === 'auto' ? 'Theme: Auto' : (themePref === 'dark' ? 'Theme: Dark' : 'Theme: Light');
    btn.title = label; btn.setAttribute('aria-label', label);
  }
}
function cycleTheme() {
  themePref = themePref === 'auto' ? 'dark' : (themePref === 'dark' ? 'light' : 'auto');
  try { localStorage.setItem('sam_theme', themePref); } catch (_) {}
  applyTheme();
  toast(themePref === 'auto' ? 'Theme: Auto' : (themePref === 'dark' ? 'Theme: Dark' : 'Theme: Light'));
}
if (darkMQ && darkMQ.addEventListener) darkMQ.addEventListener('change', () => { if (themePref === 'auto') applyTheme(); });

/* ---------- storage ---------- */
const STORE_KEY = 'sam_chat_v1';
function loadStore() {
  try {
    const raw = localStorage.getItem(STORE_KEY);
    if (!raw) return null;
    const data = JSON.parse(raw);
    if (!data || typeof data !== 'object') return null;
    return data;
  } catch (_) {
    return null;
  }
}
function saveStore() {
  try {
    localStorage.setItem(STORE_KEY, JSON.stringify(state));
  } catch (err) {
    console.error(err);
    toast('Storage full বা সেভ করা যাচ্ছে না');
  }
}

function seedStore() {
  const t = now();
  return {
    me: null,
    activeChatId: null,
    filter: 'all',
    chats: [
      {
        id: uid(),
        name: 'S.A.M Assistant',
        type: 'dm',
        unread: 1,
        lastTs: t - 60000,
        messages: [
          { id: uid(), from: 'them', type: 'text', text: 'স্বাগতম S.A.M-CHAT এ! 👋', ts: t - 120000, status: 'read' },
          { id: uid(), from: 'them', type: 'text', text: 'নতুন চ্যাট খুলুন, মেসেজ পাঠান, ছবি পাঠান। সব ডাটা এই ব্রাউজারেই সেভ থাকবে।', ts: t - 60000, status: 'read' }
        ]
      }
    ]
  };
}

let state = loadStore() || seedStore();
if (!Array.isArray(state.chats)) state.chats = [];
if (!('me' in state)) state.me = null;
if (!('activeChatId' in state)) state.activeChatId = null;
if (!('filter' in state)) state.filter = 'all';
state.chats.forEach((c) => {
  if (!c.id) c.id = uid();
  if (!Array.isArray(c.messages)) c.messages = [];
  if (typeof c.unread !== 'number') c.unread = 0;
  if (!c.lastTs) c.lastTs = c.messages.length ? c.messages[c.messages.length - 1].ts : now();
});
saveStore();

/* ---------- state helpers ---------- */
function getChat(id) { return state.chats.find((c) => c.id === id) || null; }
function activeChat() { return getChat(state.activeChatId); }
function sortedChats() {
  return [...state.chats].sort((a, b) => (b.lastTs || 0) - (a.lastTs || 0));
}
function setActiveChat(id) {
  state.activeChatId = id;
  const c = getChat(id);
  if (c) c.unread = 0;
  saveStore();
  render();
  if (id) {
    closeMenus();
    $('msgInput')?.focus();
    scrollToBottom(false);
  }
}
function upsertChatPreview(chat, msg) {
  chat.lastTs = msg.ts;
}

function ensureLoggedIn() {
  if (!state.me || !clean(state.me.name)) {
    showAuth();
    return false;
  }
  showApp();
  return true;
}

function showSplashThenStart() {
  applyLogo();
  setupManifest();
  applyTheme();
  buildStaticIcons();
  bindEvents();
  setTimeout(() => {
    $('splash').classList.add('hidden');
    ensureLoggedIn();
    render();
  }, 700);
}

/* ---------- auth / app visibility ---------- */
function showAuth() {
  $('auth').classList.remove('hidden');
  $('app').classList.add('hidden');
}
function showApp() {
  $('auth').classList.add('hidden');
  $('app').classList.remove('hidden');
  renderMe();
}

function renderMe() {
  const me = state.me || { name: 'Guest' };
  const box = $('meAvatar');
  const fresh = makeAvatar(me.name);
  fresh.id = 'meAvatar';
  box.replaceWith(fresh);
  $('meName').textContent = me.name;
}

function login() {
  const name = clean($('loginName').value);
  const handle = clean($('loginId').value);
  if (!name) { toast('নাম লিখুন'); $('loginName').focus(); return; }
  state.me = { id: handle || ('u_' + Math.random().toString(36).slice(2, 8)), name };
  saveStore();
  showApp();
  render();
  toast('স্বাগতম, ' + name);
}

function logout() {
  if (!confirm('লগ আউট করবেন? আপনার লোকাল চ্যাট এই ডিভাইসেই থাকবে।')) return;
  state.me = null;
  state.activeChatId = null;
  saveStore();
  closeMenus();
  showAuth();
  render();
}

/* ---------- icons / static ---------- */
function buildStaticIcons() {
  $('themeBtn').replaceChildren(ico('theme'));
  $('menuBtn').replaceChildren(ico('more'));
  $('searchIcon').replaceChildren(ico('search'));
  $('fabNewChat').replaceChildren(ico('chatplus'));
  $('backBtn').replaceChildren(ico('back'));
  $('chatSearchBtn').replaceChildren(ico('search'));
  $('chatMenuBtn').replaceChildren(ico('more'));
  $('emojiBtn').replaceChildren(ico('emoji'));
  $('attachBtn').replaceChildren(ico('clip'));
  $('sendBtn').replaceChildren(ico('send'));
  $('closeNewChat').replaceChildren(ico('close'));
}

/* ---------- rendering ---------- */
function chatPreview(chat) {
  const m = chat.messages[chat.messages.length - 1];
  if (!m) return 'No messages yet';
  if (m.type === 'image') return (m.from === 'me' ? 'You: ' : '') + '📷 Photo';
  const prefix = m.from === 'me' ? 'You: ' : '';
  return prefix + (m.text || '');
}

function renderChatList() {
  const list = $('chatList');
  list.replaceChildren();
  const q = clean($('searchInput').value).toLowerCase();
  const filter = state.filter || 'all';
  let chats = sortedChats();
  if (q) chats = chats.filter((c) => c.name.toLowerCase().includes(q) || chatPreview(c).toLowerCase().includes(q));
  if (filter === 'unread') chats = chats.filter((c) => (c.unread || 0) > 0);
  if (filter === 'group') chats = chats.filter((c) => c.type === 'group');

  if (!chats.length) {
    list.append(h('div', { class: 'listEmpty' }, q ? 'কোনো চ্যাট পাওয়া যায়নি।' : 'এখনো কোনো চ্যাট নেই। নতুন চ্যাট শুরু করুন।'));
    return;
  }

  for (const chat of chats) {
    const active = chat.id === state.activeChatId;
    const item = h('button', {
      class: `chatItem ${active ? 'active' : ''} ${(chat.unread || 0) > 0 ? 'unread' : ''}`.trim(),
      type: 'button',
      onclick: () => setActiveChat(chat.id)
    });

    const av = makeAvatar(chat.name);
    const mid = h('div', { class: 'chatMid' });
    const top = h('div', { class: 'chatTop' },
      h('div', { class: 'chatName', text: chat.name }),
      h('div', { class: 'chatTime', text: fmtListTime(chat.lastTs) })
    );
    const bottom = h('div', { class: 'chatBottom' },
      h('div', { class: 'chatPreview', text: chatPreview(chat) }),
      (chat.unread || 0) > 0 ? h('span', { class: 'badge', text: String(chat.unread) }) : h('span', { style: 'width:20px;flex-shrink:0' })
    );
    mid.append(top, bottom);
    item.append(av, mid);
    list.append(item);
  }
}

function renderChatPane() {
  const chat = activeChat();
  const open = !!chat;
  $('app').classList.toggle('chatOpen', open);
  $('emptyState').classList.toggle('hidden', open);
  $('chatHead').classList.toggle('hidden', !open);
  $('msgArea').classList.toggle('hidden', !open);
  $('composer').classList.toggle('hidden', !open);
  $('chatPane').classList.toggle('empty', !open);

  if (!chat) return;

  const av = makeAvatar(chat.name);
  av.id = 'peerAvatar';
  $('peerAvatar').replaceWith(av);
  $('peerName').textContent = chat.name;
  $('peerStatus').textContent = chat.type === 'group' ? `${chat.members || 0} members` : 'online';

  renderMessages(chat);
}

function msgStatusIcon(status) {
  if (status === 'sent') return ico('tick');
  if (status === 'delivered') return ico('ticks');
  if (status === 'read') return ico('ticks', '');
  if (status === 'pending') return ico('clock');
  return ico('tick');
}

function renderMessages(chat) {
  const area = $('msgArea');
  const keepBottom = isNearBottom(area);
  area.replaceChildren();

  if (!chat.messages.length) {
    area.append(h('div', { class: 'sysMsg', text: 'No messages here yet. Say hi!' }));
    return;
  }

  let lastDay = '';
  for (const msg of chat.messages) {
    const dk = dayKey(msg.ts);
    if (dk !== lastDay) {
      lastDay = dk;
      area.append(h('div', { class: 'daySep', text: fmtDay(msg.ts) }));
    }

    const row = h('div', { class: `msgRow ${msg.from === 'me' ? 'out' : 'in'}` });
    const bubble = h('div', { class: 'bubble' });

    if (msg.type === 'image' && msg.image) {
      const img = h('img', { class: 'msgImage', src: msg.image, alt: 'image' });
      img.addEventListener('click', () => openImage(msg.image));
      bubble.append(img);
      if (msg.text) bubble.append(h('div', { class: 'msgText imgCaption', text: msg.text }));
    } else {
      bubble.append(h('div', { class: 'msgText', text: msg.text || '' }));
    }

    const meta = h('span', { class: 'msgMeta' });
    meta.append(h('span', { class: 'msgTime', text: fmtTime(msg.ts) }));
    if (msg.from === 'me') {
      const tick = h('span', { class: `ticks ${msg.status === 'read' ? 'read' : ''}`.trim() });
      tick.append(msgStatusIcon(msg.status || 'sent'));
      meta.append(tick);
    }
    bubble.append(meta);
    row.append(bubble);
    area.append(row);
  }

  if (keepBottom) scrollToBottom(false);
}

function isNearBottom(el) {
  if (!el) return true;
  return el.scrollHeight - el.scrollTop - el.clientHeight < 120;
}
function scrollToBottom(smooth = false) {
  const area = $('msgArea');
  if (!area) return;
  requestAnimationFrame(() => {
    area.scrollTo({ top: area.scrollHeight, behavior: smooth ? 'smooth' : 'auto' });
  });
}

function render() {
  if (!state.me) return;
  renderMe();
  renderChatList();
  renderChatPane();
  syncSendBtn();
  document.querySelectorAll('.tab').forEach((btn) => {
    btn.classList.toggle('active', btn.dataset.filter === state.filter);
  });
}

/* ---------- messaging ---------- */
function sendMessage() {
  const chat = activeChat();
  if (!chat) { toast('একটি চ্যাট সিলেক্ট করুন'); return; }
  const input = $('msgInput');
  const text = cleanMsg(input.value);
  if (!text) return;

  const msg = { id: uid(), from: 'me', type: 'text', text, ts: now(), status: 'sent' };
  chat.messages.push(msg);
  upsertChatPreview(chat, msg);
  chat.unread = 0;
  input.value = '';
  autosizeInput();
  saveStore();
  renderChatList();
  renderMessages(chat);
  scrollToBottom(true);
  syncSendBtn();

  // simulate delivered/read and a simple auto-reply for demo assistant
  setTimeout(() => {
    const m = chat.messages.find((x) => x.id === msg.id);
    if (m && m.status === 'sent') { m.status = 'delivered'; saveStore(); if (activeChat()?.id === chat.id) renderMessages(chat); }
  }, 500);
  setTimeout(() => {
    const m = chat.messages.find((x) => x.id === msg.id);
    if (m && m.status !== 'read') { m.status = 'read'; saveStore(); if (activeChat()?.id === chat.id) renderMessages(chat); }
  }, 1200);

  maybeAutoReply(chat, text);
}

function maybeAutoReply(chat, userText) {
  if (chat.name !== 'S.A.M Assistant') return;
  const reply = makeAssistantReply(userText);
  setTimeout(() => {
    const c = getChat(chat.id);
    if (!c) return;
    const msg = { id: uid(), from: 'them', type: 'text', text: reply, ts: now(), status: 'read' };
    c.messages.push(msg);
    upsertChatPreview(c, msg);
    if (state.activeChatId !== c.id) c.unread = (c.unread || 0) + 1;
    saveStore();
    renderChatList();
    if (activeChat()?.id === c.id) { renderMessages(c); scrollToBottom(true); }
  }, 900);
}

function makeAssistantReply(text) {
  const t = text.toLowerCase();
  if (t.includes('hi') || t.includes('hello') || t.includes('হাই') || t.includes('সালাম')) return 'হ্যালো! আমি S.A.M Assistant। কিভাবে সাহায্য করতে পারি?';
  if (t.includes('name') || t.includes('নাম')) return 'আমার নাম S.A.M Assistant।';
  if (t.includes('help') || t.includes('সাহায্য')) return 'আপনি নতুন চ্যাট তৈরি করতে পারেন, মেসেজ পাঠাতে পারেন, ছবি অ্যাটাচ করতে পারেন।';
  if (t.includes('time') || t.includes('সময়')) return 'এখন সময়: ' + new Date().toLocaleString();
  if (t.includes('thanks') || t.includes('ধন্যবাদ')) return 'স্বাগতম! 😊';
  return 'পেয়েছি: "' + text.slice(0, 80) + (text.length > 80 ? '...' : '') + '"। এটি একটি লোকাল ডেমো মেসেঞ্জার, তাই আমি সিম্পল রিপ্লাই দিচ্ছি।';
}

function autosizeInput() {
  const ta = $('msgInput');
  if (!ta) return;
  ta.style.height = 'auto';
  ta.style.height = Math.min(160, ta.scrollHeight) + 'px';
}
function syncSendBtn() {
  const has = !!cleanMsg($('msgInput').value);
  $('sendBtn').classList.toggle('ready', has);
}

/* ---------- image sending ---------- */
function handleFilePick(e) {
  const file = e.target.files && e.target.files[0];
  e.target.value = '';
  if (!file) return;
  if (!file.type.startsWith('image/')) { toast('শুধু ছবি সাপোর্টেড'); return; }
  const chat = activeChat();
  if (!chat) { toast('একটি চ্যাট সিলেক্ট করুন'); return; }

  const reader = new FileReader();
  reader.onload = () => {
    const msg = { id: uid(), from: 'me', type: 'image', image: String(reader.result), text: '', ts: now(), status: 'sent' };
    chat.messages.push(msg);
    upsertChatPreview(chat, msg);
    saveStore();
    renderChatList();
    renderMessages(chat);
    scrollToBottom(true);
    setTimeout(() => {
      msg.status = 'delivered'; saveStore(); if (activeChat()?.id === chat.id) renderMessages(chat);
      setTimeout(() => { msg.status = 'read'; saveStore(); if (activeChat()?.id === chat.id) renderMessages(chat); }, 700);
    }, 500);
  };
  reader.onerror = () => toast('ছবি লোড করা যায়নি');
  reader.readAsDataURL(file);
}

function openImage(src) {
  const w = window.open('');
  if (!w) { toast('Popup blocked'); return; }
  w.document.write(`<!doctype html><title>Image</title><meta name="viewport" content="width=device-width,initial-scale=1"><style>body{margin:0;background:#111;display:flex;min-height:100vh;align-items:center;justify-content:center}img{max-width:100%;max-height:100vh;object-fit:contain}</style><img src="${src.replace(/"/g, '&quot;')}">`);
  w.document.close();
}

/* ---------- new chat / chat actions ---------- */
function openNewChat() {
  $('newChatName').value = '';
  $('newChatModal').classList.remove('hidden');
  closeMenus();
  setTimeout(() => $('newChatName').focus(), 30);
}
function closeNewChat() {
  $('newChatModal').classList.add('hidden');
}
function createNewChat() {
  const name = clean($('newChatName').value);
  if (!name) { toast('নাম লিখুন'); $('newChatName').focus(); return; }
  const exists = state.chats.find((c) => c.name.toLowerCase() === name.toLowerCase());
  if (exists) {
    closeNewChat();
    setActiveChat(exists.id);
    toast('চ্যাটটি আগে থেকেই আছে');
    return;
  }
  const chat = { id: uid(), name, type: 'dm', unread: 0, lastTs: now(), messages: [] };
  state.chats.unshift(chat);
  saveStore();
  closeNewChat();
  setActiveChat(chat.id);
  toast('নতুন চ্যাট তৈরি হয়েছে');
}

function clearCurrentChat() {
  const chat = activeChat();
  if (!chat) return;
  if (!confirm('এই চ্যাটের সব মেসেজ মুছবেন?')) return;
  chat.messages = [];
  chat.lastTs = now();
  chat.unread = 0;
  saveStore();
  closeMenus();
  render();
}
function deleteCurrentChat() {
  const chat = activeChat();
  if (!chat) return;
  if (!confirm('এই চ্যাটটি ডিলিট করবেন?')) return;
  state.chats = state.chats.filter((c) => c.id !== chat.id);
  state.activeChatId = null;
  saveStore();
  closeMenus();
  render();
}

/* ---------- menus / emoji ---------- */
function closeMenus() {
  $('mainMenu').classList.add('hidden');
  $('chatMenu').classList.add('hidden');
  closeEmojiPicker();
}
function toggleMainMenu(e) {
  e?.stopPropagation();
  $('chatMenu').classList.add('hidden');
  $('mainMenu').classList.toggle('hidden');
}
function toggleChatMenu(e) {
  e?.stopPropagation();
  $('mainMenu').classList.add('hidden');
  $('chatMenu').classList.toggle('hidden');
}

const EMOJIS = ['😀','😁','😂','🤣','😊','😍','😘','😎','🤔','😢','🙏','👍','👎','🔥','❤️','🎉','✅','✨','💬','📷','😅','😉','🤝','💯','🥰','😭','😴','🤷','🙌','👀','💪','🌙','☀️','⭐','🍕','☕'];
function openEmojiPicker() {
  closeEmojiPicker();
  const picker = h('div', { class: 'emojiPicker', id: 'emojiPicker' });
  EMOJIS.forEach((em) => {
    picker.append(h('button', { type: 'button', class: 'emojiPick', text: em, onclick: (e) => {
      e.stopPropagation();
      insertEmoji(em);
    }}));
  });
  $('composer').append(picker);
}
function closeEmojiPicker() {
  $('emojiPicker')?.remove();
}
function toggleEmojiPicker(e) {
  e?.stopPropagation();
  if ($('emojiPicker')) closeEmojiPicker(); else openEmojiPicker();
}
function insertEmoji(em) {
  const input = $('msgInput');
  const start = input.selectionStart ?? input.value.length;
  const end = input.selectionEnd ?? input.value.length;
  input.value = input.value.slice(0, start) + em + input.value.slice(end);
  const pos = start + em.length;
  input.setSelectionRange(pos, pos);
  input.focus();
  autosizeInput();
  syncSendBtn();
}

/* ---------- events ---------- */
function bindEvents() {
  $('loginBtn').addEventListener('click', login);
  $('loginName').addEventListener('keydown', (e) => { if (e.key === 'Enter') login(); });
  $('loginId').addEventListener('keydown', (e) => { if (e.key === 'Enter') login(); });

  $('themeBtn').addEventListener('click', (e) => { e.stopPropagation(); cycleTheme(); });
  $('menuBtn').addEventListener('click', toggleMainMenu);
  $('newChatMenuBtn').addEventListener('click', openNewChat);
  $('logoutBtn').addEventListener('click', logout);

  $('searchInput').addEventListener('input', debounce(renderChatList, 120));
  document.querySelectorAll('.tab').forEach((btn) => {
    btn.addEventListener('click', () => {
      state.filter = btn.dataset.filter;
      saveStore();
      render();
    });
  });

  $('fabNewChat').addEventListener('click', openNewChat);
  $('closeNewChat').addEventListener('click', closeNewChat);
  $('cancelNewChat').addEventListener('click', closeNewChat);
  $('createNewChat').addEventListener('click', createNewChat);
  $('newChatName').addEventListener('keydown', (e) => { if (e.key === 'Enter') createNewChat(); });
  $('newChatModal').addEventListener('click', (e) => { if (e.target === $('newChatModal')) closeNewChat(); });

  $('backBtn').addEventListener('click', () => { state.activeChatId = null; saveStore(); render(); });
  $('chatSearchBtn').addEventListener('click', () => { $('searchInput').focus(); toast('বাম পাশের সার্চ বক্স ব্যবহার করুন'); });
  $('chatMenuBtn').addEventListener('click', toggleChatMenu);
  $('clearChatBtn').addEventListener('click', clearCurrentChat);
  $('deleteChatBtn').addEventListener('click', deleteCurrentChat);

  $('emojiBtn').addEventListener('click', toggleEmojiPicker);
  $('attachBtn').addEventListener('click', () => $('fileInput').click());
  $('fileInput').addEventListener('change', handleFilePick);

  $('sendBtn').addEventListener('click', sendMessage);
  $('msgInput').addEventListener('input', () => { autosizeInput(); syncSendBtn(); });
  $('msgInput').addEventListener('keydown', (e) => {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      sendMessage();
    }
  });

  document.addEventListener('click', (e) => {
    if (!e.target.closest('#mainMenu') && !e.target.closest('#menuBtn')) $('mainMenu').classList.add('hidden');
    if (!e.target.closest('#chatMenu') && !e.target.closest('#chatMenuBtn')) $('chatMenu').classList.add('hidden');
    if (!e.target.closest('#emojiPicker') && !e.target.closest('#emojiBtn')) closeEmojiPicker();
  });

  window.addEventListener('resize', () => {
    if (activeChat()) scrollToBottom(false);
  });
}

/* ---------- start ---------- */
document.addEventListener('DOMContentLoaded', showSplashThenStart);
