package dev.lumen.core;

import java.io.*;
import java.nio.charset.StandardCharsets;

/**
 * Что сейчас играет. Windows: системный список плееров (Spotify, браузеры) через PowerShell. Linux: playerctl.
 * Строка протокола: название \t исполнитель \t играет(1/0) \t позиция, с \t длина, с
 */
public final class Music {
    private Music() {}
    public record Track(String title, String artist, boolean playing, double pos, double length, long at) {
        public double now() { return Math.min(length, pos + (playing ? (System.currentTimeMillis() - at) / 1000.0 : 0)); }
    }

    public static volatile Track track;
    public static volatile String error = "";
    private static Process process;
    private static long retry;

    public static final String SCRIPT = String.join("\n",
        "param([int]$game)",
        "$ErrorActionPreference='Stop'",
        "[Console]::OutputEncoding=New-Object Text.UTF8Encoding $false",
        "Add-Type -AssemblyName System.Runtime.WindowsRuntime",
        "$asTask=([System.WindowsRuntimeSystemExtensions].GetMethods()|Where-Object{$_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1'})[0]",
        "function Await($op,$type){$task=$asTask.MakeGenericMethod($type).Invoke($null,@($op));[void]$task.Wait(3000);$task.Result}",
        "$mgrType=[Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime]",
        "$propType=[Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties,Windows.Media.Control,ContentType=WindowsRuntime]",
        "$mgr=Await ($mgrType::RequestAsync()) $mgrType",
        "while(Get-Process -Id $game -ErrorAction SilentlyContinue){",
        " $line=''",
        " try{$ses=$mgr.GetCurrentSession()",
        "  if($ses){$inf=Await ($ses.TryGetMediaPropertiesAsync()) $propType;$tl=$ses.GetTimelineProperties()",
        "   $on=[int]($ses.GetPlaybackInfo().PlaybackStatus -eq 'Playing')",
        "   $line=[string]::Join([string][char]9,@(([string]$inf.Title -replace '\\s',' '),([string]$inf.Artist -replace '\\s',' '),$on,[int]$tl.Position.TotalSeconds,[int]$tl.EndTime.TotalSeconds))}}catch{$line=''}",
        " [Console]::WriteLine($line);Start-Sleep -Seconds 1}");

    public static synchronized void start() {
        if (process != null && process.isAlive() || System.currentTimeMillis() < retry) return;
        retry = System.currentTimeMillis() + 30_000;
        boolean win = System.getProperty("os.name", "").startsWith("Windows");
        try {
            ProcessBuilder b;
            if (win) {
                // обычный читаемый файл: видно, что именно запускается
                java.nio.file.Path f = Files2.ROOT.resolve("now-playing.ps1");
                java.nio.file.Files.createDirectories(f.getParent());
                java.nio.file.Files.writeString(f, SCRIPT);
                b = new ProcessBuilder("powershell.exe", "-NoLogo", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-File", f.toAbsolutePath().toString(), String.valueOf(ProcessHandle.current().pid()));
            } else b = new ProcessBuilder("playerctl", "metadata", "--follow", "--format", "{{title}}\t{{artist}}\t{{status}}\t{{position}}\t{{mpris:length}}");
            b.redirectError(ProcessBuilder.Redirect.DISCARD);
            Process p = b.start();
            process = p;
            error = "";
            Thread t = new Thread(() -> read(p, win), "Lumen music");
            t.setDaemon(true);
            t.start();
        } catch (IOException e) { error = win ? "PowerShell недоступен" : "нужен playerctl"; }
    }

    private static void read(Process p, boolean win) {
        try (var r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            for (String s; (s = r.readLine()) != null; ) track = parse(s, win ? 1 : 1e6);
        } catch (IOException ignored) {}
        track = null;
    }

    static Track parse(String s, double div) {
        String[] a = s.split("\t", -1);
        if (a.length < 5 || a[0].isBlank()) return null;
        return new Track(a[0].trim(), a[1].trim(), a[2].equals("1") || a[2].equals("Playing"), num(a[3]) / div, num(a[4]) / div, System.currentTimeMillis());
    }
    private static double num(String s) { try { return Double.parseDouble(s.trim()); } catch (NumberFormatException e) { return 0; } }

    public static synchronized void stop() {
        if (process != null) process.destroy();
        process = null; track = null; retry = 0;
    }
}
