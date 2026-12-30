# Pixel Codex 2.7.4 · Download 视频

## 改动

聊天中的 `Download/文件名.mp4` 和 `Downloads/文件名.mp4` 优先找当前项目中的文件。项目中不存在时转到 Android 主共享存储的 Download。明确指定 `./Download/` 时只查项目。使用 `/sdcard/Download/` 或 `/storage/emulated/0/Download/` 可指定系统下载文件夹。文件详情、复制路径和播放器都使用解析成功的路径。

内置视频播放仍使用 Android VideoView。它通过只读文件描述符和已配对的本机 TLS 服务按位置取数据。每次最多读取 1 MiB，拖动时可直接跳到目标位置。点“取消”会关闭准备窗口，关闭播放器后释放连接。项目文件直接读取。共享文件若需要 Root，服务先在手机上创建一份临时只读预览副本，再提供按位置读取，操作期间需要与文件大小相近的可用空间。Root 副本上限仍为 512 MiB。关闭或取消后副本会释放，已经开始的复制可能需要等待结束。

## 复测

在已有本机测试项目、正式配对服务和独立测试包的情况下，可以指定 Download 下的测试视频名。测试包的播放器静音，正式版不静音。测试不会保存视频截图。

```sh
./loop qa
./install qa
su -c "am instrument -w -e cwd $HOME/Projects/pixel-codex-qa-200 -e part downloaded274 -e video sample.mp4 local.pixelagent.codexqa200/.Check"
```

验收覆盖点击聊天文件卡片、核对文件路径和目录、接收首帧回调、验证进度前进、模拟触摸拖动进度条到中间、等待跳转完成并再次验证进度，最后关闭、从正文链接重开并取消。另有项目内同名文件、上级路径拒绝、跨块读取、越界请求和文件变动的自动化测试。测试文件名通过参数传入，无需将个人文件提交到仓库。
