param(
    [ValidateSet('all','neoforge','fabric','forge')] [string]$Loader='all',
    [string]$Minecraft='',
    [switch]$VerifyOnly,
    [string]$ForgeMirror=$env:FORGE_MAVEN
)
$ErrorActionPreference='Stop'
$targets=[ordered]@{
    neoforge=@('1.21.1','1.21.4','1.21.5','1.21.8','1.21.11')
    fabric=@('1.20.1','1.21.1','1.21.11','26.3')
    forge=@('1.20.1','1.19.2','1.16.5')
}
function Find-ChatJdk([int]$level) {
    $path=[Environment]::GetEnvironmentVariable("JAVA_HOME_$level")
    if (!$path) {
        $base=if ($level -eq 21) {'.local-ml/jdk'} else {".local-ml/java$level"}
        $path=(Get-ChildItem $base -Directory -ErrorAction SilentlyContinue | Where-Object {Test-Path "$_/bin/javac.exe"} | Select-Object -First 1).FullName
    }
    if (!$path -or !(Test-Path "$path/bin/javac.exe")) { throw "Set JAVA_HOME_$level to a JDK $level installation" }
    return $path
}
function Invoke-ChatGradle([int]$jdk,[string[]]$tasks) {
    $env:JAVA_HOME=Find-ChatJdk $jdk
    if ($jdk -eq 25) { & .\gradlew.bat --max-workers=2 @tasks }
    elseif (Test-Path '.local-ml/gradle-8.14/bin/gradle.bat') {
        & .\.local-ml\gradle-8.14\bin\gradle.bat --max-workers=2 @tasks
    } else {
        $wrapper='.gradle/matrix-8'
        New-Item $wrapper -ItemType Directory -Force | Out-Null
        Copy-Item gradle/wrapper/gradle-wrapper.jar $wrapper -Force
        (Get-Content gradle/wrapper/gradle-wrapper.properties).Replace('gradle-9.7.1-bin','gradle-8.14-bin') |
            Set-Content "$wrapper/gradle-wrapper.properties" -Encoding ASCII
        & "$env:JAVA_HOME/bin/java.exe" -jar "$wrapper/gradle-wrapper.jar" --max-workers=2 @tasks
    }
    if ($LASTEXITCODE) { throw "Gradle failed ($tasks)" }
}
function Test-ChatJar([string]$path,[string]$kind,[string]$mc) {
    $zip=[IO.Compression.ZipFile]::OpenRead((Resolve-Path $path).Path)
    try {
        $metadata=@{fabric='fabric.mod.json';forge='META-INF/mods.toml';neoforge='META-INF/neoforge.mods.toml'}
        $required=@($metadata[$kind],'ai/onnxruntime/OrtEnvironment.class','dev/chatranslate/LocalTranslation.class')
        foreach ($lang in 'ru_ru','en_us','de_de','es_es','pt_br','zh_cn') { $required+="assets/chatranslate/lang/$lang.json" }
        if ($mc -ne '1.16.5') {
            $required+=@('chatranslate.mixins.json','dev/chatranslate/TranslationPreview.class','dev/chatranslate/RelayNetwork.class')
            if ($kind -eq 'forge') { $required+='chatranslate.refmap.json' }
            foreach ($dll in 'llama','libomp','ggml-base','ggml','ggml-cpu-x64','ggml-vulkan') { $required+="chatranslate-vulkan/$dll.dll" }
        } else { $required+='dev/chatranslate/LegacyClient.class' }
        foreach ($item in $required) { if (!$zip.GetEntry($item)) { throw "$path missing $item" } }
        if ($zip.Entries.FullName -match '\.exe$|/(NativeSmoke|GameProbe)(\$.*)?\.class$') { throw "Unexpected files in $path" }
        $reader=[IO.StreamReader]::new($zip.GetEntry($metadata[$kind]).Open())
        try { $data=$reader.ReadToEnd() } finally { $reader.Dispose() }
        if (!$data.Contains($mc) -or $data.Contains('$'+'{')) { throw "Incorrect metadata in $path" }
        $major=if ($mc -eq '1.16.5') {52} elseif ($mc -eq '26.3') {69} elseif ($mc.StartsWith('1.21.')) {65} else {61}
        foreach ($entry in $zip.Entries) {
            if ($entry.FullName -notlike 'dev/chatranslate/*.class') { continue }
            $stream=$entry.Open()
            try {
                $header=New-Object byte[] 8
                for ($i=0;$i -lt 8;$i++) { $header[$i]=$stream.ReadByte() }
                if ($header[7] -ne $major) { throw "Wrong class version in $path $entry" }
            } finally { $stream.Dispose() }
        }
    } finally { $zip.Dispose() }
}
$previousJava=$env:JAVA_HOME
$previousCi=$env:CI
Push-Location $PSScriptRoot
try {
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $env:CI='true'
    $count=0
    if (!$VerifyOnly) { Invoke-ChatGradle 21 @('prepareRuntimes') }
    foreach ($kind in $targets.Keys) {
        if ($Loader -ne 'all' -and $Loader -ne $kind) {continue}
        foreach ($mc in $targets[$kind]) {
            if ($Minecraft -and $Minecraft -ne $mc) {continue}
            if (!$VerifyOnly) {
                switch ($kind) {
                    neoforge { Invoke-ChatGradle 21 @('-PreleaseBuild',"-Pmc=$mc",'build') }
                    fabric { Invoke-ChatGradle 25 @('-p','platforms/fabric',"-Pmc=$mc",'build') }
                    forge {
                        $project=if ($mc -eq '1.16.5') {'platforms/forge116'} else {'platforms/forge'}
                        $tool=if ($mc -eq '1.16.5') {Find-ChatJdk 8} else {Find-ChatJdk 21}
                        $tasks=@('-p',$project,"-Pmc=$mc","-Porg.gradle.java.installations.paths=$tool",'build')
                        if ($ForgeMirror) { $tasks+="-PforgeMirror=$ForgeMirror" }
                        Invoke-ChatGradle 17 $tasks
                    }
                }
            }
            $suffix=if ($kind -eq 'neoforge') {''} else {"-$kind"}
            $jar="build/libs/chatranslate-1.8.1$suffix-mc$mc.jar"
            Test-ChatJar $jar $kind $mc
            New-Item build/multiloader -ItemType Directory -Force | Out-Null
            $dest="build/multiloader/chatranslate-1.8.1-$kind-mc$mc.jar"
            Copy-Item -LiteralPath $jar -Destination $dest -Force
            Write-Host "Verified $dest"
            $count++
        }
    }
    if (!$count) { throw "Unsupported target $Loader $Minecraft" }
    Write-Host "$count verified packages"
} finally {
    $env:JAVA_HOME=$previousJava
    $env:CI=$previousCi
    Pop-Location
}
