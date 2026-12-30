"""Run on the phone with the QA build installed. No screenshots or audio recorded."""
import re
import shlex
import subprocess
import sys
from pathlib import Path

if len(sys.argv)!=2 or not re.fullmatch(r"[a-zA-Z0-9_.-]+\.mp4",sys.argv[1]):
    raise SystemExit("Usage: python tests/smooth_video.py sample.mp4")
cwd=Path.home()/'Projects/pixel-codex-qa-200'
if not cwd.is_dir():
    raise SystemExit('Missing QA project')

# Use only consecutive pairs from the same buffer. Gaps between polls are
# unmeasured, and duplicated timestamps from overlapping snapshots count once.
cmd=shlex.join(['am','instrument','-w','-e','cwd',str(cwd),'-e','part','smooth277',
                '-e','video',sys.argv[1],'local.pixelagent.codexqa200/.Check'])
capture=r'''
for i in $(seq 1 40); do
    layer=$(dumpsys SurfaceFlinger --list |grep -E "SurfaceView.*codexqa200.*BLAST" |
        sed -E "s/^RequestedLayerState.//;s/ parentId=.*//" |head -1)
    if [ -n "$layer" ];then break;fi
    sleep 0.35
done
[ -n "$layer" ] || exit 1
for i in $(seq 1 55);do
    echo sample
    dumpsys SurfaceFlinger --latency "$layer"
    sleep 0.46
done
'''
with subprocess.Popen(['su','-c',cmd],stdout=subprocess.PIPE,text=True) as app:
    times=subprocess.run(['su','-c',capture],capture_output=True,text=True,timeout=65)
    status=app.communicate(timeout=60)[0]
print(status)
if 'FAIL' in status or 'PASS sustained playback' not in status:
    raise SystemExit('Playback interrupted')
pairs=set()
for snapshot in times.stdout.split('sample\n'):
    frames=set()
    for line in snapshot.splitlines():
        fields=line.split()
        if len(fields)==3 and fields[1].isdigit():
            t=int(fields[1])
            if 0<t<2**62:
                frames.add(t)
    seq=sorted(frames)
    pairs.update(zip(seq,seq[1:]))
if not pairs:
    raise SystemExit('No presentation timestamps')
start=min(pairs)[0]
delays=sorted((b-a)/1e6 for a,b in pairs if 2e9<=a-start<=25e9)
if not delays or sum(delays)<20000:
    raise SystemExit('Less than 20 seconds of measured output')
p99=delays[int((len(delays)-1)*.99)]
print(f'Presentation intervals: {len(delays)}, observed {sum(delays)/1000:.2f}s, '
      f'p99 {p99:.2f}ms, max {delays[-1]:.2f}ms, >50ms: {sum(t>50 for t in delays)}')
if delays[-1]>100:
    raise SystemExit('Long gap on the 60 fps fixture')
