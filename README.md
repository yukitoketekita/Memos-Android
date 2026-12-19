<p align="center">
  <img src="branding/Memos-Android.svg" width="112" height="112" alt="Memos-Android">
</p>

<h1 align="center">Memos-Android</h1>

<p align="center">This project uses WebView to wrap your self-hosted <a href="https://github.com/usememos/memos">Memos</a> site in an Android app.</p>

<p align="center">
  <a href="https://github.com/yukitoketekita/Memos-Android/releases/latest"><img src="https://img.shields.io/github/v/release/yukitoketekita/Memos-Android?color=34594F" alt="Latest release"></a>
  <a href="https://github.com/yukitoketekita/Memos-Android/actions/workflows/android.yml"><img src="https://github.com/yukitoketekita/Memos-Android/actions/workflows/android.yml/badge.svg?branch=main" alt="Android build"></a>
  <a href="#install"><img src="https://img.shields.io/badge/Android-8.0%2B-42765B" alt="Android 8.0+"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-52665A" alt="MIT License"></a>
</p>

<p align="center">
  <a href="https://github.com/yukitoketekita/Memos-Android/releases/latest"><strong>Download APK</strong></a> · <strong>English</strong> · <a href="README.zh-CN.md">简体中文</a> · <a href="README.ja.md">日本語</a>
</p>

## Table of Contents

- [Install](#install)
- [Usage](#usage)
- [Maintainers](#maintainers)
- [Thanks](#thanks)
- [Contributing](#contributing)
- [License](#license)

## Install

Download the signed APK from [Releases](https://github.com/yukitoketekita/Memos-Android/releases/latest) and open it on Android 8.0 or later. Use the release APK for updates. Actions previews use temporary keys and cannot update a release installation.

### Build from source

Build from source on Linux or macOS with Bash 4.4+, a JDK, Python 3, `zip`, Android SDK Platform 35 and Build-Tools 35.0.0. From the repository root, replace the SDK path below with yours.

```bash
export ANDROID_SDK_ROOT="/path/to/android-sdk"
bash build.sh
```

Copy `build/Memos-Android-v1.3.2.apk` to a device running Android 8.0 or later and open it to install.

The first build creates a key and password in `.signing/`. Back them up privately. Updates require the same signing key. To use an existing key, set `MEMOS_KEYSTORE`, `MEMOS_KEY_ALIAS` and `MEMOS_SIGNING_PASSWORD` before building.

## Usage

1. Enter your server URL, such as `https://memos.example.com`, and sign in. HTTPS is the default. If the connection fails, retry or edit the address on the error page.
2. On supported tablets, use the recent apps screen to open Memos in a floating window. Use Back to return to the previous page.
3. Share text, a link or images from another app to **Memos**. Review the draft and tap **Save** to publish it.

Draft insertion targets Memos 26.11.3. If you need to sign in or the current draft has content, shares wait for an empty editor. Pending shares are combined in order. The queue holds up to 12 images, 32 MB each and 96 MB total.

## Maintainers

[@yukitoketekita](https://github.com/yukitoketekita)

## Thanks

The icon uses the [Memos logo](branding/Memos-logo.svg) and Celadon palette. [Moe Memos Android](https://github.com/mudkipme/MoeMemosAndroid) inspired the sharing flow.

## Contributing

Open an [issue](../../issues) with your Android and Memos versions, reproduction steps and expected result. For a pull request, include the device and scenarios you tested. Remove private notes and server details.

## License

[MIT](LICENSE) © 2026 yukitoketekita. The upstream logo is covered by the [Memos MIT license](branding/Memos-LICENSE.txt).
