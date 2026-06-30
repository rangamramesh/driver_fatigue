#!/bin/bash
# Check current VHAL state
echo "Current VHAL State:"

speed=$(adb shell cmd car_service get-property 291504647 0)
gear=$(adb shell cmd car_service get-property 289408000 0)

echo "Speed: $speed"
echo "Gear: $gear (1=Park, 2=Rev, 4=Drive, 8=Neu)"
