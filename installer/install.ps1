# Dog on Loop TV: puts the home screen on an Android TV, or takes it off again (-Undo).
# Needs only Windows PowerShell 5.1. No administrator rights.
param([switch]$Undo, [string]$Adb, [string]$Apk, [string]$Address)
$ErrorActionPreference = 'Stop'; $ProgressPreference = 'SilentlyContinue'; Set-StrictMode -Version 2

$Pkg = 'com.dogonloop.playerone'; $HomeName = "$Pkg/$Pkg.HomeActivity"; $Ear = "$Pkg/$Pkg.MusicListener"
$Stock = @('com.google.android.apps.tv.launcherx', 'com.google.android.tvlauncher', 'com.google.android.tungsten.setupwraith')  # the last one takes over when launcherx is off
$Store = Join-Path $env:LOCALAPPDATA 'Dog on Loop TV'; $Notes = Join-Path $Store 'changes.json'; $LogFile = Join-Path $Store 'log.txt'
$ToolsUrl = 'https://dl.google.com/android/repository/platform-tools-latest-windows.zip'
$Pace = 1.0; if ($env:DOL_TEST_FAST) { $Pace = 0.05 }       # DOL_TEST_* are only for the tests
$Serial = ''; $AdbExe = ''; $Joined = @(); $Sdk = 0; $User = '0'; $OwnServer = $false

# ---- talking to the person
function Say([string]$t = '') { Write-Host "  $t" }
function Good([string]$t) { Write-Host "  $t" -ForegroundColor Green }
function Care([string]$t) { Write-Host "  $t" -ForegroundColor Yellow }
function Title([string]$t) { Write-Host ''; Write-Host "  $t" -ForegroundColor Cyan }
function Fail([string]$t) { throw (New-Object System.OperationCanceledException $t) }
function Nap([double]$s) { Start-Sleep -Milliseconds ([int]($s * 1000 * $Pace)) }
function Log([string]$t) { try { Add-Content -LiteralPath $LogFile -Value ("{0:HH:mm:ss} {1}" -f (Get-Date), $t) -Encoding UTF8 } catch { } }
function Ask([string]$t) { $a = Read-Host "  $t"; if ($null -eq $a) { return '' }; return $a.Trim() }
function YesNo([string]$t) {
  for ($i = 0; $i -lt 4; $i++) { $a = Ask "$t  (type Y or N, then Enter)"; if ($a -match '^(y|yes)$') { return $true }; if ($a -match '^(n|no)$') { return $false } }
  Say 'No clear answer, so I take that as a no.'; return $false
}

# ---- adb, Google's tool that talks to the TV
function Quote([string]$a) { if ($a -ne '' -and $a -notmatch '[\s"]') { return $a }; return '"' + (($a -replace '(\\*)"', '$1$1\"') -replace '(\\+)$', '$1$1') + '"' }
function Run([string[]]$a, [int]$wait = 30, [switch]$Dots) {
  $i = New-Object System.Diagnostics.ProcessStartInfo; $i.FileName = $script:AdbExe; $i.Arguments = (@($a | ForEach-Object { Quote $_ }) -join ' ')
  $i.UseShellExecute = $false; $i.CreateNoWindow = $true; $i.RedirectStandardInput = $true; $i.RedirectStandardOutput = $true; $i.RedirectStandardError = $true
  $p = [System.Diagnostics.Process]::Start($i); $p.StandardInput.Close(); $o = $p.StandardOutput.ReadToEndAsync(); $e = $p.StandardError.ReadToEndAsync()
  $clock = [System.Diagnostics.Stopwatch]::StartNew(); $done = $false
  while (-not $done -and $clock.Elapsed.TotalSeconds -lt $wait) { $done = $p.WaitForExit(2000); if ($Dots -and -not $done) { Write-Host '.' -NoNewline } }
  if (-not $done) { try { $p.Kill() } catch { } }
  $out = ''; $err = ''; if ($o.Wait(2000)) { $out = $o.Result }; if ($e.Wait(2000)) { $err = $e.Result }
  $code = -1; if ($done) { $code = $p.ExitCode }; $p.Dispose()
  Log ("adb " + $i.Arguments + "  -> $code  " + (($out + ' ' + $err).Trim() -replace '\s+', ' '))
  return [pscustomobject]@{ Code = $code; Out = ($out -replace "`r", '').Trim(); Err = ($err -replace "`r", '').Trim(); Late = (-not $done) }
}
function Lost($r) { return $r.Late -or ($r.Code -ne 0 -and ($r.Err + "`n" + $r.Out) -cmatch '(?m)^(error|adb|- waiting).*(not found|offline|unauthorized|no devices|protocol fault|closed|reset|still authorizing|waiting for)') }
function OnTv([string]$cmd, [int]$wait = 40) {
  for ($n = 0; $n -lt 3; $n++) { $r = Run @('-s', $script:Serial, 'shell', $cmd) $wait; if (-not (Lost $r)) { return ($r.Out + "`n" + $r.Err).Trim() }; if ($n -lt 2) { Say 'The TV went quiet. Connecting again...'; WaitReady } }
  Fail 'The TV stopped answering. Check that it is on and on the same Wi-Fi, then start this again.'
}
function GetAdb {
  $mine = Join-Path $Store 'platform-tools\adb.exe'; $list = @($Adb, $mine, (Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe'))
  $c = Get-Command adb.exe -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1; if ($c) { $list += $c.Path }
  foreach ($x in $list) {
    if (-not $x -or -not (Test-Path -LiteralPath $x -PathType Leaf)) { continue }; $script:AdbExe = (Resolve-Path -LiteralPath $x).ProviderPath
    try { $v = Run @('version') 20; if ($v.Out -match 'version 1\.0\.(\d+)' -and [int]$Matches[1] -ge 41) { return } } catch { Log "$x does not run: $_" }
    if ($x -eq $Adb) { Fail "This adb doesn't work or is too old: $Adb" }
  }
  Title 'Getting a small tool from Google (about 8 MB)'; Say 'It lets this computer talk to the TV. It comes from dl.google.com.'
  FetchTools (Join-Path $Store 'platform-tools'); $script:AdbExe = $mine; Good 'Done.'
}
function FetchTools([string]$to) {
  $tmp = Join-Path $Store ('new-' + [guid]::NewGuid().ToString('N')); $zip = "$tmp.zip"
  try {
    [Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12
    try { Invoke-WebRequest -Uri $ToolsUrl -OutFile $zip -UseBasicParsing -TimeoutSec 120 -UserAgent 'installer'; Expand-Archive -LiteralPath $zip -DestinationPath $tmp; $exe = Join-Path $tmp 'platform-tools\adb.exe'; if (-not (Test-Path -LiteralPath $exe)) { throw 'no adb inside' } }
    catch { Log "$_"; Fail 'The download did not work. Check the internet connection of this computer and start this again.' }
    $s = Get-AuthenticodeSignature -LiteralPath $exe; if ($s.Status -ne 'Valid' -or $s.SignerCertificate.Subject -notmatch '(^|, )O=Google LLC(,|$)') { Fail 'The download is not signed by Google, so I did not use it. Try again later.' }
    if (Test-Path -LiteralPath $to) { Remove-Item -LiteralPath $to -Recurse -Force }; Move-Item -LiteralPath (Join-Path $tmp 'platform-tools') -Destination $to
  } finally { foreach ($x in $zip, $tmp) { if (Test-Path -LiteralPath $x) { Remove-Item -LiteralPath $x -Recurse -Force -ErrorAction SilentlyContinue } } }
}
function StartServer {
  # Started without catching its output: the helper that stays behind would keep that open and we would wait forever.
  $on = @([Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners() | Where-Object { $_.Port -eq 5037 }).Count -gt 0
  $i = New-Object System.Diagnostics.ProcessStartInfo; $i.FileName = $script:AdbExe; $i.Arguments = 'start-server'; $i.UseShellExecute = $false; $i.CreateNoWindow = $true
  $p = [System.Diagnostics.Process]::Start($i); [void]$p.WaitForExit(20000); $script:OwnServer = -not $on
}

# ---- finding the TV, only inside the home network
function IsHome([string]$ip) { return $ip -match '^(10\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.|127\.)' -and $ip -match '^((25[0-5]|2[0-4]\d|1?\d?\d)\.){3}(25[0-5]|2[0-4]\d|1?\d?\d)$' }
function MyNets {
  foreach ($n in [Net.NetworkInformation.NetworkInterface]::GetAllNetworkInterfaces()) {
    if ($n.OperationalStatus -ne 'Up' -or "$($n.NetworkInterfaceType)" -notmatch 'Ethernet|Wireless' -or "$($n.Name) $($n.Description)" -match 'virtual|vpn|tap-|wintun|wireguard|hyper-v|vmware|virtualbox|wsl|bluetooth') { continue }
    $p = $n.GetIPProperties(); if (@($p.GatewayAddresses | Where-Object { $_.Address.AddressFamily -eq 'InterNetwork' }).Count -eq 0) { continue }
    foreach ($u in $p.UnicastAddresses) { if ($u.Address.AddressFamily -eq 'InterNetwork' -and (IsHome $u.Address.ToString())) { [pscustomobject]@{ Ip = $u.Address.ToString(); Bits = [int]$u.PrefixLength } } }
  }
}
function Neighbours([string]$ip, [int]$bits) {
  $b = $ip.Split('.'); $me = [int]$b[3]; $size = [int][Math]::Pow(2, 32 - [Math]::Min(30, [Math]::Max(24, $bits))); $from = $me - $me % $size   # never more than the 254 closest addresses
  for ($x = $from + 1; $x -lt $from + $size - 1; $x++) { if ($x -ne $me) { "$($b[0]).$($b[1]).$($b[2]).$x" } }
}
function OpenDoors([string[]]$ips, [int]$port = 5555, [int]$ms = 1200) {
  $t = @(foreach ($ip in $ips) { $c = New-Object Net.Sockets.TcpClient; [pscustomobject]@{ Ip = $ip; C = $c; T = $c.ConnectAsync($ip, $port) } })
  $clock = [System.Diagnostics.Stopwatch]::StartNew(); while ($clock.ElapsedMilliseconds -lt $ms -and @($t | Where-Object { -not $_.T.IsCompleted }).Count -gt 0) { Start-Sleep -Milliseconds 50 }
  foreach ($x in $t) { if ($x.T.IsCompleted -and -not $x.T.IsFaulted -and $x.C.Connected) { $x.Ip } }
  foreach ($x in $t) { try { $x.C.Close() } catch { } }
}
function TvNames([string]$from, [string]$to = '239.255.255.250', [int]$port = 1900, [int]$ms = 2500) {
  $names = @{}; $u = $null
  try {
    $u = New-Object Net.Sockets.UdpClient (New-Object Net.IPEndPoint ([Net.IPAddress]::Parse($from)), 0)
    $m = [Text.Encoding]::ASCII.GetBytes("M-SEARCH * HTTP/1.1`r`nHOST: 239.255.255.250:1900`r`nMAN: `"ssdp:discover`"`r`nMX: 2`r`nST: urn:dial-multiscreen-org:service:dial:1`r`n`r`n"); [void]$u.Send($m, $m.Length, $to, $port)
    $clock = [System.Diagnostics.Stopwatch]::StartNew(); $u.Client.ReceiveTimeout = 400
    while ($clock.ElapsedMilliseconds -lt $ms) {
      $who = New-Object Net.IPEndPoint ([Net.IPAddress]::Any), 0; try { $t = [Text.Encoding]::UTF8.GetString($u.Receive([ref]$who)) } catch { continue }
      $ip = $who.Address.ToString(); if ($names.ContainsKey($ip) -or -not (IsHome $ip) -or $t -notmatch '(?im)^location:\s*(http://\S+)') { continue }
      $url = [Uri]$Matches[1]; if ($url.Host -ne $ip) { continue }; $names[$ip] = ''   # only ask the device that answered
      try { $r = Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 2 -MaximumRedirection 0 -UserAgent 'installer'; $b = $r.Content; if ($b -is [byte[]]) { $b = [Text.Encoding]::UTF8.GetString($b) }; if ($b -match '<friendlyName>([^<]{1,80})</friendlyName>') { $names[$ip] = ([Net.WebUtility]::HtmlDecode($Matches[1]) -replace '[^\x20-\x7E\u00A0-\u024F]', '').Trim() } } catch { }
    }
  } catch { Log "names: $_" } finally { if ($u) { $u.Close() } }
  return $names
}
function Search {
  $found = [ordered]@{}; $names = @{}
  $m = (Run @('mdns', 'services') 10).Out
  foreach ($l in $m -split "`n") { if ($l -match '_adb(-tls-connect)?\._tcp\S*\s+(\d+\.\d+\.\d+\.\d+):(\d+)' -and (IsHome $Matches[2])) { $found["$($Matches[2]):$($Matches[3])"] = '' } }
  if ($env:DOL_TEST_HOSTS) { foreach ($ip in @(OpenDoors ($env:DOL_TEST_HOSTS -split ','))) { $found["${ip}:5555"] = '' } }
  else { foreach ($n in @(MyNets)) { foreach ($ip in @(OpenDoors @(Neighbours $n.Ip $n.Bits))) { $found["${ip}:5555"] = '' }; $x = TvNames $n.Ip; foreach ($k in $x.Keys) { $names[$k] = $x[$k] } } }
  foreach ($k in @($found.Keys)) { $ip = $k.Split(':')[0]; if ($names.ContainsKey($ip)) { $found[$k] = $names[$ip] } }
  return $found
}
function Devices { foreach ($l in (Run @('devices')).Out -split "`n") { if ($l -match '^(\S+)\s+(device|offline|unauthorized|authorizing|connecting|recovery|sideload|no permissions)\b') { [pscustomobject]@{ Id = $Matches[1]; State = $Matches[2] } } } }
function State([string]$id) { foreach ($d in @(Devices)) { if ($d.Id -eq $id) { return $d.State } }; return 'none' }
function Clean([string]$a) {
  $a = $a.Trim() -replace '^https?://', '' -replace '/.*$', ''; if ($a -notmatch '^([\d.]+)(:(\d{1,5}))?$') { return '' }
  $ip = $Matches[1]; $port = 5555; if ($Matches.ContainsKey(3)) { $port = [int]$Matches[3] }; if (-not (IsHome $ip) -or $port -lt 1 -or $port -gt 65535) { return '' }; return "${ip}:$port"
}
function Steps {
  Title 'First, three things on the TV (only once)'
  Say '1. Open Settings, then "Device preferences" (or "System"), then "About".'
  Say '   Go down to "Build" and press OK seven times. The TV says you are a developer.'
  Say '2. Go back one step and open "Developer options".'
  Say '   Turn on "Network debugging" or "ADB debugging". Some TVs call it'
  Say '   "USB debugging" or "Wireless debugging". Turn on the one you see.'
  Say '3. Soon the TV asks "Allow debugging?". Tick "Always allow from this computer"'
  Say '   and then choose "Allow" (or "OK"), not "Cancel".'
  Say ''; Say 'The TV and this computer must be on the same home network.'
}
function Pair {
  Say 'On the TV: Developer options, Wireless debugging, "Pair device with pairing code".'
  $a = Clean (Ask 'Address with number shown there, like 192.168.1.20:37123'); $c = (Ask 'The 6 digit code') -replace '\D', ''
  if (-not $a -or $c.Length -ne 6) { Care "That doesn't look right. Let's go back to the list."; return '' }
  $r = Run @('pair', $a, $c) 40; if (($r.Out + $r.Err) -notmatch '(?i)successfully paired') { Care 'The TV did not accept that. The code changes each time, so open it again and retry.'; return '' }
  Good 'Paired.'; Nap 3; $ip = $a.Split(':')[0]; foreach ($l in (Run @('mdns', 'services') 10).Out -split "`n") { if ($l -match "_adb-tls-connect\._tcp\S*\s+$([regex]::Escape($ip)):(\d+)") { return "${ip}:$($Matches[1])" } }
  return Clean (Ask 'Now the address shown on the "Wireless debugging" page itself (the number at the end is different)')
}
function ChooseTv {
  if ($Address) { $a = Clean $Address; if (-not $a) { Fail "That isn't an address inside your home network: $Address" }; return $a }
  $found = [ordered]@{}; $asked = $false
  for ($turn = 0; $turn -lt 8; $turn++) {
    $list = @(foreach ($d in @(Devices)) { $n = ''; if ($d.State -eq 'device') { $n = (Run @('-s', $d.Id, 'shell', 'getprop ro.product.model') 10).Out }; [pscustomobject]@{ Id = $d.Id; Name = $n; State = $d.State } })
    if ($list.Count -eq 0 -and -not $asked) { $asked = $true; Title 'Finding your TV'; if (YesNo 'May I look for TVs on your home network? It takes a few seconds.') { $found = Search } }
    foreach ($k in $found.Keys) { if (@($list | Where-Object { $_.Id -eq $k }).Count -eq 0) { $list += [pscustomobject]@{ Id = $k; Name = $found[$k]; State = 'found' } } }
    Title 'Which TV?'; if ($list.Count -eq 0) { Say 'I see no TV yet. Check the three steps above, or type its address.' }
    for ($i = 0; $i -lt $list.Count; $i++) { $x = $list[$i]; $n = $x.Name; if (-not $n) { $n = 'A device' }; $s = switch ($x.State) { 'device' { 'connected' } 'found' { 'found on your network' } 'unauthorized' { 'waiting for your OK on the TV' } default { 'not answering' } }; Say ("{0}   {1}  ({2}, {3})" -f ($i + 1), $n, $x.Id, $s) }
    Say 'S   Search the home network'; Say 'A   Type the address myself (on the TV: Settings, Network, your Wi-Fi)'; Say 'P   My TV shows a pairing code'; Say 'Q   Stop'
    $c = Ask 'Your choice'
    if ($c -match '^\d{1,3}$' -and [int]$c -ge 1 -and [int]$c -le $list.Count) { return $list[[int]$c - 1].Id }
    if ($c -match '^q$') { Fail 'Stopped. Nothing was changed.' } elseif ($c -match '^s$') { $asked = $true; Say 'Looking...'; $found = Search }
    elseif ($c -match '^p$') { $a = Pair; if ($a) { return $a } } else { if ($c -match '^a$') { $c = Ask 'Address, like 192.168.1.20' }; $a = Clean $c; if ($a) { return $a }; Care "That isn't one of the choices or an address inside your home network." }
  }
  Fail 'I could not find the TV. Nothing was changed.'
}
function WaitReady {
  $net = $script:Serial -match '^[\d.]+:\d+$'; $told = $false; $clock = [System.Diagnostics.Stopwatch]::StartNew(); $miss = 0; $tries = 0
  while ($true) {
    $s = State $script:Serial; if ($s -eq 'device') { if ((Run @('-s', $script:Serial, 'shell', 'echo hello') 15).Out -match 'hello') { return }; $s = 'offline' }
    $tries++; $limit = 120 * $Pace
    if ($s -eq 'unauthorized' -or $s -eq 'authorizing') {
      if (-not $told) { $told = $true; Care 'Look at the TV: it asks "Allow debugging?".'; Care 'Tick "Always allow from this computer" then choose "Allow" (or "OK"), not "Cancel". I wait here.' }
      if ($net -and $tries % 20 -eq 0) { [void](Run @('disconnect', $script:Serial) 10); [void](Run @('connect', $script:Serial) 20) }   # brings the question up again if it was closed
    } else {
      $miss++; if ($net) { if ($s -eq 'offline') { [void](Run @('disconnect', $script:Serial) 10) }; $r = Run @('connect', $script:Serial) 20; if ($script:Joined -notcontains $script:Serial) { $script:Joined += $script:Serial }; if (($r.Out + $r.Err) -match '(?i)authenticate') { $miss = 0 } }
      if ($miss -ge 6) { Fail "I can't reach the TV at $($script:Serial). Is it on, on the same network, and is debugging turned on? Then start this again." }
    }
    if ($clock.Elapsed.TotalSeconds -gt $limit) { if (YesNo 'The TV has not said yes. Wait a bit longer?') { $clock.Restart(); $told = $false } else { Fail 'The TV did not give permission. Start this again when you are at the TV.' } }
    Nap 2
  }
}
function CheckTv {
  $script:Sdk = 0; $v = OnTv 'getprop ro.build.version.sdk'; if ($v -match '^\d+') { $script:Sdk = [int]$Matches[0] }
  $name = ((OnTv 'getprop ro.product.manufacturer') + ' ' + (OnTv 'getprop ro.product.model')).Trim(); $ver = OnTv 'getprop ro.build.version.release'
  $u = OnTv 'am get-current-user'; if ($u -match '^\d+') { $script:User = $Matches[0] }
  $id = OnTv 'getprop ro.serialno'; if (-not $id -or $id -match '\s') { $id = $script:Serial }
  Good "Connected to $name, Android $ver."
  return [pscustomobject]@{ Id = $id; Name = $name; Ver = $ver }
}

# ---- what is on the TV
function Has([string]$p, [string]$how = '') {
  for ($n = 0; $n -lt 4; $n++) { $t = OnTv "pm list packages $how --user $User $p"; if ($t -notmatch "(?i)could not access|can't find service|failure calling|system running|exception") { break }; if ($n -eq 3) { Fail 'The TV is still starting. Wait a minute, then start this again.' }; Nap 5 }   # no answer is not the same as "not there"
  return $t -match ('(?m)^package:' + [regex]::Escape($p) + '\s*$')
}
function Off([string]$p) { return Has $p '-d' }
function On([string]$p) { return Has $p '-e' }
function Front {
  $t = OnTv 'dumpsys activity activities | grep -i resumedactivity'; $l = @($t -split "`n" | Where-Object { $_ -match '[\w.]+/[\w.$]+' }); $top = @($l | Where-Object { $_ -match 'topResumed' }); if ($top.Count) { $l = $top }
  if ($l.Count -and $l[0] -match '([\w.]+)/([\w.$]+)') { return "$($Matches[1])/$($Matches[2])" }; return ''
}
function Ours([string]$f) { return $f -eq "$Pkg/.HomeActivity" -or $f -eq $HomeName }
function Resolved { if ($Sdk -lt 24) { return '' }; $t = OnTv 'cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME'; $l = @($t -split "`n" | Where-Object { $_ -match '^\s*[\w.]+/[\w.$]+\s*$' }); if ($l.Count) { return $l[-1].Trim() }; return '' }
function Number { if ($Sdk -lt 26) { if ((OnTv "ps | grep $Pkg") -match '^\S+\s+(\d+)') { return $Matches[1] }; return '' }; return OnTv "pidof $Pkg" }   # old TVs have no way to ask for just one
function StaysInFront {
  $told = $false
  for ($i = 0; $i -lt 8; $i++) {
    Nap 3; $f = Front
    if ($f -match 'permissioncontroller|packageinstaller') { if (-not $told) { $told = $true; Care 'The TV is asking a question. Answer it with the remote. I wait here.' }; if ($i -eq 7 -and (YesNo 'Is the question gone now?')) { $i = 4 }; continue }
    if (Ours $f) { $a = Number; Nap 5; $b = Number; if ((Ours (Front)) -and $a -eq $b) { return $true } }   # another process number means it crashed and came back
  }
  return $false
}
function OpenOurs { [void](OnTv 'input keyevent 224'); [void](OnTv "am start -n $HomeName"); return StaysInFront }
function HomeButton {   # where the Home button leads. Nothing of this is seen on the TV when all is well
  if ($Sdk -ge 24) {
    $r = Resolved; if ($r -match '/' -and -not (Ours $r)) { return $r }   # Android itself says that Home opens another one
    if (Ours $r) { [void](OnTv "am start -n $HomeName"); Nap 1; [void](OnTv 'input keyevent 3'); Nap 3; $f = Front; if (-not $f) { Nap 3; $f = Front }; return $f }   # and a real press, for TVs whose Home button goes its own way
  }
  [void](OnTv 'am start -a android.settings.SETTINGS'); Nap 3; [void](OnTv 'input keyevent 3'); Nap 4; $f = Front; if (-not $f) { Nap 4; $f = Front }   # old TVs can't tell: from another screen, so staying where we are doesn't count
  return $f
}

function Others { if ($Sdk -lt 24) { return }; (OnTv 'cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME') -split "`n" | Where-Object { $_ -match '^\s*[\w.]+/[\w.$]+\s*$' -and $_ -notmatch "FallbackHome|setupwraith|$([regex]::Escape($Pkg))" } | ForEach-Object { $_.Trim() } }

# ---- the small file that remembers what was changed
function ReadNotes { if (-not (Test-Path -LiteralPath $Notes)) { return @() }; try { return @(Get-Content -LiteralPath $Notes -Raw -Encoding UTF8 | ConvertFrom-Json | ForEach-Object { $_ }) } catch { Copy-Item -LiteralPath $Notes -Destination "$Notes.broken" -Force; return @() } }
function Note($tv) { foreach ($x in @(ReadNotes)) { if ($x.id -eq $tv.Id) { return $x } }; return [pscustomobject]@{ id = $tv.Id; name = $tv.Name; disabled = @(); home = '' } }
function KeepNote($n, [switch]$Forget) {
  $all = @(@(ReadNotes) | Where-Object { $_.id -ne $n.id }); if (-not $Forget) { $all += $n }
  $new = "$Notes.new"; [IO.File]::WriteAllText($new, (ConvertTo-Json -InputObject @($all) -Depth 4), (New-Object Text.UTF8Encoding $false)); Move-Item -LiteralPath $new -Destination $Notes -Force
}
function Asleep($note) {   # the standard home screens that are off because of us
  $off = @($note.disabled | Where-Object { $_ -and (Off $_) })
  if (-not $off.Count -and -not @($Stock[0..1] | Where-Object { On $_ }).Count) { $x = @($Stock[0..1] | Where-Object { Off $_ }); if ($x.Count) { $off = @($x[0]); if ($x[0] -eq $Stock[0] -and (Off $Stock[2])) { $off += $Stock[2] } } }   # turned off by hand or from another computer
  return $off
}
function TurnOn([string]$p) { [void](OnTv "pm enable --user $User $p"); if (On $p) { return $true }; Nap 2; [void](OnTv "pm enable $p"); return On $p }
function Guard([string[]]$these, [int]$s = 180) {   # if this computer or the Wi-Fi drops out, the TV brings its own home screen back by itself
  $f = '/data/local/tmp/dol-' + [guid]::NewGuid().ToString('N').Substring(0, 8); $on = @($these | ForEach-Object { "pm enable --user $User $_;" }) -join ' '
  $t = OnTv "nohup `$(which setsid) sh -c 'echo on > $f; sleep $s; [ -e $f ] && { rm -f $f; $on }' </dev/null >/dev/null 2>&1 & sleep 1; ls $f"
  if ($t -notmatch "(?m)^$f\s*$") { Fail 'This TV cannot run the safety timer, so I left its home screen as it was.' }
}
function CallOff { [void](OnTv 'rm -f /data/local/tmp/dol-*') }   # also those of an earlier run that was cut off

# ---- install
function Room([string]$t) {
  $l = @($t -split "`n" | Where-Object { $_.Trim() }); if ($l.Count -lt 2) { return -1 }; $h = @($l[0].Trim() -split '\s+'); $v = @(($l[1..($l.Count - 1)] -join ' ').Trim() -split '\s+'); $at = -1
  for ($i = 0; $i -lt $h.Count; $i++) { if ($h[$i] -match '^(Available|Avail|Free)$') { $at = $i } }; if ($at -lt 0 -or $at -ge $v.Count -or $v[$at] -notmatch '^([\d.]+)([KMGT]?)$') { return -1 }
  $n = [double]::Parse($Matches[1], [Globalization.CultureInfo]::InvariantCulture); $unit = $Matches[2]; if (-not $unit) { $unit = 'K'; if ($h -match '^512') { $n /= 2 } }
  return [int]($n * @{ K = 1 / 1024; M = 1; G = 1024; T = 1048576 }[$unit])
}
function PutApk {
  $size = [int]((Get-Item -LiteralPath $Apk).Length / 1MB); $copies = 1.2; if ($Sdk -lt 24) { $copies = 2.2 }; $need = [int]($size * $copies) + 120; $free = Room (OnTv 'df -k /data'); Log "free $free MB, need $need MB"
  if ($free -ge 0 -and $free -lt $need) { Fail "The TV has too little free space: $free MB free, $need MB needed. Remove an app you don't use, then start this again. Nothing was changed." }
  Title 'Copying the home screen to the TV'; Say "$size MB. This can take a few minutes on slow Wi-Fi."
  for ($n = 0; $n -lt 2; $n++) {
    Write-Host '  ' -NoNewline; $r = Run @('-s', $script:Serial, 'install', '-r', $Apk) 1200 -Dots; Write-Host ''; $t = $r.Out + "`n" + $r.Err
    if ($r.Code -eq 0 -and $t -match '(?m)^\s*Success') { break }
    switch -Regex ($t) {
      'UPDATE_INCOMPATIBLE|signatures do not match' { Fail 'Another version of this home screen, made with a different key, is already on the TV. Run Undo.bat first, then install again. Nothing was changed.' }
      'VERSION_DOWNGRADE' { Care 'The TV already has a newer version. I keep that one.'; return }
      'INSUFFICIENT_STORAGE|not enough space|No space left' { Fail 'The TV has too little free space. Remove an app you do not use, then start this again.' }
      'OLDER_SDK' { Fail 'This TV is too old for the home screen. It needs Android 6 or newer.' }
      'USER_RESTRICTED|VERIFICATION_FAILURE|ABORTED|REJECTED' { Fail 'The TV refused the app. If it shows a question, choose "Install anyway", then start this again.' }
      'INVALID_APK|PARSE_FAILED|NO_CERTIFICATES' { Fail 'The app file is damaged. Extract the zip again and retry.' }
    }
    if ($n -eq 0) { Say 'That did not go through. Trying once more...'; WaitReady } else { $why = ''; if ($t -match '(INSTALL_\w+)') { $why = " (the TV says $($Matches[1]))" }; Fail "The TV did not take the app$why. Start the TV again and retry." }
  }
  if (-not (Has $Pkg)) { Fail 'The TV said yes, but the app is not there. Start the TV again and retry.' }; Good 'Copied.'
}
function MusicOn {
  if ($Sdk -ge 26) { [void](OnTv "cmd notification allow_listener $Ear") }
  $now = ''; for ($i = 0; $i -lt 6; $i++) { $now = OnTv 'settings get secure enabled_notification_listeners'; if ($now -match [regex]::Escape($Pkg) -or $Sdk -lt 26) { break }; Nap 1 }   # some TVs need a moment to write it down
  if ($now -notmatch [regex]::Escape($Pkg) -and $Sdk -lt 27) { $v = $Ear; if ($now -and $now -ne 'null') { $v = "${now}:$Ear" }; [void](OnTv "settings put secure enabled_notification_listeners '$v'"); $now = OnTv 'settings get secure enabled_notification_listeners' }
  if ($now -match [regex]::Escape($Pkg)) { Good 'Music access is on, so it can show and control what is playing.' } else { Care "This TV doesn't allow music access, so the music screen stays empty. Everything else works." }
}
function StayOn($note) {   # Android's screen saver must never cover this home screen, and the app may install its own updates. The old values are kept for the undo
  if ($note.PSObject.Properties.Name -notcontains 'saver') { $a = OnTv 'settings get secure screensaver_enabled'; $b = OnTv 'settings get system screen_off_timeout'; $note | Add-Member -NotePropertyName saver -NotePropertyValue "$a" -Force; $note | Add-Member -NotePropertyName timeout -NotePropertyValue "$b" -Force; KeepNote $note }
  [void](OnTv "pm grant $Pkg android.permission.WRITE_SECURE_SETTINGS"); [void](OnTv "appops set $Pkg WRITE_SETTINGS allow");   # the app switches the screen saver off itself, and on again when it leaves
  if ($Sdk -ge 26) { [void](OnTv "appops set $Pkg REQUEST_INSTALL_PACKAGES allow") }
}
function SaverBack($note) {
  if ($note.PSObject.Properties.Name -notcontains 'saver') { return }
  if ($note.saver -match '^\d+$') { [void](OnTv "settings put secure screensaver_enabled $($note.saver)") } else { [void](OnTv 'settings delete secure screensaver_enabled') }
  if ($note.timeout -match '^\d+$') { [void](OnTv "settings put system screen_off_timeout $($note.timeout)") } else { [void](OnTv 'settings delete system screen_off_timeout') }
}
function PutBack($note, [string[]]$these, [string]$was) {
  $ok = $true; foreach ($p in $these) { if ((TurnOn $p) -or -not (Has $p)) { $note.disabled = @($note.disabled | Where-Object { $_ -ne $p }) } else { $ok = $false } }
  if (-not $was) { $was = $note.home }; if (-not $was) { $was = @(Others) | Select-Object -First 1 }   # never leave Home pointing at ours when ours doesn't work
  if ($was -and $Sdk -ge 24) { [void](OnTv "cmd package set-home-activity --user $User $was") }
  KeepNote $note; [void](OnTv 'input keyevent 3'); return $ok
}
function MakeHome($tv, [string[]]$before = @()) {   # before: standard home screens that were already off because of an earlier install
  if ((OnTv "dumpsys package $Pkg") -notmatch 'android\.intent\.category\.HOME') { Care "The TV doesn't see it as a home screen, so I leave the standard one alone."; return }
  $f = HomeButton; if (Ours $f) { Good 'It is already the home screen of this TV.'; return }
  $was = Resolved; if ($was -notmatch '/' -or $was -match '^(android|com\.android\.internal)' -or (Ours $was)) { $was = '' }
  Title 'Make it the home screen?'; Say 'Then the Home button opens it, also after the TV starts.'; Say 'For that I may have to turn off the standard home screen. It stays on the TV, and'; Say 'Undo.bat brings it back at any time.'
  if (-not (YesNo 'Make it your home screen?')) { Say 'Fine. You find it in the list of apps. Run this again if you change your mind.'; $note = Note $tv; $note.disabled = @(@($note.disabled) + @($before) | Where-Object { $_ } | Select-Object -Unique); if ($note.disabled.Count) { [void](PutBack $note @($note.disabled) '') }; return }
  $note = Note $tv; $note.disabled = @(@($note.disabled) + @($before) | Where-Object { $_ } | Select-Object -Unique); if ($was -and -not $note.home) { $note.home = $was }; KeepNote $note; $mine = @(); $good = $false
  try {
    if (-not (OpenOurs)) { Fail 'it did not stay open' }
    if ($Sdk -ge 24) { [void](OnTv "cmd package set-home-activity --user $User $HomeName") }
    $f = HomeButton; $good = Ours $f
    while (-not $good) {
      $left = @($Stock | Where-Object { $mine -notcontains $_ -and (On $_) }); $g = ($f -split '/')[0]; $own = @(); if ($g -and $Stock -notcontains $g -and $mine -notcontains $g -and $g -ne 'android' -and $g -notmatch 'settings|provision|setup' -and (Has $g '-s')) { $own = @($g) }; $p = @($left | Where-Object { $f.StartsWith("$_/") }) + $own + $left | Select-Object -First 1   # other makers and old TVs have a home screen of their own
      if (-not $p) { Fail "the Home button opens $f" }
      if ($p -like '*setupwraith' -and $mine.Count -eq 0 -and -not (Has $Stock[0])) { Fail 'only the setup app is there' }
      $note.disabled = @($note.disabled) + $p | Select-Object -Unique; $note.disabled = @($note.disabled); KeepNote $note; $mine += $p    # written down before anything changes
      Guard @($note.disabled)
      [void](OnTv "pm disable-user --user $User $p"); if (-not (Off $p)) { Fail "the TV keeps $p on" }
      if (-not (OpenOurs)) { Fail 'it did not stay open' }
      $f = HomeButton; $good = Ours $f
    }
    if ($mine.Count) { CallOff; foreach ($p in $mine) { if (-not (Off $p)) { Fail 'the TV turned its home screen on again' } } }   # proven: call off the self-repair, unless it was faster
    Good 'Done. The Home button now opens your new home screen.'
  } catch {
    Log "home: $_"; Care 'That did not work on this TV. Putting everything back...'; $ok = $false; try { $ok = PutBack $note @($note.disabled) $was } catch { Log "back: $_" }
    if (-not $ok) { Fail 'I could not finish that. The TV should repair itself within 3 minutes, so leave debugging on. If it does not, run Undo.bat.' }
    Say 'I put everything back: the standard home screen is on. You can still open the new one from the list of apps.'
  }
}
function Install {
  if (-not $Apk) { $script:Apk = Join-Path $PSScriptRoot 'home.apk' }; if (-not (Test-Path -LiteralPath $Apk -PathType Leaf)) { Fail 'home.apk is missing. Right-click the zip file, choose "Extract All", and start this from the new folder.' }
  $script:Apk = (Resolve-Path -LiteralPath $Apk).ProviderPath
  Say 'This puts the home screen on your TV and lets it see which music is playing.'; Say 'It asks you before it replaces the standard home screen.'
  Steps; [void](Ask 'Press Enter when you are ready'); GetAdb; StartServer; $script:Serial = ChooseTv; WaitReady; $tv = CheckTv
  if ($Sdk -lt 23) { Fail "This TV has Android $($tv.Ver). The home screen needs Android 6 or newer. Nothing was changed." }
  if ((OnTv 'pm list features') -notmatch 'android\.software\.leanback|android\.hardware\.type\.television') { Care 'This looks like a phone or tablet, not a TV.'; if (-not (YesNo 'Continue anyway?')) { Fail 'Stopped. Nothing was changed.' } }
  if ($Sdk -gt 34) { Care 'This Android version is newer than the ones I know. It will probably work.' }
  $note = Note $tv; $off = @(); if (Has $Pkg) { $off = @(Asleep $note) }; $dead = $false
  try {
    if ($off.Count) { Guard $off 2700 }   # an update while the standard one is off: the new version has to prove itself first
    PutApk; Title 'Setting it up'; MusicOn; StayOn $note
    if ($Sdk -ge 29 -and (OnTv "dumpsys package $Pkg") -match 'permission\.SYSTEM_ALERT_WINDOW') { [void](OnTv "appops set $Pkg SYSTEM_ALERT_WINDOW allow"); Say 'The phone remote may open apps on this TV.' }
    if ($Sdk -ge 24) { Say 'Making it start faster...'; [void](Run @('-s', $script:Serial, 'shell', "cmd package compile -m speed -f $Pkg") 240) }   # only a bonus: it never stops the install
    Say 'Opening it on the TV...'; $dead = -not (OpenOurs); if ($dead) { [void](OnTv 'input keyevent 3'); Fail 'It was copied, but it does not stay open on this TV. Undo.bat removes it.' }; Good 'It runs.'; CallOff
  } catch {
    $why = $_; if (-not $off.Count) { if ($dead) { Say 'The standard home screen is untouched.' }; throw $why }
    try { if (-not $dead -and (OpenOurs)) { CallOff } elseif (PutBack $note $off '') { Say 'The standard home screen is on again.' } else { throw 'still off' } }
    catch { Log "back: $_"; Care 'If the Home button does nothing now, run Undo.bat. The TV also repairs itself, after 45 minutes at most.' }
    throw $why
  }
  MakeHome $tv $off
  Title 'All done'; Say 'You can turn debugging off again on the TV (Developer options). That is safer.'; Say 'Keep this folder: Undo.bat puts the old home screen back.'
}

# ---- undo
function Uninstall {
  Say 'This brings the standard home screen back and removes this one from the TV.'
  Say 'Debugging must be on, as when you installed it: Settings, Developer options.'; [void](Ask 'Press Enter when you are ready')
  GetAdb; StartServer; $script:Serial = ChooseTv; WaitReady; $tv = CheckTv; $note = Note $tv; $is = Has $Pkg
  $off = @(Asleep $note)
  if (-not $is -and -not $off.Count) { Good 'There is nothing to undo on this TV.'; KeepNote $note -Forget; return }
  if (-not (YesNo 'Remove the home screen and its settings from this TV?')) { Fail 'Stopped. Nothing was changed.' }
  foreach ($p in $off) { if (-not (TurnOn $p)) { Fail 'The TV did not turn its standard home screen on, so I did not remove this one. Start the TV again and retry.' } }; if ($off.Count) { Good 'The standard home screen is on again.' }
  if (-not @($Stock[0..1] | Where-Object { On $_ }).Count) {
    $other = @(Others)
    if (-not $other.Count) { Care 'I do not see another home screen on this TV.'; if (-not (YesNo 'Remove this one anyway? The Home button may then do nothing')) { Fail 'Stopped. The home screen stays.' } }
  }
  if ($note.home -and $Sdk -ge 24) { [void](OnTv "cmd package set-home-activity --user $User $($note.home)") }
  if ($is) {
    if ($Sdk -ge 26) { [void](OnTv "cmd notification disallow_listener $Ear") }
    if ($Sdk -lt 27) { $now = OnTv 'settings get secure enabled_notification_listeners'; if ($now -match [regex]::Escape($Pkg)) { $v = (@($now -split ':' | Where-Object { $_ -and $_ -notlike "$Pkg/*" }) -join ':'); [void](OnTv "settings put secure enabled_notification_listeners '$v'") } }
    $r = Run @('-s', $script:Serial, 'uninstall', $Pkg) 120; if (Has $Pkg) { Fail 'The standard home screen is on again, but the TV did not remove the app. Remove it on the TV: Settings, Apps.' }; Good 'The home screen and its music access are removed.'
  }
  SaverBack $note   # after the app is gone, because it would switch the screen saver off again
  CallOff; [void](OnTv 'input keyevent 3'); Nap 4; if (-not (Front)) { Care 'If the screen stays black, turn the TV off and on once.' }
  KeepNote $note -Forget; Title 'All done'; Say 'You can turn debugging off again on the TV (Developer options).'
}

if ($MyInvocation.InvocationName -eq '.') { return }   # loaded by the tests
$exit = 0; [void](New-Item -ItemType Directory -Force -Path $Store); Set-Content -LiteralPath $LogFile -Value ("{0:yyyy-MM-dd}" -f (Get-Date)) -Encoding UTF8
Write-Host ''; Write-Host '  Dog on Loop TV' -ForegroundColor White
try { if ($Undo) { Uninstall } else { Install } }
catch {
  $exit = 1; $e = $_.Exception; Log ("stop: $e " + $_.ScriptStackTrace); Write-Host ''
  if ($e -is [System.OperationCanceledException]) { Care $e.Message } else { Care 'Something unexpected went wrong. Start this again; that is safe.'; Say "If it keeps happening, the details are in $LogFile" }
} finally {
  if ($AdbExe) { try { foreach ($x in $Joined) { [void](Run @('disconnect', $x) 10) }; if ($OwnServer) { [void](Run @('kill-server') 10) } } catch { } }
}
Write-Host ''; exit $exit
