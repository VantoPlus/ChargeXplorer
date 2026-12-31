<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="app/branding/ChargeXplorer-on-dark.png">
    <img src="app/branding/ChargeXplorer-on-light.png" alt="ChargeXplorer by VantoPlus" width="535">
  </picture>
</p>

<p align="center">
  <a href="https://github.com/VantoPlus/ChargeXplorer/releases"><img src="docs/images/download-en.svg" width="365" alt="Download ChargeXplorer 0.9.0"></a><br>
  <strong>Public Preview · Android 8.0 or later · APK</strong><br>
  9 languages · Works offline · <a href="LICENSE">MIT license</a>
</p>

🌐 **English** · [Deutsch](docs/languages/README.de.md) · [Français](docs/languages/README.fr.md) · [Español](docs/languages/README.es.md) · [Português](docs/languages/README.pt.md) · [Русский](docs/languages/README.ru.md) · [简体中文](docs/languages/README.zh.md) · [한국어](docs/languages/README.ko.md) · [日本語](docs/languages/README.ja.md)

**0.9.0** · Before updating, export your full history. Older versions cannot read new entries. Check for updates under ⓘ. Vehicle integration is experimental.

[CSV · Import / Export](docs/CSV.md)

# ChargeXplorer · Plan your charge around departure

When should you start charging to reach 90% by morning? How much will it cost, and how much of the energy you pay for will reach the battery?

**ChargeXplorer** helps you choose a current and start delay for AC charging. Keep a local record of AC and DC sessions, compare costs and estimate energy losses. Manual entry works on Android without a connection to your car.

## From 70% to 90% overnight

You have ten hours before departure, but your charger can delay the start by only four hours. Which current should you choose?

![Three charging currents, start delays and estimated finish times](docs/images/plan-en.png)

In this example, ChargeXplorer suggests **10 A with a four-hour delay**. Charging takes 5 hours and 34 minutes, leaving 26 minutes before departure.

The two adjacent settings show the trade-off. At 8 A with a three-hour delay, you finish just three minutes before leaving. At 12 A with a four-hour delay, you have 1 hour and 22 minutes to spare.

Enter the battery and supply details, the continuous current limit per phase and the settings your charger supports. **Set the current and timer on the charger yourself.** The app cannot control charging or check your wiring. The estimate assumes constant power. Cold weather or a drop in power near the end can add time.

## What did the charge cost?

In **Charge**, record the start and end of each session. Already left the station? Enter the actual dates and times later.

- **With meter readings**, enter the values before and after charging. The difference is the energy drawn from the grid.
- **With just a receipt**, enter the rate and the energy charge, excluding parking and other fees. At 0.35 BYN per kWh, 11.90 BYN buys 34 kWh.

## Where did the 4 kWh go?

*Illustrations based on the 0.9.0 interface with sample data. Other screenshots show an earlier version.*

Choose AC or DC, then home or public charging. At home, record both meter readings and, if available, the station output. At a public charger, enter the kWh on the receipt. Grid losses are unknown there.

![Choose charging type](docs/images/types-en.png)

The home meter shows 40 kWh. The station delivered 38 kWh and the car reports a gain of 36 kWh. That leaves 2 kWh before the station output and 2 kWh between the output and the battery. Total loss is 4 kWh, or 10% of grid energy.

![Charge summary](docs/images/losses-en.png)

Why does the second column differ? A 60 kWh battery at 98% SOH going from 20% to 80% gains an estimated 35.28 kWh. Compare that estimate with the car reading. Each loss percentage uses the energy entering that stage.

**History · Edit**

Correct a reading in History and compare the recalculated figures before saving. Filter sessions by charging type or period, then export to CSV. Import previews show duplicates to be skipped.

Filter **History** by alternating current (AC) or direct current (DC). Save rates for each vehicle or override a price for just one session.

## Compare losses across sessions

In **Insights**, compare losses by starting SOC, outdoor temperature or session duration. Each point represents one session. AC and DC results appear separately.

![Estimated energy losses for completed AC and DC sessions](docs/images/analysis-en.png)

*Screenshots use sample data. Prices are illustrative.*

## Getting started

1. Download the APK from [Releases](https://github.com/VantoPlus/ChargeXplorer/releases) and install it on Android 8.0 or later.
2. English is the default. To switch languages, open **Settings → Language**.
3. Select a vehicle, currency and rates in Settings. Currency labels do not convert amounts.
4. Open **Current calculation** to plan a charge or **Charge** to start a record.

## Data and permissions

Profiles and history stay on your device. Optional notifications take you back to an open session. Network access is used for optional readings via local ADB and for user-initiated GitHub update checks and downloads under System information. Confirm installation in Android.

**ADB support is experimental.** Use it only while parked and with the owner's permission. Compatibility with specific vehicles and firmware is unconfirmed.

Review CSV files and diagnostic reports before sharing. They can include mileage, charging history, payments and device details. On Android 10 or later, creating a diagnostic report may automatically save a copy in Downloads.

## Build and test

Use Python 3.10+, JDK 17 on PATH, Android platform 34 and Build Tools 34.0.0. Set ANDROID_HOME to the SDK directory. From the project root run

    python3 -X utf8 app/build.py

This creates an unsigned APK and its checksum under app/out/. Add --test for a separate .test installation. The script checks translations, runs JVM tests, builds and aligns the APK, then checks the manifest, permissions, assets and notices. No network access or signing key is needed during the build. Sign separately before installation. Use the original signing identity for updates. Separate .test installations have their own storage. Preserve a backup before any migration. Older versions cannot read new records. This version skips retired fields in existing entries.

[Acceptance checklist](docs/ACCEPTANCE.md) · [MIT software license](LICENSE) · [Artwork terms](app/BRANDING.md) · **VantoPlus**
