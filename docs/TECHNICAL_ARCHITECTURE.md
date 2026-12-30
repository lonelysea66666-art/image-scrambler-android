# 技术架构 v0.1

- Android 原生：Kotlin、Jetpack Compose、Activity Result API。
- 最低 Android API：24。
- 编译 SDK：35；JDK：17。
- 算法：纯 Kotlin，无 Android UI 依赖。
- 图片读取：ContentResolver + BitmapFactory（后续评估 ImageDecoder / 大图采样）。
- 处理：Dispatchers.Default，禁止主线程执行像素循环。
- 保存：MediaStore，默认 PNG 无损输出。
- 权限：通过系统选择器访问用户主动选择的 URI；不申请广泛存储权限。
- 网络：MVP 不需要 INTERNET 权限。

## 内存风险
Bitmap 解码、源像素数组、输出像素数组及 Gilbert 曲线索引会同时占用内存。需为大图增加尺寸/内存预检、分块或索引压缩优化；当前 MVP 尚未完成大图压力测试。

## 算法接口
`transformPixels(source, width, height, scramble)`：输入 ARGB_8888 像素数组，输出同尺寸数组。UI 与文件 IO 不得进入算法模块。
