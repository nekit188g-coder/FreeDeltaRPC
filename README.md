# Delta Client (Fabric 1.21.4)

Discord Rich Presence mod:

```
Playing Delta Client
User:defff
UID:129
```

## Build
Push to GitHub — Actions (`.github/workflows/build.yml`) builds the jar, download it from the run's Artifacts.
Locally: `gradle build` (Java 21) -> `build/libs/deltaclient-1.0.0.jar`.

## Setup Discord
1. https://discord.com/developers/applications -> New Application, name it **Delta Client**.
2. Rich Presence -> Art Assets -> upload `src/main/resources/assets/deltaclient/icon.png`, key `icon`.
3. Copy Application ID into `.minecraft/config/deltaclient.json` (`clientId`).
   `user` / `uid` can be changed there too.
