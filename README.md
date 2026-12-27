# RUSSPEED

Android app for checking YouTube/Discord connectivity and routing only those two Android apps through a WireGuard tunnel.

## Android app
- Russian dark interface.
- HTTPS reachability and response-time checks for YouTube and Discord.
- WireGuard tunnel backend.
- Import a WireGuard client profile (.conf).
- Android per-app routing selects `com.google.android.youtube` and `com.discord`.
- Other Android apps are excluded from this VPN tunnel.
- Profile is stored in app-private storage.
- APK is built and published by GitHub Actions.

## Own server (Ubuntu VPS)
A starter installer is available at `server/setup-russpeed.sh`. It installs WireGuard on a fresh Ubuntu VPS, creates server/client keys, configures IPv4 forwarding/NAT, starts the service, and writes the client profile to `/root/russpeed-client.conf`.

Run it only on a fresh VPS you administer:
```bash
sudo bash setup-russpeed.sh
```
Download the generated client profile over a secure SSH connection and import it into RUSSPEED. Do not upload the profile or its private key to GitHub, chats, or public storage. Allow inbound UDP 51820 both in the VPS provider firewall and on the server if applicable.

The installer does not purchase or provision a VPS. You must have a server with a public IPv4 address and permission to administer it. A nearby server with a good route to the relevant services may reduce latency, but no speed or availability is guaranteed. Choose a provider and location that comply with local law and its terms.

## Limitations
- The starter server setup configures IPv4. IPv6 routing is not configured in this first server script.
- This is a single-client starter configuration, not a production multi-user VPN service.
- A VPN cannot guarantee access to a service blocked by the destination, network, or provider.
- Performance depends on VPS location, CPU/network capacity, peering, and the user's access network.

## Privacy and safety
- Never share your WireGuard `.conf` file: it contains private cryptographic key material.
- Keep server private keys only on the server.
- Do not commit generated keys, profiles, or credentials to this repository.

## Build
GitHub Actions runs on pushes to `main` and publishes the debug APK as a GitHub Release asset.
