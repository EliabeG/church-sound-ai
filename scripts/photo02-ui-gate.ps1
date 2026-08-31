param(
    [string]$Adb = "adb",
    [Parameter(Mandatory = $true)]
    [string]$Device
)

$ErrorActionPreference = "Stop"

function Invoke-Adb([string[]]$Arguments) {
    $result = & $Adb -s $Device @Arguments 2>&1
    if ($LASTEXITCODE -ne 0) { throw "ADB failed: $($Arguments -join ' ')`n$result" }
    return ($result -join "`n")
}

function Get-Hierarchy {
    $raw = Invoke-Adb @("exec-out", "uiautomator", "dump", "/dev/tty")
    $start = $raw.IndexOf("<?xml")
    $end = $raw.LastIndexOf("</hierarchy>")
    if ($start -lt 0 -or $end -lt $start) { throw "Accessibility hierarchy was not produced." }
    return [xml]$raw.Substring($start, $end + 12 - $start)
}

function Find-Node([xml]$Hierarchy, [string]$Query, [bool]$Exact = $false) {
    $fallback = $null
    foreach ($node in $Hierarchy.SelectNodes("//node")) {
        $description = [string]$node.'content-desc'
        $text = [string]$node.text
        $matches = if ($Exact) {
            $description.Equals($Query, [System.StringComparison]::OrdinalIgnoreCase) -or
                $text.Equals($Query, [System.StringComparison]::OrdinalIgnoreCase)
        } else {
            $description.IndexOf($Query, [System.StringComparison]::OrdinalIgnoreCase) -ge 0 -or
                $text.IndexOf($Query, [System.StringComparison]::OrdinalIgnoreCase) -ge 0
        }
        if ($matches) {
            if ($null -eq $fallback) { $fallback = $node }
            $candidate = $node
            while ($null -ne $candidate -and [string]$candidate.clickable -ne "true") {
                $candidate = $candidate.ParentNode
            }
            if ($null -ne $candidate) { return $node }
        }
    }
    return $fallback
}

function Find-ClickableMatch([xml]$Hierarchy, [string]$Query, [bool]$Exact = $false) {
    foreach ($node in $Hierarchy.SelectNodes("//node")) {
        $description = [string]$node.'content-desc'
        $text = [string]$node.text
        $isMatch = if ($Exact) {
            $description.Equals($Query, [System.StringComparison]::OrdinalIgnoreCase) -or
                $text.Equals($Query, [System.StringComparison]::OrdinalIgnoreCase)
        } else {
            $description.IndexOf($Query, [System.StringComparison]::OrdinalIgnoreCase) -ge 0 -or
                $text.IndexOf($Query, [System.StringComparison]::OrdinalIgnoreCase) -ge 0
        }
        if (-not $isMatch) { continue }
        $candidate = $node
        while ($null -ne $candidate -and [string]$candidate.clickable -ne "true") {
            $candidate = $candidate.ParentNode
        }
        if ($null -ne $candidate) { return $node }
    }
    return $null
}

function Wait-Node([string]$Query, [bool]$Exact = $false, [int]$TimeoutSeconds = 12) {
    $deadline = [DateTime]::UtcNow.AddSeconds($TimeoutSeconds)
    do {
        $node = Find-Node (Get-Hierarchy) $Query $Exact
        if ($null -ne $node) { return $node }
        Start-Sleep -Milliseconds 250
    } while ([DateTime]::UtcNow -lt $deadline)
    throw "Timed out waiting for accessibility node: $Query"
}

function Get-ClickableNode($Node) {
    $candidate = $Node
    while ($null -ne $candidate -and [string]$candidate.clickable -ne "true") {
        $candidate = $candidate.ParentNode
    }
    if ($null -eq $candidate) { throw "Matched node has no clickable ancestor." }
    return $candidate
}

function Tap-Node([string]$Query, [bool]$Exact = $false) {
    $node = Get-ClickableNode (Wait-Node $Query $Exact)
    $bounds = [string]$node.bounds
    if ($bounds -notmatch '^\[(\d+),(\d+)\]\[(\d+),(\d+)\]$') { throw "Invalid bounds for ${Query}: $bounds" }
    $x = [int](([int]$matches[1] + [int]$matches[3]) / 2)
    $y = [int](([int]$matches[2] + [int]$matches[4]) / 2)
    Invoke-Adb @("shell", "input", "tap", "$x", "$y") | Out-Null
    Start-Sleep -Milliseconds 600
}

function Swipe-Up {
    $displayState = Invoke-Adb @("shell", "dumpsys", "window", "displays")
    if ($displayState -notmatch 'cur=(\d+)x(\d+)') { throw "Could not determine current device size." }
    $screenWidth = [int]$matches[1]
    $screenHeight = [int]$matches[2]
    $x = [int]($screenWidth / 2)
    # Stay inside the app content; the persistent bottom navigation consumes the lowest band.
    $startY = [int]($screenHeight * 0.70)
    $endY = [int]($screenHeight * 0.32)
    Invoke-Adb @("shell", "input", "swipe", "$x", "$startY", "$x", "$endY", "300") | Out-Null
    Start-Sleep -Milliseconds 300
}

function Swipe-Until([string]$Query, [bool]$Exact = $false, [int]$Maximum = 10) {
    for ($index = 0; $index -le $Maximum; $index++) {
        $node = Find-ClickableMatch (Get-Hierarchy) $Query $Exact
        if ($null -ne $node) { return $node }
        Swipe-Up
    }
    throw "Could not scroll to: $Query"
}

function Start-Fresh {
    Invoke-Adb @("shell", "am", "start", "-W", "-n", "com.churchsoundai.app/.MainActivity", "-f", "0x10008000") | Out-Null
    Wait-Node "Church Sound AI" | Out-Null
}

Write-Output "PHOTO02 HOST UI GATE"

# Invalid add: real external touch, assertive summary, and field error.
Start-Fresh
Swipe-Until "Adicionar equipamento" $true | Out-Null
Tap-Node "Adicionar equipamento" $true
Wait-Node "Escolher imagem" | Out-Null
Swipe-Until "Adicionar Equipamento" $true | Out-Null
Tap-Node "Adicionar Equipamento" $true
Wait-Node "Revise os campos destacados antes de salvar." $true | Out-Null
Wait-Node "Informe um nome com caracteres visíveis." $true | Out-Null
Write-Output "PASS invalid-add-validation"

# Reference detail and full edit form.
Start-Fresh
Tap-Node "Abrir detalhes de PA Principal"
Wait-Node "Oneal OPB-1660 (Ativa + Passiva)" $true | Out-Null
Wait-Node 'Tipo: Caixa Ativa + Passiva 12"' $true | Out-Null
Wait-Node "Resposta de Frequência: 60 Hz – 18 kHz" $true | Out-Null
Swipe-Until "Editar dados de PA Principal" | Out-Null
Tap-Node "Editar dados de PA Principal"
Wait-Node "Escolher imagem" $true | Out-Null
Wait-Node "Categoria: PA principal" | Out-Null
Swipe-Until "Salvar Alterações" $true | Out-Null
Write-Output "PASS detail-edit-reference"

# Destructive category change must be confirmed and cancel must preserve PA.
Start-Fresh
Tap-Node "Abrir detalhes de PA Principal"
Swipe-Until "Editar dados de PA Principal" | Out-Null
Tap-Node "Editar dados de PA Principal"
Wait-Node "Categoria: PA principal" | Out-Null
Tap-Node "Categoria: PA principal"
Tap-Node "Mesa de som" $true
Wait-Node "Alterar categoria?" $true | Out-Null
Wait-Node "Resposta de frequência" | Out-Null
Tap-Node "Manter categoria" $true
Wait-Node "Categoria: PA principal" | Out-Null
Write-Output "PASS category-change-confirmation"
Write-Output "OK PHOTO02 HOST UI GATE (3 flows)"
