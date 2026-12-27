# RUSSPEED

Android network diagnostics app for checking HTTPS reachability and response time for YouTube and Discord.

## Current MVP (0.1.0)
- Dark Android interface.
- Separate HTTPS reachability and response-time checks for YouTube and Discord.
- Automatic debug APK build using GitHub Actions.

## Important
This initial version is a diagnostics app. It does not create a VPN tunnel, change routing, or guarantee that YouTube/Discord will become faster. Actual traffic routing requires a trusted VPN endpoint and a properly implemented Android VPN tunnel. Do not enter credentials or install configuration files from unknown providers.

## Build
GitHub Actions runs on every push to main and uploads app-debug.apk as the RUSSPEED-debug artifact.
