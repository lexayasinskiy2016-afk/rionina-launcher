// Lumen Visuals — клиентский мод с визуалами (HUD, частицы, крылья, нимб, меню на правый Shift).
// Файл лежит на сайте Rionina; при скачивании проверяется контрольная сумма, чтобы его нельзя было подменить.
const path = require('path');
const fsp = require('fs/promises');
const net = require('./net');
const mp = require('./multiplayer');

const LUMEN = {
  version: '1.3',
  gameVersion: '1.21.4',
  file: 'lumen-visuals-1.3.jar',
  sha1: 'ff6c8dc3ba69a7880b5263ac38c79917a8c1ae98',
  size: 2994340,
};

function siteUrl(repoSpec) {
  const [owner, repo] = String(repoSpec || '').split('/');
  return `https://${owner}.github.io/${repo}/${LUMEN.file}`;
}

/** Ставит Fabric 1.21.4 и Lumen Visuals. Возвращает id сборки для запуска. */
async function install(mc, repoSpec, onProgress) {
  const versionId = await mp.ensureFabricBuild(mc, LUMEN.gameVersion, onProgress);
  const modsDir = path.join(await mc.gameDir(versionId), 'mods');
  onProgress?.({ stage: 'Скачиваем Lumen Visuals', done: 0, total: LUMEN.size });
  // Старые версии Lumen убираем, чтобы не было двух копий
  for (const f of await fsp.readdir(modsDir).catch(() => [])) {
    if (/^lumen-visuals-.*\.jar$/i.test(f) && f !== LUMEN.file) await fsp.rm(path.join(modsDir, f), { force: true });
  }
  let got = 0;
  await net.download(siteUrl(repoSpec), path.join(modsDir, LUMEN.file), {
    sha1: LUMEN.sha1, size: LUMEN.size,
    onBytes: (n) => { got += n; onProgress?.({ stage: 'Скачиваем Lumen Visuals', done: got, total: LUMEN.size }); },
  });
  return versionId;
}

async function status(mc) {
  const builds = (await mc.listInstalled()).filter((v) => v.loader === 'fabric' && v.gameVersion === LUMEN.gameVersion);
  for (const b of builds) {
    const file = path.join(await mc.gameDir(b.id), 'mods', LUMEN.file);
    if (await net.fileOk(file, LUMEN.sha1, LUMEN.size)) return { installed: true, versionId: b.id, ...LUMEN };
  }
  return { installed: false, ...LUMEN };
}

module.exports = { install, status, LUMEN };
