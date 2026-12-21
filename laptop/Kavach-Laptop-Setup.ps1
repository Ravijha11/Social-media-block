<#
  Kavach Laptop Lock (Windows 10 / 11)
  ------------------------------------
  - Chrome + Edge: social media / Telegram / adult websites block, SafeSearch ON, Incognito/InPrivate OFF
  - Poore laptop ka DNS -> CleanBrowsing Family Filter (adult + proxy/VPN sites har browser me band)
  - Telegram Desktop, Discord, Firefox, Brave, Opera, Tor... chalenge hi nahi
  - Hosts file me bhi domains block
  - $Days din baad apne-aap unlock (SYSTEM scheduled task); beech me har ghante dobara lagu

  Chalane ka tarika: "Run-Kavach-Setup.bat" par double-click (Admin permission maangega)
  Ya Admin PowerShell me:  .\Kavach-Laptop-Setup.ps1 -Days 200
#>
param(
    [int]$Days = 200,
    [switch]$Reapply,
    [switch]$Unlock
)

$ErrorActionPreference = "Continue"
$Home_ = "C:\ProgramData\Kavach"
$StateFile = Join-Path $Home_ "lock.json"
$SelfCopy = Join-Path $Home_ "kavach.ps1"

# ------------------------------------------------------------------ lists
$Domains = @(
  "instagram.com","threads.net","threads.com","facebook.com","fb.com","fb.me","messenger.com","m.me",
  "x.com","twitter.com","t.co","snapchat.com","pinterest.com","pin.it","tumblr.com","bsky.app","tiktok.com",
  "telegram.org","telegram.me","t.me","telegra.ph","tdesktop.com",
  "sharechat.com","mojapp.in","myjosh.in","chingari.io","mxtakatak.com","roposo.com","likee.video",
  "linkedin.com","lnkd.in","reddit.com","redd.it","discord.com","discord.gg","discordapp.com",
  "business.whatsapp.com",
  "tinder.com","bumble.com","hinge.co","aisle.co","trulymadly.com","okcupid.com","bigo.tv","tango.me",
  "azarlive.com","ome.tv","omegle.com","chatroulette.com",
  "pornhub.com","xvideos.com","xnxx.com","xhamster.com","onlyfans.com","stripchat.com","chaturbate.com",
  "redtube.com","youporn.com","spankbang.com","eporner.com","ullu.app",
  "character.ai","janitorai.com","replika.com","chai.ml","talkie-ai.com","crushon.ai","spicychat.ai","candy.ai",
  "dreamgf.ai","nomi.ai","kindroid.ai","joyland.ai","sakura.fm","polybuzz.ai","girlfriendgpt.com","muah.ai",
  "torproject.org","psiphon.ca","hide.me","hidester.com","croxyproxy.com","proxysite.com","kproxy.com","vpnbook.com"
)
$UrlBlock = $Domains + @("youtube.com/shorts","m.youtube.com/shorts")

$BlockedExe = @(
  "Telegram.exe","Telegram Desktop.exe","Unigram.exe","AyuGram.exe","64Gram.exe","Kotatogram.exe","Materialgram.exe",
  "Discord.exe","DiscordPTB.exe","DiscordCanary.exe",
  "firefox.exe","brave.exe","opera.exe","opera_gx.exe","vivaldi.exe","tor.exe","waterfox.exe","librewolf.exe",
  "yandex.exe","ucbrowser.exe","Snapchat.exe",
  "ProtonVPN.exe","NordVPN.exe","ExpressVPN.exe","Windscribe.exe","psiphon3.exe","TunnelBear.exe",
  "hotspotshield.exe","Hide.me.exe","Cloudflare WARP.exe","SurfsharkVPN.exe","Surfshark.exe","CyberGhost.exe"
)

# CleanBrowsing Family Filter: adult + proxy/VPN sites block, Google/Bing/YouTube SafeSearch
$Dns4 = @("185.228.168.168","185.228.169.168")
$Dns6 = @("2a0d:2a00:1::","2a0d:2a00:2::")
$DohTemplate = "https://doh.cleanbrowsing.org/doh/family-filter/"
$HostsFile = "$env:SystemRoot\System32\drivers\etc\hosts"
$IFEO = "HKLM:\SOFTWARE\Microsoft\Windows NT\CurrentVersion\Image File Execution Options"

function Write-Ok($m)   { Write-Host "  [OK] $m" -ForegroundColor Green }
function Write-Step($m) { Write-Host "`n>> $m" -ForegroundColor Cyan }
function Write-Warn2($m){ Write-Host "  [!] $m" -ForegroundColor Yellow }

# --------------------------------------------------------------- admin check
$isAdmin = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole(
  [Security.Principal.WindowsBuiltInRole]::Administrator)
if (-not $isAdmin) {
  Write-Host "Ye script Administrator ke roop me chalani hogi. 'Run-Kavach-Setup.bat' use karein." -ForegroundColor Red
  exit 1
}

# ------------------------------------------------------------------ helpers
function Set-ListPolicy($base, $name, $items) {
  $key = Join-Path $base $name
  if (Test-Path $key) { Remove-Item $key -Recurse -Force }
  New-Item $key -Force | Out-Null
  $i = 1
  foreach ($it in $items) { New-ItemProperty -Path $key -Name "$i" -Value $it -PropertyType String -Force | Out-Null; $i++ }
}

function Set-Pol($base, $name, $value, $type = "DWord") {
  if (-not (Test-Path $base)) { New-Item $base -Force | Out-Null }
  New-ItemProperty -Path $base -Name $name -Value $value -PropertyType $type -Force | Out-Null
}

function Apply-Lock {
  Write-Step "Chrome policies"
  $c = "HKLM:\SOFTWARE\Policies\Google\Chrome"
  Set-ListPolicy $c "URLBlocklist" $UrlBlock
  Set-Pol $c "ForceGoogleSafeSearch" 1
  Set-Pol $c "SafeSitesFilterBehavior" 1
  Set-Pol $c "IncognitoModeAvailability" 1
  Set-Pol $c "BrowserGuestModeEnabled" 0
  Set-Pol $c "DnsOverHttpsMode" "secure" "String"
  Set-Pol $c "DnsOverHttpsTemplates" $DohTemplate "String"
  Write-Ok "Chrome locked"

  Write-Step "Edge policies"
  $e = "HKLM:\SOFTWARE\Policies\Microsoft\Edge"
  Set-ListPolicy $e "URLBlocklist" $UrlBlock
  Set-Pol $e "ForceGoogleSafeSearch" 1
  Set-Pol $e "ForceBingSafeSearch" 2
  Set-Pol $e "InPrivateModeAvailability" 1
  Set-Pol $e "BrowserGuestModeEnabled" 0
  Set-Pol $e "DnsOverHttpsMode" "secure" "String"
  Set-Pol $e "DnsOverHttpsTemplates" $DohTemplate "String"
  Write-Ok "Edge locked"

  Write-Step "Telegram / Discord / doosre browsers band"
  foreach ($exe in $BlockedExe) {
    $k = Join-Path $IFEO $exe
    if (-not (Test-Path $k)) { New-Item $k -Force | Out-Null }
    New-ItemProperty -Path $k -Name "Debugger" -Value "$env:SystemRoot\System32\systray.exe" -PropertyType String -Force | Out-Null
  }
  Get-Process -ErrorAction SilentlyContinue | Where-Object { $BlockedExe -contains ($_.ProcessName + ".exe") } |
    Stop-Process -Force -ErrorAction SilentlyContinue
  Write-Ok "$($BlockedExe.Count) apps block"

  Write-Step "Hosts file"
  $content = Get-Content $HostsFile -ErrorAction SilentlyContinue | Where-Object { $_ -notmatch "#kavach" }
  $lines = foreach ($d in $Domains) { "0.0.0.0 $d #kavach"; "0.0.0.0 www.$d #kavach" }
  Set-Content -Path $HostsFile -Value ($content + $lines) -Encoding ASCII -Force
  ipconfig /flushdns | Out-Null
  Write-Ok "Hosts updated"

  Write-Step "Family DNS (CleanBrowsing Family Filter)"
  Get-NetAdapter -Physical -ErrorAction SilentlyContinue | Where-Object Status -eq "Up" | ForEach-Object {
    Set-DnsClientServerAddress -InterfaceIndex $_.ifIndex -ServerAddresses ($Dns4 + $Dns6) -ErrorAction SilentlyContinue
    Write-Ok "DNS set: $($_.Name)"
  }
  foreach ($ip in $Dns4 + $Dns6) {
    try { Add-DnsClientDohServerAddress -ServerAddress $ip -DohTemplate $DohTemplate -AllowFallbackToUdp $true -AutoUpgrade $true -ErrorAction Stop | Out-Null } catch {}
  }
  ipconfig /flushdns | Out-Null
}

function Remove-Lock {
  Write-Step "Lock hata rahe hain"
  Remove-Item "HKLM:\SOFTWARE\Policies\Google\Chrome" -Recurse -Force -ErrorAction SilentlyContinue
  Remove-Item "HKLM:\SOFTWARE\Policies\Microsoft\Edge" -Recurse -Force -ErrorAction SilentlyContinue
  foreach ($exe in $BlockedExe) { Remove-Item (Join-Path $IFEO $exe) -Recurse -Force -ErrorAction SilentlyContinue }
  $content = Get-Content $HostsFile | Where-Object { $_ -notmatch "#kavach" }
  Set-Content -Path $HostsFile -Value $content -Encoding ASCII -Force
  Get-NetAdapter -Physical -ErrorAction SilentlyContinue | ForEach-Object {
    Set-DnsClientServerAddress -InterfaceIndex $_.ifIndex -ResetServerAddresses -ErrorAction SilentlyContinue
  }
  ipconfig /flushdns | Out-Null
  Unregister-ScheduledTask -TaskName "Kavach-Reapply" -Confirm:$false -ErrorAction SilentlyContinue
  Unregister-ScheduledTask -TaskName "Kavach-Unlock" -Confirm:$false -ErrorAction SilentlyContinue
  Remove-Item $StateFile -Force -ErrorAction SilentlyContinue
  Write-Ok "Laptop normal ho gaya"
}

# --------------------------------------------------------------------- main
if ($Unlock) {
  if (Test-Path $StateFile) {
    $st = Get-Content $StateFile | ConvertFrom-Json
    $end = [datetime]::Parse($st.end)
    if ((Get-Date) -lt $end) {
      Write-Host "Lock abhi chal raha hai. Khulega: $($end.ToString('dd MMM yyyy HH:mm'))" -ForegroundColor Red
      exit 2
    }
  }
  Remove-Lock
  exit 0
}

if ($Reapply) {
  if (Test-Path $StateFile) {
    $st = Get-Content $StateFile | ConvertFrom-Json
    if ((Get-Date) -ge [datetime]::Parse($st.end)) { Remove-Lock } else { Apply-Lock }
  }
  exit 0
}

# ---- naya lock
if (Test-Path $StateFile) {
  $st = Get-Content $StateFile | ConvertFrom-Json
  $end = [datetime]::Parse($st.end)
  if ((Get-Date) -lt $end) {
    Write-Host "Lock pehle se chal raha hai (khulega $($end.ToString('dd MMM yyyy'))). Sirf dobara lagu kar rahe hain." -ForegroundColor Yellow
    $Days = 0
  }
}

Write-Host ""
Write-Host "==============================================" -ForegroundColor Magenta
Write-Host "   KAVACH Laptop Strict Mode  ($Days din)" -ForegroundColor Magenta
Write-Host "==============================================" -ForegroundColor Magenta
if ($Days -gt 0) {
  Write-Host "Ye $Days din tak apne-aap nahi hatega." -ForegroundColor Yellow
  $ans = Read-Host "Pakka karne ke liye likhein:  I AM READY"
  if ($ans.Trim() -ne "I AM READY") { Write-Host "Cancel." ; exit 0 }
}

New-Item $Home_ -ItemType Directory -Force | Out-Null
Copy-Item $PSCommandPath $SelfCopy -Force
# Sirf Administrators / SYSTEM is folder ko badal sakein
icacls $Home_ /inheritance:r /grant:r "*S-1-5-32-544:(OI)(CI)F" "*S-1-5-18:(OI)(CI)F" "*S-1-5-32-545:(OI)(CI)RX" | Out-Null

if ($Days -gt 0) {
  $end = (Get-Date).AddDays($Days)
  @{ end = $end.ToString("o"); days = $Days } | ConvertTo-Json | Set-Content $StateFile
}
$st = Get-Content $StateFile | ConvertFrom-Json
$end = [datetime]::Parse($st.end)

Apply-Lock

Write-Step "Scheduled tasks (SYSTEM)"
$ps = "$env:SystemRoot\System32\WindowsPowerShell\v1.0\powershell.exe"
$principal = New-ScheduledTaskPrincipal -UserId "SYSTEM" -LogonType ServiceAccount -RunLevel Highest
$a1 = New-ScheduledTaskAction -Execute $ps -Argument "-NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File `"$SelfCopy`" -Reapply"
$t1 = @(
  (New-ScheduledTaskTrigger -AtStartup),
  (New-ScheduledTaskTrigger -Once -At (Get-Date).AddMinutes(5) -RepetitionInterval (New-TimeSpan -Hours 1))
)
Register-ScheduledTask -TaskName "Kavach-Reapply" -Action $a1 -Trigger $t1 -Principal $principal -Force | Out-Null
$a2 = New-ScheduledTaskAction -Execute $ps -Argument "-NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File `"$SelfCopy`" -Unlock"
$t2 = New-ScheduledTaskTrigger -Once -At $end.AddMinutes(1)
Register-ScheduledTask -TaskName "Kavach-Unlock" -Action $a2 -Trigger $t2 -Principal $principal -Force | Out-Null
Write-Ok "Har ghante dobara lagu hoga, $($end.ToString('dd MMM yyyy')) ko apne-aap khulega"

Write-Host ""
Write-Host "================ HO GAYA ================" -ForegroundColor Green
Write-Host "Chrome/Edge restart karein. chrome://policy par policies dikhengi."
Write-Host ""
Write-Host "ZAROORI (warna ye sirf rukawat hai, taala nahi):" -ForegroundColor Yellow
Write-Host " 1. Settings > Accounts > Other users > ek naya account banayein, type 'Standard User'."
Write-Host " 2. Roz ka kaam usi Standard account se karein."
Write-Host " 3. Admin account ka password kisi bharosemand vyakti ko de dein ya aisi jagah rakhein"
Write-Host "    jahan aap $Days din tak na pahunch sakein."
Write-Host ""
Read-Host "Enter dabayein"
