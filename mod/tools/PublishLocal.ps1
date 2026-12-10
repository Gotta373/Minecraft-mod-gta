param([Parameter(Mandatory=$true)][string]$PreviousVersion)
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$root=(Get-Item -LiteralPath (Join-Path $PSScriptRoot '..')).FullName
$version=((Select-String -LiteralPath "$root\gradle.properties" -Pattern '^mod_version=(.+)$').Matches.Groups[1].Value).Trim()
if (!$version -or $version -eq $PreviousVersion) {throw 'Invalid release versions'}
$name="maniaccity-$version.jar"
$jar="$root\build\libs\$name"
$zipName="ManiacCity-$version-source.zip"
$zip=Join-Path $env:LOCALAPPDATA "Temp\opencode\$zipName"
$desk=[Environment]::GetFolderPath('Desktop')
$mods=Join-Path $env:APPDATA '.minecraft\mods'
function Digest($path) { (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash }
function ContentHash($entry) {
    if (!$entry) {throw 'Missing archive entry'}
    $s=$entry.Open()
    $hash=[Security.Cryptography.SHA256]::Create()
    try { [BitConverter]::ToString($hash.ComputeHash($s)).Replace('-','') } finally {$hash.Dispose();$s.Dispose()}
}
$a=[IO.Compression.ZipFile]::OpenRead($jar)
try {
    $r=[IO.StreamReader]::new($a.GetEntry('META-INF/mods.toml').Open())
    try {$meta=$r.ReadToEnd()} finally {$r.Dispose()}
    if ($meta -notmatch ('(?m)^version="'+[regex]::Escape($version)+'"') -or $meta -notmatch '(?m)^modId="maniaccity"') {throw 'Wrong mod metadata'}
    foreach($class in 'mechanic/HighwayMechanic','world/RoadsideStation','world/RoadGrade','world/Roundabouts','block/FuelPumpBlock','transit/BusEntity','transit/BusHull','transit/LocalCommute','transit/TransitErrands','transit/TransitService','transit/TransitStops','transit/TicketDesk','client/BusRenderer','world/CityDrainage','world/MarketHall','market/MarketTrader','market/CashMachine','market/AtmBlock','client/AtmScreen','client/MarketTraderRenderer','item/BanknoteItem','item/FuelCanItem') {
        if (!$a.GetEntry("com/maniaccity/$class.class")) {throw "Missing $class"}
    }
    $resources=@('assets/maniaccity/lang/ru_ru.json','assets/maniaccity/lang/en_us.json','data/maniaccity/worldgen/structure_set/cities.json','data/maniaccity/tags/worldgen/biome/has_city.json',
        'assets/maniaccity/blockstates/bus_stop.json','assets/maniaccity/blockstates/ticket_desk.json','assets/maniaccity/models/item/coach_ticket.json','assets/maniaccity/textures/item/coach_ticket.png')
    foreach($id in 'old_90s_rusty_bus','modern_city_bus','luxury_electric_bus') {
        $resources+="assets/maniaccity/models/bbcar/$id.json","assets/maniaccity/textures/entity/car/bb_$id.png","data/maniaccity/transit/$id.json"
    }
    $resources+='data/maniaccity/recipes/fuel_can.json','assets/maniaccity/blockstates/atm.json','assets/maniaccity/models/block/atm.json','assets/maniaccity/models/item/atm.json','assets/maniaccity/textures/block/atm_front.png','assets/maniaccity/textures/block/atm_side.png','assets/maniaccity/models/item/fuel_can.json','assets/maniaccity/textures/item/fuel_can.png'
    foreach($id in 'note_10c','note_50c','note_1','banknote','note_10','note_20') {
        foreach($suffix in '','_b') {
            $resources+="assets/maniaccity/models/item/$id$suffix.json","assets/maniaccity/textures/item/$id$suffix.png"
        }
    }
    foreach($path in $resources) {
        if ((ContentHash $a.GetEntry($path)) -ne (Digest "$root/src/main/resources/$path")) {throw "Changed resource: $path"}
    }
    foreach($e in $a.Entries) {
        if ($e.FullName -match '(?:Tests|TestVisitor|CityTickBench|CockpitCheck|YardCheck|TransitRideCheck|StreetCheck)(?:\$[^/]*)?\.class$|/structures/plot\.nbt$|/gametest/|/benchmark/|/check/') {throw "Test fixture in release: $e"}
    }
} finally {$a.Dispose()}
$parts='gradle','gradlew','gradlew.bat','gradle.properties','settings.gradle','build.gradle','README.md','src','tools'
$folder=Split-Path -Leaf $root
$paths=$parts | ForEach-Object {"$folder/$_"}
& tar.exe -a -cf $zip -C (Split-Path $root) @paths
if ($LASTEXITCODE) {throw 'Source archive failed'}
$archive=[IO.Compression.ZipFile]::OpenRead($zip)
try {
    foreach($part in $parts) {
        Get-ChildItem -LiteralPath (Join-Path $root $part) -File -Recurse | ForEach-Object {
            $path="$folder/"+$_.FullName.Substring($root.Length+1).Replace('\','/')
            if ((ContentHash $archive.GetEntry($path)) -ne (Digest $_.FullName)) {throw "Source archive mismatch: $path"}
        }
    }
} finally {$archive.Dispose()}
$oldName="maniaccity-$PreviousVersion.jar"
$old=Join-Path $mods $oldName
$dst=Join-Path $mods $name
$active=@(Get-ChildItem -LiteralPath $mods -File -Filter 'maniaccity*.jar')
$ready=$active.Count -eq 1 -and $active[0].FullName -eq $dst -and (Digest $dst) -eq (Digest $jar)
if (!$ready -and ($active.Count -ne 1 -or $active[0].FullName -ne $old)) {throw 'Active installation has changed'}
foreach($file in $jar,$zip) {
    $to=Join-Path $desk (Split-Path -Leaf $file)
    Copy-Item -LiteralPath $file -Destination $to -Force
    if ((Digest $file) -ne (Digest $to)) {throw "Copy mismatch: $to"}
}
if (!$ready) {
    $backup=Join-Path $desk $oldName
    if (!(Test-Path -LiteralPath $backup)) {[IO.File]::Copy($old,$backup)}
    if ((Digest $old) -ne (Digest $backup)) {throw 'Previous JAR differs from its backup'}
    $staged=Join-Path $mods ([guid]::NewGuid().ToString('N')+'.tmp')
    $rollback=Join-Path $mods ([guid]::NewGuid().ToString('N')+'.tmp')
    try {
        [IO.File]::Copy($jar,$staged)
        if ((Digest $jar) -ne (Digest $staged)) {throw 'Staged copy differs'}
        [IO.File]::Move($old,$rollback)
        try {
            [IO.File]::Move($staged,$dst)
            if ((Digest $jar) -ne (Digest $dst)) {throw 'Installed copy differs'}
        } catch {
            if (Test-Path -LiteralPath $dst) {[IO.File]::Delete($dst)}
            [IO.File]::Move($rollback,$old)
            throw
        }
        [IO.File]::Delete($rollback)
    } finally {if (Test-Path -LiteralPath $staged) {[IO.File]::Delete($staged)}}
}
Write-Output "Installed $dst ($(Digest $dst))"
Write-Output "Desktop: $name, $zipName"
