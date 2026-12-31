const TOKEN_KEY = 'clawroot.token';
const LS = {
  token: () => localStorage.getItem(TOKEN_KEY) || '',
  setToken: (v) => localStorage.setItem(TOKEN_KEY, v),
  theme: () => localStorage.getItem('clawroot.theme') || 'system',
  setTheme: (v) => localStorage.setItem('clawroot.theme', v),
};

const STAGE_LABELS = {
  queued: '排队中',
  resolve: '解析镜像',
  download: '下载镜像',
  extract: '解压容器',
  finalize: '配置容器',
  done: '完成',
  failed: '失败',
};

const stageLabel = (stage) => STAGE_LABELS[stage] || stage;

const qs = (sel, root = document) => root.querySelector(sel);
const qsa = (sel, root = document) => Array.from(root.querySelectorAll(sel));

let state = { config: null, containers: [], distros: [], providers: [], region: 'auto', info: null, docker: null, files: { name: '', path: '/' } };
let token = new URLSearchParams(location.search).get('token') || LS.token();
let term = null, fit = null, ws = null, tick = null;

function toast(msg, kind = '') {
  const el = document.createElement('div');
  el.className = 'toast ' + kind;
  el.textContent = msg;
  qs('#toasts').appendChild(el);
  setTimeout(() => el.remove(), 2600);
}

async function api(path, opts = {}) {
  const headers = Object.assign({ 'Content-Type': 'application/json' }, opts.headers || {});
  if (token) headers['X-ClawRoot-Token'] = token;
  const res = await fetch(path, Object.assign({}, opts, { headers }));
  if (res.status === 401) {
    qs('#token-overlay').hidden = false;
    throw new Error('unauthorized');
  }
  const text = await res.text();
  let data = null;
  try { data = text ? JSON.parse(text) : null; } catch (e) { data = text; }
  if (!res.ok) throw new Error((data && data.error) || ('http ' + res.status));
  return data;
}

function applyTheme(theme) {
  const t = theme === 'system'
    ? (window.matchMedia('(prefers-color-scheme: light)').matches ? 'light' : 'dark')
    : theme;
  document.documentElement.dataset.theme = t;
}

function showView(name) {
  qsa('.view').forEach((v) => { v.hidden = v.id !== 'view-' + name; });
  qsa('.tab').forEach((t) => t.classList.toggle('on', t.dataset.goto === name));
  if (name === 'files') loadFiles(state.files.path);
  if (name === 'docker') loadDocker();
  if (name === 'settings') renderSettings();
}

function escapeHtml(s) {
  return String(s == null ? '' : s).replace(/[&<>"']/g, (c) => (
    { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]
  ));
}

function fmtBytes(n) {
  if (!n) return '0 B';
  const u = ['B', 'KiB', 'MiB', 'GiB', 'TiB'];
  let i = 0;
  while (n >= 1024 && i < u.length - 1) { n /= 1024; i++; }
  return n.toFixed(n < 10 && i > 0 ? 1 : 0) + ' ' + u[i];
}

async function loadDocker() {
  try {
    state.docker = await api('/api/docker');
  } catch (e) {
    state.docker = { supported: false, message: e.message || '读取 Docker 状态失败', guide: [] };
  }
  renderDocker();
}

function renderDocker() {
  const el = qs('#docker-content');
  if (!el) return;
  const d = state.docker;
  if (!d) {
    el.innerHTML = '<div class="card"><p class="hint">读取中…</p></div>';
    return;
  }
  const guide = (d.guide || []).map((line) => `<p class="hint">${escapeHtml(line)}</p>`).join('');
  if (!d.supported) {
    el.innerHTML = `<div class="card"><h3>${escapeHtml(d.message || '当前平台不支持 Docker 环境安装')}</h3>${guide}</div>`;
    return;
  }
  const status = [
    `Docker CLI：${d.installed ? '已安装' : '未安装'}`,
    `Docker daemon：${d.running ? '运行中' : '未运行'}`,
    d.version ? `版本：${d.version}` : '',
  ].filter(Boolean).map((line) => `<p class="hint">${escapeHtml(line)}</p>`).join('');
  let action = '';
  if (d.platform === 'linux') {
    const note = d.needs_root ? '<p class="hint">安装需要 root 权限；如果当前不是 root，可使用 sudo clawroot docker install，或在有免密 sudo 的会话中重试。</p>' : '';
    if (!d.running) {
      action = `${note}<button class="primary" id="docker-install">安装 / 启动 Docker Engine</button>`;
    } else if (d.needs_root) {
      action = note;
    }
  } else if (d.platform === 'windows') {
    action = '<p class="hint">Windows 请到 Windows GUI 的 Docker 页安装 WSL Docker Engine 或 Docker Desktop。</p>';
  }
  const message = d.message ? `<p class="hint">${escapeHtml(d.message)}</p>` : '';
  el.innerHTML = `<div class="card"><h3>本机 Docker</h3>${status}${message}${action}</div>
    <div class="card"><h3>远程 Docker 主机</h3>${guide}</div>`;
  const btn = qs('#docker-install');
  if (btn) {
    btn.onclick = async () => {
      btn.disabled = true;
      btn.textContent = '安装中…';
      try {
        const r = await api('/api/docker/install', { method: 'POST', body: JSON.stringify({ target: 'host' }) });
        state.docker = r.status;
        renderDocker();
        toast('Docker 环境已安装', 'ok');
      } catch (e) {
        toast(e.message, 'err');
        btn.disabled = false;
        btn.textContent = '安装 / 启动 Docker Engine';
      }
    };
  }
}

async function boot() {
  applyTheme(LS.theme());
  try {
    state.info = await api('/api/ping');
    if (state.info && state.info.auth === false) qs('#token-overlay').hidden = true;
    qs('#statusline').textContent = 'api ' + state.info.version + ' · ' + state.info.platform;
    qs('#pill-arch').textContent = state.info.arch;
    qs('#about-version').textContent = state.info.version;
    qs('#about-home').textContent = state.info.home;
  } catch (e) {
    qs('#statusline').textContent = 'offline';
  }
  await Promise.all([loadConfig(), loadDistros(), loadContainers()]);
  loadDrive();
  const q = new URLSearchParams(location.search);
  const initialView = q.get('view') || '';
  if (initialView === 'terminal') openTerminal(q.get('name') || '');
  else if (initialView && qs('#view-' + initialView)) showView(initialView);
}

async function loadConfig() {
  try {
    state.config = await api('/api/settings');
    state.region = state.config.region || 'auto';
    if (state.config.theme && !localStorage.getItem('clawroot.theme')) {
      LS.setTheme(state.config.theme);
      applyTheme(state.config.theme);
    }
    qs('#pill-region').textContent = state.region;
  } catch (e) { }
}

async function loadDistros() {
  try {
    const data = await api('/api/distros');
    state.distros = data.distros || [];
  } catch (e) { state.distros = []; }
  try {
    const m = await api('/api/mirrors');
    state.providers = m.providers || [];
  } catch (e) { state.providers = []; }
  renderDistros();
}

async function loadContainers() {
  try {
    const data = await api('/api/containers');
    state.containers = data.containers || [];
  } catch (e) { state.containers = []; }
  renderContainers();
  renderFileSelect();
}

function renderDistros() {
  const grid = qs('#distro-grid');
  const filter = (qs('#distro-search').value || '').toLowerCase();
  grid.innerHTML = '';
  state.distros
    .filter((d) => !filter || d.id.includes(filter) || d.title.toLowerCase().includes(filter))
    .forEach((d) => {
      const card = document.createElement('button');
      card.className = 'dt-card';
      card.innerHTML = `
        <span class="dot" style="background:${d.color || '#4f8cff'}">${d.icon || d.id[0].toUpperCase()}</span>
        <strong>${d.title}</strong>
        <small>${d.pkg}</small>`;
      card.onclick = () => openInstall(d);
      grid.appendChild(card);
    });
}

function renderContainers() {
  const wrap = qs('#containers');
  wrap.innerHTML = '';
  qs('#empty-containers').hidden = state.containers.length > 0;
  state.containers.forEach((c) => {
    const color = (state.distros.find((d) => d.id === c.distro) || {}).color || '#4f8cff';
    const icon = (state.distros.find((d) => d.id === c.distro) || {}).icon || c.distro[0].toUpperCase();
    const card = document.createElement('div');
    card.className = 'card glass ct-card';
    card.innerHTML = `
      <div class="ct-top">
        <span class="dot" style="background:${color}">${icon}</span>
        <div style="flex:1;min-width:0">
          <div class="ct-name">${c.name}</div>
          <div class="ct-sub">${c.title} ${c.release} · ${c.arch} · ${fmtBytes(c.total_size)}</div>
        </div>
        <span class="badge ${c.running ? 'run' : ''}">${c.running ? '运行中' : '已停止'}</span>
      </div>
      <div class="ct-actions">
        <button class="accent" data-act="terminal">终端</button>
        <button data-act="files">文件</button>
        <button data-act="more">更多</button>
      </div>`;
    qs('[data-act="terminal"]', card).onclick = () => openTerminal(c.name);
    qs('[data-act="files"]', card).onclick = () => { state.files = { name: c.name, path: '/' }; qs('#file-container').value = c.name; showView('files'); };
    qs('[data-act="more"]', card).onclick = () => openContainerMenu(c);
    wrap.appendChild(card);
  });
}

function openContainerMenu(c) {
  openSheet(c.name, `
    <div class="ct-actions" style="flex-direction:column;gap:10px">
      <button data-m="check">完整性检查</button>
      <button data-m="repair">修复容器</button>
      <button data-m="complete">补全文件</button>
      <button data-m="mt">挂载到共享盘</button>
      <button data-m="backup">导出备份路径</button>
      <button data-m="reset">重置容器</button>
      <button data-m="remove">删除容器</button>
    </div>
    <div class="log" id="menu-log"></div>`);
  const logEl = qs('#menu-log');
  const log = (s) => { logEl.textContent = (logEl.textContent + s + '\n').slice(-1200); };
  qsa('#sheet-body [data-m]').forEach((btn) => {
    btn.onclick = async () => {
      const act = btn.dataset.m;
      try {
        if (act === 'check') {
          log('检查中...');
          const r = await api(`/api/containers/${c.name}/check?deep=0&packages=0`);
          log(`完整性: ${r.ok ? '通过' : '异常'}  缺失 ${r.missing} 变更 ${r.changed}`);
          (r.messages || []).forEach(log);
          (r.issues || []).slice(0, 12).forEach((i) => log(`${i.kind} ${i.path}`));
          toast(r.ok ? '完整性检查通过' : '发现异常', r.ok ? 'ok' : 'err');
        } else if (act === 'repair') {
          log('修复中...');
          const r = await api(`/api/containers/${c.name}/repair`, { method: 'POST' });
          log('已恢复文件: ' + r.restored);
          toast('修复完成', 'ok');
        } else if (act === 'complete') {
          log('补全中...');
          const r = await api(`/api/containers/${c.name}/complete`, { method: 'POST' });
          log('已补齐文件: ' + r.restored);
          toast('补全完成', 'ok');
        } else if (act === 'mt') {
          const r = await api(`/api/containers/${c.name}/drive`, { method: 'POST', body: JSON.stringify({ mode: '' }) });
          log(`路径: ${r.target}`);
          toast('已准备共享盘目录', 'ok');
        } else if (act === 'backup') {
          log(`容器文件位于: ${c.rootfs}`);
          log('在 MT 管理器中可直接浏览该路径（需 Root）。');
        } else if (act === 'reset') {
          if (!confirm('重置会删除容器内所有数据，继续？')) return;
          log('重置中...');
          await api(`/api/containers/${c.name}/reset`, { method: 'POST' });
          await loadContainers();
          toast('已重置', 'ok');
        } else if (act === 'remove') {
          if (!confirm('删除容器 ' + c.name + '？')) return;
          await api(`/api/containers/${c.name}?force=1`, { method: 'DELETE' });
          await loadContainers();
          closeSheet();
          toast('已删除');
        }
      } catch (e) {
        log('错误: ' + e.message);
        toast(e.message, 'err');
      }
    };
  });
}

function openInstall(d) {
  const releases = d.prefer && d.prefer.length ? d.prefer : ['latest'];
  openSheet('安装 ' + d.title, `
    <div class="field"><span>版本</span>
      <div class="segment small" id="install-release">
        ${releases.map((r, i) => `<button data-v="${r}" class="${i === 0 ? 'on' : ''}">${r}</button>`).join('')}
      </div>
    </div>
    <div class="field"><span>容器名称</span><input class="input" id="install-name" value="${d.id}"></div>
    <div class="field"><span>下载源</span>
      <div class="segment small" id="install-region">
        <button data-v="auto" class="${state.region === 'auto' ? 'on' : ''}">自动</button>
        <button data-v="cn" class="${state.region === 'cn' ? 'on' : ''}">国内镜像</button>
        <button data-v="global" class="${state.region === 'global' ? 'on' : ''}">海外官方</button>
      </div>
    </div>
    <div class="field"><span>进度</span>
      <div class="progress"><i id="install-bar"></i></div>
      <div class="log" id="install-log"></div>
    </div>
    <button class="primary" id="install-go" style="width:100%">开始安装</button>`);

  let release = releases[0];
  let region = state.region;
  qsa('#install-release button').forEach((b) => b.onclick = () => {
    qsa('#install-release button').forEach((x) => x.classList.remove('on'));
    b.classList.add('on');
    release = b.dataset.v;
  });
  qsa('#install-region button').forEach((b) => b.onclick = () => {
    qsa('#install-region button').forEach((x) => x.classList.remove('on'));
    b.classList.add('on');
    region = b.dataset.v;
  });
  qs('#install-go').onclick = async () => {
    const name = qs('#install-name').value.trim() || d.id;
    qs('#install-go').disabled = true;
    qs('#install-log').textContent = '正在解析镜像...';
    try {
      const { job } = await api('/api/containers', {
        method: 'POST',
        body: JSON.stringify({ distro: d.id, release, name, region }),
      });
      await new Promise((resolve) => {
        const timer = setInterval(async () => {
          try {
            const j = await api('/api/jobs/' + job.id);
            const pct = j.total > 0 ? Math.min(100, (j.done / j.total) * 100) : null;
            qs('#install-bar').style.width = (pct === null ? 12 : pct) + '%';
            const sizeHint = j.stage === 'extract' && j.total > 0
              ? ` ${fmtBytes(j.done)} / ${fmtBytes(j.total)}`
              : '';
            qs('#install-log').textContent = `[${stageLabel(j.stage)}]${pct === null ? '' : ' ' + pct.toFixed(0) + '%'}${sizeHint}\n` + (j.logs || []).slice(-4).join('\n');
            if (!j.running) {
              clearInterval(timer);
              if (j.error) { toast('安装失败', 'err'); qs('#install-log').textContent += '\n' + j.error; }
              else { qs('#install-bar').style.width = '100%'; toast('安装完成', 'ok'); }
              resolve();
            }
          } catch (e) { clearInterval(timer); toast(e.message, 'err'); resolve(); }
        }, 700);
      });
      await loadContainers();
      setTimeout(() => { closeSheet(); showView('home'); }, j_delay());
    } catch (e) {
      toast(e.message, 'err');
    } finally {
      qs('#install-go').disabled = false;
    }
  };
}

function j_delay() { return 600; }

async function openTerminal(name) {
  const c = state.containers.find((x) => x.name === name);
  qs('#term-title').textContent = c ? c.name + ' · ' + c.release : name;
  qs('#terminal-shell').hidden = false;
  if (term) { term.dispose(); term = null; }
  const body = qs('#term-body');
  body.innerHTML = '';
  try {
    const ready = await api(`/api/containers/${name}/ready`);
    if (ready && ready.ok === false) {
      toast(ready.error || '容器不可用', 'err');
      body.innerHTML = `<div class="card glass" style="margin:12px"><h3>无法启动容器</h3>
        <p class="hint">${escapeHtml(ready.error || '')}</p>
        <div class="ct-actions" style="margin-top:12px">
          <button class="accent" id="term-fix">修复并重试</button>
          <button id="term-close">返回</button>
        </div>
        <div class="log" id="term-log"></div></div>`;
      qs('#term-fix').onclick = async () => {
        const log = qs('#term-log');
        try {
          log.textContent = '正在修复...';
          const r = await api(`/api/containers/${name}/repair`, { method: 'POST' });
          log.textContent = `已恢复 ${r.restored} 个文件，正在重连...`;
          closeTerminal();
          openTerminal(name);
        } catch (e) {
          log.textContent = '修复失败: ' + e.message;
        }
      };
      qs('#term-close').onclick = () => closeTerminal();
      return;
    }
  } catch (e) {
    toast(e.message, 'err');
    return;
  }
  term = new Terminal({
    fontSize: 13,
    fontFamily: 'ui-monospace, "JetBrains Mono", monospace',
    cursorBlink: true,
    allowProposedApi: true,
    theme: { background: '#050810', foreground: '#dfe6ff', cursor: '#4f8cff', selectionBackground: 'rgba(79,140,255,.35)' },
  });
  fit = new FitAddon.FitAddon();
  term.loadAddon(fit);
  term.open(body);
  fit.fit();

  const proto = location.protocol === 'https:' ? 'wss' : 'ws';
  const url = `${proto}://${location.host}/ws/terminal?name=${encodeURIComponent(name)}&cols=${term.cols}&rows=${term.rows}&token=${encodeURIComponent(token)}`;
  ws = new WebSocket(url);
  ws.binaryType = 'arraybuffer';
  ws.onopen = () => { fit.fit(); sendResize(); };
  ws.onmessage = (ev) => {
    if (typeof ev.data === 'string') term.write(ev.data);
    else term.write(new Uint8Array(ev.data));
  };
  ws.onclose = () => { term.write('\r\n\x1b[31m[连接已关闭]\x1b[0m\r\n'); };
  ws.onerror = () => { term.write('\r\n\x1b[31m[连接错误]\x1b[0m\r\n'); };
  term.onData((d) => {
    if (ws && ws.readyState === 1) ws.send(JSON.stringify({ t: 'data', data: d }));
  });
  term.onResize(() => sendResize());
  window.addEventListener('resize', onTermResize);
  tick = setInterval(() => { if (ws && ws.readyState === 1) sendResize(); }, 2500);
}

function sendResize() {
  if (!ws || ws.readyState !== 1 || !term) return;
  ws.send(JSON.stringify({ t: 'resize', cols: term.cols, rows: term.rows }));
}

function onTermResize() {
  if (fit && term && !qs('#terminal-shell').hidden) { fit.fit(); }
}

function closeTerminal() {
  qs('#terminal-shell').hidden = true;
  window.removeEventListener('resize', onTermResize);
  if (tick) clearInterval(tick);
  tick = null;
  if (ws) { try { ws.close(); } catch (e) { } ws = null; }
  if (term) { term.dispose(); term = null; }
  loadContainers();
}

function renderFileSelect() {
  const sel = qs('#file-container');
  sel.innerHTML = state.containers.map((c) => `<option value="${c.name}">${c.name}</option>`).join('');
  if (!state.files.name && state.containers.length) state.files.name = state.containers[0].name;
  sel.value = state.files.name;
  sel.onchange = () => { state.files = { name: sel.value, path: '/' }; loadFiles('/'); };
}

async function loadFiles(path) {
  const name = state.files.name || qs('#file-container').value;
  if (!name) { qs('#file-list').innerHTML = '<div class="frow">尚未安装容器</div>'; return; }
  state.files = { name, path };
  const data = await api(`/api/containers/${name}/files?path=${encodeURIComponent(path)}`);
  state.files.path = data.path;
  const crumbs = qs('#file-crumbs');
  const parts = data.path.split('/').filter(Boolean);
  crumbs.innerHTML = `<button data-path="/">/</button>` + parts.map((p, i) =>
    `<button data-path="/${parts.slice(0, i + 1).join('/')}">${p}</button>`).join('<span>/</span>');
  qsa('#file-crumbs button').forEach((b) => b.onclick = () => loadFiles(b.dataset.path));
  const list = qs('#file-list');
  list.innerHTML = '';
  const up = document.createElement('div');
  up.className = 'frow';
  up.innerHTML = '<span class="ico">↩</span><span>..</span>';
  up.onclick = () => loadFiles(parts.slice(0, -1).map((p) => '/' + p).join('') || '/');
  if (data.path !== '/') list.appendChild(up);
  (data.items || []).forEach((it) => {
    const row = document.createElement('div');
    row.className = 'frow';
    row.innerHTML = `<span class="ico">${it.dir ? '▸' : '·'}</span>
      <span style="flex:1;min-width:0;overflow:hidden;text-overflow:ellipsis;white-space:nowrap">${it.name}${it.link ? ' → ' + it.link : ''}</span>
      <span class="meta">${it.dir ? '' : fmtBytes(it.size)}</span>`;
    row.onclick = () => {
      if (it.dir) loadFiles((data.path === '/' ? '' : data.path) + '/' + it.name);
      else previewFile((data.path === '/' ? '' : data.path) + '/' + it.name);
    };
    list.appendChild(row);
  });
}

async function previewFile(path) {
  try {
    const data = await api(`/api/containers/${state.files.name}/file?path=${encodeURIComponent(path)}`);
    openSheet(path, data.text
      ? `<pre class="preview">${escapeHtml(data.data)}</pre>`
      : `<p class="hint">二进制文件，${fmtBytes(data.size)}。主机路径：</p><code>${data.host}</code>`);
  } catch (e) { toast(e.message, 'err'); }
}

function escapeHtml(s) {
  return s.replace(/[&<>]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;' })[c]);
}

async function saveToken() {
  const candidate = qs('#token-input').value.trim();
  if (!candidate) {
    toast('请输入访问令牌', 'err');
    return;
  }
  try {
    const res = await fetch('/api/ping', { headers: { 'X-ClawRoot-Token': candidate } });
    if (!res.ok) {
      toast('令牌无效，请检查后重试', 'err');
      return;
    }
  } catch (e) {
    toast('无法连接引擎', 'err');
    return;
  }
  token = candidate;
  LS.setToken(candidate);
  qs('#token-overlay').hidden = true;
  toast('令牌已保存', 'ok');
  boot();
}

function renderSettings() {
  const cfg = state.config || {};
  qs('#cfg-region').dataset.value = cfg.region || 'auto';
  qsa('#cfg-region button').forEach((b) => b.classList.toggle('on', b.dataset.v === (cfg.region || 'auto')));
  const chips = qs('#cfg-providers');
  const order = (cfg.providers || []).slice();
  chips.innerHTML = '';
  state.providers.forEach((p) => {
    if (!p.lxc) return;
    const idx = order.indexOf(p.id);
    const el = document.createElement('button');
    el.className = 'chip' + (idx >= 0 ? ' on' : '');
    el.textContent = (idx >= 0 ? (idx + 1) + '. ' : '') + p.name;
    el.onclick = async () => {
      const cur = (state.config.providers || []).slice();
      const at = cur.indexOf(p.id);
      if (at >= 0) cur.splice(at, 1); else cur.push(p.id);
      await saveConfig({ providers: cur });
      renderSettings();
    };
    chips.appendChild(el);
  });
  qs('#cfg-retries').value = cfg.download_retries || 3;
  qs('#cfg-integrity').checked = cfg.integrity_check !== false;
  qs('#cfg-deep').checked = !!cfg.integrity_deep;
  qs('#cfg-autorepair').checked = !!cfg.auto_repair;
  qs('#cfg-drivedir').value = cfg.drive_dir || '/storage/emulated/0/Download/ClawRoot';
  qs('#cfg-drivemode').dataset.value = cfg.drive_mode || 'auto';
  qsa('#cfg-drivemode button').forEach((b) => b.classList.toggle('on', b.dataset.v === (cfg.drive_mode || 'auto')));
  qs('#cfg-autodrive').checked = cfg.auto_drive !== false;
  qsa('#cfg-theme button').forEach((b) => b.classList.toggle('on', b.dataset.v === LS.theme()));
}

async function saveConfig(patch) {
  const next = Object.assign({}, state.config || {}, patch);
  try {
    state.config = await api('/api/settings', { method: 'POST', body: JSON.stringify(next) });
    state.region = state.config.region;
    qs('#pill-region').textContent = state.region;
    toast('已保存', 'ok');
  } catch (e) { toast(e.message, 'err'); }
}

async function runNetcheck() {
  const btn = qs('#netcheck-btn');
  if (!btn) return;
  btn.disabled = true;
  btn.textContent = '检查中…';
  try {
    const r = await api('/api/netcheck');
    const dns = (r.dns || []).join(', ') || '系统解析器';
    let html = `<div class="card"><h3>${escapeHtml(r.platform || '?')} · ${escapeHtml(r.region || '?')}</h3>
      <p class="hint">DNS（${escapeHtml(r.dns_mode || 'system')}）：${escapeHtml(dns)}</p></div>`;
    (r.providers || []).forEach((p) => {
      html += `<div class="card"><div class="row"><label>${escapeHtml(p.id)}</label>
        <span>${p.ok ? 'OK' : '失败'} · ${Number(p.latency_ms || 0)}ms</span></div>`;
      if (p.error) html += `<p class="hint">${escapeHtml(p.error)}</p>`;
      html += '</div>';
    });
    openSheet('网络诊断', html);
  } catch (e) {
    toast(e.message, 'err');
  } finally {
    btn.disabled = false;
    btn.textContent = '运行网络诊断';
  }
}

function openSheet(title, html) {
  qs('#sheet-title').textContent = title;
  qs('#sheet-body').innerHTML = html;
  qs('#sheet').hidden = false;
  qs('#sheet-backdrop').hidden = false;
}

function closeSheet() {
  qs('#sheet').hidden = true;
  qs('#sheet-backdrop').hidden = true;
}

function wire() {
  qsa('[data-goto]').forEach((el) => el.onclick = () => showView(el.dataset.goto));
  qs('#sheet-close').onclick = closeSheet;
  qs('#sheet-backdrop').onclick = closeSheet;
  qs('#term-back').onclick = closeTerminal;
  qs('#btn-refresh').onclick = () => { loadContainers(); toast('已刷新'); };
  qs('#btn-docker-refresh').onclick = () => { loadDocker(); toast('已刷新'); };
  qs('#netcheck-btn').onclick = runNetcheck;
  qs('#distro-search').oninput = renderDistros;
  qsa('#region-segment button').forEach((b) => b.onclick = async () => {
    qsa('#region-segment button').forEach((x) => x.classList.remove('on'));
    b.classList.add('on');
    await saveConfig({ region: b.dataset.region });
  });
  qs('#term-keys').onclick = () => { qs('#keybar').hidden = !qs('#keybar').hidden; };
  qsa('#keybar button').forEach((b) => b.onclick = () => {
    if (!term) return;
    const k = b.dataset.key;
    if (k.startsWith('Arrow')) {
      const map = { ArrowUp: '\u001b[A', ArrowDown: '\u001b[B', ArrowLeft: '\u001b[D', ArrowRight: '\u001b[C' };
      term.input(map[k], true);
      return;
    }
    term.input(k, true);
  });
  qs('#token-input').value = token;
  qs('#token-save').onclick = () => saveToken();
  qs('#token-input').addEventListener('keydown', (e) => {
    if (e.key === 'Enter') saveToken();
  });
  qsa('#cfg-region button').forEach((b) => b.onclick = async () => {
    qsa('#cfg-region button').forEach((x) => x.classList.remove('on'));
    b.classList.add('on');
    await saveConfig({ region: b.dataset.v });
  });
  qsa('#cfg-theme button').forEach((b) => b.onclick = async () => {
    LS.setTheme(b.dataset.v);
    applyTheme(b.dataset.v);
    await saveConfig({ theme: b.dataset.v });
    renderSettings();
  });
  qsa('#cfg-drivemode button').forEach((b) => b.onclick = async () => {
    qsa('#cfg-drivemode button').forEach((x) => x.classList.remove('on'));
    b.classList.add('on');
    await saveConfig({ drive_mode: b.dataset.v });
  });
  qs('#cfg-autodrive').onchange = (e) => saveConfig({ auto_drive: e.target.checked });
  qs('#cfg-retries').onchange = (e) => saveConfig({ download_retries: parseInt(e.target.value, 10) || 3 });
  qs('#cfg-integrity').onchange = (e) => saveConfig({ integrity_check: e.target.checked });
  qs('#cfg-deep').onchange = (e) => saveConfig({ integrity_deep: e.target.checked });
  qs('#cfg-autorepair').onchange = (e) => saveConfig({ auto_repair: e.target.checked });
  qs('#cfg-drivedir').onchange = (e) => saveConfig({ drive_dir: e.target.value.trim() || '/storage/emulated/0/Download/ClawRoot' });
  qs('#drive-sync').onclick = async () => {
    try {
      const st = await api('/api/drive', { method: 'POST', body: JSON.stringify({ mount_all: true }) });
      renderDrive(st);
      toast(st.writable ? '共享盘已同步' : '共享盘不可写，请授权存储权限', st.writable ? 'ok' : 'err');
    } catch (e) { toast(e.message, 'err'); }
  };
}

async function loadDrive() {
  try {
    const st = await api('/api/drive');
    renderDrive(st);
  } catch (e) { }
}

function renderDrive(st) {
  const el = qs('#about-drive');
  if (el) el.textContent = (st && (st.root || '')) + (st && st.writable ? '  (可写)' : '  (不可写)');
}

wire();
boot();
setInterval(() => { if (!qs('#view-home').hidden) loadContainers(); }, 15000);
