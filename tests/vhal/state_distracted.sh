#!/bin/bash
# Scenario: Force DISTRACTED state
echo "Injecting DISTRACTED mock event..."

adb shell am broadcast -a com.ramesh.fatiguepoc.MOCK_EVENT --es status "DISTRACTED"

echo "Check app for 'Eyes on the Road' warning."
