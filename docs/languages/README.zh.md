<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="../../app/branding/ChargeXplorer-on-dark.png">
    <img src="../../app/branding/ChargeXplorer-on-light.png" alt="VantoPlus 出品的 ChargeXplorer" width="535">
  </picture>
</p>

<p align="center">
  <a href="https://github.com/VantoPlus/ChargeXplorer/releases"><img src="../images/download-zh.svg" width="365" alt="下载 ChargeXplorer 0.9.0"></a><br>
  <strong>Public Preview · Android 8.0 及以上版本 · APK</strong><br>
  支持 9 种语言 · 可离线使用 · <a href="../../LICENSE">MIT 许可证</a>
</p>

🌐 [English](../../README.md) · [Deutsch](README.de.md) · [Français](README.fr.md) · [Español](README.es.md) · [Português](README.pt.md) · [Русский](README.ru.md) · **简体中文** · [한국어](README.ko.md) · [日本語](README.ja.md)

**0.9.0** · 更新前请导出全部历史记录。旧版无法读取新记录。可在 ⓘ 中检查更新。车辆连接功能仍处于实验阶段。

[CSV · Import / Export](../CSV.md)

# ChargeXplorer · 按出发时间规划充电

想让电量在明早达到 90%，今晚几点开始充电合适？要花多少钱？从电网获取的电能中，有多少真正存进了电池？

**ChargeXplorer** 可以帮你选择交流充电电流和延迟启动时间。你可以记录交流和直流充电过程，比较费用，估算损耗。手动录入只需一台 Android 设备，无需连接车辆。

## 十小时内从 70% 充到 90%

距离出发还有 10 小时，要从 70% 充到 90%，应选择多大电流？

![十小时内从 70% 充到 90%](../images/plan-zh.png)

立即开始充电时，使用 **6 A** 约需 9 小时 28 分钟，使用 **8 A** 约需 7 小时 6 分钟。本例采用 60 千瓦时的标称容量、98% 的电池健康度（SOH）和 10% 的损耗。

请输入电池和供电参数、每相允许的最大持续电流，以及充电器支持的电流档位和延迟时间。**请自行在充电器上设置电流和定时器。** 应用无法控制充电或检查线路。估算以恒定功率为前提，低温或充电末期功率下降都可能延长充电时间。

## 这次充电花了多少钱？

在 **充电** 页面记录开始和结束时间。即使已经离开充电站，也可以按实际日期和时间补录。

- **有电表读数时**，输入充电前后的读数，差值就是从电网获取的电量。
- **只有收据时**，输入电价和纯电费，扣除停车费等额外费用。例如每千瓦时 0.35 BYN，支付 11.90 BYN 对应 34 千瓦时。

## 4 度电损失在哪里？

*ChargeXplorer 0.9.0 在 Android 12L 上的实际截图，使用示例数据。*

选择交流（AC）或直流（DC），再选择充电地点。在家充电时，记录充电前后的电表读数，有条件时也记录充电桩的输出电量。在公共充电桩充电时，输入账单上的电量。此时无法得知电网侧的损耗。

![选择充电类型](../images/types-zh.png)

家用电表显示用电 40 千瓦时，充电桩输出 38 千瓦时，车辆显示电池增加了 36 千瓦时。从电表到充电桩输出端损失了 2 千瓦时，从输出端到电池又损失了 2 千瓦时。总损耗为 4 千瓦时，占用电量的 10%。

![充电汇总](../images/losses-zh.png)

为什么第二列的数值不同？电池标称容量为 60 千瓦时，健康度（SOH）为 98%，电量（SOC）从 20% 升至 80%，估算增加了 35.28 千瓦时。可将其与车辆读数对比。各阶段的损耗率均以该阶段的输入电量为基准。

**历史记录 · 编辑**

在历史记录中修正读数，保存前对比重新计算的结果。按充电类型或时间段筛选后可导出 CSV。导入预览会显示将跳过的重复记录数。

![交流和直流充电历史](../images/history-zh.png)

在 **历史记录** 中可按交流（AC）或直流（DC）筛选。可以为每辆车保存不同的电价，也可以只修改某一次充电的价格。

## 比较不同充电过程的损耗

比较所选充电记录的能耗和损耗。各阶段的统计只包含具备相应读数的记录。

![比较所选充电记录的能耗和损耗。各阶段的统计只包含具备相应读数的记录。](../images/analysis-zh.png)

*截图中的数据和电价仅供演示。*

## 首次使用

1. 从 [Releases](https://github.com/VantoPlus/ChargeXplorer/releases) 下载 APK，安装到 Android 8.0 或更高版本的设备上。
2. 首次启动时，选择 **Settings → Language → 简体中文**。
3. 在设置中选择车辆、货币和电价。货币仅用作标记，应用不会换算汇率。
4. 打开 **电流计算** 规划充电，或在 **充电** 中新建记录。

## 数据与权限

车辆配置和充电记录保存在本机。可以开启通知，方便返回尚未结束的充电记录。网络权限用于通过可选的本地 ADB 连接读取数据。

**ADB 是实验性功能。** 请仅在车辆停稳且获得车主许可时使用。与具体车型及固件版本的兼容性尚未确认。

分享 CSV 文件和诊断报告前，请先检查内容。文件可能包含里程、充电历史、付款信息和设备详情。在 Android 10 及以上版本中，生成诊断报告时可能会自动在下载文件夹中保存一份副本。

---

[构建与测试](../../README.md#build-and-test) · [MIT 许可证](../../LICENSE) · [图形资源使用条款](../../app/BRANDING.md) · **VantoPlus**
