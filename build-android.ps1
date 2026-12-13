param([string]$Jdk=$env:JAVA_HOME,[string]$Tools="$PSScriptRoot\.build\android-15",[string]$AndroidJar="$PSScriptRoot\.build\android-35\android.jar")
$ErrorActionPreference="Stop"
Set-Location $PSScriptRoot
function Invoke-Checked($exe) {
    & $exe @args
    if ($LASTEXITCODE -ne 0) { throw "$exe failed" }
}
$dir=".build/apk-"+[guid]::NewGuid().ToString("N")
New-Item -ItemType Directory -Force "$dir/classes","$dir/gen",dist | Out-Null
Invoke-Checked "$Tools/aapt2.exe" compile --dir android/res -o "$dir/res.zip"
Invoke-Checked "$Tools/aapt2.exe" link -o "$dir/app.apk" --manifest android/AndroidManifest.xml -I $AndroidJar --java "$dir/gen" -A web "$dir/res.zip"
Invoke-Checked "$Jdk/bin/javac.exe" -encoding UTF-8 -source 8 -target 8 -bootclasspath "$Tools/core-lambda-stubs.jar;$AndroidJar" -d "$dir/classes" android/Main.java android/Widget.java android/WidgetAction.java android/WidgetRows.java android/Store.java android/WidgetSync.java android/QuickAdd.java "$dir/gen/io/striumve/leetodo/R.java"
Invoke-Checked "$Jdk/bin/jar.exe" cf "$dir/app.jar" -C "$dir/classes" .
Invoke-Checked "$Jdk/bin/java.exe" -cp "$Tools/lib/d8.jar" com.android.tools.r8.D8 --min-api 26 --lib $AndroidJar --output $dir "$dir/app.jar"
Invoke-Checked "$Jdk/bin/jar.exe" uf "$dir/app.apk" -C $dir classes.dex
Invoke-Checked "$Tools/zipalign.exe" -f 4 "$dir/app.apk" "$dir/aligned.apk"
$key=".build/LeeToDo.jks"
if(!(Test-Path $key)){
    $env:LEE_KEY_PASS=[guid]::NewGuid().ToString("N")+[guid]::NewGuid().ToString("N")
    Set-Content .build/signing.secret $env:LEE_KEY_PASS -Encoding ascii
    Invoke-Checked "$Jdk/bin/keytool.exe" -genkeypair -keystore $key "-storepass:env" LEE_KEY_PASS "-keypass:env" LEE_KEY_PASS -alias leetodo -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=LeeToDo"
}
$env:LEE_KEY_PASS=Get-Content .build/signing.secret
Invoke-Checked "$Jdk/bin/java.exe" -jar "$Tools/lib/apksigner.jar" sign --ks $key --ks-pass env:LEE_KEY_PASS --out dist/LeeToDo.apk "$dir/aligned.apk"
Remove-Item Env:LEE_KEY_PASS
Invoke-Checked "$Jdk/bin/java.exe" -jar "$Tools/lib/apksigner.jar" verify --verbose dist/LeeToDo.apk
