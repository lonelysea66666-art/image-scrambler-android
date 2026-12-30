# 小番茄图片混淆 Android

原生 Android 图片混淆/解混淆工具。当前首要目标是实现与公开“小番茄” Gilbert 曲线 + 黄金比例偏移方案的双向兼容。

## 当前状态

- [x] 项目仓库初始化
- [x] Android Kotlin + Jetpack Compose 工程骨架
- [x] Gilbert 曲线像素重映射核心实现
- [x] 图片选择、混淆、解混淆、恢复、保存的 MVP 界面
- [ ] 与上游 Web 实现的跨端 golden test
- [ ] 真机验证与性能优化
- [ ] 首个正式 APK 发布

> 注意：首版采用 PNG 无损导出，以确保像素置换本身可逆。若输出 JPEG，压缩会改变像素值，不能承诺像素级完全还原。

## 构建

使用 Android Studio 打开仓库，JDK 17、Android SDK 35。也可在 GitHub Actions 的 **Android APK** 工作流中手动运行构建。

本地安装：
```bash
gradle :app:assembleDebug
```

APK：`app/build/outputs/apk/debug/app-debug.apk`

## 算法参考

- [jiarandiana0307/PicEncrypt](https://github.com/jiarandiana0307/PicEncrypt)（项目 README 声明支持小番茄混淆）
- [iris10086/pic-scramble](https://github.com/iris10086/pic-scramble)（Gilbert 曲线 + 黄金比例偏移的公开 Web 实现）
- [小番茄图片混淆说明](https://xfqtphx.netlify.app/)

本仓库是独立 Android 实现。请在分发前核实并保留所有借鉴代码的许可证与版权声明。

## 产品边界

这是可逆像素置换/视觉混淆工具，不是现代密码学加密方案。不要用于保护高敏感信息。
