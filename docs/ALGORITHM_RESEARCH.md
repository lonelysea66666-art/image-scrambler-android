# 算法研究与兼容性

## 当前实现：PicEncrypt TomatoScramble 兼容移植

已核对上游源码：
- https://github.com/jiarandiana0307/PicEncrypt/blob/main/app/src/main/java/com/example/picencrypt/utils/TomatoScramble.java
- https://github.com/jiarandiana0307/PicEncrypt/blob/main/app/src/main/java/com/example/picencrypt/MainActivity.kt

上游 TomatoScramble 的规则：
- Gilbert 曲线遍历任意宽高矩形。
- offset = round(((sqrt(5)-1)/2) * pixelCount * key)。
- key 默认值为 1；有效范围 0 < key <= 1.618。
- encrypt: output[curve[(i+offset) mod N]] = input[curve[i]]。
- decrypt: output[curve[i]] = input[curve[(i+offset) mod N]]。

本项目 v0.2 将 key 暴露到 UI，默认 1.0，并提供 0.666、0.618、1.618 快捷值。offset 使用 floor(x+0.5)，与 Java Math.round 对正数一致。

## 兼容性边界
- 必须保持原始宽高；裁剪、旋转、缩放会改变曲线映射。
- 不同 key 生成的结果不同，解混淆必须使用相同 key。
- 其他算法（块、行像素、逐像素、PicEncrypt 行/行列）不属于 Tomato 算法，不能用 Tomato 解混淆。
- JPEG/WebP 有损压缩不会改变宽高时，位置映射仍可能正确，但颜色值已被改写，会表现为噪点/模糊。
- 若图片经过平台缩放、裁剪、贴水印或二次编辑，像素位置对应关系被破坏，通常无法通过算法恢复。

## 批量处理
v0.2 支持一次选择多张图片、逐张执行相同 key 的批量混淆/解混淆、逐张状态反馈及批量 PNG 保存。每张图保持原始像素尺寸，超过 8MP 的图片暂时拒绝处理，避免静默缩小破坏映射。

## 后续
- 继续构建上游 golden vectors，进行逐像素交叉测试。
- 对网络样本统计尺寸、格式、压缩及 key 匹配情况。
- 研究多算法识别；不承诺对未知算法或未知 key 自动识别。
