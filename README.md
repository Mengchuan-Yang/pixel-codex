# Pixel Codex

Pixel Codex 是 Android 上的个人 Codex 工作台。1.0.0 已在 Pixel 9 Pro XL 上用真实账号环境、独立测试目录和签名 APK 验证。它通过本机 Termux 运行 [Codex App Server](https://developers.openai.com/codex/app-server/)，与 OpenAI 和 Google 无隶属关系。

[验收记录与待办](docs/roadmap.md) · [开发与恢复](docs/operations.md) · [问题反馈](https://github.com/Mengchuan-Yang/pixel-codex/issues)

## 开始使用

1. 点桌面的 **Pixel Codex**。原来的 **Pixel Codex 预览** 仍独立保留。
2. 从左侧拉开项目树。选择已有会话，或点项目右边的编辑按钮开新对话。新建项目时，可以关联 Termux 主目录下现有的普通子目录。路径留空时在 `~/Projects` 下创建同名目录。
3. 新会话里点叠放的卡片展开建议。点建议只会填入草稿。项目记忆由你手动保存。推荐还会参考最近会话标题、置顶和使用次数。Codex 自身的长期记忆继续由 Termux 里的 Codex 管理。
4. 在对话底部继续上拉并松手，在当前项目新建对话。在顶部继续下拉，按创建时间回到同项目上一条。置顶顺序不会改变时间线。
5. **设置 → 项目与权限** 可以核对目录、切换只读模式。新项目默认请求工作区写入权限。Plan mode 以只读模式发送规划指令。**设置 → 模型与推理强度** 可以选择当前账户可用的模型。
6. 输入框加号提供相机预览图、图片、UTF-8 文本、Plan mode 和项目技能。每次可选一份附件，输入文字后点发送。语音输入调用系统识别界面。相机取回预览尺寸，照片按最长边约 2048 像素采样并转为 JPEG。文本上限 96 KiB。附件在发送前临时保留在内存中。
7. 任务进行中可切换会话、查看操作、停止执行。**More → Activity** 汇总进行中的任务。收到命令或文件审批后核对目录和操作，只允许一次或拒绝。120 秒内没有答复会拒绝。与浏览历史分开，发送时才启动或恢复会话。

桌面端或命令行与手机请轮流编辑同一条会话。查看其他客户端写入的新消息时使用「刷新会话」。历史按工作目录归类，每批显示 50 条会话，每次读取 16 轮消息。搜索范围包括已加载的项目标题、草稿和消息。

## 构建与安装

这份安装脚本面向本机已有 Termux、Codex 和 Root 授权的环境。Android 13 及以上，已测 Android 17。先按[开发说明](docs/operations.md)核实工具链。仅复制 APK 到另一台手机无法完成配对。

```sh
cd ~/pixel-codex
./loop check
./loop build
./install
```

产物位于 `app/build/PixelCodex.apk`。安装脚本校验安装文件后再为 Android 应用写入私有配对。应用通过 TLS 1.3 连接手机回环地址，服务用普通 Termux 用户身份启动。Android 应用不需要复制 Codex 的登录凭证。向模型发送消息、语音识别和联网工具仍可能使用外部服务。

## 服务恢复

重新打开一个 Termux 交互式登录会话会尝试启动服务。手动检查和恢复可运行以下命令。

```sh
cd ~/pixel-codex
bridge/control status
bridge/control start
python bridge/health.py
```

回到客户端点重连。连接不明时先查看任务和历史，避免重复发送。手机重启后需先打开 Termux。Android 如回收 Termux 进程，运行中的任务可能中断。

## 代码与版本

- `app/` 包含本地 WebView UI、Android 系统接口和签名构建脚本。
- `bridge/` 包含配对服务、Codex 进程和会话操作。
- `prototype/` 保存离线原型，基线标签为 `preview-v0.5`。
- `tests/` 包含真实界面测试包、前端状态回归和服务测试。
- `./loop` 运行可移植检查。GitHub Actions 在开发分支推送、主分支更新和拉取请求时运行相同检查。本机额外构建、签名和真机验收。
