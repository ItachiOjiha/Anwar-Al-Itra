// يدمج أيقونة التطبيق ومعلومات الإصدار في ملف exe على ويندوز دون الحاجة إلى wine (بديل rcedit).
const fs = require('fs'), path = require('path');
exports.default = async function (ctx) {
  if (ctx.electronPlatformName !== 'win32') return;
  const exe = path.join(ctx.appOutDir, ctx.packager.appInfo.productFilename + '.exe');
  const PE = await import('pe-library'), RE = await import('resedit');
  const pe = PE.NtExecutable.from(fs.readFileSync(exe)), res = PE.NtExecutableResource.from(pe);
  const icon = RE.Data.IconFile.from(fs.readFileSync(path.join(ctx.packager.projectDir, 'build', 'icon.ico')));
  RE.Resource.IconGroupEntry.replaceIconsForResource(res.entries, 1, 1033, icon.icons.map((i) => i.data));
  const vi = RE.Resource.VersionInfo.fromEntries(res.entries)[0], v = ctx.packager.appInfo.version.split('.').concat(['0', '0', '0']).slice(0, 3).map(Number);
  vi.setStringValues({ lang: 1033, codepage: 1200 }, { FileDescription: 'Anwar Al-Itra', ProductName: 'Anwar Al-Itra', CompanyName: 'Anwar Al-Itra', LegalCopyright: 'Copyright 2026 Anwar Al-Itra', InternalName: 'Anwar Al-Itra', OriginalFilename: 'Anwar Al-Itra.exe' });
  vi.setFileVersion(v[0], v[1], v[2], 0, 1033); vi.setProductVersion(v[0], v[1], v[2], 0, 1033);
  vi.outputToResourceEntries(res.entries); res.outputResource(pe);
  fs.writeFileSync(exe, Buffer.from(pe.generate()));
  console.log('  • exe branded with icon:', exe);
};
