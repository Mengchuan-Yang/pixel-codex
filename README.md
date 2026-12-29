# Pixel Codex

Pixel Codex 是 Android 上的个人 Codex 工作台。项目在 Pixel 9 Pro XL 上开发，正式版提供签名 APK 和 Termux 配套服务。它通过本机 Termux 运行 [Codex App Server](https://developers.openai.com/codex/app-server/)，与 OpenAI 和 Google 无隶属关系。

[验收记录与待办](docs/roadmap.md) · [开发与恢复](docs/operations.md) · [问题反馈](https://github.com/Mengchuan-Yang/pixel-codex/issues)

## 1.4.0 本地记忆建议

本版需要配套的本机服务和 Android 客户端一起更新。从源码构建后运行 `./install`。下方 1.3.0 公开安装包不含本次改动。

进入首页、打开空白对话、回到前台或重新展开卡片时，会按当前项目换一组建议。展开后可直接点「换一批」。点某一条只会将文字加入草稿。点击发送后才会将草稿发给所选模型。

生成过程使用本机规则，不发起模型请求。服务只读 Codex 本地记忆索引 `~/.codex/memories_v2/memory_summary.md` 中与项目路径匹配的标题和分类线索，不返回原始记忆正文。卡片根据主题和任务类型组合提示词，同时参考用户填写的项目记忆。缺少匹配时可使用当前项目的置顶及最近对话标题，或提供项目起步建议。每张卡片均标明来源。项目状态保存最近 27 张卡片的去重标记，素材有限时主题和措辞可能再次出现。

在「项目记忆」中可以按项目关闭 Codex 本地记忆建议。该开关只影响卡片，不修改 Codex 的记忆设置或文件。

## 安装 1.3.0

从 [GitHub Releases](https://github.com/Mengchuan-Yang/pixel-codex/releases/latest) 下载。首次安装选择 `PixelCodex-v1.3.0-termux.tar.gz` 和 `SHA256SUMS`。压缩包包含签名 APK、本机服务和配对脚本。已配对的 1.2.0 用户也可以只用 APK 覆盖升级。自行构建的 APK 需要沿用原签名。

适用环境为 Android 13 及以上的主用户、已获 Root 授权的 Termux、Python、OpenSSL 命令行和已登录的 Codex CLI。实测 Android 17、ARM64 和 Codex CLI 0.180.0。需要能够在 Termux 中运行 `codex app-server`。先确认设备满足条件，阅读安装脚本再执行。以下示例在 Termux 的空目录中运行，要求 `~/pixel-codex` 尚不存在。已有源码目录请保留，使用下方构建步骤。

```sh
set -e
codex login status
url=https://github.com/Mengchuan-Yang/pixel-codex/releases/download/v1.3.0
curl -fLO "$url/PixelCodex-v1.3.0-termux.tar.gz"
curl -fLO "$url/SHA256SUMS"
grep '  PixelCodex-v1.3.0-termux.tar.gz$' SHA256SUMS | sha256sum -c -
test ! -e "$HOME/pixel-codex"
tar -xzf PixelCodex-v1.3.0-termux.tar.gz -C "$HOME"
mkdir -p "$HOME/pixel-agent"
cd "$HOME/pixel-codex"
cat install
```

确认脚本后在同一目录执行 `./install`。它会部署本地服务、设置 Termux 登录启动项、安装并配对 APK。初始项目为 `~/pixel-codex` 和 `~/pixel-agent`。保持服务目录私密，不要分享配对文件、证书私钥或 Codex 登录文件。

## 可选的客户端 Root 验证

打开 **设置 → Root 权限 → 请求并验证**。请核对授权提示中的应用名称为 Pixel Codex。授权对象是整个 Android 应用，按需在超级用户管理器中撤销。本次验证只用 `su` 执行固定的 `/system/bin/id -u`，退出码为零且输出为 `0` 才会显示成功。界面记录上一次结果及时间，无法代表当前持续授权状态。

日常聊天仍通过 Termux 服务执行。客户端验证不会改变 Codex 的任务权限，也不能替代安装和配对时所需的 Termux 授权。打开应用或设置页不会自动请求 Root。

## 文件夹与名称

侧栏里，项目或对话名称右侧的「⋯」可修改相应名称。当前项目、当前对话也能从聊天页右上角的「⋮」改名。项目只修改本机显示名称，目录和项目历史保持原样。已有对话改名后会同步到本机 Codex。尚未发送的对话在首次发送后同步。

文件夹选择器只列出当前层级可读的普通文件夹，跳过隐藏目录、符号链接及文件。已关联的文件夹仍可进入以选择其子目录。返回上一级用左箭头，点取消可保留原先填写的名称。当前工作目录范围限于 Termux 主目录下，不含手机公共下载目录和云盘。

## 聊天框快捷操作

- 输入框上方的项目名对应本次发送的工作目录。轻点查看目录并切换项目。切换后进入目标项目首页，原会话、草稿和待发附件不会带到其他项目。
- 输入框右下角显示下一次发送的模型与推理强度，例如 **6.3 Astra High**。点模型名换模型，点 **High** 单独改强度。重新选同一模型保留强度。选其他模型时保留兼容档位，不兼容时使用目标模型公布的默认强度。「跟随 Codex」根据本机 Codex 配置及模型列表解析，界面显示具体值。打开菜单和发送前均刷新可用组合。不可用时保留草稿，重新选择后发送。
- 模型设置由所有项目共用，选择后立即保存，正在执行的任务不受影响。回复下方按轮次显示 Codex 本机记录。「用量记录」中的模型来自该轮 token_usage_record，强度来自同一轮 turn_context。仅有执行配置时显示「本轮配置」。出现差异时标出请求值，无法核实的字段会明确注明。点模型名还可查看本对话上次提交的参数。单独发送 `/model` 且没有附件时只打开本地面板。
- 加号旁的锁或盾牌表示只读或允许写入项目。点它可以管理权限。Plan mode 开启期间本轮只读。

## 开始使用

1. 点桌面的 **Pixel Codex**。旧版预览应用只供离线界面测试，使用正式版无需安装它。
2. 从左侧拉开项目树。选择已有会话，或点项目右边的编辑按钮开新对话。新建项目时点「选择文件夹」，逐层进入 Termux 主目录下的普通子目录，点「使用此文件夹」。项目名称会自动填写，可自行修改。也可以只填名称，在 `~/Projects` 下自动创建同名目录。
3. 新会话里点叠放的卡片展开建议。点建议只会填入草稿。项目记忆由你手动保存。推荐会优先使用本地记忆主题。Codex 自身的长期记忆继续由 Termux 里的 Codex 管理。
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
