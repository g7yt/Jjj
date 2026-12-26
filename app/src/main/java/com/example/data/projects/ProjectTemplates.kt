package com.example.data.projects

import com.example.data.model.ProjectCategory
import com.example.data.model.ProjectTemplate
import com.example.data.model.TemplateFileSpec

object ProjectTemplates {

    val all: List<ProjectTemplate> = listOf(
        ProjectTemplate(
            id = "tpl_task_board",
            name = "Pulse Task Board",
            description = "Modern dark-mode Kanban task manager with status filters and instant adding.",
            category = ProjectCategory.WEB_APPS,
            techStack = "HTML, CSS, JavaScript",
            files = listOf(
                TemplateFileSpec(
                    "index.html", "html",
                    """<!DOCTYPE html>
<html lang="en">
<head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1.0"><title>Pulse Tasks</title><link rel="stylesheet" href="styles.css"></head>
<body>
  <div class="app">
    <header><div><h1>Pulse Tasks</h1><p>Focus on what ships today.</p></div><span class="pill" id="stat">0/0 done</span></header>
    <form id="form" class="composer"><input id="inp" placeholder="Add a new task..." required /><button type="submit">Add</button></form>
    <div class="tabs"><button class="tab active" data-f="all">All</button><button class="tab" data-f="open">Active</button><button class="tab" data-f="done">Done</button></div>
    <ul id="list"></ul>
  </div>
  <script src="app.js"></script>
</body></html>"""
                ),
                TemplateFileSpec(
                    "styles.css", "css",
                    """* { box-sizing: border-box; margin: 0; padding: 0; font-family: system-ui, sans-serif; }
body { background: #09090B; color: #FAFAFA; padding: 20px; }
.app { max-width: 600px; margin: 0 auto; display: flex; flex-direction: column; gap: 16px; }
header { display: flex; justify-content: space-between; align-items: center; }
header h1 { font-size: 24px; letter-spacing: -0.02em; }
header p { color: #A1A1AA; font-size: 13px; margin-top: 2px; }
.pill { background: #18181B; border: 1px solid #27272A; padding: 6px 12px; border-radius: 999px; font-size: 12px; color: #A78BFA; }
.composer { display: flex; gap: 8px; }
.composer input { flex: 1; background: #18181B; border: 1px solid #27272A; color: #FAFAFA; padding: 12px 14px; border-radius: 12px; outline: none; }
.composer button { background: linear-gradient(135deg,#8B5CF6,#3B82F6); color: #fff; border: none; padding: 0 18px; border-radius: 12px; font-weight: 600; cursor: pointer; }
.tabs { display: flex; gap: 8px; }
.tab { background: #111114; border: 1px solid #27272A; color: #A1A1AA; padding: 7px 14px; border-radius: 999px; cursor: pointer; font-size: 12px; }
.tab.active { background: #2E1065; border-color: #8B5CF6; color: #FAFAFA; }
ul { list-style: none; display: flex; flex-direction: column; gap: 8px; }
li { display: flex; align-items: center; gap: 12px; background: #18181B; border: 1px solid #27272A; padding: 12px 14px; border-radius: 12px; }
li span { flex: 1; font-size: 14px; }
li.done span { text-decoration: line-through; color: #71717A; }
.del { background: transparent; border: none; color: #71717A; cursor: pointer; font-size: 16px; }"""
                ),
                TemplateFileSpec(
                    "app.js", "javascript",
                    """let filter = 'all';
let tasks = [
  { id: 1, text: 'Ship landing page hero', done: true },
  { id: 2, text: 'Connect OpenRouter free model', done: false },
  { id: 3, text: 'Export project archive as ZIP', done: false }
];
const list = document.getElementById('list');
const stat = document.getElementById('stat');
function render() {
  const shown = tasks.filter(t => filter === 'all' || (filter === 'done' ? t.done : !t.done));
  list.innerHTML = shown.map(t => '<li class="' + (t.done ? 'done' : '') + '"><input type="checkbox" ' + (t.done ? 'checked' : '') + ' onchange="toggle(' + t.id + ')" /><span>' + t.text + '</span><button class="del" onclick="removeTask(' + t.id + ')">×</button></li>').join('');
  stat.textContent = tasks.filter(t => t.done).length + '/' + tasks.length + ' done';
}
window.toggle = id => { tasks = tasks.map(t => t.id === id ? { ...t, done: !t.done } : t); render(); };
window.removeTask = id => { tasks = tasks.filter(t => t.id !== id); render(); };
document.getElementById('form').onsubmit = e => {
  e.preventDefault();
  const inp = document.getElementById('inp');
  if (!inp.value.trim()) return;
  tasks.unshift({ id: Date.now(), text: inp.value.trim(), done: false });
  inp.value = ''; render();
};
document.querySelectorAll('.tab').forEach(btn => btn.onclick = () => {
  document.querySelectorAll('.tab').forEach(b => b.classList.remove('active'));
  btn.classList.add('active'); filter = btn.dataset.f; render();
});
render();"""
                )
            )
        ),
        ProjectTemplate(
            id = "tpl_saas_dashboard",
            name = "MetricFlow SaaS",
            description = "Linear-inspired analytics dashboard with KPI cards and animated bar chart.",
            category = ProjectCategory.SAAS_DASHBOARDS,
            techStack = "HTML, CSS, SVG, JS",
            files = listOf(
                TemplateFileSpec(
                    "index.html", "html",
                    """<!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1.0"><title>MetricFlow</title><link rel="stylesheet" href="styles.css"></head>
<body>
  <main class="wrap">
    <header><div><small class="tag">LIVE OVERVIEW</small><h1>MetricFlow Analytics</h1></div><select id="range"><option value="7">Last 7d</option><option value="30">Last 30d</option></select></header>
    <section class="grid">
      <div class="kpi"><span>MRR</span><strong id="mrr">$28,400</strong><em class="up">+14.2%</em></div>
      <div class="kpi"><span>Active Users</span><strong id="users">4,920</strong><em class="up">+9.8%</em></div>
      <div class="kpi"><span>Latency</span><strong id="lat">142ms</strong><em class="up">-18ms</em></div>
    </section>
    <section class="panel"><h3>Daily Requests</h3><div id="bars" class="bars"></div></section>
  </main>
  <script src="app.js"></script>
</body></html>"""
                ),
                TemplateFileSpec(
                    "styles.css", "css",
                    """* { box-sizing:border-box; margin:0; padding:0; font-family:system-ui,sans-serif; }
body { background:#09090B; color:#FAFAFA; padding:20px; }
.wrap { max-width:720px; margin:0 auto; display:flex; flex-direction:column; gap:16px; }
header { display:flex; justify-content:space-between; align-items:flex-end; }
.tag { color:#A78BFA; font-size:11px; letter-spacing:0.08em; }
h1 { font-size:24px; margin-top:4px; }
select { background:#18181B; border:1px solid #27272A; color:#FAFAFA; padding:8px 12px; border-radius:10px; }
.grid { display:grid; grid-template-columns:repeat(3,1fr); gap:10px; }
.kpi { background:#18181B; border:1px solid #27272A; border-radius:14px; padding:14px; display:flex; flex-direction:column; gap:4px; }
.kpi span { color:#A1A1AA; font-size:12px; }
.kpi strong { font-size:20px; }
.up { color:#10B981; font-style:normal; font-size:12px; }
.panel { background:#18181B; border:1px solid #27272A; border-radius:16px; padding:16px; }
.panel h3 { font-size:14px; margin-bottom:16px; color:#D4D4D8; }
.bars { display:flex; align-items:flex-end; gap:10px; height:160px; }
.bar { flex:1; border-radius:8px 8px 4px 4px; background:linear-gradient(180deg,#8B5CF6,#3B82F6); transition:height 0.4s ease; }"""
                ),
                TemplateFileSpec(
                    "app.js", "javascript",
                    """const data = { '7': [42,68,54,88,76,95,84], '30': [30,45,62,55,70,79,88,92,80,96] };
const bars = document.getElementById('bars');
function draw(k) {
  bars.innerHTML = data[k].map(v => '<div class="bar" style="height:' + v + '%"></div>').join('');
  document.getElementById('mrr').textContent = k === '7' ? '$28,400' : '$112,900';
  document.getElementById('users').textContent = k === '7' ? '4,920' : '18,340';
}
document.getElementById('range').onchange = e => draw(e.target.value);
draw('7');"""
                )
            )
        ),
        ProjectTemplate(
            id = "tpl_portfolio",
            name = "DevFolio Studio",
            description = "Sleek minimal developer portfolio with hero, project cards, and contact trigger.",
            category = ProjectCategory.PORTFOLIO,
            techStack = "HTML, CSS",
            files = listOf(
                TemplateFileSpec(
                    "index.html", "html",
                    """<!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1.0"><title>Alex Rivera — Engineer</title><link rel="stylesheet" href="styles.css"></head>
<body><main class="page">
  <section class="hero"><div class="dot">Available for work</div><h1>Designing crisp AI & web products.</h1><p>Full-stack engineer crafting developer tools, fast interfaces, and open-source utilities.</p><a class="cta" href="#work">View Selected Work</a></section>
  <section id="work" class="cards">
    <article><span>2026</span><h3>OpenForge CLI</h3><p>Zero-config terminal router for free-tier open-weight models.</p></article>
    <article><span>2025</span><h3>VectorCanvas</h3><p>Collaborative browser shader playground with instant exports.</p></article>
  </section>
</main></body></html>"""
                ),
                TemplateFileSpec(
                    "styles.css", "css",
                    """* { box-sizing:border-box; margin:0; padding:0; font-family:system-ui,sans-serif; }
body { background:#09090B; color:#FAFAFA; padding:24px; }
.page { max-width:640px; margin:0 auto; display:flex; flex-direction:column; gap:36px; }
.dot { display:inline-block; font-size:12px; color:#10B981; border:1px solid #064E3B; background:rgba(16,185,129,0.1); padding:5px 12px; border-radius:999px; margin-bottom:14px; }
h1 { font-size:34px; line-height:1.12; letter-spacing:-0.03em; margin-bottom:12px; }
.hero p { color:#A1A1AA; font-size:15px; line-height:1.6; margin-bottom:20px; }
.cta { display:inline-block; background:#FAFAFA; color:#09090B; padding:11px 18px; border-radius:10px; font-weight:600; text-decoration:none; font-size:13px; }
.cards { display:grid; grid-template-columns:1fr; gap:12px; }
article { background:#18181B; border:1px solid #27272A; border-radius:16px; padding:18px; }
article span { font-size:11px; color:#A78BFA; font-family:monospace; }
article h3 { font-size:18px; margin:6px 0; }
article p { font-size:13.5px; color:#A1A1AA; line-height:1.5; }"""
                )
            )
        ),
        ProjectTemplate(
            id = "tpl_pomodoro",
            name = "FocusPulse Timer",
            description = "Minimalist Pomodoro timer with Start/Pause/Reset and session progress ring.",
            category = ProjectCategory.INTERACTIVE_TOOLS,
            techStack = "HTML, CSS, JS",
            files = listOf(
                TemplateFileSpec(
                    "index.html", "html",
                    """<!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1.0"><title>FocusPulse</title><link rel="stylesheet" href="styles.css"></head>
<body><main class="center"><div class="ring"><div id="time">25:00</div><small id="mode">Deep Work</small></div>
<div class="btns"><button id="start" class="p">Start</button><button id="reset">Reset</button></div></main><script src="app.js"></script></body></html>"""
                ),
                TemplateFileSpec(
                    "styles.css", "css",
                    """* { box-sizing:border-box; margin:0; padding:0; font-family:system-ui,sans-serif; }
body { background:#09090B; color:#FAFAFA; height:100vh; display:flex; align-items:center; justify-content:center; }
.center { display:flex; flex-direction:column; align-items:center; gap:24px; }
.ring { width:220px; height:220px; border-radius:50%; border:6px solid #27272A; border-top-color:#8B5CF6; display:flex; flex-direction:column; align-items:center; justify-content:center; background:#111114; }
#time { font-size:46px; font-weight:700; font-variant-numeric:tabular-nums; }
small { color:#A1A1AA; margin-top:4px; }
.btns { display:flex; gap:12px; }
button { padding:11px 22px; border-radius:12px; border:1px solid #27272A; background:#18181B; color:#FAFAFA; font-weight:600; cursor:pointer; }
.p { background:linear-gradient(135deg,#8B5CF6,#3B82F6); border:none; }"""
                ),
                TemplateFileSpec(
                    "app.js", "javascript",
                    """let secs = 1500, timer = null;
const timeEl = document.getElementById('time'), btn = document.getElementById('start');
function fmt(s) { return String(Math.floor(s/60)).padStart(2,'0') + ':' + String(s%60).padStart(2,'0'); }
btn.onclick = () => {
  if (timer) { clearInterval(timer); timer = null; btn.textContent = 'Start'; return; }
  btn.textContent = 'Pause';
  timer = setInterval(() => { if (secs > 0) { secs--; timeEl.textContent = fmt(secs); } else { clearInterval(timer); timer = null; btn.textContent = 'Done'; } }, 1000);
};
document.getElementById('reset').onclick = () => { clearInterval(timer); timer = null; secs = 1500; timeEl.textContent = fmt(secs); btn.textContent = 'Start'; };"""
                )
            )
        ),
        ProjectTemplate(
            id = "tpl_game_clicker",
            name = "Neon Reflex Tap",
            description = "Fast-paced browser mini-game with live score, streak multiplier, and countdown.",
            category = ProjectCategory.SIMPLE_GAMES,
            techStack = "HTML, CSS, JS",
            files = listOf(
                TemplateFileSpec(
                    "index.html", "html",
                    """<!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1.0"><title>Neon Reflex</title><link rel="stylesheet" href="styles.css"></head>
<body><main class="g"><header><span>Score: <b id="sc">0</b></span><span>Time: <b id="tm">20</b>s</span></header><div id="arena"><button id="orb"></button></div><button id="go">Start Game</button></main><script src="app.js"></script></body></html>"""
                ),
                TemplateFileSpec(
                    "styles.css", "css",
                    """* { box-sizing:border-box; margin:0; padding:0; font-family:system-ui,sans-serif; }
body { background:#09090B; color:#FAFAFA; padding:18px; }
.g { max-width:440px; margin:0 auto; display:flex; flex-direction:column; gap:14px; }
header { display:flex; justify-content:space-between; font-size:15px; background:#18181B; padding:12px 16px; border-radius:12px; border:1px solid #27272A; }
#arena { position:relative; height:320px; background:#111114; border:1px solid #27272A; border-radius:18px; overflow:hidden; }
#orb { position:absolute; width:54px; height:54px; border-radius:50%; border:none; background:radial-gradient(circle at 30% 30%,#C4B5FD,#8B5CF6,#3B82F6); box-shadow:0 0 24px rgba(139,92,246,0.65); cursor:pointer; display:none; }
#go { background:linear-gradient(135deg,#8B5CF6,#3B82F6); border:none; color:#fff; padding:12px; border-radius:12px; font-weight:600; cursor:pointer; }"""
                ),
                TemplateFileSpec(
                    "app.js", "javascript",
                    """let score = 0, t = 20, loop = null;
const orb = document.getElementById('orb'), arena = document.getElementById('arena');
function jump() {
  const maxX = arena.clientWidth - 60, maxY = arena.clientHeight - 60;
  orb.style.left = Math.max(4, Math.random() * maxX) + 'px';
  orb.style.top = Math.max(4, Math.random() * maxY) + 'px';
}
orb.onclick = () => { score++; document.getElementById('sc').textContent = score; jump(); };
document.getElementById('go').onclick = () => {
  clearInterval(loop); score = 0; t = 20;
  document.getElementById('sc').textContent = '0'; document.getElementById('tm').textContent = '20';
  orb.style.display = 'block'; jump();
  loop = setInterval(() => { t--; document.getElementById('tm').textContent = t; if (t <= 0) { clearInterval(loop); orb.style.display = 'none'; } }, 1000);
};"""
                )
            )
        )
    )
}
