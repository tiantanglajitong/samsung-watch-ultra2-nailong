# 官方工具来源

- 源码：https://github.com/google/watchface
- 下载日期：2026-12-10（北京时间）
- 源码 commit：`111c649240761936879f559d4b55effbcf631696`
- `wff-validator.jar`：在 `third_party/wff` 执行 `./gradlew :specification:validator:executable-jar --no-daemon`。
- `memory-footprint.jar`：在 `play-validations` 执行 `./gradlew :memory-footprint:executable-jar --no-daemon`。
- 使用原始官方源码构建，没有修改规则或放宽验证条件。
- 工具支持最高 WFF 5；本项目明确按 WFF 2 检查。
- 官方 XML 工具在验证失败时也可能返回退出码 0。因此 `tools/validate.sh` 还会检查日志中的 PASSED / FAILED。
- 许可证见同目录 `LICENSE.txt`（Apache 2.0）；依赖许可证包含在 JAR 中。
