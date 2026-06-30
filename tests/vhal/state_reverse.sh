#!/bin/bash
# Scenario: Vehicle is in Reverse
echo "Setting Vehicle to REVERSE state..."

# Set Gear to Reverse (2)
adb shell cmd car_service set-property 289408000 0 2

# Set Speed to 2.0 m/s
adb shell cmd car_service set-property 291504647 0 2.0

echo "Done. App should treat this as 'Moving' for distraction rules."
