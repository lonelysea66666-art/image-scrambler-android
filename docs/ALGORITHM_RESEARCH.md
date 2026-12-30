# 算法研究记录

## 当前候选方案
公开 Web 项目 iris10086/pic-scramble 的 README 描述：
1. 使用 Gilbert generalized Hilbert curve 遍历任意宽高矩形网格。
2. 计算 `offset = round((sqrt(5)-1)/2 * width * height)`。
3. 混淆：`dst[curve[(i+offset)%N]] = src[curve[i]]`。
4. 解混淆：`dst[curve[i]] = src[curve[(i+offset)%N]]`。

参考：
- https://github.com/iris10086/pic-scramble
- https://github.com/jiarandiana0307/PicEncrypt
- https://xfqtphx.netlify.app/

## 重要区别
jiarandiana0307/PicEncrypt 的 README 明确列出“小番茄图片混淆”作为六种算法之一，密钥范围为大于 0、小于 1.618；而上述 Web 单页实现的 README 描述的是无额外密钥的固定黄金比例偏移。两者不能仅凭名称认定参数完全相同。

## 当前实现状态
已将 Web README 描述的 Gilbert + 固定黄金比例偏移方案移植为 Kotlin。当前仅证明本实现的曲线覆盖和正逆变换互逆（单元测试待 CI 实际执行）。尚未完成与上游参考实现的 golden-vector 对照，因此不得标记为“已确认完全兼容小番茄全部版本”。

## 下一步
- 抽取上游 index.html 的 Gilbert 生成和像素映射逻辑建立 golden vectors。
- 验证 Math.round 与 Kotlin rounding 行为一致（非负数时采用 floor(x+0.5)）。
- 对照 alpha 通道、图片方向、编码行为。
- 验证 PicEncrypt Android 项目实际所用小番茄算法分支和密钥默认值。
- 分清无损 PNG 往返与 JPEG 压缩后近似恢复。
