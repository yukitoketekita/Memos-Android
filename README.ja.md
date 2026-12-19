<p align="center">
  <img src="branding/Memos-Android.svg" width="112" height="112" alt="Memos-Android">
</p>

<h1 align="center">Memos-Android</h1>

<p align="center">セルフホストした <a href="https://github.com/usememos/memos">Memos</a> のウェブ画面を WebView でラップした Android アプリです。</p>

<p align="center">
  <a href="https://github.com/yukitoketekita/Memos-Android/releases/latest"><img src="https://img.shields.io/github/v/release/yukitoketekita/Memos-Android?color=34594F" alt="Latest release"></a>
  <a href="https://github.com/yukitoketekita/Memos-Android/actions/workflows/android.yml"><img src="https://github.com/yukitoketekita/Memos-Android/actions/workflows/android.yml/badge.svg?branch=main" alt="Android build"></a>
  <a href="#インストール"><img src="https://img.shields.io/badge/Android-8.0%2B-42765B" alt="Android 8.0+"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-52665A" alt="MIT License"></a>
</p>

<p align="center">
  <a href="https://github.com/yukitoketekita/Memos-Android/releases/latest"><strong>APK をダウンロード</strong></a> · <a href="README.md">English</a> · <a href="README.zh-CN.md">简体中文</a> · <strong>日本語</strong>
</p>

## 目次

- [インストール](#インストール)
- [使い方](#使い方)
- [メンテナー](#メンテナー)
- [謝辞](#謝辞)
- [貢献方法](#貢献方法)
- [ライセンス](#ライセンス)

## インストール

[Releases](https://github.com/yukitoketekita/Memos-Android/releases/latest) から署名済みの APK をダウンロードし、Android 8.0 以降の端末で開きます。更新にも正式版を使ってください。Actions のプレビュー版には一時的な署名鍵を使うため、正式版を上書きできません。

### ソースからビルドする

Linux または macOS で Bash 4.4 以上、JDK、Python 3、`zip`、Android SDK Platform 35、Build-Tools 35.0.0 を用意します。SDK のパスを環境に合わせて変更し、リポジトリのルートで次のコマンドを実行します。

```bash
export ANDROID_SDK_ROOT="/path/to/android-sdk"
bash build.sh
```

`build/Memos-Android-v1.3.2.apk` を Android 8.0 以降の端末に転送し、ファイルを開いてインストールします。

初回ビルドで `.signing/` に鍵とパスワードが生成されます。更新には同じ署名鍵が必要なので、安全な場所にバックアップしてください。既存の鍵を使う場合は、ビルド前に `MEMOS_KEYSTORE`、`MEMOS_KEY_ALIAS`、`MEMOS_SIGNING_PASSWORD` を設定します。

## 使い方

1. `https://memos.example.com` などのサーバー URL を入力してログインします。プロトコルを省略すると HTTPS が使われます。接続に失敗した場合はエラー画面で再試行するか、URL を変更できます。
2. 対応するタブレットでは、最近使ったアプリの一覧から Memos をフローティングウィンドウで開けます。戻る操作で前のページに移動できます。
3. 他のアプリからテキスト、リンク、画像を **Memos** に共有します。下書きの内容を確認して **保存** をタップすると投稿されます。

下書きの自動入力は Memos 26.11.3 向けです。ログイン前や編集中の下書きがある場合は、空のエディターが開くまで共有内容を保留し、受け取った順にまとめて入力します。画像は最大 12 枚、1 枚あたり 32 MB、合計 96 MB までです。

## メンテナー

[@yukitoketekita](https://github.com/yukitoketekita)

## 謝辞

アイコンには [Memos のロゴ](branding/Memos-logo.svg) と Celadon の配色を使っています。共有機能の設計では [Moe Memos Android](https://github.com/mudkipme/MoeMemosAndroid) を参考にしました。

## 貢献方法

[Issue](../../issues) には Android と Memos のバージョン、再現手順、期待する結果を記載してください。プルリクエストにはテストした端末と確認内容を添えてください。個人のメモやサーバー情報は伏せてください。

## ライセンス

[MIT](LICENSE) © 2026 yukitoketekita。ロゴには [Memos の MIT ライセンス](branding/Memos-LICENSE.txt) が適用されます。
