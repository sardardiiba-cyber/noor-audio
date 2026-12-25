const $ = (id) => document.getElementById(id);
const audio = $("audio");
const state = { tracks: [], current: null, favorites: new Set(JSON.parse(localStorage.getItem("noor-favorites") || "[]")), filter: "all", query: "", repeat: false, shuffle: false, sleepTimer: null, sleepInterval: null };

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
function escapeHtml(value) {
  return String(value ?? "").replace(/[&<>"']/g, c => ({ "&":"&amp;", "<":"&lt;", ">":"&gt;", '"':"&quot;", "'":"&#39;" }[c]));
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
    else message("ابتدا باید لینک یا فایل صوتی به فهرست اضافه شود.");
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
  if (!state.tracks.length) return;
  const playable = state.tracks.filter(t => t.src);
  if (!playable.length) { message("هنوز منبع صوتی برای پخش ثبت نشده است."); return; }
  let index = playable.findIndex(t => t.id === state.current?.id);
  index = state.shuffle ? Math.floor(Math.random() * playable.length) : (index + 1) % playable.length;
  selectTrack(playable[index]);
}

$("playBtn").addEventListener("click", togglePlay);
$("backBtn").addEventListener("click", () => { audio.currentTime = Math.max(0, audio.currentTime - 15); });
$("forwardBtn").addEventListener("click", () => { audio.currentTime = Math.min(audio.duration || 0, audio.currentTime + 15); });
$("seekBar").addEventListener("input", e => { if (Number.isFinite(audio.duration)) audio.currentTime = audio.duration * Number(e.target.value) / 1000; });
$("speedSelect").addEventListener("change", e => { audio.playbackRate = Number(e.target.value); });
$("repeatBtn").addEventListener("click", () => { state.repeat = !state.repeat; $("repeatBtn").style.color = state.repeat ? "var(--gold2)" : ""; message(state.repeat ? "تکرار یک صوت فعال شد." : "تکرار غیرفعال شد."); });
$("shuffleBtn").addEventListener("click", () => { state.shuffle = !state.shuffle; $("shuffleBtn").style.color = state.shuffle ? "var(--gold2)" : ""; message(state.shuffle ? "پخش تصادفی فعال شد." : "پخش عادی فعال شد."); });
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

$("themeToggle").addEventListener("click", () => {
  document.body.classList.toggle("light");
  localStorage.setItem("noor-theme", document.body.classList.contains("light") ? "light" : "dark");
});
if (localStorage.getItem("noor-theme") === "light") document.body.classList.add("light");

$("sleepBtn").addEventListener("click", () => {
  const minutes = Number(prompt("تایمر خواب چند دقیقه باشد؟ (مثلاً ۱۵، ۳۰ یا ۴۵)", "۳۰"));
  if (!Number.isFinite(minutes) || minutes <= 0) return;
  clearTimeout(state.sleepTimer);
  state.sleepTimer = setTimeout(() => { audio.pause(); message("تایمر خواب پخش را متوقف کرد."); }, minutes * 60000);
  message(`تایمر خواب برای ${faNumber(minutes)} دقیقه تنظیم شد.`);
});
if ("serviceWorker" in navigator && location.protocol.startsWith("http")) {
  window.addEventListener("load", () => navigator.serviceWorker.register("./sw.js").catch(() => {}));
}
loadTracks();
