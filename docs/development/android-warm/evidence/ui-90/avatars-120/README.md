# #120 助手和我的头像验收

从探索的「助手设置」分别进入助手和我的头像，实测系统照片选择、取消、方形裁剪、90° 旋转、圆形预览、重新调整、退出和应用。Android 15 模拟器使用 360dp／100% 和 320dp／200% 两档。各用同一个 APK 和两张专用样图完成两类角色的全流程。

- 两处取消保持原资料文件字节一致。确认只替换当前角色的头像，两类姓名、对方头像和气泡偏好均保持原值。
- 强制停止后重开，两个头像的已保存图片仍与应用时一致。测试完成后已恢复原模拟器资料与工作区。
- Kotlin 的确认按钮明确显示实际目标。APK SHA-256 为 `ea65534d6e591373b0f40f46fc25f7a827844b516c0fcc82b6e604614e911f31`。构建源 `903a2dd25c6d6113c794fa45eebbbcd6ce36fcf3`，GitHub 候选与构建源的 Git tree 相同。[GitHub 候选](https://github.com/JunyeFu/Travel-with-me/commit/9fec15130d0352b93c0f3ac447a8d79f176044d7) · [CI](https://github.com/JunyeFu/Travel-with-me/actions/runs/46096158667)

| 证据 | 360dp／100% | 320dp／200% |
| --- | --- | --- |
| 系统照片页 | [助手](360-100/assistant-02-system-gallery.png) · [我](360-100/user-02-system-gallery.png) | [助手](320-200/assistant-02-system-gallery.png) · [我](320-200/user-02-system-gallery.png) |
| 方形裁剪 | [助手](360-100/assistant-03-square-crop.png) · [我](360-100/user-03-square-crop.png) | [助手](320-200/assistant-03-square-crop.png) · [我](320-200/user-03-square-crop.png) |
| 明确确认对象 | [助手](360-100/assistant-05-explicit-apply.png) · [我](360-100/user-05-explicit-apply.png) | [助手](320-200/assistant-05-explicit-apply.png) · [我](320-200/user-05-explicit-apply.png) |
| 重开后头像 | [助手](360-100/assistant-07-after-cold-start.png) · [我](360-100/user-07-after-cold-start.png) | [助手](320-200/assistant-07-after-cold-start.png) · [我](320-200/user-07-after-cold-start.png) |
| 验收记录 | [操作结果](360-100/records.json) | [操作结果](320-200/records.json) |

Figma 演示从探索首页进入两类角色。选图取消回原头像层，重新调整回到裁剪，确认返回角色头像，随后可回设置及聊天。实点确认了助手旋转后应用、我的第二张样图应用、头像独立和聊天同步。二次点测确认第二张样图旋转时仍保持同一图片。原型使用两张示例素材模拟系统选图，Android 实际通过系统 Photo Picker 读入专用相册。[Figma 点测与节点](figma.json) · [正常演示入口](https://www.figma.com/proto/p0ZtgkFgjlkdpqworzqkjr/?node-id=264-2807&page-id=264%3A2806&scaling=scale-down&hide-ui=1)
