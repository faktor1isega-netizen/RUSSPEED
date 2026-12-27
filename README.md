# RUSSPEED

Android app for checking YouTube/Discord connectivity and routing only those two Android apps through a user-supplied WireGuard tunnel.

## Version 0.2.0
- Dark Russian-language interface.
- HTTPS reachability and response-time checks for YouTube and Discord.
- WireGuard tunnel backend (official embeddable Android tunnel library).
- Import a WireGuard client profile (.conf).
- Adds Android `IncludedApplications` for:
  - `com.google.android.youtube`
  - `com.discord`
- Other Android apps are excluded from this VPN tunnel.
- Imported profile is stored in the app's private internal storage.
- APK is built and published by GitHub Actions.

## Server requirement
RUSSPEED does not include a VPN server, paid subscription, or free traffic. To connect, the user must import a valid WireGuard client profile from a VPN server they are authorized to use. The profile must include a default route (`0.0.0.0/0` or `::/0`). Performance and service availability depend on that server and the user's network; the app cannot promise lower latency or bypass every network restriction.

## Privacy and safety
- The WireGuard profile is kept in app-private storage and is not committed to this repository.
- Do not share the .conf profile: it contains private cryptographic key material.
- Only YouTube and Discord are selected for the tunnel; Android's VPN permission dialog is shown before connection.

## Build
GitHub Actions runs on pushes to `main` and publishes the debug APK as a GitHub Release asset.
