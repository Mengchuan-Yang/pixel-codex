# 开发与恢复

## 开发 Loop

1. 以 `main` 为基线创建任务分支，先写出能复现问题的测试。核对 `git status -sb`，保留其他人的本地改动。
2. 用 `./loop` 运行原型手势、正式界面状态、Python 会话测试、语法与敏感文件名检查。检查范围不包含真实账号和网络。
3. 用 `./loop qa` 构建独立包，在专用目录验收。涉及协议的改动核对手机上 `codex app-server generate-ts` 输出。真实消息测试会使用当前账户额度。
4. 修复发现的问题，重新跑相关检查。用 `./loop build` 构建正式包。确认没有活动任务后运行 `./install`，检查包名、服务、桌面入口和前台交互。
5. 逐文件检查 `git diff --cached`，小步提交到开发分支，核对 GitHub Actions 和拉取请求的提交号。合并后为稳定版本打标签。个人数据、会话、配对信息、签名密钥和构建目录保留在本机。发布签名 APK 时同时提供匹配的 Termux 安装包和校验清单。

## 后台常驻与退出

`WorkspaceSession` 由可见的工作台启动。移走最近任务时服务继续运行，系统回收后按 Android 的 `START_STICKY` 规则尝试重建。不会注册开机启动、定时唤醒或常驻 Root Shell。常规安装可单独开启工作台通知。

联动安装由设备主用户运行 `PIXEL_LINKED=1 ./install`。配对完成后安装脚本在客户端私有目录放置 `pixel.linked` 标记，并启用本机完整访问。启用常驻后，打开应用通过固定的 Root 命令请求 TermuxService 获取唤醒锁并在后台运行已安装的 `control start`。执行者仍是 Termux 自己，重复打开会复用现有服务。锁屏时 CPU 可以持续工作，耗电会增加。关闭「设置 → 后台常驻」会请求释放 Termux 的共享唤醒锁，其他终端也会受影响。要完全停用联动，先关闭常驻，运行 `su -c 'mv /data/user/0/local.pixelagent.codex/pixel.linked /data/user/0/local.pixelagent.codex/pixel.linked.off'` 并重新打开。另用 `bridge/control full-access-off` 关闭完整访问。设备的 Root 授权在超级用户管理器单独管理。

关机入口检查来自前台本机页面的真实点击。配套服务核对活动会话和待确认操作。独立 Codex 进程只在退出检查时使用同一用户下的进程状态与本地会话事件类型判断是否忙碌。检测到独立前台作业时停止退出。应用管理的会话会通过 `turn/steer` 要求模型在安全边界写下带本轮标识的断点。服务回读相同目录、会话、轮次和最终回复，将摘要存入本机 SQLite。模型不能保证外部操作已经成功，续办时仍需核对。检测完成后短时暂停新派发，工作台保存本地状态，再请求关闭 Termux 和 Pixel Codex。不会自动重放任何用户指令。

`Monitor` 只跟踪应用生成的任务编号。Android 16 及以上请求把正在执行的任务提升为实时更新。锁屏文案使用固定阶段和计数，不显示用户请求、命令、文件名或回复。系统策略和用户授权决定能否提升。空闲常驻通知不申请提升。

- `python tests/cli_roundtrip.py --checkpoint` 通过真实 App Server 与本地模拟模型核对追加、保存和同一会话续办。
- `tests/ui-regression uxResident uxResidentExit uxResidentIdle uxPower uxLive uxCold` 核对设置、移除任务、空闲重绘、退出流程、系统通知和首次打开菜单。隔离包用测试实现替换 Root 生命周期命令。测试通知时需先允许隔离包的通知权限。
- 强行停止、重启、长时间锁屏和资源回收可能中断任务。关闭 Termux 会结束所有终端，独立后台进程和未提交的终端输入不在断点保护范围内。

## 工具链

本机验证 OpenJDK 17、Node 26、Python 3.14、OpenSSL、Git、Termux 原生 aapt 和 zipalign、Android 36 或更高版本的 android.jar、D8、apksigner。安装配对依赖设备的 su、pm 和 restorecon。构建脚本支持环境变量。

### Termux 与 Codex CLI

本机使用 Termux 0.118.3 和 Codex CLI 0.180.0，需要 Unix 套接字和远程 resume 支持。安装前在 Termux 执行 `python -m pip install --only-binary=:all: websockets==15.0.1`。缺少该库时，服务保留标准输入输出连接，界面隐藏终端入口。

配对服务核对会话、目录和权限后，以 Termux 自身的 UID 调用 [TermuxService](https://github.com/termux/termux-app/blob/v0.118.3/app/src/main/java/com/termux/app/TermuxService.java) 的执行入口，选择会话动作 2。Android 客户端收到匹配的会话编号后才启动 Termux 界面。固定的启动程序通过私有 Unix 套接字接收服务端确认的路径和会话，直接以参数列表运行 Codex。不会把草稿作为参数传入，不需要启用外部应用执行命令。若将来 Termux 更改内部服务协议，配套服务可能需要更新。

- `python tests/cli_roundtrip.py` 用临时 CODEX_HOME、回环模拟模型、真实 App Server 与 Codex CLI 验证聊天、终端、聊天三轮输入与历史。测试终端由独立 PTY 提供。
- `python tests/cli_roundtrip.py --device` 在 Termux 已打开的设备验证临时会话的实际启动和复用。只用模拟模型，不输入真实命令。
- `tests/ui-regression uxTerminalIcons` 验证两个宽度下图标尺寸、中心线、间距及错误会话处理。`tests/ui-regression uxTerminal` 使用配套服务和既有 QA 会话，两次打开 Termux 并用系统返回键回到 QA 包，核对对话编号、历史与草稿。该项会切换前台应用，应先保存未提交的终端输入。

| 变量 | 目录或文件 |
| --- | --- |
| ANDROID_TOOLS | 包含 android.jar 的目录 |
| ANDROID_DEPS | 包含 bin/aapt、bin/zipalign、lib 与 share/java/apksigner.jar 的目录 |
| D8_JAR | 含 com.android.tools.r8.D8 的 JAR |
| PIXEL_SIGNING_DIR | 本机签名目录，默认位于 Termux 私有目录 ~/.local/share/pixel-codex-signing |

首次构建生成独立签名。备份签名目录并妥善保密。更新需用同一把签名密钥。不要把签名目录放进仓库。

## 真机检查

`./loop qa` 和 `./install qa` 仅用于安装独立测试副本，正式包内无测试入口。先安装正式服务并准备专用测试目录。测试使用新建的 CLI 会话，标题需包含「安装验收」，第一条回复包含下方标记。

```sh
mkdir -p ~/Projects/pixel-codex-qa-200
cd ~/Projects/pixel-codex-qa-200
codex exec --sandbox read-only --skip-git-repo-check --no-read-memories --no-subagents '客户端安装验收。不要调用工具。仅回复 PIXEL_LINK_73。'
cd ~/pixel-codex
./loop qa
./install qa
su -c "am instrument -w -e cwd $HOME/Projects/pixel-codex-qa-200 -e part smoke local.pixelagent.codexqa200/.Check"
```

检查所有断言输出。将 smoke 改成 names 会在隔离项目内新建一条只读验收会话，发送一条简短消息，并验证项目、草稿和已发送对话改名及重载。将 smoke 改成 live 会在该测试会话中发送真实请求。将 smoke 改成 preview 可以点击输入框检查软键盘和布局。switch 会选择另一款支持 Medium 的模型，再向同一隔离会话提交一次真实测试请求。live 和 switch 均会使用账户额度。验收结束后只卸载 `local.pixelagent.codexqa200`。测试副本也有调用本机服务的权限。

## 2.7.0 本机更新与验收

- 使用相同签名构建。完成 APK 签名校验和源码审查后，运行 `python bridge/releases.py stage . 2.7.0 "本机工作台"` 登记本地版本。登记操作由本机维护者在 Termux 完成，版本号不可复用。应用只可切换已登记的完整版本。每次应用前重新核对 APK、安装脚本和服务的 SHA-256 清单。没有从网络自动获取可执行代码。
- Android 不允许直接降低正式包的版本码。回退包由原 2.0.6 源码 d0169ce 重建，保持签名和 270 版本码。回退后旧客户端没有更新入口，可在 Termux 中执行 `cd ~/pixel-codex && ./install` 恢复当前版本。服务完全离线时先在 Termux 执行 `~/pixel-codex/bridge/control start`。不要清除 Android 数据。
- 数据库存储在应用原有配对目录。新版使用附加表。停止服务前运行 `python bridge/health.py --idle`。批量任务、进行中的对话和定时任务提交期间不切换版本。
- 验收包用 `./loop qa` 构建。新增的测试包括 long27、media27、camera27、backup27、recall27、desk27、git27、timer27 和 probe27。desk27 和 timer27 限定专用目录 ~/Projects/pixel-codex-qa-200。timer27 会消耗一次模型额度。git27 仅使用临时仓库 qa-repo27，预置单个被修改的普通文件。recall27 仅读取真实列表和一条详情，编辑和删除使用测试数据，Python 写入用例使用临时 CODEX_HOME。不要在个人会话上运行会写入的测试。
- Mermaid 13.0.0 的官方 npm 归档按元数据的 SHA-512 校验后提取 min.js 与 LICENSE，保留上游依赖许可。独立 WebView 禁用网络、文件访问及网页跳转，不给图表提供主界面的原生接口。

## 2.0.6 批量命名验收

同步部署 bridge/batches.py 和 titles.py。独立包的 batch 用例限定在 ~/Projects/pixel-codex-qa-206，预置两条已完成的测试会话，主题分别为冰美式原料和图书馆闭馆通知，标题均以「验收原名」开头。指定该目录作为 cwd，执行上面的仪器测试命令并将 part 改为 batch。测试会用当前模型额度进行两次总结，验证项目菜单、进度恢复、草稿隔离、标题同步和还原。只在独立测试目录执行。

每个项目的最近一批标题和进度存于本机 SQLite 的 title_batches 表。重新连接会读取进度。服务进程重启后需点「继续未完成的…条」。读取项目列表期间中止不会替换上次的恢复记录。

## 2.0.5 对话标题验收

更新服务时同步安装 titles.py。独立包的 titles 用例会在专用目录中发送两轮虚构问题并调用模型命名和总结，使用当前账户额度。用系统长按操作修改非当前对话，核对草稿、历史轮数和重载结果。pan 用例以模拟列表验证溢出、短标题静止、首尾停顿和反向滚动。names 用例验证手动命名优先。

## 2.0.4 文件夹验收

运行独立测试包的 folders 测试。使用专用的验收项目和已有的 qa.txt 测试文件。脚本在验收目录下创建带时间戳的空文件夹，核对重名冲突、输入法弹出时的按钮位置、系统触摸、项目名称和重载后的目录。测试包只在独立应用内保存项目关联。结束后可用 rmdir 清理本次生成的空目录。安装时需要同步更新本机服务。

## 2.0.3 真机回归

在隔离测试包运行 permissions 检查键盘、弹层、单选标记、返回键和重载。运行 modes 在同一条隔离会话内依次提交完整访问、自动审核、只读、默认和自定义五轮短消息，会使用模型额度。运行 reference 检查从加号打开「发给 Codex」并回到原草稿。独立分享需安装正式版 Pixel Codex 和「发给 Codex」3.2，验证选择 Pixel Codex 后只出现接收草稿选择，确认后出现待发附件。

## 2.0.2 真机回归

- 同时升级服务和 APK。完整访问标记保存在 Termux 的私有目录，升级时保留。仅在确认需要时在项目目录运行 `bridge/control full-access-on`。运行 `bridge/control full-access-off` 可撤销后续完整访问。刷新客户端后核对状态。已启动的任务需单独停止。
- 独立测试包的 `panel` 使用模拟会话与 Android 触摸事件截取侧栏。用 `start202` 发起真实轮次，保存草稿后立即强停验收包，再运行 `restore202` 核对恢复、续聊与排队。续聊调用固定的 `su -c "id -u"` 验证当前设备授权。
- `stress` 需要已开启完整访问的隔离项目与至少两条历史会话。它会发起真实轮次，核对降低权限后暂停派发与中断任务。只在服务空闲时测试 `offline`，先停止本机服务，启动测试包，约九秒后恢复服务并核对草稿。测试完成后核对服务健康状态。
- 本机 2.0.1 升级前的 APK 和服务副本位于 `app/build/before-202/`，不随源码或发布包分发。

## 本地服务

`./install` 在更新服务前检查是否存在活动任务，部署到 `~/.local/lib/pixel-codex`，在 `~/.local/share/pixel-codex` 保存本机证书、配对值和投递编号，在 `$PREFIX/etc/profile.d/pixel-codex.sh` 安装交互式登录启动脚本。若需停用，在没有活动任务时运行 `bridge/control stop`，将这个独立启动脚本的扩展名从 .sh 改成 .disabled。再次安装会恢复自动启动。

- 本机仅监听 127.0.0.1 的 38561 端口。WebView 只加载打包的页面，配对信息由原生网络层持有。
- 不把命令行凭证复制到客户端。App Server 使用私有 Unix 套接字通信，缺少 websockets 时使用标准输入输出。Android 端仅调用明确列出的会话操作。未知审批不会自动通过。
- 在手机上切换 Codex 账户前，请注意 Android 私有数据里仍有原来的项目名称、标题和草稿。本版本面向个人设备。
- 更新时避免同时从其他客户端启动任务。旧版本有问题时可先用 Termux 进入原目录，用 `codex resume` 恢复。回退源代码可在独立 worktree 检出稳定标签，用同一签名和更高 versionCode 重新构建，保留应用数据。预览版为独立应用，不能恢复正式会话。

## 进程恢复回归

只在上面的验收目录中使用。安装 QA 包后以 `-e part prepare` 运行同一个测试入口。该轮会发起一次真实的单文件写入审批，保存草稿后退出。确认输出包含 `PASS saved follow-up`，然后在审批过期前执行以下命令。

```sh
su -c 'am force-stop local.pixelagent.codexqa200'
su -c "am instrument -w -e cwd $HOME/Projects/pixel-codex-qa-200 -e part reopen local.pixelagent.codexqa200/.Check"
```

重启轮次需要找到原会话、之前的回复和草稿，核对审批对象，执行拒绝，并验证没有重复提交。测试不要求关闭系统网络或重启手机。

## 2.0 工作台验收

测试包使用 local.pixelagent.codexqa200，与先前独立测试包分开。配套服务需先更新。隔离目录中保留标题含「安装验收」、首轮回复为 PIXEL_LINK_73 的测试会话及 qa.txt 文本文件。

- workbench 测试渲染、额度、搜索、收藏、草稿和成果路径。
- flow 使用两轮真实只读任务验证追加、排队、离开会话及完成通知。测试前只给独立测试包开启通知。会消耗账号额度。
- reference 使用配套应用 3.1 选择专用测试目录的 qa.txt，检查编号回到草稿，不向模型提交。
- 2.0 升级前的本机 APK 及旧服务副本在 app/build/before-200/，未加入仓库。恢复客户端时先用原签名和更高版本号构建旧源码，避免卸载清除草稿。恢复服务前先确认没有活动任务。
