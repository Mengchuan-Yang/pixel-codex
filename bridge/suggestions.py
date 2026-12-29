"""Extract project-scoped topics, never full memory lines or session transcripts."""
from pathlib import Path
import re

# Section details may contain private paths and commands. Use only coarse indicators.
CUES = (
    ('verify', r'未验证|未实测|未测|未完成|待验证|待核|未确认|未能|尚未|待办'),
    ('recovery', r'恢复|回滚|备份|重启|重连|断点|中断'),
    ('files', r'归档|整理|目录|文件夹|文件名|备份|校验'),
    ('media', r'照片|视频|图片|图像|相册|剪辑|素材'),
    ('report', r'报表|表格|报告|汇总|对账|分析'),
    ('app', r'客户端|应用|更新|功能|服务|界面|兼容'),
)
EXCLUDE = re.compile(r'@|https?://|\d{6}|[A-Za-z0-9_-]{28,}|PX-[a-f0-9]{16}|密码|验证码|密钥|令牌|支付|私密|色情|成人内容|口令|token|secret|api.?key', re.I)


def topics(cwd):
    home = Path.home().resolve()
    rel = Path(cwd).relative_to(home).as_posix()
    memory = home/'.codex/memories_v2/memory_summary.md'
    try:
        if not memory.is_file() or memory.resolve() != memory:
            return []
        with memory.open('rb') as src:
            text = src.read(512 * 1024).decode('utf-8', 'ignore')
    except (OSError, RuntimeError):
        return []
    aliases = (rel, '~/' + rel, cwd)
    found = {}
    topic = None
    for line in text.splitlines():
        if line.startswith('#'):
            heading = line.lstrip('#').strip()
            if re.fullmatch(r'\d{4}-\d\d-\d\d', heading):
                continue
            topic = None
            group, sep, title = heading.partition(' / ')
            title = title.strip(' `')
            if (sep and group.strip(' `') in aliases and 1 < len(title) <= 64
                    and not EXCLUDE.search(title) and not re.search(r'[/<>\\\x00-\x1f]', title)):
                topic = title
                found.setdefault(topic, set())
        elif topic and line.strip():
            # Skip rollout identifiers and paths. A match only yields an allowlisted category.
            detail = line.split(' — ', 1)[-1]
            found[topic].update(k for k, pattern in CUES if re.search(pattern, detail))
    return [dict(title=t, cues=sorted(cues)) for t, cues in list(found.items())[:80]]
