#!/bin/bash
# Scenario: Force CRITICAL Fatigue state
echo "Injecting CRITICAL FATIGUE mock event..."

adb shell am broadcast -a com.ramesh.fatiguepoc.MOCK_EVENT --es status "CRITICAL"

echo "Check app for Emergency Alert and Notification."
