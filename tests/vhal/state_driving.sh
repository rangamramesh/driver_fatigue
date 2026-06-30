#!/bin/bash
# Scenario: Vehicle is moving in Drive gear
echo "Setting Vehicle to DRIVING state..."

# Set Gear to Drive (4)
adb shell cmd car_service set-property 289408000 0 4

# Set Speed to 15.0 m/s (~54 km/h)
adb shell cmd car_service set-property 291504647 0 15.0

echo "Done. Check app for Safe Driving Mode."
