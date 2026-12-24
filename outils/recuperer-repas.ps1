<#
.SYNOPSIS
  Récupère les repas de l'ancien GlucoCalculateur (1.0.2) en lisant son écran, par câble USB.

.DESCRIPTION
  L'ancienne application n'exporte pas les repas. Ce script fait défiler sa liste, déplie chaque repas et relève le
  texte affiché, puis écrit un fichier JSON à importer dans la nouvelle application (Paramètres > Sauvegarde
  complète (JSON) > Importer). Il ne modifie ni ne supprime rien. Voir PUBLICATION.md, section 3.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File outils\recuperer-repas.ps1
#>
[CmdletBinding()]
param(
    [string]$Adb = "",
    [string]$Sortie = "gluco-repas.json"
)

$ErrorActionPreference = "Stop"
$App = "com.example.glucocalculateur"
$Invariant = [Globalization.CultureInfo]::InvariantCulture
$FormatDate = "dd/MM/yyyy HH:mm"
$MotifDate = '^\d{2}/\d{2}/\d{4} \d{2}:\d{2}$'
$MotifElement = '^\u2022 (?<nom>.*) : (?<poids>\d+(?:[.,]\d+)?)g \((?<glucides>\d+(?:[.,]\d+)?) '
$DumpLocal = Join-Path ([IO.Path]::GetTempPath()) "gluco-ecran.xml"

# --- Téléphone ---

function Find-Adb {
    if ($Adb) { return $Adb }
    $commande = Get-Command adb -ErrorAction SilentlyContinue
    if ($commande) { return $commande.Source }
    if ($env:LOCALAPPDATA) {
        $sdk = Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe"
        if (Test-Path $sdk) { return $sdk }
    }
    throw "adb est introuvable. Indiquez son chemin : -Adb C:\chemin\platform-tools\adb.exe"
}

function Invoke-Adb {
    $resultat = & $script:AdbExe @args
    if ($LASTEXITCODE -ne 0) { throw "Échec de la commande : adb $args" }
    return $resultat
}

function ConvertTo-Cadre([string]$bounds) {
    $n = @([regex]::Matches($bounds, '\d+') | ForEach-Object { [int]$_.Value })
    return @{ Gauche = $n[0]; Haut = $n[1]; Droite = $n[2]; Bas = $n[3] }
}

function Find-Ancetre($noeud, [string]$attribut) {
    $parent = $noeud.ParentNode
    while ($parent -is [Xml.XmlElement]) {
        if ($parent.GetAttribute($attribut) -eq "true") { return $parent }
        $parent = $parent.ParentNode
    }
    return $null
}

# Lit l'écran : liste des repas visibles, cadre de la liste et empreinte du contenu.
function Read-Ecran {
    for ($essai = 1; ; $essai++) {
        try {
            Invoke-Adb shell uiautomator dump /sdcard/gluco-ecran.xml | Out-Null
            Invoke-Adb pull /sdcard/gluco-ecran.xml $DumpLocal | Out-Null
            $xml = New-Object Xml.XmlDocument
            $xml.Load($DumpLocal)
            break
        } catch {
            if ($essai -ge 4) { throw }
            Start-Sleep -Seconds 1
        }
    }
    if (-not $xml.SelectSingleNode("//node[@package='$App']")) {
        throw "L'ancienne application n'est plus à l'écran. Relancez le script sans toucher au téléphone."
    }
    Write-Verbose "$(Get-Date -Format HH:mm:ss) écran lu"
    $textes = @($xml.SelectNodes("//node[@text!='']"))
    $ecran = @{ Repas = @(); Liste = $null; Empreinte = (($textes | ForEach-Object { $_.GetAttribute("text") + $_.GetAttribute("bounds") }) -join "|") }
    foreach ($noeud in $textes) {
        if ($noeud.GetAttribute("text") -notmatch $MotifDate) { continue }
        $carte = Find-Ancetre $noeud "clickable"
        $liste = Find-Ancetre $noeud "scrollable"
        if (-not $carte) { continue }
        # Une liste trop courte pour défiler n'est pas signalée comme défilable.
        if (-not $liste) { $liste = $carte.ParentNode }
        $ecran.Liste = ConvertTo-Cadre $liste.GetAttribute("bounds")
        $contenu = @($carte.SelectNodes(".//node[@text!='']") | ForEach-Object { $_.GetAttribute("text") })
        # Carte rognée en haut : le nom n'est pas lisible.
        if ($contenu.Count -lt 3 -or $contenu[1] -notmatch $MotifDate) { continue }
        $ecran.Repas += @{
            Nom      = $contenu[0]
            Date     = $contenu[1]
            Total    = $contenu[2]
            Details  = @($contenu | Select-Object -Skip 3)
            Cle      = $contenu[0] + "|" + $contenu[1] + "|" + $contenu[2]
            Cadre    = ConvertTo-Cadre $carte.GetAttribute("bounds")
            PointDate = ConvertTo-Cadre $noeud.GetAttribute("bounds")
        }
        Write-Verbose "  $($contenu -join ' / ') $($carte.GetAttribute('bounds')) liste $($liste.GetAttribute('bounds'))"
    }
    return $ecran
}

# Fait défiler de $pixels vers le bas de la liste (négatif : vers le haut), lentement pour éviter l'élan.
function Move-Liste([int]$pixels) {
    $x = [int]($script:Largeur * 0.4)
    $bas = [int]($script:Hauteur * 0.78)
    $haut = [int]($script:Hauteur * 0.42)
    $pixels = [Math]::Max($haut - $bas, [Math]::Min($bas - $haut, $pixels))
    if ($pixels -ge 0) { Invoke-Adb shell input swipe $x $bas $x ($bas - $pixels) 1000 | Out-Null }
    else { Invoke-Adb shell input swipe $x $haut $x ($haut - $pixels) 1000 | Out-Null }
    Write-Verbose "défilement de $pixels"
    Start-Sleep -Milliseconds 400
}

# --- Conversion ---

function ConvertTo-Nombre([string]$texte) { return [double]::Parse($texte.Replace(",", "."), $Invariant) }

function ConvertTo-Repas($vu) {
    $elements = @()
    $somme = 0.0
    foreach ($ligne in $vu.Details) {
        if ($ligne -notmatch $MotifElement) { continue }
        $nom = $Matches["nom"]
        $poids = ConvertTo-Nombre $Matches["poids"]
        $glucides = ConvertTo-Nombre $Matches["glucides"]
        $somme += $glucides
        $pour100 = 0.0
        if ($poids -gt 0) { $pour100 = $glucides / $poids * 100 }
        # L'écran ne dit pas s'il s'agit d'un aliment ou d'une recette : la nouvelle application cherche
        # l'un, puis l'autre, et garde sinon le nom et les glucides relevés.
        $elements += [ordered]@{ foodName = $nom; recipeName = $nom; name = $nom; carbsPer100g = $pour100; weightGrams = $poids }
    }
    $total = 0.0
    if ($vu.Total -match '(\d+(?:[.,]\d+)?) ') { $total = ConvertTo-Nombre $Matches[1] }
    $date = [DateTime]::ParseExact($vu.Date, $FormatDate, $Invariant, [Globalization.DateTimeStyles]::AssumeLocal)
    $coherent = $elements.Count -gt 0 -and [Math]::Abs($somme - $total) -le 0.006 * ($elements.Count + 1)
    return @{
        Coherent = $coherent
        Json = [ordered]@{
            name = $vu.Nom
            dateTimestamp = ([DateTimeOffset]$date).ToUnixTimeMilliseconds()
            items = $elements
        }
    }
}

# --- Lecture ---

$AdbExe = Find-Adb
if ((& $AdbExe get-state) -ne "device") {
    throw "Aucun téléphone prêt. Branchez-le, activez le débogage USB et acceptez la demande affichée sur son écran."
}
if (-not ((Invoke-Adb shell pm list packages $App) -match "package:$App\s*$")) { throw "L'ancienne application n'est pas installée sur ce téléphone." }
$taille = (Invoke-Adb shell wm size | Select-Object -Last 1)
if ($taille -notmatch '(\d+)x(\d+)') { throw "Taille d'écran illisible : $taille" }
$Largeur = [int]$Matches[1]; $Hauteur = [int]$Matches[2]

Write-Host "Ne touchez pas au téléphone pendant la lecture."
Invoke-Adb shell am force-stop $App | Out-Null
Invoke-Adb shell am start -n "$App/.MainActivity" | Out-Null
Start-Sleep -Seconds 6

$ecran = Read-Ecran
if ($ecran.Repas.Count -eq 0) { throw "Aucun repas à l'écran. Déverrouillez le téléphone, en portrait, puis relancez le script." }
do {
    $avant = $ecran.Empreinte
    Move-Liste (-$Hauteur)
    $ecran = Read-Ecran
} while ($ecran.Empreinte -ne $avant)

$lus = [ordered]@{}
$essais = @{}
$alertes = @()
$immobile = 0
while ($immobile -lt 2) {
    foreach ($groupe in ($ecran.Repas | Group-Object { $_.Cle } | Where-Object { $_.Count -gt 1 })) {
        $message = "Repas affiché $($groupe.Count) fois à l'identique, récupéré une seule fois : $($groupe.Name)"
        if ($alertes -notcontains $message) { $alertes += $message }
    }
    # Le bas de l'écran est couvert par la barre d'onglets, sauf en fin de liste où l'application laisse une marge.
    $limite = [int]($Hauteur * 0.75)
    if ($immobile -gt 0) { $limite = $Hauteur }
    $vu = $ecran.Repas | Where-Object { -not $lus.Contains($_.Cle) -and $_.PointDate.Bas -lt $limite } | Select-Object -First 1
    $deplacement = [int]($Hauteur * 0.3)
    if ($vu) {
        $essais[$vu.Cle] = 1 + $essais[$vu.Cle]
        $marge = $vu.Cadre.Haut - $ecran.Liste.Haut - [int]($Hauteur * 0.06)
        $repas = ConvertTo-Repas $vu
        # Le bas de la carte peut être hors de l'écran ou caché par la barre d'onglets.
        $cache = $vu.Cadre.Bas -ge $ecran.Liste.Bas -or -not $repas.Coherent
        if ($vu.Details.Count -eq 0 -and $essais[$vu.Cle] -le 6) {
            # Appui court sur la date : déplie la carte (l'appui long, lui, ouvrirait la modification).
            $x = $vu.PointDate.Gauche + 20
            $y = [int](($vu.PointDate.Haut + $vu.PointDate.Bas) / 2)
            Invoke-Adb shell input tap $x $y | Out-Null
            Start-Sleep -Milliseconds 700
            $ecran = Read-Ecran
            continue
        }
        if ($cache -and $marge -gt 40 -and $essais[$vu.Cle] -le 6) {
            Move-Liste $marge
            $ecran = Read-Ecran
            continue
        }
        $lus[$vu.Cle] = $repas.Json
        if (-not $repas.Coherent) { $alertes += "À vérifier (détail incomplet ou total différent) : $($vu.Cle)" }
        Write-Host ("{0,4}  {1}  {2}" -f $lus.Count, $vu.Date, $vu.Nom)
        continue
    }
    $avant = $ecran.Empreinte
    Move-Liste $deplacement
    $ecran = Read-Ecran
    if ($ecran.Empreinte -eq $avant) { $immobile++ } else { $immobile = 0 }
}

foreach ($vu in $ecran.Repas) {
    if (-not $lus.Contains($vu.Cle)) { $alertes += "Repas non lu : $($vu.Cle)" }
}

# --- Résultat ---

$sauvegarde = [ordered]@{ version = 2; foods = @(); recipes = @(); meals = @($lus.Values) }
$chemin = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($Sortie)
[IO.File]::WriteAllText($chemin, (ConvertTo-Json $sauvegarde -Depth 6), (New-Object Text.UTF8Encoding $false))
Invoke-Adb push $chemin "/sdcard/Download/$([IO.Path]::GetFileName($chemin))" | Out-Null
Invoke-Adb shell rm -f /sdcard/gluco-ecran.xml | Out-Null
Remove-Item $DumpLocal -ErrorAction SilentlyContinue

Write-Host ""
Write-Host "$($lus.Count) repas récupérés dans $chemin (copié dans Téléchargements sur le téléphone)."
if ($alertes.Count) {
    Write-Warning "$($alertes.Count) point(s) à contrôler dans l'ancienne application :"
    $alertes | ForEach-Object { Write-Host "  - $_" }
}
