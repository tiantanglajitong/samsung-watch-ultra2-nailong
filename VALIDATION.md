# 1.2 制作与检查记录

2026-12-14。已完成本地构建和资源检查。**尚未实机验证**。这里的模拟画面由本工程字体、图标、背景、布局和玻璃参数在电脑上绘制。

## 实际结果

| 项目 | 动画版 | 静态对照版 |
| --- | --- | --- |
| Gradle 构建与 Android Lint | [构建成功](validation/gradle-animated.txt)，[无 Lint 问题](validation/animated/lint.txt) | [构建成功](validation/gradle-static.txt)，[无 Lint 问题](validation/static/lint.txt) |
| Google WFF 2 XML 验证 | [通过](validation/animated/wff.txt) | [通过](validation/static/wff.txt) |
| Google 资源内存检查 | [通过](validation/animated/memory.txt) | [通过](validation/static/memory.txt) |
| apksigner 签名核验 | [v2 通过](validation/animated/signature.txt) | [v2 通过](validation/static/signature.txt)，同一证书 |
| 包内 XML 与验证文件一致，DEX 代码文件数量为零 | [133 个动画，156 项图像及字体引用](validation/animated/apk.json) | [0 个动画，156 项图像及字体引用](validation/static/apk.json) |

使用 [Google 工具](tools/official/PROVENANCE.md) 的 WFF 2 规则。直接对 1.2 的完整资源和 APK 进行检查。命令是 `bash tools/build.sh --static --offline` 和 `bash tools/build.sh --offline`，实际验证参数见 [validate.sh](tools/validate.sh)。开发版构建日志会提示调试模式不做混淆。资源引用由 WFF XML 按名称加载，Android 资源保留规则见 [nailong_keep.xml](app/src/main/res/raw/nailong_keep.xml)。

[官方内存限制](https://developer.android.com/training/wearables/wff/memory-usage) 为亮屏 100 MB、息屏 10 MB。工具按两项上限检查 APK，只报告通过与否。没有把 PNG 压缩大小或预估解码量当成手表实测内存。安装包符合 [WFF 工程配置](https://developer.android.com/training/wearables/wff/setup) 中资源式表盘的要求，应用声明 `hasCode=false`。

## 图形与数据

附件原图实际为 1238 × 1238，工程说明标注为 1254 × 1254。清理后的底图为 1254 × 1254，所有遮罩按成品底图重新定位。保留了人物、黑手套、嘴部、白金光环、中心饰件和五处数据区。每片的矢量边界按位图描绘，光环细扇区有近似。铜缝、眼睛、嘴、微小金饰和纹理高光保留在底图中。

共 133 块玻璃，周期与相位各不相同。编号 1 至 5 为数据区，6 至 17 为奶龙本体，含面部、手套、袖口和装饰。这 17 块的遮罩与动画参数保留 1.1 的设置。编号 18 至 67 为外围和背景，68 至 133 为光环。后两组共 116 块都使用黑色遮罩，全暗时不透明度达到 255，复亮后回到 0，每轮 8.03 至 9.38 秒。金色接缝和轮廓继续保留。

[对比视频](previews/comparison.mp4) 左边是 1.1，右边是 1.2，使用同一段模拟时刻。[画面变化测量](validation/motion-comparison.json) 对两段 24 秒预览分别解码，在圆盘内对相隔一秒的 230 对画面逐像素计算灰度差的绝对值。平均值从 7.18 增至 10.12。这个指标只描述视频的明暗变化，不代表实际屏幕亮度或耗电量。

[逐块核对记录](validation/blackout-video.json) 覆盖新版 240 帧。测量时在不透明区域内缩 1 至 2 像素。编号 102 和 131 的玻璃太小，改取最靠近中心的不透明像素。116 块玻璃的最低平均灰度均不超过 0.57（满值 255），随后都恢复到各自最高灰度的 94% 以上。编码可能造成轻微误差。实际 XML 使用余弦曲线，并将两个端点限制在完全不透明和完全透明，使玻璃能短暂停留在全暗和复亮状态。

[WFF 时间源](https://developer.android.com/reference/wear-os/wff/common/attributes/source-type) 使用当天秒数 `SECONDS_IN_DAY`。每块先乘以每天的整数循环次数，按 86400 取余，再计算余弦目标值。这样无需将毫秒级时间戳转换为大浮点数。每秒目标之间采用 [1 秒线性过渡、10 fps](https://developer.android.com/reference/wear-os/wff/common/transform/animation)。每分钟不重置相位，每天循环整数次，午夜回到相同相位。系统时钟调整、亮屏恢复和硬件实际帧率未测。

[预览视频](previews/glass_24s.mp4) 由 Java2D 与 FFmpeg 7.1 在桌面渲染编码。实际解码为 H.264、960 × 960、24 秒、10 fps、240 帧。示例数字只用于缩略图和预览。实际天气由 WFF 的可用性、天气码和昼夜决定。缓存更新失败会加感叹号，保持与官方数据源约定一致。体感温度为自选短文本槽 1，步数使用系统固定短文本槽 2。未读取任何用户健康数据。

[字体实排记录](validation/visual-metrics.txt) 覆盖全天 1440 种时间。以 480 × 480 圆屏计算，最大息屏非黑像素为 2928 / 180960，约 1.618%，低于 [官方 15% 限制](https://developer.android.com/training/wearables/wff/ambient)。息屏可见字形中心相对圆心最大偏差为横向 1.70、纵向 0.54 设计单位。亮屏和息屏时间均未超出容器。三位心率、99,999 步、-15°C、40°C、104°F 和长天气名称在模拟排版中均能放下。实际手表的字体渲染可能略有不同。

## 还需手表确认

1.2 没有连接手表，设备型号、系统版本、固件、实际刷新频率、体感来源、实机亮度与功耗均未核实。1.0 的模拟器启动未成功，此次没有重新启动模拟器。覆盖升级依据为相同包名、相同签名证书、版本代码从 2 升至 3。以下是手表上的核对方法。

1. 按 [安装说明](README.md) 选择表盘。确认亮屏有五项，首次安装时未选来源的体感温度显示 `--`。选择体感来源后核对显示文本和单位。心率与步数对照系统最新数据。
2. 亮屏观察相邻玻璃 20 至 30 秒，再观察跨分钟和重新唤醒。预期光环和外围的玻璃能各自全暗再亮起，奶龙和数据区不会全黑。
3. 打开 AOD 后等待息屏。预期黑底中央只有时间，冒号常亮。实际功耗和刷新频率需设备测量。
4. 若要对照耗电，两次使用相同的手表亮度、AOD 设置、网络、表盘显示时长与测量时长。分别安装动画版、静态包，记录起止电量、可读取的温度与卡顿情况，完成后装回动画版。短时结果不能推算全天续航。

| 对照 | 时长 | 起止电量 | 温度变化 | 卡顿或异常刷新 |
| --- | --- | --- | --- | --- |
| 动画 | 未测 | 未测 | 未测 | 未测 |
| 静态 | 未测 | 未测 | 未测 | 未测 |
