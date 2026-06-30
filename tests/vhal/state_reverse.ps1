# Scenario: Vehicle is in Reverse
# App should: Hide Telemetry (distraction rules still apply)
Write-Host "Setting Vehicle to REVERSE state..." -ForegroundColor Magenta

# Set Gear to Reverse (2)
adb shell cmd car_service set-property 289408000 0 2

# Set Speed to 2.0 m/s
adb shell cmd car_service set-property 291504647 0 2.0

Write-Host "Done. App should treat this as 'Moving' for distraction rules." -ForegroundColor Green
