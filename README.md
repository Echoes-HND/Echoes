# 余音 · Echoes

安卓本地音乐播放器源码。Kotlin + Jetpack Compose + Media3。

> 名字出自《列子·汤问》：「余音绕梁，三日不绝。」
> 包名 `com.yuyin.echoes`　版本 1.5.5（versionCode 12）

## 目录

源码位于 [`Echoes/`](Echoes/)：

- `Echoes/app/src/main/java/com/yuyin/echoes/` — `data` / `playback` / `ui`
- `Echoes/app/src/main/res/` — 主题、图标、字体、打赏图
- `Echoes/README.md` — 完整的功能与版本迭代说明（v1.0 → v1.5.5）

## 构建

1. 放入字体：`Echoes/app/src/main/res/font/echoes_kai.ttf` 与 `echoes_yan.ttf`（第三方字体，不入库，详见 `Echoes/app/src/main/res/font/README.md`）
2. 配置 `Echoes/local.properties` 中的 SDK 路径
3. `./gradlew assembleDebug`

环境：AGP 8.7.3 / Gradle 8.9 / JDK 17 / compileSdk 35 / minSdk 26 / targetSdk 35。

## 备注

- 字体不随仓库分发：`echoes_yan.ttf`（颜真卿多宝塔碑）标注 Non-Commercial Use，仅限非商业场景使用。
- 歌词来源：lrclib、网易云、酷狗；封面来源：iTunes Search API，只缓存在应用内，不写回音乐目录。
