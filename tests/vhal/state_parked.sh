#!/bin/bash
# Scenario: Vehicle is stopped in Park gear
echo "Setting Vehicle to PARKED state..."

# Set Speed to 0.0 m/s
adb shell cmd car_service set-property 291504647 0 0.0

# Set Gear to Park (1)
adb shell cmd car_service set-property 289408000 0 1

echo "Done. Check app for Dashboard Grid."
