# 全前端密度与显示设置 · 已交付

2026-11-16。用户确认“横向加长、纵向变薄”。当前54默认页（14主＋40配套）、3过期条件状态及3海盐蓝预览已更新为原生841×1870导出，没有拉伸。

[Figma](https://www.figma.com/design/p0ZtgkFgjlkdpqworzqkjr) · [当前图库](../../01-安卓前端/README.md) · [方案](implementation-plan.md) · [显示页方案](../../../06-设计与技术依据/docs/design/android-aux-pages/A_DISPLAY.md)。

卡标题16/24、正文16/24、辅助14/20，页面20/28；首页260dp卡宽、min64dp、56dp时间列、48dp交通槽。默认三张活动完整显示；行程库横向卡、详情112dp地图、紧凑评估与Agent卡同步。云雾白暖色保留，蓝色仍只有三张预览。

新增显示与排版：App字号100/115/130%、卡宽88/94/100%、最小高64/76/88dp、横纵8/12/16dp，内容HUG。两入口共用30项正式/草稿变量；预览和重置只写草稿，应用才提交，取消不改正式值，按来源返回。继承M3文字的range getter不暴露别名，但[受控变量实测](instance-font-response.json)证实14→18.2时实际字体32.70555→42.51722px，随后恢复默认。系统键盘独立于App排版设置。

- [60条实际反应图模拟](verification.json)：54根、351键、368绑定，错误目标/小触区/非法越界0；不等于真实点击或Android验收。
- [独立主图和归集](library-review.md)：15默认＋3条件＋3蓝逐张目视，54PNG/方案/根节点与清单一一对应，最终PASS、0开放项。
- [39配套逐张审图](aux-visual-review.md)：39/39通过；输入标签、选中底色和背景状态修后重看。菜单前景14段共享字体最后补绑并重看。
- [显示页AI→原生审查](actual-display-review.md)与[AI审批](ai-review.md)；3张130%/88%/88dp/16dp组合图另行实看，取消多余提示、修时间拆位及标题孤字。极值只抽查H01/L06/A_DISPLAY，不冒称54页全部组合。
- [两份原生Spec精确修改读回](spec-readback.json)，本地[54页按钮合同](design-contract.json)及[当前根/动作](current-state.json)同步；开发功能F30和P1/P2/P4待办已更新。

本批未改APK业务代码、未调用真实API/Intent，未提交或推送。原生P1须DataStore与真实sp，P2须Agent同权操作，P4须系统200%、短屏/键盘/TalkBack及媒体/高德交接；设计不代替设备验收。git diff --check通过。此前before目录和早期探索截图仅作过程依据，当前图片以中央图集为准。
