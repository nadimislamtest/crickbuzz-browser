# All in One

Lightweight Android WebView launcher with category tiles and a private browsing session.

## Build
GitHub Actions runs on every push to `main` and can also be started manually from Actions. The debug APK is uploaded as the `All-in-One-APK` artifact.

## Privacy
The embedded browser is configured not to save form data, uses no-cache mode, and clears WebView cookies, cache, history and DOM storage when the app leaves the foreground or exits. This is local-device cleanup, not anonymity: websites and network providers may still observe connections. Downloads are not implemented.

## Live TV
The Live TV category links to official broadcaster/public-service pages. Availability, free access, geographic restrictions and embedded playback depend on each provider. No unauthorized IPTV playlists or paid-channel bypasses are included.

## Notes
Some services block embedded WebViews or require their own sign-in/subscription. Use the provider's official app/site where required.
