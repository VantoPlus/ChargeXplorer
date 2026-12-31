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

[CSV · Import / Export](../CSV.md)

# ChargeXplorer · 按出发时间规划充电

想让电量在明早达到 90%，今晚几点开始充电合适？要花多少钱？从电网获取的电能中，有多少真正存进了电池？

**ChargeXplorer** 可以帮你选择交流充电电流和延迟启动时间。你可以记录交流和直流充电过程，比较费用，估算损耗。手动录入只需一台 Android 设备，无需连接车辆。

## 一夜之间从 70% 充到 90%

距离出发还有 10 小时，但充电器最多只能延迟 4 小时启动。该选多大的电流？

![三档电流对应的启动延迟和预计充电完成时间](../images/plan-zh.png)

在这个例子中，ChargeXplorer 建议选择 **10 A，延迟 4 小时启动**。充电需要 5 小时 34 分钟，距离出发还剩 26 分钟。

还可以比较相邻的两个档位。选 8 A、延迟 3 小时启动，充完电后还有 3 分钟就要出发。选 12 A、延迟 4 小时启动，则能留出 1 小时 22 分钟。

请输入电池和供电参数、每相允许的最大持续电流，以及充电器支持的电流档位和延迟时间。**请自行在充电器上设置电流和定时器。** 应用无法控制充电或检查线路。估算以恒定功率为前提，低温或充电末期功率下降都可能延长充电时间。

## 这次充电花了多少钱？

在 **充电** 页面记录开始和结束时间。即使已经离开充电站，也可以按实际日期和时间补录。

- **有电表读数时**，输入充电前后的读数，差值就是从电网获取的电量。
- **只有收据时**，输入电价和纯电费，扣除停车费等额外费用。例如每千瓦时 0.35 BYN，支付 11.90 BYN 对应 34 千瓦时。

| 充电历史记录 | 单次充电详情 |
|:---:|:---:|
| ![充电历史记录](../images/history-zh.png) | ![单次充电详情](../images/session-zh.png) |

在 **历史记录** 中可按交流（AC）或直流（DC）筛选。可以为每辆车保存不同的电价，也可以只修改某一次充电的价格。

## 电池实际增加了多少电量？

打开一条记录，对比电网供电量与电池储能增量。如果没有电池能量的直接读数，应用会根据荷电状态（SOC）的变化、标称容量和电池健康状态（SOH）估算增量。

12 月 25 日，电表记录的用电量为 **39.26 千瓦时**，电池储能估计增加了 **35.14 千瓦时**。两者相差约 **4.12 千瓦时**，占用电量的 **10.5%**。按每千瓦时 0.35 BYN 计算，本次充电花费 **13.74 BYN**。

每次充电的数据都可以导出为 CSV 文件，方便在电子表格中分析。

## 比较不同充电过程的损耗

在 **分析** 页面，可以按初始电量、室外温度或充电时长比较损耗。每个点代表一次充电，交流和直流充电的结果分别显示。

![已完成的交流与直流充电记录的估算损耗](../images/analysis-zh.png)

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
