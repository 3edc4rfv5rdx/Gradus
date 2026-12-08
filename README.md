# Gradus

**A plain, easy-to-read weather forecast for Android: now, the week ahead, and hour by hour.**

![Android 11+](https://img.shields.io/badge/Android-11%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Compose-7F52FF?logo=kotlin&logoColor=white)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
[![Release](https://img.shields.io/github/v/release/3edc4rfv5rdx/Gradus)](https://github.com/3edc4rfv5rdx/Gradus/releases/latest)

Gradus shows the weather where you are or in any city you add, in large type and
bright pictures. It needs no account and no key, and it shows no ads. The forecast
comes from [Open-Meteo.com](https://open-meteo.com/) (CC BY 4.0).

## Features

- **Now**:
  - temperature, how it feels, humidity, and the sky in a picture and in words;
    by the sea, the sea temperature above the humidity (can be turned off in
    Settings);
  - today's date and the time at the place on top;
  - wind and pressure beside an arc that shows today's sunrise, sunset and day
    length, with the sun where it stands now, from 15 minutes before sunrise;
  - the moon, worked out on the phone: at night, while it is up, it takes the
    arc with its own rise and set, its phase large inside (can be turned off in
    Settings);
  - the seven days ahead: low and high over a bar on one common scale (blue below
    zero, red above), average humidity, and rain or snow in mm, a grey 0 on a dry day.
- **Hourly**: the next 48 hours, under a heading for each day with its sunrise,
  sunset, day length and UV index. Each hour shows the sky, the temperature, the
  wind, the humidity, and rain or snow in mm, a grey 0 when it stays dry. Settings
  can group it by three hours (0–3–6 …): mean temperature, summed rain, worst sky.
- **Pictures that read at a glance**: light, moderate and heavy rain or snow are
  drawn as one, two or three drops or flakes.
- **Places**: tap the place name in the top bar. Pick *My location*, or find a city
  by name and add it to the list. The list and the choice are kept.
- **Refresh**: pull down to refresh. The last forecast is kept on the phone, so the
  app opens on it at once, even with no network. A new one is fetched when the app
  comes to the front and the forecast on screen is more than 15 minutes old. The
  time of the last update is in the top bar.
- **Widget**: the weather icon, temperature and place on the home screen, for the
  place chosen in the app; a tap opens the app. While a widget is on the home
  screen the forecast is also fetched in the background, once every two hours
  (at a random minute between :30 and :55 past an even hour); *My location* is
  then the place the app last found, not a fresh fix.
- **Morning notification**: turned on in Settings, it comes with the background
  fetch between 8:30 and 8:55 and says what is worth knowing today: when rain or
  snow starts, frost tonight, gusts of 15 m/s and more, and a high tomorrow 7°
  or more away from today's. On a day with none of these there is no notification.
- **Settings**:
  - temperature in °C or °F;
  - wind speed in m/s or km/h, and wind direction as compass letters or an arrow;
  - the hourly list by 1 or 3 hours;
  - pressure in mmHg (at the place's own height, as local forecasts give it) or
    hPa (reduced to sea level);
  - the morning notification;
  - light/dark theme, accent colour, language (English, Русский, Українська), and
    the update check at launch.

## Install

Download `gradus-<version>-universal.apk` from the
[latest release](https://github.com/3edc4rfv5rdx/Gradus/releases/latest).

The forecast for *My location* needs access to location; approximate is enough.
Without it, add a city by name instead.

## Privacy

The app goes online for four things only: the forecast, the sea temperature and
the city search, all from Open-Meteo, and the check for a newer version on the
home server in the local network, which can be turned off. With a widget on the
home screen or the morning notification on, the forecast is also fetched in the
background. The name of the place you are in is looked up by Android's own
geocoder. Nothing else is sent anywhere, and the app's data is left out of cloud
backups and device transfers.

## Build

```bash
./00-MakeAll.sh     # signed release build, installed on the emulator and the phone
./05-Lint.sh        # Android Lint; app/lint.xml leaves out the shared modules
./06-Test.sh        # unit tests
```

Requires JDK 21 and the Android SDK (compileSdk 36). Release signing reads
`~/.my-safe/key.properties`. Without it the build still works, but the APK is unsigned.

The in-app updater and the About dialog are compiled from
`../shared/updater` and `../shared/about`. Clone the shared repository next to this one.

## License

[GNU General Public License v3.0](LICENSE). Weather data by
[Open-Meteo.com](https://open-meteo.com/), under
[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).

## Note

This codebase was developed with the help of artificial intelligence tools.
