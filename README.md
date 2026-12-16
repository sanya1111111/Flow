# Flow — Privacy-First Android Video & Music Client

Flow is a Jetpack Compose Material 3 Android application featuring a local on-device recommendation engine (**FlowNeuro**), video & music playback via **Media3/ExoPlayer**, community integrations (**SponsorBlock**, **DeArrow**, **Return YouTube Dislike**, **LRCLIB**), and private offline library persistence via **Room** and **DataStore**.

## Key Features

- **Home Feed & FlowNeuro Engine**: Local multi-axis Vector Space Model (`UserBrain`) with time-of-day buckets, topic filtering, continue-watching shelf, and transparent taste diagnostics (`Your Taste` & `Recap`).
- **Search & Discovery**: Tabbed search across Videos, Shorts, Channels, Playlists, and Music with Room-backed search history and instant playback.
- **Shorts & Music Hub**: Vertical Shorts pager with swipe navigation, Quick Picks, Rediscover Mixes, Artists shelf, synced/plain LRCLIB lyrics viewer, and a 5-band Android Equalizer with 13 built-in presets.
- **Media3 Video & Audio Player**: Persistent mini-player bar across navigation, SponsorBlock auto-skipper, DeArrow clean titles, RYD vote display, playback speed selector, comments, related videos, and timestamped local video notes.
- **Private Subscriptions & Library**: Local RSS feed updates for subscribed channels, NewPipe JSON subscription import, Watch Later, custom playlists, history, liked items, and offline media tracking.
- **Material 3 Expressive Theming**: 11 selectable themes (OLED Dark, Dynamic, Tokyo Night, Nord, Catppuccin, Dracula, etc.) with `Outfit` and `Plus Jakarta Sans` typography.

## Project Structure

- `app/src/main/kotlin/io/github/aedev/flow/data/` — Models, Room database, DataStore preferences, `FlowNeuroEngine`, `EqEngine`, and network clients (`YouTubeClient`, `YouTubeRssClient`, `SponsorBlockClient`, `DeArrowClient`, `ReturnYouTubeDislikeClient`, `LrcLibClient`).
- `app/src/main/kotlin/io/github/aedev/flow/player/` — `FlowPlaybackService` (`MediaSessionService`) and `FlowPlayerManager`.
- `app/src/main/kotlin/io/github/aedev/flow/ui/` — Theme, `FlowViewModel`, shared components, and Compose screens (`Home`, `Search`, `Shorts`, `Music`, `VideoPlayer`, `MusicPlayer`, `Subscriptions`, `Channel`, `Library`, `YourTaste`, `Recap`, `Settings`).
