"""Private dispatch ledger. Never infer that an interrupted operation is safe to retry."""
import time


class Journal:
    def __init__(self, db):
        self.db = db
        db.execute("""CREATE TABLE IF NOT EXISTS tasks(
            nonce TEXT PRIMARY KEY, cwd TEXT, thread TEXT, turn TEXT, status TEXT,
            started INTEGER, ended INTEGER, readonly INTEGER)""")
        db.execute("UPDATE tasks SET status='unknown' WHERE status IN ('starting','inProgress','approval')")

    def start(self, nonce, cwd, tid, readonly):
        self.db.execute("INSERT INTO tasks VALUES(?,?,?,NULL,'starting',?,NULL,?)",
                        (nonce, cwd, tid, int(time.time()), readonly))

    def record(self, run):
        if not run.get('nonce'):
            return
        end = None if run['status'] == 'inProgress' else int(time.time())
        self.db.execute("UPDATE tasks SET thread=?,turn=?,status=?,ended=? WHERE nonce=?",
                        (run['tid'], run['id'], run['status'], end, run['nonce']))

    def items(self, cwd=None, nonce=None):
        sql = "SELECT nonce,cwd,thread,turn,status,started,ended,readonly FROM tasks"
        rows = self.db.execute(sql + (" WHERE nonce=?" if nonce else
            " WHERE cwd=? ORDER BY started DESC,rowid DESC LIMIT 150"), (nonce or cwd,))
        return [dict(zip(('nonce','cwd','remote','turn','status','started','ended','readonly'), r))
                for r in rows]
