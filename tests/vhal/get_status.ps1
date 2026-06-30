# Check current VHAL state
Write-Host "Current VHAL State:" -ForegroundColor Cyan

$speed = adb shell cmd car_service get-property 291504647 0
$gear = adb shell cmd car_service get-property 289408000 0

Write-Host "Speed: $speed"
Write-Host "Gear: $gear (1=Park, 2=Rev, 4=Drive, 8=Neu)"
