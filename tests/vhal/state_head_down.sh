#!/bin/bash
# Scenario: Force HEAD_DOWN state
echo "Injecting HEAD_DOWN mock event..."

adb shell am broadcast -a com.ramesh.fatiguepoc.MOCK_EVENT --es status "HEAD_DOWN"

echo "Check app for 'Head Drooping' warning."
