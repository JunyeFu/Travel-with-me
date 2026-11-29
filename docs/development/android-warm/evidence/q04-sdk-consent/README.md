# #59 高德 SDK 授权与撤回

地图和应用绑定页共用一份版本化的授权选择。已有 SDK Key 的升级用户先看到用途和高德隐私权政策。拒绝后行程仍可使用，用户可以在地图上重新启用，也可在绑定信息页撤回。撤回先阻止新的 SDK 鉴权和地图初始化，保存并回读后显示关闭状态。

地图的首次说明和关闭状态都保持背包浮在地图左下角，并保留地点卡。绑定页在发起鉴权前显示同一披露，结果回到应用绑定页。从绑定页打开地图可分别进入已启用、已关闭或首次说明。Figma 已检查按钮绑定和截图。

[Figma 授权页面](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=889-7364) · [应用绑定信息](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=279-7149) · [高德 SDK 隐私接口](https://lbs.amap.com/api/maps-sdk-for-android/guide/create-project/dev-attention)

## 调试候选验收

APK `1ce4d4c5be3f2308b612335c49cea17750331242a5f90002994d40c790eace5c`。

- vivo Android 14 保留已有 Key 覆盖安装，首次仍显示说明。拒绝后行程可用，冷启动仍是关闭。明确同意后地图出图，冷启动仍显示道路、地名和高德标识。[首次说明](vivo/01-old-key-upgrade-prompts.png) · [同意后冷启动实拍](vivo/06-allowed-after-cold-open.png)
- 在绑定页撤回并紧接着点击验证。界面没有进入验证或显示成功，后续验证重新弹出授权说明。撤回后地图关闭，冷启动仍关闭。重新「同意并验证」在绑定页收到高德真实结果 1000。加密凭据文件的 SHA-256 前后一致，复验结束后恢复原 APK 和应用文件。[重新要求授权](vivo/08-verification-regated.png) · [撤回后冷启动](vivo/10-withdrawal-persists-after-cold-open.png) · [鉴权结果](vivo/12-native-authorization-code-1000.png)
- Android 15 模拟器 320dp／200% 使用 QA 脚本预填测试 Key。脚本保存回读后，地图与验证入口均继续要求明确授权。实测在地图说明区域滚动并拒绝、从绑定页打开验证说明并拒绝回原页。大字下标题以「高德地图」「隐私说明」分行，两个操作仍可点击。[地图说明](narrow/prefill-still-prompts.png) · [地图拒绝后](narrow/narrow-declined.png) · [大字鉴权弹窗](narrow/narrow-verification-dialog.png)

[两台设备的验收记录与截图摘要](verification.json)

## 同一调试包的相册权限边界

- Android 8.0／API 26 使用实际系统权限对话框。先取消应用说明，再明确拒绝系统请求，两次均未写入相册。重新允许后保存成功，读回的 900 × 2080 PNG 与预览原件逐字节一致。[权限对话框](album/api26-permission.png) · [拒绝提示](album/api26-denied.png) · [记录](album/api26.json)
- Android 11／API 30 进入相同预览并保存，未触发旧版存储授权，保存后的 PNG 与预览原件逐字节一致。[保存回执](album/api30-saved.png) · [记录](album/api30.json)

两台模拟器均以只读副本启动。APK SHA-256 与本页 vivo 和大字验证相同。

[Figma 地图首次说明截图](figma/figma-map-disclosure.png) · [Figma 地图关闭截图](figma/figma-map-disabled.png) · [Figma 绑定页鉴权前弹窗](figma/figma-sdk-disclosure.png)

## 构建和发行检查

- `:assembleDebug --offline` 与 `:packageRelease --offline` 成功。Release 产物为未签名检查件。标准 `:assembleRelease` 的 lint 依赖从 Google Maven 下载超时。
- Release 检查件 `4ed462d64496b008be305ee61f7f56ce61b06a4d7f9be0bf73a1e27a47c32803`。回读 APK，包名 `me.travel.journal`，最低 API 26、目标 API 34。无定位权限声明。旧版相册存储权限限制到 API 28。签名验证确认无签名。DEX 和资产列表未发现测试预填入口及随包凭据。
- 正式回执仍需同一签名发行包、产品隐私披露、适用系统的权限允许／拒绝／取消、选图、文件授权、相册与外部交接。此前 #90 的分版本模拟器证据以各自原候选为准。

[权限原卡 #59](https://github.com/JunyeFu/Travel-with-me/issues/59) · [最终交付 #42](https://github.com/JunyeFu/Travel-with-me/issues/42)
