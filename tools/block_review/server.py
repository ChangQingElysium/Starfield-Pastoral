#!/usr/bin/env python3
"""Run the local block-model review gallery. No game client required."""
import argparse
from functools import lru_cache
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import os
from pathlib import Path
import sys
import tempfile
import threading
from urllib.parse import parse_qs, urlsplit
from urllib.request import urlopen
import webbrowser

from library import Library, ROOT
from preview import render

HERE = Path(__file__).resolve().parent
DEFAULT_LIST = ROOT / '本地资料/方块模型返工清单.json'
STATIC = {'/': ('index.html','text/html; charset=utf-8'), '/app.js': ('app.js','text/javascript; charset=utf-8'),
          '/style.css': ('style.css','text/css; charset=utf-8')}


class Gallery(ThreadingHTTPServer):
    daemon_threads = True
    request_queue_size = 64

    def __init__(self, port, path):
        super().__init__(('127.0.0.1',port), Handler)
        self.library = Library()
        self.path = path
        self.lock = threading.Lock()
        self.render_slots = threading.BoundedSemaphore(3)
        self.thumbs = lru_cache(maxsize=700)(lambda k,v,s:render(self.library,k,v,s))
        self.index = {}
        for mode in ('block','model'):
            rows = [r for r in self.library.rows.values() if r['key'].startswith(mode+'/') and r['key'] not in self.library.helpers]
            self.index[mode] = encode(rows)

    def load(self):
        if not self.path.exists():
            return {}
        records = json.loads(self.path.read_text())['selected']
        return {row['key']: row for row in records}

    def save(self, rows):
        self.path.parent.mkdir(parents=True, exist_ok=True)
        fd, tmp = tempfile.mkstemp(dir=self.path.parent, prefix='.模型清单-', suffix='.tmp')
        try:
            with os.fdopen(fd,'w',encoding='utf-8') as f:
                json.dump({'version':1, 'selected':list(rows.values())},f,ensure_ascii=False,indent=2)
                f.write('\n')
            os.replace(tmp,self.path)
        finally:
            Path(tmp).unlink(missing_ok=True)


def encode(value):
    return json.dumps(value,ensure_ascii=False,separators=(',',':')).encode()


class Handler(BaseHTTPRequestHandler):
    def log_message(self,*args):
        pass

    def reply(self, data, kind='application/json; charset=utf-8', status=200, cache='no-store'):
        self.send_response(status)
        self.send_header('Content-Type',kind)
        self.send_header('Content-Length',len(data))
        self.send_header('Cache-Control',cache)
        self.send_header('X-Content-Type-Options','nosniff')
        self.end_headers()
        try:
            self.wfile.write(data)
        except (BrokenPipeError, ConnectionResetError):
            pass

    def do_GET(self):
        route = urlsplit(self.path)
        query = parse_qs(route.query)
        arg = lambda k,default='':query.get(k,[default])[0]
        app = self.server
        try:
            if route.path in STATIC:
                filename,kind = STATIC[route.path]
                return self.reply((HERE/filename).read_bytes(),kind)
            if route.path == '/api/info':
                return self.reply(encode({'app':'stardewcraft-block-review','root':str(ROOT),'file':str(app.path)}))
            if route.path == '/api/index':
                return self.reply(app.index[arg('mode','block')])
            if route.path == '/api/selection':
                with app.lock:
                    return self.reply(encode(list(app.load().values())))
            if route.path == '/api/detail':
                return self.reply(encode(app.library.snapshot(arg('key'))))
            if route.path == '/api/icon':
                raw = app.library.icon(arg('key'))
                return self.reply(raw or b'', 'image/png', status=200 if raw else 404, cache='private, max-age=3600')
            if route.path == '/api/preview':
                key = arg('key')
                if key not in app.library.rows:
                    raise KeyError(key)
                with app.render_slots:
                    raw = app.thumbs(key,int(arg('view','0'))%4,400 if arg('large')=='1' else 184)
                if raw:
                    return self.reply(raw,'image/png',cache='private, max-age=3600')
                return self.reply(b'',status=404)
            return self.reply(b'',status=404)
        except (KeyError,ValueError,OSError) as exc:
            return self.reply(encode({'error':str(exc)}),status=400)

    def do_POST(self):
        app = self.server
        # Browser writes are possible only from this local gallery.
        if (self.path != '/api/selection' or self.headers.get('Origin') != 'http://127.0.0.1:'+str(app.server_port)
                or self.headers.get('X-Review-Panel') != '1'):
            return self.reply(b'',status=403)
        try:
            n = int(self.headers.get('Content-Length','0'))
            if not 0<n<=4_000_000:
                raise ValueError('请求过大')
            body = json.loads(self.rfile.read(n))
            add,remove = body['add'],body['remove']
            if not isinstance(add,list) or not isinstance(remove,list) or not all(isinstance(x,str) for x in add+remove):
                raise ValueError('无效清单')
            if any(key not in app.library.rows for key in add):
                raise ValueError('资源索引已变化，请刷新')
            with app.lock:
                rows = app.load()
                for key in remove:
                    rows.pop(key,None)
                for key in add:
                    if key not in rows:
                        rows[key] = app.library.snapshot(key)
                app.save(rows)
            return self.reply(b'{"ok":true}')
        except (KeyError,ValueError,OSError,TypeError) as exc:
            return self.reply(encode({'error':str(exc)}),status=400)


if __name__ == '__main__':
    cli = argparse.ArgumentParser()
    cli.add_argument('--port',type=int,default=18764)
    cli.add_argument('--file',type=Path,default=DEFAULT_LIST)
    cli.add_argument('--open',action='store_true')
    opts = cli.parse_args()
    url = 'http://127.0.0.1:'+str(opts.port)
    try:
        server = Gallery(opts.port,opts.file)
    except OSError:
        try:
            info = json.load(urlopen(url+'/api/info',timeout=2))
            if info.get('app')=='stardewcraft-block-review' and info.get('root')==str(ROOT) and info.get('file')==str(opts.file):
                if opts.open:
                    webbrowser.open(url)
                sys.exit(0)
        except (OSError,ValueError):
            pass
        sys.exit('端口已被其他程序使用，可以用 --port 指定另一个端口。')
    print(url,flush=True)
    if opts.open:
        webbrowser.open(url)
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()
