# All in One

Lightweight Android WebView launcher with category tiles, grouped offline tools, and an ephemeral private browsing session.

## Build
GitHub Actions runs on every push to `main` and can also be started manually from Actions. The debug APK is uploaded as the `All-in-One-APK` artifact.

## Privacy
The embedded browser starts in a single-session incognito-style mode: it does not persist browsing history or tabs, uses no-cache mode, and clears WebView cookies, cache, history and DOM storage when the app leaves the foreground or exits. Bookmarks are saved only when explicitly added. This is local-device cleanup, not anonymity: websites and network providers may still observe connections.

## Live TV
The Live TV category links to official broadcaster/public-service pages. Availability, free access, geographic restrictions and embedded playback depend on each provider. No unauthorized IPTV playlists or paid-channel bypasses are included.

## Notes
Some services block embedded WebViews or require their own sign-in/subscription. Use the provider's official app/site where required. Virtual Apps uses a third-party experimental container; Android-version and app compatibility must be validated on-device and is not equivalent to a complete second Android phone.
