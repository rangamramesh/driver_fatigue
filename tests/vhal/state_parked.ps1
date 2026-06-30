# Scenario: Vehicle is stopped in Park gear
# App should: Show Dashboard Grid (Telemetry), Allow Calibration, Disable Audio Alerts
Write-Host "Setting Vehicle to PARKED state..." -ForegroundColor Yellow

# Set Speed to 0.0 m/s
adb shell cmd car_service set-property 291504647 0 0.0

# Set Gear to Park (1)
adb shell cmd car_service set-property 289408000 0 1

Write-Host "Done. Check app for Dashboard Grid." -ForegroundColor Green
