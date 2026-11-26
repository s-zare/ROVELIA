# ROVELIA

[English](README.md) · [فارسی](README.fa.md) · **简体中文**

一款简单、完全离线的 Android 待办 + 日程小工具。支持简体中文、英文和波斯语，公历和波斯历（贾拉利历）想切就切。

说实话，做 ROVELIA 就是想要一个老老实实待在自己手机里的计划工具：不用注册，不用登录，连网都不用联。打开看看今天要干嘛，看完就去忙，就这么简单。

## 能干啥

- **今日视图**：在一周日期栏里点一天，当天的任务按时间排得明明白白。今天没做完？点一下顺延到明天，时间和提醒都跟着走。
- **重复任务**：每天或每周重复都行。每一次都是独立的任务，改了其中一次，别的不受影响。
- **提醒不掉链子**：通知里直接点“完成”或者“10 分钟后提醒”。重启手机、换时区，提醒都还在。默认不会在锁屏上露出任务标题。
- **桌面小部件 + 快捷开关**：小部件告诉你今天还剩几件事；下拉快捷设置里点一下就能新建任务。
- **搜索和统计**：按标签、优先级、状态筛选，按天、周、月看看自己最近干得怎么样。
- **外观随你**：浅色、深色或跟随系统；Android 12 及以上支持壁纸取色；不喜欢动画也可以关小。

## 数据只在你手机里

所有数据都存在本地。应用压根没申请网络权限，想上传也上传不了。

换手机的话，导出一份备份就行。备份用 AES-256-GCM 加密，密码你自己定（至少 12 位）。一定记好密码，忘了可就打不开了。想要不加密、能直接看的文件？也可以单独导出 JSON。详细说明见[安全说明](docs/SECURITY_CHECKLIST.md)（英文）。

## 安装

去 [Releases](../../releases) 下载最新的 APK，Android 8.0 及以上都能用。

## 自己编译

需要 JDK 21 和 Android SDK（Platform 36.1、Build Tools 36.0.0）。用 Android Studio 打开，基本一路下一步就好。

```sh
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

Windows 上用 `gradlew.bat`。APK 会出现在 `app/build/outputs/apk/debug/` 里。

技术栈：Java、XML 布局、ViewBinding、Material Components、Room、WorkManager。

## 一起让它更好用

发现 bug，或者觉得哪句翻译读着别扭？欢迎[提 Issue](../../issues)。PR 也非常欢迎，提交前先瞄一眼 [CONTRIBUTING.md](CONTRIBUTING.md) 就行。

## 更多文档

[使用指南](docs/USER_GUIDE.md) · [架构](docs/ARCHITECTURE.md) · [数据库](docs/DATABASE_SCHEMA.md) · [发布签名](docs/RELEASE_SIGNING.md) · [更新日志](CHANGELOG.md)

由 Mohammad 和 Sam 开发，基于 [MIT 许可证](LICENSE)开源。觉得好用的话，点个 ⭐ 支持一下吧！
