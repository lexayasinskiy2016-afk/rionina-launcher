// Lumen Visuals — клиентский мод с визуалами (HUD, частицы, крылья, нимб, меню на правый Shift).
// Файлы лежат на сайте Rionina; при скачивании проверяется контрольная сумма, чтобы их нельзя было подменить.
// Для каждой версии Minecraft — свой файл мода (исходники и сборка: mods/lumen-visuals).
const path = require('path');
const fsp = require('fs/promises');
const net = require('./net');
const mp = require('./multiplayer');

// Версия Minecraft → файл мода. Список берётся с сайта (lumen.json, его пишет сборка на GitHub);
// здесь — запасной вариант, если сайт недоступен.
const BUILDS = {
  '1.21.4': { file: 'lumen-visuals-1.3.jar', sha1: 'ff6c8dc3ba69a7880b5263ac38c79917a8c1ae98', size: 2994340 },
};
const DEFAULT_GAME = '1.21.4';
const LUMEN = { version: '1.3', gameVersion: DEFAULT_GAME, versions: Object.keys(BUILDS), ...BUILDS[DEFAULT_GAME] };
let loadedAt = 0;

function siteUrl(repoSpec, file) {
  const [owner, repo] = String(repoSpec || '').split('/');
  return `https://${owner}.github.io/${repo}/${file}`;
}

/** Обновляет список версий с сайта (не чаще раза в 10 минут). */
async function refresh(repoSpec) {
  if (Date.now() - loadedAt < 600_000) return;
  loadedAt = Date.now();
  try {
    const res = await fetch(`${siteUrl(repoSpec, 'lumen.json')}?t=${Date.now()}`, { signal: AbortSignal.timeout(10000) });
    if (!res.ok) return;
    const m = await res.json();
    for (const [mc, b] of Object.entries(m.builds || {})) {
      if (/^[\w.-]+$/.test(mc) && /^lumen-visuals-[\w.-]+\.jar$/.test(b.file) && /^[0-9a-f]{40}$/.test(b.sha1) && b.size > 0) BUILDS[mc] = b;
    }
    LUMEN.version = String(m.version || LUMEN.version);
    LUMEN.versions = Object.keys(BUILDS).sort((a, b) => b.localeCompare(a, undefined, { numeric: true }));
  } catch { loadedAt = 0; }
}

/** Ставит Fabric для версии игры и Lumen Visuals. Возвращает id сборки для запуска. */
async function install(mc, repoSpec, onProgress, gameVersion = DEFAULT_GAME) {
  await refresh(repoSpec);
  if (!BUILDS[gameVersion]) throw new Error(`Lumen Visuals пока нет для Minecraft ${gameVersion}`);
  const versionId = await mp.ensureFabricBuild(mc, gameVersion, onProgress);
  await installInto(await mc.gameDir(versionId), gameVersion, repoSpec, onProgress);
  return versionId;
}

/** Кладёт Lumen нужной версии в папку игры сборки (если его там ещё нет). true — если скачали. */
async function installInto(gameDir, gameVersion, repoSpec, onProgress) {
  await refresh(repoSpec);
  const b = BUILDS[gameVersion];
  if (!b) return false;
  const modsDir = path.join(gameDir, 'mods');
  // Другие файлы Lumen (старые версии или под другую версию игры) убираем, чтобы не было двух копий
  for (const f of await fsp.readdir(modsDir).catch(() => [])) {
    if (/^lumen-visuals-.*\.jar$/i.test(f) && f !== b.file) await fsp.rm(path.join(modsDir, f), { force: true });
  }
  let got = 0;
  return net.download(siteUrl(repoSpec, b.file), path.join(modsDir, b.file), {
    sha1: b.sha1, size: b.size,
    onBytes: (n) => { got += n; onProgress?.({ stage: 'Скачиваем Lumen Visuals', done: got, total: b.size }); },
  });
}

/** Подходит ли сборка для Lumen: Fabric на версии, для которой есть файл мода. */
const fits = (v) => v?.loader === 'fabric' && !!BUILDS[v.gameVersion];

async function status(mc, repoSpec) {
  await refresh(repoSpec);
  const builds = (await mc.listInstalled()).filter(fits);
  for (const v of builds) {
    const b = BUILDS[v.gameVersion];
    if (await net.fileOk(path.join(await mc.gameDir(v.id), 'mods', b.file), b.sha1, b.size)) return { installed: true, versionId: v.id, ...LUMEN };
  }
  return { installed: false, ...LUMEN };
}

module.exports = { install, installInto, status, fits, refresh, LUMEN, BUILDS };
