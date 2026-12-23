# GravityRemote Android（MD3）

从 [dsavdai/GravityRemote](https://github.com/dsavdai/GravityRemote) 拆分出来的独立私有 Android 客户端，仅保留 Android App 部分，提交历史与 `feat/md3-expressive` 分支一致（v1.3.8 起）。

- 桌面桥接 / 服务端仍在 [dsavdai/GravityRemote](https://github.com/dsavdai/GravityRemote)。
- 本仓库只包含 Gradle 工程本身（仓库根目录），包名为 `com.gravityremote.app.md3`，与上游 MD3 版本共用同一个签名才能覆盖安装。
- CI：`.github/workflows/android-build.yml`，在 push / pull_request 到 `main` 以及手动触发时运行单元测试、构建 debug APK 并上传产物 `GravityRemote-Android-MD3.apk`。

## 固定签名（可选，但建议配置）

未配置签名 Secret 时，CI 会回退到默认 debug keystore 并输出一条 `::warning::`，此时新构建的 APK 无法覆盖安装旧版 MD3 APK。要固定签名，在仓库 `Settings → Secrets and variables → Actions` 中新建 4 个 Secret：

| Secret | 说明 |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | keystore（`.p12` / `.jks`）文件的 Base64 内容 |
| `ANDROID_KEYSTORE_PASSWORD` | keystore 密码 |
| `ANDROID_KEY_ALIAS` | 签名密钥别名 |
| `ANDROID_KEY_PASSWORD` | 密钥密码 |

生成 Base64 内容：

```bash
# Linux / macOS
base64 -w 0 your-keystore.p12
# Windows PowerShell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("your-keystore.p12"))
```

配置齐全后，CI 会按该 keystore 签名，并校验 APK 证书 SHA-256 与 keystore 导出的证书一致。

## 本地构建

```bash
./gradlew testDebugUnitTest assembleDebug
```

需要 JDK 17+ 与 Android SDK 36。

## 应用内更新检查

私有仓库的 Releases API 无法免 Token 访问，App 内“检查 GitHub 更新”会提示暂不支持在线检查，请到本仓库的 Actions / Releases 页面手动下载 APK。

## 致谢

- 上游项目：[miracle09140327/GravityRemote](https://github.com/miracle09140327/GravityRemote)
- 本仓库为个人使用的私有拆分版本，遵循根目录 `LICENSE`。
