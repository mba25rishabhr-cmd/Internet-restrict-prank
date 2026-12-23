# Local App Firewall — Android MVP

An offline-first Android prototype for blocking selected apps by routing only those
packages into a local `VpnService` tunnel and dropping their packets. No VPN server
or remote endpoint is used.

## Build
Open this project in Android Studio (Giraffe or newer), let Gradle sync, then build
the `app` debug variant. Alternatively, push the project to GitHub; the included
GitHub Actions workflow builds a debug APK on each push.

## Important prototype limitations
- This is an MVP, not a hardened firewall. Android's VPN consent dialog is required.
- The VPN is not tamper-resistant. The user can stop it or change settings.
- The prototype blocks IPv4 and IPv6 packets from selected apps by dropping packets
  read from the TUN interface. It does not inspect domains, ports, or packet contents.
- Android may restrict visibility of installed apps. The manifest requests
  `QUERY_ALL_PACKAGES` for the app-picker use case; distribution through Google Play
  requires policy review and a permitted core use case.
- The `INTERNET` permission is required for VPN networking APIs / tunnel operation.
  The app does not define any remote server, HTTP client, analytics, ads, or telemetry.
  Permission presence is not proof of an outbound connection.
- Test on a secondary device first. VPN conflicts with other VPN apps.

## Architecture
The UI stores selected package names locally. When enabled, `FirewallVpnService`
builds a per-app VPN using `addAllowedApplication()` for selected packages only.
Packets from those selected packages enter the TUN interface and are discarded.
Unselected packages are excluded from this VPN and retain their normal network path.

This design uses Android's per-app VPN routing rather than trying to infer app identity
from TCP/UDP ports (which are shared by many apps).
