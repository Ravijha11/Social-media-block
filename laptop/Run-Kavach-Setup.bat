@echo off
:: Kavach laptop setup - Admin permission ke saath PowerShell script chalata hai
powershell -NoProfile -ExecutionPolicy Bypass -Command "Start-Process powershell -Verb RunAs -ArgumentList '-NoProfile -ExecutionPolicy Bypass -File \"%~dp0Kavach-Laptop-Setup.ps1\" -Days 200'"
