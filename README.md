# 圣光奶龙 · 彩窗表盘 1.2

**Nailong Stained Glass** 是一款给 Wear OS 5 及以上圆屏手表设计的数字表盘。亮屏时，奶龙身后的光环和外围彩窗逐块变暗、再亮起。息屏后，黑色背景上只留下居中的时间。

**[下载 1.2 动画版 APK（3.1 MB）](https://github.com/tiantanglajitong/samsung-watch-ultra2-nailong/raw/refs/heads/main/dist/Nailong_Stained_Glass_1.2_animated.apk)**　·　[24 秒动画](previews/glass_24s.mp4)　·　[1.1 与 1.2 对比](previews/comparison.mp4)　·　[检查记录](VALIDATION.md)

| 亮屏 | 息屏显示（AOD） |
| :---: | :---: |
| <img src="previews/active.png" alt="亮屏时，奶龙和金色光环位于彩窗中央，周围显示时间、天气、体感温度、心率和步数" width="350"> | <img src="previews/aod.png" alt="息屏时，黑底中央仅显示暖灰色的时间" width="350"> |

图片、视频和表盘列表缩略图使用示例读数。实际表盘从手表系统和选定的数据来源取值。1.2 已通过本地构建、格式、资源内存和签名检查，尚未在手表上验证刷新速度与耗电。

## 1.2 的动画

133 块玻璃各有自己的明暗节奏。与 1.1 相比，能完全变黑再亮起的玻璃从 20 块增至 **116 块**，覆盖光环的 66 块和外围的 50 块。每块约 8 至 9.4 秒完成一轮，亮灭时间相互错开。奶龙本体的 12 块和 5 个数据区只做柔和变化，金色接缝和文字保持稳定。

[查看玻璃分区](artwork/pane_map.png) · [查看长数字排版](previews/fit.png) · [查看动画逐块检查结果](validation/blackout-video.json)

## 用 Android 手机安装

1. 把上方的 **动画版 APK** 下载到手机。日常使用只需要这一个文件。
2. 让手表和手机连接同一个 Wi-Fi，在手表的开发者选项里打开无线调试。打开手机上的 **GeminiMan WearOS Manager**，按提示配对并连接手表。已配对的手表可直接使用当前连接端口。
3. 在手机上点 **WearOS Manager → Applications → Install APK**，选择 `Nailong_Stained_Glass_1.2_animated.apk`，等安装完成。
4. 长按手表当前表盘，进入 **添加表盘**，找到 **Nailong Stained Glass** 并应用。根据系统提示授予所需的健康数据权限。安装完成后可关闭无线调试。

使用本项目原签名的 1.0 或 1.1 可以直接覆盖升级。手表系统菜单名称可能随版本变化。

### 体感温度显示 `--` 怎么办

长按新表盘，进入 **自定义 → 数据组件 → Feels like source**，选择手表天气应用提供的 **体感温度**，然后保存。这是唯一需要自己选来源的区域。

表盘直接显示来源提供的短文本。例如，来源返回 `6°` 就显示 `6°`，返回 `6°C` 就显示 `6°C`。如果手表没有提供体感温度的短文本，表盘会保留 `--`，不会用普通气温代替。

## 表盘数据从哪里来

| 显示位置 | 数据来源 | 没有读数时 |
| --- | --- | --- |
| 左侧时间 | 系统本地时间，固定 24 小时制，小时补零 | 跟随系统 |
| 左下心率 | 系统提供的最近一次有效心率 | 读数小于或等于零时显示 `--`，保留 bpm |
| 右下步数 | 系统步数组件 | 无内容时显示 `--`，实际为零时显示 0 |
| 右上天气 | 系统天气状态，配英文说明和昼夜图标 | 未知时显示 `--`，缓存更新失败时加 `!` |
| 右侧体感温度 | 手动选择的短文本组件 | 未配置或无内容时显示 `--` |

天气和健康数据由系统或相应应用更新。表盘不自行联网或采集传感器数据。若心率或步数为空，先检查手表健康应用中的读数和权限。要使用息屏时间，请在手表设置中开启 **Always On Display**。

## 用电脑安装

如果已在手机上完成安装，可跳过本节。电脑需要 Android 调试工具 ADB。将命令中的地址和端口换成手表无线调试页面显示的值。配对端口和连接端口可能不同。已配对可跳过第一行。

```bash
adb pair WATCH_IP:PAIRING_PORT
adb connect WATCH_IP:CONNECTION_PORT
adb -s WATCH_IP:CONNECTION_PORT install -r dist/Nailong_Stained_Glass_1.2_animated.apk
```

上面的安装命令从工程根目录运行。如果单独下载了 APK，请改用它的实际路径。[静态对照包](dist/comparison/Nailong_Stained_Glass_1.2_static.apk) 用于对比耗电。它与动画版共用包名和签名，两者会相互覆盖。

## 从源码构建

项目使用 Watch Face Format 2（WFF 2），即由系统直接绘制的表盘格式。包名为 `com.nailong.stainedglass`，版本为 `1.2`，版本代码为 `3`。最低系统为 Android API 34。手表端只包含表盘资源，Java 和 Python 工具均在电脑上运行。

准备 JDK 17、Android SDK 35、Build Tools 35.0.0、Bash 和 Python 3.9 或更高版本。设置 `JAVA_HOME` 和 `ANDROID_HOME`，确保能在终端运行 `java` 和 `keytool`。仓库包含 Gradle 8.9 启动脚本，首次构建需要联网下载依赖。

```bash
git clone https://github.com/tiantanglajitong/samsung-watch-ultra2-nailong.git
cd samsung-watch-ultra2-nailong
bash tools/build.sh
```

[构建脚本](tools/build.sh) 会生成表盘 XML，构建并签名 APK，运行 Android Lint 和 [格式、内存、签名与资源检查](tools/validate.sh)。安装包写入 [dist](dist/)，报告写入 [validation](validation/)。使用 `bash tools/build.sh --static` 可生成静态对照版。

**签名与升级**　仓库不含签名私钥。首次构建会在本机生成 `signing/local-debug.keystore`，请自行保管。新密钥签出的 APK 无法覆盖仓库里的原签名版本。后续自行构建时，使用同一把密钥才能直接升级。

## 修改画面

| 想改的内容 | 对应文件 |
| --- | --- |
| 原画与背景 | [参考图](artwork/reference/nailong_stained_glass_radiant_v2.png) · [去除示例文字和图标后的底图](artwork/background_clean.png) |
| 文字、图标的位置和字号 | [480 × 480 布局](artwork/layout.json) · [图标源文件](tools/Icons.java) |
| 彩窗边界与明暗节奏 | [玻璃轮廓](tools/panes.java) · [各块参数](artwork/panes.json) |
| 数据来源、天气和时间 | [数据层](tools/data_layer.py) · [表盘生成脚本](tools/generate_watchface.py) · [生成的 XML](app/src/main/res/raw/watchface.xml) |

只改布局或玻璃参数时，运行下面两行即可。若修改轮廓或图标，先运行 `java -Djava.awt.headless=true tools/panes.java` 或 `java -Djava.awt.headless=true tools/Icons.java`。重新生成轮廓会覆盖 `panes.json`。

```bash
python3 tools/preview.py
bash tools/build.sh
```

导出视频时，将第一行改为 `python3 tools/preview.py /path/to/ffmpeg`，需要支持 libx264 的 FFmpeg。

时间采用 Pirata One，其他文字采用 Barlow Semi Condensed。详见 [字体来源与许可](licenses/FONTS.md)、[Google 验证工具来源](tools/official/PROVENANCE.md) 和 [文件校验清单](SHA256SUMS.txt)。这是个人制作的非官方表盘。角色和美术素材的权利归各自权利人所有。
