// أنوار العِترة المُطهَّرة — غلاف سطح المكتب (Electron)
// لا يغيّر شيئاً من التطبيق نفسه: يحمّل app/index.html كما هو، ويضيف:
//  - الأذان التلقائي دون الحاجة للمس الشاشة (autoplayPolicy)
//  - البقاء في صينية النظام عند إغلاق النافذة ليُرفع الأذان في وقته
//  - خيار التشغيل مع ويندوز
const { app, BrowserWindow, Tray, Menu, shell, session, nativeImage, dialog } = require('electron');
const path = require('path');
const fs = require('fs');

app.setAppUserModelId('com.anwar.alitra');

const startHidden = process.argv.includes('--hidden');
let win = null, tray = null, quitting = false, cfg = {};
let cfgPath;

function loadCfg() { try { cfg = JSON.parse(fs.readFileSync(cfgPath, 'utf8')); } catch (e) { cfg = {}; } }
function saveCfg() { try { fs.writeFileSync(cfgPath, JSON.stringify(cfg)); } catch (e) {} }

// ===== التحديث التلقائي (GitHub Releases) =====
// يتحقق electron-updater من بصمة sha512 للتحديث قبل تثبيته؛ بيانات المستخدم (userData) لا تُمسّ.
let autoUpdater = null, updateAsked = false;
function setupUpdater() {
  if (!app.isPackaged || process.platform === 'darwin') return; // التحديث التلقائي على ماك يتطلب توقيعاً
  try { autoUpdater = require('electron-updater').autoUpdater; } catch (e) { return; }
  autoUpdater.autoDownload = true;
  autoUpdater.autoInstallOnAppQuit = true;   // إن تجاهل المستخدم الرسالة يُثبَّت التحديث عند الإغلاق الفعلي
  autoUpdater.on('error', () => {});          // فشل التحديث لا يؤثر على النسخة الحالية
  autoUpdater.on('update-downloaded', (info) => {
    if (updateAsked) return; updateAsked = true;
    dialog.showMessageBox(win || undefined, {
      type: 'info', buttons: ['إعادة التشغيل الآن', 'لاحقاً'], defaultId: 0, cancelId: 1,
      title: 'تحديث جديد', message: 'تم تنزيل الإصدار ' + info.version, detail: 'أعد تشغيل التطبيق لإكمال التحديث.'
    }).then((r) => { if (r.response === 0) { quitting = true; autoUpdater.quitAndInstall(); } else { updateAsked = false; } });
  });
  const check = () => { try { autoUpdater.checkForUpdates().catch(() => {}); } catch (e) {} };
  setTimeout(check, 15000);
  setInterval(check, 6 * 60 * 60 * 1000);
}

// ===== التشغيل مع بدء الجهاز (ليُرفع الأذان دون فتح التطبيق يدوياً) =====
// ويندوز وماك عبر إعدادات النظام، ولينكس عبر ملف autostart. يُفعَّل مرة واحدة ثم يُحترم اختيار المستخدم.
const linuxAutoFile = () => path.join(app.getPath('appData'), 'autostart', 'anwar-al-itra.desktop');
function getAutoStart() {
  if (process.platform === 'linux') return fs.existsSync(linuxAutoFile());
  return !!app.getLoginItemSettings({ args: ['--hidden'] }).openAtLogin;
}
function setAutoStart(on) {
  if (process.platform !== 'linux') { app.setLoginItemSettings({ openAtLogin: on, args: ['--hidden'] }); return; }
  try {
    if (!on) { fs.rmSync(linuxAutoFile(), { force: true }); return; }
    const raw = process.env.APPIMAGE || process.execPath;
    if (/[\r\n]/.test(raw)) return; // لا نكتب مساراً فيه فاصل أسطر في ملف .desktop (حقن أوامر)
    const exe = raw.replace(/["\\`$]/g, '\\$&').replace(/%/g, '%%'); // % رمز خاص في Exec
    fs.mkdirSync(path.dirname(linuxAutoFile()), { recursive: true });
    fs.writeFileSync(linuxAutoFile(), '[Desktop Entry]\nType=Application\nName=Anwar Al-Itra\nExec="' + exe + '" --hidden\nTerminal=false\n');
  } catch (e) {}
}
function autoStartOnce() {
  if (!app.isPackaged || cfg.autoStartSet) return;
  setAutoStart(true); cfg.autoStartSet = true; saveCfg();
}

function showWindow() {
  if (!win) return;
  if (win.isMinimized()) win.restore();
  win.show(); win.focus();
}

function createWindow() {
  win = new BrowserWindow({
    width: 1280, height: 860, minWidth: 360, minHeight: 600,
    backgroundColor: '#020d0a',
    title: 'أنوار العِترة المُطهَّرة',
    icon: path.join(__dirname, 'build', 'icon.png'),
    show: false, autoHideMenuBar: true,
    webPreferences: {
      contextIsolation: true, nodeIntegration: false, sandbox: true, spellcheck: false,
      autoplayPolicy: 'no-user-gesture-required', // الأذان يُشغَّل تلقائياً دون لمس الشاشة
      backgroundThrottling: false                  // المؤقّتات تعمل بدقة والنافذة مخفية
    }
  });
  win.removeMenu();
  // ملف التطبيق منفصل عن البرنامج: resources\app-content\index.html (يمكن تعديله دون إعادة بناء)
  const contentDir = app.isPackaged ? path.join(process.resourcesPath, 'app-content') : path.join(__dirname, 'app');
  win.loadFile(path.join(contentDir, 'index.html'));
  win.once('ready-to-show', () => { if (!startHidden && !(process.platform === 'darwin' && app.getLoginItemSettings().wasOpenedAtLogin)) win.show(); });

  // إغلاق النافذة = إخفاؤها في الصينية، والخروج الحقيقي من قائمة الصينية فقط
  win.on('close', (e) => {
    if (quitting) return;
    e.preventDefault(); win.hide();
    if (!cfg.trayHintShown && tray && tray.displayBalloon) {
      cfg.trayHintShown = true; saveCfg();
      try { tray.displayBalloon({ title: 'أنوار العِترة', content: 'التطبيق يعمل في الخلفية ليرفع الأذان في وقته. للخروج: انقر بزر الفأرة الأيمن على الأيقونة.' }); } catch (err) {}
    }
  });

  // الروابط الخارجية في المتصفح الافتراضي لا داخل التطبيق
  const openSafe = (u) => { try { const p = new URL(u); if (p.protocol === 'https:') shell.openExternal(p.href); /* https فقط: لا نفتح روابط غير مشفّرة أو بروتوكولات أخرى */ } catch (_) {} };
  win.webContents.setWindowOpenHandler(({ url }) => { openSafe(url); return { action: 'deny' }; });
  win.webContents.on('will-navigate', (e, url) => {
    const own = require('url').pathToFileURL(path.join(contentDir, 'index.html')).href;
    let same = false;
    try { const u = new URL(url); u.hash = ''; u.search = ''; same = u.href === own; } catch (_) {}
    if (!same) { e.preventDefault(); openSafe(url); }
  });
  win.webContents.on('will-attach-webview', (e) => e.preventDefault());
}

function createTray() {
  let img = nativeImage.createFromPath(path.join(__dirname, 'build', 'icon.png'));
  try { img = img.resize({ width: 32, height: 32 }); } catch (e) {}
  tray = new Tray(img);
  tray.setToolTip('أنوار العِترة المُطهَّرة');
  const build = () => Menu.buildFromTemplate([
    { label: 'فتح التطبيق', click: showWindow },
    { type: 'separator' },
    { label: 'التشغيل مع بدء الجهاز (لرفع الأذان)', type: 'checkbox', checked: getAutoStart(),
      click: (item) => { setAutoStart(item.checked); } },
    { label: 'التحقق من التحديثات', click: () => { try { if (autoUpdater) autoUpdater.checkForUpdates().catch(() => {}); } catch (e) {} } },
    { type: 'separator' },
    { label: 'خروج', click: () => { quitting = true; app.quit(); } }
  ]);
  tray.setContextMenu(build());
  tray.on('click', showWindow);
  tray.on('right-click', () => tray.setContextMenu(build()));
}

// خادم واجهات القرآن/الأوقات يسمح بالطلبات من أي أصل، لكن صفحة محلية (file://) قد ترسل أصلاً "null"،
// فنضمن ترويسة CORS لواجهات التطبيق المعروفة فقط.
function allowApiCors() {
  session.defaultSession.webRequest.onHeadersReceived({ urls: ['https://api.alquran.cloud/*', 'https://api.aladhan.com/*', 'https://ipapi.co/*', 'https://cdn.islamic.network/*', 'https://www.mp3quran.net/*', 'https://everyayah.com/*', 'https://*.mp3quran.net/*'] }, (details, cb) => {
    const h = details.responseHeaders || {};
    Object.keys(h).forEach((k) => { if (k.toLowerCase() === 'access-control-allow-origin') delete h[k]; });
    h['Access-Control-Allow-Origin'] = ['*'];
    cb({ responseHeaders: h });
  });
  // لا نمنح صلاحيات إضافية؛ تحديد الموقع تلقائياً يتم عبر عنوان الإنترنت لا عبر GPS
  session.defaultSession.setPermissionRequestHandler((wc, permission, cb, details) => {
    const url = (details && details.requestingUrl) || '';
    cb(permission === 'fullscreen' || (permission === 'notifications' && url.startsWith('file://')));
  });
}

if (!app.requestSingleInstanceLock()) {
  app.quit();
} else {
  app.on('second-instance', showWindow);
  app.whenReady().then(() => {
    cfgPath = path.join(app.getPath('userData'), 'desktop.json'); loadCfg();
    autoStartOnce(); allowApiCors(); createWindow(); createTray(); setupUpdater();
  });
  app.on('before-quit', () => { quitting = true; });
  app.on('window-all-closed', () => { /* نبقى في الصينية */ });
  app.on('activate', showWindow);
}

app.on('web-contents-created', (_e, contents) => {
  contents.on('will-attach-webview', (ev) => ev.preventDefault());
  contents.setWindowOpenHandler(() => ({ action: 'deny' }));
});
