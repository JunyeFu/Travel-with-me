$keyName = 'AMAP_ANDROID_SDK_KEY'
$secureKey = Read-Host 'Paste the AMap Android SDK Key and press Enter' -AsSecureString
$buffer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secureKey)
try {
    $key = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($buffer).Trim()
    if (-not $key) {
        throw 'No key was entered.'
    }
    [Environment]::SetEnvironmentVariable($keyName, $key, 'User')
    [Environment]::SetEnvironmentVariable($keyName, $key, 'Process')
} finally {
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($buffer)
    $secureKey.Dispose()
    $key = $null
}
Write-Output "$keyName saved for the current Windows user."
