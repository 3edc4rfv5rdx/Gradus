# CHANGELOG
> Newest entries on top.
> N=new feature, E=error fix, F=fine-tune, R=refactor, I=infrastructure

## Unreleased
## v0.6.60 (2026-12-19)
- F: The precipitation amounts and chart bars take the accent colour.
- F: The day charts keep the precipitation chart on a dry day, empty.
- E: A two-digit current temperature fits on one line.
- F: The widget and the notification also close an open day chart or dialog and scroll back to the top.
- F: A tap on the widget or the morning notification opens the Now tab.
- I: The full build prints the time it finished.
- N: A morning notification, turned on in Settings, about rain or snow today, frost tonight, strong gusts and a sharp change tomorrow.
- N: A home-screen widget with the weather icon, temperature and place, its forecast fetched in the background every two hours.
- N: A swipe left or right in the day charts pages to the next or the previous day.
- F: The day charts stand nearer the screen's sides, their scale column narrower.
- F: The day's pressure chart marks the normal pressure when the day comes near it.
## v0.5.50 (2026-12-04)
- F: The current-time line on the day charts is lilac.
- N: The day charts end with the UV index by hour.
- F: The day charts drop feels-like, humidity figures lose the %, scale figures stand evenly against the chart.
- F: The day charts stand on a scale of round steps with a figure at each, the temperature chart taller.
- F: The day's temperature chart shows feels-like as a dashed line.
## v0.4.45 (2026-12-04)
- N: Tapping a day opens its hours as charts: temperature, precipitation, wind with gusts, humidity, pressure.
- N: An X at the top left closes the app.
- F: Wind on the Now screen keeps to the left, the sky arc sits nearer the middle.
## v0.4.38 (2026-12-02)
- N: Settings can switch the hourly list to three-hour steps.
- F: A thin black mark shows zero on the day's temperature bar.
- F: The day's temperature bar is coloured by the rounded figures: all blue, all red, or split at zero.
- I: The README says updates come from the home server, not GitHub.
## v0.3.36 (2026-11-29)
- I: The README mentions the grey 0 on dry days and the sun before sunrise.
- F: The day length under the sun arc is written short, as 8h 55m.
- F: The sun arc reaches out over the ends of the rise and set times.
- F: The sun arc is narrower and sits further right, wind and pressure a size smaller, so wind with gusts fits.
- F: The date on the Now screen gives the weekday short.
- F: The sea temperature stands higher still above the humidity.
- F: The sun takes the arc 15 minutes before sunrise.
- F: A dry day or hour shows a grey 0, centred, in place of the rain amount.
- F: The sea temperature stands a little higher above the humidity.
- I: A release is one universal APK, without ABI splits.
- F: The sea temperature moves above the humidity on the Now screen, half as large again.
- F: The week's temperature bar is shorter, filled grey, its figures closer together.
- F: The moon rides the arc as a plain disc, its phase large under the arc.
- N: The sea temperature under the week, by the sea; can be turned off in Settings.
- F: At night, while the moon is up, it takes the arc with its own rise and set; by day the arc shows only the sun.
- F: The week list shows the low and high larger, over the range bar.
- F: The Now screen shows today's full date and the time at the place on top.
- F: The sun on the launcher icon is a little smaller.
- E: The hourly list gives rain and snow amounts room for their unit, humidity moved left.
## v0.2.25 (2026-11-26)
- N: The moon on the Now screen, worked out on the phone: a ring on the sun arc while it is up, its phase, moonrise and moonset under the arc; can be turned off in Settings.
- F: The Now screen shows today's date above the humidity.
- F: Weekdays in the week list are two letters in English too.
- F: Ukrainian wind directions are shorter: П, Пд, С, З.
- F: Rain and snow amounts are black on their blue pill, easier to read.
- F: Saved cities are removed with a cross instead of a bin.
## v0.1.23 (2026-11-25)
- I: The README describes the app, its install, privacy and build.
- I: OUT links the universal APK, as the other projects do.
- F: The hourly list shows rain and snow in mm instead of their chance, with small pictures over its columns; wind direction is in letters by default.
- F: The Now screen is laid out anew: wind and pressure beside a smaller sun arc, humidity between temperature and sky, daily humidity in the week, brighter weather icons with one to three drops or flakes by intensity, and the update time in the top bar.
- N: Temperature in Celsius or Fahrenheit, picked in Settings.
- F: The tab bar is lower and stands above on-screen back and home buttons.
- F: The launcher icon has the sun on top and the snowflake below.
- N: The forecast from Open-Meteo: now with the week ahead, hour by hour, for where the phone is or a city found by name, with wind and pressure units to choose.
- I: The project is set up from the template: build scripts, updater and About, three tabs, settings, and the launcher icon.
