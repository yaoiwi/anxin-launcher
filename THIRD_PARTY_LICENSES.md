# 第三方许可证与署名

本项目（安心桌面 / AnxinLauncher）整体以 [GPL-3.0](LICENSE) 开源。下列第三方素材与依赖保留其原作者的权利，按各自的许可证分发。应用内「设置 → 关于 → 开源致谢」同步列出来源与链接。

## 内嵌素材

### Phosphor Icons（客厅大屏主题图标）

- 来源：<https://phosphoricons.com/>（`@phosphor-icons/core` Fill 字重，22 个图标）
- 许可证：MIT
- 用途：客厅大屏主题的内置动作图标（电话、家人、扫码、付款码等），路径数据已归一化到 256×256 画布

```text
MIT License

Copyright (c) Phosphor Icons

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

### Lawnicons（Windows 磁贴主题图标）

- 来源：<https://github.com/LawnchairLauncher/lawnicons>
- 许可证：Apache License 2.0（全文见 <https://www.apache.org/licenses/LICENSE-2.0>）
- 版权归属：Lawnicons / Lawnchair Launcher 贡献者
- 用途：Windows 磁贴主题的应用图标与系统动作图标（192×192 原 SVG 归一化到 24×24 坐标绘制，未修改图形语义）
- 说明：本项目按 Apache-2.0 第 4 条保留版权与许可声明；未包含原项目的 NOTICE 文件（原仓库未提供单独的 NOTICE）

### Simple Icons（应用官方标志）

- 来源：<https://github.com/simple-icons/simple-icons>
- 许可证：CC0-1.0（公有领域贡献，无署名义务，此处仍致谢）
- 用途：微信、QQ、支付宝、淘宝、哔哩哔哩等常用应用官方标志的 24×24 SVG 路径（画布空格规范化）
- 商标提示：品牌标志的商标权归各品牌方所有，本项目仅在桌面磁贴中用于指示对应应用，不代表与品牌方存在关联或获得背书

## 数据服务

### Open-Meteo（天气数据）

- 来源：<https://open-meteo.com/>
- 许可证：CC BY 4.0（非商业免费接口）
- 署名：Weather data by [Open-Meteo.com](https://open-meteo.com/)
- 说明：仅当用户在设置中手动开启天气并选择城市后，才按城市中心经纬度请求实况与高低温数据；数据未修改，不上传任何个人信息

## 开源依赖（通过 Gradle 引入）

| 组件 | 许可证 | 主页 |
| --- | --- | --- |
| Miuix / miuix-icons | Apache-2.0 | <https://github.com/compose-miuix-ui/miuix> |
| Jetpack Compose / Compose Multiplatform | Apache-2.0 | <https://github.com/JetBrains/compose-multiplatform> |
| AndroidX（Activity Compose / Core / Lifecycle 等） | Apache-2.0 | <https://github.com/androidx/androidx> |
| Kotlin 标准库与编译器插件 | Apache-2.0 | <https://github.com/JetBrains/kotlin> |
| JSON-java（org.json） | Public Domain | <https://github.com/stleary/JSON-java> |
| JUnit 4（仅测试） | EPL-1.0 | <https://github.com/junit-team/junit4> |
| Gradle（仅构建） | Apache-2.0 | <https://github.com/gradle/gradle> |
| Android Gradle Plugin（仅构建） | Apache-2.0 | <https://android.googlesource.com/platform/tools/base/> |

## 参考与借鉴（仅设计思路 / 交互参考，未复制代码）

- [奶奶的家 Grandma Home](https://github.com/Yangxbao/grandma-home)（MIT）
- [MoreTalk](https://github.com/su-Insight/moretalk)（MIT）
- [Assists](https://github.com/pppscn/Assists)（未声明许可证，仅参考思路）
- [QuickWeChatCall](https://github.com/ydfq25/QuickWeChatCall2)（MIT）
- [ElderPhone 家人电话](https://github.com/sheep0516/ElderPhone)（未声明许可证，仅参考思路）
- [wechat_video_call](https://github.com/davidche1116/wechat_video_call)（MIT）
- [乐龄桌面 LeLing Launcher](https://github.com/Safphere/leling-launcher)（Apache-2.0）
- [银杏 OldLauncher](https://github.com/bjfwan/yinxing)（GPL-3.0）
- [BaldPhone](https://github.com/UriahShaulMandel/BaldPhone)（Apache-2.0）
- [Senioren Launcher](https://github.com/cma58/senioren-launcher)（GPL-3.0）
- [VpnAutoSwitch](https://github.com/yaoiwi/VpnAutoSwitch)（Apache-2.0，作者本人项目）
- [Material Design 3](https://github.com/material-components/material-components-android)（Apache-2.0）
