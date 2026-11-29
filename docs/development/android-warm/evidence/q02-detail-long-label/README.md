# #41 地点详情自定义名称的折行

vivo 常规字号下，自定义名称「集合点核验」在 64dp 标签列被折成「集合点核」与单独的「验」。同一行的内容右侧仍有空间。 [修前实拍](https://github.com/JunyeFu/Travel-with-me/blob/11ab1b2777454fb99f2f124ebe895ec7d95707cb/docs/development/android-warm/evidence/q02-closeout/map-controls/detail-return-vivo.png)

Kotlin 测量当前字体下的标签宽度。常规字号、可用宽度足够且标签能放进对齐列时，沿用原同行格式。其余场合复用标题在上、内容在下的排版，长名称获得整列的换行空间。点击整行仍进入自定义双输入。

Figma 从已批准的 D_SHOW 派生一张 841 × 1870 的布局样例。长名称与内容同列纵向排列，旁边保留自定义图标。同页的短标签维持对齐。 [Figma 样例](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr?node-id=922-7559) · [截图](figma-long-name.png)

## 构建与复验

在 `android` 目录执行 `gradlew.bat --offline assembleDebug`。标准 Debug APK SHA-256 为 `2ddb6dff6d2eb9bda3c37c6c2c9527a93df6b83146b5be01df7deb47fb120b50`。

- Android 15 模拟器 360dp／系统字号 100% 实测长名称完整显示，内容在同一左边缘的下一行。「计划时间」与「上午」仍在同行。 [常规字号](360-100-stacked.png)
- 同一 APK 在 320dp／系统字号 200% 实测标签仍完整。两档均可点同一行进入「名称／内容」双输入，再返回文字展示。夹具内容逐项核对，原 APK、显示配置和私有文件均复原。 [窄屏大字](320-200-stacked.png) · [回执](acceptance.json)

地图回程和高德三种方式的 vivo 回执对应前一包 `1ce4d4c5`。修后包的最终同包验证仍随 #41、#59 和 #42 执行。
