#!/bin/bash
# Scenario: Reset to real camera data
echo "Resetting Mock Mode to NORMAL..."

adb shell am broadcast -a com.ramesh.fatiguepoc.MOCK_EVENT --es status "NORMAL"

echo "App is now using real Camera data again."
