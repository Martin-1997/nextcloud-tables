# Nextcloud Tables for Android

[![Android CI](https://github.com/stefan-niedermann/nextcloud-tables/workflows/Android%20CI/badge.svg)](https://github.com/stefan-niedermann/nextcloud-tables/actions)
[![GitHub issues](https://img.shields.io/github/issues/stefan-niedermann/nextcloud-tables.svg)](https://github.com/stefan-niedermann/nextcloud-tables/issues)
[![GitHub stars](https://img.shields.io/github/stars/stefan-niedermann/nextcloud-tables.svg)](https://github.com/stefan-niedermann/nextcloud-tables/stargazers)
[![License: GPL v3](https://img.shields.io/badge/License-GPL%20v3-blue.svg)](https://www.gnu.org/licenses/gpl-3.0)

An Android client for the [Nextcloud Tables App](https://github.com/nextcloud/tables/).

## ⚠️ Beta

This app is still under heavy development and not yet ready to be used in a production environment. Data loss may be possible. Use at your own risc!

## ▶️ Access

[![Latest Release](https://img.shields.io/github/v/tag/stefan-niedermann/nextcloud-tables?label=latest+release&sort=semver)](https://github.com/stefan-niedermann/nextcloud-tables/releases)
[![F-Droid Release](https://img.shields.io/f-droid/v/it.niedermann.nextcloud.tables)](https://f-droid.org/de/packages/it.niedermann.nextcloud.tables/)

[<img src="https://play.google.com/intl/en_us/badges/images/generic/en_badge_web_generic.png"
alt="Get it on Play Store"
height="80">](https://play.google.com/store/apps/details?id=it.niedermann.nextcloud.tables.play)
[<img src="https://f-droid.org/badge/get-it-on.png"
alt="Get it on F-Droid"
height="80">](https://f-droid.org/repository/browse/?fdid=it.niedermann.nextcloud.tables)
[<img src="https://raw.githubusercontent.com/stefan-niedermann/paypal-donate-button/master/paypal-donate-button.png"
alt="Donate with PayPal"
height="80">](https://www.paypal.com/donate/?hosted_button_id=8ERCNEZ6CQ666)
[<img src="https://raw.githubusercontent.com/stefan-niedermann/DonateButtons/master/LiberaPay.png"
alt="Donate using Liberapay"
height="80">](https://liberapay.com/stefan-niedermann/donate)

## 👀 Screenshots

| List View                                                                                  | Card View                                                                             |
|--------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------|
| ![Screenshot of list view](/fastlane/metadata/android/en-US/images/phoneScreenshots/1.png) | ![Screenshot of card](/fastlane/metadata/android/en-US/images/phoneScreenshots/2.png) |

## 🚀 Features
* Multiple accounts 👥
* Works offline 🔌
* View tables, columns and rows 👀
* Add and edit rows 📝
* Manage columns 📋
* Search, filter and sort 🔎
* Views, including tiles and gallery 🖼️
* Applications 🚀
* Share with users, groups, teams and public links 🤝
* Import and export files 📦
* Dark mode 🌙
* Translated in many languages 🌎

## 👪 Join the team
* Test the app with different devices
* Report issues in the [issue tracker](https://github.com/stefan-niedermann/nextcloud-tables/issues)
* [Pick a good first issue](https://github.com/stefan-niedermann/nextcloud-tables/labels/good%20first%20issue) :notebook:
* Create a [Pull Request](https://opensource.guide/how-to-contribute/#opening-a-pull-request)
* Help increasing the test coverage by contributing unit tests
* Translate the app on [Transifex](https://app.transifex.com/nextcloud/nextcloud/android-tables/)
* Send me a bottle of your favorite beer :beers: :wink:

## 🔗 Requirements
* [Nextcloud](https://nextcloud.com/) instance running
* [Nextcloud Android](https://github.com/nextcloud/android) app installed (≥ 3.9.0)
* [Nextcloud Tables](https://github.com/nextcloud/tables) app enabled (≥ 0.8.0)

## 🚢 Releasing

1. Run `./scripts/bump-version.sh 2.3.0` on an up-to-date `main`. It changes the version in `app/build.gradle`, creates the changelog, commits and creates the tag `v2.3.0`.
2. Describe the changes in the new file in `fastlane/metadata/android/en-US/changelogs` and follow the printed steps to update commit and tag.
3. `git push && git push origin v2.3.0`

Pushing the tag starts the [release workflow](/.github/workflows/release.yml). It checks the version, runs the tests and publishes a GitHub release with the signed APK (`fdroid`) and app bundle (`play`).

The workflow needs the repository secrets described in [`keystore.properties.example`](/keystore.properties.example). To upload the app bundle to the internal track of the Play Store, too, set the repository variable `PLAY_PUBLISHING_ENABLED` to `true` and add the secret `PLAY_SERVICE_ACCOUNT_JSON`.

## 📓 License
All contributions to this repository are considered to be licensed under the [GNU GENERAL PUBLIC LICENSE 3+](/LICENSE).

Contributors to the Tables Android app retain their copyright. Therefore we recommend to add following line to the header of a file, if you changed it substantially:

```
@copyright Copyright (c) <year>, <your name> (<your email address>)
```
