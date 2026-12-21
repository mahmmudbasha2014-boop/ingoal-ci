# Sources and licences

## Club badges (`app/assets/crests.json`)
Badge images are the property of their clubs and are shown for identification only. They are
fetched from public image CDNs and cached on the device after the first load:

- ESPN CDN — `a.espncdn.com/i/teamlogos/soccer/...` (European leagues)
- FotMob image CDN — `images.fotmob.com/image_resources/logo/teamlogo/...` (Egyptian Premier League and others)
- API-Sports media CDN — `media.api-sports.io/football/teams/...` (clubs missing elsewhere, e.g. ENPPI)
- TheSportsDB — `r2.thesportsdb.com/images/media/team/...`

## Fonts (`app/assets/Almarai-*.ttf`)
Almarai, Copyright (c) 2019 by Almarai, licensed under the SIL Open Font License 1.1
(https://fonts.google.com/specimen/Almarai).

## News and match data
Headlines and match data come from public feeds (Youm7 RSS, Google News RSS, 365scores, ESPN).
Each article opens in place from its original page and keeps its own source label.

## Design reference
The screen structure follows a study of FilGoal's app and mobile site (`docs/filgoal-spec.md`).
No FilGoal logo, icon, text, image or code is used in this app.
