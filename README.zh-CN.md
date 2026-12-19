<p align="center">
  <img src="branding/Memos-Android.svg" width="112" height="112" alt="Memos-Android">
</p>

<h1 align="center">Memos-Android</h1>

<p align="center">本项目使用 WebView 将自托管的 <a href="https://github.com/usememos/memos">Memos</a> 网页封装成安卓应用。</p>

<p align="center">
  <a href="https://github.com/yukitoketekita/Memos-Android/releases/latest"><img src="https://img.shields.io/github/v/release/yukitoketekita/Memos-Android?color=34594F" alt="Latest release"></a>
  <a href="https://github.com/yukitoketekita/Memos-Android/actions/workflows/android.yml"><img src="https://github.com/yukitoketekita/Memos-Android/actions/workflows/android.yml/badge.svg?branch=main" alt="Android build"></a>
  <a href="#安装"><img src="https://img.shields.io/badge/Android-8.0%2B-42765B" alt="Android 8.0+"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-52665A" alt="MIT License"></a>
</p>

<p align="center">
  <a href="https://github.com/yukitoketekita/Memos-Android/releases/latest"><strong>下载 APK</strong></a> · <a href="README.md">English</a> · <strong>简体中文</strong> · <a href="README.ja.md">日本語</a>
</p>

## 目录

- [安装](#安装)
- [使用说明](#使用说明)
- [维护者](#维护者)
- [致谢](#致谢)
- [参与贡献](#参与贡献)
- [许可证](#许可证)

## 安装

从 [Releases](https://github.com/yukitoketekita/Memos-Android/releases/latest) 下载正式签名的 APK，在 Android 8.0 或更高版本上打开安装。更新时也请使用正式版。Actions 生成的预览包使用临时签名，无法覆盖安装正式版。

### 从源码构建

在 Linux 或 macOS 上准备 Bash 4.4+、JDK、Python 3、`zip`、Android SDK Platform 35 和 Build-Tools 35.0.0。在仓库根目录执行以下命令，请将 SDK 路径换成本机实际路径。

```bash
export ANDROID_SDK_ROOT="/path/to/android-sdk"
bash build.sh
```

把 `build/Memos-Android-v1.3.2.apk` 传到 Android 8.0 或更高版本的设备上，打开文件即可安装。

首次构建会在 `.signing/` 中生成密钥和密码。请私下备份，后续覆盖安装需要同一把签名密钥。若已有密钥，请在构建前设置 `MEMOS_KEYSTORE`、`MEMOS_KEY_ALIAS` 和 `MEMOS_SIGNING_PASSWORD`。

## 使用说明

1. 输入服务器地址，例如 `https://memos.example.com`，然后登录。省略协议时默认使用 HTTPS。连接失败时，可在错误页重试或修改地址。
2. 在支持小窗的平板上，从最近任务界面将 Memos 切换为小窗。使用系统返回手势可回到上一页。
3. 在其他应用中把文字、链接或图片分享给 **Memos**。检查自动填入的草稿，点 **保存** 后才会发布。

草稿填入功能适配 Memos 26.11.3。尚未登录或当前草稿已有内容时，分享内容会暂存，等编辑器空白后按接收顺序合并填入。最多暂存 12 张图片，单张上限 32 MB，总计上限 96 MB。

## 维护者

[@yukitoketekita](https://github.com/yukitoketekita)

## 致谢

应用图标采用 [Memos 标志](branding/Memos-logo.svg) 和 Celadon 配色。分享流程参考了 [Moe Memos Android](https://github.com/mudkipme/MoeMemosAndroid)。

## 参与贡献

提交 [Issue](../../issues) 时，请注明 Android 和 Memos 版本、复现步骤及预期结果。提交 Pull Request 时，请说明测试设备和验证过的场景。请隐去私人笔记和服务器信息。

## 许可证

[MIT](LICENSE) © 2026 yukitoketekita。上游标志沿用 [Memos 的 MIT 许可证](branding/Memos-LICENSE.txt)。
