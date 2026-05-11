# Stitch Wireframe Manifest

Use this file to map Stitch exports to Memory AI app screens.

Update the `HTML reference` and `PNG reference` columns after adding the actual
files.

| # | App screen | HTML reference | PNG reference | Status |
|---|------------|----------------|---------------|--------|
| 01 | First Launch / AI Download | `html/01-ai-download.html` | `png/01-ai-download.png` | Available - refined 2026-04-27 |
| 02 | Main Feed / Home | `html/02-main-feed.html` | `png/02-main-feed.png` | Available - refined 2026-04-27 |
| 02b | Main Feed / Expanded Capture Menu | `html/02-main-feed-expanded-capture.html` | `png/02-main-feed-expanded-capture.png` | Available - refined variant |
| 03 | Voice Capture | `html/03-voice-capture.html` | `png/03-voice-capture.png` | Available - refined 2026-04-27 |
| 04 | Memory Saved / AI Processing | `html/04-processing.html` | `png/04-processing.png` | Available |
| 05 | Text Capture | `html/05-text-capture.html` | `png/05-text-capture.png` | Available |
| 06 | Stream Splitting Review | `html/06-stream-splitting.html` | `png/06-stream-splitting.png` | Available |
| 07 | Memory Detail | `html/07-memory-detail.html` | `png/07-memory-detail.png` | Available - refined 2026-04-27 |
| 08 | Search | `html/08-search.html` | `png/08-search.png` | Available - refined 2026-04-27 |
| 09 | Conversational Assistant | `html/09-assistant.html` | `png/09-assistant.png` | Available |
| 10 | Calendar | `html/10-calendar.html` | `png/10-calendar.png` | Available - refined 2026-04-27 |
| 11 | Reminders | `html/11-reminders.html` | `png/11-reminders.png` | Available - refined 2026-04-27 |
| 12 | People Hub | `html/12-people-hub.html` | `png/12-people-hub.png` | Available - refined 2026-04-27 |
| 13 | Person Detail | `html/13-person-detail.html` | `png/13-person-detail.png` | Available |
| 14 | Action Items Dashboard | `html/14-action-items.html` | `png/14-action-items.png` | Available - refined 2026-04-27 |
| 15 | Reports | `html/15-reports.html` | `png/15-reports.png` | Available - refined 2026-04-27 |
| 16 | Weekly Digest | `html/16-weekly-digest.html` | `png/16-weekly-digest.png` | Available - refined 2026-04-27 |
| 17 | Meeting Mode Recording | `html/17-meeting-recording.html` | `png/17-meeting-recording.png` | Available - refined 2026-04-27 |
| 18 | Meeting Summary | `html/18-meeting-summary.html` | `png/18-meeting-summary.png` | Available - refined 2026-04-27 |
| 19 | Bulk Import | `html/19-bulk-import.html` | `png/19-bulk-import.png` | Available - refined 2026-04-27 |
| 20 | Share Intent / Save From Anywhere | `html/20-share-intent.html` | `png/20-share-intent.png` | Available - refined 2026-04-27 |
| 21 | Photo + Voice Annotation | `html/21-photo-voice.html` | `png/21-photo-voice.png` | Available |
| 22 | Settings | `html/22-settings.html` | `png/22-settings.png` | Available - refined 2026-04-27 |
| 23 | Android Widgets Preview | `html/23-widgets.html` | `png/23-widgets.png` | Available - refined 2026-04-27 |

## Notes for Implementation Agents

- If a PNG filename differs from this manifest, update the manifest before
  implementation starts.
- If the HTML contains named sections or anchors for each screen, add the
  relevant section identifier to the `HTML reference` column.
- If there are multiple visual variants for one screen, list the preferred one
  first and mark alternatives below this table.
- PNGs are the visual verification source. HTML/CSS is the token and layout
  extraction source.
- `02-main-feed.html` is the canonical default Home/bottom-navigation state.
  `02-main-feed-expanded-capture.html` is the canonical expanded `+` capture
  state. Implementation must preserve both as one interactive bottom-bar system.
