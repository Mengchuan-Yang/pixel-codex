# Pixel Codex 3.0.0 · 外观与长对话

## 3.0.2 渐变与绘制性能

WebView 直接解析 SVG 时，折射滤镜必须使用连字符属性 `color-interpolation-filters="sRGB"`。旧的 JSX 属性名被忽略，默认线性 RGB 处理使暗部出现色阶断层。保留原有折射、透明度和背景采样。

侧栏拖动仍按手指位置调整透明度、位移和边缘渐隐，松手后单独过渡位移与透明度。底栏只在固定入口改变时重建按钮。进入「更多」或「项目」时，可复用的长文本对话临时保留在隐藏且禁止交互的区域。返回时核对每一轮的内容，切到后台或超过 45 秒就释放缓存。正在运行的任务、预览和超大页面继续走原流程。

使用隔离测试包运行 `tests/ui-regression uxGradients uxFrames uxPull uxTimeline uxHub uxLiquid`。渐变测试先断言安装包的实际滤镜颜色空间，再在同一画面移除和恢复该属性。图 620 是对照，621 是修正后，622 至 625 覆盖浅色、对话、侧栏和设置。检查输入框空白区域的水平色阶，避开文字、图标和边缘。

帧测试使用 365 轮模拟记录，分别执行四次滚动、两次侧栏开合和三次「更多 → 项目 → 原对话」。日志 `app/build/qa/logs/uxFrames.log` 分别记录 WebView 动画回调间隔（毫秒）和 Android 窗口的总帧耗时、GPU 耗时、截止时间（纳秒）以及丢失的采样数。总帧耗时包含排队时间，不宜直接换算成帧率。单次短测受首次绘制和设备调度影响。

## 3.0.1 材质修正

此前按色彩通道分三次合成同一材质，造成中心过暗。位移还会在边缘采到透明区域。现在使用同一张位移图向内采样，保留原始透明度，高光和底色共用控件的实际轮廓。

运行 `tests/ui-regression uxLiquid` 后可在测试包缓存内对照深浅首页图 600 和 614、对话图 608 和 610，以及开启和关闭折射的色带图 612 和 613。检查控件内部是否出现硬边，并确认同一背景经过控件时仍有折射。选中的导航项仍保留独立高亮。

## 第一次打开

3.0 首次启动将默认 Codex 主题切到通透。已选 Ink 或 Pixel 的用户会保留原有选择。侧栏的「设置 → 外观」里新增通透外观，支持深浅色和跟随系统。对话有四档字号。「减少动态效果」可以缩短动画，系统请求减少动效时也会生效。界面使用本机 Android WebView、CSS 和现有原生面板，借鉴 iOS 的操作习惯。

- **底部更多** 有九张常用卡片和十二个快捷入口，支持中文、英文和空格分隔的组合搜索。长按卡片或点击快捷入口旁的图钉可以自定义底栏中间按钮。在设置中可恢复默认的项目入口。
- **对话右上角的更多** 将目录、专注阅读、成果和草稿箱放在一起。专注阅读收起输入区。按返回或点右上角的收起图标继续输入。
- **侧栏** 随手势逐步显现。弹出面板可拖动标题区关闭，正文区可滚动。编辑内容无法保存时先备份文字。

## 渲染和许可

- [Apple 的材料指南](https://developer.apple.com/design/human-interface-guidelines/materials)将导航和操作控件放在内容上方。通透外观把这种分层延伸到各页控制区。设置里有降低透明度和减少动态效果。系统栏、输入法、系统选择器和外部应用使用各自系统样式。
- Android 上使用 [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass/tree/28df770f7a7b4e5aec58b3a27e4e242c72739625) 的 Backdrop 圆角距离场和折射着色器。原生面板的 SheetLens 在 Android RuntimeShader 中对底层 WebView 应用镜头，保留弹窗文字清晰。取自 backdrop/src/commonMain/kotlin/com/kyant/backdrop/internal/Shaders.kt，展开常量并限制作用范围。Apache 2.0 条款见 app/assets/vendor/backdrop-LICENSE.txt。
- WebView 导航和输入栏使用 [rdev/liquid-glass-react](https://github.com/rdev/liquid-glass-react/tree/ac48eab18d1f7f444ae30002d240cae29c863a21) 的 GlassFilter 与 displacementMap。本地 SVG 固化参数，适配 Chromium 背景滤镜。未引入 React 或在线资源。MIT 条款见 app/assets/vendor/liquid-glass-LICENSE.txt。
- 两套均复用开源渲染部分。Android 和 iOS 采用不同的渲染器。没有使用 Apple 专有框架、ChatGPT 客户端代码或酷安资源。

## 目录、搜索和导出

1. 在有内容的对话里点右上角目录，搜索已读的问题和回复，可筛选收藏、代码、文件和异常。点按结果跳转。点「读取更早」会继续请求此前的历史，点停止可结束后续请求。服务仍可能完成当前页。
2. 在侧栏使用「搜索」。输入时筛选本机已读内容。点「全文搜索」向本机服务分批查询，按 60 个结果一组显示。点命中项查看后，可以用「返回搜索」或系统返回恢复列表。检索状态保留在当前页面内存中。
3. 在对话目录点「选择」，勾选已完成的轮次再导出。预览并选择整轮或只要回复。按原始顺序生成 UTF-8 Markdown，写入 Android 下载目录。文件名使用时间和随机后缀。
4. 不附带操作日志、草稿和实际附件。回答里出现的路径、代码、引用和私人信息仍会进入文件。导出后转发前请自行检查。

## 草稿和成果

草稿箱合并项目首页和各个会话未发送的文字、附件引用，标注归档等状态。点击条目返回原位置。可从加号菜单进入展开编辑，支持还原和重做。点完成只返回输入框。保存失败时可选择暂时留在输入框中，进程退出后未保存文字可能丢失。

成果中心按项目显示会话中识别的文件和手动添加的路径，可按名称、路径、来源对话查找，按目录或名称排序。支持收藏、多选、复制路径和加入草稿。来源和项目内目录存在时才提供对应跳转。文件可能已移动或缺少访问权限，请核对实际路径。列表不主动扫描全盘。

## 实现与恢复

- 会话刷新时比对已显示的轮次，前插历史后重建操作下标。大量内容替换回退到完整渲染。仅短暂保留一份满足大小条件的文本会话，45 秒后释放，切到后台也会释放。
- Android 本机保存用一份工作区和一份当前编辑增量。完整保存推进代次，读取时仅将匹配代次、项目路径和会话标识的增量应用到原草稿。附件、工具和项目变化仍完整保存。备份读取合并后的内容。
- WebView 渲染进程丢失时销毁失效实例，重建可信页面并按本机任务状态恢复。短时间连续三次中断会提示手动重新加载。恢复后核对未发送的草稿和任务状态。
- 使用原有签名和本机版本目录。在设置中打开「更新与备份 → 检查本机版本」可选择已登记的 2.7.7。应先完成正在运行的任务，核对备份。旧版不提供新增界面。

## 本机复测

在项目根目录运行下列命令。使用独立的 QA 应用和合成数据。先按 [操作说明](operations.md) 配对本机服务并准备测试项目。文件样例见 [2.7.2 测试](ui-2.7.2.md)。显式指定用例以限定操作范围。

```sh
./loop qa
./install qa
tests/ui-regression uxLiquid uxResume
tests/ui-regression uxGlass uxGestures uxFocus uxPull uxSplit uxHub
tests/ui-regression uxDirectory uxExport uxFiles uxSearch uxDrafts uxPersist uxJournal uxRecovery
tests/ui-regression uxTimeline uxBench uxCompare uxAudit uxAuditSmall long27 backup27 code272
tests/ui-regression uxEndurance
```

- uxExport 在下载目录创建临时测试 Markdown，检查 Unicode、内容顺序与私密字段排除后仅清理自己的文件。uxRecovery 主动终止测试包的渲染进程。uxSplit 启动同一测试包内的辅助窗口。
- uxEndurance 模拟 100 轮使用，每轮包含 365 轮问答、输入草稿、来回切换、目录定位和另一项操作。单轮留出约 12 秒读写时间，约 20 分钟。记录主进程 PSS 和系统热状态。定时采样不能说明峰值或全天耗电。
- uxBench 和 uxCompare 测量脚本和同步布局耗时。结果受系统调度、温度和数据规模影响。没有用这些数字估算帧率或整机加速比例。
- 可选 uxReview 需要下载目录中的本轮验收页和本地生成文件的 REVIEW_SHA256。校验通过后才打开离线预览。shared272 依赖此前两份指定的合成 HTML 报告。
- 测试日志在 `app/build/qa/logs`。同名用例重新运行时会替换原日志。断言包含共用的连接、启动和重复操作检查。
