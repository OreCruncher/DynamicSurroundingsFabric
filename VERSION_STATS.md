# Minecraft version popularity (modded, 1.20+)

**Generated:** 2026-12-09, from the Modrinth public API (no API key needed). Previous refresh: 2026-11-17 (then 1.21+
only; 1.20.x has been counted since this refresh).

**Purpose:** decide which Minecraft versions are worth targeting, and which have little following.

**License:** this text and its tables are © OreCruncher, under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/):
reuse them, with credit and a link to this file. The download counts themselves are Modrinth's public figures. The
script that gathers them (`scripts/modrinth-version-stats.py`) is MIT.

## Summary

Share of 1.20+ downloads by game version, for mods that nearly every player on a version installs (all downloads
to date):

| Version | Fabric API | Sodium | Iris |
|---|---:|---:|---:|
| 1.21.11 | **17.0%** | **17.5%** | **16.6%** |
| 1.21.1 | **15.7%** | **15.9%** | **15.8%** |
| 1.20.1 | **15.8%** | **13.6%** | **15.2%** |
| 26.2 | 9.0% | 8.1% | 7.9% |
| 1.21.4 | 5.5% | 5.3% | 4.5% |
| 26.3 | 5.3% | 4.7% | 4.2% |
| 1.21.10 | 4.7% | 2.7% | 2.7% |
| 1.21 | 4.3% | 8.0% | 8.8% |
| 1.21.8 | 3.9% | 1.8% | 1.7% |
| 1.21.5 | 3.4% | 3.7% | 3.0% |
| 26.1 / 26.1.1 / 26.1.2 | 3.2 / 2.5 / 2.2% | 1.1 / 1.1 / 5.3% | 2.9 / 2.3 / 2.3% |
| 1.20.4 | 2.3% | 0.9% | 0.9% |
| 1.20, .2, .3, .5, .6 | 0.0–0.9% each | 0.4–0.9% | 0.4–1.0% |
| 1.21.2, .3, .6, .7, .9 | 0.1–0.8% each | 0.4–2.5% | 0.2–2.9% |
| 26.4 | 0.0% (released 2026-12-08) | 0.0% | 0.0% |

### Where new downloads went

Share of the downloads made between 2026-11-17 and 2026-12-09 (22 days), from the difference between the two
refreshes. No version's count went down this time, so Modrinth made no correction in between. 1.20.x wasn't counted
on 2026-11-17, so it isn't in this table; the next refresh can measure it.

| Version (2026-11-17 to 2026-12-09) | Fabric API | Sodium | Iris |
|---|---:|---:|---:|
| 26.3 | **40.4%** | **42.2%** | **40.4%** |
| 1.21.11 | 22.4% | 18.6% | 17.1% |
| 1.21.1 | 13.6% | 18.9% | 20.7% |
| 26.2 | 10.5% | 9.0% | 9.7% |
| 26.4 (one day) | 1.4% | 1.1% | 1.1% |
| All others | 11.7% | 10.2% | 11.0% |
| Downloads in the period | 8.57 million | 7.91 million | 4.78 million |

Dynamic Surroundings in the same period: 35,281 downloads, 77% on 1.21.1 (27,221), 19% on 26.3 (6,531; 5.3.0 came
out 2026-12-06) and 4% on 1.21.11 (1,529). Totals to date: 1.20.1 4,080,114 and 1.20.4 78,024 (older Fabric-only
builds), 1.21.1 3,127,586, 26.3 9,565, 1.21.11 2,617.

## Analysis

- **26.3 is where new downloads go.** It took 40–42% of the period's downloads, the most of any version and about
  what it took before Modrinth's November correction, so that earlier lead holds. Its total share is still under 6%,
  as it is only a month old. Dynamic Surroundings' 26.x line targets it.
- **26.4 came out on 2026-12-08.** It took about 1% of the period's downloads on its first day. Fabric API, Sodium,
  Iris and JEI already have builds. Expect it to take 26.3's place over the coming weeks, as 26.3 took 26.2's
  (`MIGRATION.md` has what is known of the move).
- **26.2 is fading.** Its share of new downloads fell from 11% to 9–10%, and the 26.2 build doesn't run on 26.3 (its
  rendering API moved). 26.2 itself was never released for the mod.
- **1.21.1 is a long-lived target.** It took 14–21% of new downloads, as much as 1.21.11 on Sodium and Iris. Large
  NeoForge modpacks (e.g. All the Mods 10) are built on it, and it has by far the highest NeoForge share (about a
  third of Sodium and Iris downloads for that version). Three quarters of Dynamic Surroundings' downloads in the
  period were on 1.21.1.
- **1.21.11 is the other anchor.** It is the last 1.x release, holds the largest total share, and took 17–22% of new
  downloads.
- **1.20.1 is as large as 1.21.1 in total**, 14–16% of all 1.20+ downloads, and over half of JEI's (Forge modpacks).
  Totals build up over time, and 1.20.1 is two years older, so how much it still draws is for the next refresh to
  measure. Dynamic Surroundings has 4.1 million downloads there, from older Fabric builds.
- **Middle tier:** 1.21.4, 1.21.8 and 1.21.10. Each takes about 2% of new downloads or less. Worth supporting only if
  the port is cheap.
- **Skip:** the other 1.20.x versions, 1.21.2, 1.21.3, 1.21.6, 1.21.7, 1.21.9 and the 26.1.x line. Players treated
  these as stepping stones.
- **NeoForge** is a small share everywhere except 1.21.1 (roughly 3–8% elsewhere on Sodium/Iris, 8–17% on JEI).

### Caveats

- Modrinth corrects its counts now and then, and a correction can make a refresh's difference meaningless (it did
  for 2026-11-17, when every count went down). Compare totals only between runs with no correction in between.
- The totals are cumulative, so older versions have had longer to build up downloads. A newer version with a
  similar share is the more popular one *now*. The "new downloads" table avoids this, but covers only the days since the last refresh,
  so a burst (a release, a modpack update) shows more there.
- When a single file covers several game versions, its downloads are split evenly between them. That's why Sodium
  shows identical numbers for 1.21.6, 1.21.7 and 1.21.8, and JEI for 1.21 and 1.21.1. A file listing several loaders
  is split the same way: Sodium's and Iris's 1.20.x files list Fabric and Quilt, hence their 50/50.
- These are Modrinth numbers only. CurseForge is larger, especially for NeoForge and modpack users. Its official
  API (`api.curseforge.com/v1/mods/{id}/files`, `downloadCount` per file) needs a key. The keyless CFWidget mirror
  had stale or zero counts for recent files when checked, so it isn't usable for this. The CurseForge author dashboard
  shows the mod's own downloads.
- JEI is distributed mainly through CurseForge, so its Modrinth numbers are skewed (e.g. almost nothing for 1.21.2–1.21.9).
  It's included as a NeoForge-leaning reference only.

## How to refresh

1. Run `python scripts/modrinth-version-stats.py > tables.md` (Python 3, standard library only). Pass Modrinth slugs
   as arguments to use other projects; the defaults are the ones below.
2. Before replacing anything, subtract the previous raw data from the new output, per project and version, for the
   "Where new downloads went" table (the share of the downloads made since the last refresh).
3. Replace the "Raw data" section with the output. Update the summary tables, the analysis and the dates at the top.

Projects used (Modrinth slugs):

| Slug | Why |
|---|---|
| `dynamicsurroundingsfabric` | This mod (Fabric and NeoForge builds) |
| `fabric-api` | Required by almost every Fabric mod; the best proxy for Fabric players |
| `sodium` | Widely installed; Fabric and NeoForge |
| `iris` | Widely installed; Fabric, NeoForge, Quilt |
| `jei` | NeoForge-leaning reference (mainly on CurseForge, see caveats) |

Data source: `GET https://api.modrinth.com/v2/project/{slug}/version` returns every file with `downloads`,
`game_versions` and `loaders`. Only release versions 1.20.x, 1.21.x and 26.x+ are counted (1.21+ until 2026-11-17;
`--from VERSION` counts from an older version).

## Raw data (2026-12-09)

### dynamicsurroundingsfabric

1.20+ downloads: 7,297,906

| Version | Downloads | Share | Loaders |
|---|---:|---:|---|
| 1.20.1 | 4,080,114 | 55.9% | fabric 100% |
| 1.20.4 | 78,024 | 1.1% | fabric 100% |
| 1.21.1 | 3,127,586 | 42.9% | fabric 83%, neoforge 17% |
| 1.21.11 | 2,617 | 0.0% | fabric 89%, neoforge 11% |
| 26.3 | 9,565 | 0.1% | fabric 84%, neoforge 16% |

### fabric-api

1.20+ downloads: 283,644,091

| Version | Downloads | Share | Loaders |
|---|---:|---:|---|
| 1.20 | 1,578,309 | 0.6% | fabric 100% |
| 1.20.1 | 44,714,421 | 15.8% | fabric 100% |
| 1.20.2 | 2,180,745 | 0.8% | fabric 100% |
| 1.20.3 | 134,083 | 0.0% | fabric 100% |
| 1.20.4 | 6,408,913 | 2.3% | fabric 100% |
| 1.20.5 | 313,589 | 0.1% | fabric 100% |
| 1.20.6 | 2,509,842 | 0.9% | fabric 100% |
| 1.21 | 12,181,069 | 4.3% | fabric 100% |
| 1.21.1 | 44,596,361 | 15.7% | fabric 100% |
| 1.21.2 | 393,506 | 0.1% | fabric 100% |
| 1.21.3 | 1,857,016 | 0.7% | fabric 100% |
| 1.21.4 | 15,492,091 | 5.5% | fabric 100% |
| 1.21.5 | 9,601,535 | 3.4% | fabric 100% |
| 1.21.6 | 2,170,006 | 0.8% | fabric 100% |
| 1.21.7 | 1,978,712 | 0.7% | fabric 100% |
| 1.21.8 | 11,169,928 | 3.9% | fabric 100% |
| 1.21.9 | 1,935,466 | 0.7% | fabric 100% |
| 1.21.10 | 13,324,993 | 4.7% | fabric 100% |
| 1.21.11 | 48,163,329 | 17.0% | fabric 100% |
| 26.1 | 9,083,706 | 3.2% | fabric 100% |
| 26.1.1 | 7,016,653 | 2.5% | fabric 100% |
| 26.1.2 | 6,142,489 | 2.2% | fabric 100% |
| 26.2 | 25,652,595 | 9.0% | fabric 100% |
| 26.3 | 14,927,458 | 5.3% | fabric 100% |
| 26.4 | 117,277 | 0.0% | fabric 100% |

### sodium

1.20+ downloads: 253,203,571

| Version | Downloads | Share | Loaders |
|---|---:|---:|---|
| 1.20 | 1,276,220 | 0.5% | fabric 50%, quilt 50% |
| 1.20.1 | 34,502,760 | 13.6% | fabric 50%, quilt 50% |
| 1.20.2 | 1,885,877 | 0.7% | fabric 50%, quilt 50% |
| 1.20.3 | 2,395,461 | 0.9% | fabric 50%, quilt 50% |
| 1.20.4 | 2,395,461 | 0.9% | fabric 50%, quilt 50% |
| 1.20.5 | 940,729 | 0.4% | fabric 50%, quilt 50% |
| 1.20.6 | 1,680,819 | 0.7% | fabric 50%, quilt 50% |
| 1.21 | 20,348,536 | 8.0% | fabric 100% |
| 1.21.1 | 40,284,462 | 15.9% | fabric 65%, neoforge 35% |
| 1.21.2 | 1,072,368 | 0.4% | fabric 98%, neoforge 2% |
| 1.21.3 | 1,170,498 | 0.5% | fabric 89%, neoforge 11% |
| 1.21.4 | 13,411,249 | 5.3% | fabric 94%, neoforge 6% |
| 1.21.5 | 9,342,157 | 3.7% | fabric 95%, neoforge 5% |
| 1.21.6 | 4,630,062 | 1.8% | fabric 94%, neoforge 6% |
| 1.21.7 | 4,630,062 | 1.8% | fabric 94%, neoforge 6% |
| 1.21.8 | 4,630,062 | 1.8% | fabric 94%, neoforge 6% |
| 1.21.9 | 6,223,586 | 2.5% | fabric 100% |
| 1.21.10 | 6,775,748 | 2.7% | fabric 92%, neoforge 8% |
| 1.21.11 | 44,341,321 | 17.5% | fabric 96%, neoforge 4% |
| 26.1 | 2,782,108 | 1.1% | fabric 96%, neoforge 4% |
| 26.1.1 | 2,782,108 | 1.1% | fabric 96%, neoforge 4% |
| 26.1.2 | 13,337,783 | 5.3% | fabric 94%, neoforge 6% |
| 26.2 | 20,466,644 | 8.1% | fabric 94%, neoforge 6% |
| 26.3 | 11,809,888 | 4.7% | fabric 92%, neoforge 8% |
| 26.4 | 87,602 | 0.0% | fabric 97%, neoforge 3% |

### iris

1.20+ downloads: 195,070,113

| Version | Downloads | Share | Loaders |
|---|---:|---:|---|
| 1.20 | 1,944,692 | 1.0% | fabric 50%, quilt 50% |
| 1.20.1 | 29,634,520 | 15.2% | fabric 50%, quilt 50% |
| 1.20.2 | 1,660,132 | 0.9% | fabric 50%, quilt 50% |
| 1.20.3 | 1,792,336 | 0.9% | fabric 50%, quilt 50% |
| 1.20.4 | 1,825,810 | 0.9% | fabric 50%, quilt 50% |
| 1.20.5 | 1,035,491 | 0.5% | fabric 50%, quilt 50% |
| 1.20.6 | 824,777 | 0.4% | fabric 50%, quilt 50% |
| 1.21 | 17,208,088 | 8.8% | fabric 50%, quilt 49%, neoforge 1% |
| 1.21.1 | 30,802,300 | 15.8% | fabric 41%, neoforge 33%, quilt 27% |
| 1.21.2 | 402,581 | 0.2% | fabric 70%, quilt 27%, neoforge 3% |
| 1.21.3 | 1,052,006 | 0.5% | fabric 54%, quilt 38%, neoforge 8% |
| 1.21.4 | 8,801,701 | 4.5% | fabric 47%, quilt 47%, neoforge 6% |
| 1.21.5 | 5,901,286 | 3.0% | fabric 48%, quilt 48%, neoforge 5% |
| 1.21.6 | 3,890,818 | 2.0% | fabric 60%, quilt 37%, neoforge 3% |
| 1.21.7 | 3,373,190 | 1.7% | fabric 61%, quilt 35%, neoforge 4% |
| 1.21.8 | 3,373,190 | 1.7% | fabric 61%, quilt 35%, neoforge 4% |
| 1.21.9 | 5,593,042 | 2.9% | fabric 94%, quilt 6% |
| 1.21.10 | 5,358,316 | 2.7% | fabric 93%, neoforge 6%, quilt 1% |
| 1.21.11 | 32,331,990 | 16.6% | fabric 73%, quilt 24%, neoforge 3% |
| 26.1 | 5,715,359 | 2.9% | fabric 95%, neoforge 5% |
| 26.1.1 | 4,480,231 | 2.3% | fabric 94%, neoforge 6% |
| 26.1.2 | 4,480,231 | 2.3% | fabric 94%, neoforge 6% |
| 26.2 | 15,400,877 | 7.9% | fabric 95%, neoforge 5% |
| 26.3 | 8,133,099 | 4.2% | fabric 93%, neoforge 7% |
| 26.4 | 54,046 | 0.0% | fabric 100% |

### jei

1.20+ downloads: 81,658,050

| Version | Downloads | Share | Loaders |
|---|---:|---:|---|
| 1.20 | 155,708 | 0.2% | fabric 55%, forge 45% |
| 1.20.1 | 43,317,102 | 53.0% | forge 80%, fabric 20% |
| 1.20.2 | 220,942 | 0.3% | fabric 58%, forge 42% |
| 1.20.4 | 572,193 | 0.7% | fabric 79%, forge 13%, neoforge 8% |
| 1.20.6 | 155,374 | 0.2% | fabric 63%, forge 22%, neoforge 14% |
| 1.21 | 12,924,259 | 15.8% | fabric 59%, neoforge 39%, forge 2% |
| 1.21.1 | 12,382,085 | 15.2% | fabric 58%, neoforge 40%, forge 2% |
| 1.21.4 | 143,034 | 0.2% | neoforge 100% |
| 1.21.5 | 66,255 | 0.1% | neoforge 100% |
| 1.21.7 | 29,859 | 0.0% | neoforge 100% |
| 1.21.8 | 123,801 | 0.2% | neoforge 100% |
| 1.21.9 | 35,580 | 0.0% | neoforge 100% |
| 1.21.10 | 1,035,372 | 1.3% | fabric 88%, neoforge 12% |
| 1.21.11 | 3,904,226 | 4.8% | fabric 88%, neoforge 12% |
| 26.1 | 824,923 | 1.0% | fabric 83%, neoforge 17% |
| 26.1.1 | 780,608 | 1.0% | fabric 83%, neoforge 17% |
| 26.1.2 | 705,443 | 0.9% | fabric 83%, neoforge 17% |
| 26.2 | 2,618,175 | 3.2% | fabric 89%, neoforge 11% |
| 26.3 | 1,658,902 | 2.0% | fabric 88%, neoforge 12% |
| 26.4 | 4,209 | 0.0% | fabric 94%, neoforge 6% |
