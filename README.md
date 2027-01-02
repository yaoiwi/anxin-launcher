<h1 align="center"><img src="docs/logo-256.png" alt="安心桌面" width="96" /><br/>安心桌面 AnxinLauncher</h1>

<p align="center">大磁贴长辈桌面：看得清、点得准、打得通</p>
<p align="center">无 root、无 Xposed、默认不联网的纯本地开源 Android 桌面</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Compose-1.12-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Compose" />
  <img src="https://img.shields.io/badge/Miuix-0.9.4-FF6B00?style=flat-square" alt="Miuix" />
  <img src="https://img.shields.io/github/v/release/yaoiwi/anxin-launcher?style=flat-square&label=Release" alt="Release" />
  <img src="https://img.shields.io/badge/License-GPL--3.0-blue?style=flat-square" alt="License" />
</p>

---

## ✨ 功能与特色

**功能**

- **磁贴桌面**：Windows 磁贴 / 客厅大屏 / 简约卡片三套主题（客厅大屏：客厅大屏风格，深色底 + 彩色圆角大块（手机 2 列 / 平板 4 列）、白色实心图标，标签常驻块下方，长按可换色改名）；Windows 磁贴顶部固定大时钟、磁贴大小可调，动态轮播未接来电、家人姓名、下次吃药
- **打电话**：内置通讯录、大按键拨号盘（按键语音报号）、一键直拨家人、双卡可选、挂断自动回桌面；家人页和「打电话 → 联系人」都和微信通话一样先选「打语音 / 打视频」——默认打语音；选「打视频」拨出后，无障碍会在系统通话界面自动点一次「视频通话」（需开启「安心桌面通话助手」无障碍，双方都支持运营商视频通话；点不到或超时继续普通语音通话）
- **微信**：「微信通话」磁贴一键直拨家人语音/视频（可选无障碍服务代点，兼容微信 8.0.52+）；微信扫一扫、收付款码磁贴（扫一扫、付款码用微信快捷方式启动参数直达；微信收款码用同一启动参数直达「收付款」页后自动点一次「二维码收款」；支付宝收款码/付款码走 scheme 参数直达；无障碍仅作监看与兜底）；微信来电只认家人名单自动接听
- **家人与求助**：家人来电语音播报姓名；家人以外的来电若已授权通讯录，则报出通讯录联系人姓名，只有通讯录外的号码才提醒「陌生号码，请小心」（不授权通讯录时，非家人均按陌生号码提醒）；紧急求助长按进入，先主动取一次当前位置（最多 8 秒，含 GPS 精确定位，窗口期内自动挑精度最高的结果）再自动给家人发位置短信（信息卡填了血型/过敏/病史的附「急救信息」摘要），拿不到再回落最后已知位置 / 紧急信息卡住址
- **提醒**：吃药/日程锁屏全屏大字提醒，没确认每 10 分钟再响；到点语音播报、夜间勿扰（22:00–07:00）；「发一条测试提醒」可当场自检通知/全屏/震动/播报，开机、改时间、换时区、覆盖升级后自动重排全部闹钟，关键链路写入可导出日志
- **实用磁贴**：天气（开启天气后：明天最低温比今天低 5 度及以上提醒添衣、明天最高温 35 度及以上提醒防暑，横幅加语音各一天最多一次）、手电筒、夜灯、微信/支付宝收款码、付款码、扫一扫、亮度、未接来电（按系统通话记录只提示真正没接、没回拨的，已接不显示）、紧急信息卡（住址/血型/病史）、农历
- **子女设置**：首次使用集中罗列全部所需权限（可一次允许或逐项允许，特殊权限按需单独开启）、7 步向导、一键体检、Miuix 纯色底部导航栏（常用 / 界面 / 提醒 / 联系 / 更多；「联系」含家人、通话与微信、远程看护，全宽等分大间距 + 浅灰选中块 + 点击震动，搜索时跨全部组过滤）、设置搜索、PIN 防误改、配置一键备份/恢复（可选口令加密，含桌面磁贴/家人/提醒、界面偏好、双开记忆、消息推送通道与自动报平安设置）、「关于」页（作者 / 项目主页 / 检查更新 / 问题反馈 / 开源项目与许可 / 使用说明 / 更新日志 / 隐私政策）
- **消息推送（多渠道）**（可选，默认关）：支持 PushPlus、Bark、企业微信机器人、钉钉机器人、飞书机器人、Server酱、Telegram 和自定义 Webhook 八种通道，可同时启用多个，配置只保存在本机。报平安 / 每日自动报平安会把所有已启用推送通道同时发送，任一通道成功就不再发短信，全部失败才回落短信；紧急求助一旦触发，短信与所有已启用推送通道同时发送、互不等待，任一通道失败不影响其它通道。设置页可展开每个通道配置并单独发送测试消息验证
- **每日自动报平安**（可选，默认关）：每天固定时间（默认 20:00，可改）自动给家人发报平安，内容与家人发「报平安」指令的回复一致，不用家人每天问；接收人与紧急短信接收人共用
- **一键自检**：紧急求助 / 报平安 / 自动报平安三条短信链路的开关、权限、接收人状态与短信内容预览收在一个弹窗，只检查不发送
- **短信报平安 / 找手机 / 远程留言**（可选）：家人发「报平安」自动回复电量、充电状态、今天吃药确认情况与**当前位置**（不附家庭住址，位置只通过回复短信发给家人，不联网、不持续定位）；发「找手机」全屏响铃亮屏；发「#留言 内容」（≤50 字）把大字公告贴到长辈桌面顶部，点「知道了」或 72 小时后消失，并自动回执「已显示在桌面上」确认送达。只认家人号码，正文只存本机

**特色**

- 纯本地运行：默认不联网、不上传，数据留在手机里；只有子女手动开启天气并选城市后才请求 Open-Meteo 公共天气接口；可选的「消息推送」开启并配置通道后，报平安正文与求助正文经所选推送服务（Bark / 企业微信 / 钉钉 / 飞书 / Server酱 / PushPlus / Telegram / 自定义 Webhook）中转给家人
- 权限清晰可控：首次使用集中列出运行时权限与特殊授权及用途，可一次允许、逐项允许或拒绝；通讯录只在打开内置通讯录时按需申请，不影响打电话、微信、家人等基础功能
- 会说话：语音播报贯穿通话与提醒（提醒到点、来电播报、陌生来电提醒、低电量提醒），长辈看不清也能用
- 防误触：关键操作二次确认，磁贴 800ms 连点防抖（老人手抖连点不会重复启动/连开连关），双开应用选一次记住，以后直达（MIUI / HyperOS 弹出的系统双开选择框，开启无障碍后会按记忆自动点选）；付款码磁贴只通过启动参数 / scheme 直达并提示确认金额，不自动点按支付界面；微信收款码必须看到收款码页专属文案才报成功，不会停在付款码页误报
- 平板适配：手机（sw < 600dp）锁竖屏保持原布局；平板 / 折叠屏展开支持横屏，桌面三套主题按宽度动态加列（Windows 磁贴 4→6/8 列、客厅大屏 2→4 列、简约卡片 2→3/4 列）且单格不小于适老下限，设置表单与弹窗居中限宽不横向拉长
- 轻量干净：APK 约 1.9 MiB（R8 压缩后），GPL-3.0 开源，无广告无推荐

---

## 📖 快速上手

1. 到 [Release](https://github.com/yaoiwi/anxin-launcher/releases/latest) 下载最新版 `anxin-launcher-x.y.z-release-signed.apk` 安装（**覆盖安装即可，设置会保留**；若之前装的是 v0.15.53 及更早的 debug 签名测试包，需先卸载一次再装 release 签名版，建议先导出备份）。
2. 首次进入桌面会集中列出所需权限，请子女按用途一次允许或逐项允许（通知、定位、短信等均可拒绝，不影响基础功能）；特殊权限与保活按需单独开启。随后可打开「安心桌面」（子女设置），按 7 步向导配齐：**保活 → 默认桌面 → 家人 → 磁贴 → PIN**，可随时跳过。
3. 「桌面 → 设为默认桌面」；「管理家人」添加家人（人数不限，走系统通讯录选择器，**免通讯录权限**）；「管理桌面磁贴」按习惯挑卡片（默认六项：**微信通话、抖音、家人、打电话、微信扫一扫、支付宝扫一扫**）。
   > 部分手机在切换默认桌面后会把全面屏手势恢复成三键导航键，这是系统在更换默认桌面时的固定行为，与本应用无关。想用手势导航可在「系统设置 → 导航方式 / 手势导航」里改回，但再次切换桌面可能仍会被系统重置；对长辈而言三键导航更防误触，也可直接保留。
4. 可选：设置吃药提醒、开启「安心桌面通话助手」（无障碍服务，Android 13+ 侧载需先在应用详情里「允许受限设置」）、填写紧急信息卡；安卓 14+ 建议到系统「特殊应用权限 → 全屏通知」允许安心桌面（设置页「权限管理 / 保持运行」都有一键直达），否则提醒只显示通知栏横幅。

**主要权限**

| 权限 | 用途 |
| --- | --- |
| 拨打电话 / 电话状态 / 通话记录 | 直拨家人、双卡选卡、未接提醒与来电播报 |
| 通知（Android 13+）/ 全屏通知（Android 14+） | 吃药、日程锁屏全屏大字提醒；全屏通知被关闭时降级为通知栏横幅 |
| 通讯录（可选） | 仅「打电话」内置通讯录页按需申请，实时读取不落库；授权后家人以外的来电也能报出通讯录联系人姓名，不授权也能用系统选人（非家人来电按陌生号码提醒） |
| 短信 / 位置（含精确定位） | 紧急求助主动取当前位置并发位置短信（含 GPS 精确定位，精度优先）；报平安主动取一次当前位置（不附家庭住址、不后台跟踪），均可选 |
| 忽略电池优化 / 修改系统设置 / 通知使用权 / 无障碍服务 | 保活、亮度磁贴、短信报平安找手机、安心桌面通话助手（均可选） |

不申请存储权限；通讯录权限只在「打电话」内置通讯录页按需申请，可拒绝；除手动开启可选天气外不联网。

> ⚠️ **微信自动拨号依赖无障碍代点微信界面**，微信没有公开接口，社区项目实测曾有账号收到风控警示。只在本机前台代点可见按钮、不修改微信、不联网，但请先少量试用；担心的话用普通「微信」磁贴由老人自己点。
>
> 手电筒、提醒等不依赖无障碍。遇到问题可到「长辈辅助 → 运行日志」导出日志，或提交 [Issue](https://github.com/yaoiwi/anxin-launcher/issues)。

---

## 🔨 构建

需要 JDK 17+ 与 Android SDK 36：

```bash
./gradlew :app:test            # 389 项纯逻辑 JVM 单测（Debug / Release 各跑一遍）
./gradlew :app:lintDebug       # Lint：0 error / 0 warning
./gradlew :app:assembleRelease # 产物：app/build/outputs/apk/release/app-release.apk
```

仓库已配置 GitHub Actions（`.github/workflows/ci.yml`）：每次推送自动跑 Debug / Release 单测、Lint 与 Release 构建；打 `v*` 标签时自动发布 GitHub Release 并上传 `anxin-launcher-<版本>-release-signed.apk`。

**发布签名**：CI 从仓库 Secrets 读取 `KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD` 解码并签名，同时用 `apksigner` 打印证书指纹；本地构建可用 `keystore.properties` 或同名环境变量。四项均未配置时回落 debug 签名，正式发版请保持同一 keystore 以便覆盖升级。

---

## 🙏 开源致谢

设置页「关于 → 开源致谢」可逐项查看全部项目。

**直接使用**：[Phosphor Icons](https://phosphoricons.com/)（客厅大屏主题图标，MIT）、[Lawnicons](https://github.com/LawnchairLauncher/lawnicons)（Windows 磁贴主题图标，Apache-2.0）、[Simple Icons](https://github.com/simple-icons/simple-icons)（常用应用官方标志，CC0-1.0）、[Open-Meteo](https://open-meteo.com/)（天气数据，CC BY 4.0）、[Miuix](https://github.com/compose-miuix-ui/miuix)（含 miuix-icons 官方图标）、[Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform)、[AndroidX](https://github.com/androidx/androidx)、[Kotlin](https://github.com/JetBrains/kotlin)、[JSON-java](https://github.com/stleary/JSON-java)、[JUnit 4](https://github.com/junit-team/junit4)、[Gradle](https://github.com/gradle/gradle)、[Android Gradle Plugin](https://android.googlesource.com/platform/tools/base/)

**参考与借鉴**：[奶奶的家](https://github.com/Yangxbao/grandma-home)、[MoreTalk](https://github.com/su-Insight/moretalk)、[Assists](https://github.com/pppscn/Assists)、[QuickWeChatCall](https://github.com/ydfq25/QuickWeChatCall2)、[ElderPhone](https://github.com/sheep0516/ElderPhone)、[wechat_video_call](https://github.com/davidche1116/wechat_video_call)、[乐龄桌面](https://github.com/Safphere/leling-launcher)、[银杏 OldLauncher](https://github.com/bjfwan/yinxing)、[BaldPhone](https://github.com/UriahShaulMandel/BaldPhone)、[Senioren Launcher](https://github.com/cma58/senioren-launcher)、[VpnAutoSwitch](https://github.com/yaoiwi/VpnAutoSwitch)、[Material Design 3](https://github.com/material-components/material-components-android)

感谢以上项目作者与社区的无私分享。

---

## ⚠️ 名称与商标

「安心桌面」名称与图标属于本项目的商标性标识，不随代码的 GPL-3.0 许可授权；二次分发请改名，以免与官方版本混淆。

---

## 📄 许可证

本项目代码基于 [GPL-3.0](LICENSE) 开源，欢迎提交 Issue 与 Pull Request。版本要点见 [CHANGELOG.md](CHANGELOG.md)；内嵌图标、天气数据与第三方依赖的许可证、署名与商标说明见 [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md)；权限用途、数据流向与商店审核问答见 [COMPLIANCE.md](COMPLIANCE.md)。

<p align="center">Made with ❤️ for the elders</p>

<p align="center">
  <a href="https://github.com/yaoiwi/anxin-launcher/stargazers">
    <img src="https://img.shields.io/github/stars/yaoiwi/anxin-launcher?style=social" alt="Stars" />
  </a>
</p>
