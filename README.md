# Armory Download Manager

Android 10 or newer.

## What is inside
- **Downloads:** up to 32 connections per file, pause and resume, queue, speed limit, Wi-Fi only.
- **Browser:** uses Android System WebView (the Chromium engine), with ad and tracker blocking
  and a "Media" button for direct video and audio links.
- **Live:** watch HLS (.m3u8) streams and record unprotected ones.
- **Accent color:** eight choices in Settings.
- **VPN:** WireGuard. Import a `.conf` file from your VPN provider or your own server.

## Get the APK from GitHub
1. Create a new repository on github.com (tick "Add a README file").
2. **Add file > Upload files**, choose `ArmoryDownloadManager.zip`, then **Commit changes**.
3. **Add file > Create new file**. Name it exactly `.github/workflows/build-apk.yml`,
   paste the contents of `build-apk.yml`, then **Commit changes**.
4. Open the **Actions** tab and wait for "Build APK" to finish with a green tick.
5. Open **Releases** on the repository page and download `ArmoryDownloadManager.apk`.
6. Open the file on your phone and allow installing from your browser when Android asks.

If the build fails, open the failed run, tap the red step and copy the error text.

## Limits
- Download speed is capped by your connection and by the server. Extra connections help only
  when the server supports partial requests.
- Encrypted or DRM protected streams, DASH streams, HLS with separate audio or byte ranges
  cannot be recorded.
- The ad blocker works by domain. It cannot remove ads served from the same domain as the
  video, such as YouTube's.
- No VPN server is included, and there is no kill switch.
- Wi-Fi and mobile data are not combined.
- This is a debug build for your own devices. Each GitHub build is signed with a new key, so
  uninstall the old version before installing a newer one (files in Download/Armory stay).
- Never upload a VPN `.conf` file to GitHub.

## Third party
- WireGuard tunnel library (`com.wireguard.android:tunnel`), Apache License 2.0.
  WireGuard is a registered trademark of Jason A. Donenfeld.
- Optional block list downloaded in the app: StevenBlack/hosts (MIT).
