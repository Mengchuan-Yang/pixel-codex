"""Read numeric usage fields only, without returning raw rollout or billing data."""
import asyncio
import json
from pathlib import Path
from rpc import Error


def usage(path, tid):
    out={}
    if not path:
        return out
    try:
        file=Path(path).resolve(strict=True)
        if not file.is_relative_to(Path.home()/'.codex/sessions') or not file.name.endswith('-'+tid+'.jsonl'):
            return out
        count=0
        with file.open('rb') as src:
            for raw in src:
                if not any(v in raw for v in (b'"token_count"',b'"compacted"',b'"task_complete"',b'"token_usage_record"')):
                    continue
                try:
                    obj=json.loads(raw)
                except ValueError:
                    continue
                p=obj.get('payload') or {}
                if obj.get('type')=='compacted':
                    count+=1
                    out.pop('context',None)
                    continue
                if obj.get('type')=='token_usage_record' and p.get('thread_id')==tid:
                    turn=p.get('turn_token_usage') or {}
                    out.update(turn=p.get('turn_id'),input=turn.get('input_tokens'),output=turn.get('output_tokens'),
                               cached=turn.get('cached_input_tokens'),model=p.get('model'))
                if obj.get('type')!='event_msg':
                    continue
                if p.get('type')=='token_count' and p.get('info'):
                    info=p['info']
                    out.update(window=info.get('model_context_window'),context=(info.get('last_token_usage') or {}).get('total_tokens'),
                               total=(info.get('total_token_usage') or {}).get('total_tokens'))
                if p.get('type')=='task_complete' and p.get('turn_id')==out.get('turn'):
                    out['ms']=p.get('duration_ms')
        out['compactions']=count
    except (OSError,ValueError,AttributeError,RuntimeError):
        return {}
    return out


async def account(rpc):
    async def lookup(method):
        try:
            return await rpc.call(method,{})
        except (TimeoutError,Error,ConnectionError):
            return {}
    limits,activity=await asyncio.gather(lookup('account/rateLimits/read'),lookup('account/usage/read'))
    buckets=limits.get('rateLimitsByLimitId') or {'codex':limits.get('rateLimits')}
    rows=[]
    for key,b in buckets.items():
        if not b:
            continue
        rows.append(dict(name=b.get('limitName') or key,plan=b.get('planType'),
            windows=[{k:w.get(k) for k in ('usedPercent','windowDurationMins','resetsAt')}
                for w in (b.get('primary'),b.get('secondary')) if w]))
    summary=activity.get('summary') or {}
    return dict(limits=rows,lifetime=summary.get('lifetimeTokens'),peak=summary.get('peakDailyTokens'),
                daily=[dict(day=r.get('startDate'),tokens=r.get('tokens'))
                       for r in (activity.get('dailyUsageBuckets') or [])])
