# Ferroe Client Spotify bridge - Windows SMTC (System Media Transport Controls).
# Spotify-only (AUMID / app id containing spotify). Never uses non-Spotify current session.
# Emits one JSON line per poll on stdout. Commands on stdin: NEXT|PREV|PLAYPAUSE|SEEK|VOLUME.
$ErrorActionPreference = 'SilentlyContinue'
[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)

try {
    [void][System.Reflection.Assembly]::LoadFile('C:\Windows\Microsoft.NET\Framework64\v4.0.30319\System.Runtime.WindowsRuntime.dll')
} catch {}
Add-Type -AssemblyName System.Runtime.WindowsRuntime

$null = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]

$asTaskGeneric = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {
    $_.Name -eq 'AsTask' -and $_.IsGenericMethod -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -like 'IAsyncOperation*'
} | Select-Object -First 1)

function Await($WinRtTask, $ResultType) {
    if ($null -eq $WinRtTask -or $null -eq $asTaskGeneric) { return $null }
    try {
        $asTask = $asTaskGeneric.MakeGenericMethod($ResultType)
        $netTask = $asTask.Invoke($null, @($WinRtTask))
        return $netTask.GetAwaiter().GetResult()
    } catch {
        try {
            $null = $netTask.Wait(5000)
            return $netTask.Result
        } catch { return $null }
    }
}

function Is-SpotifyId([string]$id) {
    if ([string]::IsNullOrWhiteSpace($id)) { return $false }
    return ($id -match '(?i)spotify')
}

function Get-SpotifySession($mgr) {
    if ($null -eq $mgr) { return $null }
    foreach ($s in @($mgr.GetSessions())) {
        if (Is-SpotifyId ([string]$s.SourceAppUserModelId)) { return $s }
    }
    # Only accept GetCurrentSession when it is actually Spotify (never YouTube/Brave).
    try {
        $cur = $mgr.GetCurrentSession()
        if ($cur -and (Is-SpotifyId ([string]$cur.SourceAppUserModelId))) { return $cur }
    } catch {}
    return $null
}

function Get-Manager() {
    return Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])
}

$mgr = Get-Manager
if ($null -eq $mgr) { [Console]::Out.WriteLine('{"fatal":"no session manager"}'); exit 1 }

$artPath = $args[0]
if (-not $artPath) { $artPath = Join-Path $env:TEMP 'ferroe_spotify_art.img' }

$null = [Windows.Storage.Streams.RandomAccessStreamReference, Windows.Storage.Streams, ContentType = WindowsRuntime]
$asStreamMethod = [System.IO.WindowsRuntimeStreamExtensions].GetMethod('AsStreamForRead',
    [type[]]@([Windows.Storage.Streams.IRandomAccessStream]))

$hasVol = $false
try {
    Add-Type -Language CSharp -ErrorAction Stop @'
using System;
using System.Runtime.InteropServices;
using System.Diagnostics;
namespace FerroeSpotify {
  [ComImport, Guid("BCDE0395-E52F-467C-8E3D-C4579291692E")]
  public class MMDeviceEnumerator { }
  [Guid("A95664D2-9614-4F35-A746-DE8DB63617E6"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown), ComImport]
  public interface IMMDeviceEnumerator {
    int f0();
    [PreserveSig] int GetDefaultAudioEndpoint(int dataFlow, int role, out IMMDevice ppDevice);
  }
  [Guid("D666063F-1587-4E43-81F1-B948E807363F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown), ComImport]
  public interface IMMDevice {
    [PreserveSig] int Activate(ref Guid iid, int dwClsCtx, IntPtr pActivationParams, [MarshalAs(UnmanagedType.IUnknown)] out object ppInterface);
  }
  [Guid("77AA99A0-1BD6-484F-8BC7-2C654C9A9B6F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown), ComImport]
  public interface IAudioSessionManager2 {
    int f0(); int f1();
    [PreserveSig] int GetSessionEnumerator(out IAudioSessionEnumerator SessionEnum);
  }
  [Guid("E2F5BB11-0570-40CA-ACDD-3AA01277DEE8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown), ComImport]
  public interface IAudioSessionEnumerator {
    [PreserveSig] int GetCount(out int SessionCount);
    [PreserveSig] int GetSession(int SessionCount, out IAudioSessionControl2 Session);
  }
  [Guid("bfb7ff88-7239-4fc9-8fa2-07c950be9c6d"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown), ComImport]
  public interface IAudioSessionControl2 {
    int f0(); int f1(); int f2(); int f3(); int f4(); int f5(); int f6(); int f7(); int f8(); int f9(); int f10();
    [PreserveSig] int GetProcessId(out uint pRetVal);
    [PreserveSig] int IsSystemSoundsSession();
    int f13();
  }
  [Guid("87CE5498-68D6-44E5-9215-6DA47EF883D8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown), ComImport]
  public interface ISimpleAudioVolume {
    [PreserveSig] int SetMasterVolume(float fLevel, ref Guid EventContext);
    [PreserveSig] int GetMasterVolume(out float pfLevel);
    [PreserveSig] int SetMute(int bMute, ref Guid EventContext);
    [PreserveSig] int GetMute(out int pbMute);
  }
  public static class SpotVol {
    static bool IsSpotify(uint pid) {
      if (pid == 0) return false;
      try { return string.Equals(Process.GetProcessById((int)pid).ProcessName, "Spotify", StringComparison.OrdinalIgnoreCase); }
      catch { return false; }
    }
    static IAudioSessionEnumerator Sessions() {
      var de = (IMMDeviceEnumerator)(new MMDeviceEnumerator());
      IMMDevice dev;
      if (de.GetDefaultAudioEndpoint(0, 1, out dev) != 0 || dev == null) return null;
      Guid iid = typeof(IAudioSessionManager2).GUID;
      object o;
      if (dev.Activate(ref iid, 1, IntPtr.Zero, out o) != 0 || o == null) return null;
      IAudioSessionEnumerator e;
      if (((IAudioSessionManager2)o).GetSessionEnumerator(out e) != 0) return null;
      return e;
    }
    public static int Get() {
      try {
        var e = Sessions(); if (e == null) return -1;
        int n; e.GetCount(out n);
        for (int i = 0; i < n; i++) {
          IAudioSessionControl2 c;
          if (e.GetSession(i, out c) != 0 || c == null) continue;
          uint pid; c.GetProcessId(out pid);
          if (IsSpotify(pid)) { float lvl; ((ISimpleAudioVolume)c).GetMasterVolume(out lvl); return (int)Math.Round(lvl * 100f); }
        }
      } catch { }
      return -1;
    }
    public static bool Set(int pct) {
      float lvl = Math.Max(0f, Math.Min(1f, pct / 100f));
      bool found = false;
      try {
        var e = Sessions(); if (e == null) return false;
        int n; e.GetCount(out n);
        Guid ctx = Guid.Empty;
        for (int i = 0; i < n; i++) {
          IAudioSessionControl2 c;
          if (e.GetSession(i, out c) != 0 || c == null) continue;
          uint pid; c.GetProcessId(out pid);
          if (IsSpotify(pid)) { ((ISimpleAudioVolume)c).SetMasterVolume(lvl, ref ctx); found = true; }
        }
      } catch { }
      return found;
    }
  }
}
'@
    $hasVol = $true
} catch {
    if ([type]::GetType('FerroeSpotify.SpotVol')) { $hasVol = $true }
}

$lastTrack = ''
$artVersion = 0
$poll = 0

# Media-key fallback when Store Spotify exposes no SMTC session.
$hasMediaKeys = $false
try {
    Add-Type -Language CSharp -ErrorAction Stop @'
using System.Runtime.InteropServices;
namespace FerroeSpotify {
  public static class MediaKeys {
    [DllImport("user32.dll")] static extern void keybd_event(byte bVk, byte bScan, uint dwFlags, uint dwExtraInfo);
    const uint KEYEVENTF_KEYUP = 0x0002;
    public static void Send(byte vk) {
      keybd_event(vk, 0, 0, 0);
      keybd_event(vk, 0, KEYEVENTF_KEYUP, 0);
    }
    public static void Next() { Send(0xB0); }
    public static void Prev() { Send(0xB1); }
    public static void PlayPause() { Send(0xB3); }
  }
}
'@
    $hasMediaKeys = $true
} catch {
    if ([type]::GetType('FerroeSpotify.MediaKeys')) { $hasMediaKeys = $true }
}

$cmdQueue = New-Object 'System.Collections.Concurrent.ConcurrentQueue[string]'
$readerRunspace = [runspacefactory]::CreateRunspace()
$readerRunspace.Open()
$readerRunspace.SessionStateProxy.SetVariable('q', $cmdQueue)
$reader = [powershell]::Create()
$reader.Runspace = $readerRunspace
$null = $reader.AddScript('while ($true) { $l = [Console]::In.ReadLine(); if ($null -eq $l) { $q.Enqueue("__EOF__"); break }; $q.Enqueue($l) }')
$null = $reader.BeginInvoke()

while ($true) {
    $line = $null
    $latestVol = $null
    $otherCmds = New-Object 'System.Collections.Generic.List[string]'
    while ($cmdQueue.TryDequeue([ref]$line)) {
        if ($line -eq '__EOF__') { exit 0 }
        $parts = $line.Trim() -split ' '
        $cmd = $parts[0].ToUpper()
        if ($cmd -eq 'VOLUME' -and $parts.Count -ge 2) {
            $latestVol = [int]$parts[1]
            continue
        }
        if ($cmd -eq 'SEEK' -and $parts.Count -ge 2) {
            # Keep only the newest seek in this burst.
            for ($i = $otherCmds.Count - 1; $i -ge 0; $i--) {
                if ($otherCmds[$i].StartsWith('SEEK ')) { [void]$otherCmds.RemoveAt($i) }
            }
        }
        [void]$otherCmds.Add($line.Trim())
    }
    if ($null -ne $latestVol -and $hasVol) {
        $null = [FerroeSpotify.SpotVol]::Set($latestVol)
    }
    foreach ($raw in $otherCmds) {
        $parts = $raw -split ' '
        $cmd = $parts[0].ToUpper()
        $s = Get-SpotifySession $mgr
        $ok = $false
        if ($s) {
            switch ($cmd) {
                'NEXT' { $ok = [bool](Await ($s.TrySkipNextAsync()) ([bool])) }
                'PREV' { $ok = [bool](Await ($s.TrySkipPreviousAsync()) ([bool])) }
                'PLAYPAUSE' { $ok = [bool](Await ($s.TryTogglePlayPauseAsync()) ([bool])) }
                'SEEK' {
                    if ($parts.Count -ge 2) {
                        $ticks = [long]$parts[1] * 10000
                        $ok = [bool](Await ($s.TryChangePlaybackPositionAsync($ticks)) ([bool]))
                    }
                }
            }
        }
        if (-not $ok -and $hasMediaKeys) {
            switch ($cmd) {
                'NEXT' { [FerroeSpotify.MediaKeys]::Next() }
                'PREV' { [FerroeSpotify.MediaKeys]::Prev() }
                'PLAYPAUSE' { [FerroeSpotify.MediaKeys]::PlayPause() }
            }
        }
    }

    # Store Spotify often needs a fresh manager before sessions appear.
    $poll++
    if (($poll % 4) -eq 0) {
        $fresh = Get-Manager
        if ($null -ne $fresh) { $mgr = $fresh }
    }

    $s = Get-SpotifySession $mgr
    if ($null -eq $s) {
        $volOnly = -1
        if ($hasVol) { $volOnly = [FerroeSpotify.SpotVol]::Get() }
        if ($volOnly -ge 0) {
            [Console]::Out.WriteLine("{`"active`":false,`"vol`":$volOnly}")
        } else {
            [Console]::Out.WriteLine('{"active":false}')
        }
    } else {
        $props = Await ($s.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])
        $title = if ($props) { [string]$props.Title } else { '' }
        $artist = if ($props) { [string]$props.Artist } else { '' }
        if ($props -and (-not [string]::IsNullOrWhiteSpace($title) -or -not [string]::IsNullOrWhiteSpace($artist))) {
            $tl = $s.GetTimelineProperties()
            $pb = $s.GetPlaybackInfo()
            $playing = $pb.PlaybackStatus -eq [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionPlaybackStatus]::Playing
            $posMs = [long]$tl.Position.TotalMilliseconds
            if ($playing) {
                try {
                    $posMs += [long]([DateTimeOffset]::UtcNow - $tl.LastUpdatedTime.ToUniversalTime()).TotalMilliseconds
                } catch { }
            }
            if ([string]::IsNullOrWhiteSpace($title)) { $title = 'Spotify' }
            $track = "$title|$artist"

            if ($track -ne $lastTrack -and $props.Thumbnail) {
                try {
                    $streamRaw = Await ($props.Thumbnail.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType])
                    $netStream = $asStreamMethod.Invoke($null, @($streamRaw))
                    $fs = [IO.File]::Create($artPath)
                    $netStream.CopyTo($fs)
                    $fs.Dispose()
                    $netStream.Dispose()
                    $artVersion++
                } catch { }
            }
            $lastTrack = $track

            $vol = -1
            if ($hasVol) { $vol = [FerroeSpotify.SpotVol]::Get() }

            $obj = @{
                active = $true
                title = "$title"
                artist = "$artist"
                posMs = $posMs
                durMs = [long]$tl.EndTime.TotalMilliseconds
                playing = $playing
                canSeek = [bool]$pb.Controls.IsPlaybackPositionEnabled
                artV = $artVersion
                vol = $vol
            }
            [Console]::Out.WriteLine(($obj | ConvertTo-Json -Compress -Depth 5))
        } else {
            [Console]::Out.WriteLine('{"active":false}')
        }
    }
    [Console]::Out.Flush()
    Start-Sleep -Milliseconds 120
}
