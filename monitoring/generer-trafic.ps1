<#
.SYNOPSIS
    Envoie des requetes a PassCheck pour animer les courbes Grafana.
.DESCRIPTION
    Melange de mots de passe courants, de mots de passe aleatoires (tous les
    niveaux de robustesse) et de requetes invalides (400). Les mots de passe
    aleatoires sont generes a l'execution : rien de sensible n'est ecrit ici.
.EXAMPLE
    .\monitoring\generer-trafic.ps1 -Requetes 300 -PauseMs 50
#>
param(
    [string]$Url = 'http://localhost:8080',
    [int]$Requetes = 200,
    [int]$PauseMs = 100
)

$ErrorActionPreference = 'Stop'

$courants = 'azerty', 'password', '123456', 'soleil', 'admin'
$familles = 'abcdefghijkmnopqrstuvwxyz', 'ABCDEFGHJKLMNPQRSTUVWXYZ', '23456789', '!?#%&*+-='

function New-MotDePasseAleatoire {
    # Longueur et familles de caracteres tirees au hasard -> niveaux varies
    $longueur = Get-Random -Minimum 4 -Maximum 17
    $alphabet = -join ($familles | Get-Random -Count (Get-Random -Minimum 1 -Maximum 5))
    -join (1..$longueur | ForEach-Object { $alphabet[(Get-Random -Maximum $alphabet.Length)] })
}

$resultats = @{}
for ($i = 1; $i -le $Requetes; $i++) {
    $tirage = Get-Random -Maximum 10
    $motDePasse = if ($tirage -lt 2) { $courants | Get-Random }   # 20 % : mots de passe courants
                  elseif ($tirage -lt 3) { '' }                    # 10 % : requete invalide (400)
                  else { New-MotDePasseAleatoire }                 # 70 % : aleatoires
    $corps = @{ password = $motDePasse } | ConvertTo-Json -Compress

    try {
        $reponse = Invoke-RestMethod -Uri "$Url/api/check" -Method Post -ContentType 'application/json' -Body $corps
        $cle = $reponse.level
    } catch {
        $cle = "HTTP $([int]$_.Exception.Response.StatusCode)"
    }
    $resultats[$cle] = 1 + [int]$resultats[$cle]

    if ($i % 50 -eq 0) { Write-Host "$i / $Requetes requetes envoyees" }
    Start-Sleep -Milliseconds $PauseMs
}

$resultats.GetEnumerator() | Sort-Object Name | Format-Table @{ n = 'Resultat'; e = { $_.Name } }, @{ n = 'Nombre'; e = { $_.Value } } -AutoSize
