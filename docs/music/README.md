# Study music playlist

The Music tab reads its track list from `playlist.json` in this folder. The app streams each track from its `audioUrl`. No audio files are stored in this repository or downloaded to the phone.

The app loads the file from:
`https://raw.githubusercontent.com/trilokmehta/ShelfScout/dev/docs/music/playlist.json`

Changes are live once merged to `dev`.

## Licence rules

Only add tracks that you are allowed to stream and share with credit:

- CC0 (public domain dedication)
- Public domain
- CC BY (attribution required)

Do not add tracks under NC (non-commercial), ND (no derivatives) or SA (share-alike) licences, or with unclear or "all rights reserved" terms. Do not add tracks from streaming services, and do not add anything you cannot verify.

For every track, record the licence exactly as the source states it, and link to the page where the track is published.

## Entry format

```json
{
  "title": "Track title",
  "artist": "Artist name",
  "album": "Album name (optional)",
  "durationSec": 215,
  "coverUrl": "https://example.org/cover.jpg (optional)",
  "tags": ["lofi"],
  "license": "CC BY 4.0",
  "sourceUrl": "https://example.org/the-track-page",
  "audioUrl": "https://example.org/track.mp3"
}
```

Rules the app enforces:

- `title`, `artist` and `license` must not be blank.
- `sourceUrl` and `audioUrl` must be `https` links. Entries that break this are skipped.
- `tags` are matched case-insensitively against the moods: `lofi` (Lofi beats), `rain` (Rain and focus), `piano` (Soft piano), `ambient` (Ambient).
- The list is shown exactly in file order.

## Checklist before merging

1. The licence allows streaming and use in this app, and the attribution is recorded.
2. `sourceUrl` opens the original page and the page confirms the licence.
3. `audioUrl` plays in a browser.
4. The JSON is valid (`tracks` is an array, and every field name is spelled as above).
