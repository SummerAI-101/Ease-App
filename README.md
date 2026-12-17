# Ease 健康日记

**[下载 Ease 520.1314 正式安装包（Android ARM64）](https://github.com/SummerAI-101/Ease-App/releases/download/v534/Ease-v534-arm64-v8a.apk)**

适用于 Android 8.0 及以上的 ARM64 手机。本地版仅保留原版小易，无需登录，不提供云同步、搭子、公告、会员或皮肤切换。AI、在线食物查询、字体下载和汇率查询等功能使用第三方服务。构建版本号为 534。源码中的 ONNX 模型需要 Git LFS。


Ease 是一款 Android 健康与生活记录应用。你可以把饮食、运动、睡眠和日常安排记在一起，再从「今日」和日历回看每天的记录。

## 主要功能

- **健康记录**　记录饮食、饮水、运动、睡眠、体重和身体指标。饮食支持搜索内置食物、估算营养和查看食谱。
- **日常管理**　按日期查看记录和趋势，管理日程、待办、收支与笔记。
- **小易助手**　配置 AI 服务后，可在对话中用小易助手整理记录、获取建议。拍照页可用支持图像输入的模型识别餐食。
- **本地备份**　通过设置导出和导入备份。换机或卸载前请先保存备份。

## 本地构建

准备 Android Studio、JDK 17 和 Android SDK Platform 35。应用支持 Android 8.0（API 26）及以上版本。项目使用 Git LFS 管理餐食抠图模型。

```bash
git lfs install
git clone https://github.com/SummerAI-101/Ease-App.git
cd Ease-App
git lfs pull
```

用 Android Studio 打开 `Ease-App`，配置本机 Android SDK 并同步 Gradle。

在 Windows PowerShell 中构建调试包。

```powershell
.\gradlew.bat :app:assembleDebug
```

在 macOS 或 Linux 上运行 `sh ./gradlew :app:assembleDebug`。构建后可在 Android Studio 里运行 `app`，或安装 `app/build/outputs/apk/debug/app-debug.apk`。

可在应用的「设置 → AI 服务」中配置服务商、API Key 和模型。SDK 路径和开发用密钥可以保存在本机的 `local.properties` 中。

## 项目结构

| 路径 | 内容 |
| --- | --- |
| [`app/src/main/java/com/healthdiary/app`](app/src/main/java/com/healthdiary/app) | Kotlin 应用代码，包含 Jetpack Compose 界面、Room 数据库与 DataStore 设置 |
| [`app/src/main/assets`](app/src/main/assets) | 食物数据、餐单和餐食抠图模型 |
| [`app/src/main/res`](app/src/main/res) | 界面资源和本地化文本 |

## 许可证

项目采用 [GNU AGPL v3.0](LICENSE) 许可证。
