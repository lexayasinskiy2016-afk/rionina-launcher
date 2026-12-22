package dev.lumen.core;

import com.google.gson.*;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Stream;
import java.util.zip.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;

/** Ресурс-паки и шейдеры: установка из файла, включение, поиск и загрузка с Modrinth. */
public final class Packs {
    private Packs() {}
    public record Pack(String file, boolean shader) { public String title() { return file.replaceAll("(?i)\\.zip$", ""); } }
    public record Found(String id, String title, String slug, long downloads, int color, boolean shader) {}

    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final Path SHADERS = FabricLoader.getInstance().getGameDir().resolve("shaderpacks");
    private static final String API = "https://api.modrinth.com/v2/", CDN = "cdn.modrinth.com";
    private static final long MAX = 1L << 30;
    private static final ExecutorService POOL = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "Lumen packs"); t.setDaemon(true); return t; });
    private static HttpClient http;

    private static List<Pack> installed = List.of();
    public static volatile List<Found> found = List.of();
    public static volatile String status = "";
    public static volatile boolean busy;

    public static List<Pack> installed() { return installed; }
    public static boolean iris() { return FabricLoader.getInstance().isModLoaded("iris"); }

    public static void rescan() {
        List<Pack> l = new ArrayList<>();
        scan(l, mc.getResourcePackDir(), false);
        scan(l, SHADERS, true);
        installed = l;
    }
    private static void scan(List<Pack> l, Path dir, boolean shader) {
        if (!Files.isDirectory(dir)) return;
        try (Stream<Path> s = Files.list(dir)) {
            s.filter(p -> Files.isDirectory(p) ? Files.exists(p.resolve(shader ? "shaders" : "pack.mcmeta")) : Files2.has(p.getFileName().toString(), ".zip"))
                .map(p -> p.getFileName().toString()).sorted(String.CASE_INSENSITIVE_ORDER).forEach(n -> l.add(new Pack(n, shader)));
        } catch (IOException ignored) {}
    }

    // ---------- установка ----------

    /** Определяет, что внутри архива, и кладёт его в нужную папку. Лишнюю вложенную папку убирает. */
    public static Pack install(Path src) throws IOException {
        if (Files.size(src) > MAX) throw new IOException("файл больше 1 ГБ");
        String prefix = null;
        boolean shader = false;
        try (ZipFile z = new ZipFile(src.toFile())) {
            for (var e = z.entries(); e.hasMoreElements(); ) {
                String n = e.nextElement().getName().replace('\\', '/');
                int rp = n.equals("pack.mcmeta") ? 0 : n.endsWith("/pack.mcmeta") ? n.length() - 11 : -1;
                int sh = n.startsWith("shaders/") ? 0 : n.indexOf("/shaders/") + 1;
                if (n.contains("assets/")) sh = n.startsWith("shaders/") ? 0 : -1; else if (sh == 0 && !n.startsWith("shaders/")) sh = -1;
                int at = rp >= 0 ? rp : sh;
                if (at < 0 || n.substring(0, at).chars().filter(c -> c == '/').count() > 1) continue;
                // ресурс-пак важнее: внутри него тоже бывает папка shaders
                if (prefix == null || rp >= 0 && shader) { prefix = n.substring(0, at); shader = rp < 0; }
                if (rp == 0) break;
            }
        } catch (ZipException e) { throw new IOException("архив повреждён или это не ZIP"); }
        if (prefix == null) throw new IOException("внутри нет ни ресурс-пака, ни шейдера");
        Path dir = shader ? SHADERS : mc.getResourcePackDir(), to = dir.resolve(src.getFileName().toString());
        Files.createDirectories(dir);
        if (!src.toAbsolutePath().normalize().equals(to.toAbsolutePath().normalize())) {
            Path tmp = Files.createTempFile(dir, "lumen", ".part");
            try {
                if (prefix.isEmpty()) Files.copy(src, tmp, StandardCopyOption.REPLACE_EXISTING); else strip(src, tmp, prefix);
                Files.move(tmp, to, StandardCopyOption.REPLACE_EXISTING);
            } finally { Files.deleteIfExists(tmp); }
        }
        return new Pack(to.getFileName().toString(), shader);
    }
    private static void strip(Path src, Path to, String prefix) throws IOException {
        try (ZipFile z = new ZipFile(src.toFile()); ZipOutputStream out = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(to)))) {
            for (var e = z.entries(); e.hasMoreElements(); ) {
                ZipEntry q = e.nextElement();
                String n = q.getName().replace('\\', '/');
                if (q.isDirectory() || !n.startsWith(prefix) || n.length() == prefix.length()) continue;
                out.putNextEntry(new ZipEntry(n.substring(prefix.length())));
                try (InputStream in = z.getInputStream(q)) { in.transferTo(out); }
                out.closeEntry();
            }
        }
    }

    // ---------- включение ----------

    public static boolean on(Pack p) {
        return p.shader ? p.file.equals(irisPack()) : mc.getResourcePackManager().getEnabledIds().contains("file/" + p.file);
    }

    /** Возвращает сообщение для игрока. */
    public static String set(Pack p, boolean v) {
        if (p.shader) return shader(v ? p.file : null);
        var m = mc.getResourcePackManager();
        m.scanPacks();
        if (!m.hasProfile("file/" + p.file)) return "Игра не видит этот пак, он повреждён";
        if (v) m.enable("file/" + p.file); else m.disable("file/" + p.file);
        mc.options.refreshResourcePacks(m);
        if (v) Achievements.unlock("pack");
        return (v ? "Включён: " : "Выключен: ") + p.title();
    }

    /** Iris подключаем через отражение: без него мод тоже должен работать. */
    private static String irisPack() {
        if (!iris()) return null;
        try {
            Object cfg = Class.forName("net.irisshaders.iris.Iris").getMethod("getIrisConfig").invoke(null);
            if (!(boolean) cfg.getClass().getMethod("areShadersEnabled").invoke(cfg)) return null;
            return ((Optional<?>) cfg.getClass().getMethod("getShaderPackName").invoke(cfg)).map(Object::toString).orElse(null);
        } catch (ReflectiveOperationException e) { return null; }
    }
    private static String shader(String name) {
        if (!iris()) return "Для шейдеров нужны моды Iris и Sodium. Нажми «Скачать Iris»";
        try {
            Class<?> iris = Class.forName("net.irisshaders.iris.Iris");
            Object cfg = iris.getMethod("getIrisConfig").invoke(null);
            if (name != null) cfg.getClass().getMethod("setShaderPackName", String.class).invoke(cfg, name);
            cfg.getClass().getMethod("setShadersEnabled", boolean.class).invoke(cfg, name != null);
            cfg.getClass().getMethod("save").invoke(cfg);
            iris.getMethod("reload").invoke(null);
            if (name != null && ((Optional<?>) iris.getMethod("getCurrentPack").invoke(null)).isEmpty()) return "Iris не смог запустить этот шейдер. Попробуй другой";
            if (name != null) Achievements.unlock("pack");
            return name == null ? "Шейдеры выключены" : "Включён шейдер: " + name;
        } catch (ReflectiveOperationException e) {
            dev.lumen.Lumen.LOG.warn("Iris не переключился", e);
            return "Не получилось через Iris. Включи шейдер в настройках видео";
        }
    }

    public static String delete(Pack p) {
        if (on(p)) return "Сначала выключи этот пак";
        Path f = (p.shader ? SHADERS : mc.getResourcePackDir()).resolve(p.file);
        if (Files.isDirectory(f)) return "Это папка, удали её вручную";
        try { Files.deleteIfExists(f); } catch (IOException e) { return "Файл занят игрой, удали его после выхода"; }
        rescan();
        return "Удалён: " + p.title();
    }

    // ---------- Modrinth ----------

    private static HttpClient http() {
        if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NEVER).build();
        return http;
    }
    private static HttpRequest get(String url, int sec) { return HttpRequest.newBuilder(URI.create(url)).header("User-Agent", "LumenVisuals/1.3").timeout(Duration.ofSeconds(sec)).build(); }
    private static JsonElement json(String url) throws Exception {
        var r = http().send(get(url, 20), HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() != 200) throw new IOException("сайт ответил " + r.statusCode());
        return JsonParser.parseString(r.body());
    }
    private static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }

    private static void run(String start, Callable<String> job) {
        if (busy) return;
        busy = true;
        status = start;
        POOL.execute(() -> {
            try { status = job.call(); }
            catch (Exception e) {
                dev.lumen.Lumen.LOG.warn("Паки: {}", e.toString());
                status = e instanceof ConnectException || e instanceof HttpTimeoutException ? "Нет связи с Modrinth" : "Не вышло: " + (e.getMessage() == null ? "нет связи с сайтом" : e.getMessage());
            } finally { busy = false; }
        });
    }

    public static void search(String q, boolean shader) {
        run("Ищу…", () -> {
            String facets = "[[\"project_type:" + (shader ? "shader" : "resourcepack") + "\"],[\"versions:" + version() + "\"]]";
            List<Found> l = new ArrayList<>();
            for (JsonElement e : json(API + "search?limit=20&query=" + enc(q) + "&facets=" + enc(facets)).getAsJsonObject().getAsJsonArray("hits")) {
                JsonObject o = e.getAsJsonObject();
                int c = o.has("color") && !o.get("color").isJsonNull() ? o.get("color").getAsInt() : 0x7C5CFF;
                l.add(new Found(o.get("project_id").getAsString(), o.get("title").getAsString(), o.get("slug").getAsString(), o.get("downloads").getAsLong(), 0xFF000000 | c, shader));
            }
            found = l;
            return l.isEmpty() ? "Ничего не нашлось. Попробуй по-английски" : "Найдено на Modrinth: " + l.size();
        });
    }

    public static void download(Found f) {
        run("Скачиваю «" + f.title + "»…", () -> {
            String loaders = f.shader ? "[\"iris\"]" : "[\"minecraft\"]";
            JsonArray v = json(API + "project/" + enc(f.id) + "/version?loaders=" + enc(loaders) + "&game_versions=" + enc("[\"" + version() + "\"]")).getAsJsonArray();
            if (v.isEmpty()) throw new IOException("нет версии для " + version());
            JsonObject file = null;
            for (JsonElement e : v.get(0).getAsJsonObject().getAsJsonArray("files")) if (file == null || e.getAsJsonObject().get("primary").getAsBoolean()) file = e.getAsJsonObject();
            if (file == null) throw new IOException("нет файла");
            URI url = URI.create(file.get("url").getAsString());
            if (!"https".equals(url.getScheme()) || !CDN.equals(url.getHost())) throw new IOException("неизвестный сайт с файлом");
            if (file.get("size").getAsLong() > MAX) throw new IOException("файл больше 1 ГБ");
            String name = file.get("filename").getAsString().replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_");
            if (!Files2.has(name, ".zip")) throw new IOException("это не ZIP");
            Path dir = Files.createTempDirectory("lumen-pack"), tmp = dir.resolve(name);
            try {
                var r = http().send(get(url.toString(), 600), HttpResponse.BodyHandlers.ofFile(tmp));
                if (r.statusCode() != 200) throw new IOException("сайт ответил " + r.statusCode());
                if (!sha512(tmp).equalsIgnoreCase(file.getAsJsonObject("hashes").get("sha512").getAsString())) throw new IOException("файл скачался с ошибкой, попробуй ещё раз");
                Pack p = install(tmp);
                return mc.submit(() -> { rescan(); found = List.of(); return set(p, true); }).get();
            } finally { Files.deleteIfExists(tmp); Files.deleteIfExists(dir); }
        });
    }
    private static String sha512(Path p) throws Exception {
        MessageDigest d = MessageDigest.getInstance("SHA-512");
        try (InputStream in = new DigestInputStream(Files.newInputStream(p), d)) { in.transferTo(OutputStream.nullOutputStream()); }
        return HexFormat.of().formatHex(d.digest());
    }
    private static String version() { return net.minecraft.SharedConstants.getGameVersion().getName(); }

    public static void site(String path) { net.minecraft.util.Util.getOperatingSystem().open(URI.create("https://modrinth.com/" + path)); }
}
