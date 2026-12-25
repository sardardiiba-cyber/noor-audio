const $ = (id) => document.getElementById(id);
const audio = $("audio");
const CONFIG_KEY = "noor-site-config-v1";
const defaultConfig = {
  appearance: { theme: "dark", accent: "gold", font: "Vazirmatn", density: "comfortable" },
  branding: { brandName: "NOOR", headlinePrefix: "اندیشه‌ای برای", headlineAccent: "روشن‌تر زیستن", welcomeCopy: "روایتی از سیره، اندیشه و آثار؛ برای آنان که در جست‌وجوی معنا هستند." },
  sections: [],
  buttons: []
};
const state = {
  tracks: [],
  current: null,
  favorites: new Set(safeParse(localStorage.getItem("noor-favorites"), [])),
  filter: "all",
  query: "",
  repeat: false,
  shuffle: false,
  sleepTimer: null,
  config: loadConfig()
};

function safeParse(value, fallback) {
  try { return value ? JSON.parse(value) : fallback; } catch { return fallback; }
}
function loadConfig() {
  const saved = safeParse(localStorage.getItem(CONFIG_KEY), {});
  return {
    appearance: { ...defaultConfig.appearance, ...(saved.appearance || {}) },
    branding: { ...defaultConfig.branding, ...(saved.branding || {}) },
    sections: Array.isArray(saved.sections) ? saved.sections : [],
    buttons: Array.isArray(saved.buttons) ? saved.buttons : []
  };
}
function saveConfig() {
  localStorage.setItem(CONFIG_KEY, JSON.stringify(state.config));
  $("adminStatus").textContent = "تنظیمات در همین دستگاه ذخیره شد.";
}
function escapeHtml(value) {
  return String(value ?? "").replace(/[&<>"']/g, c => ({ "&":"&amp;", "<":"&lt;", ">":"&gt;", '"':"&quot;", "'":"&#39;" }[c]));
}
function makeId(prefix) {
  return prefix + "-" + Date.now().toString(36) + "-" + Math.random().toString(36).slice(2, 6);
}
function safeDestination(value) {
  const url = String(value || "").trim();
  if (url.startsWith("#") && /^[#][a-zA-Z0-9_-]+$/.test(url)) return url;
  try {
    const parsed = new URL(url, location.href);
    if (parsed.protocol === "https:" && parsed.origin !== location.origin) return parsed.href;
  } catch {}
  return "";
}
function applyAppearance() {
  const a = state.config.appearance;
  document.body.classList.toggle("light", a.theme === "light");
  document.body.classList.toggle("accent-jade", a.accent === "jade");
  document.body.classList.toggle("accent-blue", a.accent === "blue");
  document.body.classList.toggle("density-spacious", a.density === "spacious");
  document.body.classList.toggle("density-compact", a.density === "compact");
  document.documentElement.style.setProperty("--font", a.font === "Tahoma" ? "Tahoma,sans-serif" : "'" + a.font + "',Tahoma,sans-serif");
  $("appearanceTheme").value = a.theme;
  $("appearanceAccent").value = a.accent;
  $("appearanceFont").value = a.font;
  $("appearanceDensity").value = a.density;
  const b = state.config.branding;
  $("brandName").textContent = b.brandName;
  $("brandNameInput").value = b.brandName;
  $("welcomeHeadlinePrefix").textContent = b.headlinePrefix;
  $("welcomeHeadlineAccent").textContent = b.headlineAccent;
  $("welcomeCopy").textContent = b.welcomeCopy;
  $("headlinePrefixInput").value = b.headlinePrefix;
  $("headlineAccentInput").value = b.headlineAccent;
  $("welcomeCopyInput").value = b.welcomeCopy;
  localStorage.setItem("noor-theme", a.theme);
}
function renderManagedSections() {
  const top = $("managedTop");
  const bottom = $("managedBottom");
  top.replaceChildren(); bottom.replaceChildren();
  const ordered = [...state.config.sections].sort((a,b) => (a.order || 0) - (b.order || 0));
  for (const section of ordered) {
    if (section.visible === false) continue;
    const article = document.createElement("section");
    article.className = "managed-section";
    article.id = "section-" + section.id;
    const eyebrow = document.createElement("span");
    eyebrow.className = "eyebrow";
    eyebrow.textContent = section.eyebrow || "NOOR · یادداشت";
    const title = document.createElement("h2");
    title.textContent = section.title || "بخش تازه";
    const body = document.createElement("p");
    body.textContent = section.body || "محتوای این بخش هنوز تنظیم نشده است.";
    const ornament = document.createElement("div");
    ornament.className = "section-ornament";
    ornament.textContent = "✳";
    article.append(eyebrow, title, body, ornament);
    (section.placement === "bottom" ? bottom : top).append(article);
  }
}
function renderQuickActions() {
  const root = $("quickActions");
  root.replaceChildren();
  for (const item of state.config.buttons) {
    if (item.visible === false) continue;
    const href = safeDestination(item.url);
    if (!href) continue;
    const link = document.createElement("a");
    link.className = "quick-action";
    link.href = href;
    if (href.startsWith("https://")) { link.target = "_blank"; link.rel = "noopener noreferrer"; }
    const icon = document.createElement("span");
    icon.textContent = item.icon || "✧";
    const label = document.createElement("span");
    label.textContent = item.label || "دسترسی";
    link.append(icon, label);
    root.append(link);
  }
}
function renderManaged() {
  renderManagedSections();
  renderQuickActions();
  renderSectionManager();
  renderButtonManager();
}

const digits = (n) => String(n).padStart(2, "0");
function formatTime(seconds) {
  if (!Number.isFinite(seconds) || seconds < 0) return "00:00";
  const s = Math.floor(seconds);
  return s >= 3600 ? `${Math.floor(s/3600)}:${digits(Math.floor(s%3600/60))}:${digits(s%60)}` : `${digits(Math.floor(s/60))}:${digits(s%60)}`;
}
function faNumber(n) { return String(n).replace(/[0-9]/g, d => "۰۱۲۳۴۵۶۷۸۹"[d]); }
function message(text) { $("playerMessage").textContent = text; }
function saveFavorites() { localStorage.setItem("noor-favorites", JSON.stringify([...state.favorites])); }
function isFavorite(id) { return state.favorites.has(id); }

async function loadTracks() {
  try {
    const response = await fetch("tracks.json", { cache: "no-store" });
    if (!response.ok) throw new Error("فهرست صوت‌ها دریافت نشد.");
    const data = await response.json();
    state.tracks = Array.isArray(data.tracks) ? data.tracks : [];
  } catch (error) {
    state.tracks = [];
    message("بارگذاری فهرست صوت‌ها ناموفق بود. صفحه را دوباره بارگذاری کنید.");
  }
  renderTracks();
}
function renderTracks() {
  const list = $("trackList");
  const filtered = state.tracks.filter(track => {
    const matchesQuery = `${track.title} ${track.artist}`.toLowerCase().includes(state.query.toLowerCase());
    return matchesQuery && (state.filter === "all" || isFavorite(track.id));
  });
  $("trackCount").textContent = faNumber(state.tracks.length) + " صوت";
  if (!filtered.length) {
    list.innerHTML = '<div class="empty-state">هنوز صوتی در این بخش وجود ندارد.</div>';
    return;
  }
  list.innerHTML = filtered.map(track => {
    const active = state.current?.id === track.id;
    return `<article class="track-item">
      <div class="track-thumb">ن</div>
      <div class="track-info"><strong>${escapeHtml(track.title)}</strong><span>${escapeHtml(track.artist || "بدون توضیح")}</span></div>
      <button class="track-action" data-fav="${escapeHtml(track.id)}" aria-label="علاقه‌مندی">${isFavorite(track.id) ? "♥" : "♡"}</button>
      <button class="track-action play" data-play="${escapeHtml(track.id)}" aria-label="پخش">${active && !audio.paused ? "Ⅱ" : "▶"}</button>
    </article>`;
  }).join("");
}
function selectTrack(track, autoplay = true) {
  if (!track) return;
  if (!track.src) {
    state.current = track;
    updateTrackInfo();
    message("این صوت هنوز به فایل یا لینک مستقیم متصل نشده است.");
    renderTracks();
    return;
  }
  state.current = track;
  audio.src = track.src;
  audio.load();
  updateTrackInfo();
  if (autoplay) audio.play().then(() => message("در حال پخش")).catch(() => message("پخش آغاز نشد؛ لینک صوت را بررسی کنید."));
  renderTracks();
}
function updateTrackInfo() {
  $("trackTitle").textContent = state.current?.title || "هنوز فایلی انتخاب نشده";
  $("trackArtist").textContent = state.current?.artist || "یک صوت از فهرست انتخاب کنید";
  $("favoriteCurrent").textContent = isFavorite(state.current?.id) ? "♥ علاقه‌مندی" : "♡ علاقه‌مندی";
}
function togglePlay() {
  if (!state.current) {
    const first = state.tracks.find(t => t.src);
    if (first) selectTrack(first);
    else message("ابتدا باید منبع صوتی اضافه شود.");
    return;
  }
  if (!audio.src) { message("برای این صوت هنوز منبع پخش تعریف نشده است."); return; }
  if (audio.paused) audio.play().then(() => message("در حال پخش")).catch(() => message("پخش ممکن نشد؛ منبع صوت را بررسی کنید."));
  else audio.pause();
}
function toggleFavorite(id) {
  if (!id) return;
  state.favorites.has(id) ? state.favorites.delete(id) : state.favorites.add(id);
  saveFavorites(); updateTrackInfo(); renderTracks();
}
function nextTrack() {
  const playable = state.tracks.filter(t => t.src);
  if (!playable.length) { message("هنوز منبع صوتی برای پخش ثبت نشده است."); return; }
  let index = playable.findIndex(t => t.id === state.current?.id);
  index = state.shuffle ? Math.floor(Math.random() * playable.length) : (index + 1) % playable.length;
  selectTrack(playable[index]);
}

function renderSectionManager() {
  const root = $("sectionManager");
  const items = [...state.config.sections].sort((a,b) => (a.order || 0) - (b.order || 0));
  root.innerHTML = items.length ? items.map((item,index) => `
    <div class="manager-item" data-section-row="${escapeHtml(item.id)}">
      <div class="manager-order"><button type="button" data-move-section="${escapeHtml(item.id)}" data-direction="-1" aria-label="بالا">↑</button><button type="button" data-move-section="${escapeHtml(item.id)}" data-direction="1" aria-label="پایین">↓</button></div>
      <div class="manager-main"><strong>${escapeHtml(item.title)}</strong><small>${item.placement === "bottom" ? "پس از کتابخانه صوتی" : "پیش از بخش صوتی"} · #section-${escapeHtml(item.id)}</small></div>
      <label class="manager-status"><input type="checkbox" data-toggle-section="${escapeHtml(item.id)}" ${item.visible === false ? "" : "checked"}> نمایش</label>
      <div class="manager-actions"><button type="button" data-edit-section="${escapeHtml(item.id)}">ویرایش</button><button type="button" class="delete-item" data-delete-section="${escapeHtml(item.id)}">حذف</button></div>
    </div>`).join("") : '<div class="empty-manager">هنوز بخش سفارشی نساخته‌اید. از «افزودن بخش» شروع کنید.</div>';
}
function renderButtonManager() {
  const root = $("buttonManager");
  const items = state.config.buttons;
  root.innerHTML = items.length ? items.map((item,index) => `
    <div class="manager-item" data-button-row="${escapeHtml(item.id)}">
      <div class="manager-order"><button type="button" data-move-button="${escapeHtml(item.id)}" data-direction="-1" aria-label="بالا">↑</button><button type="button" data-move-button="${escapeHtml(item.id)}" data-direction="1" aria-label="پایین">↓</button></div>
      <div class="manager-main"><strong>${escapeHtml(item.icon || "✧")}　${escapeHtml(item.label)}</strong><small>${escapeHtml(item.url)}</small></div>
      <label class="manager-status"><input type="checkbox" data-toggle-button="${escapeHtml(item.id)}" ${item.visible === false ? "" : "checked"}> نمایش</label>
      <div class="manager-actions"><button type="button" data-edit-button="${escapeHtml(item.id)}">ویرایش</button><button type="button" class="delete-item" data-delete-button="${escapeHtml(item.id)}">حذف</button></div>
    </div>`).join("") : '<div class="empty-manager">هنوز دکمه‌ای تعریف نشده است. می‌توانید دسترسی سریع به بخش‌های مختلف اضافه کنید.</div>';
}
function openSectionEditor(item) {
  $("sectionEditor").hidden = false;
  $("sectionId").value = item?.id || "";
  $("sectionTitle").value = item?.title || "";
  $("sectionEyebrow").value = item?.eyebrow || "";
  $("sectionBody").value = item?.body || "";
  $("sectionPlacement").value = item?.placement || "top";
  $("sectionEditorTitle").textContent = item ? "ویرایش بخش" : "افزودن بخش تازه";
  $("sectionEditor").scrollIntoView({ behavior:"smooth", block:"nearest" });
}
function openButtonEditor(item) {
  $("buttonEditor").hidden = false;
  $("buttonId").value = item?.id || "";
  $("buttonLabel").value = item?.label || "";
  $("buttonUrl").value = item?.url || "";
  $("buttonIcon").value = item?.icon || "✧";
  $("buttonEditorTitle").textContent = item ? "ویرایش دکمه" : "افزودن دکمه تازه";
  $("buttonEditor").scrollIntoView({ behavior:"smooth", block:"nearest" });
}
function moveItem(collection, id, direction) {
  const list = state.config[collection];
  const index = list.findIndex(item => item.id === id);
  const next = index + direction;
  if (index < 0 || next < 0 || next >= list.length) return;
  [list[index], list[next]] = [list[next], list[index]];
  list.forEach((item,i) => item.order = i);
  saveConfig(); renderManaged();
}

$("playBtn").addEventListener("click", togglePlay);
$("backBtn").addEventListener("click", () => { audio.currentTime = Math.max(0, audio.currentTime - 15); });
$("forwardBtn").addEventListener("click", () => { audio.currentTime = Math.min(audio.duration || 0, audio.currentTime + 15); });
$("seekBar").addEventListener("input", e => { if (Number.isFinite(audio.duration)) audio.currentTime = audio.duration * Number(e.target.value) / 1000; });
$("speedSelect").addEventListener("change", e => { audio.playbackRate = Number(e.target.value); });
$("repeatBtn").addEventListener("click", () => { state.repeat = !state.repeat; $("repeatBtn").style.color = state.repeat ? "var(--gold-bright)" : ""; message(state.repeat ? "تکرار یک صوت فعال شد." : "تکرار غیرفعال شد."); });
$("shuffleBtn").addEventListener("click", () => { state.shuffle = !state.shuffle; $("shuffleBtn").style.color = state.shuffle ? "var(--gold-bright)" : ""; message(state.shuffle ? "پخش تصادفی فعال شد." : "پخش عادی فعال شد."); });
$("favoriteCurrent").addEventListener("click", () => toggleFavorite(state.current?.id));
$("searchInput").addEventListener("input", e => { state.query = e.target.value; renderTracks(); });
document.querySelectorAll(".filter").forEach(button => button.addEventListener("click", () => {
  state.filter = button.dataset.filter;
  document.querySelectorAll(".filter").forEach(b => b.classList.toggle("active", b === button));
  renderTracks();
}));
$("trackList").addEventListener("click", e => {
  const fav = e.target.closest("[data-fav]");
  const play = e.target.closest("[data-play]");
  if (fav) toggleFavorite(fav.dataset.fav);
  if (play) {
    const track = state.tracks.find(t => t.id === play.dataset.play);
    if (state.current?.id === track?.id && audio.src) togglePlay(); else selectTrack(track);
  }
});
audio.addEventListener("timeupdate", () => {
  $("currentTime").textContent = formatTime(audio.currentTime);
  $("totalTime").textContent = formatTime(audio.duration);
  $("seekBar").value = audio.duration ? Math.round(audio.currentTime / audio.duration * 1000) : 0;
});
audio.addEventListener("play", () => { $("playBtn").textContent = "Ⅱ"; renderTracks(); });
audio.addEventListener("pause", () => { $("playBtn").textContent = "▶"; renderTracks(); });
audio.addEventListener("ended", () => { if (state.repeat) { audio.currentTime = 0; audio.play(); } else nextTrack(); });
audio.addEventListener("error", () => message("خطا در بارگذاری صوت؛ لینک مستقیم یا فایل را بررسی کنید."));
$("sleepBtn").addEventListener("click", () => {
  const minutes = Number(prompt("تایمر خواب چند دقیقه باشد؟ (مثلاً ۱۵، ۳۰ یا ۴۵)", "۳۰"));
  if (!Number.isFinite(minutes) || minutes <= 0) return;
  clearTimeout(state.sleepTimer);
  state.sleepTimer = setTimeout(() => { audio.pause(); message("تایمر خواب پخش را متوقف کرد."); }, minutes * 60000);
  message(`تایمر خواب برای ${faNumber(minutes)} دقیقه تنظیم شد.`);
});

function openAdmin() {
  const dialog = $("adminDialog");
  if (typeof dialog.showModal === "function") dialog.showModal();
  else dialog.setAttribute("open", "");
}
function closeAdmin() {
  const dialog = $("adminDialog");
  if (typeof dialog.close === "function") dialog.close();
  else dialog.removeAttribute("open");
}
$("openAdmin").addEventListener("click", openAdmin);
$("footerManage").addEventListener("click", openAdmin);
$("closeAdmin").addEventListener("click", closeAdmin);
$("closeAdminBottom").addEventListener("click", closeAdmin);
$("adminDialog").addEventListener("click", e => { if (e.target === $("adminDialog")) closeAdmin(); });
document.querySelectorAll(".admin-tab").forEach(tab => tab.addEventListener("click", () => {
  document.querySelectorAll(".admin-tab").forEach(item => item.classList.toggle("active", item === tab));
  document.querySelectorAll(".admin-pane").forEach(pane => pane.classList.toggle("active", pane.id === "pane-" + tab.dataset.tab));
}));
$("addSection").addEventListener("click", () => openSectionEditor(null));
$("addButton").addEventListener("click", () => openButtonEditor(null));
document.querySelectorAll("[data-cancel]").forEach(button => button.addEventListener("click", () => {
  $(button.dataset.cancel + "Editor").hidden = true;
}));
$("sectionEditor").addEventListener("submit", e => {
  e.preventDefault();
  const id = $("sectionId").value || makeId("section");
  const old = state.config.sections.find(item => item.id === id);
  const item = {
    id, title:$("sectionTitle").value.trim(), eyebrow:$("sectionEyebrow").value.trim(),
    body:$("sectionBody").value.trim(), placement:$("sectionPlacement").value,
    visible: old ? old.visible !== false : true, order: old ? old.order : state.config.sections.length
  };
  if (!item.title) return;
  if (old) Object.assign(old,item); else state.config.sections.push(item);
  $("sectionEditor").hidden = true;
  saveConfig(); renderManaged(); $("adminStatus").textContent = "بخش ذخیره شد.";
});
$("buttonEditor").addEventListener("submit", e => {
  e.preventDefault();
  const label = $("buttonLabel").value.trim();
  const url = safeDestination($("buttonUrl").value);
  if (!label || !url) { $("adminStatus").textContent = "نشانی باید یک شناسه بخش (#section-id) یا لینک HTTPS معتبر باشد."; return; }
  const id = $("buttonId").value || makeId("button");
  const old = state.config.buttons.find(item => item.id === id);
  const item = { id, label, url, icon:$("buttonIcon").value.trim() || "✧", visible:old ? old.visible !== false : true, order:old ? old.order : state.config.buttons.length };
  if (old) Object.assign(old,item); else state.config.buttons.push(item);
  $("buttonEditor").hidden = true;
  saveConfig(); renderManaged(); $("adminStatus").textContent = "دکمه ذخیره شد.";
});
$("sectionManager").addEventListener("click", e => {
  const edit = e.target.closest("[data-edit-section]");
  const del = e.target.closest("[data-delete-section]");
  const move = e.target.closest("[data-move-section]");
  if (edit) openSectionEditor(state.config.sections.find(item => item.id === edit.dataset.editSection));
  if (del) {
    const item = state.config.sections.find(x => x.id === del.dataset.deleteSection);
    if (item && confirm("این بخش حذف شود؟")) { state.config.sections = state.config.sections.filter(x => x.id !== item.id); saveConfig(); renderManaged(); }
  }
  if (move) moveItem("sections", move.dataset.moveSection, Number(move.dataset.direction));
});
$("sectionManager").addEventListener("change", e => {
  const input = e.target.closest("[data-toggle-section]");
  if (!input) return;
  const item = state.config.sections.find(x => x.id === input.dataset.toggleSection);
  if (item) { item.visible = input.checked; saveConfig(); renderManagedSections(); }
});
$("buttonManager").addEventListener("click", e => {
  const edit = e.target.closest("[data-edit-button]");
  const del = e.target.closest("[data-delete-button]");
  const move = e.target.closest("[data-move-button]");
  if (edit) openButtonEditor(state.config.buttons.find(item => item.id === edit.dataset.editButton));
  if (del) {
    const item = state.config.buttons.find(x => x.id === del.dataset.deleteButton);
    if (item && confirm("این دکمه حذف شود؟")) { state.config.buttons = state.config.buttons.filter(x => x.id !== item.id); saveConfig(); renderButtonManager(); renderQuickActions(); }
  }
  if (move) moveItem("buttons", move.dataset.moveButton, Number(move.dataset.direction));
});
$("buttonManager").addEventListener("change", e => {
  const input = e.target.closest("[data-toggle-button]");
  if (!input) return;
  const item = state.config.buttons.find(x => x.id === input.dataset.toggleButton);
  if (item) { item.visible = input.checked; saveConfig(); renderQuickActions(); }
});
$("saveAppearance").addEventListener("click", () => {
  state.config.appearance = {
    theme:$("appearanceTheme").value, accent:$("appearanceAccent").value,
    font:$("appearanceFont").value, density:$("appearanceDensity").value
  };
  state.config.branding = {
    brandName:$("brandNameInput").value.trim() || "NOOR",
    headlinePrefix:$("headlinePrefixInput").value.trim(),
    headlineAccent:$("headlineAccentInput").value.trim(),
    welcomeCopy:$("welcomeCopyInput").value.trim()
  };
  saveConfig(); applyAppearance();
});
$("resetAppearance").addEventListener("click", () => {
  state.config.appearance = { ...defaultConfig.appearance };
  state.config.branding = { ...defaultConfig.branding };
  applyAppearance(); saveConfig();
});
$("themeToggle").addEventListener("click", () => {
  state.config.appearance.theme = document.body.classList.contains("light") ? "dark" : "light";
  applyAppearance(); saveConfig();
});
$("exportConfig").addEventListener("click", () => {
  const blob = new Blob([JSON.stringify(state.config,null,2)], {type:"application/json"});
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url; a.download = "noor-settings-backup.json"; a.click();
  URL.revokeObjectURL(url);
});
$("importConfig").addEventListener("change", async e => {
  const file = e.target.files?.[0];
  if (!file) return;
  try {
    const imported = JSON.parse(await file.text());
    if (!imported || !Array.isArray(imported.sections) || !Array.isArray(imported.buttons)) throw new Error("invalid");
    state.config = {
      appearance:{...defaultConfig.appearance,...(imported.appearance || {})},
      branding:{...defaultConfig.branding,...(imported.branding || {})},
      sections:imported.sections.filter(x => x && typeof x.id === "string" && typeof x.title === "string"),
      buttons:imported.buttons.filter(x => x && typeof x.id === "string" && typeof x.label === "string" && safeDestination(x.url))
    };
    saveConfig(); applyAppearance(); renderManaged();
    $("adminStatus").textContent = "نسخه پشتیبان با موفقیت بازیابی شد.";
  } catch { $("adminStatus").textContent = "فایل پشتیبان معتبر نیست یا ساختار آن پشتیبانی نمی‌شود."; }
  e.target.value = "";
});

applyAppearance();
renderManaged();
loadTracks();
if ("serviceWorker" in navigator && location.protocol.startsWith("http")) {
  window.addEventListener("load", () => navigator.serviceWorker.register("./sw.js").catch(() => {}));
}
