# Scenario: Vehicle is moving in Drive gear
# App should: Hide Telemetry, Enable Audio Alerts, Show "SAFE DRIVING MODE"
Write-Host "Setting Vehicle to DRIVING state..." -ForegroundColor Cyan

# Set Gear to Drive (4)
adb shell cmd car_service set-property 289408000 0 4

# Set Speed to 15.0 m/s (~54 km/h)
adb shell cmd car_service set-property 291504647 0 15.0

Write-Host "Done. Check app for Safe Driving Mode." -ForegroundColor Green
