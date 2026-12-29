# Google Play Console Store Listing — Aetherbend 1v1

Ready-to-paste metadata, policy-compliant descriptions, and visual asset library for **Aetherbend 1v1** (`com.aistudio.aetherbend.kvwmrx`).

---

## 1. Main Store Listing Fields

### App Name (14 / 30 characters)
```text
Aetherbend 1v1
```

### Short Description (75 / 80 characters)
```text
Master Fire, Water, Earth, and Air in 3D 1v1 elemental bending arena duels.
```

### Full Description (1,826 / 4,000 characters)
```text
Step onto an ancient floating sky temple and face rivals in fast, tactical 3D elemental bending duels. Aetherbend 1v1 combines fluid touch-gesture spellcasting, real-time projectile deflection, aerial flight, and distinct elemental mastery across solo and live online matches.

FOUR ELEMENTAL DISCIPLINES
• Fire — Aggressive crimson flames, sweeping fire arcs, scorching ground slams, and explosive meteor ultimates.
• Water & Ice — Fluid frost bolts, sweeping crystal waves, refractive glacier ice walls, and devastating blizzard strikes.
• Earth — Crushing tectonic basalt boulders, erupting rock barriers, seismic shockwaves, and heavy stone shields.
• Air (Unlockable Mastery) — High-mobility wind vortices, rapid cyclone gusts, and razor-sharp aerial pressure unlocked by earning duel victories.

TACTICAL 1V1 COMBAT & GESTURES
• Cast bolts, sweeping arcs, protective elemental walls, ground slams, and charged ultimate techniques directly in real time.
• Time your counter-deflections to reflect incoming enemy spells right back across the arena.
• Take to the sky with dual-palm elemental thruster flight and fight from above the stone temple platform.
• Switch seamlessly between immersive First-Person POV arms and cinematic Third-Person arena camera angles.

GAME MODES & PROGRESSION
• Solo Duel vs AI Master — Sharpen your reflexes against an adaptive elemental opponent across quick 1v1 rounds.
• Practice Arena — Experiment freely with every element, gesture combo, barrier, and ultimate at your own pace.
• Live Online 1v1 PvP — Create or join private 6-character room codes to challenge friends in real time.
• Global Leaderboard & Wardrobe — Track wins, climb the rankings, and customize your bender with unlockable robes and hand glows.

Built for landscape play with responsive 3D graphics, dynamic twilight lighting, soft shadows, and procedural elemental audio.
```

---

## 2. Store Settings & Categorization

| Play Console Field | Recommended Value |
| :--- | :--- |
| **App or game** | Game |
| **Category** | Action |
| **Tags** (select up to 5) | `Action`, `Fighting`, `Multiplayer`, `3D`, `Stylized` |
| **Package Name** | `com.aistudio.aetherbend.kvwmrx` |
| **Default Language** | English (United States) — `en-US` |
| **Contains Ads** | No |
| **In-App Purchases** | No |

---

## 3. Graphic Asset Library (`play-store-assets/`)

All assets are exported in exact Google Play Console PNG dimensions without device frames:

| Play Console Slot | File Path | Dimensions | Format |
| :--- | :--- | :--- | :--- |
| **App Icon** | `play-store-assets/app-icon-512x512.png` | `512 × 512 px` | 32-bit PNG |
| **Feature Graphic** | `play-store-assets/feature-graphic-1024x500.png` | `1024 × 500 px` | PNG |
| **Phone / Tablet Screenshot 1** | `play-store-assets/screenshot-1-pov-fire-duel-1920x1080.png` | `1920 × 1080 px` (16:9) | PNG |
| **Phone / Tablet Screenshot 2** | `play-store-assets/screenshot-2-ice-earth-clash-1920x1080.png` | `1920 × 1080 px` (16:9) | PNG |
| **Phone / Tablet Screenshot 3** | `play-store-assets/screenshot-3-air-flight-duel-1920x1080.png` | `1920 × 1080 px` (16:9) | PNG |

> Tip: Because all three screenshots are `1920 × 1080 px` (landscape 16:9), you can upload them to **Phone screenshots**, **7-inch tablet screenshots**, and **10-inch tablet screenshots** in Play Console.

---

## 4. Content Rating & Data Safety Quick-Fill Notes

### Content Rating (IARC Questionnaire)
- **Violence:** Mild fantasy / cartoon elemental magic combat (no blood, no gore, no realistic weapons).
- **User Interaction:** Real-time 1v1 gameplay via room codes and display-name leaderboard (no open free-text chat).
- **Digital Purchases / Gambling:** None.

### Data Safety Summary
- **Does your app collect or share required user data types?** Yes (for online sign-in, cloud profile, and leaderboard).
- **Data Types Collected:**
  - **Personal info → Name / User IDs:** Google Sign-In display name & Firebase UID stored in Cloud Firestore for player profile, win stats, unlocks, and leaderboard ranking.
- **Data Encryption:** Encrypted in transit (HTTPS/TLS via Firebase SDK).
- **Data Deletion:** Provide a privacy policy URL and account/data deletion contact email in Play Console.
- **Offline Option:** Players can also use Local Test Login for offline Solo AI and Practice Arena play without signing in to Google.
